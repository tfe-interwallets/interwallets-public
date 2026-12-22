// T-05: inspect synthetic samples in memory. Never return payloads, values or URLs.
const fs = require("node:fs");
const assert = require("node:assert/strict");
const secrets = [
  "AUTH_SECRET", "TRANSFER_CLIENT_SECRET", "KEYCLOAK_ADMIN_PASSWORD", "INTERWALLETS_WEB_CLIENT_SECRET",
  "INTERWALLETS_TEST_USER_PASSWORD", "IW_BROKER_ADMIN", "IW_BROKER_TRANSFER", "IW_BROKER_CONSENT",
  "IW_BROKER_GATEWAY", "IW_BROKER_AUDIT", "CONSENT_REFERENCE_KEY", "TRANSFER_REFERENCE_KEY",
  "TRANSFER_GRANT_PRIVATE_KEY", "AUTH_KEYCLOAK_SECRET", "QUERY_MOVEMENT_KEY"
].map(name => process.env[name]).filter(value => value?.length >= 12);
const patterns = {
  account: /A-[012]00[123]|B1[012]00[123]|\/cuentas\/1000[12]\//,
  jwt: /eyJ[\w-]{8,}\.[\w-]{8,}\.[\w-]{8,}/,
  bearer: /\bBearer\s+[a-z0-9._~+/-]{12,}/i,
  credential: /(?:access[_-]?token|refresh[_-]?token|id[_-]?token|client[_-]?secret|password|authorization|authjs\.session-token)["']?\s*[:=]\s*["']?(?!\[?redacted|masked)[\w.+/~=-]{8,}/i,
  privateKey: /-----BEGIN (?:[A-Z]+ )?PRIVATE KEY-----/,
  externalField: /"(?:externalAccountId|providerAccountId|externalRef|externalAccountRef)"\s*:\s*"[^"]+"/i,
};
function inspect(stats, sample) {
  const decoded = sample.replace(/%([a-f0-9]{2})/gi, (_, hex) => String.fromCharCode(parseInt(hex, 16)));
  // Count the public CA truststore default separately. A different value remains a finding.
  const text = decoded.replace(/-Djavax\.net\.ssl\.trustStorePassword=changeit(?=\s|$)/g, () => {
    stats.publicTruststore = (stats.publicTruststore || 0) + 1;
    return "";
  });
  if (/wallet\.(?:user|second|reader)\b/.test(text)) stats.usernames = (stats.usernames || 0) + 1;
  if (patterns.account.test(text) && /http\.url|url\.full|url\.path|http\.target/.test(text)) {
    stats.withUrlAttributes = (stats.withUrlAttributes || 0) + 1;
  }
  stats.samples++;
  for (const [key, regex] of Object.entries(patterns)) {
    if (regex.test(text)) stats.hits[key] = (stats.hits[key] || 0) + 1;
  }
  if (secrets.some(secret => text.includes(secret))) stats.hits.secret = (stats.hits.secret || 0) + 1;
}
function counter() { return { samples: 0, hits: {} }; }
function report(channel, stats) {
  console.error("T-05", channel, JSON.stringify(stats));
  if (!stats.samples || Object.keys(stats.hits).length) process.exitCode = 1;
}
function countField(stats, name) {
  const fields = stats.fields ??= {};
  fields[name] = (fields[name] || 0) + 1;
}
function inspectResponse(stats, area, headers, body) {
  inspect(stats, JSON.stringify(headers) + "\n" + body);
  // Only retain predefined field names. A JSON property or value can itself contain user data.
  if (patterns.account.test(JSON.stringify(headers))) countField(stats, area + ".headers");
  try {
    JSON.parse(body, (key, value) => {
      if (typeof value === "string" && patterns.account.test(value)) {
        const known = ["id", "accountId", "movementId", "description", "maskedRef", "reference", "name", "label",
          "account", "destination", "source", "title", "type", "sourceAccountId", "destinationAccountId",
          "displayName", "alias", "providerCode", "detail", "message", "requestId", "traceId"];
        countField(stats, area + "." + (known.includes(key) ? key : "other"));
        if (/^[a-f0-9-]{36}$/i.test(value)) countField(stats, "uuidMatch");
        if (/^(A-[012]00[123]|B1[012]00[123])$/.test(value)) countField(stats, "exactAccount");
        if (/[a-z]-[012]00[123]|b1[012]00[123]/.test(value)) countField(stats, "lowercaseMatch");
      }
      return value;
    });
  } catch {
    if (patterns.account.test(body)) countField(stats, area + ".nonJson");
  }
}
module.exports = { inspect, inspectResponse, counter, report };

// Read length-delimited fields in OTLP/protobuf, skipping fixed-width and varint fields.
function fields(buffer, number) {
  let offset = 0;
  const values = [];
  function varint() {
    let value = 0;
    for (let shift = 0; shift < 70 && offset < buffer.length; shift += 7) {
      const byte = buffer[offset++];
      value += (byte & 127) * 2 ** shift;
      if (byte < 128) return value;
    }
    throw new Error("Invalid protobuf");
  }
  while (offset < buffer.length) {
    const tag = varint();
    switch (tag & 7) {
      case 0: varint(); break;
      case 1: offset += 8; break;
      case 2: {
        const size = varint();
        if ((tag >>> 3) === number) values.push(buffer.subarray(offset, offset + size));
        offset += size;
        break;
      }
      case 5: offset += 4; break;
      default: throw new Error("Unexpected wire type");
    }
    if (offset > buffer.length) throw new Error("Incomplete field");
  }
  return values;
}
function inspectSpans(stats, body) {
  const spans = [1, 2, 2].reduce((all, n) => all.flatMap(item => fields(item, n)), [body]);
  stats.spans = (stats.spans || 0) + spans.length;
  for (const span of spans) {
    if (patterns.account.test(span.toString())) stats.affected = (stats.affected || 0) + 1;
    if (patterns.account.test(fields(span, 5)[0]?.toString())) countField(stats, "spanName");
    for (const attribute of fields(span, 9)) {
      const key = fields(attribute, 1)[0]?.toString();
      const value = fields(attribute, 2)[0];
      if (value && patterns.account.test(value.toString())) {
        const known = ["http.url", "url.full", "http.target", "url.path", "http.route", "uri", "http.uri"];
        countField(stats, known.includes(key) ? key : "other");
      }
    }
  }
}

function collect() {
  const batches = Object.create(null);
  require("node:https").createServer({
    cert: fs.readFileSync("/run/identity/cert.pem"), key: fs.readFileSync("/run/identity/key.pem")
  }, async (req, res) => {
    if (req.method === "GET" && req.url === "/summary") return res.end(JSON.stringify(batches));
    const route = /^\/v1\/traces\/([a-z-]+)$/.exec(req.url);
    if (!route || req.method !== "POST" || req.headers["content-type"] !== "application/x-protobuf") {
      res.writeHead(400).end();
      return;
    }
    const chunks = [];
    for await (const chunk of req) chunks.push(chunk);
    let body = Buffer.concat(chunks);
    if (req.headers["content-encoding"] === "gzip") body = require("node:zlib").gunzipSync(body);
    const service = route[1];
    // OTLP string attributes are UTF-8, including URL and exception attributes.
    const text = body.toString("utf8");
    if (text.includes("service.name") && text.includes(service)) {
      const stats = batches[service] ??= counter();
      inspect(stats, text);
      inspectSpans(stats, body);
    }
    res.writeHead(200, { "Content-Type": "application/x-protobuf" }).end();
  }).listen(4318);
}

if (process.argv[1] === "traces") collect();
if (process.argv[1] === "summary") {
  fetch("https://web:4318/summary").then(r => r.json()).then(batches => {
    for (const service of process.argv.slice(2)) {
      report("otlp/" + service, batches[service] || counter());
      if (!batches[service]?.spans) process.exitCode = 1;
    }
  }).catch(() => { console.error("T-05 missing trace summary"); process.exitCode = 1; });
}
if (require.main === module && process.argv[2] === "logs") {
  const stats = counter();
  for (const line of fs.readFileSync(0, "utf8").split(/\r?\n/)) if (line) inspect(stats, line);
  report("logs/" + process.argv[3], stats);
}
if (require.main === module && process.argv[2] === "test") {
  for (const [key, example] of Object.entries({
    account: "A%2D0001", jwt: "eyJsynthetic.data0000.signature", bearer: "Bearer synthetic_example",
    credential: '"refresh_token":"synthetic-test"', privateKey: "-----BEGIN PRIVATE KEY-----",
    externalField: '{"externalAccountId":"sample"}'
  })) {
    const stats = counter();
    inspect(stats, example);
    assert.equal(stats.hits[key], 1);
  }
  const stats = counter();
  inspect(stats, '{"maskedRef":"****0001","accountId":"local-id"}');
  inspect(stats, "-Djavax.net.ssl.trustStorePassword=changeit");
  assert.equal(stats.publicTruststore, 1);
  assert.deepEqual(stats.hits, {});
  inspect(stats, "-Djavax.net.ssl.trustStorePassword=nondefault");
  assert.equal(stats.hits.credential, 1);
  const response = counter();
  inspectResponse(response, "balances", {}, '{"accountId":"A-0001"}');
  assert.equal(response.fields["balances.accountId"], 1);
  // Small synthetic OTLP message with one span and one string attribute.
  const field = (id, data) => Buffer.concat([Buffer.from([id * 8 + 2, data.length]), Buffer.from(data)]);
  const pair = Buffer.concat([field(1, "http.url"), field(2, field(1, "/accounts/A-0001"))]);
  const trace = counter();
  inspectSpans(trace, field(1, field(2, field(2, field(9, pair)))));
  assert.equal(trace.spans, 1);
  assert.equal(trace.affected, 1);
  assert.equal(trace.fields["http.url"], 1);
}

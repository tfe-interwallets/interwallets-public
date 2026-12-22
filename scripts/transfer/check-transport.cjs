// Executed only in verify.ps1's disposable Docker networks. No credentials or response bodies logged.
const assert = require("node:assert/strict");
const fs = require("node:fs");
const https = require("node:https");
const tls = require("node:tls");
const net = require("node:net");
const ca = fs.readFileSync("/run/ca.crt");

function handshake(host, port, servername = host, roots = ca) {
  return new Promise((resolve, reject) => {
    const socket = tls.connect({ host, port, servername, ca: roots, minVersion: "TLSv1.2" });
    socket.setTimeout(5000, () => socket.destroy(new Error("TLS timeout " + host)));
    socket.once("error", reject);
    socket.once("secureConnect", () => {
      resolve(socket.getProtocol());
      socket.end();
    });
  });
}

function rejectHttp(host, port) {
  return new Promise((resolve, reject) => {
    const socket = net.createConnection({ host, port });
    socket.setTimeout(5000, () => socket.destroy(new Error("HTTP timeout " + host)));
    socket.on("error", err => err.code === "ECONNRESET" ? resolve() : reject(err));
    socket.on("connect", () => socket.write("GET / HTTP/1.1\r\nHost: " + host + "\r\nConnection: close\r\n\r\n"));
    socket.once("data", data => {
      if (/^HTTP\/\S+ [123]/.test(data.toString())) reject(new Error("Plain HTTP accepted by " + host));
      socket.destroy();
    });
    socket.on("close", resolve);
  });
}

function edge(servername, path) {
  return new Promise((resolve, reject) => {
    const req = https.get({ host: "caddy", servername, ca, path, headers: { Host: servername } }, res => {
      res.resume();
      resolve(res.statusCode);
    });
    req.setTimeout(10000, () => req.destroy(new Error("Caddy timeout")));
    req.on("error", reject);
  });
}

async function check() {
  if (process.argv[1] === "private") {
    for (const port of [9092, 9093]) await handshake("transfer-kafka", port);
    console.log("RNF04 privateKafkaTLS=2");
    return;
  }
  const services = {
    web: 3443, keycloak: Number(process.argv[1]), "eureka-server": 8761, "api-gateway": 8080,
    "consent-service": 8082, "transfer-service": 8083, "integration-service": 8084,
    "query-service": 8085, "audit-service": 8086,
  };
  if (process.argv[2] !== "demo") {
    Object.assign(services, { "sim-a": 9001, "sim-b": 9002, "sim-c": 9003 });
    for (const [host, port] of [["sim-a",9101],["sim-b",9102],["sim-c",9103]]) await handshake(host, port);
  }
  for (const [host, port] of Object.entries(services)) {
    await handshake(host, port);
    await rejectHttp(host, port);
  }
  await handshake("redis", 6379);
  for (const port of [9092, 9093]) await handshake("kafka", port);
  await assert.rejects(handshake("api-gateway", 8080, "wrong.invalid"), { code: "ERR_TLS_CERT_ALTNAME_INVALID" });
  await assert.rejects(handshake("api-gateway", 8080, "api-gateway", []),
    err => ["UNABLE_TO_VERIFY_LEAF_SIGNATURE","UNABLE_TO_GET_ISSUER_CERT_LOCALLY","SELF_SIGNED_CERT_IN_CHAIN"].includes(err.code));
  assert.equal(await edge("keycloak", "/realms/interwallets/.well-known/openid-configuration"), 200);
  assert.equal(await edge("localhost", "/api/bff/transfers/accounts"), 401);
  console.log("RNF04 https=" + Object.keys(services).length +
    " httpRejected=true wrongHostRejected=true unknownCaRejected=true edgeRoutes=2 redisTLS=true generalKafkaTLS=2");
  // Eureka refreshes its response cache asynchronously, even after all TCP checks pass.
  const routed = Object.keys(services).filter(n => n.endsWith("-service") || n === "api-gateway");
  for (let attempt = 0; attempt < 20; attempt++) {
    const response = await fetch("https://eureka-server:8761/eureka/apps", {
      headers: { accept: "application/json" }, signal: AbortSignal.timeout(5000),
    });
    assert.equal(response.status, 200);
    const instances = (await response.json()).applications.application.flatMap(app => app.instance);
    if (routed.every(host => instances.some(instance =>
      instance.hostName === host && instance.status === "UP" &&
      instance.securePort["@enabled"] === "true" && instance.securePort.$ === services[host] &&
      instance.port["@enabled"] === "false"))) {
      console.log("RNF04 secureDiscovery=" + routed.length);
      return;
    }
    await new Promise(resolve => setTimeout(resolve, 2000));
  }
  throw new Error("Incomplete HTTPS registration");
}
check().catch(err => { console.error(err.message); process.exitCode = 1; });

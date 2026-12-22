// Next standalone binds to loopback only. Terminate TLS inside the same process.
const tls = require("node:tls");
const net = require("node:net");
const fs = require("node:fs");

tls.createServer({
  cert: fs.readFileSync("/run/identity/cert.pem"),
  key: fs.readFileSync("/run/identity/key.pem"),
  minVersion: "TLSv1.2",
  ALPNProtocols: ["http/1.1"],
}, (client) => {
  const local = net.connect(3000, "127.0.0.1");
  client.on("error", () => local.destroy());
  local.on("error", () => client.destroy());
  client.on("close", () => local.destroy());
  local.on("close", () => client.end());
  client.pipe(local).pipe(client);
}).listen(3443, "0.0.0.0");

#!/usr/bin/env node
// Checks the web's Content Security Policy in a real headless Chrome (ZAP 10038, ASVS 3.4.3).
//
// For each URL it loads the page over the Chrome DevTools Protocol and reports:
//   - CSP violations raised by the page itself (must be none),
//   - whether React hydrated (pages of the app; Auth.js pages are plain HTML),
//   - whether an injected inline event handler and a string eval were refused (must be).
// With --click-login it also presses the access button on /login and lists where the browser
// went, to confirm the redirect to the identity provider is not blocked by form-action.
//
// Usage: node scripts/security/csp-browser-check.mjs [--chrome <path>] [--click-login] <url>...
// Exit code 1 if an app page has violations, does not hydrate, or runs the injected code.
// Uses only Node 22+ (global fetch and WebSocket) and a local Chrome or Chromium.
import { spawn } from "node:child_process";
import { mkdtempSync, rmSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";

const args = process.argv.slice(2);
const option = (name) => {
  const index = args.indexOf(name);
  return index === -1 ? undefined : args.splice(index, 2)[1];
};
const flag = (name) => {
  const index = args.indexOf(name);
  if (index !== -1) args.splice(index, 1);
  return index !== -1;
};
const chrome =
  option("--chrome") ??
  process.env.CHROME_PATH ??
  (process.platform === "win32"
    ? "C:/Program Files/Google/Chrome/Application/chrome.exe"
    : "google-chrome");
const clickLogin = flag("--click-login");
const urls = args;
if (urls.length === 0) {
  console.error("Usage: csp-browser-check.mjs [--chrome <path>] [--click-login] <url>...");
  process.exit(2);
}

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));
const profile = mkdtempSync(join(tmpdir(), "csp-check-"));
const port = 9300 + Math.floor(Math.random() * 500);
const browser = spawn(
  chrome,
  [
    "--headless=new",
    "--disable-gpu",
    "--no-first-run",
    `--user-data-dir=${profile}`,
    `--remote-debugging-port=${port}`,
    "about:blank",
  ],
  { stdio: "ignore" },
);

let target;
for (let attempt = 0; attempt < 50 && !target; attempt++) {
  await sleep(200);
  try {
    const list = await (await fetch(`http://127.0.0.1:${port}/json/list`)).json();
    target = list.find((entry) => entry.type === "page");
  } catch {
    // Chrome is still starting.
  }
}
if (!target) {
  console.error(`Chrome did not start (${chrome})`);
  browser.kill();
  process.exit(2);
}

const socket = new WebSocket(target.webSocketDebuggerUrl);
await new Promise((resolve) => socket.addEventListener("open", resolve, { once: true }));
let nextId = 0;
const pending = new Map();
const events = [];
socket.addEventListener("message", ({ data }) => {
  const message = JSON.parse(data);
  if (message.id && pending.has(message.id)) {
    pending.get(message.id)(message);
    pending.delete(message.id);
  } else {
    events.push(message);
  }
});
const send = (method, params = {}) =>
  new Promise((resolve) => {
    const id = ++nextId;
    pending.set(id, resolve);
    socket.send(JSON.stringify({ id, method, params }));
  });
const evaluate = async (expression) =>
  (await send("Runtime.evaluate", { expression, returnByValue: true, awaitPromise: true }))
    .result?.result?.value;

await send("Log.enable");
await send("Page.enable");
await send("Network.enable");
// Records the page's own violations before any of its scripts run.
await send("Page.addScriptToEvaluateOnNewDocument", {
  source:
    "window.__csp=[];document.addEventListener('securitypolicyviolation',e=>window.__csp.push(e.violatedDirective+' '+e.blockedURI));",
});

let failed = false;
for (const url of urls) {
  events.length = 0;
  await send("Page.navigate", { url });
  await sleep(4000);
  const violations = JSON.parse((await evaluate("JSON.stringify(window.__csp)")) ?? "[]");
  const hydrated = await evaluate(
    "Object.keys(document).some(k=>k.startsWith('_reactListening'))",
  );
  const csp = await evaluate(
    "fetch(location.href,{method:'HEAD'}).then(r=>r.headers.get('content-security-policy'))",
  );
  // DevTools evaluation is exempt from eval restrictions, so eval is triggered from the page.
  const inlineHandlerRan = await evaluate(
    "new Promise(r=>{window.__ran=false;const b=document.createElement('button');b.setAttribute('onclick','window.__ran=true');document.body.appendChild(b);b.click();b.remove();setTimeout(()=>r(window.__ran),300)})",
  );
  const stringEvalRan = await evaluate(
    "new Promise(r=>{window.__evalRan=false;setTimeout('window.__evalRan=true',0);setTimeout(()=>r(window.__evalRan),300)})",
  );
  const appPage = !new URL(url).pathname.startsWith("/api/");
  const result = {
    url,
    title: await evaluate("document.title"),
    policy: csp ? "present" : "missing",
    pageViolations: violations,
    hydrated: appPage ? hydrated : "not applicable",
    inlineHandlerRan,
    stringEvalRan,
  };
  if (
    !csp ||
    violations.length > 0 ||
    inlineHandlerRan ||
    stringEvalRan ||
    (appPage && !hydrated)
  ) {
    failed = true;
  }

  if (clickLogin && new URL(url).pathname === "/login") {
    events.length = 0;
    await evaluate(
      "[...document.querySelectorAll('button')].find(b=>/keycloak|ingresar/i.test(b.textContent))?.click()",
    );
    await sleep(5000);
    result.loginNavigation = events
      .filter((event) => event.method === "Network.requestWillBeSent")
      .map((event) => `${event.params.request.method} ${event.params.request.url.replace(/\?.*/, "?…")}`)
      .filter((request) => !/\/_next\/|favicon/.test(request));
    result.loginViolations = events
      .filter(
        (event) =>
          event.method === "Log.entryAdded" &&
          /Content Security Policy/i.test(event.params.entry.text),
      )
      .map((event) => event.params.entry.text.slice(0, 200));
    if (result.loginViolations.length > 0) failed = true;
  }
  console.log(JSON.stringify(result, null, 1));
}

socket.close();
browser.kill();
await sleep(500);
rmSync(profile, { recursive: true, force: true });
process.exit(failed ? 1 : 0);

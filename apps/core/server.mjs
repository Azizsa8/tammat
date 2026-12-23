// Starts Tammat Core. Its data lives only in DATA_DIR; other apps reach it through the API.
import { createServer } from "node:http";
import { createCore } from "./lib/core.mjs";

const env = process.env;
const core = await createCore({
  dataDir: env.DATA_DIR || "./data",
  config: {
    cashRoute: env.CASH_ROUTE === "on",
    driverAppUrl: env.DRIVER_APP_URL || "https://tammat.wasm.ink/app/",
    corsOrigins: (env.CORS_ORIGINS || "").split(",").map((s) => s.trim()).filter(Boolean),
    allowLocalWebhooks: env.ALLOW_LOCAL_WEBHOOKS === "on",
  },
});
const port = Number(env.PORT || 8090);
const handle = (req, res) => core.handler(req, res).catch((e) => {
  console.error(e);
  if (!res.headersSent) res.writeHead(500, { "Content-Type": "application/json" });
  res.end('{"error":{"code":"server_error","message":"Core hit an unexpected error.","next":"Try again in a minute."}}');
});
createServer(handle).listen(port, () => console.log(`tammat core on :${port}, ${core.store.claims.size} claims, ${core.orgs.list().length} orgs`));
// Legal clocks and webhook retries.
setInterval(() => core.sweep().catch((e) => console.error("sweep", e)), 30_000).unref();

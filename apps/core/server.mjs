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
createServer(core.handler).listen(port, () => console.log(`tammat core on :${port}, ${core.store.claims.size} claims, ${core.orgs.list().length} orgs`));
// Legal clocks and webhook retries.
setInterval(() => core.sweep().catch((e) => console.error("sweep", e)), 30_000).unref();

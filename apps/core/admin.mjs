// Admin for Tammat Core, run on the server: node admin.mjs <command> [--flag value]
//   org:create --type insurer|centre|workshop|supplier|tow|najm --name "..." [--code CODE] [--city "..."] [--rfqIssuer insurer|workshop]
//   org:list
//   org:rotate --id <orgId>
//   org:webhook --id <orgId> --url https://...
// A key or webhook secret is printed once. Core keeps only the key's hash.
import { openStore } from "./lib/store.mjs";
import { orgRegistry } from "./lib/orgs.mjs";

const [cmd, ...rest] = process.argv.slice(2);
const flags = {};
for (let i = 0; i < rest.length; i += 2) flags[rest[i].replace(/^--/, "")] = rest[i + 1];
const store = await openStore(process.env.DATA_DIR || "./data");
const orgs = orgRegistry(store, { allowLocalWebhooks: process.env.ALLOW_LOCAL_WEBHOOKS === "on" });
await orgs.load();

try {
  if (cmd === "org:create") {
    const settings = {};
    for (const k of ["code", "city", "rfqIssuer"]) if (flags[k]) settings[k] = flags[k];
    const { org, key } = await orgs.create({ type: flags.type, name: flags.name, settings });
    console.log(JSON.stringify({ id: org.id, type: org.type, name: org.name, settings, key }, null, 1));
    console.log("Store this key in the app's own secret settings now. It is not shown again.");
  } else if (cmd === "org:list") {
    for (const o of orgs.list()) console.log(`${o.id}\t${o.type}\t${o.name}\t${o.webhook ? o.webhook.url : "no webhook"}`);
  } else if (cmd === "org:rotate") {
    console.log(JSON.stringify({ id: flags.id, key: await orgs.rotateKey(flags.id) }));
    console.log("The old key stops working now.");
  } else if (cmd === "org:webhook") {
    console.log(JSON.stringify({ id: flags.id, secret: await orgs.setWebhook(flags.id, flags.url) }));
  } else {
    console.log("Commands: org:create, org:list, org:rotate, org:webhook. See the top of admin.mjs.");
    process.exitCode = 1;
  }
} catch (e) {
  console.error(`${e.message}${e.next ? ` ${e.next}` : ""}`);
  process.exitCode = 1;
}

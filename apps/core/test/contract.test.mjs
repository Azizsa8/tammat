// The published contract (packages/contracts) and the code must list the same actions and events.
import { test } from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { ACTIONS } from "../lib/machine.mjs";

const root = new URL("../../../packages/contracts/", import.meta.url);

test("every action in the code is in openapi.yaml, with who takes it", async () => {
  const y = await readFile(new URL("openapi.yaml", root), "utf8");
  const block = y.split("    Action:")[1].split("\n# ")[0];
  const listed = [...block.matchAll(/^        - ([a-z.]+)$/gm)].map((m) => m[1]).sort();
  assert.deepEqual(listed, Object.keys(ACTIONS).sort());
  for (const [name, spec] of Object.entries(ACTIONS)) {
    const line = new RegExp(`^  ${name.replace(".", "\\.")}:[\\s\\S]*?by: \\[([a-z, ]+)\\]`, "m").exec(y.split("x-actions:")[1]);
    assert.ok(line, `${name} is missing from x-actions`);
    assert.deepEqual(line[1].split(", ").sort(), [...spec.by].sort(), `${name}: who takes it`);
  }
});

test("every event the code can send is in events.schema.json", async () => {
  const schema = JSON.parse(await readFile(new URL("events.schema.json", root), "utf8"));
  const listed = new Set(schema.properties.type.enum);
  const src = await readFile(new URL("../lib/machine.mjs", import.meta.url), "utf8") + await readFile(new URL("../lib/core.mjs", import.meta.url), "utf8");
  const sent = new Set([
    ...Object.values(ACTIONS).map((a) => a.event),
    ...[...src.matchAll(/type: "([a-z]+\.[a-z]+)"/g)].map((m) => m[1]),
    "claim.opened", "clock.breached", "clock.expired",
  ]);
  for (const t of sent) assert.ok(listed.has(t), `${t} is sent but not in the schema`);
});

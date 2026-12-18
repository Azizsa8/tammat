// Generates platform token files from tokens.json. Run: node packages/design-tokens/generate.mjs
import { readFileSync, writeFileSync, mkdirSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));
const t = JSON.parse(readFileSync(join(here, "tokens.json"), "utf8"));
const hex = (h) => `0x${h.slice(1).toUpperCase()}`;
const weight = { light: ".light", regular: ".regular", medium: ".medium", semibold: ".semibold", bold: ".bold" };

const swift = `// GENERATED from packages/design-tokens/tokens.json — do not edit by hand.
import SwiftUI

public enum TColor {
${Object.entries(t.color).map(([k, v]) => `    public static let ${k} = Color(light: ${hex(v.light)}, dark: ${hex(v.dark)})`).join("\n")}
}

public enum TRadius {
${Object.entries(t.radius).map(([k, v]) => `    public static let ${k}: CGFloat = ${v}`).join("\n")}
}

public enum TSpace {
${Object.entries(t.space).map(([k, v]) => `    public static let ${k}: CGFloat = ${v}`).join("\n")}
}

public enum TSize {
${Object.entries(t.size).map(([k, v]) => `    public static let ${k}: CGFloat = ${v}`).join("\n")}
}

public struct TShadow: Sendable { public let y: CGFloat; public let blur: CGFloat; public let opacity: Double }
public enum TShadows {
${Object.entries(t.shadow).map(([k, v]) => `    public static let ${k} = TShadow(y: ${v.y}, blur: ${v.blur}, opacity: ${v.opacity})`).join("\n")}
}

public enum TFont {
${Object.entries(t.type).map(([k, v]) => `    public static let ${k} = Font.system(size: ${v.size}, weight: ${weight[v.weight]})`).join("\n")}
}
`;
const out = join(here, "../../apps/ios/Sources/TammatUI/DesignSystem/Tokens.generated.swift");
mkdirSync(dirname(out), { recursive: true });
writeFileSync(out, swift);

const css = `/* GENERATED from tokens.json */\n:root{${Object.entries(t.color).map(([k, v]) => `--t-${k}:${v.light};`).join("")}}\n@media (prefers-color-scheme:dark){:root{${Object.entries(t.color).map(([k, v]) => `--t-${k}:${v.dark};`).join("")}}}\n`;
writeFileSync(join(here, "tokens.generated.css"), css);
console.log("tokens: swift + css written");

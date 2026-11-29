// ES module: exports a helper
export function double(x) { return x * 2; }
export const VERSION = "1.0";
export default function greet(who) { return "hi, " + who; }
export * from "./extra.js";

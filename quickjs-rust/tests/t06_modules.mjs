// ES module support: named, default, namespace, re-export
import greet, { double, VERSION, EXTRA, triple } from "./lib/mathutil.js";
import * as ns from "./lib/mathutil.js";

console.log(greet("world"), double(21), VERSION, EXTRA, triple(4));
console.log(ns.double(5), ns.VERSION, typeof ns.default);
console.log("done modules");

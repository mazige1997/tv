// JSON
const obj = { name: "tv", list: [1, "a", null, true], nested: { deep: 2.5 } };
const s = JSON.stringify(obj);
console.log(s);
console.log(JSON.parse(s).nested.deep, JSON.parse(s).list[1]); // 2.5 a
console.log(JSON.parse('{"x": [1, {"y": "z"}]}').x[1].y);      // z
console.log(JSON.stringify(undefined), JSON.stringify([1, undefined, 2])); // undefined [1,null,2]

// RegExp
const re = /(\w+)@(\w+)\.com/;
const m = re.exec("mail: bob@example.com");
console.log(m[0], m[1], m[2], m.index); // bob@example.com bob example 6
console.log(/^ab+c/.test("abbbc"), /^ab+c/.test("ac")); // true false
console.log("a1b2c3".replace(/\d/g, "#"));              // a#b#c#
console.log("hello world".match(/o.l/)[0]);             // orl
console.log("2024-01-15".split("-"));                   // [2024,01,15]
console.log("x,y;z".split(/[,;]/));                     // [x,y,z]
console.log("Hello".replace(/l/g, "L"), "aaa".replace("a", "b")); // HeLLo baa
console.log("  pad  ".trim(), "ab".padStart(5, "x"));   // pad xxxab
const global_re = /\d+/g;
let hits = [];
let mm;
while ((mm = global_re.exec("a12b345")) !== null) hits.push(mm[0]);
console.log(hits); // [12, 345]
console.log("aBc".search(/B/), "aBc".match(/[A-Z]/)[0]); // 1 B

// Map & Set
const map = new Map();
map.set("k1", 100).set(2, "v2");
console.log(map.get("k1"), map.get(2), map.has("k1"), map.size); // 100 v2 true 2
map.delete("k1");
console.log(map.size, [...map.keys()]); // 1 [2]
const set = new Set([1, 2, 2, 3]);
console.log(set.size, set.has(2)); // 3 true
set.add("x").delete(1);
console.log([...set]); // [2, 3, x]

// Date
const d = new Date("2024-01-15T10:30:00Z");
console.log(d.toISOString()); // 2024-01-15T10:30:00.000Z
console.log(d.getUTCMonth(), d.getUTCDate(), d.getUTCHours()); // 0 15 10
console.log(new Date(1700000000000).getTime()); // 1700000000000

// Math & Number
console.log(Math.max(1, 5, 3), Math.min(-1, 2), Math.abs(-7), Math.floor(4.7), Math.ceil(4.2));
console.log(Math.round(2.5), Math.round(-2.5), Math.sqrt(16), Math.pow(2, 8)); // 3 -2 4 256
console.log(Number.isInteger(5.0), Number.isInteger(5.5), Number.MAX_SAFE_INTEGER); // true false 9007199254740991
console.log((123.456).toFixed(2), (42).toString(36)); // 123.46 16

// String extras
console.log("abc".charAt(1), "abc".charCodeAt(0), "abc".at(-1)); // b 97 c
console.log("a-b-c".replaceAll("-", "+"), "abc".indexOf("b")); // a+b+c 1
console.log("hello".substring(1, 3), "hello".slice(-3)); // el llo
console.log([1, 2, 3].join("-"), "a,b".split(",")); // 1-2-3 [a, b]
console.log([3, 1, 2].sort(), [1, 2, 3, 4].filter(x => x % 2 === 0)); // sorted evens
console.log([1, 2, 3].reduce((a, b) => a + b, 10), [1, 2, 3].find(x => x > 1)); // 16 2
console.log([1, [2, [3]]].flat(2), [1, 2].includes(2), [1, 2].indexOf(5)); // flattened false -1
console.log(Array.from("abc"), Array.from({length: 3}, (_, i) => i * 2)); // [a,b,c] [0,2,4]
console.log("done stdlib");

// exception handling, try/catch/finally, error types
function throwing() { throw new TypeError("boom"); }
try {
    throwing();
} catch (e) {
    console.log(e.name, e.message); // TypeError boom
}
try {
    null.foo;
} catch (e) {
    console.log(e instanceof TypeError); // true
}
function f() {
    try { return "try"; } finally { console.log("finally runs"); }
}
console.log(f()); // finally runs / try
let log = [];
try {
    try { throw new Error("inner"); } finally { log.push("f1"); }
} catch (e) { log.push(e.message); }
console.log(log); // [f1, inner]

// loops + labels
outer: for (let i = 0; i < 3; i++) {
    for (let j = 0; j < 3; j++) {
        if (j === 1) continue outer;
        if (i === 2) break outer;
        log.push(i + "-" + j);
    }
}
console.log(log.slice(2)); // [0-0, 1-0]

// switch
function sw(x) {
    switch (x) {
        case 1: return "one";
        case 2:
        case 3: return "two-or-three";
        default: return "many";
    }
}
console.log(sw(1), sw(3), sw(9)); // one two-or-three many

// getters/setters on classes, prototype chains
class Base { constructor() { this.v = 1; } }
class Sub extends Base {
    constructor() { super(); this.v = this.v + 1; }
}
console.log(new Sub().v, new Sub() instanceof Base); // 2 true

// for-of over Map/Set/iterables
const m = new Map([["a", 1], ["b", 2]]);
for (const [k, v] of m) log.push(k + "=" + v);
console.log(log.slice(4)); // [a=1, b=2]

// spread with objects, Object.keys/values/entries
const o1 = { x: 1, y: 2 };
const o2 = { ...o1, z: 3 };
console.log(Object.keys(o2), Object.values(o2)); // [x,y,z] [1,2,3]

// string escapes + unicode
console.log("A", "\u4f60\u597d", "é".length, "👍".length); // A 你好 1 2
console.log(JSON.stringify({ 中文: "值" })); // {"中文":"值"}

// template edge cases
const t = `a${1}b${"c"}d`;
console.log(t, `line1
line2`.length); // a1bcd 11
console.log("done edge");

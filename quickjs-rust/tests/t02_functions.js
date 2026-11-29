// functions & closures
function add(a, b = 10, ...rest) { return a + b + rest.length; }
console.log(add(1), add(1, 2), add(1, 2, 3, 4)); // 11 3 4

const square = (x) => x * x;
console.log(square(4)); // 16

function counter() {
    let n = 0;
    return function () { return ++n; };
}
const c1 = counter(), c2 = counter();
console.log(c1(), c1(), c2(), c1()); // 1 2 1 3

// closures capture per-iteration let
const fns = [];
for (let i = 0; i < 3; i++) fns.push(() => i);
console.log(fns[0](), fns[1](), fns[2]()); // 0 1 2

// destructuring
const { a, b: renamed, d = 99 } = { a: 1, b: 2 };
console.log(a, renamed, d); // 1 2 99
const [x, , z, ...more] = [10, 20, 30, 40, 50];
console.log(x, z, more); // 10 30 [40, 50]
function swap([m, n]) { return [n, m]; }
console.log(swap([1, 2])); // [2, 1]

// spread & rest
const arr1 = [1, 2], arr2 = [...arr1, 3];
console.log(arr2); // [1,2,3]
function sum(...nums) { return nums.reduce((acc, v) => acc + v, 0); }
console.log(sum(...arr2, 4)); // 10

// template literals
const name = "world";
console.log(`hello ${name}! ${1 + 1}`); // hello world! 2

// objects
const obj = { key: "value", ["comp" + "uted"]: 42, method() { return this.key; } };
console.log(obj.key, obj.computed, obj.method()); // value 42 value
const merged = { ...obj, extra: true };
console.log(merged.extra, merged.key); // true value
console.log("done functions");

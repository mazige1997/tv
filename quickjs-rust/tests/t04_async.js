// promises & async/await
function delay(ms, val) {
    return new Promise((resolve) => setTimeout(() => resolve(val), ms));
}
async function main() {
    const v = await delay(10, 42);
    console.log("awaited:", v); // 42
    try {
        await Promise.reject(new Error("boom"));
    } catch (e) {
        console.log("caught:", e.message); // boom
    }
    const [x, y] = await Promise.all([delay(5, 1), delay(15, 2)]);
    console.log("all:", x, y); // 1 2
    const r = await Promise.allSettled([delay(1, "ok"), Promise.reject("bad")]);
    console.log("settled:", r[0].status, r[1].status); // fulfilled rejected
    return "main-done";
}
main().then((r) => console.log("then:", r)); // then: main-done

// promise chaining
new Promise((res) => res(5))
    .then((v) => v * 2)
    .then((v) => console.log("chained:", v)) // 10
    .catch(() => console.log("no"));

// generators
function* gen() {
    yield 1;
    yield 2;
    return 3;
}
const g = gen();
console.log(g.next().value, g.next().value, g.next().value, g.next().done); // 1 2 3 true
for (const v of gen()) console.log("iter:", v); // 1 2
function* counter2(n) { for (let i = 0; i < n; i++) yield i * 10; }
console.log([...counter2(3)]); // [0, 10, 20]

// async iteration over sync iterable (for-of in async fn)
async function run() {
    let total = 0;
    for (const v of [1, 2, 3]) total += v;
    return total;
}
run().then((t) => console.log("total:", t)); // 6

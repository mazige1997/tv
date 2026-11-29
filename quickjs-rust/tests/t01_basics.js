// basics: literals, operators, control flow
console.log(1 + 2 * 3);                    // 7
console.log("a" + "b" + 1);                // ab1
console.log(10 % 3, 2 ** 10, 7 / 2);       // 1 1024 3.5
console.log(1 < 2 && 3 > 2 || false);      // true
console.log(null ?? "dflt", undefined ?? 42); // dflt 42
console.log(true ? "y" : "n");             // y
console.log(typeof 1, typeof "s", typeof undefined, typeof null, typeof {}, typeof function(){}); // number string undefined object object function
console.log(0.1 + 0.2 === 0.30000000000000004); // true
console.log((5).toString(2), (255).toString(16)); // 101 ff
console.log(parseInt("42px"), parseFloat("3.5rem"), Number("12.5"), Number("0x1f")); // 42 3.5 12.5 31
console.log("NaN check:", isNaN("abc"), isFinite(10)); // false true
console.log("done basics");

// classes
class Animal {
    #secret = "hidden";
    static count = 0;
    constructor(name) {
        this.name = name;
        Animal.count++;
    }
    speak() { return this.name + " makes a sound"; }
    get upper() { return this.name.toUpperCase(); }
    set nick(n) { this._nick = n; }
    static describe() { return "Animals are alive"; }
}
class Dog extends Animal {
    constructor(name) {
        super(name);
        this.breed = "lab";
    }
    speak() { return super.speak() + " (woof)"; }
}
const d = new Dog("Rex");
console.log(d.speak());                 // Rex makes a sound (woof)
console.log(d.upper, d.breed);          // REX lab
d.nick = "R";
console.log(d._nick);                   // R
console.log(Animal.describe());         // Animals are alive
console.log(Animal.count);              // 1
console.log(d instanceof Dog, d instanceof Animal); // true true

// class expression + fields
const Point = class {
    x = 1; y = 2;
    constructor(x, y) { this.x = x; this.y = y; }
    sum() { return this.x + this.y; }
};
console.log(new Point(3, 4).sum()); // 7

// getters via Object literal
const circle = {
    r: 2,
    get area() { return 3.14159 * this.r * this.r; },
};
console.log(Math.round(circle.area * 100) / 100); // 12.57
console.log("done classes");

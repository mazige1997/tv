# quickjs-rust — QuickJS 的 Rust 重写

用 **纯 Rust（零第三方依赖）** 从零重写的 JavaScript 引擎，目标是覆盖本仓库
（TVBox）中 QuickJS（`wang.harlon.quickjs:wrapper-android`）实际用到的功能面：
运行 ES Module 形式的爬虫脚本，含 async/await、Promise、setTimeout、正则、
JSON、Map/Set 等完整标准库。

## 目录结构

```
quickjs-rust/
├── Cargo.toml                  # workspace
├── crates/
│   ├── quickjs/                # 引擎本体（lib）
│   │   └── src/
│   │       ├── lexer.rs        # 词法分析（正则二义性、模板串、#私有名）
│   │       ├── parser.rs       # 递归下降解析 → AST（ES2020 子集 + ES Modules）
│   │       ├── ast.rs          # AST 定义
│   │       ├── bytecode.rs     # 字节码指令集 + 函数/类模板（对标 JSFunctionBytecode）
│   │       ├── compiler.rs     # AST → 字节码（作用域/TDZ/闭包/类/try-finally 展开）
│   │       ├── interp.rs       # 栈式虚拟机（异常展开、生成器、async 挂起恢复）
│   │       ├── ops.rs          # 抽象操作（ToNumber/GetProperty/迭代器协议…）
│   │       ├── realm.rs        # Context/全局对象/内建基座/模块链接器/作业队列
│   │       └── builtins/       # 标准库（对标 js_xxx.c）
│   │           ├── object.rs function.rs array.rs string.rs number.rs
│   │           ├── math.rs json.rs map_set.rs date.rs console.rs reflect.rs
│   │           ├── promise.rs  # Promise + async/await 驱动
│   │           ├── generator.rs# 生成器
│   │           └── regexp.rs   # 内嵌回溯式正则引擎（对标 libregexp.c）
│   └── qjs/                    # 命令行解释器（对标 qjs CLI）
├── tests/                      # JS 测试套件（9 套，全部通过）
│   ├── t01_basics.js           # 字面量/运算符/类型/控制流
│   ├── t02_functions.js        # 闭包/解构/spread/模板串
│   ├── t03_classes.js          # 类/继承/super/getter/static/私有字段
│   ├── t04_async.js            # Promise/async-await/生成器/事件循环
│   ├── t05_stdlib.js           # JSON/RegExp/Map/Set/Date/Math/Array/String
│   ├── t06_modules.mjs         # ES Modules（named/default/star/namespace）
│   ├── t07_edge.js             # try-finally/label 循环/错误类型/边界
│   ├── t08_spider_like.js      # TVBox 爬虫风格负载（async 抓取+正则提取+b64）
│   └── t09_utils.mjs           # App 内置可读 utils.js 模块
├── spider_test/
│   ├── validate.mjs            # 订阅验证 harness（模拟 App 的 JsSpider 加载链路）
│   └── *.js                    # 12 个真实站点爬虫脚本
└── subscribe_test.json         # https://all.myiptv.us.ci/subscribe.json 副本
```

## 使用

```bash
cargo build --release
# 运行脚本
./target/release/qjs tests/t04_async.js
# 内联求值
./target/release/qjs -e "console.log([1,2,3].map(x => x * 2))"
# 模块（.mjs 后缀自动走 module 路径）
./target/release/qjs tests/t06_modules.mjs
```

嵌入（lib crate）：

```rust
use quickjs::realm::Context;
let mut ctx = Context::new();
ctx.eval("globalThis.answer = 1 + 2").unwrap();
ctx.set_module_loader(std::rc::Rc::new(|_ctx, name| {
    Ok(std::fs::read_to_string(name).map_err(|e| e.to_string())?)
}));
ctx.run_event_loop().unwrap();               // 驱动微任务与定时器
```

## 功能对照（与 C 版 QuickJS）

### 语言核心（已支持）

- **词法**：模板串（多段）、正则字面量与除号歧义、`#private` 名、0x/0o/0b、
  HTML 注释、ASI 自动分号
- **语句**：var/let/const（TDZ）、块级作用域、if/while/do/for/for-in/for-of、
  label + break/continue（含跨层 unwind）、switch、try/catch/finally（异常与
  return/break 穿越均执行 finally）、throw、debugger
- **表达式**：箭头函数、可选链 `a?.b.c()`、空值合并 `??`、逻辑赋值 `&&= ||= ??=`、
  展开/剩余、解构（对象/数组/默认值/剩余，用于声明、赋值、参数、for-of）、
  async/await、yield/yield*、生成器函数、标签模板（raw 近似为 cooked）
- **类**：class/extends/super（属性+构造调用）、static 方法与字段、实例字段
  （含计算键）、getter/setter、`#private` 字段、`new.target`、类表达式自引用
- **函数**：默认参数、rest 参数、arguments、闭包（循环内 let 每次迭代独立绑定）、
  命名函数表达式自引用、`Function.prototype.call/apply/bind`

### 标准库（已支持）

| 模块 | 内容 |
|---|---|
| Object | keys/values/entries/assign/freeze/create/defineProperty/defineProperties/getOwnPropertyNames/getOwnPropertySymbols/fromEntries/`__proto__` |
| Array | 全套常用方法（含 flat/flatMap/fill/at/findLast/findLastIndex/迭代器、indexOf fromIndex）、排序（稳定插入排序）、稀疏与稠密混存 |
| String | 全套常用方法（含 match/matchAll/replace$/split/at/padStart）、Unicode 码点迭代 |
| Number/Math | toString(radix)/toFixed/常量；三角/对数/随机等 |
| JSON | parse（含 reviver）/stringify（缩进/替换列表/toJSON） |
| RegExp | 自研回溯引擎：类/量词/分组/反向引用/前瞻（lookbehind 不支持）/i m g s y u 标志；exec/test/search/replace（函数+$ 模式）/split/matchAll |
| Map/Set/WeakMap/WeakSet | 完整 CRUD + 迭代（SameValueZero 键） |
| Promise | executor/then/catch/finally/all/race/allSettled、thenable 展开、async/await 完整驱动 |
| Date | ISO 与常用格式解析、UTC/本地分量、toISOString/toString |
| Error | Error/TypeError/RangeError/ReferenceError/SyntaxError/EvalError/URIError |
| 其他 | console（对象/数组格式化打印，循环引用守卫）、Reflect(get/has/set/ownKeys/deleteProperty/apply)、setTimeout/clearTimeout、queueMicrotask、structuredClone、eval、URI 编解码、parseInt/parseFloat/isNaN/isFinite、atob/btoa |

### ES Modules

静态 `import`/`export`（named/default/`export *`/`export * as ns`/`export {} from`），
实时绑定（live binding 通过 BindingRef 实现）、循环导入（先建 env 再求值）、
命名空间对象（getter 直读模块 env）、可注入模块加载器（对标
`JS_SetModuleLoaderFunc`）。

### 与 C 版的差异 / 未实现

| 项 | 状态 |
|---|---|
| BigInt | 未实现（字面量会报语法错误） |
| Proxy / Reflect 的完整 trap | 未实现（Reflect 部分方法可用） |
| async generators（`for await`） | 解析器识别但求值时报"不支持" |
| `with` 语句 | 明确不支持（模块本身就是严格模式） |
| 私有方法/`in` 私有检查 | 未实现（私有字段支持） |
| 正则 lookbehind / unicode 属性类 `\p{…}` | 未实现 |
| 内存管理 | `Rc<RefCell>` 引用计数；循环引用的对象在 Context 生存期内不回收（无 CycleCollector） |
| 字节码持久化（bc 格式） | 未实现 |
| 性能 | 指令级优化：属性键池化、属性读取热路径、InternalIter 迭代快车道、正则 subject 缓存、FxHash 哈希表、**编译期变量槽位解析**（未被闭包捕获的 var/参数直接走 Frame::locals，跳过环境链）、并行 HTTP（多核）、微基准总耗时较优化前降低约 55%（正则 19×）；吞吐仍低于 C 版，对爬虫脚本负载足够 |
| 标签模板 `.raw` | 近似为 cooked 串 |
| 严格模式区分 | 单一语义（近似严格模式），sloppy 特性（如 `with`）直接拒绝 |

## 架构说明

与 QuickJS 的三层结构对应：

1. **lexer + parser**（`lexer.rs`/`parser.rs`）— 生成 ESTree 风格 AST
   （QuickJS 用自研 `JSParseNode`，这里用 Rust enum）。
2. **compiler**（`compiler.rs`）— 每个函数编译为 `FuncTemplate`
   （对应 `JSFunctionBytecode`）：常量池 + 名字池 + `Vec<Op>`。作用域规则
   （var 提升、let/const TDZ、块作用域、循环逐次迭代绑定）在编译期展开为
   `DefVar/DefLet/PushScope/PutVarOuter` 等指令。
3. **interpreter**（`interp.rs`）— 栈式虚拟机 `run(ctx, frames)`：
   - 异常用 Rust `Result` 线程化传递 + `TryStart/TryEnd` 栈帧展开；
   - 函数调用在同一个 frames 栈上推进（原生函数例外，递归进入 `Context::call_value`）；
   - 生成器在 yield 处保存整个 Frame（对标 QuickJS 的 pc/sp 栈切换）；
   - async 函数 = 生成器 + Promise 驱动（`builtins/promise.rs::drive_async`），
     await 挂起后由微任务队列恢复；
   - `Context::run_event_loop()` 统一驱动微任务 + 定时器（对标 QuickJS 的
     `JS_ExecutePendingJob` + 宿主循环）。

## 测试

```bash
cargo test -p quickjs        # Rust 单元测试（数字格式化/解析等）
./target/debug/qjs tests/t01_basics.js   # …依次运行前 8 个 JS 套件
(cd .. && ./quickjs-rust/target/debug/qjs quickjs-rust/tests/t09_utils.mjs) # App 工具库
./target/debug/qjs spider_test/validate.mjs   # 真实订阅端到端验证
```

当前全部通过：9 个 JS 套件（约 120 个断言点）+ 5 个 Rust 单元测试 +
**真实订阅验证 12/12 站点通过**（见下）。

## 真实订阅验证

用本仓库 TVBox 实际使用的订阅源 `https://all.myiptv.us.ci/subscribe.json`
做端到端验证。`qjs` CLI 注入了两个原生函数（模拟 App 侧 `net.js` 的桥接）：

- `req(url, options)` — 同步 HTTP（引擎保持零依赖，底层通过 curl 子进程实现），
  返回 `{ headers, content }`，支持 method/headers/body；
- `__loadModule(url)` / `__loadNamedModule(source)` — 远程/内存 ES Module 加载
  （对标 App 的源码 `ModuleLoader`）。

harness 完整复刻 `JsSpider` 的加载链路：
`拉取订阅 → 逐站点拉取 .js → eval 为 ES Module → __jsEvalReturn() →
init → home → category → detail → search → play`，全链路真实网络请求。

### 多核并行（Rust 线程 × JS 单线程语义）

JS 保持单线程语义，但宿主 I/O 在 OS 工作线程上并行执行：

- `req(url, options)` 默认返回 **Promise**：curl 在独立线程运行，
  `Promise.all` 并发抓取多个 URL 时真实并行（3 个 ~900ms 请求并发完成后
  总耗时 ≈ 单请求延迟，对照 shell 并行 curl 结果一致）；
  `options.async === false` 时退回同步阻塞路径（与 App 的 net.js 语义一致）
- 引擎侧 `Context::pending_tasks` + `poll_pending_tasks`：事件循环在
  微任务/定时器/后台 I/O 三者间正确调度，全部空闲才退出
- `FxHasher`：引擎内所有哈希表（属性索引、环境变量绑定）使用
  零依赖的 FxHash 替代 SipHash，属性/变量查找显著加速
- `JsString` 哈希惰性缓存：`+=` 增量构建的字符串不做全量重哈希

结果：**12/12 站点通过**，其中 5 个站点走通了
`分类列表 → 详情 → 播放地址` 的完整取数链路（其余站点服务端对 test
关键词/部分分类返回空列表，属正常业务行为）。

过程中该验证暴露并修复了 6 个引擎缺陷（for-in 错用迭代协议、
`for-in` 缺少键枚举、原型方法可枚举导致 for-in 泄漏内置属性、
稠密数组未纳入 `Object.keys`、函数体内函数声明未提升（箭头函数路径）、
curl 头部 CRLF 分割错误）——正是重写需要真实负载验证的价值所在。

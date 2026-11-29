//! qjs — command line JavaScript interpreter powered by the Rust quickjs
//! engine. Mirrors the QuickJS `qjs` CLI: file arguments, `-e`, `--std`.

use quickjs::realm::Context;
use quickjs::value::{JsString, Prop, PropKey, Value};
use std::io::{Read, Write};
use std::rc::Rc;

fn main() {
    let args: Vec<String> = std::env::args().skip(1).collect();
    let mut ctx = Context::new();
    install_fs_shims(&mut ctx);

    let mut exit_code = 0;
    let mut interactive = args.is_empty();

    let mut i = 0;
    let mut source_loaded = false;
    while i < args.len() {
        let arg = &args[i];
        match arg.as_str() {
            "-e" | "--eval" => {
                i += 1;
                if i >= args.len() {
                    eprintln!("qjs: missing expression after {}", arg);
                    std::process::exit(2);
                }
                let src = &args[i];
                match ctx.eval(src) {
                    Ok(v) => {
                        if let Err(e) = ctx.run_event_loop() {
                            print_error(&mut ctx, &e);
                        }
                        print_value(&mut ctx, &v);
                    }
                    Err(e) => {
                        print_error(&mut ctx, &e);
                        exit_code = 1;
                    }
                }
            }
            "-h" | "--help" => {
                print_help();
                return;
            }
            "--version" => {
                println!("qjs-rs 0.1.0 (Rust rewrite of QuickJS)");
            }
            "--std" => {
                // std is always available in this build
            }
            other => {
                if other.starts_with('-') {
                    eprintln!("qjs: unknown option: {}", other);
                    std::process::exit(2);
                }
                source_loaded = true;
                match std::fs::read_to_string(other) {
                    Ok(src) => {
                        // .mjs or --module runs as module
                        let is_module = other.ends_with(".mjs");
                        if is_module {
                            if let Some(dir) = std::path::Path::new(other).parent() {
                                *MODULE_BASE.lock().unwrap() =
                                    Some(dir.to_string_lossy().to_string());
                            }
                        }
                        if let Err(e) = run_source(&mut ctx, &src, is_module, other) {
                            print_error(&mut ctx, &e);
                            exit_code = 1;
                        }
                    }
                    Err(e) => {
                        eprintln!("qjs: could not load '{}': {}", other, e);
                        exit_code = 2;
                    }
                }
            }
        }
        i += 1;
    }

    let _ = source_loaded;
    if interactive || std::env::var("QJS_REPL").is_ok() {
        run_repl(&mut ctx);
    }
    std::process::exit(exit_code);
}

fn run_source(ctx: &mut Context, src: &str, is_module: bool, module_name: &str) -> Result<(), Value> {
    let module_promise = if is_module {
        match ctx.eval_module_source(module_name, src) {
            Ok(v) => Some(v),
            Err(e) => return Err(e),
        }
    } else {
        ctx.eval(src).map(|_: Value| ())?;
        None
    };
    // drive promise jobs & timers until the microtask queue drains
    if let Err(e) = ctx.run_event_loop() {
        print_error(ctx, &e);
    }
    // report async module rejections
    if let Some(p) = module_promise {
        if let Some(state) = ctx.promise_state(&p) {
            if let Err(e) = state {
                return Err(e);
            }
        }
    }
    Ok(())
}

fn print_value(ctx: &mut Context, v: &Value) {
    match quickjs::builtins::console::format_value(ctx, v.clone(), true) {
        Ok(s) => println!("{}", s),
        Err(_) => println!("[unprintable]"),
    }
}

fn print_error(ctx: &mut Context, e: &Value) {
    match quickjs::builtins::console::format_value(ctx, e.clone(), true) {
        Ok(s) => eprintln!("Uncaught {}", s),
        Err(_) => eprintln!("Uncaught [error]"),
    }
}

fn print_help() {
    println!("usage: qjs [options] [file [args]]");
    println!("  -e EXPR | --eval EXPR  evaluate EXPR");
    println!("  --std                  (std library always available)");
    println!("  -h | --help            show help");
    println!("  --version              show version");
    println!("  (no file)              start a REPL");
}

fn run_repl(ctx: &mut Context) {
    println!("qjs-rs 0.1.0 — Rust QuickJS rewrite. Ctrl-D to exit.");
    let mut line = String::new();
    let mut buffer = String::new();
    loop {
        let prompt = if buffer.is_empty() { "qjs> " } else { "  .. " };
        print!("{}", prompt);
        let _ = std::io::stdout().flush();
        line.clear();
        match std::io::stdin().read_line(&mut line) {
            Ok(0) => break, // EOF
            Ok(_) => {}
            Err(_) => break,
        }
        buffer.push_str(&line);
        // naive completeness check: balanced braces/parens/brackets
        if !is_complete(&buffer) {
            continue;
        }
        let src = std::mem::take(&mut buffer);
        // REPL: print expression results (wrap bare expressions)
        let wrapped = format!(
            "(() => {{ try {{ const __r = eval({:?}); if (__r !== undefined) console.log(__r); }} catch (e) {{ console.error(e); }} }})()",
            src
        );
        if let Err(e) = ctx.eval(&wrapped) {
            let _ = e;
        }
    }
}

fn is_complete(src: &str) -> bool {
    let mut depth = 0i32;
    let mut in_str: Option<char> = None;
    let mut in_comment = false;
    let mut prev = '\0';
    for c in src.chars() {
        if in_comment {
            if c == '\n' {
                in_comment = false;
            }
            continue;
        }
        match in_str {
            Some(q) => {
                if c == q && prev != '\\' {
                    in_str = None;
                }
            }
            None => match c {
                '/' if prev == '/' => return true, // rest is comment
                '/' if prev == '*' && false => {}
                '"' | '\'' | '`' => in_str = Some(c),
                '{' | '(' | '[' => depth += 1,
                '}' | ')' | ']' => depth -= 1,
                _ => {}
            },
        }
        prev = c;
    }
    depth <= 0 && in_str.is_none()
}

/// Base directory for module resolution (set to the script's directory).
static MODULE_BASE: std::sync::Mutex<Option<String>> = std::sync::Mutex::new(None);

static MODULE_NAME_SEQ: std::sync::Mutex<usize> = std::sync::Mutex::new(0);

/// File-system shims so CLI scripts can read files (used by the test suite).
fn install_fs_shims(ctx: &mut Context) {
    let g = ctx.global.clone();

    let read = ctx.new_native_fn("__readFile", 1, Rc::new(
        |_ctx: &mut Context, _t: Value, args: Vec<Value>| {
            let path = match args.first() {
                Some(Value::String(s)) => s.to_string_lossy(),
                _ => return Ok(Value::Null),
            };
            match std::fs::read_to_string(&path) {
                Ok(content) => Ok(Value::str(&content)),
                Err(_) => Ok(Value::Null),
            }
        },
    ));
    g.borrow_mut().props.set(
        quickjs::value::PropKey::from_str("__readFile"),
        quickjs::value::Prop::data(read, true, false, true),
    );

    // req(url, options) — mirrors the app's net.js sync HTTP bridge:
    // options: { headers: {..}, method: 'get'|'post', body: '...' }
    // returns { headers: {..}, content: "<body>" } or throws
    let req_fn = ctx.new_native_fn("req", 2, Rc::new(
        |ctx: &mut Context, _t: Value, args: Vec<Value>| {
            let url = match args.first() {
                Some(v) => quickjs::ops::to_string(ctx, v.clone())?.to_string_lossy(),
                None => return Err(ctx.type_error("req: url required")),
            };
            let mut is_async = true;
            let mut method = "GET".to_string();
            let mut body: Option<String> = None;
            let mut header_args: Vec<(String, String)> = Vec::new();
            if let Some(opts) = args.get(1) {
                if let Value::Object(o) = opts {
                    // net.js semantics: async unless options.async === false
                    let a = quickjs::ops::get_prop(ctx, o, &PropKey::from_str("async"))?;
                    if !a.is_undefined() {
                        is_async = a.to_boolean();
                    }
                    let m = quickjs::ops::get_prop(ctx, o, &PropKey::from_str("method"))?;
                    if !m.is_undefined() {
                        let ms = quickjs::ops::to_string(ctx, m)?.to_string_lossy();
                        if !ms.is_empty() {
                            method = ms.to_uppercase();
                        }
                    }
                    let b = quickjs::ops::get_prop(ctx, o, &PropKey::from_str("body"))?;
                    if !b.is_undefined() && !matches!(b, Value::Null) {
                        body = Some(quickjs::ops::to_string(ctx, b)?.to_string_lossy());
                    }
                    let hs = quickjs::ops::get_prop(ctx, o, &PropKey::from_str("headers"))?;
                    if let Value::Object(ho) = hs {
                        for k in quickjs::ops::own_enumerable_string_keys(ctx, &ho)? {
                            let hv = quickjs::ops::get_prop(ctx, &ho, &k)?;
                            header_args.push((
                                k.to_js_string().to_string_lossy(),
                                quickjs::ops::to_string(ctx, hv)?.to_string_lossy(),
                            ));
                        }
                    }
                }
            }
            // sync path: inline curl, block until done
            if !is_async {
                let (headers, content) =
                    http_via_curl(&url, &method, body.as_deref(), &header_args)
                        .map_err(|e| ctx.type_error(&format!("req failed: {}", e)))?;
                return Ok(build_response_value(ctx, headers, content));
            }
            // async path: curl on an OS worker thread (multi-core HTTP),
            // promise settled by the event loop's pending-task poll
            let promise = quickjs::builtins::promise::new_promise(ctx);
            let (tx, rx) = std::sync::mpsc::channel::<
                Result<(Vec<(String, String)>, String), String>,
            >();
            let url_c = url.clone();
            let method_c = method.clone();
            let body_c = body.clone();
            let headers_c = header_args.clone();
            std::thread::Builder::new()
                .name(format!("qjs-http:{}", url))
                .spawn(move || {
                    if std::env::var("QJS_TRACE").is_ok() {
                        eprintln!("[http-thread] start");
                    }
                    let r = http_via_curl(&url_c, &method_c, body_c.as_deref(), &headers_c);
                    if std::env::var("QJS_TRACE").is_ok() {
                        eprintln!("[http-thread] done: {:?}", r.as_ref().map(|x| x.1.len()));
                    }
                    let _ = tx.send(r);
                })
                .map_err(|e| ctx.type_error(&format!("thread spawn: {}", e)))?;
            let poll: Box<dyn FnMut(&mut Context) -> Option<quickjs::error::JsResult<Value>>> =
                Box::new(move |ctx: &mut Context| {
                    if std::env::var("QJS_TRACE").is_ok() {
                        eprintln!("[req-poll] try_recv");
                    }
                    match rx.try_recv() {
                        Ok(Ok((headers, content))) => {
                            if std::env::var("QJS_TRACE").is_ok() {
                                eprintln!("[req-poll] got {}", content.len());
                            }
                            Some(Ok(build_response_value(ctx, headers, content)))
                        }
                        Ok(Err(e)) => Some(Err(ctx.type_error(&format!("req failed: {}", e)))),
                        Err(_) => None,
                    }
                });
            ctx.add_pending_task(quickjs::realm::PendingTask {
                promise: promise.clone(),
                poll,
            });
            Ok(Value::Object(promise))
        },
    ));
    g.borrow_mut().props.set(
        PropKey::from_str("req"),
        Prop::data(req_fn.clone(), true, false, true),
    );
    // http() alias used by some spiders
    g.borrow_mut().props.set(
        PropKey::from_str("http"),
        Prop::data(req_fn, true, false, true),
    );

    // __loadModule(url) — fetch a remote ES module and return its namespace
    // (mirrors the app's BytecodeModuleLoader over http(s) URLs)
    let lm = ctx.new_native_fn("__loadModule", 1, Rc::new(
        move |ctx: &mut Context, _t: Value, args: Vec<Value>| {
            let url = match args.first() {
                Some(v) => quickjs::ops::to_string(ctx, v.clone())?.to_string_lossy(),
                None => return Err(ctx.type_error("__loadModule: url required")),
            };
            let (headers, body) = http_via_curl(&url, "GET", None, &[])
                .map_err(|e| ctx.type_error(&format!("module fetch failed: {}", e)))?;
            let _ = headers;
            let name = format!("::spider:{}", url);
            ctx.load_named_module(&name, &body).map(Value::Object)
        },
    ));
    g.borrow_mut().props.set(
        PropKey::from_str("__loadModule"),
        Prop::data(lm, true, false, true),
    );

    // __loadNamedModule(source) — evaluate source text as an anonymous module
    let lnm = ctx.new_native_fn("__loadNamedModule", 1, Rc::new(
        move |ctx: &mut Context, _t: Value, args: Vec<Value>| {
            let body = match args.first() {
                Some(v) => quickjs::ops::to_string(ctx, v.clone())?.to_string_lossy(),
                None => return Err(ctx.type_error("__loadNamedModule: source required")),
            };
            let n = {
                let mut g = MODULE_NAME_SEQ.lock().unwrap();
                let v = *g;
                *g = v + 1;
                v
            };
            let name = format!("::anon:{}", n);
            ctx.load_named_module(&name, &body).map(Value::Object)
        },
    ));
    g.borrow_mut().props.set(
        PropKey::from_str("__loadNamedModule"),
        Prop::data(lnm, true, false, true),
    );

    // module loader: resolve relative to the script directory or cwd
    let loader = Rc::new(|_ctx: &mut Context, name: &str| -> Result<String, String> {
        let base = MODULE_BASE.lock().unwrap().clone().unwrap_or_default();
        let mut candidates = vec![name.to_string(), format!("{name}.js")];
        if !base.is_empty() {
            candidates.push(format!("{}/{}", base, name));
            candidates.push(format!("{}/{}.js", base, name));
        }
        candidates.push(format!("tests/{}", name));
        candidates.push(format!("tests/{}.js", name));
        for c in &candidates {
            if let Ok(src) = std::fs::read_to_string(c) {
                return Ok(src);
            }
        }
        Err(format!(
            "module '{}' not found (tried {:?})",
            name, candidates
        ))
    });
    ctx.set_module_loader(loader);
}

/// Build the JS response object { headers, content } from curl output.
fn build_response_value(
    ctx: &mut Context,
    headers: Vec<(String, String)>,
    content: String,
) -> Value {
    let obj = ctx.new_object();
    let hobj = ctx.new_object();

    for (k, v) in &headers {
        hobj.borrow_mut().props.set(
            PropKey::Str(JsString::from_str(&k.to_lowercase())),
            Prop::data(Value::str(v), true, true, true),
        );
    }
    obj.borrow_mut().props.set(
        PropKey::from_str("headers"),
        Prop::data(Value::Object(hobj), true, true, true),
    );
    obj.borrow_mut().props.set(
        PropKey::from_str("content"),
        Prop::data(Value::str(&content), true, true, true),
    );
    Value::Object(obj)
}

/// Synchronous HTTP via the curl subprocess (keeps the engine dependency-free).
fn http_via_curl(
    url: &str,
    method: &str,
    body: Option<&str>,
    headers: &[(String, String)],
) -> Result<(Vec<(String, String)>, String), String> {
    use std::process::{Command, Stdio};
    let mut cmd = Command::new("curl");
    cmd.arg("-s")
        .arg("-S")
        .arg("--max-time")
        .arg("20")
        .arg("-X")
        .arg(method)
        .arg("-D")
        .arg("-")
        .arg(url);
    for (k, v) in headers {
        cmd.arg("-H").arg(format!("{}: {}", k, v));
    }
    if let Some(b) = body {
        cmd.arg("--data-binary").arg(b);
    }
    cmd.arg("-A").arg("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");
    cmd.arg("--compressed");
    cmd.stdin(Stdio::null());
    let out = cmd
        .output()
        .map_err(|e| format!("curl spawn: {}", e))?;
    if !out.status.success() && out.stdout.is_empty() {
        return Err(format!("curl exit {:?}", out.status.code()));
    }
    let raw = String::from_utf8_lossy(&out.stdout).to_string();
    // split headers/body on first CRLFCRLF (curl -D writes CRLF headers)
    let split_at = match raw.find("\r\n\r\n") {
        Some(i) => Some(i + 4),
        None => raw.find("\n\n").map(|i| i + 2),
    };
    let (header_part, content) = match split_at {
        Some(i) => (&raw[..i], raw[i..].to_string()),
        None => (raw.as_str(), String::new()),
    };
    let mut headers = Vec::new();
    for line in header_part.lines() {
        if let Some(i) = line.find(':') {
            headers.push((line[..i].trim().to_string(), line[i + 1..].trim().to_string()));
        }
    }
    Ok((headers, content))
}

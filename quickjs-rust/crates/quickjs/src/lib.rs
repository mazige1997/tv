//! quickjs — a JavaScript engine written in pure Rust.
//!
//! This is a from-scratch rewrite of the QuickJS engine in Rust,
//! aiming to provide the same functionality: lexing, parsing,
//! bytecode compilation and a stack-machine interpreter with
//! the standard ECMAScript builtin libraries.
//!
//! Module layout mirrors the original C engine:
//! - `lexer`    ~ libregexp / quickjs lexical analysis
//! - `parser`   ~ quickjs parser (AST construction)
//! - `compiler` ~ bytecode generation (JSFunctionBytecode)
//! - `interp`   ~ the interpreter loop (js_op() dispatch)
//! - `builtins` ~ the standard library modules (js_array.c, js_json.c, ...)

pub mod value;
pub mod lexer;
pub mod parser;
pub mod ast;
pub mod ops;
pub mod compiler;
pub mod bytecode;
pub mod interp;
pub mod realm;
pub mod builtins;
pub mod error;

pub use error::{JsError, Exception};
pub use realm::Context;

pub use crate::value::Value;

#[cfg(test)]
mod tests {
    use super::Context;
    use std::rc::Rc;

    #[test]
    fn resolves_relative_and_root_module_names() {
        let context = Context::new();
        assert_eq!(context.resolve_module_name("tests/main.mjs", "../../app/utils.js"), "app/utils.js");
        assert_eq!(context.resolve_module_name("https://example.com/a/main.mjs", "../utils.js"), "https://example.com/utils.js");
        assert_eq!(context.resolve_module_name("https://example.com/a/main.mjs", "/utils.js"), "https://example.com/utils.js");
    }

    #[test]
    fn module_rejection_is_visible_on_promise() {
        let mut context = Context::new();
        context.set_module_loader(Rc::new(|_context, _name| Ok("export const value = 1;".to_string())));
        let promise = context.eval_module_source("main.mjs", "throw new Error('module failed');").unwrap();
        context.run_jobs().unwrap();
        assert!(context.promise_state(&promise).unwrap().is_err());
    }
}

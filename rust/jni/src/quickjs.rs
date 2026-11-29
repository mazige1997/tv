use std::cell::{Cell, Ref, RefCell, RefMut};
use std::collections::{HashMap, HashSet};
use std::rc::{Rc, Weak};
use std::sync::atomic::{AtomicI64, Ordering};

use jni::objects::{GlobalRef, JClass, JObject, JObjectArray, JString, JValue, JValueGen};
use jni::sys::{jboolean, jbyteArray, jint, jlong, jobject, jobjectArray, jstring};
use jni::JNIEnv;

use quickjs::ops;
use quickjs::realm::Context;
use quickjs::value::{ClassTag, Prop, PropKey, Slots, Value};

thread_local! {
    static BRIDGES: RefCell<HashMap<jlong, Rc<Bridge>>> = RefCell::new(HashMap::new());
}

static NEXT_HANDLE: AtomicI64 = AtomicI64::new(1);

struct Handle {
    value: Value,
    refs: i32,
}

fn object_id(object: &quickjs::value::Obj) -> usize {
    Rc::as_ptr(&object.0) as usize
}

struct CallbackGuard<'a>(&'a Cell<usize>);

impl Drop for CallbackGuard<'_> {
    fn drop(&mut self) {
        self.0.set(self.0.get().saturating_sub(1));
    }
}

struct CallbackCleanup<'a> {
    bridge: &'a Bridge,
    env_ptr: *mut jni::sys::JNIEnv,
    arguments: Vec<JObject<'static>>,
    result: Option<JObject<'static>>,
}

impl Drop for CallbackCleanup<'_> {
    fn drop(&mut self) {
        let Ok(mut env) = (unsafe { JNIEnv::from_raw(self.env_ptr) }) else {
            return;
        };
        for argument in &self.arguments {
            let _ = env.call_method(argument, "release", "()V", &[]);
        }
        if let Some(result) = &self.result {
            let _ = env.call_method(
                self.bridge.java_context.as_obj(),
                "freeValue",
                "(Lcom/whl/quickjs/wrapper/JSObject;)V",
                &[JValue::Object(result)],
            );
        }
    }
}

struct Bridge {
    context: RefCell<Context>,
    handles: RefCell<HashMap<jlong, Handle>>,
    detached_objects: RefCell<HashMap<usize, Weak<RefCell<quickjs::value::Object>>>>,
    callback_depth: Cell<usize>,
    java_context: GlobalRef,
    env_ptr: *mut jni::sys::JNIEnv,
}

impl Bridge {
    fn new(env: &JNIEnv, java_context: JObject) -> Result<Self, String> {
        let java_context = env
            .new_global_ref(java_context)
            .map_err(|e| e.to_string())?;
        Ok(Self {
            context: RefCell::new(Context::new()),
            handles: RefCell::new(HashMap::new()),
            detached_objects: RefCell::new(HashMap::new()),
            callback_depth: Cell::new(0),
            java_context,
            env_ptr: env.get_raw(),
        })
    }

    fn context_mut(&self) -> Result<RefMut<'_, Context>, String> {
        self.context
            .try_borrow_mut()
            .map_err(|_| "QuickJS context is busy in a native callback".to_string())
    }

    fn context_ref(&self) -> Result<Ref<'_, Context>, String> {
        self.context
            .try_borrow()
            .map_err(|_| "QuickJS context is busy in a native callback".to_string())
    }

    fn in_callback(&self) -> bool {
        self.callback_depth.get() > 0
    }

    fn alloc(&self, value: Value) -> jlong {
        let mut handles = self.handles.borrow_mut();
        let id = NEXT_HANDLE.fetch_add(1, Ordering::Relaxed);
        handles.insert(id, Handle { value, refs: 1 });
        id
    }

    fn get(&self, id: jlong) -> Result<Value, String> {
        self.handles
            .borrow()
            .get(&id)
            .filter(|handle| handle.refs > 0)
            .map(|handle| handle.value.clone())
            .ok_or_else(|| format!("invalid JS object handle: {id}"))
    }

    fn object(&self, id: jlong) -> Result<quickjs::value::Obj, String> {
        self.get(id)?
            .as_object()
            .ok_or_else(|| format!("JS handle {id} is not an object"))
    }

    fn dup(&self, id: jlong) -> Result<(), String> {
        let mut handles = self.handles.borrow_mut();
        let handle = handles
            .get_mut(&id)
            .ok_or_else(|| format!("invalid JS object handle: {id}"))?;
        if handle.refs <= 0 {
            return Err(format!("dead JS object handle: {id}"));
        }
        handle.refs += 1;
        Ok(())
    }

    fn free(&self, id: jlong) -> Result<(), String> {
        let mut handles = self.handles.borrow_mut();
        let handle = handles
            .get_mut(&id)
            .ok_or_else(|| format!("invalid JS object handle: {id}"))?;
        if handle.refs <= 0 {
            return Ok(());
        }
        handle.refs -= 1;
        if handle.refs == 0 {
            handles.remove(&id);
        }
        Ok(())
    }

    fn detached(&self, class: ClassTag) -> Value {
        let object = quickjs::value::Obj::ordinary(None, class);
        if class == ClassTag::Array {
            object.borrow_mut().slots = Slots::ArrayElements(RefCell::new(Vec::new()));
            object.borrow_mut().props.set(
                PropKey::from_str("length"),
                Prop::data(Value::int(0), true, false, false),
            );
        }
        let mut detached = self.detached_objects.borrow_mut();
        detached.retain(|_, object| object.strong_count() > 0);
        detached.insert(object_id(&object), Rc::downgrade(&object.0));
        Value::Object(object)
    }

    fn attach_detached(&self, ctx: &mut Context, value: &Value) {
        let Value::Object(object) = value else { return };
        if !self
            .detached_objects
            .borrow()
            .get(&object_id(object))
            .is_some_and(|object| object.strong_count() > 0)
        {
            return;
        }
        self.detached_objects
            .borrow_mut()
            .remove(&object_id(object));
        let prototype = match object.borrow().class {
            ClassTag::Array => Some(ctx.intrinsics.array_proto.clone()),
            _ => Some(ctx.intrinsics.object_proto.clone()),
        };
        object.borrow_mut().prototype = prototype;
        let children: Vec<Value> = {
            let object = object.borrow();
            let mut children: Vec<Value> = object
                .props
                .iter()
                .map(|(_, prop)| prop.value.clone())
                .collect();
            if let Slots::ArrayElements(elements) = &object.slots {
                children.extend(elements.borrow().iter().flatten().cloned());
            }
            children
        };
        for child in children {
            self.attach_detached(ctx, &child);
        }
    }

    fn reentrant_get(&self, object: &quickjs::value::Obj, key: &PropKey) -> Result<Value, String> {
        if object.borrow().class == ClassTag::Array {
            if let Some(index) = key.to_js_string().array_index() {
                if let Slots::ArrayElements(elements) = &object.borrow().slots {
                    return Ok(elements
                        .borrow()
                        .get(index as usize)
                        .cloned()
                        .flatten()
                        .unwrap_or(Value::Undefined));
                }
            }
            if key.to_js_string().to_string_lossy() == "length" {
                if let Slots::ArrayElements(elements) = &object.borrow().slots {
                    return Ok(Value::int(elements.borrow().len() as i64));
                }
            }
        }
        let mut current = Some(object.clone());
        let mut seen = HashSet::new();
        while let Some(object) = current {
            if !seen.insert(object_id(&object)) {
                break;
            }
            if let Some(prop) = object.borrow().props.get(key) {
                if prop.is_accessor() {
                    return Err(
                        "Cannot invoke a property getter during a native callback".to_string()
                    );
                }
                return Ok(prop.value.clone());
            }
            current = object.borrow().prototype.clone();
        }
        Ok(Value::Undefined)
    }

    fn reentrant_set(
        &self,
        object: &quickjs::value::Obj,
        key: PropKey,
        value: Value,
    ) -> Result<(), String> {
        if object.borrow().class == ClassTag::Array {
            if let Some(index) = key.to_js_string().array_index() {
                let length = if let Slots::ArrayElements(elements) = &object.borrow().slots {
                    let mut elements = elements.borrow_mut();
                    let index = index as usize;
                    if elements.len() <= index {
                        elements.resize(index + 1, None);
                    }
                    elements[index] = Some(value);
                    elements.len()
                } else {
                    return Err("array elements are unavailable".to_string());
                };
                object.borrow_mut().props.set(
                    PropKey::from_str("length"),
                    Prop::data(Value::int(length as i64), true, false, false),
                );
                return Ok(());
            }
        }
        let mut object = object.borrow_mut();
        if let Some(prop) = object.props.get(&key) {
            let writable = prop.writable;
            let enumerable = prop.enumerable;
            let configurable = prop.configurable;
            if prop.is_accessor() || !writable {
                return Err(format!(
                    "property '{}' is not writable",
                    key.to_js_string().to_string_lossy()
                ));
            }
            object
                .props
                .set(key, Prop::data(value, true, enumerable, configurable));
        } else {
            object.props.set(key, Prop::data(value, true, true, true));
        }
        Ok(())
    }

    fn env(&self) -> Result<JNIEnv<'static>, String> {
        unsafe { JNIEnv::from_raw(self.env_ptr) }.map_err(|e| e.to_string())
    }

    fn load_module(&self, name: &str) -> Result<String, String> {
        let mut env = self.env()?;
        let context = self.java_context.as_obj();
        let loader_obj = env
            .call_method(
                context,
                "getModuleLoader",
                "()Lcom/whl/quickjs/wrapper/ModuleLoader;",
                &[],
            )
            .map_err(|e| e.to_string())?
            .l()
            .map_err(|e| e.to_string())?;
        let bytecode = env
            .call_method(&loader_obj, "isBytecodeMode", "()Z", &[])
            .map_err(|e| e.to_string())?
            .z()
            .unwrap_or(false);
        if bytecode {
            return Err("QuickJS bytecode modules are not supported by quickjs-rust".to_string());
        }
        let empty = env.new_string("").map_err(|e| e.to_string())?;
        let name_obj = env.new_string(name).map_err(|e| e.to_string())?;
        let normalized = env
            .call_method(
                &loader_obj,
                "moduleNormalizeName",
                "(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;",
                &[JValue::Object(&empty), JValue::Object(&name_obj)],
            )
            .map_err(|e| e.to_string())?
            .l()
            .map_err(|e| e.to_string())?;
        let normalized = env
            .get_string(&JString::from(normalized))
            .map_err(|e| e.to_string())?
            .to_string_lossy()
            .into_owned();
        let normalized_obj = env.new_string(normalized).map_err(|e| e.to_string())?;
        let source = env
            .call_method(
                &loader_obj,
                "getModuleStringCode",
                "(Ljava/lang/String;)Ljava/lang/String;",
                &[JValue::Object(&normalized_obj)],
            )
            .map_err(|e| e.to_string())?
            .l()
            .map_err(|e| e.to_string())?;
        Ok(env
            .get_string(&JString::from(source))
            .map_err(|e| e.to_string())?
            .to_string_lossy()
            .into_owned())
    }

    fn to_java<'local>(
        &self,
        env: &mut JNIEnv<'local>,
        value: Value,
        this: Option<jlong>,
    ) -> Result<JObject<'local>, String> {
        match value {
            Value::Undefined | Value::Null => Ok(JObject::null()),
            Value::Bool(value) => {
                let class = env
                    .find_class("java/lang/Boolean")
                    .map_err(|e| e.to_string())?;
                env.call_static_method(
                    class,
                    "valueOf",
                    "(Z)Ljava/lang/Boolean;",
                    &[JValue::Bool(value as jboolean)],
                )
                .map_err(|e| e.to_string())?
                .l()
                .map_err(|e| e.to_string())
            }
            Value::Number(value) => {
                if value.is_finite()
                    && value.fract() == 0.0
                    && value >= i32::MIN as f64
                    && value <= i32::MAX as f64
                {
                    let class = env
                        .find_class("java/lang/Integer")
                        .map_err(|e| e.to_string())?;
                    env.call_static_method(
                        class,
                        "valueOf",
                        "(I)Ljava/lang/Integer;",
                        &[JValue::Int(value as i32)],
                    )
                    .map_err(|e| e.to_string())?
                    .l()
                    .map_err(|e| e.to_string())
                } else if value.is_finite()
                    && value.fract() == 0.0
                    && value >= i64::MIN as f64
                    && value <= i64::MAX as f64
                {
                    let class = env
                        .find_class("java/lang/Long")
                        .map_err(|e| e.to_string())?;
                    env.call_static_method(
                        class,
                        "valueOf",
                        "(J)Ljava/lang/Long;",
                        &[JValue::Long(value as i64)],
                    )
                    .map_err(|e| e.to_string())?
                    .l()
                    .map_err(|e| e.to_string())
                } else {
                    let class = env
                        .find_class("java/lang/Double")
                        .map_err(|e| e.to_string())?;
                    env.call_static_method(
                        class,
                        "valueOf",
                        "(D)Ljava/lang/Double;",
                        &[JValue::Double(value)],
                    )
                    .map_err(|e| e.to_string())?
                    .l()
                    .map_err(|e| e.to_string())
                }
            }
            Value::String(value) => env
                .new_string(value.to_string_lossy())
                .map_err(|e| e.to_string())
                .map(|value| value.into()),
            Value::Symbol(value) => env
                .new_string(format!("{value:?}"))
                .map_err(|e| e.to_string())
                .map(|value| value.into()),
            Value::Object(value) => {
                let handle = self.alloc(Value::Object(value.clone()));
                let (class_name, signature) = match value.borrow().class {
                    ClassTag::Array => (
                        "com/whl/quickjs/wrapper/QuickJSArray",
                        "(Lcom/whl/quickjs/wrapper/QuickJSContext;J)V",
                    ),
                    ClassTag::Function => (
                        "com/whl/quickjs/wrapper/QuickJSFunction",
                        "(Lcom/whl/quickjs/wrapper/QuickJSContext;JJ)V",
                    ),
                    _ => (
                        "com/whl/quickjs/wrapper/QuickJSObject",
                        "(Lcom/whl/quickjs/wrapper/QuickJSContext;J)V",
                    ),
                };
                let class = env.find_class(class_name).map_err(|e| e.to_string())?;
                let mut args = vec![
                    JValue::Object(self.java_context.as_obj()),
                    JValue::Long(handle),
                ];
                if matches!(value.borrow().class, ClassTag::Function) {
                    args.push(JValue::Long(this.unwrap_or(0)));
                }
                env.new_object(class, signature, &args)
                    .map_err(|e| e.to_string())
            }
        }
    }

    fn from_java<'local>(
        &self,
        env: &mut JNIEnv<'local>,
        value: &JObject,
        ctx: Option<&mut Context>,
    ) -> Result<Value, String> {
        if value.is_null() {
            return Ok(Value::Null);
        }
        let string_class = env
            .find_class("java/lang/String")
            .map_err(|e| e.to_string())?;
        if env
            .is_instance_of(value, string_class)
            .map_err(|e| e.to_string())?
        {
            let string: &JString = value.into();
            return env
                .get_string(string)
                .map_err(|e| e.to_string())
                .map(|value| Value::str(&value.to_string_lossy()));
        }
        let bool_class = env
            .find_class("java/lang/Boolean")
            .map_err(|e| e.to_string())?;
        if env
            .is_instance_of(value, bool_class)
            .map_err(|e| e.to_string())?
        {
            return env
                .call_method(value, "booleanValue", "()Z", &[])
                .map_err(|e| e.to_string())?
                .z()
                .map(Value::Bool)
                .map_err(|e| e.to_string());
        }
        for (class_name, method, signature) in [
            ("java/lang/Integer", "intValue", "()I"),
            ("java/lang/Long", "longValue", "()J"),
            ("java/lang/Double", "doubleValue", "()D"),
            ("java/lang/Float", "floatValue", "()F"),
        ] {
            let class = env.find_class(class_name).map_err(|e| e.to_string())?;
            if env
                .is_instance_of(value, class)
                .map_err(|e| e.to_string())?
            {
                let number = env
                    .call_method(value, method, signature, &[])
                    .map_err(|e| e.to_string())?;
                let number = match number {
                    JValueGen::Int(value) => value as f64,
                    JValueGen::Long(value) => value as f64,
                    JValueGen::Float(value) => value as f64,
                    JValueGen::Double(value) => value,
                    _ => 0.0,
                };
                return Ok(Value::Number(number));
            }
        }
        let callback_class = env
            .find_class("com/whl/quickjs/wrapper/JSCallFunction")
            .map_err(|e| e.to_string())?;
        if env
            .is_instance_of(value, callback_class)
            .map_err(|e| e.to_string())?
        {
            let id = env
                .call_method(value, "hashCode", "()I", &[])
                .map_err(|e| e.to_string())?
                .i()
                .unwrap_or(0);
            return self.callback_value(ctx, id);
        }
        let object_class = env
            .find_class("com/whl/quickjs/wrapper/JSObject")
            .map_err(|e| e.to_string())?;
        if env
            .is_instance_of(value, object_class)
            .map_err(|e| e.to_string())?
        {
            let pointer = env
                .call_method(value, "getPointer", "()J", &[])
                .map_err(|e| e.to_string())?
                .j()
                .unwrap_or(0);
            return self.get(pointer);
        }
        Err(format!("unsupported Java value: {value:?}"))
    }

    fn callback_value(&self, ctx: Option<&mut Context>, id: jint) -> Result<Value, String> {
        let bridge_ptr = self as *const Bridge;
        let callback = move |ctx: &mut Context, _this: Value, args: Vec<Value>| {
            let bridge = unsafe { &*bridge_ptr };
            bridge
                .call_java_callback(ctx, id, args)
                .map_err(|message| ctx.type_error(&message))
        };
        let value = match ctx {
            Some(ctx) => ctx.new_native_fn("__javaCallback", 0, Rc::new(callback)),
            None => self
                .context_ref()?
                .new_native_fn("__javaCallback", 0, Rc::new(callback)),
        };
        Ok(value)
    }

    fn call_java_callback(
        &self,
        ctx: &mut Context,
        id: jint,
        args: Vec<Value>,
    ) -> Result<Value, String> {
        let mut env = self.env()?;
        let class = env
            .find_class("java/lang/Object")
            .map_err(|e| e.to_string())?;
        let array = env
            .new_object_array(args.len() as i32, class, &JObject::null())
            .map_err(|e| e.to_string())?;
        self.callback_depth.set(self.callback_depth.get() + 1);
        let _guard = CallbackGuard(&self.callback_depth);
        let mut cleanup = CallbackCleanup {
            bridge: self,
            env_ptr: env.get_raw(),
            arguments: Vec::with_capacity(args.len()),
            result: None,
        };
        let object_class = env
            .find_class("com/whl/quickjs/wrapper/JSObject")
            .map_err(|e| e.to_string())?;
        for (index, value) in args.into_iter().enumerate() {
            let value = self.to_java(&mut env, value, None)?;
            env.set_object_array_element(&array, index as i32, &value)
                .map_err(|e| e.to_string())?;
            if !value.is_null()
                && env
                    .is_instance_of(&value, &object_class)
                    .map_err(|e| e.to_string())?
            {
                cleanup.arguments.push(value);
            }
        }
        let result = match env.call_method(
            self.java_context.as_obj(),
            "callFunctionBack",
            "(I[Ljava/lang/Object;)Ljava/lang/Object;",
            &[JValue::Int(id), JValue::Object(&array)],
        ) {
            Ok(result) => result,
            Err(error) => {
                let message = error.to_string();
                let _ = env.exception_clear();
                return Err(message);
            }
        };
        let result = result.l().map_err(|e| e.to_string())?;
        if !result.is_null()
            && env
                .is_instance_of(&result, &object_class)
                .map_err(|e| e.to_string())?
        {
            cleanup.result = Some(env.new_local_ref(&result).map_err(|e| e.to_string())?);
        }
        let value = self.from_java(&mut env, &result, Some(ctx))?;
        self.attach_detached(ctx, &value);
        Ok(value)
    }

    fn json_method(&self, name: &str) -> Result<Value, String> {
        let mut ctx = self.context_mut()?;
        let global = ctx.global.clone();
        let json = ops::get_prop(&mut ctx, &global, &PropKey::from_str("JSON"))
            .map_err(|error| format!("{error:?}"))?;
        let json = json
            .as_object()
            .ok_or_else(|| "JSON global is missing".to_string())?;
        ops::get_prop(&mut ctx, &json, &PropKey::from_str(name))
            .map_err(|error| format!("{error:?}"))
    }

    fn stringify(&self, value: Value) -> Result<String, String> {
        if self.in_callback() {
            return self.stringify_reentrant(&value);
        }
        let function = self.json_method("stringify")?;
        let mut ctx = self.context_mut()?;
        let global = ctx.global.clone();
        let result = ctx
            .call_value(function, Value::Object(global), vec![value])
            .map_err(|error| format!("{error:?}"))?;
        ops::to_string(&mut ctx, result)
            .map(|value| value.to_string_lossy())
            .map_err(|error| format!("{error:?}"))
    }

    fn stringify_reentrant(&self, value: &Value) -> Result<String, String> {
        fn quote(value: &str) -> String {
            let mut output = String::with_capacity(value.len() + 2);
            output.push('"');
            for ch in value.chars() {
                match ch {
                    '"' => output.push_str("\\\""),
                    '\\' => output.push_str("\\\\"),
                    '\u{08}' => output.push_str("\\b"),
                    '\u{0c}' => output.push_str("\\f"),
                    '\n' => output.push_str("\\n"),
                    '\r' => output.push_str("\\r"),
                    '\t' => output.push_str("\\t"),
                    ch if ch <= '\u{1f}' => output.push_str(&format!("\\u{:04x}", ch as u32)),
                    ch => output.push(ch),
                }
            }
            output.push('"');
            output
        }

        fn encode(
            bridge: &Bridge,
            value: &Value,
            seen: &mut HashSet<usize>,
        ) -> Result<Option<String>, String> {
            match value {
                Value::Undefined => Ok(None),
                Value::Null => Ok(Some("null".to_string())),
                Value::Bool(value) => Ok(Some(value.to_string())),
                Value::Number(value) => Ok(Some(if value.is_finite() {
                    quickjs::builtins::number::number_to_string(*value)
                } else {
                    "null".to_string()
                })),
                Value::String(value) => Ok(Some(quote(&value.to_string_lossy()))),
                Value::Symbol(_) => Ok(None),
                Value::Object(object) => {
                    let id = object_id(object);
                    if !seen.insert(id) {
                        return Err("Converting circular structure to JSON".to_string());
                    }
                    let encoded = if object.borrow().class == ClassTag::Function {
                        None
                    } else if object.borrow().class == ClassTag::Array {
                        let mut items = Vec::new();
                        if let Slots::ArrayElements(elements) = &object.borrow().slots {
                            for item in elements.borrow().iter() {
                                let item = item.clone().unwrap_or(Value::Undefined);
                                items.push(
                                    encode(bridge, &item, seen)?
                                        .unwrap_or_else(|| "null".to_string()),
                                );
                            }
                        }
                        Some(format!("[{}]", items.join(",")))
                    } else {
                        let mut items = Vec::new();
                        for (key, prop) in object.borrow().props.iter() {
                            let PropKey::Str(key) = key else { continue };
                            if !prop.enumerable || prop.is_accessor() {
                                continue;
                            }
                            if let Some(value) = encode(bridge, &prop.value, seen)? {
                                items.push(format!("{}:{}", quote(&key.to_string_lossy()), value));
                            }
                        }
                        Some(format!("{{{}}}", items.join(",")))
                    };
                    seen.remove(&id);
                    Ok(encoded)
                }
            }
        }

        encode(self, value, &mut HashSet::new())?
            .ok_or_else(|| "Value is not JSON serializable".to_string())
    }
}

fn bridge(id: jlong) -> Result<Rc<Bridge>, String> {
    BRIDGES
        .with(|bridges| bridges.borrow().get(&id).cloned())
        .ok_or_else(|| format!("invalid QuickJS context: {id}"))
}

fn throw(env: &mut JNIEnv, message: &str) {
    if let Ok(class) = env.find_class("com/whl/quickjs/wrapper/QuickJSException") {
        let _ = env.throw_new(class, message);
    }
}

fn js_error_string(ctx: &mut Context, error: Value) -> String {
    quickjs::builtins::console::format_value(ctx, error.clone(), true)
        .unwrap_or_else(|_| format!("{error:?}"))
}

fn ensure_module_success(ctx: &mut Context, name: &str) -> Result<(), String> {
    let error = {
        let promise = ctx
            .modules
            .get(name)
            .and_then(|record| record.promise.clone());
        promise
            .and_then(|promise| ctx.promise_state(&promise))
            .and_then(|result| result.err())
    };
    match error {
        Some(error) => Err(js_error_string(ctx, error)),
        None => Ok(()),
    }
}

fn guarded<T, F: FnOnce() -> Result<T, String>>(f: F) -> Result<T, String> {
    std::panic::catch_unwind(std::panic::AssertUnwindSafe(f))
        .unwrap_or_else(|_| Err("QuickJS native panic".to_string()))
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_createRuntime(
    _env: JNIEnv,
    _class: JClass,
) -> jlong {
    1
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_createContext(
    mut env: JNIEnv,
    this: JObject,
    _runtime: jlong,
) -> jlong {
    let result = guarded(|| {
        let bridge = Rc::new(Bridge::new(&env, this)?);
        let id = NEXT_HANDLE.fetch_add(1, Ordering::Relaxed);
        let weak = Rc::downgrade(&bridge);
        bridge
            .context_mut()?
            .set_module_loader(Rc::new(move |_ctx, name| {
                weak.upgrade()
                    .ok_or_else(|| "JS context is destroyed".to_string())?
                    .load_module(name)
            }));
        BRIDGES.with(|bridges| bridges.borrow_mut().insert(id, bridge));
        Ok(id)
    });
    match result {
        Ok(id) => id,
        Err(error) => {
            throw(&mut env, &error);
            0
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_destroyContext(
    mut env: JNIEnv,
    _this: JObject,
    context: jlong,
) {
    if let Ok(bridge) = bridge(context) {
        if bridge.in_callback() {
            throw(
                &mut env,
                "Cannot destroy a QuickJS context during a native callback",
            );
            return;
        }
    }
    BRIDGES.with(|bridges| bridges.borrow_mut().remove(&context));
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_isLiveObject(
    _env: JNIEnv,
    _this: JObject,
    _runtime: jlong,
    pointer: jlong,
) -> jboolean {
    BRIDGES.with(|bridges| {
        bridges
            .borrow()
            .values()
            .any(|bridge| bridge.get(pointer).is_ok())
    }) as jboolean
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_getGlobalObject(
    mut env: JNIEnv,
    _this: JObject,
    context: jlong,
) -> jobject {
    let result = guarded(|| {
        let bridge = bridge(context)?;
        let value = bridge.context_ref()?.global.clone();
        bridge.to_java(&mut env, Value::Object(value), None)
    });
    match result {
        Ok(value) => value.into_raw(),
        Err(error) => {
            throw(&mut env, &error);
            std::ptr::null_mut()
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_evaluate(
    mut env: JNIEnv,
    _this: JObject,
    context: jlong,
    source: JString,
    _file: JString,
) -> jobject {
    let result = guarded(|| {
        let source = env
            .get_string(&source)
            .map_err(|e| e.to_string())?
            .to_string_lossy()
            .into_owned();
        let bridge = bridge(context)?;
        let value = {
            let mut ctx = bridge.context_mut()?;
            let value = ctx.eval(&source).map_err(|error| format!("{error:?}"))?;
            ctx.run_jobs().map_err(|error| format!("{error:?}"))?;
            value
        };
        bridge.to_java(&mut env, value, None)
    });
    match result {
        Ok(value) => value.into_raw(),
        Err(error) => {
            throw(&mut env, &error);
            std::ptr::null_mut()
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_evaluateModule(
    mut env: JNIEnv,
    _this: JObject,
    context: jlong,
    source: JString,
    name: JString,
) -> jobject {
    let result = guarded(|| {
        let source = env
            .get_string(&source)
            .map_err(|e| e.to_string())?
            .to_string_lossy()
            .into_owned();
        let name = env
            .get_string(&name)
            .map_err(|e| e.to_string())?
            .to_string_lossy()
            .into_owned();
        let bridge = bridge(context)?;
        let value = {
            let mut ctx = bridge.context_mut()?;
            let value = ctx
                .load_named_module(&name, &source)
                .map_err(|error| js_error_string(&mut ctx, error))?;
            ctx.run_jobs()
                .map_err(|error| js_error_string(&mut ctx, error))?;
            ensure_module_success(&mut ctx, &name)?;
            value
        };
        bridge.to_java(&mut env, Value::Object(value), None)
    });
    match result {
        Ok(value) => value.into_raw(),
        Err(error) => {
            throw(&mut env, &error);
            std::ptr::null_mut()
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_getProperty(
    mut env: JNIEnv,
    _this: JObject,
    context: jlong,
    pointer: jlong,
    name: JString,
) -> jobject {
    let result = guarded(|| {
        let name = env
            .get_string(&name)
            .map_err(|e| e.to_string())?
            .to_string_lossy()
            .into_owned();
        let bridge = bridge(context)?;
        let object = bridge.object(pointer)?;
        let key = PropKey::from_str(&name);
        let value = if bridge.in_callback() {
            bridge.reentrant_get(&object, &key)?
        } else {
            let mut ctx = bridge.context_mut()?;
            ops::get_prop(&mut ctx, &object, &key).map_err(|error| format!("{error:?}"))?
        };
        bridge.to_java(&mut env, value, Some(pointer))
    });
    match result {
        Ok(value) => value.into_raw(),
        Err(error) => {
            throw(&mut env, &error);
            std::ptr::null_mut()
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_setProperty(
    mut env: JNIEnv,
    _this: JObject,
    context: jlong,
    pointer: jlong,
    name: JString,
    value: jobject,
) {
    let result = guarded(|| {
        let name = env
            .get_string(&name)
            .map_err(|e| e.to_string())?
            .to_string_lossy()
            .into_owned();
        let bridge = bridge(context)?;
        let object = bridge.object(pointer)?;
        let value_obj = unsafe { JObject::from_raw(value) };
        let value = bridge.from_java(&mut env, &value_obj, None)?;
        let key = PropKey::from_str(&name);
        if bridge.in_callback() {
            bridge.reentrant_set(&object, key, value)
        } else {
            let mut ctx = bridge.context_mut()?;
            ops::set_value(&mut ctx, Value::Object(object), key, value)
                .map_err(|error| format!("{error:?}"))
        }
    });
    if let Err(error) = result {
        throw(&mut env, &error);
    }
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_call(
    mut env: JNIEnv,
    _this: JObject,
    context: jlong,
    pointer: jlong,
    this_pointer: jlong,
    args: jobjectArray,
) -> jobject {
    let result = guarded(|| {
        let bridge = bridge(context)?;
        if bridge.in_callback() {
            return Err(
                "Calling a JS function during a native callback is not supported".to_string(),
            );
        }
        let function = bridge.get(pointer)?;
        let this = if this_pointer == 0 {
            Value::Object(bridge.context_ref()?.global.clone())
        } else {
            bridge.get(this_pointer)?
        };
        let args_obj = unsafe { JObjectArray::from_raw(args) };
        let len = env.get_array_length(&args_obj).map_err(|e| e.to_string())?;
        let mut values = Vec::with_capacity(len as usize);
        for index in 0..len {
            let value = env
                .get_object_array_element(&args_obj, index)
                .map_err(|e| e.to_string())?;
            values.push(bridge.from_java(&mut env, &value, None)?);
        }
        let value = {
            let mut ctx = bridge.context_mut()?;
            let value = ctx
                .call_value(function, this, values)
                .map_err(|error| format!("{error:?}"))?;
            ctx.run_jobs().map_err(|error| format!("{error:?}"))?;
            value
        };
        bridge.to_java(&mut env, value, None)
    });
    match result {
        Ok(value) => value.into_raw(),
        Err(error) => {
            throw(&mut env, &error);
            std::ptr::null_mut()
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_stringify(
    mut env: JNIEnv,
    _this: JObject,
    context: jlong,
    pointer: jlong,
) -> jstring {
    let result = guarded(|| {
        let bridge = bridge(context)?;
        bridge.stringify(bridge.get(pointer)?)
    });
    match result {
        Ok(value) => match env.new_string(value) {
            Ok(value) => value.into_raw(),
            Err(_) => std::ptr::null_mut(),
        },
        Err(error) => {
            throw(&mut env, &error);
            std::ptr::null_mut()
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_length(
    _env: JNIEnv,
    _this: JObject,
    context: jlong,
    pointer: jlong,
) -> jint {
    let result = guarded(|| {
        let bridge = bridge(context)?;
        let object = bridge.object(pointer)?;
        if bridge.in_callback() {
            let value = bridge.reentrant_get(&object, &PropKey::from_str("length"))?;
            return Ok(match value {
                Value::Number(value) => value as jint,
                Value::String(value) => value.to_string_lossy().parse::<i32>().unwrap_or(0),
                _ => 0,
            });
        }
        let mut ctx = bridge.context_mut()?;
        if object.borrow().class == ClassTag::Array {
            if let Slots::ArrayElements(elements) = &object.borrow().slots {
                return Ok(elements.borrow().len() as jint);
            }
        }
        let value = ops::get_prop(&mut ctx, &object, &PropKey::from_str("length"))
            .map_err(|error| format!("{error:?}"))?;
        ops::to_number(&mut ctx, value)
            .map(|value| value as jint)
            .map_err(|error| format!("{error:?}"))
    });
    result.unwrap_or(0)
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_get(
    mut env: JNIEnv,
    _this: JObject,
    context: jlong,
    pointer: jlong,
    index: jint,
) -> jobject {
    let result = guarded(|| {
        let bridge = bridge(context)?;
        let object = bridge.object(pointer)?;
        let key = PropKey::from_str(&index.to_string());
        let value = if bridge.in_callback() {
            bridge.reentrant_get(&object, &key)?
        } else {
            let mut ctx = bridge.context_mut()?;
            ops::get_prop(&mut ctx, &object, &key).map_err(|error| format!("{error:?}"))?
        };
        bridge.to_java(&mut env, value, None)
    });
    match result {
        Ok(value) => value.into_raw(),
        Err(error) => {
            throw(&mut env, &error);
            std::ptr::null_mut()
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_set(
    mut env: JNIEnv,
    _this: JObject,
    context: jlong,
    pointer: jlong,
    value: jobject,
    index: jint,
) {
    let result = guarded(|| {
        let bridge = bridge(context)?;
        let object = bridge.object(pointer)?;
        let value_obj = unsafe { JObject::from_raw(value) };
        let value = bridge.from_java(&mut env, &value_obj, None)?;
        let key = PropKey::from_str(&index.to_string());
        if bridge.in_callback() {
            return bridge.reentrant_set(&object, key, value);
        }
        let mut ctx = bridge.context_mut()?;
        if object.borrow().class == ClassTag::Array {
            let mut object_ref = object.borrow_mut();
            let length = if let Slots::ArrayElements(elements) = &mut object_ref.slots {
                let mut elements = elements.borrow_mut();
                if index >= 0 {
                    let index = index as usize;
                    if elements.len() <= index {
                        elements.resize(index + 1, None);
                    }
                    elements[index] = Some(value);
                }
                elements.len()
            } else {
                return ops::set_value(&mut ctx, Value::Object(object.clone()), key, value)
                    .map(|_| ())
                    .map_err(|error| format!("{error:?}"));
            };
            object_ref.props.set(
                PropKey::from_str("length"),
                Prop::data(Value::int(length as i64), true, false, false),
            );
            return Ok(());
        }
        ops::set_value(&mut ctx, Value::Object(object), key, value)
            .map_err(|error| format!("{error:?}"))
    });
    if let Err(error) = result {
        throw(&mut env, &error);
    }
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_freeValue(
    _env: JNIEnv,
    _this: JObject,
    context: jlong,
    pointer: jlong,
) {
    if let Ok(bridge) = bridge(context) {
        let _ = bridge.free(pointer);
    }
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_dupValue(
    _env: JNIEnv,
    _this: JObject,
    context: jlong,
    pointer: jlong,
) {
    if let Ok(bridge) = bridge(context) {
        let _ = bridge.dup(pointer);
    }
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_freeDupValue(
    _env: JNIEnv,
    _this: JObject,
    context: jlong,
    pointer: jlong,
) {
    if let Ok(bridge) = bridge(context) {
        let _ = bridge.free(pointer);
    }
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_hold(
    _env: JNIEnv,
    _this: JObject,
    context: jlong,
    pointer: jlong,
) {
    if let Ok(bridge) = bridge(context) {
        let _ = bridge.dup(pointer);
    }
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_parseJSON(
    mut env: JNIEnv,
    _this: JObject,
    context: jlong,
    source: JString,
) -> jobject {
    let result = guarded(|| {
        let source = env
            .get_string(&source)
            .map_err(|e| e.to_string())?
            .to_string_lossy()
            .into_owned();
        let bridge = bridge(context)?;
        if bridge.in_callback() {
            let value = match source.trim() {
                "{}" => bridge.detached(ClassTag::Object),
                "[]" => bridge.detached(ClassTag::Array),
                _ => return Err(
                    "Only empty JSON objects and arrays can be created during a native callback"
                        .to_string(),
                ),
            };
            return bridge.to_java(&mut env, value, None);
        }
        let function = bridge.json_method("parse")?;
        let value = {
            let mut ctx = bridge.context_mut()?;
            let global = ctx.global.clone();
            ctx.call_value(function, Value::Object(global), vec![Value::str(&source)])
                .map_err(|error| format!("{error:?}"))?
        };
        match value {
            Value::Object(_) => bridge.to_java(&mut env, value, None),
            _ => Err("JSON did not produce an object".to_string()),
        }
    });
    match result {
        Ok(value) => value.into_raw(),
        Err(error) => {
            throw(&mut env, &error);
            std::ptr::null_mut()
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_compile(
    mut env: JNIEnv,
    _this: JObject,
    _context: jlong,
    source: JString,
    file: JString,
    module: jboolean,
) -> jbyteArray {
    let result = guarded(|| {
        let source = env
            .get_string(&source)
            .map_err(|e| e.to_string())?
            .to_string_lossy()
            .into_owned();
        let file = env
            .get_string(&file)
            .map_err(|e| e.to_string())?
            .to_string_lossy()
            .into_owned();
        let file_bytes = file.as_bytes();
        let mut output = Vec::with_capacity(6 + file_bytes.len() + source.len());
        output.push(1);
        output.push(if module != 0 { 1 } else { 0 });
        output.extend_from_slice(&(file_bytes.len() as u32).to_be_bytes());
        output.extend_from_slice(file_bytes);
        output.extend_from_slice(source.as_bytes());
        Ok(output)
    });
    match result {
        Ok(value) => match env.byte_array_from_slice(&value) {
            Ok(value) => value.into_raw(),
            Err(_) => std::ptr::null_mut(),
        },
        Err(error) => {
            throw(&mut env, &error);
            std::ptr::null_mut()
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_execute(
    mut env: JNIEnv,
    _this: JObject,
    context: jlong,
    bytecode: jbyteArray,
) -> jobject {
    let result = guarded(|| {
        let bridge = bridge(context)?;
        let bytes = env
            .convert_byte_array(unsafe { jni::objects::JByteArray::from_raw(bytecode) })
            .map_err(|e| e.to_string())?;
        let (is_module, name, source) = if bytes.first() == Some(&1) && bytes.len() >= 6 {
            let name_length = u32::from_be_bytes([bytes[2], bytes[3], bytes[4], bytes[5]]) as usize;
            if 6 + name_length > bytes.len() {
                return Err("invalid compiled QuickJS payload".to_string());
            }
            let name = String::from_utf8_lossy(&bytes[6..6 + name_length]).into_owned();
            let source = String::from_utf8_lossy(&bytes[6 + name_length..]).into_owned();
            (bytes[1] != 0, name, source)
        } else {
            (
                false,
                String::new(),
                String::from_utf8_lossy(&bytes).into_owned(),
            )
        };
        let value = {
            let mut ctx = bridge.context_mut()?;
            if is_module {
                let namespace = ctx
                    .load_named_module(&name, &source)
                    .map_err(|error| js_error_string(&mut ctx, error))?;
                ctx.run_jobs()
                    .map_err(|error| js_error_string(&mut ctx, error))?;
                ensure_module_success(&mut ctx, &name)?;
                Value::Object(namespace)
            } else {
                let value = ctx
                    .eval(&source)
                    .map_err(|error| js_error_string(&mut ctx, error))?;
                ctx.run_jobs()
                    .map_err(|error| js_error_string(&mut ctx, error))?;
                value
            }
        };
        bridge.to_java(&mut env, value, None)
    });
    match result {
        Ok(value) => value.into_raw(),
        Err(error) => {
            throw(&mut env, &error);
            std::ptr::null_mut()
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_getOwnPropertyNames(
    mut env: JNIEnv,
    _this: JObject,
    context: jlong,
    pointer: jlong,
) -> jobject {
    let result = guarded(|| {
        let bridge = bridge(context)?;
        let object = bridge.object(pointer)?;
        let keys = {
            let mut ctx = bridge.context_mut()?;
            ops::own_keys(&mut ctx, &object).map_err(|error| format!("{error:?}"))?
        };
        let values = keys
            .into_iter()
            .map(|key| Value::str(&key.to_js_string().to_string_lossy()))
            .collect();
        let array = bridge.context_ref()?.new_array(values);
        bridge.to_java(&mut env, Value::Object(array), None)
    });
    match result {
        Ok(value) => value.into_raw(),
        Err(error) => {
            throw(&mut env, &error);
            std::ptr::null_mut()
        }
    }
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_setMaxStackSize(
    _env: JNIEnv,
    _this: JObject,
    _runtime: jlong,
    _size: jint,
) {
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_runGC(
    _env: JNIEnv,
    _this: JObject,
    _runtime: jlong,
) {
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_setMemoryLimit(
    _env: JNIEnv,
    _this: JObject,
    _runtime: jlong,
    _limit: jint,
) {
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_dumpMemoryUsage(
    _env: JNIEnv,
    _this: JObject,
    _runtime: jlong,
    _path: JString,
) {
}

#[no_mangle]
pub extern "system" fn Java_com_whl_quickjs_wrapper_QuickJSContext_dumpObjects(
    _env: JNIEnv,
    _this: JObject,
    _runtime: jlong,
    _path: JString,
) {
}

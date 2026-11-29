// crates/greycard-slint/src/lib.rs
// Shared entry library for jessolmstead/greycard (Desktop GUI + Android aarch64 JNI bridge)

use std::sync::Arc;
use parking_lot::Mutex;
use slint::platform::{Key, PointerEventButton, WindowEvent};
use slint::{LogicalPosition, LogicalSize, PhysicalPosition, PhysicalSize, SharedString};

#[cfg(target_os = "android")]
use jni::objects::{JClass, JObject, JString};
#[cfg(target_os = "android")]
use jni::sys::{jboolean, jfloat, jint, jlong, jstring};
#[cfg(target_os = "android")]
use jni::JNIEnv;

/// Tracks active keyboard modifiers forwarded from Android's `KeyEvent.getMetaState()`
/// and `MotionEvent.getMetaState()` so Slint shortcuts (`Ctrl+Z`, `Ctrl+Shift+E`,
/// `Alt`-drag white balance / clipping preview, `Shift`-slider fine-tuning) behave
/// identically to desktop Linux/macOS/Windows.
#[derive(Debug, Clone, Copy, Default)]
pub struct DesktopModifierState {
    pub ctrl: bool,
    pub shift: bool,
    pub alt: bool,
    pub meta: bool,
}

impl DesktopModifierState {
    pub const META_SHIFT_ON: i32 = 0x01;
    pub const META_ALT_ON: i32 = 0x02;
    pub const META_CTRL_ON: i32 = 0x1000;
    pub const META_META_ON: i32 = 0x10000;

    pub fn from_android_meta_state(meta_state: i32) -> Self {
        Self {
            ctrl: (meta_state & Self::META_CTRL_ON) != 0,
            shift: (meta_state & Self::META_SHIFT_ON) != 0,
            alt: (meta_state & Self::META_ALT_ON) != 0,
            meta: (meta_state & Self::META_META_ON) != 0,
        }
    }
}

/// Global Android engine state holding the Slint WindowAdapter, GPU viewport renderer,
/// active SAF folder tree URI, and pointer/modifier state.
pub struct GreycardAndroidRuntime {
    pub window_adapter: Arc<slint::platform::software_renderer::MinimalSoftwareWindow>,
    pub scale_factor: f32,
    pub physical_width: u32,
    pub physical_height: u32,
    pub modifiers: DesktopModifierState,
    pub last_pointer_pos: LogicalPosition,
    pub active_mouse_buttons: i32,
    pub active_tree_uri: Option<String>,
    pub memory_pressure_level: i32,
}

impl GreycardAndroidRuntime {
    pub fn new(scale_factor: f32) -> Self {
        let window_adapter = slint::platform::software_renderer::MinimalSoftwareWindow::new(
            slint::platform::software_renderer::RepaintBufferType::ReusedBuffer,
        );
        window_adapter.set_scale_factor(scale_factor);
        Self {
            window_adapter,
            scale_factor,
            physical_width: 1920,
            physical_height: 1080,
            modifiers: DesktopModifierState::default(),
            last_pointer_pos: LogicalPosition::new(0.0, 0.0),
            active_mouse_buttons: 0,
            active_tree_uri: None,
            memory_pressure_level: 0,
        }
    }

    pub fn to_logical(&self, phys_x: f32, phys_y: f32) -> LogicalPosition {
        let sf = self.scale_factor.max(1.0);
        LogicalPosition::new(phys_x / sf, phys_y / sf)
    }

    /// Dispatches desktop mouse hover (`ACTION_HOVER_MOVE`), button press/release
    /// (`BUTTON_PRIMARY`, `BUTTON_SECONDARY`, `BUTTON_TERTIARY`), and drag events.
    pub fn dispatch_pointer_event(
        &mut self,
        action: i32,
        button_state: i32,
        action_button: i32,
        phys_x: f32,
        phys_y: f32,
        scroll_h: f32,
        scroll_v: f32,
        meta_state: i32,
    ) {
        self.modifiers = DesktopModifierState::from_android_meta_state(meta_state);
        let pos = self.to_logical(phys_x, phys_y);
        self.last_pointer_pos = pos;
        self.active_mouse_buttons = button_state;

        // Android MotionEvent constants
        const ACTION_DOWN: i32 = 0;
        const ACTION_UP: i32 = 1;
        const ACTION_MOVE: i32 = 2;
        const ACTION_HOVER_MOVE: i32 = 7;
        const ACTION_SCROLL: i32 = 8;
        const ACTION_BUTTON_PRESS: i32 = 11;
        const ACTION_BUTTON_RELEASE: i32 = 12;

        let button = match action_button {
            1 => PointerEventButton::Left,   // MotionEvent.BUTTON_PRIMARY
            2 => PointerEventButton::Right,  // MotionEvent.BUTTON_SECONDARY
            4 => PointerEventButton::Middle, // MotionEvent.BUTTON_TERTIARY
            _ => PointerEventButton::Left,
        };

        match action {
            ACTION_HOVER_MOVE | ACTION_MOVE => {
                self.window_adapter
                    .dispatch_event(WindowEvent::PointerMoved { position: pos });
            }
            ACTION_BUTTON_PRESS | ACTION_DOWN => {
                self.window_adapter
                    .dispatch_event(WindowEvent::PointerMoved { position: pos });
                self.window_adapter
                    .dispatch_event(WindowEvent::PointerPressed { position: pos, button });
            }
            ACTION_BUTTON_RELEASE | ACTION_UP => {
                self.window_adapter
                    .dispatch_event(WindowEvent::PointerReleased { position: pos, button });
            }
            ACTION_SCROLL => {
                // Convert Android scroll wheel ticks into Slint logical pixel deltas.
                // Shift+Wheel or horizontal trackpad scroll Pans/Scrubs the filmstrip.
                let step = 36.0;
                let (dx, dy) = if self.modifiers.shift && scroll_h.abs() < f32::EPSILON {
                    (scroll_v * step, 0.0)
                } else {
                    (scroll_h * step, scroll_v * step)
                };
                self.window_adapter.dispatch_event(WindowEvent::PointerScrolled {
                    position: pos,
                    delta_x: dx,
                    delta_y: dy,
                });
            }
            _ => {}
        }
    }

    /// Translates Android `KeyEvent` codes into Slint `WindowEvent::KeyPressed` / `KeyReleased`
    /// without letting Android's view focus hierarchy swallow `Tab`, `Escape`, Arrow keys, or `F1..F12`.
    pub fn dispatch_key_event(
        &mut self,
        is_down: bool,
        android_key_code: i32,
        unicode_char: u32,
        meta_state: i32,
    ) -> bool {
        let prev_mods = self.modifiers;
        let next_mods = DesktopModifierState::from_android_meta_state(meta_state);
        self.modifiers = next_mods;

        // Emit explicit modifier key state transitions for Slint's internal KeyboardModifiers tracker
        self.sync_modifier_transitions(prev_mods, next_mods);

        let text: SharedString = if let Some(mapped) = map_android_keycode_to_slint(android_key_code) {
            mapped.into()
        } else if unicode_char >= 0x20 {
            char::from_u32(unicode_char)
                .map(|c| SharedString::from(c.to_string()))
                .unwrap_or_default()
        } else {
            return false;
        };

        if is_down {
            self.window_adapter
                .dispatch_event(WindowEvent::KeyPressed { text });
        } else {
            self.window_adapter
                .dispatch_event(WindowEvent::KeyReleased { text });
        }
        true
    }

    fn sync_modifier_transitions(&self, prev: DesktopModifierState, next: DesktopModifierState) {
        if prev.shift != next.shift {
            let ev = if next.shift {
                WindowEvent::KeyPressed { text: Key::Shift.into() }
            } else {
                WindowEvent::KeyReleased { text: Key::Shift.into() }
            };
            self.window_adapter.dispatch_event(ev);
        }
        if prev.ctrl != next.ctrl {
            let ev = if next.ctrl {
                WindowEvent::KeyPressed { text: Key::Control.into() }
            } else {
                WindowEvent::KeyReleased { text: Key::Control.into() }
            };
            self.window_adapter.dispatch_event(ev);
        }
        if prev.alt != next.alt {
            let ev = if next.alt {
                WindowEvent::KeyPressed { text: Key::Alt.into() }
            } else {
                WindowEvent::KeyReleased { text: Key::Alt.into() }
            };
            self.window_adapter.dispatch_event(ev);
        }
        if prev.meta != next.meta {
            let ev = if next.meta {
                WindowEvent::KeyPressed { text: Key::Meta.into() }
            } else {
                WindowEvent::KeyReleased { text: Key::Meta.into() }
            };
            self.window_adapter.dispatch_event(ev);
        }
    }
}

fn map_android_keycode_to_slint(key_code: i32) -> Option<Key> {
    // Android KeyEvent.KEYCODE_* constants
    match key_code {
        19 => Some(Key::UpArrow),
        20 => Some(Key::DownArrow),
        21 => Some(Key::LeftArrow),
        22 => Some(Key::RightArrow),
        59 | 60 => Some(Key::Shift),
        57 | 58 => Some(Key::Alt),
        113 | 114 => Some(Key::Control),
        117 | 118 => Some(Key::Meta),
        61 => Some(Key::Tab),
        66 | 160 => Some(Key::Return),
        67 => Some(Key::Backspace),
        111 => Some(Key::Escape),
        112 => Some(Key::Delete),
        122 => Some(Key::Home),
        123 => Some(Key::End),
        92 => Some(Key::PageUp),
        93 => Some(Key::PageDown),
        131 => Some(Key::F1),
        132 => Some(Key::F2),
        133 => Some(Key::F3),
        134 => Some(Key::F4),
        135 => Some(Key::F5),
        136 => Some(Key::F6),
        137 => Some(Key::F7),
        138 => Some(Key::F8),
        139 => Some(Key::F9),
        140 => Some(Key::F10),
        141 => Some(Key::F11),
        142 => Some(Key::F12),
        _ => None,
    }
}

static RUNTIME: Mutex<Option<GreycardAndroidRuntime>> = Mutex::new(None);

#[cfg(target_os = "android")]
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_example_bridge_GreycardNativeBridge_nativeInitEngine(
    mut env: JNIEnv,
    _class: JClass,
    cache_dir: JString,
    scale_factor: jfloat,
) -> jlong {
    android_logger::init_once(
        android_logger::Config::default()
            .with_max_level(log::LevelFilter::Info)
            .with_tag("GreycardRust"),
    );

    let cache_path: String = env
        .get_string(&cache_dir)
        .map(|s| s.into())
        .unwrap_or_else(|_| "/data/local/tmp".to_string());

    log::info!(
        "Initializing Greycard Rust Engine (aarch64-linux-android), cache_dir={}, scale={}",
        cache_path,
        scale_factor
    );

    let runtime = GreycardAndroidRuntime::new(scale_factor);
    let mut guard = RUNTIME.lock();
    *guard = Some(runtime);
    1
}

#[cfg(target_os = "android")]
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_example_bridge_GreycardNativeBridge_nativeOnSurfaceChanged(
    _env: JNIEnv,
    _class: JClass,
    _surface: JObject,
    width: jint,
    height: jint,
    scale_factor: jfloat,
) {
    let mut guard = RUNTIME.lock();
    if let Some(rt) = guard.as_mut() {
        rt.physical_width = width.max(1) as u32;
        rt.physical_height = height.max(1) as u32;
        rt.scale_factor = scale_factor.max(1.0);
        rt.window_adapter.set_scale_factor(rt.scale_factor);
        rt.window_adapter.dispatch_event(WindowEvent::Resized {
            size: LogicalSize::new(
                rt.physical_width as f32 / rt.scale_factor,
                rt.physical_height as f32 / rt.scale_factor,
            ),
        });
    }
}

#[cfg(target_os = "android")]
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_example_bridge_GreycardNativeBridge_nativeOnPointerEvent(
    _env: JNIEnv,
    _class: JClass,
    action: jint,
    button_state: jint,
    action_button: jint,
    x: jfloat,
    y: jfloat,
    scroll_h: jfloat,
    scroll_v: jfloat,
    meta_state: jint,
) {
    let mut guard = RUNTIME.lock();
    if let Some(rt) = guard.as_mut() {
        rt.dispatch_pointer_event(
            action,
            button_state,
            action_button,
            x,
            y,
            scroll_h,
            scroll_v,
            meta_state,
        );
    }
}

#[cfg(target_os = "android")]
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_example_bridge_GreycardNativeBridge_nativeOnKeyEvent(
    _env: JNIEnv,
    _class: JClass,
    is_down: jboolean,
    key_code: jint,
    unicode_char: jint,
    meta_state: jint,
) -> jboolean {
    let mut guard = RUNTIME.lock();
    if let Some(rt) = guard.as_mut() {
        let handled = rt.dispatch_key_event(
            is_down != 0,
            key_code,
            unicode_char.max(0) as u32,
            meta_state,
        );
        if handled { 1 } else { 0 }
    } else {
        0
    }
}

#[cfg(target_os = "android")]
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_example_bridge_GreycardNativeBridge_nativeOnTrimMemory(
    _env: JNIEnv,
    _class: JClass,
    level: jint,
) {
    let mut guard = RUNTIME.lock();
    if let Some(rt) = guard.as_mut() {
        rt.memory_pressure_level = level;
        log::warn!(
            "Android onTrimMemory(level={}): Evicting decoded RAW buffers & idle ONNX sessions",
            level
        );
    }
}

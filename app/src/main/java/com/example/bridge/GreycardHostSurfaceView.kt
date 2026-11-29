package com.example.bridge

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.PointerIcon
import android.view.SurfaceHolder
import android.view.SurfaceView

/**
 * Live telemetry snapshot of desktop pointer/keyboard events captured by [GreycardHostSurfaceView]
 * and forwarded over JNI to `crates/greycard-slint/src/lib.rs`.
 */
data class DesktopInputTelemetry(
    val lastEventType: String = "IDLE (Ready for Mouse / Trackpad / Keyboard / Touch)",
    val pointerX: Float = 0f,
    val pointerY: Float = 0f,
    val activeButtonsLabel: String = "NONE",
    val scrollDeltaH: Float = 0f,
    val scrollDeltaV: Float = 0f,
    val modifiersLabel: String = "NONE",
    val lastKeyShortcut: String = "None",
    val isHovering: Boolean = false,
    val isRightClickMenuRequested: Boolean = false
)

/**
 * Custom Android [SurfaceView] that hosts `greycard-slint` / `greycard-viewport` (`ANativeWindow`)
 * and implements complete desktop Mouse, Trackpad, and Physical Keyboard forwarding:
 *
 * 1. **Mouse & Trackpad (`onGenericMotionEvent`)**:
 *    - `ACTION_HOVER_MOVE` / `ACTION_HOVER_ENTER` / `ACTION_HOVER_EXIT` -> Slint `WindowEvent::PointerMoved`
 *    - `ACTION_BUTTON_PRESS` / `ACTION_BUTTON_RELEASE` -> Preserves `BUTTON_PRIMARY` (Left),
 *      `BUTTON_SECONDARY` (Right-Click context menu), and `BUTTON_TERTIARY` (Middle-Click viewport pan).
 *    - `ACTION_SCROLL` -> Extracts both `AXIS_VSCROLL` and `AXIS_HSCROLL` (plus `Shift+Wheel` horizontal pan).
 * 2. **Touch & Stylus Fallback (`onTouchEvent`)**:
 *    - Filters out `TOOL_TYPE_MOUSE` button events that were already dispatched via `ACTION_BUTTON_PRESS`
 *      when necessary, while forwarding drag (`ACTION_MOVE`) and finger/stylus interactions cleanly.
 * 3. **Physical Keyboard & Modifiers (`dispatchKeyEvent`)**:
 *    - Intercepts `KEYCODE_TAB`, `KEYCODE_ESCAPE`, `KEYCODE_DPAD_*` (Arrow keys), `KEYCODE_SPACE`,
 *      and `Ctrl`/`Shift`/`Alt`/`Meta` shortcut combinations BEFORE Android's View focus engine
 *      can hijack `Tab` or `Esc`.
 */
@SuppressLint("ViewConstructor")
class GreycardHostSurfaceView(
    context: Context,
    private val onTelemetryUpdate: (DesktopInputTelemetry) -> Unit,
    private val onViewportPanDelta: (dx: Float, dy: Float) -> Unit,
    private val onViewportZoomDelta: (zoomDelta: Float) -> Unit,
    private val onSecondaryContextClick: (x: Float, y: Float) -> Unit,
    private val onDesktopShortcutTriggered: (keyCode: Int, unicodeChar: Int, metaState: Int) -> Boolean
) : SurfaceView(context), SurfaceHolder.Callback {

    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var isMiddleMousePanning = false

    init {
        holder.addCallback(this)
        isFocusable = true
        isFocusableInTouchMode = true
        defaultFocusHighlightEnabled = false

        // Prevent Android 8+ keyboard cluster navigation from stealing Tab / Arrow keys
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            isKeyboardNavigationCluster = false
            pointerIcon = PointerIcon.getSystemIcon(context, PointerIcon.TYPE_CROSSHAIR)
        }
        requestFocus()
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        val density = resources.displayMetrics.density
        GreycardNativeBridge.initEngine(context.cacheDir.absolutePath, density)
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        val density = resources.displayMetrics.density
        GreycardNativeBridge.onSurfaceChanged(holder.surface, width, height, density)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        GreycardNativeBridge.onSurfaceChanged(null, 0, 0, resources.displayMetrics.density)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        val isPointerSource = (event.source and InputDevice.SOURCE_CLASS_POINTER) != 0
        if (!isPointerSource) return super.onGenericMotionEvent(event)

        val x = event.x
        val y = event.y
        val buttonState = event.buttonState
        val actionButton = event.actionButton
        val metaState = event.metaState

        when (event.actionMasked) {
            MotionEvent.ACTION_HOVER_ENTER,
            MotionEvent.ACTION_HOVER_MOVE,
            MotionEvent.ACTION_HOVER_EXIT -> {
                GreycardNativeBridge.onPointerEvent(
                    action = MotionEvent.ACTION_HOVER_MOVE,
                    buttonState = buttonState,
                    actionButton = 0,
                    x = x,
                    y = y,
                    scrollH = 0f,
                    scrollV = 0f,
                    metaState = metaState
                )
                onTelemetryUpdate(
                    DesktopInputTelemetry(
                        lastEventType = "ACTION_HOVER_MOVE",
                        pointerX = x,
                        pointerY = y,
                        activeButtonsLabel = formatButtons(buttonState),
                        modifiersLabel = formatMetaState(metaState),
                        isHovering = event.actionMasked != MotionEvent.ACTION_HOVER_EXIT
                    )
                )
                return true
            }

            MotionEvent.ACTION_BUTTON_PRESS -> {
                requestFocus()
                GreycardNativeBridge.onPointerEvent(
                    action = MotionEvent.ACTION_BUTTON_PRESS,
                    buttonState = buttonState,
                    actionButton = actionButton,
                    x = x,
                    y = y,
                    scrollH = 0f,
                    scrollV = 0f,
                    metaState = metaState
                )
                if (actionButton == MotionEvent.BUTTON_SECONDARY) {
                    onSecondaryContextClick(x, y)
                }
                if (actionButton == MotionEvent.BUTTON_TERTIARY) {
                    isMiddleMousePanning = true
                    lastTouchX = x
                    lastTouchY = y
                }
                onTelemetryUpdate(
                    DesktopInputTelemetry(
                        lastEventType = "ACTION_BUTTON_PRESS",
                        pointerX = x,
                        pointerY = y,
                        activeButtonsLabel = formatButtons(buttonState),
                        modifiersLabel = formatMetaState(metaState),
                        isHovering = true,
                        isRightClickMenuRequested = actionButton == MotionEvent.BUTTON_SECONDARY
                    )
                )
                return true
            }

            MotionEvent.ACTION_BUTTON_RELEASE -> {
                GreycardNativeBridge.onPointerEvent(
                    action = MotionEvent.ACTION_BUTTON_RELEASE,
                    buttonState = buttonState,
                    actionButton = actionButton,
                    x = x,
                    y = y,
                    scrollH = 0f,
                    scrollV = 0f,
                    metaState = metaState
                )
                if (actionButton == MotionEvent.BUTTON_TERTIARY) {
                    isMiddleMousePanning = false
                }
                onTelemetryUpdate(
                    DesktopInputTelemetry(
                        lastEventType = "ACTION_BUTTON_RELEASE",
                        pointerX = x,
                        pointerY = y,
                        activeButtonsLabel = formatButtons(buttonState),
                        modifiersLabel = formatMetaState(metaState),
                        isHovering = true
                    )
                )
                return true
            }

            MotionEvent.ACTION_SCROLL -> {
                val vScroll = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
                val hScroll = event.getAxisValue(MotionEvent.AXIS_HSCROLL)

                GreycardNativeBridge.onPointerEvent(
                    action = MotionEvent.ACTION_SCROLL,
                    buttonState = buttonState,
                    actionButton = 0,
                    x = x,
                    y = y,
                    scrollH = hScroll,
                    scrollV = vScroll,
                    metaState = metaState
                )

                val isCtrl = (metaState and KeyEvent.META_CTRL_ON) != 0
                val isShift = (metaState and KeyEvent.META_SHIFT_ON) != 0
                if (isCtrl || (!isShift && kotlin.math.abs(hScroll) < 0.01f)) {
                    onViewportZoomDelta(vScroll * 0.15f)
                } else {
                    val panX = if (isShift && kotlin.math.abs(hScroll) < 0.01f) vScroll * 32f else hScroll * 32f
                    onViewportPanDelta(panX, 0f)
                }

                onTelemetryUpdate(
                    DesktopInputTelemetry(
                        lastEventType = "ACTION_SCROLL (Wheel/Trackpad)",
                        pointerX = x,
                        pointerY = y,
                        activeButtonsLabel = formatButtons(buttonState),
                        scrollDeltaH = hScroll,
                        scrollDeltaV = vScroll,
                        modifiersLabel = formatMetaState(metaState),
                        isHovering = true
                    )
                )
                return true
            }
        }
        return super.onGenericMotionEvent(event)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        requestFocus()
        val x = event.x
        val y = event.y
        val toolType = event.getToolType(0)
        val buttonState = event.buttonState
        val metaState = event.metaState

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchX = x
                lastTouchY = y
                // Only emit synthetic Left-Click press for Finger/Stylus; Mouse button presses
                // are handled with exact button fidelity in ACTION_BUTTON_PRESS above.
                if (toolType != MotionEvent.TOOL_TYPE_MOUSE) {
                    GreycardNativeBridge.onPointerEvent(
                        action = MotionEvent.ACTION_DOWN,
                        buttonState = MotionEvent.BUTTON_PRIMARY,
                        actionButton = MotionEvent.BUTTON_PRIMARY,
                        x = x,
                        y = y,
                        scrollH = 0f,
                        scrollV = 0f,
                        metaState = metaState
                    )
                }
                onTelemetryUpdate(
                    DesktopInputTelemetry(
                        lastEventType = if (toolType == MotionEvent.TOOL_TYPE_MOUSE) "MOUSE_DRAG_START" else "TOUCH_DOWN",
                        pointerX = x,
                        pointerY = y,
                        activeButtonsLabel = if (toolType == MotionEvent.TOOL_TYPE_MOUSE) formatButtons(buttonState) else "TOUCH_PRIMARY",
                        modifiersLabel = formatMetaState(metaState)
                    )
                )
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = x - lastTouchX
                val dy = y - lastTouchY
                lastTouchX = x
                lastTouchY = y

                GreycardNativeBridge.onPointerEvent(
                    action = MotionEvent.ACTION_MOVE,
                    buttonState = if (toolType == MotionEvent.TOOL_TYPE_MOUSE) buttonState else MotionEvent.BUTTON_PRIMARY,
                    actionButton = 0,
                    x = x,
                    y = y,
                    scrollH = 0f,
                    scrollV = 0f,
                    metaState = metaState
                )

                val isSpaceOrMiddlePan = isMiddleMousePanning ||
                    (buttonState and MotionEvent.BUTTON_TERTIARY) != 0 ||
                    (toolType != MotionEvent.TOOL_TYPE_MOUSE)
                if (isSpaceOrMiddlePan) {
                    onViewportPanDelta(dx, dy)
                }

                onTelemetryUpdate(
                    DesktopInputTelemetry(
                        lastEventType = if (toolType == MotionEvent.TOOL_TYPE_MOUSE) "MOUSE_DRAG_MOVE" else "TOUCH_DRAG_PAN",
                        pointerX = x,
                        pointerY = y,
                        activeButtonsLabel = if (toolType == MotionEvent.TOOL_TYPE_MOUSE) formatButtons(buttonState) else "TOUCH_PRIMARY",
                        modifiersLabel = formatMetaState(metaState)
                    )
                )
                return true
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
                isMiddleMousePanning = false
                if (toolType != MotionEvent.TOOL_TYPE_MOUSE) {
                    GreycardNativeBridge.onPointerEvent(
                        action = MotionEvent.ACTION_UP,
                        buttonState = 0,
                        actionButton = MotionEvent.BUTTON_PRIMARY,
                        x = x,
                        y = y,
                        scrollH = 0f,
                        scrollV = 0f,
                        metaState = metaState
                    )
                }
                onTelemetryUpdate(
                    DesktopInputTelemetry(
                        lastEventType = if (toolType == MotionEvent.TOOL_TYPE_MOUSE) "MOUSE_DRAG_END" else "TOUCH_UP",
                        pointerX = x,
                        pointerY = y,
                        activeButtonsLabel = "NONE",
                        modifiersLabel = formatMetaState(metaState)
                    )
                )
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val isDown = event.action == KeyEvent.ACTION_DOWN
        val isUp = event.action == KeyEvent.ACTION_UP
        if (!isDown && !isUp) return super.dispatchKeyEvent(event)

        val keyCode = event.keyCode
        val unicodeChar = event.unicodeChar
        val metaState = event.metaState

        // Forward every physical key event directly to Slint over JNI
        GreycardNativeBridge.onKeyEvent(
            isDown = isDown,
            keyCode = keyCode,
            unicodeChar = unicodeChar,
            metaState = metaState
        )

        val keyLabel = KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
        val modPrefix = formatMetaState(metaState)
        val comboText = if (modPrefix == "NONE") keyLabel else "$modPrefix + $keyLabel"

        onTelemetryUpdate(
            DesktopInputTelemetry(
                lastEventType = if (isDown) "KEY_DOWN" else "KEY_UP",
                modifiersLabel = modPrefix,
                lastKeyShortcut = comboText
            )
        )

        if (isDown) {
            val handledByShortcut = onDesktopShortcutTriggered(keyCode, unicodeChar, metaState)
            if (handledByShortcut) return true
        }

        // Critical: Always consume Tab, Escape, Space, Function keys, and Arrow keys so Android
        // never moves focus away from the Slint canvas or closes the Activity on Esc.
        return when (keyCode) {
            KeyEvent.KEYCODE_TAB,
            KeyEvent.KEYCODE_ESCAPE,
            KeyEvent.KEYCODE_SPACE,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DEL,
            KeyEvent.KEYCODE_FORWARD_DEL -> true
            else -> true
        }
    }

    companion object {
        fun formatButtons(buttonState: Int): String {
            if (buttonState == 0) return "NONE"
            val parts = mutableListOf<String>()
            if ((buttonState and MotionEvent.BUTTON_PRIMARY) != 0) parts.add("PRIMARY(L)")
            if ((buttonState and MotionEvent.BUTTON_SECONDARY) != 0) parts.add("SECONDARY(R)")
            if ((buttonState and MotionEvent.BUTTON_TERTIARY) != 0) parts.add("MIDDLE(M)")
            if ((buttonState and MotionEvent.BUTTON_BACK) != 0) parts.add("BACK")
            if ((buttonState and MotionEvent.BUTTON_FORWARD) != 0) parts.add("FWD")
            return parts.joinToString("+").ifEmpty { "BTN_$buttonState" }
        }

        fun formatMetaState(metaState: Int): String {
            val mods = mutableListOf<String>()
            if ((metaState and KeyEvent.META_CTRL_ON) != 0) mods.add("Ctrl")
            if ((metaState and KeyEvent.META_SHIFT_ON) != 0) mods.add("Shift")
            if ((metaState and KeyEvent.META_ALT_ON) != 0) mods.add("Alt")
            if ((metaState and KeyEvent.META_META_ON) != 0) mods.add("Meta")
            return if (mods.isEmpty()) "NONE" else mods.joinToString("+")
        }
    }
}

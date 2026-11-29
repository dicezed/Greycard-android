package com.example

import android.content.ComponentCallbacks2
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.ViewSidebar
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.bridge.GreycardHostSurfaceView
import com.example.bridge.GreycardNativeBridge
import com.example.model.GreycardEditRecipe
import com.example.ui.components.GreycardBottomFilmstripBar
import com.example.ui.components.GreycardLeftLibraryDock
import com.example.ui.components.GreycardRightDevelopDock
import com.example.ui.components.PortingBlueprintModalDialog
import com.example.ui.theme.AiMaskMagenta
import com.example.ui.theme.CarbonCanvas
import com.example.ui.theme.DarkroomSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.PanelBackground
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.Rec2020Blue
import com.example.ui.theme.Rec2020Cyan
import com.example.ui.theme.Rec2020Green
import com.example.ui.theme.Rec2020Red
import com.example.ui.theme.SafelightAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.GreycardUiState
import com.example.viewmodel.GreycardViewModel
import kotlin.math.pow

class MainActivity : ComponentActivity(), ComponentCallbacks2 {

    private val viewModel: GreycardViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Strictly enforce sensorLandscape on phones, foldables, and external DeX displays
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        enableEdgeToEdge()

        setContent {
            MyApplicationTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                val context = LocalContext.current

                // Storage Access Framework (ACTION_OPEN_DOCUMENT_TREE) directory picker
                val safTreeLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocumentTree()
                ) { treeUri ->
                    if (treeUri != null) {
                        viewModel.onSafDirectorySelected(context, treeUri)
                    }
                }

                GreycardDesktopWorkspaceScreen(
                    state = state,
                    viewModel = viewModel,
                    onLaunchSafPicker = { safTreeLauncher.launch(null) }
                )
            }
        }
    }

    /**
     * Intercepts physical keyboard shortcuts at the Window level before Android's focus system
     * can consume `Tab`, `Esc`, Arrow keys, or `Ctrl`/`Shift`/`Alt` modifier combinations.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            GreycardNativeBridge.onKeyEvent(
                isDown = true,
                keyCode = event.keyCode,
                unicodeChar = event.unicodeChar,
                metaState = event.metaState
            )
            if (viewModel.handleDesktopShortcut(this, event.keyCode, event.metaState)) {
                return true
            }
        } else if (event.action == KeyEvent.ACTION_UP) {
            GreycardNativeBridge.onKeyEvent(
                isDown = false,
                keyCode = event.keyCode,
                unicodeChar = event.unicodeChar,
                metaState = event.metaState
            )
        }
        return super.dispatchKeyEvent(event)
    }

    /**
     * Forwards Android OS memory pressure notifications directly into Rust (`greycard-gpu` & `greycard-ai`)
     * so cached 16-bit float textures and idle ONNX sessions are evicted before `lmkd` kills the process.
     */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        GreycardNativeBridge.onTrimMemory(level)
    }
}

@Composable
fun GreycardDesktopWorkspaceScreen(
    state: GreycardUiState,
    viewModel: GreycardViewModel,
    onLaunchSafPicker: () -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CarbonCanvas)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Top Desktop Menu & Command Bar (`crates/greycard-slint/ui/app.slint`)
        GreycardTopCommandBar(
            state = state,
            onTogglePanels = viewModel::toggleSidePanels,
            onUndo = { viewModel.undo(context) },
            onRedo = { viewModel.redo(context) },
            onToggleSplitCompare = viewModel::toggleBeforeAfterSplit,
            onToggleClipping = viewModel::toggleClippingWarnings,
            onResetZoom = viewModel::resetViewportTransform,
            onOpenSafFolder = onLaunchSafPicker,
            onSyncSidecar = { viewModel.syncSidecarNow(context) },
            onOpenBlueprint = viewModel::togglePortingBlueprintModal
        )

        // Multi-Pane Desktop Workspace (Left Library/SAF Pane | Center GPU Viewport + Filmstrip | Right Scopes & Develop Dock)
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (state.showLeftLibraryPane) {
                GreycardLeftLibraryDock(
                    state = state,
                    viewModel = viewModel,
                    onLaunchSafFolderPicker = onLaunchSafPicker,
                    modifier = Modifier.width(236.dp)
                )
            }

            // Center Column: wgpu / Slint Viewport Canvas + Bottom Filmstrip
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                GreycardCenterGpuViewport(
                    state = state,
                    viewModel = viewModel,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )

                if (state.showBottomFilmstrip) {
                    GreycardBottomFilmstripBar(
                        state = state,
                        viewModel = viewModel
                    )
                }
            }

            if (state.showRightDevelopPane) {
                GreycardRightDevelopDock(
                    state = state,
                    viewModel = viewModel,
                    modifier = Modifier.width(304.dp)
                )
            }
        }

        // Bottom Status & Shortcut Hint Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .background(PanelBackground)
                .border(1.dp, HairlineBorder)
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = state.statusBannerMessage,
                style = MaterialTheme.typography.labelSmall,
                color = Rec2020Cyan,
                maxLines = 1
            )
            Text(
                text = "Shortcuts: [Tab] Panels  [Ctrl+Z/Y] Undo/Redo  [\\] Split Compare  [M] AI Masks  [J] Clipping  [1-5] Rate  [P/X] Flag  [Wheel] Zoom",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1
            )
        }
    }

    if (state.showPortingBlueprintModal) {
        PortingBlueprintModalDialog(
            viewModel = viewModel,
            onDismiss = viewModel::togglePortingBlueprintModal
        )
    }
}

@Composable
private fun GreycardTopCommandBar(
    state: GreycardUiState,
    onTogglePanels: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleSplitCompare: () -> Unit,
    onToggleClipping: () -> Unit,
    onResetZoom: () -> Unit,
    onOpenSafFolder: () -> Unit,
    onSyncSidecar: () -> Unit,
    onOpenBlueprint: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .background(DarkroomSurface)
            .border(1.dp, HairlineBorder)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Brand Identity + Active RAW filename
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .background(SafelightAmber)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "GREYCARD",
                    style = MaterialTheme.typography.labelSmall,
                    color = CarbonCanvas,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "${state.selectedPhoto.fileName} • ${state.selectedPhoto.cameraMakeModel}",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
        }

        // Center Desktop Toolbar Buttons
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TopBarActionChip(
                icon = Icons.Default.ViewSidebar,
                label = "Panels (Tab)",
                active = state.showLeftLibraryPane && state.showRightDevelopPane,
                testTag = "top_toggle_panels_button",
                onClick = onTogglePanels
            )
            TopBarActionChip(
                icon = Icons.AutoMirrored.Filled.Undo,
                label = "Undo (${state.undoStack.size})",
                active = state.undoStack.isNotEmpty(),
                testTag = "top_undo_button",
                onClick = onUndo
            )
            TopBarActionChip(
                icon = Icons.AutoMirrored.Filled.Redo,
                label = "Redo",
                active = state.redoStack.isNotEmpty(),
                testTag = "top_redo_button",
                onClick = onRedo
            )
            TopBarActionChip(
                icon = Icons.Default.Compare,
                label = "Before/After (\\)",
                active = state.showBeforeAfterSplit,
                testTag = "top_split_compare_button",
                onClick = onToggleSplitCompare
            )
            TopBarActionChip(
                icon = Icons.Default.Warning,
                label = "Clip (J)",
                active = state.showClippingWarnings,
                testTag = "top_clipping_button",
                onClick = onToggleClipping
            )
            TopBarActionChip(
                icon = Icons.Default.ZoomIn,
                label = "${(state.viewportZoom * 100).toInt()}%",
                active = state.viewportZoom != 1.0f,
                testTag = "top_zoom_reset_button",
                onClick = onResetZoom
            )
        }

        // Right NDK & SAF Action Strip
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TopBarActionChip(
                icon = Icons.Default.FolderOpen,
                label = "SAF Folder",
                active = state.mountedSafTreeUri != null,
                testTag = "top_saf_folder_button",
                onClick = onOpenSafFolder
            )
            TopBarActionChip(
                icon = Icons.Default.Save,
                label = "Sync .greycard",
                active = true,
                testTag = "top_sync_sidecar_button",
                onClick = onSyncSidecar
            )
            TopBarActionChip(
                icon = Icons.Default.Code,
                label = "NDK Blueprint",
                active = state.showPortingBlueprintModal,
                highlightAmber = true,
                testTag = "top_blueprint_button",
                onClick = onOpenBlueprint
            )
        }
    }
}

@Composable
private fun TopBarActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    highlightAmber: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    val bgColor = when {
        highlightAmber -> SafelightAmber
        active -> PanelElevated
        else -> PanelBackground
    }
    val contentColor = when {
        highlightAmber -> CarbonCanvas
        active -> SafelightAmber
        else -> TextSecondary
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bgColor)
            .border(
                1.dp,
                if (active || highlightAmber) SafelightAmber else HairlineBorder,
                RoundedCornerShape(4.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag(testTag)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                fontWeight = if (highlightAmber) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

/**
 * Center GPU Viewport (`crates/greycard-viewport/src/viewport.wgsl`) embedding the native
 * [GreycardHostSurfaceView] (`ANativeWindow` + desktop Mouse/Trackpad/Keyboard listener)
 * and real-time linear Rec.2020 color matrix evaluation.
 */
@Composable
private fun GreycardCenterGpuViewport(
    state: GreycardUiState,
    viewModel: GreycardViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val photo = state.selectedPhoto
    val recipe = photo.recipe

    Box(
        modifier = modifier
            .background(CarbonCanvas)
            .clip(RoundedCornerShape(0.dp)),
        contentAlignment = Alignment.Center
    ) {
        // 1. Real Android SurfaceView forwarding ANativeWindow, Mouse Hover, Right/Middle Click,
        // Dual-Axis Scroll Wheel, and Physical Keyboard events to libgreycard.so
        AndroidView(
            factory = { ctx ->
                GreycardHostSurfaceView(
                    context = ctx,
                    onTelemetryUpdate = viewModel::updateTelemetry,
                    onViewportPanDelta = viewModel::panViewport,
                    onViewportZoomDelta = viewModel::zoomViewport,
                    onSecondaryContextClick = viewModel::showSecondaryContextMenu,
                    onDesktopShortcutTriggered = { keyCode, _, metaState ->
                        viewModel.handleDesktopShortcut(ctx, keyCode, metaState)
                    }
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (GreycardNativeBridge.isNativeLibraryLoaded) 1f else 0.02f)
                .testTag("greycard_native_surface_view")
        )

        // 2. Real-time Rec.2020 Color Matrix & WGSL Viewport Shader Pipeline Renderer
        val gradedMatrix = buildRec2020ColorMatrix(recipe)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
                .graphicsLayer {
                    scaleX = state.viewportZoom
                    scaleY = state.viewportZoom
                    translationX = state.viewportPanX
                    translationY = state.viewportPanY
                },
            contentAlignment = Alignment.Center
        ) {
            // Graded Rec.2020 image
            Image(
                painter = painterResource(id = photo.previewDrawableRes),
                contentDescription = "Viewport RAW Preview (${photo.fileName})",
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.colorMatrix(gradedMatrix),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("viewport_graded_image")
            )

            // Before / After Split Wipe Overlay (`\` shortcut)
            if (state.showBeforeAfterSplit) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.5f)
                        .align(Alignment.CenterStart)
                        .clip(RoundedCornerShape(0.dp))
                ) {
                    Image(
                        painter = painterResource(id = photo.previewDrawableRes),
                        contentDescription = "Unedited Camera Matrix Before View",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                            .background(CarbonCanvas.copy(alpha = 0.8f), RoundedCornerShape(3.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("BEFORE (Camera Linear RAW)", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    }
                }
                // Center vertical divider line
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(2.dp)
                        .background(SafelightAmber)
                        .align(Alignment.Center)
                )
            }

            // Local AI Segmentation Mask Overlay (`M` shortcut / `greycard-ai`)
            if (recipe.showAiMaskOverlay) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        color = AiMaskMagenta.copy(alpha = 0.22f),
                        topLeft = Offset(size.width * 0.22f, size.height * 0.18f),
                        size = androidx.compose.ui.geometry.Size(size.width * 0.56f, size.height * 0.45f)
                    )
                    drawCircle(
                        color = Rec2020Cyan.copy(alpha = 0.25f),
                        radius = size.minDimension * 0.28f,
                        center = Offset(size.width * 0.5f, size.height * 0.28f)
                    )
                }
            }

            // Highlight & Shadow Clipping Warning Overlay (`J` shortcut)
            if (state.showClippingWarnings) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .background(CarbonCanvas.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                        .border(1.dp, Rec2020Red, RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "CLIPPING ZEBRAS: High (Red) / Shadow (Blue) • Rec.2020 Gamut",
                        style = MaterialTheme.typography.labelSmall,
                        color = Rec2020Red
                    )
                }
            }
        }

        // Top-left viewport HUD overlay
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(CarbonCanvas.copy(alpha = 0.82f))
                .border(1.dp, HairlineBorder, RoundedCornerShape(4.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${photo.dimensionsPx} • ${photo.focalLength} ${photo.aperture} ${photo.shutterSpeed} ISO ${photo.iso}",
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary
            )
            Text(
                text = "WB ${recipe.wbTempKelvin.toInt()}K (Gains ${"%.2f".format(recipe.wbRedGain)}/${"%.2f".format(recipe.wbBlueGain)})",
                style = MaterialTheme.typography.labelSmall,
                color = SafelightAmber
            )
            Text(
                text = if (recipe.exposureEv >= 0f) "+${"%.2f".format(recipe.exposureEv)} EV" else "${"%.2f".format(recipe.exposureEv)} EV",
                style = MaterialTheme.typography.labelSmall,
                color = Rec2020Cyan
            )
        }

        // Right-Click (`MotionEvent.BUTTON_SECONDARY`) Desktop Context Menu Popup
        if (state.showContextMenuOverlay) {
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            state.contextMenuX.toInt().coerceIn(20, 420),
                            state.contextMenuY.toInt().coerceIn(20, 220)
                        )
                    }
                    .width(230.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(PanelElevated)
                    .border(1.dp, SafelightAmber, RoundedCornerShape(4.dp))
                    .padding(6.dp)
                    .testTag("desktop_right_click_context_menu")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "SECONDARY CLICK (MOUSE RIGHT-BTN)",
                        style = MaterialTheme.typography.labelSmall,
                        color = SafelightAmber
                    )
                    HorizontalDivider(color = HairlineBorder)
                    ContextMenuItem("Sample 18% Grey Balance Here") {
                        viewModel.apply18PercentGreyCardCalibration(context)
                        viewModel.dismissContextMenu()
                    }
                    ContextMenuItem("Write Atomic .greycard Sidecar") {
                        viewModel.syncSidecarNow(context)
                        viewModel.dismissContextMenu()
                    }
                    ContextMenuItem("Toggle Before / After Split (\\)") {
                        viewModel.toggleBeforeAfterSplit()
                        viewModel.dismissContextMenu()
                    }
                    ContextMenuItem("Reset Viewport Pan/Zoom (100%)") {
                        viewModel.resetViewportTransform()
                        viewModel.dismissContextMenu()
                    }
                    ContextMenuItem("Reset All Rec.2020 Edits") {
                        viewModel.resetCurrentRecipe(context)
                        viewModel.dismissContextMenu()
                    }
                }
            }
        }
    }
}

@Composable
private fun ContextMenuItem(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 5.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
    }
}

/**
 * Evaluates Greycard's camera-space white balance gains and linear Rec.2020 tone/saturation
 * adjustments into a 4x5 GPU ColorMatrix for real-time viewport preview.
 */
private fun buildRec2020ColorMatrix(recipe: GreycardEditRecipe): ColorMatrix {
    val evGain = 2.0f.pow(recipe.exposureEv * 0.45f)
    val tempNorm = (recipe.wbTempKelvin - 5400f) / 6500f
    val tintNorm = recipe.wbTint / 220f

    val rGain = (evGain * (1f + tempNorm * 0.35f + recipe.curveHighlights / 500f)).coerceIn(0.2f, 2.8f)
    val gGain = (evGain * (1f - tintNorm * 0.25f)).coerceIn(0.2f, 2.8f)
    val bGain = (evGain * (1f - tempNorm * 0.35f + tintNorm * 0.15f)).coerceIn(0.2f, 2.8f)

    val contrast = (1f + (recipe.contrast + recipe.clarity * 0.4f) / 140f).coerceIn(0.4f, 2.2f)
    val translate = (1f - contrast) * 128f +
        (recipe.shadows * 0.35f) +
        (recipe.highlights * 0.22f) +
        (recipe.blacks * 0.3f)

    val satFactor = (1f + (recipe.saturation + recipe.vibrance * 0.65f) / 100f).coerceIn(0f, 2.4f)
    val lumR = 0.2627f // Rec.2020 luma coefficients
    val lumG = 0.6780f
    val lumB = 0.0593f

    val sr = (1f - satFactor) * lumR
    val sg = (1f - satFactor) * lumG
    val sb = (1f - satFactor) * lumB

    val m = floatArrayOf(
        (sr + satFactor) * rGain * contrast, sg * rGain * contrast, sb * rGain * contrast, 0f, translate,
        sr * gGain * contrast, (sg + satFactor) * gGain * contrast, sb * gGain * contrast, 0f, translate,
        sr * bGain * contrast, sg * bGain * contrast, (sb + satFactor) * bGain * contrast, 0f, translate,
        0f, 0f, 0f, 1f, 0f
    )
    return ColorMatrix(m)
}

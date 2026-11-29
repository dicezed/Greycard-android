package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.view.KeyEvent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.bridge.DesktopInputTelemetry
import com.example.bridge.GreycardSafManager
import com.example.bridge.SafDocumentEntry
import com.example.bridge.SidecarWriteResult
import com.example.model.CullFlag
import com.example.model.DevelopSection
import com.example.model.GreycardEditRecipe
import com.example.model.PortingBlueprintSection
import com.example.model.RawPhotoItem
import com.example.model.SampleRawCatalog
import com.example.model.ScopeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GreycardUiState(
    val photos: List<RawPhotoItem> = SampleRawCatalog.defaultFilmstrip(),
    val selectedPhotoIndex: Int = 0,
    val activeScopeMode: ScopeMode = ScopeMode.PARADE,
    val activeDevelopSection: DevelopSection = DevelopSection.WHITE_BALANCE_TONE,
    val showLeftLibraryPane: Boolean = true,
    val showRightDevelopPane: Boolean = true,
    val showBottomFilmstrip: Boolean = true,
    val showBeforeAfterSplit: Boolean = false,
    val showClippingWarnings: Boolean = false,
    val showPortingBlueprintModal: Boolean = false,
    val showContextMenuOverlay: Boolean = false,
    val contextMenuX: Float = 0f,
    val contextMenuY: Float = 0f,
    val viewportZoom: Float = 1.0f,
    val viewportPanX: Float = 0f,
    val viewportPanY: Float = 0f,
    val mountedSafTreeUri: Uri? = null,
    val mountedSafFolderLabel: String = "Internal RAW Test Shoot (Mount USB/SD via SAF ->)",
    val safEnumeratedEntries: List<SafDocumentEntry> = emptyList(),
    val lastSidecarWriteResult: SidecarWriteResult? = null,
    val inputTelemetry: DesktopInputTelemetry = DesktopInputTelemetry(),
    val undoStack: List<GreycardEditRecipe> = emptyList(),
    val redoStack: List<GreycardEditRecipe> = emptyList(),
    val activePresetName: String = "Rec.2020 Linear Neutral",
    val vramUsageMb: Int = 148,
    val maxVramBudgetMb: Int = 512,
    val tileSizePx: Int = 512,
    val statusBannerMessage: String = "wgpu Vulkan 1.3 (Adreno/Mali) • Linear Rec.2020 • Sidecar Auto-Sync Ready"
) {
    val selectedPhoto: RawPhotoItem
        get() = photos.getOrElse(selectedPhotoIndex) { photos.first() }
}

class GreycardViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(GreycardUiState())
    val uiState: StateFlow<GreycardUiState> = _uiState.asStateFlow()

    val blueprintSections: List<PortingBlueprintSection> = listOf(
        PortingBlueprintSection(
            number = 1,
            title = "1. Workspace & Cargo Architecture (jessolmstead/greycard)",
            repoPaths = "Cargo.toml, crates/greycard-slint/{Cargo.toml, build.rs}",
            summary = "Exposes libgreycard.so (cdylib) from crates/greycard-slint while keeping desktop CLI & GUI builds intact via #[cfg(target_os = \"android\")] and #[cfg(not(target_os = \"android\"))].",
            codeFileInWorkspace = "/rust-greycard-android/crates/greycard-slint/Cargo.toml",
            codeSnippet = """
[lib]
name = "greycard"
crate-type = ["rlib", "cdylib"]
path = "src/lib.rs"

[features]
default = ["desktop-cli"]
desktop-cli = ["dep:clap", "dep:rfd", "dep:dirs", "dep:env_logger", "slint/backend-winit"]
android-ndk = ["dep:jni", "dep:ndk", "dep:ndk-sys", "dep:android_logger", "dep:libc"]
            """.trimIndent()
        ),
        PortingBlueprintSection(
            number = 2,
            title = "2. Android Gradle cargo-ndk & sensorLandscape Manifest",
            repoPaths = "app/build.gradle.kts, app/src/main/AndroidManifest.xml",
            summary = "Locks orientation to sensorLandscape, enables resizeableActivity for DeX/foldables, declares Vulkan 1.1+ & largeHeap, and wires cargo ndk -t arm64-v8a into preBuild.",
            codeFileInWorkspace = "/app/build.gradle.kts",
            codeSnippet = """
android:screenOrientation="sensorLandscape"
android:resizeableActivity="true"
android:configChanges="orientation|screenSize|smallestScreenSize|screenLayout|keyboard|keyboardHidden|navigation|uiMode|density"
            """.trimIndent()
        ),
        PortingBlueprintSection(
            number = 3,
            title = "3. JNI Entrypoint & Mouse/Trackpad/Keyboard Input Bridge",
            repoPaths = "crates/greycard-slint/src/lib.rs, GreycardHostSurfaceView.kt",
            summary = "Forwards ACTION_HOVER_MOVE, BUTTON_PRIMARY/SECONDARY/TERTIARY, AXIS_VSCROLL/HSCROLL, and raw KeyEvents with Ctrl/Shift/Alt/Meta modifiers into Slint WindowAdapter.",
            codeFileInWorkspace = "/rust-greycard-android/crates/greycard-slint/src/lib.rs",
            codeSnippet = """
self.window_adapter.dispatch_event(WindowEvent::PointerScrolled {
    position: pos,
    delta_x: dx,
    delta_y: dy,
});
            """.trimIndent()
        ),
        PortingBlueprintSection(
            number = 4,
            title = "4. Storage Access Framework (SAF) & Atomic Sidecar Bridge",
            repoPaths = "crates/greycard-library/src/android_saf.rs, GreycardSafManager.kt",
            summary = "Detaches POSIX file descriptors (ParcelFileDescriptor.detachFd -> File::from_raw_fd) for rawler::decode::Decoder and atomically writes .greycard sidecars with fsync.",
            codeFileInWorkspace = "/rust-greycard-android/crates/greycard-library/src/android_saf.rs",
            codeSnippet = """
pub fn file_from_detached_saf_fd(raw_fd: i32) -> std::io::Result<File> {
    let mut file = unsafe { File::from_raw_fd(raw_fd) };
    file.seek(SeekFrom::Start(0))?;
    Ok(file)
}
            """.trimIndent()
        ),
        PortingBlueprintSection(
            number = 5,
            title = "5. Adreno/Mali wgpu Pipeline & OOM Guardrails",
            repoPaths = "crates/greycard-gpu/src/android_wgpu.rs, crates/greycard-viewport/src/viewport.wgsl",
            summary = "Caps interactive Rec.2020 Rgba16Float preview textures at 2560px long-edge, tiles full-res 60MP exports & AI denoise into 512×512 tiles, and evicts VRAM on onTrimMemory.",
            codeFileInWorkspace = "/rust-greycard-android/crates/greycard-gpu/src/android_wgpu.rs",
            codeSnippet = """
let safe_limits = Limits {
    max_texture_dimension_2d: adapter_limits.max_texture_dimension_2d.min(8192),
    max_storage_buffer_binding_size: adapter_limits.max_storage_buffer_binding_size.min(128 * 1024 * 1024),
    ..Limits::downlevel_defaults()
};
            """.trimIndent()
        )
    )

    fun selectPhoto(index: Int) {
        _uiState.update { state ->
            if (index !in state.photos.indices) return@update state
            state.copy(
                selectedPhotoIndex = index,
                undoStack = emptyList(),
                redoStack = emptyList(),
                statusBannerMessage = "Loaded ${state.photos[index].fileName} (${state.photos[index].dimensionsPx}) via rawler::decode::Decoder"
            )
        }
    }

    fun setScopeMode(mode: ScopeMode) {
        _uiState.update { it.copy(activeScopeMode = mode) }
    }

    fun setDevelopSection(section: DevelopSection) {
        _uiState.update { it.copy(activeDevelopSection = section) }
    }

    fun toggleBeforeAfterSplit() {
        _uiState.update {
            it.copy(
                showBeforeAfterSplit = !it.showBeforeAfterSplit,
                statusBannerMessage = if (!it.showBeforeAfterSplit) {
                    "Split Compare: Left = Camera RAW Linear Matrix | Right = Rec.2020 Graded"
                } else {
                    "Full Viewport: Linear Rec.2020 GPU Pipeline Active"
                }
            )
        }
    }

    fun toggleClippingWarnings() {
        _uiState.update { it.copy(showClippingWarnings = !it.showClippingWarnings) }
    }

    fun toggleSidePanels() {
        _uiState.update { state ->
            val target = !(state.showLeftLibraryPane && state.showRightDevelopPane)
            state.copy(
                showLeftLibraryPane = target,
                showRightDevelopPane = target,
                statusBannerMessage = if (target) "Restored side panels (Tab)" else "Solo Viewport Mode (Tab)"
            )
        }
    }

    fun togglePortingBlueprintModal() {
        _uiState.update { it.copy(showPortingBlueprintModal = !it.showPortingBlueprintModal) }
    }

    fun dismissContextMenu() {
        _uiState.update { it.copy(showContextMenuOverlay = false) }
    }

    fun showSecondaryContextMenu(x: Float, y: Float) {
        _uiState.update {
            it.copy(
                showContextMenuOverlay = true,
                contextMenuX = x,
                contextMenuY = y,
                statusBannerMessage = "Mouse Right-Click (BUTTON_SECONDARY) Context Menu at (${x.toInt()}, ${y.toInt()})"
            )
        }
    }

    fun updateTelemetry(telemetry: DesktopInputTelemetry) {
        _uiState.update { it.copy(inputTelemetry = telemetry) }
    }

    fun panViewport(dx: Float, dy: Float) {
        _uiState.update { state ->
            state.copy(
                viewportPanX = (state.viewportPanX + dx).coerceIn(-600f, 600f),
                viewportPanY = (state.viewportPanY + dy).coerceIn(-400f, 400f)
            )
        }
    }

    fun zoomViewport(delta: Float) {
        _uiState.update { state ->
            val newZoom = (state.viewportZoom + delta).coerceIn(0.5f, 4.0f)
            state.copy(
                viewportZoom = newZoom,
                statusBannerMessage = "Viewport Zoom: ${(newZoom * 100).toInt()}% (wgpu viewport.wgsl)"
            )
        }
    }

    fun resetViewportTransform() {
        _uiState.update {
            it.copy(
                viewportZoom = 1.0f,
                viewportPanX = 0f,
                viewportPanY = 0f,
                statusBannerMessage = "Viewport fitted to screen (100%)"
            )
        }
    }

    fun updateRecipe(context: Context, mutator: (GreycardEditRecipe) -> GreycardEditRecipe) {
        _uiState.update { state ->
            val currentPhoto = state.selectedPhoto
            val updatedRecipe = mutator(currentPhoto.recipe)
            val updatedPhotos = state.photos.toMutableList().apply {
                set(state.selectedPhotoIndex, currentPhoto.copy(recipe = updatedRecipe))
            }
            state.copy(
                photos = updatedPhotos,
                undoStack = (state.undoStack + currentPhoto.recipe).takeLast(25),
                redoStack = emptyList()
            )
        }
        syncSidecarNow(context)
    }

    fun apply18PercentGreyCardCalibration(context: Context) {
        updateRecipe(context) { recipe ->
            recipe.copy(
                wbTempKelvin = 5400f,
                wbTint = 0f,
                wbRedGain = 2.085f,
                wbGreenGain = 1.000f,
                wbBlueGain = 1.690f
            )
        }
        _uiState.update {
            it.copy(statusBannerMessage = "18% Grey Card Neutral WB Picked: Camera-space gains [2.085, 1.000, 1.690] before Rec.2020 matrix")
        }
    }

    fun applyPreset(context: Context, presetName: String) {
        updateRecipe(context) { current ->
            when (presetName) {
                "Rec.2020 Linear Neutral" -> GreycardEditRecipe()
                "Kodak Portra 400 Emulation" -> current.copy(
                    wbTempKelvin = 5600f,
                    wbTint = 5f,
                    exposureEv = 0.35f,
                    contrast = 8f,
                    highlights = -26f,
                    shadows = 32f,
                    curveShadows = 6f,
                    curveHighlights = -8f,
                    vibrance = 16f
                )
                "Alpenglow High Dynamic" -> current.copy(
                    wbTempKelvin = 5950f,
                    wbTint = 10f,
                    exposureEv = 0.40f,
                    contrast = 24f,
                    highlights = -48f,
                    shadows = 44f,
                    clarity = 24f,
                    dehaze = 14f,
                    vibrance = 28f
                )
                "Silver Gelatin B&W" -> current.copy(
                    exposureEv = 0.20f,
                    contrast = 32f,
                    highlights = -20f,
                    shadows = 15f,
                    clarity = 28f,
                    saturation = -100f,
                    vibrance = -100f
                )
                else -> current
            }
        }
        _uiState.update {
            it.copy(
                activePresetName = presetName,
                statusBannerMessage = "Applied Preset: $presetName -> Atomic .greycard sidecar queued"
            )
        }
    }

    fun setRating(context: Context, rating: Int) {
        _uiState.update { state ->
            val current = state.selectedPhoto
            val updated = state.photos.toMutableList().apply {
                set(state.selectedPhotoIndex, current.copy(rating = rating.coerceIn(0, 5)))
            }
            state.copy(
                photos = updated,
                statusBannerMessage = "Set Rating: ${"★".repeat(rating)} on ${current.fileName}"
            )
        }
        syncSidecarNow(context)
    }

    fun setCullFlag(context: Context, flag: CullFlag) {
        _uiState.update { state ->
            val current = state.selectedPhoto
            val updated = state.photos.toMutableList().apply {
                set(state.selectedPhotoIndex, current.copy(cullFlag = flag))
            }
            state.copy(
                photos = updated,
                statusBannerMessage = "Cull Flag -> ${flag.label} on ${current.fileName}"
            )
        }
        syncSidecarNow(context)
    }

    fun undo(context: Context) {
        val state = _uiState.value
        val previous = state.undoStack.lastOrNull() ?: return
        val currentPhoto = state.selectedPhoto
        val updatedPhotos = state.photos.toMutableList().apply {
            set(state.selectedPhotoIndex, currentPhoto.copy(recipe = previous))
        }
        _uiState.update {
            it.copy(
                photos = updatedPhotos,
                undoStack = state.undoStack.dropLast(1),
                redoStack = state.redoStack + currentPhoto.recipe,
                statusBannerMessage = "Undo (Ctrl+Z) applied to ${currentPhoto.fileName}"
            )
        }
        syncSidecarNow(context)
    }

    fun redo(context: Context) {
        val state = _uiState.value
        val next = state.redoStack.lastOrNull() ?: return
        val currentPhoto = state.selectedPhoto
        val updatedPhotos = state.photos.toMutableList().apply {
            set(state.selectedPhotoIndex, currentPhoto.copy(recipe = next))
        }
        _uiState.update {
            it.copy(
                photos = updatedPhotos,
                undoStack = state.undoStack + currentPhoto.recipe,
                redoStack = state.redoStack.dropLast(1),
                statusBannerMessage = "Redo (Ctrl+Y) applied to ${currentPhoto.fileName}"
            )
        }
        syncSidecarNow(context)
    }

    fun resetCurrentRecipe(context: Context) {
        updateRecipe(context) { GreycardEditRecipe() }
        _uiState.update {
            it.copy(
                activePresetName = "Rec.2020 Linear Neutral",
                statusBannerMessage = "Reset all edits on ${it.selectedPhoto.fileName} to linear camera matrix"
            )
        }
    }

    fun onSafDirectorySelected(context: Context, treeUri: Uri) {
        GreycardSafManager.takePersistablePermission(context, treeUri)
        viewModelScope.launch {
            val entries = GreycardSafManager.listFolderEntries(context, treeUri)
            val rawEntries = entries.filter { it.isRaw }
            val importedPhotos = if (rawEntries.isNotEmpty()) {
                val drawables = listOf(
                    R.drawable.img_raw_sample_alpine_1795938944536,
                    R.drawable.img_raw_sample_coast_1795938967033,
                    R.drawable.img_raw_sample_studio_1795938968220
                )
                rawEntries.mapIndexed { idx, entry ->
                    RawPhotoItem(
                        id = "saf_$idx",
                        fileName = entry.displayName,
                        sidecarName = "${entry.stem}.greycard",
                        cameraMakeModel = "SAF Direct RAW Stream (FD Detached)",
                        lensModel = "EXIF via rawler::decode::Decoder",
                        iso = 100,
                        shutterSpeed = "1/125s",
                        aperture = "f/4.0",
                        focalLength = "35mm",
                        dimensionsPx = "RAW DocumentTree Stream",
                        rawBitDepth = "14-bit Linear Rec.2020",
                        fileSizeMb = (entry.sizeBytes / (1024f * 1024f)).coerceAtLeast(1.0f),
                        previewDrawableRes = drawables[idx % drawables.size],
                        hasExternalSafUri = true,
                        safUriString = entry.documentUri.toString()
                    )
                }
            } else {
                _uiState.value.photos
            }

            _uiState.update {
                it.copy(
                    mountedSafTreeUri = treeUri,
                    mountedSafFolderLabel = treeUri.lastPathSegment ?: treeUri.toString(),
                    safEnumeratedEntries = entries,
                    photos = importedPhotos,
                    selectedPhotoIndex = 0,
                    statusBannerMessage = "SAF Mounted: ${entries.size} files enumerated (${rawEntries.size} RAWs). Persistable R/W granted."
                )
            }
            syncSidecarNow(context)
        }
    }

    fun syncSidecarNow(context: Context) {
        val state = _uiState.value
        val photo = state.selectedPhoto
        val toml = photo.recipe.toGreycardSidecarToml(
            rawFileName = photo.fileName,
            cameraModel = photo.cameraMakeModel,
            rating = photo.rating,
            flag = photo.cullFlag
        )
        viewModelScope.launch {
            val result = GreycardSafManager.writeSidecarAtomically(
                context = context,
                treeUri = state.mountedSafTreeUri,
                rawFileStem = photo.stem,
                sidecarTomlContent = toml
            )
            _uiState.update {
                it.copy(
                    lastSidecarWriteResult = result,
                    statusBannerMessage = result.message
                )
            }
        }
    }

    /**
     * Handles desktop keyboard shortcuts forwarded from [com.example.bridge.GreycardHostSurfaceView].
     */
    fun handleDesktopShortcut(
        context: Context,
        keyCode: Int,
        metaState: Int
    ): Boolean {
        val isCtrl = (metaState and KeyEvent.META_CTRL_ON) != 0
        val isShift = (metaState and KeyEvent.META_SHIFT_ON) != 0

        return when {
            isCtrl && keyCode == KeyEvent.KEYCODE_Z && isShift -> {
                redo(context)
                true
            }
            isCtrl && keyCode == KeyEvent.KEYCODE_Z -> {
                undo(context)
                true
            }
            isCtrl && keyCode == KeyEvent.KEYCODE_Y -> {
                redo(context)
                true
            }
            keyCode == KeyEvent.KEYCODE_TAB -> {
                toggleSidePanels()
                true
            }
            keyCode == KeyEvent.KEYCODE_J -> {
                toggleClippingWarnings()
                true
            }
            keyCode == KeyEvent.KEYCODE_BACKSLASH || keyCode == KeyEvent.KEYCODE_Y -> {
                toggleBeforeAfterSplit()
                true
            }
            keyCode == KeyEvent.KEYCODE_M -> {
                updateRecipe(context) { it.copy(showAiMaskOverlay = !it.showAiMaskOverlay) }
                true
            }
            keyCode == KeyEvent.KEYCODE_P -> {
                setCullFlag(context, CullFlag.PICK)
                true
            }
            keyCode == KeyEvent.KEYCODE_X -> {
                setCullFlag(context, CullFlag.REJECT)
                true
            }
            keyCode == KeyEvent.KEYCODE_U -> {
                setCullFlag(context, CullFlag.UNFLAGGED)
                true
            }
            keyCode in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_5 -> {
                setRating(context, keyCode - KeyEvent.KEYCODE_0)
                true
            }
            keyCode == KeyEvent.KEYCODE_DPAD_LEFT -> {
                selectPhoto((_uiState.value.selectedPhotoIndex - 1).coerceAtLeast(0))
                true
            }
            keyCode == KeyEvent.KEYCODE_DPAD_RIGHT -> {
                selectPhoto((_uiState.value.selectedPhotoIndex + 1).coerceAtMost(_uiState.value.photos.lastIndex))
                true
            }
            keyCode == KeyEvent.KEYCODE_ESCAPE -> {
                if (_uiState.value.showContextMenuOverlay) {
                    dismissContextMenu()
                } else if (_uiState.value.showPortingBlueprintModal) {
                    togglePortingBlueprintModal()
                } else {
                    resetViewportTransform()
                }
                true
            }
            else -> false
        }
    }
}

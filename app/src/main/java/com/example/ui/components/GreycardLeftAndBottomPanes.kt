package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.bridge.GreycardNativeBridge
import com.example.model.CullFlag
import com.example.ui.theme.AiMaskMagenta
import com.example.ui.theme.CarbonCanvas
import com.example.ui.theme.DarkroomSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.PanelBackground
import com.example.ui.theme.PanelElevated
import com.example.ui.theme.Rec2020Cyan
import com.example.ui.theme.Rec2020Green
import com.example.ui.theme.Rec2020Red
import com.example.ui.theme.SafelightAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.GreycardUiState
import com.example.viewmodel.GreycardViewModel

/**
 * Left Navigator, SAF Folder Tree Mount, Color Looks/Presets, Hardware Input Telemetry,
 * and GPU Memory Guardrail monitor (`crates/greycard-library` & `crates/greycard-slint`).
 */
@Composable
fun GreycardLeftLibraryDock(
    state: GreycardUiState,
    viewModel: GreycardViewModel,
    onLaunchSafFolderPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val photo = state.selectedPhoto

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(DarkroomSurface)
            .border(1.dp, HairlineBorder)
            .padding(8.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Storage Access Framework (SAF) Direct RAW Folder & Sidecar Mount Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(PanelBackground)
                .border(1.dp, HairlineBorder, RoundedCornerShape(4.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SAF RAW DIRECTORY & SIDECAR I/O",
                    style = MaterialTheme.typography.titleSmall,
                    color = SafelightAmber
                )
                Text(
                    text = "FD->Rust",
                    style = MaterialTheme.typography.labelSmall,
                    color = Rec2020Cyan
                )
            }

            Text(
                text = state.mountedSafFolderLabel,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 2
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(SafelightAmber.copy(alpha = 0.2f))
                    .border(1.dp, SafelightAmber, RoundedCornerShape(4.dp))
                    .clickable { onLaunchSafFolderPicker() }
                    .padding(vertical = 8.dp, horizontal = 10.dp)
                    .testTag("mount_saf_folder_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = "Mount RAW Folder via SAF",
                        tint = SafelightAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Mount RAW Folder (OpenDocumentTree)",
                        style = MaterialTheme.typography.labelSmall,
                        color = SafelightAmber,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            val lastWrite = state.lastSidecarWriteResult
            if (lastWrite != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(3.dp))
                        .background(CarbonCanvas)
                        .border(1.dp, Rec2020Green.copy(alpha = 0.45f), RoundedCornerShape(3.dp))
                        .padding(6.dp)
                ) {
                    Column {
                        Text(
                            text = "LAST ATOMIC SIDECAR COMMIT:",
                            style = MaterialTheme.typography.labelSmall,
                            color = Rec2020Green
                        )
                        Text(
                            text = "${lastWrite.sidecarFileName} (${lastWrite.bytesWritten} B, detached fd=${lastWrite.detachedFdSample})",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        // 2. EXIF & RAW Decoder Metadata (`rawler::decode::Decoder`)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(PanelBackground)
                .border(1.dp, HairlineBorder, RoundedCornerShape(4.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "RAWLER DECODER & EXIF METADATA",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            MetadataLine("File", "${photo.fileName} (${photo.fileSizeMb} MB)")
            MetadataLine("Sidecar", photo.sidecarName)
            MetadataLine("Camera", photo.cameraMakeModel)
            MetadataLine("Lens", photo.lensModel)
            MetadataLine("Exposure", "${photo.focalLength} • ${photo.aperture} • ${photo.shutterSpeed} • ISO ${photo.iso}")
            MetadataLine("Sensor", photo.dimensionsPx)
            MetadataLine("Pipeline", photo.rawBitDepth)
        }

        // 3. Presets & Camera Matching Looks (`crates/greycard-edit`)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(PanelBackground)
                .border(1.dp, HairlineBorder, RoundedCornerShape(4.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "COLOR PROFILES & PRESETS",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary
            )
            val presets = listOf(
                "Rec.2020 Linear Neutral",
                "Kodak Portra 400 Emulation",
                "Alpenglow High Dynamic",
                "Silver Gelatin B&W"
            )
            presets.forEach { preset ->
                val isSelected = state.activePresetName == preset
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (isSelected) SafelightAmber.copy(alpha = 0.2f) else CarbonCanvas)
                        .border(
                            1.dp,
                            if (isSelected) SafelightAmber else HairlineBorder,
                            RoundedCornerShape(3.dp)
                        )
                        .clickable { viewModel.applyPreset(context, preset) }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("preset_item_${preset.take(8).lowercase()}")
                ) {
                    Text(
                        text = preset,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isSelected) SafelightAmber else TextPrimary
                    )
                }
            }
        }

        // 4. Desktop Mouse, Trackpad & Keyboard JNI Input Bridge Telemetry
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(PanelBackground)
                .border(1.dp, HairlineBorder, RoundedCornerShape(4.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Mouse,
                    contentDescription = "Mouse & Keyboard Bridge",
                    tint = Rec2020Cyan,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "NDK INPUT BRIDGE TELEMETRY",
                    style = MaterialTheme.typography.titleSmall,
                    color = Rec2020Cyan
                )
            }
            val t = state.inputTelemetry
            MetadataLine("Event", t.lastEventType)
            MetadataLine("Cursor", "(${t.pointerX.toInt()}, ${t.pointerY.toInt()}) px • Hover=${t.isHovering}")
            MetadataLine("Buttons", t.activeButtonsLabel)
            MetadataLine("Wheel H/V", "dH=${"%.2f".format(t.scrollDeltaH)} dV=${"%.2f".format(t.scrollDeltaV)}")
            MetadataLine("Modifiers", t.modifiersLabel)
            MetadataLine("Shortcut", t.lastKeyShortcut)
        }

        // 5. Adreno / Mali wgpu & Android RAM Guardrail Monitor
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(PanelBackground)
                .border(1.dp, HairlineBorder, RoundedCornerShape(4.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Memory,
                    contentDescription = "GPU & RAM Guardrails",
                    tint = AiMaskMagenta,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "ADRENO/MALI GPU & OOM GUARDRAILS",
                    style = MaterialTheme.typography.titleSmall,
                    color = AiMaskMagenta
                )
            }
            MetadataLine(
                "JNI Library",
                if (GreycardNativeBridge.isNativeLibraryLoaded) "libgreycard.so (Loaded)" else "JNI Ready (cargo-ndk)"
            )
            MetadataLine("VRAM Pool", "${state.vramUsageMb} MB / ${state.maxVramBudgetMb} MB (Rgba16Float)")
            MetadataLine("Tiling", "${state.tileSizePx}×${state.tileSizePx} px (32px overlap)")
            MetadataLine("Preview Cap", "2560px interactive / Full-res export")
        }
    }
}

@Composable
private fun MetadataLine(key: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = key, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
            maxLines = 1
        )
    }
}

/**
 * Bottom Filmstrip Bar (`crates/greycard-slint/ui/app.slint`) with fast embedded-preview culling,
 * Star Ratings (`1..5`), Pick/Reject flags (`P`/`X`), and `.greycard` sidecar badge indicators.
 */
@Composable
fun GreycardBottomFilmstripBar(
    state: GreycardUiState,
    viewModel: GreycardViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
            .background(DarkroomSurface)
            .border(1.dp, HairlineBorder)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Active Photo Rating & Pick/Reject Culling Controls
        Column(
            modifier = Modifier
                .width(175.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(4.dp))
                .background(PanelBackground)
                .border(1.dp, HairlineBorder, RoundedCornerShape(4.dp))
                .padding(6.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "CULL & RATE (${state.selectedPhoto.fileName})",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1
            )

            // 1-5 Star Rating Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (star in 1..5) {
                    val filled = star <= state.selectedPhoto.rating
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = "Rate $star stars",
                        tint = if (filled) SafelightAmber else TextMuted,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { viewModel.setRating(context, star) }
                            .testTag("rate_star_$star")
                    )
                }
            }

            // Pick (P) / Reject (X) Flag Pills
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                CullFlag.entries.forEach { flag ->
                    val active = state.selectedPhoto.cullFlag == flag
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (active) SafelightAmber.copy(alpha = 0.22f) else CarbonCanvas)
                            .border(
                                1.dp,
                                if (active) SafelightAmber else HairlineBorder,
                                RoundedCornerShape(3.dp)
                            )
                            .clickable { viewModel.setCullFlag(context, flag) }
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = flag.name.take(4),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) SafelightAmber else TextMuted
                        )
                    }
                }
            }
        }

        // Scrollable RAW Filmstrip Cards
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            state.photos.forEachIndexed { index, item ->
                val isSelected = index == state.selectedPhotoIndex
                Box(
                    modifier = Modifier
                        .width(142.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(CarbonCanvas)
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) SafelightAmber else HairlineBorder,
                            shape = RoundedCornerShape(4.dp)
                        )
                        .clickable { viewModel.selectPhoto(index) }
                        .testTag("filmstrip_item_$index")
                ) {
                    Image(
                        painter = painterResource(id = item.previewDrawableRes),
                        contentDescription = item.fileName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Top badge: .greycard sidecar indicator
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(CarbonCanvas.copy(alpha = 0.82f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = ".greycard",
                            style = MaterialTheme.typography.labelSmall,
                            color = Rec2020Cyan
                        )
                    }

                    // Bottom metadata strip
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(CarbonCanvas.copy(alpha = 0.85f))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.fileName,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = "${"★".repeat(item.rating)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SafelightAmber
                        )
                    }
                }
            }
        }
    }
}

/**
 * Interactive Modal inspecting the 5-Part Rust/Slint/wgpu/SAF Porting Blueprint and drop-in files
 * stored inside `/rust-greycard-android/` and `/app/src/main/java/com/example/bridge/`.
 */
@Composable
fun PortingBlueprintModalDialog(
    viewModel: GreycardViewModel,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize(0.92f)
                .border(1.dp, SafelightAmber, RoundedCornerShape(6.dp)),
            shape = RoundedCornerShape(6.dp),
            color = DarkroomSurface
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = "NDK Port Blueprint",
                            tint = SafelightAmber
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "JESSOLMSTEAD/GREYCARD -> ANDROID (AARCH64-LINUX-ANDROID) NDK BLUEPRINT",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Drop-in Rust workspace crates included at /rust-greycard-android/ + Kotlin JNI & SAF FD bridge",
                                style = MaterialTheme.typography.labelSmall,
                                color = Rec2020Cyan
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_blueprint_modal_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close Blueprint", tint = TextPrimary)
                    }
                }

                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(vertical = 8.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    viewModel.blueprintSections.forEach { section ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .background(PanelBackground)
                                .border(1.dp, HairlineBorder, RoundedCornerShape(4.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = section.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SafelightAmber
                                )
                                Text(
                                    text = section.codeFileInWorkspace,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Rec2020Cyan
                                )
                            }
                            Text(
                                text = "Target Repo Files: ${section.repoPaths}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Text(
                                text = section.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(CarbonCanvas)
                                    .border(1.dp, HairlineBorder, RoundedCornerShape(4.dp))
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = section.codeSnippet,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Rec2020Green
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ColorWheelGrade
import com.example.model.DevelopSection
import com.example.model.GreycardEditRecipe
import com.example.ui.theme.AiMaskMagenta
import com.example.ui.theme.CarbonCanvas
import com.example.ui.theme.DarkroomSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MiddleGrey18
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
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * Right-hand Develop & Scopes Dock of Greycard (`crates/greycard-slint/ui/app.slint`),
 * keeping all desktop RAW grading modules accessible in landscape mode.
 */
@Composable
fun GreycardRightDevelopDock(
    state: GreycardUiState,
    viewModel: GreycardViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val photo = state.selectedPhoto
    val recipe = photo.recipe

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(DarkroomSurface)
            .border(1.dp, HairlineBorder)
            .padding(8.dp)
    ) {
        // 1. Live Scopes (RGB Parade, Luma Waveform, Vectorscope, Rec.2020 Histogram)
        GreycardScopesWidget(
            activeMode = state.activeScopeMode,
            recipe = recipe,
            onSelectMode = viewModel::setScopeMode
        )

        Spacer(modifier = Modifier.height(6.dp))

        // 2. Module section selector bar (matching Greycard's desktop tool strip)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(PanelBackground)
                .border(1.dp, HairlineBorder, RoundedCornerShape(4.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val sectionIcons = listOf(
                DevelopSection.WHITE_BALANCE_TONE to Icons.Default.Tune,
                DevelopSection.TONE_CURVE to Icons.Default.ShowChart,
                DevelopSection.HSL_COLOR_MIXER to Icons.Default.Palette,
                DevelopSection.COLOR_WHEELS to Icons.Default.Colorize,
                DevelopSection.AI_MASKING_DENOISE to Icons.Default.AutoFixHigh,
                DevelopSection.LENS_SIDECAR to Icons.Default.Camera
            )
            sectionIcons.forEach { (section, icon) ->
                val isSelected = state.activeDevelopSection == section
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (isSelected) SafelightAmber.copy(alpha = 0.22f) else Color.Transparent)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) SafelightAmber else Color.Transparent,
                            shape = RoundedCornerShape(3.dp)
                        )
                        .clickable { viewModel.setDevelopSection(section) }
                        .testTag("develop_tab_${section.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = section.title,
                        tint = if (isSelected) SafelightAmber else TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Active module title & Rust crate path
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp, horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = state.activeDevelopSection.title.uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    color = SafelightAmber
                )
                Text(
                    text = "crate: ${state.activeDevelopSection.crateModule}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .background(PanelElevated)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(3.dp))
                    .clickable { viewModel.resetCurrentRecipe(context) }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("reset_recipe_button")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Reset Recipe",
                        tint = TextSecondary,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                }
            }
        }

        HorizontalDivider(color = HairlineBorder)

        // 3. Scrollable active parameter module
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (state.activeDevelopSection) {
                DevelopSection.WHITE_BALANCE_TONE -> WhiteBalanceAndTonePanel(
                    recipe = recipe,
                    onPick18GreyCard = { viewModel.apply18PercentGreyCardCalibration(context) },
                    onUpdate = { mutator -> viewModel.updateRecipe(context, mutator) }
                )

                DevelopSection.TONE_CURVE -> ToneCurvePanel(
                    recipe = recipe,
                    onUpdate = { mutator -> viewModel.updateRecipe(context, mutator) }
                )

                DevelopSection.HSL_COLOR_MIXER -> HslColorMixerPanel(
                    recipe = recipe,
                    onUpdate = { mutator -> viewModel.updateRecipe(context, mutator) }
                )

                DevelopSection.COLOR_WHEELS -> ColorGradingWheelsPanel(
                    recipe = recipe,
                    onUpdate = { mutator -> viewModel.updateRecipe(context, mutator) }
                )

                DevelopSection.AI_MASKING_DENOISE -> AiMaskingAndDenoisePanel(
                    recipe = recipe,
                    onUpdate = { mutator -> viewModel.updateRecipe(context, mutator) }
                )

                DevelopSection.LENS_SIDECAR -> LensAndSidecarInspectorPanel(
                    state = state,
                    onUpdate = { mutator -> viewModel.updateRecipe(context, mutator) },
                    onSyncSidecar = { viewModel.syncSidecarNow(context) }
                )
            }
        }
    }
}

@Composable
private fun WhiteBalanceAndTonePanel(
    recipe: GreycardEditRecipe,
    onPick18GreyCard: () -> Unit,
    onUpdate: ((GreycardEditRecipe) -> GreycardEditRecipe) -> Unit
) {
    // 18% Neutral Grey Card Eyedropper & Camera-Space WB Gains header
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MiddleGrey18)
                        .border(1.dp, TextPrimary.copy(alpha = 0.5f), RoundedCornerShape(2.dp))
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "WHITE BALANCE (CAMERA-SPACE GAINS)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .background(SafelightAmber.copy(alpha = 0.2f))
                    .border(1.dp, SafelightAmber, RoundedCornerShape(3.dp))
                    .clickable { onPick18GreyCard() }
                    .padding(horizontal = 8.dp, vertical = 3.dp)
                    .testTag("pick_18_greycard_button")
            ) {
                Text(
                    text = "Sample 18% Grey",
                    style = MaterialTheme.typography.labelSmall,
                    color = SafelightAmber
                )
            }
        }

        Text(
            text = String.format(
                Locale.US,
                "Gains [R: %.3f, G: %.3f, B: %.3f] -> Rec.2020 Matrix",
                recipe.wbRedGain,
                recipe.wbGreenGain,
                recipe.wbBlueGain
            ),
            style = MaterialTheme.typography.labelSmall,
            color = Rec2020Cyan
        )

        PrecisionDarkroomSlider(
            label = "Temp (K)",
            value = recipe.wbTempKelvin,
            valueRange = 2500f..10000f,
            unit = "K",
            decimals = 0,
            accentColor = SafelightAmber,
            onValueChange = { k ->
                val norm = (k - 5400f) / 4600f
                onUpdate {
                    it.copy(
                        wbTempKelvin = k,
                        wbRedGain = (2.10f + norm * 0.65f).coerceIn(1.0f, 3.5f),
                        wbBlueGain = (1.65f - norm * 0.55f).coerceIn(0.8f, 3.2f)
                    )
                }
            }
        )
        PrecisionDarkroomSlider(
            label = "Tint",
            value = recipe.wbTint,
            valueRange = -100f..100f,
            decimals = 0,
            accentColor = AiMaskMagenta,
            onValueChange = { t -> onUpdate { it.copy(wbTint = t) } }
        )
    }

    // Linear Rec.2020 Tone Stack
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
            text = "TONE (LINEAR REC.2020 WORKING SPACE)",
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary
        )
        PrecisionDarkroomSlider(
            label = "Exposure",
            value = recipe.exposureEv,
            valueRange = -4.0f..4.0f,
            unit = " EV",
            decimals = 2,
            onValueChange = { v -> onUpdate { it.copy(exposureEv = v) } }
        )
        PrecisionDarkroomSlider(
            label = "Contrast",
            value = recipe.contrast,
            valueRange = -100f..100f,
            onValueChange = { v -> onUpdate { it.copy(contrast = v) } }
        )
        PrecisionDarkroomSlider(
            label = "Highlights",
            value = recipe.highlights,
            valueRange = -100f..100f,
            onValueChange = { v -> onUpdate { it.copy(highlights = v) } }
        )
        PrecisionDarkroomSlider(
            label = "Shadows",
            value = recipe.shadows,
            valueRange = -100f..100f,
            onValueChange = { v -> onUpdate { it.copy(shadows = v) } }
        )
        PrecisionDarkroomSlider(
            label = "Whites",
            value = recipe.whites,
            valueRange = -100f..100f,
            onValueChange = { v -> onUpdate { it.copy(whites = v) } }
        )
        PrecisionDarkroomSlider(
            label = "Blacks",
            value = recipe.blacks,
            valueRange = -100f..100f,
            onValueChange = { v -> onUpdate { it.copy(blacks = v) } }
        )
    }

    // Presence Stack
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
            text = "PRESENCE & MICROCONTRAST",
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary
        )
        PrecisionDarkroomSlider(
            label = "Texture",
            value = recipe.texture,
            valueRange = -100f..100f,
            onValueChange = { v -> onUpdate { it.copy(texture = v) } }
        )
        PrecisionDarkroomSlider(
            label = "Clarity",
            value = recipe.clarity,
            valueRange = -100f..100f,
            onValueChange = { v -> onUpdate { it.copy(clarity = v) } }
        )
        PrecisionDarkroomSlider(
            label = "Dehaze",
            value = recipe.dehaze,
            valueRange = -100f..100f,
            onValueChange = { v -> onUpdate { it.copy(dehaze = v) } }
        )
        PrecisionDarkroomSlider(
            label = "Vibrance",
            value = recipe.vibrance,
            valueRange = -100f..100f,
            onValueChange = { v -> onUpdate { it.copy(vibrance = v) } }
        )
        PrecisionDarkroomSlider(
            label = "Saturation",
            value = recipe.saturation,
            valueRange = -100f..100f,
            onValueChange = { v -> onUpdate { it.copy(saturation = v) } }
        )
    }
}

@Composable
private fun ToneCurvePanel(
    recipe: GreycardEditRecipe,
    onUpdate: ((GreycardEditRecipe) -> GreycardEditRecipe) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(PanelBackground)
            .border(1.dp, HairlineBorder, RoundedCornerShape(4.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "REC.2020 SPLINE TONE CURVE",
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(CarbonCanvas)
                .border(1.dp, HairlineBorder, RoundedCornerShape(4.dp))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                // Quarter grid lines
                for (i in 1..3) {
                    drawLine(Color(0xFF23232B), Offset(w * i / 4f, 0f), Offset(w * i / 4f, h), 1f)
                    drawLine(Color(0xFF23232B), Offset(0f, h * i / 4f), Offset(w, h * i / 4f), 1f)
                }
                // Linear baseline diagonal
                drawLine(Color(0xFF424250), Offset(0f, h), Offset(w, 0f), 1.2f)

                // Parametric spline curve path
                val path = Path()
                path.moveTo(0f, h)
                val samples = 48
                for (i in 0..samples) {
                    val xNorm = i / samples.toFloat()
                    val sBoost = (recipe.curveShadows / 350f) * (1f - xNorm) * xNorm * 4f
                    val dBoost = (recipe.curveDarks / 300f) * kotlin.math.exp(-((xNorm - 0.28f) * (xNorm - 0.28f)) / 0.04f)
                    val lBoost = (recipe.curveLights / 300f) * kotlin.math.exp(-((xNorm - 0.68f) * (xNorm - 0.68f)) / 0.04f)
                    val hBoost = (recipe.curveHighlights / 350f) * xNorm * xNorm
                    val yNorm = (xNorm + sBoost + dBoost + lBoost + hBoost).coerceIn(0f, 1f)
                    path.lineTo(xNorm * w, h * (1f - yNorm))
                }
                drawPath(path, SafelightAmber, style = Stroke(width = 2.4f))
            }
        }

        PrecisionDarkroomSlider(
            label = "Highlights",
            value = recipe.curveHighlights,
            valueRange = -100f..100f,
            onValueChange = { v -> onUpdate { it.copy(curveHighlights = v) } }
        )
        PrecisionDarkroomSlider(
            label = "Lights",
            value = recipe.curveLights,
            valueRange = -100f..100f,
            onValueChange = { v -> onUpdate { it.copy(curveLights = v) } }
        )
        PrecisionDarkroomSlider(
            label = "Darks",
            value = recipe.curveDarks,
            valueRange = -100f..100f,
            onValueChange = { v -> onUpdate { it.copy(curveDarks = v) } }
        )
        PrecisionDarkroomSlider(
            label = "Shadows",
            value = recipe.curveShadows,
            valueRange = -100f..100f,
            onValueChange = { v -> onUpdate { it.copy(curveShadows = v) } }
        )
    }
}

@Composable
private fun HslColorMixerPanel(
    recipe: GreycardEditRecipe,
    onUpdate: ((GreycardEditRecipe) -> GreycardEditRecipe) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(PanelBackground)
            .border(1.dp, HairlineBorder, RoundedCornerShape(4.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "8-BAND HSL COLOR MIXER (SATURATION / LUMA)",
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary
        )
        val bandColors = listOf(
            Color(0xFFEF4444),
            Color(0xFFF97316),
            Color(0xFFEAB308),
            Color(0xFF22C55E),
            Color(0xFF06B6D4),
            Color(0xFF3B82F6),
            Color(0xFFA855F7),
            Color(0xFFEC4899)
        )
        recipe.hslBands.forEachIndexed { index, band ->
            PrecisionDarkroomSlider(
                label = "${band.channelName} Sat",
                value = band.saturation,
                valueRange = -100f..100f,
                accentColor = bandColors.getOrElse(index) { SafelightAmber },
                onValueChange = { newSat ->
                    onUpdate { current ->
                        val updatedBands = current.hslBands.toMutableList().apply {
                            set(index, band.copy(saturation = newSat))
                        }
                        current.copy(hslBands = updatedBands)
                    }
                }
            )
        }
    }
}

@Composable
private fun ColorGradingWheelsPanel(
    recipe: GreycardEditRecipe,
    onUpdate: ((GreycardEditRecipe) -> GreycardEditRecipe) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(PanelBackground)
            .border(1.dp, HairlineBorder, RoundedCornerShape(4.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "3-WAY COLOR GRADING WHEELS (SHADOWS / MID / HIGH)",
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ColorWheelVisualizer(grade = recipe.shadowWheel)
            ColorWheelVisualizer(grade = recipe.midtoneWheel)
            ColorWheelVisualizer(grade = recipe.highlightWheel)
        }

        PrecisionDarkroomSlider(
            label = "Shadow Hue",
            value = recipe.shadowWheel.hueDegrees,
            valueRange = 0f..360f,
            unit = "°",
            accentColor = Rec2020Blue,
            onValueChange = { h ->
                onUpdate { it.copy(shadowWheel = it.shadowWheel.copy(hueDegrees = h)) }
            }
        )
        PrecisionDarkroomSlider(
            label = "Shadow Sat",
            value = recipe.shadowWheel.saturation,
            valueRange = 0f..100f,
            accentColor = Rec2020Blue,
            onValueChange = { s ->
                onUpdate { it.copy(shadowWheel = it.shadowWheel.copy(saturation = s)) }
            }
        )
        PrecisionDarkroomSlider(
            label = "Highlight Hue",
            value = recipe.highlightWheel.hueDegrees,
            valueRange = 0f..360f,
            unit = "°",
            accentColor = SafelightAmber,
            onValueChange = { h ->
                onUpdate { it.copy(highlightWheel = it.highlightWheel.copy(hueDegrees = h)) }
            }
        )
        PrecisionDarkroomSlider(
            label = "Highlight Sat",
            value = recipe.highlightWheel.saturation,
            valueRange = 0f..100f,
            accentColor = SafelightAmber,
            onValueChange = { s ->
                onUpdate { it.copy(highlightWheel = it.highlightWheel.copy(saturation = s)) }
            }
        )
    }
}

@Composable
private fun ColorWheelVisualizer(grade: ColorWheelGrade) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(CarbonCanvas)
                .border(1.dp, HairlineBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f - 4f
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    brush = Brush.sweepGradient(
                        listOf(
                            Color.Red.copy(alpha = 0.35f),
                            Color.Yellow.copy(alpha = 0.35f),
                            Color.Green.copy(alpha = 0.35f),
                            Color.Cyan.copy(alpha = 0.35f),
                            Color.Blue.copy(alpha = 0.35f),
                            Color.Magenta.copy(alpha = 0.35f),
                            Color.Red.copy(alpha = 0.35f)
                        )
                    ),
                    radius = r,
                    center = center
                )
                val rad = Math.toRadians(grade.hueDegrees.toDouble())
                val dist = (grade.saturation / 100f).coerceIn(0f, 1f) * (r - 6f)
                val puck = Offset(
                    center.x + (dist * cos(rad)).toFloat(),
                    center.y + (dist * sin(rad)).toFloat()
                )
                drawLine(TextPrimary.copy(alpha = 0.5f), center, puck, 1.4f)
                drawCircle(TextPrimary, radius = 4.5f, center = puck)
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(grade.name, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

@Composable
private fun AiMaskingAndDenoisePanel(
    recipe: GreycardEditRecipe,
    onUpdate: ((GreycardEditRecipe) -> GreycardEditRecipe) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(PanelBackground)
            .border(1.dp, HairlineBorder, RoundedCornerShape(4.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "LOCAL AI MASKS (ONNX / ORT)",
                    style = MaterialTheme.typography.labelSmall,
                    color = AiMaskMagenta
                )
                Text(
                    text = "Lazy-loaded INT8/FP16 • Unloaded post-inference",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Overlay (M)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Spacer(modifier = Modifier.width(6.dp))
                Switch(
                    checked = recipe.showAiMaskOverlay,
                    onCheckedChange = { checked -> onUpdate { it.copy(showAiMaskOverlay = checked) } },
                    modifier = Modifier.testTag("ai_mask_overlay_switch")
                )
            }
        }

        recipe.aiMasks.forEachIndexed { idx, mask ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(CarbonCanvas)
                    .border(
                        1.dp,
                        if (mask.enabled) AiMaskMagenta.copy(alpha = 0.6f) else HairlineBorder,
                        RoundedCornerShape(4.dp)
                    )
                    .padding(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(mask.name, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        Text(
                            text = "${mask.modelType} • conf ${(mask.confidenceScore * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    Switch(
                        checked = mask.enabled,
                        onCheckedChange = { enabled ->
                            onUpdate { current ->
                                val list = current.aiMasks.toMutableList().apply {
                                    set(idx, mask.copy(enabled = enabled))
                                }
                                current.copy(aiMasks = list)
                            }
                        }
                    )
                }
                if (mask.enabled) {
                    PrecisionDarkroomSlider(
                        label = "Mask EV",
                        value = mask.exposureDelta,
                        valueRange = -2.0f..2.0f,
                        unit = " EV",
                        decimals = 2,
                        accentColor = AiMaskMagenta,
                        onValueChange = { ev ->
                            onUpdate { current ->
                                val list = current.aiMasks.toMutableList().apply {
                                    set(idx, mask.copy(exposureDelta = ev))
                                }
                                current.copy(aiMasks = list)
                            }
                        }
                    )
                }
            }
        }

        HorizontalDivider(color = HairlineBorder)
        Text(
            text = "AI RAW SENSOR DENOISE (BAYER / X-TRANS TILED 512×512)",
            style = MaterialTheme.typography.labelSmall,
            color = Rec2020Cyan
        )
        PrecisionDarkroomSlider(
            label = "AI Luma Denoise",
            value = recipe.aiRawDenoiseStrength,
            valueRange = 0f..100f,
            accentColor = Rec2020Cyan,
            onValueChange = { v -> onUpdate { it.copy(aiRawDenoiseStrength = v) } }
        )
        PrecisionDarkroomSlider(
            label = "Chroma Denoise",
            value = recipe.aiChromaDenoise,
            valueRange = 0f..100f,
            accentColor = Rec2020Cyan,
            onValueChange = { v -> onUpdate { it.copy(aiChromaDenoise = v) } }
        )
    }
}

@Composable
private fun LensAndSidecarInspectorPanel(
    state: GreycardUiState,
    onUpdate: ((GreycardEditRecipe) -> GreycardEditRecipe) -> Unit,
    onSyncSidecar: () -> Unit
) {
    val photo = state.selectedPhoto
    val recipe = photo.recipe
    val tomlPreview = recipe.toGreycardSidecarToml(
        rawFileName = photo.fileName,
        cameraModel = photo.cameraMakeModel,
        rating = photo.rating,
        flag = photo.cullFlag
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(PanelBackground)
            .border(1.dp, HairlineBorder, RoundedCornerShape(4.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "LENS PROFILE (${photo.lensModel})",
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary
        )
        PrecisionDarkroomSlider(
            label = "Vignette Comp",
            value = recipe.lensVignetteAmount,
            valueRange = -100f..100f,
            onValueChange = { v -> onUpdate { it.copy(lensVignetteAmount = v) } }
        )
        PrecisionDarkroomSlider(
            label = "Distortion",
            value = recipe.lensDistortionAmount,
            valueRange = -100f..100f,
            onValueChange = { v -> onUpdate { it.copy(lensDistortionAmount = v) } }
        )

        HorizontalDivider(color = HairlineBorder)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "ATOMIC SIDECAR (${photo.sidecarName})",
                    style = MaterialTheme.typography.labelSmall,
                    color = SafelightAmber
                )
                Text(
                    text = state.lastSidecarWriteResult?.message ?: "Ready for SAF atomic write + fsync",
                    style = MaterialTheme.typography.labelSmall,
                    color = Rec2020Green
                )
            }
            Button(
                onClick = onSyncSidecar,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SafelightAmber,
                    contentColor = CarbonCanvas
                ),
                modifier = Modifier.testTag("write_atomic_sidecar_button")
            ) {
                Icon(Icons.Default.Save, contentDescription = "Sync Sidecar", modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("fsync Sidecar", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(CarbonCanvas)
                .border(1.dp, HairlineBorder, RoundedCornerShape(4.dp))
                .padding(8.dp)
        ) {
            Text(
                text = tomlPreview,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
fun PrecisionDarkroomSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    unit: String = "",
    decimals: Int = 0,
    accentColor: Color = SafelightAmber,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            val formatted = if (decimals == 0) {
                "${value.toInt()}$unit"
            } else {
                String.format(Locale.US, "%.${decimals}f%s", value, unit)
            }
            Text(
                text = formatted,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                fontWeight = FontWeight.Medium
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = CarbonCanvas
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
        )
    }
}

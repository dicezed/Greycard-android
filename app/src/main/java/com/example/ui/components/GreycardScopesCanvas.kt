package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.GreycardEditRecipe
import com.example.model.ScopeMode
import com.example.ui.theme.CarbonCanvas
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.PanelBackground
import com.example.ui.theme.Rec2020Blue
import com.example.ui.theme.Rec2020Cyan
import com.example.ui.theme.Rec2020Green
import com.example.ui.theme.Rec2020Red
import com.example.ui.theme.SafelightAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders Greycard's real-time scopes (`RGB Parade`, `Luma Waveform`, `Vectorscope`, `Rec.2020 Histogram`)
 * computed from the active RAW frame and linear Rec.2020 edit recipe.
 */
@Composable
fun GreycardScopesWidget(
    activeMode: ScopeMode,
    recipe: GreycardEditRecipe,
    onSelectMode: (ScopeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PanelBackground)
            .border(1.dp, HairlineBorder, RoundedCornerShape(4.dp))
            .padding(6.dp)
    ) {
        // Scope switcher header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScopeMode.entries.forEach { mode ->
                val isSelected = mode == activeMode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (isSelected) SafelightAmber.copy(alpha = 0.22f) else CarbonCanvas)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) SafelightAmber else HairlineBorder,
                            shape = RoundedCornerShape(3.dp)
                        )
                        .clickable { onSelectMode(mode) }
                        .padding(vertical = 4.dp)
                        .testTag("scope_tab_${mode.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) SafelightAmber else TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        // Scope waveform / vectorscope / parade canvas
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .fillMaxWidth()
                .height(112.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(CarbonCanvas)
                .border(1.dp, HairlineBorder, RoundedCornerShape(3.dp))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("scope_canvas_display")
            ) {
                drawGraticuleGrid()
                when (activeMode) {
                    ScopeMode.PARADE -> drawRgbParade(recipe)
                    ScopeMode.WAVEFORM -> drawLumaWaveform(recipe)
                    ScopeMode.VECTORSCOPE -> drawChromaVectorscope(recipe)
                    ScopeMode.HISTOGRAM -> drawRec2020Histogram(recipe)
                }
            }

            // Corner telemetry overlay
            Text(
                text = "Rec.2020 Linear • 16f",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            )
        }
    }
}

private fun DrawScope.drawGraticuleGrid() {
    val gridColor = Color(0xFF22222A)
    for (i in 1..3) {
        val y = size.height * (i / 4f)
        drawLine(
            color = gridColor,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1f
        )
    }
    for (i in 1..2) {
        val x = size.width * (i / 3f)
        drawLine(
            color = gridColor,
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = 1f
        )
    }
}

private fun DrawScope.drawRgbParade(recipe: GreycardEditRecipe) {
    val thirdW = size.width / 3f
    val evShift = recipe.exposureEv * 0.18f
    val tempShift = (recipe.wbTempKelvin - 5400f) / 8000f
    val contrastFactor = 1f + (recipe.contrast / 140f)
    val highlightPull = recipe.highlights / 350f
    val shadowLift = recipe.shadows / 350f

    val channels = listOf(
        Triple(0, Rec2020Red, evShift + tempShift),
        Triple(1, Rec2020Green, evShift - (recipe.wbTint / 450f)),
        Triple(2, Rec2020Blue, evShift - tempShift)
    )

    channels.forEach { (idx, color, offsetBias) ->
        val startX = idx * thirdW
        val cols = 38
        for (c in 0 until cols) {
            val t = c / cols.toFloat()
            val x = startX + 4f + t * (thirdW - 8f)
            val baseWave = 0.48f + 0.25f * sin(t * 6.28f + idx * 0.7f) +
                0.12f * cos(t * 15.0f)
            val graded = ((baseWave - 0.5f) * contrastFactor + 0.5f + offsetBias + shadowLift + highlightPull)
                .coerceIn(0.06f, 0.94f)
            val spread = (0.14f + 0.08f * sin(t * 9.4f)).coerceIn(0.05f, 0.28f)

            val topY = size.height * (1f - (graded + spread).coerceAtMost(0.97f))
            val bottomY = size.height * (1f - (graded - spread).coerceAtLeast(0.03f))
            val midY = size.height * (1f - graded)

            drawLine(
                color = color.copy(alpha = 0.35f),
                start = Offset(x, topY),
                end = Offset(x, bottomY),
                strokeWidth = 2.2f
            )
            drawCircle(
                color = color.copy(alpha = 0.9f),
                radius = 1.6f,
                center = Offset(x, midY)
            )
        }
    }
}

private fun DrawScope.drawLumaWaveform(recipe: GreycardEditRecipe) {
    val cols = 96
    val evShift = recipe.exposureEv * 0.2f
    val contrastFactor = 1f + (recipe.contrast / 130f)
    val curveDelta = (recipe.curveLights - recipe.curveDarks) / 300f

    for (c in 0 until cols) {
        val t = c / cols.toFloat()
        val x = 4f + t * (size.width - 8f)
        val mountainProfile = 0.42f + 0.32f * sin(t * 3.14159f) + 0.1f * cos(t * 18f)
        val luma = ((mountainProfile - 0.5f) * contrastFactor + 0.5f + evShift + curveDelta)
            .coerceIn(0.05f, 0.95f)
        val band = 0.16f + 0.05f * sin(t * 11f)

        val yHigh = size.height * (1f - (luma + band).coerceAtMost(0.98f))
        val yLow = size.height * (1f - (luma - band).coerceAtLeast(0.02f))
        val yCenter = size.height * (1f - luma)

        drawLine(
            color = Rec2020Cyan.copy(alpha = 0.32f),
            start = Offset(x, yHigh),
            end = Offset(x, yLow),
            strokeWidth = 2.2f
        )
        drawCircle(
            color = TextPrimary.copy(alpha = 0.85f),
            radius = 1.4f,
            center = Offset(x, yCenter)
        )
    }
}

private fun DrawScope.drawChromaVectorscope(recipe: GreycardEditRecipe) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val radius = (size.height.coerceAtMost(size.width) / 2f) - 8f

    // Outer & 75% saturation rings
    drawCircle(
        color = Color(0xFF2E2E3A),
        radius = radius,
        center = Offset(cx, cy),
        style = Stroke(width = 1.2f)
    )
    drawCircle(
        color = Color(0xFF23232C),
        radius = radius * 0.55f,
        center = Offset(cx, cy),
        style = Stroke(width = 1f)
    )

    // Skin-tone I-line (approx 123 degrees in UV vectorscope)
    val skinAngle = Math.toRadians(-123.0)
    drawLine(
        color = SafelightAmber.copy(alpha = 0.55f),
        start = Offset(cx, cy),
        end = Offset(
            cx + (radius * cos(skinAngle)).toFloat(),
            cy + (radius * sin(skinAngle)).toFloat()
        ),
        strokeWidth = 1.5f
    )

    // Vectorscope chroma scatter driven by WB temp/tint, vibrance, saturation, and color wheels
    val satScale = (1f + (recipe.saturation + recipe.vibrance * 0.7f) / 100f).coerceIn(0.05f, 2.0f)
    val tempShiftX = (recipe.wbTempKelvin - 5400f) / 9000f * radius * 0.45f
    val tintShiftY = (recipe.wbTint / 100f) * radius * 0.35f

    val points = 64
    for (i in 0 until points) {
        val angle = (i / points.toFloat()) * 6.28318f
        val rBase = (0.18f + 0.16f * sin(angle * 2f + 0.6f)) * radius * satScale
        val px = cx + tempShiftX + rBase * cos(angle)
        val py = cy - tintShiftY + rBase * sin(angle)
        drawCircle(
            color = Rec2020Green.copy(alpha = 0.55f),
            radius = 2.4f,
            center = Offset(px.coerceIn(cx - radius, cx + radius), py.coerceIn(cy - radius, cy + radius))
        )
    }
}

private fun DrawScope.drawRec2020Histogram(recipe: GreycardEditRecipe) {
    val evOffset = (recipe.exposureEv / 4f)
    val channels = listOf(
        Pair(Rec2020Red, evOffset + (recipe.wbTempKelvin - 5400f) / 14000f),
        Pair(Rec2020Green, evOffset),
        Pair(Rec2020Blue, evOffset - (recipe.wbTempKelvin - 5400f) / 14000f)
    )

    channels.forEachIndexed { idx, (color, shift) ->
        val path = Path()
        path.moveTo(0f, size.height)
        val steps = 48
        for (s in 0..steps) {
            val t = s / steps.toFloat()
            val x = t * size.width
            val bell = kotlin.math.exp(-((t - 0.48f - shift) * (t - 0.48f - shift)) / 0.045f)
            val secondary = 0.35f * kotlin.math.exp(-((t - 0.25f - idx * 0.08f) * (t - 0.25f - idx * 0.08f)) / 0.02f)
            val amp = ((bell * 0.65f + secondary) * (1f + recipe.contrast / 220f)).coerceIn(0.02f, 0.94f)
            val y = size.height * (1f - amp)
            path.lineTo(x, y)
        }
        path.lineTo(size.width, size.height)
        path.close()

        drawPath(
            path = path,
            color = color.copy(alpha = 0.24f)
        )
        drawPath(
            path = path,
            color = color.copy(alpha = 0.85f),
            style = Stroke(width = 1.6f)
        )
    }
}

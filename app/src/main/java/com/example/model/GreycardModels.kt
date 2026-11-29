package com.example.model

import com.example.R
import java.util.Locale

enum class ScopeMode(val label: String) {
    PARADE("RGB Parade"),
    WAVEFORM("Luma Waveform"),
    VECTORSCOPE("Vectorscope"),
    HISTOGRAM("Rec.2020 Hist")
}

enum class DevelopSection(val title: String, val crateModule: String) {
    WHITE_BALANCE_TONE("WB & Basic Tone", "greycard-core::tone"),
    TONE_CURVE("Parametric & Point Curve", "greycard-core::curve"),
    HSL_COLOR_MIXER("8-Band HSL Color Mixer", "greycard-core::hsl"),
    COLOR_WHEELS("3-Way Color Grading Wheels", "greycard-gpu::grading"),
    AI_MASKING_DENOISE("Local AI Masks & Denoise", "greycard-ai::ort"),
    LENS_SIDECAR("Lens Profile & .greycard Sidecar", "greycard-lens / greycard-edit")
}

enum class CullFlag(val label: String) {
    UNFLAGGED("Unflagged"),
    PICK("Pick (P)"),
    REJECT("Reject (X)")
}

data class ColorWheelGrade(
    val name: String,
    val hueDegrees: Float = 0f,
    val saturation: Float = 0f,
    val luminance: Float = 0f
)

data class HslBandAdjustment(
    val channelName: String,
    val hueShift: Float = 0f,
    val saturation: Float = 0f,
    val luminance: Float = 0f
)

data class LocalAiMaskLayer(
    val id: String,
    val name: String,
    val modelType: String,
    val enabled: Boolean,
    val exposureDelta: Float,
    val tempDelta: Float,
    val clarityDelta: Float,
    val confidenceScore: Float
)

/**
 * Non-destructive edit state matching `crates/greycard-edit` (linear Rec.2020 working space,
 * camera-space white balance gains applied prior to color matrix).
 */
data class GreycardEditRecipe(
    // Camera-space WB gains (applied before color matrix per CLAUDE.md)
    val wbTempKelvin: Float = 5450f,
    val wbTint: Float = 4f,
    val wbRedGain: Float = 2.142f,
    val wbGreenGain: Float = 1.000f,
    val wbBlueGain: Float = 1.628f,

    // Linear Rec.2020 Tone
    val exposureEv: Float = 0.25f,
    val contrast: Float = 12f,
    val highlights: Float = -28f,
    val shadows: Float = 34f,
    val whites: Float = 8f,
    val blacks: Float = -10f,
    val texture: Float = 14f,
    val clarity: Float = 16f,
    val dehaze: Float = 6f,
    val vibrance: Float = 18f,
    val saturation: Float = 4f,

    // Parametric Tone Curve (Shadows, Darks, Lights, Highlights in -100..+100)
    val curveShadows: Float = -6f,
    val curveDarks: Float = -10f,
    val curveLights: Float = 14f,
    val curveHighlights: Float = 8f,

    // 3-Way Color Grading Wheels
    val shadowWheel: ColorWheelGrade = ColorWheelGrade("Shadows", hueDegrees = 218f, saturation = 18f, luminance = -4f),
    val midtoneWheel: ColorWheelGrade = ColorWheelGrade("Midtones", hueDegrees = 38f, saturation = 10f, luminance = 2f),
    val highlightWheel: ColorWheelGrade = ColorWheelGrade("Highlights", hueDegrees = 42f, saturation = 24f, luminance = 6f),

    // 8-Channel HSL Mixer
    val hslBands: List<HslBandAdjustment> = listOf(
        HslBandAdjustment("Red", hueShift = 4f, saturation = 8f, luminance = -2f),
        HslBandAdjustment("Orange", hueShift = 2f, saturation = 14f, luminance = 6f),
        HslBandAdjustment("Yellow", hueShift = -6f, saturation = 6f, luminance = 4f),
        HslBandAdjustment("Green", hueShift = 8f, saturation = -12f, luminance = -6f),
        HslBandAdjustment("Aqua", hueShift = 4f, saturation = 10f, luminance = 0f),
        HslBandAdjustment("Blue", hueShift = -4f, saturation = 16f, luminance = -8f),
        HslBandAdjustment("Purple", hueShift = 0f, saturation = -6f, luminance = 0f),
        HslBandAdjustment("Magenta", hueShift = 0f, saturation = -4f, luminance = 0f)
    ),

    // Local AI Masking & Sensor Denoising (crates/greycard-ai)
    val aiRawDenoiseStrength: Float = 42f,
    val aiChromaDenoise: Float = 65f,
    val showAiMaskOverlay: Boolean = false,
    val aiMasks: List<LocalAiMaskLayer> = listOf(
        LocalAiMaskLayer(
            id = "mask_subject",
            name = "AI Subject / Peak Ridge",
            modelType = "greycard-sam2-tiny.onnx (INT8)",
            enabled = true,
            exposureDelta = 0.45f,
            tempDelta = 350f,
            clarityDelta = 22f,
            confidenceScore = 0.97f
        ),
        LocalAiMaskLayer(
            id = "mask_sky",
            name = "AI Sky Segmentation",
            modelType = "greycard-sky-seg.onnx (FP16)",
            enabled = true,
            exposureDelta = -0.35f,
            tempDelta = -220f,
            clarityDelta = 10f,
            confidenceScore = 0.99f
        ),
        LocalAiMaskLayer(
            id = "mask_foreground",
            name = "Linear Gradient (Foreground)",
            modelType = "parametric-mask-wgsl",
            enabled = true,
            exposureDelta = 0.30f,
            tempDelta = 0f,
            clarityDelta = 12f,
            confidenceScore = 1.0f
        )
    ),

    // Lens Corrections (crates/greycard-lens)
    val lensProfileEnabled: Boolean = true,
    val chromaticAberrationFix: Boolean = true,
    val lensVignetteAmount: Float = 18f,
    val lensDistortionAmount: Float = 4f
) {
    /**
     * Serializes the non-destructive edit recipe to the `.greycard` TOML sidecar format
     * stored alongside the original RAW file.
     */
    fun toGreycardSidecarToml(rawFileName: String, cameraModel: String, rating: Int, flag: CullFlag): String {
        return buildString {
            appendLine("# greycard non-destructive sidecar (GPL-3.0-or-later)")
            appendLine("# working_space = \"Linear Rec.2020\" (crates/greycard-core::color::WORKING_SPACE)")
            appendLine("schema_version = 4")
            appendLine("source_raw = \"$rawFileName\"")
            appendLine("camera_model = \"$cameraModel\"")
            appendLine("rating = $rating")
            appendLine("flag = \"${flag.name.lowercase()}\"")
            appendLine()
            appendLine("[white_balance]")
            appendLine(String.format(Locale.US, "temp_kelvin = %.1f", wbTempKelvin))
            appendLine(String.format(Locale.US, "tint = %.2f", wbTint))
            appendLine(String.format(Locale.US, "camera_space_gains = [%.4f, %.4f, %.4f]", wbRedGain, wbGreenGain, wbBlueGain))
            appendLine()
            appendLine("[tone_rec2020]")
            appendLine(String.format(Locale.US, "exposure_ev = %.3f", exposureEv))
            appendLine(String.format(Locale.US, "contrast = %.1f", contrast))
            appendLine(String.format(Locale.US, "highlights = %.1f", highlights))
            appendLine(String.format(Locale.US, "shadows = %.1f", shadows))
            appendLine(String.format(Locale.US, "whites = %.1f", whites))
            appendLine(String.format(Locale.US, "blacks = %.1f", blacks))
            appendLine(String.format(Locale.US, "texture = %.1f", texture))
            appendLine(String.format(Locale.US, "clarity = %.1f", clarity))
            appendLine(String.format(Locale.US, "dehaze = %.1f", dehaze))
            appendLine(String.format(Locale.US, "vibrance = %.1f", vibrance))
            appendLine(String.format(Locale.US, "saturation = %.1f", saturation))
            appendLine()
            appendLine("[parametric_curve]")
            appendLine(String.format(Locale.US, "shadows = %.1f", curveShadows))
            appendLine(String.format(Locale.US, "darks = %.1f", curveDarks))
            appendLine(String.format(Locale.US, "lights = %.1f", curveLights))
            appendLine(String.format(Locale.US, "highlights = %.1f", curveHighlights))
            appendLine()
            appendLine("[color_wheels]")
            appendLine(String.format(Locale.US, "shadows = { hue = %.1f, sat = %.1f, luma = %.1f }", shadowWheel.hueDegrees, shadowWheel.saturation, shadowWheel.luminance))
            appendLine(String.format(Locale.US, "midtones = { hue = %.1f, sat = %.1f, luma = %.1f }", midtoneWheel.hueDegrees, midtoneWheel.saturation, midtoneWheel.luminance))
            appendLine(String.format(Locale.US, "highlights = { hue = %.1f, sat = %.1f, luma = %.1f }", highlightWheel.hueDegrees, highlightWheel.saturation, highlightWheel.luminance))
            appendLine()
            appendLine("[ai_pipeline]")
            appendLine(String.format(Locale.US, "raw_sensor_denoise = %.1f", aiRawDenoiseStrength))
            appendLine(String.format(Locale.US, "chroma_denoise = %.1f", aiChromaDenoise))
            appendLine("active_masks = ${aiMasks.count { it.enabled }}")
            appendLine()
            appendLine("[lens_correction]")
            appendLine("profile_enabled = $lensProfileEnabled")
            appendLine("tca_correction = $chromaticAberrationFix")
            appendLine(String.format(Locale.US, "vignette = %.1f", lensVignetteAmount))
            appendLine(String.format(Locale.US, "distortion = %.1f", lensDistortionAmount))
        }
    }
}

/**
 * Represents a RAW photo frame in the Greycard filmstrip & library index (`crates/greycard-library`).
 */
data class RawPhotoItem(
    val id: String,
    val fileName: String,
    val sidecarName: String,
    val cameraMakeModel: String,
    val lensModel: String,
    val iso: Int,
    val shutterSpeed: String,
    val aperture: String,
    val focalLength: String,
    val dimensionsPx: String,
    val rawBitDepth: String,
    val fileSizeMb: Float,
    val previewDrawableRes: Int,
    val rating: Int = 4,
    val cullFlag: CullFlag = CullFlag.PICK,
    val hasExternalSafUri: Boolean = false,
    val safUriString: String = "content://com.android.externalstorage.documents/tree/primary%3ADCIM%2F100RAW",
    val recipe: GreycardEditRecipe = GreycardEditRecipe()
) {
    val stem: String
        get() = fileName.substringBeforeLast('.')
}

data class PortingBlueprintSection(
    val number: Int,
    val title: String,
    val repoPaths: String,
    val summary: String,
    val codeFileInWorkspace: String,
    val codeSnippet: String
)

object SampleRawCatalog {
    fun defaultFilmstrip(): List<RawPhotoItem> = listOf(
        RawPhotoItem(
            id = "raw_01",
            fileName = "DSC09412.ARW",
            sidecarName = "DSC09412.greycard",
            cameraMakeModel = "SONY ILCE-7RM5",
            lensModel = "FE 24-70mm F2.8 GM II",
            iso = 100,
            shutterSpeed = "1/40s",
            aperture = "f/8.0",
            focalLength = "35mm",
            dimensionsPx = "9504 × 6336 (60.2 MP)",
            rawBitDepth = "14-bit Lossless Compressed RGGB",
            fileSizeMb = 71.4f,
            previewDrawableRes = R.drawable.img_raw_sample_alpine_1795938944536,
            rating = 5,
            cullFlag = CullFlag.PICK,
            recipe = GreycardEditRecipe(
                wbTempKelvin = 5650f,
                wbTint = 6f,
                exposureEv = 0.30f,
                contrast = 16f,
                highlights = -34f,
                shadows = 38f,
                vibrance = 22f
            )
        ),
        RawPhotoItem(
            id = "raw_02",
            fileName = "_Z8_3184.NEF",
            sidecarName = "_Z8_3184.greycard",
            cameraMakeModel = "NIKON Z 8",
            lensModel = "NIKKOR Z 14-24mm f/2.8 S",
            iso = 64,
            shutterSpeed = "2.5s",
            aperture = "f/11.0",
            focalLength = "16mm",
            dimensionsPx = "8256 × 5504 (45.4 MP)",
            rawBitDepth = "14-bit Linear Rec.2020 Matrix",
            fileSizeMb = 54.8f,
            previewDrawableRes = R.drawable.img_raw_sample_coast_1795938967033,
            rating = 4,
            cullFlag = CullFlag.PICK,
            recipe = GreycardEditRecipe(
                wbTempKelvin = 4750f,
                wbTint = -4f,
                exposureEv = 0.15f,
                contrast = 20f,
                highlights = -42f,
                shadows = 28f,
                dehaze = 16f,
                vibrance = 14f
            )
        ),
        RawPhotoItem(
            id = "raw_03",
            fileName = "L1004829.DNG",
            sidecarName = "L1004829.greycard",
            cameraMakeModel = "LEICA M11",
            lensModel = "APO-Summicron-M 50mm f/2 ASPH.",
            iso = 64,
            shutterSpeed = "1/125s",
            aperture = "f/4.0",
            focalLength = "50mm",
            dimensionsPx = "9528 × 6328 (60.3 MP)",
            rawBitDepth = "14-bit Uncompressed DNG (18% Grey Ref)",
            fileSizeMb = 82.1f,
            previewDrawableRes = R.drawable.img_raw_sample_studio_1795938968220,
            rating = 5,
            cullFlag = CullFlag.PICK,
            recipe = GreycardEditRecipe(
                wbTempKelvin = 5200f,
                wbTint = 0f,
                exposureEv = 0.0f,
                contrast = 8f,
                highlights = -12f,
                shadows = 16f,
                clarity = 20f,
                vibrance = 6f
            )
        )
    )
}

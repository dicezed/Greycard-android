// crates/greycard-gpu/src/android_wgpu.rs
// Android GPU (Qualcomm Adreno / ARM Mali / Samsung Xclipse) & RAM Guardrails for greycard-gpu

use wgpu::{Backends, DeviceDescriptor, Features, Instance, InstanceDescriptor, Limits, PowerPreference};

/// Memory budget configuration tuned for Android devices so decoding 45MP-61MP RAW files
/// (e.g. Sony A7R V `.ARW`, Nikon Z8 `.NEF`, Canon R5 `.CR3`) alongside local AI ONNX models
/// never triggers Android's `lmkd` (Low Memory Killer Daemon).
#[derive(Debug, Clone)]
pub struct AndroidGpuMemoryBudget {
    /// Maximum concurrent full-resolution linear Rec.2020 `Rgba16Float` textures in VRAM.
    pub max_full_res_vram_textures: usize,
    /// Viewport interactive preview long-edge cap while dragging sliders (e.g. 2560px).
    /// Full resolution is rendered via tiled compute only on 1:1 zoom or Export.
    pub interactive_preview_max_edge: u32,
    /// Tile dimension for full-resolution export and AI denoising passes (512x512 with 32px overlap).
    pub compute_tile_size: u32,
    /// Unload ONNX Runtime (`greycard-ai`) session immediately after mask/denoise inference completes.
    pub unload_onnx_after_inference: bool,
}

impl Default for AndroidGpuMemoryBudget {
    fn default() -> Self {
        Self {
            max_full_res_vram_textures: 1,
            interactive_preview_max_edge: 2560,
            compute_tile_size: 512,
            unload_onnx_after_inference: true,
        }
    }
}

/// Initializes `wgpu` on Android with Vulkan 1.1+ as primary backend and OpenGL ES 3.2 fallback,
/// clamping storage buffer and compute workgroup limits to match Qualcomm Adreno & ARM Mali hardware.
pub async fn init_android_wgpu_device() -> Result<(Instance, wgpu::Adapter, wgpu::Device, wgpu::Queue), String> {
    let instance = Instance::new(&InstanceDescriptor {
        backends: Backends::VULKAN | Backends::GL,
        ..Default::default()
    });

    let adapter = instance
        .request_adapter(&wgpu::RequestAdapterOptions {
            power_preference: PowerPreference::HighPerformance,
            compatible_surface: None,
            force_fallback_adapter: false,
        })
        .await
        .ok_or_else(|| "No Vulkan or OpenGL ES 3.2 GPU adapter found on Android device".to_string())?;

    let adapter_limits = adapter.limits();
    let adapter_features = adapter.features();

    // Request texture compression / float32 filterable only if supported by the mobile GPU driver
    let mut required_features = Features::empty();
    if adapter_features.contains(Features::FLOAT32_FILTERABLE) {
        required_features |= Features::FLOAT32_FILTERABLE;
    }
    if adapter_features.contains(Features::TEXTURE_ADAPTER_SPECIFIC_FORMAT_FEATURES) {
        required_features |= Features::TEXTURE_ADAPTER_SPECIFIC_FORMAT_FEATURES;
    }

    // Clamp max texture dimension to 4096 or 8192 based on Adreno/Mali limits
    let safe_limits = Limits {
        max_texture_dimension_2d: adapter_limits.max_texture_dimension_2d.min(8192),
        max_storage_buffer_binding_size: adapter_limits.max_storage_buffer_binding_size.min(128 * 1024 * 1024),
        max_compute_workgroup_size_x: adapter_limits.max_compute_workgroup_size_x.min(256),
        max_compute_workgroup_size_y: adapter_limits.max_compute_workgroup_size_y.min(256),
        max_compute_invocations_per_workgroup: adapter_limits
            .max_compute_invocations_per_workgroup
            .min(256),
        ..Limits::downlevel_defaults()
    };

    let (device, queue) = adapter
        .request_device(
            &DeviceDescriptor {
                label: Some("greycard-gpu-android-device"),
                required_features,
                required_limits: safe_limits,
                memory_hints: wgpu::MemoryHints::MemoryUsage,
            },
            None,
        )
        .await
        .map_err(|e| format!("Failed to create wgpu Device on Android: {}", e))?;

    Ok((instance, adapter, device, queue))
}

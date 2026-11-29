// crates/greycard-slint/build.rs
use std::env;
use std::path::PathBuf;

fn main() {
    println!("cargo:rerun-if-changed=ui/");
    println!("cargo:rerun-if-changed=ui/app.slint");

    let target_os = env::var("CARGO_CFG_TARGET_OS").unwrap_or_default();

    // Keep the exact desktop darkroom styling ("fluent-dark" / custom darkroom palette)
    // across both Desktop and Android so Slint does not switch to mobile-material touch widgets.
    let config = slint_build::CompilerConfiguration::new()
        .with_style("fluent-dark".into())
        .with_include_paths(vec![PathBuf::from("ui"), PathBuf::from("ui/components")]);

    slint_build::compile_with_config("ui/app.slint", config)
        .expect("Failed to compile crates/greycard-slint/ui/app.slint");

    if target_os == "android" {
        // Ensure C++ runtime & Vulkan / EGL symbols link cleanly on aarch64-linux-android
        println!("cargo:rustc-link-lib=android");
        println!("cargo:rustc-link-lib=log");
        println!("cargo:rustc-link-lib=EGL");
        println!("cargo:rustc-link-lib=GLESv3");
        println!("cargo:rustc-link-lib=vulkan");
    }
}

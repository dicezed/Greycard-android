// crates/greycard-library/src/android_saf.rs
// Storage Access Framework (SAF) File-Descriptor & Atomic Sidecar Bridge for jessolmstead/greycard
//
// On Android 10+ (Scoped Storage), SD cards, USB-C OTG CFexpress/SD readers, and user folders
// cannot be opened via `std::fs::File::open(path)` or written via `std::fs::rename(tmp, dst)`.
// Instead, Kotlin opens a `ParcelFileDescriptor` via `ContentResolver.openFileDescriptor(uri, mode)`,
// detaches the raw OS file descriptor (`detachFd()`), and passes the integer `raw_fd` across JNI.

use std::fs::File;
use std::io::{BufReader, Read, Seek, SeekFrom, Write};
#[cfg(unix)]
use std::os::fd::FromRawFd;

use serde::{Deserialize, Serialize};

/// Represents a RAW image + optional sidecar entry enumerated from an Android SAF DocumentTree.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SafFolderEntry {
    pub document_uri: String,
    pub display_name: String,
    pub mime_type: String,
    pub size_bytes: u64,
    pub last_modified_ms: i64,
    pub is_raw: bool,
    pub is_sidecar: bool,
    pub stem: String,
}

/// Converts a detached Android `ParcelFileDescriptor.detachFd()` into a safe Rust `std::fs::File`
/// that automatically closes the OS file descriptor when dropped.
///
/// Works seamlessly with `rawler::decode::Decoder` and `rusqlite` / sidecar parsing because
/// Android's `ContentResolver` backs local/USB/SD document URIs with real seekable Linux FDs.
#[cfg(unix)]
pub fn file_from_detached_saf_fd(raw_fd: i32) -> std::io::Result<File> {
    if raw_fd < 0 {
        return Err(std::io::Error::new(
            std::io::ErrorKind::InvalidInput,
            format!("Invalid detached SAF file descriptor: {}", raw_fd),
        ));
    }
    // SAFETY: `raw_fd` was obtained via `ParcelFileDescriptor.detachFd()` on the Kotlin side,
    // which transfers exclusive ownership of the open POSIX file descriptor to Rust.
    let mut file = unsafe { File::from_raw_fd(raw_fd) };
    file.seek(SeekFrom::Start(0))?;
    Ok(file)
}

/// Streams a RAW photo (`.CR3`, `.NEF`, `.ARW`, `.DNG`, `.RAF`, `.ORF`, `.RW2`) from a detached
/// SAF file descriptor directly into `greycard-core` / `rawler`.
#[cfg(unix)]
pub fn read_raw_bytes_from_saf_fd(raw_fd: i32, max_bytes: usize) -> std::io::Result<Vec<u8>> {
    let file = file_from_detached_saf_fd(raw_fd)?;
    let metadata_len = file.metadata().map(|m| m.len() as usize).unwrap_or(32 * 1024 * 1024);
    if metadata_len > max_bytes {
        return Err(std::io::Error::new(
            std::io::ErrorKind::OutOfMemory,
            format!(
                "RAW file size ({} MB) exceeds Android RAM guardrail ({} MB)",
                metadata_len / (1024 * 1024),
                max_bytes / (1024 * 1024)
            ),
        ));
    }
    let mut reader = BufReader::with_capacity(256 * 1024, file);
    let mut buffer = Vec::with_capacity(metadata_len);
    reader.read_to_end(&mut buffer)?;
    Ok(buffer)
}

/// Atomically writes a serialized `.greycard` or `.xmp` sidecar payload into a detached writable
/// SAF file descriptor (`mode = "rwt"`), flushing and `fsync`-ing before closing.
///
/// Note on Atomic Sidecar Writes on Android SAF:
/// For full crash-safety when updating an existing sidecar on a removable USB OTG drive:
/// 1. Kotlin creates or opens `<IMG_0001>.greycard.tmp` in the same `DocumentTree`, passes its FD here.
/// 2. Rust writes the complete TOML/JSON/XMP payload and calls `file.sync_all()` (`fsync`).
/// 3. Kotlin swaps `<IMG_0001>.greycard.tmp` into `<IMG_0001>.greycard` (or truncates & copies after `sync_all`).
#[cfg(unix)]
pub fn write_sidecar_atomic_to_saf_fd(raw_fd: i32, payload: &[u8]) -> std::io::Result<()> {
    let mut file = file_from_detached_saf_fd(raw_fd)?;
    file.set_len(0)?;
    file.seek(SeekFrom::Start(0))?;
    file.write_all(payload)?;
    file.flush()?;
    file.sync_all()?;
    Ok(())
}

// SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
// SPDX-License-Identifier: Apache-2.0

//! Kernel nodes, read and written the way the Kotlin engine did with `File.readText` and
//! `File.writeText`. Every path is an absolute device path; tests point [Sys] at a temporary
//! directory that stands in for `/`.

use std::fs;
use std::io::{self, Write};
use std::path::{Path, PathBuf};

/// The file system the engine sees.
#[derive(Clone, Debug)]
pub struct Sys {
    root: PathBuf,
}

impl Default for Sys {
    fn default() -> Self {
        Self { root: PathBuf::from("/") }
    }
}

impl Sys {
    /// A file system whose `/` is `root` (tests).
    pub fn rooted(root: impl Into<PathBuf>) -> Self {
        Self { root: root.into() }
    }

    /// Where the device path `path` is on this file system.
    pub fn path(&self, path: &str) -> PathBuf {
        self.root.join(path.trim_start_matches('/'))
    }

    /// The whole node, untrimmed, or None when it cannot be read.
    pub fn read_raw(&self, path: &str) -> Option<String> {
        fs::read_to_string(self.path(path)).ok()
    }

    /// The node with surrounding white space removed (`readText().trim()`).
    pub fn read(&self, path: &str) -> Option<String> {
        self.read_raw(path).map(|s| s.trim().to_string())
    }

    /// The white space separated words of the node, empty when it cannot be read.
    pub fn words(&self, path: &str) -> Vec<String> {
        self.read_raw(path)
            .map(|s| s.split_whitespace().map(str::to_string).collect())
            .unwrap_or_default()
    }

    /// Writes `value` to an existing node without creating it, like `File.writeText` on sysfs.
    pub fn write(&self, path: &str, value: &str) -> io::Result<()> {
        let mut file = fs::OpenOptions::new().write(true).truncate(true).open(self.path(path))?;
        file.write_all(value.as_bytes())
    }

    /// The entries of a directory, by name.
    pub fn list(&self, path: &str) -> Vec<String> {
        fs::read_dir(self.path(path))
            .map(|dir| {
                dir.filter_map(|e| e.ok())
                    .filter_map(|e| e.file_name().into_string().ok())
                    .collect()
            })
            .unwrap_or_default()
    }

    /// True when the node or directory exists.
    pub fn exists(&self, path: &str) -> bool {
        Path::new(&self.path(path)).exists()
    }
}

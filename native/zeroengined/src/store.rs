// SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
// SPDX-License-Identifier: Apache-2.0

//! What a node held before the daemon first wrote it ("orig") and what the daemon wrote last
//! ("mine"), kept on disk so that a daemon that dies, or a phone that loses power mid game, has
//! them put back by the next start. The same two maps `GameSkinLoop.kt` kept in its preferences.
//!
//! One line per entry, `orig<TAB>node<TAB>value` or `mine<TAB>node<TAB>value`; node paths and
//! values never hold a tab or a newline (sysfs values are trimmed). Written to a temporary file
//! and renamed over the old one, and only when something changed.

use std::collections::BTreeMap;
use std::fs;
use std::io::Write;
use std::path::PathBuf;

use log::warn;

/// The saved limits, see the module documentation.
#[derive(Debug, Default)]
pub struct Store {
    path: Option<PathBuf>,
    orig: BTreeMap<String, String>,
    mine: BTreeMap<String, String>,
}

impl Store {
    /// A store kept at `path`, loaded from it when it exists.
    pub fn open(path: impl Into<PathBuf>) -> Self {
        let path = path.into();
        let mut store = Self { path: Some(path.clone()), ..Self::default() };
        if let Ok(text) = fs::read_to_string(&path) {
            for line in text.lines() {
                let mut parts = line.splitn(3, '\t');
                match (parts.next(), parts.next(), parts.next()) {
                    (Some("orig"), Some(n), Some(v)) => {
                        store.orig.insert(n.to_string(), v.to_string());
                    }
                    (Some("mine"), Some(n), Some(v)) => {
                        store.mine.insert(n.to_string(), v.to_string());
                    }
                    _ => {}
                }
            }
        }
        store
    }

    /// A store only in memory (tests).
    pub fn memory() -> Self {
        Self::default()
    }

    /// True when nothing is saved.
    pub fn is_empty(&self) -> bool {
        self.orig.is_empty() && self.mine.is_empty()
    }

    /// Node to the value it held before the first write.
    pub fn orig(&self) -> &BTreeMap<String, String> {
        &self.orig
    }

    /// The value last written to `node`.
    pub fn mine(&self, node: &str) -> Option<&str> {
        self.mine.get(node).map(String::as_str)
    }

    /// Saves what `node` held before.
    pub fn set_orig(&mut self, node: &str, value: &str) {
        if self.orig.get(node).map(String::as_str) != Some(value) {
            self.orig.insert(node.to_string(), clean(value));
            self.save();
        }
    }

    /// Saves what was written to `node`.
    pub fn set_mine(&mut self, node: &str, value: &str) {
        if self.mine.get(node).map(String::as_str) != Some(value) {
            self.mine.insert(node.to_string(), clean(value));
            self.save();
        }
    }

    /// Forgets everything.
    pub fn clear(&mut self) {
        if !self.is_empty() {
            self.orig.clear();
            self.mine.clear();
            self.save();
        }
    }

    fn save(&self) {
        let Some(path) = &self.path else { return };
        let mut text = String::new();
        for (n, v) in &self.orig {
            text.push_str(&format!("orig\t{n}\t{v}\n"));
        }
        for (n, v) in &self.mine {
            text.push_str(&format!("mine\t{n}\t{v}\n"));
        }
        let tmp = path.with_extension("tmp");
        let result = (|| -> std::io::Result<()> {
            let mut f = fs::File::create(&tmp)?;
            f.write_all(text.as_bytes())?;
            f.sync_all()?;
            fs::rename(&tmp, path)
        })();
        if let Err(e) = result {
            warn!("Cannot save {}: {e}", path.display());
        }
    }
}

fn clean(value: &str) -> String {
    value.replace(['\t', '\n', '\r'], " ")
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn survives_a_reopen() {
        let dir = crate::testutil::TempDir::new();
        let path = dir.path().join("state");
        let mut s = Store::open(&path);
        s.set_orig("/sys/a", "1000");
        s.set_mine("/sys/a", "900");
        let s = Store::open(&path);
        assert_eq!(s.orig().get("/sys/a").map(String::as_str), Some("1000"));
        assert_eq!(s.mine("/sys/a"), Some("900"));
        let mut s = s;
        s.clear();
        assert!(Store::open(&path).is_empty());
    }
}

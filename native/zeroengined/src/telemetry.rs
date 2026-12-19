// SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
// SPDX-License-Identifier: Apache-2.0

//! One CSV per game session held by the skin loop: what the controller saw and what it set, every
//! tick, for tuning the loop from real games instead of guesses. Kept in
//! `/data/misc/zeroengine/skin`, the newest [KEEP] files only.

use std::fs;
use std::io::Write;
use std::path::{Path, PathBuf};
use std::time::{SystemTime, UNIX_EPOCH};

use log::warn;

const KEEP: usize = 20;

/// The CSV of one game session.
pub struct Telemetry {
    file: Option<fs::File>,
}

impl Telemetry {
    /// Starts a session file for `pkg` in `dir` with one column per capped node.
    pub fn start(dir: &Path, pkg: &str, target_mc: i64, nodes: &[String]) -> Self {
        let file = (|| -> std::io::Result<fs::File> {
            fs::create_dir_all(dir)?;
            prune(dir);
            let secs = SystemTime::now().duration_since(UNIX_EPOCH).map(|d| d.as_secs()).unwrap_or(0);
            let name: String = pkg
                .chars()
                .map(|c| if c.is_ascii_alphanumeric() || c == '.' || c == '_' { c } else { '_' })
                .collect();
            let mut f = fs::File::create(dir.join(format!("{secs}-{name}.csv")))?;
            let mut header = format!("# target_mc={target_mc}\nuptime_ms,skin_mc,output,emergency");
            for n in nodes {
                header.push(',');
                header.push_str(n);
            }
            header.push('\n');
            f.write_all(header.as_bytes())?;
            Ok(f)
        })();
        match file {
            Ok(f) => Self { file: Some(f) },
            Err(e) => {
                warn!("No skin telemetry for {pkg}: {e}");
                Self { file: None }
            }
        }
    }

    /// No file (no game, or the directory cannot be written).
    pub fn none() -> Self {
        Self { file: None }
    }

    /// Adds one tick.
    pub fn row(&mut self, uptime_ms: u64, skin_mc: i64, output: f64, emergency: bool, caps: &[String]) {
        let Some(f) = self.file.as_mut() else { return };
        let mut line = format!("{uptime_ms},{skin_mc},{output:.4},{}", emergency as u8);
        for c in caps {
            line.push(',');
            line.push_str(c);
        }
        line.push('\n');
        if f.write_all(line.as_bytes()).is_err() {
            self.file = None;
        }
    }
}

/// Leaves room for one more file: removes the oldest beyond KEEP - 1.
fn prune(dir: &Path) {
    let mut files: Vec<PathBuf> = fs::read_dir(dir)
        .map(|d| {
            d.filter_map(|e| e.ok())
                .map(|e| e.path())
                .filter(|p| p.extension().is_some_and(|x| x == "csv"))
                .collect()
        })
        .unwrap_or_default();
    // Names start with the epoch second, so the name order is the age order
    files.sort();
    while files.len() >= KEEP {
        let _ = fs::remove_file(files.remove(0));
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn writes_rows_and_keeps_the_newest() {
        let dir = crate::testutil::TempDir::new();
        for i in 0..25 {
            fs::write(dir.path().join(format!("{:010}-old.csv", i)), "").unwrap();
        }
        let mut t = Telemetry::start(dir.path(), "com.game/x", 39000, &["/a".into()]);
        t.row(1, 40000, 0.5, false, &["1000".into()]);
        drop(t);
        let count = fs::read_dir(dir.path()).unwrap().count();
        assert_eq!(count, KEEP);
        let newest = fs::read_dir(dir.path())
            .unwrap()
            .map(|e| e.unwrap().path())
            .find(|p| p.to_string_lossy().contains("com.game_x"))
            .unwrap();
        let text = fs::read_to_string(newest).unwrap();
        assert!(text.ends_with("1,40000,0.5000,0,1000\n"), "{text}");
    }
}

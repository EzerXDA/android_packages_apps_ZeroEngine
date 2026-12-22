// SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
// SPDX-License-Identifier: Apache-2.0

//! The daemon's work, without binder: the node writer, the skin loop and its ticker thread, and
//! what happens when ZeroEngine dies. `main.rs` puts the binder interface in front of it.

use std::path::{Path, PathBuf};
use std::sync::{Arc, Condvar, Mutex, MutexGuard};
use std::thread;
use std::time::{Duration, Instant};

use log::{info, warn};

use crate::config::DeviceConfig;
use crate::policy::Policy;
use crate::skin_loop::{SkinLoop, POLL_MS};
use crate::store::Store;
use crate::sys::Sys;
use crate::virtual_skin::VirtualSkin;

/// The daemon's interface version, `IZeroEngineDaemon.VERSION`.
pub const VERSION: i32 = 1;

struct Inner {
    sys: Sys,
    policy: Policy,
    skin_loop: SkinLoop,
    /// Written when ZeroEngine dies: what its own onDestroy would have put back.
    fallback: Vec<(String, String)>,
    /// When the next tick is due, in [Engine::now_ms] time; 0 is now.
    next_tick_ms: u64,
}

/// The daemon: node writer, skin loop and its ticker, death handling.
pub struct Engine {
    inner: Mutex<Inner>,
    wake: Condvar,
    epoch: Instant,
}

impl Engine {
    /// Reads device.json, puts back what an earlier run left applied, and starts the ticker.
    pub fn start(sys: Sys, data_dir: &Path) -> Arc<Self> {
        let config = DeviceConfig::load(&sys);
        let engine = Arc::new(Self::new(sys, config, Some(data_dir.to_path_buf())));
        let ticker = engine.clone();
        thread::Builder::new()
            .name("skin-loop".into())
            .spawn(move || ticker.run())
            .expect("cannot start the skin loop thread");
        engine
    }

    /// An engine without a ticker thread (tests, and [Engine::start]).
    pub fn new(sys: Sys, config: DeviceConfig, data_dir: Option<PathBuf>) -> Self {
        let store = match &data_dir {
            Some(d) => Store::open(d.join("skin_loop_state")),
            None => Store::memory(),
        };
        let skin = VirtualSkin::new(sys.clone(), &config);
        let mut skin_loop = SkinLoop::new(
            sys.clone(),
            config.game_skin_loop.clone(),
            skin,
            store,
            data_dir.as_ref().map(|d| d.join("skin")),
        );
        skin_loop.repair();
        info!(
            "Started, device config {}, skin loop {}",
            config.source.as_deref().unwrap_or("none"),
            if skin_loop.configured() { "configured" } else { "off" }
        );
        Self {
            inner: Mutex::new(Inner {
                policy: Policy::new(&config),
                sys,
                skin_loop,
                fallback: Vec::new(),
                next_tick_ms: 0,
            }),
            wake: Condvar::new(),
            epoch: Instant::now(),
        }
    }

    fn lock(&self) -> MutexGuard<'_, Inner> {
        // A panic in one call must not take the daemon's state with it
        self.inner.lock().unwrap_or_else(|e| e.into_inner())
    }

    /// Monotonic milliseconds, never 0 (0 means "no tick yet" to the loop).
    fn now_ms(&self) -> u64 {
        self.epoch.elapsed().as_millis() as u64 + 1
    }

    /// Writes `value` to `path` for ZeroEngine. Err tells why not, for its log.
    pub fn write_node(&self, path: &str, value: &str) -> Result<(), String> {
        let mut inner = self.lock();
        let kind = inner.policy.node(path).ok_or_else(|| format!("{path} is not a node the daemon writes"))?;
        if !Policy::value_ok(value) {
            return Err(format!("refusing value {value:?} for {path}"));
        }
        inner.sys.write(path, value).map_err(|e| format!("cannot write {value} to {path}: {e}"))?;
        inner.skin_loop.client_wrote(path, value);
        info!("{kind:?} {path} = {value}");
        Ok(())
    }

    /// Holds `pkg` at the skin target. False when the loop cannot work here (no config, no skin
    /// reading, nothing to cap): ZeroEngine then runs its own loop, as before.
    pub fn start_skin_loop(&self, pkg: &str) -> bool {
        let mut inner = self.lock();
        if !inner.skin_loop.ready() {
            return false;
        }
        if inner.skin_loop.track(Some(pkg)) {
            info!("Holding {pkg} at the skin target");
            inner.next_tick_ms = 0;
            self.wake.notify_all();
        }
        true
    }

    /// Ends the loop and lifts its limits.
    pub fn stop_skin_loop(&self) {
        let mut inner = self.lock();
        if inner.skin_loop.tracking().is_some() {
            inner.skin_loop.track(None);
        }
    }

    /// What to write if ZeroEngine dies; each path must be one the daemon writes.
    pub fn set_death_fallback(&self, paths: &[String], values: &[String]) -> Result<(), String> {
        if paths.len() != values.len() {
            return Err("paths and values differ in length".into());
        }
        let mut inner = self.lock();
        let mut list = Vec::new();
        for (p, v) in paths.iter().zip(values) {
            if inner.policy.node(p).is_none() || !Policy::value_ok(v) {
                return Err(format!("refusing fallback {p} = {v:?}"));
            }
            list.push((p.clone(), v.clone()));
        }
        inner.fallback = list;
        Ok(())
    }

    /// ZeroEngine died: let go of the game's caps at once and write what its onDestroy would have.
    pub fn client_died(&self) {
        let mut inner = self.lock();
        warn!("ZeroEngine died, putting its limits back");
        if inner.skin_loop.tracking().is_some() {
            inner.skin_loop.track(None);
        }
        let fallback = std::mem::take(&mut inner.fallback);
        for (path, value) in fallback {
            if let Err(e) = inner.sys.write(&path, &value) {
                warn!("Cannot put back {path} = {value}: {e}");
            }
        }
    }

    /// One line for logs and bug reports.
    pub fn status(&self) -> String {
        let mut inner = self.lock();
        format!(
            "version={VERSION} loop_configured={} loop_ready={} tracking={} fallback_entries={}",
            inner.skin_loop.configured(),
            inner.skin_loop.ready(),
            inner.skin_loop.tracking().unwrap_or("-"),
            inner.fallback.len()
        )
    }

    /// The ticker: one tick every POLL_MS while a game is held, asleep otherwise.
    fn run(&self) {
        let mut inner = self.lock();
        loop {
            if inner.skin_loop.tracking().is_none() {
                inner = self.wake.wait(inner).unwrap_or_else(|e| e.into_inner());
                continue;
            }
            let now = self.now_ms();
            if now >= inner.next_tick_ms {
                inner.skin_loop.tick(now);
                inner.next_tick_ms = now + POLL_MS;
            }
            let wait = inner.next_tick_ms.saturating_sub(self.now_ms()).max(1);
            inner = self
                .wake
                .wait_timeout(inner, Duration::from_millis(wait))
                .map(|(g, _)| g)
                .unwrap_or_else(|e| e.into_inner().0);
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::fs;

    fn put(root: &Path, path: &str, text: &str) {
        let p = root.join(path.trim_start_matches('/'));
        fs::create_dir_all(p.parent().unwrap()).unwrap();
        fs::write(p, text).unwrap();
    }

    #[test]
    fn writes_only_allowed_nodes_and_runs_the_fallback_on_death() {
        let dir = crate::testutil::TempDir::new();
        put(dir.path(), "/sys/kernel/kprofiles/kp_mode", "3\n");
        put(dir.path(), "/n/sconfig", "18\n");
        let config = DeviceConfig { scenario_node: Some("/n/sconfig".into()), ..Default::default() };
        let e = Engine::new(Sys::rooted(dir.path()), config, None);
        assert!(e.write_node("/sys/kernel/kprofiles/kp_mode", "5").is_ok());
        assert!(e.write_node("/data/system/x", "1").is_err());
        assert!(e.write_node("/sys/kernel/kprofiles/kp_mode", "5\n6").is_err());
        assert!(!e.start_skin_loop("game"), "no loop without game_skin_loop");
        e.set_death_fallback(&["/n/sconfig".into(), "/sys/kernel/kprofiles/kp_mode".into()], &["0".into(), "3".into()])
            .unwrap();
        assert!(e.set_death_fallback(&["/etc/passwd".into()], &["x".into()]).is_err());
        e.client_died();
        assert_eq!(fs::read_to_string(dir.path().join("n/sconfig")).unwrap(), "0");
        assert_eq!(fs::read_to_string(dir.path().join("sys/kernel/kprofiles/kp_mode")).unwrap(), "3");
        assert!(e.status().contains("fallback_entries=0"));
    }
}

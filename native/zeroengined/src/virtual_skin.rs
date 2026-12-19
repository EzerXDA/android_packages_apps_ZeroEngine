// SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
// SPDX-License-Identifier: Apache-2.0

//! The skin temperature mi_thermald works from, a port of `thermal/VirtualSkin.kt`: on the POCO
//! F7, VIRTUAL-SENSOR0 of the vendor thermal configs, a weighted sum of thermal zones plus a fixed
//! compensation, with the weights from device.json (thermal.virtual_skin).
//!
//! Zones are found once. A reading outside a plausible range is left out and the remaining weights
//! are scaled up; with fewer than [MIN_VALID] zones, or no weights in the config, the device's skin
//! zone (thermal.skin_zone) stands in, and the battery zone after it.

use std::collections::HashMap;

use crate::config::DeviceConfig;
use crate::sys::Sys;

const THERMAL_DIR: &str = "/sys/class/thermal";
const MIN_VALID: usize = 3;
const MIN_MC: i64 = -20_000;
const MAX_MC: i64 = 125_000;
const BATTERY: &str = "battery";

/// The skin sensor, see the module documentation.
pub struct VirtualSkin {
    sys: Sys,
    weights: Vec<(String, i64)>,
    compensation_mc: i64,
    skin_zone: Option<String>,
    /// Zone type to its temp node.
    zones: Option<HashMap<String, String>>,
}

impl VirtualSkin {
    /// A skin sensor over `sys`, with the weights of `config`.
    pub fn new(sys: Sys, config: &DeviceConfig) -> Self {
        let (weights, compensation_mc) = match &config.virtual_skin {
            Some(v) => (v.weights.clone(), v.compensation_mc),
            None => (Vec::new(), 0),
        };
        Self { sys, weights, compensation_mc, skin_zone: config.skin_zone.clone(), zones: None }
    }

    fn zones(&mut self) -> &HashMap<String, String> {
        if self.zones.is_none() {
            let mut wanted: Vec<&str> = self.weights.iter().map(|(n, _)| n.as_str()).collect();
            if let Some(z) = &self.skin_zone {
                wanted.push(z);
            }
            wanted.push(BATTERY);
            let mut found = HashMap::new();
            let mut entries = self.sys.list(THERMAL_DIR);
            entries.retain(|n| n.starts_with("thermal_zone"));
            for zone in entries {
                let dir = format!("{THERMAL_DIR}/{zone}");
                if let Some(kind) = self.sys.read(&format!("{dir}/type")) {
                    if wanted.contains(&kind.as_str()) && !found.contains_key(&kind) {
                        found.insert(kind, format!("{dir}/temp"));
                    }
                }
            }
            self.zones = Some(found);
        }
        self.zones.as_ref().unwrap()
    }

    fn read(&mut self, name: &str) -> Option<i64> {
        let node = self.zones().get(name)?.clone();
        self.sys
            .read(&node)
            .and_then(|s| s.parse::<i64>().ok())
            .filter(|mc| (MIN_MC..=MAX_MC).contains(mc))
    }

    /// The skin temperature in millidegrees, or None when not even the battery zone can be read.
    pub fn read_milli_c(&mut self) -> Option<i64> {
        let mut sum = 0i64;
        let mut total = 0i64;
        let mut valid = 0usize;
        let weights = self.weights.clone();
        for (name, weight) in &weights {
            let Some(mc) = self.read(name) else { continue };
            sum += mc * weight;
            total += weight;
            valid += 1;
        }
        if valid >= MIN_VALID && total > 0 {
            return Some(sum / total + self.compensation_mc);
        }
        // `skinZone?.let(::read) ?: read(BATTERY)`: a skin zone that gives nothing falls through
        if let Some(zone) = self.skin_zone.clone() {
            if let Some(mc) = self.read(&zone) {
                return Some(mc);
            }
        }
        self.read(BATTERY)
    }

    /// True when at least one zone the skin is made of could be found and read.
    pub fn readable(&mut self) -> bool {
        self.read_milli_c().is_some()
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::config::VirtualSkin as Weights;
    use std::fs;

    fn zone(root: &std::path::Path, i: usize, kind: &str, temp: &str) {
        let d = root.join(format!("sys/class/thermal/thermal_zone{i}"));
        fs::create_dir_all(&d).unwrap();
        fs::write(d.join("type"), format!("{kind}\n")).unwrap();
        fs::write(d.join("temp"), format!("{temp}\n")).unwrap();
    }

    #[test]
    fn weighted_sum_with_a_bad_zone_left_out() {
        let dir = crate::testutil::TempDir::new();
        zone(dir.path(), 0, "a", "40000");
        zone(dir.path(), 1, "b", "30000");
        zone(dir.path(), 2, "c", "35000");
        zone(dir.path(), 3, "d", "999999"); // out of range
        zone(dir.path(), 4, "battery", "33000");
        let config = DeviceConfig {
            virtual_skin: Some(Weights {
                weights: vec![("a".into(), 2), ("b".into(), 1), ("c".into(), -1), ("d".into(), 5)],
                compensation_mc: 1000,
            }),
            ..Default::default()
        };
        let mut skin = VirtualSkin::new(Sys::rooted(dir.path()), &config);
        // (80000 + 30000 - 35000) / 2 + 1000
        assert_eq!(skin.read_milli_c(), Some(38_500));
    }

    #[test]
    fn falls_back_to_the_skin_zone_then_the_battery() {
        let dir = crate::testutil::TempDir::new();
        zone(dir.path(), 0, "battery", "33000");
        let mut skin = VirtualSkin::new(Sys::rooted(dir.path()), &DeviceConfig::default());
        assert_eq!(skin.read_milli_c(), Some(33_000));
        let config = DeviceConfig { skin_zone: Some("quiet_therm".into()), ..Default::default() };
        let mut skin = VirtualSkin::new(Sys::rooted(dir.path()), &config);
        // A configured skin zone that is missing falls through to the battery, as in VirtualSkin.kt
        assert_eq!(skin.read_milli_c(), Some(33_000));
        zone(dir.path(), 1, "quiet_therm", "41000");
        let mut skin = VirtualSkin::new(Sys::rooted(dir.path()), &config);
        assert_eq!(skin.read_milli_c(), Some(41_000));
    }
}

// SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
// SPDX-License-Identifier: Apache-2.0

//! The blocks of the device tree's `device.json` the daemon works from, parsed the way
//! `device/DeviceConfig.kt` parses them: every block is optional, and one that does not parse is
//! logged and left out without taking the others with it.

use log::{error, info, warn};
use serde_json::{Map, Value};

use crate::sys::Sys;

/// Where device.json may be, the first readable one is used.
pub const PATHS: [&str; 2] =
    ["/product/etc/zeroengine/device.json", "/system_ext/etc/zeroengine/device.json"];
const VERSION: i64 = 1;

/// A skin temperature made of weighted thermal zones, see `virtual_skin`.
#[derive(Clone, Debug, PartialEq)]
pub struct VirtualSkin {
    /// Thermal zone type to its weight.
    pub weights: Vec<(String, i64)>,
    /// Added to the weighted mean, in millidegrees.
    pub compensation_mc: i64,
}

/// One CPU cluster of the game skin loop.
#[derive(Clone, Debug, PartialEq)]
pub struct LoopCluster {
    /// The cpufreq policy number.
    pub policy: i64,
    /// The lowest cap, in kHz.
    pub floor_khz: i64,
    /// The highest cap, in kHz.
    pub ceiling_khz: i64,
    /// How the cap follows the output (output^exponent).
    pub exponent: f64,
    /// The cap from the emergency temperature, in kHz.
    pub emergency_khz: i64,
}

/// The game_skin_loop block.
#[derive(Clone, Debug, PartialEq)]
pub struct GameSkinLoop {
    /// The skin temperature to hold, in millidegrees.
    pub target_mc: i64,
    /// From here every cluster takes its emergency cap.
    pub emergency_mc: i64,
    /// One entry per capped CPU cluster.
    pub clusters: Vec<LoopCluster>,
    /// The lowest GPU cap, in MHz.
    pub gpu_floor_mhz: Option<i64>,
    /// The highest GPU cap, in MHz.
    pub gpu_ceiling_mhz: Option<i64>,
}

/// What the daemon reads from device.json.
#[derive(Clone, Debug, Default, PartialEq)]
pub struct DeviceConfig {
    /// Where the file was read from, or None when there is none.
    pub source: Option<String>,
    /// thermal.scenario_node, only when thermal.scenarios has "normal" (as DeviceConfig.kt).
    pub scenario_node: Option<String>,
    /// thermal.skin_zone.
    pub skin_zone: Option<String>,
    /// thermal.virtual_skin.
    pub virtual_skin: Option<VirtualSkin>,
    /// game_skin_loop.
    pub game_skin_loop: Option<GameSkinLoop>,
    /// touch.sysfs_dir.
    pub touch_sysfs_dir: Option<String>,
    /// touch.report_rate_node.
    pub touch_report_rate_node: Option<String>,
}

impl DeviceConfig {
    /// Reads the first readable file of [PATHS].
    pub fn load(sys: &Sys) -> Self {
        for path in PATHS {
            if let Some(text) = sys.read_raw(path) {
                let mut config = Self::parse(&text, path);
                if config.source.is_some() {
                    config.source = Some(path.to_string());
                }
                return config;
            }
        }
        info!("No device config, the game skin loop is off");
        Self::default()
    }

    /// Parses device.json text; `path` names it in the log.
    pub fn parse(text: &str, path: &str) -> Self {
        let root = match serde_json::from_str::<Value>(text) {
            Ok(Value::Object(o)) => o,
            Ok(_) => {
                error!("{path} is not a JSON object, ignoring it");
                return Self::default();
            }
            Err(e) => {
                error!("Cannot parse {path}, ignoring it: {e}");
                return Self::default();
            }
        };
        let version = root.get("version").and_then(as_i64).unwrap_or(VERSION);
        if version > VERSION {
            warn!("{path} is version {version}, this build reads {VERSION}");
        }
        let mut c = Self { source: Some(path.to_string()), ..Self::default() };
        if let Some(Value::Object(t)) = root.get("thermal") {
            section("thermal", || c.parse_thermal(t));
        }
        if let Some(Value::Object(l)) = root.get("game_skin_loop") {
            section("game_skin_loop", || {
                c.game_skin_loop = parse_loop(l)?;
                Ok(())
            });
        }
        if let Some(Value::Object(t)) = root.get("touch") {
            c.touch_sysfs_dir = string(t, "sysfs_dir");
            c.touch_report_rate_node = string(t, "report_rate_node");
        }
        c
    }

    fn parse_thermal(&mut self, o: &Map<String, Value>) -> Result<(), String> {
        self.skin_zone = string(o, "skin_zone");
        if let (Some(node), Some(Value::Object(s))) = (string(o, "scenario_node"), o.get("scenarios")) {
            if s.contains_key("normal") {
                self.scenario_node = Some(node);
            } else {
                error!("thermal.scenarios has no \"normal\", thermal scenarios stay off");
            }
        }
        if let Some(Value::Object(v)) = o.get("virtual_skin") {
            let weights = match v.get("weights") {
                Some(Value::Object(w)) => w,
                _ => return Err("virtual_skin has no weights object".into()),
            };
            let mut list = Vec::new();
            for (zone, weight) in weights {
                list.push((zone.clone(), long(weight).ok_or(format!("weight of {zone}"))?));
            }
            if !list.is_empty() {
                let compensation_mc = v.get("compensation_mc").and_then(as_i64).unwrap_or(0);
                self.virtual_skin = Some(VirtualSkin { weights: list, compensation_mc });
            }
        }
        Ok(())
    }
}

fn section(name: &str, parse: impl FnOnce() -> Result<(), String>) {
    if let Err(e) = parse() {
        error!("Ignoring the {name} block: {e}");
    }
}

fn parse_loop(o: &Map<String, Value>) -> Result<Option<GameSkinLoop>, String> {
    let clusters = match o.get("clusters") {
        Some(Value::Array(a)) => a,
        _ => return Err("no clusters array".into()),
    };
    let mut list = Vec::new();
    for c in clusters {
        let c = c.as_object().ok_or("a cluster is not an object")?;
        list.push(LoopCluster {
            policy: req(c, "policy")?,
            floor_khz: req(c, "floor_khz")?,
            ceiling_khz: req(c, "ceiling_khz")?,
            exponent: c.get("exponent").and_then(as_f64).unwrap_or(1.0),
            emergency_khz: req(c, "emergency_khz")?,
        });
    }
    if list.is_empty() {
        return Ok(None);
    }
    let gpu = o.get("gpu").and_then(Value::as_object);
    // optLong: missing or unparsable is 0, and 0 or less means no GPU limit
    let gpu_long = |key: &str| gpu.and_then(|g| g.get(key)).and_then(as_i64).filter(|v| *v > 0);
    Ok(Some(GameSkinLoop {
        target_mc: req(o, "target_mc")?,
        emergency_mc: req(o, "emergency_mc")?,
        clusters: list,
        gpu_floor_mhz: gpu_long("floor_mhz"),
        gpu_ceiling_mhz: gpu_long("ceiling_mhz"),
    }))
}

/// JSONObject.getLong: a number (a fraction is cut off) or a numeric string, else an error.
fn req(o: &Map<String, Value>, key: &str) -> Result<i64, String> {
    o.get(key).and_then(long).ok_or_else(|| format!("{key} is missing or not a number"))
}

fn long(v: &Value) -> Option<i64> {
    as_i64(v)
}

fn as_i64(v: &Value) -> Option<i64> {
    match v {
        Value::Number(n) => n.as_i64().or_else(|| n.as_f64().map(|f| f as i64)),
        Value::String(s) => {
            let s = s.trim();
            s.parse::<i64>().ok().or_else(|| s.parse::<f64>().ok().map(|f| f as i64))
        }
        _ => None,
    }
}

fn as_f64(v: &Value) -> Option<f64> {
    match v {
        Value::Number(n) => n.as_f64(),
        Value::String(s) => s.trim().parse::<f64>().ok(),
        _ => None,
    }
}

/// A non-empty trimmed string, else None (DeviceConfig.kt's `string`).
fn string(o: &Map<String, Value>, key: &str) -> Option<String> {
    match o.get(key) {
        Some(Value::String(s)) => Some(s.trim().to_string()).filter(|s| !s.is_empty()),
        Some(Value::Null) | None => None,
        Some(other) => Some(other.to_string()).filter(|s| !s.is_empty()),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    const ONYX: &str = include_str!("../testdata/onyx-device.json");

    #[test]
    fn parses_the_onyx_file() {
        let c = DeviceConfig::parse(ONYX, "onyx");
        assert_eq!(c.scenario_node.as_deref(), Some("/sys/devices/virtual/thermal/thermal_message/sconfig"));
        assert_eq!(c.skin_zone.as_deref(), Some("quiet_therm"));
        let skin = c.virtual_skin.unwrap();
        assert_eq!(skin.compensation_mc, 1034);
        assert!(skin.weights.contains(&("pa_therm1".to_string(), -165)));
        let l = c.game_skin_loop.unwrap();
        assert_eq!((l.target_mc, l.emergency_mc), (39000, 50000));
        assert_eq!(l.clusters.len(), 4);
        assert_eq!(l.clusters[3], LoopCluster {
            policy: 7, floor_khz: 1094400, ceiling_khz: 2169600, exponent: 1.5, emergency_khz: 787200,
        });
        assert_eq!((l.gpu_floor_mhz, l.gpu_ceiling_mhz), (Some(644), Some(965)));
        assert_eq!(c.touch_sysfs_dir.as_deref(), Some("/sys/class/touch/touch_dev"));
        assert_eq!(c.touch_report_rate_node.as_deref(), Some("/proc/xm_htc_report_rate"));
    }

    #[test]
    fn a_bad_block_leaves_the_others() {
        let c = DeviceConfig::parse(
            r#"{"thermal":{"skin_zone":"skin","virtual_skin":{"weights":{"a":"x"}}},
                "game_skin_loop":{"target_mc":1,"emergency_mc":2,"clusters":[{"policy":0}]},
                "touch":{"sysfs_dir":" /t "}}"#,
            "t",
        );
        assert_eq!(c.skin_zone.as_deref(), Some("skin"));
        assert!(c.virtual_skin.is_none());
        assert!(c.game_skin_loop.is_none());
        assert_eq!(c.touch_sysfs_dir.as_deref(), Some("/t"));
    }

    #[test]
    fn no_normal_scenario_means_no_node() {
        let c = DeviceConfig::parse(r#"{"thermal":{"scenario_node":"/n","scenarios":{"game":1}}}"#, "t");
        assert!(c.scenario_node.is_none());
        assert!(DeviceConfig::parse("not json", "t").source.is_none());
    }
}

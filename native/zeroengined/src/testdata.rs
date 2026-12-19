// SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
// SPDX-License-Identifier: Apache-2.0

//! onyx's device.json (device_onyx configs/zeroengine/device.json), the config tests parse. A Rust
//! string, because Soong only lets rustc read .rs, .h, .xml and .md files of the module.

/// The onyx device config
pub const ONYX_DEVICE_JSON: &str = r#"{
  "version": 1,
  "device": "onyx",
  "thermal": {
    "scenario_node": "/sys/devices/virtual/thermal/thermal_message/sconfig",
    "scenarios": {
      "normal": 0,
      "normal_plus": 50,
      "no_limits": 6,
      "navigation": 10,
      "video": 11,
      "videochat": 14,
      "camera": 15,
      "game": 18,
      "strict_game": 19,
      "heavy_game": 20
    },
    "skin_zone": "quiet_therm",
    "board_temp_node": "/sys/devices/virtual/thermal/thermal_message/board_sensor_temp",
    "virtual_skin": {
      "compensation_mc": 1034,
      "weights": {
        "battery": 242,
        "pa_therm0": 424,
        "pa_therm1": -165,
        "quiet_therm": 715,
        "charger_therm": -228,
        "wifi_therm": 222,
        "cpu_therm": -268
      }
    }
  },
  "game_skin_loop": {
    "target_mc": 39000,
    "emergency_mc": 50000,
    "clusters": [
      { "policy": 0, "floor_khz": 1075200, "ceiling_khz": 1900800, "exponent": 0.45, "emergency_khz": 1075200 },
      { "policy": 2, "floor_khz": 1190400, "ceiling_khz": 2323200, "exponent": 0.80, "emergency_khz": 940800 },
      { "policy": 5, "floor_khz": 1190400, "ceiling_khz": 2323200, "exponent": 0.95, "emergency_khz": 940800 },
      { "policy": 7, "floor_khz": 1094400, "ceiling_khz": 2169600, "exponent": 1.50, "emergency_khz": 787200 }
    ],
    "gpu": { "floor_mhz": 644, "ceiling_mhz": 965 }
  },
  "limits": {
    "cpu": [
      { "first_cpu": 0, "min_freq_at_most_khz": 1516800, "max_freq_at_least_khz": 1248000 },
      { "first_cpu": 2, "min_freq_at_most_khz": 1824000, "max_freq_at_least_khz": 1478400 },
      { "first_cpu": 7, "min_freq_at_most_khz": 1478400, "max_freq_at_least_khz": 1209600 }
    ],
    "gpu_floor_mhz": 644
  },
  "storage": {
    "block": "sda"
  },
  "touch": {
    "sysfs_dir": "/sys/class/touch/touch_dev",
    "report_rate_node": "/proc/xm_htc_report_rate"
  }
}
"#;

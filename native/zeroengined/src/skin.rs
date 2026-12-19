// SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
// SPDX-License-Identifier: Apache-2.0

//! Holds the skin temperature at a target instead of stepping the clocks down a ladder.
//!
//! A line for line port of `thermal/SkinController.kt`, same gains, same order of operations, so
//! a game played under the daemon gets the caps the Kotlin engine gave it. A PI loop with damping
//! on a rising temperature, after the skin controller of Yasvara's MiThermalEngine (by
//! IRedDragonICY), whose gains are used here. Its output is one number from 0 (the floor caps) to
//! 1 (the ceiling caps): below the target it rises slowly back to 1, above it it comes down as far
//! as the heat requires, and it falls at once when the temperature climbs fast.

// Output per °C of error, per °C·s, and per °C/s of rise near the target
const KP: f64 = 0.35;
const KI: f64 = 0.006;
const KD: f64 = 7.5;
const D_BAND_C: f64 = 3.0;
// The output climbs back at most this much per second; it falls as fast as asked
const MAX_RISE_PER_S: f64 = 0.02;
const SMOOTH_S: f64 = 4.0;
const RATE_TAU_S: f64 = 6.0;
const INTEGRAL_MIN: f64 = -0.5;

/// The PI controller, see the module documentation.
#[derive(Clone, Debug)]
pub struct SkinController {
    integral: f64,
    smoothed_c: Option<f64>,
    rate_c_per_s: f64,
    output: f64,
}

impl Default for SkinController {
    fn default() -> Self {
        Self { integral: 1.0, smoothed_c: None, rate_c_per_s: 0.0, output: 1.0 }
    }
}

impl SkinController {
    /// The last output, 0..1.
    pub fn output(&self) -> f64 {
        self.output
    }

    /// Advances the loop by `dt_s` seconds with the skin at `temp_milli_c` and returns the output.
    pub fn update(&mut self, temp_milli_c: i64, target_milli_c: i64, dt_s: f64) -> f64 {
        let temp_c = temp_milli_c as f64 / 1000.0;
        let previous = self.smoothed_c;
        let smoothed = match previous {
            Some(p) => p + (temp_c - p) * dt_s / (SMOOTH_S + dt_s),
            None => temp_c,
        };
        let rate = match previous {
            Some(p) if dt_s > 0.01 => (smoothed - p) / dt_s,
            _ => 0.0,
        };
        self.smoothed_c = Some(smoothed);
        // A slow estimate of the rate, so sensor jitter does not move the caps
        self.rate_c_per_s += (rate - self.rate_c_per_s) * dt_s / (RATE_TAU_S + dt_s);

        let target_c = target_milli_c as f64 / 1000.0;
        let error = target_c - smoothed;
        // Damping fades in over the last D_BAND_C below the target and only brakes warming
        let approach = ((smoothed - (target_c - D_BAND_C)) / D_BAND_C).clamp(0.0, 1.0);
        let damping = -KD * approach * self.rate_c_per_s.max(0.0);

        let law = KP * error + self.integral + damping;
        // No integration against a rail: it would hold the caps wrong long after
        let saturated = (law >= 1.0 && error > 0.0) || (law <= 0.0 && error < 0.0);
        if !saturated {
            self.integral = (self.integral + KI * error * dt_s).clamp(INTEGRAL_MIN, 1.0);
        }

        let wanted = (KP * error + self.integral + damping).clamp(0.0, 1.0);
        self.output = wanted.min(self.output + MAX_RISE_PER_S * dt_s);
        self.output
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn cool_phone_stays_at_the_ceiling() {
        let mut c = SkinController::default();
        for _ in 0..100 {
            assert_eq!(c.update(30_000, 39_000, 2.0), 1.0);
        }
    }

    #[test]
    fn heat_brings_the_caps_down_and_cooling_lets_them_climb_slowly() {
        let mut c = SkinController::default();
        let mut temp = 36_000;
        let mut lowest: f64 = 1.0;
        for _ in 0..300 {
            temp = (temp + 50).min(44_000);
            lowest = lowest.min(c.update(temp, 39_000, 2.0));
        }
        assert!(lowest < 0.2, "lowest {lowest}");
        let before = c.output();
        let after = c.update(30_000, 39_000, 2.0);
        // Climbs at most 0.02 per second
        assert!(after <= before + 0.04 + 1e-12);
    }
}

// SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
// SPDX-License-Identifier: Apache-2.0

//! zeroengined's work without binder, so it builds and tests on the host: ZeroEngine's kernel
//! writes and its game skin loop, moved out of the app process.

pub mod config;
pub mod engine;
pub mod policy;
pub mod skin;
pub mod skin_loop;
pub mod store;
pub mod sys;
pub mod telemetry;
pub mod virtual_skin;

#[cfg(test)]
mod testutil;
#[cfg(test)]
mod testdata;

// SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
// SPDX-License-Identifier: Apache-2.0

//! zeroengined: the binder service in front of [zeroengined_core::engine::Engine].

use std::path::Path;
use std::sync::{Arc, Mutex};

use binder::{BinderFeatures, DeathRecipient, ExceptionCode, IBinder, Interface, SpIBinder, Status, ThreadState};
use com_fakhrads_zeroengine_daemon::aidl::com::fakhrads::zeroengine::daemon::IZeroEngineDaemon::{
    BnZeroEngineDaemon, IZeroEngineDaemon,
};
use log::{error, info, warn, LevelFilter};
use zeroengined_core::engine::{Engine, VERSION};
use zeroengined_core::sys::Sys;

const SERVICE: &str = "zeroengined";
const DATA_DIR: &str = "/data/misc/zeroengine";
/// AID_SYSTEM: ZeroEngine runs as the system uid.
const SYSTEM_UID: u32 = 1000;

struct Daemon {
    engine: Arc<Engine>,
    /// The client's binder and the recipient linked to it; replaced when a new client registers.
    client: Mutex<Option<(SpIBinder, DeathRecipient)>>,
}

impl Interface for Daemon {}

fn check_caller() -> binder::Result<()> {
    let uid = ThreadState::get_calling_uid();
    if uid != SYSTEM_UID {
        warn!("Refusing a call from uid {uid}");
        return Err(Status::new_exception(ExceptionCode::SECURITY, None));
    }
    Ok(())
}

fn illegal(why: &str) -> Status {
    warn!("{why}");
    Status::new_exception(ExceptionCode::ILLEGAL_ARGUMENT, None)
}

impl IZeroEngineDaemon for Daemon {
    fn getVersion(&self) -> binder::Result<i32> {
        Ok(VERSION)
    }

    fn registerClient(&self, token: &SpIBinder) -> binder::Result<()> {
        check_caller()?;
        let engine = self.engine.clone();
        let mut recipient = DeathRecipient::new(move || engine.client_died());
        let mut binder = token.clone();
        if let Err(e) = binder.link_to_death(&mut recipient) {
            error!("Cannot watch ZeroEngine's binder: {e:?}");
            return Err(Status::new_exception(ExceptionCode::ILLEGAL_STATE, None));
        }
        let mut client = self.client.lock().unwrap_or_else(|e| e.into_inner());
        if let Some((mut old, mut old_recipient)) = client.take() {
            let _ = old.unlink_to_death(&mut old_recipient);
        }
        *client = Some((binder, recipient));
        info!("ZeroEngine registered");
        Ok(())
    }

    fn writeNode(&self, path: &str, value: &str) -> binder::Result<bool> {
        check_caller()?;
        match self.engine.write_node(path, value) {
            Ok(()) => Ok(true),
            Err(why) => {
                warn!("{why}");
                Ok(false)
            }
        }
    }

    fn startSkinLoop(&self, pkg: &str) -> binder::Result<bool> {
        check_caller()?;
        Ok(self.engine.start_skin_loop(pkg))
    }

    fn stopSkinLoop(&self) -> binder::Result<()> {
        check_caller()?;
        self.engine.stop_skin_loop();
        Ok(())
    }

    fn setDeathFallback(&self, paths: &[String], values: &[String]) -> binder::Result<()> {
        check_caller()?;
        self.engine.set_death_fallback(paths, values).map_err(|why| illegal(&why))
    }

    fn getStatus(&self) -> binder::Result<String> {
        check_caller()?;
        Ok(self.engine.status())
    }
}

fn main() {
    logger::init(logger::Config::default().with_tag_on_device("zeroengined").with_max_level(LevelFilter::Info));
    // A panic otherwise only reaches stderr, which init sends to /dev/null
    std::panic::set_hook(Box::new(|info| {
        let thread = std::thread::current();
        log::error!("thread '{}' {info}", thread.name().unwrap_or("<unnamed>"));
    }));
    let engine = Engine::start(Sys::default(), Path::new(DATA_DIR));
    let daemon = Daemon { engine, client: Mutex::new(None) };
    let binder = BnZeroEngineDaemon::new_binder(daemon, BinderFeatures::default());
    binder::ProcessState::set_thread_pool_max_thread_count(0);
    binder::add_service(SERVICE, binder.as_binder()).expect("cannot register zeroengined");
    info!("Registered as {SERVICE}");
    binder::ProcessState::join_thread_pool();
}

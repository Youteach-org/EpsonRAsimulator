# Epson RA Simulator — sensor-driven SPEL work, 2026-12-24

## Latest active increment

User requests SPEL logic and I/O to pick and place from RC+ on Android. Do not
modify their program. Only `C:/EpsonRC70/Projects/CodexRALab/RAUsbLab` is the test
project. Current plan: `docs/superpowers/plans/2026-12-24-spel-sensor-pick-place.md`.
Evidence: `docs/superpowers/reports/2026-12-24-sensor-pick-place.md`.

Runtime input branches, source/destination sensors64/65, gripper output0 and
verified native bit I/O are implemented. The sample is
`tools/protocol/examples/UsbSensorPickPlace.prg`; use CRLF in RC+.
It must run from RC+, not the local Android demonstration. Targeted50 tests pass;
full regression911 discovered/910 passed/1 skipped, Python47 pass, APK assembled.
Implementation milestone02672ad is pushed and remote verified. Actual Android
acceptance remains pending and is tracked in the report.
ADB permission was accepted and device returned online at11:55 local time.
Android was returned through guarded HOME to six zero joints; local demo remains
READY. USB remains selected with forward11002→10001. No wireless relay selected.

At11:59 ADB went offline during streamed APK installation; installation did not
report success. Reconnect and server restart did not restore it. Scoped restart
of the Samsung ADB PnP interface was denied by Windows privileges (no driver change).
User cable-reconnect question is pending. New APK SHA256:
`55D2C198ADAABFE86D863BDA0BF6853C139BEFEC081CF0B2C3ECD52B486A7934`.
Do not claim the new APK is installed or picking was tested on Android yet.
After the user's reconnect at12:04, non-streaming and streamed installs again
stalled. The differential attempt could not initialize on the blocked link.
Scoped parent USB restart, when its exit code was captured, returned50/unsupported.
ADB is offline; the new pending question requests a tablet reboot and reopening
Visual Lab. No installer client remains intentionally waiting. See the report's
installation-recovery section before retrying; do not repeat successful JVM tests.

Numeric variables are compile-time and both conditional arms must leave equal
environments. This is not a full SPEL VM or compiled `.obj` implementation.
Native single-bit I/O does not mean the complete I/O Monitor is supported.

## Previous completed wireless increment

Repository: Youteach-org/EpsonRAsimulator. Branch: feature/epson-controller-emulation.
Read `docs/CONTINUE_EPSON_RA.md` and
`docs/superpowers/plans/2026-12-24-manual-wireless.md` before resuming.
Historical HANDOFF-RULES refers to an older branch/PR and is not the current task.

## Binding user request

USB remains default. Bluetooth and any Wi-Fi mode are exclusively manual; never
fall back after cable loss. Keep RC+ USB selected through the virtual adapter.
Use generic Android capabilities and platform pairing/permissions, status and
honest communication metrics. Preserve simulation state on disconnect, stop
interrupted ownership, and allow manual reconnect without app restart. Simulation
only: no physical robots and no changes to the user's RC+ program.

The user identified a faulty USB cable. Do not present Bluetooth as a repair of
that cable or earlier unexplained transport failures. Camera gestures are normal
use, not failures. The user withdrew the mandatory 30-minute acceptance test.

## Current work

Plan committed in 7a8e94b; Windows relay in f577ca5 and Android implementation plus
read-only RTT probe in bf5905a. Independent review fixes are integrated. Android currently
API33 with classic Bluetooth supported; Windows reports Intel Bluetooth and a
paired tablet. These are capability observations, NOT end-to-end acceptance.

Full JVM suite after heartbeat fix: 889 discovered, 888 passed, one skipped, zero failures/errors.
Python suite: 47 passed. APK assembled and installed successfully without removing
the old app. Correct signing environment is
`ANDROID_USER_HOME=C:/Users/BATMAN/Documents/Codex/ra-tools/android-user`;
using the profile's .android key produced an incompatible signature and was rejected
without changing the installed package. No user data was deleted.

User granted nearby-device permission. Actual RFCOMM version queries, RC+ USB
connection, recompilation and Android joint motion now verified. Read
`docs/superpowers/progress/2026-12-24-bluetooth-hardware.md` for exact evidence and
the initial failed stability case and successful corrected repeat. Heartbeat fix
d8cfe52 installed at11:07 after user reconnected USB. Collision no longer lost RC+
in the repeat; paused pose survived a controlled cut, manual reconnect and fresh
62-second execution. Last Bluetooth session lasted214.469s until deliberately stopped.
Exporter has now been explicitly returned to USB default11002 for final regression.
Stop the USB recovery watcher during any later wireless test. USB/IP driver itself
may reimport the same virtual device; WIRELESS.md explains scoped cancellation.

Remaining scope/limits: Wi-Fi Android endpoint not implemented; live signal/RTT in
the Android panel remains honestly marked unmeasured (separate probe measured100
real queries, median9.9965ms). Only one Android13/radio combination physically
tested; other compatible devices and long-duration RF behavior are not certified.

Wi-Fi evaluated: Windows relay supports an explicitly selected numeric IPv4
endpoint, but Android remains loopback-only. End-to-end Wi-Fi is NOT implemented;
it needs an explicit LAN listener, permission support at target37 and a deliberate
access-control design. No listener was exposed to LAN by this work.

## Required evidence before release claims

- Software: existing USB protocol/session regressions plus manual selection,
  no fallback, pairing/permission errors, cancellation, bounded streams, reconnect,
  stale-session isolation and preservation of committed files/runtime state.
- Physical: APK installation, normal Bluetooth permission consent, paired device
  selection, service discovery, RC+ connect/compile/run through Bluetooth while
  RC+ remains USB. Then disconnect/reconnect with pose preserved and no auto replay.
- Measure actual connection duration, bytes and errors; label RF/RTT unknown if
  unavailable. Do not substitute fake-socket timing for hardware latency.
- Wi-Fi must be evaluated separately; Windows TCP relay alone does not provide an
  Android LAN listener. Target SDK37 also requires platform LAN permission handling.

Raw device identifiers, local SDK/vendor binaries and logs stay in ignored `.work`.
Push significant verified changes to GitHub. Do not merge or certify physical
tests merely because unit tests or compilation pass.

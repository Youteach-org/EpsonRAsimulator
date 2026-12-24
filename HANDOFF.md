# Epson RA Simulator — manual wireless work, 2026-12-24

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

Full JVM suite: 887 discovered, 886 passed, one skipped, zero failures/errors.
Python suite: 45 passed. APK assembled and installed successfully without removing
the old app. Correct signing environment is
`ANDROID_USER_HOME=C:/Users/BATMAN/Documents/Codex/ra-tools/android-user`;
using the profile's .android key produced an incompatible signature and was rejected
without changing the installed package. No user data was deleted.

User granted nearby-device permission. Actual RFCOMM version queries, RC+ USB
connection, recompilation and Android joint motion now verified. Read
`docs/superpowers/progress/2026-12-24-bluetooth-hardware.md` for exact evidence and
the failed stability case. Exporter currently explicitly uses backend11003.
USB recovery watcher was stopped; leave it stopped during wireless testing.
Heartbeat scheduling fix is being built/tested before reinstalling. Do not claim
the near-limit test or reconnection acceptance complete until physically repeated.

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

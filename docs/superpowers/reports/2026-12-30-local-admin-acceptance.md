# Local administration and winding — implementation and acceptance status

## Delivered software

Local definitions now accept runtime indices, direct points/raw coordinates,
two labelled point pairs (midpoint/L/R with optional BaseU), and three-point
X/Y calibration. Local(n) reads the stored definition, LocalDef returns -1/0,
and LocalClr removes the definition idempotently. Native truncation, metadata,
raw Euler representation and BaseU's separate planar U offset are preserved.
Undefined/degenerate frames fail without replacing prior state.

J4Flag/J6Flag functions support stored points and current-pose forms; setters
accept runtime index/value expressions and native -1 reset behavior. LJM supports
explicit/default reference and modes 1..4. AutoLJM On/Off affects supported
Go/Move planning. Point queries execute in source order at the canonical pose
boundary when needed. Nested point arguments are defensively snapshotted.

Move follows continuous joints across half-turn winding boundaries, retaining
the actual wrist/elbow posture regardless of those destination flags. Exact
endpoint refinement occurs before the existing subdivision checks and must
stay within 0.02 degrees of the continuous numerical solution. No joint-limit,
collision or subdivision checks were disabled. Go still uses stored flags.

Native interoperability evidence is in
[the reference report](2026-12-30-local-admin-reference.md). All four probe runs
used only the verified owned Virtual controller and were cleaned up before
restoring the Android bridge. Original user programs were not changed.

## Regression and installation evidence

RED runs reproduced missing Local/winding behavior, forbidden continuous
crossings, exact endpoint reconstruction, BaseU conversion through frame 0,
explicit current zero references, and the three review regression tests.
The independent review then confirmed all four reported integration issues
were fixed. Two old tests were updated to the newly measured native Move
semantics. The original six-coordinate Local syntax retains static planning.

Final `:app:testDebugUnitTest :app:assembleDebug` succeeded in 1m 5s:
1177 discovered, 1176 passed, 1 skipped, 0 failures/errors. This includes
20 Local helper, 7 LJM helper, 5 continuous-motion and 10 source-integration
tests. The new guarded task completes with byte9=58, bytes10/11=11, cleared
Local1/2 and joints (20,-20,35,170,-25,170) in the real runtime's JVM tests.

APK SHA256: DB1E3C4119727D00347CEAE34F0BEB2CAD1AC3ABEC0009546B7E918C3F64EED1.
Fast ADB push transferred 56,635,205 bytes in 0.977s (55.3 MB/s). Android's
sha256sum matched, and `pm install -r` returned Success. The single-top launcher
was used; rotation settings remained accelerometer_rotation=0/user_rotation=1.
Visual Lab was opened and its USB server started. No uninstall/data wipe or
orientation override was performed.

## Pending hardware acceptance — do not mark complete

The owned RAUsbLab/Main.prg now contains UsbCalibratedWindingInspection.prg;
its previous test is backed up in ignored .work. The Android transport recovery
reported transport-ready at 22:15:15 UTC-6. However, Computer Use was stopped
with the physical Escape key when activating RC+. No further RC+ input followed.
That interruption was superseded by explicit user authorization to resume RC+.
The GUI connected through USB and Rebuild completed at 22:23:42 UTC-6 with
"Compilacion completa, sin errores". The task has not yet executed on Android.

Before Start, ADB failed at 22:24:12.610 with `read failed` and USB write
`Input/output error`; the bridge logged backend EOF one millisecond later.
RC+ displayed its communication-disconnected dialog. A native-backend ADB
restart with the existing Windows profile/key recovered the transport at
22:27:03.631, but it dropped again at 22:27:10.050. RC+ then reported1808
after the virtual USB import disappeared. No task was running at either drop.
These observations identify the current acceptance blocker, not its root cause.
No new key, permission revocation, driver installation or wireless fallback
was used. Windows showed the ADB interface present/OK, but denied a scoped
`pnputil /restart-device` attempt; its printed access-denied result overrides
the utility's zero exit code. A physical reconnection was requested while the installed APK and
the compiled isolated test project were retained.

Next: recover ADB and reconnect the RC+ USB profile, rebuild if needed, run
main, observe the tablet's calibrated figure and continuous 170-to-190-degree
crossing, verify byte9=58 and bytes10/11=11, final joints170 on J4/J6, and the
horizontal lock. Add actual GUI/device evidence before closing this gate.

The exporter start attempted as PID9104 exited because loopback3240 was already
occupied; recovery used the existing export. Inspect that listener's ownership
before starting another exporter. Do not call the failed PID a running bridge.
Raw logs/captures/builds remain ignored under .work/local-admin-*.

## Explicit limits

These blocks do not establish full SPEL/controller parity. Display-only command
forms (`Local n`, `J4Flag Pn` without a value) are outside the source-execution
subset; use point/scalar functions for program reads. Exact 180-degree LJM ties
select a deterministic equally short valid candidate, without claiming identical
native tie resolution. Ambiguous singular references remain conservative except
the verified exact-current-pose case. Move still conservatively rejects an
explicit incompatible hand. Existing point-coordinate bounds remain active.
Locals/AutoLJM are per task/start, not persistent controller configuration.

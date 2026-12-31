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

## Hardware acceptance - passed on Android through RC+ USB

After the user's physical USB reconnection, recovery returned transport-ready
at22:31:42.437 UTC-6. RC+ connected to the simulated C4-A601S USB profile. Its
actual GUI downloaded the isolated main and reported successful compilation
at22:32:13. Start/confirmation initiated main at22:32:38; RC+ reported all tasks
stopped at22:33:06. No error dialog appeared during this run.

Only the owned RAUsbLab/Main.prg was used; its content matches repository
UsbCalibratedWindingInspection.prg after newline normalization. The original user
program was not opened or modified. The source runs two-pair/BaseU and 3D Local
calibrations, Local reads, Here conversions and a calibrated figure, then Move
ROT crossing, current/point winding queries, LJM modes1..4, AutoLJM and LocalClr.

Actual tablet UI samples (degrees, sample-start times UTC-6; each dump takes a
few seconds) establish changing physical simulation state, not just task status:

| Sample start | J1 | J2 | J3 | J4 | J5 | J6 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
|22:32:40|15.4|-15.4|28.7|142.8|-21.3|148.4|
|22:32:45|18.8|-23.2|40.3|170.5|-23.1|169.8|
|22:32:48|20.0|-20.1|34.7|180.9|-25.8|182.1|
|22:32:52|20.0|-20.0|35.0|190.0|-25.0|190.0|
|22:33:20, final|20.0|-20.0|35.0|170.0|-25.0|170.0|

The tablet screenshot also showed the rendered robot during the return at
J4/J6=186.8. RC+'s native I/O Monitor visibly confirmed outputbyte9=58 and
bytes10/11=11 after completion. Marker58 can only be reached after the source's
LocalDef and winding guards, all four LJM modes, AutoLJM and LocalClr check.
This establishes hardware execution of this task, not exhaustive parity of
every mode/edge case. Detailed edge-case coverage remains in the unit/reference
reports. No collision/path/limit checks were disabled.

Android settings read before and after execution were accelerometer_rotation=0
and user_rotation=1; Visual Lab remained landscape. No app relaunch, reinstall,
data wipe or orientation override was needed for this acceptance run. The bridge
has no new EOF after the22:31:42 import through the result check. RC+ remains
connected on USB with no task running. USB instability is not claimed solved.

Raw evidence remains ignored under .work: local-admin-running-observations.txt,
local-admin-running-1.xml through -5.xml, local-admin-running.png,
local-admin-final.xml and local-winding-usb.err.log. GUI observations are recorded
above; local logs/screenshots are not exported to GitHub.

## Recovery history before the accepted run

An earlier GUI Rebuild passed22:23:42, but ADB failed before Start at22:24:12.610
with read failure/USB write I/O error; the bridge logged backend EOF1ms later.
Restarting ADB with the existing Windows profile/key briefly restored the
transport22:27:03, followed by another drop22:27:10 and RC+1808 after the virtual
USB import disappeared. Windows denied a scoped PnP interface restart despite
its present/OK status. The user's subsequent physical reconnection recovered the
transport for the accepted run. No key regeneration, authorization revocation,
driver installation or wireless fallback was used.

Computer Use's earlier Escape interruption was superseded by explicit user
authorization. The attempted exporterPID9104 had failed with port3240 occupied;
all accepted traffic used the existing exporter, not that failed process.

## Explicit limits

These blocks do not establish full SPEL/controller parity. Display-only command
forms (`Local n`, `J4Flag Pn` without a value) are outside the source-execution
subset; use point/scalar functions for program reads. Exact 180-degree LJM ties
select a deterministic equally short valid candidate, without claiming identical
native tie resolution. Ambiguous singular references remain conservative except
the verified exact-current-pose case. Move still conservatively rejects an
explicit incompatible hand. Existing point-coordinate bounds remain active.
Locals/AutoLJM are per task/start, not persistent controller configuration.

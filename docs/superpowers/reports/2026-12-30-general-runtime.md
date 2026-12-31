# General RC+ Android runtime acceptance

The active objective is the general simulator, not adaptation to Emotions.
Only the owned RAUsbLab project was changed. Original user projects were not
opened or modified. USB stayed selected in RC+ and Android; no wireless fallback.

## Implemented and software verified

- Source Double for locals/globals/preserved data, arrays, parameters and returns.
- Abs, Sin, Cos, Sqr and Epson-order Atan2(X,Y), with bounded expression trees,
  runtime operands, finite/domain checks and argument evaluation order preserved.
- A new general six-axis sweep and calculated Cartesian-loop example.
- Three integration regressions exercise real guarded motion, pause/resume,
  stop/restart and nested side-effecting function arguments.
- Full JVM suite:1090 discovered,1089 passed,1 skipped,0 failures/errors.
- Windows USB/transport suite:85 passed. These are software tests, not hardware
  duration or wireless certification.

APK SHA256:87BCA2374207A1B64F8F1C83B09F6B922B197F1E8A2B13A401BABB65B908DCA7.
Normal ADB push copied56195100bytes in0.955s at56.1MB/s; pm install -r returned
Success. No keys, driver or authorization settings were changed.

## Actual RC+ USB Android checks (local UTC-6)

Server/import restored19:01:13 after the intentional APK replacement. RC+ GUI
reported the RA simulated C4-A601S. Compile/upload completed without errors19:01:47.
UsbParametricSweep main started19:02:19. Android displayed changing joints from
zero to(14.8,-7.4,19.8,16.2,33.0,-12.7)degrees during the first sampled movement.
Pause from RC+ held(31.4,-25.4,40.4,36.0,16.8,-33.3)degrees in two separate UI
reads. Continue resumed the same task; completion at19:03:33 returned displayed
joints(20,-20,35,20,25,-15). Native RC+ I/O Monitor showed output byte9=53.
This verifies runtime math, joint motion, Cartesian motion and pause/resume on
Android, rather than merely successful controller negotiation.

Second scenario uses UsbSensorRoundTrip with prepared source/destination bases.
The local demo was never started. RC+ compiled/uploaded19:04:58 and started
main19:05:36. The initial Android sensors were64=1,65=0; an intermediate sample
showed64=0,65=1, establishing the outbound placement. The task finished19:06:25.
Android then showed64=1,65=0 and no attached part. Native RC+ Monitor confirmed
input byte8=1, output byte0=0, output byte9=53: success74, outbound76 and return77
are set, busy73 and error75 are clear. Bit72 remains1 from the preceding example
and is not a result flag of this fixture. No local demonstration task was run.
The exporter recorded no new EOF after the19:01:13 import through this check.

## Remaining boundaries

Full SPEL/controller parity, arbitrary scene import/manipulation and general
point/configuration semantics remain incomplete. Historical USB failures are
not declared fixed by a passing session. New math functions have dedicated
unit coverage; this physical motion example exercises Sin/Cos/Double specifically.
Do not equate the example's sampled Cartesian loop with native circular motion.
Pending scene/Emotions design documents are backlog, not delivered features.
Private XML captures, logs, binaries and user program files remain in ignored
.work; none are needed in the published repository.

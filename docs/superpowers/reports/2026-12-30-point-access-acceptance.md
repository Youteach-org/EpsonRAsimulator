# Point access and measured inspection - acceptance

## Software increment

Source CX/CY/CZ/CU/CV/CW functions and assignments now read/edit canonical
point coordinates. Setters require existing stored references and retain the
other coordinates, label, Local and configuration. Queries support point
expressions and execution-time Here. Dist converts both evaluated points to
base XYZ, then measures Euclidean distance without orientation contribution.
Undefined frames still reject even when both Dist arguments are identical.

PDef returns-1/0 for defined/undefined numbered slots and reports missing labels
as an error. It accepts Pn/P(expression)/label and integral literals, including
the measured scientific spelling1e0. Bare numeric variables must use P(variable).
Access selectors truncate fractions toward zero. PDel accepts numeric first
and optional inclusive last, including equal endpoints. It preserves native
deletions before an invalid upper endpoint; negative-first/reversed ranges do
not mutate points. ClearPoints erases current task point memory while retaining
Local/Tool state and backing imported tables.

Queries use ordered runtime lowering, so earlier reads are captured before
later side-effecting calls, and Here waits for prior motion. New point argument
lists use the existing recursive immutable snapshot. No motion/collision limits,
transport defaults or orientation settings were changed.

See [native measurements](2026-12-30-point-access-reference.md), including the
installed manual filenames and two isolated Virtual probes. The official
[SPEL+ 7.5 reference](https://download.epson.biz/robots/ww/data/pdf/en/SPEL%2BRef75.pdf)
was also checked for function/statement syntax. No vendor files are distributed.

## Regression and installation

The first RED run had6 failing source/runtime tests because point-access syntax
was missing. After implementation, those6 passed. Expanded edge coverage found
2 actual syntax defects: numeric point arguments accepted as labels and native
PDef(1e0) treated as a label. Those were fixed; all14 point-access tests then
passed, including the guarded measured-spiral fixture, native partial deletion,
fractional indexes, six-axis mapping, Local conversion, Here synchronization,
invalid mutation suppression and nested side-effect ordering.

Independent read-only review found no additional issues in the final source.
Full :app:testDebugUnitTest :app:assembleDebug succeeded in1m18s with1191 tests
discovered,1190 passed,1 skipped and0 failures/errors. Raw log is ignored
.work/point-access-full.log. No production changes followed this build.

APK SHA256:3A9C0B448E909561739034FD50E6BA7C785B156D0C8D219330F077F22ADC6728.
Normal fast ADB push copied56,637,917 bytes in0.954s (56.6MB/s). Android sha256sum
matched; pm install -r returned Success. The single-top launcher was used and
Visual Lab/USB server reopened. No data wipe or orientation override was used.

## Actual RC+ USB Android acceptance - passed

UsbMeasuredSpiralInspection generates four rising inspection targets by editing
all six coordinates, executes Move ROT, checks measured distance after each
arrival, returns to the captured start, deletes the temporary range and clears
point memory. Only owned RAUsbLab/Main.prg was replaced, with CRLF/ASCII matching
the repository fixture; its previous test is backed up in ignored .work.
The user's original program was not opened or modified.

Transport recovery reported ready22:52:44 UTC-6. The actual RC+ GUI connected
via USB, Rebuild reported no errors22:53:11, Start/confirmation initiated main
22:53:41 and all tasks stopped22:53:51. No error dialog appeared.

Real tablet UI samples showed changing joints (degrees; times are the start of
each XML dump, which takes a few seconds):

| Sample start | J1 | J2 | J3 | J4 | J5 | J6 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
|22:53:43|20.3|-20.9|34.0|34.8|-27.0|-23.0|
|22:53:47|20.2|-24.7|46.0|10.9|-34.1|-7.1|
|22:53:51, final|25.0|-25.0|40.0|40.0|-30.0|-25.0|

Subsequent samples and the tablet screenshot confirmed the final pose. RC+'s
native I/O Monitor displayed bytes9/10/11=59/4/0. Marker59 requires completion
of all source guards, while4 confirms all four visits and0 replaces the initial
99 only after ClearPoints and the final Here coordinate guard. This is actual
Android execution evidence, not a Windows-only fixture or a compiled-only test.

Post-run Android settings remained accelerometer_rotation=0/user_rotation=1.
No new bridge EOF occurred after the22:52:44 import through result inspection.
The previous22:44:58 EOF followed the intentional GUI disconnect/reference work
and approximately300s without a complete read; it was outside this acceptance.
USB remains selected, no task runs, and the I/O Monitor shows the final results.
This bounded run does not establish a permanent USB reliability fix.

Raw XML samples/observation text and screenshot remain ignored under
.work/point-access-running-*; bridge log is .work/local-winding-usb.err.log.
Raw device notifications and vendor files are not published to GitHub.

## Explicit limits

The simulator retains existing coordinate bounds +/-2000mm and +/-360degrees;
native Epson accepts broader raw coordinate values. These bounds are not a
claim about native limits. New point-access selectors truncate P(expression);
older general motion/point-definition indexing retains its stricter existing
subset policy. Point state is per task/start, not persistent controller memory.
This does not add CR/CS/CT, extra axes, SavePoints/PLabel/PNumber, arbitrary SPEL
support, or a permanent fix for the separate USB disconnect issue.

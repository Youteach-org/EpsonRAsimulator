# Android task controls through RC+ USB

Test date: 2026-12-20, America/Mexico_City. RC+ 7.5.3, SM-T970 Android 13.
Only the owned RAUsbLab project and isolated factory reference were used.

## Delivered

- GUI Pause (194), Continue (196), AbortAll (195, modes 0/1), speed factor
  set/get (19C/19D -> 19E) operate on the Android shared runtime.
- Runtime-driven task start/finish/abort (2EF) and run/pause/idle (2EE) events
  enable the GUI controls. Waiting ticks do not flood notifications.
- Source Speed and Wait Sw(n)=On/Off compose with Call, literal Wait, On/Off
  and six-axis Go JA. All source still validates before execution.
- Event subscription cancels before session teardown. Controls retain peer and
  task ownership checks; collision state is not cleared by these requests.

## Actual GUI/device acceptance

RC+ compiled and transferred the owned multi-destination program without errors
at 21:56:06. The program uses two functions and three different destinations.
Android visibly moved all six joints; a running sample was
`[13.1,-7.9,11.1,14.2,8.6,17.7]` degrees.

Pause during the second movement froze the displayed pose at
`[-2.3,-12.3,25.5,-2.3,17.7,-2.7]`; two separate UI dumps matched.
Continue resumed toward `[-25,-10,30,-25,20,-30]` and the final pose became
`[0,0,0,0,0,0]`. RC+ restored its idle controls.

GUI speed factor 50 was accepted, displayed, and used for a subsequent run.
Runtime tests independently verify the exact duration scaling and unchanged
Wait duration; device samples are not a precision timing measurement.

The first GUI Stop test failed: the task continued because the GUI sent
AbortAll mode 1, which the initial mode-0 probe did not cover. The regression
failed before its fix. After installing the corrected/reviewed APK, RC+
transferred the project without errors at 22:05:53. Main started at 22:06:11;
Stop at 22:06:20 cancelled it. The displayed pose stayed at
`[25,-15,20,25,15,30]` in separate checks, including after the remaining cycle
would have finished. RC+ showed no running tasks, Start enabled and Continue
disabled. The second destination and return-to-zero were not executed.

The tablet was running Visual Lab throughout motion checks. USB transport used
the Windows virtual adapter and ADB forward to Android's loopback server; no
Windows JVM controller was running. No physical robot was connected.

## Validation and boundaries

Final Gradle unit test/build: 860 discovered, 859 passed, zero failures/errors,
one optional private-capture test skipped because EPSON_CAPTURE_DIR was unset.
The APK was signed with the existing app key and installed successfully.
Installed APK SHA256: `4106D28494A61BA60022D26E2206E657925D90D0E239E7389FF45FBE41B950BB`.
No new instrumentation test run is claimed for this increment; acceptance used
the actual RC+ GUI and tablet, with JVM regressions for source/runtime behavior.

Independent code review found one configuration-only Speed helper rejection.
The regression reproduced it, and the final build includes the correction.
Final I/O behavior and input-on blocking/release were verified in runtime tests;
the RC+ I/O monitor was not used to verify them on-device.

The implementation still requires supported source, not only compiled objects.
Variables, loops, expressions, Cartesian motion, general motor/power semantics
and arbitrary SPEL+ remain unsupported. Speed is simulator scaling, not vendor
servo timing. Raw reference packets, vendor binaries and device screenshots
remain private under ignored .work; only original code and this evidence summary
are published.

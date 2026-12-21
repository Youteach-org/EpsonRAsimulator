# RC+ USB foreground-session stability

## Reproduced cause

After the prior triangle acceptance, ADB continued reporting the tablet as
`device`, while forwarded tcp:10001 returned Connection refused. Android's event
log at 2026-12-20 23:50:42 (Mexico City) records screen_timeout=600 seconds,
ScreenOff, MainActivity pause with reason sleep, then onStop. AppSessionViewModel
setForeground(false) intentionally closes EpsonTcpServer. Merely waking the
tablet does not restart that listener. This is an application lifecycle drop,
not proof of physical USB cable failure.

## Correction

While the user-started Epson server runs, AppExperienceRoot requests
View.keepScreenOn on its visible root view. The previous value is restored on
server stop and composition disposal. The connection panel explains this.
No global screen timeout, Android security setting, Windows power policy or
USB driver was modified. Leaving the app or deliberately locking it still ends
the foreground-only controller; interrupted robot actions are not auto-replayed.
Keep Visual Lab open while programming in RC+ on the PC.

## Automated evidence

The new Android regression failed against the previous APK waiting for
keepScreenOn=true. With the fix it passed start, stop, restart and disposal.
The complete EpsonConnectionUiTest class passed **5 tests** on the tablet.
The complete JVM suite/build passed **877 discovered, 876 passed, zero failures
or errors, one optional private-capture skip**. Independent read-only review
reported no actionable findings; actual prolonged device behavior is checked
separately below. Prior externally true keepScreenOn is restored by the code,
but is not a separate instrumented test case.

Installed APK: `.work/usbip-package/android-usb-stability.apk`.
SHA256: B392A9AD7BCE06163653B5EAC187A1A41319B884C4C018793728D95373C07338.
Logs: .work/usb-stability-red.log, usb-stability-green.log,
usb-stability-ui-suite.log and usb-stability-build.log.

## Real RC+ USB idle acceptance

In progress: the same physical cable/port, RC+ USB profile and Android runtime
are connected. Sampling uses only ADB reads and Windows TCP state; it injects
no touch/input or wake event. The test must exceed the original 600000 ms screen
timeout, retain the same backend connection and lastUserActivity timestamp,
and subsequently compile/execute RAUsbLab from RC+. Results will be recorded
before claiming the real-session acceptance complete.

The earlier raw ADB read/write failures remain a separate, unproven root cause.
This fix addresses the reproduced idle screen-off disconnect; do not claim a
permanent cure for all physical USB or host-driver failures.

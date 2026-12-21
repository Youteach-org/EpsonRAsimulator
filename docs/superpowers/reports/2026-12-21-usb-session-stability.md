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

Passed on 2026-12-21, Mexico City time, using the same physical cable/port,
RC+ USB profile and Android runtime. From 00:00:56 to 00:12:10, all 23 samples
reported ADB device, Android Awake and the same established backend connection.
The lastUserActivity timestamp remained unchanged; final inactivity was
732995 ms (12 minutes 13 seconds), exceeding the unchanged 600000 ms timeout.
Sampling injected no touch/input or wake event. No reconnect was required.

At 00:07:18, a 55,722,146-byte APK was copied as a temporary probe in 1.372 s;
device and host SHA256 matched. The temporary copy was removed without
installing it or restarting the app. The same RC+ connection remained active.

RC+ compiled the isolated RAUsbLab project without errors at 00:10:45.
After the idle sampling finished, its GUI started main at 00:13:17 and
reported all tasks stopped at 00:13:30. Android UI samples during execution
changed from [18.7,-24.5,44.3,27.7,21.5,-25.1] to
[19.0,-26.2,43.3,23.4,22.9,-18.8] degrees, then returned to
[20,-20,35,20,25,-15]. These are rounded display readings, not TCP accuracy
measurements. The existing triangle uses a native .pts table, tilted Local,
Tool and linear Move. No user project was edited and no physical robot was used.

Private evidence: .work/usb-stability-soak.json,
.work/usb-stability-transfer.json, .work/usb-stability-joints.json and
.work/usbip-package/ra-usb-stability-run.mp4. Raw device/host logs and video
are not published to GitHub.

The earlier raw ADB read/write failures remain a separate, unproven root cause.
This fix addresses the reproduced idle screen-off disconnect; do not claim a
permanent cure for all physical USB or host-driver failures.

Platform reference: [Android: keep the screen on](https://developer.android.com/develop/background-work/background-tasks/awake/screen-on).
The request is local to the visible app window, not a system-wide timeout change.

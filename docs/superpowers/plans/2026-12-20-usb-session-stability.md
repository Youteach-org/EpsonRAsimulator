# Stable foreground RC+ session

The current Android event log shows MainActivity.onStop at 23:50:42, followed by
onStart at 23:50:44. ADB stays available while tcp:10001 then refuses connections.
Screen timeout is 600000 ms; last app touch was around 23:40. The app has no
keep-screen-on request and intentionally closes its server when backgrounded.

Fix: while the user has started the Epson server, keep the visible app screen on
using Android's view keepScreenOn API. Restore the previous view value when the
server stops or composition is disposed. Do not change global screen settings,
USB drivers, the user's RC+ project, or resume aborted motion automatically.
Add a short connection-panel explanation. Retain explicit background shutdown.

Tests: Android UI regression for start/stop/disposal, RED then GREEN; complete
JVM suite; real RC+ USB connection idle for longer than the tablet's 10-minute
timeout, then compile/start the existing isolated triangle and verify completion.
Collect ADB availability, Android awake/listener state and RC+ evidence. USB
hardware/ADB transport failures remain separate unless reproduced and fixed.

Completed 2026-12-21: RED/GREEN regression, five Android UI tests, 876 JVM
passes and one optional skip; installed APK; 12m13s untouched Android screen
with the same live RC+ backend; 55 MB transfer; RC+ compile and complete
triangle execution on Android. See the
[acceptance report](../reports/2026-12-21-usb-session-stability.md).

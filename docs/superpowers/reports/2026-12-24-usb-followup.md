# USB follow-up — 2026-12-24

## Correction after user clarification

The user confirmed moving or disconnecting the cable during the 10:17 event.
Android's USB-C port record showed connected=false, no-power and no-data before
reconnection. That event cannot establish a spontaneous software fault or prove
that rebooting Android failed under an untouched connection. Earlier observations
below describe symptoms; their cause must not be inferred from the 10:17 event.

A proposed isolated-ADB experiment is inconclusive: after stopping the owned
recovery watcher and detaching the virtual device, the virtual import reappeared.
The echo samples therefore cannot be claimed as a clean bridge-disabled control.
The watcher PID 21412 was stopped for this experiment; no system service changed.

The owned RAUsbLab source was extended to five cycles using For/Next and Call.
It compiled at 10:21:30 and started at 10:22:01. A fresh visible-scene session
monitor began at 10:22:15; final acceptance must use its actual result, not the
earlier monitor that intentionally fails when the connection dialog is closed
and Android's user-activity timestamp changes.

RC+ completed all five cycles at 10:27:09 (5m08s from start). Fresh Android
samples throughout the run show changing joint values; the 10:27:18 sample is
the expected final [0,-20,35,0,25,0]. No new ADB transport failure appears in the
host log during this run. The monitored backend stayed unchanged through the
last sample at 285.031 seconds. That sample failed ONLY because Android user
activity changed, not because ADB, wakefulness or the backend failed. Consequently
this is a successful longer task execution, NOT a passed untouched 30-minute
acceptance. No general fix for every historical interruption is claimed.

The two warehouse regression tests passed (zero failures/errors), including
50 moves, 15 inspection intervals, final pose and absence of collision stop.
The initial Gradle attempt failed due to the restricted Android user directory;
setting ANDROID_USER_HOME to an ignored workspace directory allowed the run.
No production Android code or installed APK changed. The laboratory recovery
watcher was restarted after the experiment, with logs in
`.work/usb-recovery-watch-restored.*`.

The requested uninterrupted RC+ / Android acceptance remains unpassed.
Read-only checks on December 24 found no Android device in `adb devices -l`
and no present Samsung tablet or ADB interface in an authorized Windows PnP
query. The Samsung printer queue is unrelated. RC+ was not running. The
existing exporter and recovery watcher were still running; the watcher reported
`device-missing`. No user program, driver or power setting was changed.

The retained host ADB log contains another transport read/write failure at
01:22:07 on December 21, followed by `device-missing` at 01:22:10. We cannot
determine whether that later event was physical removal or an unsolicited reset.
It must not be presented as a newly reproduced spontaneous failure.

The previously captured 01:09 failure is supported by both host I/O errors and
Android USB DISCONNECTED / CONNECTED / CONFIGURED events. This establishes
transport reenumeration, not its initiating cause. Reconnecting the bridge does
not fix or mask the acceptance failure.

## Next device-dependent experiment

1. Confirm the explicit tablet is online, Visual Lab's server is visible and
   RC+ uses the isolated RAUsbLab USB profile.
2. Run the three-station inspection for a longer session (at least 30 minutes),
   recording task completion as well as transport state. Require explicit starts;
   never automatically replay a task interrupted by loss.
3. Use the bounded `check_android_usb_session.py` checker, with separate host and
   Android USB event logs. Check exit codes before consuming any joint dump.
4. Correlate the first failing layer and timestamps before changing one variable.
   Do not infer a cable, driver or selective-suspend cause from mere availability
   of those settings. Keep raw machine/device identifiers in ignored `.work`.
5. After any justified correction, prove a fresh compile and full execution from
   RC+ on Android, followed by the longer uninterrupted acceptance.

## Device returned, failure reproduced before RC+

The tablet returned at approximately 10:10. ADB briefly reported device, then
read/write I/O errors and offline before RC+ was launched. A targeted reconnect
did not restore usable communication. Restarting the existing ADB server with
the same native-backend environment briefly restored shell access and confirmed
the simulator as Android's resumed activity. ADB again became offline at 10:11:41.
The restart therefore did NOT fix the failure. Starting ADB required execution
outside the restricted environment; no driver or persistent setting was changed.

An authorized PnP query then showed the Samsung composite device, modem and ADB
interface present with OK status while ADB remained offline. This is an observed
PnP/ADB disagreement, not proof of a particular hardware or driver cause.
No new movement or sustained acceptance was performed. Because offline ADB cannot
execute a device reboot, a tablet restart was requested from the user. Continue
the experiment when it returns, without claiming the USB defect is corrected.

## After the user rebooted Android

ADB shell responded and Visual Lab was open. Its connection dialog showed
Server stopped: opening the app alone had not restarted the listener. While it
was stopped, USB imports repeatedly closed and RC+ reported 1808. Starting the
listener on port 10001 restored the virtual USB session without reinstalling a
driver. RC+ connected and compiled RAUsbLab successfully at 10:17:25.

The link then failed again before task execution. The 1800-second checker exited
1 on its FIRST sample at 10:17:41 with `adb-query-failed`; ADB reported offline
and RC+ displayed its disconnect notice. No prolonged run occurred, and there is
no evidence of a new task start. The notice was acknowledged, leaving work stopped.
Rebooting Android is therefore not a demonstrated fix. Private checker evidence:
`.work/usb-20261224-after-reboot.jsonl`.

Separate the two observed problems: a stopped application listener explains the
initial unavailable virtual controller, while recurring ADB offline remains the
unresolved transport defect. Do not reinstall an Epson driver merely because RC+
reported 1808 while the Android listener was stopped.

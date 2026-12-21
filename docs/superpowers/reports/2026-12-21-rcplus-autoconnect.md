# RC+ native automatic connection and sustained Android USB test

Test environment: RC+ 7.5.3, owned RAUsbLab project, Android simulator APK
4518B0F732AD18442ED1AB4B8C3A8632D95F7AF65AB265B84737DD4F560AF6CF,
ADB 37.0.3 native backend, same USB cable/port. No user SPEL program was modified.
All times are 2026-12-21 UTC-6.

## Configuration and reconnection proof

Auto Connect was unchecked in the native PC to Controller Communications dialog.
It was checked and saved with USB selected. This changes RC+'s connection
preference, not a program, driver, Android permission or Windows power policy.
The native option is documented in
[Epson RC+ 7.5 User's Guide, page 153](https://files.support.epson.com/far/docs/epson_rc_pl_70_users_guide-rc700_rc90%28v75r2%29.pdf#page=169).

At 00:48:58, a targeted ADB reconnect deliberately dropped the idle laboratory
session. The existing watcher restored its tunnel and virtual USB import.
RC+ still displayed its disconnect notice. After acknowledging it, Build was
disabled while disconnected. Opening Run/Execute triggered native USB connection
and a build, completed without errors at 00:50:16. No Connect button was pressed.
Start was explicitly requested at 00:51:20; RC+ reported all tasks stopped at
00:51:32. Android's six joint readings changed during the trajectory and returned
to [20,-20,35,20,25,-15]. No interrupted motion resumed automatically.

This proves automatic connection when an operation needs the controller. It does
not prove unattended reconnection behind RC+'s modal disconnect notice. No vendor
binary was patched and no script blindly dismisses future dialogs or starts tasks.

## Sustained session and load

The 20-minute monitor began at 00:50:35. Final acceptance is pending completion
of its samples and a fresh compile/run at the end. Initial ADB is device,
Android is Awake, and one backend connection exists. Android touch activity
is tracked to distinguish real idle stability from artificially waking the screen.

From 00:52:15 to 00:52:20, five successive 55,722,146-byte transfers completed
at approximately 59-62 MB/s (278,610,730 bytes total). Each remote SHA256 matched
the source APK. Only a uniquely named temporary probe file was written and then
removed; no install, app restart or Android input occurred during these copies.

The reusable `check_android_usb_session.py` records read-only JSONL observations,
rejects changed sessions and distinguishes a denied observation from a transport
failure. It does not recover anything or open another simulator connection.
The first private monitor attempt lacked Windows TCP-inspection permission and
was discarded; the actual sustained monitor uses authorized read-only access.
All 24 Python recovery/USB-IP/soak tests pass. A real non-elevated CLI check
returned windows-tcp-query-failed with exit 1; an authorized four-sample CLI
check preserved the same backend/activity and exited 0. No Android production
code or APK changed in this increment, so the preceding JVM/build results apply
to the same installed APK rather than a newly claimed build.

Private evidence: .work/usb-autoconnect-long-soak.json,
.work/usb-autoconnect-first-run.json, .work/usb-autoconnect-transfers.json,
.work/usb-soak-runner-smoke.jsonl. Raw host/device identifiers are not published.

## Limits

The earlier persistent ADB read/write failures have not recurred spontaneously
in this test. A software reconnect is not a reproduction of a physical failure.
PC/tablet reboot, physical cable removal during active motion, unattended handling
of RC+'s modal notice, and longer multi-hour acceptance remain separate work.
RC+ must reconnect and the operator must explicitly start any new task after loss.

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
RC+ still displayed its disconnect notice. After acknowledging it, opening
Run/Execute triggered native USB connection
and a build, completed without errors at 00:50:16. No Connect button was pressed.
Start was explicitly requested at 00:51:20; RC+ reported all tasks stopped at
00:51:32. Android's six joint readings changed during the trajectory and returned
to [20,-20,35,20,25,-15]. No interrupted motion resumed automatically.

This proves automatic connection when an operation needs the controller. It does
not prove unattended reconnection behind RC+'s modal disconnect notice. No vendor
binary was patched and no script blindly dismisses future dialogs or starts tasks.

## Sustained session and load

The 20-minute acceptance FAILED. The monitor began at 00:50:35 and retained
the same backend and Android touch timestamp through its last successful sample
at 01:09:04 (1110.61 seconds). ADB then disappeared briefly and RC+ displayed
its disconnect notice. The monitor exited nonzero when the backend disappeared.
This must not be reported as a completed 20-minute stable session.

Host ADB logged read failed / write Input-output error at 01:09:33. Android's
own clock logged UsbFfs connection reset, USB DISCONNECTED, CONNECTED and
CONFIGURED around 01:09:29. No reset/reconnect command was issued then. These
observations identify a USB transport reset, not a new source-language failure;
the underlying host/driver/cable cause remains unproven. Android was awake and
the application task had already finished. Raw logs remain private.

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
code or APK changed in this increment. With the new inspection-example test,
the full JVM suite reports 880 tests: 879 passed, one skipped, no failures/errors.

## Different six-axis task and real recovery

`UsbWarehouseInspection.prg` replaces the repeated triangle in the owned RAUsbLab
project. It visits three stations (left, upper, right), changes wrist orientation,
marks inspection with simulated output 73 and returns to [0,-20,35,0,25,0].
It uses ten joint moves and three helper calls. No object pickup is claimed.

RC+ initially rejected LF-only source with error 3100 on line 1. Converting the
same text to CRLF resolved it; compilation/upload completed at 01:07:44.
Git attributes now preserve CRLF on example checkout. The Android runtime accepts
either line ending, so local parser tests alone could not expose this RC+ issue.

RC+ started main at 01:08:25 and reported all tasks stopped at 01:09:27.
Android samples include left [-35,-15,25,23.1,39.8,35], upper [0,-30,45,35,45,65],
right [35,-10,30,-25,40,-45] and the expected final waiting pose. A local video
was recorded. The last two joint-observation rows after ADB disappeared reused a
stale XML file and are invalid; they are excluded from this evidence. The follow-up
collector checks command exit codes before reading XML.

After the spontaneous loss, ADB/forward/import were available without manual
transport reset. Acknowledging RC+'s notice and opening Run connected and
recompiled successfully at 01:10:02, without pressing Connect. A new explicit
Start was issued at 01:10:28 to validate execution on the recovered connection.
RC+ reported all tasks stopped at 01:11:30. Fresh Android observations confirmed
changing upper/right poses and the final [0,-20,35,0,25,0], with all observation
commands succeeding. This verifies compile AND execution after the actual loss.

Private evidence: .work/usb-autoconnect-long-soak.json,
.work/usb-autoconnect-first-run.json, .work/usb-autoconnect-transfers.json,
.work/usb-soak-runner-smoke.jsonl. Raw host/device identifiers are not published.

## Limits

USB read/write failure did recur spontaneously in this test. Successful automatic
transport recovery and later compilation do not establish uninterrupted stability.
PC/tablet reboot, physical cable removal during active motion, unattended handling
of RC+'s modal notice, and longer multi-hour acceptance remain separate work.
RC+ must reconnect and the operator must explicitly start any new task after loss.

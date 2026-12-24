# USB follow-up — 2026-12-24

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

No new movement or sustained acceptance was performed while the tablet was absent.

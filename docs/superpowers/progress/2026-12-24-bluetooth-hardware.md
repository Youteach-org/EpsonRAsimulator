# Manual Bluetooth hardware evidence — 2026-12-24

Scope: owned Android simulator and isolated RC+ RAUsbLab only. User program and
physical robots were not used. RC+ remained on its USB profile; Windows exporter
explicitly selected backend11003, carrying the existing stream through RFCOMM.
Device identifiers and raw logs remain in ignored `.work`.

## Observed with initial Bluetooth APK (bf5905a)

- APK installed in place with the existing signing key. User granted Android's
  nearby-device permission; manually started Bluetooth listener.
- Ten version queries succeeded. Their original timing used Python3.12 Windows
  monotonic clock and was quantized; do not use those timings as latency evidence.
- A five-second connection attempt timed out. A later explicit fifteen-second
  attempt connected in7.625s and completed100 version queries: application RTT
  min8.459ms, median9.9965ms, max108.780ms. RTT now uses perf_counter; deadlines
  remain monotonic. This measures protocol processing plus transport, not RF alone.
- An elevated background relay attempt also timed out at15s. A subsequent manual
  invocation succeeded. Intermittent establishment still needs observation; no
  automatic retries or fallback were added.
- RC+ connected through USB virtual adapter to Android Bluetooth. Recompile
  completed without errors at10:58:03; near-limit sweep started10:58:38.
- Android UI confirmed changing joints, including J1+166.4 and J4-147.4 degrees.
  J5 stopped at-129.44 degrees. Collision task notifications were observed.
- RC+ displayed communication disconnect around10:59:30, while RFCOMM client and
  exporter import remained open. This run is NOT a stability acceptance pass.
  Runtime-thread scheduling of heartbeat replies was identified as a delay risk;
  the observed disconnect's exact cause is not proven solely by these logs.
- Explicit relay termination at11:01:52 preserved pose
  (0,-20,35,0,-129.44,0). New manual Bluetooth connection and RC+ connection worked
  without restarting either app. USB recovery watcher had remained active and
  reattached the virtual import; it was then stopped. Thus this first reconnect
  does not prove fully manual virtual-import recovery.
- A different three-station inspection program recompiled successfully11:03:39
  after converting the isolated lab copy to CRLF (LF-only causes RC+3100).
- That inspection started11:04:26 and finished11:05:27. Android observations
  showed left-station pose(-35,-15,25,25,40,35), then movement at the right station.
  RC+ returned to no tasks running, with no disconnect notice in this61s run.
  This is an executed program after reconnect, not merely a version/connect test.

## Heartbeat fix hardware repeat

- Reviewed fix d8cfe52 passed889 JVM tests (one skipped, zero failures/errors);
  Python suite47 passed. Correctly signed APK installed in place11:07:24.
- New manually selected Bluetooth session connected to RC+ USB. Sweep recompiled
 11:09:55 and started11:10:37. At11:11:35 collision stopped the task near J5-128.7
  degrees; RC+ remained connected and returned to no tasks running, without the
  previous communication-disconnect notice. The sweep intentionally cannot finish
  through a collision; this verifies stop behavior, not all13 requested poses.
- Windows USB/IP driver also retries its same virtual import independently of the
  Python USB watcher. It can consume a new manually started relay. This is not
  transport fallback; see WIRELESS.md for scoped pending-attach cancellation.
- Inspection recompiled11:12:02 and started11:12:28. RC+ Pause enabled Continue;
  Android pose settled at(-35,-15,25,-15.6,27.8,-21.9) degrees (UI precision).
  Relay was explicitly terminated and pending host-driver reattachment cancelled
  with the loopback-scoped `attach --stop`. A later manual relay start left
  `usbip port` empty until explicit attach succeeded on port1. Android retained
  exactly the paused pose across loss and reconnection; no task replay occurred.
  Neither Android nor RC+ was restarted during this controlled reconnect.
- RC+ reconnection showed no running tasks; explicit recompile succeeded11:14:23.
  Explicit execution started11:14:54. During movement, `adb forward --list` was
  empty, independently confirming that the USB/ADB backend was not carrying RC+
  traffic or being used as fallback.
- Post-reconnect execution completed11:15:56 (62s), returning Android to
  (0,-20,35,0,25,0). The final Bluetooth session stayed open214.469s, transferred
 20,156bytes toward Android and12,199bytes toward exporter, and ended with peer
  EOF only when the Android listener was deliberately stopped for USB regression.
  Connection setup for that session was1.906s. This is a bounded hardware test,
  not a claim about indefinite stability or every Bluetooth chipset.

## USB regression and remaining limits

Bluetooth was stopped manually and exporter restarted with unchanged default11002;
Android USB listener and explicit ADB11002→10001 forward were restored. RC+ USB
connected, recompiled without errors11:18:15, and ran the inspection11:18:48–11:19:50.
Android joint movement was observed during that62s execution. No disconnect
notice occurred. Final selected transport is USB, with no wireless relay running.

Bounded Bluetooth acceptance on this hardware is complete: compile/run, pause,
collision stop without communication loss, pose preservation, explicit reconnect
without app restarts, no replay and post-reconnect compile/run. No general
indefinite stability or all-device acceptance is claimed. Signal and live RTT are
still unmeasured in the Android UI; the standalone probe provides actual RTT.
Optional Wi-Fi was evaluated but Android LAN listener is not implemented; do not
advertise end-to-end Wi-Fi availability. Next validation needs another compatible
Android/radio combination; optional Wi-Fi needs its own explicit LAN/access design.

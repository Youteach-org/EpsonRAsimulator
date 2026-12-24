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

## Pending acceptance

Install the heartbeat scheduling fix after tests, repeat near-limit collision and
normal task completion, then explicitly disconnect/reconnect with USB watcher
stopped. Verify pause/stop, no automatic transport switch or task replay, and
post-reconnect recompilation/execution. Optional Wi-Fi was evaluated but Android
LAN listener is not implemented; do not advertise end-to-end Wi-Fi availability.

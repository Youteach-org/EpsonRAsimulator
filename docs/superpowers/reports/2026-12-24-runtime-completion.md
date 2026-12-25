# Runtime completion evidence

Active scope: [complete runtime workstream](../plans/2026-12-24-spel-complete-runtime.md).
A milestone does not imply full SPEL/controller equivalence.

## USB import churn mitigation

Previously ADB presence/forwarding alone could cause import attempts with no
Android listener. The watcher now reads `adb shell ss -ltn` passively and requires
LISTEN port10001 before import. Failure delays3/6/12/24/30 seconds reset after
transport-ready. No protocol probes, ownership removal or wireless fallback.

Five tests reproduced old behavior; root's Windows suite passed72 tests.
Actual Android listed `[::ffff:127.0.0.1]:10001`; updated recovery returned
transport-ready at18:55:20. Android also emitted a netlink permission warning,
but exited0 and returned the LISTEN row. This verifies listener inventory,
not responsiveness or RC+ negotiation.

ADB had gone offline. Reconnect-offline did not restore it; starting the native
daemon outside restricted execution restored device status. No driver/backend
change occurred. The underlying intermittent ADB failure remains unresolved.

## Native batch I/O

Verified request0x214/reply0x215 byte reads are now implemented with count/range
validation and one immutable runtime snapshot. Ten focused JVM tests passed;
installed native COM to actual Kotlin runtime passed18 reads with exact bytes,
lengths and unchanged state. See [batch evidence](2026-12-24-native-batch-io.md).
Android USB and complete native Monitor UI acceptance are still pending.

## Atomic source Out milestone

Code57e97e6 adds Out(port) and Out port,expression. Static ports0..511 and
runtime integer payload0..255 are checked before atomic eight-bit commit.
Reads use prewrite I/O; neighboring bits are retained. A byte overlapping another
task's gripper output rejects before changes. Out drives existing actuator I/O;
it does not implicitly wait for gripper completion. Review caught a legacy-start
preflight omission; its regression failed before the fix and passed afterward.
Full JVM958 tests:957 passed,1 skipped,0 failures.

APK SHA256 `7ad4ac7dcda33bd59813e51f6c6ba7fde6f5f8ab685be9bc7e6b41819da7cbdc`
is preserved as `.work/byte-output-validated.apk` while VM changes proceed.
Fast push56,052,914 bytes took1.328s total (1.032s copy,51.8MB/s), digest matched,
and pm install returned Success. RC+ GUI compiled UsbBatchIo at19:04:11;
main ran19:05:02–19:05:52 on Android. Native reads confirmed inputs64=1/65=0
and outputs74/76/77=1, outputs0/73/75=0. The source checks Out(9)=52 after the
round trip and publishes status bits via byte writes. No local demo ran.
Evidence: `.work/byte-output-fast-install.json`, `.work/out-success-probe.txt`.
After user reconnection, ADB and passive recovery returned transport-ready at
19:12:31. With Demo off, RC+ rebuilt19:12:41 without errors. Empty-cell main ran
19:13:28–19:13:29. Independent native probe confirmed both inputs64/65=0,
error75=1 and outputs0/73/74/76/77/78/79/80=0. Joints remained
(20,-10,30,0,-110,0). Evidence `.work/out-empty-probe.txt` and
`.work/out-empty-after.xml`. Both Out acceptance cases are now complete.
Underlying intermittent ADB disconnect and the rest of the workstream remain open.

## Runtime loops and native batch reads on Android

Commits1853a90 (runtime loops), a71d274 (native byte reads) and2d7ea3a
(standalone scalar timing primitives) passed the combined JVM suite:
984 tests,983 passed,1 skipped,0 failures/errors. APK build succeeded in1m23s.
The timing primitives are not yet connected to source motion and are not evidence
of AccelS/SpeedR support.

Frozen APK `.work/runtime-loops-validated.apk` SHA256
`70512aa6e95e7b29cc8ca9b4b7925b6115a3373e9e218e003790cf362a356726`
transferred56,057,324 bytes in1.312s overall (1.037s copy,51.6MB/s). Remote hash
matched and separate pm install returned Success. Evidence
`.work/runtime-loops-fast-transfer.json`.

RC+ GUI compiled the initial UsbRuntimeLoops fixture19:18:29 and main ran
19:19:41–19:19:51. Its runtime For captures In(8)+11, then a post-test Do loop
updates byte outputs; final conditional checks both counters before writing52.
An initial LF-only source was rejected by the Windows linker as Main undefined;
normalizing the isolated lab source to CRLF resolved it.

After completion and GUI disconnect, the guarded native USB batch probe read
two-byte ranges at ports0,8,9 for both IN and OUT. Every returned byte matched
individual-bit readings of the quiescent Android runtime. Input8=1, Output9=52,
native exit0 and ANDROID_USB_BATCH_READS_OK=true. Evidence
`.work/runtime-loops-android-batch.txt`; reproducible probe
`tools/protocol/UsbBatchIoStateProbe.cs`. Full native Monitor UI is still separate.

The fixture was extended to40 cycles and rebuilt19:20:33. Main ran
19:20:56–19:21:46 with a pause in between: RC+ enabled Continue/disabled Pause,
retained that paused state, then resumed and finished. The independent USB batch
probe again verified Output9=52 and Input8=1, every byte matching bit reads;
evidence `.work/runtime-loops-resumed-batch.txt`. Dynamic loop functions still reject motion,
configuration and Call pending subsequent stages; this is numeric/I/O support.

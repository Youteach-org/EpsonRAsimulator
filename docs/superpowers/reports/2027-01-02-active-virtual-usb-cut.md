# Active virtual USB import cut — native recovery acceptance

Date: 2027-01-02, UTC-06:00. **Scoped acceptance passed.** During an active owned `runedit`, removal of the loopback virtual USB import interrupted transport and the Android simulator stopped at its displayed pose. It retained that pose across an explicit USB reimport and native reconnect. Native recompilation succeeded, and a separately requested positive run finished with expected I/O and unchanged saved data.

This was **not a physical cable cut**. The virtual USB import on port 1 was deliberately removed and recreated. It is also distinct from the earlier same-import native logical Disconnect/Connect acceptance: no native global `f/4` was requested to perform this cut. RC+, Android, ADB and the existing exporter were not restarted during this comparison.

Sanitized evidence: [active-virtual-usb-cut.json](evidence/2027-01-02/active-virtual-usb-cut.json). Private action, pose and filtered protocol sources are listed there. No original user program or product code was changed for this test.

## Active interruption and retained pose

| Local time | Evidence |
|---|---|
| 00:48:25.165 | Native `runedit` Started; TaskEvent `0x2ef`, parameter 65537. |
| 00:49:21.273746 | Displayed moving joints `(26.2,-40.8,72.2,28.1,-44.5,-14.9)`. |
| 00:49:24.635008 | Displayed joints changed to `(23.3,-37.7,66.5,25.2,-45.9,-9.8)`. |
| 00:49:26.2205854 | Owned loopback virtual USB port 1 removal recorded; exit code 0. |
| 00:49:26.237 | Exporter recorded USB/IP-client stream EOF at the command header. |
| 00:49:27.825332 | First post-cut sample showed `(23.2,-37.6,66.2,25.1,-46.0,-9.5)`. |
| 00:49:51.392 / .428177 | Replacement laboratory import accepted / root verified transport-ready. |
| 00:49:59 | Root acknowledged the native disconnect modal. |
| 00:50:07 | Root invoked native F5 reconnect; speed-factor GET returned 10. |
| 00:50:25 | Root screenshot: native Ctrl+Shift+B compilation complete, zero errors. |
| 00:51:10.038281 | Last sample before the explicit new run retained the same stopped pose. |

The cut occurred 61.0554204 seconds after the original Started event. The metadata contains no Finished or Aborted event between that start and the cut, and no native `f/4` in the cut/recovery interval. Differing pre-cut poses demonstrate actual motion before interruption; this was not an idle disconnect test. The closed stream cannot itself provide a reliable terminal task event for the interrupted run, so no unobserved Aborted event is invented.

Across both pose files, **31 samples** retained exactly `(23.2,-37.6,66.2,25.1,-46.0,-9.5)` from 00:49:27.825332 through 00:51:10.038281: **102.212949 seconds between sample timestamps**. This interval includes reimport, reconnect and recompilation. No automatic replay was observed before the explicit positive run.

Pose timestamps precede UI hierarchy acquisition. They describe sampled displayed state, not continuous telemetry or an exact stop/safety-response latency. The gap between the two files also limits continuous-coverage claims.

## Explicit positive recovery

| Local time | Evidence |
|---|---|
| 00:51:11.807 | Explicit new `runedit` Started, TaskEvent parameter 65537. |
| 00:51:12.876631 | Displayed joints changed to `(23.3,-36.8,64.6,26.0,-45.0,-10.4)`, followed by further observed motion. |
| 00:52:22.192 | Positive run Finished, TaskEvent parameter 65539. |
| 00:52:24.492762 | First post-finish sample showed final home `(25,-25,40,40,-30,-25)`. |
| 00:52:29 | Root verified unchanged saved-point and owned-main hashes. |
| Around 00:53 | Root native I/O Monitor screenshot verified bytes 9/10/11 = **63/4/91**. |
| 00:53:04.059343 | Last final-pose sample still showed home. |
| 00:53:24.5208610 | Root final process, ADB transport and orientation checks passed. |

The explicit Started-to-Finished interval was **70.385 seconds**. All 14 post-finish pose samples showed the same final home. The root also verified native Run displayed factor **10** and all tasks stopped. This demonstrates a successful positive run after explicit transport recovery, not an automatic resumption of the interrupted task.

## TaskEvent interpretation

The mapping was checked directly in [EpsonProgramProtocol.kt](../../../app/src/main/java/mx/youteachtk/epsonrasimulator/epson/protocol/EpsonProgramProtocol.kt), lines 34–42. The parameter is `(slot << 16) | event_kind`:

| Slot 1 parameter | Low-word event | Meaning |
|---:|---:|---|
| 65537 | 1 | Started |
| 65538 | 2 | Aborted |
| 65539 | 3 | Finished |

The final `65539` event is **Finished**, not Aborted.

## Continuity and preservation

The root verified the same process IDs at the final check: RC+ 76284, Android simulator 18584, ADB 56844 and owned exporter 74368. ADB remained `device`, transport 16. Orientation remained `accelerometer_rotation=0`, `user_rotation=1`. The virtual import was intentionally replaced; app/exporter process continuity must not be confused with import continuity.

Root hash verification at 00:52:29 matched the unchanged values:

- Saved-point snapshot SHA-256: `d2594880dee3e62a6f6ebc20e67f7b9d21cc6d575f548dfb76c5022e5c9f1a58`.
- Owned lab `Main.prg` SHA-256: `C4E958737B051B4C66F779007BE338BB6463F2A8104063E675F57AFFC85A2E1B`.

The original user program was untouched. Continue using the owned `runedit` fixture; the separate `main` entry would alter the saved-point test value and is outside this acceptance. After the final check, RC+ was minimized, connected and without an active task; the raw samplers had finished.

## Acceptance boundary

This passes one active-motion **virtual USB import removal → explicit reimport → native reconnect → compile → positive run** sequence, with sampled stop/pose retention, no observed automatic replay, retained factor 10, expected native I/O and unchanged saved data. File-parsed evidence and root-observed screenshots/hash/process checks are separately labeled in the JSON.

It does not certify physical cable unplug/replug, electrical or tablet USB/ADB loss, arbitrary physical USB-driver recovery, repeated stress/long-duration reliability, exact safety latency, or a permanent RC+ UI-stall/retained-memory fix. Those limits remain open. The earlier same-import logical Disconnect/Connect acceptance remains a separate result; this sequence intentionally uses a replacement virtual import.

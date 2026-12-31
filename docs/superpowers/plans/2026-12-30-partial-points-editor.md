# Partial points and RC+ editor synchronization

Goal: teach individual point coordinates/flags and exchange point data with the
actual Windows RC+ editor over the existing simulator USB bridge.

Architecture: retain the native undefined-component mask in the shared point
model and native v2 tables. Implement only observed editor protocol operations,
using the same project/runtime ownership and persistence boundaries as SavePoints.
No independent editor-only copy may silently overwrite running task point memory.

Constraints: original programs untouched; isolated RAUsbLab only; USB remains
default; no physical controller; preserve Android landscape lock and fast APK
transfer. User has requested autonomous implementation and independent review.

- [x] Measure native partial-point masks, reads, writes and motion requirements.
- [x] Reproduce missing partial-point behavior with failing tests; implement
  component masks and preserve them through expressions, tables and saves.
- [x] Observe RC+ editor read/write operations and implement the measured bridge
  substrate with bounded protocol tests and project ownership checks. Both later
  metadata and upload-preparation corrections also passed their software gates below.
- [x] Run regression suite, independent review, build and fast-install candidate:
  latest 1295 discovered/1294 passed/1 skipped/0 failures/errors; clean independent
  review and APK digest recorded in the acceptance report. These checks include
  both metadata and exact upload-preparation-mode fixes.
- [x] Implement project enumeration 0x236/0x237; verify native API counts 5/2/0,
  successful subsequent exports, and real GUI SavePoints file listing/readback.
- [x] Verify visible Visual Lab screen-awake policy on the actual tablet:
  corrected UI test passed 1 test/4.089s, landscape settings 0/1 retained.
- [x] Correct metadata rejected by GUI Save All at 01:00:25 (4660), run
  regression/review/build/install checks, publish 4d2c082. Rebuild then runedit
  consumed X=88 on Android with I/O 63/4/88 and sampled intermediate motion.
- [x] Correct the additional 0x97 parameter 0x10001 upload preparation rejected at
  01:26:42; accept exactly modes 1/0x10001, pass required checks, install and
  publish 63933f6.
- [x] Actual GUI Save All of P299.X=91 passed without 4660; Android durable
  robot1.pts exactly matches Windows (2097 bytes), with X=91, checked before Start.
- [x] Execute the saved edit through normal GUI runedit: 63/4/91 and Android
  route motion observed. No manual Rebuild, but Start auto-compiled at 01:40:38;
  this does not prove absolute execution without recompilation.
- [x] Recover the owned USB/IP import and rerun with committed X=91 and no replay:
  second GUI run returned 63/4/91 with Android motion. Direct reconnect failed
  1807; seamless reconnect remains a separate open transport item 29.
- [x] Update acceptance, HANDOFF and complete numbered known-pending inventory;
  commit and push each significant verified increment to the authorized branch.

Checkpoint 2026-12-31 01:51 UTC-6: c6120e1, 4d2c082 and 63933f6 are pushed. Initial
main passed with I/O 62/4/77 and partial GUI readback. After the metadata fix,
Rebuild 01:12:17 and runedit 01:13:17–26 passed with I/O 63/4/88, intermediate
Android pose (22,-22,37.8,38.7,-30,-19.5), then (25,-25,40,40,-30,-25).
This was after Rebuild. Save All X=89 and X=90 still failed; the second capture
isolated upload-preparation parameter 0x10001. The exact-mode correction is now installed
with full suite/review green; Visual Lab USB server is active, landscape 0/1.
GUI Save All of X=91 now passed (01:36/01:37:03), including exact durable Android
file comparison before Start. GUI runedit 01:41:02–32 then passed 63/4/91 with
14 Android samples (9 distinct poses), after automatic compilation 01:40:38.
No manual Rebuild was issued; zero recompilation is not claimed for that run.
Direct reconnect failed 1807 while ADB remained connected. Detach/reimport of
verified loopback USB/IP port 01 restored it without application restarts.
Second run 01:48:35–01:49:05 returned 63/4/91 with Android motion and unchanged
saved snapshot. Functional points/editor acceptance is closed; transparent
reconnection remains open under inventory item 29, with cause unconfirmed.
Normal bridge restored after capture cleanup. Details and APK:
[incremental acceptance](../reports/2026-12-31-partial-points-editor-acceptance.md).

Review focus: undefined zero backing must not become a motion target; assigning
one component must preserve all others and label/configuration; malformed or
oversized editor transfers must not mutate existing points; active-task edits
must be rejected or explicitly serialized; reconnect/project switches must not
publish stale points from a previous project. Tests must cover these boundaries.

Known research dependencies: installed native Virtual reference is exclusively
leased by root; release Android forward11002 before using it and restore USB
afterwards. Protocol and partial-point agents do not operate shared hardware.

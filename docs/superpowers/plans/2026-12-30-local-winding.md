# Local conversion and winding implementation plan

> Use the existing Kotlin runtime, isolated native reference and RAUsbLab hardware acceptance. User authorized autonomous implementation and parallel work.

**Goal:** Execute @local point conversions and Epson J4/J6 winding flags from RC+ on Android.

**Design:** Extend the existing point-expression evaluator, keeping coordinate relabel (/n) separate from coordinate conversion (@n). Transform a point from its source Local into the destination Local without changing its base-frame pose; apply expression order measured in the isolated Epson reference. Carry winding metadata through parser, point tables, Here capture and bounded analytic IK. No robot-limit, singularity or collision bypasses.

**Constraints:** USB default; wireless manual only; original programs untouched; only RAUsbLab modified for acceptance. Preserve horizontal lock and use the single-top Android launcher. Vendor files/raw captures remain ignored. No physical controller access.

## Work and acceptance

- [x] Measure @local syntax/order and winding boundaries with the owned virtual reference.
- [x] Write failing Local conversion tests (rotated frames, round trip, undefined frames, arithmetic order and Here); implement parser/evaluator support.
- [x] Write failing winding tests; implement J4/J6 classification, matching, point-table acceptance and source overrides within existing joint limits.
- [x] Add a different guarded task combining translated/rotated Local frames, Here, winding choices and tool rotations; verify its final pose/output.
- [x] Run full JVM regressions and assemble APK; install through normal fast ADB.
- [x] Compile/run the new task from the actual RC+ GUI into Android; observe intermediate and final motion plus native completion output.
- [x] Record exact coverage/limits and preserve rotation lock; include this checkpoint in the GitHub synchronization.

Acceptance: [native reference](../reports/2026-12-30-local-winding-reference.md)
and [Android/RC+ execution](../reports/2026-12-30-local-winding-acceptance.md).
1134 JVM tests passed, 1 skipped; RC+ compiled and completed the new task on
Android with final joints (20,-20,35,190,-25,210) and output byte 9 = 57.

## Review focus

- Conversion must retain physical pose and point posture, unlike /n relabel.
- Missing Local and invalid winding flags must fail before changing points or moving.
- Negative winding endpoints must follow measured Epson intervals.
- Linear motion may not silently switch winding/configuration branches.
- Source precedence, imported metadata and Here must agree; no hardcoded task result.

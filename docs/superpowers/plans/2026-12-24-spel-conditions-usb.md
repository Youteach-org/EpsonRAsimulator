# Compound SPEL conditions and USB investigation

**Goal:** Coordinate simulated stations with live input combinations and identify
an evidence-backed repair for the remaining USB interruption.

**Architecture/design:** Extend the bounded source parser and typed runtime
condition model with And/Or/Not, parentheses and ElseIf. Inputs are sampled from
one canonical runtime state when the decision executes. Numeric expressions and
addresses remain compile-time; no general numeric VM is implied. Both paths are
validated and retain their own motion/tool/local continuation context. Existing
single-bit programs stay compatible. Until operator precedence is verified in
the vendor reference, mixed And/Or at one level requires explicit parentheses;
ambiguous expressions reject instead of guessing. USB remains default with no auto fallback.

**Constraints:** Only Epson RA Simulator and isolated CodexRALab/RAUsbLab; no
user program or physical robot. No irreversible OS changes. Reuse current signed
APK environment and owned USB/IP adapter. Do not treat NATIVE ADB as proven cure.
User authorized autonomous multiagent implementation without design checkpoints.

## Tasks
- [x] Verify syntax against available Epson references; add failing condition tests.
- [x] Implement bounded condition parsing/evaluation and ElseIf lowering, with
  precedence, nesting, invalid addresses, malformed source and resource limits.
- [x] Add station round-trip sample and integration coverage for source/destination
  combinations, actual attachments, pause/stop and unsupported syntax rejection.
- [x] Correlate host ADB/device USB/app/exporter evidence for13:14 loss. Implement
  only demonstrated software defects, with regression tests; separate physical
  signal loss from application or bridge shutdown.
- [x] Run targeted and full regressions, build/sign/install Android APK.
- [x] Compile/run the new sample through RC+ USB on Android, observe both transfer
  directions and decision outcomes; check stop/reconnect, record real failures.
- [x] Independent review; update HANDOFF/master plan/report; commit/push milestones.

Bounded implementation/acceptance checklist complete. Remaining native ADB USB
resets are unresolved: two bulk-transfer interruptions occurred after exporter
corrections. This checklist does not claim a permanent stability repair.

## Ownership
wireless_android: Kotlin implementation and focused tests.
wireless_review: syntax/sample/integration review.
wireless_windows: USB evidence and verified tooling fixes.
root: integration, full build, real RC+ Android acceptance and GitHub.

## Acceptance limits
No claim of full SPEL, permanent cable stability or other-device certification.
If hardware USB loss remains despite software fixes, report exact evidence and
remaining blocker. Never suppress disconnect errors or replay stale motion to
make the connection appear stable.

# Saved points and labels

Scope: SavePoints, PLabel, PLabel$ and PNumber in the Android SPEL runtime,
with project-scoped durable point files and an isolated RC+ USB acceptance task.
Original programs, USB default and Android orientation settings remain untouched.

- [x] Establish installed/native semantics with the isolated Virtual controller.
- [x] Add failing source/runtime tests for save/load and label identity/lifecycle.
- [x] Implement bounded text expressions, local strings and point operations.
- [x] Persist point files atomically; surface storage failures before continuation.
- [x] Run regression suite, independent review and build APK.
- [x] Fast-install and execute a different labelled route from RC+ on Android.
- [x] Verify saved data after app recreation, update HANDOFF and push GitHub.

Review focus: evaluation order, undefined/duplicate labels, file isolation,
storage failure rollback, snapshots, task restart/reopen and orientation lock.
Raw vendor data and hardware evidence stay in ignored .work.

Review ledger: combined storage limits, program/project ownership and filename
normalization were reproduced by failing tests and fixed. Legacy LoadPoints
startup validation and frozen imports were retained after regression failures.
Ruling: partial-point axis/flag definition remains outside this increment;
label-only points fail closed until assigned a complete P pose. Cost: programs
that teach incomplete points one coordinate at a time remain unsupported.

Hardware acceptance: actual RC+ GUI USB builds and Android executions passed
on 2026-12-30. Main completed23:25:53 with bytes9/10/11=60/4/103;
restore completed23:29:23 after app recreation with61/4/103. Changing tablet
joints, final pose, unchanged saved-file hash and horizontal lock were verified.
Implementation commit d2eeae4 is on the authorized GitHub branch; acceptance
documentation accompanies the final checkpoint. See the acceptance report.

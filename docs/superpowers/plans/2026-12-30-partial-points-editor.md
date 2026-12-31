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

- [ ] Measure native partial-point masks, reads, writes and motion requirements.
- [ ] Reproduce missing partial-point behavior with failing tests; implement
  component masks and preserve them through expressions, tables and saves.
- [ ] Observe RC+ editor read/write operations and implement the missing bridge
  behavior with bounded protocol tests and project ownership checks.
- [ ] Run regression suite, independent review, build and fast-install APK.
- [ ] Execute a different partial-point task from RC+ on Android and verify
  editor readback/edit/re-execution, including undefined data and reconnect.
- [ ] Update acceptance, HANDOFF and complete numbered known-pending inventory;
  commit and push each significant verified increment to the authorized branch.

Review focus: undefined zero backing must not become a motion target; assigning
one component must preserve all others and label/configuration; malformed or
oversized editor transfers must not mutate existing points; active-task edits
must be rejected or explicitly serialized; reconnect/project switches must not
publish stale points from a previous project. Tests must cover these boundaries.

Known research dependencies: installed native Virtual reference is exclusively
leased by root; release Android forward11002 before using it and restore USB
afterwards. Protocol and partial-point agents do not operate shared hardware.

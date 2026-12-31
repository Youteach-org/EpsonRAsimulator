# Epson Emotions main on Android

> Superseded as the active priority on 2026-12-30 by the user's explicit direction:
> develop and validate the general RC+ Android simulator first. This is a retained
> compatibility backlog, not the current implementation goal or a completion claim.

**Goal:** Execute an unchanged isolated copy of PruebaEmotions main through RC+ in Android, including drawing, board manipulation, erasing and return.

**Architecture:** Extend the existing source runtime and SharedRuntime. All scene and tool operations must have real simulation effects. Unsupported instructions remain failures. Do not replace the source program with prerecorded motion. USB remains default; wireless remains explicit.

**Scope:** User explicitly approved implementing missing functionality, isolated program copy, RC+ hardware validation and GitHub synchronization. Original program and backups are read-only. No physical controller. main10/ESP32 is a subsequent milestone, not acceptance for main.

## Tasks and acceptance

- [ ] Create ignored isolated project copy, compare hashes with original, audit exact dependencies and record baseline rejection.
- [ ] Complete required numeric/string/control language semantics with meaningful unit tests. First increment: Double declarations without silently reducing precision.
- [ ] Implement point values, dynamic indices/offsets/components, Here/Agl/PAgl/TargetOK/LJM and configuration branches against actual robot kinematics; test unreachable and ambiguous configurations.
- [ ] Implement named scene objects and SimGet/SimSet properties with runtime ownership, Pick/Place and collision semantics. Board dimensions397x295x3mm; use program-specified transforms. Integrate original school gripper geometry without replacing its calibration with invented real measurements.
- [ ] Implement required tool transforms, drawing surface contact and erasing; test lines remain on the board through pick/rotation/place.
- [ ] Implement program error/control handling, diagnostic output and remaining motion semantics used by main; no fake success or ignored safety checks.
- [ ] Verify unchanged isolated program compiles/loads, then execute main through RC+ on Android. Observe drawing, lifting/showing, return, erasure and final home; reject completion on timeout/collision/missing rendering.
- [ ] Update HANDOFF and GitHub after each verified increment. Report pending physical acceptance separately from unit tests.

## Equivalence boundary

Completing main is not parity with the entire RC+ simulator. General scene authoring/import, comprehensive SPEL/controller configuration, broader robot models and calibrated collision/tool behavior remain separate work. No credible total-percent claim before a bounded feature inventory and acceptance suite exist.

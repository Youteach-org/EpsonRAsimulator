# Named Scene Boxes Implementation Plan

> Proposed generic scene work, not implemented or hardware accepted as of
> 2026-12-30. General RC+ runtime reliability and varied tasks take priority.

> **For agentic workers:** Use superpowers:executing-plans task by task. Root coordinates the single build lane and owns commits/hardware.

**Goal:** Implement named rigid boxes and explicit Pick/Place on the canonical workcell.

**Architecture:** WorkcellEntity owns pose and box geometry. A separate explicit attachment record captures the selected tool transform and object-relative transform; existing automatic SchoolGripper attachments retain their behavior.

**Tech Stack:** Kotlin, immutable runtime state, existing Matrix4/SimulationPoseTransforms, JUnit, existing swept box collision guard.

**Spec:** docs/superpowers/reports/2026-12-24-scene-rigid-box-design.md

## Constraints and review focus

Original PruebaEmotions is read-only. No compiler, UI, ADB, or Git edits by this worker. No concurrent Gradle. Preserve shared pose authority, finite documented bounds, actual tool availability, no pose jump, no collision bypass. Scene persistence is explicitly pending.

- [ ] Observe staged SceneBoxRuntimeTest RED after root releases lane.
- [ ] Add runtime/scene model, property and transform helpers; extend WorkcellModels with named-box metadata and explicit attachments.
- [ ] Pass canonical geometry, bounds, transform and error-code tests.
- [ ] Extend WorkcellRuntime following and SharedRuntime commands; protect attached object edits and removals.
- [ ] Extend collision pair selection and held-object sampling; keep destination checks for explicit property edits and swept checks for motion.
- [ ] Add runtime tests for destination rejection and carried-object collision; run focused suite.
- [ ] Run full suite through root coordination and report source/persistence gaps separately.

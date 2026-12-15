# RC+ Live Connection Implementation Plan

> STOP: this plan was rejected by the user. Do not execute or treat its milestones as completion of the direct-controller requirement. See ../reports/2026-12-15-direct-controller.md.

> **For agentic workers:** Use superpowers:executing-plans task-by-task.

**Goal:** Display the running PruebaEmotions virtual robot and board in RA while preserving ESP32 control.
**Architecture:** Native read-only RCAPINet sampler, authenticated USB loopback transport, independent Android live scene.
**Tech Stack:** C#/.NET Framework 4.8, PowerShell, Kotlin/Compose/SceneView, ADB.
**Spec:** ../specs/2026-12-15-rcplus-live.md

## Global constraints
- Only explicitly named Virtual C4 Sample and C4-A601S; never implicit last target.
- No writes to original RC+ project, no COM-port ownership, no movement commands.
- No Epson DLL in repository/output distribution.
- Snapshots are observational; local manual runtime remains independent.

## Tasks
- [ ] Windows live host: compile against local API, verify native identity, sample joints/board, serve authenticated snapshots on loopback. Test malformed requests, authentication, target rejection and stale samples.
- [ ] Android protocol and view: validate bounded finite samples; show connection/error state; render joints and board in existing camera. Test malformed snapshots and disconnects.
- [ ] USB launcher: build host, reverse one port, launch live view with ephemeral token; document prerequisites and stop procedure.
- [ ] Device acceptance: native sample matches tablet, stop host displays disconnect; preserve existing manual controls tests; record remaining full-cycle/tool/calibration limits.
- [ ] Commit/push code and evidence to existing feature/local-training-cell branch.

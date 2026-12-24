# SPEL sensor-driven pick and place implementation plan

**Goal:** Compile and run a sensor-dependent pick/place program from the isolated
Windows RC+ laboratory on Android, using real simulator gripper/part/I-O state.

**Architecture:** Extend the existing bounded source compiler with runtime digital
input branches. Both branches and their continuation are validated/planned before
starting; only the chosen branch executes. Add presence sensors to the existing
training cell, bound to canonical inputs. Existing On/Off controls the gripper.
No program runs in Windows on Android's behalf.

**Scope:** If Sw(n)=On/Off Then / optional Else / EndIf, nested bounded branches,
existing For/Next and Call integration, output0 close/open, source/destination
presence inputs64/65. Numeric variables remain compile-time: conditional arms
must leave identical variable environments, otherwise the source rejects.
This is not a general SPEL virtual machine or .obj interpreter.

**Constraints:** Do not modify PruebaEmotions/Epson Emotion or physical robots.
Use only RAUsbLab for RC+ acceptance. USB default, Bluetooth manual, no failover.
Keep collision/limits, task ownership, pause/stop and no replay on disconnect.
Native I/O monitor opcodes must be observed/verified before implementing them.

## Work

- [x] Add forward-only bounded conditional/jump task actions with validation;
  prove input is read at execution time and skipped branch has no effects.
- [x] Extend structured SPEL parser/source controller; validate both branches,
  preserve arm-specific motion planning, reject malformed/unsupported code before
  task or I/O changes. Cover nested If, calls, loops, stop and disconnect.
- [x] Add source/destination presence sensors to training cell and preserve valid
  bindings through setup/restore/removal. Verify genuine grasp/move/release updates.
- [x] Investigate native digital I/O requests using isolated owned simulator
  probes. Implement only verified read/write semantics; otherwise document gap.
- [x] Add a reproducible sensor-driven SPEL sample and integration tests proving
  attachment, transported part and release at destination, not just joint motion.
- [x] Run relevant regressions, full JVM suite and APK build; independent review.
- [ ] Install Android APK, prepare cell without running local demo, compile/run
  sample from RC+ USB and observe part/sensor changes. Verify empty-source branch
  and pause/stop. Record actual physical results, not inferred passes.
- [ ] Update master/current plan and HANDOFF, commit and push verified milestones.

## Ownership

- wireless_android: runtime branches and SPEL compiler/controller plus tests.
- wireless_review: training sensors, lifecycle bindings, sample/integration tests.
- wireless_windows: independent native I/O characterization/verified handler.
- root: integration, Android/RC+ hardware acceptance, documentation and GitHub.

## Acceptance boundaries

Changing a sensor after program open/start must affect a later If. An empty source
must take the alternative without attempting pickup. A successful cycle must show
the actual workcell part attached during transport and released at destination.
An interrupted cycle must not continue on reconnection. Unsupported language or
unverified I/O operations must reject rather than acknowledge fabricated success.

## Validation in progress

First targeted JVM run passed, including actual part attachment/transport/release,
source/destination inputs and the missing-part alternative. Additional branch
context/control/bounds and native I/O wiring tests are still being integrated.
Native bit request and response semantics are recorded in
`../reports/2026-12-24-native-bit-io.md`; batch I/O Monitor operations remain outside
this increment. User accepted ADB permission and the device returned online at
11:55 local time. No Android execution of this new task has been claimed yet.

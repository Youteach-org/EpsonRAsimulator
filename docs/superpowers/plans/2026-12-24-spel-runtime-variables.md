# Runtime numeric SPEL variables implementation plan

**Goal:** Execute sensor-dependent counters and decisions from RC+ in Android,
and further isolate intermittent USB transport resets with checked evidence.

**Architecture:** Extend the bounded source lowering and canonical task runtime
with typed task-local numeric state and assignment/comparison actions. Retain
preplanned motion and finite action limits. Live-dependent motion, configuration,
addresses and loop bounds reject unless proven static; no general VM is claimed.
USB diagnosis is separate: preserve native ADB, verify payload integrity, and
distinguish absent services from actual device loss. USB remains default.

**Tech stack:** Existing Kotlin Android runtime, JVM tests, Python Windows tools,
isolated Epson RC+ RAUsbLab. No user program or physical controller access.

## Design constraints

- Integer/Real locals have defined initialization, assignment conversion and
  per-call lifetime; fresh runs cannot inherit prior task values.
- Sensor branches may leave different values; subsequent numeric decisions read
  the chosen runtime state. Pausing preserves it; stop prevents later effects.
- Arithmetic failure must stop the task cleanly and release ownership.
- Validate syntax, types, addresses, budgets and both movement arms before start.
- Keep current fixed motion/tool/local semantics and existing samples compatible.
- No speculative OS power, driver or backend changes to mask USB drops.

## Tasks and ownership

- [x] Android agent: failing tests and implementation in numeric/condition parser,
  structured source, source controller and runtime task model/evaluator.
- [x] Review agent: independent semantic review, fixed-pose sensor counter example,
  integration tests including divergent values, fresh-run reset and stop/pause.
- [x] Windows agent: bounded integrity-checked diagnostic for intermittent ADB
  bulk transfer; test tooling and measure hardware outcomes without claiming cure.
- [x] Root: full regression/build, signed APK install, RC+ GUI compile/execute on
  Android, inspect counter decision outputs and reconnection behavior.
- [x] Root: record exact supported subset, evidence and unresolved limits in
  HANDOFF/master plan; commit and push each significant milestone.

## Acceptance

Actual Android execution is required; JVM success is not hardware acceptance.
Use only C:/EpsonRC70/Projects/CodexRALab/RAUsbLab for GUI tests. Do not silently
fall back to wireless, replay motion after loss, or call truncated evidence valid.
If a hardware cause cannot be proved, retain that explicit unresolved status.

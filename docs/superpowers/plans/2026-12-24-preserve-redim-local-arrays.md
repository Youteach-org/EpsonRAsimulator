# Preserve, Redim and local arrays implementation plan

> Implement with subagent-driven-development; root owns integration, hardware and Git.

**Goal:** Execute numeric preserved globals, dynamically resized arrays and function-local arrays from RC+ on Android, with real USB acceptance.

**Architecture:** Extend the bounded immutable variable store. Keep ordinary globals, preserved globals and function-local storage distinct. Persist preserved state atomically in app-private storage, retaining values across Run and process restart while invalidating on project change. Source compilation keeps existing bounded call-site expansion and emits explicit local lifetime operations.

**Tech stack:** Kotlin runtime/compiler, Android app-private files, existing Windows USB bridge, RC+ RAUsbLab only.

## Contract and constraints

- User authorized implementation and autonomous decisions; never edit their program or control physical hardware.
- Numeric source subset remains Integer/Real; 1–3 dimensions, inclusive zero-based bounds.
- Redim keeps rank, evaluates runtime bounds once, checks aggregate allocation before mutation; without Preserve it clears values.
- Redim Preserve retains coordinate intersection. Verify multidimensional behavior against owned RC+ reference if documentation is insufficient; record any unverified compatibility detail.
- Global Preserve survives Run and process restart. Project changes invalidate retained data. Corrupt/incompatible persisted state must not silently be treated as validated old data.
- Local arrays reset per invocation, remain isolated across helper calls/tasks, and respect allocation limits. Abort releases ownership/storage.
- UBound supports one-based dimension argument, default 1, with validation.
- USB remains default; no automatic Bluetooth/Wi-Fi fallback. Fast ADB transfer with matching digest.

## Work

- [x] Store RED/GREEN tests: resize growth/shrink/clear, coordinate retention, rank and budgets, immutable snapshots.
- [x] Bounded durable codec/repository tests: round trip, resized shapes, corrupt/truncated/oversize data, atomic replacement and project invalidation.
- [x] Source/runtime tests: local scope/reentry/shadowing, Redim bounds expressions, UBound, preserved shared visibility and native Run reset distinction.
- [x] Wire Android app-private persistence and capability description; report persistence failures rather than fake success.
- [x] Review lifecycle, aliasing, allocation and failure paths; run full regression suite and assemble APK in one build lane.
- [x] Install fast with digest verification, execute distinct inventory-route fixture in owned RC+ lab on Android.
- [x] Verify repeated Run retained counter, local reset, resize values and visible movement. Restart Android app and reload identical project to verify durable retention.
- [ ] Verify negative allocation/index path leaves pose/data safe; restore useful fixture, update HANDOFF/plan/report and push GitHub.

## Evidence and progress

Baseline f5562ff: 1058 tests (1057 pass, 1 skipped), computed/global route and bounds fixtures accepted on actual RC+ USB Android.
Overall existing workstream: 4/10 top-level blocks fully closed (40% closure count, not effort or total app completeness); partial blocks are explicitly retained.

References: installed Epson RC+ help cmd_global.htm, cmd_redim.htm, cmd_ubound.htm; official RC+7 SPEL reference https://files.support.epson.com/far/docs/epson_spel_pl_70_language_reference-rc700_rc90%28r4%29.pdf .

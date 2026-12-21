# RC+ task controls and source programs implementation plan

> Execute inline using superpowers:executing-plans. Preserve the user's project; all acceptance programs belong to RAUsbLab.

**Goal:** Execute a multi-step Android program through the RC+ USB profile, with observable pause, continue, stop and motion speed.

**Design:** The existing Android SharedRuntime remains authoritative. Source validation happens before execution. Native control requests change the owned runtime task and state notifications describe actual transitions. Speed scales motion duration only. Unsupported SPEL remains an error, never a successful no-op.

**Tech stack:** Kotlin, existing SharedRuntime, Epson frame adapter, JVM and Android tests, isolated native virtual reference.

- [x] Capture native pause/continue/abort and speed requests, plus task notifications, against the isolated factory reference and our compiled RAUsbLab project.
- [x] Add failing tests for GUI controls, ownership, cancellation and speed without scaling waits; verify pose freeze/resume on Android. Implement protocol and runtime integration.
- [x] Extend validated source with Speed and Wait Sw(input) = On/Off and subroutine composition. Retain bounded call expansion before any execution.
- [x] Compile an owned multi-destination cycle in RC+. Install signed Android APK and verify execution, pause/continue and stop through USB. Pose verified on tablet; final I/O and blocking input behavior verified by runtime tests, not by the RC+ I/O monitor.
- [x] Run regression tests and review changes. Publish this increment on feature/epson-controller-emulation and verify the remote hash.

Acceptance must use different joint destinations and a multi-step program, not repeated single Go commands. No physical robot, user project, proprietary binary, private capture or decompiled vendor code is committed.

Ruling: For/Next remains unsupported in this increment. Implementing only static repetition while discarding the loop counter would be an incomplete basis for practical loops. The delivered source expansion is Speed plus input waits, including configuration-only helper functions; variables and loops remain explicit follow-up work.

Review found configuration-only Speed helpers were rejected by the old nonempty-action requirement. A failing regression reproduced it; helpers now compose correctly, while empty runnable entry points reject. GUI acceptance found AbortAll(1), whereas the initial native probe exercised AbortAll(0). Both now cancel the owned task; the actual GUI stop was repeated successfully on Android.

# Camera pan, joint stickers, and manual collision recovery

User report: two-finger pan fails from above, J stickers disappeared, and collisions or the XYZ downward-alignment requirement prevent manual recovery.

Captured displayed posture before inspection: J=(1.9,-74.4,63.9,0,-77.7,-88.7), gripper open 26 mm, no part attached, enclosure enabled. The status was ready to edit, not a latched collision.

## Changes

- Pan uses camera right/up vectors and distance-scaled displacement. It no longer depends on intersecting a fixed world plane, which becomes edge-on in an overhead view. A world translation is applied to the native camera transform; native orbit and zoom remain available.
- Reproduced the sticker failure: a fresh scene displayed J2, switching to XYZ hid it, returning to J did not restore it. Sticker model nodes now remain mounted; visibility selects normal/active/both-side variants. The original five photo references were recovered and saved under `docs/references/joint-labels`.
- The trainer acknowledges rejected manual collisions without moving geometry or changing tasks. It keeps a brief non-modal collision notice. A running or paused program that owns motion cannot be acknowledged by this command and still requires stopping/correcting the program.
- XYZ keeps the current tool-axis direction and J6 value instead of automatically rotating the gripper downward. Entering XYZ no longer moves the arm or disables translation simply because the gripper is tilted. Swept collision checks still reject unsafe moves.

## Verification

Validated on 2026-12-15 on Samsung SM-T970:

- Offline build succeeded; all tasks up to date. JVM reports contain 762 tests, zero failures/errors.
- `ManualControlRecoveryUiTest`: 4/4 passed in 8.825 seconds. Covers native overhead camera pan without accumulating translation across frames, rendered stickers after visibility/selection changes, tilted XYZ lift without automatic rotation, and manual controls after a rejected joint move.
- `ManualFuseJogUiTest`: 1/1 passed in 17.373 seconds. Closes on the fuse, confirms attachment, jogs +Z, obtains a certified guide above 500 mm and raises to 450 mm while keeping the fuse attached without collision.
- App and test APK installed successfully; app reopened after testing.
- Evidence: `evidence/2026-12-15/`. These targeted checks do not establish correctness of every posture or a completed PC integration.

## Remaining project work

The user wants to program from Windows and operate the simulated robot like the real one. Inspection confirms `windows-bridge` currently provides read-only installation inspection and target eligibility, not transport or executable PC-to-tablet control. `docs/BRIDGE.md` describes in-memory contracts only. RC+ is installed at `C:/EpsonRC70` on this machine. The choice between native RC+ programming and a custom Windows editor has been requested; implementation must follow that answer rather than presenting the bridge as complete.

Next acceptance milestone: edit a program on PC, transfer/build it, run it against the tablet scene, observe robot/tool/task state, stop/recover, and save/reopen the project. Then validate the requested warehouse arrangement task using all six joints. This milestone remains open.

# Master Creation Plan

Estado vigente: consultar [pendientes conocidos](KNOWN-REMAINING.md), que separa
implementación, trabajo en curso y aceptación pendiente. Los checkpoints de este
documento conservan el historial; sus listas de faltantes pueden estar superadas
por entregas posteriores y no sustituyen el inventario actual.

## Completed acceptance — numeric Sw/In values, 2026-12-24

Implemented numeric `Sw(bit)` and `In(byteport)` with static bit addresses0..4095
and byte ports0..511; `Out` and native batch I/O are outside this increment.
Full JVM result: 946 tests, 945 passed, 1 skipped, 0 failures. APK build took
1m31s. Fast push transferred 56,274,283 bytes in 1.359s overall (51.2 MB/s,
1.048s copying). APK SHA-256
`7b3e50f63106f05379e12025deb1adbd3a44fda2376c05f2f0834870f8ecd6a4`
is installed with `pm install` reporting `Success`. Code `e9e7624` is pushed.
RC+ GUI compiled at 18:42:02; `main` ran 18:42:40–18:43:29 and completed with
Android inputs64=1/65=0. Native probe C4-A601S / RA-SIM-0001 confirmed
outputs74=76=77=1 and outputs0=73=75=0.

After GUI reconnection and an explicit fresh USB/IP session without app restart,
RC+ rebuilt at 18:44:38. With Demo off and no part, `main` at 18:45:09 finished
in the same second without moving joints (20,-10,30,0,-110,0). Native inputs64/65
and outputs0/73/74/76/77 were zero, error75=1. Hardware acceptance is complete,
including fresh-run rejection without stale success. Demo is restored, source
input64=1, no attachment; RC+ USB has no running tasks and ADB is online. Native
watcher PID20668 is active, `transport-ready` at 18:45:56 in
`.work/input-values-watch.log`. Next increments: atomic byte `Out` and native
batch I/O; intermittent USB stability remains unresolved.

See [plan](superpowers/plans/2026-12-24-spel-input-values.md) and
[evidence](superpowers/reports/2026-12-24-spel-input-values.md).
ADB went offline at 18:36 and recovered after one native daemon restart by the
root session; the USB permission prompt appeared and was accepted. The owned
watcher PID16352 was paused then; the replacement native watcher is now active
as recorded above. Fast transfer is the default, ACK only a manually
selected diagnostic. Intermittent USB stability is not declared repaired.

## Historical completed increment — runtime numeric counters, 2026-12-24

Earlier checkpoint after hardware acceptance: APK SHA-256
`60C37AD001EC2BAC86C5B0A6B8C778B8F717E593757AC9F9F2D0D405B736D004`
is installed (`pm install -r`: `Success`). Normal fast `adb push` of its
56,080,602 bytes was verified in 1.25 seconds overall, 55.2 MB/s reported copying,
with an exact remote digest match. Fast transfer is the default by explicit user
preference; ACK is manual diagnostic only and must not be selected automatically
after future failures. Cable reconnection and a paused watcher remain confounding
conditions, so USB stability is not declared repaired.

Numeric-increment hardware acceptance is complete. RC+ rebuilt RAUsbLab over USB
without errors at 18:25:21 and `main` completed at 18:26:42. Android showed source
→ destination → carrying → source. Native probe `read_ok` identified C4-A601S /
RA-SIM-0001, inputs64=1,65=0 and outputs0=0,73=0,74=1,75=0,76=1,77=1.

GUI disconnection and an explicit fresh USB/IP session, without app restarts,
allowed another error-free rebuild at 18:27:40. With Demo off and no cell,
`main` completed quickly; joints stayed (20,-10,30,0,-110,0). Native inputs64/65
and outputs0/73/74/76/77 were all zero, with error75=1. This verifies that a new
run does not inherit previous counter success. Demo is restored with source
occupied; RC+ is connected over USB with no task running. User program unchanged;
intermittent USB stability remains unresolved independently of this acceptance.

### Earlier checkpoint, before installation succeeded

Implemented task-local Integer/Real assignments and numeric If comparisons,
preserving static motion prevalidation. Full JVM935 passed/1 skipped; Python70
passed. New two-transfer sensor counter example and error-abort protocol tests
are committed. Android acceptance is pending: APK transfer failed with native USB
EOF and device offline. Do not mark it installed or accepted yet.
Watcher now preserves an explicit ADB startup backend; this corrects recovery
policy drift but does not explain the observed same-daemon USB resets.
See [plan](superpowers/plans/2026-12-24-spel-runtime-variables.md) and
[evidence](superpowers/reports/2026-12-24-spel-runtime-variables.md).

## Latest increment — compound SPEL and USB recovery, 2026-12-24

Grouped live-input And/Or/Not and multiline ElseIf are implemented. The new
round-trip station program compiled and completed on actual Android from RC+
USB, including pause/continue. Native output flags verified both transfer stages
and return to source. Full JVM919 passed/1 skipped; Python60 passed.
Two demonstrated bridge recovery defects are fixed: overlapping imports during
backend retirement and Windows Proactor reset cleanup. This does not prove a
repair of physical USB reenumeration; hardware stability remains bounded evidence.
Occupied-destination ElseIf and stop/reconnect with attachment also passed.
Two native ADB resets during bulk screenshots remain open; exporter recovered
cleanly. Next: isolate transport reset, numeric runtime variables, batch I/O.
See [plan](superpowers/plans/2026-12-24-spel-conditions-usb.md) and
[acceptance report](superpowers/reports/2026-12-24-spel-conditions-usb.md).

## Current implementation increment — 2026-12-24

The completed current increment is sensor-driven picking from Windows RC+
using the Android runtime. See
[the bounded SPEL/I-O plan](superpowers/plans/2026-12-24-spel-sensor-pick-place.md).
It adds runtime input conditions and actual source/destination presence sensors
to the existing gripper cell, plus only verified native single-bit I/O operations.
Actual RC+ USB execution on Android verified attachment, transport, release,
the missing-part alternative, pause/resume and stop/reconnect without replay.
See [hardware evidence](superpowers/reports/2026-12-24-sensor-pick-place.md).
This increment is complete; full SPEL numeric runtime semantics and batch I/O
Monitor compatibility remain future work. A later post-test USB drop means
sustained connection stability remains unresolved; see the report.
USB remains default; wireless selection stays manual. Only the isolated RAUsbLab
project is used; the user's program and physical robots are outside this work.


## Product goal

Create an Android application that teaches the operation and programming concepts of Epson industrial robots through a visual, touch-first simulator.

The learner should be able to understand what the robot will do before dealing with a real machine.

## Non-negotiable product principles

1. Visual first: robot motion must be understandable from the 3D view.
2. Touch first: the TCP can be dragged directly.
3. Learn by doing: controls explain the robot while the learner manipulates it.
4. Safe by architecture: simulation is isolated from any future real-hardware connection.
5. Modular robot definitions: support additional Epson models without rewriting the app.
6. Modular tools: grippers, hands, welders and custom tools are pluggable modules.
7. Explain the math: joint values and Cartesian coordinates are visible during motion.
8. Preview before motion: target/ghost robot can be shown before applying a simulated move.
9. Programming is visual: code and robot motion remain synchronized.
10. Preserve project decisions in this repository.

## Product experiences

### RC+ Trainer
A dedicated learning experience modeled closely on verified EPSON RC+ concepts and workflows. It should teach the user how RC+ is organized while using the Android simulator as the visual execution environment.

Key characteristics:
- RC+-like terminology and conceptual organization;
- projects/programs/functions/points/I-O/robot-management concepts;
- real SPEL+ source as a first-class view;
- contextual ? help for unfamiliar RC+ screens and concepts;
- improved 3D robot/workcell visualization alongside the RC+-like workflow.

### Full-app localization
- RC+ Trainer and Visual Lab are fully available in English and Spanish.
- Navigation, controls, dialogs, simulator/workcell UI, programming UI, diagnostics, settings, lessons, and help are localized.
- Language switching preserves the current project, program, simulation, and screen context.
- Exact SPEL+/RC+ technical tokens and user-defined identifiers are never translated.
- Localization is a shared app service so every new feature is bilingual by default.

### Language and translation
- Tutorials, guided walkthroughs, contextual ? help, and educational explanations are available in English and Spanish.
- Language can be switched in place without resetting the current activity.
- RC+/SPEL+ technical tokens remain exact; English terms are preserved where needed, with Spanish explanation rather than unsafe translation.

### RC+ keyboard shortcuts
- Physical/Bluetooth keyboard support reproduces verified RC+ shortcuts for the corresponding tool/command.
- Touch remains first-class; shortcuts provide authentic RC+ practice rather than a separate control scheme.
- Shortcut mappings are centralized, version/profile aware, and avoid Android/system-reserved combinations.

### Authentic RC+ tool navigation
- The internal taskbar contains only minimized RC+ child windows.
- Permanent tool shortcuts are not added to the taskbar.
- Robot Manager, I/O Monitor, Command Window, Task Manager, and other tools open from their verified RC+ menu/toolbar entry points.
- Touch adaptations may enlarge invisible move/resize targets and support double-tap maximize/restore without changing the learned RC+ navigation model.

### RC+ Trainer window management
- Child windows support move, resize, maximize, restore, minimize, focus, and close.
- Minimized windows remain visible in an internal RC+ taskbar/window bar and can be restored with one tap.
- Cascade/Tile arrange active non-minimized windows.
- Window geometry/state should be preserved across layout changes where practical.
- Small-screen mode maps the same taskbar concept to a compact open-window switcher.

### RC+ Trainer form factors
- Landscape tablet is the primary RC+ Trainer target and should expose the fullest MDI-style workspace.
- Phone and portrait layouts preserve the same RC+ windows and workflow, adapting presentation rather than removing functionality.
- Small screens may maximize the active child window and provide an open-window switcher.
- Orientation and screen-size changes preserve the same project and working-window context.

### RC+ terminology and visual originality
- Keep verified RC+ functional names/menu/tool labels/shortcuts so learners recognize the real environment.
- Use original icons, artwork, window chrome, spacing, and visual styling; do not copy proprietary RC+ graphic assets or screenshots.
- Use Epson/RC+ brand names descriptively rather than as the product's own branding.

### Project Explorer selection/open gestures
- Single click/tap selects.
- Double-click/double-tap opens a file or jumps to a function.
- Right-click/long-press opens the context menu.
- Touch preserves the same distinction between selection, opening, and context actions as desktop RC+.

### RC+ context menu interaction
- Mouse/trackpad: right-click opens the verified RC+ contextual menu.
- Touch: long-press opens the same menu.
- Menu commands/semantics follow verified RC+ behavior; visuals remain independently designed.

### RC+ project round-trip
- Preserve imported RC+ project resources that are not understood rather than deleting or rewriting them.
- Keep app/Visual Lab metadata separate from native project files.
- Do not guess or regenerate opaque/proprietary project structures until independently verified.

### Default fidelity rule
- Verified RC+ behavior that improves transfer to the real software is preserved by default without requiring repeated per-detail approval.
- Preserve menus, workflows, file/project behavior, editors, tools, window semantics, shortcuts, status/error behavior, and other learning-relevant interaction patterns.
- Ask only for meaningful deviations, ambiguity, legal/safety issues, or materially different product choices.
- Visual assets and styling remain original even when functional behavior is preserved.

### RC+ Trainer fidelity baseline
- Baseline target: EPSON RC+ 7.0 v7.5.3 as used in the school environment.
- RC+ Trainer should reproduce the standard RC+ development-environment structure and workflows rather than collapse them into a simplified mobile dashboard.
- Preserve the verified top-level menus: File, Edit, View, Project, Run, Tools, Setup, Window, Help.
- Use an MDI-style workspace with multiple internal child windows for program editors and RC+ tools, plus Project Explorer, Status Pane, tool bar, and status bar.
- Major RC+ windows/subsystems should be represented individually as documented, including Robot Manager, Command Window, I/O Monitor, Task Manager, Macros, I/O Label Editor, User Error Editor, Controller, Run/Operator windows, source/program windows, point files, and other verified standard windows.
- Window-management behaviors should include RC+-style simultaneous windows and equivalents of cascade/tile where practical on Android.
- The visual language may be modernized for touch (rounded controls/windows, cleaner spacing and typography, responsive sizing) without changing RC+ concepts, names, navigation relationships, or workflow.
- Production simulation views use the actual articulated C4-A601S 3D model; emoji/mockup robot icons are temporary placeholders only.

### RC+ Trainer learning behavior
- All implemented RC+-like screens remain available from the start.
- Guided learning is optional and overlays the real interface rather than replacing it.
- Contextual ? help explains unfamiliar screens, controls, SPEL+ concepts, points, I/O, and robot-management concepts.
- Optional walkthroughs and practice tasks can recommend a learning path while preserving free exploration.

### Visual Lab
A separate enhanced interface designed around the app's own strengths.

Key characteristics:
- direct touch robot/TCP manipulation;
- richer 3D workcell view;
- simplified and visual controls;
- visual <-> SPEL+ synchronized programming;
- tool, actuator, sensor, part, and process simulation;
- guided learning overlays and contextual ? help.

Both experiences should share the same underlying simulation/project state wherever practical.

### Startup / resume
- First launch or no active work: show two large entries, **RC+ Trainer** and **Visual Lab**.
- With active work in progress: reopen directly to the last active view/mode.
- Always keep an obvious way to switch between RC+ Trainer and Visual Lab without leaving or duplicating the current project.

## User-facing modes

### Explore
Tap J1/J2/... or the tool to highlight it, show its axis, limits and explanation.

### Jog
- Joint mode
- Cartesian XYZ mode
- Tool-coordinate mode
- Local/base mode
- configurable speed
- Home/reset
- limit visualization

### Touch Move
Directly drag the TCP in 3D. IK calculates a valid joint solution while respecting joint limits.

### Touch Target
Tap/drag a desired target pose. Show a ghost solution first, then allow the simulated MOVE.

### Teach Points
- save current pose as P1/P2/...
- rename points;
- edit coordinates;
- visualize points in space;
- display path between points;
- import/export point data later.

### Program
Use the **native programming language of the selected simulator adapter**. For the initial EPSON RC+ 7.0 profile, this means real SPEL+ source, not a disconnected educational pseudo-language.

Visual Lab provides a synchronized visual representation of supported native program semantics. Unsupported/advanced native code is preserved as editable direct code rather than silently rewritten or discarded.

The programming architecture must preserve comments, formatting/trivia, unsupported regions, diagnostics, task/debug state, and native project round-trip behavior wherever technically possible.

### Learn
Guided challenges such as:
- move J2 to a specified angle;
- move TCP to an XYZ target;
- explain Joint vs Cartesian motion;
- save a teach point;
- choose the correct tool TCP;
- build a pick-and-place sequence.

## 3D simulation capabilities

- articulated robot model;
- camera orbit/pan/zoom;
- selected-axis visualization;
- world/base/tool coordinate frames;
- TCP marker;
- joint limits;
- reachable workspace;
- ghost pose;
- point markers;
- path visualization;
- collision representation;
- workcell objects;
- target objects that can be grasped.

## Kinematics

Phase order:
1. forward kinematics;
2. joint-limit enforcement;
3. IK for position;
4. IK for pose/orientation;
5. multiple-solution handling;
6. singularity warnings;
7. collision-aware validation;
8. trajectory interpolation.

Kinematics must be data-driven from each robot definition.

## End effectors and process tools

All tools use the same plugin-style contract:
- 3D asset;
- mount transform;
- TCP;
- collision shapes;
- tool state;
- simulation commands;
- optional interaction logic;
- optional process visualization.

First implementations:
1. two-finger gripper;
2. vacuum cup;
3. welding torch;
4. simple articulated hand.

## Workcell simulation

Later phases:
- tables;
- fixtures;
- boxes/parts;
- conveyors;
- pallets;
- welding workpieces;
- snap points;
- graspable rigid objects.

## Data model

The approved architecture uses a **neutral Shared Runtime** as the single source of truth for project, program, robot, task, I/O, tool and workcell state.

Core extensibility boundaries:
- RobotProvider / RobotDefinition
- SimulatorAdapter
- ProgrammingLanguageAdapter
- ProjectFormatAdapter
- BridgeAdapter

Representative domain concepts include:
- RobotDefinition
- ToolDefinition
- Pose
- TeachPoint
- ProgramDocument
- ProjectResource
- TaskState
- IoState
- WorkcellEntity / components
- Diagnostic
- Capability/Profile metadata

See the formal architecture design spec for authoritative boundaries and synchronization rules.

## Future Epson integration

A later phase can add a Windows-side bridge between the Android app and Epson software/simulator.

Proposed boundary:

Android App <-> authenticated local protocol <-> Windows Epson Bridge <-> Epson environment

This must be a separate module. Direct robot control is explicitly out of scope for the initial simulator.

## Definition of first useful release

The first milestone is complete when a user can:
1. open a 3D Epson robot;
2. rotate the camera;
3. move joints;
4. drag the TCP;
5. obtain valid IK;
6. see current joint and XYZ values;
7. preview a ghost target;
8. save P1/P2;
9. attach a functional gripper;
10. execute a simulated pick-and-place sequence.

## Remaining verified research / calibration

Confirmed baseline:
- robot: **EPSON C4-A601S**;
- software: **EPSON RC+ 7.0 v7.5.3**;
- primary RC+ Trainer form factor: **landscape tablet**, with phone/portrait adaptations.

Remaining work includes:
- validate positive J1-J6 directions against RC+;
- validate the CAD-to-RC+ Cartesian frame mapping against RC+;
- verify the exact school controller/options inventory;
- continue field-level verification of RC+ screens before marking them High Fidelity;
- research officially supported Windows integration interfaces for the future bridge;
- replace or commercially clear the current CAD-derived render asset before public paid release.

## Future robot and simulator catalog

The product is designed as a training **platform**, not a single C4-A601S application.

The initial validated package is:
- EPSON C4-A601S;
- EPSON RC+ 7.0 v7.5.3.

Future releases may add other robots and simulator environments when sufficient trustworthy technical information and lawful modeling resources are available.

Expansion principles:
- shared runtime stays manufacturer-neutral wherever possible;
- robot-specific kinematics/limits/assets/capabilities are delivered through robot definitions/providers;
- simulator-specific UI/workflows/project formats/languages are delivered through simulator adapters/profiles;
- fidelity level is explicitly documented per robot/simulator;
- unsupported or uncertain behavior is identified rather than guessed;
- proprietary 3D/CAD assets are not redistributed without rights; independent models may be authored from lawful reference information;
- adding a new catalog item must not break existing C4-A601S / RC+ projects.

Likely expansion order:
1. additional Epson robot models for which reliable documentation and geometry are available;
2. additional Epson RC+/controller configurations;
3. other industrial-robot simulator ecosystems where documentation, programming semantics, and legal asset paths make accurate training possible.

This expansion does not change the separation between simulated equipment and future real-hardware control.

## Formal architecture design

The approved architecture is specified in:

`docs/superpowers/specs/2026-09-16-rcplus-trainer-shared-runtime-design.md`

That design spec is the authoritative source for:
- Shared Runtime / single source of truth;
- source-preserving native programming;
- Workcell / I-O / Task Runtime;
- RC+ Trainer MDI workspace/command architecture;
- project round-trip/persistence;
- Windows bridge boundaries;
- multi-robot / multi-simulator extension architecture.

Implementation must not begin from older simplified assumptions when they conflict with the approved design spec.

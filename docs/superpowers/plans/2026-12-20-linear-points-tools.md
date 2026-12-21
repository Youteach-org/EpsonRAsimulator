# Linear Move, points and tool frames

Implement inline using executing-plans and test-driven-development.

Design: retain the bounded source compiler and shared task runtime. Add source
point definitions Pn = XY(...), references Go/Move Pn, TLSet n, XY(...) and Tool n.
Point/tool state follows expanded calls in execution order and resets per start;
Tool 0 is flange, explicit definitions are TCP frames, not replacement CAD tools.
Use current mounted TCP until an explicit Tool instruction for compatibility.
Reject undefined references before any task/I/O mutation. Add SpeedS in mm/s.

Linear planning uses Cartesian position interpolation and shortest-axis rotation,
adaptive joint-path subdivision, existing IK and existing collision enforcement.
Bound source, path length, orientation, IK calls and total emitted task actions.
Do not claim physical calibration or Epson servo/blend equivalence.

- [x] Add failing line/tool/point and atomic-rejection tests.
- [x] Implement bounded linear planner and source configuration instructions.
- [x] Validate line deviation throughout interpolation, tool endpoint and runtime.
- [x] Build/install; compile and execute distinct rectangle inspection in RC+ USB.
- [x] Review, full regression and document scope. Git history records the push checkpoint.

Point tables imported from RC+ .pts files need format inspection; do not guess
binary/attribute meanings or silently apply unsupported local/arm configurations.

# General SPEL indexed point definitions and moves

Implement P(expression)=XY(...)/local and Go/Move P(expression), including ROT
on Move. Evaluate the point index and coordinates once, left to right, on the
runtime owner thread. Reuse the existing point environment, TCP/Local transforms,
motion planner and collision guard. Keep indices integral in0..999. Invalid or
undefined indices abort before the associated movement or following I/O.

The native installed SPEL help cmd_go.htm demonstrates Go P(i) in a For loop.
Existing fixed Pn, named labels, tool definitions and imported points must retain
their behavior. This increment does not add IK branch flags, extra axes, point
arithmetic, or native circular interpolation. Those remain separate work.

- Reproduce parser rejection with source-level integration tests.
- Add indexed source syntax and typed runtime point-definition operands.
- Verify bounds, undefined targets, operand order, Tool and Local transforms.
- Run the full regression and build/install via normal fast ADB.
- Compile and execute UsbIndexedPoints through native RC+ USB on Android.
- Record actual evidence, update HANDOFF and push to the authorized branch.

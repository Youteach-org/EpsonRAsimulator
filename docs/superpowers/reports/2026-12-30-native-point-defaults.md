# Native XY point defaults — 2026-12-30

The previous implementation treated unspecified XY posture flags as unconstrained,
which selected the nearest IK branch. Native Epson reference measurements showed
that XY defaults are /R/A/NF/J4F0/J6F0/0 instead. This could make the same source
choose different wrist posture on Android and Epson.

The correction applies native flags to static source point definitions, static
literal Cartesian moves, runtime coordinate definitions/moves and point-expression
coordinate operands. Explicit flags override their corresponding default attribute;
imported point-table attributes remain preserved. Tool and Local definitions are
coordinate transforms, not motion points, and do not acquire posture constraints.

Tests first reproduced three failures: static Go kept the prior Flip branch,
runtime redefinition did not reset flags, and a default linear target silently
retained an opposite wrist. The three tests passed in the subsequent focused run.
Full regression and Android acceptance are recorded by the integration report.

Published computed-motion, indexed-point, linear-inspection, parametric-sweep and
profiled-motion examples were taught in /R/A/F. Their point definitions now state
those attributes explicitly so their established trajectories remain intentional.
The original user's programs are not modified.

Compatibility consequence: source that relied on unspecified flags to keep a
Flip posture must specify /F. Linear motion rejects a branch change rather than
silently moving with a different configuration; select the intended branch with
Go before the linear path. This follows the simulator's conservative branch
handling; it is not a claim of complete Epson CP or singularity semantics.

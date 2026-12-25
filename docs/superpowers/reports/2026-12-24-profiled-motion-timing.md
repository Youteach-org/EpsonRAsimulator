# Profiled motion timing: model and limits

The source implementation supports positive finite `AccelS a[,d]`, `SpeedR` and `AccelR` with `Move ... ROT`. It evaluates an analytic triangular/trapezoidal scalar profile over the existing bounded Cartesian IK chords. `ROT` selects angular settings and requires an explicit `SpeedR`; existing unprofiled Move behavior remains unchanged. This is a simulator timing approximation, not a calibrated Epson servo model.

Each chord takes a slice of the same analytic profile. Its continuous duration is rounded upward to a whole millisecond, and its local clock is stretched to that rounded duration. Acceleration does not restart from rest at every chord. Joint peak-speed floors account for the profile shape, and the collision guard samples the same timed joint trajectory used by the runtime, including synchronization with moving fixtures and grippers.

## Quantization limitation

If a chord's continuous duration is `d` milliseconds, its executed duration is `ceil(d)` and its local time scale is `r = d / ceil(d)`. The added time is at least zero and less than one millisecond per chord; a command with N chords adds less than N milliseconds relative to its shared rounded profile. This bound describes clock quantization only, excluding deliberate native speed-factor scaling or additional joint-speed-limit slowing. Speeds within each chord remain conservative.

Adjacent chords generally have different values of `r`. At a shared knot with analytic scalar speed v, their scalar velocities can differ by `v * abs(r_left - r_right)`. Therefore the implementation **does not guarantee a continuous velocity or a finite AccelS acceleration bound at chord boundaries**. This is separate from the pre-existing geometric approximation of interpolating finite IK chords. There is no universal small percentage bound: sub-millisecond chords can have a substantial relative clock adjustment.

Concrete fixture: 30 mm, SpeedS 100 mm/s, AccelS 100 mm/s², symmetric deceleration, six equal path-fraction chords. The shared profile lasts 1096 ms; chord rounding gives 1100 ms, an added 4 ms (<6 ms). At the first knot, the left and right scalar speeds are approximately 31.54574 and 31.37982 mm/s, a 0.16592 mm/s difference. The focused test bounds this jump below 0.17 mm/s for this fixture and checks that sampled speeds remain below the analytic profile's conservatively rounded peak.

A future single global trajectory clock, with matching collision sampling across every enclosed chord, can remove the independent clock-rescaling discontinuities. This checkpoint does not implement CP blending or percentage Accel. AccelS has no invented robot-specific upper limit: positive finite values are accepted only when numerical phases and clock durations are representable. C4/weight-specific calibrated acceleration limits remain unknown. Nonfinite values, clock overflow, and native speed-factor overflow are rejected before a task starts.

## Regression evidence

- `ProfiledJointMotionTest`: acceleration phases across chords, continuous sampling, partitioned-time equivalence, peak joint-speed floors, live runtime integration, and clock-overflow rejection.
- `ProfiledCollisionTimingTest`: a moving fixture meets a profiled wrist at 500 ms while the same endpoints with constant-speed interpolation stay clear; the profiled collision is a resolved contact, not an uncertain budget stop.
- `EpsonProfiledMotionTest`: actual TCP position over time, orientation-only ROT motion, invalid limits, and native speed-factor overflow with no task/I/O mutation.
- `UsbProfiledMotionExampleTest`: zero initial joints, mounted SchoolGripper, collision guard enabled, empty workcell/no enclosure; the source moves to the seed, performs linear and angular excursions, returns to the seed pose, and sets output byte 9 to 52 without collision.
- `MotionTimingQuantizationTest`: the explicit timing and speed-approximation bounds above.

`tools/protocol/examples/UsbProfiledMotion.prg` uses coordinates captured by the production C4PointCapture fixture and is stored with CRLF line endings. Its guarded host context excludes workcell/enclosure fixtures; an Android run with an enclosure enabled is a different collision context.


# Simulated motor and power state: model boundary and migration

2026-12-24. This increment defines state transitions only. It does not enable
Motor/Power commands, report native motor-status fields, or claim that motion
limits have been integrated. No hardware, UI, project, or transport was changed.

## Installed documentation reviewed

From the existing `erc70e.chm` extraction at
`.work/spel-help/Content/html/`:

- `motor_stmt.htm`: Motor On enables all current-robot axes, releases brakes,
  and sets speed/acceleration-related settings to their defaults, CP/SoftCP Off,
  and Power Low. Motor Off disables motors and sets brakes; movement requires On.
- `motor_func.htm`: Motor returns 0/1 for Off/On.
- `power_stmt.htm`: Low is the startup/default mode, limits speed/acceleration,
  and operates below 250 mm/s with reduced servo stiffness. High permits the
  configured higher speed. Forced and changes during movement have additional
  behavior; these are not modeled by this increment.
- `power_func.htm`: Power returns 0/1 for Low/High.
- `vbg_MotorsOn.htm` and `vbg_PowerHigh.htm` document the public .NET properties,
  but do not establish wire encodings for native motor/power status.

The model does not invent default acceleration numbers, brake dynamics, torque
limits, stiffness simulation, or a native response schema.

## Explicit integration requirements

Current training/manual movements and existing source examples execute without
Motor On. Initializing a newly modeled controller to On would hide that mismatch;
applying an Off gate to every existing teaching action would change a different
workflow without an explicit policy. The proposed migration is:

1. Add canonical controller drive state to SharedRuntime, initially Off/Low.
2. Give tasks an explicit controller-drive policy. Native/source controller
   execution requires this state; teaching/training retains its documented
   simulation policy. Ownership remains canonical and no parallel motor map is
   maintained by the protocol adapter.
3. Before recognizing Motor On, consume its reset effect in runtime-scoped
   speed/acceleration/CP settings, rather than merely reporting a Boolean.
4. Gate every controlled motion, including direct native moves; Motor Off stops
   and cancels the affected owned tasks without replay or implicit resume.
5. Before recognizing Power Low/High, apply actual path timing/acceleration
   constraints for every new controlled move. Joint-speed floors alone do not
   establish a TCP speed cap. Mid-move/Forced behavior remains rejected until
   implemented and verified.
6. Opt owned isolated acceptance samples into Motor On and verify transitions,
   gate failures, cancellation, limits and truthful native status. Do not rewrite
   user projects or advertise unsupported command success.

Root/source, runtime-task and motion-planner owners must coordinate these steps;
the model is intentionally not wired into native execution before those effects
exist. Controller collision/ownership checks and error reset remain separate:
turning motors on must never silently clear a collision stop.

## Pure API

`runtime/controller/ControllerDriveState.kt` provides immutable
`ControllerDriveState(motorsOn=false, powerMode=LOW)` and
`ControllerDriveTransitions.apply(state, change)`. Changes are MotorOn,
MotorOff and SetPower. The returned transition contains the resulting state
and explicit `resetMotionSettings`, `enforceLowPowerLimits`, `stopMotion` effects.
These flags request owner work; they do not pretend to perform it. Power changes
never enable motors. MotorOff preserves the selected power mode because the
reviewed documentation only assigns its Low reset to the subsequent MotorOn.

No SharedRuntime, source recognition, task policy or native status code was
modified for this model. The initial test compilation failed on the missing
model types before implementation. After implementation,
`ControllerDriveStateTest` passed all 4 tests (zero failures/errors), verifying
startup gating, MotorOn reset/Low effects, MotorOff cancellation request, and
power-mode changes that do not enable motors. This verifies the pure model only.

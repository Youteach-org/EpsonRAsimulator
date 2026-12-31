# Point expressions and robot configurations

User requests continued implementation and physical RC+ / Android acceptance,
without modifying original projects. Use existing bounded runtime and owned
RAUsbLab. No physical robot connection and no automatic transport changes.

Implement typed point expressions with numeric operands captured in source order:
point references, XY literals, one point addition/subtraction, XYZUVW relative
and absolute adjustments, local override, explicit arm/elbow/wrist flags.
Preserve source points and the base point metadata. Reject missing points,
invalid indices and unsupported modifiers before movement. Keep existing plain
commands unchanged where possible. Do not guess configuration semantics: verify
against local Epson documentation/reference before allowing branch selection.

Validation: source integration tests first, full regression/APK build, install
via fast ADB, native RC+ compilation and execution of a distinct test with
observed Android movement and a completion output. Report precisely which
configuration combinations and expression syntax are tested.

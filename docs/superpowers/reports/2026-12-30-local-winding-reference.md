# Local conversion and winding — native virtual reference, 2026-12-30

The probes used only the owned `.work/reference-controller`, verified controller
type `Virtual`, and sent point definitions/queries through fixed loopback11002.
RC+ was disconnected from Android, its exporter stopped and ADB forward removed
before the reference was started. No physical robot or original user program
was opened. Both runners stop their exact owned processes in `finally` and have
a bounded probe deadline. Raw logs and vendor files remain in ignored `.work`.

## Local conversion and evaluation order

Reference definitions, all coordinates in Epson X,Y,Z,U,V,W order:

- Local1 = `(100,200,30,90,0,0)`.
- Local2 = `(-20,50,15,-30,20,10)`.
- P1 = `(110,220,50,40,50,60)/R/A/F/0`.
- P2 = `(1,2,3,4,5,6)/R/A/F/0`.
- P3 = `P1 @1`.

| Expression | X,Y,Z | U,V,W | Local |
| --- | --- | --- | --- |
| P1 @1 | 20,-10,20 | -50,50,60 | 1 |
| P3 @0 | 110,220,50 | 40,50,60 | 0 |
| P3 @2 | 13.949,216.350,4.828 | 45.862,47.710,26.038 | 2 |
| P1 @1 +X(10) | 30,-10,20 | -50,50,60 | 1 |
| P1 +X(10) @1 | 20,-20,20 | -50,50,60 | 1 |
| P1 + P2 @1 | -88,319,23 | -46,55,66 | 0 |
| P1 @1 + P2 | 21,-8,23 | -46,55,66 | 1 |
| P1 /1 @0 | -120,310,80 | 130,50,60 | 0 |
| P1 @1 /0 | 20,-10,20 | -50,50,60 | 0 |
| P1 /1 @2 | -225.771,170.248,-43.222 | 169.682,71.904,68.885 | 2 |
| P1 @1 @2 | 13.949,216.350,4.828 | 45.862,47.710,26.038 | 2 |

All valid cases retain /R/A/F/J4F0/J6F0. `@16` returned native error2223.
Although the installed point-expression help describes local numbers1..15,
the native reference accepts `@0` to convert to the base frame.

These observations establish sequential modifiers within each point term.
`/n` relabels without changing coordinates; `@n` converts from the term's current
frame into n while preserving physical pose. Trailing modifiers after point
addition apply to the right-hand term; addition retains left-hand metadata.
Do not implement `@` as a final relabel or as conversion of the completed sum.

## Winding boundaries and metadata

Both J4Flag and J6Flag were queried on `JA(20,-20,35,q4,-25,q6)`, changing only
the queried joint. The native values were identical for the shared samples:

| Joint angle | J4Flag | J6Flag |
| --- | --- | --- |
| -360 | 2 | 2 |
| -180.001 | 1 | 1 |
| -180 | 1 | 1 |
| -179.999 | 0 | 0 |
| 179.999 | 0 | 0 |
| 180 | 0 | 0 |
| 180.001 | 1 | 1 |
| 360 | 1 | 1 |

Additional J6 samples: -360.001=>2, 360.001=>2, -540=>3, 540=>2. These match
half-open 180-degree magnitude bands: zero is0; for positive q use
ceil(q/180)-1; for negative q use floor(-q/180). The asymmetric exact boundary
is observable and must not be rounded to a nearest-turn convention.

`P1/J4F1/J6F2`, `P1/J4F2` and `P1/J4F127` were accepted and printed their flags.
`J4Flag P1,127` also set and retained127. `/J4F128` and `/J6F128` returned3187;
`/J4F-1` returned3202. Thus stored native metadata is bounded0..127 for both
attributes, even though the installed J4Flag help describes only0/1. This does
not expand the simulator's C4 joint limits: an out-of-range physical posture
must remain unreachable. JA conversion/point metadata acceptance is not evidence
that the native robot could move to those sampled angles.

Installed references read: `cmd_pntexpr.htm`, `local_stmt.htm`,
`J4Flag_Statement.htm` and `J6Flag_Statement.htm`. No vendor source or binaries
are included. These are numerical interoperability observations; Android motion
acceptance is recorded separately by the integrating agent.

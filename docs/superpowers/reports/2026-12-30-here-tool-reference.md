# Here and tool-relative offsets — native virtual reference, 2026-12-30

Only the owned `.work/reference-controller` was launched. The probe required
controller type Virtual, issued point definitions/queries on loopback, and stopped
the exact processes it started. No physical robot or original user project was
used. The Windows USB exporter was temporarily stopped by the root agent because
its reconnect loop competed for the same reference endpoint. The first two
connection attempts returned1806 and issued no statements. The isolated third
attempt succeeded. Raw evidence stays ignored in `.work/tool-offset-reference.txt`.

With P1=XY(10,20,30,40,50,60)/R/A/F, native results were:

| Expression | X,Y,Z | U,V,W |
|---|---|---|
|P1+TLX(10)|14.924,24.132,22.340|40,50,60|
|P1+TLY(10)|11.868,28.095,35.567|40,50,60|
|P1+TLZ(10)|18.501,15.828,33.214|40,50,60|
|P1+TLU(10)|10,20,30|46.619,41.128,64.743|
|P1+TLV(20)|10,20,30|72.054,56.075,85.889|
|P1+TLW(30)|10,20,30|40,50,90|
|P1+TLU(10)+TLV(20)|10,20,30|73.439,46.719,83.547|
|P1+TLV(20)+TLU(10)|10,20,30|73.083,46.096,86.692|

These observations agree with Rz(U)*Ry(V)*Rx(W), followed by sequential
postmultiplication for each tool-relative offset. TLU rotates about local Z,
TLV about local Y, TLW about local X. Reversed rotation order produces a different
result. A separate numeric matrix calculation matched the printed precision.

After Tool1 was defined as XY(10,20,30,40,50,60), P1+TLX(10) returned the same
coordinates as Tool0. Applying TLX to the same pose stored in Local1 also returned
the same coordinates and retained Local1. Thus stored-point TL adjustments use
that point's orientation; active tool selection is not applied a second time.

At the reference robot's zero posture, Here with Tool0 returned
(0,415,570,0,-90,-90). With the Tool1 above it returned
(20,445,580,-61.659,-29.499,12.394). Both printed /R/A/NF/J4F0/J6F0/0.
Here therefore includes the active tool transform. The native zero posture prints
NF even at wrist singularity; singular execution behavior was not tested here.

Installed documentation used: here_func.htm, cmd_pntexpr.htm and tlset_stmt.htm.
No vendor files or binaries are included. These are measured interoperability
outputs, not a claim of Android hardware acceptance or full SPEL parity.

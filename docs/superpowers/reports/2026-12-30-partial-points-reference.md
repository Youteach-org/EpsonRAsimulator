# Partial point definition — native Virtual reference, 2026-12-30

These observations use only the owned `.work/reference-controller` and isolated
RAUsbLab context. The successful probe reported `TYPE 0 Virtual` before issuing
commands. No physical controller or original user program was used. This report
contains selected observed field values, not native point files, machine-specific
headers, identifiers, vendor binaries or raw protocol captures.

Two initial connection attempts returned 1806 and issued no statements. They
occurred while the owned Android exporter was competing to reconnect. The parent
stopped that exporter (owned PID 39096), then the guarded Virtual probe succeeded
and its owned reference processes were cleaned up. Those connection failures are
setup history, not failed point-semantics measurements. Hardware/transport
restoration remains with the parent; this documentation task operated neither.

Two subsequent bounded supplement runs also reported `Virtual`, exited 0 and
were cleaned up with no remaining owned reference processes/listener. They
resolve the axis-bit, absolute-adjustment, arithmetic and Local/LJM questions
left open by the initial run. Neither this reference evidence nor the code under
review marks the current Android/editor increment accepted.

The [official SPEL+ language reference, Rev.9](https://download.epson-europe.com/robotics/Manuals/Software/EPSON%20RC%2B%207.0_SPEL%2B_r9.pdf)
provides general command context. The concrete masks, error results and stored
values below come from the installed native Virtual reference. Earlier allocation
and accessor measurements are in [point labels/SavePoints](2026-12-30-point-label-save-reference.md)
and [point access](2026-12-30-point-access-reference.md).

## Allocation, coordinate reads and undefined masks

`PLabel 1,"Partial"` allocates a point record without defining a pose. The earlier
label-only measurement saved `nUndefined=262143` (`0x3ffff`). Undefined coordinates
have zero backing values; a zero value alone cannot distinguish undefined from
explicitly taught zero.

The new probe assigned coordinates sequentially, saving after each group:

| Saved fixture | Point 1 defined coordinates | `nUndefined` | Observed values |
| --- | --- | ---: | --- |
| `RefPartialX` | X | 262142 | X=11; other coordinate backing values zero |
| `RefPartialXYZ` | X,Y,Z | 262136 | X=11,Y=22,Z=33; U,V,W backing values zero |
| `RefPartialSix` | X,Y,Z,U,V,W | 262080 | 11,22,33,44,55,66 |

After teaching X, `CX(P1)` returned 11 and `CY(P1)` completed with error 2532.
Thus a getter requires its own component, not necessarily the whole pose.
Coordinate writes retain the label and other defined components. The snapshots
retained `nLocal=0` and omitted undefined configuration fields; defining six
coordinates did not silently define hand, elbow, wrist or winding flags.

A separate fresh record `PLabel 30,"OnlyLabel"` followed by `CX(P30)=0` saved
`nUndefined=262142` with all coordinate backing values zero. This proves that
teaching a numeric zero must clear the corresponding undefined bit.

The first supplement isolated every coordinate in a separately allocated record:

| Sole defined coordinate | Point | `nUndefined` | Bit cleared from 262143 |
| --- | ---: | ---: | ---: |
| X=11 | 1 | 262142 | 1 |
| Y=22 | 2 | 262141 | 2 |
| Z=33 | 3 | 262139 | 4 |
| U=44 | 4 | 262135 | 8 |
| V=55 | 5 | 262127 | 16 |
| W=66 | 6 | 262111 | 32 |

Thus XYZ uses bits 7 and the six pose coordinates use bits 63. Do not assign
unrelated upper-mask bits a meaning from these samples alone.

Coordinate setters require an allocated point. In the separate editor-reference
first run, `PDel 904` followed directly by each CX/CY/CZ/CU/CV/CW setter completed
with error 7007 and left point 904 absent. Adding `PLabel 904,...` before those
setters in the corrected run allocated the record and allowed all six writes.

## Copying and component adjustments

`P2=P1`, when P1 had six defined coordinates but no configuration flags, saved
the same six values and mask 262080. P2 had an empty label; copying the point value
did not copy the source label `Partial`.

For a fresh X-only point P10 with label `Expr` and X=5:

| Expression | Result | Saved state |
| --- | --- | --- |
| `P11=P10:X(12)` | Success | X=12, mask 262142, empty destination label |
| `P12=P10+X(2)` | Success | X=7, mask 262142, empty destination label |
| `P13=P10+Y(2)` | Completion error 2532 | No P13 record in the subsequent save |

The absolute X replacement and relative X adjustment preserve undefined unrelated
components. A relative adjustment cannot read an undefined Y as zero. The failed
expression did not create its destination in this sample. This run did not test
all adjustment operators on partial data.

The supplement resolves absolute assignment to an undefined coordinate:
`P20=P1:Y(12)` with X-only P1 succeeds and defines Y. The saved P20 has
X=11,Y=12 and mask 262140; other coordinates remain undefined. A `:` assignment
therefore does not require the old selected coordinate, whereas a relative
adjustment needs the selected existing value.

## Partial point arithmetic

The first supplement used X-only P1=11, Y-only P2=22, and fully defined
P30=`XY(1,2,3,0)`:

| Expression | Result | Saved destination |
| --- | --- | --- |
| `P24=P1+P2` | Error 2532 | No P24 record |
| `P25=P1+P1` | Success | X=22, mask 262142 |
| `P31=P1+P30` | Error 2532 | No P31 record |
| `P32=P30+P1` | Success | X=12,Y=2,Z=3,U=V=W=0, mask 448 and original P30 flags |

These cases establish directional component requirements for addition: only
defined RHS components participate, and the LHS must define each participating
component. Undefined RHS components leave the corresponding LHS components
unchanged. Results retain the LHS definition state and metadata in these samples.
They do not justify requiring six complete coordinates for every point sum, nor
treating an undefined LHS component as zero. This supplement did not independently
measure subtraction or every mixed-frame arithmetic combination.

## Partial Local metadata and conversion

For X-only P1=11 in base Local0, `P21=P1@0` retains X=11 and mask 262142.
`P22=P1/3` changes the local metadata to 3 without changing X or the mask.
After `Local 3,XY(10,20,30,0)`, `P23=P1@3` succeeds with X=1, Local3 and
the same mask. Undefined Y/Z/U/V/W remain undefined with zero stored backing.

The second supplement reloads `RefPartialLJM`, whose P1 is still in Local0,
and defines `Local 2,XY(10,20,30,90,0,0)`. It then measures:

| Source/expression | Defined destination values | Mask | Local |
| --- | --- | ---: | ---: |
| X-only P1=11; `P43=P1@2` | X=-20 | 262142 | 2 |
| U-only P4=44; `P44=P4@2` | U=-46 | 262135 | 2 |
| Y-only P2=22; `P45=P2@2` | Y=10 | 262141 | 2 |
| P20 with X=11,Y=12; `P46=P20@2` | X=-8,Y=-1 | 262140 | 2 |

All undefined destination coordinate fields remained zero in the saved records.
These results agree with transforming a pose whose missing components have zero
backing, retaining only output components defined by the original mask, and
keeping that mask unchanged. This is an inference from the sampled translations
and 90-degree rotation, not proof of all partial Euler-angle conversion cases.
The native operations themselves succeeded; partial conversion cannot be rejected
universally merely because some coordinates are absent.

## Distance requires XYZ, not orientation

With P1 at the XYZ-only stage (11,22,33), the native expression
`Dist(P1,XY(1,2,3,0,0,0))` returned `37.416573867739`, the Euclidean distance
`sqrt(10²+20²+30²)`. U/V/W and configuration flags were still undefined.

The implementation must therefore distinguish the components required by a
specific operation. The earlier reference established base-frame conversion for
Dist and rejection of undefined locals; this sample does not remove those rules.

## Configuration flags can be defined separately

Starting with P1 at mask 262080:

| Change | Resulting mask | Newly stored field |
| --- | ---: | --- |
| `J4Flag P1,1` | 253888 | `nJ4Flag=1` |
| `J6Flag P1,-1` after the preceding change | 249792 | `nJ6Flag=0` |
| `P3=P1 /L` | 249280 | `nHand=2` |
| `P4=P1 /B` | 248768 | `nElbow=2` |
| `P5=P1 /F` | 247744 | `nWrist=2` |

The differences establish undefined bits J4=8192, J6=4096, hand=512,
elbow=1024 and wrist=2048. Each modifier preserved the other measured coordinate
and configuration fields. The J6 command succeeded, but its saved value was zero
rather than the requested -1. The supplement independently repeats this on a
flag-only point and reads J6Flag back as zero, as detailed below. These samples
do not establish every winding normalization case.

`P20=P10 /R /A /NF /J4F0 /J6F0` succeeded while P10 had only X defined.
The saved result retained X=5 and mask 246270, with hand/elbow/wrist=1 and
J4/J6=0. Teaching configuration flags therefore does not define missing pose
coordinates, and configuration need not wait until all coordinates are present.

The supplement allocates label-only P10, then executes `J4Flag P10,1`.
`J4Flag(P10)` returns 1, while `J6Flag(P10)` fails with 2532. After
`J6Flag P10,-1`, its getter returns 0. The saved point contains no defined pose
coordinates, mask 249855, J4=1 and J6=0. Thus flag getters require their own
defined attribute, and flag setters work even before any pose component exists.

`PLocal P1,3` returned parse error 3202. The following `RefPartialLocal` snapshot
matched the preceding point values/mask/local. The supplement establishes the
successful assignment form `PLocal(P1)=3`: the saved X-only P1 retains X=11 and
mask 262142 and now has Local3. The initial error belongs to the attempted syntax,
not to all native Local metadata updates. Standalone PLocal source support remains
a separately scoped implementation question.

## LJM and Local values complete configuration metadata

The supplement allocates P40 and teaches its six coordinates individually from
Here. P40 saves as `(0,415,570,0,-90,-90)`, mask 262080, with no configuration
fields. `P41=LJM(P40,Here)` succeeds, preserves the six coordinates, and saves
mask **0**, hand/elbow/wrist=1 and J4/J6=0. Its ordinary point display also shows
those flags. Returning the selected configuration without updating the definition
mask would disagree with this measured result.

In the next run, `LoadPoints "RefPartialLJM"`, `Local 1,P40`, then
`P42=Local(1)` all succeed. The saved P42 has the same six coordinates, Local0,
mask **0** and hand/elbow/wrist=1,J4/J6=0. This differs from retaining P40's
undefined configuration bits or from defaulting to an ordinary XY mask of 448.
The unused R/S/T fields remain zero; mask 0 here does not establish additional-axis
motion support in the Android simulator.

## Six coordinates with undefined configuration: bounded motion evidence

The editor-reference corrected run allocated P904 with a label and then assigned
CX/CY/CZ/CU/CV/CW from the corresponding components of Here. The native point-data
query returned `(0,415,570,0,-90,-90)` for the six pose components. Every coordinate
write completed successfully. After `Motor On` and `Power Low`, `Go P904` completed
with error 0.

The saved P904 record had mask 262080, `nLocal=0`, and no hand/elbow/wrist/J4/J6
fields. Thus explicit configuration flags are not universally required for a Go
target whose six pose coordinates are defined. This successful command targets
the exact current pose; it does not establish branch choice for arbitrary targets,
continuous motion behavior or safety at every singular configuration. It is a
Virtual reference result, not Android acceptance of the new implementation.

## Reproduction and integration boundaries

Ignored local evidence:

- `.work/partial-point-reference.txt` and owned `RefPartial*.pts` under
  `.work/reference-controller/Mounted Volume/Project`;
- `.work/partial-point-supplement-1.txt` and `.work/partial-point-supplement.txt`,
  plus the owned `RefPartialAxisBits`, `RefPartialFlagOnly`, `RefPartialAbsolute`,
  `RefPartialArithmetic`, `RefPartialLJM`, `RefPartialPLocal`,
  `RefPartialLocalValue` and `RefPartialRotated` point snapshots;
- `.work/editor-sync-run.txt`, `.work/editor-sync2-export.pts` and the first-run
  `.work/editor-sync-native-private-1.json` for the allocation/motion comparison.

Keep those original files private. Only sanitized scalar results are recorded
here. Editor wire schemas and native file-transfer operations are a separate
protocol report.

Required regressions include explicitly taught zero versus undefined backing zero,
getter-specific component requirements, six-coordinate movement with absent flags,
XYZ-only Dist, partial-copy/mask retention, absolute versus relative adjustments,
directional partial arithmetic, partial Local conversion, configuration-only
changes, LJM/Local definition-mask completion, native-table round-trip and
failed-write nonmutation.
Android installation, actual Windows RC+ editor synchronization, and a distinct
partial-point task remain acceptance work under the [active plan](../plans/2026-12-30-partial-points-editor.md).

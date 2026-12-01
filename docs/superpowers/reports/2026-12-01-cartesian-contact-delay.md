# Cartesian contact delay

The user reported that closing around a fuse disables movement for a long time, sometimes apparently permanently. Live inspection showed no collision stop: +Z could move from 60.0 to 60.1 mm while the range calculation was still running. The delay is distinct from an actual latched collision.

An offline reproduction uses the displayed pickup TCP (-424.5, 111.3, 48.7), the enclosure, and all six supply fuses. Previously, X geometry took 60 ms but its first certified prefix took 64 seconds and completion took 148 seconds. The full three-axis test timed out after 180 seconds. The original failure XML is in `evidence/2026-11-30/latency-before.xml`.

Background certification called the manual-contact refinement routine on a rejected segment. That routine performs 16 additional collision queries to locate an exact stopping point. Preview guides only need the last completely certified node. Fine jog also rejected the whole colliding step, so its contact refinement was unused while all jog controls waited.

`prepareCartesianSafePrefix` retains the swept collision checks but stops at the preceding safe node on rejection. Progressive guides and fine jog use it. Other manual motion retains contact refinement. Preview limits can therefore end up to one sampled segment before the refined contact limit; fine jog remains available for approaching closer. There is no scheduler, IK, collision-shape, or camera change in this patch.

The first isolated run reduced X to 10.7 seconds, Y to 67 ms, and Z to 1.24 seconds with an upper limit of 527.5 mm. This is a substantial reduction, not a claim that every contact query is now instantaneous. Device timing must be measured separately.

The first device run still failed the 30-second full-guide requirement: it closed, lifted 0.1 mm, and expanded the safe Z guide only to 165.8 mm. This demonstrated that removing contact refinement alone was insufficient on Android. The single-hull/box CAD query now uses the same conservative distant-subtree cutoff already used by the dual-hull query: a subtree separated by more than 5 mm supplies a lower-bound distance without traversing its descendants. Near-contact traversal remains unchanged. An independent rotated-box oracle checks exact near-contact results and that distant clearance is never overstated.

Regression coverage checks conservative preview bounds, collision-free endpoints, a rejected sideways fine step followed by an allowed upward step, preservation of the attached fuse, and lifting it to 450 mm. The device UI test uses the same pickup and all six supply fuses, closes on screen, presses +Z, waits for the full upward guide, and operates the Z slider.

## Delivery validation

Final offline build passed all 756 JVM tests, zero failures/errors. With the conservative CAD cutoff, the post-step reproduction takes 2.60 seconds including blocked/allowed fine-step checks and the lift. Post-step axis totals: X 208 ms, Y 196 ms, Z 533 ms. These are host JVM timings, not tablet timings.

The same previously failing device UI test passed on SM-T970: on-screen close, attached fuse, +Z response, safe guide above 500 mm (captured at 508.27 mm), and slider lift to 450 mm without collision or detachment. Total test duration was 20.732 seconds; this includes activity setup, pickup, guide computation, scrolling, and movement and must not be presented as a pure solver timing. Evidence: `evidence/2026-12-01/device.txt`. The final APK was installed with `adb install -r` returning Success. The normal app was reopened afterward (`am start -W`: Status ok, cold start 956 ms).

APK SHA-256: `fb69a48512ef5325758b5ac8ea5b90c4a46970bc5d8c0696b274a9ff1819c248`. Local deliverable: `EpsonRAsimulator-contacto-corregido.apk`. Build and regression XML are in `evidence/2026-12-01/`. Arbitrary pickup postures and instantaneous completion of all guides are not claimed by this test.

## Next user objective

The user wants to program a simulated warehouse arrangement task using all six robot degrees of freedom. A useful acceptance scenario will pick objects, lift clear of the source, change wrist orientation, place objects into differently oriented storage locations, and replay the taught sequence. This scenario has not been implemented or validated by this latency fix.

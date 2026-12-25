# Preserved inventory acceptance

## Scope

Global Preserve Integer/Real, numeric local arrays, Redim with/without Preserve,
and UBound are the current implementation scope. Hardware acceptance is pending.
Only the owned RAUsbLab project may be replaced with these fixtures. The user's
robotics project and any physical controller remain outside this test.

## Verified software and installation

Full regression: 200 suites, 1080 tests, 1079 passed, one skipped, zero failures
or errors. Host tests cover repeated Run, ordinary-global reset, fresh function
locals, resized preserved history, repository/runtime recreation and allocation
rejection before movement. Persistence failure/corruption paths are also tested.
APK assembled and installed on Android via normal fast ADB push: 56,195,100 bytes,
1.281s overall, matching digest, pm install Success. Installation is not execution
acceptance. Native compilation reached linking but USB loss prevented upload;
the hardware sequence below remains pending.

## Expected hardware sequence

1. Install the validated APK by fast ADB transfer; compare local/remote digest.
2. Compile/upload UsbPersistentInventory.prg from RC+ with USB selected.
3. Run once: grow preserved history and execute three distinct six-axis poses.
   Native output byte9 must be 61. Local helper arrays must reset per invocation.
4. Run again without replacing the project: retained counter changes traversal
   direction and output byte9 must be 62, with a different final pose.
5. Stop tasks, restart the Android process, reopen Visual Lab/server, reconnect
   RC+ and upload the identical source. Run must finish with byte9=63, proving
   retained count/shape/contents survived process restart and re-upload.
6. Verify bounded allocation rejection separately and restore a useful fixture.

Do not mark a host test or successful upload as a completed Android test. Raw
device identifiers, screenshots and transport logs belong only in ignored .work.

## Compatibility boundaries

Documentation: installed RC+7 help Global, Redim, UBound and Variables pages;
[official SPEL reference](https://files.support.epson.com/far/docs/epson_spel_pl_70_language_reference-rc700_rc90%28r4%29.pdf).
Redim preserves rank; runtime bounds are checked before allocation; omitted
Preserve clears values. Multidimensional retained values use coordinate
intersection; this specific mapping requires independent Epson-reference
verification before claiming exact compatibility beyond the documented contract.
Persistent values use a single active project identity based on source/points,
not regenerated compiled metadata. Source/point changes reset preserved values.

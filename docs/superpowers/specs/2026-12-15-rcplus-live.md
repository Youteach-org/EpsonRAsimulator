# PruebaEmotions live connection

> SUPERSEDED / REJECTED: user requires direct RC+ to Android controller compatibility. This mirror architecture does not satisfy it. See ../reports/2026-12-15-direct-controller.md. Source archived outside the app build.

User selected Epson RC+ on Windows, confirmed PruebaEmotions is the final robotics project and that ESP32 already starts its 1–6 drawing/manipulation cycles. Preserve that working serial link and original project. The downloadable ESP32 sketch differs from Main.prg's framing and is not assumed to be the flashed firmware.

## Design

RC+ remains execution authority. A Windows .NET Framework adapter uses the installed RCAPINet library to explicitly select only the uniquely named virtual C4 Sample connection. Verify connection kind and C4-A601S before reading. Read joint positions and Pizarron pose/dimensions from the active project; do not reconstruct movement from command text or open the ESP32 COM port. Do not load or overwrite the project and do not issue movement commands.

Send snapshots over an authenticated loopback-only HTTP endpoint, forwarded through ADB reverse over USB. A separate Android live-view activity renders received joints and board geometry; it does not mutate the local training runtime, silently interpolate through collisions, or claim to certify native trajectories. Show unavailable object data and stale/disconnected state explicitly. The existing RA camera and physical joint stickers remain usable.

Initial acceptance: native API reads virtual C4 and PruebaEmotions; tablet shows the same joint values, board pose and current project; stopping host produces a disconnected/stale indication. Native ESP32-triggered cycle, tool fidelity, drawing traces and cross-simulator collision calibration need separate observed acceptance, not inference from connectivity.

## Evidence and constraints

Installed API manual Rev.20: Initialize starts the selected server instance; GetConnectionInfo enumerates types; Connect chooses a named target; GetCurrentConnectionInfo verifies it; GetRobotPos(Joint,0,0,0) returns nine elements; GetRobotInfo(1) identifies the model; SimGet returns simulator object properties. A local probe successfully read C4 Sample / Virtual / C4-A601S / PruebaEmotions and all-zero joints on 2026-12-15. Use server instance 10 explicitly. No Epson binary is redistributed or committed.

The source project is C:/EpsonRC70/projects/roboticsClass/PruebaEmotions. It uses SimSet Pick/Place for board attachment, not the RA fuse gripper state machine. Live board transforms must come from RC+, not inferred grasp events. Existing coordinate calibration is provisional; mark the scene accordingly until compared.

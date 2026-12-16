# Archived experiment — not the requested controller

Status: rejected by the user on 2026-12-15. Source is retained solely to preserve the work history. None of this Android source is included in the app build. Do not deploy or restart the host as the solution to the current request.

The experiment sampled a Windows Epson virtual controller and displayed joints/board in Android. It did not make Android detectable as an Epson controller, execute transferred controller programs, or provide the requested native PC-to-controller interface. The user explicitly requires direct RC+ to Android compatibility and no changes to their RC+ program.

Observed: Windows API probe could read C4 Sample / Virtual / C4-A601S and joint values; host read board dimensions and pose. Android build and 766 unit tests passed. Device installed but showed 503 while the restarted API host was initializing. End-to-end native execution was NOT validated. The agent stopped its LiveHost process; existing RC+ sessions were not closed as part of cleanup.

Original architecture/plan files in docs/superpowers are marked superseded. See the direct-controller feasibility report for the active requirement. API source compiles against the user's installed Epson DLL; no vendor DLL is included.

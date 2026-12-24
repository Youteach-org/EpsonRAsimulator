# Acknowledged APK transfer through an existing ADB shell

`transfer_android_apk.py` copies one APK to Android when a working small-command
ADB shell is available but a normal large push/install transfer stalls. Select
this method explicitly. It never installs the APK, restarts ADB, changes the ADB
backend, modifies drivers, switches transports, or retries failed blocks.

```powershell
python tools/windows-usb/transfer_android_apk.py --adb <adb.exe> --apk <build.apk> --serial <selected-device>
```

`--serial` is optional. If omitted, ADB's normal device selection applies; multiple
devices must not be silently selected. Use the exact installed ADB executable path.
The APK must be a nonempty `.apk` file no larger than 512 MiB.

The script computes SHA-256 locally, creates only
`/data/local/tmp/epson-ra-update-<first-16-digest-characters>.apk`, and sends 6144-byte
blocks encoded as base64. Each block requires its own numbered acknowledgement
before the next is sent. A write that blocks in the Windows pipe is covered by
the same deadline as its acknowledgement. The final remote `sha256sum` must match
the complete local digest; the local file is checked again while streaming to
detect edits during transfer. A success record also requires ADB shell exit code 0.

Progress is printed as JSON with acknowledged byte count, total bytes and elapsed
time. Only `state: verified` proves a complete matching file. That record includes
the remote path and full digest, and always says `installed: false`. Installation
is a separate, deliberate step after verification; it can restart the application.

The destination is created exclusively. A preexisting file at that digest path
is not overwritten or assumed correct. Verify or remove that exact file manually
before starting a new transfer to the same destination. No broad cleanup command
is used. On a failed transfer the Android shell attempts to remove only the file
it created, but cleanup cannot be guaranteed after a lost connection. The failure
record explicitly marks remote cleanup unverified; inspect the reported exact path
when the connection is available again.

Default limits are 15 seconds per block/final verification and 900 seconds overall,
including hashing. Use `--timeout` (maximum 120 seconds) or `--total-timeout`
(maximum 3600 seconds) only when a longer bound is appropriate. Ctrl+C cancels;
the ADB child is killed and reaped with a three-second bound, and pipe workers
have bounded shutdown waits. A failed or cancelled run never resumes automatically.

This transfers bytes over the existing ADB shell. It does **not** establish why
normal push/install or MTP stalled, prove a cable or backend repair, or guarantee
future connection stability. Earlier observations concerning `ADB_USB_LEGACY`
and `ADB_LIBUSB` are separate. Never change/restart the backend during an active
transfer merely because those earlier recovery instructions exist.

Tests use fake subprocess pipes and a fake acknowledged endpoint; they make no
ADB or device calls:

```powershell
python -m unittest discover -s tools/windows-usb/tests -p test_transfer_android_apk.py -v
```

Coverage includes exact data and hash, partial pipe writes, bad ACK sequence,
missing ACK/READY, blocked write cancellation, total deadline, changed local
file, hash mismatch, unsuccessful shell exit and validation before process launch.
No hardware acceptance is claimed for this generic implementation by these tests.


Hardware observation on 2026-12-24: the generic helper transferred a 32,790-byte
non-installable fixture through the actual Android ADB shell, verified its digest
and exited successfully in 0.672s. The fixture was not installed. This establishes
a bounded real transfer, not full-APK installation or connection stability. An
earlier separate prototype transferred the complete 55.9MB APK with matching
SHA-256 in approximately503s; that result is not attributed to the generic helper.

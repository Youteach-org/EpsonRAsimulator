# Bounded ADB download diagnostic

Run only in a coordinated diagnostic window, with an existing local ADB server
and no important controller session active: the purpose is to investigate a
transfer-associated interruption, so an interruption remains possible.

```powershell
python tools/windows-usb/probe_adb_download.py --adb <adb.exe> --serial <tablet-serial> --bytes 1048576 --timeout 30
python tools/windows-usb/probe_adb_download.py --adb <adb.exe> --serial <tablet-serial> --bytes 1048576 --pause-ms 20 --timeout 30
```

Run one sample at a time and stop on failure. There is no automatic retry or
recovery. The tool downloads known zero bytes from Android `/dev/zero` through
`exec-out`, checking both exact length and SHA-256 for functional data integrity.
Exit code 0 from ADB alone is insufficient. It creates no device file and does
not capture the screen, install an APK, access a project, change a forward/import,
select an ADB backend, or deliberately start/restart the server. It requires a
listener on local port 5037 first; if that server disappears between the check
and CLI launch, ADB's own startup behavior remains a race.

Default size is 1 MiB, allowed sizes are multiples of 4096 up to 8 MiB. The total
deadline is 30 seconds by default, at most 300 seconds; cancellation, excess
output or deadline expiry terminates only the tool's own ADB child. Cleanup adds
up to five seconds of bounded waits. Output buffering is bounded and stderr is
limited to its last 4096 bytes. JSON includes actual/expected length and digest,
elapsed time, exit code and verification status. The tool exits 1 on failure.

`--pause-ms` adds a device-side pause after each 4 KiB block. Actual throughput
also includes Android shell/process overhead; this is controlled pacing, not a
precise bandwidth guarantee or a proposed permanent transport fix. Compare
separate raw and paced samples without changing other settings. A successful
zero-byte-pattern download does not test screenshot generation, arbitrary data
patterns, uploads, sustained RC+ sessions, or physical USB stability. A failure
does not by itself distinguish cable/contact, power, or host/device USB stacks.

Local subprocess tests (no device required):

```powershell
python -m unittest discover -s tools/windows-usb/tests -p test_probe_adb_download.py -v
```

They cover exact transfer, zero-exit truncation, same-length corruption,
oversized output, timeout, cancellation, nonzero exit and stderr bounds.

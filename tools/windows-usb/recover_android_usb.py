"""Restore the owned Android tunnel and loopback USB import after ADB returns.

ADB may start an absent daemon with the explicitly selected backend environment.
This never kills ADB, changes drivers, opens RC+, or sends robot commands.
transport-ready means the transport exists, NOT that RC+ has negotiated a session.
"""
import argparse
from datetime import datetime
import json
import os
from pathlib import Path
import subprocess
import socket
import time


def run_command(args):
    return subprocess.run(args, capture_output=True, text=True, errors='replace',
                          timeout=6, creationflags=getattr(subprocess, 'CREATE_NO_WINDOW', 0))


def adb_server_present():
    """Check only the default host listener; send no ADB or robot payload."""
    try:
        with socket.create_connection(('127.0.0.1', 5037), timeout=0.5):
            return True
    except OSError:
        return False


def windows_profile_error():
    """ADB uses CSIDL_PROFILE, not USERPROFILE/HOME, on Windows."""
    if os.name != 'nt':
        return None
    import ctypes
    buffer = ctypes.create_unicode_buffer(260)
    result = ctypes.windll.shell32.SHGetFolderPathW(None, 0x28, None, 0, buffer)
    if result != 0 or not buffer.value:
        return 'Windows CSIDL_PROFILE lookup failed (0x%08x)' % (result & 0xffffffff)
    profile = Path(buffer.value)
    expected = os.environ.get('USERPROFILE')
    if not profile.is_absolute() or not profile.is_dir():
        return 'Windows CSIDL_PROFILE is not an existing absolute directory'
    if not expected or os.path.normcase(os.path.normpath(expected)) != os.path.normcase(os.path.normpath(str(profile))):
        return 'Windows CSIDL_PROFILE does not match USERPROFILE'
    return None


def recovery_runner(adb, backend):
    """Pin startup policy for ADB children without changing an existing daemon."""
    if backend not in ('native', 'platform-default'):
        raise ValueError('An explicit ADB backend policy is required')
    environment = os.environ.copy()
    if backend == 'native':
        environment.update(ADB_USB_LEGACY='1', ADB_LIBUSB='0')
    else:
        environment.pop('ADB_USB_LEGACY', None)
        environment.pop('ADB_LIBUSB', None)

    def run(args):
        if args[0] != adb:
            return run_command(args)
        # An already-running server owns its identity and remains usable from a
        # restricted client. Only guard implicit startup when no listener exists.
        if not adb_server_present():
            error = windows_profile_error()
            if error:
                return subprocess.CompletedProcess(args, 1, '', 'adb-profile-unavailable: ' + error)
        return subprocess.run(args, capture_output=True, text=True, errors='replace',
                              timeout=6, env=environment,
                              creationflags=getattr(subprocess, 'CREATE_NO_WINDOW', 0))
    return run


def recover(adb, usbip, serial, run=run_command):
    try:
        return _recover(adb, usbip, serial, run)
    except subprocess.TimeoutExpired:
        return 'command-timeout'
    except OSError:
        return 'command-unavailable'


def _recover(adb, usbip, serial, run):
    result = run([adb, 'devices'])
    if result.returncode:
        if result.stderr and result.stderr.startswith('adb-profile-unavailable:'):
            return 'adb-profile-unavailable'
        return 'adb-query-failed'
    states = [parts[1] for line in result.stdout.splitlines()
              if len(parts := line.split()) >= 2 and parts[0] == serial]
    if not states:
        return 'device-missing'
    if states != ['device']:
        return 'device-' + (states[0] if states[0] in ('offline', 'unauthorized') else 'unavailable')
    result = run([adb, 'forward', '--list'])
    if result.returncode:
        return 'forward-query-failed'
    mappings = [parts for line in result.stdout.splitlines()
                if len(parts := line.split()) == 3 and parts[1] == 'tcp:11002']
    if mappings and mappings != [[serial, 'tcp:11002', 'tcp:10001']]:
        return 'forward-conflict'
    if not mappings:
        # Atomic no-rebind also protects against another process winning the race.
        result = run([adb, '-s', serial, 'forward', '--no-rebind', 'tcp:11002', 'tcp:10001'])
        if result.returncode:
            return 'forward-unavailable'
    # Passive Android socket inventory: never connect/send bytes to the RC
    # listener. An ADB forward can exist while its destination is stopped.
    result = run([adb, '-s', serial, 'shell', 'ss', '-ltn'])
    if result.returncode:
        return 'android-listener-query-failed'
    if not any(len(parts := line.split()) >= 5 and parts[0] == 'LISTEN'
               and parts[3].rsplit(':', 1)[-1] == '10001'
               for line in result.stdout.splitlines()):
        return 'android-listener-unavailable'
    result = run([usbip, 'port'])
    if result.returncode:
        return 'usb-query-failed'
    target = '-> usbip://127.0.0.1:3240/1-1'
    if target not in (line.strip() for line in result.stdout.splitlines()):
        run([usbip, 'attach', '--remote', '127.0.0.1', '--bus-id', '1-1', '--once'])
        # A concurrent auto-import can make attach fail even though the device
        # is now present; verify the resulting state instead of trusting stdout.
        result = run([usbip, 'port'])
        if result.returncode or target not in (line.strip() for line in result.stdout.splitlines()):
            return 'usb-import-unavailable'
    return 'transport-ready'


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--adb', required=True, type=Path)
    parser.add_argument('--usbip', required=True, type=Path)
    parser.add_argument('--serial', required=True)
    parser.add_argument('--adb-backend', required=True, choices=('native', 'platform-default'),
                        help='Startup policy if ADB implicitly launches an absent daemon; does not switch a running daemon')
    parser.add_argument('--watch', action='store_true', help='Check until stopped; failed checks back off from 3 to 30 seconds')
    args = parser.parse_args()
    if not args.adb.is_file() or not args.usbip.is_file():
        parser.error('ADB and USB/IP executable files must exist')
    if not args.serial or args.serial.startswith('-') or any(c.isspace() for c in args.serial):
        parser.error('A single explicit device serial is required')
    previous = None
    retry_delay = 3
    adb = str(args.adb.resolve())
    run = recovery_runner(adb, args.adb_backend)
    try:
        while True:
            state = recover(adb, str(args.usbip.resolve()), args.serial, run)
            if state != previous:
                print(json.dumps({'time': datetime.now().astimezone().isoformat(), 'state': state,
                                  'adb_startup_policy': args.adb_backend}), flush=True)
                previous = state
            if not args.watch:
                return 0 if state == 'transport-ready' else 1
            if state == 'transport-ready':
                retry_delay = 3
            time.sleep(retry_delay)
            if state != 'transport-ready':
                retry_delay = min(30, retry_delay * 2)
    except KeyboardInterrupt:
        return 0


if __name__ == '__main__':
    raise SystemExit(main())

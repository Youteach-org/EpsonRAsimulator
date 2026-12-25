"""Read-only Windows/Android idle-session soak; never repairs a failed sample.

Keep the simulator visible and RC+ connected. Camera interaction is allowed.
A fresh backend connection is a failure even if the recovery watcher
has restored it. Windows TCP inspection may require an elevated terminal.
"""
import argparse
from datetime import datetime
import json
from pathlib import Path
import re
import subprocess
import time

from recover_android_usb import adb_server_present, run_command


def observation_runner(adb):
    """Reject an absent daemon instead of knowingly triggering implicit startup.

    This preflight cannot eliminate a daemon exit between the probe and the CLI
    call. Do not run recovery/restart tools during a measured session.
    """
    def run(args):
        if args[0] == adb and not adb_server_present():
            raise ValueError('adb-server-missing')
        return run_command(args)
    return run


def parse_power(text):
    awake = re.search(r'\bmWakefulness=(\w+)', text)
    activity = re.search(r'\blastUserActivityTime=(\d+) \((\d+) ms ago\)', text)
    if not awake or not activity:
        raise ValueError('android-power-format-unrecognized')
    return {'awake': awake[1], 'activity': int(activity[1]), 'idleMs': int(activity[2])}


def parse_ports(text):
    value = json.loads(text) if text.strip() else None
    ports = [] if value is None else value if isinstance(value, list) else [value]
    if any(type(port) is not int or not 1 <= port <= 65535 for port in ports):
        raise ValueError('windows-tcp-format-unrecognized')
    return sorted(ports)


def validate(current, baseline):
    if current['device'] != 'device':
        return 'adb-unavailable'
    if current['awake'] != 'Awake':
        return 'android-not-awake'
    if len(current['backendPorts']) != 1:
        return 'backend-session-missing-or-ambiguous'
    if baseline:
        if current['backendPorts'] != baseline['backendPorts']:
            return 'backend-session-changed'
    return None


def sample(adb, serial, run=run_command):
    def query(label, args):
        result = run(args)
        if result.returncode:
            # Keep raw stderr and possible machine identifiers out of evidence.
            raise ValueError(label + '-query-failed')
        return result.stdout
    device = query('adb', [adb, '-s', serial, 'get-state']).strip()
    power = parse_power(query('android-power', [adb, '-s', serial, 'shell', 'dumpsys', 'power']))
    # -ErrorAction Stop distinguishes denied inspection from no live session.
    ports = query('windows-tcp', ['powershell.exe', '-NoProfile', '-NonInteractive', '-Command',
        "$ErrorActionPreference='Stop'; @(Get-NetTCPConnection -ErrorAction Stop | "
        "Where-Object {$_.LocalPort -eq 11002 -and $_.State -eq 'Established'} | "
        "Select-Object -ExpandProperty RemotePort) | ConvertTo-Json -Compress"])
    return {'device': device, **power, 'backendPorts': parse_ports(ports)}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--adb', required=True, type=Path)
    parser.add_argument('--serial', required=True)
    parser.add_argument('--seconds', type=int, default=1200)
    parser.add_argument('--interval', type=int, default=30)
    parser.add_argument('--output', type=Path, default=Path('.work/android-usb-soak.jsonl'))
    args = parser.parse_args()
    if not args.adb.is_file() or not args.serial or args.serial.startswith('-') or any(c.isspace() for c in args.serial):
        parser.error('An existing ADB executable and one explicit serial are required')
    if not 1 <= args.seconds <= 86400 or not 1 <= args.interval <= 60:
        parser.error('seconds must be 1..86400 and interval 1..60')
    args.output.parent.mkdir(parents=True, exist_ok=True)
    baseline = None
    adb = str(args.adb.resolve())
    run = observation_runner(adb)
    started = time.monotonic()
    # Refuse to overwrite an earlier evidence file.
    with args.output.open('x', encoding='utf-8') as output:
        while True:
            row = {'time': datetime.now().astimezone().isoformat()}
            try:
                current = sample(adb, args.serial, run)
                problem = validate(current, baseline)
                row.update(current)
            except subprocess.TimeoutExpired:
                problem = 'observation-command-timeout'
            except OSError:
                problem = 'observation-command-unavailable'
            except ValueError as error:
                problem = str(error) if not isinstance(error, json.JSONDecodeError) else 'windows-tcp-format-unrecognized'
            row['elapsedSeconds'] = round(time.monotonic() - started, 3)
            row['result'] = problem or 'sample-passed'
            encoded = json.dumps(row)
            output.write(encoded + '\n'); output.flush()
            print(encoded, flush=True)
            if problem:
                return 1
            if row['elapsedSeconds'] >= args.seconds:
                return 0
            baseline = baseline or current
            time.sleep(min(args.interval, max(0, args.seconds - (time.monotonic() - started))))


if __name__ == '__main__':
    raise SystemExit(main())

"""Run our bounded JVM endpoint and x86 loopback-only Epson COM version probe.

Requires precompiled JvmProtocolProbe.class and LoopbackVersionProbe.exe.
No vendor binaries are redistributed. No project is loaded or motion requested.
"""
import argparse
import json
import queue
import subprocess
import threading
from pathlib import Path


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--java', required=True)
    parser.add_argument('--classpath', required=True)
    parser.add_argument('--probe', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    server = subprocess.Popen([args.java, '-cp', args.classpath, 'JvmProtocolProbe'],
                              stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    lines, ready = [], queue.Queue()

    def collect():
        for line in server.stdout:
            lines.append(line.rstrip())
            if line.startswith('READY '):
                ready.put(True)

    reader = threading.Thread(target=collect, daemon=True)
    reader.start()
    report = {'transport': 'Windows COM -> Windows Kotlin JVM, loopback only',
              'full_controller_negotiation': False, 'android_usb_test': False}
    try:
        ready.get(timeout=5)
        result = subprocess.run([str(args.probe.resolve())], capture_output=True, text=True, timeout=10)
        report.update(exit_code=result.returncode, stdout=result.stdout, stderr=result.stderr)
        server.wait(timeout=15)
    except (queue.Empty, subprocess.TimeoutExpired) as error:
        report['failure'] = type(error).__name__
    finally:
        if server.poll() is None:
            server.kill()
            server.wait(timeout=3)
        reader.join(timeout=3)
        report['server_log'] = lines
        args.output.write_text(json.dumps(report, indent=2), encoding='utf-8')
    print(json.dumps(report, indent=2))
    return 0 if report.get('exit_code') == 0 and 'failure' not in report else 1


if __name__ == '__main__':
    raise SystemExit(main())

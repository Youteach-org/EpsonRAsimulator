"""Validate installed native COM batch reads against the real Kotlin runtime.

Requires compiled main/test classes, Kotlin stdlib and x86 LoopbackBatchIoProbe.
Both peers use owned loopback:11101; no GUI, controller, or project is selected.
"""
import argparse
import json
from pathlib import Path
import queue
import subprocess
import threading


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--java', required=True, type=Path)
    parser.add_argument('--classpath', required=True)
    parser.add_argument('--probe', required=True, type=Path)
    parser.add_argument('--output', required=True, type=Path)
    args = parser.parse_args()
    if args.output.exists() or not args.java.is_file() or not args.probe.is_file():
        parser.error('Executable files must exist and output must be new')
    server = subprocess.Popen([str(args.java), '-cp', args.classpath,
                               'mx.youteachtk.epsonrasimulator.epson.protocol.EpsonNativeBatchIoFixture',
                               '--owned-loopback'], stdout=subprocess.PIPE,
                              stderr=subprocess.STDOUT, text=True, errors='replace')
    ready, lines = queue.Queue(), []

    def collect():
        for line in server.stdout:
            if len(lines) < 256:
                lines.append(line.rstrip())
            if line.startswith('READY 127.0.0.1:11101'):
                ready.put(True)

    reader = threading.Thread(target=collect, daemon=True)
    reader.start()
    report = {'transport': 'COM -> owned Kotlin JVM loopback:11101',
              'android_usb_test': False, 'full_native_monitor_test': False}
    try:
        ready.get(timeout=6)
        result = subprocess.run([str(args.probe.resolve()), '--owned-loopback', '--verify-runtime'],
                                capture_output=True, text=True, errors='replace', timeout=15)
        report.update(exit_code=result.returncode, stdout=result.stdout, stderr=result.stderr)
        report['server_exit'] = server.wait(timeout=5)
    except (queue.Empty, OSError, subprocess.TimeoutExpired) as error:
        report['failure'] = type(error).__name__ + ': ' + str(error)
    finally:
        if server.poll() is None:
            server.kill()
            server.wait(timeout=3)
        reader.join(timeout=3)
    report['server_log'] = lines
    success = (report.get('exit_code') == 0 and report.get('server_exit') == 0
               and 'RUNTIME_BATCH_READS_NO_MUTATION=true' in lines and 'failure' not in report)
    report['passed'] = success
    with args.output.open('x', encoding='utf-8') as output:
        json.dump(report, output, indent=2)
        output.write('\n')
    print(json.dumps(report, indent=2))
    return 0 if success else 1


if __name__ == '__main__':
    raise SystemExit(main())

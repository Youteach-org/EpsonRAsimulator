"""Run a bounded native upload/program test against the actual Kotlin runtime on loopback.

Requires compiled Kotlin main/test classes and Kotlin stdlib in --classpath.
File mode additionally needs compiled JvmProtocolProbe.java in that classpath.
Writes only an owned test source under .work; never opens a user's RC+ project.
"""
import argparse
import json
import queue
import subprocess
import sys
import threading
from pathlib import Path


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--java', required=True, type=Path)
    parser.add_argument('--classpath', required=True)
    parser.add_argument('--probe', required=True, type=Path)
    parser.add_argument('--output', required=True, type=Path)
    parser.add_argument('--mode', choices=('file', 'program'), default='program')
    args = parser.parse_args()
    root = Path(__file__).resolve().parents[2]
    output = args.output.resolve()
    fixture = root / '.work/NativeProgramProbe.prg'
    fixture.parent.mkdir(exist_ok=True)
    source = ('Function main\r\n  On 73\r\n  Call delay\r\n  Off 73\r\nFend\r\n'
              'Function delay\r\n  Wait 0.5\r\nFend\r\n' + ("' " + 'x'*998 + '\r\n')*70)
    fixture.write_bytes(source.encode('ascii'))
    server_class = ('mx.youteachtk.epsonrasimulator.epson.protocol.EpsonNativeProgramFixture'
                    if args.mode == 'program' else 'JvmProtocolProbe')
    command = [str(args.java), '-cp', args.classpath, server_class]
    if args.mode == 'file':
        command.append('--upload-file')
    server = subprocess.Popen(command, cwd=root, stdout=subprocess.PIPE,
                              stderr=subprocess.STDOUT, text=True, encoding='utf-8', errors='replace')
    ready = queue.Queue()
    lines = []

    def collect():
        for line in server.stdout:
            if len(lines) < 1024:
                lines.append(line.strip())
            if line.startswith('READY '):
                ready.put(True)

    reader = threading.Thread(target=collect, daemon=True)
    reader.start()
    report = {'full_rcplus_gui_verified': False, 'mode': args.mode}
    native_exit = None
    try:
        ready.get(timeout=5)
        result = subprocess.run([sys.executable, str(root / 'tools/protocol/run_loopback_negotiation_probe.py'),
                                 '--probe', str(args.probe.resolve()), '--upstream-port', '11001',
                                 '--output', str(output),
                                 '--run-source-program' if args.mode == 'program' else '--upload-file'],
                                cwd=root, capture_output=True, text=True, timeout=20)
        native_exit = result.returncode
        if output.exists():
            report.update(json.loads(output.read_text(encoding='utf-8')))
        server.wait(timeout=15)
    except (queue.Empty, subprocess.TimeoutExpired, OSError, ValueError) as error:
        report['host_failure'] = type(error).__name__ + ': ' + str(error)
    finally:
        if server.poll() is None:
            server.kill()
            server.wait(timeout=3)
        reader.join(timeout=3)
        server.stdout.close()
    report['host_exit_code'] = server.returncode
    report['native_validation_exit_code'] = native_exit
    report['uploaded_bytes_verified'] = 'UPLOADED_SOURCE_EXACT=true' in lines
    report['runtime_io_effects_verified'] = 'RUNTIME_PROGRAM_EFFECTS=true' in lines
    valid = (native_exit == 0 and server.returncode == 0 and report['uploaded_bytes_verified']
             and (args.mode == 'file' or report['runtime_io_effects_verified']))
    report['verified'] = valid
    if not valid:
        report['host_tail'] = lines[-12:]
    output.write_text(json.dumps(report, indent=2) + '\n', encoding='utf-8')
    print(json.dumps({key: value for key, value in report.items() if key != 'frames'}, indent=2))
    return 0 if valid else 1


if __name__ == '__main__':
    raise SystemExit(main())

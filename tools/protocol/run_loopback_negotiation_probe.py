"""Bounded, loopback-only native Epson probe; read-only startup checks by default.

Start JvmProtocolProbe on port 11001, or forward ADB port 11002 to Android 10001.
Compile LoopbackNegotiationProbe.cs x86 first. Only metadata is written, never
raw payloads. A successful result verifies this startup subset, not full RC+ GUI.
--upload-file transfers only .work/NativeProgramProbe.prg. --run-source-program
also runs its bounded source test; use only the isolated test host.
"""
import argparse
import json
import selectors
import socket
import struct
import subprocess
import threading
import time
from pathlib import Path


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--probe', required=True, type=Path)
    parser.add_argument('--upstream-port', required=True, type=int, choices=(11001, 11002))
    parser.add_argument('--output', required=True, type=Path)
    parser.add_argument('--expect-waiting-task', action='store_true')
    parser.add_argument('--upload-file', action='store_true')
    parser.add_argument('--run-source-program', action='store_true')
    args = parser.parse_args()
    if args.run_source_program and args.upstream_port != 11001:
        raise ValueError('Source-program fixture is restricted to the isolated JVM host')
    frames, errors = [], []
    stop = threading.Event()
    listener = socket.socket()
    listener.bind(('127.0.0.1', 11003))
    listener.listen(1)
    listener.settimeout(5)

    def relay():
        try:
            with listener.accept()[0] as client, socket.create_connection(
                    ('127.0.0.1', args.upstream_port), timeout=2) as upstream:
                client.settimeout(2)
                upstream.settimeout(2)
                with selectors.DefaultSelector() as selector:
                    selector.register(client, selectors.EVENT_READ, ('client', upstream))
                    selector.register(upstream, selectors.EVENT_READ, ('simulator', client))
                    buffers = {'client': b'', 'simulator': b''}
                    deadline = time.monotonic() + 12
                    while not stop.is_set() and time.monotonic() < deadline:
                        for key, _ in selector.select(.1):
                            side, target = key.data
                            data = key.fileobj.recv(65536)
                            if not data:
                                return
                            target.sendall(data)
                            buffers[side] += data
                            while len(buffers[side]) >= 16:
                                value = buffers[side]
                                channel, _, opcode, parameter, length = struct.unpack_from('<HHIII', value)
                                if length > 65536 or len(frames) >= 512:
                                    raise ValueError('Probe frame/log bound exceeded')
                                total = 16 + max(4, length)
                                if len(value) < total:
                                    break
                                item = dict(side=side, channel=channel, opcode=hex(opcode),
                                            parameter=parameter, length=length)
                                if opcode == 0x65 and length == 0:
                                    item['acknowledges'] = hex(struct.unpack_from('<I', value, 16)[0])
                                frames.append(item)
                                buffers[side] = value[total:]
        except Exception as error:
            errors.append(type(error).__name__ + ': ' + str(error))
        finally:
            listener.close()

    worker = threading.Thread(target=relay, daemon=True)
    worker.start()
    report = {'transport': 'loopback native Epson -> simulator',
              'source_upload_requested': args.upload_file or args.run_source_program,
              'source_execution_requested': args.run_source_program,
              'upstream_port': args.upstream_port, 'full_rcplus_gui_verified': False, 'waiting_task_fixture': args.expect_waiting_task}
    try:
        result = subprocess.run([str(args.probe.resolve())] + (['--expect-waiting-task'] if args.expect_waiting_task else []) +
                                (['--upload-file'] if args.upload_file else []) +
                                (['--run-source-program'] if args.run_source_program else []), capture_output=True,
                                text=True, timeout=12)
        report.update(exit_code=result.returncode, stdout=result.stdout, stderr=result.stderr)
    except subprocess.TimeoutExpired:
        report['failure'] = 'Native probe exceeded 12 seconds'
    finally:
        stop.set()
        worker.join(6)
    if worker.is_alive():
        errors.append('Relay did not stop within its bound')
    report.update(frames=frames, errors=errors)
    report['wait_queries'] = sum(f['side'] == 'client' and f['opcode'] == '0xad' for f in frames)
    report['rejections'] = sum(f['side'] == 'simulator' and f['opcode'] == '0x66' for f in frames)
    observed_acks = {(f['channel'], f.get('acknowledges')) for f in frames if f['side'] == 'simulator'}
    report['required_registration_acks'] = {(1, '0xa8'), (1, '0xb3'), (2, '0xa8')} <= observed_acks
    args.output.write_text(json.dumps(report, indent=2) + '\n', encoding='utf-8')
    print(json.dumps({key: value for key, value in report.items() if key != 'frames'}, indent=2))
    return 0 if (report.get('exit_code') == 0 and not errors and report['required_registration_acks']
                 and report['rejections'] == 0 and report['wait_queries'] == 1) else 1


if __name__ == '__main__':
    raise SystemExit(main())

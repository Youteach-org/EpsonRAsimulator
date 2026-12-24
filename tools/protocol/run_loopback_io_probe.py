"""Bounded native I/O schema fixture at owned loopback:11101, no GUI/hardware.

This is a synthetic byte-level interoperability fixture, not the Android runtime.
Use the installed interop assembly to compile LoopbackIoProbe.cs as x86 first.
"""
import argparse
import json
from pathlib import Path
import socket
import struct
import subprocess
import threading
import time


def run(probe):
    frames, errors = [], []
    stop = threading.Event()
    listener = socket.socket()
    listener.bind(('127.0.0.1', 11101))
    listener.listen(1)
    listener.settimeout(5)

    def serve():
        try:
            with listener.accept()[0] as peer:
                peer.settimeout(.2)
                peer.sendall(struct.pack('<HHIIII', 0, 0x1234, 15, 2, 0, 1500))
                buffer = bytearray()
                inputs, outputs = {}, {}
                deadline = time.monotonic() + 12
                while not stop.is_set() and time.monotonic() < deadline:
                    try:
                        part = peer.recv(8192)
                        if not part:
                            return
                        buffer.extend(part)
                    except socket.timeout:
                        continue
                    while len(buffer) >= 16:
                        channel, _, opcode, parameter, length = struct.unpack_from('<HHIII', buffer)
                        if length > 65536 or len(frames) >= 512:
                            raise ValueError('Fixture bounds exceeded')
                        total = 16 + max(4, length)
                        if len(buffer) < total:
                            break
                        body = bytes(buffer[16:total])
                        del buffer[:total]
                        frames.append({'opcode': hex(opcode), 'parameter': parameter,
                                       'length': length, 'body': body.hex()})
                        if opcode in (0x10, 0xf):
                            continue
                        reply_op, reply_parameter, reply_body = 0x66, 4660, 0
                        address, selector = parameter >> 16, parameter & 65535
                        data = struct.unpack('<I', body)[0] if len(body) == 4 else None
                        if length == 0 and 0 <= address <= 4095:
                            if opcode == 0x212 and selector in (2, 5) and data == 0:
                                state = inputs if selector == 2 else outputs
                                reply_op, reply_parameter, reply_body = 0x213, 0, int(state.get(address, False))
                            elif opcode == 0x216 and selector in (0x201, 0x501) and data in (0, 0x80000000):
                                state = inputs if selector == 0x201 else outputs
                                state[address] = bool(data)
                                reply_op, reply_parameter, reply_body = 0x65, 0, opcode
                        peer.sendall(struct.pack('<HHIIII', channel, 0x1234, reply_op,
                                                 reply_parameter, 0, reply_body))
        except Exception as error:
            errors.append(type(error).__name__ + ': ' + str(error))
        finally:
            listener.close()

    worker = threading.Thread(target=serve, daemon=True)
    worker.start()
    report = {'fixture': 'owned synthetic loopback:11101', 'android_runtime_test': False}
    try:
        result = subprocess.run([str(probe.resolve())], capture_output=True, text=True,
                                errors='replace', timeout=15)
        report.update(exit_code=result.returncode, stdout=result.stdout, stderr=result.stderr)
    except (OSError, subprocess.TimeoutExpired) as error:
        report['failure'] = type(error).__name__ + ': ' + str(error)
    finally:
        stop.set()
        worker.join(6)
    if worker.is_alive():
        errors.append('Fixture thread failed to stop within deadline')
    report.update(frames=frames, errors=errors)
    return report


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--probe', required=True, type=Path)
    parser.add_argument('--output', required=True, type=Path)
    args = parser.parse_args()
    if args.output.exists():
        parser.error('Output already exists; choose a new evidence path')
    report = run(args.probe)
    with args.output.open('x', encoding='utf-8') as output:
        json.dump(report, output, indent=2)
        output.write('\n')
    print(json.dumps({key: value for key, value in report.items() if key != 'frames'}, indent=2))
    return 0 if report.get('exit_code') == 0 and not report['errors'] else 1


if __name__ == '__main__':
    raise SystemExit(main())

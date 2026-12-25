"""Observe installed COM whole I/O snapshots against an owned synthetic loopback fixture.

No controller or project is opened. Compile LoopbackAllIoProbe.cs as x86 first.
The supplied response count/length are experimental inputs, not inferred protocol.
"""
import argparse
import json
from pathlib import Path
import socket
import struct
import subprocess
import threading
import time


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--probe', required=True, type=Path)
    parser.add_argument('--output', required=True, type=Path)
    parser.add_argument('--input-bytes', required=True, type=int)
    parser.add_argument('--output-bytes', required=True, type=int)
    parser.add_argument('--memory-bytes', type=int, default=0)
    args = parser.parse_args()
    if any(n < 0 or n > 512 or n % 4 for n in (args.input_bytes, args.output_bytes, args.memory_bytes)):
        parser.error('Inventory byte counts must be multiples of 4 in 0..512')
    if args.output.exists() or not args.probe.is_file():
        parser.error('Probe must exist and output must be a new file')
    frames, errors = [], []
    stop = threading.Event()
    listener = socket.socket()
    listener.bind(('127.0.0.1', 11101))  # Never reuse another process endpoint.
    listener.listen(1)
    listener.settimeout(5)
    payload = bytes((161 + i) % 256 for i in range(args.input_bytes + args.output_bytes))
    memory = bytes((161 + i) % 256 for i in range(args.memory_bytes))

    def serve():
        try:
            with listener.accept()[0] as peer:
                peer.settimeout(.2)
                peer.sendall(struct.pack('<HHIIII', 0, 0x1234, 15, 2, 0, 1500))
                buffer = bytearray()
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
                        if length > 65536 or len(frames) >= 256:
                            raise ValueError('Fixture bounds exceeded')
                        total = 16 + max(4, length)
                        if len(buffer) < total:
                            break
                        body = bytes(buffer[16:total])
                        del buffer[:total]
                        frames.append(dict(opcode=hex(opcode), parameter=parameter,
                                           length=length, body=body.hex()))
                        if opcode in (0x10, 0xf):
                            continue
                        if opcode == 0x21e and parameter in (1, 2):
                            data = memory if parameter == 1 else payload
                            counts = (args.memory_bytes << 16) if parameter == 1 else ((args.input_bytes << 16) | args.output_bytes)
                            peer.sendall(struct.pack('<HHIII', channel, 0x1234, 0x21f,
                                                     counts, len(data))
                                         + data.ljust(4, b'\0'))
                        else:
                            peer.sendall(struct.pack('<HHIIII', channel, 0x1234, 0x66, 4660, 0, 0))
        except Exception as error:
            errors.append(type(error).__name__ + ': ' + str(error))
        finally:
            listener.close()

    worker = threading.Thread(target=serve, daemon=True)
    worker.start()
    report = dict(fixture='owned synthetic 127.0.0.1:11101',
                  android_runtime_test=False, input_bytes=args.input_bytes,
                  output_bytes=args.output_bytes, memory_bytes=args.memory_bytes, payload=payload.hex())
    try:
        result = subprocess.run([str(args.probe.resolve()), '--owned-loopback'],
                                capture_output=True, text=True, errors='replace', timeout=15)
        report.update(exit_code=result.returncode, stdout=result.stdout, stderr=result.stderr)
    except (OSError, subprocess.TimeoutExpired) as error:
        report['failure'] = type(error).__name__ + ': ' + str(error)
    finally:
        stop.set()
        worker.join(6)
    if worker.is_alive():
        errors.append('Fixture thread did not stop')
    report.update(frames=frames, errors=errors)
    with args.output.open('x', encoding='utf-8') as output:
        json.dump(report, output, indent=2)
        output.write('\n')
    print(json.dumps({k: v for k, v in report.items() if k != 'frames'}, indent=2))
    return 0 if report.get('exit_code') == 0 and not errors else 1


if __name__ == '__main__':
    raise SystemExit(main())

"""Bounded, integrity-checked ADB download experiment; no automatic recovery."""
import argparse
import hashlib
import json
import socket
import subprocess
import threading
import time

BLOCK = 4096
MAX_BYTES = 8 * 1024 * 1024


def remote_command(size, pause_ms):
    if not BLOCK <= size <= MAX_BYTES or size % BLOCK:
        raise ValueError('bytes must be a multiple of 4096 between 4096 and 8388608')
    if not 0 <= pause_ms <= 1000:
        raise ValueError('pause-ms must be between 0 and 1000')
    count = size // BLOCK
    if not pause_ms:
        return f'dd if=/dev/zero bs={BLOCK} count={count} 2>/dev/null'
    return (f'i=0; while [ "$i" -lt {count} ]; do '
            f'dd if=/dev/zero bs={BLOCK} count=1 2>/dev/null || exit 31; '
            f'i=$((i+1)); sleep {pause_ms / 1000:.3f} || exit 32; done')


def collect(argv, expected_bytes, timeout, cancel=None):
    """Stream hashes with bounded memory; kill only this subprocess on failure."""
    if not 1 <= expected_bytes <= MAX_BYTES or not 0 < timeout <= 300:
        raise ValueError('invalid byte count or deadline')
    cancel = cancel or threading.Event()
    started = time.monotonic()
    process = subprocess.Popen(argv, stdin=subprocess.DEVNULL, stdout=subprocess.PIPE,
                               stderr=subprocess.PIPE, bufsize=0,
                               creationflags=getattr(subprocess, 'CREATE_NO_WINDOW', 0))
    result = {'bytes': 0, 'sha256': None, 'stderr': '', 'failure': None}
    digest = hashlib.sha256()
    tail = bytearray()
    overflow = threading.Event()
    errors = []

    def read_data():
        try:
            while data := process.stdout.read(min(65536, expected_bytes + 1 - result['bytes'])):
                result['bytes'] += len(data)
                digest.update(data)
                if result['bytes'] > expected_bytes:
                    overflow.set()
                    return
        except OSError as error:
            errors.append(type(error).__name__)

    def read_errors():
        try:
            while data := process.stderr.read(4096):
                tail.extend(data)
                del tail[:-4096]
        except OSError as error:
            errors.append(type(error).__name__)

    workers = [threading.Thread(target=fn, daemon=True) for fn in (read_data, read_errors)]
    for worker in workers:
        worker.start()
    try:
        while process.poll() is None or any(worker.is_alive() for worker in workers):
            if cancel.is_set():
                result['failure'] = 'cancelled'
            elif overflow.is_set():
                result['failure'] = 'excess-output'
            elif time.monotonic() - started >= timeout:
                result['failure'] = 'timeout'
            if result['failure']:
                break
            time.sleep(.01)
    except KeyboardInterrupt:
        result['failure'] = 'cancelled'
    finally:
        if process.poll() is None:
            process.kill()
        process.wait(timeout=3)
        for worker in workers:
            worker.join(1)
        if any(worker.is_alive() for worker in workers):
            result['failure'] = 'pipe-cleanup-timeout'
        else:
            process.stdout.close()
            process.stderr.close()
    result.update(returncode=process.returncode, elapsed_seconds=time.monotonic() - started,
                  sha256=digest.hexdigest(), stderr=tail.decode('utf-8', 'replace'))
    expected_hash = hashlib.sha256(bytes(expected_bytes)).hexdigest()
    result['expected_bytes'] = expected_bytes
    result['expected_sha256'] = expected_hash
    result['verified'] = (result['failure'] is None and not errors and process.returncode == 0
                          and result['bytes'] == expected_bytes and result['sha256'] == expected_hash)
    if not result['verified'] and result['failure'] is None:
        result['failure'] = 'integrity-or-process-failure'
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--adb', required=True)
    parser.add_argument('--serial')
    parser.add_argument('--bytes', type=int, default=1024 * 1024)
    parser.add_argument('--pause-ms', type=int, default=0)
    parser.add_argument('--timeout', type=float, default=30)
    args = parser.parse_args()
    try:
        command = remote_command(args.bytes, args.pause_ms)
        if not 0 < args.timeout <= 300:
            raise ValueError('timeout must be greater than zero and at most 300 seconds')
        # Refuse an absent local server instead of intentionally starting one.
        # A server disappearing after this check remains an unavoidable CLI race.
        with socket.create_connection(('127.0.0.1', 5037), timeout=1):
            pass
        argv = [args.adb, '-H', '127.0.0.1', '-P', '5037']
        if args.serial:
            argv += ['-s', args.serial]
        result = collect(argv + ['exec-out', command], args.bytes, args.timeout)
        result['pause_ms'] = args.pause_ms
        print(json.dumps(result))
        return 0 if result['verified'] else 1
    except (OSError, ValueError, subprocess.TimeoutExpired) as error:
        print(json.dumps({'verified': False, 'failure': type(error).__name__, 'detail': str(error)}))
        return 1


if __name__ == '__main__':
    raise SystemExit(main())

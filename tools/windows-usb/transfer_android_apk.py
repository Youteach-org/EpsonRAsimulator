"""Transfer one APK through bounded, acknowledged ADB shell blocks; never install.

No automatic fallback, network transfer, retry, driver change or ADB restart.
"""
import argparse
import base64
import hashlib
import json
from pathlib import Path
import queue
import re
import subprocess
import threading
import time

BLOCK_BYTES = 6144
MAX_APK_BYTES = 512 * 1024 * 1024


class TransferError(RuntimeError):
    pass


class TransferCancelled(TransferError):
    pass


def remote_command(digest):
    if not re.fullmatch('[0-9a-f]{64}', digest):
        raise ValueError('Expected a SHA-256 hex digest')
    target = '/data/local/tmp/epson-ra-update-' + digest[:16] + '.apk'
    # Every interpolated value is derived from the validated digest. Exclusive
    # creation prevents overwriting a prior verified APK (or another transfer).
    command = (
        "umask 077; target='" + target + "'; "
        '(set -C; : > "$target") || exit 31; '
        "trap 'rm -f \"$target\"' 0; trap 'exit 130' 1 2 15; "
        "printf 'READY\\n'; i=0; block=''; "
        'while IFS= read -r block; do '
        '[ "$block" = END ] && break; '
        'printf "%s" "$block" | base64 -d >> "$target" || exit 32; '
        "i=$((i+1)); printf 'ACK:%s\\n' \"$i\"; done; "
        '[ "$block" = END ] || exit 33; '
        'actual=$(sha256sum "$target") || exit 34; '
        '[ "${actual%% *}" = "' + digest + '" ] || exit 35; '
        "trap - 0 1 2 15; printf 'DONE:" + digest + "\\n'"
    )
    return target, command


class AdbShell:
    """One child process with bounded queues and cancellable pipe writes."""
    def __init__(self, argv, cancel, popen=subprocess.Popen):
        self.cancel = cancel
        self.process = popen(argv, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                             stderr=subprocess.PIPE, bufsize=0,
                             creationflags=getattr(subprocess, 'CREATE_NO_WINDOW', 0))
        self.answers = queue.Queue(maxsize=8)
        self.jobs = queue.Queue(maxsize=1)
        self.errors = []
        self.stderr_tail = bytearray()
        self.threads = [threading.Thread(target=target, daemon=True)
                        for target in (self._read_answers, self._read_errors, self._write)]
        for thread in self.threads:
            thread.start()

    def _read_answers(self):
        try:
            while True:
                line = self.process.stdout.readline(257)
                if len(line) > 256:
                    raise TransferError('ADB response exceeded line limit')
                self.answers.put_nowait(line.rstrip(b'\r\n') if line else None)
                if not line:
                    return
        except Exception as error:
            self.errors.append(error)

    def _read_errors(self):
        try:
            while data := self.process.stderr.read(4096):
                self.stderr_tail.extend(data)
                del self.stderr_tail[:-4096]
        except Exception as error:
            self.errors.append(error)

    def _write(self):
        while True:
            job = self.jobs.get()
            if job is None:
                return
            data, done = job
            try:
                offset = 0
                while offset < len(data):
                    count = self.process.stdin.write(data[offset:])
                    if not count:
                        raise TransferError('ADB stdin closed during block write')
                    offset += count
                self.process.stdin.flush()
            except Exception as error:
                self.errors.append(error)
            finally:
                done.set()

    def _check(self, deadline):
        if self.cancel.is_set():
            raise TransferCancelled('Transfer cancelled')
        if self.errors:
            raise TransferError('ADB pipe failed: ' + type(self.errors[0]).__name__)
        remaining = deadline - time.monotonic()
        if remaining <= 0:
            raise TransferError('ADB transfer deadline exceeded')
        return min(.05, remaining)

    def expect(self, expected, deadline):
        while True:
            delay = self._check(deadline)
            try:
                answer = self.answers.get(timeout=delay)
            except queue.Empty:
                continue
            if answer != expected:
                raise TransferError('ADB ended or returned an unexpected acknowledgement')
            return

    def send(self, data, deadline):
        self._check(deadline)
        done = threading.Event()
        self.jobs.put_nowait((data, done))
        while not done.wait(self._check(deadline)):
            pass
        self._check(deadline)

    def wait_success(self, deadline):
        while self.process.poll() is None:
            time.sleep(self._check(deadline))
        if self.process.returncode != 0:
            raise TransferError('ADB shell exited unsuccessfully')

    def close(self):
        if self.process.poll() is None:
            self.process.kill()
        try:
            self.process.wait(timeout=3)
        except subprocess.TimeoutExpired as error:
            raise TransferError('Could not terminate ADB child within three seconds') from error
        try:
            self.jobs.put(None, timeout=.5)
        except queue.Full:
            pass
        for thread in self.threads:
            thread.join(.5)
        if any(thread.is_alive() for thread in self.threads):
            raise TransferError('ADB child stopped but a pipe worker did not finish')
        # Closing an active pipe from another thread can itself block on Windows.
        if all(not thread.is_alive() for thread in self.threads):
            for stream in (self.process.stdin, self.process.stdout, self.process.stderr):
                stream.close()


def transfer(adb, apk, serial=None, timeout=15, total_timeout=900,
             cancel=None, progress=lambda event: None, popen=subprocess.Popen):
    if not 0 < timeout <= 120 or not 0 < total_timeout <= 3600:
        raise ValueError('Timeout must be in (0,120], total timeout in (0,3600] seconds')
    if serial is not None and (serial.startswith('-') or not re.fullmatch(r'[A-Za-z0-9._:-]{1,128}', serial)):
        raise ValueError('Invalid explicit device serial')
    apk = Path(apk)
    if apk.suffix.lower() != '.apk' or not apk.is_file():
        raise ValueError('Select an existing .apk file')
    cancel = cancel or threading.Event()
    started = time.monotonic()
    deadline = started + total_timeout
    def check_local():
        if cancel.is_set():
            raise TransferCancelled('Transfer cancelled')
        if time.monotonic() >= deadline:
            raise TransferError('Total transfer deadline exceeded')
    with apk.open('rb') as source:
        size = source.seek(0, 2)
        if not 0 < size <= MAX_APK_BYTES:
            raise ValueError('APK size must be between 1 byte and 512 MiB')
        source.seek(0)
        digest = hashlib.sha256()
        while block := source.read(1024 * 1024):
            check_local()
            digest.update(block)
        expected = digest.hexdigest()
        target, command = remote_command(expected)
        argv = [str(adb)] + (['-s', serial] if serial else []) + ['shell', '-T', command]
        check_local()
        shell = AdbShell(argv, cancel, popen=popen)
        acknowledged = 0
        try:
            shell.expect(b'READY', min(deadline, time.monotonic() + timeout))
            progress({'state': 'transferring', 'bytes': 0, 'total': size, 'remote': target})
            source.seek(0)
            actual = hashlib.sha256()
            count = 0
            last_progress = time.monotonic()
            while block := source.read(BLOCK_BYTES):
                check_local()
                count += 1
                actual.update(block)
                block_deadline = min(deadline, time.monotonic() + timeout)
                shell.send(base64.b64encode(block) + b'\n', block_deadline)
                shell.expect(('ACK:' + str(count)).encode('ascii'), block_deadline)
                acknowledged += len(block)
                if time.monotonic() - last_progress >= 1 or acknowledged == size:
                    progress({'state': 'transferring', 'bytes': acknowledged, 'total': size,
                              'elapsed_seconds': round(time.monotonic() - started, 3)})
                    last_progress = time.monotonic()
            if acknowledged != size or actual.hexdigest() != expected:
                raise TransferError('APK changed while transferring')
            final_deadline = min(deadline, time.monotonic() + timeout)
            shell.send(b'END\n', final_deadline)
            shell.expect(('DONE:' + expected).encode('ascii'), final_deadline)
            shell.wait_success(final_deadline)
            result = {'state': 'verified', 'bytes': acknowledged, 'sha256': expected,
                      'remote': target, 'elapsed_seconds': round(time.monotonic() - started, 3),
                      'installed': False}
            progress(result)
            return result
        except BaseException:
            progress({'state': 'failed', 'acknowledged_bytes': acknowledged, 'remote': target,
                      'partial_remote_cleanup': 'best-effort shell trap; not verified'})
            raise
        finally:
            shell.close()


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--adb', required=True, type=Path)
    parser.add_argument('--apk', required=True, type=Path)
    parser.add_argument('--serial')
    parser.add_argument('--timeout', type=float, default=15, help='Per-block deadline, including write and ACK')
    parser.add_argument('--total-timeout', type=float, default=900)
    args = parser.parse_args(argv)
    if not args.adb.is_file():
        parser.error('ADB executable must exist')
    try:
        transfer(args.adb, args.apk, args.serial, args.timeout, args.total_timeout,
                 progress=lambda event: print(json.dumps(event), flush=True))
        return 0
    except KeyboardInterrupt:
        print(json.dumps({'state': 'cancelled', 'installed': False}), flush=True)
        return 130
    except (OSError, ValueError, TransferError) as error:
        print(json.dumps({'state': 'failed', 'error': str(error), 'installed': False}), flush=True)
        return 1


if __name__ == '__main__':
    raise SystemExit(main())

"""No ADB/device calls: subprocess pipes and Android ACK/hash endpoint are fake."""
import base64
import hashlib
import io
from pathlib import Path
import queue
import re
import sys
import tempfile
import threading
import time
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import transfer_android_apk as transfer


class FakeOutput:
    def __init__(self):
        self.lines = queue.Queue()
        self.closed = False
    def readline(self, limit):
        return self.lines.get()
    def close(self):
        self.closed = True


class FakeInput:
    def __init__(self, process):
        self.process = process
        self.buffer = bytearray()
        self.closed = False
    def write(self, data):
        process = self.process
        if process.block_write:
            process.stopped.wait()
            raise BrokenPipeError()
        count = min(len(data), process.partial_write or len(data))
        self.buffer.extend(data[:count])
        while b'\n' in self.buffer:
            line, _, tail = self.buffer.partition(b'\n')
            self.buffer = bytearray(tail)
            if line == b'END':
                process.end_seen = True
                actual = hashlib.sha256(process.received).hexdigest()
                if process.bad_hash:
                    actual = '0' * 64
                process.stdout.lines.put(('DONE:' + actual + '\n').encode())
                process.returncode = process.exit_code
                process.stdout.lines.put(b'')
            else:
                process.received.extend(base64.b64decode(line, validate=True))
                process.blocks += 1
                if not process.no_ack:
                    number = process.blocks + (1 if process.bad_ack else 0)
                    process.stdout.lines.put(('ACK:' + str(number) + '\n').encode())
        return count
    def flush(self):
        pass
    def close(self):
        self.closed = True


class FakeProcess:
    def __init__(self, argv, *, no_ack=False, bad_ack=False, bad_hash=False,
                 block_write=False, partial_write=0, exit_code=0, ready=True):
        self.argv = argv
        self.no_ack, self.bad_ack, self.bad_hash = no_ack, bad_ack, bad_hash
        self.block_write, self.partial_write = block_write, partial_write
        self.exit_code = exit_code
        self.returncode = None
        self.stdout = FakeOutput()
        self.stderr = io.BytesIO(b'')
        self.stdin = FakeInput(self)
        self.received = bytearray()
        self.blocks = 0
        self.end_seen = False
        self.killed = False
        self.stopped = threading.Event()
        if ready:
            self.stdout.lines.put(b'READY\n')
    def poll(self):
        return self.returncode
    def kill(self):
        self.killed = True
        self.returncode = -9
        self.stopped.set()
        self.stdout.lines.put(b'')
    def wait(self, timeout):
        if self.returncode is None:
            raise RuntimeError('Test waited for live child without killing it')
        return self.returncode


class TransferTests(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.apk = Path(self.directory.name) / 'test.apk'
        self.data = bytes(range(256)) * 49
        self.apk.write_bytes(self.data)
        self.processes = []
        self.events = []
    def tearDown(self):
        self.directory.cleanup()
    def factory(self, **options):
        def popen(argv, **kwargs):
            process = FakeProcess(argv, **options)
            self.processes.append(process)
            self.assertEqual(kwargs['bufsize'], 0)
            return process
        return popen
    def run_transfer(self, **kwargs):
        return transfer.transfer('adb.exe', self.apk, timeout=.2, total_timeout=2,
                                 progress=self.events.append, **kwargs)

    def test_exact_bytes_ack_hash_and_explicit_device_without_install(self):
        result = self.run_transfer(serial='DEVICE-123', popen=self.factory(partial_write=113))
        process = self.processes[0]
        expected = hashlib.sha256(self.data).hexdigest()
        self.assertEqual(process.received, self.data)
        self.assertEqual(process.blocks, 3)
        self.assertEqual(result['sha256'], expected)
        self.assertEqual(result['remote'], '/data/local/tmp/epson-ra-update-' + expected[:16] + '.apk')
        self.assertEqual(process.argv[:5], ['adb.exe', '-s', 'DEVICE-123', 'shell', '-T'])
        self.assertNotIn('install', process.argv)
        self.assertFalse(process.killed)
        self.assertTrue(process.stdin.closed)
        self.assertFalse(result['installed'])
        self.assertEqual(self.events[-1]['state'], 'verified')

    def test_bad_sequence_stops_after_first_block_without_retry(self):
        with self.assertRaises(transfer.TransferError):
            self.run_transfer(popen=self.factory(bad_ack=True))
        self.assertEqual(len(self.processes), 1)
        self.assertEqual(self.processes[0].blocks, 1)
        self.assertTrue(self.processes[0].killed)
        self.assertFalse(self.processes[0].end_seen)
        self.assertEqual(self.events[-1]['acknowledged_bytes'], 0)

    def test_ack_timeout_and_stalled_pipe_both_terminate_child(self):
        for options in ({'no_ack': True}, {'block_write': True}, {'ready': False}):
            with self.subTest(options=options):
                started = time.monotonic()
                with self.assertRaises(transfer.TransferError):
                    self.run_transfer(popen=self.factory(**options))
                self.assertLess(time.monotonic() - started, 1)
                self.assertTrue(self.processes[-1].killed)

    def test_cancel_during_blocked_write_is_bounded(self):
        cancel = threading.Event()
        timer = threading.Timer(.03, cancel.set)
        timer.start()
        try:
            with self.assertRaises(transfer.TransferCancelled):
                self.run_transfer(cancel=cancel, popen=self.factory(block_write=True))
            self.assertTrue(self.processes[-1].killed)
        finally:
            timer.join()

    def test_remote_hash_mismatch_or_nonzero_exit_never_verified(self):
        for options in ({'bad_hash': True}, {'exit_code': 35}):
            with self.subTest(options=options):
                self.events.clear()
                with self.assertRaises(transfer.TransferError):
                    self.run_transfer(popen=self.factory(**options))
                self.assertNotIn('verified', [event['state'] for event in self.events])

    def test_local_change_during_transfer_never_sends_end(self):
        def progress(event):
            if event['state'] == 'transferring' and event['bytes'] == 0:
                self.apk.write_bytes(b'z' * len(self.data))
        with self.assertRaisesRegex(transfer.TransferError, 'changed'):
            transfer.transfer('adb', self.apk, timeout=.2, total_timeout=2,
                              popen=self.factory(), progress=progress)
        self.assertFalse(self.processes[-1].end_seen)
        self.assertTrue(self.processes[-1].killed)

    def test_precancel_and_invalid_selection_do_not_launch_process(self):
        cancel = threading.Event()
        cancel.set()
        with self.assertRaises(transfer.TransferCancelled):
            self.run_transfer(cancel=cancel, popen=self.factory())
        for serial in ('--all', 'has space', '$(bad)'):
            with self.assertRaises(ValueError):
                self.run_transfer(serial=serial, popen=self.factory())
        self.assertFalse(self.processes)

    def test_total_deadline_covers_block_write_and_read(self):
        started = time.monotonic()
        with self.assertRaises(transfer.TransferError):
            transfer.transfer('adb', self.apk, timeout=1, total_timeout=.04,
                              popen=self.factory(block_write=True))
        self.assertLess(time.monotonic() - started, .8)
        self.assertTrue(self.processes[-1].killed)

    def test_empty_apk_and_invalid_deadlines_never_launch(self):
        self.apk.write_bytes(b'')
        with self.assertRaises(ValueError):
            self.run_transfer(popen=self.factory())
        for timeout in (0, -1, 121, float('nan')):
            with self.assertRaises(ValueError):
                transfer.transfer('adb', self.apk, timeout=timeout, popen=self.factory())
        self.assertFalse(self.processes)

    def test_remote_script_has_exclusive_creation_and_hash_gate(self):
        target, command = transfer.remote_command('a' * 64)
        self.assertRegex(target, r'^/data/local/tmp/epson-ra-update-[0-9a-f]{16}\.apk$')
        self.assertIn('(set -C; : > "$target") || exit 31', command)
        self.assertIn("printf 'READY\\n'", command)
        self.assertIn('sha256sum "$target"', command)
        self.assertLess(command.index('exit 35'), command.index('DONE:'))
        self.assertIn("trap 'rm -f \"$target\"' 0", command)
        with self.assertRaises(ValueError):
            transfer.remote_command('malicious; command')


if __name__ == '__main__':
    unittest.main()

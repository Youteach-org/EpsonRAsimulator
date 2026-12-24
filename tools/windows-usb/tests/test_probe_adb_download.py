"""Local pipe fixtures only: no ADB or device interaction."""
from pathlib import Path
import sys
import threading
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import probe_adb_download as probe


class DownloadTests(unittest.TestCase):
    def run_child(self, code, size=4096, timeout=3, cancel=None):
        return probe.collect([sys.executable, '-c', code], size, timeout, cancel)

    def test_exact(self):
        self.assertTrue(self.run_child('import sys; sys.stdout.buffer.write(bytes(4096))')['verified'])

    def test_truncated_exit_zero(self):
        result = self.run_child('import sys; sys.stdout.buffer.write(bytes(4000))')
        self.assertEqual(result['returncode'], 0)
        self.assertFalse(result['verified'])

    def test_same_size_corrupt(self):
        self.assertFalse(self.run_child('import sys; sys.stdout.buffer.write(b"x"*4096)')['verified'])

    def test_excess(self):
        result = self.run_child('import sys,time; sys.stdout.buffer.write(bytes(8192)); sys.stdout.flush(); time.sleep(10)')
        self.assertEqual(result['failure'], 'excess-output')
        self.assertEqual(result['bytes'], 4097)

    def test_timeout_and_cancellation(self):
        self.assertEqual(self.run_child('import time; time.sleep(10)', timeout=.1)['failure'], 'timeout')
        cancel = threading.Event()
        cancel.set()
        self.assertEqual(self.run_child('import time; time.sleep(10)', cancel=cancel)['failure'], 'cancelled')

    def test_nonzero_and_stderr_bounded(self):
        result = self.run_child('import sys; sys.stderr.write("x"*10000); sys.stdout.buffer.write(bytes(4096)); sys.exit(2)')
        self.assertFalse(result['verified'])
        self.assertEqual(len(result['stderr']), 4096)

    def test_commands_and_limits(self):
        self.assertIn('count=256', probe.remote_command(1048576, 0))
        self.assertIn('sleep 0.020', probe.remote_command(1048576, 20))
        for size, pause in [(0, 0), (4097, 0), (probe.MAX_BYTES+4096, 0), (4096, -1), (4096, 1001)]:
            with self.assertRaises(ValueError):
                probe.remote_command(size, pause)


if __name__ == '__main__':
    unittest.main()

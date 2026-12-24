"""Local socket tests only; no Bluetooth hardware is opened."""
from pathlib import Path
import socket
import struct
import sys
import threading
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import probe_wireless_latency as probe


def frame(a, node, opcode, parameter=0, body=b'\0' * 4, length=0):
    return struct.pack('<HHIII', a, node, opcode, parameter, length) + body


class ProbeTests(unittest.TestCase):
    def test_submillisecond_rtt_survives_coarse_deadline_clock(self):
        # Older Windows Python versions can return the same monotonic tick
        # throughout a short exchange. Deadline precision must not quantize RTT.
        def serve(peer):
            peer.sendall(frame(0, 7, 0x0f, 2))
            request = bytearray()
            while len(request) < 20:
                request.extend(peer.recv(20-len(request)))
            self.assertEqual(bytes(request), frame(1, 7, 0x70, 1))
            peer.sendall(frame(1, 7, 0x71, body=b'7.0\0', length=4))
        with patch.object(probe.time, 'monotonic', return_value=100.0), \
             patch.object(probe.time, 'perf_counter', side_effect=[500.0, 500.000725]):
            result = self.run_peer(serve, samples=1)
        self.assertTrue(result['passed'])
        self.assertEqual(result['samples_ms'], [0.725])
        self.assertEqual(result['median_ms'], 0.725)

    def run_peer(self, callback, samples=2, timeout=.5):
        client, peer = socket.socketpair()
        errors = []
        def worker():
            try:
                with peer:
                    peer.settimeout(2)
                    callback(peer)
            except BaseException as error:
                errors.append(error)
        thread = threading.Thread(target=worker)
        thread.start()
        try:
            with client:
                result = probe.measure(client, samples, timeout)
        finally:
            thread.join(3)
        self.assertFalse(thread.is_alive())
        if errors:
            raise errors[0]
        return result

    def test_fragmented_greeting_and_version_requests_are_read_only(self):
        def serve(peer):
            for byte in frame(0, 0x1234, 0x0f, 2, b'\xdc\x05\0\0'):
                peer.sendall(bytes([byte]))
            for sequence in range(1, 3):
                raw = bytearray()
                while len(raw) < 20:
                    raw.extend(peer.recv(20-len(raw)))
                self.assertEqual(bytes(raw), frame(sequence, 0x1234, 0x70, 1))
                body = b'7.0.0.0\0'
                peer.sendall(frame(sequence, 0x1234, 0x71, body=body, length=len(body)))
        result = self.run_peer(serve)
        self.assertTrue(result['passed'])
        self.assertEqual(result['measurement'], 'application_request_response_rtt')
        self.assertEqual(len(result['samples_ms']), 2)
        self.assertTrue(all(value >= 0 for value in result['samples_ms']))

    def test_wrong_sequence_fails_without_retry(self):
        def serve(peer):
            peer.sendall(frame(0, 7, 0x0f, 2))
            peer.recv(20)
            peer.sendall(frame(99, 7, 0x71, body=b'7.0\0', length=4))
        result = self.run_peer(serve)
        self.assertFalse(result['passed'])
        self.assertEqual(result['samples_ms'], [])
        self.assertEqual(result['failed_sample'], 1)

    def test_oversized_greeting_is_rejected(self):
        result = self.run_peer(lambda peer: peer.sendall(struct.pack('<HHIII', 0, 7, 15, 2, 65537)))
        self.assertFalse(result['passed'])
        self.assertIn('length', result['error'])

    def test_eof_mid_response_is_failure(self):
        def serve(peer):
            peer.sendall(frame(0, 7, 15, 2))
            peer.recv(20)
            peer.sendall(b'\1\0')
        result = self.run_peer(serve)
        self.assertFalse(result['passed'])
        self.assertIn('EOF', result['error'])

    def test_read_deadline_without_peer_data(self):
        import time
        def serve(peer):
            time.sleep(.15)
        started = time.monotonic()
        result = self.run_peer(serve, timeout=.05)
        self.assertFalse(result['passed'])
        self.assertIn('deadline', result['error'])
        self.assertLess(time.monotonic()-started, .5)


if __name__ == '__main__':
    unittest.main()

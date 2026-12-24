"""Wireless byte-relay tests: local sockets only, no Bluetooth or robot access."""
import ctypes
from pathlib import Path
import socket
import sys
import threading
import time
import unittest
from unittest.mock import MagicMock, patch
import uuid

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import wireless_transport as transport


class AddressTests(unittest.TestCase):
    def test_windows_sdk_packed_address_and_guid(self):
        address = transport.bluetooth_address('01:23:45:67:89:AB', transport.SIMULATOR_SERVICE_UUID)
        self.assertEqual(ctypes.sizeof(address), 30)
        self.assertEqual(address.address, 0x0123456789AB)
        self.assertEqual(address.port, 0)
        self.assertEqual(bytes(address.service), uuid.UUID(transport.SIMULATOR_SERVICE_UUID).bytes_le)
        self.assertEqual(transport.BluetoothAddress.service.offset, 10)
        self.assertEqual(ctypes.sizeof(transport.DeviceInfo), 560)

    def test_native_connect_uses_authenticated_nonblocking_socket(self):
        stream = MagicMock()
        api = MagicMock()
        api.connect.return_value = -1
        api.WSAGetLastError.return_value = 10035
        with patch.object(transport.sys, 'platform', 'win32'), \
             patch.object(transport.ctypes, 'WinDLL', return_value=api, create=True), \
             patch.object(transport.socket, 'socket', return_value=stream) as factory, \
             patch.object(transport, 'wait_connected') as wait:
            self.assertIs(transport.connect_bluetooth('00:11:22:33:44:55',
                          transport.SIMULATOR_SERVICE_UUID, 3), stream)
        factory.assert_called_once_with(32, socket.SOCK_STREAM, 3)
        stream.setsockopt.assert_called_once_with(3, -2147483647, b'\x01\x00\x00\x00')
        stream.setblocking.assert_called_once_with(False)
        wait.assert_called_once_with(stream, 3)
        stream.close.assert_not_called()

    def test_native_timeout_closes_socket_without_retry(self):
        stream = MagicMock()
        api = MagicMock()
        api.connect.return_value = -1
        api.WSAGetLastError.return_value = 10035
        with patch.object(transport.sys, 'platform', 'win32'), \
             patch.object(transport.ctypes, 'WinDLL', return_value=api, create=True), \
             patch.object(transport.socket, 'socket', return_value=stream), \
             patch.object(transport, 'wait_connected', side_effect=TimeoutError):
            with self.assertRaises(TimeoutError):
                transport.connect_bluetooth('00:11:22:33:44:55', transport.SIMULATOR_SERVICE_UUID, .1)
        stream.close.assert_called_once()
        api.connect.assert_called_once()

    def test_invalid_interactive_selection_returns_failure(self):
        with patch.object(transport, 'paired_devices', return_value=[{'name': 'Test', 'device': '00:11:22:33:44:55'}]), \
             patch('builtins.input', return_value='invalid'):
            self.assertEqual(transport.main(['--transport', 'bluetooth', '--interactive']), 1)

    def test_exporter_default_preserved_and_wireless_requires_explicit_port(self):
        sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'usbip'))
        from server import parse_args
        self.assertEqual(parse_args(['--descriptor-profile', 'fixture.bin']).backend_port, 11002)
        self.assertEqual(parse_args(['--descriptor-profile', 'fixture.bin', '--backend-port', '11003']).backend_port, 11003)

    def test_invalid_selection_rejected(self):
        for address in ('', '00:11:22:33:44', '../tablet', '001122334455'):
            with self.assertRaises(ValueError):
                transport.bluetooth_address(address, transport.SIMULATOR_SERVICE_UUID)
        with self.assertRaises(ValueError):
            transport.bluetooth_address('00:11:22:33:44:55', 'invalid')

    def test_cli_requires_explicit_transport_no_usb_override(self):
        with self.assertRaises(SystemExit):
            transport.main([])
        self.assertEqual(transport.parser().parse_args(['--transport', 'wifi']).listen_port, 11003)

    def test_connection_timeout_default_and_upper_bound(self):
        self.assertEqual(transport.parser().parse_args(['--transport', 'wifi']).connect_timeout, 15)
        with patch.object(transport, 'connect_wifi') as connect:
            for timeout in ('0', '-1', '30.1'):
                with self.assertRaises(SystemExit):
                    transport.main(['--transport', 'wifi', '--host', '127.0.0.1',
                                    '--connect-timeout', timeout])
            connect.assert_not_called()

    def test_connect_failure_is_single_attempt_no_fallback(self):
        with patch.object(transport, 'connect_bluetooth', side_effect=OSError('offline')) as connect, \
             patch.object(transport, 'connect_wifi') as wifi, \
             patch.object(transport, 'serve_once') as serve:
            result = transport.main(['--transport', 'bluetooth', '--device', '00:11:22:33:44:55',
                                     '--service-uuid', transport.SIMULATOR_SERVICE_UUID])
        self.assertEqual(result, 1)
        connect.assert_called_once()
        wifi.assert_not_called()
        serve.assert_not_called()

    def test_interactive_reconnect_requires_exact_action(self):
        args = transport.parser().parse_args(['--transport', 'bluetooth', '--interactive'])
        with patch.object(transport, 'paired_devices', return_value=[{'name': 'Test', 'device': '00:11:22:33:44:55'}]), \
             patch('builtins.input', side_effect=['1', 'reconnect', '']), \
             patch.object(transport, 'main', return_value=1) as connect:
            transport.interactive(args)
        self.assertEqual(connect.call_count, 2)
        self.assertIn('--service-uuid', connect.call_args.args[0])


class RelayTests(unittest.TestCase):
    def setUp(self):
        self.client, self.local = socket.socketpair()
        self.remote, self.android = socket.socketpair()
        self.sockets = (self.client, self.local, self.remote, self.android)
        for stream in self.sockets:
            stream.settimeout(2)
        self.stop = threading.Event()
        self.metrics = transport.Metrics()
        self.thread = None

    def tearDown(self):
        self.stop.set()
        if self.thread:
            self.thread.join(2)
            self.assertFalse(self.thread.is_alive())
        for stream in self.sockets:
            stream.close()

    def start(self, stall_timeout=10):
        self.thread = threading.Thread(target=transport.relay,
            args=(self.local, self.remote, self.stop, self.metrics, stall_timeout))
        self.thread.start()

    @staticmethod
    def receive(stream, size):
        data = bytearray()
        while len(data) < size:
            data.extend(stream.recv(size - len(data)))
        return bytes(data)

    def test_bidirectional_fragmented_binary_stream_preserved(self):
        self.start()
        payload = bytes(range(256)) * 1000
        sending = threading.Thread(target=self.client.sendall, args=(payload,))
        sending.start()
        self.assertEqual(self.receive(self.android, len(payload)), payload)
        sending.join(2)
        self.assertFalse(sending.is_alive())
        response = b'\x00\xffreply\r\n'
        for byte in response:
            self.android.sendall(bytes((byte,)))
        self.assertEqual(self.receive(self.client, len(response)), response)
        self.stop.set()
        self.thread.join(2)
        self.assertEqual(self.metrics.to_android, len(payload))
        self.assertEqual(self.metrics.to_exporter, len(response))

    def test_eof_ends_session_without_reconnecting(self):
        self.start()
        self.android.shutdown(socket.SHUT_WR)
        self.thread.join(2)
        self.assertFalse(self.thread.is_alive())
        self.assertEqual(self.metrics.reason, 'peer-eof')

    def test_idle_stop_bounded(self):
        self.start()
        self.stop.set()
        self.thread.join(.5)
        self.assertFalse(self.thread.is_alive())

    def test_slow_peer_triggers_write_stall(self):
        self.remote.setsockopt(socket.SOL_SOCKET, socket.SO_SNDBUF, 1024)
        self.start(.2)
        self.client.setblocking(False)
        deadline = time.monotonic() + 2
        while self.thread.is_alive() and time.monotonic() < deadline:
            try:
                self.client.send(b'x' * 65536)
            except BlockingIOError:
                pass
            time.sleep(.005)
        self.thread.join(.5)
        self.assertFalse(self.thread.is_alive())
        self.assertEqual(self.metrics.reason, 'write-stall')

    def test_listener_does_not_overwrite_existing_port(self):
        with socket.socket() as occupied:
            occupied.bind(('127.0.0.1', 0))
            occupied.listen()
            with self.assertRaises(OSError):
                transport.serve_once(self.remote, self.stop, self.metrics,
                                     port=occupied.getsockname()[1], accept_timeout=.1)

    def test_listener_wait_deadline(self):
        started = time.monotonic()
        transport.serve_once(self.remote, self.stop, self.metrics, port=0, accept_timeout=.05)
        self.assertLess(time.monotonic() - started, .5)
        self.assertEqual(self.metrics.reason, 'exporter-wait-timeout')


if __name__ == '__main__':
    unittest.main()

"""Actual socket-reset/reimport cleanup on the exporter's selected event loop."""
import asyncio
from pathlib import Path
import socket
import struct
import sys
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'usbip'))
from server import Exporter, create_event_loop, close_stream
from test_usbip import PROFILE_BYTES


class ExporterLoopTests(unittest.TestCase):
    def test_selected_loop_closes_reset_clients_and_allows_fresh_imports(self):
        async def exercise():
            loop = asyncio.get_running_loop()
            callback_errors = []
            loop.set_exception_handler(lambda _, context: callback_errors.append(context))
            backend_tasks = set()
            async def backend(reader, writer):
                task = asyncio.current_task()
                backend_tasks.add(task)
                try:
                    await reader.read()
                finally:
                    await close_stream(writer)
                    backend_tasks.discard(task)
            simulator = await asyncio.start_server(backend, '127.0.0.1', 0)
            exporter = Exporter(PROFILE_BYTES, simulator.sockets[0].getsockname()[1])
            server = await asyncio.start_server(exporter.handle, '127.0.0.1', 0)
            port = server.sockets[0].getsockname()[1]
            async def wait_retired():
                async with asyncio.timeout(2):
                    while exporter.tasks or backend_tasks:
                        await asyncio.sleep(.005)
                self.assertIsNone(exporter.owner)
            async def receive_exact(peer, length):
                result = bytearray()
                while len(result) < length:
                    block = await loop.sock_recv(peer, length - len(result))
                    self.assertTrue(block)
                    result.extend(block)
                return bytes(result)
            try:
                for _ in range(16):
                    peer = socket.socket()
                    peer.setblocking(False)
                    try:
                        await loop.sock_connect(peer, ('127.0.0.1', port))
                        await loop.sock_sendall(peer, struct.pack('!HHI', 0x111, 0x8003, 0)
                                               + b'1-1'.ljust(32, b'\0'))
                        response = await asyncio.wait_for(receive_exact(peer, 320), 2)
                        self.assertEqual(struct.unpack('!HHI', response[:8]), (0x111, 3, 0))
                        # Real abortive TCP close, no USB device or ADB involved.
                        linger = struct.pack('hh' if sys.platform == 'win32' else 'ii', 1, 0)
                        peer.setsockopt(socket.SOL_SOCKET, socket.SO_LINGER, linger)
                    finally:
                        peer.close()
                    await wait_retired()
                self.assertFalse(callback_errors, callback_errors)
            finally:
                await asyncio.wait_for(exporter.close(), 2)
                server.close()
                simulator.close()
                await asyncio.wait_for(server.wait_closed(), 2)
                await asyncio.wait_for(simulator.wait_closed(), 2)
                if backend_tasks:
                    await asyncio.wait_for(asyncio.gather(*backend_tasks), 2)
            self.assertFalse(callback_errors, callback_errors)
        with asyncio.Runner(loop_factory=create_event_loop) as runner:
            runner.run(exercise())

    def test_non_windows_keeps_default_event_loop_factory(self):
        sentinel = object()
        with patch('server.sys.platform', 'linux'), patch('server.asyncio.new_event_loop', return_value=sentinel) as factory:
            self.assertIs(create_event_loop(), sentinel)
            factory.assert_called_once_with()


if __name__ == '__main__':
    unittest.main()

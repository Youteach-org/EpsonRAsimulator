"""EOF classification on in-memory streams; no ADB, sockets or payload logs."""
import asyncio
from pathlib import Path
import struct
import sys
import unittest
from types import SimpleNamespace
from unittest.mock import Mock, patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'usbip'))
from server import Session
from test_usbip import PROFILE_BYTES, submit


class SessionDiagnosticsTests(unittest.IsolatedAsyncioTestCase):
    async def check_eof(self, side, data, expected, partial, stage):
        reader = asyncio.StreamReader()
        reader.feed_data(data)
        reader.feed_eof()
        session = Session(PROFILE_BYTES, reader, None, reader, None)
        coroutine = session.responses() if side == 'backend-android' else session.commands()
        with self.assertLogs('rasim.usbip', level='INFO') as logs:
            with self.assertRaises(asyncio.IncompleteReadError) as failure:
                await coroutine
        self.assertEqual(expected, failure.exception.expected)
        self.assertEqual(partial, len(failure.exception.partial))
        self.assertEqual(1, len(logs.output))
        line = logs.output[0]
        for field in (f'side={side}', f'stage={stage}', f'expected={expected}', f'partial={partial}'):
            self.assertIn(field, line)
        self.assertRegex(line, r'session_seconds=\d+\.\d{3}')
        self.assertRegex(line, r'last_complete_read_age_seconds=\d+\.\d{3}')
        self.assertNotIn('SECRET', line)

    async def test_backend_partial_header_eof_is_identified_without_payload(self):
        await self.check_eof('backend-android', b'SECRET', 16, 6, 'frame-header')

    async def test_backend_partial_body_eof_retains_expected_and_partial_counts(self):
        await self.check_eof('backend-android', struct.pack('<IIII', 0, 0, 0, 9) + b'SECRET',
                             9, 6, 'frame-body')

    async def test_usbip_header_and_payload_eof_are_distinct(self):
        await self.check_eof('usbip-client', b'SECRET', 48, 6, 'command-header')
        await self.check_eof('usbip-client', submit(1, 0, 2, 9) + b'SECRET', 9, 6, 'command-body')

    async def test_cancellation_is_not_reported_as_eof(self):
        reader = asyncio.StreamReader()
        session = Session(PROFILE_BYTES, reader, None, reader, None)
        with self.assertNoLogs('rasim.usbip', level='INFO'):
            task = asyncio.create_task(session.responses())
            await asyncio.sleep(0)
            task.cancel()
            with self.assertRaises(asyncio.CancelledError):
                await task

    async def test_age_is_since_last_complete_read_on_the_failed_side(self):
        reader = asyncio.StreamReader()
        reader.feed_data(struct.pack('<IIII', 0, 0, 0, 9) + b'SECRET')
        reader.feed_eof()
        with patch('server.time', SimpleNamespace(monotonic=Mock(side_effect=[10.0, 12.0, 19.0]))):
            session = Session(PROFILE_BYTES, reader, None, reader, None)
            with self.assertLogs('rasim.usbip', level='INFO') as logs:
                with self.assertRaises(asyncio.IncompleteReadError):
                    await session.responses()
        self.assertIn('session_seconds=9.000 last_complete_read_age_seconds=7.000', logs.output[0])

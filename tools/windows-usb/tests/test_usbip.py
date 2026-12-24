"""Real loopback protocol tests, without installing a driver or touching a robot."""
import asyncio
from pathlib import Path
import struct
import socket
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'usbip'))
from server import Exporter, load_profile, close_stream

PROFILE_BYTES = bytes((18,1,0,2,255,255,255,64,184,4,38,5,0,1,0,0,0,1,
    9,2,32,0,1,1,0,128,50,9,4,0,0,2,255,255,255,0,
    7,5,2,2,0,2,0,7,5,129,2,0,2,0))

def submit(seq, direction, ep, length, setup=b'\0'*8):
    return struct.pack('!IIIII', 1, seq, 0x10001, direction, ep) + struct.pack('!Iiiii', 0, length, 0, -1, 0) + setup

class UsbIpTests(unittest.IsolatedAsyncioTestCase):
    async def asyncSetUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.profile = Path(self.temp.name)/'profile.bin'
        self.profile.write_bytes(PROFILE_BYTES)
        self.received = asyncio.Queue()
        self.backend_peers = asyncio.Queue()
        async def backend(reader, writer):
            await self.backend_peers.put(writer)
            try:
                while data := await reader.read(65528):
                    await self.received.put(data)
                    writer.write(data)
                    await writer.drain()
            finally:
                writer.close()
                await writer.wait_closed()
        self.backend = await asyncio.start_server(backend, '127.0.0.1', 0)
        self.exporter = Exporter(load_profile(self.profile), self.backend.sockets[0].getsockname()[1])
        self.server = await asyncio.start_server(self.exporter.handle, '127.0.0.1', 0)
        self.port = self.server.sockets[0].getsockname()[1]
        self.connections = []

    async def asyncTearDown(self):
        for writer in self.connections:
            writer.close()
            await writer.wait_closed()
        await self.exporter.close()
        self.server.close(); self.backend.close()
        await self.server.wait_closed(); await self.backend.wait_closed()
        self.temp.cleanup()

    async def connect(self, code=0x8003):
        reader, writer = await asyncio.open_connection('127.0.0.1', self.port)
        self.connections.append(writer)
        writer.write(struct.pack('!HHI', 0x111, code, 0))
        if code == 0x8003:
            writer.write(b'1-1'.ljust(32,b'\0'))
        await writer.drain()
        header = await asyncio.wait_for(reader.readexactly(8), 2)
        return reader, writer, struct.unpack('!HHI', header)

    async def imported(self):
        reader, writer, header = await self.connect()
        self.assertEqual(header, (0x111,3,0))
        self.assertEqual(len(await reader.readexactly(312)),312)
        return reader,writer

    async def reply(self, reader):
        header = await asyncio.wait_for(reader.readexactly(48),2)
        return struct.unpack('!IIIIIiiiii8s',header)

    async def test_reimport_waits_for_previous_backend_close(self):
        closing = asyncio.Event()
        release = asyncio.Event()
        original_close = close_stream
        old_backend = None
        async def controlled_close(writer):
            nonlocal old_backend
            peer = writer.get_extra_info('peername')
            if peer and peer[1] == self.exporter.backend_port and old_backend is None:
                old_backend = writer
                closing.set()
                await release.wait()
            await original_close(writer)
        with patch('server.close_stream', controlled_close):
            _, first = await self.imported()
            first.close()
            await first.wait_closed()
            await asyncio.wait_for(closing.wait(), 2)
            try:
                _, _, response = await self.connect()
                self.assertEqual(response, (0x111, 3, 1),
                                 'A replacement import must not overlap a closing backend')
            finally:
                release.set()
            for _ in range(100):
                if self.exporter.owner is None:
                    break
                await asyncio.sleep(.01)
            self.assertIsNone(self.exporter.owner)
            await self.imported()

    async def test_listing_descriptors_and_unknown_control(self):
        r,w,h = await self.connect(0x8005)
        self.assertEqual(h,(0x111,5,0))
        self.assertEqual(struct.unpack('!I',await r.readexactly(4))[0],1)
        self.assertEqual(len(await r.readexactly(316)),316)
        r,w = await self.imported()
        setup=struct.pack('<BBHHH',0x80,6,0x100,0,18)
        w.write(submit(1,1,0,18,setup)); await w.drain()
        h=await self.reply(r); self.assertEqual(h[5:7],(0,18))
        self.assertEqual(await r.readexactly(18),PROFILE_BYTES[:18])
        w.write(submit(2,1,0,1,struct.pack('<BBHHH',0xc0,99,0,0,1)))
        await w.drain(); h=await self.reply(r); self.assertEqual(h[5],-32)

    async def test_robt_full_duplex_and_unlink(self):
        r,w = await self.imported()
        # A held IN must not prevent an OUT on the same connection.
        w.write(submit(2,1,1,8))
        body=bytes(range(256))*200
        payload=struct.pack('<HHIII',1,0x1234,0x65,0,len(body))+body
        wire=b'ROBT'+struct.pack('<I',len(payload))+payload
        for seq,part in enumerate((wire[:3],wire[3:8],wire[8:]),10):
            w.write(submit(seq,0,2,len(part))+part); await w.drain()
            h=await self.reply(r)
            self.assertEqual(h[1],seq); self.assertEqual(h[5:7],(0,len(part)))
        h=await self.reply(r); self.assertEqual(h[1],2); self.assertEqual(h[6],8)
        envelope=await r.readexactly(8); self.assertEqual(envelope[:4],b'ROBT')
        size=struct.unpack('<I',envelope[4:])[0]
        w.write(submit(20,1,1,size)); await w.drain()
        h=await self.reply(r); self.assertEqual(h[6],size)
        self.assertEqual(await r.readexactly(size),payload[:size])
        # Drain any echo data before the cancellation test.
        consumed=size
        while consumed<len(payload):
            w.write(submit(21,1,1,8)); await w.drain(); h=await self.reply(r)
            envelope=await r.readexactly(h[6]); size=struct.unpack('<I',envelope[4:])[0]
            w.write(submit(22,1,1,size)); await w.drain(); h=await self.reply(r)
            self.assertEqual(await r.readexactly(h[6]),payload[consumed:consumed+h[6]])
            consumed+=h[6]
        w.write(submit(30,1,1,8))
        w.write(struct.pack('!IIIIII',2,31,0x10001,0,0,30)+b'\0'*24); await w.drain()
        h=await self.reply(r); self.assertEqual((h[0],h[1],h[5]),(4,31,-104))
        with self.assertRaises(asyncio.TimeoutError):
            await asyncio.wait_for(r.readexactly(48),0.05)

    async def test_fragmented_and_coalesced_backend_frames_keep_usb_boundaries(self):
        r,w = await self.imported()
        backend = await self.backend_peers.get()
        first = bytes.fromhex('000034120f0000000200000000000000dc050000')
        second = bytes.fromhex('01003412650000000000000000000000a8000000')
        w.write(submit(1,1,1,8)); await w.drain()
        backend.write(first[:7]); await backend.drain()
        # A partial Epson header must not become its own ROBT packet.
        with self.assertRaises(asyncio.TimeoutError):
            await asyncio.wait_for(r.readexactly(48),0.05)
        backend.write(first[7:]+second); await backend.drain()
        for seq,expected in ((1,first),(3,second)):
            if seq==3:
                w.write(submit(seq,1,1,8)); await w.drain()
            h=await self.reply(r); self.assertEqual(h[6],8)
            self.assertEqual(await r.readexactly(8),b'ROBT\x14\0\0\0')
            w.write(submit(seq+1,1,1,20)); await w.drain()
            h=await self.reply(r); self.assertEqual(h[6],20)
            self.assertEqual(await r.readexactly(20),expected)

    async def test_exclusive_import_and_bad_frame_disconnect(self):
        r,w = await self.imported()
        _,_,h=await self.connect(); self.assertNotEqual(h[2],0)
        w.write(submit(1,0,2,8)+b'FAIL\0\0\0\0'); await w.drain()
        self.assertEqual(await asyncio.wait_for(r.read(),2),b'')

    async def test_oversized_backend_frame_disconnects_without_forwarding(self):
        r,w=await self.imported()
        backend=await self.backend_peers.get()
        w.write(submit(1,1,1,8)); await w.drain()
        backend.write(struct.pack('<HHIII',0,1,0x65,0,99985))
        await backend.drain()
        self.assertEqual(await asyncio.wait_for(r.read(),2),b'')

    async def test_truncated_backend_frame_disconnects_without_forwarding(self):
        r,w=await self.imported()
        backend=await self.backend_peers.get()
        w.write(submit(1,1,1,8)); await w.drain()
        backend.write(bytes.fromhex('000034120f0000000200000000000000dc05'))
        await backend.drain(); backend.close()
        self.assertEqual(await asyncio.wait_for(r.read(),2),b'')

    async def test_reconfiguration_discards_partial_session(self):
        r,w=await self.imported()
        w.write(submit(1,0,2,3)+b'ROB'); await w.drain(); await self.reply(r)
        w.write(submit(2,0,0,0,struct.pack('<BBHHH',0,9,1,0,0))); await w.drain()
        self.assertEqual(await asyncio.wait_for(r.read(),2),b'')

    async def test_close_aborts_a_non_reading_peer(self):
        peers=[]
        async def hold(reader,writer):
            peers.append(writer)
            await asyncio.sleep(4)
            writer.close()
        listener=await asyncio.start_server(hold,'127.0.0.1',0,limit=1024)
        _,writer=await asyncio.open_connection('127.0.0.1',listener.sockets[0].getsockname()[1])
        writer.get_extra_info('socket').setsockopt(socket.SOL_SOCKET,socket.SO_SNDBUF,4096)
        writer.write(b'x'*(4*1024*1024))
        start=asyncio.get_running_loop().time()
        await asyncio.wait_for(close_stream(writer),3)
        self.assertLess(asyncio.get_running_loop().time()-start,3)
        for peer in peers: peer.transport.abort()
        listener.close(); await listener.wait_closed()

if __name__=='__main__': unittest.main()

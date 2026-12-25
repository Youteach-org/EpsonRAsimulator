"""Loopback-only USB/IP 1.1.1 export for an owned RA simulator endpoint.

USB/IP is internal to the Windows virtual USB adapter. RC+ selects USB.
No physical USB devices are opened/exported; no controller replies are invented.
Protocol: https://docs.kernel.org/usb/usbip_protocol.html
"""
import argparse
import asyncio
from collections import OrderedDict
import logging
from pathlib import Path
import struct
import sys
import time

LOG = logging.getLogger('rasim.usbip')
BUSID = b'1-1'.ljust(32, b'\0')
MAX_TRANSFER = 100000

async def close_stream(writer):
    writer.close()
    try: await asyncio.wait_for(writer.wait_closed(),2)
    except (OSError,asyncio.TimeoutError): writer.transport.abort()

def load_profile(path):
    with Path(path).open('rb') as source: p=source.read(51)
    if len(p) != 50 or p[:4] != bytes((18,1,0,2)) or p[7] != 64 or p[14:18] != bytes((0,0,0,1)):
        raise ValueError('Expected the 50-byte, no-string USB 2 lab profile')
    if p[18:25] != bytes((9,2,32,0,1,1,0)) or p[27:32] != bytes((9,4,0,0,2)) or p[35]:
        raise ValueError('Expected one configuration and interface with two endpoints')
    if p[25] not in (0x80,0xc0) or p[26]>250 or not any(p[8:10]) or not any(p[10:12]):
        raise ValueError('Invalid configuration attributes, power or identity')
    for offset,address in ((36,2),(43,0x81)):
        if p[offset:offset+7] != bytes((7,5,address,2,0,2,0)):
            raise ValueError('USB/IP lab export requires bulk OUT 02 and IN 81, 512-byte packets')
    return p

def device_record(p):
    return (b'/rasim/laboratory/1-1'.ljust(256,b'\0') + BUSID +
            struct.pack('!IIIHHHBBBBBB',1,1,3,*struct.unpack('<HHH',p[8:14]),*p[4:7],1,1,1))

class Exporter:
    def __init__(self, profile, backend_port=11002):
        self.profile = profile
        self.backend_port = backend_port
        self.owner = None
        self.tasks = set()

    async def close(self):
        for task in list(self.tasks): task.cancel()
        await asyncio.gather(*self.tasks,return_exceptions=True)

    async def handle(self, reader, writer):
        if len(self.tasks)>=8:
            writer.transport.abort(); return
        task = asyncio.current_task(); self.tasks.add(task)
        backend_writer = None
        try:
            version,code,status=struct.unpack('!HHI',await asyncio.wait_for(reader.readexactly(8),5))
            if version!=0x111 or status: return
            if code==0x8005:
                writer.write(struct.pack('!HHII',version,5,0,1)+device_record(self.profile)+self.profile[32:35]+b'\0')
                await writer.drain(); return
            if code!=0x8003: return
            bus=await asyncio.wait_for(reader.readexactly(32),5)
            if bus!=BUSID or self.owner is not None:
                writer.write(struct.pack('!HHI',version,3,1)); await writer.drain(); return
            self.owner=task
            try:
                backend_reader,backend_writer=await asyncio.wait_for(
                    asyncio.open_connection('127.0.0.1',self.backend_port),3)
            except (OSError,asyncio.TimeoutError):
                writer.write(struct.pack('!HHI',version,3,1)); await writer.drain(); return
            writer.write(struct.pack('!HHI',version,3,0)+device_record(self.profile))
            await writer.drain()
            LOG.info('USB import accepted for laboratory simulator')
            session=Session(self.profile,reader,writer,backend_reader,backend_writer)
            await session.run()
        except (OSError,ValueError,asyncio.IncompleteReadError,asyncio.TimeoutError) as error:
            LOG.info('USB session closed: %s',type(error).__name__)
        finally:
            # Keep the import lease until both old streams have finished closing.
            # Otherwise a new import can reach Android's single-client listener
            # while its previous session is still retiring.
            try:
                if backend_writer:
                    await close_stream(backend_writer)
            finally:
                try:
                    await close_stream(writer)
                finally:
                    if self.owner is task: self.owner=None
                    self.tasks.discard(task)

class Session:
    def __init__(self,profile,reader,writer,backend_reader,backend_writer):
        self.profile=profile
        self.reader=reader; self.writer=writer
        self.backend_reader=backend_reader; self.backend_writer=backend_writer
        self.pending=OrderedDict()
        self.input=bytearray(); self.output=bytearray()
        self.space=asyncio.Event(); self.space.set()
        # USB/IP exports an already configured device (record value = 1).
        self.config=1
        self.transferred=False
        self.started_at=time.monotonic()
        self.last_complete_read={'backend-android':self.started_at,'usbip-client':self.started_at}

    async def read_exactly(self,reader,size,side,stage):
        try:
            data=await reader.readexactly(size)
        except asyncio.IncompleteReadError as error:
            now=time.monotonic()
            # Counts and monotonic timing only: never log payloads, addresses,
            # serial numbers, or exception text containing partial input.
            LOG.info('USB stream EOF side=%s stage=%s expected=%d partial=%d '
                     'session_seconds=%.3f last_complete_read_age_seconds=%.3f',
                     side,stage,error.expected,len(error.partial),now-self.started_at,
                     now-self.last_complete_read[side])
            raise
        self.last_complete_read[side]=time.monotonic()
        return data

    async def run(self):
        tasks=[asyncio.create_task(self.commands()),asyncio.create_task(self.responses())]
        try:
            done,_=await asyncio.wait(tasks,return_when=asyncio.FIRST_COMPLETED)
            for task in done: task.result()
        finally:
            for task in tasks: task.cancel()
            await asyncio.gather(*tasks,return_exceptions=True)

    async def reply(self,seq,status=0,data=b'',actual=None,command=3):
        self.writer.write(struct.pack('!IIIIIiiiii8s',command,seq,0,0,0,status,
                                     len(data) if actual is None else actual,0,-1 if command==3 else 0,0,b'\0'*8)+data)
        await asyncio.wait_for(self.writer.drain(),2)

    async def pump(self):
        while self.pending and self.input:
            seq,size=self.pending.popitem(last=False)
            data=bytes(self.input[:size]); del self.input[:len(data)]
            self.space.set()
            await self.reply(seq,data=data)

    async def responses(self):
        while True:
            while len(self.input)>65536:
                self.space.clear(); await self.space.wait()
            # TCP/ADB reads have no message boundaries. The Epson USB reader
            # consumes a complete controller frame per ROBT envelope; wrapping
            # arbitrary read() chunks can split its header or combine replies.
            header=await self.read_exactly(self.backend_reader,16,'backend-android','frame-header')
            length=struct.unpack_from('<I',header,12)[0]
            body_size=max(4,length)
            if body_size>MAX_TRANSFER-16:
                raise ValueError('Controller frame exceeds ROBT receive limit')
            data=header+await self.read_exactly(self.backend_reader,body_size,'backend-android','frame-body')
            self.input.extend(b'ROBT'+struct.pack('<I',len(data))+data)
            await self.pump()

    def control(self,setup,direction,size):
        kind,request,value,index,length=struct.unpack('<BBHHH',setup)
        if direction!=(kind>>7) or length!=size: return -32,b''
        if kind==0x80 and request==6 and index==0:
            desc_type,desc_index=value>>8,value&255
            data=None
            if desc_type==1 and desc_index==0: data=self.profile[:18]
            elif desc_type==2 and desc_index==0: data=self.profile[18:]
            elif desc_type==3 and desc_index==0: data=b'\x04\x03\x09\x04'
            elif desc_type==6 and desc_index==0:
                data=bytes((10,6,0,2,*self.profile[4:7],64,1,0))
            elif desc_type==7 and desc_index==0:
                other=bytearray(self.profile[18:]); other[1]=7
                other[22:24]=b'\x40\0'; other[29:31]=b'\x40\0'; data=bytes(other)
            if data is not None: return 0,data[:length]
        if kind==0 and request==9 and index==0 and length==0 and value in (0,1):
            # Reconfiguration invalidates framing; fail closed after first setup.
            if self.transferred: raise ValueError('USB reconfiguration requires a fresh session')
            self.config=value; return 0,b''
        if kind==0x80 and request==8 and value==index==0 and length==1:
            return 0,bytes((self.config,))
        if kind in (0x80,0x81,0x82) and request==0 and value==0 and length==2:
            valid=(kind==0x80 and index==0) or (kind==0x81 and index==0) or (kind==0x82 and index in (0,2,0x81))
            if valid: return 0,b'\0\0'
        if kind==0x81 and request==10 and value==index==0 and length==1: return 0,b'\0'
        if kind==1 and request==11 and value==index==length==0:
            if self.transferred: raise ValueError('USB interface reset requires a fresh session')
            return 0,b''
        # Do not pretend vendor requests or pipe recovery succeeded.
        LOG.info('Unsupported control request type=%02x request=%02x value=%04x',kind,request,value)
        return -32,b''

    async def commands(self):
        while True:
            header=await self.read_exactly(self.reader,48,'usbip-client','command-header')
            command,seq,devid,direction,ep=struct.unpack('!IIIII',header[:20])
            if devid!=0x10001 or direction not in (0,1): raise ValueError('Invalid USB device/direction')
            if command==2:
                target=struct.unpack('!I',header[20:24])[0]
                found=self.pending.pop(target,None)
                await self.reply(seq,-104 if found is not None else 0,command=4); continue
            if command!=1: raise ValueError('Unsupported USB/IP command')
            _,size,_,packets,_=struct.unpack('!Iiiii',header[20:40])
            if not 0<=size<=MAX_TRANSFER or packets not in (-1,0): raise ValueError('Invalid transfer size/type')
            if seq in self.pending: raise ValueError('Duplicate outstanding sequence')
            data=await asyncio.wait_for(self.read_exactly(self.reader,size,'usbip-client','command-body'),5) if direction==0 and size else b''
            if ep==0:
                status,result=self.control(header[40:],direction,size)
                await self.reply(seq,status,result,actual=len(result) if direction else (size if status==0 else 0))
            elif ep==2 and direction==0:
                if self.config!=1: await self.reply(seq,-32); continue
                self.transferred=True
                self.output.extend(data)
                while len(self.output)>=8:
                    if self.output[:4]!=b'ROBT': raise ValueError('Invalid ROBT envelope')
                    length=struct.unpack('<I',self.output[4:8])[0]
                    if length>MAX_TRANSFER: raise ValueError('Oversized ROBT envelope')
                    if len(self.output)<length+8: break
                    payload=bytes(self.output[8:8+length]); del self.output[:8+length]
                    if payload:
                        self.backend_writer.write(payload)
                        await asyncio.wait_for(self.backend_writer.drain(),2)
                await self.reply(seq,actual=size)
            elif ep==1 and direction==1:
                if self.config!=1: await self.reply(seq,-32); continue
                self.transferred=True
                if size==0: await self.reply(seq)
                elif len(self.pending)>=32: await self.reply(seq,-16)
                else: self.pending[seq]=size; await self.pump()
            else: await self.reply(seq,-32)

def parse_args(argv=None):
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--descriptor-profile',required=True,type=Path)
    parser.add_argument('--backend-port',type=int,default=11002,
                        help='Explicit loopback simulator transport (USB/ADB default 11002)')
    args=parser.parse_args(argv)
    if not 1 <= args.backend_port <= 65535: parser.error('Backend port must be between 1 and 65535')
    return args

async def main():
    args=parse_args()
    exporter=Exporter(load_profile(args.descriptor_profile),args.backend_port)
    server=await asyncio.start_server(exporter.handle,'127.0.0.1',3240)
    LOG.info('Experimental USB export 1-1 on loopback:3240; simulator loopback:%s; RC+ detection unverified',args.backend_port)
    try:
        async with server: await server.serve_forever()
    finally: await exporter.close()

def create_event_loop():
    # This exporter uses bounded TCP sockets only. The installed Windows Python
    # Proactor cleanup can skip close/detach after peer reset (CPython #160429).
    # SelectSelector avoids that path; our eight-client cap is below its 512 limit.
    # No global policy, driver, or machine Python installation is modified.
    return asyncio.SelectorEventLoop() if sys.platform == 'win32' else asyncio.new_event_loop()


def run():
    with asyncio.Runner(loop_factory=create_event_loop) as runner:
        runner.run(main())

if __name__=='__main__':
    logging.basicConfig(level=logging.INFO,format='%(asctime)s %(message)s')
    try: run()
    except KeyboardInterrupt: pass

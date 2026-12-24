"""Manual, single-session wireless transport for the owned Android simulator.

RC+ continues to use the existing virtual USB exporter. This program only
relays its loopback backend byte stream; it never interprets or replays commands.
"""
import argparse
import ctypes
from dataclasses import asdict, dataclass
import ipaddress
import json
import re
import select
import socket
import struct
import sys
import time
import uuid

AF_BTH = 32
BTHPROTO_RFCOMM = 3
BUFFER_LIMIT = 65536
SIMULATOR_SERVICE_UUID = '6e7b9d30-6b72-4d8a-9f14-0c2a8f5e3101'


class BluetoothAddress(ctypes.Structure):
    # ws2bth.h explicitly uses pshpack1.h, including on 64-bit Windows.
    _pack_ = 1
    _fields_ = [('family', ctypes.c_uint16), ('address', ctypes.c_uint64),
                ('service', ctypes.c_ubyte * 16), ('port', ctypes.c_uint32)]


def bluetooth_address(device, service):
    if not re.fullmatch(r'(?:[0-9a-fA-F]{2}:){5}[0-9a-fA-F]{2}', device):
        raise ValueError('Bluetooth device must be a colon-separated MAC address')
    result = BluetoothAddress()
    result.family = AF_BTH
    result.address = int(device.replace(':', ''), 16)
    result.service[:] = uuid.UUID(service).bytes_le
    result.port = 0  # Windows resolves the selected UUID with SDP.
    return result


def wait_connected(stream, timeout):
    _, writable, exceptional = select.select([], [stream], [stream], timeout)
    if not writable and not exceptional:
        raise TimeoutError('Connection deadline exceeded')
    error = stream.getsockopt(socket.SOL_SOCKET, socket.SO_ERROR)
    if error:
        raise OSError(error, 'Transport connection failed')


def connect_bluetooth(device, service, timeout):
    address = bluetooth_address(device, service)
    if sys.platform != 'win32':
        raise OSError('The RFCOMM adapter requires Windows')
    winsock = ctypes.WinDLL('Ws2_32.dll')
    winsock.connect.argtypes = [ctypes.c_size_t, ctypes.c_void_p, ctypes.c_int]
    winsock.connect.restype = ctypes.c_int
    winsock.WSAGetLastError.restype = ctypes.c_int
    stream = socket.socket(AF_BTH, socket.SOCK_STREAM, BTHPROTO_RFCOMM)
    try:
        # Require normal Windows authentication; never request an insecure link.
        stream.setsockopt(BTHPROTO_RFCOMM, -2147483647, struct.pack('<I', 1))
        stream.setblocking(False)
        result = winsock.connect(stream.fileno(), ctypes.byref(address), ctypes.sizeof(address))
        if result:
            error = winsock.WSAGetLastError()
            if error != 10035:  # WSAEWOULDBLOCK is normal for nonblocking connect.
                raise OSError(error, 'RFCOMM connection failed')
            wait_connected(stream, timeout)
        return stream
    except BaseException:
        stream.close()
        raise


def connect_wifi(host, port, timeout):
    # Numeric IPv4 avoids unbounded hostname resolution and implicit discovery.
    ipaddress.IPv4Address(host)
    stream = socket.create_connection((host, port), timeout)
    stream.setblocking(False)
    return stream


@dataclass
class Metrics:
    to_android: int = 0
    to_exporter: int = 0
    duration_seconds: float = 0
    connect_seconds: float = 0
    reason: str = 'not-started'


def relay(local, remote, stop, metrics, stall_timeout=10):
    """Bounded buffers and write-stall deadline; idle sessions are permitted.

    EOF ends both directions immediately. Unsent bytes are discarded on failure;
    they are never retried on a replacement session.
    """
    peers = (local, remote)
    pending = {local: bytearray(), remote: bytearray()}
    progress = {local: time.monotonic(), remote: time.monotonic()}
    started = time.monotonic()
    for peer in peers:
        peer.setblocking(False)
    try:
        metrics.reason = 'stopped'
        while not stop.is_set():
            readers = [peer for peer, other in ((local, remote), (remote, local))
                       if len(pending[other]) < BUFFER_LIMIT]
            writers = [peer for peer in peers if pending[peer]]
            readable, writable, errors = select.select(readers, writers, peers, .1)
            if errors:
                metrics.reason = 'socket-error'
                return
            for peer in writable:
                try:
                    count = peer.send(pending[peer])
                except BlockingIOError:
                    continue
                if not count:
                    metrics.reason = 'closed'
                    return
                del pending[peer][:count]
                progress[peer] = time.monotonic()
                if peer is remote:
                    metrics.to_android += count
                else:
                    metrics.to_exporter += count
            for peer in readable:
                other = remote if peer is local else local
                try:
                    data = peer.recv(min(16384, BUFFER_LIMIT - len(pending[other])))
                except BlockingIOError:
                    continue
                if not data:
                    metrics.reason = 'peer-eof'
                    return
                if not pending[other]:
                    progress[other] = time.monotonic()
                pending[other].extend(data)
            if any(pending[peer] and time.monotonic() - progress[peer] >= stall_timeout
                   for peer in peers):
                metrics.reason = 'write-stall'
                return
    except OSError:
        metrics.reason = 'socket-error'
        raise
    finally:
        metrics.duration_seconds = round(time.monotonic() - started, 3)


def serve_once(remote, stop, metrics, port=11003, accept_timeout=300):
    """Only loopback; never replace an existing ADB forward or runtime listener."""
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as listener:
        if sys.platform == 'win32':
            listener.setsockopt(socket.SOL_SOCKET, socket.SO_EXCLUSIVEADDRUSE, 1)
        listener.bind(('127.0.0.1', port))
        listener.listen(1)
        listener.settimeout(.2)
        print(json.dumps({'state': 'ready', 'listen': listener.getsockname(),
                          'reconnect': 'manual'}), flush=True)
        deadline = time.monotonic() + accept_timeout
        while not stop.is_set():
            if time.monotonic() >= deadline:
                metrics.reason = 'exporter-wait-timeout'
                return
            try:
                local, _ = listener.accept()
            except socket.timeout:
                continue
            listener.close()  # No second client or automatic session restart.
            with local:
                relay(local, remote, stop, metrics)
            return
        metrics.reason = 'stopped'


def parser():
    result = argparse.ArgumentParser(description=__doc__)
    result.add_argument('--transport', choices=('bluetooth', 'wifi'))
    result.add_argument('--list-devices', action='store_true')
    result.add_argument('--pair', action='store_true', help='Open Windows Bluetooth Settings')
    result.add_argument('--interactive', action='store_true', help='Choose a paired device and reconnect manually')
    result.add_argument('--device', help='Explicit paired Bluetooth MAC address')
    result.add_argument('--service-uuid', help='Android simulator RFCOMM service UUID')
    result.add_argument('--host', help='Explicit owned Android simulator IPv4 address')
    result.add_argument('--listen-port', type=int, default=11003)
    result.add_argument('--port', type=int, default=10001)
    result.add_argument('--connect-timeout', type=float, default=15)
    result.add_argument('--accept-timeout', type=float, default=300)
    return result


def run(argv=None):
    import threading
    cli = parser()
    args = cli.parse_args(argv)
    if args.pair:
        import os
        os.startfile('ms-settings:bluetooth')
        return 0
    if args.list_devices:
        print(json.dumps(paired_devices(), ensure_ascii=False))
        return 0
    if args.interactive:
        return interactive(args)
    if not args.transport:
        cli.error('Select --transport explicitly; USB remains the default outside this tool')
    if not (0 < args.connect_timeout <= 30 and 0 < args.accept_timeout <= 3600):
        cli.error('Timeouts must be positive and bounded (connect <=30, accept <=3600)')
    if not (1 <= args.port <= 65535 and 1 <= args.listen_port <= 65535):
        cli.error('Port must be between 1 and 65535')
    if args.transport == 'bluetooth':
        if not args.device or not args.service_uuid or args.host:
            cli.error('Bluetooth requires --device and --service-uuid, without --host')
    elif not args.host or args.device or args.service_uuid:
        cli.error('WiFi requires --host, without Bluetooth arguments')
    metrics = Metrics()
    try:
        print(json.dumps({'state': 'connecting', 'transport': args.transport,
                          'target': args.device if args.transport == 'bluetooth' else args.host,
                          'service_uuid': args.service_uuid, 'listen_port': args.listen_port}), flush=True)
        started = time.monotonic()
        if args.transport == 'bluetooth':
            remote = connect_bluetooth(args.device, args.service_uuid, args.connect_timeout)
        else:
            remote = connect_wifi(args.host, args.port, args.connect_timeout)
        metrics.connect_seconds = round(time.monotonic() - started, 3)
        with remote:
            serve_once(remote, threading.Event(), metrics, port=args.listen_port, accept_timeout=args.accept_timeout)
        return 0 if metrics.reason == 'peer-eof' else 1
    except KeyboardInterrupt:
        metrics.reason = 'operator-stop'
        return 130
    except (OSError, ValueError) as error:
        metrics.reason = 'failed'
        print(json.dumps({'state': 'failed', 'error': str(error)}), flush=True)
        return 1
    finally:
        print(json.dumps({'state': 'closed', **asdict(metrics)}), flush=True)



def main(argv=None):
    try:
        return run(argv)
    except KeyboardInterrupt:
        print(json.dumps({'state': 'closed', 'reason': 'operator-stop'}), flush=True)
        return 130
    except (OSError, ValueError, EOFError) as error:
        print(json.dumps({'state': 'failed', 'error': str(error)}), flush=True)
        return 1


class DeviceSearch(ctypes.Structure):
    _fields_ = [('size', ctypes.c_uint32), ('authenticated', ctypes.c_int32),
                ('remembered', ctypes.c_int32), ('unknown', ctypes.c_int32),
                ('connected', ctypes.c_int32), ('inquiry', ctypes.c_int32),
                ('timeout', ctypes.c_ubyte), ('radio', ctypes.c_void_p)]


class DeviceInfo(ctypes.Structure):
    _fields_ = [('size', ctypes.c_uint32), ('address', ctypes.c_uint64),
                ('device_class', ctypes.c_uint32), ('connected', ctypes.c_int32),
                ('remembered', ctypes.c_int32), ('authenticated', ctypes.c_int32),
                ('seen', ctypes.c_uint16 * 8), ('used', ctypes.c_uint16 * 8),
                ('name', ctypes.c_uint16 * 248)]


def paired_devices():
    if sys.platform != 'win32':
        raise OSError('Paired-device listing requires Windows')
    api = ctypes.WinDLL('bthprops.cpl', use_last_error=True)
    api.BluetoothFindFirstDevice.argtypes = [ctypes.POINTER(DeviceSearch), ctypes.POINTER(DeviceInfo)]
    api.BluetoothFindFirstDevice.restype = ctypes.c_void_p
    api.BluetoothFindNextDevice.argtypes = [ctypes.c_void_p, ctypes.POINTER(DeviceInfo)]
    api.BluetoothFindNextDevice.restype = ctypes.c_int32
    api.BluetoothFindDeviceClose.argtypes = [ctypes.c_void_p]
    api.BluetoothFindDeviceClose.restype = ctypes.c_int32
    search = DeviceSearch()
    search.size = ctypes.sizeof(search)
    search.authenticated = 1  # Paired devices only; never issue a radio inquiry.
    info = DeviceInfo()
    info.size = ctypes.sizeof(info)
    handle = api.BluetoothFindFirstDevice(ctypes.byref(search), ctypes.byref(info))
    if not handle:
        error = ctypes.get_last_error()
        if error == 259:  # ERROR_NO_MORE_ITEMS
            return []
        raise ctypes.WinError(error)
    devices = []
    try:
        while True:
            if info.authenticated:
                raw = f'{info.address:012X}'
                devices.append({'device': ':'.join(raw[i:i+2] for i in range(0, 12, 2)),
                                'name': bytes(info.name).decode('utf-16-le').split(chr(0), 1)[0]})
            if not api.BluetoothFindNextDevice(handle, ctypes.byref(info)):
                error = ctypes.get_last_error()
                if error != 259:
                    raise ctypes.WinError(error)
                break
    finally:
        api.BluetoothFindDeviceClose(handle)
    return devices


def interactive(args):
    if args.transport != 'bluetooth':
        raise ValueError('Interactive selection requires --transport bluetooth')
    devices = paired_devices()
    if not devices:
        print('No paired devices. Use --pair, pair the Android tablet, then retry.')
        return 1
    for index, device in enumerate(devices, 1):
        print(f"{index}: {device['name']} ({device['device']})")
    choice = input('Select the owned Android simulator number (q to quit): ').strip()
    if choice.lower() == 'q':
        return 0
    if not choice.isdigit() or not 1 <= int(choice) <= len(devices):
        raise ValueError('Invalid device selection')
    device = devices[int(choice) - 1]['device']
    service = args.service_uuid or SIMULATOR_SERVICE_UUID
    while True:
        result = main(['--transport', 'bluetooth', '--device', device,
                       '--service-uuid', service, '--connect-timeout', str(args.connect_timeout),
                       '--accept-timeout', str(args.accept_timeout), '--listen-port', str(args.listen_port)])
        if result == 130:
            return result
        if input('Session ended. Type reconnect to reconnect, or Enter to quit: ').strip().lower() != 'reconnect':
            return result


if __name__ == '__main__':
    raise SystemExit(main())

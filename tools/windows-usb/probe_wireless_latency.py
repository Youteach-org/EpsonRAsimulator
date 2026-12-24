"""Read-only application RTT probe for the explicitly selected Android simulator.

Run separately from RC+ and the wireless relay: the Android listener has one peer.
Only the existing 0x70/version query is sent. No commands, writes, reconnects or
fallback transports are used. RTT includes dispatch and protocol processing;
it is not radio latency and does not prove RC+ interoperability or motion safety.
"""
import argparse
import json
import select
import statistics
import struct
import time

from wireless_transport import connect_bluetooth, SIMULATOR_SERVICE_UUID


def ready(stream, deadline, writing=False):
    remaining = deadline - time.monotonic()
    if remaining <= 0:
        raise TimeoutError('Application request deadline exceeded')
    reads, writes, errors = select.select([] if writing else [stream],
                                         [stream] if writing else [], [stream], remaining)
    if errors:
        raise OSError('Transport socket error')
    if not reads and not writes:
        raise TimeoutError('Application request deadline exceeded')


def exact_read(stream, count, deadline):
    data = bytearray()
    while len(data) < count:
        ready(stream, deadline)
        try:
            chunk = stream.recv(count-len(data))
        except BlockingIOError:
            continue
        if not chunk:
            raise EOFError('EOF before complete Epson frame')
        data.extend(chunk)
    return bytes(data)


def read_frame(stream, deadline):
    header = struct.unpack('<HHIII', exact_read(stream, 16, deadline))
    if header[4] > 65536:
        raise ValueError('Epson frame length exceeds 65536 bytes')
    return header, exact_read(stream, max(4, header[4]), deadline)


def send_all(stream, data, deadline):
    pending = memoryview(data)
    while pending:
        ready(stream, deadline, writing=True)
        try:
            sent = stream.send(pending)
        except BlockingIOError:
            continue
        if sent == 0:
            raise EOFError('EOF while sending read-only query')
        pending = pending[sent:]


def measure(stream, samples=10, timeout=3):
    if not 1 <= samples <= 100 or not 0 < timeout <= 30:
        raise ValueError('Samples must be 1..100; timeout must be >0 and <=30 seconds')
    result = {'measurement': 'application_request_response_rtt', 'passed': False,
              'requested_samples': samples, 'samples_ms': [], 'failed_sample': None}
    stream.setblocking(False)
    try:
        greeting, _ = read_frame(stream, time.monotonic()+timeout)
        if greeting[0] != 0 or greeting[2:5] != (0x0f, 2, 0):
            raise ValueError('Unexpected simulator greeting')
        node = greeting[1]
        for sequence in range(1, samples+1):
            result['failed_sample'] = sequence
            query = struct.pack('<HHIII', sequence, node, 0x70, 1, 0) + bytes(4)
            deadline = time.monotonic() + timeout
            started = time.perf_counter()
            send_all(stream, query, deadline)
            response, body = read_frame(stream, deadline)
            elapsed = (time.perf_counter()-started)*1000
            if response[:4] != (sequence, node, 0x71, 0):
                raise ValueError('Unexpected response or sequence; sample rejected')
            length = response[4]
            if not 2 <= length <= 65 or body[length-1] != 0 or any(b < 32 or b > 126 for b in body[:length-1]):
                raise ValueError('Malformed version response')
            result['version'] = body[:length-1].decode('ascii')
            result['samples_ms'].append(round(elapsed, 3))
        result['passed'] = True
        result['failed_sample'] = None
    except (OSError, EOFError, ValueError) as error:
        result['error'] = str(error)
    if result['samples_ms']:
        values = result['samples_ms']
        result.update(min_ms=min(values), median_ms=statistics.median(values), max_ms=max(values))
    return result


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--device', required=True, help='Explicit owned paired Android MAC address')
    parser.add_argument('--service-uuid', default=SIMULATOR_SERVICE_UUID)
    parser.add_argument('--samples', type=int, default=10)
    parser.add_argument('--timeout', type=float, default=3)
    parser.add_argument('--connect-timeout', type=float, default=15)
    args = parser.parse_args(argv)
    if not 1 <= args.samples <= 100 or not 0 < args.timeout <= 30 or not 0 < args.connect_timeout <= 30:
        parser.error('Samples must be 1..100; timeouts must be >0 and <=30 seconds')
    try:
        started = time.monotonic()
        with connect_bluetooth(args.device, args.service_uuid, args.connect_timeout) as stream:
            connect_seconds = time.monotonic()-started
            result = measure(stream, args.samples, args.timeout)
            result['connect_seconds'] = round(connect_seconds, 3)
    except (OSError, ValueError) as error:
        result = {'measurement': 'application_request_response_rtt', 'passed': False,
                  'samples_ms': [], 'error': str(error)}
    except KeyboardInterrupt:
        print(json.dumps({'passed': False, 'error': 'operator-stop'}), flush=True)
        return 130
    print(json.dumps(result), flush=True)
    return 0 if result['passed'] else 1


if __name__ == '__main__':
    raise SystemExit(main())

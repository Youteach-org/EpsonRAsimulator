"""Offline RC+ capture analysis. tshark extracts TCP; this module validates streams.

Usage: python capture_analysis.py capture.pcapng output-dir --tshark PATH
Raw payloads/streams stay local. Share catalog.json and timeline.csv only after review.
Correlation is a candidate based on channel/opcode/order, never proof of semantics.
"""
import argparse
from collections import Counter, defaultdict
from dataclasses import dataclass
import csv
import hashlib
import json
import math
from pathlib import Path
import struct
import subprocess

MAX_PAYLOAD = 16 * 1024 * 1024


@dataclass
class Segment:
    frame: int
    time: float
    seq: int
    data: bytes


@dataclass
class Frame:
    offset: int
    a: int
    b: int
    opcode: int
    parameter: int
    declared: int
    body: bytes
    packet: int = 0
    time: float = 0.

    def encode(self):
        return struct.pack('<HHIII', self.a, self.b, self.opcode,
                           self.parameter, self.declared) + self.body

    def pose(self):
        if self.opcode != 0x229 or self.declared < 48:
            return None
        values = list(struct.unpack_from('<6d', self.body))
        return values if all(math.isfinite(v) for v in values) else None


def reassemble(segments):
    if not segments:
        return b'', []
    # Unwrap sequence numbers relative to the first observed segment.
    anchor = min(segments, key=lambda s: s.frame).seq
    ordered = sorted(segments, key=lambda s: (((s.seq-anchor+2**31) % 2**32)-2**31, s.frame))
    base = ordered[0].seq
    data = bytearray()
    origins = []
    for segment in ordered:
        start = (segment.seq-base) % 2**32
        if start > len(data):
            raise ValueError(f'TCP gap before packet {segment.frame}: {start-len(data)} bytes')
        overlap = min(len(data)-start, len(segment.data))
        if data[start:start+overlap] != segment.data[:overlap]:
            raise ValueError(f'Conflicting TCP overlap in packet {segment.frame}')
        if overlap < len(segment.data):
            origins.append((len(data), segment.frame, segment.time))
            data.extend(segment.data[overlap:])
    return bytes(data), origins


def decode_frames(data, origins=()):
    frames = []
    pos = 0
    origin = 0
    while pos < len(data):
        if len(data)-pos < 16:
            raise ValueError(f'Truncated header at {pos}')
        a, b, op, param, size = struct.unpack_from('<HHIII', data, pos)
        if size > MAX_PAYLOAD:
            raise ValueError(f'Payload length {size} exceeds local bound')
        end = pos + 16 + max(4, size)
        if end > len(data):
            raise ValueError(f'Truncated body at {pos}')
        while origin+1 < len(origins) and origins[origin+1][0] <= pos:
            origin += 1
        packet, time = origins[origin][1:] if origins else (0, 0.)
        frames.append(Frame(pos, a, b, op, param, size, data[pos+16:end], packet, time))
        pos = end
    return frames


def analyze(tsv, output, capture_hash=None):
    groups = defaultdict(list)
    for row in csv.reader(tsv, delimiter='\t'):
        if len(row) != 9:
            raise ValueError('Expected IPv4 TCP tshark fields')
        number, time, stream, src, sport, dst, dport, seq, payload = row
        groups[(stream, src, sport, dst, dport)].append(
            Segment(int(number), float(time), int(seq), bytes.fromhex(payload)))
    output.mkdir(parents=True, exist_ok=True)
    catalog = {'capture_sha256': capture_hash, 'streams': []}
    timeline = []
    for key, segments in sorted(groups.items()):
        stream, src, sport, dst, dport = key
        data, origins = reassemble(segments)
        frames = decode_frames(data, origins)
        assert b''.join(f.encode() for f in frames) == data
        basename = f'stream-{stream}-{sport}-to-{dport}'
        (output / (basename+'.bin')).write_bytes(data)
        operations = []
        for op in sorted({f.opcode for f in frames}):
            matching = [f for f in frames if f.opcode == op]
            variants = []
            for length in sorted({len(f.body) for f in matching}):
                bodies = [f.body for f in matching if len(f.body) == length]
                variable = [i for i in range(length) if any(b[i] != bodies[0][i] for b in bodies[1:])]
                variants.append({'wire_body_size': length, 'count': len(bodies),
                                 'variable_offsets': variable})
            operations.append({'opcode': f'0x{op:04X}', 'count': len(matching),
                               'fields_a': sorted({f.a for f in matching}),
                               'fields_b': sorted({f.b for f in matching}),
                               'declared_lengths': dict(sorted(Counter(f.declared for f in matching).items())),
                               'body_variation': variants,
                               'mean_rate_hz': ((len(matching)-1)/(matching[-1].time-matching[0].time)
                                                if len(matching)>1 and matching[-1].time>matching[0].time else None)})
        catalog['streams'].append({'flow': key, 'payload_segments': len(segments),
                                  'bytes': len(data), 'sha256': hashlib.sha256(data).hexdigest(),
                                  'frames': len(frames), 'operations': operations,
                                  'poses': [f.pose() for f in frames if f.pose() is not None]})
        for f in frames:
            timeline.append({'packet': f.packet, 'time': f.time, 'stream': stream,
                             'source_port': sport, 'offset': f.offset, 'field_a': f.a,
                             'field_b': f.b, 'opcode': f'0x{f.opcode:04X}',
                             'parameter': f.parameter, 'declared_length': f.declared})
    timeline.sort(key=lambda row: (row['packet'], row['offset']))
    # Only suggest opcode+1 pairs on matching A within the same stream.
    # Generic replies, notifications and concurrent traffic need manual confirmation.
    pending = defaultdict(list)
    pairs = Counter()
    unmatched = Counter()
    for row in timeline:
        op = int(row['opcode'], 16)
        key = (row['stream'], row['field_a'], op)
        if row['source_port'] != '10001':
            pending[(row['stream'], row['field_a'], op+1)].append(row)
        elif pending[key] and 0 <= row['time']-pending[key][0]['time'] <= 2:
            request = pending[key].pop(0)
            pairs[(request['opcode'], row['opcode'])] += 1
        else:
            unmatched[row['opcode']] += 1
    catalog['candidate_pairs_not_semantic_proof'] = [
        {'request': a, 'response': b, 'count': count} for (a,b),count in sorted(pairs.items())]
    catalog['unpaired_server_frames_not_proven_unsolicited'] = dict(sorted(unmatched.items()))
    (output/'catalog.json').write_text(json.dumps(catalog, indent=2)+'\n', encoding='utf-8')
    if timeline:
        with (output/'timeline.csv').open('w', newline='', encoding='utf-8') as file:
            writer = csv.DictWriter(file, fieldnames=list(timeline[0]))
            writer.writeheader(); writer.writerows(timeline)
    return catalog


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('capture', type=Path)
    parser.add_argument('output', type=Path)
    parser.add_argument('--tshark', default='tshark')
    args = parser.parse_args()
    fields = ['frame.number', 'frame.time_epoch', 'tcp.stream', 'ip.src', 'tcp.srcport',
              'ip.dst', 'tcp.dstport', 'tcp.seq_raw', 'tcp.payload']
    command = [args.tshark, '-r', str(args.capture), '-Y', 'tcp.len > 0 && ip', '-T', 'fields']
    for field in fields: command.extend(['-e', field])
    result = subprocess.run(command, check=True, capture_output=True, text=True)
    report = analyze(result.stdout.splitlines(), args.output,
                     hashlib.sha256(args.capture.read_bytes()).hexdigest())
    for stream in report['streams']:
        print(stream['flow'], stream['frames'], 'frames;', stream['bytes'], 'bytes; exact roundtrip PASS')


if __name__ == '__main__': main()

"""Offline analysis of Epson controller configuration exchanges.
Input: timeline.csv from capture_analysis.py; optional original stream binaries.
No sockets, no controller writes, no packet replay. Output is metadata by default.
"""
import argparse
import csv
import json
from pathlib import Path
import struct

PAIRS = {0x70: 0x71, 0x73: 0x74, 0x78: 0x79, 0x1F4: 0x1F5,
         0xFB: 0xFC, 0xA8: 0x65}


def read_rows(path):
    with path.open(newline='', encoding='utf-8-sig') as f:
        rows = list(csv.DictReader(f))
    for r in rows:
        for k in ('packet', 'offset', 'field_a', 'parameter', 'declared_length'):
            r[k] = int(r[k])
        r['time'] = float(r['time'])
        r['opcode'] = int(r['opcode'], 16)
    return sorted(rows, key=lambda r: (r['packet'], r['offset']))


def wire_body(row, root, peer):
    source = row['source_port']
    if not all(str(v).isascii() and str(v).isdigit() for v in (row['stream'], source, peer)):
        raise ValueError('Invalid stream or port')
    target = peer if source == '10001' else '10001'
    path = root / f"stream-{row['stream']}-{source}-to-{target}.bin"
    with path.open('rb') as f:
        f.seek(row['offset'])
        header = f.read(16)
        if len(header) != 16:
            raise ValueError('Truncated stream header')
        a, b, op, param, size = struct.unpack('<HHIII', header)
        if (a, b, op, param, size) != (row['field_a'], int(row['field_b']), row['opcode'], row['parameter'], row['declared_length']):
            raise ValueError('Timeline and stream header disagree')
        if size > 16 * 1024 * 1024:
            raise ValueError('Payload exceeds local bound')
        body = f.read(max(4, size))
        if len(body) != max(4, size):
            raise ValueError('Truncated stream body')
    return body


def analyze(rows, root=None, include_body=False, timeout=2.0):
    if include_body and root is None:
        raise ValueError('--include-body requires --streams')
    peers = {}
    for r in rows:
        if r['source_port'] != '10001':
            peers.setdefault(r['stream'], set()).add(r['source_port'])
    pending, exchanges, unresolved, bootstrap = [], [], [], []
    first_bootstrap = {}
    def body_for(r):
        peer, = peers[r['stream']]
        return wire_body(r, root, peer)
    def meta(r):
        result = {k: r[k] for k in ('packet', 'stream', 'field_a', 'parameter', 'declared_length')}
        result['opcode'] = f"0x{r['opcode']:04X}"
        if include_body:
            result['wire_body_hex'] = body_for(r).hex()
        return result
    for r in rows:
        expired = [p for p in pending if r['time'] - p['time'] > timeout]
        for p in expired:
            pending.remove(p)
            unresolved.append({'request': meta(p), 'reason': 'timeout'})
        op = r['opcode']
        if r['source_port'] != '10001':
            if op in PAIRS:
                pending.append(r)
                if op == 0xA8 and r['stream'] not in first_bootstrap:
                    first_bootstrap[r['stream']] = r
            continue
        candidates = [p for p in pending if p['stream'] == r['stream'] and p['field_a'] == r['field_a'] and 0 <= r['time']-p['time'] <= timeout and (PAIRS[p['opcode']] == op or op == 0x66)]
        # Generic replies can identify the original opcode in the minimum body.
        # A zero body is not sufficient to correlate a generic reply.
        if root is not None and op in (0x65, 0x66) and r['declared_length'] == 0:
            original, = struct.unpack('<I', body_for(r))
            candidates = [p for p in candidates if original != 0 and p['opcode'] == original]
        if len(candidates) == 1:
            p = candidates[0]
            pending.remove(p)
            exchanges.append({'request': meta(p), 'response': meta(r),
                              'classification': 'generic_candidate' if op in (0x65, 0x66) else 'opcode_channel_candidate'})
        elif len(candidates) > 1:
            for p in candidates:
                pending.remove(p)
                unresolved.append({'request': meta(p), 'reason': 'ambiguous_response', 'response_packet': r['packet']})
        elif op in (0x65, 0x66) or op in PAIRS.values():
            unresolved.append({'response': meta(r), 'reason': 'no_matching_request'})
        if (op == 0x0F and r['stream'] not in first_bootstrap) or (op not in (0x65, 0x66) and any(p is first_bootstrap.get(r['stream']) for p in pending)):
            bootstrap.append(meta(r))
    unresolved.extend({'request': meta(p), 'reason': 'end_of_capture'} for p in pending)
    return {'warning': 'Candidate correlations only; no response semantics or RC+ compatibility proven.',
            'exchanges': exchanges, 'unresolved': unresolved, 'bootstrap_frames': bootstrap}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('timeline', type=Path)
    parser.add_argument('--streams', type=Path)
    parser.add_argument('--include-body', action='store_true', help='PRIVATE output: may contain project data; never commit without review')
    args = parser.parse_args()
    print(json.dumps(analyze(read_rows(args.timeline), args.streams, args.include_body), indent=2))


if __name__ == '__main__':
    main()

import tempfile
import unittest
from pathlib import Path
import struct
from configuration_analysis import analyze, wire_body


def row(packet, op, server=False, a=1, t=None, param=0, size=0, offset=0):
    return dict(packet=packet, opcode=op, source_port='10001' if server else '55774',
                stream='0', field_a=a, field_b='12', parameter=param,
                declared_length=size, time=packet/100 if t is None else t, offset=offset)


class ConfigurationTests(unittest.TestCase):
    def test_bootstrap_events_and_generic_candidate(self):
        r = analyze([row(1, 0x0F, True, a=0), row(2, 0xA8), row(3, 0x2F8, True, a=0), row(4, 0x65, True)])
        self.assertEqual(['0x000F','0x02F8'], [f['opcode'] for f in r['bootstrap_frames']])
        self.assertEqual('generic_candidate', r['exchanges'][0]['classification'])
        self.assertFalse(r['unresolved'])

    def test_wrong_channel_and_expired_requests(self):
        r = analyze([row(1, 0x70), row(2, 0x71, True, a=2), row(3, 0x70, t=4), row(4, 0x71, True, t=4.1)])
        self.assertEqual(3, r['exchanges'][0]['request']['packet'])
        self.assertEqual({'timeout','no_matching_request'}, {u['reason'] for u in r['unresolved']})

    def test_ambiguous_requests_are_not_guessed(self):
        r = analyze([row(1, 0x70), row(2, 0x70), row(3, 0x71, True)])
        self.assertFalse(r['exchanges'])
        self.assertEqual(2, len(r['unresolved']))
        self.assertTrue(all(u['reason']=='ambiguous_response' for u in r['unresolved']))

    def test_error_is_not_success(self):
        r = analyze([row(1, 0x73), row(2, 0x66, True, param=4660)])
        self.assertEqual('generic_candidate', r['exchanges'][0]['classification'])
        self.assertEqual(4660, r['exchanges'][0]['response']['parameter'])

    def test_later_a8_traffic_not_bootstrap(self):
        r = analyze([row(1, 0xA8), row(2, 0x2F8, True, a=0), row(3, 0x65, True),
                     row(4, 0xA8), row(5, 0x323, True), row(6, 0x65, True)])
        self.assertEqual(['0x02F8'], [f['opcode'] for f in r['bootstrap_frames']])

    def test_generic_body_must_match_original_opcode(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            p = root / 'stream-0-10001-to-55774.bin'
            reply = row(2, 0x65, True)
            for original, expected in [(0xA8, 1), (0x123, 0), (0, 0)]:
                p.write_bytes(struct.pack('<HHIIII', 1, 12, 0x65, 0, 0, original))
                r = analyze([row(1, 0xA8), reply], root=root)
                self.assertEqual(expected, len(r['exchanges']))

    def test_private_body_explicit_and_header_checked(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            p = root / 'stream-0-10001-to-55774.bin'
            r = row(2, 0x71, True, size=1)
            p.write_bytes(struct.pack('<HHIII',1,12,0x71,0,1)+b'Xabc')
            self.assertEqual(b'Xabc', wire_body(r, root, '55774'))
            with self.assertRaises(ValueError): wire_body(dict(r, parameter=9), root, '55774')
            self.assertNotIn('wire_body_hex', analyze([r])['unresolved'][0]['response'])
            with self.assertRaises(ValueError): analyze([r], include_body=True)


if __name__ == '__main__': unittest.main()

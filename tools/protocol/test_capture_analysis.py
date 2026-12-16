import struct
import unittest
from capture_analysis import Segment, reassemble, decode_frames


def packet(op=0x70, body=b'ABCD', declared=0):
    return struct.pack('<HHIII', 1, 123, op, 0, declared) + body


class CaptureTests(unittest.TestCase):
    def test_out_of_order_retransmission_and_overlap(self):
        data = packet() + packet(0x78)
        segments = [Segment(2, 2., 107, data[7:]), Segment(1, 1., 100, data[:12]),
                    Segment(3, 3., 100, data[:12])]
        stream, origins = reassemble(segments)
        self.assertEqual(data, stream)
        self.assertEqual(2, len(decode_frames(stream, origins)))

    def test_gap_and_conflicting_retransmission_rejected(self):
        for parts in [[Segment(1, 1., 100, b'ab'), Segment(2, 2., 103, b'd')],
                      [Segment(1, 1., 100, b'ab'), Segment(2, 2., 101, b'X')]]:
            with self.assertRaises(ValueError): reassemble(parts)

    def test_zero_length_keeps_four_bytes(self):
        frames = decode_frames(packet())
        self.assertEqual(b'ABCD', frames[0].body)
        self.assertEqual(packet(), frames[0].encode())

    def test_short_and_oversized_lengths_fail(self):
        for raw in [packet()[:-1], packet()[:15], packet(declared=0xffffffff), packet(declared=8)]:
            with self.assertRaises(ValueError): decode_frames(raw)

    def test_pose_reads_only_matching_full_response(self):
        body = struct.pack('<6d', 0., 415., 570., 0., -90., -90.) + bytes(104)
        frame = decode_frames(packet(0x229, body, 152))[0]
        self.assertEqual([0., 415., 570., 0., -90., -90.], frame.pose())
        self.assertIsNone(decode_frames(packet())[0].pose())


if __name__ == '__main__': unittest.main()

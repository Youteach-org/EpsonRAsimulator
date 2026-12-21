"""Recovery policy with external ADB/USB-IP commands replaced at their boundary."""
from pathlib import Path
import subprocess
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from recover_android_usb import recover


class RecoveryTests(unittest.TestCase):
    def runner(self, responses):
        def run(args):
            self.assertTrue(responses, f'Unexpected command: {args}')
            expected, code, output = responses.pop(0)
            self.assertEqual(args, expected)
            return subprocess.CompletedProcess(args, code, output, '')
        return run

    def test_online_missing_forward_and_import_are_restored(self):
        responses = [
            (['adb','devices'],0,'List of devices attached\nLAB device\n'),
            (['adb','forward','--list'],0,''),
            (['adb','-s','LAB','forward','--no-rebind','tcp:11002','tcp:10001'],0,'11002'),
            (['usbip','port'],0,''),
            (['usbip','attach','--remote','127.0.0.1','--bus-id','1-1','--once'],0,'attached'),
            (['usbip','port'],0,'Port 01: device in use\n -> usbip://127.0.0.1:3240/1-1\n'),
        ]
        self.assertEqual(recover('adb','usbip','LAB',self.runner(responses)), 'transport-ready')
        self.assertFalse(responses)

    def test_healthy_transport_is_not_rebound_or_reimported(self):
        responses = [
            (['adb','devices'],0,'List of devices attached\nLAB device\n'),
            (['adb','forward','--list'],0,'LAB tcp:11002 tcp:10001\n'),
            (['usbip','port'],0,' -> usbip://127.0.0.1:3240/1-1\n'),
        ]
        self.assertEqual(recover('adb','usbip','LAB',self.runner(responses)), 'transport-ready')
        self.assertFalse(responses)

    def test_missing_offline_and_unauthorized_do_not_trigger_mutations(self):
        for state, expected in [('', 'device-missing'),('offline','device-offline'),('unauthorized','device-unauthorized')]:
            with self.subTest(state=state):
                responses=[(['adb','devices'],0,'List of devices attached\nOTHER device\n'+(f'LAB {state}\n' if state else ''))]
                self.assertEqual(recover('adb','usbip','LAB',self.runner(responses)),expected)

    def test_conflicting_forward_is_not_overwritten(self):
        for line in ['OTHER tcp:11002 tcp:10001','LAB tcp:11002 tcp:9999']:
            responses=[(['adb','devices'],0,'LAB device'),(['adb','forward','--list'],0,line)]
            self.assertEqual(recover('adb','usbip','LAB',self.runner(responses)),'forward-conflict')

    def test_forward_race_fails_without_import(self):
        responses=[(['adb','devices'],0,'LAB device'),(['adb','forward','--list'],0,''),
                   (['adb','-s','LAB','forward','--no-rebind','tcp:11002','tcp:10001'],1,'')]
        self.assertEqual(recover('adb','usbip','LAB',self.runner(responses)),'forward-unavailable')

    def test_failed_queries_are_not_treated_as_absence(self):
        responses=[(['adb','devices'],1,'')]
        self.assertEqual(recover('adb','usbip','LAB',self.runner(responses)),'adb-query-failed')
        responses=[(['adb','devices'],0,'LAB device'),(['adb','forward','--list'],1,'')]
        self.assertEqual(recover('adb','usbip','LAB',self.runner(responses)),'forward-query-failed')
        responses=[(['adb','devices'],0,'LAB device'),(['adb','forward','--list'],0,'LAB tcp:11002 tcp:10001'),(['usbip','port'],1,'')]
        self.assertEqual(recover('adb','usbip','LAB',self.runner(responses)),'usb-query-failed')

    def test_attach_success_without_visible_device_is_not_ready(self):
        responses=[(['adb','devices'],0,'LAB device'),(['adb','forward','--list'],0,'LAB tcp:11002 tcp:10001'),
                   (['usbip','port'],0,''),(['usbip','attach','--remote','127.0.0.1','--bus-id','1-1','--once'],0,'attached'),
                   (['usbip','port'],0,'')]
        self.assertEqual(recover('adb','usbip','LAB',self.runner(responses)),'usb-import-unavailable')

    def test_timeout_is_bounded_and_reported(self):
        def run(args):
            raise subprocess.TimeoutExpired(args,6)
        self.assertEqual(recover('adb','usbip','LAB',run),'command-timeout')


if __name__ == '__main__':
    unittest.main()

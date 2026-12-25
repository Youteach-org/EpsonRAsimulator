"""Recovery policy with external ADB/USB-IP commands replaced at their boundary."""
from pathlib import Path
import subprocess
import sys
import unittest
from unittest.mock import patch
import os
import ctypes
import tempfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from recover_android_usb import recover, recovery_runner, main, windows_profile_error


class RecoveryTests(unittest.TestCase):
    def setUp(self):
        # No test may open the real ADB listener or launch a daemon.
        server = patch('recover_android_usb.adb_server_present', return_value=True)
        server.start()
        self.addCleanup(server.stop)

    def test_invalid_windows_profile_without_server_never_starts_adb(self):
        with patch('recover_android_usb.adb_server_present', return_value=False), patch(
                'recover_android_usb.windows_profile_error', return_value='Windows profile unavailable'), patch(
                'recover_android_usb.subprocess.run') as child:
            result = recover('adb', 'usbip', 'LAB', recovery_runner('adb', 'native'))
            self.assertEqual('adb-profile-unavailable', result)
            child.assert_not_called()

    def test_existing_server_is_usable_even_when_profile_lookup_would_fail(self):
        with patch('recover_android_usb.adb_server_present', return_value=True), patch(
                'recover_android_usb.windows_profile_error') as profile, patch(
                'recover_android_usb.subprocess.run', return_value=subprocess.CompletedProcess(
                    ['adb', 'devices'], 0, 'List of devices attached\n', '')) as child:
            self.assertEqual('device-missing', recover('adb', 'usbip', 'LAB', recovery_runner('adb', 'native')))
            profile.assert_not_called()
            child.assert_called_once()

    def test_valid_profile_allows_absent_server_startup_without_identity_overrides(self):
        with patch('recover_android_usb.adb_server_present', return_value=False), patch(
                'recover_android_usb.windows_profile_error', return_value=None), patch(
                'recover_android_usb.subprocess.run') as child:
            recovery_runner('adb', 'native')(['adb', 'devices'])
            environment = child.call_args.kwargs['env']
            for key in ('USERPROFILE', 'HOME', 'ADB_VENDOR_KEYS', 'ANDROID_USER_HOME'):
                self.assertEqual(os.environ.get(key), environment.get(key))

    @unittest.skipUnless(os.name == 'nt', 'Windows profile API')
    def test_failed_profile_api_does_not_fall_back_to_environment(self):
        with patch.object(ctypes.windll.shell32, 'SHGetFolderPathW', return_value=-2147024894):
            self.assertIn('0x80070002', windows_profile_error())

    @unittest.skipUnless(os.name == 'nt', 'Windows profile API')
    def test_profile_must_be_existing_and_match_expected_user(self):
        with tempfile.TemporaryDirectory() as directory:
            def lookup(window, folder, token, flags, buffer):
                buffer.value = directory
                return 0
            with patch.object(ctypes.windll.shell32, 'SHGetFolderPathW', side_effect=lookup):
                with patch.dict(os.environ, {'USERPROFILE': directory}):
                    self.assertIsNone(windows_profile_error())
                with patch.dict(os.environ, {'USERPROFILE': directory + '-other'}):
                    self.assertIn('does not match', windows_profile_error())


    def test_absent_daemon_query_receives_explicit_native_startup_policy(self):
        calls = []
        def fake_subprocess(args, **kwargs):
            calls.append((args, kwargs))
            # Models adb devices starting an absent server from its child env.
            self.assertEqual(kwargs['env']['ADB_USB_LEGACY'], '1')
            self.assertEqual(kwargs['env']['ADB_LIBUSB'], '0')
            return subprocess.CompletedProcess(args, 0, 'List of devices attached\n', '')
        with patch.dict(os.environ, {'ADB_USB_LEGACY': '0', 'ADB_LIBUSB': '1'}):
            with patch('recover_android_usb.subprocess.run', side_effect=fake_subprocess):
                self.assertEqual(recover('adb', 'usbip', 'LAB', recovery_runner('adb', 'native')), 'device-missing')
            self.assertEqual(os.environ['ADB_USB_LEGACY'], '0')
            self.assertEqual(os.environ['ADB_LIBUSB'], '1')
        self.assertEqual(len(calls), 1)

    def test_platform_default_is_explicit_and_usbip_environment_is_untouched(self):
        with patch.dict(os.environ, {'ADB_USB_LEGACY': '1', 'ADB_LIBUSB': '0'}):
            run = recovery_runner('adb', 'platform-default')
            with patch('recover_android_usb.subprocess.run') as child:
                run(['adb', 'devices'])
                self.assertNotIn('ADB_USB_LEGACY', child.call_args.kwargs['env'])
                self.assertNotIn('ADB_LIBUSB', child.call_args.kwargs['env'])
                run(['usbip', 'port'])
                self.assertNotIn('env', child.call_args.kwargs)
        with self.assertRaises(ValueError):
            recovery_runner('adb', None)

    def test_missing_cli_backend_fails_before_any_subprocess(self):
        with patch.object(sys, 'argv', ['recover_android_usb.py', '--adb', 'adb', '--usbip', 'usbip', '--serial', 'LAB']):
            with patch('recover_android_usb.subprocess.run') as child:
                with self.assertRaises(SystemExit) as failure:
                    main()
                self.assertEqual(failure.exception.code, 2)
                child.assert_not_called()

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
            (['adb','-s','LAB','shell','ss','-ltn'],0,'LISTEN 0 50 *:10001 *:*'),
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
            (['adb','-s','LAB','shell','ss','-ltn'],0,'LISTEN 0 50 *:10001 *:*'),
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
        responses=[(['adb','devices'],0,'LAB device'),(['adb','forward','--list'],0,'LAB tcp:11002 tcp:10001'),(['adb','-s','LAB','shell','ss','-ltn'],0,'LISTEN 0 50 *:10001 *:*'),
            (['usbip','port'],1,'')]
        self.assertEqual(recover('adb','usbip','LAB',self.runner(responses)),'usb-query-failed')

    def test_attach_success_without_visible_device_is_not_ready(self):
        responses=[(['adb','devices'],0,'LAB device'),(['adb','forward','--list'],0,'LAB tcp:11002 tcp:10001'),
                   (['adb','-s','LAB','shell','ss','-ltn'],0,'LISTEN 0 50 *:10001 *:*'),
            (['usbip','port'],0,''),(['usbip','attach','--remote','127.0.0.1','--bus-id','1-1','--once'],0,'attached'),
            (['usbip','port'],0,'')]
        self.assertEqual(recover('adb','usbip','LAB',self.runner(responses)),'usb-import-unavailable')

    def test_absent_or_unverifiable_android_listener_never_imports(self):
        for code, output, expected in [
            (0, 'State Recv-Q Send-Q Local Address:Port Peer Address:Port\n', 'android-listener-unavailable'),
            (0, 'LISTEN 0 50 *:100010 *:*\n', 'android-listener-unavailable'),
            (0, 'ESTAB 0 0 127.0.0.1:10001 *:*\n', 'android-listener-unavailable'),
            (1, '', 'android-listener-query-failed'),
        ]:
            with self.subTest(output=output, code=code):
                responses = [(['adb','devices'],0,'LAB device'),
                             (['adb','forward','--list'],0,'LAB tcp:11002 tcp:10001'),
                             (['adb','-s','LAB','shell','ss','-ltn'],code,output)]
                self.assertEqual(recover('adb','usbip','LAB',self.runner(responses)), expected)
                self.assertFalse(responses)

    def test_watch_failure_backoff_is_capped_and_resets_after_health(self):
        executable = str(Path(__file__).resolve())
        states = ['android-listener-unavailable'] * 7 + ['transport-ready', 'usb-import-unavailable']
        sleeps = []
        def sleep(seconds):
            sleeps.append(seconds)
            if len(sleeps) == len(states):
                raise KeyboardInterrupt
        with patch.object(sys, 'argv', ['recover_android_usb.py', '--adb', executable,
                          '--usbip', executable, '--serial', 'LAB', '--adb-backend', 'native', '--watch']):
            with patch('recover_android_usb.recover', side_effect=states), patch('recover_android_usb.time.sleep', side_effect=sleep):
                self.assertEqual(main(), 0)
        self.assertEqual(sleeps, [3, 6, 12, 24, 30, 30, 30, 3, 3])

    def test_timeout_is_bounded_and_reported(self):
        def run(args):
            raise subprocess.TimeoutExpired(args,6)
        self.assertEqual(recover('adb','usbip','LAB',run),'command-timeout')


if __name__ == '__main__':
    unittest.main()

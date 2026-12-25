"""A recovered connection must not be reported as an uninterrupted session."""
from pathlib import Path
import sys
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from check_android_usb_session import parse_power, parse_ports, validate
import check_android_usb_session as soak


class SessionSoakTests(unittest.TestCase):
    def test_observer_does_not_launch_adb_when_server_is_absent(self):
        with patch.object(soak, 'adb_server_present', return_value=False), patch.object(soak, 'run_command') as child:
            with self.assertRaisesRegex(ValueError, '^adb-server-missing$'):
                soak.observation_runner('adb')(['adb', 'devices'])
            child.assert_not_called()

    def test_observer_rechecks_before_each_adb_command(self):
        with patch.object(soak, 'adb_server_present', side_effect=[True, False]), patch.object(soak, 'run_command', return_value='ok') as child:
            run = soak.observation_runner('adb')
            self.assertEqual(run(['adb', 'devices']), 'ok')
            with self.assertRaisesRegex(ValueError, '^adb-server-missing$'):
                run(['adb', 'shell', 'dumpsys', 'power'])
            child.assert_called_once_with(['adb', 'devices'])

    def test_non_adb_observation_does_not_probe_server(self):
        with patch.object(soak, 'adb_server_present') as probe, patch.object(soak, 'run_command', return_value='ok'):
            self.assertEqual(soak.observation_runner('adb')(['powershell.exe', '-Command', 'read-only']), 'ok')
            probe.assert_not_called()

    def test_android_power_group_format_is_used(self):
        power='mWakefulness=Awake\nmLastUserActivityTime(excludingAttention)=123\n lastUserActivityTime=123 (456 ms ago)\n'
        self.assertEqual(parse_power(power), {'awake':'Awake','activity':123,'idleMs':456})

    def test_unknown_power_format_fails_instead_of_claiming_awake(self):
        with self.assertRaises(ValueError):
            parse_power('unavailable')

    def test_single_and_array_powershell_json_are_normalized(self):
        self.assertEqual(parse_ports('54321\n'),[54321])
        self.assertEqual(parse_ports('[54321,54322]'),[54321,54322])
        self.assertEqual(parse_ports(''),[])
        self.assertEqual(parse_ports('null'),[])

    def test_bad_connection_data_is_not_treated_as_an_empty_connection_list(self):
        for text in ('Access denied','{}','[true]','[0]','[65536]','["54321"]'):
            with self.subTest(text=text), self.assertRaises(ValueError):
                parse_ports(text)

    def baseline(self):
        return {'device':'device','awake':'Awake','activity':123,'idleMs':1000,'backendPorts':[54321]}

    def test_unchanged_session_accepts_increasing_idle_time(self):
        before=self.baseline()
        after={**before,'idleMs':610000}
        self.assertIsNone(validate(after,before))

    def test_new_backend_port_is_a_session_interruption(self):
        before=self.baseline()
        self.assertEqual(validate({**before,'backendPorts':[54322]},before),'backend-session-changed')

    def test_camera_touch_does_not_interrupt_connection(self):
        before=self.baseline()
        self.assertIsNone(validate({**before,'activity':124,'idleMs':0},before))

    def test_each_layer_can_fail_independently(self):
        before=self.baseline()
        for change,expected in [({'device':'offline'},'adb-unavailable'),
                                ({'awake':'Asleep'},'android-not-awake'),
                                ({'backendPorts':[]},'backend-session-missing-or-ambiguous'),
                                ({'backendPorts':[54321,54322]},'backend-session-missing-or-ambiguous')]:
            with self.subTest(change=change):
                self.assertEqual(validate({**before,**change},before),expected)

    def test_first_sample_must_already_have_a_single_live_session(self):
        self.assertEqual(validate({**self.baseline(),'backendPorts':[]},None),'backend-session-missing-or-ambiguous')


if __name__ == '__main__':
    unittest.main()

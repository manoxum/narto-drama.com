import os
import subprocess
import unittest
from unittest.mock import Mock, patch

from wifi import connect_wifi


class WifiTest(unittest.TestCase):
    def setUp(self):
        self.environment = patch.dict(os.environ, {}, clear=True)
        self.environment.start()
        self.addCleanup(self.environment.stop)
        self.sleep = patch('wifi.time.sleep')
        self.sleep.start()
        self.addCleanup(self.sleep.stop)
        self.device = Mock()
        self.device.identity.return_value = 'hardware'
        self.device.adb.return_value = '30: wlan0 inet 192.168.1.2/24 brd 192.168.1.255'
        self.device.ready.return_value = True

    def test_usb_switch_verifies_and_saves_wifi(self):
        self.assertEqual(connect_wifi(self.device, 'usb'), '192.168.1.2:5555')
        self.device.adb.assert_any_call('tcpip', '5555', serial='usb')
        self.device.adb.assert_any_call('connect', '192.168.1.2:5555', timeout=5)
        self.device.identity.assert_any_call('192.168.1.2:5555')
        self.device.remember.assert_called_once_with('192.168.1.2:5555', 'hardware')

    def test_existing_wifi_or_tls_transport_needs_no_restart(self):
        for serial in ('192.168.1.2:41563', 'adb-hardware-random._adb-tls-connect._tcp'):
            with self.subTest(serial=serial):
                self.assertEqual(connect_wifi(self.device, serial), serial)
                self.device.adb.assert_not_called()

    def test_configurable_port(self):
        os.environ['ADB_WIFI_PORT'] = '5556'
        self.assertEqual(connect_wifi(self.device, 'usb'), '192.168.1.2:5556')
        self.device.adb.assert_any_call('tcpip', '5556', serial='usb')

    def test_empty_exported_port_uses_default(self):
        os.environ['ADB_WIFI_PORT'] = ''
        self.assertEqual(connect_wifi(self.device, 'usb'), '192.168.1.2:5555')

    def test_missing_wifi_bad_port_and_emulator_do_not_change_transport(self):
        for address, port, serial in (('', '5555', 'usb'), ('inet 127.0.0.1/8', '5555', 'usb'),
                                      ('inet 192.168.1.2/24', '65536', 'usb'),
                                      ('inet 192.168.1.2/24', 'abc', 'usb'), ('', '5555', 'emulator-5554')):
            with self.subTest(address=address, port=port, serial=serial):
                self.device.adb.reset_mock()
                self.device.adb.return_value = address
                os.environ['ADB_WIFI_PORT'] = port
                with self.assertRaises(RuntimeError):
                    connect_wifi(self.device, serial)
                self.device.remember.assert_not_called()
                self.assertFalse(any(call.args[0] == 'tcpip' for call in self.device.adb.call_args_list))

    def test_connection_delays_are_retried(self):
        self.device.ready.side_effect = [False, False, True]
        self.assertEqual(connect_wifi(self.device, 'usb'), '192.168.1.2:5555')

    def test_connect_failure_timeout_or_offline_is_bounded_and_preserves_preference(self):
        for failure in (RuntimeError('unreachable'), subprocess.TimeoutExpired('adb', 5), None):
            with self.subTest(failure=failure):
                self.device.adb.side_effect = lambda *args, **kw: self.connect_result(args, failure)
                self.device.ready.return_value = False
                with self.assertRaisesRegex(RuntimeError, 'não ficou disponível'):
                    connect_wifi(self.device, 'usb')
                self.device.remember.assert_not_called()

    @staticmethod
    def connect_result(args, failure):
        if args[0] == 'connect' and failure:
            raise failure
        return 'inet 192.168.1.2/24'

    def test_identity_mismatch_never_saves_preference(self):
        self.device.identity.side_effect = ['hardware', 'other']
        with self.assertRaisesRegex(RuntimeError, 'identidade'):
            connect_wifi(self.device, 'usb')
        self.device.remember.assert_not_called()

    def test_tcpip_failure_does_not_attempt_connection_or_save(self):
        self.device.adb.side_effect = ['inet 192.168.1.2/24', RuntimeError('tcpip refused')]
        with self.assertRaisesRegex(RuntimeError, 'refused'):
            connect_wifi(self.device, 'usb')
        self.device.remember.assert_not_called()


if __name__ == '__main__':
    unittest.main()

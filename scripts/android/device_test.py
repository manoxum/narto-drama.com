import json
import os
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from device import Device


class DeviceTest(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.device = Device(Path(self.directory.name) / 'device.json')
        self.environment = patch.dict(os.environ, {}, clear=True)
        self.environment.start()
        self.addCleanup(self.environment.stop)

    def listing(self, rows):
        return patch.object(self.device, 'adb', return_value='List of devices attached\n' + rows)

    def test_only_authorized_device_selected(self):
        with self.listing('usb1 device model:Phone\nusb2 unauthorized\nusb3 offline'):
            self.assertEqual(self.device.select(), 'usb1')

    def test_zero_or_multiple_devices_fail_with_selection_hint(self):
        for rows in ('', 'usb1 unauthorized', 'usb1 offline', 'usb1 device\nusb2 device'):
            with self.subTest(rows=rows), self.listing(rows):
                with self.assertRaisesRegex(RuntimeError, 'ADB_SERIAL'):
                    self.device.select()

    def test_explicit_serial_beats_saved_and_android_serial(self):
        self.device.remember('192.168.1.2:5555', 'hardware')
        os.environ.update(ADB_SERIAL='usb2', ANDROID_SERIAL='usb1')
        with self.listing('usb1 device\nusb2 device'):
            self.assertEqual(self.device.select(), 'usb2')

    def test_standard_android_serial_supported(self):
        os.environ['ANDROID_SERIAL'] = 'usb2'
        with self.listing('usb1 device\nusb2 device'):
            self.assertEqual(self.device.select(), 'usb2')

    def test_explicit_missing_or_unauthorized_never_falls_back(self):
        os.environ['ADB_SERIAL'] = 'usb2'
        with self.listing('usb1 device\nusb2 unauthorized'):
            with self.assertRaisesRegex(RuntimeError, 'indisponível'):
                self.device.select()

    def test_wifi_preference_survives_new_invocation_and_usb_duplicate(self):
        self.device.remember('192.168.1.2:5555', 'hardware')
        fresh = Device(self.device.state)
        with patch.object(fresh, 'devices', return_value=[['usb', 'device'], ['192.168.1.2:5555', 'device']]), \
                patch.object(fresh, 'identity', return_value='hardware'):
            self.assertEqual(fresh.select(), '192.168.1.2:5555')
        self.assertEqual(self.device.state.stat().st_mode & 0o777, 0o600)

    def test_saved_wifi_reconnects_and_checks_identity(self):
        self.device.remember('192.168.1.2:5555', 'hardware')
        with patch.object(self.device, 'ready', side_effect=[False, True]), \
                patch.object(self.device, 'adb') as adb, \
                patch.object(self.device, 'identity', return_value='hardware'):
            self.assertEqual(self.device.select(), '192.168.1.2:5555')
            adb.assert_called_once_with('connect', '192.168.1.2:5555')

    def test_stale_preference_or_reassigned_ip_never_uses_other_phone(self):
        self.device.remember('192.168.1.2:5555', 'hardware')
        for ready, identity, message in ((False, 'hardware', 'indisponível'), (True, 'other', 'outro aparelho')):
            with self.subTest(message=message), patch.object(self.device, 'ready', return_value=ready), \
                    patch.object(self.device, 'adb'), patch.object(self.device, 'identity', return_value=identity):
                with self.assertRaisesRegex(RuntimeError, message):
                    self.device.select()

    def test_corrupted_state_is_not_executed_or_ignored(self):
        self.device.state.write_text('$(touch malicious)')
        with self.assertRaises(json.JSONDecodeError):
            self.device.select()

    def test_adb_serial_is_a_separate_argument(self):
        with patch('device.subprocess.run') as run:
            run.return_value.returncode = 0
            run.return_value.stdout = 'ok\n'
            self.assertEqual(self.device.adb('shell', 'id', serial='a;echo nope'), 'ok')
            self.assertEqual(run.call_args.args[0], ['adb', '-s', 'a;echo nope', 'shell', 'id'])

    def test_unknown_identity_cannot_be_saved_as_verified(self):
        for identity in ('', 'unknown'):
            with self.subTest(identity=identity), patch.object(self.device, 'adb', return_value=identity):
                with self.assertRaisesRegex(RuntimeError, 'identidade estável'):
                    self.device.identity('usb')

    def test_failed_atomic_write_preserves_old_preference_and_removes_temporary_file(self):
        self.device.remember('old:5555', 'old-hardware')
        with patch('device.os.replace', side_effect=OSError('disk unavailable')):
            with self.assertRaises(OSError):
                self.device.remember('new:5555', 'new-hardware')
        self.assertEqual(json.loads(self.device.state.read_text())['identity'], 'old-hardware')
        self.assertEqual(list(self.device.state.parent.iterdir()), [self.device.state])


if __name__ == '__main__':
    unittest.main()

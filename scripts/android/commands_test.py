import subprocess
import unittest
from unittest.mock import patch

import adb


class CommandTest(unittest.TestCase):
    def setUp(self):
        self.device_patch = patch('adb.Device')
        self.device = self.device_patch.start().return_value
        self.device.select.return_value = '192.168.1.2:5555'
        self.addCleanup(self.device_patch.stop)

    def test_install_builds_current_apk_and_replaces_without_uninstall(self):
        with patch('adb.subprocess.run') as run:
            run.return_value.returncode = 0
            self.assertEqual(adb.main(['install']), 0)
            build, install = run.call_args_list
            self.assertEqual(build.args[0], ['./gradlew', ':app:assembleDebug'])
            self.assertTrue(build.kwargs['check'])
            self.assertEqual(install.args[0][:5], ['adb', '-s', '192.168.1.2:5555', 'install', '-r'])
            self.assertTrue(install.args[0][-1].endswith('/debug/app-debug.apk'))
            self.assertEqual(install.kwargs['env']['ANDROID_SERIAL'], '192.168.1.2:5555')

    def test_build_failure_never_installs_old_apk(self):
        with patch('adb.subprocess.run', side_effect=subprocess.CalledProcessError(1, 'gradle')) as run:
            with self.assertRaises(subprocess.CalledProcessError):
                adb.main(['install'])
            self.assertEqual(run.call_count, 1)

    def test_selection_failure_never_builds_or_installs(self):
        self.device.select.side_effect = RuntimeError('multiple devices')
        with patch('adb.subprocess.run') as run:
            with self.assertRaisesRegex(RuntimeError, 'multiple'):
                adb.main(['install'])
            run.assert_not_called()

    def test_arbitrary_adb_command_has_explicit_serial_and_propagates_failure(self):
        with patch('adb.subprocess.run') as run:
            run.return_value.returncode = 7
            self.assertEqual(adb.main(['adb', 'shell', 'getprop', 'ro.product.model']), 7)
            self.assertEqual(run.call_args.args[0], ['adb', '-s', '192.168.1.2:5555',
                                                   'shell', 'getprop', 'ro.product.model'])

    def test_child_commands_inherit_selected_wifi_transport(self):
        with patch('adb.subprocess.run') as run:
            run.return_value.returncode = 0
            adb.main(['run', 'node', 'scripts/pairing/verify.mjs'])
            self.assertEqual(run.call_args.kwargs['env']['ADB_SERIAL'], '192.168.1.2:5555')
            self.assertEqual(run.call_args.kwargs['env']['ANDROID_SERIAL'], '192.168.1.2:5555')

    def test_list_devices_does_not_require_selection(self):
        with patch('builtins.print'):
            self.assertEqual(adb.main(['devices']), 0)
            self.device.select.assert_not_called()

    def test_forget_needs_no_connected_device(self):
        with patch('builtins.print'):
            self.assertEqual(adb.main(['forget']), 0)
        self.device.state.unlink.assert_called_once_with(missing_ok=True)
        self.device.select.assert_not_called()


if __name__ == '__main__':
    unittest.main()

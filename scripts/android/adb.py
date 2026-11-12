#!/usr/bin/env python3
"""Local Android entry point; all subprocesses receive an explicit serial."""
import os
import subprocess
import sys

from device import Device, ROOT
from wifi import connect_wifi


def main(args):
    device = Device()
    command = args[0] if args else ''
    if command == 'forget':
        device.state.unlink(missing_ok=True)
        print('Preferência esquecida. A próxima seleção será automática ou por ADB_SERIAL.')
        return 0
    if command == 'devices':
        print(device.adb('devices', '-l'))
        return 0
    if command not in ('serial', 'wifi', 'install', 'adb', 'run'):
        raise RuntimeError('Uso: adb.py devices|forget|serial|wifi|install|adb <args...>|run <comando...>')
    serial = device.select()
    if command == 'serial':
        print(serial)
        return 0
    if command == 'wifi':
        serial = connect_wifi(device, serial)
        print(f'Wi-Fi verificado e guardado: {serial}. Pode retirar o cabo USB.')
        return 0
    print(f'Android selecionado: {serial}', file=sys.stderr)
    environment = {**os.environ, 'ANDROID_SERIAL': serial, 'ADB_SERIAL': serial}
    if command == 'install':
        subprocess.run(['./gradlew', ':app:assembleDebug'], cwd=ROOT / 'services/android',
                       env=environment, check=True)
        # No uninstall/downgrade/permission reset: preserve app data.
        invocation = ['adb', '-s', serial, 'install', '-r',
                      str(ROOT / 'services/android/app/build/outputs/apk/debug/app-debug.apk')]
    elif command == 'adb':
        if len(args) < 2:
            raise RuntimeError('Informe os argumentos ADB: adb.py adb shell ...')
        invocation = ['adb', '-s', serial, *args[1:]]
    else:
        if len(args) < 2:
            raise RuntimeError('Informe o comando a executar.')
        invocation = args[1:]
    return subprocess.run(invocation, cwd=ROOT, env=environment).returncode


if __name__ == '__main__':
    try:
        sys.exit(main(sys.argv[1:]))
    except (RuntimeError, OSError, ValueError, KeyError, subprocess.SubprocessError) as error:
        print(f'Android: {error}', file=sys.stderr)
        sys.exit(1)

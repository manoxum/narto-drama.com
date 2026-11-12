"""One explicit ADB transport shared by local Android commands."""
import json
import os
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[2]
STATE = ROOT / '.runtime/android-device.json'


class Device:
    def __init__(self, state=STATE):
        self.state = state

    def adb(self, *args, serial=None, timeout=15):
        command = ['adb'] + (['-s', serial] if serial else []) + list(args)
        result = subprocess.run(command, text=True, capture_output=True, timeout=timeout)
        if result.returncode:
            raise RuntimeError(result.stderr.strip() or result.stdout.strip() or 'ADB failed')
        return result.stdout.strip()

    def devices(self):
        return [line.split() for line in self.adb('devices', '-l').splitlines()[1:]
                if len(line.split()) >= 2]

    def ready(self, serial):
        return any(row[0] == serial and row[1] == 'device' for row in self.devices())

    def identity(self, serial):
        identity = self.adb('shell', 'getprop', 'ro.serialno', serial=serial)
        if not identity or identity == 'unknown':
            raise RuntimeError('O aparelho não informou uma identidade estável; preferência não alterada.')
        return identity

    def select(self):
        explicit = os.environ.get('ADB_SERIAL') or os.environ.get('ANDROID_SERIAL')
        if explicit:
            if not self.ready(explicit):
                raise RuntimeError(f'{explicit} indisponível/não autorizado. Veja: make android-devices')
            return explicit
        if self.state.exists():
            saved = json.loads(self.state.read_text())
            serial = saved['serial']
            if not self.ready(serial):
                self.adb('connect', serial)
            if not self.ready(serial):
                raise RuntimeError('Wi-Fi guardado indisponível. Reconecte o telefone ou escolha ADB_SERIAL.')
            if self.identity(serial) != saved['identity']:
                raise RuntimeError('O endereço Wi-Fi pertence a outro aparelho. Escolha ADB_SERIAL explicitamente.')
            return serial
        rows = self.devices()
        ready = [row[0] for row in rows if row[1] == 'device']
        if len(ready) == 1:
            return ready[0]
        listing = '\n'.join(' '.join(row) for row in rows) or '(nenhum)'
        raise RuntimeError('Conecte/autorize um aparelho; com vários, use ADB_SERIAL=<serial>.\n' + listing)

    def remember(self, serial, identity):
        self.state.parent.mkdir(parents=True, exist_ok=True)
        # Never source device-provided content as shell code; publish atomically.
        descriptor, name = tempfile.mkstemp(dir=self.state.parent, prefix='android-device-')
        try:
            with os.fdopen(descriptor, 'w') as stream:
                json.dump({'serial': serial, 'identity': identity}, stream)
                stream.write('\n')
            os.replace(name, self.state)
        finally:
            if os.path.exists(name):
                os.unlink(name)

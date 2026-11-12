"""Switch the selected authorised device to a verified Wi-Fi transport."""
import ipaddress
import os
import re
import subprocess
import time


def connect_wifi(device, serial):
    if serial.startswith('emulator-'):
        raise RuntimeError('Selecione um telefone físico com ADB_SERIAL.')
    identity = device.identity(serial)
    if ':' in serial or serial.endswith('._adb-tls-connect._tcp'):
        device.remember(serial, identity)
        return serial
    addresses = device.adb('shell', 'ip', '-o', '-4', 'addr', 'show', 'wlan0', serial=serial)
    candidates = re.findall(r'\binet (\d+\.\d+\.\d+\.\d+)/', addresses)
    if len(candidates) != 1:
        raise RuntimeError('Sem IPv4 Wi-Fi em wlan0. Ligue o telefone à mesma rede do computador.')
    address = ipaddress.IPv4Address(candidates[0])
    if address.is_loopback or address.is_unspecified or address.is_multicast or address.is_link_local:
        raise RuntimeError('Endereço Wi-Fi inválido.')
    port = os.environ.get('ADB_WIFI_PORT') or '5555'
    if not port.isascii() or not port.isdecimal() or not 1 <= int(port) <= 65535:
        raise RuntimeError('ADB_WIFI_PORT deve estar entre 1 e 65535.')
    endpoint = f'{address}:{int(port)}'
    device.adb('tcpip', port, serial=serial)
    for attempt in range(10):
        try:
            device.adb('connect', endpoint, timeout=5)
        except (RuntimeError, subprocess.TimeoutExpired):
            if attempt < 9:
                time.sleep(1)
            continue
        if device.ready(endpoint):
            if device.identity(endpoint) != identity:
                raise RuntimeError('A identidade do aparelho mudou; preferência não alterada.')
            device.remember(endpoint, identity)
            return endpoint
        if attempt < 9:
            time.sleep(1)
    raise RuntimeError('Wi-Fi não ficou disponível. Verifique rede/firewall; preferência não alterada.')

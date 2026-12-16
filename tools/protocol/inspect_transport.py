"""Read-only PE/INF inventory; never loads or executes Epson components.

Requires pefile==2024.8.26. Example:
  python inspect_transport.py C:/EpsonRC70 > transport-inventory.json
Output contains hashes and selected import/symbol metadata, not vendor binaries.
"""
import hashlib
import json
from pathlib import Path
import re
import sys

import pefile


def inspect(root):
    files = [root / 'exe' / name for name in (
        'WBProxy70.exe', 'PCDaemon70.dll', 'PCDaemon70WrapInterface.dll',
        'RCAPINet.dll', 'SRCMcd70.dll', 'erc70PServer.exe')]
    files.append(root / 'Controller/Drivers/Win10_x64/eprobot1x64.sys')
    result = {'method': 'static file parsing only', 'files': []}
    for path in files:
        data = path.read_bytes()
        pe = pefile.PE(data=data, fast_load=True)
        try:
            pe.parse_data_directories(directories=[1])
            imports = {}
            for entry in getattr(pe, 'DIRECTORY_ENTRY_IMPORT', []):
                library = entry.dll.decode('ascii')
                names = [item.name.decode('ascii') for item in entry.imports if item.name]
                selected = [name for name in names if (
                    library.lower() in ('ws2_32.dll', 'wsock32.dll', 'setupapi.dll')
                    or name in ('DeviceIoControl', 'ReadFile', 'WriteFile',
                                'CreateFileA', 'CreateFileW'))]
                if selected:
                    imports[library] = sorted(selected)
            allowed = {'ConnectUSB', 'ConnectUSB2', 'WBP_USB',
                       'TcpReceivePriority', 'UsbReceivePriority',
                       '.?AVCTcpSession@@', '.?AVCUsbSession@@'}
            symbols = sorted({s.decode('ascii') for s in re.findall(rb'[ -~]{6,}', data)
                              if s.decode('ascii') in allowed})
            result['files'].append({
                'file': path.relative_to(root).as_posix(),
                'sha256': hashlib.sha256(data).hexdigest(),
                'size': len(data), 'machine': hex(pe.FILE_HEADER.Machine),
                'has_clr_header': bool(pe.OPTIONAL_HEADER.DATA_DIRECTORY[14].VirtualAddress),
                'selected_imports': imports, 'selected_symbols': symbols})
        finally:
            pe.close()
    inf = root / 'Controller/Drivers/Win10_x64/eprobot1x64.inf'
    data = inf.read_bytes()
    content = data.decode('ascii')
    result['driver'] = {
        'file': inf.relative_to(root).as_posix(),
        'sha256': hashlib.sha256(data).hexdigest(),
        'hardware_ids': sorted(set(re.findall(r'USB\\VID_[0-9A-F]+&PID_[0-9A-F]+', content))),
        'version': re.search(r'^DriverVer\s*=\s*(.+)$', content, re.M).group(1).strip()}
    return result


if __name__ == '__main__':
    if len(sys.argv) != 2:
        raise SystemExit('Usage: inspect_transport.py EPSON_INSTALL_DIRECTORY')
    print(json.dumps(inspect(Path(sys.argv[1])), indent=2))

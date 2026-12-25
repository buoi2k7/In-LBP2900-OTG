"""Reuse only LibreOfficeKit, its data and licensing notices. Never copy an upstream dex or app code."""
from pathlib import Path
import sys, zipfile, hashlib, urllib.request
abi, apk = sys.argv[1:]
digests = {'arm64-v8a':'c8e0256ecef311e56f0054dc20d29e6fb73b55ebc5a31ca67664012c3bc8a00a',
           'x86_64':'135f2c011ce19b75b8a5305da06132a3552a2ae85259556b7d016d780c056d16'}
src = Path('build/deps/office-'+abi+'.zip')
src.parent.mkdir(parents=True,exist_ok=True)
if not src.exists():
    url='https://github.com/alcovaibe/capt-usb-print/releases/download/v0.1.3%2Bbuild.370/CAPT-USB-Print-0.1.3-build-370-'+abi+'.apk'
    urllib.request.urlretrieve(url,src)
if hashlib.sha256(src.read_bytes()).hexdigest()!=digests[abi]:
    sys.exit('Incorrect LibreOffice archive checksum')
with zipfile.ZipFile(src) as lo, zipfile.ZipFile(apk,'a') as dest:
    for name in lo.namelist():
        if name.startswith(('assets/office-', 'assets/program/', 'assets/share/', 'assets/unpack/')) or (name.startswith('lib/'+abi+'/') and name.endswith('.so') and 'libcapt_' not in name):
            data=lo.read(name)
            dest.writestr(name,data,compress_type=zipfile.ZIP_DEFLATED,compresslevel=2)

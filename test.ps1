$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
New-Item -ItemType Directory -Force build/tests | Out-Null
javac -encoding UTF-8 -d build/tests src/vn/innet/usb/Capt.java src/vn/innet/usb/Plan.java src/vn/innet/usb/Paper.java test/Sim.java test/Geometry.java
if($LASTEXITCODE){throw 'compile error'}
java -cp build/tests vn.innet.usb.Sim
if($LASTEXITCODE){throw 'test error'}
java -cp build/tests vn.innet.usb.Geometry
if($LASTEXITCODE){throw 'layout error'}

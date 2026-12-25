param([switch]$Emulator)
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$sdk=if($env:ANDROID_HOME){$env:ANDROID_HOME}else{"$env:LOCALAPPDATA\Android\Sdk"}
$tools="$sdk\build-tools\36.0.0"
$android="$sdk\platforms\android-36\android.jar"
$clang="$sdk\ndk\28.2.13676358\toolchains\llvm\prebuilt\windows-x86_64\bin\clang.exe"
function Invoke-BuildStep([string]$program){ & $program @args; if($LASTEXITCODE -ne 0){throw "$program failed $LASTEXITCODE"} }
$work='build'
New-Item -ItemType Directory -Force "$work\bin","$work\out","$work\stage","$work\keys" | Out-Null
$abis=@{'arm64-v8a'='aarch64'}
if($Emulator){$abis=@{'x86_64'='x86_64'}}
foreach($abi in $abis.Keys){
 New-Item -ItemType Directory -Force "$work\stage\lib\$abi" | Out-Null
 Invoke-BuildStep $clang "--target=$($abis[$abi])-linux-android29" -shared -O2 -std=c11 -fPIC "-Wl,-z,max-page-size=16384" "-Wl,-z,relro,-z,now" "-Wl,--no-undefined" -o "$work\stage\lib\$abi\libink.so" native\ink.c native\hiscoa-common.c native\hiscoa-compress.c -ljnigraphics -lm
}
Invoke-BuildStep "$tools\aapt2.exe" compile --dir res -o "$work\res.zip"
Invoke-BuildStep "$tools\aapt2.exe" link -I $android --manifest AndroidManifest.xml -o "$work\base.apk" "$work\res.zip"
$src=(Get-ChildItem src -Filter *.java -Recurse).FullName
Invoke-BuildStep javac -encoding UTF-8 --release 11 -classpath $android -d "$work\bin" @src
Invoke-BuildStep jar cf "$work\app.jar" -C "$work\bin" .
Invoke-BuildStep java -cp "$tools\lib\d8.jar" com.android.tools.r8.D8 --min-api 29 --lib $android --output "$work\stage" "$work\app.jar"
Invoke-BuildStep jar uf "$work\base.apk" -C "$work\stage" classes.dex
foreach($abi in $abis.Keys){Invoke-BuildStep jar uf "$work\base.apk" -C "$work\stage" "lib/$abi/libink.so"}
Invoke-BuildStep python office.py $abi "$work\base.apk"
Invoke-BuildStep "$tools\zipalign.exe" -f 4 "$work\base.apk" "$work\aligned.apk"
$key="$work\keys\innet.p12"
if(!(Test-Path $key)){
 $bytes=New-Object byte[] 32
 [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
 [Convert]::ToBase64String($bytes) | Set-Content -Encoding ascii "$work\keys\local.txt"
 Invoke-BuildStep keytool -genkeypair -alias innet -keystore $key "-storepass:file" "$work\keys\local.txt" -storetype PKCS12 -keyalg RSA -keysize 3072 -validity 9500 -dname 'CN=In Net 2900 Local'
}
$apk=if($Emulator){"$work\out\Test.apk"}else{"$work\out\InLBP2900-1.3.apk"}
Invoke-BuildStep java -jar "$tools\lib\apksigner.jar" sign --v4-signing-enabled false --ks $key --ks-pass "file:$work\keys\local.txt" --out $apk "$work\aligned.apk"
Invoke-BuildStep java -jar "$tools\lib\apksigner.jar" verify --verbose $apk
Get-Item $apk | Select-Object FullName,Length


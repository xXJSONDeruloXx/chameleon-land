param([switch]$Debuggable)
$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
Set-Location $PSScriptRoot
$tools = Join-Path $env:ANDROID_HOME 'build-tools\36.0.0'
$jar = Join-Path $env:ANDROID_HOME 'platforms\android-35\android.jar'
$keys = Join-Path $env:LOCALAPPDATA 'ChameleonLandSigning'
New-Item -Force -ItemType Directory $keys,out | Out-Null
$proot=Get-Item out/lib/arm64-v8a/libproot.so -ErrorAction SilentlyContinue
if(!$proot -or (Get-Item native.sh).LastWriteTimeUtc -gt $proot.LastWriteTimeUtc){wsl bash native.sh}
$driver='DD-Turnip-v1.8.0'
New-Item -Force -ItemType Directory out/sources,out/system/licenses | Out-Null
foreach($file in "$driver-source.tar.xz","$driver.zip"){
    if(!(Test-Path "out/sources/$file")){
        gh release download $driver -R Droid-Deck/Drivers-CI -p $file -D out/sources
    }
}
if((Get-FileHash "out/sources/$driver.zip").Hash -ne '5ce0da5e1e542d17bb58b8f033abd6f012c64c08d931f345e3bcfe8c5ba832c3'){throw 'Driver archive digest mismatch'}
tar -xf "out/sources/$driver.zip" -C out/system/licenses NOTICE LICENSES
$gpu=Get-Item out/system/gpu/check -ErrorAction SilentlyContinue
if(!$gpu -or (Get-Item gpu.sh,offscreen.patch,eglcheck.c | Where-Object LastWriteTimeUtc -gt $gpu.LastWriteTimeUtc)){
    wsl bash gpu.sh
}
$gpu32=Get-Item out/system/gpu32/check -ErrorAction SilentlyContinue
if(!$gpu32 -or (Get-Item gpu.sh,offscreen.patch,eglcheck.c | Where-Object LastWriteTimeUtc -gt $gpu32.LastWriteTimeUtc)){
    wsl bash gpu.sh 32
}
$shim32=Get-Item out/system/gpu32/libvkshim.so -ErrorAction SilentlyContinue
if(!$shim32 -or (Get-Item vulkan.sh,vulkan.patch,vulkan32.patch | Where-Object LastWriteTimeUtc -gt $shim32.LastWriteTimeUtc)){
    wsl bash vulkan.sh 32
}
$snap32=Get-Item out/system/suspend32/dash -ErrorAction SilentlyContinue
if(!$snap32 -or (Get-Item suspend.sh,suspend.patch,suspend32.patch,cross.py,waitgpu.c | Where-Object LastWriteTimeUtc -gt $snap32.LastWriteTimeUtc)){
    wsl bash suspend.sh 32
}
$sdl3=Get-Item out/system/sdl3/libSDL3.so.0 -ErrorAction SilentlyContinue
if(!$sdl3 -or (Get-Item sdl3.sh,sdl-clock.patch | Where-Object LastWriteTimeUtc -gt $sdl3.LastWriteTimeUtc)){
    wsl bash sdl3.sh
}
$shim=Get-Item out/system/gpu/libvkshim.so -ErrorAction SilentlyContinue
if(!$shim -or (Get-Item vulkan.sh,vulkan.patch | Where-Object LastWriteTimeUtc -gt $shim.LastWriteTimeUtc)){
    wsl bash vulkan.sh
}
if (!(Test-Path "$keys\release.jks")) {
    $secret=[Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
    ConvertTo-SecureString $secret -AsPlainText -Force | ConvertFrom-SecureString | Set-Content "$keys\password"
    $env:CHAM_STORE=$secret
    keytool -genkeypair -keystore "$keys\release.jks" -storepass:env CHAM_STORE -alias player -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=ChameleonLand"
}
try {
    $env:CHAM_STORE=[Net.NetworkCredential]::new('',(Get-Content "$keys\password" | ConvertTo-SecureString)).Password
    New-Item -Force -ItemType Directory out/imageclasses,out/system,out/lib/arm64-v8a|Out-Null
    Get-ChildItem -LiteralPath out/imageclasses -Recurse -File -Filter '*.class' | Remove-Item
    if(!(Test-Path out/xz.jar)){Invoke-WebRequest https://repo.maven.apache.org/maven2/org/tukaani/xz/1.10/xz-1.10.jar -OutFile out/xz.jar}
    if((Get-FileHash out/xz.jar).Hash -ne '95C63C1A55B22DD6453890A419CC1A640F790BBF7D8AE82DB1E30AEFEFB08888'){throw 'XZ digest mismatch'}
    & "$env:ANDROID_HOME/ndk/27.3.13750724/toolchains/llvm/prebuilt/windows-x86_64/bin/clang.exe" --target=aarch64-linux-android28 -O2 "-Wl,-z,max-page-size=16384" supervise.c -o out/lib/arm64-v8a/libsupervise.so
    wsl aarch64-linux-gnu-gcc -shared -fPIC -O3 panel.c -o out/system/panel.so -ldl
    wsl aarch64-linux-gnu-gcc -shared -fPIC -O3 -DMIXER_ONLY h700.c -o out/system/mixer.so
    wsl aarch64-linux-gnu-gcc -shared -fPIC -O3 h700.c -o out/system/h700.so
    wsl aarch64-linux-gnu-gcc -shared -fPIC -O3 rgb30.c -o out/system/rgb30.so -ldl
    $snap=Get-Item out/system/suspend/mtcp_restart -ErrorAction SilentlyContinue
    if(!$snap -or (Get-Item suspend.sh,suspend.patch,cross.py | Where-Object LastWriteTimeUtc -gt $snap.LastWriteTimeUtc)){
        wsl bash suspend.sh
    }
    $large=Get-Item out/system/suspend16/mtcp_restart -ErrorAction SilentlyContinue
    if(!$large -or (Get-Item suspend.sh,suspend.patch,cross.py,waitgpu.c | Where-Object LastWriteTimeUtc -gt $large.LastWriteTimeUtc)){
        wsl bash suspend.sh 16k
    }
    wsl aarch64-linux-gnu-gcc -O2 waitgpu.c -o out/system/suspend/waitgpu
    Copy-Item checkpoint.sh out/system/
    Copy-Item boot.sh,onion.sh out/system/
    Copy-Item profiles.txt out/system/
    Copy-Item ark.idx,tools.idx out/system/
    wsl aarch64-linux-gnu-gcc -shared -fPIC -O3 sdl2.c -o out/system/sdl2.so -ldl
    wsl aarch64-linux-gnu-gcc -shared -fPIC -O3 arkpath.c -o out/system/arkpath.so
    wsl bash armhf.sh
    javac --release 11 -encoding UTF-8 -classpath "$jar;out/xz.jar" -d out/imageclasses Player.java Card.java ToolsDisk.java RuntimeFiles.java Bench.java Deck.java HardwarePhotos.java Shelf.java Overlay.java RockDisk.java ArkDisk.java Onion.java PadEditor.java
    & "$tools\d8.bat" --release --min-api 28 --lib $jar --output out out/xz.jar (Get-ChildItem out/imageclasses -Recurse -Filter '*.class').FullName
    $flags=@()
    if($Debuggable){$flags+='--debug-mode'}
    & "$tools\aapt.exe" package -f @flags -M AndroidManifest.xml -S res -I $jar -A out/system -F out/base.apk
    Push-Location out
    try {
        & "$tools\aapt.exe" add base.apk classes.dex lib/arm64-v8a/libsupervise.so lib/arm64-v8a/libproot.so lib/arm64-v8a/libproot-loader.so lib/arm64-v8a/libproot-loader32.so
        & "$tools\zipalign.exe" -f -P 16 4 base.apk aligned.apk
        & "$tools\apksigner.bat" sign --ks "$keys\release.jks" --ks-pass env:CHAM_STORE --out chameleon-land.apk aligned.apk
        & "$tools\apksigner.bat" verify --print-certs chameleon-land.apk
    } finally { Pop-Location }
} finally { Remove-Item Env:CHAM_STORE -ErrorAction SilentlyContinue }

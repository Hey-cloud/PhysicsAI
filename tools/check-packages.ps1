# Run after assembleDebug, assembleRelease and bundleRelease. No signing material is needed.
[CmdletBinding()]
param()
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')
$sdk = if (Test-Path '.tools\sdk') { '.tools\sdk' } else { $env:ANDROID_HOME }
if (!$sdk) { throw 'Android SDK not found. See BUILD_INSTRUCTIONS.md.' }
$tools = Join-Path $sdk 'build-tools\35.0.0'
if (Test-Path '.tools\jdk') { $env:JAVA_HOME = (Resolve-Path '.tools\jdk').Path }

foreach ($variant in 'debug','release') {
    $name = if ($variant -eq 'release') { 'app-release-unsigned.apk' } else { 'app-debug.apk' }
    $apk = "app\build\outputs\apk\$variant\$name"
    $aapt = Join-Path $tools 'aapt.exe'
    $info = & $aapt dump badging $apk
    if ($LASTEXITCODE -ne 0 -or !($info -match "^package: name='org.physicsai.lab'") -or
        !($info -match "^sdkVersion:'26'") -or !($info -match "^targetSdkVersion:'35'")) {
        throw "Check $variant package identity or SDK levels."
    }
    $permissions = & $aapt dump permissions $apk
    if ($LASTEXITCODE -ne 0) { throw 'Could not read APK permissions.' }
    $actual = @($permissions | Where-Object { $_ -match '^uses-permission' })
    $expected = @("uses-permission: name='android.permission.CAMERA'",
        "uses-permission: name='org.physicsai.lab.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'")
    if (Compare-Object $expected $actual) { throw "Review permission changes in $variant." }

    $tree = & $aapt dump xmltree $apk AndroidManifest.xml
    if ($LASTEXITCODE -ne 0) { throw 'Could not inspect packaged AndroidManifest.xml.' }
    foreach ($flag in 'allowBackup','usesCleartextTraffic') {
        if (!($tree -match "android:$flag\(.+\)=\(type 0x12\)0x0$")) { throw "Review $flag on $variant." }
    }
    $debuggable = [bool]($tree -match 'android:debuggable\(.+\)=\(type 0x12\)0xffffffff$')
    if ($debuggable -ne ($variant -eq 'debug')) { throw "Unexpected debugging flag on $variant." }
    $launcher = $false
    $parts = ($tree -join [Environment]::NewLine) -split '(?m)^      E: '
    foreach ($component in $parts) {
        if ($component -notmatch '^(activity|activity-alias|receiver|provider|service) ') { continue }
        if ($component -match 'android:exported\(.+?\)=\(type 0x12\)0x0\b') { continue }
        if ($component -match '^activity ' -and $component -match '="org\.physicsai\.lab\.MainActivity"') {
            $launcher = $true
            continue
        }
        if ($component -match '^receiver ' -and $component -match '="androidx\.profileinstaller\.ProfileInstallReceiver"' -and
            $component -match 'android:permission\(.+?\)="android.permission.DUMP"') { continue }
        throw "Unreviewed externally reachable component in $variant."
    }
    if (!$launcher) { throw 'Expected launcher missing.' }
    & (Join-Path $tools 'zipalign.exe') -c -P 16 4 $apk
    if ($LASTEXITCODE -ne 0) { throw "APK archive alignment failed on $variant." }
    if ($debuggable) {
        & (Join-Path $tools 'apksigner.bat') verify $apk
        if ($LASTEXITCODE -ne 0) { throw 'Invalid debug signature.' }
    }
    Write-Output "$variant APK checks passed. SHA-256 $((Get-FileHash $apk).Hash)"
}
$bundle = Get-Item 'app\build\outputs\bundle\release\app-release.aab'
if (!$bundle.Length) { throw 'Empty release bundle.' }
Write-Output "Release bundle generated. SHA-256 $((Get-FileHash $bundle).Hash)"

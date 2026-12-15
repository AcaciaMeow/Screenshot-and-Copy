param($Root,$Jdk)
$ErrorActionPreference='Stop'
. "$PSScriptRoot/../paths.ps1"
if (!$Jdk) { $Jdk = Get-SacJdk }
if (!$Root) { $Root = Get-SacClientsRoot }
Set-Location "$PSScriptRoot/.."
$version=(Get-Content ports/version.txt -Raw).Trim()
$prefix="dist/screenshot-and-copy-$version"
$low="$Root/低版本/libraries"
$high="$Root/高版本/libraries"
$gson="$low/com/google/code/gson/gson/2.8.9/*"
$legacy="$prefix+1.7.10-forge.jar"
$modern="$prefix+1.14.4-fabric.jar"
$out=New-Item -Type Directory -Force "build/ports/tests-$([guid]::NewGuid())"
& "$Jdk/bin/javac" -proc:none --release 8 -Xlint:-options -encoding UTF-8 -cp "$legacy;$modern;$gson;$low/com/mojang/brigadier/1.0.17/*" -d $out tests/Ports.java tests/LegacyCompletion.java tests/Completion.java tests/Quality.java tests/JpegFallback.java
if($LASTEXITCODE){throw 'Test compilation failed'}
foreach($test in 'Ports','LegacyCompletion','Quality','JpegFallback'){
    & "$Jdk/bin/java" -ea '-Djava.awt.headless=true' -cp "$out;$legacy;$low/com/google/code/gson/gson/2.2.4/*" "sac.$test"
    if($LASTEXITCODE){throw "$test failed"}
}
$libs=Get-ChildItem "$low/com/mojang/brigadier/*/*.jar","$high/com/mojang/brigadier/*/*.jar" | Sort-Object Name -Unique
if(!$libs){throw 'Missing Brigadier'}
foreach($lib in $libs){
    Write-Host -NoNewline "$($lib.Name) "
    & "$Jdk/bin/java" -ea -cp "$out;$modern;$gson;$($lib.FullName)" sac.Completion
    if($LASTEXITCODE){throw "Completion failed for $($lib.Name)"}
}

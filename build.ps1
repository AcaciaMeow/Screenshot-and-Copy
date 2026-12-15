param([switch]$Neo,$Root,$Jdk,[string[]]$Versions=@('26.1','26.1.1','26.1.2','26.2','26.3','26.4'))
$ErrorActionPreference='Stop'
. "$PSScriptRoot/paths.ps1"
if (!$Jdk) { $Jdk = Get-SacJdk }
Set-Location $PSScriptRoot
if($Neo -and !$PSBoundParameters.ContainsKey("Versions")){$Versions=@("26.1.2")}
if (!$Root) { $Root = Join-Path (Get-SacClientsRoot) $(if ($Neo) { "模组端" } else { "高版本" }) }
New-Item -Type Directory -Force dist|Out-Null
foreach($ver in $Versions){
    $loader="fabric"
    if($Neo){$loader="neoforge"}
    $base=if($ver -in "26.1","26.1.1","26.2"){"26.1.2"}else{$ver}
    $v="$Root/versions/$base Fabric"
    if(!$Neo){$libs=(Get-Content "$v/$base Fabric.json" -Raw|ConvertFrom-Json).libraries}
    $build=New-Item -Type Directory -Force "build/$ver"
    $out=New-Item -Type Directory -Force "$build/out-$([guid]::NewGuid())"
    if(!$Neo){
    $api=(Get-ChildItem "$v/mods/fabric-api-*.jar")[0].FullName
    Push-Location $build
    try { & "$Jdk/bin/jar" xf $api META-INF/jars; if($LASTEXITCODE){throw 'API extraction failed'} } finally {Pop-Location}
    $mc=if($ver -eq "26.2"){"$Root/../服务端模组/versions/26.2 Fabric/26.2 Fabric.jar"}elseif($ver -ne $base){"build/$ver.jar"}else{"$v/$ver Fabric.jar"}
    $cp=@($mc,"$build/META-INF/jars/*")
    $entry="fabric"
    }else{
        $entry="neo"
        $v="$Root/versions/$ver NeoForge"
        $libs=(Get-Content "$v/$ver NeoForge.json" -Raw|ConvertFrom-Json).libraries
        $cp=@("$v/$ver NeoForge.jar","$Root/libraries/net/neoforged/neoforge/26.1.2.130/*")
    }
    foreach($lib in $libs){
        if($lib.name -match ':natives-'){continue}
        $path=$lib.downloads.artifact.path
        if(!$path){$g,$a,$n=$lib.name.Split(':');$path="$($g.Replace('.','/'))/$a/$n/$a-$n.jar"}
        if(Test-Path "$Root/libraries/$path"){$cp+="$Root/libraries/$path"}
    }
    $platform=if($base -eq '26.1.2'){'glfw'}else{'sdl'}
    if($ver -eq "26.2"){$platform="glfw262"}
    $sources=(Get-ChildItem src,$platform,$entry -Filter *.java -Recurse).FullName
    if($Neo){$sources=$sources | Where-Object {$_ -notmatch '[\\/]mixin[\\/](Frame|Chat)\.java$'}}
    & "$Jdk/bin/javac" --release 25 -encoding UTF-8 -proc:none -cp ($cp -join ';') -d $out $sources
    if($LASTEXITCODE){throw "compile $ver"}
    Copy-Item resources/* $out -Recurse
    if($Neo){
        New-Item -Type Directory "$out/META-INF"|Out-Null
        Copy-Item metadata/neoforge.mods.toml "$out/META-INF/"
        # Capture already filters vanilla screenshot messages in its callback.
        $mixins=Get-Content resources/sac.mixins.json -Raw | ConvertFrom-Json
        $mixins.client=@('Grab')
        $mixins | ConvertTo-Json | Set-Content "$out/sac.mixins.json" -Encoding utf8
    }else{
    (Get-Content metadata/fabric.mod.json -Raw).Replace('@mc@',$ver)|Set-Content "$out/fabric.mod.json" -Encoding utf8
    }
    $release=(Get-Content ports/version.txt -Raw).Trim()
    & "$Jdk/bin/jar" cf "dist/screenshot-and-copy-$release+$ver-$loader.jar" -C $out .
    if($LASTEXITCODE){throw 'jar failed'}
    & "$Jdk/bin/javac" -proc:none -encoding UTF-8 -cp "$out;$($cp -join ';')" -d $build tests/Check.java tests/Quality.java
    if($LASTEXITCODE){throw 'compile test'}
    & "$Jdk/bin/java" -ea -cp "$build;$out;$($cp -join ';')" sac.Check
    if($LASTEXITCODE){throw 'test failed'}
    Write-Host "$ver OK"
}

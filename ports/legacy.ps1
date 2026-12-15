param($Root,$Jdk)
$ErrorActionPreference='Stop'
. "$PSScriptRoot/../paths.ps1"
if (!$Jdk) { $Jdk = Get-SacJdk }
if (!$Root) { $Root = Get-SacClientsRoot }
Set-Location "$PSScriptRoot/.."
$version=(Get-Content ports/version.txt -Raw).Trim()
$low="$Root/低版本/libraries"
$shared='Commands','Settings','Help','Lang','ClipboardImage','Images'|ForEach-Object {"src/sac/$_.java"}
$cp=@("$low/com/google/code/gson/gson/2.2.4/*","$low/org/lwjgl/lwjgl/lwjgl/2.9.1/*","$low/net/minecraft/launchwrapper/1.12/*","$low/org/ow2/asm/asm-all/5.2/*")
New-Item -Type Directory -Force dist,build/ports|Out-Null
foreach($target in '1.7.10-forge','1.8.9-forge','1.12.2-forge','1.12.2-liteloader'){
    $mc,$loader=$target.Split('-')
    $base=New-Item -Type Directory -Force "build/ports/$target"
    $out=New-Item -Type Directory -Force "$base/classes-$([guid]::NewGuid())"
    $manifest="$base/MANIFEST.MF"
    "Manifest-Version: 1.0"|Set-Content $manifest -Encoding ascii
    $text=if($mc -eq '1.12.2'){'net.minecraft.util.text.TextComponentString'}else{'net.minecraft.util.ChatComponentText'}
    $pack=if($mc -eq '1.12.2'){'net.minecraft.util.text.event'}else{'net.minecraft.event'}
    $map=@{dir='field_71412_D';width='field_71443_c';height='field_71440_d';resize='func_71370_a';shot='net.minecraft.util.ScreenShotHelper';grab='func_148260_a';input='field_146415_a';value='func_146179_b';cursor='func_146198_h';setScreen='func_147108_a';gui='field_71456_v';chat='func_146158_b';print='func_146227_a';text=$text;style='func_150256_b';setStyle='func_150255_a';withClick='func_150241_a';click="$pack.ClickEvent";action=($pack+'.ClickEvent$Action');open='OPEN_FILE';code='func_151463_i'}
    if($loader -eq 'forge'){
        $map.remember='func_146239_a'
        $map.i18n='net.minecraft.client.resources.I18n'
        $map.translate='func_135052_a'
        if($mc -eq '1.12.2'){$map.chatCompleter='net.minecraft.client.gui.GuiChat$ChatTabCompleter'}
        $ext='jar'
        $extra=(Get-ChildItem "$low/net/minecraftforge/forge/$mc*/*.jar").FullName
        $fml=if($mc -eq '1.7.10'){'cpw.mods.fml'}else{'net.minecraftforge.fml'}
        @"
package sacboot;
import $fml.relauncher.IFMLLoadingPlugin;
@IFMLLoadingPlugin.MCVersion("$mc")
@IFMLLoadingPlugin.SortingIndex(1001)
@IFMLLoadingPlugin.TransformerExclusions({"sacboot."})
public class Plugin implements IFMLLoadingPlugin {
    public String[] getASMTransformerClass(){return new String[]{"sacboot.Transformer"};}
    public String getModContainerClass(){return null;}
    public String getSetupClass(){return null;}
    public void injectData(java.util.Map<String,Object> data){}
    public String getAccessTransformerClass(){return null;}
}
"@|Set-Content "$base/Plugin.java"
        @"
package sac;
@$fml.common.Mod(modid="sac",name="Screenshot and Copy",version="$version",acceptableRemoteVersions="*")
public class Entry {}
"@|Set-Content "$base/Entry.java"
        @("FMLCorePlugin: sacboot.Plugin","FMLCorePluginContainsFMLMod: true","ForceLoadAsMod: true")|Add-Content $manifest -Encoding ascii
        "[{""modid"":""sac"",""name"":""Screenshot and Copy"",""version"":""$version"",""mcversion"":""$mc""}]"|Set-Content "$out/mcmod.info"
    }else{
        $ext='litemod'
        $extra=(Get-ChildItem "$low/com/mumfrey/liteloader/*/*.jar").FullName
        $map=@{dir='w';width='d';height='e';resize='a';shot='bif';grab='a';input='a';value='b';cursor='i';chatCompleter='bkn$a';setScreen='a';guiScreen='blk';gui='q';chat='d';print='a';text='ho';style='b';setStyle='a';withClick='a';click='hg';action='hg$a';open='b';code='j'}
        $map.remember='a'
        $map.i18n='cey'
        $map.translate='a'
        @"
package sac;
public class LiteModScreenshotAndCopy implements com.mumfrey.liteloader.LiteMod {
    public String getName(){return "Screenshot and Copy";}
    public String getVersion(){return "$version";}
    public void init(java.io.File dir){}
    public void upgradeSettings(String v,java.io.File dir,java.io.File previous){}
}
"@|Set-Content "$base/LiteModScreenshotAndCopy.java"
        @"
{"name":"screenshotandcopy","displayName":"Screenshot and Copy","version":"$version","mcversion":"1.12.2","classTransformerClasses":["sacboot.Transformer"]}
"@|Set-Content "$out/litemod.json"
    }
    if($mc -eq '1.12.2' -and $loader -eq 'forge'){
        '{"pack":{"description":"Screenshot and Copy","pack_format":3}}'|Set-Content "$out/pack.mcmeta" -Encoding utf8NoBOM
    }
    Copy-Item resources/assets $out -Recurse
    foreach($language in "en_US","zh_CN"){
        $locale=$language.ToLowerInvariant()
        $strings=Get-Content "resources/assets/sac/lang/$locale.json" -Raw -Encoding utf8|ConvertFrom-Json -AsHashtable
        $name=if($mc -eq '1.12.2'){$locale}else{$language}
        $strings.GetEnumerator()|ForEach-Object {$_.Key+'='+$_.Value.Replace("`n",'\n')}|Set-Content "$out/assets/sac/lang/$name.lang" -Encoding utf8NoBOM
    }
    $map.suffix="+$target.$ext"
    $map.GetEnumerator()|ForEach-Object {"$($_.Key)=$($_.Value)"}|Set-Content "$out/sac.properties" -Encoding ascii
    $files=(Get-ChildItem ports/legacy/*.java,"$base/*.java").FullName
    & "$Jdk/bin/javac" -proc:none --release 8 -Xlint:-options -encoding UTF-8 -cp (($cp+$extra) -join ';') -d $out $shared ports/java/Binding.java ports/java/Client.java ports/java/Capture.java $files
    if($LASTEXITCODE){throw "compile $target"}
    & "$Jdk/bin/jar" cfm "dist/screenshot-and-copy-$version+$target.$ext" $manifest -C $out .
    if($LASTEXITCODE){throw 'jar failed'}
    "$target OK"
}

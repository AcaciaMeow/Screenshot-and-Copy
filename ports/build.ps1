param($Root,$Jdk,[string]$Only='.')
$ErrorActionPreference='Stop'
. "$PSScriptRoot/../paths.ps1"
if (!$Jdk) { $Jdk = Get-SacJdk }
if (!$Root) { $Root = Get-SacClientsRoot }
Set-Location "$PSScriptRoot/.."
$version=(Get-Content ports/version.txt -Raw).Trim()
$low="$Root/低版本/libraries"
$mod="$Root/模组端/libraries"
$cp=@("$low/com/google/code/gson/gson/2.8.9/*","$mod/org/spongepowered/mixin/0.8.5/*","$low/net/fabricmc/fabric-loader/0.14.25/*","$low/com/mojang/brigadier/1.0.17/*")
foreach($lib in 'lwjgl','lwjgl-glfw','lwjgl-opengl'){$cp+="$low/org/lwjgl/$lib/3.3.1/*"}
$shared='Commands','Settings','Help','Lang','ClipboardImage','Images'|ForEach-Object {"src/sac/$_.java"}
New-Item -Type Directory -Force dist,build/ports|Out-Null
$rows=Get-Content ports/targets.txt
$keys=$rows[0].Split(' ')
$targets=@{}
foreach($line in $rows[1..($rows.Count-1)]){
    $row=$line.Split(' ')
    $m=@{}
    for($i=0;$i -lt $keys.Length;$i++){if($row[$i+1] -ne '-'){$m[$keys[$i]]=$row[$i+1]}}
    $targets[$row[0]]=$m
}
$versions=@{fabric='1.14.4 1.15.2 1.16.5 1.17.1 1.18.2 1.19.4 1.20.1 1.20.4 1.21.1 1.21.11';forge='1.16.5 1.18.2 1.20.1';neoforge='1.21.1'}
foreach($loader in 'fabric','forge','neoforge'){
foreach($mc in $versions[$loader].Split(' ')){
    if("$mc-$loader" -notmatch $Only){continue}
    $base=New-Item -Type Directory -Force "build/ports/$mc-$loader"
    $out=New-Item -Type Directory -Force "$base/classes-$([guid]::NewGuid())"
    $map=$targets[$loader].Clone()
    $extra=@()
    $languageHook=''
    $mixins='{"required":false,"minVersion":"0.8","package":"sac.hooks","compatibilityLevel":"JAVA_8","client":["Frame","Grab","Chat","Keys","Suggestions"],"injectors":{"defaultRequire":1}}'
    if($loader -eq 'fabric'){
        $entry=Get-Content ports/Fabric.java.in -Raw
        $mixins=$mixins.Replace('"Suggestions"','"Suggestions","Translations"')
        if([version]$mc -lt [version]'1.16'){
            $languageHook=@'
@Mixin(targets="net.minecraft.class_1078",remap=false)
abstract class Translations {
    @org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final
    protected java.util.Map<String,String> field_5330;
    @Inject(method="method_4675",at=@At("RETURN"),require=0)
    private void sacLanguages(@Coerce Object manager,java.util.List<?> languages,CallbackInfo ci){
        sac.Entry.translations(field_5330,languages);
    }
}
'@
        }else{
            $direction=if([version]$mc -ge [version]'1.19'){'boolean rtl,'}else{''}
            $languageHook=@"
@Mixin(targets="net.minecraft.class_1078",remap=false)
abstract class Translations {
    // The first local is the mutable translation table, before the game overlays its packs.
    @Inject(method="method_4675",at=@At(value="INVOKE",target="Ljava/util/List;iterator()Ljava/util/Iterator;",ordinal=0),
        locals=LocalCapture.CAPTURE_FAILSOFT,require=0)
    private static void sacLanguages(@Coerce Object manager,java.util.List<?> languages,$direction
            CallbackInfoReturnable<?> cir,java.util.Map<String,String> entries){
        sac.Entry.translations(entries,languages);
    }
}
"@
        }
        $connection,$dispatcher='net.minecraft.class_634','method_2886'
        if([version]$mc -lt [version]'1.16'){$map.press='keyPressed'}
        if([version]$mc -ge [version]'1.19'){$map.text='net.minecraft.class_2561';$map.factory='method_43470'}
        if($mc -eq '1.21.11'){$map.Remove('action');$map.click='net.minecraft.class_2558$class_10607'}
    }elseif($loader -eq 'forge'){
        $entry='package sac; @net.minecraftforge.fml.common.Mod("sac") public class Entry {}'
        if($mc -eq '1.16.5'){
            $map=$targets.forge16.Clone()
            $connection,$dispatcher='net.minecraft.client.network.play.ClientPlayNetHandler','func_195515_i'
            $extra=(Get-ChildItem "$mod/net/minecraftforge/forge/$mc*/*universal.jar").FullName
        }else{
            $connection,$dispatcher='net.minecraft.client.multiplayer.ClientPacketListener','m_105146_'
            $extra=(Get-ChildItem "$mod/net/minecraftforge/javafmllanguage/$mc*/*.jar").FullName
        }
        if($mc -eq '1.20.1'){$map.text='net.minecraft.network.chat.Component';$map.factory='m_237113_'}
    }else{
        $connection,$dispatcher='net.minecraft.client.multiplayer.ClientPacketListener','getCommands'
        $extra=@((Get-ChildItem "$mod/net/neoforged/fancymodloader/loader/4.*/*.jar").FullName)
        $extra+="$mod/net/neoforged/mergetool/2.0.0/*"
        $entry='package sac; @net.neoforged.fml.common.Mod("sac") public class Entry {}'
    }
    $options,$load,$bindings=if($loader -eq "fabric"){"net.minecraft.class_315","method_1636","field_1839"}elseif($loader -eq "neoforge"){"net.minecraft.client.Options","load","keyMappings"}elseif($mc -eq "1.16.5"){"net.minecraft.client.GameSettings","func_74300_a","field_74324_K"}else{"net.minecraft.client.Options","m_92140_","f_92059_"}
    $map.suffix="+$mc-$loader.jar"
    # Newer chat screens have their own submit method. Let vanilla handle closing
    # the screen and clearing drafts. Older screens only expose key presses here.
    if([version]$mc -ge [version]'1.19'){
        $void=[version]$mc -ge [version]'1.21'
        $returns,$callback,$handled=if($void){'V','CallbackInfo','ci.cancel()'}else{'Z','CallbackInfoReturnable<Boolean>','ci.setReturnValue(true)'}
        $chatMethod="$($map.submit)(Ljava/lang/String;Z)$returns"
        $chatArgs="String line,boolean remember,$callback ci"
        $chatBody="if(Client.submit(line,remember))$handled;"
    }else{
        $chatMethod="$($map.press)(III)Z"
        $chatArgs='int key,int scan,int mods,CallbackInfoReturnable<Boolean> ci'
        $chatBody='if(Client.key(this,key))ci.setReturnValue(true);'
    }
    $wh=''
    if([version]$mc -lt [version]'1.17'){$map.old='true';$wh='int width,int height,'}
    $map.GetEnumerator()|ForEach-Object {"$($_.Key)=$($_.Value)"}|Set-Content "$out/sac.properties" -Encoding ascii
    @"
package sac.hooks;
import sac.Client;
import sac.Capture;
import com.mojang.brigadier.CommandDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
$languageHook
@Mixin(targets="$options",remap=false)
abstract class Keys {
    @Inject(method="${load}()V",at=@At("HEAD"),require=0)
    private void sacKeys(CallbackInfo ci){sac.Binding.install(this,"$bindings",341);}
}
@Mixin(targets="$($map.mc)",remap=false)
abstract class Frame {
    @Inject(method="$($map.render)(Z)V",at=@At("RETURN"))
    private void sacFrame(boolean tick,CallbackInfo ci){Client.frame(this);}
}
@Mixin(targets="$($map.shot)",remap=false)
abstract class Grab {
    @Inject(method="$($map.grab)",at=@At("HEAD"),cancellable=true)
    private static void sacGrab(java.io.File dir,$wh @Coerce Object buffer,java.util.function.Consumer<Object> callback,CallbackInfo ci){
        if(Capture.grab(dir,buffer,callback))ci.cancel();
    }
}
@Mixin(targets="$($map.screen)",remap=false)
abstract class Chat {
    @Inject(method="$chatMethod",at=@At("HEAD"),cancellable=true)
    private void sacChat($chatArgs){$chatBody}
}
@Mixin(targets="$connection",remap=false)
abstract class Suggestions {
    @Inject(method="${dispatcher}()Lcom/mojang/brigadier/CommandDispatcher;",at=@At("RETURN"))
    private void sacSuggestions(CallbackInfoReturnable<CommandDispatcher<?>> cir){
        sac.CompletionTree.register(cir.getReturnValue());
    }
}
"@|Set-Content "$base/Hooks.java"
    $mixins|Set-Content "$out/sac.mixins.json"
    $entry|Set-Content "$base/Entry.java"
    $files=(Get-ChildItem ports/java/*.java).FullName
    & "$Jdk/bin/javac" -proc:none --release 8 -Xlint:-options -encoding UTF-8 -cp (($cp+$extra) -join ';') -d $out $shared $files "$base/Hooks.java" "$base/Entry.java"
    if($LASTEXITCODE){throw "compile $mc $loader"}
    Copy-Item resources/assets $out -Recurse
    $pack=switch($mc){"1.16.5"{6} "1.18.2"{8} "1.20.1"{15} default{34}}
    if($loader -ne "fabric"){@{pack=@{pack_format=$pack;description="Screenshot and Copy"}}|ConvertTo-Json|Set-Content "$out/pack.mcmeta"}
    $manifest="$base/MANIFEST.MF"
    "Manifest-Version: 1.0"|Set-Content $manifest -Encoding ascii
    if($loader -eq 'fabric'){
        @"
{"schemaVersion":1,"id":"sac","version":"$version+$mc","name":"Screenshot and Copy","environment":"client","entrypoints":{"client":["sac.Entry"]},"mixins":["sac.mixins.json"],"depends":{"fabricloader":">=0.12.0","minecraft":"$mc"}}
"@|Set-Content "$out/fabric.mod.json"
    }else{
        New-Item -Type Directory "$out/META-INF"|Out-Null
        $meta=(Get-Content metadata/neoforge.mods.toml -Raw).Replace('[26.1.2]',"[$mc]") -replace '(?m)^version="[^"]+"',"version=`"$version`""
        if($loader -eq 'forge'){
            $meta=$meta.Replace('type="required"','mandatory=true') -replace '(?s)\[\[mixins\]\].*?\[\[dependencies','[[dependencies'
            "MixinConfigs: sac.mixins.json"|Add-Content $manifest -Encoding ascii
            $meta|Set-Content "$out/META-INF/mods.toml"
        }else{$meta|Set-Content "$out/META-INF/neoforge.mods.toml"}
    }
    & "$Jdk/bin/jar" cfm "dist/screenshot-and-copy-$version+$mc-$loader.jar" $manifest -C $out .
    if($LASTEXITCODE){throw 'jar failed'}
    "$mc $loader OK"
}
}

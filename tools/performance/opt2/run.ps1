param(
    [Parameter(Mandatory=$true)][ValidatePattern('^[\w-]+$')][string]$Run,
    [Parameter(Mandatory=$true)][ValidateSet('coast','ship','ship-flood','sea')][string]$Scene,
    [ValidateSet('sodium','sdv','vanilla')][string]$Mode = 'sodium',
    [switch]$Baseline,
    [switch]$Gpu,
    [switch]$TimingOnly
)
$ErrorActionPreference='Stop'
if ($TimingOnly -and $Gpu) { throw 'Choose frame timing or the GPU/JFR profile.' }
$base = Join-Path (Get-Location) "build/opt2/runs/$Run"
if (Test-Path $base) { throw "Use a fresh run name: $base" }
if ($Baseline -and -not (Test-Path 'build/opt2/baseline-java/com/toin/piratesableseas/SableSeasMod.java')) {
    throw 'Copy the original src/main/java to build/opt2/baseline-java first.'
}
New-Item -ItemType Directory -Path "$base/saves","$base/mods" -Force | Out-Null
$world = if ($Scene -eq 'coast') { 'run/saves/Sable Seas Coastal QA' } else { 'run/saves/New World' }
Copy-Item -LiteralPath $world -Destination "$base/saves/OPT2" -Recurse
Copy-Item -LiteralPath run/config -Destination "$base/config" -Recurse
Copy-Item -LiteralPath 'run/shaderpacks' -Destination "$base/shaderpacks" -Recurse
Get-ChildItem run/mods -Filter '*.jar' | Where-Object {
    ($Mode -ne 'vanilla' -or $_.Name -notmatch '^(iris|sodium)-')
} | Copy-Item -Destination "$base/mods"
(Get-Content run/options.txt) -replace '^enableVsync:.*','enableVsync:false' -replace '^maxFps:.*','maxFps:260' -replace '^overrideWidth:.*','overrideWidth:854' -replace '^overrideHeight:.*','overrideHeight:480' -replace '^pauseOnLostFocus:.*','pauseOnLostFocus:false' | Set-Content "$base/options.txt"
$shaders = ($Mode -eq 'sdv').ToString().ToLowerInvariant()
$iris = (Get-Content "$base/config/iris.properties") -replace '^enableShaders=.*',"enableShaders=$shaders"
if ($Mode -eq 'sdv') {
    $iris = $iris -replace '^shaderPack=.*','shaderPack=superDuperVanilla (1).zip'
}
$iris | Set-Content "$base/config/iris.properties"
Get-FileHash "$world/level.dat","$base/saves/OPT2/level.dat","$base/options.txt","$base/config/sableseas-client.toml","$base/config/sableseas-common.toml","$base/config/iris.properties" | Format-List Path,Hash | Out-File "$base/setup.txt"
git rev-parse HEAD | Out-File "$base/git.txt"
git status --porcelain=v1 | Out-File "$base/git.txt" -Append
Get-FileHash "$base/mods/*.jar" | Format-List Path,Hash | Out-File "$base/mods.txt"
$properties = @("-Popt2Run=$Run", "-Popt2Scene=$Scene")
if ($Baseline) {
    $properties += '-Popt2Baseline=true'
    "compiled source: preserved baseline" | Out-File "$base/git.txt" -Append
    if (Test-Path 'build/opt2/baseline-head.txt') {
        Get-Content 'build/opt2/baseline-head.txt' | Out-File "$base/git.txt" -Append
    }
}
if ($Gpu) { $properties += '-Popt2Gpu=true' }
if ($TimingOnly) { $properties += '-Popt2TimingOnly=true' }
& ./gradlew.bat -I tools/performance/opt2/live.gradle @properties runClient --no-daemon --console=plain *> "$base/gradle.log"
exit $LASTEXITCODE

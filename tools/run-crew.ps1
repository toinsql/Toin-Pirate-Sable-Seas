param([Parameter(Mandatory)][string]$CrewRoot, [ValidatePattern('^[a-zA-Z0-9_-]+$')][string]$TrialId=(Get-Date -Format yyyyMMddHHmmss))
$ErrorActionPreference='Stop'
$root=(Resolve-Path -LiteralPath $CrewRoot).Path
$md=(Resolve-Path 'build/moddev').Path
if (!(Select-String -Path "$root/Bridge/eula.txt" -Pattern '^eula=true$' -Quiet)) {throw 'Missing server EULA acceptance'}
if ((Test-Path "$root/stop.txt") -or (Test-Path "$root/$TrialId.clock")) {throw 'Use a fresh trial ID and remove the stop marker first'}
function Start-CrewJvm([string]$role) {
    $path=Join-Path $root $role
    $vm=Join-Path $md "crew${role}RunVmArgs.txt"
    $prog=Join-Path $md "crew${role}RunProgramArgs.txt"
    $mem=if($role -eq 'Bridge'){'-Xmx1450m'}else{'-Xmx1800m'}
    $options=@('-Xms256m',$mem,'-XX:ActiveProcessorCount=3','-Dsableseas.traceMotion=true',
        "-Dsableseas.crewTrial=$TrialId",('-Djava.io.tmpdir="'+$path+'"'), '@launch.txt',('@"'+$vm+'"'),('@"'+$prog+'"'))
    if($role -eq 'Bridge'){ $options+=@('--world',("test-"+$TrialId)) }
    $proc=Start-Process -FilePath "$env:JAVA_HOME/bin/java.exe" -ArgumentList $options -WorkingDirectory $path -WindowStyle Hidden -RedirectStandardOutput "$path/$TrialId.log" -RedirectStandardError "$path/$TrialId.err" -PassThru
    Write-Host "$role PID $($proc.Id)"
    return $proc
}
$server=Start-CrewJvm Bridge
for ($i=0;$i -lt 120;$i++) {
    Start-Sleep -Seconds 1
    if ($server.HasExited) { throw 'Dedicated server exited before loading' }
    if (Select-String -Path "$root/Bridge/$TrialId.log" -SimpleMatch 'Done (' -Quiet) {break}
}
if ($i -eq 120) {throw 'Server startup timed out'}
$pilot=Start-CrewJvm Pilot
Start-Sleep -Seconds 6
$observer=Start-CrewJvm Observer

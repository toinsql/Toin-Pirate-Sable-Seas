param([string]$Run)
$ErrorActionPreference='Stop'
$base="build/opt2/runs/$Run"
function Stats([string]$File) {
    $values = @(Get-Content "$base/$File" | ForEach-Object { [long]$_ } | Sort-Object)
    $n = $values.Count
    if ($n -eq 0) { throw "Empty sample in $File" }
    $middle = [int][math]::Floor($n / 2)
    $median = if ($n % 2) { $values[$middle] } else { ($values[$middle - 1] + $values[$middle]) / 2 }
    [PSCustomObject]@{
        Run=$Run
        File=$File
        N=$n
        MedianMs=[math]::Round($median/1e6,3)
        P95Ms=[math]::Round($values[[int][math]::Ceiling($n*0.95)-1]/1e6,3)
        P99Ms=[math]::Round($values[[int][math]::Ceiling($n*0.99)-1]/1e6,3)
        MeanRate=[math]::Round($n/35.0,3)
    }
}
Stats frames.csv
Stats ticks.csv
if (Test-Path "$base/gpu.csv") { Stats gpu.csv }
if (Test-Path "$base/render-cpu.csv") { Stats render-cpu.csv }

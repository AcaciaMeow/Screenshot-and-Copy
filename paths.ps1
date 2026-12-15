# Resolve the parent of the launcher profiles. Explicit -Root remains authoritative.
function Get-SacClientsRoot {
    if ($env:SAC_CLIENTS) { return $env:SAC_CLIENTS }
    $config = Join-Path $PSScriptRoot 'deploy/instances.txt'
    if (Test-Path -LiteralPath $config) {
        foreach ($line in Get-Content -LiteralPath $config -Encoding UTF8) {
            if ($line -match '^\s*root\s*=\s*(.+?)\s*$') {
                return [IO.Path]::GetFullPath($Matches[1], (Split-Path -Parent $config))
            }
        }
    }
    throw 'Specify -Root or set SAC_CLIENTS to the parent of the launcher profiles.'
}
function Get-SacJdk {
    if ($env:SAC_JDK) { return $env:SAC_JDK }
    if ($env:JAVA_HOME) { return $env:JAVA_HOME }
    return Split-Path -Parent (Split-Path -Parent (Get-Command javac -ErrorAction Stop).Source)
}

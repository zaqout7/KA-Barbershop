param([Parameter(Mandatory = $true)][string]$Zip)

$ErrorActionPreference = 'Stop'
$testRoot = Join-Path ([IO.Path]::GetTempPath()) ('KA Windows Smoke ' + [guid]::NewGuid())
$distribution = Join-Path $testRoot 'Extracted distribution'
$process = $null
$application = $null
New-Item -ItemType Directory -Path $testRoot | Out-Null
try {
    Expand-Archive -LiteralPath $Zip -DestinationPath $distribution
    $launcher = Join-Path $distribution 'START.bat'
    Push-Location -LiteralPath $testRoot
    try {
        & $launcher --check-java
        if ($LASTEXITCODE -ne 0) { throw 'The launcher did not find Java 21 in the installed environment.' }

        $env:Path = "$env:SystemRoot\System32"
        $env:JAVA_HOME = ''
        $env:LOCALAPPDATA = Join-Path $testRoot 'Empty user profile'
        Remove-Item Env:KA_DB_URL, Env:KA_DB_USER, Env:KA_DB_PASSWORD -ErrorAction SilentlyContinue
        & $launcher --check-java
        if ($LASTEXITCODE -ne 0) { throw 'The offline launcher did not find its included Java.' }

        $stdout = Join-Path $testRoot 'launcher.out'
        $stderr = Join-Path $testRoot 'launcher.err'
        $process = Start-Process -FilePath $env:ComSpec -ArgumentList "/d /c `"`"$launcher`"`"" `
            -WorkingDirectory $testRoot -RedirectStandardOutput $stdout -RedirectStandardError $stderr -PassThru
        $ready = $false
        $managed = Join-Path $env:LOCALAPPDATA 'KA-Barbershop\managed-postgres'
        for ($attempt = 0; $attempt -lt 60; $attempt++) {
            if ($process.HasExited) { break }
            $children = Get-CimInstance Win32_Process -Filter "ParentProcessId = $($process.Id) AND Name = 'java.exe'"
            foreach ($child in $children) {
                $application = Get-Process -Id $child.ProcessId -ErrorAction SilentlyContinue
                if ($application -and $application.MainWindowTitle -eq 'K&A Barbershop' -and
                    (Test-Path (Join-Path $managed 'data\postmaster.pid'))) { $ready = $true; break }
            }
            if ($ready) { break }
            Start-Sleep -Seconds 1
        }
        if (-not $ready) {
            Get-Content -LiteralPath $stdout, $stderr
            Get-ChildItem -LiteralPath $env:TEMP -Filter 'KA-Barbershop-startup-*.log' |
                Sort-Object LastWriteTime -Descending | Select-Object -First 1 | Get-Content
            if (Test-Path (Join-Path $managed 'postgres.log')) {
                Get-Content (Join-Path $managed 'postgres.log')
            }
            if (Test-Path (Join-Path $managed 'postgres-server.log')) {
                Get-Content (Join-Path $managed 'postgres-server.log')
            }
            throw 'The offline launcher did not start Swing and its own PostgreSQL.'
        }
        Write-Output 'Windows launcher found bundled Java and started Swing and bundled PostgreSQL from the space-containing extraction path.'
    } finally {
        Pop-Location
    }
} finally {
    if ($application -and -not $application.HasExited -and $application.CloseMainWindow()) {
        $null = $application.WaitForExit(25000)
    }
    if ($process -and -not $process.WaitForExit(5000)) {
        try {
            $process.Kill($true)
        } catch {
            if (-not $process.HasExited) { throw }
        }
        if (-not $process.WaitForExit(5000)) {
            throw 'The test launcher did not close.'
        }
    }
    Remove-Item -LiteralPath $testRoot -Recurse -Force
}

param([Parameter(Mandatory = $true)][string]$Zip)

$ErrorActionPreference = 'Stop'
$testRoot = Join-Path ([IO.Path]::GetTempPath()) ('KA Windows Smoke ' + [guid]::NewGuid())
$distribution = Join-Path $testRoot 'Extracted distribution'
$process = $null
New-Item -ItemType Directory -Path $testRoot | Out-Null
try {
    Expand-Archive -LiteralPath $Zip -DestinationPath $distribution
    $launcher = Join-Path $distribution 'START.bat'
    Push-Location -LiteralPath $testRoot
    try {
        & $launcher --check-java
        if ($LASTEXITCODE -ne 0) { throw 'The launcher did not find Java 21 in the installed environment.' }

        $savedPath = $env:Path
        $savedJavaHome = $env:JAVA_HOME
        try {
            $env:Path = "$env:SystemRoot\System32"
            $env:JAVA_HOME = ''
            $missing = & $launcher --check-java
            if ($LASTEXITCODE -ne 2 -or "$missing" -notmatch 'Java was not found') {
                throw 'The missing-Java message or exit code was incorrect.'
            }
        } finally {
            $env:Path = $savedPath
            $env:JAVA_HOME = $savedJavaHome
        }

        $stdout = Join-Path $testRoot 'launcher.out'
        $stderr = Join-Path $testRoot 'launcher.err'
        $process = Start-Process -FilePath $env:ComSpec -ArgumentList "/d /c `"`"$launcher`"`"" `
            -WorkingDirectory $testRoot -RedirectStandardOutput $stdout -RedirectStandardError $stderr -PassThru
        $ready = $false
        for ($attempt = 0; $attempt -lt 30; $attempt++) {
            if ($process.HasExited) { break }
            $children = Get-CimInstance Win32_Process -Filter "ParentProcessId = $($process.Id) AND Name = 'java.exe'"
            foreach ($child in $children) {
                $application = Get-Process -Id $child.ProcessId -ErrorAction SilentlyContinue
                if ($application -and $application.MainWindowTitle -eq 'K&A Barbershop') { $ready = $true; break }
            }
            if ($ready) { break }
            Start-Sleep -Seconds 1
        }
        if (-not $ready) {
            Get-Content -LiteralPath $stdout, $stderr
            Get-ChildItem -LiteralPath $env:TEMP -Filter 'KA-Barbershop-startup-*.log' |
                Sort-Object LastWriteTime -Descending | Select-Object -First 1 | Get-Content
            throw 'The launcher did not open the K&A Barbershop Swing window.'
        }
        Write-Output 'Windows launcher found Java, handled missing Java, and opened Swing from the space-containing extraction path.'
    } finally {
        Pop-Location
    }
} finally {
    if ($process -and -not $process.HasExited) {
        & taskkill.exe /PID $process.Id /T /F | Out-Null
        $process.WaitForExit()
    }
    Remove-Item -LiteralPath $testRoot -Recurse -Force
}

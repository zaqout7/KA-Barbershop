# The Windows GitHub Actions runner already includes PostgreSQL under PGBIN.
$ErrorActionPreference = 'Stop'
$pgBin = $env:PGBIN
if (-not $pgBin -and (Test-Path "$env:ProgramFiles\PostgreSQL")) {
    $pgBin = Get-ChildItem "$env:ProgramFiles\PostgreSQL" -Directory | Sort-Object Name -Descending |
        ForEach-Object { Join-Path $_.FullName 'bin' } |
        Where-Object { Test-Path (Join-Path $_ 'initdb.exe') } | Select-Object -First 1
}
if (-not $pgBin -or -not (Test-Path (Join-Path $pgBin 'initdb.exe'))) {
    throw 'The Windows runner must provide native PostgreSQL binaries.'
}

function Invoke-Postgres([string]$program, [string[]]$arguments) {
    & (Join-Path $pgBin "$program.exe") @arguments
    if ($LASTEXITCODE -ne 0) { throw "$program exited with code $LASTEXITCODE" }
}

$scratch = Join-Path ([IO.Path]::GetTempPath()) ('KA-Postgres-' + [guid]::NewGuid())
$data = Join-Path $scratch 'data'
$log = Join-Path $scratch 'postgres.log'
$passwordFile = Join-Path $scratch 'initial-password'
New-Item -ItemType Directory -Path $scratch | Out-Null
try {
    $listener = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, 0)
    $listener.Start()
    $port = $listener.LocalEndpoint.Port
    $listener.Stop()
    $dbPassword = [guid]::NewGuid().ToString('N')
    [IO.File]::WriteAllText($passwordFile, "$dbPassword`n")
    Invoke-Postgres 'initdb' @('-D', $data, '-U', 'postgres', '--auth=scram-sha-256', '--encoding=UTF8', '--no-locale', "--pwfile=$passwordFile")
    Remove-Item -LiteralPath $passwordFile
    Invoke-Postgres 'pg_ctl' @('-D', $data, '-l', $log, '-o', "-h 127.0.0.1 -p $port", '-w', 'start')

    $env:PGPASSWORD = $dbPassword
    $connection = @('-h', '127.0.0.1', '-p', "$port", '-U', 'postgres')
    Invoke-Postgres 'createdb' ($connection + @('ka_foundation'))
    Invoke-Postgres 'psql' ($connection + @('-d', 'ka_foundation', '-X', '-v', 'ON_ERROR_STOP=1', '-1',
        '-f', 'creatingAndAlter.sql', '-f', 'insertStatments.sql'))
    Remove-Item Env:PGPASSWORD
    $env:KA_DB_URL = "jdbc:postgresql://127.0.0.1:$port/ka_foundation"
    $env:KA_DB_USER = 'postgres'
    $env:KA_DB_PASSWORD = $dbPassword
    & java -cp 'target/test-classes;target/KA-Barbershop.jar' com.kabarbershop.desktop.ManagedStartupIntegration target/KA-Barbershop.jar
    if ($LASTEXITCODE -ne 0) { throw "Windows managed database integration exited with code $LASTEXITCODE" }
    & java -cp 'target/test-classes;target/KA-Barbershop.jar' com.kabarbershop.desktop.DatabaseStartupIntegration target/KA-Barbershop.jar
    if ($LASTEXITCODE -ne 0) { throw "Windows connection integration exited with code $LASTEXITCODE" }
} finally {
    if (Test-Path (Join-Path $data 'postmaster.pid')) {
        Invoke-Postgres 'pg_ctl' @('-D', $data, '-m', 'fast', '-w', 'stop')
    }
    Remove-Item -LiteralPath $scratch -Recurse -Force
}

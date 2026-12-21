[CmdletBinding()]
param(
    [ValidateSet('Smoke','All')][string]$Scenario = 'Smoke',
    [switch]$PackagedOtp,
    [switch]$Concurrency,
    [switch]$Demo,
    [string]$TimingsPath
)
$ErrorActionPreference = 'Stop'
if ($Concurrency -and ($Demo -or $Scenario -ne 'All')) {
    throw 'La prueba de concurrencia requiere -Scenario All sin -Demo.'
}
if ($TimingsPath) {
    if ($Demo -or $Concurrency -or $Scenario -ne 'All') {
        throw 'La medición requiere -Scenario All sin Demo ni Concurrency.'
    }
    $TimingsPath = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($TimingsPath)
    if ((Test-Path -LiteralPath $TimingsPath) -or !(Test-Path -LiteralPath (Split-Path $TimingsPath) -PathType Container)) {
        throw 'Usá un archivo nuevo en un directorio existente.'
    }
}
$project = 'iwverify' + [guid]::NewGuid().ToString('N').Substring(0,10)
$root = (Resolve-Path "$PSScriptRoot/../..").Path
Set-Location $root

function New-LoopbackPort {
    $listener = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, 0)
    $listener.Start()
    try { return $listener.LocalEndpoint.Port } finally { $listener.Stop() }
}

$overrides = @('-f', 'deploy/scripts/compose-tests/compose.transfer-test.yml')
if (!$Demo) {
    $overrides += @('-f', 'deploy/compose.transfer-kafka.yml', '-f', 'deploy/compose.transfer.yml')
}

function Invoke-Stack {
    $model | docker compose --project-directory $root -p $project -f - @overrides @args
    if ($LASTEXITCODE -ne 0) { throw "Falló Compose en $project" }
}

function Read-Database([string]$db,[string]$query) {
    $answer = Invoke-Stack exec -T postgres psql -U postgres -d "interwallets_$db" -At -v ON_ERROR_STOP=1 -c $query
    return $answer
}

$env:WEB_PORT = New-LoopbackPort
$env:KEYCLOAK_PORT = New-LoopbackPort
$env:WEB_PUBLIC_URL = "http://localhost:$env:WEB_PORT"
$env:KEYCLOAK_PUBLIC_URL = "http://keycloak:$env:KEYCLOAK_PORT"
$env:IW_REALM_DIR = "$root/apps/backend/docker/transfer-realm"
$realm = Get-Content -Raw "$env:IW_REALM_DIR/realm-interwallets.json" | ConvertFrom-Json
$env:TRANSFER_PRIMARY_SUBJECT = ($realm.users | Where-Object username -eq 'wallet.user').id
$env:TRANSFER_SECONDARY_SUBJECT = ($realm.users | Where-Object username -eq 'wallet.second').id
$env:TRANSFER_READER_SUBJECT = ($realm.users | Where-Object username -eq 'wallet.reader').id
$env:TRANSFER_INTEGRATED = (!$Demo).ToString().ToLowerInvariant()
$env:KAFKA_FUNCTIONS = ''
$env:IW_PLAYWRIGHT = Join-Path (npm root -g) '@playwright/cli/node_modules/playwright'
foreach ($name in 'AUTH_SECRET','TRANSFER_CLIENT_SECRET','KEYCLOAK_ADMIN_PASSWORD','INTERWALLETS_WEB_CLIENT_SECRET',
        'INTERWALLETS_TEST_USER_PASSWORD','IW_BROKER_ADMIN','IW_BROKER_TRANSFER','IW_BROKER_AUDIT') {
    [Environment]::SetEnvironmentVariable($name,[guid]::NewGuid().ToString('N'),'Process')
}
$keys = node -e "const k=require('crypto').generateKeyPairSync('ed25519');for(const [n,type] of [['privateKey','pkcs8'],['publicKey','spki']])console.log(k[n].export({format:'der',type}).toString('base64'))"
$env:TRANSFER_GRANT_PRIVATE_KEY=$keys[0]
$env:TRANSFER_GRANT_PUBLIC_KEY=$keys[1]

./gradlew.bat bootJar :backend:keycloak-otp:jar --console=plain
if ($LASTEXITCODE -ne 0) { throw 'No se pudieron construir los servicios' }
docker compose -p iwtransferverify build web
if ($LASTEXITCODE -ne 0) { throw 'No se pudo construir la web' }

# Normalizar los include antes de aplicar el perfil aislado. El modelo solo vive en memoria.
$config = docker compose -p $project --profile sims -f compose.yml config --format json | ConvertFrom-Json -AsHashtable
if ($LASTEXITCODE -ne 0) { throw 'Compose inválido' }
if ($PackagedOtp) {
    docker build --target keycloak-otp -t iwverify-keycloak:phase73 -f apps/backend/Dockerfile .
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo construir Keycloak con OTP' }
    $config.services.keycloak.image = 'iwverify-keycloak:phase73'
    $config.services.keycloak.command = @('start', '--import-realm')
    $config.services.keycloak.volumes = @($config.services.keycloak.volumes |
        Where-Object { $_.target -ne '/opt/keycloak/providers' })
}
foreach ($name in $config.services.Keys) {
    $service = $config.services[$name]
    $service.Remove('container_name')
    $service.Remove('profiles')
    if ($Demo -and $name.StartsWith('sim-')) { $service.profiles = @('sims') }
    if ($name -ne 'web') { $service.Remove('ports') }
    if ($name -eq 'web') {
        $service.Remove('build')
        $service.image = 'iwtransferverify-web:latest'
    } elseif ($service.build) {
        $service.Remove('build')
        $module = if ($name.StartsWith('sim-')) { "simulators/$name" } else { $name }
        $jar = Get-Item "apps/backend/$module/build/libs/$name-0.1.0-SNAPSHOT.jar"
        $service.image = 'eclipse-temurin:25.0.5.1_2-jre-noble'
        $service.volumes = @(@{type='bind';source=$jar.FullName;target='/app.jar';read_only=$true})
        $service.entrypoint = @('java','-Xmx224m','-XX:ActiveProcessorCount=2','-jar','/app.jar')
        $port = if ($name -eq 'eureka-server') { '8761' } else { [regex]::Match(($service.healthcheck.test -join ' '),'localhost:(\d+)').Groups[1].Value }
        $service.healthcheck = @{test=@('CMD','bash','-c',"</dev/tcp/localhost/$port");interval='5s';timeout='5s';retries=50}
        if ($service.environment.EUREKA_URL) {
            $service.environment.EUREKA_INSTANCE_LEASE_RENEWAL_INTERVAL_IN_SECONDS='5'
            $service.environment.EUREKA_CLIENT_REGISTRY_FETCH_INTERVAL_SECONDS='5'
        }
    }
}
$model = ($config | ConvertTo-Json -Depth 60 -Compress)
Write-Host "Proyecto aislado $project"
try {
    Invoke-Stack up -d --no-build --wait --wait-timeout 360
    Start-Sleep -Seconds 22
    $response = Invoke-WebRequest "$env:WEB_PUBLIC_URL/api/bff/transfers/accounts" -SkipHttpErrorCheck
    if ($response.StatusCode -ne 401) { throw 'La ruta de cuentas debe exigir autenticación' }
    $options = if ($Concurrency) { 'concurrency' } else { 'standard' }
    $previousTimings = $env:IW_TRANSFER_TIMINGS
    $tempTimings = Join-Path ([IO.Path]::GetTempPath()) "$project.json"
    try {
        $env:IW_TRANSFER_TIMINGS = if ($TimingsPath) { $tempTimings } else { $null }
        $ids = @(node "$PSScriptRoot/transfer-flow.js" $Scenario $options)
    } finally {
        $env:IW_TRANSFER_TIMINGS = $previousTimings
    }
    if ($LASTEXITCODE -ne 0) { throw 'Falló el recorrido del navegador' }
    if ($ids.Count -ne $(if($Scenario -eq 'All'){6}else{1})) { throw 'Faltan operaciones' }
    if ($TimingsPath -and @($ids | Sort-Object -Unique).Count -ne 6) {
        throw 'Las mediciones requieren seis órdenes distintas.'
    }
    foreach ($value in $ids) {
        if ($value -eq 'DEMO') {
            $found = Read-Database transfer 'SELECT count(*) FROM transfer_order'
            if ($found -eq 0) { throw 'No se acreditó una única transferencia persistente' }
            throw 'El control negativo creó una orden inesperada'
        }
        $id = [guid]::Parse($value)
        $count = Read-Database transfer "SELECT count(*) FROM transfer_order WHERE id='$id' AND status='COMPLETED' AND amount=100"
        if ($count -ne 1) { throw 'No se acreditó una única transferencia persistente' }
        foreach ($type in 'DEBIT','CREDIT') {
            $ref = [guid]::Parse((Read-Database transfer "SELECT id FROM transfer_leg WHERE order_id='$id' AND type='$type' AND status='CONFIRMED'"))
            $matchesFound = 0
            foreach ($db in 'sim_a','sim_b') {
                $movement = if ($db -eq 'sim_a') {
                    'sim_a_movement m ON m.id=r.receipt AND m.account_id=r.account AND m.amount=100 AND m.direction=r.kind AND m.currency=r.currency'
                } else {
                    "wallet_txn m ON m.txn=r.receipt AND m.acct=r.account AND m.amt_minor=10000 AND m.kind=left(r.kind,1) AND m.ccy=r.currency"
                }
                $matchesFound += [int](Read-Database $db "SELECT count(*) FROM operation_receipt r JOIN $movement WHERE r.reference='$ref' AND r.kind='$type' AND r.status='CONFIRMED' AND r.cents=10000")
            }
            if ($matchesFound -ne 1) { throw "Cantidad incorrecta de comprobantes $type" }
        }
        $correlation = [guid]::Parse((Read-Database transfer "SELECT correlation_id FROM transfer_order WHERE id='$id'"))
        $deadline = (Get-Date).AddSeconds(90)
        do {
            $sequences = Read-Database audit "SELECT string_agg(event_sequence::text,',' ORDER BY event_sequence) FROM audit_event WHERE resource_ref='$id' AND trace_id='$correlation'"
            if ($sequences -eq '1,2,3') { break }
            Start-Sleep -Seconds 2
        } while ((Get-Date) -lt $deadline)
        if ($sequences -ne '1,2,3') { throw 'Auditoría incompleta' }
        Write-Host "Orden $id verificada con débito, crédito y tres eventos"
    }
    if ($Concurrency) {
        # The six round trips above leave the initial USD balances unchanged.
        $orders = Read-Database transfer "SELECT string_agg(status, ',' ORDER BY status) FROM transfer_order WHERE amount=300 AND currency='USD'"
        $source = Read-Database sim_a "SELECT available_amount=180 FROM sim_a_balance WHERE account_id='A-0002'"
        $target = Read-Database sim_b "SELECT ledger_minor=1017654 FROM wallet_balance WHERE acct='B10001'"
        $debits = Read-Database sim_a "SELECT count(*) FROM sim_a_movement WHERE account_id='A-0002' AND amount=300 AND direction='DEBIT' AND currency='USD'"
        $credits = Read-Database sim_b "SELECT count(*) FROM wallet_txn WHERE acct='B10001' AND amt_minor=30000 AND kind='C' AND ccy='USD'"
        if ($orders -ne 'COMPLETED,REJECTED' -or $source -ne 't' -or $target -ne 't' -or
                $debits -ne 1 -or $credits -ne 1) {
            throw 'RF-30. Las órdenes, los movimientos o los saldos no coinciden.'
        }
        Write-Host 'RF-30 verificado. Dos órdenes, un único débito y crédito de USD 300, saldos USD 180 y USD 10176,54.'
    }
    if ($TimingsPath) {
        $samples = Get-Content -LiteralPath $tempTimings -Raw | ConvertFrom-Json
        if ($samples.Count -ne 6) { throw 'Medición incompleta' }
        [IO.File]::Copy($tempTimings, $TimingsPath, $false)
    }
} catch {
    foreach ($name in 'web','keycloak','transfer-service','integration-service','audit-service','consent-service','api-gateway') {
        $messages = docker logs "$project-$name-1" 2>&1 | Select-String 'Caused by:|ERROR|WARN|refused:|Connection refused|Unable to resolve' | Select-Object -Last 6
        foreach ($entry in $messages) {
            if ($entry.Line -match '(?i)password|token|secret|bearer|cookie|credential|code=|redirect_uri|jaas') { continue }
            Write-Host "$name $($entry.Line.Substring(0,[Math]::Min(300,$entry.Line.Length)))"
        }
    }
    throw
} finally {
    try {
        Invoke-Stack down --volumes --remove-orphans
    } finally {
        if ($TimingsPath -and $tempTimings -and (Test-Path -LiteralPath $tempTimings)) {
            Remove-Item -LiteralPath $tempTimings
        }
    }
}

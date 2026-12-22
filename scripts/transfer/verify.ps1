[CmdletBinding()]
param(
    [ValidateSet('Smoke','All')][string]$Scenario = 'Smoke',
    [switch]$PackagedOtp,
    [switch]$Concurrency,
    [switch]$Demo,
    [switch]$AuditEvidence,
    [switch]$PrivacyEvidence,
    [string]$TimingsPath
)
$ErrorActionPreference = 'Stop'
if ($PrivacyEvidence) {
    if ($Scenario -ne 'All') { throw 'T-05 requiere -Scenario All' }
    $AuditEvidence = $true
}
if ($AuditEvidence -and ($Demo -or $Concurrency)) {
    throw 'La verificación de auditoría requiere transferencias integradas sin concurrencia.'
}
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
$overrides += @('-f', 'deploy/compose.tls.yml')

function Invoke-Stack {
    $model | docker compose --project-directory $root -p $project -f - @overrides @args
    if ($LASTEXITCODE -ne 0) { throw "Falló Compose en $project" }
}

function Read-Database([string]$db,[string]$query) {
    $answer = Invoke-Stack exec -T postgres psql -U postgres -d "interwallets_$db" -At -v ON_ERROR_STOP=1 -c $query
    return $answer
}

function Test-Transport {
    $js = Get-Content "$PSScriptRoot/check-transport.cjs" -Raw
    $mode = if ($Demo) { 'demo' } else { 'active' }
    docker exec "$project-web-1" node -e $js $env:KEYCLOAK_PORT $mode
    if ($LASTEXITCODE) { throw 'Falló la comprobación TLS de la red de aplicación' }
    if (!$Demo) {
        docker run --rm --network "${project}_transfer-events" --mount "type=bind,source=$env:IW_TLS_DIR/ca.crt,target=/run/ca.crt,readonly" --entrypoint /usr/local/bin/node iwtransferverify-web:latest -e $js private
        if ($LASTEXITCODE) { throw 'Falló TLS en el broker privado' }
    }
    $channels = Read-Database consent "SELECT count(*),count(*) FILTER (WHERE ssl),count(DISTINCT datname) FROM pg_stat_ssl JOIN pg_stat_activity USING(pid) WHERE client_addr IS NOT NULL"
    $minimum = if ($Demo) { 5 } else { 8 }
    if ($channels -notmatch '^(\d+)\|(\d+)\|(\d+)$' -or $Matches[1] -ne $Matches[2] -or [int]$Matches[3] -lt $minimum) {
        throw 'Falta cobertura TLS en PostgreSQL'
    }
    $summary = "RNF04 postgresTCP=$($Matches[1]) encrypted=$($Matches[2]) databases=$($Matches[3])"
    $denial = docker exec "$project-postgres-1" psql 'host=postgres user=postgres dbname=postgres sslmode=disable' -w -At -c 'SELECT 1' 2>&1
    if (!$LASTEXITCODE -or ($denial -join ' ') -notmatch 'pg_hba.conf rejects connection') {
        throw 'No se confirmó el rechazo de PostgreSQL sin TLS'
    }
    Write-Host "$summary postgresPlainRejected=true"
}

function Test-GatewayArchive {
    # Read only this disposable project's topic, as the audit principal. Never echo the records.
    $broker = "$project-transfer-kafka-1"
    $topic = docker exec $broker /opt/kafka/bin/kafka-configs.sh --bootstrap-server transfer-kafka:9092 --command-config /tmp/admin.properties --entity-type topics --entity-name gateway.access --describe
    if ($LASTEXITCODE -or ($topic -join ' ') -notmatch 'retention.ms=2592000000\b' -or
        ($topic -join ' ') -notmatch 'cleanup.policy=delete') { throw 'Retención del archivo incorrecta' }
    $offset = docker exec $broker /opt/kafka/bin/kafka-get-offsets.sh --bootstrap-server transfer-kafka:9092 --command-config /tmp/admin.properties --topic gateway.access --time latest
    if ($LASTEXITCODE -or $offset -notmatch '^gateway\.access:0:(\d+)$') { throw 'Falta el archivo del gateway' }
    $size = [int]$Matches[1]
    if ($size -lt 1) { throw 'El gateway no archivó el rechazo' }
    docker restart "$project-api-gateway-1" | Out-Null
    if ($LASTEXITCODE) { throw 'Falló el reinicio del gateway' }
    $reader = @'
set -eu
umask 077
cfg=$(mktemp)
trap 'rm -f "$cfg"' EXIT
printf 'security.protocol=SASL_SSL\nsasl.mechanism=PLAIN\nsasl.jaas.config=org.apache.kafka.common.security.plain.PlainLoginModule required username="audit" password="%s";\n' "$IW_BROKER_AUDIT" > "$cfg"
/opt/kafka/bin/kafka-console-consumer.sh --bootstrap-server transfer-kafka:9092 --consumer.config "$cfg" --group audit-gateway-v1 --topic gateway.access --from-beginning --consumer-property enable.auto.commit=false --max-messages "$1" --timeout-ms 15000
'@
    $records = @(docker exec -e IW_BROKER_AUDIT $broker bash -ec ($reader.Replace("`r","")) bash $size)
    if ($LASTEXITCODE -or $records.Count -ne $size) { throw 'No se pudo recuperar el archivo tras el reinicio' }
    if (@($records -notmatch '^access_audit at=\S+ sub=(unknown|[a-f0-9-]{36}) method=[A-Z]+ area=[a-z]+ status=40[13] request=[a-zA-Z0-9-]+$').Count) {
        throw 'Formato inesperado en los rechazos archivados'
    }
    if (!($records -match 'status=401 ') -or ($Scenario -eq 'All' -and !($records -match 'status=403 '))) {
        throw 'No se encontraron los rechazos previstos'
    }
    Write-Host "OE4 gatewayArchive=$size retentionDays=30 recoveredAfterRestart=true"
}

$env:WEB_PORT = New-LoopbackPort
$env:KEYCLOAK_PORT = New-LoopbackPort
$env:WEB_PUBLIC_URL = "https://localhost:$env:WEB_PORT"
$env:KEYCLOAK_PUBLIC_URL = "https://keycloak:$env:KEYCLOAK_PORT"
$env:IW_KEYCLOAK_TLS_PORT = $env:KEYCLOAK_PORT
$env:IW_TLS_DIR = Join-Path ([IO.Path]::GetTempPath()) $project
$env:IW_TLS_WEB_MODULE = (Resolve-Path deploy/scripts/web-tls.cjs).Path
$env:IW_REALM_DIR = "$root/apps/backend/docker/transfer-realm"
$realm = Get-Content -Raw "$env:IW_REALM_DIR/realm-interwallets.json" | ConvertFrom-Json
$env:TRANSFER_PRIMARY_SUBJECT = ($realm.users | Where-Object username -eq 'wallet.user').id
$env:TRANSFER_SECONDARY_SUBJECT = ($realm.users | Where-Object username -eq 'wallet.second').id
$env:TRANSFER_READER_SUBJECT = ($realm.users | Where-Object username -eq 'wallet.reader').id
$env:TRANSFER_INTEGRATED = (!$Demo).ToString().ToLowerInvariant()
$env:KAFKA_FUNCTIONS = ''
$env:CONSENT_REFERENCE_KEY = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
$env:QUERY_MOVEMENT_KEY = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
$env:TRANSFER_REFERENCE_KEY = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
$env:ACCESS_RETENTION_MS = '2592000000'
$env:IW_PLAYWRIGHT = Join-Path (npm root -g) '@playwright/cli/node_modules/playwright'
foreach ($name in 'AUTH_SECRET','TRANSFER_CLIENT_SECRET','KEYCLOAK_ADMIN_PASSWORD','INTERWALLETS_WEB_CLIENT_SECRET',
        'INTERWALLETS_TEST_USER_PASSWORD','IW_BROKER_ADMIN','IW_BROKER_TRANSFER','IW_BROKER_CONSENT','IW_BROKER_GATEWAY','IW_BROKER_AUDIT') {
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
$traced = @('api-gateway','consent-service','query-service','integration-service','transfer-service','audit-service','sim-a','sim-b','sim-c')
if ($PrivacyEvidence) {
    foreach ($name in $traced) {
        $settings = $config.services[$name].environment
        $settings.TRACING_EXPORT_ENABLED = 'true'
        $settings.TRACING_SAMPLE_RATE = '1.0'
        $settings.MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT = "https://web:4318/v1/traces/$name"
        $settings.MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_SCHEDULEDELAY = '1s'
    }
}
$model = ($config | ConvertTo-Json -Depth 60 -Compress)
Write-Host "Proyecto aislado $project"
try {
    New-Item -ItemType Directory -Path $env:IW_TLS_DIR -ErrorAction Stop | Out-Null
    (Get-Content deploy/scripts/issue-tls.sh -Raw).Replace("`r","") | docker run -i --rm --network none --tmpfs /tmp -e APP_DOMAIN=localhost -e AUTH_DOMAIN=keycloak --mount "type=bind,source=$env:IW_TLS_DIR,target=/out" eclipse-temurin:25.0.5.1_2-jre-noble bash -s
    if ($LASTEXITCODE) { throw 'Falló la emisión de certificados efímeros' }
    $env:NODE_EXTRA_CA_CERTS = Join-Path $env:IW_TLS_DIR 'ca.crt'
    Invoke-Stack up -d --no-build --wait --wait-timeout 360
    if ($PrivacyEvidence) {
        $privacyScript = Get-Content "$PSScriptRoot/privacy-check.js" -Raw
        docker exec -d "$project-web-1" node -e $privacyScript traces
        if ($LASTEXITCODE) { throw 'Falló el inicio del receptor de trazas T-05' }
    }
    Start-Sleep -Seconds 22
    Test-Transport
    if ($PrivacyEvidence) {
        Invoke-Stack exec -T web node -e "fetch('https://sim-c:9003/api/cuentas/10001/saldo').then(r=>process.exit(r.ok?0:1))"
    }
    node -e "fetch(process.env.WEB_PUBLIC_URL+'/api/bff/transfers/accounts').then(r=>process.exit(r.status===401?0:1))"
    if ($LASTEXITCODE) { throw 'La ruta de cuentas debe exigir autenticación' }
    if ($AuditEvidence) {
        $probe = "fetch('https://api-gateway:8080/api/transfers/accounts').then(r=>process.exit(r.status===401?0:1))"
        Invoke-Stack exec -T web node -e $probe
    }
    $options = if ($Concurrency) { 'concurrency' } else { 'standard' }
    $previousTimings = $env:IW_TRANSFER_TIMINGS
    $tempTimings = Join-Path ([IO.Path]::GetTempPath()) "$project.json"
    try {
        $env:IW_TRANSFER_TIMINGS = if ($TimingsPath) { $tempTimings } else { $null }
        $auditMode = if ($PrivacyEvidence) { 'privacy' } elseif ($AuditEvidence) { 'audit' } else { 'normal' }
        $ids = @(node "$PSScriptRoot/transfer-flow.js" $Scenario $options $auditMode)
    } finally {
        $env:IW_TRANSFER_TIMINGS = $previousTimings
    }
    $responseFinding = $PrivacyEvidence -and $LASTEXITCODE -eq 5
    if ($LASTEXITCODE -ne 0 -and !$responseFinding) { throw 'Falló el recorrido del navegador' }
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
        if ($AuditEvidence) {
            $actor = [guid]::Parse($env:TRANSFER_PRIMARY_SUBJECT)
            $owner = Read-Database transfer "SELECT count(*) FROM transfer_order WHERE id='$id' AND user_sub='$actor' AND correlation_id='$correlation'"
            if ($owner -ne 1) { throw 'La orden no se atribuye al usuario de la sesión' }
            $timeline = Read-Database audit "SELECT string_agg(action || ':' || outcome, ',' ORDER BY event_sequence) FROM audit_event WHERE resource_ref='$id' AND trace_id='$correlation' AND occurred_at IS NOT NULL"
            if ($timeline -ne 'TransferCreated:CREATED,TransferDebited:DEBITED,TransferCompleted:COMPLETED') {
                throw 'Acciones o resultados de auditoría inesperados'
            }
            $outboxIds = Read-Database transfer "SELECT string_agg(id::text, ',' ORDER BY id) FROM outbox_event WHERE aggregate_id='$id'"
            $auditIds = Read-Database audit "SELECT string_agg(id::text, ',' ORDER BY id) FROM audit_event WHERE resource_ref='$id'"
            if (!$outboxIds -or $outboxIds -ne $auditIds) { throw 'Eventos de outbox y auditoría distintos' }
        }
        Write-Host "Orden $id verificada con débito, crédito y tres eventos"
    }
    if ($AuditEvidence) {
        $loginCount = Read-Database keycloak "SELECT count(*) FROM event_entity WHERE type='LOGIN' AND user_id='$actor'"
        if ([int]$loginCount -lt 1) { throw 'Keycloak no conservó el inicio de sesión del actor' }
        $failed = Read-Database keycloak "SELECT count(*) FROM event_entity WHERE type='LOGIN_ERROR' AND error='invalid_user_credentials' AND (user_id='$actor' OR details_json::jsonb->>'username'='wallet.user')"
        $logout = Read-Database keycloak "SELECT count(*) FROM event_entity WHERE type='LOGOUT' AND user_id='$actor'"
        Write-Host "OE4 loginErrors=$failed logouts=$logout"
        if ([int]$failed -lt 1 -or [int]$logout -lt 1) { throw 'Falta un evento de autenticación fallida o cierre' }
        $sourceEvents = Read-Database consent "SELECT string_agg(id || ':' || actor_sub || ':' || action || ':' || link_id || ':' || outcome, ',' ORDER BY id) FROM consent_audit_event"
        if (!$sourceEvents) { throw 'Falta la auditoría transaccional de consentimientos' }
        $deadline = (Get-Date).AddSeconds(90)
        do {
            $storedEvents = Read-Database audit "SELECT string_agg(id || ':' || actor_sub || ':' || action || ':' || substring(resource_ref from 6) || ':' || outcome, ',' ORDER BY id) FROM audit_event WHERE action LIKE 'consent.%' AND resource_ref LIKE 'link:%'"
            if ($sourceEvents -ceq $storedEvents) { break }
            Start-Sleep -Seconds 2
        } while ((Get-Date) -lt $deadline)
        if ($sourceEvents -cne $storedEvents) { throw 'Los eventos de consentimiento no coinciden con auditoría' }
        Write-Host "OE4 consentEvents=$(@($sourceEvents.Split(',')).Count) verified=true"
        $credentials = Read-Database consent 'SELECT count(*) FROM provider_credential'
        $externalRefs = Read-Database consent "SELECT count(*) FROM linked_account a WHERE to_jsonb(a)::text ~ 'A-000[123]|B1000[123]|A-[12]001|B1[12]001'"
        $protected = Read-Database consent "SELECT count(*) FROM linked_account WHERE octet_length(reference_ciphertext)>28 AND length(reference_index)=64"
        $accounts = Read-Database consent 'SELECT count(*) FROM linked_account'
        $cleared = Read-Database transfer 'SELECT count(*) FROM transfer_intent WHERE consumed_by IS NOT NULL AND source_mac IS NULL AND destination_mac IS NULL'
        $intentRefs = Read-Database transfer "SELECT count(*) FROM transfer_intent t WHERE to_jsonb(t)::text ~ 'A-000[123]|B1000[123]|A-[12]001|B1[12]001'"
        $accountReaders = Read-Database consent "SELECT string_agg(rolname, ',') FROM pg_roles WHERE rolcanlogin AND NOT rolsuper AND (has_table_privilege(rolname,'linked_account','SELECT') OR has_table_privilege(rolname,'provider_credential','SELECT'))"
        $intentReaders = Read-Database transfer "SELECT string_agg(rolname, ',') FROM pg_roles WHERE rolcanlogin AND NOT rolsuper AND has_table_privilege(rolname,'transfer_intent','SELECT')"
        if ($accountReaders -ne 'consent' -or $intentReaders -ne 'transfer') { throw 'Lectores de referencias inesperados' }
        $orderHits = Read-Database transfer "SELECT count(*) FROM transfer_order t WHERE to_jsonb(t)::text ~ 'A-000[123]|B1000[123]'"
        $outboxHits = Read-Database transfer "SELECT count(*) FROM outbox_event WHERE payload::text ~ 'A-000[123]|B1000[123]'"
        $auditHits = Read-Database audit "SELECT count(*) FROM audit_event t WHERE to_jsonb(t)::text ~ 'A-000[123]|B1000[123]'"
        if ([int]$orderHits -or [int]$outboxHits -or [int]$auditHits) { throw 'Referencias en órdenes o eventos' }
        Write-Host "RNF38 readers=$accountReaders,$intentReaders orderMarkers=$orderHits outboxMarkers=$outboxHits auditMarkers=$auditHits"
        Write-Host "RNF38 accounts=$accounts protected=$protected consumedCleared=$cleared intentMarkers=$intentRefs"
        if ([int]$externalRefs -or [int]$intentRefs -or [int]$credentials -or [int]$accounts -lt 1 -or
            $protected -ne $accounts -or [int]$cleared -ne $ids.Count) { throw 'Referencias de proveedor sin proteger' }
        $links = Read-Database consent "SELECT count(DISTINCT provider_code) FROM provider_link WHERE user_sub='$actor' AND status='LINKED'"
        $markers = 'A-000[123]|B1000[123]|A-[12]001|B1[12]001|(?i:Bearer\s+eyJ|access_token[" ]*[:=][" ]*eyJ)'
        $hits = 0
        $consentLines = 0
        foreach ($service in 'web','api-gateway','consent-service','transfer-service','integration-service','audit-service','query-service') {
            $lines = @(docker logs "$project-$service-1" 2>&1 | ForEach-Object { $_.ToString() })
            if ($LASTEXITCODE -ne 0 -or !$lines.Count) { throw "Sin registros de $service" }
            $hits += @($lines -match $markers).Count
            if ($service -eq 'consent-service') {
                $consentLines = @($lines -match "consent_audit action=link sub=$actor .*outcome=").Count
            }
        }
        Write-Host "OE4 orders=$($ids.Count) loginRows=$loginCount linkedProviders=$links consentLogs=$consentLines credentialRows=$credentials plaintextSampleRefs=$externalRefs logMarkers=$hits"
        if ($hits -or !$consentLines -or $links -lt 2) { throw 'Revisar los controles de registros y consentimientos' }
        Test-GatewayArchive
        # Run last, in the disposable realm only. Pass ephemeral credentials via stdin.
        $fixture = @{password=$env:KEYCLOAK_ADMIN_PASSWORD; user=$config.services.keycloak.environment.KC_BOOTSTRAP_ADMIN_USERNAME} | ConvertTo-Json -Compress
        $fixture | docker exec -i "$project-web-1" node -e (Get-Content "$PSScriptRoot/session-check.js" -Raw)
        if ($LASTEXITCODE) { throw 'Falló la verificación de sesiones o bloqueo temporal' }
        if ($PrivacyEvidence) {
            $clean = !$responseFinding
            foreach ($name in $traced + @('web','keycloak','caddy','eureka-server','postgres','redis','kafka','transfer-kafka')) {
                $records = @(docker logs "$project-$name-1" 2>&1 | ForEach-Object { $_.ToString() })
                if ($LASTEXITCODE -or !$records.Count) { throw "Sin registros de $name" }
                $records | node "$PSScriptRoot/privacy-check.js" logs $name
                if ($LASTEXITCODE) { $clean = $false }
            }
            docker exec "$project-web-1" node -e $privacyScript summary @traced
            if ($LASTEXITCODE -or !$clean) { throw 'Revisar los resultados de T-05' }
        }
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
        $expected = [IO.Path]::GetFullPath((Join-Path ([IO.Path]::GetTempPath()) $project))
        if ($project -match '^iwverify[0-9a-f]{10}$' -and (Test-Path -LiteralPath $expected) -and
            (Resolve-Path -LiteralPath $env:IW_TLS_DIR).Path -eq $expected) {
            Remove-Item -LiteralPath $expected -Recurse -Force
        }
        if ($TimingsPath -and $tempTimings -and (Test-Path -LiteralPath $tempTimings)) {
            Remove-Item -LiteralPath $tempTimings
        }
    }
}

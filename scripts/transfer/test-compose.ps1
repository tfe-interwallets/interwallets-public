$ErrorActionPreference = 'Stop'
Set-Location "$PSScriptRoot/../.."

# Procesos de prueba con datos efímeros. Nunca cargar deploy/.env.
Get-Content deploy/.env.example | ForEach-Object {
    if ($_ -match '^([A-Z_0-9]+)=(.*)$') {
        $name = $Matches[1]
        $value = $Matches[2].Trim()
        if (!$value -and $name -match 'SECRET|PASSWORD') { $value = [guid]::NewGuid().ToString('N') }
        [Environment]::SetEnvironmentVariable($name, $value, 'Process')
    }
}
$env:APP_DOMAIN = 'app.example.invalid'
$env:AUTH_DOMAIN = 'auth.example.invalid'
$env:IMAGE_TAG = 'sha-1234567'
$env:CLOUDFLARE_TUNNEL_TOKEN = [guid]::NewGuid().ToString('N')
$env:COMPOSE_DISABLE_ENV_FILE = '1'
$env:ACCESS_RETENTION_MS = $null

function Read-Model([string[]]$Files) {
    $options = @('--env-file', 'deploy/.env.example')
    $Files += @('.tls', '.tls-health')
    foreach ($file in $Files) { $options += @('-f', "deploy/compose$file.yml") }
    $model = docker compose @options config --format json | ConvertFrom-Json
    if ($LASTEXITCODE) { throw 'Compose inválido' }
    $services = $model.services
    foreach ($name in 'eureka-server','api-gateway','consent-service','transfer-service','integration-service','audit-service','query-service','sim-a','sim-b','sim-c') {
        $app = $services.$name
        if ($app.environment.SERVER_SSL_ENABLED -ne 'true' -or
            ($app.healthcheck.test -join ' ') -notlike "*https://${name}:*" -or
            !($app.volumes | Where-Object { $_.target -eq '/run/identity' -and $_.read_only -and $_.source -match "[/\\]$name$" })) {
            throw "Configuración TLS incompleta en $name"
        }
        foreach ($setting in $app.environment.psobject.Properties) {
            if (($setting.Name -like '*_DB_URL' -and $setting.Value -notlike '*sslmode=verify-full*') -or
                ($setting.Name -like '*_URL' -and $setting.Value -like 'http://*')) {
                throw "Canal sin protección en $name"
            }
        }
    }
    if ($services.web.environment.BACKEND_GATEWAY_URL -ne 'https://api-gateway:8080' -or
        $services.keycloak.environment.KC_HTTP_ENABLED -ne 'false' -or
        $services.'api-gateway'.environment.SPRING_DATA_REDIS_SSL_ENABLED -ne 'true' -or
        $services.kafka.environment.KAFKA_LISTENER_SECURITY_PROTOCOL_MAP -ne 'CONTROLLER:SSL,CLIENT:SSL' -or
        ($services.'transfer-kafka' -and $services.'transfer-kafka'.environment.KAFKA_LISTENER_SECURITY_PROTOCOL_MAP -ne 'CONTROLLER:SASL_SSL,CLIENT:SASL_SSL')) {
        throw 'Transporte inseguro en el perfil de despliegue'
    }
    return $model.services
}

$env:CONSENT_REFERENCE_KEY = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
$env:QUERY_MOVEMENT_KEY = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
$env:TRANSFER_REFERENCE_KEY = [Convert]::ToHexString([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
$base = @('', '.production')
$normal = Read-Model $base
if ($normal.web.environment.TRANSFER_INTEGRATED -or $normal.'transfer-kafka') { throw 'Activación accidental' }
$prepared = Read-Model ($base + '.transfer-otp')
if ($prepared.keycloak.image -notlike '*/interwallets-keycloak-otp:sha-1234567' -or
    $prepared.web.environment.TRANSFER_INTEGRATED) { throw 'Preparación incorrecta' }

foreach ($name in 'TRANSFER_CLIENT_SECRET','TRANSFER_GRANT_PRIVATE_KEY','TRANSFER_GRANT_PUBLIC_KEY',
        'IW_BROKER_ADMIN','IW_BROKER_TRANSFER','IW_BROKER_CONSENT','IW_BROKER_GATEWAY','IW_BROKER_AUDIT') {
    [Environment]::SetEnvironmentVariable($name, [guid]::NewGuid().ToString('N'), 'Process')
}
$env:TRANSFER_PRIMARY_SUBJECT = [guid]::NewGuid().ToString()
$env:TRANSFER_SECONDARY_SUBJECT = [guid]::NewGuid().ToString()
$env:TRANSFER_READER_SUBJECT = ''
$active = Read-Model ($base + @('.transfer-otp', '.transfer-kafka', '.transfer'))
$consent = $active.'consent-service'.environment
if ($consent.TRANSFER_PRIMARY_SUBJECT -ne $env:TRANSFER_PRIMARY_SUBJECT -or
    $consent.TRANSFER_SECONDARY_SUBJECT -ne $env:TRANSFER_SECONDARY_SUBJECT -or
    $consent.TRANSFER_READER_SUBJECT) { throw 'Titulares de Consent incorrectos' }
$transfer = $active.'transfer-service'.environment
if ($active.web.environment.TRANSFER_INTEGRATED -ne 'true' -or
    $transfer.TRANSFER_MOCK_ENABLED -ne 'false' -or
    $transfer.TRANSFER_OUTBOX_ENABLED -ne 'true' -or
    $transfer.TRANSFER_VERIFICATION_ENABLED -ne 'true') { throw 'Activación incompleta' }
foreach ($service in 'transfer-service','integration-service','consent-service','audit-service') {
    if ($active.$service.environment.APP_TRANSFER_INTEGRATED -ne 'true') { throw "Falta activar $service" }
}
foreach ($service in 'transfer-service','audit-service','consent-service','api-gateway') {
    $environment = $active.$service.environment
    if ($environment.EUREKA_INSTANCE_HOSTNAME -ne $service -or
        $environment.EUREKA_INSTANCE_PREFERIPADDRESS -ne 'false') { throw "Registro de Eureka incorrecto en $service" }
}
if ($active.'transfer-kafka'.ports -or $active.'transfer-kafka'.networks.default -or
    $active.'transfer-kafka'.environment.KAFKA_LOG4J_OPTS -notlike '*,/run/authorization.xml' -or
    $active.'transfer-kafka'.configs.target -notcontains '/run/authorization.xml' -or
    $active.'transfer-kafka'.volumes.target -notcontains '/var/lib/kafka/data' -or
    $active.'audit-service'.environment.KAFKA_FUNCTIONS -ne 'transferEvents;auditEvents' -or
    $active.'consent-service'.environment.APP_CONSENT_AUDIT_PUBLISH -ne 'true' -or
    $active.'audit-service'.environment.APP_AUDIT_EVENTS_ENABLED -ne 'true' -or
    $active.'api-gateway'.environment.APP_GATEWAY_AUDIT_ARCHIVE -ne 'true' -or
    $active.'api-gateway'.environment.IW_BROKER_GATEWAY -cne $env:IW_BROKER_GATEWAY -or
    $active.'kafka-init'.environment.ACCESS_RETENTION_MS -ne '2592000000' -or
    $active.kafka.environment.KAFKA_LISTENERS -ne $normal.kafka.environment.KAFKA_LISTENERS) {
    throw 'Aislamiento de Kafka inválido'
}
$env:ACCESS_RETENTION_MS = '604800000'
$custom = Read-Model ($base + @('.transfer-otp', '.transfer-kafka', '.transfer'))
if ($custom.'kafka-init'.environment.ACCESS_RETENTION_MS -ne '604800000') {
    throw 'La retención personalizada no se aplicó a kafka-init'
}
foreach ($item in $active.psobject.Properties) {
    $hasMovementKey = ($item.Value.environment | ConvertTo-Json -Compress) -like "*$env:QUERY_MOVEMENT_KEY*"
    if ($hasMovementKey -ne ($item.Name -eq 'query-service')) { throw "Clave de movimientos incorrecta en $($item.Name)" }
    foreach ($owner in 'consent','transfer') {
        $secret = [Environment]::GetEnvironmentVariable($owner.ToUpperInvariant() + '_REFERENCE_KEY')
        $receives = ($item.Value.environment | ConvertTo-Json -Compress) -like "*$secret*"
        if ($receives -ne ($item.Name -eq "$owner-service")) { throw "Clave de referencias incorrecta en $($item.Name)" }
    }
    if ($item.Name -notin 'api-gateway','transfer-kafka' -and
        ($item.Value.environment | ConvertTo-Json -Compress) -like "*$env:IW_BROKER_GATEWAY*") {
        throw "Credencial de Gateway expuesta a $($item.Name)"
    }
    if ($item.Name -notin 'consent-service','transfer-kafka' -and
        ($item.Value.environment | ConvertTo-Json -Compress) -like "*$env:IW_BROKER_CONSENT*") {
        throw "Credencial de Consentimientos expuesta a $($item.Name)"
    }
    if ($item.Name -ne 'transfer-service' -and
        ($item.Value.environment.TRANSFER_GRANT_PRIVATE_KEY -or $item.Value.environment.TRANSFER_CLIENT_SECRET)) {
        throw "Credenciales de Transfer expuestas a $($item.Name)"
    }
}
Write-Host 'Compose validado en los tres modos'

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

function Read-Model([string[]]$Files) {
    $options = @('--env-file', 'deploy/.env.example')
    foreach ($file in $Files) { $options += @('-f', "deploy/compose$file.yml") }
    $model = docker compose @options config --format json | ConvertFrom-Json
    if ($LASTEXITCODE) { throw 'Compose inválido' }
    return $model.services
}

$base = @('', '.production')
$normal = Read-Model $base
if ($normal.web.environment.TRANSFER_INTEGRATED -or $normal.'transfer-kafka') { throw 'Activación accidental' }
$prepared = Read-Model ($base + '.transfer-otp')
if ($prepared.keycloak.image -notlike '*/interwallets-keycloak-otp:sha-1234567' -or
    $prepared.web.environment.TRANSFER_INTEGRATED) { throw 'Preparación incorrecta' }

foreach ($name in 'TRANSFER_CLIENT_SECRET','TRANSFER_GRANT_PRIVATE_KEY','TRANSFER_GRANT_PUBLIC_KEY',
        'IW_BROKER_ADMIN','IW_BROKER_TRANSFER','IW_BROKER_AUDIT') {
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
foreach ($service in 'transfer-service','audit-service') {
    $environment = $active.$service.environment
    if ($environment.EUREKA_INSTANCE_HOSTNAME -ne $service -or
        $environment.EUREKA_INSTANCE_PREFERIPADDRESS -ne 'false') { throw "Registro de Eureka incorrecto en $service" }
}
if ($active.'transfer-kafka'.ports -or $active.'transfer-kafka'.networks.default -or
    $active.'audit-service'.environment.KAFKA_FUNCTIONS -ne 'transferEvents' -or
    $active.kafka.environment.KAFKA_LISTENERS -ne $normal.kafka.environment.KAFKA_LISTENERS) {
    throw 'Aislamiento de Kafka inválido'
}
foreach ($item in $active.psobject.Properties) {
    if ($item.Name -ne 'transfer-service' -and
        ($item.Value.environment.TRANSFER_GRANT_PRIVATE_KEY -or $item.Value.environment.TRANSFER_CLIENT_SECRET)) {
        throw "Credenciales de Transfer expuestas a $($item.Name)"
    }
}
Write-Host 'Compose validado en los tres modos'

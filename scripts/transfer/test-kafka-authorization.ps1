[CmdletBinding()]
param()
$ErrorActionPreference = 'Stop'
Set-Location "$PSScriptRoot/../.."
$project = 'iwt12' + [guid]::NewGuid().ToString('N').Substring(0,10)
$env:IW_TLS_DIR = Join-Path ([IO.Path]::GetTempPath()) $project
$env:ACCESS_RETENTION_MS = '2592000000'
foreach ($user in 'ADMIN','AUDIT','CONSENT','TRANSFER','GATEWAY') {
    [Environment]::SetEnvironmentVariable("IW_BROKER_$user", [guid]::NewGuid().ToString('N'), 'Process')
}
function Invoke-TestBroker {
    docker compose -p $project -f deploy/compose.transfer-kafka.yml @args
    if ($LASTEXITCODE) { throw "Compose failed in $project" }
}
$broker = "$project-transfer-kafka-1"
New-Item -ItemType Directory -Path $env:IW_TLS_DIR | Out-Null
try {
    Write-Host "T-12 project=$project"
    $issuer = (Get-Content deploy/scripts/issue-tls.sh -Raw).Replace("`r","")
    $issuer | docker run -i --rm --network none --tmpfs /tmp -e APP_DOMAIN=localhost -e AUTH_DOMAIN=keycloak --mount "type=bind,source=$env:IW_TLS_DIR,target=/out" eclipse-temurin:25.0.5.1_2-jre-noble bash -s
    if ($LASTEXITCODE) { throw 'TLS fixture failed' }
    Invoke-TestBroker up -d --wait --wait-timeout 180 transfer-kafka
    $classes = Join-Path $env:IW_TLS_DIR 'classes'
    New-Item -ItemType Directory -Path $classes | Out-Null
    $jar = Join-Path $env:IW_TLS_DIR 'kafka-clients.jar'
    docker cp "${broker}:/opt/kafka/libs/kafka-clients-4.0.0.jar" $jar
    if ($LASTEXITCODE) { throw 'Kafka client unavailable' }
    javac --release 21 -cp $jar -d $classes scripts/transfer/KafkaAuthorizationCheck.java
    if ($LASTEXITCODE) { throw 'Cannot compile test' }
    Invoke-TestBroker run --rm --no-deps kafka-init | Out-Null
    $result = docker run --rm --network "${project}_transfer-events" --entrypoint java `
        --mount "type=bind,source=$classes,target=/test,readonly" `
        --mount "type=bind,source=$env:IW_TLS_DIR/trust.jks,target=/run/trust.jks,readonly" `
        -e IW_BROKER_AUDIT -e IW_BROKER_GATEWAY -e IW_BROKER_TRANSFER -e IW_BROKER_CONSENT `
        apache/kafka:4.0.0 -cp '/test:/opt/kafka/libs/*' KafkaAuthorizationCheck 2>&1
    $code = $LASTEXITCODE
    $result | ForEach-Object { $_.ToString() } | Where-Object { $_ -match '^T-12 |^Exception in thread|^Caused by:' }
    if ($code) { throw 'Kafka authorization verification failed' }
    function Read-AuthorizationLog {
        $lines = @(docker exec $broker cat /var/lib/kafka/data/authorization.log 2>&1 | ForEach-Object { $_.ToString() })
        if ($LASTEXITCODE -or !$lines.Count) { throw 'Broker audit log unavailable' }
        $mode = docker exec $broker stat -c '%a' /var/lib/kafka/data/authorization.log
        if ($LASTEXITCODE -or $mode -ne '600') { throw "Unexpected authorization log permissions: $mode" }
        return $lines
    }
    $records = @(Read-AuthorizationLog)
    $owners = @{'transfer.events'='transfer'; 'audit.events'='consent'; 'gateway.access'='gateway'}
    $evidence = foreach ($topic in $owners.Keys) {
        foreach ($user in 'audit','gateway','transfer','consent') {
            if ($user -eq $owners[$topic]) { continue }
            $matchesForPair = @($records | Where-Object {
                $_ -match "Principal = User:$user is Denied operation = (WRITE|DESCRIBE) .*Topic:LITERAL:$([regex]::Escape($topic)) for request = (Produce|Metadata) "
            })
            if (!$matchesForPair.Count) { throw "Missing denial for $user on $topic" }
            $line = $matchesForPair[0]
            if ($user -eq 'audit' -and $line -notmatch 'operation = WRITE .*request = Produce ') {
                throw "Missing write rejection on $topic"
            }
            if ($line -notmatch '^(\d{4}-\d\d-\d\dT?\s?\d\d:\d\d:\d\d[.,]\d+Z) INFO .*operation = (WRITE|DESCRIBE) .*request = (Produce|Metadata) ') {
                throw "Unexpected audit format for $user on $topic"
            }
            Write-Host "T-12 logged user=$user topic=$topic operation=$($Matches[2]) request=$($Matches[3])"
            $line
        }
    }
    if ($evidence.Count -ne 9) { throw 'Incomplete authorization matrix' }
    $before = docker inspect -f '{{.Id}}' $broker
    Invoke-TestBroker up -d --force-recreate --wait --wait-timeout 180 transfer-kafka
    $after = docker inspect -f '{{.Id}}' $broker
    if (!$before -or !$after -or $before -eq $after) { throw 'Broker was not replaced' }
    $retained = @(Read-AuthorizationLog)
    foreach ($line in $evidence) {
        if ($retained -cnotcontains $line) { throw 'Authorization record missing after replacement' }
    }
    Write-Host 'T-12 logged=9 recoveredAfterReplacement=9 mode=600'
} finally {
    try {
        Invoke-TestBroker down --volumes --remove-orphans
    } finally {
        $expected = [IO.Path]::GetFullPath((Join-Path ([IO.Path]::GetTempPath()) $project))
        if ($project -match '^iwt12[0-9a-f]{10}$' -and (Resolve-Path -LiteralPath $env:IW_TLS_DIR).Path -eq $expected) {
            Remove-Item -LiteralPath $expected -Recurse -Force
        }
    }
}

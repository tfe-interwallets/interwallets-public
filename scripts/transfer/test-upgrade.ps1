$ErrorActionPreference = 'Stop'
Set-Location "$PSScriptRoot/../.."
$project = 'iw-upgrade-' + [guid]::NewGuid().ToString('N')
$env:POSTGRES_PASSWORD = [guid]::NewGuid().ToString('N')

function Invoke-TestSql([string]$Sql) {
    $result = $Sql | docker exec -i $project psql -qAtX -v ON_ERROR_STOP=1 -U postgres
    if ($LASTEXITCODE) { throw 'Falló el ensayo de migración' }
    return $result
}

function Test-Upgrade($Module, $Baseline, $Seed, $Check) {
    $files = Get-ChildItem "apps/backend/$Module/src/main/resources/db/migration/V*.sql" |
        Sort-Object { [int]($_.Name.Split('_')[0].Substring(1)) }
    $sql = @('BEGIN;')
    foreach ($file in $files) {
        $version = [int]($file.Name.Split('_')[0].Substring(1))
        $sql += (Get-Content -Raw $file.FullName).Replace('${audit_app_password}', [guid]::NewGuid().ToString('N'))
        if ($version -eq $Baseline) { $sql += $Seed }
    }
    $sql += @($Check, 'ROLLBACK;')
    $result = Invoke-TestSql ($sql -join "`n")
    if ($result -ne 't') { throw "Datos incompatibles en $Module" }
    Write-Host "Migración comprobada en $Module"
}

# Solo un contenedor nuevo, sin puertos, red externa ni volúmenes del equipo.
docker run -d --rm --name $project --network none -e POSTGRES_PASSWORD postgres:17-alpine | Out-Null
if ($LASTEXITCODE) { throw 'No se pudo iniciar PostgreSQL' }
try {
    $deadline = (Get-Date).AddSeconds(60)
    do {
        Start-Sleep -Seconds 1
        docker exec $project pg_isready -h 127.0.0.1 -U postgres | Out-Null
        if ((Get-Date) -ge $deadline) { throw 'PostgreSQL no está disponible' }
    } while ($LASTEXITCODE -ne 0)

    Test-Upgrade 'simulators/sim-a' 3 '' @'
SELECT (SELECT available_amount FROM sim_a_balance WHERE account_id='A-0001') = 1250.75
   AND (SELECT count(*) FROM sim_a_account WHERE currency='ARS') = 4;
'@
    Test-Upgrade 'simulators/sim-b' 3 '' @'
SELECT (SELECT ledger_minor FROM wallet_balance WHERE acct='B10001') = 987654
   AND (SELECT ccy FROM wallet WHERE acct='B10001') = 'USD'
   AND (SELECT count(*) FROM wallet WHERE ccy='ARS') = 3;
'@
    $order = @'
INSERT INTO transfer_order(id, user_sub, source_account_id, dest_account_id, amount, currency,
                           status, created_at, updated_at, correlation_id)
VALUES (gen_random_uuid(), 'test', gen_random_uuid(), gen_random_uuid(), 100, 'ARS',
        'COMPLETED', now(), now(), gen_random_uuid());
'@
    Test-Upgrade 'transfer-service' 5 $order @'
SELECT count(*) = 1 FROM transfer_order
WHERE amount = 100 AND status = 'COMPLETED' AND NOT credit_reconfirmation_required;
'@
    $link = @'
INSERT INTO provider_link(id, user_sub, provider_code, status, linked_at)
VALUES (gen_random_uuid(), 'existing-user', 'sim-a', 'LINKED', now());
'@
    Test-Upgrade 'consent-service' 2 $link @'
SELECT count(*) = 1 AND NOT EXISTS (SELECT FROM consent_audit_event)
FROM provider_link WHERE user_sub = 'existing-user' AND status = 'LINKED';
'@
    $event = @'
INSERT INTO audit_event(id, occurred_at, action, outcome, hash)
VALUES (gen_random_uuid(), now(), 'test', 'OK', 'test');
'@
    Test-Upgrade 'audit-service' 1 $event @'
SELECT count(*) = 1 AND NOT has_table_privilege('audit_app','audit_event','UPDATE')
FROM audit_event WHERE event_sequence IS NULL AND actor_sub IS NULL;
'@
} finally {
    docker stop $project | Out-Null
}

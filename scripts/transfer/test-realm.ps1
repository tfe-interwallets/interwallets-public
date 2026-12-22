[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$Path,
    [switch]$CheckSubjects
)

$ErrorActionPreference = 'Stop'
# Comparar solo la configuración de Transferencias. Nunca imprimir el export ni sus secretos.
$reference = Get-Content -Raw "$PSScriptRoot/../../apps/backend/docker/transfer-realm/realm-interwallets.json" |
    ConvertFrom-Json
try {
    $realm = Get-Content -Raw -LiteralPath $Path | ConvertFrom-Json
} catch {
    throw 'No se pudo leer la exportación del realm'
}

function Assert-Fields($Actual, $Expected, [string[]]$Names, [string]$Section) {
    foreach ($name in $Names) {
        if ($null -eq $Actual -or [string]$Actual.$name -cne [string]$Expected.$name) {
            throw "Revisar $Section ($name)"
        }
    }
}

function Select-UniqueItem($Items, [string]$Key, [string]$Name) {
    $found = @($Items | Where-Object { $_.$Key -ceq $Name })
    if ($found.Count -ne 1) { throw "Se esperaba una sola entrada para $Name" }
    return $found[0]
}

Assert-Fields $realm $reference @('realm','browserFlow','otpPolicyType','otpPolicyAlgorithm',
    'otpPolicyDigits','otpPolicyPeriod') 'realm'
if ($realm.eventsEnabled -ne $true -or [long]$realm.eventsExpiration -le 0) {
    throw 'Revisar la persistencia y retención de los eventos de acceso'
}
Assert-Fields $realm $reference @('bruteForceProtected','permanentLockout','failureFactor',
    'waitIncrementSeconds','minimumQuickLoginWaitSeconds','quickLoginCheckMilliSeconds',
    'maxFailureWaitSeconds','maxDeltaTimeSeconds') 'bloqueo temporal'
foreach ($type in 'LOGIN','LOGIN_ERROR','LOGOUT','LOGOUT_ERROR','USER_DISABLED_BY_TEMPORARY_LOCKOUT') {
    if ($realm.enabledEventTypes -cnotcontains $type) { throw "Falta el evento de acceso $type" }
}
foreach ($flow in $reference.authenticationFlows) {
    $actual = Select-UniqueItem $realm.authenticationFlows alias $flow.alias
    $steps = @($actual.authenticationExecutions | Sort-Object priority)
    if ($steps.Count -ne $flow.authenticationExecutions.Count) { throw "Revisar flujo $($flow.alias)" }
    for ($i = 0; $i -lt $steps.Count; $i++) {
        Assert-Fields $steps[$i] $flow.authenticationExecutions[$i] @('authenticator','requirement',
            'flowAlias','authenticatorConfig') $flow.alias
    }
}
foreach ($entry in $reference.authenticatorConfig) {
    $actual = Select-UniqueItem $realm.authenticatorConfig alias $entry.alias
    Assert-Fields $actual.config $entry.config $entry.config.psobject.Properties.Name $entry.alias
}
foreach ($client in $reference.clients) {
    $actual = Select-UniqueItem $realm.clients clientId $client.clientId
    Assert-Fields $actual $client @('enabled','publicClient','serviceAccountsEnabled',
        'standardFlowEnabled','directAccessGrantsEnabled') $client.clientId
    foreach ($mapper in $client.protocolMappers) {
        $target = Select-UniqueItem $actual.protocolMappers name $mapper.name
        Assert-Fields $target $mapper @('protocolMapper') $mapper.name
        Assert-Fields $target.config $mapper.config $mapper.config.psobject.Properties.Name $mapper.name
    }
    if (Compare-Object $client.defaultClientScopes $actual.defaultClientScopes -CaseSensitive) {
        throw "Revisar permisos de $($client.clientId)"
    }
    if ($actual.clientId -eq 'transfer-service' -and ($actual.optionalClientScopes.Count -or
            $actual.implicitFlowEnabled -or $actual.authorizationServicesEnabled)) {
        throw 'Permisos adicionales del cliente técnico'
    }
}
$roles = Select-UniqueItem $realm.clientScopes name 'roles'
$roleMapper = Select-UniqueItem $roles.protocolMappers name 'realm roles'
if ($roleMapper.protocolMapper -cne 'oidc-usermodel-realm-role-mapper' -or
    $roleMapper.config.'claim.name' -cne 'realm_access.roles' -or
    $roleMapper.config.'multivalued' -ne 'true' -or
    $roleMapper.config.'access.token.claim' -ne 'true' -or
    $roleMapper.config.'userinfo.token.claim' -ne 'true') {
    throw 'T-19 requiere roles del realm en el token y en UserInfo'
}
foreach ($name in 'operations:lookup','operations:resume','consent:verify') {
    $scope = Select-UniqueItem $realm.clientScopes name $name
    if ($scope.attributes.'include.in.token.scope' -ne 'true') { throw "Revisar permiso $name" }
}
$mapping = Select-UniqueItem $realm.scopeMappings clientScope 'transfers:write'
if ($mapping.roles.Count -ne 1 -or $mapping.roles[0] -cne 'wallet-user') {
    throw 'Revisar la restricción de transfers:write'
}
if ($CheckSubjects) {
    $seen = [Collections.Generic.HashSet[string]]::new()
    foreach ($key in 'TRANSFER_PRIMARY_SUBJECT','TRANSFER_SECONDARY_SUBJECT','TRANSFER_READER_SUBJECT') {
        $subject = [Environment]::GetEnvironmentVariable($key)
        if (!$subject -and $key -ne 'TRANSFER_PRIMARY_SUBJECT') { continue }
        if (!$subject -or !$seen.Add($subject)) { throw "Sujeto ausente o repetido en $key" }

        $matchesForId = @($realm.users | Where-Object { $_.id -ceq $subject })
        if ($matchesForId.Count -ne 1 -or !$matchesForId[0].enabled -or $matchesForId[0].serviceAccountClientId) {
            throw "No se encontró un único usuario habilitado para $key"
        }
        $roles = $matchesForId[0].realmRoles
        if ($key -eq 'TRANSFER_READER_SUBJECT') {
            if ($roles -cnotcontains 'wallet-viewer' -or $roles -ccontains 'wallet-user') {
                throw 'Revisar permisos del lector'
            }
        } elseif ($roles -cnotcontains 'wallet-user') {
            throw "Revisar permisos de $key"
        }
    }
}
Write-Host 'Configuración de Transferencias compatible. Verificar por separado la titularidad.'

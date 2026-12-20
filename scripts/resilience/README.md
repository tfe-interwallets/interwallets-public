# Ejecución de la evaluación de resiliencia (OE6)
**Version 1.0.0** · InterWallets · 2026-12-20

## AI READING INSTRUCTION

Leé [SPEC] y [BUG] antes de medir. Usá [NOTE] como contexto y tratá [?] como información pendiente.

**[SPEC]**
Aplicar el [protocolo experimental](../../docs/plans/oe6-resilience-protocol.md) y completar la [ficha de ejecución](../../docs/plans/oe6-run-record.md). Los comandos de piloto y fase final se ejecutan por separado.

## 1. Requisitos

**[SPEC]**
- Python 3.10 o posterior (solo biblioteca estándar).
- Docker + Docker Compose.
- Stack InterWallets levantado (DB, Keycloak realm `interwallets`, Redis, Eureka, gateway, query-service, integration-service, consent-service, sim-a, sim-b).

## 2. Composición para evaluación

**[SPEC]**
El archivo `scripts/resilience/compose.resilience.yml` es un compose **autónomo** (no un overlay): incluye solo los servicios necesarios para consultar saldos y excluye kafka, transfer-service, audit-service, web, sim-c y caddy.

```powershell
$env:INTEGRATION_PROFILE="baseline"   # baseline|retry|cb|full
docker compose -f scripts/resilience/compose.resilience.yml up -d --build
```

> El rate limit se eleva solo en este compose de evaluación (`GATEWAY_RATE_REPLENISH=50`, `GATEWAY_RATE_BURST=100`) para que la carga del harness (≤10 req/s por usuario) no se contamine con 429. Producción permanece en 20/40.

## 3. Autenticación

**[SPEC]**
El harness obtiene un access token por grant `password` (ROPC) contra Keycloak:
`POST {KEYCLOAK_URL}/realms/interwallets/protocol/openid-connect/token`.

No se modifica `apps/backend/docker/keycloak/realm-interwallets.json`. El cliente de evaluación se crea en el realm ya levantado mediante Admin API (solo entorno de evaluación):

- `clientId=interwallets-eval`, confidencial, `directAccessGrantsEnabled=true`, `publicClient=false`, `fullScopeAllowed=true`.
- `defaultClientScopes` con `accounts:read` (además de `profile`, `email`, `roles`, `basic`, `acr`).
- Mapper `oidc-audience-mapper` que añade audiencia `interwallets-api`.
- Mapper de roles de realm (`realm_access.roles`) para que el gateway acepte el token del usuario `wallet.user`.
- `access.token.lifespan=300` s; el harness renueva con margen de 60 s.

El token se envía como `Authorization: Bearer` al gateway; la medición pasa por gateway (RNF-20). Ante un 401 se renueva el token y se reintenta una vez. Si se recupera, el CSV muestra el último estado y `token_refreshed=True` en el detalle. Invalidar esa celda igual que un 401 persistente.

**[SPEC]**
Cargar las credenciales temporales del entorno aislado en la sesión de PowerShell. Ambos ejecutores leen las variables de entorno y rechazan los argumentos de contraseña y secreto. Evitar guardar los valores en archivos o en el historial de comandos.

```powershell
$env:KEYCLOAK_PASSWORD = Read-Host "Contraseña de evaluación" -MaskInput
$env:KEYCLOAK_CLIENT_SECRET = Read-Host "Secreto del cliente de evaluación" -MaskInput
```

## 4. Ejecución (una celda)

**[SPEC]**
Prueba opcional fuera de la matriz. El perfil indicado debe coincidir con el servicio levantado.

Desde la raíz del repositorio, ejecutar el siguiente bloque.

```powershell
$env:KEYCLOAK_CLIENT_ID="interwallets-eval"
python scripts/resilience/run_resilience.py `
  --profile baseline --scenario E1-normal --repetition 1 --n 30 `
  --gateway-url http://127.0.0.1:8080 `
  --keycloak-url http://127.0.0.1:8180 --realm interwallets `
  --client-id $env:KEYCLOAK_CLIENT_ID `
  --username wallet.user `
  --sim-a-admin http://127.0.0.1:9101 --sim-b-admin http://127.0.0.1:9102 `
  --commit-sha (git rev-parse HEAD) `
  --out "docs/results/oe6/$(Get-Date -Format yyyy-MM-dd-HHmmss)/raw/E1-normal__baseline__r1.csv"
```

Escenarios: `E1-normal,E2-lento-1500,E3-lento-2500,E4-transitorios-30,E5-caida-sostenida,E6-recuperacion,E7-datos-desactualizados,E8-respuesta-incompleta`.
Perfiles: `baseline,retry,cb,full`.

## 5. Matriz completa (piloto / final)

**[SPEC]**
Preparar el directorio y la ficha antes de ejecutar la última línea del bloque. Usar la misma sesión de PowerShell para las dos fases.

```powershell
$env:KEYCLOAK_CLIENT_ID="interwallets-eval"
if (git status --porcelain -- . ':(exclude)docs/results/oe6/**') { throw "Identificá una versión sin cambios locales antes de medir." }
$sha = git rev-parse HEAD
$serie = "docs/results/oe6/$(Get-Date -Format yyyy-MM-dd-HHmmss)-$($sha.Substring(0, 8))"
New-Item -ItemType Directory -Path $serie -ErrorAction Stop | Out-Null
(Get-Content docs/plans/oe6-run-record.md -Raw).Replace("(oe6-resilience-protocol.md)", "(../../../plans/oe6-resilience-protocol.md)").Replace("(../../scripts/", "(../../../../scripts/") | Set-Content "$serie/run-record.md" -Encoding utf8
python scripts/resilience/run_matrix.py --phase piloto --commit-sha $sha --out-dir "$serie/piloto"
```

### Control previo a la fase final

**[SPEC]**
Generar el resumen del piloto y revisar el JSON de alarmas. Comprobar manualmente los estados de E6, los 401 recuperados, la procedencia de los CSV y la matriz completa según el protocolo.

```powershell
python scripts/resilience/summarize.py --input "$serie/piloto/raw/piloto/*.csv" --n 10 --cb-glob "$serie/piloto/cb/*.json" --out "$serie/piloto/summary-piloto.md"
python scripts/resilience/check_alarms.py --input "$serie/piloto/raw/piloto/*.csv" --n 10 --cb-glob "$serie/piloto/cb/*.json" --out "$serie/piloto/alarms.json"
```

**[SPEC]**
Revisar las alarmas y registrar los límites en la ficha antes de la fase final. Comprobar que las imágenes corresponden a la revisión elegida y registrar sus identificadores. El directorio predeterminado contiene datos históricos. El ejecutor puede reutilizar CSV existentes sin comprobar su versión. Si cambia el código, iniciar otra serie.

### Cálculo de los límites

**[SPEC]**
Tras revisar el piloto, calcular los P95 de E1 directamente con los CSV. Para diez valores ordenados el índice del P95 es 8,55 con base cero. Registrar los cuatro valores y los límites en la ficha antes de la fase final.

```powershell
$p95 = foreach ($perfil in 'baseline','retry','cb','full') {
    $filas = @(Import-Csv "$serie/piloto/raw/piloto/E1-normal__${perfil}__r1.csv" -ErrorAction Stop)
    $invalidas = @($filas | Where-Object {
        $_.commit_sha -ne $sha -or $_.perfil -ne $perfil -or $_.escenario -ne 'E1-normal' -or
        $_.repeticion -ne '1' -or $_.clasificacion -ne 'completa' -or $_.http_status -ne '200' -or
        $_.detalle -match 'token_refreshed=True' -or !$_.latencia_ms
    })
    if ($filas.Count -ne 10 -or $invalidas.Count -or ($filas.n_obs -join ',') -ne '1,2,3,4,5,6,7,8,9,10') {
        throw "Revisar E1 de $perfil antes de fijar los límites."
    }
    $ms = @($filas | ForEach-Object { [decimal]::Parse($_.latencia_ms, [cultureinfo]::InvariantCulture) } | Sort-Object)
    $valor = $ms[8] + 0.55d * ($ms[9] - $ms[8])
    Write-Host "$perfil P95 = $valor ms"
    $valor
}
$margen = [math]::Ceiling([decimal](($p95 | Sort-Object)[-1]))
$limite = [math]::Min(5000, [int](3500 + $margen))
Write-Host "H = $margen ms, L = $limite ms, R sin apertura = $($limite / 1000) s, R con apertura = $(30 + $limite / 1000) s"
```

### Serie final

**[SPEC]**
La decisión de iniciar requiere las 28 celdas piloto revisadas, la configuración ratificada y la ficha cerrada. Al ejecutar, mantener el mismo código e imágenes del piloto.

```powershell
if (!$serie -or !$sha -or (git rev-parse HEAD) -ne $sha -or (git status --porcelain -- . ':(exclude)docs/results/oe6/**')) { throw "Revisá la versión y la carpeta de la serie." }
python scripts/resilience/run_matrix.py --phase final --commit-sha $sha --out-dir "$serie/final"
```
Al reanudar se omiten las celdas con las columnas y el número de filas previstos, salvo E6, que vuelve a ejecutarse. Antes de cada celda reinicia/recrea `integration-service` y gateway según el perfil, espera health, hace `resetData` en ambos simuladores y el harness descarta 5 solicitudes de calentamiento. Escribe `matrix.log` en la carpeta de cada fase.

## 6. Protocolo y clasificación

**[SPEC]**
- Piloto: 10 observaciones por celda; final: 30 × 3 repeticiones (E6: 5 repeticiones), sondeo de 250 ms tras `down=false`.
- Carga: intervalo 0,15 s entre observaciones (≤10 req/s).
- Clasificación por fila:
  - `completa`: HTTP 200, todos los proveedores presentes y valores iguales a la semilla.
  - En E7, `parcial` exige que se conserven las dos cuentas antiguas de Sim-B y que solo figuren los totales vigentes de Sim-A. Si se pierde el indicador de antigüedad, se suma un importe antiguo o se altera un total vigente, la clasificación es `incorrecta`.
  - `completa_dato_antiguo` se conserva para interpretar las series anteriores y detectar datos antiguos fuera de E7.
  - `parcial`: HTTP 200 con proveedor faltante marcado como `unavailable` (importes desconocidos no se fabrican).
  - `fallida`: error/timeout/fallback del proveedor (HTTP ≥500 o fallo de conexión).
  - `incorrecta`: HTTP 200 presentado como completo pero con valores distintos a los esperados.
  - `rate_limited`: HTTP 429. **No cuenta como falla del proveedor**; la celda queda inválida en el resumen.
  - `harness_error`: HTTP 401 tras renovar token; se reporta aparte, nunca como falla del proveedor.
- El detalle de cada fila incluye `stale_count` y `provider_statuses` para contrastar E7/E8.

## 7. Resumen final

**[SPEC]**
Generar las alarmas y el resumen final sin incluir el piloto.

```powershell
python scripts/resilience/check_alarms.py --input "$serie/final/raw/final/*.csv" --n 30 --cb-glob "$serie/final/cb/*.json" --out "$serie/final/alarms.json"
python scripts/resilience/summarize.py `
  --input "$serie/final/raw/final/*.csv" --n 30 --cb-glob "$serie/final/cb/*.json" `
  --out "$serie/final/summary.md"
```
429 y 401 aparecen en columnas propias; cualquier celda con 429 > 0 (o 401 > 0) se marca inválida.

## 8. Verificación local

**[SPEC]**
Ejecutar `python -m unittest discover -s scripts/resilience -v` desde la raíz. La prueba de E7 reutiliza la respuesta histórica para comprobar que el resultado anterior ahora se rechaza. La prueba del ejecutor simula un fallo del proceso hijo y comprueba que los secretos no figuren en argumentos, mensajes ni registros. Al terminar, quitar ambas variables de la sesión con `Remove-Item Env:KEYCLOAK_PASSWORD, Env:KEYCLOAK_CLIENT_SECRET`.

## 9. Notas

**[SPEC]**
- El script no simula datos: si no puede conectar, registra `fallida` con detalle.
- Los intentos por operación se leen del contador `/sim-admin` (`requestCounts`) de sim-b; `GET /sim-admin` también expone `staleData`, `down`, `incomplete`, `latencyMs` y `failureRate`.

## 10. Historial

**[NOTE]**
- 1.0.0 · Separación de fases, registro de la serie y comprobaciones del protocolo OE6.

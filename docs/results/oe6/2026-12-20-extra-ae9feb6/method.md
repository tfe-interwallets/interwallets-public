# Reproducción de las pruebas complementarias
**Version 1.0.0** · InterWallets · 2026-12-20

---

## AI READING INSTRUCTION

Leé [SPEC] para reproducir el ensayo y [NOTE] para conocer las restricciones.

## 1. Preparación

**[SPEC]**
Trabajar desde la raíz de `ae9feb6` con Python 3.12, Java 25, Docker y pnpm 10.33.3. Aplicar la [guía del entorno aislado](../../../../scripts/resilience/README.md) con una carpeta de resultados nueva y los mismos consentimientos READ para wallet.user de la [serie final](../2026-12-20-1807-8972d8f/run-record.md). Configurar `OE6_SERIES` con ese destino y `PYTHONPATH` con la ruta absoluta de `scripts/resilience`. Mantener las credenciales efímeras fuera del repositorio. En PowerShell se ejecutaron las pruebas siguientes.

```powershell
.\gradlew.bat :backend:audit-service:test --tests '*TransferAuditTests' :backend:integration-service:test --tests '*ResilientProviderAdapterTests' --rerun-tasks --console=plain
.\gradlew.bat :backend:query-service:test --tests '*IntegrationServiceClientTests' --tests '*ConsentServiceClientTests' --console=plain
pnpm exec vitest run --config apps/web/vitest.config.ts integrated-transfers.test.tsx balances-components.test.tsx lib/balances/types.test.ts --reporter=verbose
```

## 2. Mediciones y capturas

**[SPEC]**
Guardar el siguiente bloque en una carpeta temporal como `measure.py` y ejecutarlo con el perfil baseline, sin exportación de trazas. La [respuesta inicial](preflight.json) se tomó en la comprobación previa del entorno.

```python
import os,json,time,csv,sys,uuid,urllib.request,urllib.error,statistics
from pathlib import Path
import run_resilience as rr
out=Path(os.environ['OE6_SERIES'])
def auth():
 return rr.get_token_response('http://127.0.0.1:8180','interwallets','interwallets-eval','wallet.user',os.environ['KEYCLOAK_PASSWORD'],os.environ['KEYCLOAK_CLIENT_SECRET'])['access_token']
def get(port,tok,trace=None):
 req=urllib.request.Request(f'http://127.0.0.1:{port}/api/queries/balances',headers={'Authorization':'Bearer '+tok})
 if trace:req.add_header('traceparent','00-'+trace+'-'+uuid.uuid4().hex[:16]+'-01')
 start=time.perf_counter()
 with urllib.request.urlopen(req,timeout=10) as r:
    body=r.read()
    elapsed=(time.perf_counter()-start)*1000
    return json.loads(body),round(elapsed,4),r.headers.get('X-Correlation-Id')
b='http://127.0.0.1:9102'
def simulate(e):
 rr.reset_sim(b)
 if e!=1:rr.configure_sim(b,**{{5:'down',7:'staleData',8:'incomplete'}[e]:'true'})
if __name__=='__main__':
 t=auth()
 simulate(1)
 rows=[]
 for i in range(-5,31):
    if i==0:continue
    v={}
    for port in ([8080,8085] if i%2 else [8085,8080]):
        data,ms,cid=get(port,t)
        assert rr.classify_balances(200,data)[0]=='completa'
        assert sorted((a['currency'],a['balanceType'],a['cents'],a['complete']) for a in data['totals'])==sorted((c,k,n,True) for (_,_,c,k),n in rr.EXPECTED.items())
        v[port]=ms
        time.sleep(.15)
    if i>0:rows.append([i,'gateway' if i%2 else 'direct',v[8080],v[8085],round(v[8080]-v[8085],4)])
 with (out/'gateway.csv').open('w',newline='') as f:
    w=csv.writer(f,lineterminator='\n');w.writerow(['pair','first','gateway_ms','direct_ms','delta_ms']);w.writerows(rows)
 for j in (2,3,4):
    x=[v[j] for v in rows]
    print(j,statistics.median(x),statistics.quantiles(x,n=100,method='inclusive')[94],min(x),max(x))
 for name,e in [('healthy',1),('down',5),('stale',7),('incomplete',8),('restored',1)]:
    simulate(e)
    data,ms,cid=get(8080,t)
    print(name,data['consultedAt'],rr.classify_balances(200,data,'E7-datos-desactualizados' if e==7 else '')[0])
    (out/(name+'.json')).write_text(json.dumps(data,indent=2)+'\n')
    time.sleep(1)
```

**[NOTE]**
Para la interfaz, en una copia temporal de `apps/web` con las dependencias del workspace se usó una página aislada `app/oe6/page.tsx`. Iniciar Next.js con `next dev --webpack -H 127.0.0.1 -p 31389`. Los JSON contienen cuentas sintéticas del laboratorio. Sustituir `__DIR__` por la ruta absoluta de las capturas con barras normales. Ejecutar las funciones con `playwright-cli run-code --filename` en sesiones nuevas de Chrome.

```tsx
import { BalancesView } from "../(private)/balances/_components/balances-view";
export default function Evidence() {return <main className="mx-auto max-w-6xl p-8"><BalancesView /></main>}
```

```js
async page=>{
const dir='__DIR__'
let scenario='healthy'
await page.setViewportSize({width:1440,height:1050})
await page.route('**/api/bff/balances*',route=>route.fulfill({path:dir+'/'+scenario+'.json',contentType:'application/json'}))
const output={}
for(const name of ['healthy','down','restored','stale','incomplete']){
 scenario=name
 const response=page.waitForResponse(r=>r.url().includes('/api/bff/balances'),{timeout:55000})
 if(name==='healthy')await page.goto('http://127.0.0.1:31389/oe6',{timeout:60000})
 else await page.getByRole('button',{name:'Actualizar',exact:true}).click()
 await response
 await page.waitForTimeout(900)
 output[name]=await page.locator('main').innerText()
 await page.locator('main').screenshot({path:dir+'/'+name+'.png',animations:'disabled'})
}
return output
}
```

```js
async page=>{
const dir='__DIR__'
let scenario='healthy'
await page.setViewportSize({width:390,height:844})
await page.route('**/api/bff/balances*',route=>route.fulfill({path:dir+'/'+scenario+'.json',contentType:'application/json'}))
const output={}
for(const name of ['preflight','healthy','down','restored','stale','incomplete']){
 scenario=name
 const response=page.waitForResponse(r=>r.url().includes('/api/bff/balances'),{timeout:55000})
 if(name==='preflight')await page.goto('http://127.0.0.1:31389/oe6',{timeout:60000})
 else await page.getByRole('button',{name:'Actualizar',exact:true}).click()
 await response
 await page.waitForTimeout(900)
 output[name]=await page.locator('main').evaluate(el=>({instant:el.querySelector('time').dateTime,visible:el.querySelector('time').innerText,width:el.clientWidth,content:el.scrollWidth}))
 await page.locator('main').screenshot({path:dir+'/mobile-'+name+'.png',animations:'disabled'})
}
return output
}
```

## 3. Exportación de trazas

**[SPEC]**
Guardar el bloque siguiente como `traces.py` junto a `measure.py`. Habilitar la exportación solo en el ensayo independiente de trazas. Usar un receptor OTLP HTTP/protobuf llamado `oe6-receiver` en la red privada de Compose sin exponer puertos al host. En los seis servicios api-gateway, query-service, integration-service, consent-service, sim-a y sim-b definir por superposición de Compose `TRACING_EXPORT_ENABLED=true`, `TRACING_SAMPLE_RATE=1.0` y tanto `MANAGEMENT_OPENTELEMETRY_TRACING_EXPORT_OTLP_ENDPOINT` como `MANAGEMENT_OTLP_TRACING_ENDPOINT` en `http://oe6-receiver:4318/v1/traces`.

Recrear integración con `INTEGRATION_PROFILE` para cada perfil y esperar la estabilización del descubrimiento. En los cambios de perfil se esperaron 65 s. Verificar el perfil efectivo con `docker exec oe6-integration printenv SPRING_PROFILES_ACTIVE`. Ejecutar `python traces.py <perfil>` una vez por perfil. Aguardar la exportación antes de recoger los registros. Las trazas se obtuvieron sin otras consultas funcionales en paralelo.

```python
from measure import *
profile=sys.argv[1]
simulate(1)
t=auth()
for i in range(60):
 try:
    if rr.classify_balances(200,get(8080,t)[0])[0]=='completa':break
 except urllib.error.HTTPError:pass
 time.sleep(3)
else:raise RuntimeError('readiness')
time.sleep(3)
for e in (1,5):
 simulate(e)
 time.sleep(1)
 trace=uuid.uuid4().hex
 start=time.time_ns()
 data,ms,cid=get(8080,t,trace)
 end=time.time_ns()
 cat=rr.classify_balances(200,data)[0]
 assert cat==('completa' if e==1 else 'parcial')
 row=dict(profile=profile,scenario=e,trace=trace,correlation=cid,start=start,end=end,result=cat)
 print(row,flush=True)
 with (out/'requests.jsonl').open('a') as f:f.write(json.dumps(row)+'\n')
 time.sleep(2)
simulate(1)
```

**[NOTE]**
El receptor local temporal en Python 3.12 Alpine retuvo únicamente los campos de [spans.csv](spans.csv) para operaciones GET. El código OTLP 0 indica estado no especificado. No equivale a HTTP 200. Para cada solicitud se seleccionaron los registros con el mismo identificador de traza y, por separado, los de consentimiento, integración y simuladores cuyo inicio se encontraba entre `start` y `end` de la solicitud, en nanosegundos Unix. La asociación temporal depende de la sincronización de los relojes. No demuestra causalidad.

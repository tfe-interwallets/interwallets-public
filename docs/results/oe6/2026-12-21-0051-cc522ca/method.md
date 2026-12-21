# Reproducción de OE6 con Sim-C

## Entorno

**[SPEC]** Usar el árbol de main `cc522ca26634730505cb94f0058324c8463b7796`, Docker Compose y Python 3.12 sin optimización. Todos los comandos parten de la raíz. Reservar los nombres y puertos de la evaluación. Trabajar en un proyecto Compose nuevo, con volumen vacío y credenciales aleatorias exclusivas. Nunca apuntar a una base compartida. Guardar los bloques de código siguientes en un directorio temporal ajeno al repositorio con los nombres indicados. Usar rutas nuevas para cada serie.

**[NOTE]** Docker Desktop 29.4.3, 12 CPU y 8280817664 bytes de memoria. Se construyen los servicios una vez. Se recrean integración y gateway al cambiar de perfil y se reinician entre celdas del mismo perfil. La espera adicional de 60 s al cambiar de perfil permite estabilizar el descubrimiento de servicios. Durante el arranque inicial hubo respuestas 503 y 500 antes de que los servicios estuvieran disponibles. La verificación previa terminó correctamente antes del piloto.

## Preparación

**[SPEC]** Definir `OE6_LAB` como directorio temporal absoluto, `OE6_SERIES` como directorio nuevo de evidencias, `PYTHONPATH` como ruta absoluta a scripts/resilience, `COMPOSE_DISABLE_ENV_FILE=true`, `COMPOSE_PROJECT_NAME` único, `INTEGRATION_PROFILE=baseline`, `KEYCLOAK_CLIENT_ID=interwallets-eval`, `KEYCLOAK_USER=wallet.user`. Generar las variables obligatorias de Compose y el secreto del cliente de evaluación en memoria. Usar la contraseña sintética del usuario de prueba como `KEYCLOAK_PASSWORD`. No registrar sus valores.

1. Construir con `docker compose -f scripts/resilience/compose.resilience.yml -f <lab>/abc.yml up -d --build`. Verificar once contenedores y guardar sus imágenes. Antes de la primera consulta, ejecutar la sentencia de actualización de observe.py en interwallets_sim_c del PostgreSQL aislado. Cambia exclusivamente la fecha de las cuentas de ejemplo 10001 y 10002, originalmente del 1 de febrero de 2026. Mantiene centavos, reloj y regla de 24 h.
2. Ejecutar `python <lab>/setup.py` una vez. Verificar los seis saldos y los cinco totales. La prueba cubre Sim-C sano como proveedor adicional. Solo B recibe fallos. La fecha de C se comprueba en fixtures.txt. La espera cerca de medianoche se realiza fuera de la medición.
3. Ejecutar `python <lab>/observe.py --phase piloto --commit-sha <sha> --out-dir <serie>/piloto` y después `python <lab>/audit.py <serie> piloto`. Revisar cada alarma y registrar la decisión. Con E1 válido, ejecutar `python <lab>/freeze.py <serie>`. Los umbrales no se sobrescriben.
4. Repetir observación y auditoría con fase y subdirectorio `final`. En ambas fases ejecutar check_alarms.py y summarize.py de scripts/resilience con `--input "<serie>/<fase>/raw/<fase>/*.csv" --cb-glob "<serie>/<fase>/cb/*.json" --n <10 o 30> --out <destino>`. Conservar alarmas y resumen automático por separado. Cerrar exclusivamente el proyecto aislado y descartar sus credenciales.
5. En cada carpeta usar observations.csv para los resultados por repetición, differences.csv para las diferencias frente a baseline y contrast para las respuestas reducidas. La columna sim_c_correctas exige además que el conjunto de saldos y totales sea coherente. La clasificación de E8 conserva el criterio del ejecutor incluso si el circuito impide nuevas llamadas. El piloto se audita antes de fijar L, de modo que la comparación contra L en esa fase se hace en la ficha de calibración.

## Archivos auxiliares

**[NOTE]** Los bloques conservan el procedimiento del laboratorio. No modifican los servicios ni el ejecutor versionado.

### abc.yml

```yaml
services:
  sim-c:
    build:
      context: ../..
      dockerfile: apps/backend/Dockerfile
      args:
        SERVICE: sim-c
    container_name: oe6-sim-c
    environment:
      SIM_C_DB_URL: jdbc:postgresql://postgres:5432/interwallets_sim_c
      SIM_C_DB_USER: sim_c
      SIM_C_DB_PASSWORD: ${SIM_C_DB_PASSWORD:?set evaluation secret}
      JAVA_TOOL_OPTIONS: -XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError
      TRACING_EXPORT_ENABLED: "false"
      METRICS_EXPORT_ENABLED: "false"
    depends_on:
      postgres:
        condition: service_healthy
    healthcheck:
      test: ["CMD", "curl", "-fsS", "http://localhost:9103/health"]
      interval: 5s
      timeout: 5s
      retries: 30
      start_period: 40s
  integration-service:
    depends_on:
      sim-c:
        condition: service_healthy
```

### setup.py

```python
import json,os,time,sys,base64,urllib.parse
from pathlib import Path
import run_resilience as rr
import run_matrix as rm
from types import SimpleNamespace
env=os.environ
lab=Path(env['OE6_LAB'])
out=Path(env['OE6_SERIES'])
kc="http://127.0.0.1:8180"
gateway="http://127.0.0.1:8080"
realm="interwallets"
client=env['KEYCLOAK_CLIENT_ID']
user=env['KEYCLOAK_USER']
def request(method,url,token=None,data=None):
    headers={'Content-Type':'application/json'}
    if token: headers['Authorization']='Bearer '+token
    status,obj,_=rr.http_json(method,url,headers=headers,data=json.dumps(data).encode() if data is not None else None,timeout=15)
    if not 200<=status<300:
        raise RuntimeError(f'{method} {url.split("?")[0]} {status}')
    return obj
rm.wait_healthy('realm',kc+'/realms/interwallets/.well-known/openid-configuration',300)
admin=rr.get_token_response(kc,'master','admin-cli','admin',env['KEYCLOAK_ADMIN_PASSWORD'],None)['access_token']
clients=kc+'/admin/realms/interwallets/clients'
conf=json.loads(Path('apps/backend/docker/keycloak/realm-interwallets.json').read_text(encoding='utf-8-sig'))
data=dict(clientId=client,enabled=True,publicClient=False,clientAuthenticatorType="client-secret",secret=env["KEYCLOAK_CLIENT_SECRET"],directAccessGrantsEnabled=True,standardFlowEnabled=False,fullScopeAllowed=True,protocol='openid-connect',defaultClientScopes=['profile','email','basic','roles','acr','accounts:read'],protocolMappers=conf['clients'][0]['protocolMappers'])
if not request('GET',clients+'?clientId='+client,admin):
    request('POST',clients,admin,data)
token=rr.get_token_response(kc,realm,client,user,env['KEYCLOAK_PASSWORD'],env['KEYCLOAK_CLIENT_SECRET'])['access_token']
claims=json.loads(base64.urlsafe_b64decode(token.split('.')[1]+'=='))
print('claims',claims.get('aud'),claims.get('scope'),claims.get('realm_access'),claims.get('iss'),flush=True)
assert 'interwallets-api' in claims['aud'] and 'accounts:read' in claims['scope'] and 'transfers:write' not in claims['scope']
for app in ['API-GATEWAY','CONSENT-SERVICE','QUERY-SERVICE','INTEGRATION-SERVICE']:rm.wait_eureka_up(app,300)
for p in ('sim-a','sim-b','sim-c'):
    url=gateway+'/api/consent/providers/'+p+'/link'
    for i in range(45):
        status,obj,_=rr.http_json('POST',url,headers={'Content-Type':'application/json','Authorization':'Bearer '+token},data=b'{"scope":"READ"}')
        if status in (200,201):break
        print(p,status,flush=True)
        if status in (400,401,403):break
        time.sleep(3)
    assert status in (200,201),status
    print(p,obj.get('status'))
for port in (9101,9102): rr.reset_sim(f'http://127.0.0.1:{port}')
for i in range(30):
    st,res,_=rr.http_json('GET',gateway+'/api/queries/balances',headers={'Authorization':'Bearer '+token})
    if rr.classify_balances(st,res)[0]=='completa':break
    print('Probe',st,rr.classify_balances(st,res)[0],flush=True)
    time.sleep(3)
print(rr.classify_balances(st,res))
assert rr.classify_balances(st,res)[0]=='completa'
assert len(res['providers'])==3
(out/'preflight.json').write_text(json.dumps(res,indent=2),encoding='utf8')
snap=rr.cb_snapshot(SimpleNamespace(get=lambda:token),'http://127.0.0.1:8084')
print(list(snap))
assert snap['circuitbreakers_http_status']==snap['circuitbreakerevents_http_status']==200
print('PREFLIGHT OK')
```

### tri.py

```python
from datetime import datetime
import run_resilience as rr
iso=datetime.fromisoformat
expected={'sim-a':{'ARS':125075,'USD':48000},'sim-b':{'USD':987654,'EUR':125000},'sim-c':{'EUR':152000,'ARS':8750000}}
def check(d,e):
    try:
        ps=d['providers']
        assert len(ps)==3 and {p['providerId'] for p in ps}==set(expected)
        sums={}
        missing=set()
        for p in ps:
            pid=p['providerId']
            b=pid=='sim-b'
            aa=p['accounts']
            assert len(aa)==2 and {a['currency'] for a in aa}==set(expected[pid])
            absent=False
            for a in aa:
                cur=a['currency']
                if a['cents'] is None:
                    assert b and e!=7 and a.get('updatedAt') is None and a.get('balanceType') is None
                    missing.add(cur)
                    absent=True
                    continue
                kind='LEDGER' if b else 'AVAILABLE'
                assert a['balanceType']==kind and a['cents']==expected[pid][cur]
                age=(iso(d['consultedAt'])-iso(a['updatedAt'])).total_seconds()
                stale=b and e==7
                assert a['stale'] is stale and (age>86400)==stale
                if not stale:sums[cur,kind]=sums.get((cur,kind),0)+a['cents']
            assert p['status']==('unavailable' if absent else 'ok')
        assert len(sums)==len(d['totals'])
        for t in d['totals']:
            assert sums.pop((t['currency'],t['balanceType']))==t['cents'] and t['complete'] is (t['currency'] not in missing)
        return 'parcial' if missing or e==7 else 'completa'
    except (AssertionError,KeyError,TypeError,ValueError):return 'incorrecta'
orig=rr.classify_balances
def classify(status,payload,scenario=''):
    result=orig(status,payload,scenario)
    if status==200 and result[0]!='incorrecta' and check(payload,7 if scenario.startswith('E7') else 1)!=result[0]:
        return 'incorrecta',result[1],False,result[3],result[4]+';abc_mismatch'
    return result
rr.valid_stale_scenario=lambda payload,providers:check(payload,7)=='parcial'
rr.classify_balances=classify
```

### observe.py

```python
"""Observación local del piloto. Ejecutar con PYTHONPATH=scripts/resilience desde la raíz."""
import json, os, subprocess, sys, urllib.request
from pathlib import Path
import tri,time,datetime as dt
import run_matrix as matrix
import run_resilience as runner

def capture():
    out = Path(sys.argv[sys.argv.index("--out")+1])
    target = out.parents[2] / "contrast"
    target.mkdir(exist_ok=True)
    observed, controls, ids = [], [], []
    control = runner.configure_sim
    query = runner.query_balances
    open_url = urllib.request.urlopen
    def read_id(req,*a,**kw):
        response=open_url(req,*a,**kw)
        if getattr(req,'full_url','').endswith('/api/queries/balances'):
            ids.append(response.headers.get("X-Correlation-Id"))
        return response
    def read_control(url, **kw):
        response=control(url,**kw)
        controls.append(dict(port=url.split(':')[-1],utc=runner.now_iso(),settings={k:response[k] for k in ('down','latencyMs','failureRate','staleData','incomplete')}))
        return response
    def read_query(*a,**kw):
        ids.clear()
        result=query(*a,**kw)
        code,payload,_,_=result
        row={'http':code,'correlation':ids[0] if ids else None}
        if code==200 and isinstance(payload,dict):
            row['consultedAt']=payload.get('consultedAt')
            row['providers']=[dict(providerId=p['providerId'],status=p['status'],reason=p.get('reason'),accounts=[{k:acc.get(k) for k in ('maskedRef','currency','balanceType','cents','updatedAt','stale')} for acc in p['accounts']]) for p in payload.get('providers',[])]
            row['totals']=payload.get('totals',[])
        observed.append(row)
        return result
    runner.query_balances=read_query
    runner.configure_sim=read_control
    urllib.request.urlopen=read_id
    try:
        return runner.main()
    finally:
        (target/(out.stem+'.json')).write_text(json.dumps(dict(controls=controls,warmup=observed[:5],responses=observed[5:]),separators=(',',':'))+'\n',encoding='utf8')

def pilot():
    execute=matrix.run
    lab=Path(os.environ['OE6_LAB'])
    matrix.compose_base=lambda:['docker','compose','-f','scripts/resilience/compose.resilience.yml','-f',str(lab/'abc.yml')]
    probe=matrix.gateway_probe_ready
    def recreate(profile,env):
        matrix.run(matrix.compose_base()+['up','-d','--no-deps','--force-recreate','integration-service','api-gateway'],env={**env,'INTEGRATION_PROFILE':profile})
        ready.settle=True
        ready.profile=profile
    def ready(*args):
        if ready.settle:time.sleep(60)
        ready.settle=False
        actual=subprocess.check_output(['docker','exec','oe6-integration','printenv','SPRING_PROFILES_ACTIVE'],text=True).strip()
        assert ready.profile in actual,actual
        now=dt.datetime.now(dt.timezone(dt.timedelta(hours=-3)))
        left=86400-(now.hour*3600+now.minute*60+now.second)
        if left<180:time.sleep(left+2)
        sql="UPDATE saldo_cuenta SET actualizado_en=(now() AT TIME ZONE 'America/Argentina/Buenos_Aires')::date WHERE numero IN ('10001','10002') RETURNING numero,saldo_centavos,actualizado_en;"
        dates=subprocess.check_output(['docker','exec','oe6-postgres','psql','-U','postgres','-d','interwallets_sim_c','-At','-v','ON_ERROR_STOP=1','-c',sql],text=True)
        assert '10001|152000|' in dates and '10002|8750000|' in dates
        with (Path(sys.argv[sys.argv.index('--out-dir')+1])/'fixtures.txt').open('a') as f:
            print(runner.now_iso(),actual,*dates.splitlines(),file=f)
        return probe(*args)
    matrix.recreate_for_profile=recreate
    matrix.gateway_probe_ready=ready
    def monitored(cmd,**kw):
        if cmd[0]!=sys.executable:
            return execute(cmd,**kw)
        cmd[1]=str(Path(__file__).resolve())
        result=execute(cmd,**kw)
        out=Path(cmd[cmd.index('--out')+1])
        root=out.parents[2]
        names=['oe6-'+x for x in ('postgres','redis','keycloak','eureka','gateway','integration','query','consent','sim-a','sim-b','sim-c')]
        def docker(*argv):
            return subprocess.check_output(['docker',*argv,*names],text=True,env={k:v for k,v in os.environ.items() if not k.startswith('KEYCLOAK_')},timeout=35)
        try:
            state=docker('inspect','--format','{{.Name}} {{.RestartCount}} {{.State.Status}} {{.State.OOMKilled}}')
            stats=docker('stats','--no-stream','--format','{{.Name}} {{.CPUPerc}} {{.MemUsage}} {{.MemPerc}}')
            with (root/'resources.txt').open('a',encoding='utf8') as f:
                f.write(out.stem+' '+runner.now_iso()+'\n'+state+stats+'\n')
        except subprocess.SubprocessError:
            print("Revisar captura de recursos",out.stem)
        return result
    matrix.run=monitored
    return matrix.main()
if __name__=='__main__':
    sys.exit(capture() if '--out' in sys.argv else pilot())
```

### audit.py

```python
import csv,json,sys,re,statistics as st,math
from pathlib import Path
from collections import Counter,defaultdict
from datetime import datetime
import run_matrix as m
base=Path(sys.argv[1])
from tri import check
phase_name=sys.argv[2]
root=base/phase_name
sha='cc522ca26634730505cb94f0058324c8463b7796'
def pct(seq,q):
    a=sorted(seq)
    pos=(len(a)-1)*q
    i=int(pos)
    return a[i]+(a[math.ceil(pos)]-a[i])*(pos-i)
L=5000 if phase_name=='piloto' else json.loads((base/'thresholds.json').read_text())['L_ms']
log=(root/'matrix.log').read_text().splitlines()
times={}
for line in log:
    a=line.split()
    if a[1] in ('START','END'):
        times[a[4]+'__'+a[3]+'__'+a[5],a[1]]=a[0]
results=[]
ids=[]
issues=[]
def read(path):return json.loads(path.read_text(encoding='utf-8-sig'))
def write(name,rows):
    with (root/name).open('w',encoding='utf8',newline='') as f:
        w=csv.DictWriter(f,fieldnames=list(rows[0]),lineterminator='\n')
        w.writeheader()
        for row in rows:w.writerow({k:round(v,6) if isinstance(v,float) else v for k,v in row.items()})
def one(c):
    profile,esc,r=c['profile'],c['scenario'],c['rep']
    e=int(esc[1])
    name=f'{esc}__{profile}__r{r}'
    if (name,'END') not in times:return
    raw=root/'raw'/phase_name/(name+'.csv')
    rows=list(csv.DictReader(raw.open(encoding='utf-8-sig')))
    snap=read(root/'cb'/(name+'.cb.json'))
    contrast=read(root/'contrast'/(name+'.json'))
    assert len(contrast['warmup'])==5
    for w in contrast['warmup']:assert w['http']==200 and check(w,1)=='completa','warmup'
    assert all(x['perfil']==profile and x['escenario']==esc and x['repeticion']==str(r) and x['commit_sha']==sha for x in rows)
    assert len(set(x['run_id'] for x in rows))==1
    controls=contrast['controls']
    assert len(controls)==(2 if e==1 else 4 if e==6 else 3)
    for j,v in enumerate(controls):
        assert v['port']==('9101' if j==0 else '9102')
        cond=e if j==2 else 1
        assert v['settings']==dict(down=cond in (5,6),latencyMs={2:1500,3:2500}.get(cond,0),failureRate=0.3 if cond==4 else 0,staleData=cond==7,incomplete=cond==8)
    assert snap['circuitbreakers_http_status']==snap['circuitbreakerevents_http_status']==200
    states=snap['circuitbreakers']['circuitBreakers']
    events=snap['circuitbreakerevents']['circuitBreakerEvents']
    assert states['sim-a']['state']=='CLOSED' and states['sim-a']['failedCalls']==0
    trans=[v['stateTransition'] for v in events if v['type']=='STATE_TRANSITION' and v['circuitBreakerName']=='sim-b']
    state=states['sim-b']['state']
    cb=profile in ('cb','full')
    timedout=not rows[-1]['latencia_ms']
    if timedout:
        assert e==6
        rows=rows[:-1]
    assert len(rows)==len(contrast['responses'])
    if e==6:
        assert [int(x['n_obs']) for x in rows]==list(range(-10,0))+list(range(1,len(rows)-9))
        assert [x['phase'] for x in rows]==['outage']*10+['recovery']*(len(rows)-10)
    else:
        assert [int(x['n_obs']) for x in rows]==list(range(1,c["n"]+1))
    groups=defaultdict(list)
    for x,v in zip(rows,contrast['responses']):
        assert 'token_refreshed=False' in x['detalle'] and v['http']==int(x['http_status'])==200,'http/token'
        assert x['sim_a_presente_correcto']=='True'
        assert v['correlation']
        ids.append(v['correlation'])
        cat=check(v,e)
        if e==8 and next(p for p in v['providers'] if p['providerId']=='sim-b').get('reason')!='incomplete_response':cat='incorrecta'
        assert x['clasificacion']==cat
        assert x['intentos_provider_b_total_delta'] and x['intentos_provider_b_total']
        counts=[val for k,val in json.loads(x['intentos_b_por_endpoint_delta']).items() if k.startswith('GET ') and k.endswith('/balance')]
        assert sum(counts)==int(x['intentos_provider_b_balance_delta'])
        groups[x['phase'] or 'normal'].append((x,counts))
    for phase,g in groups.items():
        n=len(g)
        calls=[sum(t) for x,t in g]
        extra=[sum(max(0,v-1) for v in t) for x,t in g]
        mx=max((v for x,t in g for v in t),default=0)
        lat=[float(x['latencia_ms']) for x,t in g]
        cats=Counter(x['clasificacion'] for x,t in g)
        comp=cats['completa']
        partial=cats['parcial']
        flags=[]
        if comp+partial!=n:flags.append('clasificación')
        if any(check(v,e)=='incorrecta' for v in contrast['responses']):flags.append('importes o vigencia')
        R=L/1000+(30 if cb else 0)
        recovery=''
        if phase=='recovery':
            if timedout:flags.append('sin recuperación')
            else:
                recovery=float(g[-1][0]['recovery_elapsed_s'])
                if recovery>R:flags.append('R')
                if comp!=1 or g[-1][0]['clasificacion']!='completa':flags.append('respuesta')
                if cb and not any('OPEN to HALF_OPEN' in t for t in trans):flags.append('reanudación')
        elif e!=4 and comp!=(n if e in (1,2) else 0):flags.append('respuesta')
        if e==1 and any(x!=2 for x in calls):flags.append('E1')
        if mx>(3 if profile in ('retry','full') else 1):flags.append('intentos')
        if not cb and (trans or state!='CLOSED'):flags.append('circuito')
        if e==5 and cb and (not any('CLOSED to OPEN' in t for t in trans) or state!='OPEN' or 0 not in calls):flags.append('aislamiento')
        if e!=6 and pct(lat,.95)>L:flags.append('L')
        results.append(dict(serie=base.name,sha=sha,escenario=esc,perfil=profile,repeticion=r,fase=phase,inicio_utc=times[name,'START'],fin_utc=times[name,'END'],n=n,completas=comp,parciales=partial,fallidas=cats['fallida'],incorrectas=cats['incorrecta'],sim_a_correctas=n,sim_c_correctas=sum(check(v,e)!="incorrecta" for x,v in zip(rows,contrast["responses"]) if (x["phase"] or "normal")==phase),p50_ms=pct(lat,.5),p95_ms=pct(lat,.95),llamadas_b_media=st.mean(calls),adicionales_b_media=st.mean(extra),max_por_endpoint=mx,sin_llamadas=calls.count(0),estado_cb=state,recuperacion_s=recovery,resultado_recuperacion=('sin observar' if timedout else 'a tiempo' if recovery<=R else 'tardía') if phase=='recovery' else 'no aplica',validez='válida',incidencia='|'.join(flags),evidencia=raw.relative_to(base).as_posix()))
        if flags:print(name,phase,flags,pct(lat,.95),mx,recovery)
for c in m.cells_for_phase(phase_name):
    try:one(c)
    except Exception as exc:
        issues.append((c,str(exc),exc.__traceback__.tb_next.tb_lineno))
print('REVISAR',issues)
print('filas',len(results),'IDs',len(ids),len(set(ids)),Counter(x['fase'] for x in results))
if len(results)!=(112 if phase_name=='final' else 32) or issues:sys.exit(1)
assert len(set(ids))==len(ids)
assert len(list((root/'raw'/phase_name).glob('*.csv')))==(92 if phase_name=='final' else 28)
write('observations.csv',results)
ref={(x['escenario'],x['repeticion'],x['fase']):x for x in results if x['perfil']=='baseline'}
pairs=[]
groups=defaultdict(list)
for x in results:
    if x['perfil']=='baseline':continue
    y=ref[x['escenario'],x['repeticion'],x['fase']]
    d=dict(escenario=x['escenario'],perfil=x['perfil'],fase=x['fase'],repeticion=x['repeticion'],completas_pp=100*(x['completas']/x['n']-y['completas']/y['n']),p95_ms=x['p95_ms']-y['p95_ms'],llamadas_b_media=x['llamadas_b_media']-y['llamadas_b_media'],recuperacion_s=x['recuperacion_s']-y['recuperacion_s'] if x['recuperacion_s']!='' and y['recuperacion_s']!='' else '')
    groups[x['escenario'],x['perfil'],x['fase']].append(d)
for g in groups.values():
    pairs.extend(g)
    pairs.append({k:'mediana' if k=='repeticion' else st.median(z[k] for z in g) if isinstance(v,(float,int)) and all(z[k]!='' for z in g) else v for k,v in g[0].items()})
write('differences.csv',pairs)
```

### freeze.py

```python
import csv,math,json,sys,datetime
from pathlib import Path
base=Path(sys.argv[1])
rows=list(csv.DictReader((base/'piloto/observations.csv').open(encoding='utf8')))
healthy=[r for r in rows if r['escenario'].startswith('E1')]
assert len(rows)==32 and len(healthy)==4 and all(r['completas']=='10' and r['sim_c_correctas']=='10' and not r['incidencia'] for r in healthy)
p={r['perfil']:float(r['p95_ms']) for r in healthy}
h=math.ceil(max(p.values()))
l=min(5000,3500+h)
with (base/'thresholds.json').open('x',encoding='utf8') as f:
    json.dump(dict(utc=datetime.datetime.now(datetime.timezone.utc).isoformat(),sha=healthy[0]['sha'],p95_ms=p,H_ms=h,L_ms=l,R_s=dict(baseline=l/1000,retry=l/1000,cb=30+l/1000,full=30+l/1000)),f,indent=2)
    f.write('\n')
```

### extra.py

Ejecutar `python <lab>/extra.py <serie>` tras ambas auditorías para contrastar identificadores y generar rates.csv.

```python
import csv,sys,json,statistics as st
from pathlib import Path
from collections import Counter
from tri import check
base=Path(sys.argv[1])
ids=set()
def pct(a,p):
    a=sorted(a)
    i=(len(a)-1)*p
    return a[int(i)]+(a[min(len(a)-1,int(i)+1)]-a[int(i)])*(i-int(i))
for phase,n in [('piloto',28),('final',92)]:
    root=base/phase
    obs=list(csv.DictReader((root/'observations.csv').open(encoding='utf8')))
    files=sorted((root/'contrast').glob('*.json'))
    assert len(files)==n
    stats=[x for x in (root/'resources.txt').read_text().splitlines() if x.startswith('/oe6-')]
    assert len(stats)==11*n and all(x.endswith(' 0 running false') for x in stats)
    dates=(root/'fixtures.txt').read_text().splitlines()
    assert len(dates)==n
    print(phase,Counter(x.split()[2].split('|')[-1] for x in dates))
    for f in files:
        d=json.loads(f.read_text())
        for row in d['responses']+d['warmup']:
            k=row['correlation']
            assert k and k not in ids
            ids.add(k)
            assert check(row,int(f.name[1]) if row in d['responses'] else 1)!='incorrecta'
        if f.name.startswith('E8'):
            rows=list(csv.DictReader((root/'raw'/phase/(f.stem+'.csv')).open()))
            for x,v in zip(rows,d['responses']):
                b=next(z for z in v['providers'] if z['providerId']=='sim-b')
                assert b['status']=='unavailable' and all(a['cents'] is None for a in b['accounts'])
                if x['clasificacion']=='incorrecta':
                    assert b['reason'] is None and x['intentos_provider_b_balance_delta']=='0' and 'full' in f.name and int(x['n_obs'])>5
                else:assert b['reason']=='incomplete_response'
    with (root/'rates.csv').open('w',encoding='utf8',newline='') as f:
        w=csv.writer(f,lineterminator='\n')
        cats=['completa','parcial','fallida','incorrecta']
        w.writerow(['escenario','perfil','repeticion','fase','n']+[k+'_pct' for k in cats]+['utiles','p50_util_ms','p95_util_ms'])
        for r in obs:
            rows=[x for x in csv.DictReader((base/r['evidencia']).open()) if (x['phase'] or 'normal')==r['fase'] and x['latencia_ms']]
            useful=[float(x['latencia_ms']) for x in rows if x['clasificacion'] in cats[:2]]
            assert len(rows)==int(r['n']) and useful
            w.writerow([r[k] for k in ['escenario','perfil','repeticion','fase','n']]+[round(100*sum(x['clasificacion']==k for x in rows)/len(rows),4) for k in cats]+[len(useful),round(pct(useful,.5),4),round(pct(useful,.95),4)])
    for phase2 in ('normal','outage','recovery'):
        print(phase2,*[sum(int(r[k]) for r in obs if r['fase']==phase2) for k in ['n','completas','parciales','incorrectas','fallidas']])
    print('max',max((float(r['p95_ms']),r['escenario'],r['perfil'],r['repeticion']) for r in obs if r['fase']=='normal'))
    for p in ('baseline','retry','cb','full'):
        a=[float(r['recuperacion_s']) for r in obs if r['perfil']==p and r['fase']=='recovery']
        e4=[r for r in obs if r['perfil']==p and r['escenario'].startswith('E4')]
        print(p,a,st.median(a),round(pct(a,.95),5),[r['completas'] for r in e4],round(sum(float(r['llamadas_b_media'])*int(r['n']) for r in e4)))
print('IDs',len(ids))
```

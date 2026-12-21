# Reproducción del análisis de OE6 · 3B
**Version 1.0.0** · InterWallets · 2026-12-20

---

## AI READING INSTRUCTION

Leé [SPEC] para reproducir las tablas. [NOTE] documenta la captura.

## 1. Análisis local

**[SPEC]**
Con Python 3.12, UTF-8 y aserciones habilitadas, guardar el primer bloque como `audit.py` en una carpeta temporal. Usar una copia de la serie final para evitar sobrescribir las tablas originales. Desde la raíz de la revisión indicada en la [ficha](run-record.md), definir `PYTHONPATH` con la ruta absoluta de `scripts/resilience` y ejecutar `python audit.py <ruta-de-la-copia>`. Comparar `observations.csv` y `differences.csv` con los publicados. Se incluyen las mismas funciones de contraste de la [calibración](../2026-12-20-0111-4dd0e84a/validation.md). Este análisis comprueba la serie observada. Si cambian los datos o se incumple una aserción hay que investigar la celda antes de emitir un dictamen.

```python
import csv,json,sys,re,statistics as st,math
from pathlib import Path
from collections import Counter,defaultdict
from datetime import datetime
import run_matrix as m
base=Path(sys.argv[1])
root=base/'final'
pilot=base.parent/'2026-12-20-0111-4dd0e84a'
sha='8972d8f844f895de95dfd18948cbffbf8da53efa'
def pct(xs,p):
    ys=sorted(xs)
    k=(len(ys)-1)*p
    j=int(k)
    return ys[j]+(k-j)*(ys[math.ceil(k)]-ys[j])
def iso(s):
    return datetime.fromisoformat(s.replace("Z","+00:00"))
def check(response, scenario):
    ps=response['providers']
    assert len(ps)==2 and {p['providerId'] for p in ps}=={'sim-a','sim-b'}
    amounts=[('sim-a','ARS','AVAILABLE',125075),('sim-a','USD','AVAILABLE',48000),
             ('sim-b','USD','LEDGER',987654),('sim-b','EUR','LEDGER',125000)]
    totals={}
    unknown=set()
    stale=0
    for p in ps:
        pid=p['providerId']
        assert len(p['accounts'])==2 and len({a['currency'] for a in p['accounts']})==2
        missing=False
        for a in p['accounts']:
            cur=a['currency']
            matches=[t for t in amounts if t[:2]==(pid,cur)]
            assert len(matches)==1
            _,_,kind,cents=matches[0]
            if a['cents'] is None:
                assert pid=='sim-b' and a['balanceType'] is None and a['updatedAt'] is None
                missing=True
                unknown.add(cur)
                continue
            assert (a['balanceType'],a['cents'])==(kind,cents)
            age=(iso(response['consultedAt'])-iso(a['updatedAt'])).total_seconds()
            assert a['stale']==(age>86400)==(scenario==7 and pid=='sim-b')
            if a['stale']:
                stale+=1
            else:
                totals[cur,kind]=cents
        assert p['status']==('unavailable' if missing else 'ok')
    expected=sorted((c,b,v,c not in unknown) for (c,b),v in totals.items())
    assert sorted((t['currency'],t['balanceType'],t['cents'],t['complete']) for t in response['totals'])==expected
    assert stale==(2 if scenario==7 else 0)
    return 'parcial' if stale or unknown else 'completa'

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
    with (base/name).open('w',encoding='utf8',newline='') as f:
        w=csv.DictWriter(f,fieldnames=list(rows[0]),lineterminator='\n')
        w.writeheader()
        for row in rows:w.writerow({k:round(v,6) if isinstance(v,float) else v for k,v in row.items()})
def one(c):
    profile,esc,r=c['profile'],c['scenario'],c['rep']
    e=int(esc[1])
    name=f'{esc}__{profile}__r{r}'
    if (name,'END') not in times:return
    raw=root/'raw/final'/(name+'.csv')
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
        assert [int(x['n_obs']) for x in rows]==list(range(1,31))
    groups=defaultdict(list)
    for x,v in zip(rows,contrast['responses']):
        assert 'token_refreshed=False' in x['detalle'] and v['http']==int(x['http_status'])==200,'http/token'
        assert x['sim_a_presente_correcto']=='True'
        assert v['correlation']
        ids.append(v['correlation'])
        cat=check(v,e)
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
        R=33.573 if cb else 3.573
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
        if e!=6 and pct(lat,.95)>3573:flags.append('L')
        results.append(dict(serie=base.name,sha=sha,escenario=esc,perfil=profile,repeticion=r,fase=phase,inicio_utc=times[name,'START'],fin_utc=times[name,'END'],n=n,completas=comp,parciales=partial,fallidas=cats['fallida'],incorrectas=cats['incorrecta'],sim_a_correctas=n,p50_ms=pct(lat,.5),p95_ms=pct(lat,.95),llamadas_b_media=st.mean(calls),adicionales_b_media=st.mean(extra),max_por_endpoint=mx,sin_llamadas=calls.count(0),estado_cb=state,recuperacion_s=recovery,resultado_recuperacion=('sin observar' if timedout else 'a tiempo' if recovery<=R else 'tardía') if phase=='recovery' else 'no aplica',validez='válida',incidencia='|'.join(flags),evidencia=raw.relative_to(base).as_posix()))
        if flags:print(name,phase,flags,pct(lat,.95),mx,recovery)
for c in m.cells_for_phase('final'):
    try:one(c)
    except Exception as exc:
        issues.append((c,str(exc),exc.__traceback__.tb_next.tb_lineno))
print('REVISAR',issues)
print('filas',len(results),'IDs',len(ids),len(set(ids)),Counter(x['fase'] for x in results))
if len(results)!=112 or issues:sys.exit(1)
assert len(set(ids))==len(ids)
assert len(list((root/'raw/final').glob('*.csv')))==92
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

## 2. Instrumentación de la matriz

**[NOTE]**
Se reutilizó `observe.py` de la calibración, junto al siguiente bloque guardado como `final.py` fuera del árbol versionado. Con la [configuración del ejecutor](../../../../scripts/resilience/README.md), los mismos permisos de lectura, `OE6_SERIES` apuntando a una carpeta nueva y `PYTHONPATH` como en el apartado anterior, se usó `python final.py --phase final --commit-sha 8972d8f844f895de95dfd18948cbffbf8da53efa --out-dir <serie>/final`. La espera de estabilización incluye el tiempo de verificar los binarios. La medición de las consultas comienza después de la sonda y el calentamiento.

```python
import observe, time, os, subprocess
from pathlib import Path
m=observe.matrix
orig=m.recreate_for_profile
probe=m.gateway_probe_ready
pending=None
root=Path(os.environ['OE6_SERIES'])
ref=Path('docs/results/oe6/2026-12-20-0111-4dd0e84a/piloto/images-full.txt')
def images(profile):
    def docker(*args):
        return subprocess.check_output(['docker',*args],text=True,timeout=30).strip()
    with (root/'images.txt').open('a') as f:
        for line in ref.read_text(encoding='utf-8-sig').splitlines():
            _,name,_,_,expected=line.split()
            image=docker('inspect','--format','{{.Image}}',name)
            digest=docker('exec',name,'sha256sum','/app/service.jar').split()[0]
            print(m.now_iso(),profile,name,image,digest,file=f)
            assert digest==expected,name
        assert 'SPRING_PROFILES_ACTIVE='+profile in docker('inspect','--format','{{range .Config.Env}}{{println .}}{{end}}','oe6-integration').splitlines()
def switch(profile,env):
    global pending
    orig(profile,env)
    pending=profile
def ready(*a):
    global pending
    if pending:
        start=time.monotonic()
        images(pending)
        time.sleep(max(0,60-time.monotonic()+start))
        pending=None
    return probe(*a)
m.recreate_for_profile=switch
m.gateway_probe_ready=ready
images('baseline')
raise SystemExit(observe.pilot())
```

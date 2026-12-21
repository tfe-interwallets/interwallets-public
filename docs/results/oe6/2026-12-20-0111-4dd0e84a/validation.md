# Método de captura y contraste de OE6
**Version 1.0.0** · InterWallets · 2026-12-20

---

## AI READING INSTRUCTION

Leé [SPEC] para verificar la [ficha](run-record.md). [NOTE] documenta la instrumentación del piloto.

---

## 1. Verificación sin servicios

**[SPEC]**
Guardar los dos primeros bloques Python como `audit.py` y `checks.py` en una carpeta temporal. Con Python 3.12 en UTF-8 y las aserciones activas, pasar a cada uno la ruta de una copia de esta serie como único argumento. El primero regenera `piloto/cross-check.csv`. Compararlo con el original. Se esperan 28 filas sin alertas, H de 73 ms, L de 3.573 ms, 480 correlaciones distintas, cinco inventarios con siete hashes estables por servicio y 29 capturas de recursos.

```python
"""Revisión de las evidencias locales del piloto OE6. Solo biblioteca estándar."""
from pathlib import Path
import csv, json, collections, math, statistics, sys
from datetime import datetime
root=Path(sys.argv[1])/'piloto'
sha='4dd0e84a8b9c439c21dede5d3d67a1839351be49'
profiles=['baseline','retry','cb','full']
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

def audit(f):
    esc,prof,rep=f.stem.split('__')
    e=int(esc[1])
    assert rep=='r1' and prof in profiles
    rows=list(csv.DictReader(f.open(encoding='utf-8-sig')))
    snap=json.loads((root/'cb'/(f.stem+'.cb.json')).read_text(encoding='utf8'))
    contrast=json.loads((root/'contrast'/f.name.replace('.csv','.json')).read_text(encoding='utf8'))
    assert len(contrast['warmup'])==5
    for w in contrast['warmup']:
        assert w['http']==200 and check(w,1)=='completa'
    assert all(r['perfil']==prof and r['escenario']==esc and r['repeticion']=='1' and r['commit_sha']==sha for r in rows)
    assert len({r['run_id'] for r in rows})==1
    out=[r for r in rows if r['phase']=='outage']
    obs=[r for r in rows if r['phase']!='outage']
    assert len(out)==(10 if e==6 else 0)
    assert [int(r['n_obs']) for r in obs]==list(range(1,len(obs)+1))
    assert e==6 or len(obs)==10
    assert len(rows)==len(contrast['responses'])
    controls=contrast['controls']
    assert len(controls)==(2 if e==1 else 4 if e==6 else 3)
    for idx,c in enumerate(controls):
        assert c['port']==('9101' if idx==0 else '9102')
        s=c['settings']
        cond=e if idx==2 else 1
        assert s==dict(down=cond in (5,6),latencyMs={2:1500,3:2500}.get(cond,0),failureRate=0.3 if cond==4 else 0,staleData=cond==7,incomplete=cond==8)
    assert snap['circuitbreakers_http_status']==snap['circuitbreakerevents_http_status']==200
    states=snap['circuitbreakers']['circuitBreakers']
    events=snap['circuitbreakerevents']['circuitBreakerEvents']
    b=states['sim-b']
    assert states['sim-a']['state']=='CLOSED' and states['sim-a']['failedCalls']==0
    transitions=[v.get('stateTransition') or '' for v in events if v['type']=='STATE_TRANSITION' and v['circuitBreakerName']=='sim-b']
    if prof in ('baseline','retry'):
        assert not transitions
    if prof in ('cb','full') and e in (5,6):
        assert any(('CLOSED to OPEN' if e==5 else 'OPEN to HALF_OPEN') in t for t in transitions)
    deltas=[]; extra=[]; flags=[]; maximum=0
    for i,(r,response) in enumerate(zip(rows,contrast['responses'])):
        assert response['http']==int(r['http_status'])==200 and 'token_refreshed=False' in r['detalle']
        assert r['sim_a_presente_correcto']=='True' and response['correlation']
        cat=check(response,e)
        assert r['clasificacion']==cat
        if e!=4:
            expected='completa' if e in (1,2) or (e==6 and i==len(rows)-1) else 'parcial'
            if cat!=expected: flags.append('resultado:'+str(i+1))
        assert r['intentos_provider_b_total']!='' and r['intentos_provider_b_total_delta']!=''
        counts=[v for k,v in json.loads(r['intentos_b_por_endpoint_delta']).items() if k.endswith('/balance')]
        mx=max(counts,default=0)
        maximum=max(maximum,mx)
        if mx>(3 if prof in ('retry','full') else 1):flags.append('intentos:'+str(i+1))
        if e==1 and sum(counts)!=2:flags.append('E1:'+str(i+1))
        deltas.append(sum(counts))
        extra.append(sum(max(0,v-1) for v in counts))
    if prof in ('retry','baseline') and b['state']!='CLOSED': flags.append('CB')
    if e==5 and prof in ('cb','full') and (b['state']!='OPEN' or 0 not in deltas): flags.append('E5')
    lats=[float(r['latencia_ms']) for r in obs]
    return dict(profile=prof,scenario=esc[:2],n=len(obs),outage=len(out),complete=sum(r['clasificacion']=='completa' for r in obs),partial=sum(r['clasificacion']=='parcial' for r in obs),p50=round(pct(lats,.50),4),p95=round(pct(lats,.95),4),mean_calls=round(statistics.mean(deltas[len(out):]),3),additional=round(statistics.mean(extra[len(out):]),3),max_endpoint=maximum,zero_calls=deltas.count(0),cb=b['state'],recovery=obs[-1]['recovery_elapsed_s'],flags='|'.join(flags))
items=[]
for f in sorted((root/'raw'/'piloto').glob('*.csv')):
    if not (root/'contrast'/(f.stem+'.json')).exists(): continue
    try:
        item=audit(f)
    except Exception as exc:
        print('ERROR:',f.name)
        raise
    items.append(item)
items.sort(key=lambda r:(profiles.index(r['profile']),r['scenario']))
for item in items:
    print(*(str(x) for x in item.values()))
if len(items)==28:
    assert len(set((x['profile'],x['scenario']) for x in items))==28
    assert sum(x['n'] for x in items if x['scenario']!='E6')==240
    h=math.ceil(max(r['p95'] for r in items if r['scenario']=='E1'))
    limit=min(5000,3500+h)
    print("H L R Rcb",h,limit,limit/1000,30+limit/1000)
    with (root/'cross-check.csv').open('w',encoding='utf8',newline='') as stream:
        writer=csv.DictWriter(stream,fieldnames=list(items[0]),lineterminator='\n')
        writer.writeheader()
        writer.writerows(items)

```

```python
import csv,json,collections,sys,re
from pathlib import Path
base=Path(sys.argv[1])
p=base/'piloto'
imgs=list(base.glob('*/images-*.txt'))
hashes=collections.defaultdict(set)
for f in imgs:
 for line in f.read_text(encoding='utf-8-sig').splitlines():
    prof,name,img,conf,jar=line.split()
    hashes[name].add(jar)
print(len(imgs),len(hashes),set(map(len,hashes.values())))
assert len(imgs)==5 and len(hashes)==7 and all(len(x)==1 for x in hashes.values())
c=collections.Counter()
ids=[]
for f in (p/'raw/piloto').glob('*.csv'):
  for r in csv.DictReader(f.open()):
    c[(r['phase'] or 'normal',r['clasificacion'])]+=1
    assert 'token_refreshed=True' not in r['detalle']
  q=json.loads((p/'contrast'/(f.stem+'.json')).read_text())
  ids.extend(x['correlation'] for x in q['responses'])
print(c,len(ids),len(set(ids)))
mem=[]
for f in base.glob('*/resources.txt'):
 for block in f.read_text().strip().split('\n\n'):
    lines=block.splitlines()
    assert len(lines)==21
    assert all(x.endswith(' 0 running false') for x in lines[1:11])
    mem.append(sum(float(x.split()[-1].strip('%')) for x in lines[-10:]))
print(len(mem),min(mem),max(mem))
for f in (p/'raw/piloto').glob('E6*'):
 rs=list(csv.DictReader(f.open()))
 print(f.stem, sum(int(r['intentos_provider_b_balance_delta']) for r in rs[:10]),sum(int(r['intentos_provider_b_balance_delta']) for r in rs[10:]))
print('files',len(list(base.rglob('*.*'))))
```

## 2. Observación local durante la ejecución

**[NOTE]**
Se usaron los dos bloques siguientes fuera del repositorio como `observe.py` y `settle.py`, juntos en una carpeta temporal. Desde la raíz, con `PYTHONPATH` apuntando a `scripts/resilience`, el entorno de la [guía](../../../../scripts/resilience/README.md) y las credenciales locales, se emplearon los argumentos de `run_matrix.py`. Usar destinos nuevos para cualquier reproducción. La segunda invocación corresponde únicamente a la incidencia de esta serie.

```text
python observe.py --phase piloto --commit-sha 4dd0e84a8b9c439c21dede5d3d67a1839351be49 --out-dir <destino>/piloto
python settle.py --phase piloto --only cb/E1-normal --commit-sha 4dd0e84a8b9c439c21dede5d3d67a1839351be49 --out-dir <destino>/recheck
```

Se leyó una cabecera adicional durante la petición y se extrajeron campos de la respuesta después de medirla. Las capturas de Docker se tomaron entre celdas. Mantener la instrumentación al comparar series para limitar variaciones de tiempo.

```python
"""Observación local del piloto. Ejecutar con PYTHONPATH=scripts/resilience desde la raíz."""
import json, os, subprocess, sys, urllib.request
from pathlib import Path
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
            row['providers']=[dict(providerId=p['providerId'],status=p['status'],accounts=[{k:acc.get(k) for k in ('maskedRef','currency','balanceType','cents','updatedAt','stale')} for acc in p['accounts']]) for p in payload.get('providers',[])]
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
    def monitored(cmd,**kw):
        if cmd[0]!=sys.executable:
            return execute(cmd,**kw)
        cmd[1]=str(Path(__file__).resolve())
        result=execute(cmd,**kw)
        out=Path(cmd[cmd.index('--out')+1])
        root=out.parents[2]
        names=['oe6-'+x for x in ('postgres','redis','keycloak','eureka','gateway','integration','query','consent','sim-a','sim-b')]
        def docker(*argv):
            return subprocess.check_output(['docker',*argv,*names],text=True,env={k:v for k,v in os.environ.items() if not k.startswith('KEYCLOAK_')},timeout=35)
        try:
            state=docker('inspect','--format','{{.Name}} {{.Image}} {{.RestartCount}} {{.State.Status}} {{.State.OOMKilled}}')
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

```python
import time
import observe
probe = observe.matrix.gateway_probe_ready
def settled(*args):
    print('Extra settling time before the pre-measurement gateway probe: 60 s', flush=True)
    time.sleep(60)
    return probe(*args)
observe.matrix.gateway_probe_ready=settled
raise SystemExit(observe.pilot())

```

# Repetición selectiva de OE6

**[SPEC]** Usar el árbol `fb321802dda14550fb0d5752bc4c3d200d651a28` y la [preparación original](../2026-12-21-0051-cc522ca/method.md). Se conservan abc.yml, setup.py y observe.py. Cambiar los directorios, el nombre de proyecto Compose y todas las credenciales. Usar los tres archivos de abajo en lugar de las versiones anteriores. Copiar [thresholds.json](../2026-12-21-0051-cc522ca/thresholds.json) de la primera serie sin ejecutar freeze.py. La fecha de las dos cuentas sintéticas de Sim-C se fijó al día de Buenos Aires en la base aislada. Los fallos se inyectaron en Sim-B.

**[NOTE]** Para cada fase, primero piloto y luego final, usar la misma orden de observación con el filtro siguiente.

```text
--only E8-respuesta-incompleta,cb/E3-lento-2500,cb/E4-transitorios-30,cb/E5-caida-sostenida,cb/E6-recuperacion,full/E3-lento-2500,full/E4-transitorios-30,full/E5-caida-sostenida,full/E6-recuperacion
```

Ejecutar `python <lab>/audit.py <serie> <fase> <sha>` y las comprobaciones check_alarms.py y summarize.py de la guía original. Tras ambas fases, ejecutar `python <lab>/extra.py <serie>`. La auditoría compara con baseline solo en E8, el único escenario con referencia repetida. En el filtro no hay E1. El cero de anomalías E1 del informe automático no es una medición nueva de la referencia sana.

**[SPEC]** En E8 se verifican las dos cuentas desconocidas de B, su estado, la ausencia de importes inventados y los saldos y totales de A y C. Se contrastan dos lecturas para respuesta incompleta. Para el rechazo por circuito abierto se exige full, cero lecturas y estado OPEN comprobado por Actuator justo después de la consulta, fuera de la latencia medida. En el contraste independiente de la celda se verifican además dos rechazos por cada consulta bloqueada. Los datos agregados de E6 separan caída y recuperación.

## tri.py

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
def classify(status,payload,scenario='',**evidence):
    result=orig(status,payload,scenario,**evidence)
    if status==200 and result[0]!='incorrecta' and check(payload,7 if scenario.startswith('E7') else 1)!=result[0]:
        return 'incorrecta',result[1],False,result[3],result[4]+';abc_mismatch'
    return result
rr.valid_stale_scenario=lambda payload,providers:check(payload,7)=='parcial'
rr.classify_balances=classify
```

## audit.py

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
sha=sys.argv[3]
def pct(seq,q):
    a=sorted(seq)
    pos=(len(a)-1)*q
    i=int(pos)
    return a[i]+(a[math.ceil(pos)]-a[i])*(pos-i)
L=json.loads((base/'thresholds.json').read_text())['L_ms']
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
        if e==8:
            reason=next(p for p in v['providers'] if p['providerId']=='sim-b').get('reason')
            calls=int(x['intentos_provider_b_balance_delta'])
            if reason=='circuit_open':
                assert profile=='full' and calls==0 and 'open_verified=True' in x['detalle'] and state=='OPEN'
            else:assert reason=='incomplete_response' and calls==2
            assert cat=='parcial'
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
if len(results)!=(44 if phase_name=='final' else 12) or issues:sys.exit(1)
assert len(set(ids))==len(ids)
assert len(list((root/'raw'/phase_name).glob('*.csv')))==(34 if phase_name=='final' else 10)
write('observations.csv',results)
ref={(x['escenario'],x['repeticion'],x['fase']):x for x in results if x['perfil']=='baseline'}
pairs=[]
groups=defaultdict(list)
for x in results:
    if x['perfil']=='baseline':continue
    if x['escenario'][1]!='8':continue
    y=ref[x['escenario'],x['repeticion'],x['fase']]
    d=dict(escenario=x['escenario'],perfil=x['perfil'],fase=x['fase'],repeticion=x['repeticion'],completas_pp=100*(x['completas']/x['n']-y['completas']/y['n']),p95_ms=x['p95_ms']-y['p95_ms'],llamadas_b_media=x['llamadas_b_media']-y['llamadas_b_media'],recuperacion_s=x['recuperacion_s']-y['recuperacion_s'] if x['recuperacion_s']!='' and y['recuperacion_s']!='' else '')
    groups[x['escenario'],x['perfil'],x['fase']].append(d)
for g in groups.values():
    pairs.extend(g)
    pairs.append({k:'mediana' if k=='repeticion' else st.median(z[k] for z in g) if isinstance(v,(float,int)) and all(z[k]!='' for z in g) else v for k,v in g[0].items()})
write('differences.csv',pairs)
```

## extra.py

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
for phase,n in [('piloto',10),('final',34)]:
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
                assert x['clasificacion']=='parcial'
                calls=int(x['intentos_provider_b_balance_delta'])
                if b['reason']=='circuit_open':
                    assert calls==0 and 'full' in f.name and 'open_verified=True' in x['detalle']
                else:assert b['reason']=='incomplete_response' and calls==2
            snapshot=json.loads((root/'cb'/(f.stem+'.cb.json')).read_text())
            breaker=snapshot['circuitbreakers']['circuitBreakers']['sim-b']
            rejected=sum(x['intentos_provider_b_balance_delta']=='0' for x in rows)
            print(f.stem,rejected,breaker['notPermittedCalls'])
            assert breaker['notPermittedCalls']==2*rejected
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
    for p in ('cb','full'):
        a=[float(r['recuperacion_s']) for r in obs if r['perfil']==p and r['fase']=='recovery']
        e4=[r for r in obs if r['perfil']==p and r['escenario'].startswith('E4')]
        print(p,a,st.median(a),round(pct(a,.95),5),[r['completas'] for r in e4],round(sum(float(r['llamadas_b_media'])*int(r['n']) for r in e4)))
print('IDs',len(ids))
```

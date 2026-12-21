"""Compare actual client samples at matching game ticks. Usage: python compare.py ROOT TRIAL [CSV]."""
import csv
from pathlib import Path
import sys

root, run = Path(sys.argv[1]), sys.argv[2]
roles = ('Bridge', 'Pilot', 'Observer')
logs = [(root / role / (run+'.log')).read_text(errors='replace').splitlines() for role in roles]

def records(log, kind):
    result = {}
    for line in log:
        if line.startswith(kind+' t='):
            data = dict(x.split('=',1) for x in line.split()[1:] if '=' in x)
            result[int(data['t'])] = data
    return result

def state(data):
    return tuple(int(data[k]) for k in ('helm','angle','open'))

server = records(logs[0], 'AUTH')
travel = records(logs[0], 'TRIAL')
clients = [records(log, 'REPLICA') for log in logs[1:]]
views = [records(log, 'FRAME') for log in logs[1:]]
times = sorted(set(server).intersection(*clients, *views))
assert len(times) >= 85, ('Missing concurrent samples', len(times))
rows=[]
for t in times:
    values = [t]
    for series in [server,*clients]:
        values.extend(state(series[t]))
    for series in views:
        values.extend(float(series[t][key]) for key in ('belly','sag','gap','min'))
    rows.append(values)
if len(sys.argv)>3:
    with open(sys.argv[3],'w',newline='') as output:
        writer=csv.writer(output,lineterminator='\n')
        writer.writerow(['tick']+[role+'_'+k for role in roles for k in ('helm','angle','open')]
                        +[role+'_'+k for role in roles[1:] for k in ('belly','sag','gap','min')])
        writer.writerows(rows)
print('Matching states',sum(r[4:7]==r[7:10] for r in rows),'/',len(times))
for name,i,j in [('helm',4,7),('angle',5,8),('open',6,9),('belly',10,14),('sag',11,15)]:
    errors=sorted(abs(r[i]-r[j]) for r in rows)
    p95=errors[int(.95*(len(errors)-1))]
    print(name, 'p95',round(p95,4),'max',round(errors[-1],4))
    # Regression thresholds in degrees, sixtieths of sail, or blocks. Ignore isolated transit differences.
    assert p95 <= {'helm':0,'angle':5,'open':5,'belly':.25,'sag':.1}[name], name
print('Server',travel[max(travel)])
for role,log,frames in zip(roles[1:],logs[1:],views):
    print(role,len(frames), 'frames', [s for s in log if s.startswith('CREW ')][:6])
    assert not any('movement packet for a non-existent' in s or 'Error in onClientTick' in s for s in log)
    assert all(int(f['meshes'])==4 and int(f['ropes'])==26 and int(f['sheets'])==8
               and ('returns' not in f or int(f['returns'])==8)
               and float(f['gap'])<.001 and float(f['min'])>=0 for f in frames.values())
assert all(f['aboard']=='true' and int(f['lines'])==26 for f in server.values())
assert float(travel[max(travel)]['net'])>12
assert any(float(sample['wind'])>2 for sample in travel.values())
assert any(float(sample['wind'])<-2 for sample in travel.values())
for frames in views:
    assert max(float(v['belly']) for t,v in frames.items() if 30<t<120)>.4
    assert min(float(v['belly']) for t,v in frames.items() if 160<t<320)<.05
    assert max(float(v['belly']) for t,v in frames.items() if t>410)>.4
for t,goal in [(110,(30,25,60)),(195,(30,25,15)),(330,(-30,-30,15)),(410,(-30,-30,60)),(510,(0,0,60))]:
    assert any(all(state(series[tick])==goal for series in [server,*clients])
               for tick in times if abs(tick-t)<=5), ('Missed command',t)
if any(line.startswith('REMOUNT ') for line in logs[0]):
    def entry(prefix):
        return next(line for line in logs[0] if line.startswith(prefix))
    uid = entry('ASSEMBLED tool=').split('=')[1]
    assert uid != 'null' and ('tool='+uid) in entry('DRYDOCK ')
    assert ('tool='+uid+' active=26') in entry('REMOUNT ')
    print(entry('DRYDOCK '),entry('REMOUNT '))
    battle = records(logs[0],'BATTLE')
    stages = [battle]+[records(log,'BATTLEVIEW') for log in logs[1:]]
    for role,stage in zip(roles,stages):
        assert any(int(s['rudder'])!=0 for s in stage.values()), role+' wheel'
        assert any(550<t<595 and int(s['damage'])>0 and s['hole']=='true' for t,s in stage.items()), role+' hit'
        assert any(600<=t<650 and int(s['damage'])==0 and s['hole']=='false' for t,s in stage.items()), role+' repair'
        assert any(t>=700 and s['hole']=='true' for t,s in stage.items()), role+' breach'
        print(role,'wheel, damage, repair, breach OK')
    assert battle[580]['planks']=='2' and battle[600]['planks']=='1' and battle[600]['patch']=='0'
    drop = float(battle[640]['y'])-float(battle[max(battle)]['y'])
    print('Descent',round(drop,2))
    assert drop>6 and not any(line.startswith('SATURATE') for line in logs[0])
    for log in logs[1:]:
        assert not any('UDP channel exception' in line for line in log)
print('PASS')

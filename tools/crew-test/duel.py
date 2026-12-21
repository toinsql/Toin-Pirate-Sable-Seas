"""Check both independent Sable vessels plus actual Simulated/CBC traffic."""
from pathlib import Path
import csv
import sys

root, trial = Path(sys.argv[1]), sys.argv[2]
server, *clients = [(root / role / (trial+'.log')).read_text(errors='replace').splitlines()
                    for role in ('Bridge','Pilot','Observer')]

def records(log,prefix):
    for line in log:
        if line.startswith(prefix+' '):
            yield dict(token.split('=',1) for token in line.split() if '=' in token)

def series(log,prefix):
    return {int(s['t']):s for s in records(log,prefix)}

proxy = (root/(trial+'.proxy')).read_text().splitlines()
streams = {}
for line in proxy:
    if line.startswith('LOSS '):
        _, port, direction, total, lost = line.split()
        streams[port,direction] = int(total),int(lost)
print('UDP observations',streams)
assert sum(d=='down' for p,d in streams)==2
assert all(total==10*lost for total,lost in streams.values())
assert sum('UDP authentication complete' in line for line in server)>=2
for log in [server,*clients]:
    assert not any('non-existent sub-level' in line or 'UDP channel exception' in line or
                   'Encountered an unexpected exception' in line or 'Reported exception' in line for line in log)
guns = [s for s in server if s.startswith('GUN ')]
print(*guns,sep='\n')
assert len(guns)==2 and all('entity=null' not in s and 'error=null' in s for s in guns)
shots = [s for s in server if s.startswith('SHOT ') and 'type=createbigcannons:ap_autocannon' in s]
print('Shots',len(shots))
assert len(shots)==10
for side in (1,-1):
    origins=[s for s in records(server,'SHOT') if s['type']=='createbigcannons:ap_autocannon' and int(s['side'])==side]
    assert len(origins)==5 and all(float(s['nearest'])<8 for s in origins)
aboard=list(records(server,'PILOT'))
assert len(aboard)>=50 and all(s['aboard']=='true' for s in aboard)
assert any(s['tool']=='true' for s in aboard if int(s['t'])>=395)
boats = [{int(r['t']):r for r in records(server,'DUEL') if r['side']==str(side)} for side in (1,-1)]
for boat in boats:
    assert len(boat)>90
    print('Vessel',boat[0]['side'],'first',boat[0],'last',boat[max(boat)])
    assert abs(float(boat[0]['z'])-float(boat[max(boat)]['z']))>10
    assert any(r['battle']=='true' for r in boat.values())
    assert max(int(r['holes']) for r in boat.values())>0
    assert all(int(r['lines'])==26 for r in boat.values())
    assert boat[0]['battle']=='false' and int(boat[0]['holes'])==0
    assert all(int(r['holes'])==0 and r['battle']=='false' for t,r in boat.items() if t<=25)
    assert any(int(r['holes'])>0 and r['battle']=='true' for t,r in boat.items() if 25<t<=60)
assert abs(float(boats[0][350]['yaw'])-float(boats[0][200]['yaw']))>2
assert all(int(s['rudder'])==0 for s in boats[1].values())
assert 'LOCKED planks=16' in server
paid=16-int(next(records(server,'PATCHED'))['planks'])
assert paid==int(boats[0][640]['holes'])>0 and int(boats[0][670]['holes'])==0
assert int(boats[1][670]['holes'])>0
print('Oak planks consumed',paid)
assert any(s.startswith('HOLD ') for s in clients[0])
assert len(list(records(clients[0],'TURN')))==3
replicas=[series(log,'REPLICA') for log in clients]
frames=[series(log,'FRAME') for log in clients]
for data in replicas:
    for key,boat in zip(('holesA','holesB'),boats):
        for mark in [15,140,350,670]:
            assert any(int(row[key])==int(boat[mark]['holes']) for t,row in data.items() if abs(t-mark)<=5), (key,mark)
for data in [boats[0],*replicas]:
    angles=[int(s['rudder']) for s in data.values()]
    assert min(angles)<=-20 and max(angles)>=20 and int(data[max(data)]['rudder'])==0
    assert min(int(s['open']) for s in data.values())==0 and int(data[max(data)]['open'])==60
for data in frames:
    assert len(data)>90
    assert all(int(s['meshes'])==4 and int(s['returns'])==8 and int(s['sheets'])==8 and int(s['ropes'])==26
               and float(s['gap'])<.001 and float(s['min'])>=0 for s in data.values())
times=sorted(set(boats[0]).intersection(*replicas,*frames))
assert len(times)>85
keys=['rudder','angle','open']
def control(row):
    return [int(row[k]) for k in keys]
agree=sum(control(replicas[0][t])==control(replicas[1][t]) for t in times)
print('Replica agreement',agree,'/',len(times))
for key in keys+['belly','sag']:
    a,b=replicas if key in keys else frames
    errors=sorted(abs(float(a[t][key])-float(b[t][key])) for t in times)
    print(key,'p95',round(errors[int(.95*(len(errors)-1))],4),'max',round(errors[-1],4))
for mark in [55,145,295,385,510,665]:
    assert any(all(control(rows[t])==control(boats[0][t]) for rows in replicas)
               for t in times if abs(t-mark)<=10),mark
if len(sys.argv)>3:
    with open(sys.argv[3],'w',newline='') as f:
        writer=csv.writer(f,lineterminator='\n')
        writer.writerow(['tick']+[role+'_'+k for role in ('server','pilot','observer') for k in keys]+
                        [role+'_'+k for role in ('pilot','observer') for k in ('belly','sag','gap')]+
                        [role+'_'+k for role in ('A','B') for k in ('x','y','z','yaw','holes','lines','battle')]+
                        [role+'_'+k for role in ('pilot','observer') for k in ('holesA','holesB')])
        for t in times:
            writer.writerow([t]+sum((control(rows[t]) for rows in [boats[0],*replicas]),[])+
                            [rows[t][k] for rows in frames for k in ('belly','sag','gap')]+
                            [rows[t][k] for rows in boats for k in ('x','y','z','yaw','holes','lines','battle')]+
                            [rows[t][k] for rows in replicas for k in ('holesA','holesB')])
print('PASS')

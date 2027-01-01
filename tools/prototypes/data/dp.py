import json,os,sys,re,collections,subprocess,pickle,zipfile,io
os.chdir(sys.argv[1]); O=sys.argv[2]
files=subprocess.run(['git','ls-files'],capture_output=True,text=True,encoding='utf8').stdout.split('\n')
rd=lambda p:open(p,encoding='utf-8-sig',errors='replace').read()
D='src/main/resources/smprpg-data/data/'
vn=json.load(open(O+'/vanilla_names.json')); van=collections.defaultdict(set)
TAGK=lambda p:p
def key(path):
    p=path.split('/'); ns=p[0]; r='/'.join(p[1:]); return ns,r
vset={n[5:].rsplit('.',1)[0] for n in vn if n.startswith('data/')}
own={f[len(D):].rsplit('.',1)[0]:f for f in files if f.startswith(D)}
J={k:json.loads(rd(f)) for k,f in own.items() if f.endswith('.json')}
kinds=sorted({'/'.join(k.split('/')[1:-1]) for k in vset})
print('vanilla kinds sample',[k for k in kinds if k.startswith('worldgen')][:60])
# own minecraft overrides not existing in vanilla
print('\nMINECRAFT-NAMESPACE FILES WITH NO VANILLA COUNTERPART',[k for k in own if k.startswith('minecraft/') and k not in vset])
same=[]
v=None
z=zipfile.ZipFile('run/cache/mojang_26.4.1.jar'); inner=[n for n in z.namelist() if n.startswith('META-INF/versions') and n.endswith('.jar')][0]; v=zipfile.ZipFile(io.BytesIO(z.read(inner)))
for k in J:
    if k in vset and json.loads(v.read('data/'+k+'.json'))==J[k]: same.append(k)
print('\nOVERRIDES IDENTICAL TO VANILLA',same)
def strs(o,path=''):
    if isinstance(o,str): yield path,o
    elif isinstance(o,dict):
        for a,b in o.items(): yield from strs(b,path+'/'+a)
    elif isinstance(o,list):
        for b in o: yield from strs(b,path+'[]')
allk=set(own)|vset
code='\n'.join(rd(f) for f in files if f.endswith(('.kt','.java')))
yml='\n'.join(rd(f) for f in files if f.startswith('run/plugins/CraftEngine/resources/smprpg') and f.endswith('.yml'))
CE=pickle.load(open(O+'/ce.pkl','rb')); enum,mc,_=pickle.load(open(O+'/rec.pkl','rb'))
blocks=set(CE['blocks'])
leafs=collections.defaultdict(set)
for k in allk: 
    ns,r=key(k); parts=r.split('/')
    for i in range(1,len(parts)): leafs[ns+':'+'/'.join(parts[i:])].add('/'.join(parts[:i]))
used=collections.defaultdict(set); miss=collections.defaultdict(set)
for k,j in J.items():
    for p,s in strs(j):
        t=s.lstrip('#')
        if s.startswith('#'):
            if t not in leafs or not any(x.startswith('tags') for x in leafs[t]): miss['tag '+t].add(k)
        if ':' in t and re.fullmatch(r'[a-z_]+:[a-z0-9_./]+',t):
            used[t].add(k)
            if t.startswith('smprpg:') and t not in leafs and t[7:] not in enum and t not in blocks: miss[t].add((k,p[-60:]))
print('\nUNRESOLVED smprpg/tag refs'); [print(a,sorted(map(str,b))[:3]) for a,b in sorted(miss.items())]
print('\nOWN FILES NEVER REFERENCED (json/code/yaml literal)')
for k in sorted(own):
    ns,r=key(k)
    if ns=='minecraft' and k in vset: continue
    c=[ns+':'+'/'.join(r.split('/')[i:]) for i in range(1,len(r.split('/')))]
    leaf=r.split('/')[-1]
    hit=any((used.get(x,set())-{k}) or x in code or x in yml for x in c)
    if not hit: print(k,'| leaf in code' if leaf in code or leaf.upper() in code else '')
# loot items
bad=collections.Counter()
for k,j in J.items():
    if '/loot_table/' in k or '/recipe/' in k:
        for p,s in strs(j):
            m=re.fullmatch(r'minecraft:([a-z_0-9]+)',s)
            if p.endswith(('/name','/item','/id')) and m and m[1] not in mc: bad[(s,k)]+=1
        for m in re.findall(r'item-type[\\":\s]+([a-z_0-9]+)',json.dumps(j)):
            if m not in enum: bad[('pdc '+m,k)]+=1
print('\nLOOT bad ids',bad)
print('\nloot tables',[k for k in own if '/loot_table/' in k])

import json,os,re,sys,zipfile,collections,subprocess
R=sys.argv[1]; os.chdir(R)
files=subprocess.run(['git','ls-files'],capture_output=True,text=True,encoding='utf8').stdout.split('\n')
P='resourcepack/assets/'
def rd(p): return open(p,encoding='utf-8-sig',errors='replace').read()
defs=collections.defaultdict(dict)
for f in files:
    if not f.startswith(P): continue
    ns,rest=f[len(P):].split('/',1)
    for k,e in (('models','.json'),('textures','.png'),('items','.json'),('equipment','.json'),('sounds','.ogg'),('blockstates','.json')):
        if rest.startswith(k+'/') and rest.endswith(e): defs[k][ns+':'+rest[len(k)+1:-len(e)]]=f
def q(s,d='minecraft'): return s if ':' in s else d+':'+s
bad=[]; J={}
for f in files:
    if f.startswith('resourcepack/') and f.endswith(('.json','.mcmeta')):
        try: J[f]=json.loads(rd(f))
        except Exception as e: bad.append((f,str(e)))
def strings(o):
    if isinstance(o,str): yield o
    elif isinstance(o,dict):
        for k,v in o.items(): yield from strings(v)
    elif isinstance(o,list):
        for v in o: yield from strings(v)
# refs
used={k:set() for k in defs}; missing=collections.defaultdict(set)
mref=collections.defaultdict(set)
def want(kind,i,src):
    i=q(i); 
    if i in defs[kind]: 
        if i not in used[kind]: used[kind].add(i); return True
    elif not i.startswith('minecraft:') : missing[kind,i].add(src)
    return False
code='\n'.join(rd(f) for f in files if f.endswith(('.kt','.java')))
yml='\n'.join(rd(f) for f in files if f.startswith('run/plugins/CraftEngine/resources/smprpg') and f.endswith('.yml'))
enum=set(x.lower() for x in re.findall(r'^\s{4}([A-Z][A-Z0-9_]*)\s*\(',rd('src/main/java/xyz/devvydont/smprpg/items/CustomItemType.java'),re.M))
# models reached from items / blockstates
def walk_model(i,src):
    i=q(i)
    if want('models',i,src):
        j=J.get(defs['models'][i],{})
        if 'parent' in j: walk_model(j['parent'],i)
        for t in (j.get('textures') or {}).values():
            if isinstance(t,dict): t=t.get('sprite') or t.get('texture') or ''
            if t and not t.startswith('#'): want('textures',t,i)
        for o in j.get('overrides',[]): walk_model(o['model'],i)
def item_models(o,src):
    if isinstance(o,dict):
        for k in ('model','base'):
            if isinstance(o.get(k),str): walk_model(o[k],src)
        for v in o.values(): item_models(v,src)
    elif isinstance(o,list):
        for v in o: item_models(v,src)
itemroots=set(x for x in defs['items'] if x.startswith('minecraft:'))
text=code+yml
for i in defs['items']:
    path=i.split(':')[1]; leaf=path.split('/')[-1]
    if i.startswith('minecraft:') or i in text or leaf in enum or '"'+path+'"' in code or '/'+leaf in yml: itemroots.add(i)
deaditems=sorted(set(defs['items'])-itemroots)
for i in itemroots: item_models(J.get(defs['items'][i],{}),i)
for i,f in defs['blockstates'].items(): item_models(J.get(f,{}),i)
# CE yaml: any namespaced or ns:path string with args expanded approx: literal matches
for m in set(re.findall(r'[a-z_]+:[a-z0-9_./]+',yml)):
    if m in defs['models']: walk_model(m,'yaml')
    if m in defs['textures']: want('textures',m,'yaml')
for m in set(re.findall(r'[a-z_]+:[a-z0-9_./]+',code)):
    if m in defs['models']: walk_model(m,'code')
    if m in defs['textures']: want('textures',m,'code')
for i,f in defs['equipment'].items():
    for lt,ls in J.get(f,{}).get('layers',{}).items():
        for l in ls:
            t=q(l['texture']); ns,p=t.split(':'); want('textures',f'{ns}:entity/equipment/{lt}/{p}',i)
for f in files:
    if f.startswith(P) and '/font/' in f and f in J:
        for s in strings(J[f]):
            if s.endswith('.png'): want('textures',s[:-4],f)
# data-driven textures: datapack variants
dp='\n'.join(rd(f) for f in files if f.startswith('src/main/resources/smprpg-data') and f.endswith('.json'))
for m in set(re.findall(r'"([a-z_]+:[a-z0-9_./]+)"',dp)):
    for c in (m,): 
        if c in defs['textures']: want('textures',c,'datapack')
        ns,p=c.split(':')
# sounds
snd=J.get(P+'smprpg/sounds.json',{}); sused=set(); smiss=[]
for ev,d in snd.items():
    for s in d['sounds']:
        n=q(s if isinstance(s,str) else s['name'])
        if isinstance(s,dict) and s.get('type')=='event': continue
        if n in defs['sounds']: sused.add(n)
        elif not n.startswith('minecraft:'): smiss.append((ev,n))
evused=lambda e: 'smprpg:'+e in text or '"'+e+'"' in code or 'smprpg:'+e in dp
print('bad json',bad)
print('enum',len(enum))
for k in defs: print(k,'defined',len(defs[k]),'reached',len(used[k]) if k in used else '')
print('\nITEM DEFS not referenced',len(deaditems),deaditems)
def dump(n,s):
    s=sorted(s); c=collections.Counter('/'.join(x.split('/')[:-1]) for x in s); print('\nUNREACHED',n,len(s)); print(c.most_common(60)); open(sys.argv[2]+'/unreached_'+n+'.txt','w').write('\n'.join(s))
dump('models',set(defs['models'])-used['models']); dump('textures',set(defs['textures'])-used['textures'])
print('\nMISSING'); [print(k,sorted(v)[:3]) for k,v in sorted(missing.items())]
print('\nsounds: missing',smiss,'\nunused files',sorted(set(defs['sounds'])-sused),'\nevents unused',[e for e in snd if not evused(e)])
whens=set(re.findall(r'"when":\s*"(smprpg:[a-z0-9_]+)"','\n'.join(rd(f) for f in files if f.startswith(P+'minecraft/items'))))
strip=lambda w:w.split(':')[1]
print('\nWHEN cases not in enum',len(whens),sorted(w for w in whens if strip(w) not in enum and strip(w).removesuffix('_ui') not in enum))
ids=set(re.findall(r'"(smprpg:[a-z_0-9/]+)"',code)); print('\ncode smprpg ids with ui/ or model lacking items json',[i for i in ids if i.startswith('smprpg:ui/') and i not in defs['items']])
ev=set(re.findall(r'"((?:smprpg|audio|minecraft):[a-z_0-9]+\.[a-z0-9_.]+)"',code)); print('code sound events not in sounds.json',[e for e in ev if not e.startswith('minecraft:') and not (e.startswith('smprpg:') and e[7:] in snd)])
ev=set(re.findall(r'smprpg:([a-z_0-9]+\.[a-z0-9_.]+)',yml+dp)); print('yaml/dp sound events missing',[e for e in ev if e not in snd])
print('equipment',sorted(defs['equipment']))

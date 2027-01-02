import zipfile,json,re,sys,os,subprocess
os.chdir(sys.argv[1]); z=zipfile.ZipFile('run/plugins/CraftEngine/generated/resource_pack.zip'); N=set(z.namelist())
q=lambda s:s if ':' in s else 'minecraft:'+s
def j(p):
    try:return json.loads(z.read(p).decode('utf-8-sig'))
    except Exception as e: return None
models={n[7:].replace('/models/',':',1)[:-5]:n for n in N if n.startswith('assets/') and '/models/' in n and n.endswith('.json')}
def ms(o):
    if isinstance(o,dict):
        for k in('model','base'):
            if isinstance(o.get(k),str): yield q(o[k])
        for v in o.values(): yield from ms(v)
    elif isinstance(o,list):
        for v in o: yield from ms(v)
src=open('src/main/java/xyz/devvydont/smprpg/items/CustomItemType.java',encoding='utf8').read()
E={m.group(1).lower():' '.join(m.group(2).split())[:130] for m in re.finditer(r'^\s{4}([A-Z][A-Z0-9_]*)\s*\((.*?)\)[,;]',src,re.M|re.S)}
def cases(o,cur=None):
    if isinstance(o,dict):
        if 'when' in o and 'model' in o:
            w=o['when']; 
            for x in (w if isinstance(w,list) else [w]):
                if isinstance(x,str) and x.startswith('smprpg:'): cur=x
        for k in('model','base'):
            if isinstance(o.get(k),str): yield cur,q(o[k])
        for v in o.values(): yield from cases(v,cur)
    elif isinstance(o,list):
        for v in o: yield from cases(v,cur)
print('items def missing models (non-minecraft), with enum decl:')
seen=set()
for n in sorted(N):
    if n.startswith('assets/') and '/items/' in n and n.endswith('.json'):
        for w,m in cases(j(n) or {}):
            if not m.startswith('minecraft:') and m not in models and (n,w) not in seen:
                seen.add((n,w)); k=(w or '').split(':')[-1]; leaf=n.split('/items/')[1][:-5].split('/')[-1]
                own=[x for x in N if x.startswith('assets/smprpg/items/') and x.endswith('/'+(k or leaf)+'.json')]
                print(n[7:],w,m,'|',E.get(k or leaf),'| own def',own)
print('models with missing textures:')
tex={n[7:].replace('/textures/',':',1)[:-4] for n in N if '/textures/' in n and n.endswith('.png')}
bad={}
for m,p in models.items():
    for t in ((j(p) or {}).get('textures') or {}).values():
        if isinstance(t,str) and not t.startswith('#') and not q(t).startswith('minecraft:') and q(t) not in tex: bad.setdefault(q(t),[]).append(m)
for t,m in sorted(bad.items()): print(t,m[:2])

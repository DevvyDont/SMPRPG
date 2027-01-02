import os,sys,re,gzip,subprocess,json,pickle,collections
os.chdir(sys.argv[1]);O=sys.argv[2]
files=subprocess.run(['git','ls-files'],capture_output=True,text=True,encoding='utf8').stdout.split('\n')
rd=lambda p:open(p,encoding='utf-8-sig',errors='replace').read()
nbt=collections.defaultdict(set)
for f in files:
    if f.endswith('.nbt'):
        b=open(f,'rb').read(); b=gzip.decompress(b) if b[:2]==b'\x1f\x8b' else b
        for m in set(re.findall(rb'(?:smprpg|minecraft|craftengine):[a-z0-9_/]+',b)): nbt[m.decode()].add(f.split('/structure/')[-1])
L=[f.split('/loot_table/')[1][:-5] for f in files if 'data/smprpg/loot_table' in f]
print('loot via nbt',{l:sorted(nbt.get('smprpg:'+l,[])) for l in L}); print('nbt chests refs',[k for k in nbt if 'chests/' in k])
mp=json.load(open('run/plugins/CraftEngine/cache/custom_block_states.json'))
print(type(mp),list(mp.items())[:3],len(mp))
ce=sorted(k for k in nbt if k.startswith('craftengine:custom')); print('custom ids in nbt',len(ce)); 
ids={str(v).split(':')[-1] for v in mp.values()}; print('not in cache',[(k,sorted(nbt[k])) for k in ce if k.split(':')[1] not in ids and k.split('_')[1] not in ids][:20])
# enchantments
es=rd([f for f in files if f.endswith('services/EnchantmentService.kt')][0])
enc=set()
for f in files:
    if '/enchantments/definitions/' in f and f.endswith('.kt'):
        pass
reg=dict(re.findall(r'val (\w+)[^=\n]*=\s*(?:\n\s*)?(\w+)\(\s*(?:TypedKey|typedKey|generate|EnchantmentService)?[^"\n]*"([a-z_]+)"',es) and [(a,c) for a,b,c in re.findall(r'val (\w+)[^=\n]*=\s*(?:\n\s*)?(\w+)\([^"\n]*"([a-z_]+)"',es)])
print('enchant ids',len(reg)); ids=set(reg.values())
rec={re.search(r'^enchantment:\s*(\S+)',rd(f),re.M)[1]:f for f in files if 'recipes/enchanting/' in f}
print('recipe for unknown',set(rec)-ids,'\nno recipe',sorted(ids-set(rec)))
tags=collections.Counter()
for f in files:
    if 'smprpg-data/data' in f and '/tags/enchantment/' in f:
        for m in re.findall(r'"smprpg:([a-z_]+)"',rd(f)): tags[m]+=1
print('tag ids unknown',sorted(set(tags)-ids),'\nnot in any tag',sorted(ids-set(tags)))
# CE enum vs items
D=pickle.load(open(O+'/ce.pkl','rb')); items={i.split(':')[1] for i in D['items']}
src=rd('src/main/java/xyz/devvydont/smprpg/items/CustomItemType.java')
E={m[0].lower():m[1] for m in re.findall(r'^\s{4}([A-Z][A-Z0-9_]*)\s*\((.*)\)[,;]',src,re.M)}
bp={f.split('/')[-1].split('.')[0]:rd(f) for f in files if '/items/blueprints/' in f or '/items/base/' in f}
def isce(c,d=0): 
    s=bp.get(c,''); 
    return c.startswith('CraftEngine') or (d<4 and any(isce(x,d+1) for x in re.findall(r'(?:extends|\)\s*:)\s*(\w+)',s)[:1]))
cls={k:(re.findall(r'(\w+)\.class',v) or [''])[-1] for k,v in E.items()}
cek={k for k in E if isce(cls[k])}
print('enum',len(E),'CE-backed',len(cek),'\nCE-backed with no CE item',sorted(cek-items),'\nCE item in enum but not CE-backed',sorted((items&set(E))-cek)[:60],'\nCE items not in enum',len(items-set(E)),sorted(x for x in items-set(E) if 'display' not in x and not x.endswith(('_bottom','_top'))))
bt=[(i,x['behavior'].get('block')) for i,(f,x) in D['items'].items() if isinstance(x.get('behavior'),dict) and isinstance(x['behavior'].get('block'),dict)]
print('inline blocks',len(bt))
# lines smelt
sm=[ (i,x) for i,(f,x) in D['recipes'].items() if x.get('type') in('smelting','blasting')]
print([ (i,x.get('time'),x.get('experience')) for i,x in sm]); print('untyped',[(i,x.get('template')) for i,(f,x) in D['recipes'].items() if not x.get('type')]); print('shaped etc',[i for i,(f,x) in D['recipes'].items() if x.get('type') in('shaped','shapeless')])

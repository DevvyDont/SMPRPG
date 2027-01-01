import yaml,os,sys,re,collections,subprocess,json,zipfile,io
os.chdir(sys.argv[1])
class L(yaml.SafeLoader):
    def compose_node(self,parent,index):
        e=self.peek_event()
        if getattr(e,'anchor',None) and not isinstance(e,yaml.events.AliasEvent) and e.anchor in self.anchors: del self.anchors[e.anchor]
        return super().compose_node(parent,index)
    def construct_x(self,tag,node): return self.construct_scalar(node)

dups=[]
def cm(l,node,deep=False):
    seen=set()
    for k,_ in node.value:
        kk=l.construct_object(k,deep=True)
        if kk in seen: dups.append((CUR,str(kk),k.start_mark.line+1))
        seen.add(kk)
    l.flatten_mapping(node); return yaml.SafeLoader.construct_mapping(l,node,deep)
L.add_constructor('tag:yaml.org,2002:map',cm)
rd=lambda p:open(p,encoding='utf-8-sig').read()
files=subprocess.run(['git','ls-files'],capture_output=True,text=True,encoding='utf8').stdout.split('\n')
enum=re.findall(r'^\s{4}([A-Z][A-Z0-9_]*)\s*\(',rd('src/main/java/xyz/devvydont/smprpg/items/CustomItemType.java'),re.M); enum={x.lower() for x in enum}
# vanilla item ids
z=zipfile.ZipFile('run/cache/mojang_26.4.1.jar'); inner=[n for n in z.namelist() if n.startswith('META-INF/versions') and n.endswith('.jar')]
v=zipfile.ZipFile(io.BytesIO(z.read(inner[0]))); vn=v.namelist()
json.dump(vn,open(sys.argv[2]+'/vanilla_names.json','w'))
en=json.loads(v.read('assets/minecraft/lang/en_us.json')); mc={k.split('.')[2] for k in en if k.startswith(('item.minecraft.','block.minecraft.')) and k.count('.')==2}
R='src/main/resources/recipes/'
ids=collections.defaultdict(list); badid=collections.Counter(); where={}; res=collections.defaultdict(list); pat=[]; rec={}; types=collections.Counter()
def items(o):
    if isinstance(o,str): 
        if re.match(r'^[a-z]+:[a-z0-9_]+$',o): yield o
    elif isinstance(o,dict):
        for x in o.values(): yield from items(x)
    elif isinstance(o,list):
        for x in o: yield from items(x)
for f in files:
    if not f.startswith(R): continue
    CUR=f; d=yaml.load(rd(f),L); rec[f]=d; i=os.path.basename(f)[:-4].lower(); ids[i].append(f); types[f[len(R):].split('/')[0],d['type']]+=1
    for it in items(d):
        ns,p=it.split(':')
        if (ns=='smprpg' and p not in enum) or (ns=='minecraft' and p not in mc): badid[it]+=1; where[it]=f
    if d['type']=='shaped':
        ch=set(''.join(d['pattern']))-{' '}; ks=set(map(str,d['ingredients']))
        if ch!=ks: pat.append((f,ch^ks))
        if len({len(r) for r in d['pattern']})>1: pat.append((f,'ragged'))
    r=d.get('result')
    if r and d['type'] in('shaped','shapeless','smelting'): res[(r if isinstance(r,str) else r.get('item'))].append(f)
print('types',types); print('dup yaml keys',dups); print('dup ids',{k:v for k,v in ids.items() if len(v)>1}); print('unresolved',badid,where); print('pattern',pat)
sig=collections.defaultdict(list)
for f,d in rec.items():
    if d['type'] in('shaped','shapeless'):
        ing=d['ingredients']; n=lambda x:x if isinstance(x,str) else (x['item'],x.get('amount',1))
        s=(d['type'],tuple(tuple(str(n(ing[c]) if c!=' ' else '') for c in r) for r in d['pattern'])) if d['type']=='shaped' else (d['type'],tuple(sorted(str(n(x)) for x in ing)))
        sig[s].append(f)
print('same grid',[v for v in sig.values() if len(v)>1])
# CE yaml
ce=[f for f in files if f.startswith('run/plugins/CraftEngine/resources/smprpg') and f.endswith('.yml')]
dups.clear(); D=collections.defaultdict(dict); 
for f in ce:
    CUR=f
    for k,val in (yaml.load(rd(f),L) or {}).items():
        sec=str(k).split('#')[0]
        if isinstance(val,dict):
            for i,x in val.items():
                if i in D[sec]: print('REDEFINED',sec,i,f)
                D[sec][i]=(f,x)
print('ce dup keys',dups); print({k:len(x) for k,x in D.items()})
import pickle; pickle.dump(dict(D),open(sys.argv[2]+'/ce.pkl','wb')); pickle.dump((enum,mc,rec),open(sys.argv[2]+'/rec.pkl','wb'))
def refs(o):
    if isinstance(o,dict):
        for k,x in o.items():
            if k=='template': yield from ([x] if isinstance(x,str) else [y for y in x if isinstance(y,str)])
            yield from refs(x)
    elif isinstance(o,list):
        for x in o: yield from refs(x)
t=set()
for s in D:
    for f,x in D[s].values(): t|=set(refs(x))
T=set(D['templates']); print('unused templates',sorted(T-t)); print('missing templates',sorted(t-T))
blk=set(D['blocks']); it=set(D['items'])
print('CE items pdc not in enum',[i for i,(f,x) in it_ if 0] if 0 else [ (i,p) for i,(f,x) in D['items'].items() for p in [((x.get('data') or {}).get('pdc') or {}).get('smprpg:item-type')] if p and p not in enum])
print('CE block items without block',[i for i,(f,x) in D['items'].items() if isinstance(x.get('behavior'),dict) and isinstance(x['behavior'].get('block'),str) and x['behavior']['block'] not in blk])
src=rd('src/main/java/xyz/devvydont/smprpg/items/CustomItemType.java')
ceEnum={m.lower() for m in re.findall(r'^\s{4}([A-Z][A-Z0-9_]*)\s*\([^;]*?CraftEngine\w*Blueprint\.class',src,re.M)}
print('CE item without pdc & enum-known',len([i for i,(f,x) in D['items'].items() if not ((x.get('data') or {}).get('pdc'))]))
lang=D['lang'].get('en_us',(0,{}))[1]; tk=set(re.findall(r'<(?:lang|i18n):([^>]+)>','\n'.join(rd(f) for f in ce)))
print('lang missing',sorted(k for k in tk if k not in lang and not k.startswith(('block.minecraft','item.minecraft')))[:80],'lang unused',sorted(set(lang)-tk)[:80])
# smelting dup CE vs plugin
pl={}
for f,d in rec.items():
    if d['type']=='smelting':
        g=lambda x:x if isinstance(x,str) else x['item']; pl[g(d['input']),d.get('cook')]=(f,g(d['result']),d.get('time'),d.get('experience'))
cr=collections.Counter(x.get('type') for f,x in D['recipes'].values()); print('CE recipes',cr)
allres=collections.defaultdict(list)
for i,(f,x) in D['recipes'].items():
    a=x.get('result'); r=a.get('id') if isinstance(a,dict) else a; allres[r].append((i,x.get('type')))
    if x.get('type') in('smelting','blasting'): 
        for k,vv in pl.items():
            if k[0]==x.get('ingredient'): print('SMELT BOTH',i,x.get('type'),x.get('time'),x.get('experience'),vv)
print('results in both CE and plugin recipes',[(r,allres[r],res[r]) for r in allres if r in res])

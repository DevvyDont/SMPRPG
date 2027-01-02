import gzip,struct,sys,os,io,json,collections,subprocess
os.chdir(sys.argv[1]); files=[f for f in subprocess.run(['git','ls-files'],capture_output=True,text=True).stdout.split('\n') if f.endswith('.nbt')]
def rdn(b):
    r=io.BytesIO(b); U=lambda f:struct.unpack('>'+f,r.read(struct.calcsize(f)))[0]
    S=lambda:r.read(U('H')).decode('utf8','replace')
    def v(t):
        if t in(1,2,3,4,5,6): return U('bhiqfd'[t-1])
        if t==7: return r.read(U('i'))
        if t==8: return S()
        if t==9:
            k=U('b');n=U('i'); return [v(k) for _ in range(n)]
        if t==10:
            d={}
            while True:
                k=U('b')
                if k==0:return d
                n=S(); d[n]=v(k)
        if t==11: return [U('i') for _ in range(U('i'))]
        if t==12: return [U('q') for _ in range(U('i'))]
    t=U('b');S();return v(t)
c=json.load(open('run/plugins/CraftEngine/cache/custom_block_states.json')); inv=collections.defaultdict(list)
for k,x in c.items(): inv[x].append(k)
print('range',min(c.values()),max(c.values()),len(inv))
for f in files:
    b=open(f,'rb').read(); b=gzip.decompress(b) if b[:2]==b'\x1f\x8b' else b
    n=rdn(b); pal=n.get('palette') or (n.get('palettes') or [[]])[0]; cnt=collections.Counter(x['state'] for x in n['blocks'])
    out=[]
    for i,p in enumerate(pal):
        if p['Name'].startswith('craftengine:'):
            x=int(p['Name'].split('_')[1]) 
            out.append((x,inv.get(x,['??UNMAPPED'])[0],cnt[i]))
    print(f.split('/structure/')[1],n['size'],'DataVersion',n.get('DataVersion'),[o for o in out if 'UNMAPPED' in o[1]] , 'mapped',[ (o[1].split('[')[0][7:],o[2]) for o in out if 'UNMAPPED' not in o[1]][:12])

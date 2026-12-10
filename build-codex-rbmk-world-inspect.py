import struct,zlib,gzip,json
from pathlib import Path
class NBT:
 def __init__(self,b):self.b=b;self.i=0
 def take(self,n):r=self.b[self.i:self.i+n];self.i+=n;return r
 def num(self,f):return struct.unpack('>'+f,self.take(struct.calcsize('>'+f)))[0]
 def string(self):return self.take(self.num('H')).decode('utf8')
 def value(self,t):
  if t in range(1,7):return self.num({1:'b',2:'h',3:'i',4:'q',5:'f',6:'d'}[t])
  if t==7:return self.take(self.num('i'))
  if t==8:return self.string()
  if t==9:
   sub=self.num('B');return [self.value(sub) for _ in range(self.num('i'))]
  if t==10:
   d={}
   while True:
    sub=self.num('B')
    if sub==0:return d
    name=self.string();d[name]=self.value(sub)
  if t in (11,12):return [self.num('i' if t==11 else 'q') for _ in range(self.num('i'))]
  raise ValueError(t)
 def root(self):t=self.num('B');self.string();return self.value(t)
root=Path('E:/mc/.minecraft/versions/1.20.1-Forge_47.4.29/saves')
for world in root.iterdir():
 if not world.is_dir():continue
 try:
  info=NBT(gzip.decompress((world/'level.dat').read_bytes())).root()['Data']
  print('WORLD',json.dumps(world.name),'player',info.get('Player',{}).get('Pos'),'reasim',info.get('GameRules',{}).get('dialReasimBoilers'))
 except Exception as e:print(type(e).__name__);continue
 hosts=[];rbmkchunks=[]
 for region in (world/'region').glob('*.mca'):
  data=region.read_bytes()
  for slot in range(1024):
   entry=int.from_bytes(data[slot*4:slot*4+4],'big');off=(entry>>8)*4096
   if not off:continue
   n=int.from_bytes(data[off:off+4],'big');kind=data[off+4]
   try:
    raw=data[off+5:off+4+n];raw=zlib.decompress(raw) if kind==2 else gzip.decompress(raw) if kind==1 else raw
    if b'rbmk' not in raw:continue
    chunk=NBT(raw).root();rbmkchunks.append((chunk.get('xPos'),chunk.get('zPos')))
    for host in chunk.get('block_entities',[]):
     if 'rbmk' in host.get('id',''):hosts.append(host)
   except Exception:pass
 print('RBMK_CHUNKS',rbmkchunks,'HOSTS',len(hosts))
 for host in hosts:
  compact={k:v for k,v in host.items() if k in ('id','x','y','z','heat','reasimWater','reasimSteam') or k.startswith(('feed','steam','tank','boiler'))}
  print(json.dumps(compact,ensure_ascii=True))

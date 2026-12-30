from grid import *
b=(np.arange(256)[:,None]>>np.arange(8))&1
seq=np.zeros((256,48),dtype=np.int16);seq[:,0]=1
seq[np.arange(256)[:,None],2*np.cumsum(1+np.c_[b,1-b],axis=1)[:,:-1]]=1
# relative to first data pulse center, half-unit grid
for parity in [0,1]:
 costs=[]
 for i,p,y in groups():
  n=len(y); pos=(p+9*np.arange(n)[:,None]+57*np.arange(-3,4)).round().astype(int);r=np.array([np.convolve(x,np.ones(13)/13,'same')[u] for x,u in zip(v[i:i+n],pos)])
  mask=(pos>=235)&(pos<=490);obs=(r>5).astype(np.int16)[mask];t=(30*np.arange(n)[:,None]+np.arange(-3,4))[mask]
  shifts=np.arange(-27,10 if n==4 else 36,2)+parity
  idx=t[None,:]+shifts[:,None];base=(((idx>=-24)&(idx< -8))|(idx==96)).astype(np.int16)
  def cost(a):return ((seq[:,a%48]*((a>=0)&(a<48)))*(1-2*obs)).sum(2,dtype=np.int16)
  c=cost(idx)+np.abs(base-obs).sum(1,dtype=np.int16);d=cost(idx-48)
  costs.append((c[:,None,:]+d[None,:,:]).min(2))
 costs=np.array(costs)
 for sub in [costs[::2],costs[1::2],costs]:
  score=sub.sum(0);print(parity,len(sub),[(hex(x//256),hex(x%256),score.flat[x]) for x in np.argsort(score.ravel())[:6]],'median',np.median(score))

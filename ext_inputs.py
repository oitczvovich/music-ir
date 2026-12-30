from grid import groups,v,np
import sys
lo,hi,threshold,part=map(int,sys.argv[1:])
for j,(i,p,y) in enumerate(groups()):
 if part>=0 and j%2!=part:continue
 n=len(y); pos=(p+9*np.arange(n)[:,None]+57*np.arange(-3,4)).round().astype(int)
 r=np.array([np.convolve(x,np.ones(13),'same')[u] for x,u in zip(v[i:i+n],pos)])
 use=(pos>=lo)&(pos<=hi);obs=(r>13*threshold)[use];t=(30*np.arange(n)[:,None]+np.arange(-3,4))[use]
 options=[]
 for shift in range(-26,11 if n==4 else 37,2):
  base=mask=on=0
  for a,b in zip(t+shift,obs):
   if 0<=a<128 and a%2==0:
    bit=1<<int(a//2);mask|=bit
    if b:on|=bit
   else:base+=int(b!=(-24<=a< -8))
  options.append((int(base),mask,on))
 print(len(options))
 for base,mask,on in sorted(options):print(mask,on,base)

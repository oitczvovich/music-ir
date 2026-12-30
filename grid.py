import os
import numpy as np
capture=os.environ.get('MUSICIR_CSV','diagnostics/TEAC-CD-Pause-1798577158850.csv')
A=np.genfromtxt(capture,delimiter=',',ndmin=2)
if A.shape[1]!=724 or len(A)<4 or not np.isfinite(A[:,4:]).all():
 raise ValueError('Expected Camera2 CSV: four metadata fields + 720 rows per frame')
v=A[:,4:];ix=np.where(v.max(1)>9)[0];g=np.split(ix,np.where(np.diff(ix)>2)[0]+1)
def groups():
 for z in g:
  if len(z) not in [3,4] or z[-1]-z[0]!=len(z)-1:continue
  rows=v[z]; k=np.arange(720);peaks=[]
  for j,r in enumerate(rows):
   y=np.convolve(r,np.ones(7)/7,'same');q=np.where(np.diff(y>max(6,y.max()*.37)))[0];
   if y[0]>max(6,y.max()*.37):q=q[1:]
   p=q[:len(q)//2*2].reshape(-1,2);c=p.mean(1);w=np.diff(p).ravel();peaks.extend(c[(w>=44)&(w<=76)]-j*9)
  if not peaks:continue
  phase=np.angle(np.mean(np.exp(2j*np.pi*(np.array(peaks)-350)/114)))*114/(2*np.pi)+350
  sample=[]
  for j,r in enumerate(rows):
   pos=np.round(phase+9*j+114*np.arange(-2,3)).astype(int)
   y=np.convolve(r,np.ones(17)/17,'same');sample.append(y[pos])
  yield z[0],phase,np.array(sample)
if __name__=='__main__':
 for i,p,y in list(groups())[:45]:print(i,round(p), ' '.join(''.join('X' if x>=9 else '.' if x<=4 else '?' for x in z) for z in y))

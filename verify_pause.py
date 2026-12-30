from grid import groups,v,np
from pathlib import Path
# Decode the actual Android timing vector, compare at half-slot resolution.
line=next(x for x in Path('assets/signals').read_text().splitlines() if x.startswith('trial803601fe:'))
pulses=list(map(int,line.split(':')[1].split()))
marks=set(range(-24,-8)); slot=0
for gap in pulses[3:-2:2]:
 marks.add(slot);slot+=round((560+gap)/560)
marks.add(slot)
errors=[]; count=0
for i,p,y in groups():
 samples=[]
 for j in range(len(y)):
  for k in range(-3,4):
   row=round(p+9*j+57*k)
   if 235<=row<=490:samples.append((30*j+k,v[i+j,row-6:row+7].mean()>5))
 count+=len(samples)
 errors.append(min(sum(((t+s) in marks)!=obs for t,obs in samples) for s in range(-26,11 if len(y)==4 else 37,2)))
print('groups',len(errors),'samples',count,'errors',sum(errors))
assert len(errors)==103 and sum(errors)==2  # frozen regression for strict integer threshold

"""NEC-like interval candidates, never concatenate disjoint exposures."""
from pathlib import Path
import sys, csv, numpy as np
from collections import Counter

def decode(v,skew_ns):
    dt=skew_ns/(len(v)-1)/1e6
    y=np.convolve(v,np.ones(7)/7,'valid')
    if np.ptp(y)<5 or not np.isfinite(dt):return '',[],[]
    edges=np.flatnonzero(np.diff((y>(y.max()+y.min())/2).astype(int)))+3
    if y[0]>(y.max()+y.min())/2:edges=edges[1:]
    pairs=edges[:2*(len(edges)//2)].reshape(-1,2)
    width=np.diff(pairs,axis=1).ravel()*dt
    gaps=np.diff(pairs.mean(axis=1))*dt
    bits=''.join(('0' if .90<=gap<=1.33 else '1' if 2.00<=gap<=2.48 else '?') if all(.30<=w<=.82 for w in width[i:i+2]) else '?' for i,gap in enumerate(gaps))
    return bits,list(gaps),list(width)

def report(path):
    a=np.genfromtxt(path,delimiter=','); counts=Counter(); groups={'0':[],'1':[]}; exposure=Counter()
    with path.with_suffix('.fragments.tsv').open('w') as stream:
        out=csv.writer(stream,delimiter='\t');out.writerow(['frame0','time_ms','exposure_us','bits_candidate','intervals_ms','widths_ms'])
        for i,row in enumerate(a):
            ts,exp,iso,skew=row[:4]
            if not (0<exp<=500000):continue
            b,g,w=decode(row[4:],skew)
            if not set(b)&{'1','0'}:continue
            exposure[int(exp/1000)]+=1;counts[b]+=1
            for k,d in zip(b,g):
                if k in groups:groups[k].append(d)
            out.writerow([i,round((ts-a[0,0])/1e6,3),exp/1000,b,np.round(g,4).tolist(),np.round(w,4).tolist()])
    print(path.name,len(a),sum(counts.values()),counts,exposure)
    for key,v in groups.items():
        if v:print(key,len(v),np.round(np.percentile(v,[10,50,90]),4))
if __name__=='__main__':
    for p in sys.argv[1:]: report(Path(p))

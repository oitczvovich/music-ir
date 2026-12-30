from pathlib import Path
signals={}
text=next(Path('codes').glob('Denon*')).read_text()
for key,name in [('down','Vol_dn'),('up','Vol_up'),('mute','Mute'),('power','Power')]:
    block=text.split('name: '+name+'\n')[1].split('#')[0]
    assert 'frequency: 38000' in block
    signals[key]=list(map(int,block.split('data: ')[1].splitlines()[0].split()))+[10000]

def encode(data,mark,header,one):
    pulse=list(header)
    for byte in data:
        for bit in range(8):pulse.extend([mark,one if byte>>bit&1 else mark])
    return pulse+[mark,10000]

# PMA-800NE input codes; Bluetooth from PMA-60/30. Pending RC-1234 test.
for key,cmd in dict(cd=2,phono=1,aux=4,bt=9).items():
    d=1|(cmd<<4)
    signals[key]=encode([0x54,0x32,0x70,d,0,d^0x70],432,[3456,1728],1296)
signals['trial803601fe']=encode(bytes.fromhex('80 36 01 FE'),560,[9000,4500],1690)
signals['cdplay']=encode(bytes.fromhex('80 36 02 FD'),560,[9000,4500],1690)
# RC-1329: FF and REW files are short track-skip presses.
for key,cmd in dict(cdstop=0,cdprev=6,cdnext=5,cdtray=0x42).items():
    signals[key]=encode([0x80,0x36,cmd,255-cmd],560,[9000,4500],1690)
Path('assets').mkdir(exist_ok=True)
Path('assets/signals').write_text(''.join(k+':'+ ' '.join(map(str,v))+'\n' for k,v in signals.items()))

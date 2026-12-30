import unittest,pathlib
class Remote(unittest.TestCase):
 def test_signals(self):
  lines=pathlib.Path('assets/signals').read_text().splitlines()
  s={k:list(map(int,v.split())) for k,v in (line.split(':') for line in lines)}
  expected=dict(down='543270c100b1',up='543270d100a1',mute='543270b100c1',power='543270010170',cd='543270210051',phono='543270110061',aux='543270410031',bt='5432709100e1',trial803601fe='803601fe',cdplay='803602fd',cdstop='803600ff',cdprev='803606f9',cdnext='803605fa',cdtray='803642bd')
  self.assertEqual(list(s),list(expected))
  for key,code in expected.items():
   a=s[key]; self.assertTrue(min(a)>0 and sum(a)<100000)
   self.assertEqual(len(a),4+len(code)*8)
   threshold=1000 if len(code)==8 else 800
   self.assertEqual(bytes(sum((a[3+16*j+2*i]>threshold)<<i for i in range(8)) for j in range(len(code)//2)).hex(),code)
   if key in ['up','mute','down','power']:
    raw=next(pathlib.Path('codes').glob('Denon*')).read_text().split('name: '+dict(up='Vol_up',down='Vol_dn',mute='Mute',power='Power')[key])[1].split('data: ')[1].splitlines()[0]
    self.assertEqual(a[:-1],list(map(int,raw.split())))
   elif len(code)==8:self.assertEqual(a[:2],[9000,4500])
   else:self.assertEqual(a[:2],[3456,1728])

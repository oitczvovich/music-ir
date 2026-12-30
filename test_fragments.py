import unittest, numpy as np
import fragments as f
class Optical(unittest.TestCase):
 def test_no_mark(self):self.assertEqual(f.decode(np.ones(720),6909696)[0], '')
 def test_short_long(self):
  x=np.ones(720)*3
  for i in [40,157,391]:x[i:i+58]=35
  self.assertEqual(f.decode(x,6909696)[0],'01')
 def test_no_join(self):
  x=np.ones(720)*3
  for i in [40,157,515,632]:x[i:i+58]=35
  self.assertEqual(f.decode(x,6909696)[0],'0?0')
 def test_real(self):
  a=np.loadtxt('diagnostics/TEAC-CD-Pause-1798407729389.csv',delimiter=',')
  for i,b in [(320,'00'),(327,'1')]: self.assertEqual(f.decode(a[i,4:],a[i,3])[0],b)

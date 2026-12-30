import unittest,subprocess
class Ext(unittest.TestCase):
 def test_vector(self):
  # independent NECext 86 61 05 FA, including stop
  pos=0; observed=[]
  for byte in bytes.fromhex('866105fa'):
   for bit in reversed(f'{byte:08b}'):
    observed.append(pos);pos+=1+int(bit)
  observed.append(pos)
  self.assertEqual(list(map(int,subprocess.check_output(['out/ext','6186','05']).split())),observed)

import unittest,xml.etree.ElementTree as ET
class Icon(unittest.TestCase):
 def test_icon(self):
  a='{http://schemas.android.com/apk/res/android}'
  app=ET.parse('AndroidManifest.xml').find('application')
  self.assertEqual(app.get(a+'icon'),'@mipmap/ic_launcher')
  self.assertEqual(app.get(a+'roundIcon'),app.get(a+'icon'))
  for v in (26,33):
   icon=ET.parse('res/mipmap-anydpi-v%d/ic_launcher.xml'%v)
   for layer in ['background','foreground']+(['monochrome'] if v==33 else []):
    name=icon.find(layer).get(a+'drawable')
    ET.parse('res/'+name[1:]+'.xml')
 def test_remote_rows(self):
  import pathlib,re
  code=pathlib.Path('Main.java').read_text(encoding='utf-8')
  rows=[re.findall(r'"([^"]+)"',line)[::2] for line in re.findall(r'\brow\((.*?)\);',code,re.S) if line.lstrip().startswith('"')]
  self.assertEqual(rows,[['power','down','up'],['cd','phono','aux','bt'],
                         ['cdprev','cdplay','trial803601fe','cdnext','cdstop','cdtray']])
 def test_ir_keys(self):
  a='{http://schemas.android.com/apk/res/android}'
  for key in 'power down mute up cdplay trial803601fe cdstop cdprev cdnext cdtray'.split():
   with self.subTest(key=key):
    import pathlib
    f=pathlib.Path('res/drawable/ir_'+key+'.xml')
    self.assertTrue(f.exists())
    icon=ET.parse(f).getroot()
    self.assertEqual(icon.tag,'vector')
    self.assertEqual(icon.get(a+'width'),'32dp')
    self.assertEqual(icon.get(a+'height'),'32dp')
    self.assertTrue(icon.find('path').get(a+'pathData'))

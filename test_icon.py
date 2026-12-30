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

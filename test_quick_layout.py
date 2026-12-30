import unittest
import xml.etree.ElementTree as ET

class QuickLayout(unittest.TestCase):
    def test_icon_only(self):
        a = '{http://schemas.android.com/apk/res/android}'
        bar = ET.parse('res/layout/quick_remote.xml').getroot()
        self.assertEqual(len(bar), 3)
        for view, key, icon in zip(bar, ('prev','next','down'), ('cdprev','cdnext','down')):
            self.assertFalse(view.get(a+'text'))
            self.assertEqual(view.get(a+'id'), '@+id/quick_'+key)
            self.assertEqual(view.get(a+'src'), '@drawable/ir_'+icon)
            self.assertEqual(view.get(a+'scaleType'), 'fitCenter')
            self.assertTrue(view.get(a+'contentDescription'))

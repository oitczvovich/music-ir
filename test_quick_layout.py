import unittest
import xml.etree.ElementTree as ET

class QuickLayout(unittest.TestCase):
    def test_track_line_uses_medium_weight_in_both_cards(self):
        a = '{http://schemas.android.com/apk/res/android}'
        for name in ('quick_remote', 'quick_remote_expanded'):
            with self.subTest(layout=name):
                card = ET.parse(f'res/layout/{name}.xml').getroot()
                title = card.find('.//TextView[@'+a+'id="@+id/quick_title"]')
                self.assertEqual(title.get(a+'fontFamily'), 'sans-serif-medium')
                self.assertEqual(title.get(a+'textColor'), '#FFFFFFFF')

    def test_lamp_power_uses_drawable_and_remote_has_no_volume_hint(self):
        from pathlib import Path
        panel = Path('PlayerPanel.java').read_text()
        self.assertIn('new LampPowerButton()', panel)
        self.assertIn('getIdentifier("ir_power","drawable"', panel)
        self.assertNotIn('Удерживай − или +', Path('Main.java').read_text())
        self.assertIn('lp.bottomMargin=dp(wide?4:5)', panel)

    def test_icon_only(self):
        a = '{http://schemas.android.com/apk/res/android}'
        bar = ET.parse('res/layout/quick_remote.xml').getroot()
        expanded = ET.parse('res/layout/quick_remote_expanded.xml').getroot()
        self.assertIsNotNone(expanded.find('.//TextView[@'+a+'id="@+id/quick_title"]'))
        self.assertIsNotNone(expanded.find('.//ImageView[@'+a+'src="@mipmap/ic_launcher"]'))
        self.assertIsNotNone(bar.find('.//TextView[@'+a+'id="@+id/quick_title"]'))
        self.assertIsNotNone(expanded.find('.//Button[@'+a+'id="@+id/quick_favorite"]'))
        self.assertIsNotNone(bar.find('.//Button[@'+a+'id="@+id/quick_favorite"]'))
        background = ET.parse('res/drawable/quick_bg.xml').getroot()
        for side in ('Left', 'Right'):
            self.assertEqual(background.get(a+'inset'+side), '3dp')
        for root, keys in [(bar, ['prev','toggle','next']), (expanded, ['prev','toggle','next','down','mute','up'])]:
            self.assertEqual([v.get(a+'id').split('quick_')[-1] for v in root.iter('ImageButton')], keys)
        mute = expanded.find('.//ImageButton[@'+a+'id="@+id/quick_mute"]')
        self.assertEqual(mute.get(a+'layout_width'), '36dp')
        self.assertEqual(mute.get(a+'layout_height'), '36dp')
        self.assertTrue(all(v.get(a+'text') not in ('Denon', 'FiiO') for v in expanded.iter('TextView')))
        for view in expanded.iter('ImageButton'):
            self.assertFalse(view.get(a+'text'))
            self.assertTrue(view.get(a+'src'))
            self.assertEqual(view.get(a+'scaleType'), 'fitCenter')
            self.assertTrue(view.get(a+'contentDescription'))

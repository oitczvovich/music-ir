import re
import unittest
from pathlib import Path


class LampEntryTest(unittest.TestCase):
    def test_spatial_effects_use_a_current_gatt_probe_without_unit_identifiers(self):
        source = Path(__file__).with_name('LampBle.java').read_text(encoding='utf-8')
        self.assertNotRegex(source, r'(?i)"(?:[0-9a-f]{2}:){5}[0-9a-f]{2}"|IOTWF[0-9A-F]{3}')
        self.assertIn('if(gatt!=link||capabilityReply==null)return;', source)
        self.assertIn('LampSegments.supportsSpatial(mtu,capabilityReply.accept(reply))', source)
        self.assertNotRegex(source, r'Log\.\w+\([^\n]*getAddress\(')

    def test_stop_button_releases_and_clears_effect(self):
        source = Path(__file__).with_name('LampPanel.java').read_text(encoding='utf-8')
        self.assertIn('button(music,"Стоп",lamp::clearAndStopMusic)', source)

    def test_panel_receiver_and_capture_share_persisted_mode(self):
        root = Path(__file__).parent
        ble = (root / 'LampBle.java').read_text(encoding='utf-8')
        self.assertIn('getString("rhythm_mode",null)', ble)
        self.assertIn('putString("rhythm_mode",mode.name()).apply()', ble)
        for filename in ('LampPanel.java', 'PlayerService.java', 'LampCapture.java'):
            with self.subTest(filename=filename):
                source = (root / filename).read_text(encoding='utf-8')
                self.assertIn('lamp.rhythmMode(this)', source)
                self.assertNotRegex(source, r'lamp\.rhythmMode(?!\()')
                if filename != 'LampCapture.java':
                    self.assertIn('lamp.setRhythmMode(this,', source)

    def test_global_output_visualizer_permissions(self):
        import xml.etree.ElementTree as ET
        manifest = ET.parse(Path(__file__).with_name('AndroidManifest.xml'))
        names = {p.get('{http://schemas.android.com/apk/res/android}name') for p in manifest.findall('uses-permission')}
        self.assertIn('android.permission.MODIFY_AUDIO_SETTINGS', names)
        self.assertIn('android.permission.RECORD_AUDIO', names)

    def test_missing_light_reply_gives_conditional_upgrade_guidance(self):
        root = Path(__file__).parent
        source = (root / 'PlayerPanel.java').read_text(encoding='utf-8')
        missing_reply = source.split('if(reply==null){', 1)[1].split('status("FiiO · На связи"', 1)[0]
        self.assertIn('RemotePolicy.lightCommand(cmd)', missing_reply)
        self.assertIn('Нет подтверждения команды света', missing_reply)
        self.assertIn('Если сборка без управления лампой', missing_reply)
        self.assertNotIn('send(', missing_reply)
        self.assertIn('Сначала обязательно обновите MusicIR на FiiO', (root / 'FIIO.md').read_text(encoding='utf-8'))

    def test_receiver_screen_opens_the_lamp_panel(self):
        source = Path(__file__).with_name('PlayerPanel.java').read_text(encoding='utf-8')
        receiver = source.split('label("FiiO  /  Bluetooth")', 1)[1].split('void toast', 1)[0]
        self.assertRegex(receiver, re.escape('button("Лампа",()->startActivity(new Intent(this,LampPanel.class)))'))

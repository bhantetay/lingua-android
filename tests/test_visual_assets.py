"""Offline fixture tests for the asset generator. No remote data or font binaries in tests."""
import importlib.util, pathlib, tempfile, unittest, xml.etree.ElementTree as ET
from unittest.mock import patch
spec=importlib.util.spec_from_file_location('assets',pathlib.Path(__file__).resolve().parents[1]/'app/tools/visual_assets.py')
a=importlib.util.module_from_spec(spec);spec.loader.exec_module(a)
SVG=b'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24"><path d="M2 2 L3 3"/><circle cx="12" cy="12" r="1"/><rect x="2" y="2" width="8" height="8" rx="2"/><polyline points="2 3 4 5 6 7"/><line x1="1" y1="2" x2="3" y2="4"/><ellipse cx="12" cy="12" rx="2" ry="3"/><polygon points="2 3 4 5 6 7"/></svg>'
class VisualAssetsTest(unittest.TestCase):
    def test_native_vectors(self):
        root=ET.fromstring(a.vector(SVG));self.assertEqual(root.tag,'vector');self.assertEqual(len(root),7)
        for p in root:self.assertEqual(p.get('{'+a.ANDROID+'}strokeWidth'),'1.65');self.assertTrue(p.get('{'+a.ANDROID+'}pathData'))
    def test_reject_unsupported(self):
        for body in ('<g/>','<path d=""/>','<path transform="translate(2)" d="M2 3"/>'):
            with self.assertRaises(ValueError):a.vector(('<svg viewBox="0 0 24 24">'+body+'</svg>').encode())
    def test_mocked_generation(self):
        def fake(url, cap=0):
            if url.endswith('OFL.txt'):return b'SIL OPEN FONT LICENSE fixture'
            if url.endswith('LICENSE'):return b'ISC fixture'
            if url.endswith('.svg'):return SVG
            return b'\x00\x01\x00\x00synthetic-test-fixture'
        with tempfile.TemporaryDirectory() as tmp,patch.object(a,'fetch',side_effect=fake),patch.object(a.subprocess,'check_output',return_value='a'*40+'\tHEAD\n'):
            a.generate(tmp);root=pathlib.Path(tmp)
            self.assertEqual(len(list((root/'assets/type').glob('*.ttf'))),5)
            self.assertEqual(len(list((root/'res/drawable').glob('*.xml'))),len(a.ICONS))
            self.assertTrue((root/'assets/notices/visual-assets.json').is_file())
if __name__=='__main__':unittest.main()

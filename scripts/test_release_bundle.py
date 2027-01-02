import hashlib
import tempfile
import shutil
from string import Template
import unittest
from pathlib import Path
from zipfile import ZipFile

from release_bundle import ROOT, manifest


class BundleTests(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        props = (ROOT / 'gradle.properties').read_text().splitlines()
        (self.root / 'gradle.properties').write_text('\n'.join(
            'mod_version=0.0.13' if line.startswith('mod_version=') else line for line in props))
        (self.root / 'changelog').mkdir()
        self.notes = self.root / 'changelog/0.0.13.md'
        self.notes.write_text('Test release')
        self.jars = {}
        for port in ('forge-1.16.5', 'forge-1.20.1', 'neoforge-1.21.1', 'neoforge-26.1.2'):
            jar = self.root / port / 'build/libs' / f'building-gadgets-extra-{port}-0.0.13.jar'
            jar.parent.mkdir(parents=True)
            metadata = 'META-INF/neoforge.mods.toml' if port.startswith('neo') else 'META-INF/mods.toml'
            base = 'templates' if port.startswith('neo') else 'resources'
            relative = Path(port) / 'src/main' / base / metadata
            (self.root / relative).parent.mkdir(parents=True)
            shutil.copy(ROOT / relative, self.root / relative)
            shutil.copy(ROOT / port / 'gradle.properties', self.root / port / 'gradle.properties')
            entries = [line.split('=', 1) for folder in (self.root, self.root / port)
                       for line in (folder / 'gradle.properties').read_text().splitlines() if '=' in line]
            with ZipFile(jar, 'w') as f:
                f.writestr(metadata, Template((self.root / relative).read_text()).substitute(dict(entries)))
            self.jars[port] = jar

    def test_four_exact_packages_and_required_dependencies(self):
        data = manifest(self.root, 'a'*40)
        self.assertEqual((1614988, 'a'*40, '0.0.13'), (data['project'], data['revision'], data['version']))
        self.assertEqual(['building-gadgets', 'packetweave', 'openui-mc'], data['required'])
        self.assertEqual(4, len(data['files']))
        self.assertEqual({k: hashlib.sha256(p.read_bytes()).hexdigest() for k, p in self.jars.items()},
                         {f['target']: f['sha256'] for f in data['files']})

    def test_reject_wrong_version_and_missing_notes(self):
        self.notes.write_text(' ')
        with self.assertRaises(ValueError):
            manifest(self.root, 'a'*40)
        self.notes.write_text('Notes')
        jar = self.jars['forge-1.16.5']
        jar.rename(jar.with_name(jar.name.replace('0.0.13', '0.0.12')))
        with self.assertRaises(FileNotFoundError):
            manifest(self.root, 'a'*40)

    def test_reject_wrong_loader(self):
        with ZipFile(self.jars['neoforge-1.21.1'], 'w') as f:
            f.writestr('META-INF/mods.toml', 'Not NeoForge')
        with self.assertRaises(ValueError):
            manifest(self.root, 'a'*40)

    def test_reject_renamed_wrong_target(self):
        shutil.copy(self.jars['neoforge-1.21.1'], self.jars['neoforge-26.1.2'])
        with self.assertRaisesRegex(ValueError, 'Metadata mismatch'):
            manifest(self.root, 'a'*40)

    def test_reject_renamed_wrong_version_or_id(self):
        jar = self.jars['forge-1.20.1']
        name = 'META-INF/mods.toml'
        with ZipFile(jar) as f:
            template = f.read(name)
        for old, new in [(b'0.0.13', b'0.0.12'), (b'buildinggadgetsextra', b'othermod')]:
            with ZipFile(jar, 'w') as f:
                f.writestr(name, template.replace(old, new))
            with self.assertRaisesRegex(ValueError, 'Metadata mismatch'):
                manifest(self.root, 'a'*40)

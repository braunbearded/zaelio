import os
from pathlib import Path
import subprocess
import tempfile
import textwrap
import unittest


WORKFLOW = (Path(__file__).parent.parent / '.github/workflows/release.yml').read_text()


def step_script(name):
    step = WORKFLOW.split(f'      - name: {name}\n', 1)[1].split('      - name:', 1)[0]
    return textwrap.dedent(step.split('        run: |\n', 1)[1])


class ReleaseNotesTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.notes = self.root / 'release-notes.md'

    def run_step(self, name, **env):
        return subprocess.run(['bash', '-e', '-o', 'pipefail', '-c', step_script(name)],
                              cwd=self.root, env={**os.environ, 'RELEASE_VERSION': '1.2.3', **env},
                              capture_output=True, text=True)

    def prepare(self, changelog):
        (self.root / 'CHANGELOG.md').write_bytes(changelog.encode('utf-8'))
        return self.run_step('Prepare release notes')

    def test_only_exact_version_is_included_with_nested_sections_and_unicode(self):
        notes = '- Änderung mit Umlaut.\n\n### Details\n- `code` und $(notExecuted).'
        changelog = ('# Changelog\n\n## Unreleased\n\n- Future changes.\n\n'
                     '## 1.2.30\n\n- Wrong version.\n\n'
                     f'## 1.2.3\n\n{notes}\n\n## 1.2.2\n\n- Old changes.\n')
        for newline in ('\n', '\r\n'):
            with self.subTest(newline=newline):
                result = self.prepare(changelog.replace('\n', newline))
                self.assertEqual(0, result.returncode, result.stderr)
                self.assertEqual(f'## 1.2.3\n\n{notes}\n', self.notes.read_text())

    def test_final_version_without_trailing_newline_is_included(self):
        result = self.prepare('## Unreleased\n\n## 1.2.3\n\n- Final notes.')
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual('## 1.2.3\n\n- Final notes.\n', self.notes.read_text())

    def test_missing_or_empty_section_fails_before_signing_or_publication(self):
        for changelog in ('## Unreleased\n\n- Future changes.',
                          '## 1.2.30\n\n- Wrong version.',
                          '## 1.2.3\n \n## 1.2.2\n\n- Old notes.'):
            with self.subTest(changelog=changelog):
                result = self.prepare(changelog)
                self.assertNotEqual(0, result.returncode)
                self.assertIn('Missing changelog for version 1.2.3', result.stderr)
                self.assertFalse(self.notes.exists())
        self.assertLess(WORKFLOW.index('- name: Prepare release notes'),
                        WORKFLOW.index('- name: Decode keystore'))

    def test_verified_certificate_is_appended_without_replacing_version_notes(self):
        result = self.prepare('## 1.2.3\n\n- Current notes.')
        self.assertEqual(0, result.returncode, result.stderr)
        digest = 'a' * 64
        tools = self.root / 'build-tools/1'
        tools.mkdir(parents=True)
        signer = tools / 'apksigner'
        signer.write_text(f'#!/bin/sh\nprintf "Signer #1 certificate SHA-256 digest: {digest}\\n"\n')
        signer.chmod(0o755)
        metadata = self.root / 'docs/fdroiddata/com.zaelio.app.yml'
        metadata.parent.mkdir(parents=True)
        metadata.write_text(f'AllowedAPKSigningKeys: {digest}\n')
        result = self.run_step('Verify signing key', ANDROID_HOME=str(self.root),
                               GITHUB_STEP_SUMMARY=str(self.root / 'summary'))
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual('## 1.2.3\n\n- Current notes.\n'
                         f'\n## APK signing certificate\n\n```text\n{digest}\n```\n',
                         self.notes.read_text())


if __name__ == '__main__':
    unittest.main()

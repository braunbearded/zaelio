import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
import textwrap
import unittest


ROOT = Path(__file__).parent.parent
WORKFLOW = (ROOT / '.github/workflows/tests.yml').read_text()
BUILD, COMMENT = WORKFLOW.split('\n  build:', 1)[1].split('\n  comment:', 1)
SOURCE = BUILD.split('      - name: Check optional version preview\n', 1)[1].split('      - name:', 1)[0]
SOURCE_IF = re.search(r'        if: (.+)', SOURCE)[1]
SOURCE_SCRIPT = textwrap.dedent(SOURCE.split('        run: |\n', 1)[1])
COMMENT_IF = ' '.join(re.search(r'    if: >-\n((?:      .+\n)+)', COMMENT)[1].split())
VERSION = '1.2.4'


class PrChecksTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        (self.root / 'app').mkdir()
        (self.root / 'scripts').mkdir()
        shutil.copy(ROOT / 'scripts/release_ci.py', self.root / 'scripts/release_ci.py')
        config = self.root / 'app/build.gradle'
        config.write_text("versionName = '1.2.3'\nversionCode = 4\n")
        metadata = self.root / 'docs/fdroiddata/com.zaelio.app.yml'
        metadata.parent.mkdir(parents=True)
        metadata.write_text('CurrentVersionCode: 3\n')
        self.git('init', '-b', 'main')
        self.git('config', 'user.name', 'PR Test')
        self.git('config', 'user.email', 'test@example.com')
        self.git('add', '.')
        self.git('commit', '-m', 'Base')
        self.base = self.git('rev-parse', 'HEAD')
        config.write_text(f"versionName = '{VERSION}'\nversionCode = 5\n")
        notes = self.root / 'fastlane/metadata/android/en-US/changelogs/5.txt'
        notes.parent.mkdir(parents=True)
        notes.write_text('Prepared release.\n')
        self.git('add', '.')
        self.git('commit', '-m', 'Prepared version')

    def git(self, *args):
        return subprocess.check_output(['git', *args], cwd=self.root, text=True, stderr=subprocess.STDOUT).strip()

    def condition(self, expression, fork, preview=''):
        github = {'repository': 'owner/zaelio', 'event': {'pull_request': {
            'head': {'repo': {'full_name': 'fork/zaelio' if fork else 'owner/zaelio'}}}}}
        needs = {'build': {'outputs': {'preview': preview}}}
        result = subprocess.run(['node', '-e', f'const github={json.dumps(github)}; '
                                 f'const needs={json.dumps(needs)}; console.log(Boolean({expression}));'],
                                capture_output=True, text=True, check=True)
        return result.stdout.strip() == 'true'

    def test_normal_fork_and_version_prs_get_checks_but_only_local_versions_get_preview(self):
        self.assertNotIn('\n    if:', BUILD)
        self.assertIn('run: ./gradlew testDebugUnitTest lintDebug assembleDebug', BUILD)
        for fork in (False, True):
            for branch in ('feature', 'views-fix', f'v{VERSION}', f'v{VERSION}-fix', f'v{VERSION}/feature'):
                with self.subTest(fork=fork, branch=branch), tempfile.TemporaryDirectory() as temp:
                    output = Path(temp) / 'outputs'
                    output.touch()
                    if self.condition(SOURCE_IF, fork):
                        result = subprocess.run(['bash', '-e', '-c', SOURCE_SCRIPT], cwd=self.root,
                                                env={**os.environ, 'VERSION_BRANCH': branch, 'BASE_SHA': self.base,
                                                     'GITHUB_OUTPUT': str(output)},
                                                capture_output=True, text=True)
                        self.assertEqual(0, result.returncode, result.stderr)
                    preview = not fork and branch.startswith(f'v{VERSION}')
                    values = dict(line.split('=', 1) for line in output.read_text().splitlines())
                    self.assertEqual(preview, values.get('preview') == 'true')
                    self.assertEqual(preview, self.condition(COMMENT_IF, fork, values.get('preview', '')))
                    if preview:
                        self.assertEqual(VERSION, values['version'])
                        self.assertEqual(self.git('rev-parse', 'HEAD'), values['sha'])
        # Even forged outputs cannot give a fork the write-capable comment job.
        self.assertFalse(self.condition(COMMENT_IF, True, 'true'))

    def test_invalid_prepared_version_fails_without_preview(self):
        with tempfile.TemporaryDirectory() as temp:
            output = Path(temp) / 'outputs'
            result = subprocess.run(['bash', '-e', '-c', SOURCE_SCRIPT], cwd=self.root,
                                    env={**os.environ, 'VERSION_BRANCH': 'v999.999.999', 'BASE_SHA': self.base,
                                         'GITHUB_OUTPUT': str(output)},
                                    capture_output=True, text=True)
            self.assertNotEqual(0, result.returncode)
            self.assertNotIn('preview=true', output.read_text())

    def test_same_code_version_preview_fails_against_exact_base_sha(self):
        (self.root / 'app/build.gradle').write_text(f"versionName = '{VERSION}'\nversionCode = 4\n")
        with tempfile.TemporaryDirectory() as temp:
            output = Path(temp) / 'outputs'
            result = subprocess.run(['bash', '-e', '-c', SOURCE_SCRIPT], cwd=self.root,
                                    env={**os.environ, 'VERSION_BRANCH': f'v{VERSION}', 'BASE_SHA': self.base,
                                         'GITHUB_OUTPUT': str(output)}, capture_output=True, text=True)
            self.assertNotEqual(0, result.returncode)
            self.assertIn('greater than 4', result.stderr)
            self.assertNotIn('preview=true', output.read_text())
        self.assertIn('BASE_SHA: ${{ github.event.pull_request.base.sha }}', SOURCE)
        self.assertIn('fetch-depth: 0', BUILD)

    def test_pr_code_has_no_write_credentials_signing_or_duplicate_build_job(self):
        self.assertIn('permissions:\n  contents: read', WORKFLOW)
        self.assertIn('persist-credentials: false', BUILD)
        self.assertNotIn('pull-requests: write', BUILD)
        self.assertNotIn('secrets.', WORKFLOW)
        self.assertNotIn('environment:', WORKFLOW)
        self.assertNotIn('pull_request_target:', WORKFLOW)
        self.assertNotIn('\n  push:', WORKFLOW)
        self.assertEqual(1, WORKFLOW.count('run: ./gradlew '))
        self.assertIn("if: steps.source.outputs.preview == 'true'", BUILD)
        self.assertNotIn('actions/checkout', COMMENT)
        self.assertNotIn('run:', COMMENT)


if __name__ == '__main__':
    unittest.main()

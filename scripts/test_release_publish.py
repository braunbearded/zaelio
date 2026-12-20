import json
import os
from pathlib import Path
import subprocess
import tempfile
import textwrap
import unittest


WORKFLOW = (Path(__file__).parent.parent / '.github/workflows/release.yml').read_text()
PUBLISH = WORKFLOW.split('      - name: Tag merged commit and publish release\n', 1)[1].split('      - name:', 1)[0]
SCRIPT = textwrap.dedent(PUBLISH.split('        run: |\n', 1)[1])


class ReleasePublishTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name) / 'repo'
        self.root.mkdir()
        self.git('init', '-b', 'main')
        self.git('config', 'user.name', 'Release Test')
        self.git('config', 'user.email', 'test@example.com')
        marker = self.root / 'marker'
        marker.write_text('base')
        self.git('add', '.')
        self.git('commit', '-m', 'Base')
        self.base = self.git('rev-parse', 'HEAD')
        marker.write_text('merged release')
        self.git('commit', '-am', 'Merged release')
        self.sha = self.git('rev-parse', 'HEAD')
        origin = Path(temp.name) / 'origin.git'
        subprocess.run(['git', 'init', '--bare', str(origin)], check=True, capture_output=True)
        self.git('remote', 'add', 'origin', str(origin))
        self.git('push', 'origin', 'main')
        self.apk = self.root / 'app/build/outputs/apk/release/zaelio.apk'
        self.apk.parent.mkdir(parents=True)
        self.apk.write_bytes(b'original\0apk')
        (self.root / 'release-notes.md').write_text('Release notes.')
        self.state = Path(temp.name) / 'state.json'
        self.state.write_text(json.dumps({'exists': False, 'asset': None, 'calls': []}))
        self.bin = Path(temp.name) / 'bin'
        self.bin.mkdir()
        gh = self.bin / 'gh'
        gh.write_text(textwrap.dedent('''\
            #!/usr/bin/env python3
            import json, os, sys
            from pathlib import Path
            path = Path(os.environ['GH_STATE'])
            state = json.loads(path.read_text())
            args = sys.argv[1:]
            state['calls'].append(args)
            path.write_text(json.dumps(state))
            operation = 'query' if '--json' in args else args[1]
            if operation == os.environ.get('GH_FAIL'):
                raise SystemExit('Simulated GitHub failure')
            if operation == 'view':
                raise SystemExit(0 if state['exists'] else 1)
            if operation == 'query':
                print(0 if state['asset'] is None else 1)
            elif operation == 'download':
                if state['asset'] is None:
                    raise SystemExit('Missing asset')
                folder = Path(args[args.index('--dir') + 1])
                (folder / 'zaelio.apk').write_bytes(bytes.fromhex(state['asset']))
            elif operation in ('create', 'upload'):
                if operation == 'create' and state['exists']:
                    raise SystemExit('Release already exists')
                if state['asset'] is not None:
                    raise SystemExit('Refusing duplicate asset')
                state['exists'] = True
                state['asset'] = Path(args[3]).read_bytes().hex()
                path.write_text(json.dumps(state))
            else:
                raise SystemExit('Unexpected gh operation')
            '''))
        gh.chmod(0o755)

    def git(self, *args):
        return subprocess.check_output(['git', *args], cwd=self.root, text=True, stderr=subprocess.STDOUT).strip()

    def run_publish(self, fail=''):
        return subprocess.run(['bash', '-e', '-o', 'pipefail', '-c', SCRIPT], cwd=self.root,
                              env={**os.environ, 'PATH': str(self.bin) + os.pathsep + os.environ['PATH'],
                                   'GH_STATE': str(self.state), 'GH_FAIL': fail,
                                   'RELEASE_TAG': 'v1.2.4', 'RELEASE_SHA': self.sha},
                              text=True, capture_output=True)

    def test_new_publication_and_identical_retry_keep_existing_asset(self):
        result = self.run_publish()
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual(self.sha, self.git('rev-parse', 'refs/tags/v1.2.4^{commit}'))
        result = self.run_publish()
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn('byte-identical', result.stdout)
        state = json.loads(self.state.read_text())
        self.assertEqual(self.apk.read_bytes().hex(), state['asset'])
        self.assertEqual(1, sum(call[1] == 'create' for call in state['calls']))
        self.assertFalse(any(call[1] == 'upload' for call in state['calls']))

    def test_different_retry_refuses_to_overwrite_published_binary(self):
        self.assertEqual(0, self.run_publish().returncode)
        before = json.loads(self.state.read_text())['asset']
        self.apk.write_bytes(b'different apk')
        result = self.run_publish()
        self.assertNotEqual(0, result.returncode)
        self.assertIn('refusing to replace', result.stdout)
        state = json.loads(self.state.read_text())
        self.assertEqual(before, state['asset'])
        self.assertFalse(any(call[1] == 'upload' for call in state['calls']))

    def test_partial_publication_can_upload_missing_asset_without_clobber(self):
        state = json.loads(self.state.read_text())
        state['exists'] = True
        self.state.write_text(json.dumps(state))
        result = self.run_publish()
        self.assertEqual(0, result.returncode, result.stderr)
        state = json.loads(self.state.read_text())
        self.assertEqual(self.apk.read_bytes().hex(), state['asset'])
        self.assertEqual(1, sum(call[1] == 'upload' for call in state['calls']))
        self.assertNotIn('--clobber', SCRIPT)

    def test_conflicting_tag_fails_before_github_calls_and_is_not_moved(self):
        self.git('tag', 'v1.2.4', self.base)
        result = self.run_publish()
        self.assertNotEqual(0, result.returncode)
        self.assertEqual(self.base, self.git('rev-parse', 'refs/tags/v1.2.4^{commit}'))
        self.assertEqual([], json.loads(self.state.read_text())['calls'])

    def test_query_or_download_errors_do_not_upload_or_replace(self):
        self.assertEqual(0, self.run_publish().returncode)
        before = json.loads(self.state.read_text())['asset']
        for failure in ('query', 'download'):
            with self.subTest(failure=failure):
                result = self.run_publish(failure)
                self.assertNotEqual(0, result.returncode)
                state = json.loads(self.state.read_text())
                self.assertEqual(before, state['asset'])
                self.assertFalse(any(call[1] == 'upload' for call in state['calls']))

    def test_releases_share_one_non_cancelling_group_and_use_pre_merge_base(self):
        self.assertIn('    concurrency:\n      group: release-${{ github.repository }}\n      cancel-in-progress: false', WORKFLOW)
        self.assertNotIn('\nconcurrency:', WORKFLOW)
        self.assertIn('--base-ref "$RELEASE_SHA^1"', WORKFLOW)
        self.assertNotIn('group: release-${{ github.event.pull_request.head.ref }}', WORKFLOW)


if __name__ == '__main__':
    unittest.main()

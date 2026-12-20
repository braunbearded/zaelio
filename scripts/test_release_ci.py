import shutil
import subprocess
import tempfile
from pathlib import Path
import unittest
from unittest.mock import patch

from release_ci import build_version, release_info, update_metadata, version_floor


class ReleaseCiTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name) / 'repo'
        (self.root / 'app').mkdir(parents=True)
        (self.root / 'app/build.gradle').write_text("versionName = '1.2.3'\nversionCode = 4\n")
        self.notes = self.root / 'fastlane/metadata/android/en-US/changelogs/4.txt'
        self.notes.parent.mkdir(parents=True)
        self.notes.write_text('Fix saved values.\n')
        self.metadata = self.root / 'docs/fdroiddata/com.zaelio.app.yml'
        self.metadata.parent.mkdir(parents=True)
        self.metadata.write_text(
            'Builds:\n  - versionName: 1.2.2\n    versionCode: 3\n    commit: ' + 'a' * 40 + '\n'
            'Binaries: https://example.com/v%v/zaelio.apk\nAllowedAPKSigningKeys: trusted-key\n'
            'CurrentVersion: 1.2.2\nCurrentVersionCode: 3\n')

    def test_pr_checks_run_read_only_for_all_prs_and_preview_is_restricted(self):
        workflow = (Path(__file__).parent.parent / '.github/workflows/tests.yml').read_text()
        self.assertNotIn('\n  push:', workflow)
        self.assertNotIn('pull_request_target:', workflow)
        self.assertIn('    branches: [main]', workflow)
        self.assertIn('    types: [opened, reopened, synchronize]', workflow)
        self.assertIn('github.event.pull_request.head.repo.full_name == github.repository', workflow)
        build = workflow.split('\n  build:', 1)[1].split('\n  comment:', 1)[0]
        self.assertNotIn('\n    if:', build)
        self.assertIn('./gradlew testDebugUnitTest lintDebug assembleDebug', build)
        self.assertNotIn('secrets.', build)
        self.assertNotIn('environment:', build)
        self.assertIn("if: steps.source.outputs.preview == 'true'", build)
        comment = workflow.split('\n  comment:', 1)[1]
        self.assertIn('github.event.pull_request.head.repo.full_name == github.repository', comment)
        self.assertIn("needs.build.outputs.preview == 'true'", comment)

    def test_release_uses_main_context_and_only_the_trusted_merged_commit(self):
        workflow = (Path(__file__).parent.parent / '.github/workflows/release.yml').read_text()
        self.assertIn('  pull_request_target:\n    branches: [main]\n    types: [closed]', workflow)
        self.assertIn("github.ref == 'refs/heads/main'", workflow)
        self.assertIn("github.event.pull_request.base.ref == 'main'", workflow)
        self.assertIn('github.event.pull_request.merged == true', workflow)
        self.assertIn('github.event.pull_request.head.repo.full_name == github.repository', workflow)
        self.assertIn("startsWith(github.event.pull_request.head.ref, 'v')", workflow)
        self.assertIn('ref: ${{ github.event.pull_request.merge_commit_sha }}', workflow)
        self.assertNotIn('ref: ${{ github.event.pull_request.head.sha }}', workflow)
        self.assertLess(workflow.index('git merge-base --is-ancestor "$RELEASE_SHA" origin/main'),
                        workflow.index('python3 scripts/release_ci.py'))

    def test_version_branch_must_match_prepared_version(self):
        for branch in ('v1.2.3', 'v1.2.3-fix', 'v1.2.3/feature'):
            self.assertEqual(('1.2.3', 4), release_info(self.root, branch))
        for branch in ('main', 'verbose', 'v1.2', 'v1.2.30', 'v1.2.4', 'v1.2.3fix'):
            with self.subTest(branch=branch), self.assertRaises(ValueError):
                release_info(self.root, branch)

    def test_fastlane_notes_must_exist_and_fit_limit(self):
        for notes in ('', ' ' * 10, 'a' * 501):
            self.notes.write_text(notes)
            with self.assertRaises(ValueError):
                release_info(self.root, 'v1.2.3')
        self.notes.unlink()
        with self.assertRaises(FileNotFoundError):
            release_info(self.root, 'v1.2.3')

    def test_metadata_uses_full_merge_hash_and_preserves_signing_settings(self):
        update_metadata(self.metadata, '1.2.3', 4, 'b' * 40)
        text = self.metadata.read_text()
        for expected in ('- versionName: 1.2.3', 'versionCode: 4', 'commit: ' + 'b' * 40,
                         'CurrentVersion: 1.2.3', 'CurrentVersionCode: 4',
                         'Binaries: https://example.com/v%v/zaelio.apk',
                         'AllowedAPKSigningKeys: trusted-key'):
            self.assertIn(expected, text)
        with patch.object(Path, 'write_text') as write:
            update_metadata(self.metadata, '1.2.3', 4, 'b' * 40)
            write.assert_not_called()
        self.assertEqual(text, self.metadata.read_text())

    def test_invalid_metadata_or_short_hash_does_not_partially_write(self):
        before = self.metadata.read_text()
        with self.assertRaises(ValueError):
            update_metadata(self.metadata, '1.2.3', 4, 'abc123')
        self.assertEqual(before, self.metadata.read_text())
        self.metadata.write_text(before.replace('CurrentVersionCode: 3\n', ''))
        incomplete = self.metadata.read_text()
        with self.assertRaises(ValueError):
            update_metadata(self.metadata, '1.2.3', 4, 'b' * 40)
        self.assertEqual(incomplete, self.metadata.read_text())

    def git(self, *args):
        return subprocess.check_output(['git', *args], cwd=self.root, text=True, stderr=subprocess.STDOUT).strip()

    def prepare_repo(self):
        scripts = self.root / 'scripts'
        scripts.mkdir()
        for name in ('release.sh', 'release_ci.py'):
            shutil.copy(Path(__file__).parent / name, scripts / name)
        (self.root / 'CHANGELOG.md').write_text('# Changelog\n\n## Unreleased\n\n- Keep these details.\n\n## 1.2.3\n\n- Old notes.\n')
        (self.root / '.gitignore').write_text('__pycache__/\n')
        self.git('init', '-b', 'main')
        self.git('config', 'user.name', 'Release Test')
        self.git('config', 'user.email', 'test@example.com')
        self.git('add', '.')
        self.git('commit', '-m', 'Initial')
        self.git('tag', 'v1.2.3')
        origin = Path(self.temp.name) / 'origin.git'
        subprocess.run(['git', 'init', '--bare', str(origin)], check=True, capture_output=True)
        self.git('remote', 'add', 'origin', str(origin))
        self.git('push', '-u', 'origin', 'main', '--tags')

    def run_script(self, answers):
        return subprocess.run(['bash', 'scripts/release.sh'], input=answers, cwd=self.root,
                              text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)

    def test_local_preparation_commits_branch_but_not_tag_or_metadata(self):
        self.prepare_repo()
        before_metadata = self.metadata.read_text()
        result = self.run_script('1.2.4\n5\nShort release notes.\n\nn\nn\ny\nn\n')
        self.assertEqual(0, result.returncode, result.stdout)
        self.assertEqual('v1.2.4', self.git('branch', '--show-current'))
        self.assertEqual('v1.2.3', self.git('tag', '--list'))
        self.assertEqual('Prepare release 1.2.4', self.git('log', '-1', '--format=%s'))
        self.assertEqual(before_metadata, self.metadata.read_text())
        self.assertEqual(('1.2.4', 5), release_info(self.root, 'v1.2.4'))
        changelog = (self.root / 'CHANGELOG.md').read_text()
        self.assertIn('## Unreleased\n\n## 1.2.4\n\n- Keep these details.', changelog)
        self.assertIn('## 1.2.3\n\n- Old notes.', changelog)
        self.assertNotIn('git push origin refs/tags/', result.stdout)
        self.git('tag', 'v1.2.4')
        self.git('switch', 'main')
        changelog = (self.root / 'CHANGELOG.md').read_text()
        result = self.run_script('1.2.4\n5\n')
        self.assertNotEqual(0, result.returncode)
        self.assertIn('Tag v1.2.4 already exists', result.stdout)
        self.assertEqual(changelog, (self.root / 'CHANGELOG.md').read_text())

    def test_oversized_release_notes_leave_version_files_unchanged(self):
        self.prepare_repo()
        config = (self.root / 'app/build.gradle').read_text()
        changelog = (self.root / 'CHANGELOG.md').read_text()
        result = self.run_script('1.2.4\n5\n' + 'a' * 501 + '\n\n')
        self.assertNotEqual(0, result.returncode)
        self.assertEqual(config, (self.root / 'app/build.gradle').read_text())
        self.assertEqual(changelog, (self.root / 'CHANGELOG.md').read_text())
        self.assertFalse((self.notes.parent / '5.txt').exists())
        self.assertEqual('main', self.git('branch', '--show-current'))
        self.assertNotIn('v1.2.4', self.git('branch', '--list'))

    def test_preparation_rejects_nonincreasing_codes_before_creating_branch(self):
        self.prepare_repo()
        config = (self.root / 'app/build.gradle').read_text()
        for code in ('0', '3', '4', '2147483648'):
            with self.subTest(code=code):
                result = self.run_script(f'1.2.4\n{code}\nNotes.\n\n')
                self.assertNotEqual(0, result.returncode, result.stdout)
                self.assertIn('versionCode must be greater than 4', result.stdout)
                self.assertEqual(config, (self.root / 'app/build.gradle').read_text())
                self.assertEqual('main', self.git('branch', '--show-current'))
                self.assertNotIn('v1.2.4', self.git('branch', '--list'))

    def test_preparation_requires_clean_main_and_fresh_origin(self):
        self.prepare_repo()
        self.git('switch', '-c', 'feature')
        result = self.run_script('')
        self.assertIn('clean main', result.stdout)
        self.assertNotEqual(0, result.returncode)
        self.git('switch', 'main')
        dirty = self.root / 'extra.txt'
        dirty.write_text('untracked')
        for staged in (False, True):
            if staged:
                self.git('add', 'extra.txt')
            result = self.run_script('')
            self.assertNotEqual(0, result.returncode)
            self.assertIn('clean main', result.stdout)
        self.git('commit', '-m', 'Ahead of origin')
        result = self.run_script('')
        self.assertNotEqual(0, result.returncode)
        self.assertIn('freshly fetched origin/main', result.stdout)
        self.git('push', 'origin', 'main')
        self.git('reset', '--hard', 'HEAD^')
        result = self.run_script('')
        self.assertNotEqual(0, result.returncode)
        self.assertIn('freshly fetched origin/main', result.stdout)
        self.assertNotIn('v1.2.4', self.git('branch', '--list'))

    def test_ci_checks_base_tags_metadata_and_allows_only_same_commit_tag_retry(self):
        self.prepare_repo()
        base = self.git('rev-parse', 'HEAD')
        with self.assertRaisesRegex(ValueError, 'greater than 4'):
            release_info(self.root, 'v1.2.3', base)
        (self.root / 'app/build.gradle').write_text("versionName = '1.2.4'\nversionCode = 5\n")
        (self.notes.parent / '5.txt').write_text('Next release.\n')
        self.git('add', '.')
        self.git('commit', '-m', 'Prepared')
        self.git('tag', 'v1.2.4')
        self.assertEqual(('1.2.4', 5), release_info(self.root, 'v1.2.4', base))
        self.git('tag', '-f', 'v1.2.4', base)
        with self.assertRaisesRegex(ValueError, 'another commit'):
            release_info(self.root, 'v1.2.4', base)
        self.git('tag', '-d', 'v1.2.4')
        # A published code above main must also block a lower candidate.
        (self.root / 'app/build.gradle').write_text("versionName '2.0.0'\nversionCode 6\n")
        self.git('add', '.')
        self.git('commit', '-m', 'Historical method-syntax release')
        self.git('tag', 'v2.0.0')
        self.git('checkout', 'HEAD^')
        with self.assertRaisesRegex(ValueError, 'greater than 6'):
            release_info(self.root, 'v1.2.4', base)
        self.git('tag', '-d', 'v2.0.0')
        self.metadata.write_text(self.metadata.read_text().replace('CurrentVersionCode: 3', 'CurrentVersionCode: 7'))
        self.assertEqual(7, version_floor(self.root, base))
        with self.assertRaisesRegex(ValueError, 'greater than 7'):
            release_info(self.root, 'v1.2.4', base)
        with self.assertRaises(subprocess.CalledProcessError):
            release_info(self.root, 'v1.2.4', 'missing-reference')

    def test_base_metadata_floor_cannot_be_lowered_by_prepared_branch(self):
        self.prepare_repo()
        self.metadata.write_text(self.metadata.read_text().replace('CurrentVersionCode: 3', 'CurrentVersionCode: 9'))
        self.git('add', '.')
        self.git('commit', '-m', 'Published metadata ahead of app config')
        base = self.git('rev-parse', 'HEAD')
        self.metadata.write_text(self.metadata.read_text().replace('CurrentVersionCode: 9', 'CurrentVersionCode: 3'))
        (self.root / 'app/build.gradle').write_text("versionName = '1.2.4'\nversionCode = 5\n")
        (self.notes.parent / '5.txt').write_text('Next release.')
        with self.assertRaisesRegex(ValueError, 'greater than 9'):
            release_info(self.root, 'v1.2.4', base)

    def test_version_parser_reads_historical_syntax_and_rejects_invalid_android_codes(self):
        self.assertEqual(('1.0.0', 1), build_version("versionName '1.0.0'\nversionCode 1\n"))
        for code in ('0', '-1', '2147483648', 'broken', '4 + 1'):
            with self.subTest(code=code), self.assertRaises(ValueError):
                build_version(f"versionName = '1.2.3'\nversionCode = {code}\n")
        for extra in ("versionName = '2.0.0'", "versionName = 'not-semver'", 'versionCode = 5'):
            with self.subTest(extra=extra), self.assertRaises(ValueError):
                build_version(f"versionName = '1.2.3'\nversionCode = 4\n{extra}\n")

    def test_cli_requires_base_validation_or_explicit_metadata_mode(self):
        self.prepare_repo()
        result = subprocess.run(['python3', 'scripts/release_ci.py', 'v1.2.3'], cwd=self.root,
                                capture_output=True, text=True)
        self.assertNotEqual(0, result.returncode)
        self.assertIn('--base-ref', result.stderr)
        self.assertNotIn('version=', result.stdout)

    def test_metadata_rejects_downgrade_and_same_code_with_different_version_or_hash(self):
        update_metadata(self.metadata, '1.2.3', 4, 'b' * 40)
        before = self.metadata.read_text()
        for version, code, commit in (('1.2.2', 3, 'a' * 40), ('1.2.4', 4, 'b' * 40),
                                       ('1.2.3', 4, 'c' * 40)):
            with self.subTest(version=version, code=code, commit=commit), self.assertRaises(ValueError):
                update_metadata(self.metadata, version, code, commit)
            self.assertEqual(before, self.metadata.read_text())
        self.metadata.write_text(before + 'CurrentVersionCode: 1\n')
        ambiguous = self.metadata.read_text()
        with self.assertRaisesRegex(ValueError, 'ambiguous'):
            update_metadata(self.metadata, '1.2.4', 5, 'c' * 40)
        self.assertEqual(ambiguous, self.metadata.read_text())


if __name__ == '__main__':
    unittest.main()

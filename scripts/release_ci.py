#!/usr/bin/env python3
"""Validate a prepared version branch and update its post-merge F-Droid metadata."""

import argparse
from pathlib import Path
import re
import subprocess


def build_version(config):
    # Historical tags before 1.0.2 use Groovy method syntax without '='.
    names = re.findall(r'^\s*versionName\s+(?:=\s*)?([^\n]+)$', config, re.MULTILINE)
    codes = re.findall(r'^\s*versionCode\s+(?:=\s*)?([^\n]+)$', config, re.MULTILINE)
    name = re.fullmatch(r"'(\d+\.\d+\.\d+)'", names[0].strip()) if len(names) == 1 else None
    code = codes[0].strip() if len(codes) == 1 else ''
    if not name or not re.fullmatch(r'\d+', code) or not 0 < int(code) <= 2147483647:
        raise ValueError('Expected one versionName and one positive Android-int versionCode in app/build.gradle')
    return name[1], int(code)


def git(root, *args):
    return subprocess.check_output(['git', *args], cwd=root, text=True, stderr=subprocess.PIPE).strip()


def version_floor(root, base_ref, ignore_tag=None):
    tags = git(root, 'tag', '--list', 'v*').splitlines()
    refs = [base_ref] + [f'refs/tags/{tag}' for tag in tags
                         if re.fullmatch(r'v\d+\.\d+\.\d+', tag) and tag != ignore_tag]
    floor = max(build_version(git(root, 'show', f'{ref}:app/build.gradle'))[1] for ref in refs)
    for metadata in ((root / 'docs/fdroiddata/com.zaelio.app.yml').read_text(),
                     git(root, 'show', f'{base_ref}:docs/fdroiddata/com.zaelio.app.yml')):
        published = re.findall(r'^CurrentVersionCode: (\d+)\s*$', metadata, re.MULTILINE)
        if len(published) != 1:
            raise ValueError('Expected one published CurrentVersionCode in F-Droid metadata')
        floor = max(floor, int(published[0]))
    return floor


def release_info(root, branch, base_ref=None):
    version, version_code = build_version((root / 'app/build.gradle').read_text())
    version_branch = re.fullmatch(r'v(\d+\.\d+\.\d+)(?:[-/].*)?', branch)
    if not version_branch or version_branch[1] != version:
        raise ValueError('Version branch must match versionName in app/build.gradle')
    if base_ref:
        tag = f'v{version}'
        if tag in git(root, 'tag', '--list', tag).splitlines():
            if git(root, 'rev-parse', f'refs/tags/{tag}^{{commit}}') != git(root, 'rev-parse', 'HEAD'):
                raise ValueError('Release tag already points to another commit')
        floor = version_floor(root, base_ref, ignore_tag=tag)
        if version_code <= floor:
            raise ValueError(f'versionCode must be greater than {floor} (base, release tags and F-Droid)')
    notes = (root / f'fastlane/metadata/android/en-US/changelogs/{version_code}.txt').read_text()
    if not notes.strip() or len(notes) > 500:
        raise ValueError('Fastlane changelog must contain 1–500 characters')
    return version, version_code


def update_metadata(path, version, code, commit):
    if not re.fullmatch(r'[0-9a-f]{40}', commit):
        raise ValueError('F-Droid requires a full release commit hash')
    text = path.read_text()
    current = re.findall(r'^CurrentVersionCode: (\d+)\s*$', text, re.MULTILINE)
    if len(current) != 1 or code < int(current[0]):
        raise ValueError('Refusing to overwrite ambiguous, missing or newer F-Droid metadata')
    if code == int(current[0]):
        for key, value in (('versionName', version), ('versionCode', code), ('commit', commit),
                           ('CurrentVersion', version)):
            existing = re.search(rf'(?m)^\s*(?:- )?{key}: ([^\n]+)$', text)
            if not existing or existing[1] != str(value):
                raise ValueError('Existing F-Droid version/code/hash conflicts with this release')
        return
    for key, value in (('versionName', version), ('versionCode', code), ('commit', commit),
                       ('CurrentVersion', version), ('CurrentVersionCode', code)):
        text, count = re.subn(rf'(?m)^(\s*(?:- )?{key}: )[^\n]+$',
                             lambda match: match[1] + str(value), text, count=1)
        if count != 1:
            raise ValueError(f'Missing F-Droid metadata key: {key}')
    path.write_text(text)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('branch')
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument('--metadata-commit')
    mode.add_argument('--base-ref', help='Require a code above this pre-release commit and known release tags')
    args = parser.parse_args()
    root = Path(__file__).resolve().parent.parent
    try:
        version, code = release_info(root, args.branch, args.base_ref)
        if args.metadata_commit:
            update_metadata(root / 'docs/fdroiddata/com.zaelio.app.yml',
                            version, code, args.metadata_commit)
    except (OSError, ValueError, subprocess.CalledProcessError) as error:
        parser.error(str(error))
    print(f'version={version}\ncode={code}\ntag=v{version}')

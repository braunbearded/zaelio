#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."

if [[ $(git branch --show-current) != main || -n $(git status --porcelain) ]]; then
    echo "Start release preparation from a clean main (including staged and untracked files)" >&2
    exit 1
fi
git fetch origin main --tags
if [[ $(git rev-parse HEAD) != $(git rev-parse refs/remotes/origin/main) ]]; then
    echo "Local main must match freshly fetched origin/main; update it before preparing a release" >&2
    exit 1
fi

current_name=$(grep -m1 "versionName" app/build.gradle | sed -E "s/.*'([^']+)'.*/\1/")
current_code=$(python3 -c "from pathlib import Path; from scripts.release_ci import version_floor; print(version_floor(Path.cwd(), 'origin/main'))")
next_name=$(python3 - "$current_name" <<'PY'
import sys
parts = sys.argv[1].split('.')
parts[-1] = str(int(parts[-1]) + 1)
print('.'.join(parts))
PY
)
next_code=$((current_code + 1))

ask() {
    local prompt=$1 default=$2 value
    read -r -p "$prompt [$default]: " value
    printf '%s' "${value:-$default}"
}

yesno() {
    local prompt=$1 default=$2 value
    read -r -p "$prompt [$default]: " value
    value=${value:-$default}
    [[ $value =~ ^[YyJj] ]]
}

version_name=$(ask "Version name" "$next_name")
version_code=$(ask "Version code (integer)" "$next_code")

if ! [[ $version_name =~ ^[0-9]+\.[0-9]+\.[0-9]+$ && $version_code =~ ^[0-9]+$ ]]; then
    echo "Use a version like 1.2.3 and an integer versionCode" >&2
    exit 1
fi
version_code=$(python3 -c 'import sys; print(int(sys.argv[1]))' "$version_code")

if git rev-parse --verify "refs/tags/v$version_name" >/dev/null 2>&1; then
    echo "Tag v$version_name already exists" >&2
    exit 1
fi

echo "Changelog entries, one per line. Empty line ends."
entries=()
while IFS= read -r line; do
    [[ -z $line ]] && break
    entries+=("$line")
done
if (( ${#entries[@]} == 0 )); then
    entries=("Release $version_name.")
fi

branch="v$version_name"

python3 - "$version_name" "$version_code" "$current_code" "${entries[@]}" <<'PY'
from pathlib import Path
import re, subprocess, sys
version, code, previous_code, *entries = sys.argv[1:]
text = '\n'.join(entries) + '\n'
if len(text) > 500:
    raise SystemExit('Fastlane changelog must stay under 500 characters')
if not int(previous_code) < int(code) <= 2147483647:
    raise SystemExit(f'versionCode must be greater than {previous_code} and fit a positive Android int')
code = str(int(code))

# Validate inputs/read required files before creating a branch or changing version files.
config = Path('app/build.gradle').read_text()
changelog = Path('CHANGELOG.md').read_text()
subprocess.run(['git', 'switch', '-c', f'v{version}'], check=True)
p = Path('app/build.gradle')
s = config
s = re.sub(r"versionCode = \d+", f"versionCode = {code}", s, count=1)
s = re.sub(r"versionName = '[^']+'", f"versionName = '{version}'", s, count=1)
p.write_text(s)

p = Path('CHANGELOG.md')
s = changelog
summary = ''.join(f"- {entry}\n" for entry in entries)
unreleased = re.search(r'(?ms)^## Unreleased\n(.*?)(?=^## |\Z)', s)
if unreleased:
    details = unreleased[1].strip() or summary.strip()
    section = f"## Unreleased\n\n## {version}\n\n{details}\n\n"
    s = s[:unreleased.start()] + section + s[unreleased.end():]
else:
    s = s.replace('# Changelog\n\n', f'# Changelog\n\n## {version}\n\n{summary}\n', 1)
p.write_text(s)

fastlane = Path(f'fastlane/metadata/android/en-US/changelogs/{code}.txt')
fastlane.parent.mkdir(parents=True, exist_ok=True)
fastlane.write_text(text)
PY

python3 scripts/release_ci.py "$branch" --base-ref origin/main

if yesno "Run unit tests" "y"; then
    python3 -m unittest discover -s scripts -p 'test_*.py'
    ./gradlew testDebugUnitTest
fi

if yesno "Build debug APK" "y"; then
    ./gradlew assembleDebug
fi

if yesno "Commit release preparation for v$version_name" "y"; then
    git add app/build.gradle CHANGELOG.md "fastlane/metadata/android/en-US/changelogs/$version_code.txt"
    git commit -m "Prepare release $version_name"
fi

if yesno "Push version branch now" "n"; then
    git push --set-upstream origin "refs/heads/$branch"
else
    echo "Push later with:"
    echo "  git push --set-upstream origin refs/heads/$branch"
fi

echo "Open a PR into main. Its merge creates the tag, signed release and F-Droid metadata."

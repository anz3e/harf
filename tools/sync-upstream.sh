#!/usr/bin/env bash
# Semi-automatic upstream sync for Harf Keyboard.
#
# It fetches FUTO's master, reports what upstream changed in the files this fork touches,
# merges into a fresh branch and stops on conflicts. It never force-pushes, never
# discards local work, and never resolves a conflict on its own.
#
# Read FORK.md before resolving anything.
#
# Usage:
#   tools/sync-upstream.sh           # fetch + report + merge
#   tools/sync-upstream.sh --build   # ... and then build the release APK
set -euo pipefail

cd "$(git rev-parse --show-toplevel)"

UPSTREAM_URL="https://github.com/futo-org/android-keyboard.git"
BUILD=false
[[ "${1:-}" == "--build" ]] && BUILD=true

if [[ -n "$(git status --porcelain)" ]]; then
  echo "working tree has uncommitted changes; commit or stash them before syncing" >&2
  exit 1
fi

if ! git remote get-url upstream >/dev/null 2>&1; then
  echo "adding upstream remote"
  git remote add upstream "$UPSTREAM_URL"
fi

if [[ -f "$(git rev-parse --git-dir)/shallow" ]]; then
  echo "repo is a shallow clone; unshallowing so upstream history can be merged"
  git fetch --unshallow upstream || true
fi

echo "fetching upstream master"
git fetch upstream master

BASE=$(git merge-base HEAD upstream/master || true)
if [[ -z "$BASE" ]]; then
  echo "no merge base with upstream/master; cannot sync automatically" >&2
  exit 1
fi

echo
echo "upstream commits since our base ($BASE..upstream/master):"
git --no-pager log --oneline "$BASE..upstream/master" | head -40
echo

echo "upstream changes inside files this fork edits:"
mapfile -t OVERLAP < <(
  comm -12 \
    <(git diff --name-only "$BASE"..HEAD -- . \
        ':!java/assets/layouts/**' ':!java/assets/futo-swipe/**' ':!dictionaries/**' | sort) \
    <(git diff --name-only "$BASE"..upstream/master | sort)
)
if [[ ${#OVERLAP[@]} -gt 0 ]]; then
  git --no-pager diff --stat "$BASE" upstream/master -- "${OVERLAP[@]}" || true
else
  echo "(none)"
fi
echo
echo "note: java/assets/layouts is vendored here. Upstream will change it as a submodule"
echo "      pointer. Keep every Harf/*.yaml and re-apply the mapping.yaml insertions"
echo "      listed in FORK.md section 2."
echo

BRANCH="sync/upstream-$(date +%Y%m%d-%H%M)"
git checkout -b "$BRANCH"

if ! git merge --no-commit --no-ff upstream/master; then
  echo
  echo "CONFLICTS. Resolve them with FORK.md open, then:"
  echo "  git add -A && git commit -m 'Sync upstream ($(date +%Y-%m-%d))'"
  echo
  echo "conflicted files:"
  git --no-pager diff --name-only --diff-filter=U || true
  exit 2
fi

git commit -q -m "Sync upstream FUTO ($(date +%Y-%m-%d))"
echo "merged cleanly into $BRANCH"

if $BUILD; then
  export JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-21-openjdk}"
  export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
  VERSION_CODE="${VERSION_CODE:-2000}" VERSION_NAME="${VERSION_NAME:-harf-sync}" \
    ./gradlew assembleUnstableRelease --console=plain
fi

echo
echo "now run the checklist in FORK.md section 6 before shipping."

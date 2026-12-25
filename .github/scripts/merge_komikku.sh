#!/usr/bin/env bash
# Merges the latest Komikku release into the current branch as one commit, and prints "merged", or "nothing new".
#
# It isn't a merge commit, because GitHub doesn't let a workflow push commits that change other workflows, and Komikku's
# history has those. The Komikku commit that is part of this branch is in .github/komikku-version instead.
#
# Usage: merge_komikku.sh [repository url] [tag]
set -euo pipefail

url="${1:-https://github.com/komikku-app/komikku.git}"
tag="${2:-$(gh api repos/komikku-app/komikku/releases/latest --jq .tag_name)}"
version_file=.github/komikku-version

git fetch --quiet --no-tags "$url" "refs/tags/$tag"
new=$(git rev-parse 'FETCH_HEAD^{commit}')
current=$(cat "$version_file")
base=$(git merge-base "$current" "$new")
if [ "$base" = "$new" ]; then
  echo "nothing new"
  exit 0
fi

if ! result=$(git merge-tree --write-tree --name-only --no-messages --merge-base="$base" HEAD "$new"); then
  # The first line is the tree, the others are the files
  files=$(tail -n +2 <<< "$result" | grep -v '^\.github/workflows/' || true)
  if [ -n "$files" ]; then
    echo "::error::Komikku $tag changes the same lines as this version. Merge it by hand. Files: $(tr '\n' ' ' <<< "$files")" >&2
    exit 1
  fi
fi
git read-tree -u --reset "$(head -n 1 <<< "$result")"

# Keep the workflows of this branch
git rm -r --quiet --cached --ignore-unmatch .github/workflows
rm -rf .github/workflows
git checkout --quiet HEAD -- .github/workflows

echo "$new" > "$version_file"
git add "$version_file"
git commit --quiet -m "Update to Komikku $tag"
echo "merged"

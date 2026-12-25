#!/usr/bin/env bash
# Merges the latest Komikku release into the current branch as one commit, and prints "merged", or "nothing new".
#
# It isn't a merge commit, because GitHub doesn't let a workflow push commits that change other workflows, and Komikku's
# history has those. The Komikku commits that are part of this branch are in .github/komikku-version instead. There can
# be more than one, because Komikku makes its releases on another branch than its other work.
#
# Usage: merge_komikku.sh [repository url] [tag]
set -euo pipefail

url="${1:-https://github.com/komikku-app/komikku.git}"
tag="${2:-$(gh api repos/komikku-app/komikku/releases/latest --jq .tag_name)}"
version_file=.github/komikku-version

git fetch --quiet --no-tags "$url" "refs/tags/$tag"
new=$(git rev-parse 'FETCH_HEAD^{commit}')

mapfile -t included < <(tr -d '\r' < "$version_file")
parents=()
for commit in "${included[@]}"; do
  git cat-file -e "$commit^{commit}" 2> /dev/null || git fetch --quiet --no-tags "$url" "$commit"
  parents+=(-p "$commit")
done

# The current files as a merge of those commits, so git finds what is really new. It's never part of the branch.
ours=$(git commit-tree 'HEAD^{tree}' "${parents[@]}" -m 'Current version')
if git merge-base --is-ancestor "$new" "$ours"; then
  echo "nothing new"
  exit 0
fi

status=0
result=$(git merge-tree --write-tree --name-only --no-messages "$ours" "$new") || status=$?
if [ "$status" -gt 1 ]; then
  echo "::error::Git couldn't merge Komikku $tag" >&2
  exit 1
elif [ "$status" -eq 1 ]; then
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

# A release can be only a copy of commits that are already here
if git diff --cached --quiet HEAD; then
  echo "nothing new"
  exit 0
fi

git merge-base --independent "${included[@]}" "$new" > "$version_file"
git add "$version_file"
git commit --quiet -m "Update to Komikku $tag"
echo "merged"

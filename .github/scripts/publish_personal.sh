#!/usr/bin/env bash
# Publishes the APK of the current commit, so the app can update itself.
#
# Usage: publish_personal.sh <apk>
set -euo pipefail

apk="$1"
# The app compares this with the commit count it was built from
tag="r$(git rev-list --count HEAD)"
previous=$(gh release list --limit 1 --json tagName --jq '.[0].tagName // empty')
mapfile -t start < .github/komikku-version
if [ -n "$previous" ] && git merge-base --is-ancestor "$previous" HEAD; then
  start=("$previous")
fi

if gh release view "$tag" > /dev/null 2>&1; then
  gh release upload "$tag" "$apk" --clobber
else
  git log --no-merges --format='- %s' HEAD --not "${start[@]}" > "$RUNNER_TEMP/notes.md"
  gh release create "$tag" "$apk" --target "$(git rev-parse HEAD)" --title "Personal $tag" --latest \
    --notes-file "$RUNNER_TEMP/notes.md"
fi

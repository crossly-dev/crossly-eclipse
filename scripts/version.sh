#!/usr/bin/env bash
# Prints the plugin version (e.g. 0.1.0) after checking that the poms, MANIFEST.MF and feature.xml agree.
# With an argument (a tag such as v0.1.0), also checks the tag matches.
set -euo pipefail
cd "$(dirname "$0")/.."
manifest=$(sed -n 's/^Bundle-Version: *\([0-9.]*\)\.qualifier.*/\1/p' bundles/net.crossly.eclipse/META-INF/MANIFEST.MF | tr -d '\r')
feature=$(sed -n 's/^ *version="\([0-9.]*\)\.qualifier".*/\1/p' features/net.crossly.eclipse.feature/feature.xml | head -n 1)
pom=$(sed -n 's/^  <version>\([0-9.]*\)-SNAPSHOT<\/version>.*/\1/p' pom.xml | head -n 1)
for f in bundles/net.crossly.eclipse/pom.xml features/net.crossly.eclipse.feature/pom.xml releng/net.crossly.eclipse.site/pom.xml; do
  v=$(sed -n 's/^    <version>\([0-9.]*\)-SNAPSHOT<\/version>.*/\1/p' "$f" | head -n 1)
  [ "$v" = "$pom" ] || { echo "$f has parent version $v, pom.xml has $pom" >&2; exit 1; }
done
[ -n "$manifest" ] && [ "$manifest" = "$feature" ] && [ "$manifest" = "$pom" ] || {
  echo "versions disagree: MANIFEST.MF=$manifest feature.xml=$feature pom.xml=$pom" >&2; exit 1; }
if [ $# -gt 0 ]; then
  [ "v$manifest" = "$1" ] || { echo "tag $1 does not match version $manifest" >&2; exit 1; }
fi
echo "$manifest"

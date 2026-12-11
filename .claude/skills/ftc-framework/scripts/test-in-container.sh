#!/bin/bash
# Runs CI's build job (or the command you pass) on a copy of this repo, in the dev container image.
# Tests the working tree, uncommitted changes included. Nothing here is changed.
set -euo pipefail
root=$(git rev-parse --show-toplevel)
here=$(cd "$(dirname "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
name=$(basename "$(git -C "$root" remote get-url origin)" .git)
export COPYFILE_DISABLE=1

# A real clone, because CI's steps use git and a worktree's .git is only a pointer
git clone -q --no-hardlinks "$root" "$work/$name"
(cd "$root" && git ls-files -z --deleted) | (cd "$work/$name" && xargs -0 rm -f)
(cd "$root" && git ls-files -z --cached --others --exclude-standard | while IFS= read -r -d '' f; do
    if [ -e "$f" ]; then printf '%s\0' "$f"; fi
done | tar --null --no-xattrs -cf - -T -) | tar -xf - -C "$work/$name"
git -C "$work/$name" add -A
git -C "$work/$name" -c user.name=test -c user.email=test@localhost commit -qm test --allow-empty --no-verify
cp "$here/run-ci.sh" "$work/"

# The dev container's own VM on a Mac; Docker's default elsewhere
context=${FTC_DOCKER_CONTEXT:-$("$root/scripts/bootstrap.sh" docker-context)}
if [ -n "$context" ]; then
    unset DOCKER_HOST
    export DOCKER_CONTEXT=$context
fi
image=ftc-framework-devcontainer
docker build -q --platform=linux/amd64 -t "$image" "$root/.devcontainer" > /dev/null

if [ $# -gt 0 ]; then run="cd '/tmp/in/$name' && $(printf '%q ' "$@")"; else run="bash /tmp/in/run-ci.sh '/tmp/in/$name'"; fi
tar --no-xattrs -C "$work" -cf - . | docker run --rm -i --platform=linux/amd64 \
    -e GRADLE_OPTS=-Dorg.gradle.vfs.watch=false -v ftc-framework-gradle:/home/vscode/.gradle -u vscode \
    "$image" \
    bash -c "mkdir -p /tmp/in && tar -xf - -C /tmp/in --no-same-owner --no-overwrite-dir && $run"

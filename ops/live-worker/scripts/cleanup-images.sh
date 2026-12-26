#!/usr/bin/env bash
set -euo pipefail

state_file="${1:?deployment state is required}"
registry=everynook.cr.gabiacloud.com/nook
previous=$(grep '^PREVIOUS_IMAGE=' "$state_file")
previous=${previous#PREVIOUS_IMAGE=}
[[ -z "$previous" || "$previous" == "$registry/nook-api:prod-"* ]] || exit 1
rollback_tag=${previous##*:}

# Include stopped Blue/Green slots and containers started by image ID.
containers=$(docker container ls -aq)
[[ -n "$containers" ]] || exit 1
used=$(docker container inspect --format '{{.Image}}' $containers)
images=$(docker image ls --no-trunc --format '{{.Repository}} {{.Tag}} {{.ID}}')

for service in nook-api nook-worker; do
  repo="$registry/$service"
  # A manual redeploy can pull an older build last. Rank by numeric build sequence.
  candidates=$(awk -v repo="$repo" '
    {split($2, parts, "-")}
    $1 == repo && $2 ~ /^prod-[0-9]+-[0-9a-f]+$/ && length(parts[3]) == 8 {print $2, $3}' <<< "$images" |
    sort -t- -k2,2nr | tail -n +5)
  while read -r tag id; do
    [[ -n "$tag" && "$tag" != "$rollback_tag" ]] || continue
    if ! grep -Fxq "$id" <<< "$used"; then
      docker image rm "$repo:$tag"
    fi
  done <<< "$candidates"
done

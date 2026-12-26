#!/usr/bin/env bash
set -euo pipefail

script="$(dirname "$0")/../scripts/cleanup-images.sh"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
repo=everynook.cr.gabiacloud.com/nook
echo "PREVIOUS_IMAGE=$repo/nook-api:prod-6-aaaaaaaa" > "$tmp/state"

cat > "$tmp/docker" <<'MOCK'
#!/usr/bin/env bash
  case "$1 $2" in
    'container ls') echo stopped ;;
    'container inspect') echo protected ;;
    'image ls')
      for service in nook-api nook-worker other; do
        for build in 7 11 6 10 9 8; do
          echo "$repo/$service prod-$build-aaaaaaaa $service-$build"
        done
        echo "$repo/$service prod-5-aaaaaaaa protected"
        echo "$repo/$service prod-4-invalid unknown"
        echo "$repo/$service dev-3-aaaaaaaa unknown"
      done
      echo "$repo/nook-worker prod-12-aaaaaaaa worker-12"
      ;;
    'image rm') echo "$3" ;;
    *) exit 1 ;;
  esac
MOCK
chmod +x "$tmp/docker"
export PATH="$tmp:$PATH"
export repo
bash "$script" "$tmp/state" > "$tmp/actual"
diff -u - "$tmp/actual" <<EXPECTED
$repo/nook-api:prod-7-aaaaaaaa
$repo/nook-worker:prod-8-aaaaaaaa
$repo/nook-worker:prod-7-aaaaaaaa
EXPECTED
if bash "$script" /dev/null > "$tmp/actual"; then exit 1; fi
[[ ! -s "$tmp/actual" ]]

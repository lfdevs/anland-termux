#!/usr/bin/env bash
set -euo pipefail

distro=$1
suite=$2
shift 2

export DEBIAN_FRONTEND=noninteractive

repo=https://anland-repo.lfdevs.com
keyring=/etc/apt/keyrings/anland-archive-keyring.gpg
mesa_packages=(libegl-mesa0 libgbm1 libgl1-mesa-dri libglx-mesa0 mesa-libgallium mesa-vulkan-drivers)

apt-get update -o APT::Update::Error-Mode=any
apt-get install -y --no-install-recommends ca-certificates curl jq

install -d -m 0755 /etc/apt/keyrings /etc/apt/sources.list.d /etc/apt/preferences.d
curl -fsSL --retry 3 "$repo/keys/anland-archive-keyring.gpg" -o "$keyring"
chmod 0644 "$keyring"
printf 'deb [signed-by=%s] %s/%s %s anland-termux\n' \
    "$keyring" "$repo" "$distro" "$suite" > /etc/apt/sources.list.d/anland-termux.list
apt-get update -o APT::Update::Error-Mode=any
cat > /etc/apt/preferences.d/anland-termux.pref <<'EOF_PIN'
Package: *
Pin: origin "anland-repo.lfdevs.com"
Pin-Priority: 1001
EOF_PIN

apt-get install -y --no-install-recommends --allow-downgrades \
    "$@" xwayland "${mesa_packages[@]}"

mesa_suffix="_${distro}_${suite%-updates}_arm64.tar.gz"
mesa_url=$(curl -fsSL --retry 3 \
    https://api.github.com/repos/lfdevs/mesa-for-android-container/releases/latest | jq -er --arg suffix "$mesa_suffix" '
    [.assets[] | select(.name | endswith($suffix)) | .browser_download_url]
    | if length == 1 then .[0] else error("expected one Mesa release asset ending in " + $suffix) end
')
mesa_archive=$(mktemp)
trap 'rm -f "$mesa_archive"' EXIT
curl -fsSL --retry 3 "$mesa_url" -o "$mesa_archive"
tar -xzf "$mesa_archive" -C /
ldconfig
apt-mark hold "${mesa_packages[@]}"

apt-get clean
rm -rf /var/lib/apt/lists/*

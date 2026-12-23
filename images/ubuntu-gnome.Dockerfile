ARG UBUNTU_VERSION=resolute

FROM ubuntu:${UBUNTU_VERSION}

RUN --mount=type=bind,source=images/install-packages.sh,target=/tmp/install-packages.sh \
    bash /tmp/install-packages.sh ubuntu resolute-updates \
        bash-completion \
        dbus-x11 \
        gnome-core \
        gnome-shell \
        gnome-shell-extension-manager \
        gnome-tweaks \
        libcanberra-pulse \
        locales \
        mutter \
        network-manager-gnome \
        pipewire-audio \
        pipewire-libcamera \
        procps \
        sudo \
        xfonts-base \
        yaru-theme-gnome-shell \
        yaru-theme-gtk \
        yaru-theme-icon \
        yaru-theme-sound

RUN install -d -m 0755 /opt/lfdevs/anland

COPY --chmod=0755 scripts/startgnome-anland.sh /opt/lfdevs/anland/startgnome-anland

RUN printf '%s\n' 'export PATH="/opt/lfdevs/anland:${PATH}"' \
    > /etc/profile.d/anland-path.sh \
    && chmod 0644 /etc/profile.d/anland-path.sh

ENV PATH="/opt/lfdevs/anland:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"

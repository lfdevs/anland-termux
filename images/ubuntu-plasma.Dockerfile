ARG UBUNTU_VERSION=resolute

FROM ubuntu:${UBUNTU_VERSION}

RUN --mount=type=bind,source=images/install-packages.sh,target=/tmp/install-packages.sh \
    bash /tmp/install-packages.sh ubuntu resolute-updates \
        bash-completion \
        dbus-x11 \
        dolphin \
        kde-config-screenlocker \
        kde-plasma-desktop \
        kde-spectacle \
        kinfocenter \
        konsole \
        kscreen \
        kwin-common \
        kwin-wayland \
        kwrite \
        libcanberra-pulse \
        locales \
        pipewire-audio \
        pipewire-libcamera \
        plasma-pa \
        plasma-session-wayland \
        plasma-systemmonitor \
        psmisc \
        powerdevil \
        sudo \
        systemsettings

RUN install -d -m 0755 /opt/lfdevs/anland

COPY --chmod=0755 scripts/startplasma-anland.sh /opt/lfdevs/anland/startplasma-anland

RUN printf '%s\n' 'export PATH="/opt/lfdevs/anland:${PATH}"' \
    > /etc/profile.d/anland-path.sh \
    && chmod 0644 /etc/profile.d/anland-path.sh

ENV PATH="/opt/lfdevs/anland:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"

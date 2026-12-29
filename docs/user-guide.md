# Anland: Termux User Guide

**English** | [中文](user-guide_zh.md)

---

This guide walks you through installing and using [Anland: Termux](https://github.com/lfdevs/anland-termux).

## Prerequisites

Anland: Termux provides two display APKs. Choose the one that matches the installed Termux app:

| Termux source | Display APK | Transport |
| --- | --- | --- |
| [Official GitHub releases](https://github.com/termux/termux-app/releases) | `AnlandTermux-<version>.apk` | Shared UID and direct Unix socket connection |
| [F-Droid](https://f-droid.org/packages/com.termux/) or variants such as ZeroTermux | `AnlandTermux-<version>-compatible.apk` | Termux-side socket plus Binder fd transfer |

The two APKs use the same application ID and versionCode, so they cannot be installed side by side. Uninstall the previous Anland Termux APK before switching transport variants.

```sh
# Run this command in Termux. Use the compatible APK when it reports F_DROID.
echo $TERMUX_APP__APK_RELEASE
```

## Installation

1. Use `AnlandTermux-*.apk` with GitHub Termux or `AnlandTermux-*-compatible.apk` with F-Droid Termux. Download and install the matching display APK from the [latest release](https://github.com/lfdevs/anland-termux/releases/latest). After installation, **long-press the app icon** to open settings and adjust them to your preferences.

2. Install the daemon in Termux.

   ```sh
   pkg install tur-repo && pkg install anland
   ```

> [!TIP]
> If you plan to use Anland in a [PRoot-Distro](https://github.com/termux/proot-distro) container, you can use the system images built by this project directly.
> <details>
> <summary>Install and use a prebuilt image</summary>
>
> To install one, run the following commands:
>
> ```sh
> pkg install proot-distro
> proot-distro clear-cache # Clear the cache to ensure the latest image is downloaded
> # Debian 13 with KDE Plasma:
> proot-distro install ghcr.io/lfdevs/debian:trixie-anland-plasma --name debian-anland-plasma
> # Ubuntu 26.04 with KDE Plasma:
> proot-distro install ghcr.io/lfdevs/ubuntu:resolute-anland-plasma --name ubuntu-anland-plasma
> # Debian 13 with Weston:
> proot-distro install ghcr.io/lfdevs/debian:trixie-anland-weston --name debian-anland-weston
> # Ubuntu 26.04 with Weston:
> proot-distro install ghcr.io/lfdevs/ubuntu:resolute-anland-weston --name ubuntu-anland-weston
> # Debian 13 with GNOME:
> proot-distro install ghcr.io/lfdevs/debian:trixie-anland-gnome --name debian-anland-gnome
> # Ubuntu 26.04 with GNOME:
> proot-distro install ghcr.io/lfdevs/ubuntu:resolute-anland-gnome --name ubuntu-anland-gnome
> ```
>
> To use it, run the following commands. This starts KDE Plasma, Weston, or GNOME. Then switch to the “Anland Termux” app on Android. The `ANLAND_WESTON_SCALE` environment variable in the commands sets Weston’s scaling factor; set it to an integer that suits your needs.
>
> ```sh
> # Start the daemon:
> anland > /dev/null 2>&1 &
> # Debian 13 with KDE Plasma:
> proot-distro login debian-anland-plasma --bind $TMPDIR/anland:/tmp/anland -- bash -c "startplasma-anland"
> # Ubuntu 26.04 with KDE Plasma:
> proot-distro login ubuntu-anland-plasma --bind $TMPDIR/anland:/tmp/anland -- bash -c "startplasma-anland"
> # Debian 13 with Weston:
> proot-distro login debian-anland-weston --bind $TMPDIR/anland:/tmp/anland -- bash -c "ANLAND_WESTON_SCALE=2 startweston-anland"
> # Ubuntu 26.04 with Weston:
> proot-distro login ubuntu-anland-weston --bind $TMPDIR/anland:/tmp/anland -- bash -c "ANLAND_WESTON_SCALE=2 startweston-anland"
> # Debian 13 with GNOME:
> proot-distro login debian-anland-gnome --bind $TMPDIR/anland:/tmp/anland -- bash -c "startgnome-anland"
> # Ubuntu 26.04 with GNOME:
> proot-distro login ubuntu-anland-gnome --bind $TMPDIR/anland:/tmp/anland -- bash -c "startgnome-anland"
> ```
>
> </details>

3. In your runtime environment, add the Anland: Termux APT repository and **set its priority** by following this instructions: <https://github.com/lfdevs/anland-termux-package-repository/blob/main/README.md>.

4. After installing KDE Plasma, Weston, or GNOME in your runtime environment, use its package manager to install this project’s XWayland. Then install this project’s KWin (for KDE Plasma), Weston, or Mutter (for GNOME) as needed.

   <details>
   <summary>For Termux Native</summary>

   Install XWayland.

   ```sh
   pkg reinstall xwayland
   ```

   Install KWin.

   ```sh
   pkg reinstall kwin
   ```

   > [!NOTE]
   > KDE Plasma Wayland on Termux Native also requires the modified LayerShellQt package which fixes a crash when right-clicking: <https://github.com/lfdevs/termux-packages/releases/tag/layer-shell-qt_6.8.0%2Breally6.7.5-1>

   Install Weston.

   ```sh
   pkg reinstall weston
   ```

   Install Mutter.

   ```sh
   pkg reinstall mutter
   ```

   > [!NOTE]
   > GNOME has not yet to enter the official Termux package repository. On Termux Native, run `pkg install gnome` to install the core GNOME components that this project maintains, including Mutter.

   </details>

   <details>
   <summary>For Debian 13 containers</summary>

   Install XWayland.

   ```sh
   sudo apt reinstall xwayland
   ```

   Install KWin.

   ```sh
   sudo apt reinstall kwin-common kwin-data kwin-wayland libkwin6
   ```

   Install Weston.

   ```sh
   sudo apt reinstall libweston-14-0 weston
   ```

   Install Mutter.

   ```sh
   sudo apt reinstall gir1.2-mutter-16 libmutter-16-0 mutter-common-bin mutter-common
   ```

   </details>

   <details>
   <summary>For Ubuntu 26.04 containers</summary>

   Install XWayland.

   ```sh
   sudo apt reinstall xwayland
   ```

   Install KWin.

   ```sh
   sudo apt reinstall kwin-common kwin-data kwin-wayland libkwin6
   ```

   Install Weston.

   ```sh
   sudo apt reinstall libweston-14-0 weston
   ```

   Install Mutter.

   ```sh
   sudo apt reinstall gir1.2-mutter-18 libmutter-18-0 mutter-common-bin mutter-common
   ```

   </details>

> [!NOTE]
> To improve desktop stability in Termux Native and PRoot containers, we recommend installing [Termux:API](https://github.com/termux/termux-api).

5. Install the Freedreno (KGSL) driver in your runtime environment.

   On Termux Native, run `pkg install tur-repo && pkg install mfac-mesa mfac-mesa-global`.

   For Linux containers, follow the [Mesa installation instructions](https://github.com/lfdevs/mesa-for-android-container/releases/latest).

6. In Debian 13 or Ubuntu 26.04 containers, we recommend putting the Mesa packages on hold to prevent them from being affected by system updates.

   ```sh
   sudo apt-mark hold libegl-mesa0 libgbm1 libgl1-mesa-dri libglx-mesa0 mesa-libgallium mesa-vulkan-drivers
   ```

   If you later have trouble installing or updating other packages, run `sudo apt-mark unhold <package-name>` to remove the hold.

## Usage

1. Start the daemon in Termux:

   ```sh
   anland > /dev/null 2>&1 &
   ```

2. If your runtime environment is a Linux container, bind-mount Termux’s `$TMPDIR/anland` directory to `/tmp/anland` inside the container.

   For example, add the `--bind $TMPDIR/anland:/tmp/anland` option when logging into a PRoot-Distro container:

   ```sh
   proot-distro login debian --bind $TMPDIR/anland:/tmp/anland
   ```

3. After entering the runtime environment, download and run the following helper scripts.

> [!TIP]
> To ensure that audio services work correctly, make sure PipeWire is installed before running either script. For example, install the `pipewire` package in Termux or the `pipewire-audio`, `pipewire-libcamera` and `libcanberra-pulse` packages in Debian/Ubuntu.

   KDE Plasma: [startplasma-anland.sh](../scripts/startplasma-anland.sh)

   ```sh
   curl -LO https://github.com/lfdevs/anland-termux/raw/refs/heads/main/scripts/startplasma-anland.sh
   chmod +x ./startplasma-anland.sh
   ./startplasma-anland.sh
   ```

   Weston: [startweston-anland.sh](../scripts/startweston-anland.sh)

   ```sh
   curl -LO https://github.com/lfdevs/anland-termux/raw/refs/heads/main/scripts/startweston-anland.sh
   chmod +x ./startweston-anland.sh
   ./startweston-anland.sh
   ```

   GNOME: [startgnome-anland.sh](../scripts/startgnome-anland.sh)

   ```sh
   curl -LO https://github.com/lfdevs/anland-termux/raw/refs/heads/main/scripts/startgnome-anland.sh
   chmod +x ./startgnome-anland.sh
   ./startgnome-anland.sh
   ```

4. Switch to the “Anland Termux” app on Android and enjoy your Wayland desktop.

> [!TIP]
>
> * If the “Anland Termux” app shows “Not connected”, try opening the app and leaving it in the background before running the helper script.
> * If the helper script cannot enter the KDE Plasma desktop or the desktop session is unstable, you can manually start the desktop session with the following commands for your runtime environment. **Pay close attention to the comments in the commands and choose the appropriate options.** These commands currently cannot start the PipeWire audio service; you must also **disable microphone and camera forwarding** in the “Anland Termux” app’s settings.
>
>   <details>
>   <summary>Linux containers</summary>
>
>   ```sh
>   #!/bin/bash
>   sudo chmod -R 777 /tmp/anland
>   killall plasmashell > /dev/null 2>&1; killall kwin_wayland > /dev/null 2>&1; killall startplasma > /dev/null 2>&1;
>   unset DISPLAY
>   export QT_QPA_PLATFORM=wayland XDG_CURRENT_DESKTOP=KDE XDG_SESSION_DESKTOP=KDE
>   export ANLAND_SOCKET=/tmp/anland/display_daemon.sock ANLAND=1
>
>   # For PRoot container:
>   export ANLAND_NO_DRM_DEVICE=1 EGL_PLATFORM=surfaceless
>
>   # For Chroot/LXC container:
>   export ANLAND_DRM_DEVICE=/dev/dri/renderD128
>
>   # Enable optimizations for DMA-BUF synchronization
>   export ANLAND_SKIP_IMPLICIT_SYNC_WAIT=1
>   
>   # Enable Freedreno (KGSL) driver for devices with Adreno GPU
>   export MESA_LOADER_DRIVER_OVERRIDE=kgsl TURNIP_KMD=kgsl GALLIUM_DRIVER=freedreno FD_FORCE_KGSL=1 XWAYLAND_FORCE_KGSL_SURFACELESS=1
>
>   export XDG_RUNTIME_DIR=/run/user/$(id -u)
>   sudo mkdir -p /run/user/$(id -u)
>   sudo chown $(id -un):$(id -gn) /run/user/$(id -u)
>   chmod 700 /run/user/$(id -u)
>   rm -f $XDG_RUNTIME_DIR/wayland-* > /dev/null 2>&1
>   sudo mkdir -p /tmp/.X11-unix
>   sudo chmod 1777 /tmp/.X11-unix
>   dbus-run-session startplasma-wayland > /dev/null 2>&1
>
>   # If startplasma-wayland cannot enter the desktop normally (especially on devices without Adreno GPU), you can use plasmashell
>   dbus-run-session -- bash -lc '
>       kwin_wayland plasmashell > /dev/null 2>&1 &
>       sleep 2
>       konsole > /dev/null 2>&1
>       wait
>   '
>   ```
>
>   </details>
>
>   <details>
>   <summary>Termux Native</summary>
>
>   ```sh
>   #!/data/data/com.termux/files/usr/bin/bash
>   mkdir -p $TMPDIR/run
>   chown -R $(id -un):$(id -gn) $TMPDIR/run
>   chmod -R 700 $TMPDIR/run
>   mkdir -p $TMPDIR/.X11-unix
>   chmod 1777 $TMPDIR/.X11-unix
>   killall anland > /dev/null 2>&1
>   anland > /dev/null 2>&1 &
>   killall plasmashell > /dev/null 2>&1; killall kwin_wayland > /dev/null 2>&1; killall startplasma > /dev/null 2>&1;
>   unset DISPLAY
>   unset PULSE_SERVER
>   export XDG_RUNTIME_DIR=$TMPDIR/run
>   export QT_QPA_PLATFORM=wayland XDG_CURRENT_DESKTOP=KDE XDG_SESSION_DESKTOP=KDE
>   export ANLAND_SOCKET=$TMPDIR/anland/display_daemon.sock ANLAND=1 ANLAND_NO_DRM_DEVICE=1 EGL_PLATFORM=surfaceless
>
>   # Enable optimizations for DMA-BUF synchronization
>   export ANLAND_SKIP_IMPLICIT_SYNC_WAIT=1
>   
>   # Enable Freedreno (KGSL) driver for devices with Adreno GPU
>   export MESA_LOADER_DRIVER_OVERRIDE=kgsl TURNIP_KMD=kgsl GALLIUM_DRIVER=freedreno FD_FORCE_KGSL=1 XWAYLAND_FORCE_KGSL_SURFACELESS=1
>
>   rm -f $XDG_RUNTIME_DIR/wayland-* > /dev/null 2>&1
>   dbus-run-session startplasma-wayland > /dev/null 2>&1
>   ```
>
>   </details>
>

# Anland：Termux 用户指南

[English](user-guide.md) | **中文**

---

本文将逐步介绍 [Anland: Termux](https://github.com/lfdevs/anland-termux) 的安装和使用方法。

## 前提

Anland: Termux 提供两种显示 APK，请按已安装的 Termux App 来源选择：

| Termux 来源 | 显示 APK | 传输方式 |
| --- | --- | --- |
| [GitHub 官方 Releases](https://github.com/termux/termux-app/releases) | `AnlandTermux-<version>.apk` | Shared UID 和直接 Unix socket 连接 |
| [F-Droid](https://f-droid.org/packages/com.termux/) 或 ZeroTermux 等变体 | `AnlandTermux-<version>-compatible.apk` | Termux 侧 socket 和 Binder fd 传递 |

两种 APK 使用相同的 application ID 和 versionCode，不能同时安装。切换传输版本前请先卸载旧的 Anland Termux APK。

```sh
# 在 Termux 运行这条命令；输出为 F_DROID 时请选择 compatible APK。
echo $TERMUX_APP__APK_RELEASE
```

## 安装

1. 在[最新的 Release](https://github.com/lfdevs/anland-termux/releases/latest) 下载并安装显示应用：GitHub Termux 使用 `AnlandTermux-*.apk`，F-Droid Termux 使用 `AnlandTermux-*-compatible.apk`。安装完成后，可以**长按应用图标**，进入设置界面，按照你的偏好调整各项设置。

2. 在 Termux 安装守护程序。

   ```sh
   pkg install tur-repo && pkg install anland
   ```

> [!TIP]
> 如果你接下来打算在 [PRoot-Distro](https://github.com/termux/proot-distro) 容器中使用 Anland，则可以直接使用本项目构建的系统镜像。
> <details>
> <summary>预构建镜像的安装和使用方法</summary>
>
> 安装方法如下：
>
> ```sh
> pkg install proot-distro
> proot-distro clear-cache # 清除缓存以保证拉取最新镜像
> # 使用 Debian 13 的 KDE Plasma：
> proot-distro install ghcr.io/lfdevs/debian:trixie-anland-plasma --name debian-anland-plasma
> # 使用 Ubuntu 26.04 的 KDE Plasma：
> proot-distro install ghcr.io/lfdevs/ubuntu:resolute-anland-plasma --name ubuntu-anland-plasma
> # 使用 Debian 13 的 Weston：
> proot-distro install ghcr.io/lfdevs/debian:trixie-anland-weston --name debian-anland-weston
> # 使用 Ubuntu 26.04 的 Weston：
> proot-distro install ghcr.io/lfdevs/ubuntu:resolute-anland-weston --name ubuntu-anland-weston
> # 使用 Debian 13 的 GNOME：
> proot-distro install ghcr.io/lfdevs/debian:trixie-anland-gnome --name debian-anland-gnome
> # 使用 Ubuntu 26.04 的 GNOME：
> proot-distro install ghcr.io/lfdevs/ubuntu:resolute-anland-gnome --name ubuntu-anland-gnome
> ```
>
> 使用方法如下。它将会启动 KDE Plasma、Weston 或 GNOME，然后请切换到 Android 的“Anland Termux”应用。命令中的环境变量 `ANLAND_WESTON_SCALE` 为 Weston 的缩放倍数，请根据实际需要设置为整数。
>
> ```sh
> # 启动守护程序：
> anland > /dev/null 2>&1 &
> # 使用 Debian 13 的 KDE Plasma：
> proot-distro login debian-anland-plasma --bind $TMPDIR/anland:/tmp/anland -- bash -c "startplasma-anland"
> # 使用 Ubuntu 26.04 的 KDE Plasma：
> proot-distro login ubuntu-anland-plasma --bind $TMPDIR/anland:/tmp/anland -- bash -c "startplasma-anland"
> # 使用 Debian 13 的 Weston：
> proot-distro login debian-anland-weston --bind $TMPDIR/anland:/tmp/anland -- bash -c "ANLAND_WESTON_SCALE=2 startweston-anland"
> # 使用 Ubuntu 26.04 的 Weston：
> proot-distro login ubuntu-anland-weston --bind $TMPDIR/anland:/tmp/anland -- bash -c "ANLAND_WESTON_SCALE=2 startweston-anland"
> # 使用 Debian 13 的 GNOME：
> proot-distro login debian-anland-gnome --bind $TMPDIR/anland:/tmp/anland -- bash -c "startgnome-anland"
> # 使用 Ubuntu 26.04 的 GNOME：
> proot-distro login ubuntu-anland-gnome --bind $TMPDIR/anland:/tmp/anland -- bash -c "startgnome-anland"
> ```
>
> </details>

3. 在实际运行环境中按照该文档的说明添加 Anland: Termux 的 APT 软件包仓库并**设置优先级**：<https://github.com/lfdevs/anland-termux-package-repository/blob/main/README.md>

4. 在实际运行环境中完成 KDE Plasma、Weston 或 GNOME 的安装后，使用软件包管理器安装本项目的 XWayland，然后根据你的需要安装本项目的 KWin（对应 KDE Plasma）、Weston 或 Mutter（对应 GNOME）。

   <details>
   <summary>对于 Termux Native</summary>

   安装 XWayland：

   ```sh
   pkg reinstall xwayland
   ```

   安装 KWin：

   ```sh
   pkg reinstall kwin
   ```

   > [!NOTE]
   > 在 Termux Native 中运行 KDE Plasma Wayland，还需额外安装修改版的 LayerShellQt（修复了鼠标右键导致崩溃的问题）：<https://github.com/lfdevs/termux-packages/releases/tag/layer-shell-qt_6.8.0%2Breally6.7.5-1>

   安装 Weston：

   ```sh
   pkg reinstall weston
   ```

   安装 Mutter：

   ```sh
   pkg reinstall mutter
   ```

   > [!NOTE]
   > 因为目前 GNOME 还没有合并到 Termux 官方软件包仓库，所以在 Termux Native 中运行命令 `pkg install gnome` 可直接安装本项目维护的 GNOME 基础组件（包括 Mutter）。

   </details>

   <details>
   <summary>对于 Debian 13 容器</summary>

   安装 XWayland：

   ```sh
   sudo apt reinstall xwayland
   ```

   安装 KWin：

   ```sh
   sudo apt reinstall kwin-common kwin-data kwin-wayland libkwin6
   ```

   安装 Weston：

   ```sh
   sudo apt reinstall libweston-14-0 weston
   ```

   安装 Mutter：

   ```sh
   sudo apt reinstall gir1.2-mutter-16 libmutter-16-0 mutter-common-bin mutter-common
   ```

   </details>

   <details>
   <summary>对于 Ubuntu 26.04 容器</summary>

   安装 XWayland：

   ```sh
   sudo apt reinstall xwayland
   ```

   安装 KWin：

   ```sh
   sudo apt reinstall kwin-common kwin-data kwin-wayland libkwin6
   ```

   安装 Weston：

   ```sh
   sudo apt reinstall libweston-14-0 weston
   ```

   安装 Mutter：

   ```sh
   sudo apt reinstall gir1.2-mutter-18 libmutter-18-0 mutter-common-bin mutter-common
   ```

   </details>

> [!NOTE]
> 建议额外安装 [Termux API](https://github.com/termux/termux-api)，它将提高在 Termux Native 和 PRoot 容器中运行桌面的稳定性。

5. 在实际运行环境中安装 Freedreno (KGSL) 驱动。

   对于 Termux Native：`pkg install tur-repo && pkg install mfac-mesa mfac-mesa-global`

   对于 Linux 容器，请按照该页面的说明进行安装：<https://github.com/lfdevs/mesa-for-android-container/releases/latest>

6. 如果是 Debian 13 或 Ubuntu 26.04 容器，建议锁定 Mesa 软件包的版本，避免其受到更新的影响。

   ```sh
   sudo apt-mark hold libegl-mesa0 libgbm1 libgl1-mesa-dri libglx-mesa0 mesa-libgallium mesa-vulkan-drivers
   ```

   如果后续遇到安装或更新其他软件包失败的问题，可以执行 `sudo apt-mark unhold <包名>` 命令以解除版本锁定。

## 使用

1. 在 Termux 启动守护程序：

   ```sh
   anland > /dev/null 2>&1 &
   ```

2. 如果实际运行环境是 Linux 容器的话，需要将 Termux 的 `$TMPDIR/anland` 目录绑定挂载到容器内部的 `/tmp/anland`。

   比如 PRoot-Distro 容器在登录时需添加 `--bind $TMPDIR/anland:/tmp/anland` 选项：

   ```sh
   proot-distro login debian --bind $TMPDIR/anland:/tmp/anland
   ```

3. 进入实际运行环境后，下载并运行以下一键脚本。

> [!TIP]
> 为了使音频服务正常运行，执行脚本前请先确认 PipeWire 已安装。如 Termux 中的 `pipewire` 包，Debian/Ubuntu 中的 `pipewire-audio`、`pipewire-libcamera` 和 `libcanberra-pulse` 包。

   KDE Plasma：[startplasma-anland.sh](../scripts/startplasma-anland.sh)

   ```sh
   curl -LO https://github.com/lfdevs/anland-termux/raw/refs/heads/main/scripts/startplasma-anland.sh
   chmod +x ./startplasma-anland.sh
   ./startplasma-anland.sh
   ```

   Weston：[startweston-anland.sh](../scripts/startweston-anland.sh)

   ```sh
   curl -LO https://github.com/lfdevs/anland-termux/raw/refs/heads/main/scripts/startweston-anland.sh
   chmod +x ./startweston-anland.sh
   ./startweston-anland.sh
   ```

   GNOME：[startgnome-anland.sh](../scripts/startgnome-anland.sh)

   ```sh
   curl -LO https://github.com/lfdevs/anland-termux/raw/refs/heads/main/scripts/startgnome-anland.sh
   chmod +x ./startgnome-anland.sh
   ./startgnome-anland.sh
   ```

4. 切换到 Android 的“Anland Termux”应用，开始享受 Wayland 桌面。

> [!TIP]
>
> * 如果“Anland Termux”应用提示“未连接”，可以尝试先打开“Anland Termux”应用并将其放在后台，然后再运行一键脚本。
> * 如果使用一键脚本无法进入 KDE Plasma 桌面或者桌面会话容易崩溃的话，则可以根据实际运行环境使用以下的命令手动启动桌面会话。**请留意命令中的注释，根据实际情况进行选择。** 目前以下命令的限制是无法启动 PipeWire 音频服务，还需要在“Anland Termux”应用的设置里**关闭麦克风和摄像头的转发** 。
>
>   <details>
>   <summary>Linux 容器</summary>
>
>   ```sh
>   #!/bin/bash
>   sudo chmod -R 777 /tmp/anland
>   killall plasmashell > /dev/null 2>&1; killall kwin_wayland > /dev/null 2>&1; killall startplasma > /dev/null 2>&1;
>   unset DISPLAY
>   export QT_QPA_PLATFORM=wayland XDG_CURRENT_DESKTOP=KDE XDG_SESSION_DESKTOP=KDE
>   export ANLAND_SOCKET=/tmp/anland/display_daemon.sock ANLAND=1
>   
>   # 对于 PRoot 容器：
>   export ANLAND_NO_DRM_DEVICE=1 EGL_PLATFORM=surfaceless
>   
>   # 对于 Chroot/LXC 容器：
>   export ANLAND_DRM_DEVICE=/dev/dri/renderD128
>   
>   # 开启 DMA-BUF 同步优化
>   export ANLAND_SKIP_IMPLICIT_SYNC_WAIT=1
>   
>   # 为搭载 Adreno GPU 的设备启用 Freedreno (KGSL) 驱动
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
>   # 如果 startplasma-wayland 不能正常进入桌面（尤其在不是 Adreno GPU 的设备上），则可以尝试 plasmashell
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
>   <summary>Termux 原生环境</summary>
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
>   # 开启 DMA-BUF 同步优化
>   export ANLAND_SKIP_IMPLICIT_SYNC_WAIT=1
>   
>   # 为搭载 Adreno GPU 的设备启用 Freedreno (KGSL) 驱动
>   export MESA_LOADER_DRIVER_OVERRIDE=kgsl TURNIP_KMD=kgsl GALLIUM_DRIVER=freedreno FD_FORCE_KGSL=1 XWAYLAND_FORCE_KGSL_SURFACELESS=1
>   
>   rm -f $XDG_RUNTIME_DIR/wayland-* > /dev/null 2>&1
>   dbus-run-session startplasma-wayland > /dev/null 2>&1
>   ```
>
>   </details>
>

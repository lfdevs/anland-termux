# Anland: Termux 开发者文档

[English](developer-guide.md) | **中文**

---

## 项目形态

本项目基于 Anland，将 Android 显示端、Termux 守护程序以及容器中的 Wayland 合成器连接起来。主要目录如下：

- `app/`：Android 显示应用。
  - Java 层负责 Activity、设置、输入、剪贴板、相机和音频等交互。
  - `app/src/main/jni/` 包含 Surface、dma-buf、Unix Socket 及 JNI 桥接等原生代码。
  - 包名为 `com.anland.termux`，应用名称为 `Anland Termux`。
  - `standard` flavor 使用共享 UID `com.termux`，并通过 `app/testkey_untrusted.jks` 与 Termux GitHub 版本兼容签名。
  - `compatible` flavor 不使用 `sharedUserId`，但保持相同的 application ID、versionCode 和签名密钥，并在 versionName 后添加 `-compatible`。
- `termux/anland/`：Termux 侧的 `anland` 守护程序，在 Android 显示端与 Wayland 生产端之间中继控制消息和文件描述符。默认套接字为 `$TMPDIR/anland/display_daemon.sock`；`TMPDIR` 未设置时回退到 `/data/data/com.termux/files/usr/tmp/anland/display_daemon.sock`。
- `termux/anland/AnlandBridge.java`：Termux 软件包内的 bridge 入口。它检测已安装的 APK，并在需要时启动 `CompatibleBridge`。
- `packages/anland/`：Termux Packages 配方草稿，用于将守护程序构建为 Termux 软件包。
- `scripts/`：Termux 原生环境及 PRoot、Chroot、LXC 容器中的 KDE Plasma、GNOME 和 Weston 一键启动脚本。
- `images/` 包含 Debian 13 和 Ubuntu 26.04 的 ARM64 PRoot 镜像定义及共用的软件包安装脚本。
- `tools/`：Android 应用和 Termux 守护程序的本地构建入口。
- `.github/workflows/`：APK、Debian 软件包及容器镜像的 GitHub Actions 工作流。
- `docs/`：中英文用户文档和开发者文档；中文文件使用 `_zh.md` 后缀。
- `out/`：本地构建脚本生成的 APK 和守护程序输出目录，不应提交到 Git。

## 传输方式

### Standard 传输方式

Standard APK 依赖 Android 的 shared UID 机制，适用于 GitHub 发布的 Termux：

1. `standard` flavor 的 manifest 声明 `android:sharedUserId="com.termux"`，并使用 `app/testkey_untrusted.jks` 签名。安装时，Android 会校验它与已安装 Termux 的签名是否匹配；匹配后，两个应用使用同一个 Linux UID。
2. `anland` 守护程序以 Termux UID 在 `display_daemon.sock` 上监听。由于 Standard APK 也以该 UID 运行，显示端可访问这个 Unix socket，不需要跨 UID 的 socket 权限，也不需要额外的 bridge 进程。
3. `MainActivity` 配置默认或用户设置的 socket 路径后，native consumer 在非 compatible 模式下调用 `connect_to_deamon()`；该函数通过 `connect_unix()` 直接连接守护程序。此路径不经过 Binder。
4. 建立控制连接后，native display context 发送 consumer hello 及其显示侧文件描述符。守护程序将该连接登记为 consumer，并在 Wayland producer 连接后中继 screen 信息和所需的文件描述符。

这种方式依赖 Termux 与 Standard APK 的签名匹配。F-Droid 版 Termux 及其他使用不同签名密钥的变体无法满足该条件，Android 会拒绝安装或更新 Standard APK；这些环境应使用 Compatible APK。两种变体都使用 `anland` 命令。

### Compatible 传输方式

Compatible APK 参照 Termux:X11 的独立版传输方式，不需要 F-Droid 的签名密钥：

1. 开始监听后，`anland` 将解析出的 socket 路径传给子进程。子进程用 `/system/bin/app_process` 从 Termux 软件包中的 `anland-bridge.jar` 启动 `com.anland.termux.AnlandBridge`，不执行已安装 APK 中的代码。
2. 入口检查已安装应用是否声明 shared UID。Standard APK 或未找到 APK 时，子进程退出，守护程序继续监听；Compatible APK 则会启动 `CompatibleBridge`，向指定包广播 `ICompatibleBridge` Binder。
3. `MainActivity` 在 Surface 就绪后才调用 `getConnection()`。bridge 此时以 Termux UID 连接守护程序并返回重复的 socket fd；`Native.nativeSetCompatibleFd()` 将其交给 `connect_to_deamon_with_fd()`。不能提前连接，因为守护程序会同步等待 consumer hello。
4. native display context 在整个生命周期内持有该 fd。现有 fallback 协议仍可在同一控制连接上重新传递 data/fence/audio fd，无需更改 producer。bridge 继续广播 Binder，以便重建后的 Activity 再次连接。

守护程序管理 bridge 子进程的退出。`anland --daemon-only` 跳过 bridge，便于排障；`anland PATH` 和 `anland --socket PATH` 仍可指定路径。使用 Standard APK 和自定义路径时，也要在 App 设置中配置相同路径。在 PRoot 容器内仍需通过 `--shared-tmp` 共享 socket 目录。

APK 内保留 `CompatibleBridge.main()` 和对应的 R8 keep 规则，供旧版 Termux 软件包调用。新软件包内的 bridge 从相同的 Java 和 AIDL 源文件构建，不需要从 APK 加载入口。

## 调试

调试变量应在启动脚本前设置。下列示例既可用于 Termux 原生环境，也可在容器中使用；PRoot-Distro 必须通过 `--shared-tmp` 进入，Chroot 或 LXC 则应确保容器与 Termux 共享 Anland Socket 所在目录。

### 一键启动脚本

#### KDE Plasma

脚本：`scripts/startplasma-anland.sh`

- `ANLAND_PLASMA_DEBUG=1`：取消 `startplasma-wayland`、KWin 和 Plasma 会话的标准输出及标准错误重定向，使启动日志直接显示在当前终端。默认值为 `0`。该变量本身不会修改 Qt 日志分类；需要更详细的 KWin 日志时，应同时设置 `QT_LOGGING_RULES`。
- `ANLAND_AUDIO_DEBUG=1`：为 PipeWire、`pipewire-pulse` 和 WirePlumber 启用详细日志，分别设置脚本内使用的 `PIPEWIRE_DEBUG` 和 `WIREPLUMBER_DEBUG`。日志保存在 Anland Socket 所在目录；默认通常为 Termux 中的 `$TMPDIR/anland/` 或容器中的 `/tmp/anland/`。
- `ANLAND_SKIP_IMPLICIT_SYNC_WAIT=1` 允许带补丁的 KWin 跳过额外的 dma-buf 隐式同步等待。启动脚本会保留显式设置的值，Mali kbase 会话默认使用 `0`，其他会话默认使用 `1`。

例如，同时显示 Plasma、KWin 和音频服务的调试输出：

```sh
ANLAND_PLASMA_DEBUG=1 \
ANLAND_AUDIO_DEBUG=1 \
QT_LOGGING_RULES='kwin*.debug=true' \
scripts/startplasma-anland.sh
```

#### Weston

脚本：`scripts/startweston-anland.sh`

- `ANLAND_WESTON_DEBUG=1`：向 Weston 添加 `--debug`，启用 `weston_debug_v1` 调试协议和 Weston 截图接口。它不会自动订阅更多日志分类。
- `ANLAND_AUDIO_DEBUG=1`：为 PipeWire、`pipewire-pulse` 和 WirePlumber 启用详细日志。
- `ANLAND_LOG_DIR=<目录>`：指定音频服务日志目录；默认是 `$XDG_RUNTIME_DIR/anland-logs`。

例如：

```sh
ANLAND_WESTON_DEBUG=1 \
ANLAND_AUDIO_DEBUG=1 \
ANLAND_LOG_DIR=/tmp/anland-logs \
scripts/startweston-anland.sh
```

> [!WARNING]
> Weston 的 `--debug` 会允许客户端读取调试信息和截取输出内容，也可能被恶意客户端用于阻塞合成器。只应在可信的本地调试会话中启用，调试结束后应关闭。

#### GNOME

脚本：`scripts/startgnome-anland.sh`

- `ANLAND_GNOME_DEBUG=1`：将 GNOME Shell、`gnome-session`、`gnome-session-service` 和 Termux XSettings 日志输出到当前终端，而不是重定向到文件。默认值为 `0`。
- `ANLAND_AUDIO_DEBUG=1`：为 PipeWire、`pipewire-pulse` 和 WirePlumber 启用详细日志。
- `ANLAND_GNOME_XWAYLAND=0`：禁用 XWayland；默认值为 `1`，可用于只运行 Wayland 的 GNOME 会话。
- `GNOME_WAYLAND_DISPLAY=<Socket 名称>`：修改 Wayland Socket 名称，默认值为 `wayland-anland`。
- `ANLAND_SOCKET=<路径>`：覆盖 Anland 显示守护程序的 Socket 路径。
- `ANLAND_LOG_DIR=<目录>`：修改 GNOME 会话、XSettings、D-Bus 和音频日志目录，默认值为 `$XDG_RUNTIME_DIR/anland-logs`。

该脚本通过 `dbus-run-session` 启动 GNOME，准备 Anland GNOME 会话定义；当容器系统 D-Bus 不可用时启动私有兼容系统总线；当用户 systemd 管理器不可用时回退到独立的 GNOME 会话服务。在 Termux 原生会话中，脚本会等待 Mutter 发布 XWayland 环境后再启动 XSettings 服务，使 X11 应用获得正确的缩放信息。

例如，在终端中直接查看 GNOME 会话和音频日志：

```sh
ANLAND_GNOME_DEBUG=1 \
ANLAND_AUDIO_DEBUG=1 \
ANLAND_LOG_DIR=/tmp/anland-gnome-logs \
scripts/startgnome-anland.sh
```

### KWin

KWin 使用 Qt 日志分类。使用一键脚本时必须同时设置 `ANLAND_PLASMA_DEBUG=1`，否则启动脚本会丢弃 KWin 的标准输出和标准错误。

- `QT_LOGGING_RULES='kwin*.debug=true'`：启用所有以 `kwin` 开头的调试分类，日志量较大。
- `QT_LOGGING_RULES='kwin_core.debug=true;kwin_backend_anland.debug=true;kwin_scene_opengl.debug=true'`：只启用核心、Anland 后端和 OpenGL 场景日志，适合本项目的大多数显示问题。
- `KWIN_GL_DEBUG=1`：在驱动支持 OpenGL 调试输出时，允许 KWin 接收全部 OpenGL 调试消息；通常与 `kwin_scene_opengl.debug=true` 配合使用。
- `KWIN_XWAYLAND_DEBUG=1`：为 KWin 启动的 XWayland 设置 `WAYLAND_DEBUG=1`，输出 XWayland 与 KWin 之间的 Wayland 协议通信。
- `WAYLAND_DEBUG=1 <Wayland 客户端>`：只跟踪指定客户端的 Wayland 协议通信，通常比为整个桌面启用协议日志更容易分析。

针对 Anland 后端和 OpenGL 初始化的常用组合：

```sh
ANLAND_PLASMA_DEBUG=1 \
KWIN_GL_DEBUG=1 \
QT_LOGGING_RULES='kwin_core.debug=true;kwin_backend_anland.debug=true;kwin_scene_opengl.debug=true' \
scripts/startplasma-anland.sh 2>&1 | tee kwin-anland.log
```

### Mutter

Mutter 是 GNOME 会话中的合成器，由 `gnome-shell` 启动。GNOME 一键脚本会向 GNOME Shell 传递 Anland 专用的 `--anland`、`--anland-socket` 和 `--wayland-display` 参数，使 Mutter 使用 Anland 后端。调试时应设置 `ANLAND_GNOME_DEBUG=1`，否则 GNOME Shell 和 Mutter 输出会被重定向到日志文件。

- `MUTTER_DEBUG=<主题列表>`：启用 Mutter 调试主题。常用主题包括 `backend`、`render`、`wayland`、`input`、`kms`、`screen-cast`、`remote-desktop`、`x11` 和 `startup`，多个主题以逗号分隔。
- `MUTTER_DEBUG_PAINT=<主题列表>`：启用绘制诊断，例如 `opaque-region`、`disable-direct-scanout` 和 `sync-cursor-primary`。
- `MUTTER_VERBOSE=1`：在构建启用了 verbose mode 时启用详细的 Mutter 日志。
- `COGL_DEBUG=show-source,performance`：启用 Cogl 图形诊断，包括 Shader 源码和性能输出；应只启用定位问题所需的主题。
- `G_DEBUG=fatal-warnings,fatal-criticals`：让 GLib warning 和 critical 消息终止进程，适合附加 GDB，但可能直接终止桌面会话。

GNOME Shell 还内置 Looking Glass。按 `Alt+F2`，输入 `lg` 后，可以查看 Mutter 状态、在运行时启用调试主题、显示 damage 或执行 GNOME Shell JavaScript。对于小范围的合成器或 Shell 问题，通常无需重启整个会话。

例如，查看 Anland 后端、渲染和 Wayland 初始化日志：

```sh
ANLAND_GNOME_DEBUG=1 \
MUTTER_DEBUG=backend,render,wayland \
scripts/startgnome-anland.sh 2>&1 | tee mutter-anland.log
```

### Weston

`startweston-anland.sh` 会将额外命令行参数原样传给 Weston，因此除了 `ANLAND_WESTON_DEBUG=1` 外，还可以使用 Weston 自带的日志选项：

- `--log=<文件>`：将 Weston 日志追加到指定文件。
- `--logger-scopes=<分类列表>`：将指定分类直接写入日志。常用分类包括通用的 `log`、Wayland 协议通信 `proto` 和延迟分析 `timeline`；实际可用分类取决于 Weston 版本和已加载的后端。
- `--flight-rec-scopes=<分类列表>`：将指定分类写入环形缓冲区，适合保留崩溃前的近期信息。
- `--wait-for-debugger`：启动后暂停 Weston，便于附加 GDB；附加后发送 `SIGCONT` 继续运行。

例如，将通用日志和协议通信写入文件：

```sh
scripts/startweston-anland.sh \
    --log=/tmp/weston.log \
    --logger-scopes=log,proto
```

`proto` 日志可能包含窗口标题、输入及客户端交互等信息，分享日志前应检查并清理敏感内容。

### Mesa

Mesa 的调试变量会被 KWin、Weston、XWayland 及其启动的应用继承，可与两个一键脚本组合使用：

- `MESA_DEBUG=1`：启用 Mesa 错误信息。
- `MESA_LOG_LEVEL=debug`：允许输出 debug 级别日志。
- `EGL_LOG_LEVEL=debug`：启用 EGL 加载、配置和上下文相关的详细日志。
- `LIBGL_DEBUG=verbose`：输出 LibGL/GLX 驱动加载信息，适合排查 XWayland 下的 OpenGL 应用。
- `MESA_LOG_FILE_AUTO=1`：在 `/tmp/` 中为各进程创建独立的 `mesa_<进程名>_<PID>_*.log`，避免多个桌面进程共用一个日志文件。
- `TU_DEBUG=startup`：输出 Turnip Vulkan 驱动的启动和设备初始化信息。
- `FD_MESA_DEBUG=msgs,perf`：输出 Freedreno Gallium 驱动消息及性能警告。

例如，记录 Plasma/KWin 启动期间的 Mesa 和 EGL 日志：

```sh
ANLAND_PLASMA_DEBUG=1 \
MESA_DEBUG=1 \
MESA_LOG_LEVEL=debug \
EGL_LOG_LEVEL=debug \
MESA_LOG_FILE_AUTO=1 \
scripts/startplasma-anland.sh
```

排查高通 GPU 卡死或渲染错误时，还可按现象单独尝试 `TU_DEBUG=flushall`、`TU_DEBUG=syncdraw`、`FD_MESA_DEBUG=flush` 等选项。这些选项会强制同步、刷新缓存或改变渲染路径，可能显著降低性能并掩盖时序问题，因此不应作为正常启动配置，也不应一次启用大量选项。

> [!NOTE]
> 启动脚本会根据 `/dev/kgsl-3d0` 和 `/dev/dri/renderD128` 自动选择图形路径，并会清除继承的 `MESA_LOADER_DRIVER_OVERRIDE`、`TURNIP_KMD`、`GALLIUM_DRIVER` 等驱动选择变量。调试时如果需要强制选择图形路径，请先确认实际运行环境中的设备节点和驱动能力。

容器中有可写的 `/dev/mali0` 且没有 KGSL 或 DRM 渲染设备时，Plasma 启动脚本启用 Zink 并选择 PanVK ICD。请使用支持 Wayland Kopper 自动回退和 DRI3 非 DRM 设备的 Mesa 构建。Wayland EGL 无法打开合成器的 DRM 设备时会尝试 Kopper。XWayland 为 DRI3 打开 `/dev/mali0`，使用 Kopper 的 X11 EGL 会交由 Vulkan 选择 GPU。KWin 和 XWayland 使用无窗口 EGL，KWin 无法导出原生栅栏时会等待 GPU 完成，再把帧交给 Android。

运行 `qdbus6 org.kde.KWin /KWin supportInformation` 可检查合成器的 OpenGL 渲染器。检查 Plasma Shell 的 Qt Quick 渲染器时，启动会话前设置 `QSG_INFO=1`，并在渲染器日志中查找 `Mali-G78`。

## 构建

### Android 显示应用

环境要求：

```text
Android Gradle Plugin 9.4.0
Gradle 9.7.1
Android NDK 29.0.14206865
minSdk 28
compileSdk 37
compileSdkMinor 2
targetSdk 28 (standard), 37 (compatible)
```

Standard APK 的目标 SDK 为 28，使其与 Termux 共享 `com.termux` 进程时采用相同的兼容性行为。Compatible APK 使用独立进程，目标 SDK 保持为 37。

构建脚本：

```sh
tools/build-app.sh
```

该脚本构建 `standardDebug` flavor。compatible flavor 使用：

```sh
tools/build-compatible-app.sh
```

构建产物：

```text
out/AnlandTermux-<version>.apk
out/AnlandTermux-<version>-compatible.apk
```

两个 flavor 都使用 `app/testkey_untrusted.jks`，并保持相同的 `versionCode`；compatible flavor 的 `-compatible` versionName 后缀由 Gradle 添加。

### Anland 守护程序

构建脚本：

```sh
tools/build-termux-anland.sh
```

该脚本在 Termux 中使用本机编译器，在 Linux 主机上使用 Android NDK。构建 bridge 还需要 JDK、`aidl`、`d8` 和 Android 平台的 `android.jar`。可通过 `ANDROID_HOME` 指定 SDK，也可用 `JAVAC`、`AIDL`、`D8` 和 `ANDROID_JAR` 单独指定工具或文件。

```text
out/anland
out/anland-bridge.jar
```

手动复制时，将两个产物放在同一目录，并保持 JAR 为只读。`make -C termux/anland install` 和软件包配方分别将它们安装到 `$PREFIX/bin/anland` 和 `$PREFIX/libexec/anland/anland-bridge.jar`；不再安装 `anland-compatible` 命令。

Termux 软件包的配方草稿位于：

```text
packages/anland/build.sh
```

关联的 Pull request：https://github.com/lfdevs/termux-packages/pull/11

### XWayland

- 仓库：https://github.com/lfdevs/xwayland
- Debian 分支：`debian-unstable`
- Ubuntu 分支：`ubuntu/resolute`

在对应发行版的 Linux 容器内检出相应分支后，使用 `gbp` 构建 Debian 软件包：

```sh
sudo apt update
sudo apt build-dep -y xwayland
sudo apt install -y git ccache build-essential devscripts fakeroot quilt git-buildpackage pristine-tar
origtargz
gbp buildpackage -uc -us -jauto --git-ignore-branch --git-no-pristine-tar
```

Termux 软件包关联的 Pull request：https://github.com/lfdevs/termux-packages/pull/13

### KWin

- 仓库：https://github.com/lfdevs/kwin
- Debian 分支：`debian-unstable`
- Ubuntu 分支：`ubuntu/resolute`

在对应发行版的 Linux 容器内检出相应分支后，使用 `gbp` 构建 Debian 软件包：

```sh
sudo apt update
sudo apt build-dep -y kwin
sudo apt install -y git ccache build-essential devscripts fakeroot quilt git-buildpackage pristine-tar
origtargz
gbp buildpackage -uc -us -jauto --git-ignore-branch --git-no-pristine-tar
```

Termux 软件包关联的 Pull request：https://github.com/lfdevs/termux-packages/pull/12

### Weston

- 仓库：https://github.com/lfdevs/weston
- Debian 分支：`debian-unstable`
- Ubuntu 分支：`ubuntu/resolute`

在对应发行版的 Linux 容器内检出相应分支后，使用 `gbp` 构建 Debian 软件包：

```sh
sudo apt update
sudo apt build-dep -y weston
sudo apt install -y git ccache build-essential devscripts fakeroot quilt git-buildpackage pristine-tar
origtargz
gbp buildpackage -uc -us -jauto --git-ignore-branch --git-no-pristine-tar
```

Termux 软件包关联的 Pull request：https://github.com/lfdevs/termux-packages/pull/14

### Mutter

- 仓库：https://github.com/lfdevs/mutter
- Debian 分支：`debian/trixie`
- Ubuntu 分支：`ubuntu/resolute-updates`

在对应发行版的 Linux 容器内检出相应分支后，使用 `gbp buildpackage` 构建 Debian 软件包：

```sh
sudo apt update
sudo apt build-dep -y mutter
sudo apt install -y git ccache build-essential devscripts fakeroot quilt git-buildpackage pristine-tar
origtargz
gbp buildpackage -uc -us -jauto --git-ignore-branch --git-no-pristine-tar
```

Termux 软件包关联的 Pull request：https://github.com/lfdevs/termux-packages/pull/21

### Mesa

- 仓库：https://github.com/lfdevs/mesa-for-android-container
- 分支：`dev/adreno-main`

构建方法请参考该项目的开发文档。该分支包含供 Android 容器使用的 Freedreno 和 Turnip 修改，生成的归档包会作为构建 Debian 13 和 Ubuntu 26.04 容器镜像时的输入。

Termux 软件包关联的 Pull requests：https://github.com/lfdevs/termux-packages/pull/25

## GitHub Actions

仓库在 [`.github/workflows/`](../.github/workflows/) 中提供 8 条工作流。软件包和容器镜像均面向 ARM64；工作流生成的软件包、APK、校验和或容器镜像用于发布和后续集成验证，不能替代 Android 实机上的显示、输入、音频等运行时测试。

> [!NOTE]
> 软件包构建工作流的 `tag`（下文写作 TAG）会直接传给 `git clone -b`，工作流不会自动检查该 TAG 是否属于所选发行版，也不会在切换发行版时自动替换输入框中的默认 TAG。
>
> **TAG 必须与 `distribution` 选择的 Linux 发行版相对应：**
>
> - 选择 `Debian 13`（trixie）时，XWayland、KWin 和 Weston 应使用从 `debian-unstable` 分支创建的 TAG。
> - 选择 `Ubuntu 26.04`（resolute）时，应使用从 `ubuntu/resolute` 分支创建的 TAG。
> - 对于 Mutter，Debian 13 应使用从 `debian/trixie` 创建的 TAG，Ubuntu 26.04 应使用从 `ubuntu/resolute-updates` 创建的 TAG。
> - TAG 不匹配时，可能在错误发行版的构建依赖中编译另一发行版的软件包，导致构建失败，或生成不能用于目标镜像的软件包。
> - 工作流中显示的 TAG 默认值只是便于填写的示例。触发构建前应到对应源码仓库确认实际需要构建的 TAG。

### Build Anland APK

工作流文件：[`build-anland-apk.yml`](../.github/workflows/build-anland-apk.yml)

用于构建 Android APK、计算 SHA-256 校验和，并将 APK 与 `sha256sums.txt` 保存为 90 天有效的构建产物。

触发方式：

- Pull request：当目标分支为 `termux` 且 APK、Termux bridge、构建脚本或工作流发生变化时自动运行，构建 GitHub 提供的 PR 合并引用。
- 手动触发：通过 `workflow_dispatch` 运行。

手动输入：

- `ref`：必填，要构建的 Git 引用，可以是分支、TAG 或 commit，默认值为 `main`。
- `draft_release`：默认值为 `false`。要起草 Release，请从 TAG 手动触发工作流，在 `ref` 中填写该 TAG 名称，并启用此选项。草稿使用 `ref` 作为 TAG，包含两个 APK 及其 SHA-256 校验和。

构建环境固定使用 JDK 21、Gradle 9.7.1 和 Android NDK 29.0.14206865，并同时调用 `tools/build-app.sh` 与 `tools/build-compatible-app.sh`。Pull request 构建会在 compatible 后缀之前加入 `-debug-<短 SHA>`，例如 `AnlandTermux-5.13.2-debug-70d1b85-compatible.apk`。

### Build Anland Daemon

工作流文件：[`build-anland-daemon.yml`](../.github/workflows/build-anland-daemon.yml)

使用 Termux 软件包构建系统，在 Ubuntu 26.04 上为 `aarch64` 构建 `packages/anland/build.sh` 定义的软件包。工作流会检出 `termux/termux-packages` 的 `master` 分支，调用其基于 Docker 的软件包构建器，并将生成的 `.deb` 与 `sha256sums.txt` 上传为工作流产物。

触发方式：

- Pull request：目标分支为 `main`，且软件包配方、`termux/**`、bridge 的 Java/AIDL 源文件、`tools/build-termux-bridge.sh` 或此工作流文件发生变化时自动运行；构建 PR 源仓库中的 PR head commit。
- 手动触发：通过 `workflow_dispatch` 运行。

手动输入：

- `ref`：必填，要构建的 Git 引用；默认值为 `main`。

构建前，工作流会将所选源码解析为 commit，并在检出的配方副本中把 `TERMUX_PKG_SRCURL` 改为该 commit 对应的 GitHub 源码归档地址。生成的软件包产物用于确认构建结果；安装和守护进程运行行为仍需单独验证。

### Build Docker Images

工作流文件：[`build-images.yml`](../.github/workflows/build-images.yml)

使用本仓库中的 Dockerfile 构建 ARM64 PRoot 镜像，推送到 GHCR，并为镜像摘要生成构建来源证明。

Dockerfile 配置带签名的 Anland APT 源，使用 `anland-termux` 组件，并将该源的软件包优先级设为 `1001`。Debian 使用 `trixie`，Ubuntu 使用 `resolute-updates`。APT 按此优先级安装 XWayland 及所选的 Anland 合成器软件包 `kwin-wayland`、`mutter` 或 `weston`。参见 [Anland APT 仓库说明](https://github.com/lfdevs/anland-termux-package-repository/blob/main/README.md)。

构建时从 Mesa 最新发布中选取以 `debian_trixie_arm64.tar.gz` 或 `ubuntu_resolute_arm64.tar.gz` 结尾的压缩包，解压到 `/` 并刷新动态链接器缓存，再用 `apt-mark hold` 锁定 `libegl-mesa0`、`libgbm1`、`libgl1-mesa-dri`、`libglx-mesa0`、`mesa-libgallium` 和 `mesa-vulkan-drivers`。本地 Docker 构建如需拉取新发布的版本，可使用 `--no-cache`。

仅支持手动触发，输入选项如下：

- `build_all` 默认关闭。勾选后忽略 `distribution` 和 `desktop` 的选择，并行构建全部六种组合并推送到 GHCR。
- `distribution`：必填，Linux 发行版；可选 `Debian 13`、`Ubuntu 26.04`，默认 `Ubuntu 26.04`。
- `desktop`：必填，桌面环境；可选 `KDE Plasma`、`GNOME`、`Weston`，默认 `KDE Plasma`。

发行版、Dockerfile 与镜像 TAG 的映射如下：

| 发行版 | 发行版代号 | KDE Plasma Dockerfile / TAG | GNOME Dockerfile / TAG | Weston Dockerfile / TAG |
| --- | --- | --- | --- | --- |
| Debian 13 | `trixie` | `images/debian-plasma.Dockerfile` / `trixie-anland-plasma` | `images/debian-gnome.Dockerfile` / `trixie-anland-gnome` | `images/debian-weston.Dockerfile` / `trixie-anland-weston` |
| Ubuntu 26.04 | `resolute` | `images/ubuntu-plasma.Dockerfile` / `resolute-anland-plasma` | `images/ubuntu-gnome.Dockerfile` / `resolute-anland-gnome` | `images/ubuntu-weston.Dockerfile` / `resolute-anland-weston` |

最终镜像名称为 `ghcr.io/<仓库所有者>/debian:<TAG>` 或 `ghcr.io/<仓库所有者>/ubuntu:<TAG>`。这条工作流没有手动 TAG 输入；镜像 TAG 由所选发行版和桌面环境自动生成。

### Build XWayland Packages

工作流文件：[`build-xwayland.yml`](../.github/workflows/build-xwayland.yml)

用于从 <https://github.com/lfdevs/xwayland> 的指定 TAG 构建 XWayland ARM64 Debian 软件包，移除开发包和调试符号包后，上传 `.deb` 文件及 `sha256sums.txt`，保留 90 天。

仅支持手动触发，输入选项如下：

- `distribution`：必填；可选 `Debian 13`、`Ubuntu 26.04`，默认 `Ubuntu 26.04`。
- `tag`：必填；默认 `anland-1.11-ubuntu-2_24.1.10-90`，该默认值对应 Ubuntu 26.04。选择 Debian 13 时必须改为 XWayland 的 Debian TAG。

工作流在所选发行版环境中安装 XWayland 构建依赖，使用 `gbp buildpackage` 构建，并通过 ccache 加速后续运行。

### Build KWin Packages

工作流文件：[`build-kwin.yml`](../.github/workflows/build-kwin.yml)

用于从 <https://github.com/lfdevs/kwin> 的指定 TAG 构建 KWin ARM64 Debian 软件包，移除开发包和调试符号包后，上传 `.deb` 文件及 `sha256sums.txt`，保留 90 天。

仅支持手动触发，输入选项如下：

- `distribution`：必填；可选 `Debian 13`、`Ubuntu 26.04`，默认 `Ubuntu 26.04`。
- `tag`：必填；默认 `anland-5.8-4_6.6.4-0ubuntu92`，该默认值对应 Ubuntu 26.04。选择 Debian 13 时必须改为 KWin 的 Debian TAG。

工作流在所选发行版环境中安装 KWin 构建依赖，使用 `gbp buildpackage` 构建，并通过 ccache 加速后续运行。

### Build Mutter Packages

工作流文件：[`build-mutter.yml`](../.github/workflows/build-mutter.yml)

用于从 <https://github.com/lfdevs/mutter> 的指定 TAG 构建 Mutter ARM64 Debian 软件包，移除开发包、调试符号包和测试包后，上传 `.deb` 文件及 `sha256sums.txt`，保留 90 天。

仅支持手动触发，输入选项如下：

- `distribution`：必填；可选 `Debian 13`、`Ubuntu 26.04`，默认 `Debian 13`。
- `tag`：必填；默认 `anland-5.13-debian-48.7-90`，该默认值对应 Debian 13。选择 Ubuntu 26.04 时必须改为 Mutter 的 `ubuntu/resolute-updates` TAG。

工作流在 Debian trixie 或 Ubuntu resolute 容器中构建，使用 ccache，并通过带 ccache 配置的 `debuild` 构建器调用 `gbp buildpackage`。

### Build Weston Packages

工作流文件：[`build-weston.yml`](../.github/workflows/build-weston.yml)

用于从 <https://github.com/lfdevs/weston> 的指定 TAG 构建 Weston ARM64 Debian 软件包，移除开发包和调试符号包后，上传 `.deb` 文件及 `sha256sums.txt`，保留 90 天。

仅支持手动触发，输入选项如下：

- `distribution`：必填；可选 `Debian 13`、`Ubuntu 26.04`，默认 `Debian 13`。
- `tag`：必填；默认 `anland-5.13-debian-14.0.2-91`，该默认值对应 Debian 13。选择 Ubuntu 26.04 时必须改为 Weston 的 Ubuntu TAG。

工作流在所选发行版容器中安装 Weston 构建依赖，使用带 `--git-no-pristine-tar` 选项的 `gbp buildpackage` 构建，并通过 ccache 加速后续运行。

### Build Wayland Protocols Packages

> [!NOTE]
> 该工作流已过时，仅适用于 Anland: Termux 1.11。

工作流文件：[`build-wayland-protocols.yml`](../.github/workflows/build-wayland-protocols.yml)

用于从 <https://github.com/lfdevs/wayland-protocols> 的指定 TAG 构建 Wayland Protocols ARM64 Debian 软件包，上传 `.deb` 文件及 `sha256sums.txt`，保留 90 天。

仅支持手动触发，输入选项如下：

- `distribution`：必填；当前只能选择 `Debian 13`，默认也是 `Debian 13`。
- `tag`：必填；默认 `anland-1.11-debian-1.44-90`，必须使用与 Debian 13 对应的 TAG。

工作流在 Debian trixie 容器中安装构建依赖，并使用 `gbp buildpackage` 构建。

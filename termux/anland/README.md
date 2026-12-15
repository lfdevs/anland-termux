# anland Termux daemon

This directory vendors Anland's display daemon for Termux and builds it as the
`anland` command.

Default socket:

```text
$TMPDIR/anland/display_daemon.sock
```

If `TMPDIR` is not set, the command falls back to:

```text
/data/data/com.termux/files/usr/tmp/anland/display_daemon.sock
```

Usage:

```sh
anland
anland /custom/path/display_daemon.sock
anland --socket /custom/path/display_daemon.sock
```

Use `anland` with either APK. The standard APK connects directly; for the
compatible APK, `anland` starts a package-provided Binder bridge that passes a
connected socket fd to the app. Run `anland --daemon-only` to skip the bridge.

`make -C termux/anland` builds the native daemon alone. The bridge requires a
JDK, `aidl`, `d8`, and an Android platform `android.jar`. See the
[developer guide](../../docs/developer-guide.md#anland-daemon) for the build
script and how to select the SDK tools.

To build and install both components into the Termux prefix:

```sh
make -C termux/anland install
```

# Changelog of KWin

> [!TIP]
> This document only includes the changelog after v5.13.5, when updates were separated from the app and daemon. For the changelog of older versions, please refer to the release notes prior to v5.13.5.

## Termux native

### 6.7.5+anland4

- chore: allow coexistence with kwin-x11 in <https://github.com/lfdevs/termux-packages/commit/418ab6c3b29191dfcd2577d3ac4c51804273d720>

### 6.7.5+anland3

- core/shmgraphicsbufferallocator: use Qt's temporary directory in <https://github.com/lfdevs/termux-packages/commit/c15cd87169e928229f17bd69d4e231fc9bd5bc9b>

  patches: [0021-core-use-Qt-temporary-directory.patch](https://github.com/lfdevs/termux-packages/blob/c15cd87169e928229f17bd69d4e231fc9bd5bc9b/x11-packages/kwin/0021-core-use-Qt-temporary-directory.patch)

### 6.7.5+anland2

- scene/workspacescene: force software cursor with a single output layer in <https://github.com/lfdevs/termux-packages/commit/de2040dda808e24a4842f32628d9cc255756f428>

  patches: [0020-scene-workspacescene-force-software-cursor.patch](https://github.com/lfdevs/termux-packages/blob/de2040dda808e24a4842f32628d9cc255756f428/x11-packages/kwin/0020-scene-workspacescene-force-software-cursor.patch)

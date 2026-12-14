TERMUX_PKG_HOMEPAGE=https://github.com/lfdevs/anland-termux
TERMUX_PKG_DESCRIPTION="Anland display daemon for Termux"
TERMUX_PKG_LICENSE="GPL-3.0"
TERMUX_PKG_MAINTAINER="@lfdevs"
TERMUX_PKG_VERSION="99.99.9"
TERMUX_PKG_SRCURL=https://github.com/lfdevs/anland-termux/archive/refs/heads/main.tar.gz
TERMUX_PKG_SHA256=SKIP_CHECKSUM
TERMUX_PKG_AUTO_UPDATE=false

termux_step_make() {
	local src_dir="$TERMUX_PKG_SRCDIR/termux/anland"
	local -a make_args quiet_args=()
	make_args=(
		-f "$src_dir/Makefile"
		"SRC_DIR=$src_dir" "BUILD_DIR=$PWD"
		"CC=$CC" "CPPFLAGS=$CPPFLAGS" "CFLAGS=$CFLAGS" "LDFLAGS=$LDFLAGS"
	)
	[[ "$TERMUX_QUIET_BUILD" == true ]] && quiet_args=(-s)

	make "${make_args[@]}" clean
	make "${make_args[@]}" -j "$TERMUX_PKG_MAKE_PROCESSES" \
		"${quiet_args[@]}" all
}

termux_step_make_install() {
	local src_dir="$TERMUX_PKG_SRCDIR/termux/anland"

	ANDROID_HOME="$ANDROID_HOME" AIDL="${TERMUX_D8%/*}/aidl" D8="$TERMUX_D8" \
	make -f "$src_dir/Makefile" \
		SRC_DIR="$src_dir" BUILD_DIR="$PWD" \
		CC="$CC" CPPFLAGS="$CPPFLAGS" CFLAGS="$CFLAGS" LDFLAGS="$LDFLAGS" \
		-j 1 PREFIX="$TERMUX_PREFIX" DESTDIR= install
}

TERMUX_PKG_HOMEPAGE=https://github.com/lfdevs/anland-termux
TERMUX_PKG_DESCRIPTION="Anland display daemon for Termux"
TERMUX_PKG_LICENSE="GPL-3.0"
TERMUX_PKG_MAINTAINER="@lfdevs"
TERMUX_PKG_VERSION="99.99.9"
TERMUX_PKG_SKIP_SRC_EXTRACT=true

termux_step_make() {
	local repo_root
	local -a make_args quiet_args=()
	repo_root="$(realpath "$TERMUX_PKG_BUILDER_DIR/../..")"
	make_args=(
		-f "$repo_root/termux/anland/Makefile"
		"SRC_DIR=$repo_root/termux/anland" "BUILD_DIR=$PWD"
		"CC=$CC" "CPPFLAGS=$CPPFLAGS" "CFLAGS=$CFLAGS" "LDFLAGS=$LDFLAGS"
	)
	[[ "$TERMUX_QUIET_BUILD" == true ]] && quiet_args=(-s)

	make "${make_args[@]}" clean
	make "${make_args[@]}" -j "$TERMUX_PKG_MAKE_PROCESSES" \
		"${quiet_args[@]}" all
}

termux_step_make_install() {
	local repo_root
	repo_root="$(realpath "$TERMUX_PKG_BUILDER_DIR/../..")"

	make -f "$repo_root/termux/anland/Makefile" \
		SRC_DIR="$repo_root/termux/anland" BUILD_DIR="$PWD" \
		CC="$CC" CPPFLAGS="$CPPFLAGS" CFLAGS="$CFLAGS" LDFLAGS="$LDFLAGS" \
		-j 1 PREFIX="$TERMUX_PREFIX" DESTDIR= install
}

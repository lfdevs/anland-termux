CC ?= cc
CFLAGS ?= -O2
CPPFLAGS ?=
LDFLAGS ?=
LDLIBS ?=

PREFIX ?= /data/data/com.termux/files/usr
BINDIR ?= $(PREFIX)/bin
LIBEXECDIR ?= $(PREFIX)/libexec/anland
SRC_DIR ?= .
BUILD_DIR ?= .

SOURCES = $(SRC_DIR)/anland.c $(SRC_DIR)/bridge.c $(SRC_DIR)/common/socket_utils.c
OBJECTS = $(patsubst $(SRC_DIR)/%.c,$(BUILD_DIR)/%.o,$(SOURCES))
PROGRAM = $(BUILD_DIR)/anland

ROOT_DIR = $(SRC_DIR)/../..
APP_SRC = $(ROOT_DIR)/app/src/main
BRIDGE_BUILDER = $(ROOT_DIR)/tools/build-termux-bridge.sh
BRIDGE_JAR = $(BUILD_DIR)/anland-bridge.jar

.PHONY: all bridge clean install

all: $(PROGRAM)

$(PROGRAM): $(OBJECTS)
	$(CC) $(CFLAGS) $(LDFLAGS) -o $@ $(OBJECTS) $(LDLIBS)

$(BUILD_DIR)/anland.o $(BUILD_DIR)/bridge.o: $(SRC_DIR)/bridge.h

$(BUILD_DIR)/%.o: $(SRC_DIR)/%.c
	@mkdir -p "$(@D)"
	$(CC) $(CPPFLAGS) $(CFLAGS) -Wall -Wextra -Wpedantic -std=c11 -c -o "$@" "$<"

bridge: $(BRIDGE_JAR)

$(BRIDGE_JAR): $(BRIDGE_BUILDER) $(SRC_DIR)/AnlandBridge.java \
               $(APP_SRC)/java/com/anland/termux/CompatibleBridge.java \
               $(APP_SRC)/aidl/com/anland/termux/ICompatibleBridge.aidl
	bash "$(BRIDGE_BUILDER)" "$@"

install: $(PROGRAM) $(BRIDGE_JAR)
	install -d "$(DESTDIR)$(BINDIR)" "$(DESTDIR)$(LIBEXECDIR)"
	install -m 0700 "$(PROGRAM)" "$(DESTDIR)$(BINDIR)/anland"
	install -m 0444 "$(BRIDGE_JAR)" "$(DESTDIR)$(LIBEXECDIR)/anland-bridge.jar"

clean:
	rm -f "$(PROGRAM)" "$(BRIDGE_JAR)" $(OBJECTS)

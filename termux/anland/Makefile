CC ?= cc
CFLAGS ?= -O2
CPPFLAGS ?=
LDFLAGS ?=
LDLIBS ?=

PREFIX ?= /data/data/com.termux/files/usr
BINDIR ?= $(PREFIX)/bin
SRC_DIR ?= .
BUILD_DIR ?= .
COMPATIBLE_BRIDGE ?= anland-compatible

SOURCES = $(SRC_DIR)/anland.c $(SRC_DIR)/common/socket_utils.c
OBJECTS = $(patsubst $(SRC_DIR)/%.c,$(BUILD_DIR)/%.o,$(SOURCES))
PROGRAM = $(BUILD_DIR)/anland

.PHONY: all clean install

all: $(PROGRAM)

$(PROGRAM): $(OBJECTS)
	$(CC) $(CFLAGS) $(LDFLAGS) -o $@ $(OBJECTS) $(LDLIBS)

$(BUILD_DIR)/%.o: $(SRC_DIR)/%.c
	@mkdir -p "$(@D)"
	$(CC) $(CPPFLAGS) $(CFLAGS) -Wall -Wextra -Wpedantic -std=c11 -c -o "$@" "$<"

install: $(PROGRAM)
	install -d "$(DESTDIR)$(BINDIR)"
	install -m 0700 "$(PROGRAM)" "$(DESTDIR)$(BINDIR)/anland"
	install -m 0755 "$(SRC_DIR)/$(COMPATIBLE_BRIDGE)" "$(DESTDIR)$(BINDIR)/$(COMPATIBLE_BRIDGE)"

clean:
	rm -f "$(PROGRAM)" $(OBJECTS)

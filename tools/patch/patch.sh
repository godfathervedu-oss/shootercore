#!/bin/sh
# usage: patch.sh <folder with the original jars> <output folder>. Always patch ORIGINAL jars, never patched ones.
set -e
SRC=$(cd "$1" && pwd); OUT=$(mkdir -p "$2" && cd "$2" && pwd); HERE=$(cd "$(dirname "$0")" && pwd); W=$(mktemp -d)
X="--add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED --add-exports java.base/jdk.internal.org.objectweb.asm.tree=ALL-UNNAMED"
H=dev/spake404/epm/naturalsprinter/NaturalSprinterFastRunHandler.class
F=com/alrex/parcool/common/action/impl/FastRun.class
javac $X -d "$W/tool" "$HERE/Patch.java"
javac --release 17 -d "$W/epm" "$HERE/TacHook.java"
(cd "$W/epm" && unzip -q -o "$SRC/SHOOTER_UNIFIED.jar" $H)
mkdir -p "$W/pc" && (cd "$W/pc" && unzip -q -o "$SRC"/ParCool-1.20.1-3.4.3.3.jar $F)
java $X -cp "$W/tool" Patch "$W/epm/$H" "$W/pc/$F"
cp "$SRC/SHOOTER_UNIFIED.jar" "$SRC/ParCool-1.20.1-3.4.3.3.jar" "$OUT/"
(cd "$W/epm" && zip -q -r "$OUT/SHOOTER_UNIFIED.jar" dev)
(cd "$W/pc" && zip -q -r "$OUT/ParCool-1.20.1-3.4.3.3.jar" com)

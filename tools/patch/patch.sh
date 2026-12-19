#!/bin/sh
# usage: patch.sh <folder with the original jars> <output folder>. Always patch ORIGINAL jars, never patched ones.
set -e
SRC=$(cd "$1" && pwd); OUT=$(mkdir -p "$2" && cd "$2" && pwd); HERE=$(cd "$(dirname "$0")" && pwd); W=$(mktemp -d)
X="--add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED --add-exports java.base/jdk.internal.org.objectweb.asm.tree=ALL-UNNAMED"
H=dev/spake404/epm/naturalsprinter/NaturalSprinterFastRunHandler.class
F=com/alrex/parcool/common/action/impl/FastRun.class
javac $X -d "$W/tool" "$HERE/Patch.java"
javac --release 17 -d "$W/epm" "$HERE/TacHook.java"
javac --release 17 -d "$W/cod" "$HERE/CodGuard.java"
(cd "$W/epm" && unzip -q -o "$SRC/SHOOTER_UNIFIED.jar" $H)
mkdir -p "$W/pc" && (cd "$W/pc" && unzip -q -o "$SRC"/ParCool-1.20.1-3.4.3.3.jar $F)
MA=com/example/codarmormod/client/MovementAnimation.class
(cd "$W/cod" && unzip -q -o "$SRC/CodArmor-1.1-fix.jar" $MA)
MC=com/example/codarmormod/client/MovementController.class
(cd "$W/cod" && unzip -q -o "$SRC/CodArmor-1.1-fix.jar" $MC)
AP=com/taczrooms/server/AttachmentPresets.class
(cd "$W/epm" && unzip -q -o "$SRC/SHOOTER_UNIFIED.jar" $AP)
javac --release 17 -d "$W/epm" "$HERE/AttachGate.java"
TZ=$(ls "$SRC"/tacz-1.20.1-*.jar | head -1)
LH=com/tacz/guns/client/model/functional/LeftHandRender.class
TK=com/tacz/guns/client/event/TickAnimationEvent.class
mkdir -p "$W/tz"
(cd "$W/tz" && unzip -q -o "$TZ" $LH $TK)
javac --release 17 -d "$W/tz" "$HERE/Hook.java"
java $X -cp "$W/tool" Patch "$W/epm/$H" "$W/pc/$F" "$W/cod/$MA" "$W/cod/$MC" "$W/epm/$AP" "$W/tz/$LH" "$W/tz/$TK"
# parachute pose: arms up and OUT (the original hang_down pose pulls them inward)
HD=assets/epicparcool/animmodels/animations/biped/hang_down.json
mkdir -p "$W/epm/$(dirname $HD)"
unzip -p "$SRC/SHOOTER_UNIFIED.jar" $HD > "$W/hd.json"
python3 "$HERE/widen_arms.py" "$(ls $SRC/epic-fight-*.jar)" "$W/hd.json" "$W/epm/$HD" 28
cp "$TZ" "$OUT/"
cp "$SRC/SHOOTER_UNIFIED.jar" "$SRC/ParCool-1.20.1-3.4.3.3.jar" "$SRC/CodArmor-1.1-fix.jar" "$OUT/"
(cd "$W/epm" && zip -q -r "$OUT/SHOOTER_UNIFIED.jar" dev assets com)
(cd "$W/pc" && zip -q -r "$OUT/ParCool-1.20.1-3.4.3.3.jar" com)
(cd "$W/cod" && zip -q -r "$OUT/CodArmor-1.1-fix.jar" com)
(cd "$W/tz" && zip -q -r "$OUT/$(basename $TZ)" com)
[ "$PATCH_TACZ" = 1 ] || cp "$TZ" "$OUT/"   # the TaCZ patch crashed TaCZ (mixin conflict), off unless PATCH_TACZ=1

#!/bin/sh
# Builds a Windows x64 installer (.exe) for SoapUI with a bundled Java runtime, using NSIS (makensis).
# Works on macOS and Linux as well as Windows.
#
# usage: build-windows-installer.sh LABEL WINDOWS_BIN_ZIP JRE_ZIP [OUTPUT_DIR]
#   LABEL            release label, e.g. 5.10.2-beta.1
#   WINDOWS_BIN_ZIP  soapui-installer/target/assemblies/SoapUI-<version>-windows-bin.zip (mvn -Passembly package)
#   JRE_ZIP          a Windows x64 JRE 17+ zip, e.g. Eclipse Temurin
#   OUTPUT_DIR       default: soapui-installer/target/windows-installer
set -eu
LABEL=$1; BIN_ZIP=$2; JRE_ZIP=$3
HERE=$(cd "$(dirname "$0")" && pwd)
OUT=${4:-$HERE/../../target/windows-installer}
mkdir -p "$OUT"; OUT=$(cd "$OUT" && pwd)
STAGE="$OUT/stage"
rm -rf "$STAGE"; mkdir -p "$STAGE/unzip" "$STAGE/jre"

unzip -q "$BIN_ZIP" -d "$STAGE/unzip"
TREE=$(find "$STAGE/unzip" -mindepth 1 -maxdepth 1 -type d | head -1)
unzip -q "$JRE_ZIP" -d "$STAGE/jre"
JRE=$(find "$STAGE/jre" -mindepth 1 -maxdepth 1 -type d | head -1)
[ -f "$JRE/bin/java.exe" ] || { echo "no bin/java.exe in $JRE_ZIP" >&2; exit 1; }
mv "$JRE" "$TREE/jre"
cp "$HERE/SoapUI.vbs" "$TREE/bin/SoapUI.vbs"

SETUP="$OUT/SoapUI-$LABEL-windows-x64-setup.exe"
makensis -V2 -DLABEL="$LABEL" -DSRCDIR="$TREE" -DICON="$HERE/../install4j/resources/images/SoapUI-OS.ico" \
    -DOUTFILE="$SETUP" "$HERE/SoapUI.nsi"

# the same tree as a portable zip, for testers who cannot run installers
PORTABLE="$OUT/SoapUI-$LABEL-windows-x64-portable.zip"
rm -f "$PORTABLE"
(cd "$(dirname "$TREE")" && mv "$(basename "$TREE")" "SoapUI-$LABEL" && zip -qr "$PORTABLE" "SoapUI-$LABEL")
rm -rf "$STAGE"

(cd "$OUT" && shasum -a 256 "$(basename "$SETUP")" "$(basename "$PORTABLE")" > SHA256SUMS.txt)
ls -l "$OUT"

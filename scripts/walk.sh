#!/bin/bash
# Installs the built app on the running emulator and walks through it: walk.sh whole|start
set -o pipefail
mkdir -p shots
adb install -r out/tracker-walk.apk && python3 -u scripts/walk.py shots "$1" 2>&1 | tee "shots/walk-$1.log"

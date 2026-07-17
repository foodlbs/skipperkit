#!/usr/bin/env bash
# Manual perf measurement. Run against a debug build during a 60-second
# playback session with a Skip Intro visible.
#
# Usage: tools/measure-perf.sh <device-serial>
set -euo pipefail
SERIAL="${1:-}"
if [ -z "$SERIAL" ]; then
  echo "usage: $0 <device-serial>" >&2
  echo "hint: adb devices to list" >&2
  exit 1
fi

echo "Clearing logcat..."
adb -s "$SERIAL" logcat -c

echo "Starting SkipperKitPerf logcat (60s)..."
adb -s "$SERIAL" logcat -s SkipperKitPerf -T 0 > /tmp/skipperkit-perf.log &
LOGCAT_PID=$!
sleep 60
kill "$LOGCAT_PID" 2>/dev/null || true

echo
echo "Sample of collected events:"
head -20 /tmp/skipperkit-perf.log
echo
echo "Full log at /tmp/skipperkit-perf.log"
echo "For per-pass Trace: adb shell atrace -c -o /sdcard/trace.txt sched idle app view"

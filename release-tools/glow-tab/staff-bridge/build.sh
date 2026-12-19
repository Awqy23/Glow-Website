#!/usr/bin/env bash
set -euo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
api="$(realpath "$1")"
out="$(realpath -m "$2")"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
classes="$work/classes"
mkdir -p "$classes" "$(dirname "$out")"
javac --release 21 -encoding UTF-8 -cp "$api" -d "$classes" \
    "$root/shared/src/main/java/eu/away/tab/protocol/StaffRosterWire.java" \
    "$root/staff-bridge/src/main/java/eu/away/staffbridge/GlowStaffBridge.java"
cp "$root/staff-bridge/src/main/resources/plugin.yml" "$classes/"
jar --create --date=2026-01-01T00:00:00Z --file "$out" -C "$classes" .

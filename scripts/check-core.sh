#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
javac --release 21 -d "$work" src/main/java/com/aaveg/image_tracker/docker/ImageReference.java scripts/checks/ImageReferenceCheck.java
java -cp "$work" ImageReferenceCheck

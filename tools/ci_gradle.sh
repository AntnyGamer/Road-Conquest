#!/usr/bin/env bash
# Retry only transient repository download errors during Gradle dependency
# resolution. Never hide a compile, lint, test, signing or packaging failure.
set -euo pipefail
log="$(mktemp)"
trap 'rm -f "$log"' EXIT
for attempt in 1 2 3; do
    if ./gradlew "$@" 2>&1 | tee "$log"; then
        exit 0
    else
        status=$?
    fi
    if [ "$attempt" -eq 3 ] ||
        ! grep -Eq 'Could not resolve all (artifacts|files) for configuration' "$log" ||
        ! grep -Eq "Could not (GET|HEAD) 'https://" "$log" ||
        ! grep -Eq 'Received status code (429|502|503|504) from server' "$log"; then
        exit "$status"
    fi
    # Jitter prevents parallel jobs from repeatedly hitting the same service
    # at the same instant. Do not retry persistent or source-code errors.
    delay=$((attempt * 15 + RANDOM % 15))
    echo "::warning::Transient dependency-download failure; retrying Gradle in ${delay}s (attempt $((attempt + 1))/3)."
    sleep "$delay"
done

#!/bin/sh
# Build one backend module inside Docker with retries.
# Downloads land in the BuildKit ~/.m2 cache mount, so transient network
# failures (DNS resets to Maven Central) still make progress across retries
# and across services.
set -eu

SERVICE="$1"
SETTINGS="/workspace/.m2/settings.xml"
ATTEMPT=1
MAX_ATTEMPTS=6

while [ "$ATTEMPT" -le "$MAX_ATTEMPTS" ]; do
  echo "Maven build attempt $ATTEMPT/$MAX_ATTEMPTS for $SERVICE"
  if mvn -B -q -s "$SETTINGS" -pl "$SERVICE" -am package -DskipTests \
      -Dmaven.wagon.http.retryHandler.count=5 \
      -Dmaven.wagon.http.connectionTimeout=30000 \
      -Dmaven.wagon.http.readTimeout=180000; then
    exit 0
  fi
  ATTEMPT=$((ATTEMPT + 1))
  if [ "$ATTEMPT" -le "$MAX_ATTEMPTS" ]; then
    echo "Maven attempt failed; retrying in 10s (artifacts already downloaded are cached)..."
    sleep 10
  fi
done

echo "Maven build for $SERVICE failed after $MAX_ATTEMPTS attempts" >&2
exit 1

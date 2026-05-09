#!/usr/bin/env bash
set -euo pipefail

IMAGE="car-survey-tg-bot:local"

echo "Building Docker image: $IMAGE"
docker build -t "$IMAGE" "$(dirname "$0")/.."

echo ""
echo "Build complete. To run:"
echo ""
echo "  docker run --rm \\"
echo "    -e BOT_TOKEN=<your-token> \\"
echo "    -e BOT_USERNAME=<your-bot-username> \\"
echo "    $IMAGE"
echo ""
echo "Optional env vars: DB_DRIVER, DB_URL, DB_USERNAME, DB_PASSWORD, POLL_TIMEOUT"

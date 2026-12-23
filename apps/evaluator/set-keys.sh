#!/bin/sh
# Adds or replaces the camera assistant keys, then recreates the evaluator container with them.
# Run on AIS-04:  sh ~/tammat-evaluator/app/set-keys.sh
# Keys are typed here (not shown on screen) and stay in ~/tammat-evaluator/env (mode 600).
set -e
cd "$HOME/tammat-evaluator"
umask 077
touch env
ask() { printf "%s (Enter to keep the current one): " "$1" >&2; stty -echo 2>/dev/null || true; read -r v; stty echo 2>/dev/null || true; echo >&2; printf "%s" "$v"; }
set_kv() { [ -z "$2" ] && return 0; grep -v "^$1=" env > env.tmp || true; printf "%s=%s\n" "$1" "$2" >> env.tmp; mv env.tmp env; }
set_kv NVIDIA_API_KEY "$(ask 'NVIDIA API key (nvapi-...)')"
set_kv ELEVENLABS_API_KEY "$(ask 'ElevenLabs API key')"
printf "ElevenLabs voice ID for Arabic (Enter to keep): " >&2; read -r VOICE; set_kv ELEVENLABS_VOICE_ID "$VOICE"
docker rm -f tammat-evaluator >/dev/null
docker run -d --name tammat-evaluator --restart unless-stopped -u 1000:1000 -w /app -p 127.0.0.1:8100:8080 \
  --env-file env -v "$HOME/tammat-evaluator/app:/app" -v "$HOME/tammat-evaluator/data:/data" node:22-alpine node server.js >/dev/null
sleep 2
echo "Camera assistant: $(curl -s 127.0.0.1:8100/api/assist/status)"

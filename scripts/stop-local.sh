#!/usr/bin/env bash
# Dừng frontend, backend và container của dự án (giữ nguyên dữ liệu).
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
RUN="$ROOT/.run"
stop_tree() { # dừng tiến trình và các tiến trình con (mvnw → java, npm → ng)
  local pid="$1"
  for c in $(pgrep -P "$pid" 2>/dev/null); do stop_tree "$c"; done
  kill "$pid" 2>/dev/null || true
}
for name in frontend backend; do
  if [ -f "$RUN/$name.pid" ]; then
    pid="$(cat "$RUN/$name.pid")"
    kill -- -"$pid" 2>/dev/null || stop_tree "$pid"   # setsid: pid là trưởng nhóm tiến trình
    rm -f "$RUN/$name.pid"; echo "Đã dừng $name"
  fi
done
cd "$ROOT"
RABBITMQ_PORT="$(cat "$RUN/rabbitmq.port" 2>/dev/null || echo 5672)" docker compose stop postgres rabbitmq reranker

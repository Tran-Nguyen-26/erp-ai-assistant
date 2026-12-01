#!/usr/bin/env bash
# Chạy bộ đánh giá (rule + RAG) bằng một instance backend riêng (cổng 8090, profile dev,demo,eval).
# Dùng chung Postgres/RabbitMQ của scripts/run-local.sh (chạy script đó trước). Báo cáo → eval/reports/.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
RUN="$ROOT/.run"; mkdir -p "$RUN"
export RABBITMQ_PORT="$(cat "$RUN/rabbitmq.port" 2>/dev/null || echo 5672)"
if [ -z "${JAVA_HOME:-}" ] || ! "$JAVA_HOME/bin/java" -version 2>&1 | grep -q '"21'; then
  for j in /usr/lib/jvm/java-21-openjdk-amd64 /usr/lib/jvm/java-21-openjdk; do [ -x "$j/bin/java" ] && export JAVA_HOME="$j" && break; done
fi
export PATH="$JAVA_HOME/bin:$PATH"
LOG="$RUN/eval.log"; : > "$LOG"
cd "$ROOT/backend"
setsid bash -c 'echo $$ > "$0"; exec ./mvnw -q spring-boot:run -Dspring-boot.run.profiles=dev,demo,eval -Dspring-boot.run.arguments=--server.port=8090' "$RUN/eval.pid" > "$LOG" 2>&1 < /dev/null &
sleep 2
for _ in $(seq 1 180); do
  grep -qE "Đánh giá RAG:|Bỏ qua đánh giá RAG|APPLICATION FAILED|BUILD FAILURE" "$LOG" && break
  sleep 3
done
kill -- -"$(cat "$RUN/eval.pid")" 2>/dev/null || true
grep -E "Đánh giá|Bỏ qua|APPLICATION FAILED" "$LOG" | sed 's/^.*EvalRunner *: //'
echo "Báo cáo mới nhất:"; ls -t "$ROOT"/eval/reports/*.md | head -2

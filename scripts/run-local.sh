#!/usr/bin/env bash
# Chạy toàn bộ ứng dụng trên máy ở CHẾ ĐỘ DEMO: ERP giả lập (dữ liệu tổng hợp), tri thức mẫu, không cần reranker.
# Cần: Docker, JDK 21, Node 20+, Ollama đang chạy với qwen2.5:7b và bge-m3.
# Dừng: scripts/stop-local.sh       Log: .run/backend.log, .run/frontend.log
# Tùy chọn: WITH_RERANKER=1 scripts/run-local.sh  → dùng reranker thật thay cho độ tương đồng vector
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
RUN="$ROOT/.run"
mkdir -p "$RUN"
cd "$ROOT"

port_busy() { ss -ltn 2>/dev/null | grep -q ":$1 "; }

# ---- kiểm tra trước ----
command -v docker >/dev/null || { echo "Thiếu Docker"; exit 1; }
if [ -z "${JAVA_HOME:-}" ] || ! "$JAVA_HOME/bin/java" -version 2>&1 | grep -q '"21'; then
  for j in /usr/lib/jvm/java-21-openjdk-amd64 /usr/lib/jvm/java-21-openjdk /usr/lib/jvm/temurin-21*; do
    [ -x "$j/bin/java" ] && export JAVA_HOME="$j" && break
  done
fi
"$JAVA_HOME/bin/java" -version 2>&1 | grep -q '"21' || { echo "Cần JDK 21 (đặt JAVA_HOME)"; exit 1; }
export PATH="$JAVA_HOME/bin:$PATH"
OLLAMA="${OLLAMA_BASE_URL:-http://localhost:11434}"
if ! curl -sf -m 3 "$OLLAMA/api/tags" >/dev/null; then
  echo "CẢNH BÁO: không gọi được Ollama ở $OLLAMA — các tính năng AI sẽ lỗi."
else
  for m in qwen2.5:7b bge-m3; do
    curl -sf -m 3 "$OLLAMA/api/tags" | grep -q "\"$m" || echo "CẢNH BÁO: Ollama chưa có model $m (ollama pull $m)"
  done
fi
BACKEND_PORT="${BACKEND_PORT:-8080}"; FRONTEND_PORT="${FRONTEND_PORT:-4200}"; export SERVER_PORT="$BACKEND_PORT"
for p in "$BACKEND_PORT" "$FRONTEND_PORT"; do
  port_busy "$p" && { echo "Cổng $p đang bận — chạy scripts/stop-local.sh, giải phóng cổng hoặc đặt BACKEND_PORT/FRONTEND_PORT"; exit 1; }
done

# ---- hạ tầng: Postgres + RabbitMQ (đổi cổng nếu 5672 đã bị dịch vụ khác dùng) ----
export RABBITMQ_PORT="${RABBITMQ_PORT:-5672}"
if port_busy "$RABBITMQ_PORT" && ! docker compose ps rabbitmq --format '{{.Status}}' 2>/dev/null | grep -q Up; then
  RABBITMQ_PORT=5673
  while port_busy "$RABBITMQ_PORT" || port_busy "$((RABBITMQ_PORT + 10000))"; do RABBITMQ_PORT=$((RABBITMQ_PORT + 1)); done
  RABBITMQ_MGMT_PORT=$((RABBITMQ_PORT + 10000)); export RABBITMQ_MGMT_PORT
  echo "Cổng 5672 đang bận bởi dịch vụ khác → RabbitMQ của dự án dùng cổng $RABBITMQ_PORT"
fi
echo "$RABBITMQ_PORT" > "$RUN/rabbitmq.port"
# WITH_RERANKER=1: chạy thêm reranker thật (cần ~3GB RAM; truy xuất chậm hơn ~8 giây trên CPU nhưng chính xác hơn)
SERVICES="postgres rabbitmq"
if [ "${WITH_RERANKER:-0}" = "1" ]; then SERVICES="$SERVICES reranker"; export APP_RAG_RERANKER_ENABLED=true; fi
docker compose up -d $SERVICES
echo -n "Chờ Postgres và RabbitMQ"
for _ in $(seq 1 60); do
  if docker compose ps postgres --format '{{.Status}}' | grep -q healthy \
     && docker compose ps rabbitmq --format '{{.Status}}' | grep -q healthy; then echo " ok"; break; fi
  echo -n "."; sleep 3
done

# ---- backend: dev + demo (ERP giả lập) + ingest (nạp tri thức mẫu, bỏ qua file đã nạp) ----
echo "Khởi động backend…"
cd "$ROOT/backend"
# setsid -f: tách hẳn khỏi terminal/script (tiến trình là trưởng nhóm → dừng cả nhóm bằng kill -- -PID)
setsid -f ./mvnw -q spring-boot:run -Dspring-boot.run.profiles=dev,demo,ingest > "$RUN/backend.log" 2>&1 < /dev/null
cd "$ROOT"
sleep 2
pgrep -n -f "spring-boot.run.profiles=dev,demo,ingest" > "$RUN/backend.pid" || true
for _ in $(seq 1 90); do
  grep -q "Started ErpAiApplication" "$RUN/backend.log" 2>/dev/null && break
  grep -qE "APPLICATION FAILED|BUILD FAILURE" "$RUN/backend.log" 2>/dev/null && { echo "Backend lỗi, xem $RUN/backend.log"; exit 1; }
  sleep 2
done
grep -q "Started ErpAiApplication" "$RUN/backend.log" || { echo "Backend chưa lên sau 3 phút, xem $RUN/backend.log"; exit 1; }

# ---- frontend ----
echo "Khởi động frontend…"
cd "$ROOT/frontend"
[ -d node_modules ] || npm ci --prefer-offline --no-audit --no-fund
sed "s/localhost:8080/localhost:$BACKEND_PORT/" proxy.conf.json > "$RUN/proxy.conf.json"
setsid -f npm start -- --host 127.0.0.1 --port "$FRONTEND_PORT" --proxy-config "$RUN/proxy.conf.json" > "$RUN/frontend.log" 2>&1 < /dev/null
sleep 2
pgrep -n -f "^npm start --host 127.0.0.1" > "$RUN/frontend.pid" || true
for _ in $(seq 1 60); do grep -q "Local:" "$RUN/frontend.log" 2>/dev/null && break; sleep 2; done

cat <<MSG

Đã chạy (CHẾ ĐỘ DEMO — dữ liệu tổng hợp, không phải dữ liệu công ty):
  Giao diện : http://127.0.0.1:$FRONTEND_PORT
  API       : http://localhost:$BACKEND_PORT   (cần đăng nhập; trang gốc trả 401 là bình thường)
  Tài khoản : accountant/accountant@123 · chief/chief@123 · admin/admin@123
  Dừng      : scripts/stop-local.sh
MSG

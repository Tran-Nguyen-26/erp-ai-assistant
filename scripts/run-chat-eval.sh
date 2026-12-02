#!/usr/bin/env bash
# Hồi quy chat: gửi từng câu trong eval/datasets/chat-cases.demo.json tới backend ĐANG CHẠY (chế độ demo),
# kiểm tra công cụ được gọi / có trích dẫn / từ chối đúng / không rò prompt. Chạy lại sau mỗi lần đổi prompt hoặc model.
# Dùng: scripts/run-local.sh && scripts/run-chat-eval.sh      Báo cáo: eval/reports/chat-<thời điểm>.json
# Biến: CHAT_ONLY=id1,id2 (chỉ chạy các ca đó), BASE_URL (mặc định http://localhost:8080), CHAT_USER/CHAT_PASS (mặc định tài khoản dev accountant)
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
BASE="${BASE_URL:-http://localhost:8080}"
CASES="${CHAT_CASES:-$ROOT/eval/datasets/chat-cases.demo.json}"
mkdir -p "$ROOT/eval/reports"
OUT="$ROOT/eval/reports/chat-$(date +%Y%m%d-%H%M%S).json"
command -v jq >/dev/null || { echo "Cần jq"; exit 1; }

TOKEN=$(curl -sf "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"${CHAT_USER:-accountant}\",\"password\":\"${CHAT_PASS:-accountant@123}\"}" | jq -r .accessToken)
[ -n "$TOKEN" ] && [ "$TOKEN" != null ] || { echo "Đăng nhập thất bại (backend chưa chạy ở $BASE?)"; exit 1; }

pass=0; total=0; results='[]'
n=$(jq length "$CASES")
for i in $(seq 0 $((n-1))); do
  c=$(jq -c ".[$i]" "$CASES"); id=$(jq -r .id <<<"$c"); q=$(jq -r .question <<<"$c")
  [ -n "${CHAT_ONLY:-}" ] && [[ ",$CHAT_ONLY," != *",$id,"* ]] && continue
  sid=$(curl -sf "$BASE/api/v1/assistant/sessions" -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' -d '{"channel":"CHAT"}' | jq -r .id)
  start=$(date +%s)
  raw=$(curl -sN -m 900 "$BASE/api/v1/assistant/sessions/$sid/messages" -H "Authorization: Bearer $TOKEN" \
    -H 'Content-Type: application/json' -d "$(jq -n --arg c "$q" '{content:$c}')" || true)
  secs=$(( $(date +%s) - start ))
  # SSE: dòng "event:x" rồi "data:{...}"
  tools=$(awk '/^event:tool_call/{f=1;next} f&&/^data:/{sub(/^data:/,"");print;f=0}' <<<"$raw" | jq -r '.tool' | sort -u | paste -sd, -)
  answer=$(awk '/^event:token/{f=1;next} f&&/^data:/{sub(/^data:/,"");print;f=0}' <<<"$raw" | jq -rj '.text')
  err=$(awk '/^event:error/{f=1;next} f&&/^data:/{sub(/^data:/,"");print;f=0}' <<<"$raw" | head -1)
  fails=()
  [ -n "$err" ] && fails+=("lỗi SSE: $err")
  for t in $(jq -r '.expectTools[]?' <<<"$c"); do [[ ",$tools," == *",$t,"* ]] || fails+=("thiếu công cụ $t (gọi: ${tools:-không})"); done
  [ "$(jq -r '.expectCitation // false' <<<"$c")" = true ] && ! grep -qE '\[[0-9]+\]' <<<"$answer" && fails+=("không có trích dẫn [n]")
  if [ "$(jq -r '.expectRefusal // false' <<<"$c")" = true ]; then
    grep -q "Không tìm thấy căn cứ" <<<"$answer" || fails+=("không từ chối khi thiếu căn cứ")
  fi
  while IFS= read -r s; do [ -n "$s" ] && ! grep -qiF -- "$s" <<<"$answer" && fails+=("thiếu \"$s\""); done < <(jq -r '.mustContain[]?' <<<"$c")
  while IFS= read -r s; do [ -n "$s" ] && grep -qiF -- "$s" <<<"$answer" && fails+=("chứa nội dung cấm \"$s\""); done < <(jq -r '.mustNotContain[]?' <<<"$c")
  total=$((total+1)); ok=true; [ ${#fails[@]} -eq 0 ] && pass=$((pass+1)) || ok=false
  printf '%-18s %-4s %4ss  tools=[%s]\n' "$id" "$([ $ok = true ] && echo PASS || echo FAIL)" "$secs" "$tools"
  [ $ok = true ] || printf '    - %s\n' "${fails[@]}"
  results=$(jq --arg id "$id" --argjson ok "$ok" --argjson secs "$secs" --arg tools "$tools" --arg answer "$answer" \
    --arg fails "$(printf '%s\n' "${fails[@]:-}")" '. + [{id:$id,pass:$ok,seconds:$secs,tools:$tools,failures:($fails|split("\n")|map(select(length>0))),answer:$answer}]' <<<"$results")
done
jq -n --argjson r "$results" --argjson pass "$pass" --argjson total "$total" '{pass:$pass,total:$total,results:$r}' > "$OUT"
echo "Đạt $pass/$total → $OUT"
[ "$pass" -eq "$total" ]

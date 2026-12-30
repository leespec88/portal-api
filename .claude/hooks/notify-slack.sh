#!/bin/bash
set -uo pipefail

project_dir="${CLAUDE_PROJECT_DIR:-$PWD}"
env_file="$project_dir/.env"

fail() {
  echo "notify-slack: $1" >&2
  exit 1
}

# .env를 source하지 않고 필요한 값만 읽는다. (DB_PASSWORD 등 다른 secret 로드 방지)
webhook_url="${SLACK_WEBHOOK_URL:-}"
if [[ -z "$webhook_url" && -r "$env_file" ]]; then
  webhook_url=$(sed -n 's/^SLACK_WEBHOOK_URL=//p' "$env_file" | tail -n 1 | tr -d "\"'\r")
fi

# 알림을 설정하지 않은 팀원에게는 아무 동작도 하지 않는다.
[[ -n "$webhook_url" ]] || exit 0
[[ "$webhook_url" =~ ^https://hooks\.slack\.com/[A-Za-z0-9/_-]+$ ]] || fail "invalid SLACK_WEBHOOK_URL"

# Slack 모바일 알림은 최상위 text만 사용한다.
payload=$(jq -c --arg project "$(basename "$project_dir")" --arg now "$(date '+%Y-%m-%d %H:%M:%S')" '
  def esc: gsub("&"; "&amp;") | gsub("<"; "&lt;") | gsub(">"; "&gt;");
  ((.background_tasks // []) | length) as $bg
  | (if .hook_event_name == "Stop" then
       if $bg > 0 then ["⏳", "종료 (백그라운드 \($bg)개 진행 중)"] else ["✅", "종료"] end
     elif .hook_event_name == "Notification" then ["🔐", "권한 요청"]
     else empty end) as [$icon, $status]
  | {
      username: "Claude Code",
      icon_emoji: ":robot_face:",
      text: ("📁 프로젝트: \($project)\n\($icon) 상태: \($status)\n🕒 시간: \($now)" | esc)
    }
' 2>/dev/null) || fail "invalid hook input"
[[ -n "$payload" ]] || exit 0

# URL이 프로세스 목록에 노출되지 않도록 인자 대신 config로 전달한다.
status=$(curl -sS --max-time 10 -o /dev/null -w '%{http_code}' \
  -K <(printf 'url = "%s"\n' "$webhook_url") \
  --data-urlencode 'payload@-' <<<"$payload" 2>/dev/null)
[[ "$status" == "200" ]] || fail "slack request failed: HTTP $status"

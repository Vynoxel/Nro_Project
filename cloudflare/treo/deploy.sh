#!/usr/bin/env bash
# Đưa trang điều khiển treo đệ tử lên Cloudflare (Worker riêng, không đụng nro-web). Cần CF_API_TOKEN, CF_ACCOUNT_ID.
# Lần đầu tự tạo khoá vào tools/treo-ca-nhan/cloudflare.json (không đưa lên git). Mất file thì chạy lại với KHOA_MOI=1 để đổi khoá.
set -euo pipefail
cd "$(dirname "$0")"
NAME="${WORKER_NAME:-nro-treo}"; T=../../tools/treo-ca-nhan; CF="$T/cloudflare.json"
ACC="https://api.cloudflare.com/client/v4/accounts/$CF_ACCOUNT_ID/workers"; H="Authorization: Bearer $CF_API_TOKEN"
SUB=$(curl -sS -f "$ACC/subdomain" -H "$H" | python3 -c "import sys,json;print(json.load(sys.stdin)['result']['subdomain'])")
CO=$(curl -sS "$ACC/scripts" -H "$H" | python3 -c "import sys,json;print(int(any(x['id']==sys.argv[1] for x in json.load(sys.stdin)['result'])))" "$NAME")
if [ -n "${KHOA_MOI:-}" ] || { [ "$CO" = 0 ] && [ ! -f "$CF" ]; }; then
  (umask 077; python3 -c "import json,secrets,sys;print(json.dumps({'url':sys.argv[1],'khoa':secrets.token_urlsafe(24)}))" "https://$NAME.$SUB.workers.dev" > "$CF")
fi
TMP=$(mktemp -d); trap 'rm -rf "$TMP"' EXIT
python3 - "$CF" "$CO" > "$TMP/meta.json" <<'PY'
import hashlib, json, os, sys
b = [{'type': 'durable_object_namespace', 'name': 'MAY', 'class_name': 'May'}, {'type': 'version_metadata', 'name': 'BAN'}]
m = {'main_module': 'worker.js', 'compatibility_date': '2024-09-23', 'bindings': b}
if os.path.exists(sys.argv[1]):
    b.append({'type': 'plain_text', 'name': 'KHOA_HASH', 'text': hashlib.sha256(json.load(open(sys.argv[1]))['khoa'].encode()).hexdigest()})
else: m['keep_bindings'] = ['plain_text']   # không có file khoá: giữ khoá đang dùng
if sys.argv[2] == '0': m['migrations'] = {'new_tag': 'v1', 'new_sqlite_classes': ['May']}
print(json.dumps(m))
PY
curl -sS --fail-with-body -X PUT "$ACC/scripts/$NAME" -H "$H" -F "metadata=@$TMP/meta.json;type=application/json" \
  -F "worker.js=@worker.js;filename=worker.js;type=application/javascript+module" \
  -F "index.html=@$T/web/index.html;filename=index.html;type=text/plain" \
  -F "bot.js=@bot.js;filename=bot.js;type=application/javascript+module" \
  -F "maps.json=@$T/maps.json;filename=maps.json;type=text/plain" \
  -F "dau.png=@$T/web/dau.png;filename=dau.png;type=application/octet-stream" > "$TMP/kq" || { cat "$TMP/kq"; exit 1; }
curl -sS -f -X POST "$ACC/scripts/$NAME/subdomain" -H "$H" -H "Content-Type: application/json" -d '{"enabled":true}' > /dev/null
echo "Đã đưa lên: https://$NAME.$SUB.workers.dev"

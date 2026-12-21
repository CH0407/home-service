#!/usr/bin/env bash
# 一键部署：在服务器上执行 ./deploy.sh
# 演示/课程部署执行 ./deploy.sh --demo（启用模拟支付、测试短信与种子演示账号）
set -euo pipefail
cd "$(dirname "$0")"

DEMO_MODE=0
for arg in "$@"; do
    case "$arg" in
        --demo) DEMO_MODE=1 ;;
        *) echo "[错误] 未知参数：$arg（可用参数：--demo）" >&2; exit 1 ;;
    esac
done

fail() {
    echo "[错误] $1" >&2
    exit 1
}

[ -f .env ] || fail "缺少 deploy/.env，请先执行：cp .env.example .env 并填写密码/密钥"

command -v docker >/dev/null 2>&1 || fail "未检测到 docker，请先安装 Docker 与 Docker Compose v2 插件"
docker info >/dev/null 2>&1 || fail "无法连接 Docker 守护进程，请确认 Docker 已启动且当前用户有权限执行 docker 命令"
docker compose version >/dev/null 2>&1 || fail "未检测到 Docker Compose v2（docker compose 命令），请安装 docker-compose-plugin"
command -v curl >/dev/null 2>&1 || fail "未检测到 curl，请先安装 curl 用于健康检查"

DC="docker compose"

# 读取 .env 中指定键的值（取最后一次定义，去除 Windows CRLF、首尾空白与引号）
env_value() {
    local key="$1"
    {
        grep -E "^[[:space:]]*${key}=" .env || true
    } | tail -n 1 | cut -d= -f2- | tr -d '\r' \
      | sed -e 's/^[[:space:]]*//' -e 's/[[:space:]]*$//' \
            -e 's/^"//' -e 's/"$//' -e "s/^'//" -e "s/'$//"
}

# 校验必填密钥：不能为空、不能保留示例占位值，且长度达到最低要求
require_value() {
    local key="$1" min_len="$2" value lower
    value="$(env_value "$key")"
    [ -n "$value" ] || fail ".env 缺少必填项 $key"
    lower="$(printf '%s' "$value" | tr '[:upper:]' '[:lower:]')"
    case "$lower" in
        *change-me*|*dev-only*|*your-*|*replace-me*)
            fail ".env 中 $key 仍为示例值，请改为随机强密钥后再启动" ;;
    esac
    if [ "${#value}" -lt "$min_len" ]; then
        fail ".env 中 $key 长度不足 ${min_len} 个字符，请用 openssl rand -base64 48 生成"
    fi
}

require_value MYSQL_ROOT_PASSWORD 8
require_value MYSQL_PASSWORD 8
require_value JWT_SECRET 32
require_value ID_CARD_ENCRYPTION_KEY 32

[ -n "$(env_value MYSQL_DATABASE)" ] || fail ".env 缺少必填项 MYSQL_DATABASE"
DB_USER="$(env_value MYSQL_USERNAME)"
[ -n "$DB_USER" ] || fail ".env 缺少必填项 MYSQL_USERNAME"
if [ "$DB_USER" = "root" ]; then
    fail "MYSQL_USERNAME 不能为 root，请使用独立业务账号（如 homeservice）"
fi

if [ "$DEMO_MODE" -eq 1 ]; then
    DC="$DC -f docker-compose.yml -f docker-compose.demo.yml"
    echo "[提示] 演示模式：后端使用 dev 配置档，启用模拟支付、测试短信与演示种子账号"
fi

echo ">>> 构建并启动容器（首次会下载依赖，耗时较长）"
if ! $DC up -d --build; then
    fail "容器构建或启动失败，请查看上方构建日志"
fi

echo ">>> 等待后端与前端就绪（最长 180 秒）"
for i in $(seq 1 60); do
    if curl -fsS -o /dev/null "http://127.0.0.1/api/health" 2>/dev/null \
        && curl -fsS -o /dev/null "http://127.0.0.1/" 2>/dev/null; then
        HOST_IP="$(hostname -I 2>/dev/null | awk '{print $1}' || true)"
        echo "[完成] 服务已就绪：http://${HOST_IP:-127.0.0.1}/"
        if [ "$DEMO_MODE" -eq 1 ]; then
            echo "[提示] 演示账号：admin01 / root01 / 2024001，统一密码 Test@1234"
            echo "[提示] 公网演示请及时修改演示密码，或用安全组限制访问来源 IP"
        fi
        exit 0
    fi
    sleep 3
done

echo "[失败] 服务 180 秒内未就绪，最近日志：" >&2
$DC logs --tail=100 backend >&2
$DC logs --tail=50 frontend >&2
exit 1

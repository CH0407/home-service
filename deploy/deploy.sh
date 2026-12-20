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

if [ ! -f .env ]; then
    echo "[错误] 缺少 deploy/.env，请先执行：cp .env.example .env 并填写密码/密钥" >&2
    exit 1
fi

if ! command -v docker >/dev/null 2>&1; then
    echo "[错误] 未检测到 docker，请先安装 Docker 与 docker compose 插件" >&2
    exit 1
fi

if docker compose version >/dev/null 2>&1; then
    DC="docker compose"
elif command -v docker-compose >/dev/null 2>&1; then
    DC="docker-compose"
else
    echo "[错误] 未检测到 docker compose" >&2
    exit 1
fi

if [ "$DEMO_MODE" -eq 1 ]; then
    DC="$DC -f docker-compose.yml -f docker-compose.demo.yml"
    echo "[提示] 演示模式：后端使用 dev 配置档，启用模拟支付、测试短信与演示种子账号"
fi

echo ">>> 构建并启动容器（首次会下载依赖，耗时较长）"
$DC up -d --build

echo ">>> 等待后端就绪（最长 180 秒）"
for i in $(seq 1 60); do
    if curl -fsS -o /dev/null "http://127.0.0.1/api/health" 2>/dev/null; then
        echo "[完成] 服务已就绪：http://$(hostname -I | awk '{print $1}')/"
        exit 0
    fi
    sleep 3
done

echo "[失败] 后端 180 秒内未就绪，最近日志：" >&2
$DC logs --tail=100 backend >&2
exit 1

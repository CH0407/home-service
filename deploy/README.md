# home-service 部署说明（Docker Compose）

一套 Compose 按生产模式启动三个容器。后端启用 `prod` profile，并在缺少真实支付、短信适配器或安全密钥时拒绝启动，避免把测试支付和演示账号带入生产。

| 容器 | 作用 | 对外端口 |
|---|---|---|
| `frontend`（nginx） | 托管 Vue 构建产物，反代 `/api`、`/uploads` | 80 |
| `backend`（Spring Boot） | 业务接口，Flyway 自动建表；Compose 显式设置 `SERVER_PORT=8080` | 仅内部 8080 |
| `mysql` | MySQL 8.4，数据在命名卷 `mysql-data` | 不对外暴露 |

## 0. 前提

- 一台 Linux 服务器（推荐 Ubuntu 22.04 / 24.04，**2 核 4G**，带宽 3–5 Mbps）
- 安全组 / 防火墙放行 22、80（以后上 HTTPS 再放 443）
- 国内节点上的域名需要先完成 ICP 备案（阿里云/腾讯云控制台可提交，约 7–20 天）

## 1. 安装 Docker（Ubuntu，使用阿里云镜像）

```bash
curl -fsSL https://get.docker.com | sudo sh
sudo systemctl enable --now docker
sudo usermod -aG docker $USER   # 重新登录后生效，免 sudo
```

如果 `get.docker.com` 太慢，可在阿里云“镜像加速器”页面获取你的专属加速地址，写入 `/etc/docker/daemon.json`：

```json
{
  "registry-mirrors": ["https://<你的加速地址>.mirror.aliyuncs.com"]
}
```

然后 `sudo systemctl restart docker`。

## 2. 把代码放到服务器

任选一种：

```bash
# 方式 A：从 Gitee 拉取（仓库地址见项目 README）
git clone https://gitee.com/chang-hao-0407/home-service.git
cd home-service
```

```powershell
# 方式 B：从本地打包上传（在 Windows 上执行）
# 先排除 node_modules / target
scp -r D:\projects\home-service user@服务器IP:/opt/home-service
```

## 3. 配置环境变量

```bash
cd deploy
cp .env.example .env
# 生成一个强 JWT 密钥
openssl rand -base64 48
# 编辑 .env，填入 MYSQL_* 密码和 JWT_SECRET（别用示例值）
nano .env
```

必改项：`MYSQL_ROOT_PASSWORD`、`MYSQL_PASSWORD`、`JWT_SECRET`（至少 32 字节随机串）。

## 4. 启动

课程演示 / 作品展示（当前仓库尚未接入真实支付与短信适配器，推荐使用此方式）：

```bash
chmod +x deploy.sh
./deploy.sh --demo
```

`--demo` 会叠加 `docker-compose.demo.yml`，让后端以 `dev` 配置档运行，启用模拟支付、测试短信和种子演示账号（`admin01` / `root01` / `2024001` 等，统一密码 `Test@1234`）。仅用于演示，不要用于真实业务。

正式生产模式（需要真实支付与短信适配器，当前仓库尚未实现，按设计会拒绝启动）：

```bash
./deploy.sh
```

首次会下载镜像并构建（国内服务器几分钟到十几分钟）。脚本会轮询 `/api/health`，成功后输出访问地址。

手动查看进度：

```bash
docker compose logs -f backend
docker compose ps
```

## 5. 验证

```bash
curl http://127.0.0.1/api/health     # 返回健康状态
curl -I http://127.0.0.1/            # 200，返回 index.html
```

浏览器打开 `http://服务器IP/` 应能看到前端页面。

## 6. 绑定域名

1. 域名 A 记录解析到服务器 IP（阿里云/腾讯云 DNS 控制台）。
2. 修改 `deploy/nginx.conf` 的 `server_name`：
   ```nginx
   server_name your-domain.com www.your-domain.com;
   ```
3. 重启前端容器：
   ```bash
   docker compose restart frontend
   ```
4. 国内服务器需先完成 ICP 备案，否则 80 端口会被拦截。

## 7. HTTPS（可选，后续再做）

用 certbot 申请证书并自动续期：

```bash
sudo apt install -y certbot
sudo certbot certonly --standalone -d your-domain.com
```

拿到证书后把 `deploy/nginx.conf` 改成 443 监听并挂载证书（`/etc/letsencrypt/live/your-domain.com/`），再开放 443 端口。

## 日常操作

```bash
cd deploy
docker compose ps                    # 状态
docker compose logs -f backend       # 后端日志
docker compose restart backend       # 重启后端
docker compose down                  # 停掉（数据卷保留）
git pull && ./deploy.sh              # 更新代码并重新部署
docker run --rm -v deploy_mysql-data:/data alpine tar czf - /data > backup.tgz   # 备份数据库卷
```

## 常见问题

| 现象 | 处理 |
|---|---|
| 构建卡在拉取镜像 | 配置 Docker 镜像加速（见步骤 1） |
| 后端启动失败，日志报 Flyway | 数据库必须为空库（首次启动会自动建表）；若手动改过库，重建 `mysql-data` 卷 |
| 502 Bad Gateway | 后端还没就绪，等 `./deploy.sh` 轮询通过；或看 `docker compose logs backend` |
| 页面刷新 404 | nginx 的 SPA 回退已配置，确认 `nginx.conf` 已挂载 |
| 上传失败 | `client_max_body_size 2m` 与后端限制一致；要更大需同时改两边 |
| 内存不足（MySQL 被杀） | 2G 机器加 2G swap，或升级到 4G |

## 文件清单

```
backend/Dockerfile        多阶段构建（Maven → JRE 21）
backend/settings.xml      阿里云 Maven 镜像
frontend/Dockerfile       多阶段构建（Node → nginx）
deploy/docker-compose.yml mysql + backend + frontend
deploy/nginx.conf         静态托管 + /api、/uploads 反代 + SPA 回退
deploy/.env.example       环境变量模板
deploy/deploy.sh          一键构建启动 + 健康检查
```

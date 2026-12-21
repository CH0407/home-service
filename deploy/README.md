# home-service 部署说明（Docker Compose）

一套 Compose 管理三个容器（MySQL 8.4、Spring Boot 后端、Nginx 前端）。默认按 `prod` 配置档启动，并在缺少真实支付、短信适配器或安全密钥时拒绝启动，避免把测试支付和演示账号带入生产。

课程演示 / 答辩请使用 `./deploy.sh --demo`，后端切换到 `dev` 配置档，启用模拟支付、测试短信和演示种子账号。

| 容器 | 作用 | 对外端口 |
|---|---|---|
| `frontend`（nginx） | 托管 Vue 构建产物，反代 `/api`、`/uploads` | 80 |
| `backend`（Spring Boot） | 业务接口，Flyway 自动建表；Compose 显式设置 `SERVER_PORT=8080` | 仅内部 8080 |
| `mysql` | MySQL 8.4，数据在命名卷 `mysql-data` | 不对外暴露 |

## 0. 前提

- 一台 Linux 服务器（推荐 Ubuntu 22.04 / 24.04，**2 核 4G**，带宽 3–5 Mbps）
- Docker Engine 与 **Docker Compose v2**（`docker compose version` 可正常输出）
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
# 方式 A：从 GitHub 拉取（国内服务器可改用下方 Gitee 镜像）
git clone https://github.com/CH0407/home-service.git
# 或 Gitee 镜像：
# git clone https://gitee.com/chang-hao-0407/home-service.git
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
# 生成数据库密码（各生成一次）
openssl rand -hex 24
# 生成 JWT_SECRET（至少 32 字节）
openssl rand -base64 48
# 生成 ID_CARD_ENCRYPTION_KEY（至少 32 字节）
openssl rand -base64 48
# 编辑 .env 填入以上随机值，不要保留 change-me 示例值
nano .env
```

必改项：`MYSQL_ROOT_PASSWORD`、`MYSQL_PASSWORD`、`JWT_SECRET`、`ID_CARD_ENCRYPTION_KEY`（后两者至少 32 字节随机串，且一旦写入身份证数据后不要更换 `ID_CARD_ENCRYPTION_KEY`）。

`deploy.sh` 启动前会校验：
- 必填变量是否为空、是否仍为 `change-me` / `dev-only` 等示例值；
- `MYSQL_USERNAME` 不能为 `root`（MySQL 镜像不支持以 root 作为业务账号）；
- Docker 守护进程、Docker Compose v2 与 `curl` 是否可用。

## 4. 启动

课程演示 / 作品展示（当前仓库尚未接入真实支付与短信适配器，推荐使用此方式）：

```bash
chmod +x deploy.sh
./deploy.sh --demo
```

`--demo` 会叠加 [docker-compose.demo.yml](docker-compose.demo.yml)，让后端以 `dev` 配置档运行，启用模拟支付、测试短信和种子演示账号（`admin01` / `root01` / `2024001` 等，统一密码 `Test@1234`），同时关闭 SQL 明细日志避免容器日志膨胀。仅用于演示，不要用于真实业务。

演示账号密码公开，公网演示时请及时修改密码，或用云安全组限制访问来源 IP。

正式生产模式（需要真实支付与短信适配器，当前仓库尚未实现，按设计会拒绝启动）：

```bash
./deploy.sh
```

首次会下载镜像并构建（国内服务器几分钟到十几分钟）。脚本会轮询 `/api/health` 和前端首页 `/`，两者都返回 200 后输出访问地址；云服务器若开启了 NAT，请用控制台显示的公网 IP 访问，而不是脚本输出的内网 IP。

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

当前 Compose 默认只提供 HTTP（80 端口）。演示阶段用公网 IP 访问可以先跳过本节；绑定域名后再启用 HTTPS。

如果使用 certbot 的 `--standalone` 申请证书，需要先临时停掉占用 80 端口的 frontend 容器：

```bash
sudo apt install -y certbot
cd deploy
docker compose stop frontend
sudo certbot certonly --standalone -d your-domain.com
docker compose start frontend
```

拿到证书后参考 [nginx-https.conf.example](nginx-https.conf.example) 配置 443 监听，并在 `docker-compose.yml` 的 frontend 服务中增加 `443:443` 端口与证书目录挂载，同时设置 `.env` 中 `TLS_TERMINATED=true`、`APP_PUBLIC_BASE_URL=https://your-domain.com`，再执行 `docker compose up -d frontend`。

## 日常操作

```bash
cd deploy
docker compose ps                    # 状态
docker compose logs -f backend       # 后端日志
docker compose restart backend       # 重启后端
docker compose down                  # 停掉（数据卷保留）
git pull && ./deploy.sh --demo       # 演示部署更新代码并重新部署
# git pull && ./deploy.sh            # 正式生产部署更新（当前缺少真实支付/短信适配器会拒绝启动）

# 逻辑备份（运行中可用，输出到当前目录 backup.sql）
docker compose exec -T mysql sh -c 'exec mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" --single-transaction --routines --triggers "$MYSQL_DATABASE"' > backup.sql
```

> 数据卷实际名称为 `home-service_mysql-data`、`home-service_uploads`（由 Compose 项目名 `home-service` 决定）。不要在 MySQL 运行中直接拷贝数据目录备份，以免拿到不一致的数据。

## 常见问题

| 现象 | 处理 |
|---|---|
| 构建卡在拉取镜像 | 配置 Docker 镜像加速（见步骤 1） |
| 启动提示 `.env` 中某项仍为示例值或长度不足 | 按步骤 3 用 `openssl rand` 生成随机值替换 `.env` |
| 启动提示 `MYSQL_USERNAME 不能为 root` | 将 `MYSQL_USERNAME` 改为 `homeservice` 等独立业务账号 |
| 提示无法连接 Docker 守护进程 | 确认已执行 `sudo systemctl enable --now docker`，并将当前用户加入 `docker` 组后重新登录 |
| 后端启动失败，日志报 Flyway | 数据库必须为空库（首次启动会自动建表）；若手动改过库，重建 `home-service_mysql-data` 卷 |
| 502 Bad Gateway | 后端还没就绪，等 `./deploy.sh --demo` 轮询通过；或看 `docker compose logs backend` |
| 页面刷新 404 | nginx 的 SPA 回退已配置，确认 `nginx.conf` 已挂载 |
| 上传失败 | `client_max_body_size 2m` 与后端限制一致；要更大需同时改两边 |
| 导出大文件超时 | 已在 `nginx.conf` 将 `/api/` 代理读写超时放宽到 300 秒并关闭代理缓冲，需确认挂载的是最新配置 |
| 内存不足（MySQL 被杀） | 2G 机器加 2G swap，或升级到 4G |

## 文件清单

```
backend/Dockerfile              多阶段构建（Maven → JRE 21，跳过测试编译）
backend/settings.xml            阿里云 Maven 镜像
frontend/Dockerfile             多阶段构建（Node → nginx）
deploy/docker-compose.yml       mysql + backend + frontend
deploy/docker-compose.demo.yml  演示模式覆盖：dev 配置档 / 模拟支付 / 测试短信
deploy/nginx.conf               静态托管 + /api、/uploads 反代 + SPA 回退
deploy/nginx-https.conf.example HTTPS 反向代理示例
deploy/.env.example             环境变量模板
deploy/deploy.sh                一键构建启动 + 配置校验 + 健康检查
```

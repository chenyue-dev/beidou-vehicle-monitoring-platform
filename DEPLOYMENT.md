# 公网部署

北斗车辆监管平台采用“前端 GitHub Pages + 后端 Northflank”的免费演示部署方式：

- 前端：Vue 3 构建后的静态文件，由 GitHub Pages 提供 HTTPS 访问。
- 后端：Spring Boot 容器，由 Northflank Sandbox 免费服务常驻运行。
- 数据库：演示环境使用容器内的 H2 文件数据库，容器重启后数据会重置。
- 808 TCP 网关：在线环境关闭，由内置模拟车辆推演位置；本地运行时仍可开启 8686 端口。

## 1. 推送到 GitHub

仓库根目录应为 `beidou-fleet`，不要提交 `backend/target`、`backend/data`、`frontend/node_modules`、`work`、`releases` 等目录。

```powershell
cd D:\Software\AI\codex\projects\java-fullstack\beidou-vehicle-monitoring-platform\beidou-fleet
git init -b main
git add .
git commit -m "Prepare public demo deployment"
git remote add origin https://github.com/chenyue-dev/beidou-vehicle-monitoring-platform.git
git push -u origin main
```

## 2. 在 Northflank 创建后端服务

前提：已注册 Northflank，并完成支付方式验证（Sandbox 免费档不会主动扣费）。

1. 创建 Sandbox 项目，区域建议选择 **Singapore**。
2. 新建一个 Combined Service，连接 `chenyue-dev/beidou-vehicle-monitoring-platform`，分支 `main`。
3. 构建设置：
   - Build type：Dockerfile
   - Dockerfile location：`/backend/Dockerfile`
   - Build context：`/backend`
4. 运行资源：优先选择 `0.5 vCPU / 1 GB`（按 Northflank 公开单价约 12 美元/月，处于免费档 20 美元额度内）。如果免费档不允许该规格，选择可用的最大规格。
5. 端口：只保留公开 HTTP 端口 `8080`。如果 Northflank 自动识别了其他端口，请删除。
6. 健康检查：新建 HTTP readiness probe，路径 `/actuator/health`，端口 `8080`，Initial delay 设为 `60` 秒、Interval 设为 `30` 秒。Java 首次启动约需 25 秒，初始延迟太短会被误判为启动失败。
7. 运行环境变量：

| 变量 | 值 |
|---|---|
| `JWT_SECRET` | 一串 32 字符以上的随机字符串，不要使用仓库默认值 |
| `CORS_ALLOWED_ORIGIN_PATTERNS` | `https://chenyue-dev.github.io` |
| `JT808_GATEWAY_ENABLED` | `false` |
| `DEMO_SIMULATION_ENABLED` | `true` |

部署完成后记录 Northflank 生成的 HTTPS 公网地址，例如：

```text
https://beidou-backend-xxxxx.northflank.app
```

检查后端是否就绪：

```powershell
curl.exe https://beidou-backend-xxxxx.northflank.app/actuator/health
```

## 3. 开启 GitHub Pages 并填写后端地址

1. 在 GitHub 仓库的 **Settings → Pages** 中，把 Source 设为 **GitHub Actions**。
2. 在 **Settings → Secrets and variables → Actions → Variables** 新建仓库变量：

   - 名称：`BEIDOU_API_BASE`
   - 值：上一步记录的 Northflank HTTPS 地址，结尾不要带 `/`

3. 推送代码或手动运行 **Actions → Deploy frontend to GitHub Pages → Run workflow**。
4. 部署成功后访问：

```text
https://chenyue-dev.github.io/beidou-vehicle-monitoring-platform/
```

演示账号：租户 `demo-park`，用户名 `admin`，密码 `demo123`。

## 4. 验证清单

- [ ] 页面能打开，登录成功。
- [ ] 指挥中心车辆位置会随内置模拟推演变化。
- [ ] 浏览器 Network 中 SSE 请求指向 Northflank 的 `/api/stream/fleet`，状态持续连接。
- [ ] 历史轨迹、告警处置、808 报文诊断页面均可访问。
- [ ] 刷新 `/beidou-vehicle-monitoring-platform/tracks` 这类前端路由时，GitHub Pages 的 `404.html` 回退能正常加载页面。

## 5. 后续可选项

- 绑定自定义域名后，把新域名 Origin 加入 `CORS_ALLOWED_ORIGIN_PATTERNS`（逗号分隔），前端重新构建时把 `VITE_API_BASE` 指向后端域名。
- 需要持久保存演示数据时，可给 Northflank 服务挂载持久卷到 `/app/data`，或将 `DB_URL` 指向免费的 PostgreSQL 服务。
- 需要演示真实 808 TCP 接入时，仍建议本地运行 `java -jar` 与 `node tools/jt808-simulator.mjs`；Northflank 免费 HTTP 服务只暴露网页端口。

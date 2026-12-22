# 公网部署

## 当前线上模式：GitHub Pages 静态演示

- 地址：<https://chenyue-dev.github.io/beidou-vehicle-monitoring-platform/>
- 仓库：<https://github.com/chenyue-dev/beidou-vehicle-monitoring-platform>
- 工作流：`.github/workflows/deploy-pages.yml`
- 演示账号：租户 `demo-park`、用户名 `admin`、密码 `demo123`

当前线上版本是**前端静态演示模式**。构建时通过仓库变量 `BEIDOU_DEMO_MODE=true`（未设置时默认为 `true`）启用 `frontend/src/demo/`：

- 登录、车辆列表、仪表盘、实时位置、历史轨迹、告警处置和 808 报文解析都在浏览器内模拟。
- 不需要后端服务、数据库或额外登录，也没有跨域与休眠问题。
- 刷新页面后演示状态会重新初始化。
- 真实 Java 后端代码仍保留在 `backend/`，本地可以完整运行。

本地验证静态演示版：

```powershell
cd frontend
$env:VITE_DEMO_MODE="true"
$env:VITE_BASE_PATH="/beidou-vehicle-monitoring-platform/"
npm run build
npm run preview

# 自动化测试（首次运行 E2E 需要安装浏览器）
npm test
npx playwright install chromium
npm run test:e2e
```

任何推送到 `main` 且修改了 `frontend/**` 的提交都会触发自动部署；也可以在 GitHub Actions 里手动运行 `Deploy frontend to GitHub Pages`。

## 切换为真实后端（可选）

前端已经支持在“浏览器静态模拟”和“真实后端”之间切换。以后如果需要让真实 Spring Boot 后端在线：

1. 把后端部署到一台可公网访问、支持 HTTPS 的服务器或容器平台。
2. 在后端环境变量中设置：
   - `JWT_SECRET`：32 字符以上的随机字符串
   - `CORS_ALLOWED_ORIGIN_PATTERNS=https://chenyue-dev.github.io`
   - `JT808_GATEWAY_ENABLED=false`（免费 HTTP 平台通常不开放 8686 TCP 端口）
   - `DEMO_SIMULATION_ENABLED=true`
3. 在 GitHub 仓库的 `Settings → Secrets and variables → Actions → Variables` 设置：
   - `BEIDOU_DEMO_MODE=false`
   - `BEIDOU_API_BASE=https://你的后端域名`
4. 手动运行一次 `Deploy frontend to GitHub Pages`。

### 生产模式

如果后端用于真实生产环境而不是展示环境，请设置 `SPRING_PROFILES_ACTIVE=prod`。此时后端会拒绝仓库中的默认 JWT 密钥，必须提供至少 32 字节的随机 `JWT_SECRET`，并按 PostgreSQL 要求配置 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD`。当前 `DemoDataInitializer` 的演示账号和数据只适用于展示环境，正式上线前应替换为真实账号体系。

### 参考：Northflank 部署后端

Northflank 免费 Sandbox 需要绑定支付方式验证，且免费区域只有美国中部或欧洲西部；如果接受这些限制，可以按下面配置：

1. 新建 Combined Service，连接仓库 `chenyue-dev/beidou-vehicle-monitoring-platform`，分支 `main`。
2. Build type 选 Dockerfile：
   - Dockerfile location：`/backend/Dockerfile`
   - Build context：`/backend`
3. 端口只保留公开 HTTP 端口 `8080`。
4. 健康检查：HTTP readiness probe，路径 `/actuator/health`，端口 `8080`，Initial delay `60` 秒、Interval `30` 秒。
5. 运行环境变量：

```text
JWT_SECRET=替换为随机长字符串
CORS_ALLOWED_ORIGIN_PATTERNS=https://chenyue-dev.github.io
JT808_GATEWAY_ENABLED=false
DEMO_SIMULATION_ENABLED=true
```

6. 部署后确认 `https://你的后端域名/actuator/health` 返回 `UP`，再按上面“切换为真实后端”的步骤设置 GitHub 变量。

> 说明：Northflank 的 H2 数据在容器重启后会重置。Render 免费档虽然无需绑卡、支持 Docker，但免费实例 15 分钟无访问会休眠，且内存只有 512MB，需要额外处理启动端口与休眠问题，当前没有作为默认方案。

Docker Compose 默认只把前端映射到宿主机所有网卡的 `8081`；前端 Nginx 已为 `/api/stream/` 关闭代理缓冲并延长超时，后端 `8080`、808 网关 `8686` 和 PostgreSQL `5432` 只绑定本机回环地址，不会被公网访问。

## 本地完整后端

```powershell
cd backend
java -jar target\beidou-fleet-backend-0.1.0-SNAPSHOT.jar
```

```powershell
cd frontend
npm run dev
```

本地前端默认读取 Vite 代理到的真实后端；如需强制演示模式，设置 `VITE_DEMO_MODE=true`。

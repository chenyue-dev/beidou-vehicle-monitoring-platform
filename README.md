# 北斗智联 · 车辆综合监管平台

面向简历展示的 Java 全栈项目：把园区多特种车辆监管与 JT/T 808 两客一危终端接入统一在一个北斗时空底座中。

它不是纯 CRUD 后台。项目包含一个可运行的 JT/T 808 TCP 服务端、二进制协议编解码、位置报文解析、虚拟终端、租户隔离 JWT 鉴权、车辆实时态势、告警闭环与审计。

## 在线演示

- 地址：<https://chenyue-dev.github.io/beidou-vehicle-monitoring-platform/>
- 租户 `demo-park`，账号 `admin`，密码 `demo123`
- 在线版由 GitHub Pages 托管，是浏览器内模拟数据的前端演示：登录、车辆态势、轨迹回放、告警处置和 808 报文解析都可以交互，但不需要后端进程和数据库。
- 演示车辆沿基于 OpenStreetMap 的真实道路闭环模拟行驶（数据来源遵守 ODbL 署名要求）；演示模式的历史轨迹只保留最近 10 分钟，时间范围与轨迹点一致。它仍不是真实终端上报，接入真实 808 设备后才会显示实际 GPS 轨迹。完整 Java 后端提供最长 30 天历史查询和自动降采样。
- 完整 Java 后端（JWT 鉴权、H2/PostgreSQL、Netty 808 TCP 网关、SSE 实时推送）请按下面的本地启动步骤运行。

## 界面预览

![车辆运行指挥中心](docs/dashboard-preview.png)

![真实道路历史轨迹](docs/track-preview.png)

![808 报文诊断实验室](docs/protocol-preview.png)

## 核心亮点

- **Java 21 LTS + Spring Boot 4.1.2**：兼顾最新稳定框架与企业常见的长期支持 JDK。
- **Netty TCP 协议网关**：处理 0x7E 帧边界、粘包、半包、转义、异或校验和、终端绑定与 0x0200 位置解析；已实现终端注册、鉴权、心跳与空闲连接回收。
- **Vue 3 + TypeScript 指挥中心**：Vue 3.5、Vite 8、Pinia、Element Plus、ECharts 与 MapLibre GL。
- **企业工程实践**：JWT 资源服务器、基于 `tenant_id` 的数据隔离、Flyway、Problem Details 错误响应、乐观锁、审计记录、健康检查和 CI。
- **业务闭环**：实时车辆位置 → 轨迹留存 / SSE 推送 → 风险识别（超速、围栏、离线、异常停车与疲劳驾驶规则） → 告警队列 → 人工处置 → 审计留痕。
- **历史回溯**：按车辆与终端上报时间查询轨迹、计算里程，并在 MapLibre 时间轴上播放、暂停、倍速和拖动回放；后端支持最长 30 天查询，超过 5000 点自动降采样并显示采样提示。
- **真实地图底图**：MapLibre 加载 OpenFreeMap（OpenStreetMap 数据）的真实道路和地名，无需地图 Key、注册或登录。
- **真实道路演示路线**：前端演示与本地内置模拟共用一份路线 JSON，包含环滴水湖、围栏内工程线和绿丽港园区环线；车辆位置、速度、方向和历史轨迹都沿真实道路推演，不再随机抖动或画圆。

## 已实现与规划

| 能力 | 当前项目 |
|---|---|
| JT/T 808 帧编解码、校验、转义 | 已实现并有单元测试 |
| Netty TCP 接入、终端注册/鉴权、0x0200 位置入库、心跳与空闲连接回收 | 已实现 |
| 虚拟 808 终端 | 已实现 |
| JWT/RBAC、租户上下文、审计 | 已实现基础闭环 |
| 车辆态势、车辆档案与终端绑定、告警处置 | 已实现；支持绑定、更换、解绑北斗终端并记录审计 |
| 风险规则 | 已实现超速、矩形围栏、设备离线、异常停车与疲劳驾驶告警（808 入库、模拟推演与定时检测） |
| PostgreSQL/PostGIS + Flyway | 已提供配置和 V1–V5 建表迁移 |
| 历史轨迹、时间轴回放、SSE 实时推送 | 已实现；单次最长 30 天、最多 5000 点，长区间自动降采样；轨迹默认保留 35 天后定时清理 |
| 演示路线与内置模拟 | 已实现；前后端共用真实道路路线，轨迹只保留最近 10 分钟，不冒充真实 GPS |
| Kafka 轨迹总线、TimescaleDB 分区 | 下一阶段，不在当前代码中虚假标记 |
| JT/T 809、JT/T 1078、真实设备入网检测 | 下一阶段 |

## 快速启动

环境要求：

- JDK 21
- Maven 3.9+
- Node.js 24+

开发模式默认使用文件型 H2，不要求安装 Docker。

```bash
cd backend
mvn spring-boot:run
```

另开终端：

```bash
cd frontend
npm install
npm run dev
```

打开 <http://localhost:5173>，使用：

- 租户：`demo-park`
- 用户：`admin`
- 密码：`demo123`

后端 REST 地址为 <http://localhost:8080>，JT/T 808 TCP 端口为 `8686`。

前端默认使用免 Key、免注册的 OpenFreeMap 暗色真实底图。如需切换，可在 `frontend/.env.local` 中设置：

```env
# 可选 openfreemap-dark / openfreemap-positron / openfreemap-bright / osm / osm-de
VITE_MAP_BASEMAP=openfreemap-dark
# 或指定任意 MapLibre 样式 JSON 地址
VITE_MAP_STYLE_URL=
# 或使用包含 {z}/{x}/{y} 的栅格瓦片模板
VITE_MAP_TILE_URL=
VITE_MAP_ATTRIBUTION=
```

使用自定义样式时，请在地图样式或 `VITE_MAP_ATTRIBUTION` 中保留地图数据署名。真实底图需要联网加载。百度地图、高德地图等需要申请开发者 Key，并处理 WGS84 到 BD-09/GCJ-02 的坐标转换；当前版本默认不依赖这些账号。

演示路线在 `frontend/src/demo/routes.json` 与 `backend/src/main/resources/demo-routes.json` 各保留一份，后端测试会校验两份数据一致。路线几何来自 OpenStreetMap 道路数据（ODbL），每条路线的车辆分配、起始位置和速度也在这份 JSON 中；前端演示和本地内置模拟共用这套数据。

### 一键容器启动

安装 Docker 后，在项目根目录执行：

```bash
docker compose up --build
```

访问 <http://localhost:8081>。容器模式使用 PostgreSQL，8686 端口开放给 JT/T 808 虚拟终端。

### 运行真实 TCP 虚拟终端

后端启动后执行：

```bash
node tools/jt808-simulator.mjs --terminal 013800000001
```

脚本连接后会先完成终端注册（0x0100）和鉴权（0x0102），之后每 3 秒向 8686 端口发送一次真实的 0x0200 位置汇报，并每 30 秒发送一次 0x0002 心跳。车辆 `沪A·Q5801` 的位置会随报文变化。只发送一次可加 `--once`。

> 内置模拟推演已经改为沿演示道路路线行驶。做真实 TCP 协议联调时，建议用 `DEMO_SIMULATION_ENABLED=false` 启动后端，避免内置推演和 808 虚拟终端同时修改同一车辆的位置；808 虚拟终端用于协议链路测试，不代表真实道路 GPS。

### 协议实验室

打开前端“808 协议实验室”，点击“载入示例报文”。页面会展示：

- 0x7E 帧边界识别；
- 消息头与终端 ID；
- 异或校验和验证；
- BCD 时间、经纬度、速度、方向和报警标志解析。

## 使用 PostgreSQL

```bash
docker compose up -d postgres
```

然后设置：

```powershell
$env:DB_URL="jdbc:postgresql://localhost:5432/beidou_fleet"
$env:DB_USERNAME="beidou"
$env:DB_PASSWORD="beidou_demo"
cd backend
mvn spring-boot:run
```

## 项目结构

```text
backend/                       Spring Boot 4 模块化单体
  identity/                    用户、JWT、租户上下文
  fleet/                       车辆档案与状态
  alarm/                       告警、处置、审计
  protocol/                    JT/T 808 编解码
  gateway/                     Netty TCP 网关与位置入库
  simulation/                  演示位置推演
  track/                       历史轨迹查询、里程与回放数据
  stream/                      SSE 车辆位置、告警与心跳推送
frontend/                      Vue 3 指挥中心
tools/jt808-simulator.mjs      JT/T 808 虚拟终端
compose.yml                    PostgreSQL/PostGIS 与 Redis
```

## 接口概览

| 方法 | 地址 | 作用 |
|---|---|---|
| POST | `/api/auth/login` | 签发演示 JWT |
| GET | `/api/dashboard/summary` | 指挥中心指标、趋势与车辆结构 |
| GET | `/api/vehicles` | 当前租户车辆列表 |
| PATCH | `/api/vehicles/{id}/terminal` | 绑定、更换或解绑北斗终端（FLEET_ADMIN） |
| GET | `/api/vehicles/{id}/track?from=&to=` | 查询最长 30 天、最多 5000 点的历史轨迹；长区间自动降采样 |
| GET | `/api/stream/fleet` | SSE 推送车辆位置、新建告警与心跳 |
| GET | `/api/alarms` | 当前租户告警队列 |
| POST | `/api/alarms/{id}/resolve` | 处置告警并记录审计 |
| POST | `/api/simulation/tick` | 推演一次车辆位置 |
| GET | `/api/protocol/sample` | 生成合法 0x0200 示例报文 |
| POST | `/api/protocol/decode` | 解析 808 十六进制报文 |
| GET | `/actuator/health` | 健康检查 |

## 测试与构建

```bash
cd backend
mvn verify

cd ../frontend
npm test
npm run build
npx playwright install chromium
npm run test:e2e
```

Windows 上如果已经安装 Edge，也可以用 `$env:PLAYWRIGHT_CHANNEL="msedge"` 跳过 Chromium 下载。

测试覆盖协议帧转义、校验码、位置字段、终端注册/鉴权、TCP 半包/粘包、轨迹写入、30 天查询范围、长区间降采样、轨迹保留清理、SSE 租户隔离推送、登录与租户隔离、告警处置审计、围栏、离线、异常停车与疲劳驾驶告警规则，以及演示路线贴合、前后端路线数据一致性、前端 808 解码和静态演示的 Playwright 流程。

## 安全说明

仓库中的 `demo123`、默认 JWT 密钥和固定租户只用于本地演示。启用 `SPRING_PROFILES_ACTIVE=prod` 时，后端会拒绝使用仓库里的默认 JWT 密钥，并建议配合 PostgreSQL 运行。真实生产部署还必须通过环境变量替换密钥，使用 OIDC/OAuth 2.1、TLS、PostgreSQL RLS、密钥管理和真实账号体系；`DemoDataInitializer` 的演示账号和数据只适用于展示环境。

## 简历写法

不要写“完成了企业级平台所有功能”。更可信、也更能抗追问的写法是：

> 北斗智联车辆综合监管平台｜个人全栈项目｜Java 21 / Spring Boot 4 / Vue 3
>
> - 基于 Spring Boot 4 与 JWT Resource Server 搭建多租户车辆监管后端，建立租户数据边界、统一异常响应、Flyway 迁移和审计闭环。
> - 使用 Netty 实现 JT/T 808 TCP 接入层，完成 0x7E 转义还原、长度校验、异或校验、BCD 时间与 0x0200 位置字段解析，编写半包/粘包测试。
> - 使用 Vue 3、TypeScript、MapLibre 和 ECharts 构建实时指挥中心，实现车辆态势、告警处置和 808 报文诊断。
> - 提供虚拟终端与自动化构建，验证协议报文到车辆位置、风险告警、人工处置的端到端链路。

面试时重点讲清楚“为什么模块化单体优先、为什么网关不直接写业务表、如何防重复轨迹、如何做租户隔离”，这些比页面数量更有价值。

## 下一阶段

1. 接入 Kafka，将协议解析与轨迹、告警计算解耦，并增加幂等消费。
2. 将当前历史轨迹表升级为 TimescaleDB 按天分区，并把查询期降采样升级为数据库内聚合、按天统计和超长轨迹导出。
3. 将当前矩形围栏升级为 PostGIS 空间判定，并增加作业路线规划。
4. 扩展 808 参数下发、驾驶记录和监管平台交换，并将终端鉴权升级为设备证书等更强机制。
5. 增加 Testcontainers、协议压测、OpenTelemetry 和 Grafana。
6. 导入真实 GPX 或在现场 808 设备上录制实际 GPS 轨迹，替换演示路线。

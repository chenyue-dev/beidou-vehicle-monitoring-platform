# 北斗智联 · 车辆综合监管平台

面向园区和中小运输企业的轻量车队安全监管平台，也是一个用于简历展示的 Java 全栈项目：把车辆实时位置、JT/T 808 终端接入、平台规则报警与人工处置闭环放在同一个北斗时空底座中。

它不是纯 CRUD 后台。项目包含一个可运行的 JT/T 808 TCP 服务端、二进制协议编解码、位置报文解析、虚拟终端、租户隔离 JWT 鉴权、车辆实时态势、告警闭环与审计。

## 产品定位与适用边界

这个项目明确以**企业车队安全监管**为主场景，不把它包装成完整的政府交通监管平台。

| 角色 | 定位 | 当前能做的事 |
|---|---|---|
| **安全员 `SAFETY_OFFICER`** | **核心用户** | 查看按优先级排列的报警、确认处理、填写处理备注、完成处置、查看操作审计 |
| 调度员 `DISPATCHER` | 协同用户 | 查看实时位置、轨迹回放、终端状态，并协助处置报警 |
| 平台管理员 `FLEET_ADMIN` | 管理用户 | 车辆终端绑定、租户报警阈值配置、查看审计；演示账号 `admin` 同时具备管理员和调度员角色 |
| 政府监管人员 | 当前不包含的独立端 | 跨企业汇总、合规考核、JT/T 809 上报与督办仍在规划中 |

- **多租户**：一个运输企业或园区运营公司作为一个租户。车辆、报警、轨迹、审计、规则配置都按 `tenant_id` 查询，JWT 中携带租户和角色；自动化测试覆盖跨租户读取和处置拦截。当前只有一个演示租户 `demo-park`，没有租户注册、开通和计费；808 TCP 网关暂时使用配置中的固定租户，还没有公开生产级的按终端自动路由。
- **业务范围**：车辆与 808 终端绑定、实时位置、历史轨迹、五类平台报警规则、终端报警位入库、人工处置和审计、租户级阈值配置。
- **不处理的业务**：订单运单、财务结算、维修保养、司机排班、视频监控、司机行为识别、完整政府监管上报、真实设备入网认证和现场安装调试。
- **与商用平台的差异**：这不是对标商业北斗平台的功能全集，优势是协议链路自己实现且可解释、轻量可私有化、免地图 Key 的网页演示、自动化测试和可复现联调路径，适合作为园区或中小车队的二次开发底座。

## 在线演示

- 地址：<https://chenyue-dev.github.io/beidou-vehicle-monitoring-platform/>
- 租户 `demo-park`，管理员账号 `admin` / 密码 `demo123`；安全员账号 `safety` / 密码 `demo123`。
- 在线版由 GitHub Pages 托管，是浏览器内模拟数据的前端演示：登录、车辆态势、轨迹回放、告警处置、阈值配置、报警演练和 808 报文解析都可以交互，但不需要后端进程和数据库。
- **在线演示不是真实后端**：报警、处理备注、审计和阈值配置只保存在当前浏览器内存，刷新页面后恢复；安全员角色在演示里只能确认/完成处置，不能修改阈值。完整后端的处置、审计和阈值才按租户写入数据库并跨刷新保留。
- 浏览器演示会依据当前阈值重新评估超速、电子围栏、异常停车和疲劳规则；不再使用随机概率触发超速。离线自动巡检仍由完整后端的定时任务执行。演示版管理员可以在告警页的**报警演练控制台**手动模拟终端 SOS、终端超速、危险预警、设备故障和设备离线，生成来源明确的工单，并全部标注“演练模拟”；它不连接真实终端。轨迹点仍是真实道路上的模拟数据，不是真实 GPS 记录。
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
- **业务闭环**：实时车辆位置 → 轨迹留存 / SSE 推送 → 终端报警位入库 + 平台规则（超速、围栏、离线、异常停车与疲劳驾驶） → 优先级告警队列 → 确认处理 / 填写处理备注 / 完成处置 → 审计查询。
- **终端报警位接入**：JT/T 808 0x0200 的 22 个报警位会映射为 `AlarmType` 并生成 `source=TERMINAL_REPORT` 的工单，紧急报警映射为最高等级 `EMERGENCY_SOS`；同一车辆同一类型可与平台规则去重，未闭环前不重复生成。
- **阈值配置后台**：管理员可在页面修改租户级超速、离线、停车、疲劳和电子围栏参数，保存后立即影响后续规则；变更写入审计，非管理员只能查看。
- **历史回溯**：按车辆与终端上报时间查询轨迹、计算里程，并在 MapLibre 时间轴上播放、暂停、倍速和拖动回放；后端支持最长 30 天查询，超过 5000 点自动降采样并显示采样提示。
- **真实地图底图**：MapLibre 加载 OpenFreeMap（OpenStreetMap 数据）的真实道路和地名，无需地图 Key、注册或登录。
- **真实道路演示路线**：前端演示与本地内置模拟共用一份路线 JSON，包含环滴水湖、围栏内工程线和绿丽港园区环线；车辆位置、速度、方向和历史轨迹都沿真实道路推演，不再随机抖动或画圆。

## 已实现与规划

| 能力 | 当前项目 |
|---|---|
| JT/T 808 帧编解码、校验、转义 | 已实现并有单元测试 |
| Netty TCP 接入、终端注册/鉴权、0x0200 位置入库、心跳与空闲连接回收 | 已实现 |
| 虚拟 808 终端 | 已实现 |
| JWT/RBAC、租户上下文、审计 | 已实现园区/车队安全员、调度员、平台管理员三种角色；安全员可确认/处置报警，管理员可改阈值；审计可查询 |
| 车辆态势、车辆档案与终端绑定、告警处置 | 已实现；支持绑定、更换、解绑北斗终端并记录审计 |
| 风险规则 | 已实现五类平台规则：超速、矩形围栏、设备离线、异常停车与疲劳驾驶；阈值按租户配置，超速与模拟推演使用同一阈值，不再随机触发 |
| JT/T 808 终端主动报警 | 已解析 22 个报警位并入库为工单，区分终端来源和平台规则来源；紧急报警最高优先级排序 |
| 报警处置闭环 | 支持 OPEN → ACKNOWLEDGED → RESOLVED、处理人、处理时间、处理备注、处理结果筛选和最近 100 条操作审计查询；当前列表最多返回 100 条，前端支持筛选和分批加载，尚无服务端分页 |
| PostgreSQL/PostGIS + Flyway | 已提供配置和 V1–V7 建表迁移 |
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
- 管理员：`admin` / `demo123`
- 安全员：`safety` / `demo123`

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

模拟器的 0x0200 报文固定置位“超速报警”位，可用于验证终端主动报警：后端会生成一条 `source=TERMINAL_REPORT` 的超速工单（同车同类型未闭环时不重复生成）。如需在没有终端报警位的情况下验证平台超速规则，可将租户超速阈值调低或发送不带报警位的报文。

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
| POST | `/api/alarms/{id}/acknowledge` | 确认报警，可提交 `{ "note": "处理备注" }`，记录处理人和审计 |
| POST | `/api/alarms/{id}/resolve` | 完成处置，可提交 `{ "note": "处理备注" }`，记录处理人和审计 |
| GET | `/api/audit-logs` | 查询当前租户最近 100 条操作审计（管理员、调度员、安全员） |
| GET | `/api/alarm-settings` | 读取当前租户的报警规则配置（默认值来自 `application.yml`） |
| PUT | `/api/alarm-settings` | 修改租户报警规则配置并写审计（仅 `FLEET_ADMIN`） |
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

测试覆盖协议帧转义、校验码、位置字段、终端注册/鉴权、TCP 半包/粘包、轨迹写入、30 天查询范围、长区间降采样、轨迹保留清理、SSE 租户隔离推送、登录与租户隔离、告警处置备注与审计、终端 22 个报警位的映射/去重、租户阈值修改对规则的影响、围栏、离线、异常停车与疲劳驾驶告警规则，以及演示路线贴合、前后端路线数据一致性、前端 808 解码和静态演示的 Playwright 流程。

## 安全说明

仓库中的 `demo123`、默认 JWT 密钥和固定租户只用于本地演示。启用 `SPRING_PROFILES_ACTIVE=prod` 时，后端会拒绝使用仓库里的默认 JWT 密钥，并建议配合 PostgreSQL 运行。真实生产部署还必须通过环境变量替换密钥，使用 OIDC/OAuth 2.1、TLS、PostgreSQL RLS、密钥管理和真实账号体系；`DemoDataInitializer` 的演示账号和数据只适用于展示环境。

演示账号分为 `admin`（`FLEET_ADMIN,DISPATCHER`）和 `safety`（`SAFETY_OFFICER`）；阈值修改接口只允许 `FLEET_ADMIN`，车辆终端绑定接口同样只允许管理员，告警处置和审计查询允许安全员。浏览器演示也模拟了安全员不能修改阈值的限制，但浏览器内的角色和令牌不是安全边界，真实鉴权以 Java 后端为准。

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
4. 增加租户自助开通、服务端分页/筛选、按车型和单车差异化阈值、报警超时升级与通知、处理证据附件。
5. 把 808 TCP 网关升级为按终端全局路由到租户，并评估 PostgreSQL 行级安全；当前仅应用层 `tenant_id` 过滤和固定演示租户。
6. 扩展 808 参数下发、驾驶记录和 JT/T 809 监管平台交换，并将终端鉴权升级为设备证书等更强机制；政府监管端和真实设备入网认证不在当前范围。
7. 增加 Testcontainers、协议压测、OpenTelemetry 和 Grafana。
8. 导入真实 GPX 或在现场 808 设备上录制实际 GPS 轨迹，替换演示路线。

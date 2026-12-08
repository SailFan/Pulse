# Pulse 压测平台

基于 Gatling 开源引擎自研的企业内压测管控平台（Gatling Enterprise 私有化替代）。

本仓库为 **MVP 全栈骨架 + 一条垂直闭环**：`上传脚本 → 提交任务 → 执行 → 实时日志 → 查看报告`。

## 目录结构

```
├── backend/        # 管控层 + 调度层（Java 17 + Spring Boot 3）
├── frontend/       # 展示层（Vue 3 + TypeScript + Element Plus）
├── injector/       # 执行层（Docker 化 Gatling 镜像，阶段二启用）
├── docs/           # 架构说明、PRD（V1.1）
└── docker-compose.yml
```

## 环境要求

| 组件 | 版本 | 本机状态 |
|---|---|---|
| JDK | 17+（本机 21.0.2） | ✅ |
| Maven | 3.9+ | ✅ |
| Node / npm | 18+ / 9+（本机 26 / 11） | ✅ |
| Docker | 数据库 MySQL + 真实 Injector 需要 | ✅ 已安装 |

## 数据库

使用 Docker 运行 MySQL 8.0（本机已配置镜像加速，Docker Hub 走国内镜像源）：

```bash
docker start pulse-mysql 2>/dev/null || docker run -d --name pulse-mysql \
  -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=pulse \
  -p 3307:3306 -v pulse-mysql-data:/var/lib/mysql --restart unless-stopped mysql:8.0
```

- 库 `pulse`，账号 `root/root`，端口 `3307`（本机 3306 被 MySQL91 占用，故用 3307）
- 表结构由后端 JPA（`ddl-auto: update`）启动时自动创建，共 4 张：`scripts` / `environments` / `tasks` / `reports`

## 本地启动

> 前置：先启动上面的 MySQL 容器。

### 1. 启动后端（端口 8080）

```bash
cd backend
mvn spring-boot:run
```

首次启动会下载 Spring Boot 依赖，耗时较长。就绪后访问 http://localhost:8080/actuator/health 应返回 `UP`。

### 2. 启动前端（端口 5173）

```bash
cd frontend
npm install
npm run dev
```

浏览器打开 http://localhost:5173（Vite 已把 `/api` 代理到 8080）。

## 体验一条垂直闭环

1. **脚本管理**：左侧「脚本管理」→「新建脚本」，可从「单接口 GET」模板填充，保存。
2. **环境**：在「提交任务」页底部「快速创建环境」建一个环境（如 `PERF`，baseUrl 填 `http://localhost:3000`）。
3. **提交任务**：选择脚本 + 环境，填并发/时长/爬坡，点「立即执行」。
4. **任务详情**：实时看状态、进度、执行日志；可点「停止任务」。
5. **查看报告**：任务成功后点「查看报告」，查看指标与原生报告 HTML。

> 当前默认 `pulse.executor.type=stub`，执行器为模拟实现（不依赖 Docker），用于打通闭环；
> 接入真实 Gatling 见 [injector](injector/README.md)。

## 配置项（backend/src/main/resources/application.yml）

| 配置 | 默认 | 说明 |
|---|---|---|
| `pulse.executor.type` | `stub` | `stub`（模拟）/ `http-injector`（真实） |
| `pulse.injector.base-url` | `http://localhost:8090` | 真实 injector 地址 |
| `pulse.report.dir` | `./data/reports` | 报告落盘目录 |
| `spring.datasource.url` | `jdbc:mysql://localhost:3307/pulse` | MySQL 8.0（Docker，root/root） |

## API 一览

| 方法 | 路径 | 说明 |
|---|---|---|
| GET/POST | `/api/scripts` | 脚本列表 / 新建 |
| GET/POST | `/api/environments` | 环境列表 / 新建 |
| GET | `/api/tasks` | 任务列表 |
| POST | `/api/tasks` | 提交任务 |
| GET | `/api/tasks/{id}` | 任务详情（状态 + 进度） |
| POST | `/api/tasks/{id}/stop` | 停止任务 |
| GET | `/api/tasks/{id}/logs?tail=N` | 控制台日志 |
| GET | `/api/reports/{taskId}` | 报告指标 |
| GET | `/api/reports/{taskId}/html` | 原生报告 HTML |

## 下一步（对应 PRD 阶段二/三）

- 真实 Gatling 执行（启用 `injector` + `http-injector`）
- 脚本版本 / 场景编排 / 四种压力模型
- 分布式多 Injector 分片与统一聚合（口径见 PRD 第 3 章）
- CI 门禁与回调、审计、通知

更多设计见 [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)。

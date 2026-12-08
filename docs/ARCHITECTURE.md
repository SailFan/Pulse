# Pulse 架构说明（MVP 骨架）

本文档对应 PRD 第 6 章「技术架构约束」，说明当前代码骨架如何落地分层与一条垂直闭环。

## 1. 分层映射

| PRD 分层 | 代码位置 | 说明 |
|---|---|---|
| 管控层 | `backend/` | Spring Boot：脚本/任务/场景/环境的 REST API + JPA 持久化 |
| 调度层 | `backend/`（TaskService + executor） | 任务队列、状态机、执行器调度 |
| 执行层 | `injector/` | Docker 化 Gatling 镜像（真实执行）；MVP 默认用 `StubInjectorExecutor` 模拟 |
| 数据层 | H2（开发）/ PostgreSQL（生产） + 本地报告目录 | 脚本/任务/报告入库，报告 HTML 落盘 `data/reports/` |
| 展示层 | `frontend/` | Vue 3 + TS + Element Plus：任务看板、脚本管理、报告查看 |

## 2. 一条垂直闭环（MVP 核心）

```
上传脚本 ──▶ 提交任务 ──▶ 调度执行 ──▶ 实时日志 ──▶ 查看报告
   │            │            │           │            │
Script API   Task API    TaskService  LogService   Report API
                           │
                    InjectorExecutor（接口）
                       ├── StubInjectorExecutor（默认，模拟执行）
                       └── HttpInjectorExecutor（对接真实 injector 服务）
```

## 3. 执行器抽象

`InjectorExecutor` 是执行层的唯一抽象，关键类型：

- `RunRequest`：taskId + 脚本文本 + baseUrl + 并发 + 时长 + 爬坡
- `RunContext`：日志回调、进度回调、停止标志（`requestStop()`）
- `ExecutionResult`：成功与否 + 失败原因 + `Metrics` + 报告 HTML

通过 `pulse.executor.type` 配置切换：
- `stub`（默认）：本地模拟，用于无 Docker 环境下打通闭环
- `http-injector`：POST 到 `injector` 服务的 `/api/run`，真实执行 Gatling

## 4. 任务状态机

```
PENDING ─▶ PREPARING ─▶ RUNNING ─▶ SUCCESS / FAILED / CANCELED / TIMEOUT
```

- 取消/停止：`RunContext.requestStop()` 置停止标志，执行器在下个 tick（≤1s）内响应。

## 5. API 契约（前后端 / 后端-injector 共用）

见 `frontend/src/api/index.ts`（前端侧）与 `injector/`（执行器侧）。核心资源：
- `GET/POST /api/scripts`
- `GET/POST /api/environments`
- `POST /api/tasks`、`GET /api/tasks/{id}`、`POST /api/tasks/{id}/stop`、`GET /api/tasks/{id}/logs`
- `GET /api/reports/{taskId}`、`GET /api/reports/{taskId}/html`

## 6. 下一步（阶段二）

1. 真实 Gatling 执行：启用 `injector` 服务 + `HttpInjectorExecutor`。
2. 指标口径：按 PRD 第 3 章统一事件模型，替换 stub 的模拟指标。
3. 脚本版本 / 场景编排 / 压力模型四模式。

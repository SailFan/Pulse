# Injector（真实 Gatling 执行器）

阶段二启用。执行上传的 Gatling Simulation 脚本，回传结构化指标与原生报告 HTML。

## 契约（与后端 HttpInjectorExecutor 对应）

- `POST /api/run`：`{ scriptContent, scriptLang, baseUrl, concurrency, durationSeconds, rampSeconds }` → `{ runId, status, log, failureReason }`
- `GET /api/run/{runId}`：查询状态 + 增量日志（`log` 字段为上次读取后新增内容）
- `POST /api/run/{runId}/stop`：停止
- `GET /api/run/{runId}/report`：指标 + 原生报告 HTML

## 工作原理

1. 接收脚本，替换占位符 `__BASE_URL__` / `__CONCURRENCY__` / `__RAMP_SECONDS__` / `__DURATION_SECONDS__`。
2. 拷贝 `gatling-template/pom.xml` 到 run 临时目录，写入脚本到 `src/test/scala`。
3. 执行 `mvn gatling:test -Dgatling.simulationClass=<fqcn>`。
4. 从 `target/gatling/*/js/global_stats.json` 解析指标（避免解析 HTML），读取 `index.html`。

## 启用方式

1. 构建镜像：`docker build -t pulse-injector .`
2. 启动后端时设置 `PULSE_EXECUTOR_TYPE=http-injector` 与 `PULSE_INJECTOR_URL=http://localhost:8090`。

> 注：`RunManager.collect()` 中 `global_stats.json` 的字段映射随 Gatling 版本略有差异，接入真实环境后需按实际版本核对校准。

# Pulse UI Runner

独立 UI 自动化执行节点（类似 Injector）：

- 平台负责用例编排、调度、结果展示；
- Runner 负责真正启动浏览器执行步骤，并把每步结果、截图回传。

## 启动

```bash
# 联调模式（无需浏览器）
node server.js

# 真实浏览器模式
npm install
npx playwright install
set RUNNER_MODE=playwright
node server.js
```

默认端口 `9090`，可用 `PORT` 覆盖。

## 协议

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/info` | 心跳：返回版本、浏览器、CPU/内存 |
| POST | `/api/run` | 受理运行：`{caseId, caseName, browser, steps, variables, baseUrl}` → `{runId}` |
| GET | `/api/run/{id}` | 查询运行：状态、每步结果、附件 |

步骤 JSON：

```json
[
  { "action": "goto", "selector": "/login", "timeout": 10000 },
  { "action": "fill", "selector": "#user", "value": "{{username}}" },
  { "action": "click", "selector": "button[type=submit]" },
  { "action": "assertText", "selector": ".welcome", "value": "欢迎" }
]
```

支持动作：`goto / click / fill(input) / select / assertText / assertVisible / wait / js / upload`。

## 注册到平台

平台「公共资源 → UI Runner 管理」新增：

- 名称：本机 Runner
- 地址：`http://localhost:9090`

心跳间隔 10 秒，在线后即可在 UI 用例里选择「平台 Runner」执行。

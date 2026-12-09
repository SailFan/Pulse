export interface ScriptItem {
  id: string
  name: string
  description?: string
  lang: string
  currentVersion: number
  createdAt: string
  updatedAt?: string
  contentLength: number
  testDataId?: string
  testDataName?: string
  feederStrategy?: string
}

export interface ScriptDetail {
  id: string
  name: string
  description?: string
  lang: string
  content: string
  currentVersion: number
  createdAt: string
  updatedAt?: string
  testDataId?: string
  testDataName?: string
  feederStrategy?: string
}

export interface ScriptVersionItem {
  scriptId: string
  version: number
  changeNote?: string
  contentLength: number
  createdAt: string
}

export interface EnvironmentItem {
  id: string
  name: string
  type: string
  baseUrl: string
  description?: string
  headers?: string
  variables?: string
  connectTimeoutMs?: number
  readTimeoutMs?: number
  credentialId?: string
}

export type TaskStatus =
  | 'PENDING'
  | 'PREPARING'
  | 'RUNNING'
  | 'SUCCESS'
  | 'FAILED'
  | 'CANCELED'
  | 'TIMEOUT'

export interface TaskItem {
  id: string
  name: string
  status: TaskStatus
  scriptId: string
  environmentId: string
  concurrency: number
  durationSeconds: number
  rampSeconds: number
  progress: number
  failureReason?: string
  createdAt: string
  startedAt?: string
  finishedAt?: string
  planId?: string
  scriptVersion?: number
  targetP95?: number
  targetErrorRate?: number
  assertionResult?: string
  assertionSummary?: string
  loadModel?: string
  targetRps?: number
  stepUsers?: number
  stepDurationSeconds?: number
  monitorBaseUrl?: string
  monitorQueries?: string
}

export interface ReportItem {
  taskId: string
  minResponseTime?: number
  meanResponseTime?: number
  p50?: number
  p90?: number
  p95?: number
  p99?: number
  maxResponseTime?: number
  totalRequests: number
  successCount: number
  errorCount: number
  errorRate: number
  rps: number
  summaryText?: string
  errors?: ErrorDetail[]
  errorTimeSeries?: ErrorTimePoint[]
  createdAt: string
}

export interface ErrorDetail {
  requestName: string
  statusCode: string
  message: string
  category: string
  count: number
}

export interface ErrorCategoryStat {
  category: string
  count: number
  ratio: number
}

export interface ErrorTimePoint {
  seq: number
  category: string
  count: number
}

export interface TestPlanItem {
  id: string
  name: string
  description?: string
  planType: string
  environmentId?: string
  itemCount: number
  scheduleEnabled: boolean
  scheduleCron?: string
  lastTriggeredAt?: string
  createdAt: string
  updatedAt?: string
}

export interface TestPlanDetail {
  id: string
  name: string
  description?: string
  planType: string
  environmentId?: string
  scheduleEnabled: boolean
  scheduleCron?: string
  lastTriggeredAt?: string
  createdAt: string
  updatedAt?: string
  items: TestPlanItemRef[]
  taskResults: TestPlanResult[]
}

export interface TestPlanResult {
  taskId: string
  taskName: string
  status: string
  assertionResult?: string
  concurrency: number
  durationSeconds: number
  createdAt: string
  totalRequests?: number
  rps?: number
  meanResponseTime?: number
  p50?: number
  p95?: number
  p99?: number
  errorRate?: number
  errorCategories: ErrorCategoryStat[]
}

export interface InjectorItem {
  id: string
  name: string
  baseUrl: string
  status: string
  lastHeartbeat?: string
  systemCpu?: number
  processCpu?: number
  memUsedBytes?: number
  memTotalBytes?: number
  netRxBps?: number
  netTxBps?: number
  openFiles?: number
  createdAt: string
}

export interface TestPlanItemRef {
  id: string
  itemType: string
  refId: string
  refName: string
  seq: number
}

export interface TestDataItem {
  id: string
  name: string
  description?: string
  dataType: string
  contentLength: number
  createdAt: string
  updatedAt?: string
}

export interface TestDataDetail {
  id: string
  name: string
  description?: string
  dataType: string
  content: string
  createdAt: string
  updatedAt?: string
}

export interface CredentialItem {
  id: string
  name: string
  credentialType: string
  username?: string
  hasSecret: boolean
  description?: string
  endpoint?: string
  model?: string
  createdAt: string
  updatedAt?: string
}

export interface PlanItem {
  id: string
  name: string
  description?: string
  scriptId: string
  environmentId: string
  status: string
  targetP95?: number
  targetErrorRate?: number
  monitorBaseUrl?: string
  monitorQueries?: string
  testDataId?: string
  testDataName?: string
  runCount: number
  createdAt: string
  updatedAt?: string
}

export interface PlanDetail {
  id: string
  name: string
  description?: string
  scriptId: string
  environmentId: string
  status: string
  targetP95?: number
  targetErrorRate?: number
  monitorBaseUrl?: string
  monitorQueries?: string
  testDataId?: string
  testDataName?: string
  createdAt: string
  updatedAt?: string
  runs: TaskItem[]
}

export interface TrendPoint {
  taskId: string
  taskName: string
  createdAt: string
  concurrency: number
  durationSeconds: number
  rampSeconds: number
  min: number
  mean: number
  p50: number
  p90: number
  p95: number
  p99: number
  max: number
  totalRequests: number
  successCount: number
  errorCount: number
  errorRate: number
  rps: number
}

export interface TimeSeriesPoint {
  seq: number
  activeUsers: number
  rps: number
  latencyMs: number
  errorRate: number
}

export interface SystemMetricPoint {
  seq: number
  value: number
}

export interface SystemMetricSeries {
  metric: string
  points: SystemMetricPoint[]
}

// ------------------------------ 接口测试 ------------------------------

export interface ApiDefinition {
  id: string
  name: string
  method: string
  path: string
  serviceId?: string
  serviceName?: string
  directoryId?: string
  directoryName?: string
  description?: string
  headers?: string
  queryParams?: string
  body?: string
  preRequestScript?: string
  responseExtractors?: string
  createdAt: string
  updatedAt?: string
}

export interface ApiServiceItem {
  id: string
  name: string
  code?: string
  description?: string
  owner?: string
  apiCount: number
  directoryCount: number
  createdAt: string
  updatedAt?: string
}

export interface ApiDirectoryItem {
  id: string
  serviceId: string
  name: string
  apiCount: number
}

export interface ApiServiceEnvItem {
  id: string
  serviceId: string
  environmentId: string
  environmentName: string
  baseUrl?: string
  headers?: string
  updatedAt?: string
}

export interface ApiCollection {
  id: string
  name: string
  description?: string
  itemCount: number
  createdAt: string
  updatedAt?: string
}

export interface ApiCollectionItemRef {
  id: string
  apiId: string
  name: string
  method: string
  path: string
  seq: number
}

export interface ApiCollectionDetail {
  id: string
  name: string
  description?: string
  items: ApiCollectionItemRef[]
  variables: Record<string, string>
  lastRunAt?: string
  createdAt: string
  updatedAt?: string
}

export interface ApiCallResult {
  name: string
  method: string
  path: string
  status?: number
  durationMs: number
  passed: boolean
  error?: string
  responseSnippet?: string
  extracted?: Record<string, string>
  variables?: Record<string, string>
  warnings?: string[]
}

export interface ApiRun {
  id: string
  collectionId: string
  collectionName: string
  environmentId?: string
  status: string
  total: number
  passed: number
  failed: number
  durationMs: number
  results: ApiCallResult[]
  variables: Record<string, string>
  createdAt: string
}

export interface ApiRunSummary {
  id: string
  collectionId: string
  collectionName: string
  environmentId?: string
  status: string
  total: number
  passed: number
  failed: number
  durationMs: number
  createdAt: string
}

// ------------------------------ UI 测试 ------------------------------

export interface UiCase {
  id: string
  name: string
  description?: string
  browser: string
  steps?: string
  stepCount: number
  ciWebhook?: string
  ciEnabled: boolean
  executorType?: string
  runnerId?: string
  variables?: string
  createdAt: string
  updatedAt?: string
}

export interface UiStep {
  action: string
  selector?: string
  value?: string
  timeout?: number
}

export interface UiRun {
  id: string
  caseId: string
  caseName: string
  status: string
  triggerType: string
  message?: string
  runnerId?: string
  steps?: UiRunStep[]
  artifacts?: UiArtifact[]
  createdAt: string
  updatedAt?: string
}

export interface ApiImportResult {
  format: string
  serviceId: string
  serviceName: string
  total: number
  imported: number
  skipped: number
  directories: number
  errors: string[]
}

// ------------------------------ 大模型助手 ------------------------------

export interface AiToolTrace {
  name: string
  arguments: string
  result: string
  success: boolean
}

export interface AiChatMessage {
  role: 'user' | 'assistant'
  content: string
  tools?: AiToolTrace[]
}

export interface AiChatResult {
  content: string
  tools: AiToolTrace[]
}

export interface PerfGenerateResult {
  scriptId: string
  planId: string
  className: string
  script: string
  warnings: string[]
}

export interface UiRunStep {
  seq: number
  action?: string
  selector?: string
  value?: string
  status?: string
  durationMs?: number
  error?: string
}

export interface UiArtifact {
  type?: string
  name?: string
  path?: string
}

export interface UiRunnerItem {
  id: string
  name: string
  baseUrl: string
  status: string
  lastHeartbeat?: string
  browser?: string
  version?: string
  systemCpu?: number
  memUsedBytes?: number
  memTotalBytes?: number
  createdAt: string
}

export interface UiDebugStep {
  seq: number
  action?: string
  selector?: string
  value?: string
  status?: string
  durationMs?: number
  error?: string
  screenshot?: string
}

export interface UiDebugResult {
  mode: string
  status: string
  message?: string
  steps: UiDebugStep[]
}

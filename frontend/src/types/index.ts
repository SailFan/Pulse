export interface ScriptItem {
  id: string
  name: string
  description?: string
  lang: string
  currentVersion: number
  createdAt: string
  updatedAt?: string
  contentLength: number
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
  createdAt: string
}

export interface ErrorDetail {
  requestName: string
  statusCode: string
  message: string
  count: number
}

export interface DefectItem {
  id: string
  title: string
  description?: string
  severity: string
  status: string
  relatedTaskId?: string
  createdAt: string
  updatedAt?: string
}

export interface TestPlanItem {
  id: string
  name: string
  description?: string
  itemCount: number
  createdAt: string
  updatedAt?: string
}

export interface TestPlanDetail {
  id: string
  name: string
  description?: string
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

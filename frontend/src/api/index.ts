import http from './http'
import type {
  CredentialItem,
  DefectItem,
  EnvironmentItem,
  PlanDetail,
  PlanItem,
  ReportItem,
  ScriptDetail,
  ScriptItem,
  ScriptVersionItem,
  SystemMetricSeries,
  TaskItem,
  TestDataDetail,
  TestDataItem,
  TestPlanDetail,
  TestPlanItem,
  TimeSeriesPoint,
  TrendPoint
} from '../types'

export const api = {
  // 元信息
  getMeta: () => http.get<{ executorType: string }>('/meta').then((r) => r.data),
  switchExecutor: (executorType: string) =>
    http.post<{ executorType: string }>('/meta/executor', { executorType }).then((r) => r.data),

  // 缺陷
  listDefects: () => http.get<DefectItem[]>('/defects').then((r) => r.data),
  createDefect: (data: { title: string; description?: string; severity: string; status?: string; relatedTaskId?: string }) =>
    http.post<DefectItem>('/defects', data).then((r) => r.data),
  updateDefect: (id: string, data: { title: string; description?: string; severity: string; status?: string; relatedTaskId?: string }) =>
    http.put<DefectItem>(`/defects/${id}`, data).then((r) => r.data),
  deleteDefect: (id: string) => http.delete(`/defects/${id}`).then((r) => r.data),

  // 测试计划（跨类型编排）
  listTestPlans: () => http.get<TestPlanItem[]>('/test-plans').then((r) => r.data),
  getTestPlan: (id: string) => http.get<TestPlanDetail>(`/test-plans/${id}`).then((r) => r.data),
  createTestPlan: (data: { name: string; description?: string; scenarioIds?: string[] }) =>
    http.post<TestPlanItem>('/test-plans', data).then((r) => r.data),
  deleteTestPlan: (id: string) => http.delete(`/test-plans/${id}`).then((r) => r.data),

  // 测试数据
  listTestData: () => http.get<TestDataItem[]>('/test-data').then((r) => r.data),
  getTestData: (id: string) => http.get<TestDataDetail>(`/test-data/${id}`).then((r) => r.data),
  createTestData: (data: { name: string; description?: string; dataType: string; content?: string }) =>
    http.post<TestDataItem>('/test-data', data).then((r) => r.data),
  updateTestData: (id: string, data: { name: string; description?: string; dataType: string; content?: string }) =>
    http.put<TestDataItem>(`/test-data/${id}`, data).then((r) => r.data),
  deleteTestData: (id: string) => http.delete(`/test-data/${id}`).then((r) => r.data),

  // 凭证
  listCredentials: () => http.get<CredentialItem[]>('/credentials').then((r) => r.data),
  createCredential: (data: { name: string; credentialType: string; username?: string; secret?: string; description?: string }) =>
    http.post<CredentialItem>('/credentials', data).then((r) => r.data),
  updateCredential: (id: string, data: { name: string; credentialType: string; username?: string; secret?: string; description?: string }) =>
    http.put<CredentialItem>(`/credentials/${id}`, data).then((r) => r.data),
  deleteCredential: (id: string) => http.delete(`/credentials/${id}`).then((r) => r.data),
  runTestPlan: (id: string, data: { concurrency: number; durationSeconds: number; rampSeconds: number; loadModel?: string }) =>
    http.post<TaskItem[]>(`/test-plans/${id}/run`, data).then((r) => r.data),

  // 脚本
  listScripts: () => http.get<ScriptItem[]>('/scripts').then((r) => r.data),
  getScript: (id: string) => http.get<ScriptDetail>(`/scripts/${id}`).then((r) => r.data),
  createScript: (data: { name: string; description?: string; lang: string; content: string }) =>
    http.post<ScriptItem>('/scripts', data).then((r) => r.data),
  createScriptVersion: (id: string, data: { content: string; changeNote?: string }) =>
    http.post<ScriptItem>(`/scripts/${id}/versions`, data).then((r) => r.data),
  listScriptVersions: (id: string) =>
    http.get<ScriptVersionItem[]>(`/scripts/${id}/versions`).then((r) => r.data),

  // 环境
  listEnvironments: () => http.get<EnvironmentItem[]>('/environments').then((r) => r.data),
  createEnvironment: (data: {
    name: string
    type: string
    baseUrl: string
    description?: string
    headers?: string
    connectTimeoutMs?: number
    readTimeoutMs?: number
    credentialId?: string
  }) => http.post<EnvironmentItem>('/environments', data).then((r) => r.data),
  updateEnvironment: (id: string, data: {
    name: string
    type: string
    baseUrl: string
    description?: string
    headers?: string
    connectTimeoutMs?: number
    readTimeoutMs?: number
    credentialId?: string
  }) => http.put<EnvironmentItem>(`/environments/${id}`, data).then((r) => r.data),
  deleteEnvironment: (id: string) => http.delete(`/environments/${id}`).then((r) => r.data),

  // 任务
  listTasks: () => http.get<TaskItem[]>('/tasks').then((r) => r.data),
  getTask: (id: string) => http.get<TaskItem>(`/tasks/${id}`).then((r) => r.data),
  submitTask: (data: {
    name: string
    scriptId: string
    environmentId: string
    concurrency: number
    durationSeconds: number
    rampSeconds: number
    planId?: string
    targetP95?: number
    targetErrorRate?: number
    loadModel?: string
    targetRps?: number
    stepUsers?: number
    stepDurationSeconds?: number
    monitorBaseUrl?: string
    monitorQueries?: string
  }) => http.post<TaskItem>('/tasks', data).then((r) => r.data),
  stopTask: (id: string) => http.post<TaskItem>(`/tasks/${id}/stop`).then((r) => r.data),
  getTaskLogs: (id: string, tail = 0) =>
    http.get<string>(`/tasks/${id}/logs`, { params: { tail } }).then((r) => r.data),

  // 测试计划
  listPlans: () => http.get<PlanItem[]>('/plans').then((r) => r.data),
  createPlan: (data: {
    name: string
    description?: string
    scriptId: string
    environmentId: string
    targetP95?: number
    targetErrorRate?: number
    monitorBaseUrl?: string
    monitorQueries?: string
    testDataId?: string
  }) => http.post<PlanItem>('/plans', data).then((r) => r.data),
  getPlan: (id: string) => http.get<PlanDetail>(`/plans/${id}`).then((r) => r.data),
  getPlanTrend: (id: string) => http.get<TrendPoint[]>(`/plans/${id}/trend`).then((r) => r.data),
  runPlan: (id: string, data: {
    name: string
    concurrency: number
    durationSeconds: number
    rampSeconds: number
    loadModel?: string
    targetRps?: number
    stepUsers?: number
    stepDurationSeconds?: number
  }) => http.post<TaskItem>(`/plans/${id}/runs`, data).then((r) => r.data),

  // 报告
  getReport: (taskId: string) => http.get<ReportItem>(`/reports/${taskId}`).then((r) => r.data),
  getReportTimeSeries: (taskId: string) =>
    http.get<TimeSeriesPoint[]>(`/reports/${taskId}/timeseries`).then((r) => r.data),
  getReportSystemMetrics: (taskId: string) =>
    http.get<SystemMetricSeries[]>(`/reports/${taskId}/system-metrics`).then((r) => r.data),
  reportHtmlUrl: (taskId: string) => `/api/reports/${taskId}/html`
}

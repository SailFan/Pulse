import http from './http'
import type {
  AiChatResult,
  ApiCallResult,
  ApiCollection,
  ApiCollectionDetail,
  ApiDefinition,
  ApiDirectoryItem,
  ApiImportResult,
  ApiRun,
  ApiRunSummary,
  ApiServiceEnvItem,
  ApiServiceItem,
  CredentialItem,
  EnvironmentItem,
  PerfGenerateResult,
  InjectorItem,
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
  TrendPoint,
  UiCase,
  UiDebugResult,
  UiRun,
  UiRunnerItem
} from '../types'

export const api = {
  // 元信息
  getMeta: () => http.get<{ executorType: string }>('/meta').then((r) => r.data),
  switchExecutor: (executorType: string) =>
    http.post<{ executorType: string }>('/meta/executor', { executorType }).then((r) => r.data),

  // 测试计划（跨类型编排）
  listTestPlans: () => http.get<TestPlanItem[]>('/test-plans').then((r) => r.data),
  getTestPlan: (id: string) => http.get<TestPlanDetail>(`/test-plans/${id}`).then((r) => r.data),
  createTestPlan: (data: {
    name: string
    description?: string
    environmentId?: string
    scenarioIds?: string[]
    items?: { itemType: string; refId: string }[]
  }) => http.post<TestPlanItem>('/test-plans', data).then((r) => r.data),
  deleteTestPlan: (id: string) => http.delete(`/test-plans/${id}`).then((r) => r.data),
  scheduleTestPlan: (id: string, data: { enabled: boolean; cron?: string }) =>
    http.put<TestPlanItem>(`/test-plans/${id}/schedule`, data).then((r) => r.data),

  // 接口管理
  listApiDefs: () => http.get<ApiDefinition[]>('/api-defs').then((r) => r.data),
  getApiDef: (id: string) => http.get<ApiDefinition>(`/api-defs/${id}`).then((r) => r.data),
  createApiDef: (data: Partial<ApiDefinition>) =>
    http.post<ApiDefinition>('/api-defs', data).then((r) => r.data),
  updateApiDef: (id: string, data: Partial<ApiDefinition>) =>
    http.put<ApiDefinition>(`/api-defs/${id}`, data).then((r) => r.data),
  deleteApiDef: (id: string) => http.delete(`/api-defs/${id}`).then((r) => r.data),
  debugApiDef: (id: string, environmentId?: string) =>
    http.post<ApiCallResult>(`/api-defs/${id}/debug`, null, { params: { environmentId } }).then((r) => r.data),
  importApis: (data: { fileName?: string; content: string; serviceId?: string; environmentId?: string }) =>
    http.post<ApiImportResult>('/api-defs/import', data).then((r) => r.data),
  generatePerfScenario: (id: string, data: { name?: string; environmentId: string; targetP95?: number; targetErrorRate?: number; testDataId?: string }) =>
    http.post<PerfGenerateResult>(`/api-defs/${id}/perf-scenario`, data).then((r) => r.data),

  // 大模型助手
  aiChat: (data: { credentialId: string; messages: { role: string; content: string }[] }) =>
    http.post<AiChatResult>('/ai/chat', data, { timeout: 300000 }).then((r) => r.data),

  // 服务 / 目录 / 服务环境配置
  listApiServices: () => http.get<ApiServiceItem[]>('/api-services').then((r) => r.data),
  createApiService: (data: { name: string; code?: string; description?: string; owner?: string }) =>
    http.post<ApiServiceItem>('/api-services', data).then((r) => r.data),
  updateApiService: (id: string, data: { name: string; code?: string; description?: string; owner?: string }) =>
    http.put<ApiServiceItem>(`/api-services/${id}`, data).then((r) => r.data),
  deleteApiService: (id: string) => http.delete(`/api-services/${id}`).then((r) => r.data),
  listApiDirectories: (serviceId: string) =>
    http.get<ApiDirectoryItem[]>(`/api-services/${serviceId}/directories`).then((r) => r.data),
  createApiDirectory: (serviceId: string, name: string) =>
    http.post<ApiDirectoryItem>(`/api-services/${serviceId}/directories`, { name }).then((r) => r.data),
  deleteApiDirectory: (directoryId: string) =>
    http.delete(`/api-services/directories/${directoryId}`).then((r) => r.data),
  listApiServiceEnvs: (serviceId: string) =>
    http.get<ApiServiceEnvItem[]>(`/api-services/${serviceId}/envs`).then((r) => r.data),
  upsertApiServiceEnv: (serviceId: string, data: { environmentId: string; baseUrl?: string; headers?: string }) =>
    http.post<ApiServiceEnvItem>(`/api-services/${serviceId}/envs`, data).then((r) => r.data),

  // 用例集合
  listApiCollections: () => http.get<ApiCollection[]>('/api-collections').then((r) => r.data),
  getApiCollection: (id: string) => http.get<ApiCollectionDetail>(`/api-collections/${id}`).then((r) => r.data),
  createApiCollection: (data: { name: string; description?: string }) =>
    http.post<ApiCollection>('/api-collections', data).then((r) => r.data),
  updateApiCollection: (id: string, data: { name: string; description?: string }) =>
    http.put<ApiCollection>(`/api-collections/${id}`, data).then((r) => r.data),
  deleteApiCollection: (id: string) => http.delete(`/api-collections/${id}`).then((r) => r.data),
  addApiCollectionItems: (id: string, apiIds: string[]) =>
    http.post<ApiCollectionDetail>(`/api-collections/${id}/items`, { apiIds }).then((r) => r.data),
  removeApiCollectionItem: (id: string, itemId: string) =>
    http.delete(`/api-collections/${id}/items/${itemId}`).then((r) => r.data),
  runApiCollection: (id: string, environmentId?: string) =>
    http.post<ApiRun>(`/api-collections/${id}/run`, { environmentId }).then((r) => r.data),
  listApiRuns: (collectionId?: string) =>
    http.get<ApiRunSummary[]>('/api-collections/runs', { params: { collectionId } }).then((r) => r.data),

  // UI 测试
  listUiCases: () => http.get<UiCase[]>('/ui-cases').then((r) => r.data),
  getUiCase: (id: string) => http.get<UiCase>(`/ui-cases/${id}`).then((r) => r.data),
  createUiCase: (data: Partial<UiCase>) => http.post<UiCase>('/ui-cases', data).then((r) => r.data),
  updateUiCase: (id: string, data: Partial<UiCase>) =>
    http.put<UiCase>(`/ui-cases/${id}`, data).then((r) => r.data),
  deleteUiCase: (id: string) => http.delete(`/ui-cases/${id}`).then((r) => r.data),
  triggerUiCase: (id: string, data: { environmentId?: string; triggerType?: string; runnerId?: string }) =>
    http.post<UiRun>(`/ui-cases/${id}/trigger`, data).then((r) => r.data),
  listUiRuns: (caseId?: string) =>
    http.get<UiRun[]>('/ui-cases/runs', { params: { caseId } }).then((r) => r.data),
  debugUiCase: (data: { browser?: string; steps: string; variables?: string; baseUrl?: string; runnerId?: string }) =>
    http.post<UiDebugResult>('/ui-cases/debug', data, { timeout: 150000 }).then((r) => r.data),

  // UI Runner 管理
  listUiRunners: () => http.get<UiRunnerItem[]>('/ui-runners').then((r) => r.data),
  createUiRunner: (data: { name: string; baseUrl: string }) =>
    http.post<UiRunnerItem>('/ui-runners', data).then((r) => r.data),
  updateUiRunner: (id: string, data: { name: string; baseUrl: string }) =>
    http.put<UiRunnerItem>(`/ui-runners/${id}`, data).then((r) => r.data),
  deleteUiRunner: (id: string) => http.delete(`/ui-runners/${id}`).then((r) => r.data),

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
  createCredential: (data: { name: string; credentialType: string; username?: string; secret?: string; description?: string; endpoint?: string; model?: string }) =>
    http.post<CredentialItem>('/credentials', data).then((r) => r.data),
  updateCredential: (id: string, data: { name: string; credentialType: string; username?: string; secret?: string; description?: string; endpoint?: string; model?: string }) =>
    http.put<CredentialItem>(`/credentials/${id}`, data).then((r) => r.data),
  deleteCredential: (id: string) => http.delete(`/credentials/${id}`).then((r) => r.data),

  // Injector
  listInjectors: () => http.get<InjectorItem[]>('/injectors').then((r) => r.data),
  createInjector: (data: { name: string; baseUrl: string }) =>
    http.post<InjectorItem>('/injectors', data).then((r) => r.data),
  updateInjector: (id: string, data: { name: string; baseUrl: string }) =>
    http.put<InjectorItem>(`/injectors/${id}`, data).then((r) => r.data),
  deleteInjector: (id: string) => http.delete(`/injectors/${id}`).then((r) => r.data),
  runTestPlan: (id: string, data: { concurrency: number; durationSeconds: number; rampSeconds: number; loadModel?: string; environmentId?: string }) =>
    http.post<TaskItem[]>(`/test-plans/${id}/run`, data).then((r) => r.data),
  aiAnalyzeTestPlan: (id: string, credentialId: string, taskIds?: string[]) =>
    http.post<{ analysis: string }>(`/test-plans/${id}/ai-analyze`, { credentialId, taskIds }).then((r) => r.data),

  // 脚本
  listScripts: () => http.get<ScriptItem[]>('/scripts').then((r) => r.data),
  getScript: (id: string) => http.get<ScriptDetail>(`/scripts/${id}`).then((r) => r.data),
  createScript: (data: { name: string; description?: string; lang: string; content: string }) =>
    http.post<ScriptItem>('/scripts', data).then((r) => r.data),
  createScriptVersion: (id: string, data: { content: string; changeNote?: string }) =>
    http.post<ScriptItem>(`/scripts/${id}/versions`, data).then((r) => r.data),
  bindScriptData: (id: string, data: { testDataId?: string; feederStrategy?: string }) =>
    http.put<ScriptItem>(`/scripts/${id}/binding`, data).then((r) => r.data),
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
    variables?: string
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
    variables?: string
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
  deleteTask: (id: string) => http.delete(`/tasks/${id}`).then((r) => r.data),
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

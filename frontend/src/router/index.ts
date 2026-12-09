import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/plans' },

    // 大模型助手
    { path: '/ai-chat', name: 'ai-chat', component: () => import('../views/AiChat.vue'), meta: { title: 'AI 助手' } },

    // 横切：跨类型测试计划
    { path: '/test-plans', name: 'test-plans', component: () => import('../views/TestPlanList.vue') },
    { path: '/test-plans/:id', name: 'test-plan-detail', component: () => import('../views/TestPlanDetail.vue'), props: true },

    // 竖切：接口测试
    { path: '/interfaces', name: 'interfaces', component: () => import('../views/ApiDefinitionList.vue'), meta: { title: '接口管理' } },
    { path: '/collections', name: 'collections', component: () => import('../views/ApiCollectionList.vue'), meta: { title: '用例集合' } },

    // 竖切：性能测试
    { path: '/plans', name: 'plans', component: () => import('../views/PlanList.vue') },
    { path: '/plans/:id', name: 'plan-detail', component: () => import('../views/PlanDetail.vue'), props: true },
    { path: '/tasks', name: 'dashboard', component: () => import('../views/Dashboard.vue') },
    { path: '/tasks/:id', name: 'task-detail', component: () => import('../views/TaskDetail.vue'), props: true },
    { path: '/tasks/:id/report', name: 'report', component: () => import('../views/ReportView.vue'), props: true },

    // 竖切：UI 测试
    { path: '/ui-tests', name: 'ui-tests', component: () => import('../views/UiTestList.vue'), meta: { title: 'UI 测试' } },

    // 横切：公共资源
    { path: '/scripts', name: 'scripts', component: () => import('../views/ScriptList.vue') },
    { path: '/environments', name: 'environments', component: () => import('../views/EnvironmentList.vue') },
    { path: '/test-data', name: 'test-data', component: () => import('../views/TestDataList.vue') },
    { path: '/credentials', name: 'credentials', component: () => import('../views/CredentialList.vue') },
    { path: '/injectors', name: 'injectors', component: () => import('../views/InjectorList.vue') },
    { path: '/ui-runners', name: 'ui-runners', component: () => import('../views/UiRunnerList.vue') }
  ]
})

export default router

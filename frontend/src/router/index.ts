import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/plans' },

    // 横切：跨类型测试计划
    { path: '/test-plans', name: 'test-plans', component: () => import('../views/TestPlanList.vue') },
    { path: '/test-plans/:id', name: 'test-plan-detail', component: () => import('../views/TestPlanDetail.vue'), props: true },

    // 竖切：接口测试（占位）
    { path: '/api-tests', name: 'api-tests', component: () => import('../views/Placeholder.vue'), meta: { title: '接口测试' } },

    // 竖切：性能测试
    { path: '/plans', name: 'plans', component: () => import('../views/PlanList.vue') },
    { path: '/plans/:id', name: 'plan-detail', component: () => import('../views/PlanDetail.vue'), props: true },
    { path: '/tasks', name: 'dashboard', component: () => import('../views/Dashboard.vue') },
    { path: '/tasks/:id', name: 'task-detail', component: () => import('../views/TaskDetail.vue'), props: true },
    { path: '/tasks/:id/report', name: 'report', component: () => import('../views/ReportView.vue'), props: true },

    // 竖切：UI 测试（占位）
    { path: '/ui-tests', name: 'ui-tests', component: () => import('../views/Placeholder.vue'), meta: { title: 'UI 测试' } },

    // 横切：缺陷管理
    { path: '/defects', name: 'defects', component: () => import('../views/Defects.vue') },

    // 横切：公共资源
    { path: '/scripts', name: 'scripts', component: () => import('../views/ScriptList.vue') },
    { path: '/environments', name: 'environments', component: () => import('../views/EnvironmentList.vue') },
    { path: '/test-data', name: 'test-data', component: () => import('../views/TestDataList.vue') },
    { path: '/credentials', name: 'credentials', component: () => import('../views/CredentialList.vue') }
  ]
})

export default router

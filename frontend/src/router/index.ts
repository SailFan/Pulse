import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/plans' },
    { path: '/tasks', name: 'dashboard', component: () => import('../views/Dashboard.vue') },
    { path: '/plans', name: 'plans', component: () => import('../views/PlanList.vue') },
    { path: '/plans/:id', name: 'plan-detail', component: () => import('../views/PlanDetail.vue'), props: true },
    { path: '/scripts', name: 'scripts', component: () => import('../views/ScriptList.vue') },
    { path: '/environments', name: 'environments', component: () => import('../views/EnvironmentList.vue') },
    { path: '/tasks/:id', name: 'task-detail', component: () => import('../views/TaskDetail.vue'), props: true },
    { path: '/tasks/:id/report', name: 'report', component: () => import('../views/ReportView.vue'), props: true }
  ]
})

export default router

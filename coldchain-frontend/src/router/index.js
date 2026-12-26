import { createRouter, createWebHistory } from 'vue-router'
import { getToken, isTokenValid, removeToken } from '@/utils/auth'
import { notifySessionExpired } from '@/utils/session'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/Login.vue'),
    meta: { public: true }
  },
  {
    path: '/',
    component: () => import('@/layout/MainLayout.vue'),
    redirect: '/dashboard',
    children: [
      { path: 'dashboard', name: 'Dashboard', component: () => import('@/views/Dashboard.vue'), meta: { title: '概览', group: '基础数据' } },
      { path: 'batch', name: 'Batch', component: () => import('@/views/Batch.vue'), meta: { title: '批次管理', group: '基础数据' } },
      { path: 'order', name: 'Order', component: () => import('@/views/Order.vue'), meta: { title: '运输订单', group: '基础数据' } },
      { path: 'vehicle', name: 'Vehicle', component: () => import('@/views/Vehicle.vue'), meta: { title: '车辆信息', group: '基础数据' } },
      { path: 'driver', name: 'Driver', component: () => import('@/views/Driver.vue'), meta: { title: '司机信息', group: '基础数据' } },
      { path: 'task', name: 'Task', component: () => import('@/views/Task.vue'), meta: { title: '运输任务', group: '基础数据' } },
      { path: 'exception', name: 'Exception', component: () => import('@/views/Exception.vue'), meta: { title: '质量异常', group: '基础数据' } },
      { path: 'threshold', name: 'Threshold', component: () => import('@/views/Threshold.vue'), meta: { title: '温度阈值配置', group: '基础数据' } },
      { path: 'data-import', name: 'DataImport', component: () => import('@/views/DataImport.vue'), meta: { title: '数据导入', group: '数据处理' } },
      { path: 'analysis', name: 'Analysis', component: () => import('@/views/Analysis.vue'), meta: { title: '指标分析', group: '分析洞察' } },
      { path: 'tracking', name: 'Tracking', component: () => import('@/views/Tracking.vue'), meta: { title: '批次追踪', group: '分析洞察' } },
      { path: 'ai-report', name: 'AiReport', component: () => import('@/views/AiReport.vue'), meta: { title: 'AI报告', group: '分析洞察' } },
      { path: 'export', name: 'Export', component: () => import('@/views/Export.vue'), meta: { title: '结果导出', group: '分析洞察' } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/dashboard' }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to, from, next) => {
  const token = getToken()
  const valid = !!token && isTokenValid(token)
  if (to.meta.public) {
    if (valid && to.path === '/login') {
      next('/dashboard')
    } else {
      next()
    }
    return
  }
  if (!valid) {
    // 存在 token 但已过期/损坏时给出提示，首次未登录则直接跳转
    if (token) {
      removeToken()
      notifySessionExpired()
    }
    next('/login')
    return
  }
  next()
})

export default router

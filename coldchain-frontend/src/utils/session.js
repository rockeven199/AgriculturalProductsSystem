import { ElMessage } from 'element-plus'
import { removeToken } from './auth'

let notified = false

/**
 * 统一的登录失效提示（并发请求下只提示一次）
 */
export function notifySessionExpired() {
  if (notified) return
  notified = true
  ElMessage.error('登录状态失效，请重新登录')
  setTimeout(() => {
    notified = false
  }, 3000)
}

/**
 * 清理登录状态并跳转登录页
 * 动态引入 router，避免 router -> session -> router 的循环依赖
 */
export async function expireSession() {
  removeToken()
  notifySessionExpired()
  const { default: router } = await import('@/router')
  if (router.currentRoute.value.path !== '/login') {
    router.replace('/login').catch(() => {})
  }
}

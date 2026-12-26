const TOKEN_KEY = 'coldchain_token'
const USER_KEY = 'coldchain_user'

export function getToken() {
  return localStorage.getItem(TOKEN_KEY)
}

export function setToken(token) {
  localStorage.setItem(TOKEN_KEY, token)
}

export function removeToken() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

export function getUser() {
  const raw = localStorage.getItem(USER_KEY)
  try {
    return raw ? JSON.parse(raw) : null
  } catch (e) {
    return null
  }
}

export function setUser(user) {
  localStorage.setItem(USER_KEY, JSON.stringify(user))
}

/**
 * 校验本地 JWT 是否仍在有效期内（本地快速检查，服务端仍会再校验）
 */
export function isTokenValid(token = getToken()) {
  if (!token) return false
  const parts = token.split('.')
  if (parts.length !== 3) return false
  try {
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/')
    const json = decodeURIComponent(
      atob(base64).split('').map(c => '%' + ('00' + c.charCodeAt(0).toString(16)).slice(-2)).join('')
    )
    const payload = JSON.parse(json)
    if (!payload.exp) return true
    // 预留 5 秒余量，避免边界时刻请求被服务端拒绝
    return payload.exp * 1000 > Date.now() + 5000
  } catch (e) {
    return false
  }
}

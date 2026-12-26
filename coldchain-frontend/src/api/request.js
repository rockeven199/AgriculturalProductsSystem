import axios from 'axios'
import { ElMessage } from 'element-plus'
import { getToken, removeToken } from '@/utils/auth'
import router from '@/router'

const request = axios.create({
  baseURL: '/api',
  timeout: 180000
})

// 请求拦截: 塞入 JWT
request.interceptors.request.use(
  (config) => {
    const token = getToken()
    if (token) {
      config.headers.Authorization = 'Bearer ' + token
    }
    return config
  },
  (error) => Promise.reject(error)
)

// 响应拦截: 统一处理业务码与 401
request.interceptors.response.use(
  (response) => {
    const res = response.data
    // 二进制流(导出文件)直接返回
    if (response.config.responseType === 'blob') {
      return response
    }
    if (res.code !== undefined && res.code !== 200) {
      ElMessage.error(res.message || '请求失败')
      return Promise.reject(new Error(res.message || 'Error'))
    }
    return res
  },
  (error) => {
    const status = error.response && error.response.status
    if (status === 401) {
      ElMessage.error('登录已过期, 请重新登录')
      removeToken()
      router.push('/login')
    } else if (status >= 500) {
      ElMessage.error('服务器异常: ' + (error.response.data && error.response.data.message || error.message))
    } else if (status === 403) {
      ElMessage.error('无权限执行此操作')
    } else {
      ElMessage.error(error.message || '网络异常')
    }
    return Promise.reject(error)
  }
)

export default request

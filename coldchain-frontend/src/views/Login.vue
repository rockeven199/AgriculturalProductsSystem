<template>
  <div class="login-page">
    <div class="login-card">
      <div class="login-header">
        <el-icon :size="32" color="#2E5C8A"><IceCream /></el-icon>
        <h1>冷链运输质量分析系统</h1>
        <p>冷链运输质量分析平台</p>
      </div>
      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-position="top"
        @keyup.enter="onSubmit"
      >
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" placeholder="请输入用户名" :prefix-icon="User" size="large" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input v-model="form.password" type="password" placeholder="请输入密码" :prefix-icon="Lock" size="large" show-password />
        </el-form-item>
        <el-button type="primary" size="large" :loading="loading" style="width:100%" @click="onSubmit">
          登 录
        </el-button>
      </el-form>
      <div class="login-tip">
        <span>演示账号: admin / 123456 (系统管理员) · operator / 123456 (业务操作员)</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { authApi } from '@/api/modules'
import { setToken, setUser } from '@/utils/auth'

const router = useRouter()
const formRef = ref()
const loading = ref(false)
const form = reactive({ username: 'admin', password: '123456' })
const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function onSubmit() {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    loading.value = true
    try {
      const res = await authApi.login(form)
      const data = res.data
      setToken(data.token)
      setUser({ userId: data.userId, username: data.username, realName: data.realName, role: data.role })
      ElMessage.success('登录成功')
      router.push('/dashboard')
    } catch (e) {
      // 拦截器已提示
    } finally {
      loading.value = false
    }
  })
}
</script>

<style scoped>
.login-page {
  height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--bg-page);
}
.login-card {
  width: 400px;
  background: #fff;
  border-radius: var(--radius);
  box-shadow: 0 2px 16px rgba(0, 0, 0, 0.06);
  border: 1px solid var(--border);
  padding: 40px 32px 32px;
}
.login-header {
  text-align: center;
  margin-bottom: 28px;
}
.login-header h1 {
  font-size: 20px;
  color: var(--text);
  margin: 12px 0 4px;
}
.login-header p {
  font-size: 12px;
  color: var(--text-placeholder);
}
.login-tip {
  margin-top: 16px;
  font-size: 12px;
  color: var(--text-placeholder);
  text-align: center;
  line-height: 1.6;
}
</style>

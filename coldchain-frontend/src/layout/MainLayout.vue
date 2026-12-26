<template>
  <el-container class="layout">
    <el-aside :width="collapsed ? '64px' : '220px'" class="aside">
      <div class="logo">
        <el-icon :size="20"><IceCream /></el-icon>
        <span v-show="!collapsed" class="logo-text">冷链质量分析</span>
      </div>
      <el-scrollbar>
        <el-menu
          :default-active="activeMenu"
          :collapse="collapsed"
          :collapse-transition="false"
          router
          class="side-menu"
        >
          <template v-for="group in groupedRoutes" :key="group.name">
            <el-sub-menu :index="group.name">
              <template #title>
                <el-icon><component :is="group.icon" /></el-icon>
                <span>{{ group.name }}</span>
              </template>
              <el-menu-item
                v-for="r in group.children"
                :key="r.path"
                :index="'/' + r.path"
              >
                <el-icon><component :is="r.icon" /></el-icon>
                <template #title>{{ r.title }}</template>
              </el-menu-item>
            </el-sub-menu>
          </template>
        </el-menu>
      </el-scrollbar>
    </el-aside>

    <el-container>
      <el-header class="header">
        <div class="header-left">
          <el-icon class="collapse-btn" :size="20" @click="collapsed = !collapsed">
            <Fold v-if="!collapsed" />
            <Expand v-else />
          </el-icon>
          <el-breadcrumb separator="/">
            <el-breadcrumb-item :to="{ path: '/dashboard' }">首页</el-breadcrumb-item>
            <el-breadcrumb-item>{{ currentTitle }}</el-breadcrumb-item>
          </el-breadcrumb>
        </div>
        <div class="header-right">
          <el-dropdown @command="onCommand">
            <span class="user-info">
              <el-icon><UserFilled /></el-icon>
              <span class="user-name">{{ user?.realName || user?.username || '用户' }}</span>
              <el-tag size="small" type="info" effect="plain">{{ roleText }}</el-tag>
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="logout">
                  <el-icon><SwitchButton /></el-icon>退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="main">
        <router-view v-slot="{ Component }">
          <component :is="Component" />
        </router-view>
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getUser, removeToken, isTokenValid } from '@/utils/auth'
import { expireSession } from '@/utils/session'

const route = useRoute()
const router = useRouter()
const collapsed = ref(false)
const user = getUser()

let sessionTimer = null

function checkSession() {
  if (!isTokenValid()) {
    expireSession()
  }
}

onMounted(() => {
  checkSession()
  sessionTimer = setInterval(checkSession, 30000)
})

onUnmounted(() => {
  if (sessionTimer) clearInterval(sessionTimer)
})

const routeMeta = [
  { path: 'dashboard', title: '概览', group: '冷链数据', icon: 'DataAnalysis' },
  { path: 'batch', title: '批次管理', group: '冷链数据', icon: 'Box' },
  { path: 'order', title: '运输订单', group: '冷链数据', icon: 'Document' },
  { path: 'vehicle', title: '车辆信息', group: '冷链数据', icon: 'Van' },
  { path: 'driver', title: '司机信息', group: '冷链数据', icon: 'User' },
  { path: 'task', title: '运输任务', group: '冷链数据', icon: 'Files' },
  { path: 'exception', title: '质量异常', group: '冷链数据', icon: 'Warning' },
  { path: 'threshold', title: '温度阈值配置', group: '冷链数据', icon: 'Setting' },
  { path: 'data-import', title: '数据导入', group: '数据处理', icon: 'Upload' },
  { path: 'analysis', title: '指标分析', group: '分析洞察', icon: 'TrendCharts' },
  { path: 'tracking', title: '批次追踪', group: '分析洞察', icon: 'Position' },
  { path: 'ai-report', title: 'AI报告', group: '分析洞察', icon: 'MagicStick' },
  { path: 'export', title: '结果导出', group: '分析洞察', icon: 'Download' }
]

const groupIcons = {
  '冷链数据': 'Folder',
  '数据处理': 'Operation',
  '分析洞察': 'DataLine'
}

const groupedRoutes = computed(() => {
  const map = {}
  for (const r of routeMeta) {
    if (!map[r.group]) map[r.group] = { name: r.group, icon: groupIcons[r.group] || 'Folder', children: [] }
    map[r.group].children.push(r)
  }
  return Object.values(map)
})

const activeMenu = computed(() => route.path)
const currentTitle = computed(() => {
  const r = routeMeta.find(x => '/' + x.path === route.path)
  return r ? r.title : ''
})

const roleText = computed(() => {
  const role = user?.role
  if (role === 'ADMIN') return '系统管理员'
  if (role === 'BUSINESS') return '业务操作员'
  return role || ''
})

function onCommand(cmd) {
  if (cmd === 'logout') {
    ElMessageBox.confirm('确定退出登录吗?', '提示', { type: 'warning' })
      .then(() => {
        removeToken()
        ElMessage.success('已退出登录')
        router.push('/login')
      })
      .catch(() => {})
  }
}
</script>

<style scoped>
.layout {
  height: 100vh;
}
.aside {
  background: var(--primary);
  transition: width 0.2s;
  overflow: hidden;
}
.logo {
  height: 56px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: #fff;
  font-size: 16px;
  font-weight: 600;
  background: var(--primary-dark);
}
.logo-text {
  white-space: nowrap;
}
.side-menu {
  border-right: none;
  background: var(--primary);
}
.side-menu:not(.el-menu--collapse) {
  width: 220px;
}
:deep(.el-menu) {
  background: var(--primary);
}
:deep(.el-menu .el-sub-menu__title),
:deep(.el-menu .el-menu-item) {
  color: rgba(255, 255, 255, 0.75);
}
:deep(.el-menu .el-menu-item:hover),
:deep(.el-menu .el-sub-menu__title:hover) {
  background: rgba(255, 255, 255, 0.08);
  color: #fff;
}
:deep(.el-menu .el-menu-item.is-active) {
  background: rgba(255, 255, 255, 0.15);
  color: #fff;
  font-weight: 600;
  border-left: 3px solid #fff;
  padding-left: 17px;
}
:deep(.el-menu .el-sub-menu .el-menu-item) {
  background: var(--primary-dark);
}
.header {
  background: #fff;
  border-bottom: 1px solid var(--border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 56px;
}
.header-left {
  display: flex;
  align-items: center;
  gap: 16px;
}
.collapse-btn {
  cursor: pointer;
  color: var(--text-secondary);
}
.collapse-btn:hover {
  color: var(--primary);
}
.user-info {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  color: var(--text);
}
.user-name {
  font-weight: 500;
}
.main {
  background: var(--bg-page);
  padding: 16px;
  overflow-y: auto;
}
</style>

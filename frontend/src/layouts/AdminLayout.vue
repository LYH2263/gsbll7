<template>
  <el-container class="h-screen bg-gray-100">
    <el-aside width="240px" class="bg-gray-900 text-white flex flex-col transition-all duration-300">
      <div class="h-16 flex items-center justify-center border-b border-gray-800 bg-gray-900">
        <span class="text-white text-lg font-bold tracking-wider flex items-center">
          <el-icon class="mr-2 text-blue-500"><Management /></el-icon> 黄山·管理后台
        </span>
      </div>
      
      <el-menu
        :default-active="activeMenu"
        class="border-r-0 flex-grow py-4"
        router
        text-color="#9ca3af"
        active-text-color="#ffffff"
        background-color="#111827"
      >
        <el-menu-item index="/admin/dashboard">
          <el-icon><DataBoard /></el-icon>
          <span>控制台</span>
        </el-menu-item>
        
        <el-menu-item index="/admin/attractions">
          <el-icon><Location /></el-icon>
          <span>景点管理</span>
        </el-menu-item>

        <el-menu-item index="/admin/routes">
          <el-icon><Guide /></el-icon>
          <span>路线管理</span>
        </el-menu-item>
        
        <el-menu-item index="/admin/users">
          <el-icon><User /></el-icon>
          <span>用户管理</span>
        </el-menu-item>
        
        <el-menu-item index="/admin/bookings">
          <el-icon><List /></el-icon>
          <span>预订/订单</span>
        </el-menu-item>

        <el-sub-menu index="review-ops">
          <template #title>
            <el-icon><ChatDotRound /></el-icon>
            <span>评价运营</span>
          </template>
          <el-menu-item index="/admin/reviews">
            <el-icon><Checked /></el-icon>
            <span>评价审核</span>
          </el-menu-item>
          <el-menu-item index="/admin/review-reports">
            <el-icon><Warning /></el-icon>
            <span>举报处理</span>
          </el-menu-item>
          <el-menu-item index="/admin/reply-templates">
            <el-icon><Document /></el-icon>
            <span>回复模板</span>
          </el-menu-item>
          <el-menu-item index="/admin/sensitive-words">
            <el-icon><Lock /></el-icon>
            <span>敏感词库</span>
          </el-menu-item>
        </el-sub-menu>

        <el-sub-menu index="review-analytics">
          <template #title>
            <el-icon><TrendCharts /></el-icon>
            <span>数据分析</span>
          </template>
          <el-menu-item index="/admin/review-dashboard">
            <el-icon><DataAnalysis /></el-icon>
            <span>运营总览</span>
          </el-menu-item>
          <el-menu-item index="/admin/review-ranking">
            <el-icon><Trophy /></el-icon>
            <span>口碑排行</span>
          </el-menu-item>
          <el-menu-item index="/admin/negative-reviews">
            <el-icon><CircleClose /></el-icon>
            <span>差评治理</span>
          </el-menu-item>
          <el-menu-item index="/admin/weekly-reports">
            <el-icon><Calendar /></el-icon>
            <span>自动周报</span>
          </el-menu-item>
        </el-sub-menu>

        <el-sub-menu index="review-content">
          <template #title>
            <el-icon><Promotion /></el-icon>
            <span>内容与激励</span>
          </template>
          <el-menu-item index="/admin/featured-reviews">
            <el-icon><StarFilled /></el-icon>
            <span>精选配置</span>
          </el-menu-item>
          <el-menu-item index="/admin/review-tasks">
            <el-icon><Finished /></el-icon>
            <span>改善任务</span>
          </el-menu-item>
          <el-menu-item index="/admin/admin-notifications">
            <el-icon><BellFilled /></el-icon>
            <span>通知中心</span>
          </el-menu-item>
        </el-sub-menu>

        <div class="my-4 border-t border-gray-800"></div>

        <el-menu-item index="/" target="_blank">
          <el-icon><Monitor /></el-icon>
          <span>前台首页</span>
        </el-menu-item>
      </el-menu>
      
      <div class="p-4 border-t border-gray-800">
        <div class="flex items-center gap-3 mb-4 px-2">
          <el-avatar :size="32" class="bg-blue-600">A</el-avatar>
          <div>
            <div class="text-sm font-medium text-white">Administrator</div>
            <div class="text-xs text-gray-500">Super Admin</div>
          </div>
        </div>
        <el-button type="danger" plain size="small" class="w-full" @click="handleLogout">
          退出登录
        </el-button>
      </div>
    </el-aside>
    
    <el-container class="flex-col h-screen overflow-hidden">
      <el-header class="bg-white h-16 shadow-sm flex items-center justify-between px-6 z-10">
        <h2 class="text-lg font-semibold text-gray-800">{{ pageTitle }}</h2>
        <div class="flex items-center gap-4">
          <el-badge is-dot class="item">
            <el-button circle size="small"><el-icon><Bell /></el-icon></el-button>
          </el-badge>
        </div>
      </el-header>
      
      <el-main class="bg-gray-100 p-6 overflow-y-auto">
        <router-view v-slot="{ Component }">
          <transition name="fade" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { DataBoard, Location, User, List, Monitor, Management, Bell, Guide, ChatDotRound, Checked, Warning, Document, Lock, TrendCharts, DataAnalysis, Trophy, CircleClose, Calendar, Promotion, StarFilled, Finished, BellFilled } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'

const route = useRoute()
const router = useRouter()

const activeMenu = computed(() => route.path)

const pageTitle = computed(() => {
  const map: Record<string, string> = {
    '/admin/dashboard': '系统概览',
    '/admin/attractions': '景点信息管理',
    '/admin/routes': '游览路线管理',
    '/admin/users': '注册用户管理',
    '/admin/bookings': '预订订单管理',
    '/admin/review-dashboard': '评价运营总览',
    '/admin/review-ranking': '景点口碑排行',
    '/admin/negative-reviews': '差评治理闭环',
    '/admin/weekly-reports': '自动周报',
    '/admin/featured-reviews': '精选评价配置',
    '/admin/review-tasks': '口碑改善任务',
    '/admin/admin-notifications': '管理员通知中心',
    '/admin/reviews': '评价审核工作台',
    '/admin/review-reports': '评价举报处理',
    '/admin/reply-templates': '官方回复模板',
    '/admin/sensitive-words': '敏感词库管理'
  }
  return map[route.path] || '管理后台'
})

const handleLogout = () => {
  ElMessageBox.confirm('确定要退出管理后台吗？', '提示', {
    confirmButtonText: '退出',
    cancelButtonText: '取消',
    type: 'warning',
  }).then(() => {
    localStorage.removeItem('admin_token')
    localStorage.removeItem('admin_user')
    ElMessage.success({ message: '已安全退出', duration: 1500 })
    router.push('/admin/login')
  })
}
</script>

<style scoped>
.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.2s ease;
}

.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}

:deep(.el-menu-item.is-active) {
  background-color: #2563eb !important; /* blue-600 */
}

:deep(.el-menu-item:hover) {
  background-color: #1f2937 !important; /* gray-800 */
}
</style>

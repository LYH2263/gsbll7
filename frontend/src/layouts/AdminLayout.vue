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
          <el-menu-item index="/admin/review-dashboard">
            <el-icon><DataBoard /></el-icon>
            <span>运营总览看板</span>
          </el-menu-item>
          <el-menu-item index="/admin/reviews">
            <el-icon><EditPen /></el-icon>
            <span>评价审核</span>
          </el-menu-item>
          <el-menu-item index="/admin/featured-reviews">
            <el-icon><StarFilled /></el-icon>
            <span>精选配置</span>
          </el-menu-item>
          <el-menu-item index="/admin/review-ranking">
            <el-icon><TrendCharts /></el-icon>
            <span>口碑排行</span>
          </el-menu-item>
          <el-menu-item index="/admin/negative-reviews">
            <el-icon><WarningFilled /></el-icon>
            <span>差评治理</span>
          </el-menu-item>
          <el-menu-item index="/admin/reputation-tasks">
            <el-icon><Aim /></el-icon>
            <span>改善任务</span>
          </el-menu-item>
          <el-menu-item index="/admin/weekly-reports">
            <el-icon><Calendar /></el-icon>
            <span>自动周报</span>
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
            <el-icon><Filter /></el-icon>
            <span>敏感词库</span>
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
          <el-popover placement="bottom-end" :width="380" trigger="click" @show="loadNotifications">
            <template #reference>
              <el-badge :value="unreadCount" :hidden="unreadCount === 0" :max="99" class="item">
                <el-button circle size="small"><el-icon><Bell /></el-icon></el-button>
              </el-badge>
            </template>
            <div class="max-h-96 overflow-y-auto">
              <div class="flex items-center justify-between mb-3 pb-2 border-b border-gray-100">
                <span class="font-semibold text-gray-700">通知中心</span>
                <el-button link type="primary" size="small" @click="markAllRead">全部已读</el-button>
              </div>
              <div v-if="adminNotifications.length === 0" class="text-center text-gray-400 py-8 text-sm">暂无通知</div>
              <div
                v-for="n in adminNotifications"
                :key="n.id"
                class="p-3 rounded-lg mb-2 cursor-pointer hover:bg-gray-50"
                :class="n.isRead ? 'bg-white' : 'bg-blue-50'"
                @click="readNotification(n.id)"
              >
                <div class="flex items-start gap-2">
                  <el-icon v-if="!n.isRead" color="#3b82f6" class="mt-1"><CircleCheckFilled /></el-icon>
                  <div class="flex-1 min-w-0">
                    <div class="text-sm font-medium text-gray-800">{{ n.title }}</div>
                    <div class="text-xs text-gray-500 mt-1 line-clamp-2">{{ n.content }}</div>
                    <div class="text-xs text-gray-300 mt-1">{{ formatTime(n.createdAt) }}</div>
                  </div>
                </div>
              </div>
            </div>
          </el-popover>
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
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { DataBoard, Location, User, List, Monitor, Management, Bell, Guide, ChatDotRound, EditPen, Warning, Document, Filter, TrendCharts, WarningFilled, Calendar, StarFilled, Aim, CircleCheckFilled } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useReview } from '@/composables/useReview'

const route = useRoute()
const router = useRouter()

const { getAdminNotifications, getAdminUnreadCount, markNotificationRead, markAllAdminRead } = useReview()

const adminNotifications = ref(getAdminNotifications())
const unreadCount = ref(getAdminUnreadCount())

const loadNotifications = () => {
  adminNotifications.value = getAdminNotifications()
  unreadCount.value = getAdminUnreadCount()
}

const readNotification = (id: number) => {
  markNotificationRead(id)
  loadNotifications()
}

const markAllRead = () => {
  markAllAdminRead()
  loadNotifications()
  ElMessage.success('已全部标为已读')
}

const formatTime = (iso: string) => {
  const d = new Date(iso)
  return `${d.getMonth() + 1}/${d.getDate()} ${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`
}

const activeMenu = computed(() => route.path)

const pageTitle = computed(() => {
  const map: Record<string, string> = {
    '/admin/dashboard': '系统概览',
    '/admin/attractions': '景点信息管理',
    '/admin/routes': '游览路线管理',
    '/admin/users': '注册用户管理',
    '/admin/bookings': '预订订单管理',
    '/admin/review-dashboard': '评价运营总览',
    '/admin/reviews': '评价审核工作台',
    '/admin/featured-reviews': '精选评价配置',
    '/admin/review-ranking': '景点口碑排行',
    '/admin/negative-reviews': '差评治理闭环',
    '/admin/reputation-tasks': '口碑改善任务',
    '/admin/weekly-reports': '自动周报',
    '/admin/review-reports': '举报处理',
    '/admin/reply-templates': '官方回复模板',
    '/admin/sensitive-words': '敏感词库'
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

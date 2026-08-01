import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/',
      component: () => import('../layouts/PublicLayout.vue'),
      children: [
        {
          path: '',
          name: 'home',
          component: () => import('../views/HomeView.vue')
        },
        {
          path: 'attractions',
          name: 'attractions',
          component: () => import('../views/AttractionsView.vue')
        },
        {
          path: 'routes',
          name: 'routes',
          component: () => import('../views/RoutesView.vue')
        },
        {
          path: 'attractions/:id',
          name: 'attraction-detail',
          component: () => import('../views/AttractionDetailView.vue')
        }
      ]
    },
    {
      path: '/user',
      component: () => import('../layouts/PublicLayout.vue'),
      children: [
        {
          path: '',
          name: 'user',
          component: () => import('../views/UserView.vue'),
          meta: { requiresAuth: true }
        }
      ]
    },
    {
      path: '/login',
      name: 'login',
      component: () => import('../views/LoginView.vue')
    },
    {
      path: '/register',
      name: 'register',
      component: () => import('../views/RegisterView.vue')
    },
    {
      path: '/admin/login',
      name: 'admin-login',
      component: () => import('../views/admin/AdminLoginView.vue')
    },
    {
      path: '/admin',
      component: () => import('../layouts/AdminLayout.vue'),
      meta: { requiresAdmin: true },
      children: [
        {
          path: '',
          redirect: '/admin/dashboard'
        },
        {
          path: 'dashboard',
          name: 'admin-dashboard',
          component: () => import('../views/admin/DashboardView.vue')
        },
        {
          path: 'attractions',
          name: 'admin-attractions',
          component: () => import('../views/admin/AttractionManagement.vue')
        },
        {
          path: 'routes',
          name: 'admin-routes',
          component: () => import('../views/admin/RouteManagement.vue')
        },
        {
          path: 'users',
          name: 'admin-users',
          component: () => import('../views/admin/UserManagement.vue')
        },
        {
          path: 'bookings',
          name: 'admin-bookings',
          component: () => import('../views/admin/OrderManagement.vue')
        },
        {
          path: 'review-dashboard',
          name: 'admin-review-dashboard',
          component: () => import('../views/admin/ReviewDashboard.vue')
        },
        {
          path: 'review-ranking',
          name: 'admin-review-ranking',
          component: () => import('../views/admin/ReviewRanking.vue')
        },
        {
          path: 'negative-reviews',
          name: 'admin-negative-reviews',
          component: () => import('../views/admin/NegativeReviewGovernance.vue')
        },
        {
          path: 'weekly-reports',
          name: 'admin-weekly-reports',
          component: () => import('../views/admin/WeeklyReport.vue')
        },
        {
          path: 'featured-reviews',
          name: 'admin-featured-reviews',
          component: () => import('../views/admin/FeaturedReviewManagement.vue')
        },
        {
          path: 'review-tasks',
          name: 'admin-review-tasks',
          component: () => import('../views/admin/ReviewTaskManagement.vue')
        },
        {
          path: 'admin-notifications',
          name: 'admin-notifications',
          component: () => import('../views/admin/AdminNotificationCenter.vue')
        },
        {
          path: 'reviews',
          name: 'admin-reviews',
          component: () => import('../views/admin/ReviewManagement.vue')
        },
        {
          path: 'review-reports',
          name: 'admin-review-reports',
          component: () => import('../views/admin/ReviewReportManagement.vue')
        },
        {
          path: 'reply-templates',
          name: 'admin-reply-templates',
          component: () => import('../views/admin/ReplyTemplateManagement.vue')
        },
        {
          path: 'sensitive-words',
          name: 'admin-sensitive-words',
          component: () => import('../views/admin/SensitiveWordManagement.vue')
        }
      ]
    }
  ]
})

router.beforeEach((to, _from, next) => {
  const user = localStorage.getItem('user')
  
  if (to.matched.some(record => record.meta.requiresAdmin)) {
    const adminToken = localStorage.getItem('admin_token')
    if (!adminToken) {
      next('/admin/login')
    } else {
      next()
    }
  } else if (to.matched.some(record => record.meta.requiresAuth)) {
    if (!user) {
      next({
        path: '/login',
        query: { redirect: to.fullPath }
      })
    } else {
      next()
    }
  } else {
    next()
  }
})

export default router

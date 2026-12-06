import { inject } from 'vue'
import { createRouter, createWebHistory } from 'vue-router'
import { accountSessionKey } from '@/auth/accountSession'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),

  routes: [
    {
      path: '/',
      redirect: '/quote-request',
    },
    {
      path: '/quote-request',
      name: 'quote-request',
      component: () => import('../views/QuoteRequestView.vue'),
    },
    {
      path: '/owner',
      meta: { ownerOnly: true },
      beforeEnter: () =>
        inject(accountSessionKey, null)?.account.value?.role === 'OWNER' || {
          name: 'quote-request',
        },
      component: () => import('../views/owner/OwnerLayout.vue'),
      children: [
        {
          path: '',
          name: 'owner-dashboard',
          component: () => import('../views/owner/OwnerDashboardView.vue'),
        },
        {
          path: 'subcontractors/new',
          name: 'owner-add-subcontractor',
          component: () => import('../views/owner/AddSubcontractorView.vue'),
        },
        {
          path: 'subcontractors/:id(\\d+)',
          name: 'owner-subcontractor-record',
          component: () => import('../views/owner/SubcontractorRecordView.vue'),
          props: (route) => ({ id: Number(route.params.id) }),
        },
      ],
    },
  ],

  scrollBehavior(_to, _from, savedPosition) {
    return savedPosition ?? { top: 0 }
  },
})

export default router

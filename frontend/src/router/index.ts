import { inject } from 'vue'
import { createRouter, createWebHistory } from 'vue-router'
import { accountSessionKey } from '@/auth/accountSession'

const loadSubcontractorRecord = () => import('../views/owner/SubcontractorRecordView.vue')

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
          component: async () => {
            // Load the confirmation page before the Owner can submit the form.
            const [form] = await Promise.all([
              import('../views/owner/AddSubcontractorView.vue'),
              loadSubcontractorRecord(),
            ])
            return form.default
          },
        },
        {
          path: 'subcontractors/:id(\\d+)',
          name: 'owner-subcontractor-record',
          component: loadSubcontractorRecord,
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

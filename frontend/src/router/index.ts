import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),

  routes: [
    {
      path: '/',
      redirect: '/quote-request',
    },
    {
      path: '/owner/quote-requests',
      name: 'owner-new-quote-requests',
      component: () => import('../views/owner/NewQuoteRequestsView.vue'),
    },
    {
      path: '/quote-request',
      name: 'quote-request',
      component: () => import('../views/QuoteRequestView.vue'),
    },
  ],

  scrollBehavior(_to, _from, savedPosition) {
    return savedPosition ?? { top: 0 }
  },
})

export default router

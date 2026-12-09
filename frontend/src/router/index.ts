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
      meta: {
        allowedRoles: ['OWNER'],
      },
    },
    {
      path: '/quote-request',
      name: 'quote-request',
      component: () => import('../views/QuoteRequestView.vue'),
      meta: {
        allowAnonymous: true,
        allowedRoles: ['CLIENT'],
      }
    },
    {
      path: '/sign-in',
      name: 'sign-in',
      component: () => import('../views/SignInView.vue'),
    },
    {
      path: '/forbidden',
      name: 'forbidden',
      component: () => import('../views/ForbiddenView.vue'),
    },
    {
      // US-27: the link in the email. props: true gives the token to the page as a prop.
      path: '/track/:token',
      name: 'tracking',
      component: () => import('../views/TrackingView.vue'),
      props: true,
    },
  ],

  scrollBehavior(_to, _from, savedPosition) {
    return savedPosition ?? { top: 0 }
  },
})

export default router

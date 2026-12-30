import { createRouter, createWebHistory } from 'vue-router'
import type { RouteLocationNormalized } from 'vue-router'

const loadSubcontractorRecord = () => import('../views/owner/SubcontractorRecordView.vue')
const evaluationProps = (route: RouteLocationNormalized) => ({
  siteEvaluationId: Number(route.params.siteEvaluationId),
})

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),

  routes: [
    {
      // US-63: the public home page. siteLayout shows the site header and footer.
      path: '/',
      name: 'home',
      component: () => import('../views/HomeView.vue'),
      meta: { siteLayout: true },
    },
    {
      path: '/quote-request',
      name: 'quote-request',
      component: () => import('../views/QuoteRequestView.vue'),
      meta: {
        allowAnonymous: true,
        allowedRoles: ['CLIENT'],
        // US-66: full-width page, the form layout centers the card itself
        formPage: true,
      }
    },
    {
      path: '/sign-in',
      name: 'sign-in',
      component: () => import('../views/SignInView.vue'),
    },
    {
      // US-11: a guest creates their Client account
      path: '/sign-up',
      name: 'sign-up',
      component: () => import('../views/SignUpView.vue'),
    },
    {
      // US-63: Clerk opens this page after sign-in. App.vue shows "loading account",
      // then sends each role to its first page (the home page stays public).
      path: '/start',
      name: 'account-start',
      component: { render: () => null },
      meta: { allowedRoles: ['OWNER', 'CLIENT', 'SUBCONTRACTOR'] },
    },
    {
      // US-11: the signed-in Client's requests, also those sent as a guest
      path: '/client/requests',
      name: 'client-requests',
      component: () => import('../views/client/MyRequestsView.vue'),
      meta: { allowedRoles: ['CLIENT'], formPage: true },
    },
    {
      path: '/client',
      name: 'client-dashboard',
      component: () => import('../views/client/ClientDashboardView.vue'),
      meta: { allowedRoles: ['CLIENT'] },
    },
    {
      // US-18: a signed-in Client reads and approves their quote
      path: '/client/quotes/:quoteId(\\d+)',
      name: 'client-quote',
      component: () => import('../views/client/ClientQuoteView.vue'),
      props: (route: RouteLocationNormalized) => ({ quoteId: Number(route.params.quoteId) }),
      meta: { allowedRoles: ['CLIENT'], formPage: true },
    },
    {
      path: '/client/quotes/:quoteId(\\d+)/schedule',
      name: 'client-schedule',
      component: () => import('../views/client/ScheduleView.vue'),
      props: (route: RouteLocationNormalized) => ({
        quoteId: Number(route.params.quoteId),
        fromAppointments: route.query.from === 'appointments',
      }),
      meta: { allowedRoles: ['CLIENT'], formPage: true },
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
    {
      path: '/owner',
      meta: { portal: true, allowedRoles: ['OWNER'] },
      component: () => import('../views/owner/OwnerLayout.vue'),
      children: [
        {
          path: '',
          name: 'owner-dashboard',
          component: () => import('../views/owner/OwnerDashboardView.vue'),
        },
        {
          path: 'projects',
          name: 'owner-projects',
          component: () => import('../views/owner/OwnerProjectsView.vue'),
          meta: { projectWorkspace: true },
        },
        {
          path: 'projects/:projectId',
          name: 'owner-project-details',
          component: () => import('../views/owner/OwnerProjectDetailsView.vue'),
          meta: { projectWorkspace: true },
          props: true,
        },
        {
          path: 'projects/:projectId/quote',
          name: 'owner-project-quote',
          component: () => import('../views/owner/OwnerProjectQuoteView.vue'),
          meta: { projectWorkspace: true },
          props: true,
        },
        {
          path: 'quote-requests',
          name: 'owner-new-quote-requests',
          component: () => import('../views/owner/NewQuoteRequestsView.vue'),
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
        {
          path: 'quote-requests/:quoteRequestId/site-evaluation',
          name: 'owner-assign-site-evaluation',
          component: () => import('../views/owner/AssignSiteEvaluationView.vue'),
          props: true,
        },
        {
          path: 'site-evaluations',
          name: 'owner-scheduled-evaluations',
          component: () => import('../views/owner/ScheduledSiteEvaluationsView.vue'),
        },
        {
          path: 'site-evaluations/:siteEvaluationId(\\d+)/edit',
          name: 'owner-edit-site-evaluation',
          component: () => import('../views/owner/AssignSiteEvaluationView.vue'),
          props: true,
        },
      ],
    },
    {
      path: '/subcontractor',
      meta: { portal: true, allowedRoles: ['SUBCONTRACTOR'] },
      component: () => import('../views/subcontractor/SubcontractorLayout.vue'),
      children: [
        {
          path: '',
          redirect: { name: 'subcontractor-work' },
        },
        {
          path: 'work',
          name: 'subcontractor-work',
          component: () => import('../views/subcontractor/SubcontractorWorkView.vue'),
        },
        {
          path: 'work/:siteEvaluationId(\\d+)',
          name: 'subcontractor-site-evaluation',
          component: () => import('../views/subcontractor/AssignedWorkDetailsView.vue'),
          props: evaluationProps,
        },
        {
          path: 'work/:siteEvaluationId(\\d+)/surfaces',
          name: 'subcontractor-surface-evaluation',
          component: () => import('../views/subcontractor/SurfaceEvaluationView.vue'),
          props: evaluationProps,
          meta: { evaluationWorksheet: true },
        },
        {
          path: 'work/:siteEvaluationId(\\d+)/installation-details',
          name: 'subcontractor-installation-details',
          component: () => import('../views/subcontractor/InstallationDetailsView.vue'),
          props: evaluationProps,
          meta: { evaluationWorksheet: true },
        },
        {
          path: 'work/:siteEvaluationId(\\d+)/review',
          name: 'subcontractor-evaluation-review',
          component: () => import('../views/subcontractor/EvaluationReviewView.vue'),
          props: evaluationProps,
          meta: { evaluationWorksheet: true },
        },
        {
  path: 'work/:siteEvaluationId(\\d+)/result',
  name: 'subcontractor-evaluation-result',
  component: () => import('../views/subcontractor/EvaluationResultView.vue'),
  props: evaluationProps,
},
      ],
    },
  ],

  scrollBehavior(to, _from, savedPosition) {
    // US-63: a header link like /#services scrolls to that section of the home page
    if (to.hash) return { el: to.hash, top: 16 }
    return savedPosition ?? { top: 0 }
  },
})

export default router

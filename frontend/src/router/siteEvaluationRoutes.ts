import type { RouteRecordRaw } from 'vue-router'

export const siteEvaluationRoutes: RouteRecordRaw[] = [
  {
    path: 'work/:siteEvaluationId(\\d+)/surfaces',
    name: 'subcontractor-surface-evaluation',
    component: () => import('../views/subcontractor/SurfaceEvaluationView.vue'),
    props: (route) => ({ siteEvaluationId: Number(route.params.siteEvaluationId) }),
    meta: { evaluationWorksheet: true },
  },
  {
    path: 'work/:siteEvaluationId(\\d+)/installation-details',
    name: 'subcontractor-installation-details',
    component: () => import('../views/subcontractor/InstallationDetailsView.vue'),
    props: (route) => ({ siteEvaluationId: Number(route.params.siteEvaluationId) }),
    meta: { evaluationWorksheet: true },
  },
]

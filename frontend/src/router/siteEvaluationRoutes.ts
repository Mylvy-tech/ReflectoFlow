import type { RouteRecordRaw, RouterOptions } from 'vue-router'

const evaluationRoutes: RouteRecordRaw[] = [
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

export function withSiteEvaluationRoutes(options: RouterOptions): RouterOptions {
  return {
    ...options,
    routes: options.routes.map((route) => {
      const children = route.children
      if (!children?.some(({ name }) => name === 'subcontractor-site-evaluation')) return route
      return { ...route, children: [...children, ...evaluationRoutes] }
    }),
  }
}

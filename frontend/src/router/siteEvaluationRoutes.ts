import type { RouteRecordRaw, RouterOptions } from 'vue-router'

const evaluationProps = (route: { params: Record<string, unknown> }) => ({
  siteEvaluationId: Number(route.params.siteEvaluationId),
})

const siteEvaluationRoutes: RouteRecordRaw[] = [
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
]

export function withSiteEvaluationRoutes(options: RouterOptions): RouterOptions {
  return {
    ...options,
    routes: options.routes.map((route) => {
      const children = route.children
      if (!children?.some(({ name }) => name === 'subcontractor-site-evaluation')) return route
      const details: RouteRecordRaw = {
        path: 'work/:siteEvaluationId(\\d+)',
        name: 'subcontractor-site-evaluation',
        component: () => import('../views/subcontractor/AssignedWorkDetailsView.vue'),
        props: evaluationProps,
      }
      return {
        ...route,
        children: [
          ...children.map((child) => child.name === details.name ? details : child),
          ...siteEvaluationRoutes,
        ],
      }
    }),
  }
}

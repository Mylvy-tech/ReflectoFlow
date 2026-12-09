import './assets/main.css'

import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { clerkPlugin } from '@clerk/vue'

import App from './App.vue'
import router from './router'
import { i18n } from './i18n'

const app = createApp(App)

if (import.meta.env.DEV && import.meta.env.MODE === 'e2e') {
  const { installTestAccount } = await import('../tests/portals/owner/fixtures/test-account')
  installTestAccount(app)
} else {
  app.use(clerkPlugin, { publishableKey: import.meta.env.VITE_CLERK_PUBLISHABLE_KEY })
}

app.use(createPinia())
app.use(router)

app.use(i18n)


app.mount('#app')

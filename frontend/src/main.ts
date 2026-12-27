import './assets/main.css'

import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { clerkPlugin } from '@clerk/vue'

import App from './App.vue'
import { clerkTexts } from './auth/clerkTexts'
import router from './router'
import { i18n } from './i18n'

const app = createApp(App)

if ((import.meta.env.DEV && import.meta.env.MODE === 'e2e') || import.meta.env.REFLECTOFLOW_LIGHTHOUSE === true) {
  const { installTestAccount } = await import('../tests/portals/owner/fixtures/test-account')
  installTestAccount(app)
} else {
  app.use(clerkPlugin, { 
    publishableKey: import.meta.env.VITE_CLERK_PUBLISHABLE_KEY,
    localization: clerkTexts(i18n.global.locale.value === 'fr' ? 'fr' : 'en'),
    afterSignOutUrl: '/',
   })
}

app.use(createPinia())
app.use(router)

app.use(i18n)


app.mount('#app')

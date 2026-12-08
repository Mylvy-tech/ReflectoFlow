import './assets/main.css'

import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { clerkPlugin } from '@clerk/vue'

import App from './App.vue'
import router from './router'
import { i18n } from './i18n'

const app = createApp(App)

app.use(createPinia())
app.use(router)

app.use(i18n)

app.use(clerkPlugin, {
    publishableKey: 'pk_test_bm9ibGUtZ3JhY2tsZS05MzMxLmNsZXJrLmFjY291bnRzLmRldiQ'
})

app.mount('#app')

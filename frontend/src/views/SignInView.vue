<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { SignIn } from '@clerk/vue'
import { safeReturnPath } from '@/auth/signInReturn'

// After sign-in or password reset, /start sends each role to its workspace (US-67 AC 2).
// US-18: a Client may return to the quote they wanted to approve.
const route = useRoute()
const afterSignIn = computed(() => {
  const back = safeReturnPath(route.query.redirect)
  return back ? `/start?redirect=${encodeURIComponent(back)}` : '/start'
})
</script>

<template>
  <main class="sign-in-container">
    <SignIn
      routing="hash"
      :force-redirect-url="afterSignIn"
      :fallback-redirect-url="afterSignIn"
    />
  </main>
</template>

<style scoped>
.sign-in-container {
  display: flex;
  justify-content: center;
  align-items: flex-start;
  min-height: 100vh;
}
</style>

<!--
  US-11 (RFS-27): a guest creates their Client account.
  Clerk checks the email with a code, so nobody can use someone else's address.
-->
<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { SignUp } from '@clerk/vue'
import { safeReturnPath } from '@/auth/signInReturn'

const route = useRoute()
// After the sign-up: the page the Client wanted (US-18: their quote), or else My requests
const back = computed(() => encodeURIComponent(safeReturnPath(route.query.redirect) ?? '/client/requests'))
const afterSignUp = computed(() => `/start?redirect=${back.value}`)
// AC 2: "Sign in" under the form, for someone who already has an account
const signInUrl = computed(() => `/sign-in?redirect=${back.value}`)

// The confirmation page gives the email of the request in the browser history, never in the URL
const email: unknown = window.history.state?.email
const initialValues = typeof email === 'string' ? { emailAddress: email } : undefined
</script>

<template>
  <main class="sign-up-container">
    <SignUp
      routing="hash"
      :force-redirect-url="afterSignUp"
      :sign-in-force-redirect-url="afterSignUp"
      :sign-in-url="signInUrl"
      :initial-values="initialValues"
    />
  </main>
</template>

<style scoped>
.sign-up-container {
  display: flex;
  justify-content: center;
  align-items: flex-start;
  min-height: 100vh;
}
</style>

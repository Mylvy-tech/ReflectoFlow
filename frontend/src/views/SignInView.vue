<script setup lang="ts">
import { SignIn } from '@clerk/vue'
</script>

<template>
    <main class="sign-in-container">
        <SignIn routing = "hash" force-redirect-url = "/start"/>
    </main>
</template>

<style scoped>
.sign-in-container {
    display:flex;
    justify-content:center;
    align-items:flex-start;
    min-height: 100vh;
}
</style>
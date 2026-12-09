import { clerkSetup } from '@clerk/testing/playwright'
import { test as setup } from '@playwright/test'

setup('Initialize Clerk', async () => {
  await clerkSetup()
})
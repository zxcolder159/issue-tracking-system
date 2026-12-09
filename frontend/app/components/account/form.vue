<script setup lang="ts">
import type { FormSubmitEvent } from '@nuxt/ui'
import { loginSchema, registrationSchema } from '~/schemas/account'
import type { z } from 'zod'

const props = defineProps<{ registration?: boolean }>()
const { login, register } = useAuth()
const { error, pending, execute } = useAction()
const route = useRoute()
const form = reactive({ name: '', email: '', password: '' })
const schema = computed(() => props.registration ? registrationSchema : loginSchema)

async function handleSubmit(event: FormSubmitEvent<z.infer<typeof loginSchema>>) {
  const signedIn = await execute(() => props.registration ? register({ ...event.data, name: form.name.trim() }) : login(event.data))
  if (!signedIn) return
  form.password = ''
  const redirectPath = route.query.redirect
  await navigateTo(typeof redirectPath === 'string' && redirectPath.startsWith('/') && !redirectPath.startsWith('//')
    && !redirectPath.startsWith('/login') && !redirectPath.startsWith('/register') ? redirectPath : '/')
}
</script>

<template lang="pug">
u-card
  template(#header)
    h1(class="text-xl font-semibold") {{ registration ? 'Create account' : 'Sign in' }}
    p(class="mt-1 text-sm text-muted") Issue Tracker
  u-form(
    class="space-y-5"
    :schema="schema"
    :state="form"
    @submit="handleSubmit"
  )
    u-form-field(
      v-if="registration"
      label="Name"
      name="name"
      required
    )
      u-input(
        class="w-full"
        v-model="form.name"
        autocomplete="name"
      )
    u-form-field(
      label="Email"
      name="email"
      required
    )
      u-input(
        class="w-full"
        v-model="form.email"
        type="email"
        autocomplete="username"
      )
    u-form-field(
      label="Password"
      name="password"
      required
    )
      u-input(
        class="w-full"
        v-model="form.password"
        type="password"
        :autocomplete="registration ? 'new-password' : 'current-password'"
      )
    u-alert(
      v-if="error"
      :title="error"
      color="error"
      role="alert"
    )
    u-button(
      class="w-full justify-center"
      type="submit"
      :loading="pending"
    ) {{ registration ? 'Create account' : 'Sign in' }}
  template(#footer)
    nuxt-link(
      class="text-sm text-primary hover:underline"
      :to="{ path: registration ? '/login' : '/register', query: route.query }"
    ) {{ registration ? 'Already have an account? Sign in' : 'Create an account' }}
</template>

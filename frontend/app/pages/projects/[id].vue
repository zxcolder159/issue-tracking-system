<script setup lang="ts">
definePageMeta({
  key: route => route.path,
  validate: route => /^\d+$/.test(String(route.params.id)) && Number(route.params.id) > 0,
})

const projectId = Number(useRoute().params.id)
</script>

<template lang="pug">
nuxt-page(:project-id="projectId")
</template>

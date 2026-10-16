<template>
  <main class="not-found">
    <BrandMessage
      alert
      :level="1"
      class="not-found__message"
      title="Essa página não existe"
      text="O endereço pode estar errado. Que tal buscar uma carta?"
      :actions="[{ label: 'Buscar cartas', primary: true, to: '/' }]"
    />
  </main>
</template>

<script setup lang="ts">
import BrandMessage from '@/components/BrandMessage.vue';
</script>

<style scoped lang="scss">
.not-found {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100vh;
  padding: 24px 16px;
  background: var(--bg);
}

.not-found__message {
  width: 100%;
  max-width: 640px;
}
</style>

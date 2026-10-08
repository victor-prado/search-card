<template>
  <q-page class="page-container q-py-xl">
    <!-- Placeholder: the card detail screen (faces, legality, price trend) comes in task 15 -->
    <router-link to="/">Voltar aos resultados</router-link>
    <h1 class="font-display page-title">Detalhe da carta</h1>
    <p class="text-muted">Carta {{ id }}</p>
  </q-page>
</template>

<script setup lang="ts">
defineProps<{ id: string }>();
</script>

<style scoped lang="scss">
.page-title {
  margin: 16px 0 8px;
  font-size: 34px;
  font-weight: 700;
  line-height: 1.2;
}
</style>

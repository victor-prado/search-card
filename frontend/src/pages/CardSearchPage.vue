<template>
  <q-page class="page-container q-py-xl">
    <!-- Placeholder: the search screen (filters, autocomplete, results) comes in task 14 -->
    <h1 class="font-display page-title">Busca de cartas</h1>
    <p class="text-muted">
      <template v-if="total !== null"
        >Catálogo com {{ total.toLocaleString('pt-BR') }} cartas.</template
      >
      <template v-else-if="error">Não foi possível falar com a API: {{ error }}</template>
      <template v-else>Carregando…</template>
    </p>
  </q-page>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { api } from '@/boot/axios';

const total = ref<number | null>(null);
const error = ref<string | null>(null);

onMounted(async () => {
  try {
    const { data } = await api.get<{ totalElements: number }>('/cards/search', {
      params: { size: 1 },
    });
    total.value = data.totalElements;
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e);
  }
});
</script>

<style scoped lang="scss">
.page-title {
  margin: 0 0 8px;
  font-size: 34px;
  font-weight: 700;
  line-height: 1.2;
}
</style>

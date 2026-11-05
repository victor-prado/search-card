<template>
  <!-- The filters in three columns, applied only on "Ver cartas" (mockup "Início" and, proposal 012,
       "Busca avançada" in the card detail header) -->
  <div class="advanced">
    <slot />
    <FilterPanel ref="panel" v-model="filters" grid />
    <div class="advanced__actions">
      <button type="button" class="advanced__clear" @click="filters = emptyFilters()">
        Limpar
      </button>
      <button type="button" class="advanced__apply" @click="apply">Ver cartas</button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue';
import FilterPanel from '@/components/FilterPanel.vue';
import { emptyFilters, type SearchFilters } from '@/utils/search-state';

/** A draft of the filters (`v-model`); "Ver cartas" emits it, with the typing already committed. */
const filters = defineModel<SearchFilters>({ required: true });
const emit = defineEmits<{ apply: [filters: SearchFilters] }>();

const panel = ref<InstanceType<typeof FilterPanel>>();

function apply() {
  panel.value?.flush();
  emit('apply', { ...filters.value });
}
</script>

<style scoped lang="scss">
.advanced {
  box-sizing: border-box;
  padding: 20px;
  background: var(--surface);
  border-radius: 18px;
  text-align: left;
}

.advanced__actions {
  display: flex;
  justify-content: flex-end;
  align-items: center;
  gap: 16px;
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid var(--border);
}

.advanced__clear {
  min-height: 44px;
  background: none;
  border: 0;
  color: var(--accent);
  font: inherit;
  font-size: 14px;
  font-weight: 700;
  cursor: pointer;

  &:hover {
    color: var(--accent-hover);
  }
}

.advanced__apply {
  min-height: 44px;
  padding: 0 20px;
  border: 0;
  border-radius: var(--radius);
  background: var(--accent);
  color: var(--on-accent);
  font: inherit;
  font-size: 15px;
  font-weight: 800;
  cursor: pointer;

  &:hover {
    background: var(--accent-hover);
  }
}
</style>

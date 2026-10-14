<template>
  <!-- "Ordenar por" + direction, as in the mockup: two pressed-state buttons (desktop and the filter
       sheet), or one button that flips (mobile bottom bar) -->
  <div class="sort-control" :class="`sort-control--${variant}`">
    <label :for="`${uid}-sort`" :class="labelHidden ? 'sr-only' : 'sort-control__label'">{{
      label
    }}</label>
    <select
      :id="`${uid}-sort`"
      class="sort-control__select"
      :value="sort"
      @change="emit('update:sort', ($event.target as HTMLSelectElement).value as CardSort)"
    >
      <option v-for="s in options" :key="s" :value="s">{{ SORT_LABELS[s] }}</option>
    </select>

    <button
      v-if="variant === 'toggle'"
      type="button"
      class="sort-control__flip"
      :disabled="!canFlip"
      :aria-label="flipLabel"
      :title="flipLabel"
      @click="emit('update:dir', dir === 'asc' ? 'desc' : 'asc')"
    >
      <SortDirectionIcon :dir="dir" />
    </button>
    <div v-else role="group" aria-label="Direção da ordenação" class="sort-control__dirs">
      <button
        v-for="d in DIRECTIONS"
        :key="d"
        type="button"
        class="sort-control__dir"
        :aria-pressed="canFlip && dir === d"
        :aria-label="DIRECTION_LABELS[d]"
        :title="canFlip ? DIRECTION_LABELS[d] : RELEVANCE_HINT"
        :disabled="!canFlip"
        @click="emit('update:dir', d)"
      >
        <SortDirectionIcon :dir="d" />
      </button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, useId } from 'vue';
import SortDirectionIcon from '@/components/SortDirectionIcon.vue';
import type { CardSort, SortDirection } from '@/types/api';
import { SORT_LABELS, canFlipDirection } from '@/utils/search-state';

const props = withDefaults(
  defineProps<{
    sort: CardSort;
    dir: SortDirection;
    options: CardSort[];
    /** `segmented`: both directions side by side; `toggle`: one button that flips. */
    variant?: 'segmented' | 'toggle';
    label?: string;
    labelHidden?: boolean;
  }>(),
  { variant: 'segmented', label: 'Ordenar por', labelHidden: false },
);

const emit = defineEmits<{ 'update:sort': [CardSort]; 'update:dir': [SortDirection] }>();

const uid = useId();

const DIRECTIONS: readonly SortDirection[] = ['asc', 'desc'];
const DIRECTION_LABELS: Record<SortDirection, string> = {
  asc: 'Ordem crescente',
  desc: 'Ordem decrescente',
};
const RELEVANCE_HINT = 'A relevância sempre mostra primeiro os nomes mais parecidos';

const canFlip = computed(() => canFlipDirection(props.sort));

const flipLabel = computed(() =>
  canFlip.value ? `${DIRECTION_LABELS[props.dir]}. Tocar para inverter` : RELEVANCE_HINT,
);
</script>

<style scoped lang="scss">
.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip: rect(0 0 0 0);
}

.sort-control {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.sort-control__label {
  font-size: 14px;
  font-weight: 700;
  color: var(--text-secondary);
  white-space: nowrap;
}

.sort-control__select {
  min-width: 0;
  min-height: 44px;
  padding: 0 10px;
  background: var(--surface);
  color: var(--text);
  border: 2px solid var(--border);
  border-radius: 10px;
  font: inherit;
  font-size: 14px;
  font-weight: 700;
  cursor: pointer;

  &:focus-visible {
    outline: none;
    border-color: var(--accent);
    box-shadow: 0 0 0 3px var(--focus-ring);
  }
}

.sort-control__dirs {
  display: flex;
  flex: none;
  gap: 3px;
  padding: 3px;
  background: var(--surface-active);
  border-radius: 12px;
}

.sort-control__dir,
.sort-control__flip {
  display: flex;
  align-items: center;
  justify-content: center;
  border: 0;
  color: var(--text-secondary);
  cursor: pointer;

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: 1px;
  }

  &:disabled {
    cursor: not-allowed;
    opacity: 0.45;
  }
}

.sort-control__dir {
  width: 44px;
  min-height: 38px;
  border-radius: 9px;
  background: transparent;

  &[aria-pressed='true'] {
    background: var(--surface);
    color: var(--text);
    box-shadow: var(--shadow-sm);
  }

  &:not([aria-pressed='true']):not(:disabled):hover {
    color: var(--text);
  }
}

// ─── mobile: bottom bar and filter sheet ───

.sort-control--toggle {
  flex: 1 1 auto;

  .sort-control__select {
    flex: 1 1 auto;
    width: 100%;
    min-height: 48px;
    padding: 0 12px;
    border-radius: 14px;
    font-size: 15px;
    font-weight: 800;
  }
}

.sort-control__flip {
  flex: none;
  width: 48px;
  height: 48px;
  background: var(--surface);
  border: 2px solid var(--border);
  border-radius: 14px;
  color: var(--text);
}
</style>

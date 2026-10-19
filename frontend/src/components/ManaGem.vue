<template>
  <!-- One of the five colors as a cut gem (docs/marca): Pérola, Safira, Ônix, Rubi and Esmeralda,
       with a gold setting. Colorless is not a gem: a dashed grey circle. -->
  <svg
    :width="Math.round((size * 100) / 112)"
    :height="size"
    viewBox="0 0 100 112"
    aria-hidden="true"
    class="mana-gem"
  >
    <circle
      v-if="color === 'C'"
      cx="50"
      cy="64"
      r="38"
      fill="#D0E1D8"
      stroke="#7A948B"
      stroke-width="6"
      stroke-dasharray="10 8"
    />
    <template v-else>
      <path
        d="M50 6 L92 58 L50 108 L8 58 Z"
        :fill="`var(--mana-${color.toLowerCase()})`"
        :stroke="framed ? 'var(--sun-dark)' : 'none'"
        stroke-width="7"
        stroke-linejoin="round"
      />
      <!-- Light on the upper right facet, shade on the lower left -->
      <path d="M50 6 L92 58 L50 58 Z" fill="#FFFFFF" fill-opacity=".22" />
      <path d="M8 58 L50 108 L50 58 Z" fill="#000000" fill-opacity=".14" />
    </template>
  </svg>
</template>

<script setup lang="ts">
import type { ColorFilterValue } from '@/types/api';

withDefaults(
  defineProps<{
    color: ColorFilterValue;
    size?: number;
    /** The sun outline; the small gems on the filter chips go without it, as in the mockup. */
    framed?: boolean;
  }>(),
  { size: 27, framed: true },
);
</script>

<style scoped lang="scss">
.mana-gem {
  display: block;
  flex: none;
}
</style>

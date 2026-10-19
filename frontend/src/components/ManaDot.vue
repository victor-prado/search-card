<template>
  <!-- One of the five colors as a dot, as under the symbol (docs/marca): the Magic color with a
       subtle outline and a highlight. Colorless is a dashed grey circle. -->
  <svg
    :width="Math.round((size * 100) / 112)"
    :height="size"
    viewBox="0 0 100 112"
    aria-hidden="true"
    class="mana-dot"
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
      <circle
        cx="50"
        cy="58"
        r="40"
        :fill="`var(--mana-${color.toLowerCase()})`"
        stroke="var(--ink)"
        stroke-opacity=".2"
        stroke-width="6"
      />
      <circle cx="36" cy="44" r="9" fill="#FFFFFF" fill-opacity=".35" />
    </template>
  </svg>
</template>

<script setup lang="ts">
import type { ColorFilterValue } from '@/types/api';

withDefaults(defineProps<{ color: ColorFilterValue; size?: number }>(), { size: 27 });
</script>

<style scoped lang="scss">
.mana-dot {
  display: block;
  flex: none;
}
</style>

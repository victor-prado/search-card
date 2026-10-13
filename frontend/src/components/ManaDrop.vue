<template>
  <!-- One of the Manas, Zé's sisters (docs/marca): each color filter is a sister, and she smiles when picked.
       Colorless is not a sister: a dashed grey circle. -->
  <svg
    :width="Math.round((size * 100) / 112)"
    :height="size"
    viewBox="0 0 100 112"
    aria-hidden="true"
    class="mana-drop"
  >
    <circle
      v-if="color === 'C'"
      cx="50"
      cy="64"
      r="38"
      fill="#DCD6E6"
      stroke="#8A80A3"
      stroke-width="6"
      stroke-dasharray="10 8"
    />
    <template v-else>
      <path :d="DROP" :fill="SISTERS[color].fill" stroke="#24164A" stroke-width="6" />
      <template v-if="happy">
        <path
          d="M30 74 Q38 64 46 74"
          :stroke="face"
          stroke-width="8"
          stroke-linecap="round"
          fill="none"
        />
        <path
          d="M54 74 Q62 64 70 74"
          :stroke="face"
          stroke-width="8"
          stroke-linecap="round"
          fill="none"
        />
        <path
          d="M40 84 Q50 98 60 84"
          :stroke="face"
          stroke-width="7"
          stroke-linecap="round"
          fill="none"
        />
      </template>
      <template v-else>
        <circle cx="38" cy="72" r="8" :fill="face" />
        <circle cx="62" cy="72" r="8" :fill="face" />
      </template>
    </template>
  </svg>
</template>

<script setup lang="ts">
import { computed } from 'vue';
import type { ColorFilterValue } from '@/types/api';

const props = withDefaults(
  defineProps<{ color: ColorFilterValue; happy?: boolean; size?: number }>(),
  { happy: false, size: 27 },
);

const DROP =
  'M50 4 C44 16 14 46 14 70 C14 92 30 108 50 108 C70 108 86 92 86 70 C86 46 56 16 50 4 Z';

// Alva, Iara, Breu, Brasa and Mata (docs/marca/README.md); Breu is dark, so her face is white
const SISTERS: Record<Exclude<ColorFilterValue, 'C'>, { fill: string; face: string }> = {
  W: { fill: '#F2DC9B', face: '#24164A' },
  U: { fill: '#4A9BEA', face: '#24164A' },
  B: { fill: '#5C5370', face: '#FFFFFF' },
  R: { fill: '#E5533D', face: '#24164A' },
  G: { fill: '#2FA36B', face: '#24164A' },
};

const face = computed(() => (props.color === 'C' ? '#24164A' : SISTERS[props.color].face));
</script>

<style scoped lang="scss">
.mana-drop {
  display: block;
  flex: none;
}
</style>

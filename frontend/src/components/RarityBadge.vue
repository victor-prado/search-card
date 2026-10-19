<template>
  <span v-if="rarity" class="rarity">
    <!-- The cut diamond in the rarity's color (docs/marca): the name always sits beside it -->
    <svg :width="size" :height="size" viewBox="0 0 24 24" aria-hidden="true" class="rarity__gem">
      <defs>
        <linearGradient :id="gradientId" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" :stop-color="gem.from" />
          <stop offset="1" :stop-color="gem.to" />
        </linearGradient>
      </defs>
      <path
        d="M12 2 L21 9 L12 22 L3 9 Z"
        :fill="`url(#${gradientId})`"
        :stroke="gem.edge"
        stroke-width="1.4"
        stroke-linejoin="round"
      />
      <path
        d="M3 9 H21 M8 9 L12 2 L16 9 L12 22 Z"
        fill="none"
        stroke="#FFFFFF"
        stroke-opacity="0.35"
        stroke-width="0.9"
        stroke-linejoin="round"
      />
    </svg>
    <span class="rarity__name">{{ rarityLabel(rarity) }}</span>
  </span>
  <span v-else class="text-muted">—</span>
</template>

<script setup lang="ts">
import { computed, useId } from 'vue';
import type { Rarity } from '@/types/api';
import { rarityLabel } from '@/utils/format';

/**
 * Rarity as in the mockup: common black, uncommon silver, rare gold, mythic orange-red. Magic has
 * no official rarity symbol (it's the color of the set symbol), so this is the brand's own diamond.
 */
const props = withDefaults(defineProps<{ rarity: Rarity | null; size?: number }>(), { size: 16 });

const GEMS: Record<Rarity, { from: string; to: string; edge: string }> = {
  common: { from: '#3A3536', to: '#111011', edge: '#111011' },
  uncommon: { from: '#DCE6EC', to: '#76838E', edge: '#4D5862' },
  rare: { from: '#FFE3A0', to: '#B07A0C', edge: '#6B4A06' },
  mythic: { from: '#FFB23E', to: '#C93A1A', edge: '#8A2410' },
  // Not in the mockup: a neutral green grey for Scryfall's "special" and "bonus"
  special: { from: '#E3EEE8', to: '#A9C2B8', edge: '#536B65' },
  bonus: { from: '#E3EEE8', to: '#A9C2B8', edge: '#536B65' },
};

const gem = computed(() => GEMS[props.rarity ?? 'common']);
const gradientId = `rarity-${useId()}`;
</script>

<style scoped lang="scss">
.rarity {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  white-space: nowrap;
}

.rarity__gem {
  flex: none;
}
</style>

<template>
  <!-- The Mana Bem logo: the drop with the check and the five colors + the name in Baloo 2 (docs/marca/README.md) -->
  <span class="app-logo" :style="{ '--logo-size': `${size}px` }">
    <img
      :src="size >= SYMBOL_MIN ? simbolo : size >= ENGRAVED_MIN ? gotaGravada : gota"
      alt=""
      aria-hidden="true"
      :width="size >= SYMBOL_MIN ? markSize : Math.round((size * 100) / 104)"
      :height="size >= SYMBOL_MIN ? markSize : size"
      class="app-logo__mark"
      draggable="false"
    />
    <span class="app-logo__name">Mana <span class="app-logo__accent">Bem</span></span>
  </span>
</template>

<script setup lang="ts">
import { computed } from 'vue';
import simbolo from '@/assets/marca/simbolo.svg';
import gota from '@/assets/marca/gota.svg';
import gotaGravada from '@/assets/marca/gota-gravada.svg';

/** Below ~38px the five colors don't read: the drop only (brand rule). */
const SYMBOL_MIN = 38;
/** From 32px the drop is the engraved one (proposal 013); below, the hatching blurs: the plain drop. */
const ENGRAVED_MIN = 32;

const props = withDefaults(defineProps<{ /** Height of the logo in px. */ size?: number }>(), {
  size: 50,
});

// The mockup's header draws the symbol 44px wide in a 50px-high logo
const markSize = computed(() => Math.round(props.size * 0.88));
</script>

<style scoped lang="scss">
.app-logo {
  display: inline-flex;
  align-items: center;
  gap: calc(var(--logo-size) * 0.2);
  min-height: var(--logo-size);
}

.app-logo__mark {
  display: block;
  flex: none;
}

// "Mana Bem" in normal case, with "Bem" in green (screen readers still read "Mana Bem")
.app-logo__name {
  font-family: var(--font-display);
  font-weight: 800;
  font-size: calc(var(--logo-size) * 0.44);
  line-height: 1;
  color: var(--ink);
  white-space: nowrap;
}

.app-logo__accent {
  color: var(--brand);
}
</style>

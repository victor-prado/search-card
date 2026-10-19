<template>
  <!-- The Mana Bem logo: the crystal drop in the ring of the five gems + the name in Cinzel (docs/marca/README.md) -->
  <span class="app-logo" :style="{ '--logo-size': `${size}px` }">
    <img
      :src="size >= RING_MIN ? emblema : gota"
      alt=""
      aria-hidden="true"
      :width="size >= RING_MIN ? markSize : Math.round((size * 100) / 104)"
      :height="size >= RING_MIN ? markSize : size"
      class="app-logo__mark"
      draggable="false"
    />
    <span class="app-logo__name">Mana Bem</span>
  </span>
</template>

<script setup lang="ts">
import { computed } from 'vue';
import emblema from '@/assets/marca/emblema.svg';
import gota from '@/assets/marca/gota.svg';

/** Below ~38px the ring and its gems don't read: the drop only (brand rule). */
const RING_MIN = 38;

const props = withDefaults(defineProps<{ /** Height of the logo in px. */ size?: number }>(), {
  size: 50,
});

// The mockup's header draws the round emblem 44px wide in a 50px-high logo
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

// "MANA BEM": Cinzel in capitals (the text stays "Mana Bem" for screen readers)
.app-logo__name {
  font-family: var(--font-display);
  font-weight: 800;
  font-size: calc(var(--logo-size) * 0.44);
  line-height: 1;
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--ink);
  white-space: nowrap;
}
</style>

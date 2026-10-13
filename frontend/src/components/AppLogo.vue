<template>
  <!-- The Mana Bem logo: Zé Maninha with the Manas' crown + the name in Fredoka (docs/marca/README.md) -->
  <span class="app-logo" :style="{ '--logo-size': `${size}px` }">
    <img
      :src="size >= CROWN_MIN ? gotinha : gotinhaSimples"
      alt=""
      aria-hidden="true"
      :width="
        Math.round((size * (size >= CROWN_MIN ? 128 : 100)) / (size >= CROWN_MIN ? 144 : 112))
      "
      :height="size"
      class="app-logo__mark"
      draggable="false"
    />
    <span class="app-logo__name">Mana <span class="app-logo__accent">Bem</span></span>
  </span>
</template>

<script setup lang="ts">
import gotinha from '@/assets/marca/gotinha.svg';
import gotinhaSimples from '@/assets/marca/gotinha-simples.svg';

/** Below ~38px the crown doesn't read: the plain drop only (brand rule). */
const CROWN_MIN = 38;

withDefaults(defineProps<{ /** Height of the mark in px. */ size?: number }>(), { size: 50 });
</script>

<style scoped lang="scss">
.app-logo {
  display: inline-flex;
  align-items: center;
  gap: calc(var(--logo-size) * 0.2);
}

.app-logo__mark {
  display: block;
  flex: none;
}

.app-logo__name {
  font-family: var(--font-display);
  font-weight: 700;
  font-size: calc(var(--logo-size) * 0.56);
  line-height: 1;
  letter-spacing: -0.5px;
  color: var(--ink);
  white-space: nowrap;
}

.app-logo__accent {
  color: var(--brand);
}
</style>

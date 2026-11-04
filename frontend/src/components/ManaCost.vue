<template>
  <span v-if="faces.length" class="mana-cost" role="img" :aria-label="`Custo de mana ${cost}`">
    <template v-for="(face, i) in faces" :key="i">
      <span v-if="i > 0" class="mana-cost__sep" aria-hidden="true">//</span>
      <template v-for="(s, j) in face" :key="j">
        <!-- Official symbol (mana-font); a text pip only for symbols the font lacks -->
        <i
          v-if="s.icon"
          class="ms ms-cost ms-shadow"
          :class="s.icon"
          :title="`{${s.symbol}}`"
          aria-hidden="true"
        ></i>
        <span v-else class="mana-pip" :title="`{${s.symbol}}`" aria-hidden="true">{{
          s.label
        }}</span>
      </template>
    </template>
  </span>
  <span v-else class="text-muted">—</span>
</template>

<script setup lang="ts">
import { computed } from 'vue';
import { parseManaCost } from '@/utils/mana';

/** A mana cost with the official mana symbols (docs/marca: never the brand's Manas here). */
const props = defineProps<{ cost: string | null }>();

const faces = computed(() => parseManaCost(props.cost));
</script>

<style scoped lang="scss">
// The symbols scale with the font size: 15px gives ~19px pips; a parent can change it
.mana-cost {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 0.2em;
  font-size: var(--mana-size, 15px);
  line-height: 1;
}

.mana-cost__sep {
  margin: 0 0.2em;
  color: var(--text-muted);
  font-size: 0.8em;
}
</style>

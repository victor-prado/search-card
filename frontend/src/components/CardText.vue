<template>
  <span class="card-text"
    ><template v-for="(part, i) in parts" :key="i"
      ><template v-if="part.type === 'text'">{{ part.text }}</template
      ><i
        v-else-if="part.icon"
        class="ms card-text__symbol"
        :class="[part.icon, { 'ms-cost': hasPip(part.symbol) }]"
        role="img"
        :aria-label="part.name"
        :title="`{${part.symbol}}`"
        lang="pt-BR"
      ></i
      ><span
        v-else
        class="mana-pip card-text__symbol"
        role="img"
        :aria-label="part.name"
        :title="`{${part.symbol}}`"
        lang="pt-BR"
        >{{ part.label }}</span
      ></template
    ></span
  >
</template>

<script setup lang="ts">
import { computed } from 'vue';
import { hasPip, parseCardText } from '@/utils/mana';

/**
 * Card text from Scryfall (Oracle, the Portuguese printed text, a ruling) with each `{…}` drawn as
 * the official mana symbol, in line with the text, as printed on the card (proposal 011). Screen
 * readers hear the symbol's Portuguese name ("virar", "mana branca"). Line breaks are kept by the
 * parent's `white-space`. The template has no whitespace between the parts on purpose: it would
 * show up next to the symbols.
 */
const props = defineProps<{ text: string }>();

const parts = computed(() => parseCardText(props.text));
</script>

<style scoped lang="scss">
// A little smaller than the letters, sitting on the line like the printed symbols, without
// changing the line height
.card-text__symbol {
  margin: 0 0.06em;
  font-size: 0.8em;
  vertical-align: 0.05em;
}
</style>

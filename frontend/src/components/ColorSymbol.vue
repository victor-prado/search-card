<template>
  <!-- A color as its official mana symbol (mana-font, docs/marca): the color filter and the chip of
       the active color. Decorative: the button or chip says the color's name. -->
  <i
    class="ms ms-cost ms-shadow color-symbol"
    :class="manaIcon(color)"
    :style="size ? { fontSize: `${size / 1.3}px` } : undefined"
    aria-hidden="true"
  ></i>
</template>

<script setup lang="ts">
import type { ColorFilterValue } from '@/types/api';
import { manaIcon } from '@/utils/mana';

/**
 * `size` is the symbol's diameter in px (mana-font draws it at 1.3em of the font size); without it,
 * a parent sets the font size.
 */
defineProps<{ color: ColorFilterValue; size?: number }>();
</script>

<style scoped lang="scss">
.color-symbol {
  display: block;
  flex: none;
}
</style>

<template>
  <!-- Cordel sutil (proposal 013): a small ornament under the card's name, two double rules with the
       plain drop in the middle. Decorative only. -->
  <div class="vignette" aria-hidden="true">
    <img :src="gota" alt="" width="14" height="15" draggable="false" />
  </div>
</template>

<script setup lang="ts">
// The plain drop: at 14px the engraved one's hatching blurs (docs/marca/README.md)
import gota from '@/assets/marca/gota.svg';
</script>

<style scoped lang="scss">
.vignette {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 132px;
  margin-top: 10px;
  color: var(--border-strong);

  &::before,
  &::after {
    content: '';
    flex: 1;
    border-top: 3px double currentColor;
  }

  img {
    display: block;
    flex: none;
  }
}
</style>

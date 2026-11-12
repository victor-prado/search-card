<template>
  <!-- Cordel em segredo (proposal 014): the end of the booklet, at the foot of the card detail,
       where cordel booklets print "fim": two double rules with the plain drop in the middle.
       Decorative only. -->
  <div class="vignette" aria-hidden="true">
    <img :src="gota" alt="" width="20" height="21" draggable="false" />
  </div>
</template>

<script setup lang="ts">
// The plain drop: at 20px the engraved one's hatching blurs (docs/marca/README.md)
import gota from '@/assets/marca/gota.svg';
</script>

<style scoped lang="scss">
.vignette {
  display: flex;
  justify-content: center;
  align-items: center;
  gap: 10px;
  padding-top: 32px;
  color: var(--border-strong);

  &::before,
  &::after {
    content: '';
    width: 44px;
    border-top: 3px double currentColor;
  }

  img {
    display: block;
    flex: none;
  }

  @media (max-width: 599px) {
    padding-top: 24px;
  }
}
</style>

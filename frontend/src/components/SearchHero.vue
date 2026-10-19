<template>
  <!-- Welcome card of the search screen (mockup "Busca — desktop"); on phones only the heading stays, for screen readers -->
  <div class="hero">
    <div class="hero__text">
      <h1 class="hero__title font-display">Pra você mandar bem no Magic</h1>
      <p class="hero__lead">
        Busque entre mais de 30 mil cartas de Magic: The Gathering. Texto, preço estimado e
        legalidade em cada formato, tudo num lugar só.
      </p>
    </div>
    <!-- The symbol and three generic green cards with sun frames (no official card back: fan content policy) -->
    <img
      :src="illustration"
      alt=""
      aria-hidden="true"
      width="230"
      height="180"
      class="hero__art"
      draggable="false"
    />
  </div>
</template>

<script setup lang="ts">
import illustration from '@/assets/marca/boas-vindas.svg';
</script>

<style scoped lang="scss">
.hero {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 16px 32px;
  padding: 20px 32px;
  background: var(--surface);
  border-radius: var(--radius-xl);

  @media (max-width: 599px) {
    position: absolute;
    width: 1px;
    height: 1px;
    padding: 0;
    overflow: hidden;
    clip: rect(0 0 0 0);
  }
}

.hero__text {
  flex: 1 1 420px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.hero__title {
  margin: 0;
  font-size: 34px;
  line-height: 1.05;

  @media (max-width: 1023px) {
    font-size: 28px;
  }
}

.hero__lead {
  max-width: 560px;
  margin: 0;
  font-size: 17px;
  line-height: 1.5;
  color: var(--text-secondary);
}

.hero__art {
  display: block;
  flex: none;
  user-select: none;

  @media (max-width: 1023px) {
    width: 172px;
    height: auto;
  }
}
</style>

<template>
  <div class="env-banner" role="note">
    <div class="page-container env-banner__inner">
      <strong>Homologação</strong>
      <span class="env-banner__text">
        Ambiente de testes<span class="env-banner__more">: os dados podem sumir</span>.
        <a :href="PRODUCTION_URL">Ir para o Mana Bem</a>
      </span>
    </div>
  </div>
</template>

<script setup lang="ts">
import { PRODUCTION_URL } from '@/utils/environment';

/**
 * Bar at the top of the staging site (task 67), so it is never taken for production. Dark, unlike
 * anything else in the header: the "Opine" button already uses the light sun.
 */
</script>

<style scoped lang="scss">
.env-banner {
  background: var(--ink);
  color: var(--sun-soft);
  border-bottom: 2px solid var(--sun);
  font-size: 13px;
  line-height: 1.4;
}

.env-banner__inner {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 0 10px;
  padding-top: 6px;
  padding-bottom: 6px;
}

.env-banner strong {
  font-weight: 800;
  letter-spacing: 1px;
  text-transform: uppercase;
}

.env-banner a {
  color: inherit;
  font-weight: 700;
  text-decoration: underline;
  white-space: nowrap;
}

// Phones: short enough for one line under the label
@media (max-width: 599px) {
  .env-banner__more {
    display: none;
  }
}
</style>

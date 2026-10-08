<template>
  <q-layout view="hHh lpr fff">
    <q-header class="app-header">
      <div class="page-container app-header__inner">
        <router-link to="/" class="app-brand">
          <AppLogo class="app-brand__logo" />
          <span class="app-brand__name font-display">MTG Card Search</span>
        </router-link>
        <nav aria-label="Principal" class="app-nav">
          <a href="#sobre">Sobre</a>
          <a v-if="supportUrl" :href="supportUrl" target="_blank" rel="noopener">Apoie o projeto</a>
        </nav>
      </div>
    </q-header>

    <!-- The header scrolls with the page (static), so the container must not reserve its height -->
    <q-page-container class="app-page">
      <router-view />
    </q-page-container>

    <!-- Scryfall attribution must stay visible (PRD §8) -->
    <footer id="sobre" class="app-footer">
      <div class="page-container app-footer__inner">
        <span>
          Dados e imagens de cartas fornecidos por
          <a href="https://scryfall.com" target="_blank" rel="noopener">Scryfall</a>. Projeto não
          oficial, sem vínculo com a Wizards of the Coast.
        </span>
        <a v-if="supportUrl" :href="supportUrl" target="_blank" rel="noopener">Apoie no Ko-fi</a>
      </div>
    </footer>
  </q-layout>
</template>

<script setup lang="ts">
import AppLogo from '@/components/AppLogo.vue';

const supportUrl = import.meta.env.QCLI_SUPPORT_URL;
</script>

<style scoped lang="scss">
.app-header {
  position: static;
  background: var(--bg);
  color: var(--text);
  border-bottom: 1px solid var(--divider);
}

.app-header__inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 24px;
  padding-top: 18px;
  padding-bottom: 18px;
}

.app-brand {
  display: flex;
  align-items: center;
  gap: 12px;
  color: var(--text);
  text-decoration: none;
}

.app-brand__logo {
  color: var(--accent);
}

.app-brand__name {
  font-weight: 700;
  font-size: 20px;
  letter-spacing: -0.01em;
}

.app-nav {
  display: flex;
  gap: 24px;
  font-size: 14px;

  a {
    color: var(--text-secondary);
    text-decoration: none;

    &:hover {
      color: var(--text);
    }
  }
}

.app-page {
  padding-top: 0 !important;
}

.app-footer {
  border-top: 1px solid var(--divider);
}

.app-footer__inner {
  display: flex;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 16px;
  padding-top: 20px;
  padding-bottom: 20px;
  font-size: 13px;
  color: var(--text-muted);
}
</style>

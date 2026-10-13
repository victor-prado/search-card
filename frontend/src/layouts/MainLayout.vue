<template>
  <q-layout view="hHh lpr fff">
    <q-header class="app-header">
      <div class="page-container app-header__inner">
        <router-link to="/" class="app-brand" aria-label="Mana Bem — início">
          <AppLogo :size="$q.screen.lt.sm ? 40 : 50" />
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
  background: var(--surface);
  color: var(--text);
  border-bottom: 1px solid var(--border);
}

.app-header__inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 24px;
  padding-top: 14px;
  padding-bottom: 14px;
}

.app-brand {
  display: flex;
  text-decoration: none;
  border-radius: var(--radius);
}

.app-nav {
  display: flex;
  gap: 24px;
  font-size: 15px;
  font-weight: 700;

  a {
    color: var(--text);
    text-decoration: none;

    &:hover {
      color: var(--accent);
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

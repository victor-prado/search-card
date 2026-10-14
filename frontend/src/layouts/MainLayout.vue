<template>
  <q-layout view="hHh lpr fff">
    <!-- Phone search: the search field below continues the header, so no line between them -->
    <q-header
      class="app-header"
      :class="{ 'app-header--joined': isPhone && route.name === 'search' }"
    >
      <!-- Phone, card detail: back to the search on the left, the logo in the middle (mockup "Detalhe da carta") -->
      <div v-if="isPhone && isCard" class="app-header__inner app-header__inner--detail">
        <a :href="back.href.value" class="app-header__back" @click.prevent="back.goBack">
          <svg
            width="18"
            height="18"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2.4"
            stroke-linecap="round"
            stroke-linejoin="round"
            aria-hidden="true"
          >
            <path d="M15 6l-6 6 6 6" />
          </svg>
          Busca
        </a>
        <router-link to="/" class="app-brand" aria-label="Mana Bem, versão beta — início">
          <AppLogo :size="36" />
          <span class="app-beta" aria-hidden="true">Beta</span>
        </router-link>
        <span class="app-header__spacer" aria-hidden="true"></span>
      </div>

      <div v-else class="page-container app-header__inner">
        <router-link to="/" class="app-brand" aria-label="Mana Bem, versão beta — início">
          <AppLogo :size="isPhone ? 40 : 50" />
          <span class="app-beta" aria-hidden="true">Beta</span>
        </router-link>

        <!-- Desktop, card detail: a search field in place of the links (mockup "Detalhe da carta (DFC)") -->
        <form v-if="isCard" role="search" class="app-search" @submit.prevent="searchOther">
          <svg
            width="20"
            height="20"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2.4"
            stroke-linecap="round"
            aria-hidden="true"
          >
            <circle cx="11" cy="11" r="7" />
            <path d="M20 20l-3.5-3.5" />
          </svg>
          <input
            v-model="other"
            type="search"
            class="app-search__input"
            aria-label="Buscar outra carta"
            placeholder="Buscar outra carta…"
            enterkeyhint="search"
          />
        </form>

        <nav v-else aria-label="Principal" class="app-nav">
          <button v-if="!isPhone" type="button" class="app-nav__link" @click="aboutOpen = true">
            Sobre
          </button>
          <a
            v-if="supportUrl"
            :href="supportUrl"
            target="_blank"
            rel="noopener"
            class="app-support"
          >
            {{ isPhone ? 'Apoie' : 'Apoie o projeto' }}
          </a>
        </nav>
      </div>
    </q-header>

    <!-- The header scrolls with the page (static), so the container must not reserve its height -->
    <q-page-container class="app-page">
      <router-view />
    </q-page-container>

    <!-- Scryfall attribution must stay visible (PRD §8) -->
    <footer class="app-footer">
      <div class="page-container app-footer__inner">
        <span>
          Dados e imagens de cartas fornecidos por
          <a href="https://scryfall.com" target="_blank" rel="noopener">Scryfall</a>.
        </span>
        <span>
          <strong>Versão beta</strong> · Mana Bem é um projeto de fã, sem vínculo com a Wizards of
          the Coast.
          <button
            v-if="isPhone && !isCard"
            type="button"
            class="app-footer__about"
            @click="aboutOpen = true"
          >
            Sobre
          </button>
        </span>
      </div>
    </footer>

    <q-dialog v-model="aboutOpen">
      <div class="about">
        <div class="about__head">
          <ZeManinha expressao="piscadinha" :size="72" />
          <h2 class="about__title font-display">Sobre o Mana Bem</h2>
        </div>
        <p>
          Busca de cartas de Magic: The Gathering, sem anúncios e sem conta: texto Oracle, preço
          estimado e legalidade em cada formato, tudo num lugar só. Uma carta, um resultado.
        </p>
        <p>
          Os dados e as imagens vêm do
          <a href="https://scryfall.com" target="_blank" rel="noopener">Scryfall</a> e são
          atualizados uma vez por dia. Os preços são estimativas da impressão representativa de cada
          carta, não preço de venda.
        </p>
        <p>
          <strong>Versão beta.</strong> Mana Bem é um projeto de fã, sem vínculo com a Wizards of
          the Coast.
        </p>
        <div class="about__actions">
          <a
            v-if="supportUrl"
            :href="supportUrl"
            target="_blank"
            rel="noopener"
            class="app-support"
          >
            Apoie o projeto
          </a>
          <button v-close-popup type="button" class="about__close">Fechar</button>
        </div>
      </div>
    </q-dialog>
  </q-layout>
</template>

<script setup lang="ts">
import { useQuasar } from 'quasar';
import { computed, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import AppLogo from '@/components/AppLogo.vue';
import ZeManinha from '@/components/ZeManinha.vue';
import { useBackToSearch } from '@/composables/back-to-search';

/**
 * Header and footer of the mockup. The header changes with the screen: logo + "Sobre" + "Apoie o
 * projeto" on the search; on the card detail, a "Buscar outra carta" field (desktop) or a way back
 * to the search (phone). The footer keeps the Scryfall attribution (PRD §8) and the beta notice.
 */
const supportUrl = import.meta.env.QCLI_SUPPORT_URL;

const $q = useQuasar();
const route = useRoute();
const router = useRouter();
const back = useBackToSearch();

const isPhone = computed(() => $q.screen.xs);
const isCard = computed(() => route.name === 'card');

const aboutOpen = ref(false);

const other = ref('');
function searchOther() {
  const q = other.value.trim();
  other.value = '';
  void router.push({ name: 'search', query: q ? { q } : {} });
}
</script>

<style scoped lang="scss">
.app-header {
  position: static;
  background: var(--surface);
  color: var(--text);
  border-bottom: 1px solid var(--border);
}

.app-header--joined {
  border-bottom-color: transparent;
}

.app-header__inner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px 24px;
  padding-top: 14px;
  padding-bottom: 14px;

  // One height for every phone variant: a header that changes height between screens makes
  // QLayout re-measure in a ResizeObserver loop
  @media (max-width: 599px) {
    box-sizing: border-box;
    flex-wrap: nowrap;
    gap: 12px;
    height: 68px;
    padding-top: 0;
    padding-bottom: 0;
  }
}

.app-header__inner--detail {
  padding: 0 12px;
}

.app-header__back {
  display: flex;
  align-items: center;
  gap: 4px;
  min-height: 44px;
  padding: 0 8px;
  font-size: 15px;
  font-weight: 800;
  text-decoration: none;
}

// Same width as the back link, so the logo stays centered
.app-header__spacer {
  width: 84px;
}

.app-brand {
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  text-decoration: none;
  border-radius: var(--radius);
}

.app-beta {
  padding: 3px 9px;
  border-radius: var(--radius-pill);
  background: var(--surface-active);
  color: var(--accent);
  font-size: 11px;
  font-weight: 800;
  line-height: 1.5;
  letter-spacing: 1px;
  text-transform: uppercase;
}

.app-nav {
  display: flex;
  align-items: center;
  gap: 8px;
}

.app-nav__link {
  min-height: 44px;
  padding: 0 14px;
  border: 0;
  border-radius: 10px;
  background: none;
  color: var(--text);
  font: inherit;
  font-size: 15px;
  font-weight: 700;
  cursor: pointer;

  &:hover {
    color: var(--accent);
  }
}

.app-support {
  display: inline-flex;
  align-items: center;
  min-height: 44px;
  padding: 0 16px;
  border-radius: var(--radius-pill);
  background: var(--yellow);
  color: var(--ink);
  font-size: 15px;
  font-weight: 700;
  text-decoration: none;

  &:hover {
    color: var(--ink);
    background: #ffb23e;
  }

  @media (max-width: 599px) {
    padding: 0 14px;
    font-size: 14px;
    font-weight: 800;
  }
}

.app-search {
  flex: 1 1 320px;
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 46px;
  padding: 0 14px;
  background: var(--bg);
  border: 2px solid var(--border);
  border-radius: 14px;
  color: var(--text-secondary);

  &:focus-within {
    border-color: var(--brand);
    box-shadow: 0 0 0 4px var(--focus-ring);
  }
}

.app-search__input {
  flex: 1;
  min-width: 0;
  border: 0;
  outline: none;
  background: transparent;
  color: var(--text);
  font: inherit;
  font-size: 16px;
  font-weight: 600;

  &::placeholder {
    color: var(--text-muted);
  }
}

.app-page {
  padding-top: 0 !important;
}

.app-footer {
  background: var(--ink);
  color: #dcd5f0;

  a {
    color: var(--lilac);

    &:hover {
      color: #ffffff;
    }
  }

  :focus-visible {
    outline-color: var(--lilac);
  }
}

.app-footer__inner {
  display: flex;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 8px 24px;
  padding-top: 20px;
  padding-bottom: 20px;
  font-size: 13px;
  line-height: 1.5;

  @media (max-width: 599px) {
    display: block;
    padding-top: 16px;
    padding-bottom: 16px;
    font-size: 12px;

    span + span::before {
      content: ' ';
    }
  }
}

.app-footer__about {
  position: relative;
  min-height: 24px;
  margin-left: 4px;
  padding: 0;
  border: 0;
  background: none;
  color: var(--lilac);
  font: inherit;
  text-decoration: underline;
  cursor: pointer;
}

// ─── "Sobre" dialog ───

.about {
  width: min(480px, calc(100vw - 32px));
  padding: 24px;
  background: var(--surface);
  color: var(--text);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow);

  p {
    margin: 0 0 12px;
    line-height: 1.55;
    color: var(--text-secondary);
  }
}

.about__head {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.about__title {
  margin: 0;
  font-size: 24px;
  line-height: 1.1;
}

.about__actions {
  display: flex;
  justify-content: flex-end;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 8px;
}

.about__close {
  min-height: 44px;
  padding: 0 18px;
  border: 2px solid var(--border);
  border-radius: var(--radius);
  background: var(--surface);
  color: var(--text);
  font: inherit;
  font-size: 15px;
  font-weight: 700;
  cursor: pointer;
}

// Touch targets of at least 44px without changing the layout (logo 36–40px tall, "Sobre" inline)
.app-brand::after {
  content: '';
  position: absolute;
  inset: -4px 0;
}

.app-footer__about::after {
  content: '';
  position: absolute;
  inset: -10px -6px;
}
</style>

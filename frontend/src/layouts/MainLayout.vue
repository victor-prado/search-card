<template>
  <q-layout view="hHh lpr fff">
    <!-- Phone search: the search field below continues the header, so no line between them -->
    <q-header
      class="app-header"
      :class="{
        'app-header--joined': isPhone && route.name === 'search' && !onHome,
        'app-header--home': onHome,
      }"
    >
      <!-- Staging site only (QCLI_ENVIRONMENT=staging): the same on every screen, so the header height holds -->
      <EnvironmentBanner v-if="isStaging" />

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
          <AppLogo :size="40" />
          <span class="app-beta" aria-hidden="true">Beta</span>
        </router-link>
        <span class="app-header__spacer" aria-hidden="true"></span>
      </div>

      <div
        v-else
        class="page-container app-header__inner"
        :class="{ 'app-header__inner--home': onHome }"
      >
        <!-- The home page has the big logo in the middle: the header keeps only the links -->
        <router-link
          v-if="!onHome"
          to="/"
          class="app-brand"
          aria-label="Mana Bem, versão beta — início"
        >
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
          <router-link v-if="!isPhone" :to="{ name: 'about' }" class="app-nav__link"
            >Sobre</router-link
          >
          <button type="button" class="app-feedback" @click="feedback.open">
            <FeedbackIcon />
            Opine
          </button>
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
          <router-link
            v-if="isPhone && route.name !== 'about'"
            :to="{ name: 'about' }"
            class="app-footer__about"
          >
            Sobre o projeto
          </router-link>
        </span>
      </div>
    </footer>

    <FeedbackDialog />
  </q-layout>
</template>

<script setup lang="ts">
import { useQuasar } from 'quasar';
import { computed, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import AppLogo from '@/components/AppLogo.vue';
import EnvironmentBanner from '@/components/EnvironmentBanner.vue';
import FeedbackDialog from '@/components/FeedbackDialog.vue';
import FeedbackIcon from '@/components/FeedbackIcon.vue';
import { useBackToSearch } from '@/composables/back-to-search';
import { useFeedbackDialog } from '@/composables/feedback-dialog';
import { isStaging } from '@/utils/environment';
import { fromQuery, isHome } from '@/utils/search-state';

/**
 * Header and footer of the mockup. The header changes with the screen: logo + "Sobre" (desktop) and
 * "Opine" on the search and the "Sobre" page; on the card detail, a "Buscar outra carta" field (desktop) or a way
 * back to the search (phone); on the home page, only the links (the logo is big in the middle). The footer keeps the Scryfall attribution (PRD §8) and the beta notice,
 * plus the link to "Sobre" on phones.
 */

const $q = useQuasar();
const route = useRoute();
const router = useRouter();
const back = useBackToSearch();
const feedback = useFeedbackDialog();

const isPhone = computed(() => $q.screen.xs);
const isCard = computed(() => route.name === 'card');
const onHome = computed(() => route.name === 'search' && isHome(fromQuery(route.query)));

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

// Home page: no bar, just the links over the page (mockup "Início")
.app-header--home {
  background: var(--bg);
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

// Without the logo, the same height as with it (50px + padding): a header that changes height
// between screens makes QLayout re-measure in a ResizeObserver loop
.app-header__inner--home {
  justify-content: flex-end;

  @media (min-width: 600px) {
    min-height: 78px;
  }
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
  display: inline-flex;
  align-items: center;
  min-height: 44px;
  padding: 0 14px;
  border-radius: 10px;
  color: var(--text);
  font-size: 15px;
  font-weight: 700;
  text-decoration: none;

  &:hover {
    color: var(--accent);
  }

  // On the "Sobre" page itself (mockup "Sobre — desktop")
  &.router-link-exact-active {
    background: #e8f5ee;
    color: var(--accent);
    font-weight: 800;
  }
}

.app-feedback {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  min-height: 44px;
  padding: 0 18px;
  border: 0;
  border-radius: var(--radius-pill);
  background: var(--sun-soft);
  color: var(--ink);
  font: 800 15px var(--font-sans);
  cursor: pointer;

  &:hover {
    background: var(--sun-soft-hover);
  }

  @media (max-width: 599px) {
    gap: 6px;
    padding: 0 14px;
    font-size: 14px;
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
  border-top: 3px solid var(--sun);
  color: #cce0d5;

  a {
    color: var(--green-light);

    &:hover {
      color: #ffffff;
    }
  }

  :focus-visible {
    outline-color: var(--green-light);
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

.app-footer .app-footer__about {
  position: relative;
  margin-left: 4px;
  font-weight: 700;
}

// Touch targets of at least 44px without changing the layout (logo 40px tall on the phone, "Sobre o projeto" inline)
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

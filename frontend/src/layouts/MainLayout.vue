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

      <div
        class="page-container app-header__inner"
        :class="{
          'app-header__inner--home': onHome,
          'app-header__inner--card': isPhone && isCard,
        }"
      >
        <!-- The home page has the big logo in the middle: the header keeps only the links -->
        <router-link
          v-if="!onHome"
          to="/"
          class="app-brand"
          aria-label="Mana Bem, versão beta — início"
        >
          <!-- Phone, card detail: just the symbol, to leave room for the search field (proposal 012) -->
          <img
            v-if="isPhone && isCard"
            :src="simbolo"
            alt=""
            width="40"
            height="40"
            class="app-brand__symbol"
            draggable="false"
          />
          <template v-else>
            <AppLogo :size="isPhone ? 40 : 50" />
            <span class="app-beta" aria-hidden="true">Beta</span>
          </template>
        </router-link>

        <!-- Card detail: a search field and "Busca avançada" in place of the links (mockup "Detalhe da
             carta (DFC)", proposal 012) -->
        <div v-if="isCard" role="search" class="app-search">
          <!-- Keyed by the route, so the field starts blank on each card and after leaving one -->
          <SearchBox
            ref="otherBox"
            :key="route.fullPath"
            mode="name"
            query=""
            :auto-commit="false"
            compact
            class="app-search__field"
            @search="searchOther"
            @open="openOther"
          />
          <button
            ref="advancedToggle"
            type="button"
            class="app-advanced"
            :class="{ 'app-advanced--open': advancedOpen }"
            :aria-label="isPhone ? 'Busca avançada' : undefined"
            :aria-expanded="isDesktop ? advancedOpen : undefined"
            :aria-controls="isDesktop ? advancedId : undefined"
            :aria-haspopup="isDesktop ? undefined : 'dialog'"
            @click="toggleAdvanced"
          >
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
              <path d="M4 6h16M7 12h10M10 18h4" />
            </svg>
            <template v-if="!isPhone">
              Busca avançada
              <svg
                v-if="isDesktop"
                width="16"
                height="16"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                stroke-width="2.6"
                stroke-linecap="round"
                stroke-linejoin="round"
                aria-hidden="true"
                class="app-advanced__chevron"
              >
                <path d="M6 9l6 6 6-6" />
              </svg>
            </template>
          </button>
        </div>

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

      <!-- Desktop, card detail: the home page's filters, over the page (proposal 012) -->
      <div
        v-if="isCard && isDesktop && advancedOpen"
        ref="advancedPanel"
        class="app-advanced-panel"
      >
        <div class="page-container">
          <AdvancedSearchPanel
            :id="advancedId"
            v-model="advancedDraft"
            role="region"
            aria-label="Busca avançada"
            class="app-advanced-panel__card"
            @apply="(filters) => applyAdvanced({ filters })"
          >
            <p v-if="startNote" class="app-advanced-panel__note">
              Começa com os filtros da busca de onde você veio:
              <strong>{{ startNote }}</strong
              >. O nome digitado no campo entra junto.
            </p>
          </AdvancedSearchPanel>
        </div>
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

    <!-- Phones and tablets, card detail: the search's filter sheet -->
    <FilterSheet
      v-if="isCard && !isDesktop"
      v-model:open="sheetOpen"
      title="Busca avançada"
      :state="advancedStart"
      @apply="applyAdvanced"
    />
  </q-layout>
</template>

<script setup lang="ts">
import { useQuasar } from 'quasar';
import { computed, onBeforeUnmount, ref, useId, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import simbolo from '@/assets/marca/simbolo.svg';
import AdvancedSearchPanel from '@/components/AdvancedSearchPanel.vue';
import AppLogo from '@/components/AppLogo.vue';
import EnvironmentBanner from '@/components/EnvironmentBanner.vue';
import FeedbackDialog from '@/components/FeedbackDialog.vue';
import FeedbackIcon from '@/components/FeedbackIcon.vue';
import FilterSheet from '@/components/FilterSheet.vue';
import SearchBox from '@/components/SearchBox.vue';
import { useBackToSearch } from '@/composables/back-to-search';
import { useFeedbackDialog } from '@/composables/feedback-dialog';
import { searchTracker, usage } from '@/services/api/usage';
import type { CardSuggestion } from '@/types/api';
import { suggestionPosition } from '@/utils/behavior';
import { isStaging } from '@/utils/environment';
import {
  activeFilterChips,
  advancedSearch,
  advancedSearchStart,
  emptyState,
  fromQuery,
  isHome,
  toQuery,
  type SearchFilters,
  type SearchState,
} from '@/utils/search-state';

/**
 * Header and footer of the mockup. The header changes with the screen: logo + "Sobre" (desktop) and
 * "Opine" on the search and the "Sobre" page; on the card detail, a "Buscar outra carta" field and
 * "Busca avançada" (proposal 012; on phones, with the symbol alone in place of the logo); on the
 * home page, only the links (the logo is big in the middle). The footer keeps the Scryfall
 * attribution (PRD §8) and the beta notice, plus the link to "Sobre" on phones.
 */

const $q = useQuasar();
const route = useRoute();
const router = useRouter();
const back = useBackToSearch();
const feedback = useFeedbackDialog();

const isPhone = computed(() => $q.screen.xs);
const isCard = computed(() => route.name === 'card');
const onHome = computed(() => route.name === 'search' && isHome(fromQuery(route.query)));

// ─── "Busca avançada" in the card detail (proposal 012) ───

const isDesktop = computed(() => $q.screen.gt.sm);
const otherBox = ref<InstanceType<typeof SearchBox>>();
const advancedToggle = ref<HTMLButtonElement>();
const advancedPanel = ref<HTMLElement>();
const advancedId = `${useId()}-advanced`;
/** Desktop: the panel below the header. Phones and tablets: the filter sheet. */
const advancedOpen = ref(false);
const sheetOpen = ref(false);
/** Where this opening started: the search the card came from and the typed name. */
const advancedStart = ref<SearchState>(emptyState());
const advancedDraft = ref<SearchFilters>(emptyState().filters);

/** What the panel starts with, when it came from a search: "Azul · Legal em Commander". */
const startNote = computed(() =>
  activeFilterChips({ ...advancedStart.value, query: '' })
    .map((chip) => chip.label)
    .join(' · '),
);

function toggleAdvanced() {
  if (advancedOpen.value) return closeAdvanced();
  advancedStart.value = advancedSearchStart(back.previousSearch(), otherBox.value?.typed() ?? '');
  usage.track('advanced_filters_open', { from: 'card' });
  if (!isDesktop.value) {
    sheetOpen.value = true;
    return;
  }
  advancedDraft.value = { ...advancedStart.value.filters };
  advancedOpen.value = true;
}

function closeAdvanced(focusToggle = false) {
  advancedOpen.value = false;
  if (focusToggle) advancedToggle.value?.focus();
}

/** "Ver cartas" / "Ver N resultados": a new search, a new history entry, so "back" returns to the card. */
function applyAdvanced(patch: Partial<Pick<SearchState, 'filters' | 'sort' | 'dir'>>) {
  advancedOpen.value = false;
  // The field stays in view above the desktop panel: what is typed by now counts
  const typed = otherBox.value?.typed() ?? advancedStart.value.query;
  void router.push({
    name: 'search',
    query: toQuery(advancedSearch({ ...advancedStart.value, query: typed }, patch)),
  });
}

// Esc and a click outside close the panel, as a menu would
function onKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape') closeAdvanced(true);
}
function onPointerdown(event: PointerEvent) {
  const target = event.target as Node | null;
  if (advancedPanel.value?.contains(target) || advancedToggle.value?.contains(target)) return;
  closeAdvanced();
}
watch(advancedOpen, (open) => {
  if (open) {
    document.addEventListener('keydown', onKeydown);
    document.addEventListener('pointerdown', onPointerdown);
  } else {
    document.removeEventListener('keydown', onKeydown);
    document.removeEventListener('pointerdown', onPointerdown);
  }
});
onBeforeUnmount(() => {
  document.removeEventListener('keydown', onKeydown);
  document.removeEventListener('pointerdown', onPointerdown);
});

// Another card, or leaving the detail: the panel and the sheet close
watch(
  () => route.fullPath,
  () => {
    advancedOpen.value = false;
    sheetOpen.value = false;
  },
);

/** The "Buscar outra carta" field: Enter or "Ver todos" searches by name. */
function searchOther(query: string) {
  if (query) usage.track('search_entry', { via: 'enter' });
  void router.push({ name: 'search', query: query ? { q: query } : {} });
}

/** A suggestion opens that card straight away, as on the search. */
function openOther(card: CardSuggestion, _query: string, index: number) {
  usage.track('search_entry', {
    via: 'suggestion',
    suggestion_position: suggestionPosition(index),
  });
  searchTracker.pickedSuggestion();
  void router.push({ name: 'card', params: { id: card.id } });
}
</script>

<style scoped lang="scss">
.app-header {
  // Static, so the header scrolls with the page; relative only to place the "Busca avançada" panel
  position: relative;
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

// Without the logo, the same height as with it (50px + padding): a header that changes height
// between screens makes QLayout re-measure in a ResizeObserver loop
.app-header__inner--home {
  justify-content: flex-end;

  @media (min-width: 600px) {
    min-height: 78px;
  }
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
  gap: 12px;
  min-width: 0;
}

.app-search__field {
  flex: 1 1 auto;
  min-width: 0;
}

// "Busca avançada" (proposal 012): as tall as the field beside it
.app-advanced {
  flex: none;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  min-height: 46px;
  padding: 0 16px;
  border: 2px solid var(--border);
  border-radius: 14px;
  background: var(--surface);
  color: var(--accent);
  font: 800 15px var(--font-sans);
  white-space: nowrap;
  cursor: pointer;

  &:hover,
  &--open {
    background: var(--surface-active);
  }
}

.app-advanced__chevron {
  transition: transform 0.15s;

  .app-advanced--open & {
    transform: rotate(180deg);
  }

  @media (prefers-reduced-motion: reduce) {
    transition: none;
  }
}

// Phone, card detail: symbol · field · button, in the same 68px
.app-header__inner--card {
  gap: 8px;

  .app-brand {
    flex: none;
    justify-content: center;
    width: 44px;
  }

  .app-search {
    flex: 1 1 auto;
    gap: 8px;
  }

  .app-advanced {
    justify-content: center;
    width: 44px;
    min-height: 44px;
    height: 44px;
    padding: 0;
    border-radius: 12px;
  }

  // The suggestions take the header's width, over the symbol and the button
  :deep(.search-box__list) {
    left: -52px;
    right: -52px;
    width: auto;
  }
}

.app-brand__symbol {
  display: block;
}

// Desktop, card detail: the filters over the page, just below the header
.app-advanced-panel {
  position: absolute;
  top: calc(100% + 8px);
  left: 0;
  right: 0;
  z-index: 10;
}

.app-advanced-panel__card {
  border: 1px solid var(--border);
  box-shadow: 0 18px 48px rgba(15, 42, 36, 0.22);
}

.app-advanced-panel__note {
  margin: 0 0 16px;
  font-size: 13px;
  color: var(--text-secondary);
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

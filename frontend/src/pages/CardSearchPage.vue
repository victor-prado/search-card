<template>
  <q-page class="search-page">
    <SearchHome
      v-if="home"
      class="page-container"
      :mode="state.mode"
      :compact="!isDesktop"
      @update:mode="(mode) => update({ mode })"
      @search="onSearch"
      @open="openSuggestion"
      @apply="(filters) => update({ filters })"
      @open-filters="openSheet"
    />

    <section v-if="!home" class="page-container search-page__top">
      <h1 class="sr-only">Buscar cartas</h1>
      <SearchBox
        :mode="state.mode"
        :query="state.query"
        @update:mode="(mode) => update({ mode })"
        @search="onSearch"
        @open="openSuggestion"
      />
    </section>

    <div v-if="!home" class="page-container search-page__body">
      <aside v-if="isDesktop" aria-label="Filtros" class="filters-aside">
        <div class="filters-aside__head">
          <h2 class="filters-aside__title font-display">Filtros</h2>
          <button v-if="hasFilters" type="button" class="link-btn" @click="clearFilters">
            Limpar
          </button>
        </div>
        <FilterPanel
          :model-value="state.filters"
          @update:model-value="(filters) => update({ filters })"
        />
      </aside>

      <section ref="resultsEl" aria-label="Resultados" class="results" :aria-busy="loading">
        <div v-if="showHead" class="results__head">
          <div class="results__count">
            <img
              :src="gota"
              alt=""
              aria-hidden="true"
              width="34"
              height="35"
              class="results__gota"
              draggable="false"
            />
            <span class="results__count-text font-display" aria-live="polite">{{
              countLabel
            }}</span>
          </div>
          <SortControl
            v-if="isDesktop"
            :sort="currentSort"
            :dir="currentDir"
            :options="sorts"
            @update:sort="(sort) => update(withSort(state, sort))"
            @update:dir="(dir) => update(withDirection(state, dir))"
          />
        </div>

        <ul v-if="chips.length" class="chips" aria-label="Filtros ativos">
          <li v-for="chip in chips" :key="chip.key" class="chip">
            <ColorSymbol
              v-for="c in chip.colors ?? []"
              :key="c"
              :color="c"
              :size="16"
              class="chip__dot"
            />
            {{ chip.label }}
            <button
              v-if="isDesktop"
              type="button"
              class="chip__remove"
              :aria-label="chip.removeLabel"
              :title="chip.removeLabel"
              @click="update(removeChip(state, chip.key))"
            >
              ×
            </button>
          </li>
        </ul>

        <q-linear-progress
          v-if="!searching"
          :style="{ visibility: loading ? 'visible' : 'hidden' }"
          indeterminate
          color="secondary"
          class="results__progress"
        />

        <SearchLoading v-if="searching" :summary="summary" :compact="!isDesktop" />

        <BrandMessage
          v-else-if="error"
          alert
          :title="error.title"
          :text="error.detail"
          :actions="[{ label: 'Tentar de novo', primary: true, onClick: load }]"
        />

        <template v-else-if="page">
          <BrandMessage
            v-if="page.content.length === 0"
            title="Nenhuma carta encontrada"
            :text="empty.text"
            :actions="emptyActions"
            :class="{ 'results--stale': loading }"
          />
          <template v-else>
            <CardResults
              :cards="page.content"
              :compact="!isDesktop"
              :class="{ 'results--stale': loading }"
              @open="openResult"
            />
            <div v-if="page.totalPages > 1" class="results__pages">
              <q-pagination
                :model-value="page.page + 1"
                :max="page.totalPages"
                :max-pages="isDesktop ? 7 : 5"
                direction-links
                boundary-numbers
                color="dark"
                active-color="primary"
                active-text-color="white"
                aria-label="Páginas de resultados"
                @update:model-value="goToPage"
              />
            </div>
          </template>
          <template v-if="page.content.length && inReais">
            <p v-if="isDesktop" class="results__note">
              Preços são estimativas do mercado americano (TCGplayer, via Scryfall) para a impressão
              representativa de cada carta, convertidas pelo dólar do Banco Central e atualizadas
              uma vez por dia. Nas lojas brasileiras podem ser diferentes. Não são preço de venda.
            </p>
            <p v-else class="results__note">
              Preços estimados nos EUA, convertidos pelo dólar do dia. Não são preço de venda.
            </p>
          </template>
          <p v-else-if="page.content.length && isDesktop" class="results__note">
            Preços são estimativas da impressão representativa de cada carta, atualizadas uma vez
            por dia. Não são preço de venda.
          </p>
          <p v-else-if="page.content.length" class="results__note">
            Preços são estimativas atualizadas uma vez por dia. Não são preço de venda.
          </p>
        </template>
      </section>
    </div>

    <!-- Mobile: filters and sort live in a bar at the bottom; filters open in a sheet -->
    <div v-if="!isDesktop && !home" class="mobile-bar">
      <button
        type="button"
        class="outline-btn mobile-bar__filters"
        aria-haspopup="dialog"
        @click="openSheet"
      >
        <svg
          width="18"
          height="18"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
          stroke-linecap="round"
          aria-hidden="true"
        >
          <path d="M4 6h16M7 12h10M10 18h4" />
        </svg>
        Filtros
        <span v-if="activeFilters" class="mobile-bar__badge tabular-nums">{{ activeFilters }}</span>
      </button>
      <SortControl
        variant="toggle"
        label="Ordenar"
        label-hidden
        :sort="currentSort"
        :dir="currentDir"
        :options="sorts"
        @update:sort="(sort) => update(withSort(state, sort))"
        @update:dir="(dir) => update(withDirection(state, dir))"
      />
    </div>

    <q-dialog v-model="sheetOpen" position="bottom" @hide="countRequest?.abort()">
      <div class="sheet">
        <div class="sheet__grip" aria-hidden="true"></div>
        <div class="sheet__head">
          <h2 class="sheet__title font-display">Filtros</h2>
          <button type="button" class="link-btn sheet__clear" @click="draft = emptyFilters()">
            Limpar
          </button>
          <button
            type="button"
            class="icon-btn sheet__close"
            aria-label="Fechar filtros"
            @click="sheetOpen = false"
          >
            <svg
              width="20"
              height="20"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2.2"
              stroke-linecap="round"
              aria-hidden="true"
            >
              <path d="M6 6l12 12M18 6L6 18" />
            </svg>
          </button>
        </div>
        <div class="sheet__body">
          <FilterPanel ref="sheetPanel" v-model="draft" />
          <!-- Sorting rides along with the filters: it applies on "Ver N resultados" too -->
          <div class="sheet__sort">
            <span class="sheet__sort-title" aria-hidden="true">Ordenar por</span>
            <SortControl
              label-hidden
              :sort="effectiveSort(draftState)"
              :dir="sortDirection(draftState)"
              :options="sorts"
              class="sheet__sort-control"
              @update:sort="(sort) => (draftSort = withSort(state, sort))"
              @update:dir="
                (dir) => (draftSort = { ...draftSort, ...withDirection(draftState, dir) })
              "
            />
          </div>
        </div>
        <div class="sheet__actions">
          <button type="button" class="primary-btn" @click="applySheet">{{ applyLabel }}</button>
        </div>
      </div>
    </q-dialog>
  </q-page>
</template>

<script setup lang="ts">
import { useQuasar } from 'quasar';
import { computed, onBeforeUnmount, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import CardResults from '@/components/CardResults.vue';
import gota from '@/assets/marca/gota.svg';
import FilterPanel from '@/components/FilterPanel.vue';
import ColorSymbol from '@/components/ColorSymbol.vue';
import SearchBox from '@/components/SearchBox.vue';
import SearchHome from '@/components/SearchHome.vue';
import SearchLoading from '@/components/SearchLoading.vue';
import SortControl from '@/components/SortControl.vue';
import BrandMessage, { type MessageAction } from '@/components/BrandMessage.vue';
import { ApiError, cardApi, isCanceled } from '@/services/api';
import { searchTracker, usage } from '@/services/api/usage';
import type { CardSuggestion, CardSummary, Page } from '@/types/api';
import {
  activeFilters as usedFilters,
  duration,
  searchKind,
  suggestionPosition,
} from '@/utils/behavior';
import { debounce } from '@/utils/debounce';
import { priceCurrency } from '@/utils/format';
import {
  activeFilterChips,
  effectiveSort,
  emptyFilters,
  emptyResult,
  filterCount,
  fromQuery,
  isHome,
  removeChip,
  resultCountLabel,
  searchSummary,
  sortDirection,
  sortOptions,
  toQuery,
  toSearchParams,
  withDirection,
  withSort,
  type SearchFilters,
  type SearchState,
} from '@/utils/search-state';

/**
 * Search screen (mockup "Busca de cartas"): the route's query string is the state, so every search
 * is a shareable link and "back" from a card returns to the same results. With nothing searched yet
 * it is the home page (mockup "Início", `SearchHome`), which searches nothing.
 */
const route = useRoute();
const router = useRouter();
const $q = useQuasar();

const isDesktop = computed(() => $q.screen.gt.sm);
const state = computed(() => fromQuery(route.query));
const home = computed(() => isHome(state.value));

/**
 * The URL for a change; anything but a page change goes back to the first page. Leaving the home
 * page takes a new history entry, so "back" returns to it; the rest replaces the current one.
 * Filters applied from the home page with none marked list the whole catalog, by name.
 */
function navigate(patch: Partial<SearchState>) {
  const next = { ...state.value, page: 0, ...patch };
  if (!home.value) return router.replace({ query: toQuery(next) });
  if ('filters' in patch && isHome(next)) next.sort = 'name';
  const location = { query: toQuery(next) };
  return isHome(next) ? router.replace(location) : router.push(location);
}

/** Applies a change. */
function update(patch: Partial<SearchState>) {
  void navigate(patch);
}

const activeFilters = computed(() => filterCount(state.value.filters));
const hasFilters = computed(() => activeFilters.value > 0);
const chips = computed(() => activeFilterChips(state.value));

/**
 * Opens a suggested card. The typed text goes into the URL first, so "back" returns to that search
 * (two navigations at once would cancel each other, hence the await).
 */
async function openSuggestion(card: CardSuggestion, query: string, index: number) {
  usage.track('search_entry', {
    via: 'suggestion',
    suggestion_position: suggestionPosition(index),
  });
  searchTracker.pickedSuggestion();
  if (query !== state.value.query) await navigate({ query });
  await router.push({ name: 'card', params: { id: card.id } });
}

/** New words typed: how they were committed goes to the usage metrics (an emptied field does not count). */
function onSearch(query: string, via: 'enter' | 'debounce') {
  if (query.trim() && query.trim() !== state.value.query.trim())
    usage.track('search_entry', { via });
  update({ query });
}

function clearFilters() {
  update({ filters: emptyFilters() });
}

// ─── results ─────────────────────────────────────────────

const page = ref<Page<CardSummary> | null>(null);
/** Prices in reais once there is an exchange rate (proposal 009); the note says where they come from. */
const inReais = computed(() => !!page.value && priceCurrency(page.value.content) === 'BRL');
const loading = ref(false);
const error = ref<{ title: string; detail?: string | undefined } | null>(null);
const resultsEl = ref<HTMLElement>();
let request: AbortController | undefined;

const params = computed(() => toSearchParams(state.value));

function describe(e: unknown) {
  if (e instanceof ApiError && e.status === null) {
    return {
      title: 'Não foi possível falar com o servidor',
      detail: 'Verifique sua conexão e tente de novo.',
    };
  }
  if (e instanceof ApiError && e.status === 400) {
    return { title: 'A busca tem um filtro inválido', detail: e.detail };
  }
  return {
    title: 'Algo deu errado na busca',
    detail: 'Não é com você: tente de novo em instantes.',
  };
}

/** The words searched (mode and text): a new one shows the skeleton, the rest dims the old results. */
const searchKey = computed(() => `${state.value.mode}:${state.value.query.trim()}`);
const shownKey = ref<string | null>(null);

/** The filters, sort, words and mode last reported as `filter_used` (a page change is not a new use). */
let reportedFilters: string | null = null;

/** Usage metrics (proposal 008) for a search that came back: its time, a new search, its filters. */
function trackSearch(found: Page<CardSummary>, key: string, ms: number) {
  usage.track('search_time', { duration: duration(ms) });
  if (shownKey.value !== key) searchTracker.started(searchKind(state.value));
  const filters = JSON.stringify([state.value.filters, state.value.sort, key]);
  if (filters === reportedFilters) return;
  reportedFilters = filters;
  const result = found.totalElements > 0 ? 'some' : 'none';
  for (const filter of usedFilters(state.value)) usage.track('filter_used', { filter, result });
}

async function load() {
  request?.abort();
  const controller = (request = new AbortController());
  const key = searchKey.value;
  loading.value = true;
  error.value = null;
  const startedAt = performance.now();
  try {
    page.value = await cardApi.search(params.value, { signal: controller.signal });
    trackSearch(page.value, key, performance.now() - startedAt);
    shownKey.value = key;
  } catch (e) {
    if (isCanceled(e)) return;
    error.value = describe(e);
  } finally {
    if (!controller.signal.aborted) loading.value = false;
  }
}

// The home page searches nothing; leaving it starts the first search
watch(
  () => (home.value ? null : JSON.stringify(params.value)),
  (key) => {
    if (key) return load();
    request?.abort();
    page.value = null;
    error.value = null;
    shownKey.value = null;
    loading.value = false;
  },
  { immediate: true },
);

/** A new search (or the first): the spinning symbol and a skeleton instead of stale results. */
const searching = computed(
  () => loading.value && (!page.value || shownKey.value !== searchKey.value),
);
const summary = computed(() => searchSummary(state.value));

const showHead = computed(
  () => !searching.value && !error.value && !!page.value && page.value.content.length > 0,
);
const countLabel = computed(() => (page.value ? resultCountLabel(page.value.totalElements) : ''));

const empty = computed(() => emptyResult(state.value));
const emptyActions = computed(() => {
  const actions: MessageAction[] = [];
  const switchTo = empty.value.switchTo;
  if (switchTo) {
    actions.push({
      label: switchTo === 'oracle' ? 'Buscar no texto da carta' : 'Buscar pelo nome',
      primary: true,
      onClick: () => update({ mode: switchTo }),
    });
  }
  if (hasFilters.value) {
    actions.push({ label: 'Limpar filtros', primary: !switchTo, onClick: clearFilters });
  }
  return actions;
});

/** A result was opened: the search ended in a click at that position. */
function openResult(index: number) {
  searchTracker.opened(index, page.value?.page ?? 0);
}

function goToPage(n: number) {
  update({ page: n - 1 });
  resultsEl.value?.scrollIntoView({ block: 'start', behavior: 'smooth' });
}

// ─── sort ────────────────────────────────────────────────

const sorts = computed(() => sortOptions(state.value));
const currentSort = computed(() => effectiveSort(state.value));
const currentDir = computed(() => sortDirection(state.value));

// ─── mobile filter sheet ─────────────────────────────────

const sheetOpen = ref(false);
const sheetPanel = ref<InstanceType<typeof FilterPanel>>();
const draft = ref<SearchFilters>(emptyFilters());
const draftSort = ref<Pick<SearchState, 'sort' | 'dir'>>({ sort: null, dir: null });
const draftState = computed(() => ({ ...state.value, ...draftSort.value }));
const draftCount = ref<number | null>(null);
let countRequest: AbortController | undefined;

function openSheet() {
  draft.value = { ...state.value.filters };
  draftSort.value = { sort: state.value.sort, dir: state.value.dir };
  draftCount.value = page.value?.totalElements ?? null;
  sheetOpen.value = true;
  if (!page.value) countDraft();
}

/** How many cards the draft filters would give — the "Ver N resultados" button. */
async function fetchDraftCount() {
  countRequest?.abort();
  const controller = (countRequest = new AbortController());
  try {
    const params = toSearchParams({ ...state.value, filters: draft.value, page: 0 }, 1);
    draftCount.value = (await cardApi.search(params, { signal: controller.signal })).totalElements;
  } catch (e) {
    if (!isCanceled(e)) draftCount.value = null;
  }
}

const countDraft = debounce(() => void fetchDraftCount(), 250);

watch(draft, () => sheetOpen.value && countDraft(), { deep: true });

const applyLabel = computed(() => {
  const n = draftCount.value;
  if (n == null) return 'Ver resultados';
  return `Ver ${n.toLocaleString('pt-BR')} ${n === 1 ? 'resultado' : 'resultados'}`;
});

function applySheet() {
  sheetPanel.value?.flush();
  countDraft.cancel();
  sheetOpen.value = false;
  update({ filters: draft.value, ...draftSort.value });
}

onBeforeUnmount(() => {
  request?.abort();
  countRequest?.abort();
  countDraft.cancel();
});
</script>

<style scoped lang="scss">
.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip: rect(0 0 0 0);
}

.search-page__top {
  display: flex;
  flex-direction: column;
  gap: 20px;
  padding-top: 28px;
  padding-bottom: 24px;

  // Phones: the toggle and the field continue the white header, as in the mockup
  @media (max-width: 599px) {
    gap: 0;
    padding-top: 0;
    padding-bottom: 14px;
    margin-bottom: 14px;
    background: var(--surface);
    border-bottom: 1px solid var(--border);
  }
}

.search-page__body {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  gap: 32px;
  padding-bottom: 48px;

  @media (max-width: 1023px) {
    padding-bottom: 24px;
  }
}

// ─── shared controls (mockup styles) ───

.link-btn {
  min-height: 44px;
  background: none;
  border: 0;
  color: var(--accent);
  font: inherit;
  font-size: 14px;
  font-weight: 700;
  cursor: pointer;

  &:hover {
    color: var(--accent-hover);
  }
}

.outline-btn,
.primary-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-height: 48px;
  padding: 0 18px;
  border-radius: 12px;
  font: inherit;
  font-size: 15px;
  font-weight: 700;
  cursor: pointer;
}

.outline-btn {
  background: var(--surface);
  border: 2px solid var(--border);
  color: var(--text);

  &:hover {
    background: var(--surface-hover);
  }
}

.primary-btn {
  flex: 1 1 auto;
  background: var(--accent);
  border: 0;
  color: var(--on-accent);
  font-weight: 700;

  &:hover {
    background: var(--accent-hover);
  }
}

.icon-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  border: 0;
  border-radius: 22px;
  background: transparent;
  color: var(--text);
  cursor: pointer;
}

// ─── desktop filters ───

.filters-aside {
  flex: 0 0 280px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 20px;
  background: var(--surface);
  border-radius: var(--radius-lg);
}

.filters-aside__head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  min-height: 44px;
}

.filters-aside__title {
  margin: 0;
  font-size: 18px;
  font-weight: 800;
  line-height: 1.3;
}

// ─── results ───

.results {
  flex: 1 1 560px;
  min-width: 0;
  scroll-margin-top: 16px;
}

.results__head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 12px;
}

.results__count {
  display: flex;
  align-items: center;
  gap: 10px;
}

.results__gota {
  display: block;
  flex: none;
}

.results__count-text {
  font-size: 22px;
  font-weight: 800;
  line-height: 1.2;

  @media (max-width: 1023px) {
    font-size: 19px;
  }
}

.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin: 0 0 12px;
  padding: 0;
  list-style: none;

  // Phones: one scrolling row, as in the mockup
  @media (max-width: 1023px) {
    flex-wrap: nowrap;
    gap: 6px;
    overflow-x: auto;
    padding-bottom: 2px;
  }
}

.chip {
  display: inline-flex;
  flex: none;
  align-items: center;
  gap: 6px;
  min-height: 36px;
  padding: 4px 6px 4px 14px;
  border-radius: var(--radius-pill);
  background: var(--surface-active);
  color: var(--text);
  font-size: 14px;
  font-weight: 700;

  @media (max-width: 1023px) {
    min-height: 0;
    padding: 6px 12px;
    font-size: 13px;
    font-weight: 800;
  }
}

.chip__dot + .chip__dot {
  margin-left: -2px;
}

.chip__remove {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 28px;
  height: 28px;
  margin-left: 2px;
  border: 0;
  border-radius: 50%;
  background: var(--surface);
  color: var(--text);
  font: inherit;
  font-size: 16px;
  font-weight: 800;
  line-height: 1;
  cursor: pointer;

  &:hover {
    background: var(--surface-hover);
  }

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: 1px;
  }

  // A 44px touch target around the 28px circle
  &::after {
    content: '';
    position: absolute;
    inset: -8px;
  }
}

.results__progress {
  margin-bottom: 4px;
  border-radius: 2px;
}

.results--stale {
  opacity: 0.6;
  transition: opacity 0.15s;
}

.results__pages {
  display: flex;
  justify-content: center;
  margin-top: 16px;

  // 44px page buttons (Quasar's are 30px), rounded like the rest of the controls
  :deep(.q-btn) {
    min-width: 44px;
    min-height: 44px;
    border-radius: 12px;
    font-weight: 800;
  }
}

.results__note {
  margin: 14px 0 0;
  font-size: 13px;
  color: var(--text-secondary);

  @media (max-width: 1023px) {
    font-size: 12px;
    line-height: 1.5;
  }
}

// ─── mobile ───

.mobile-bar {
  position: sticky;
  bottom: 0;
  z-index: 5;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  padding: 12px 16px;
  background: var(--surface);
  border-top: 1px solid var(--border);
  box-shadow: 0 -4px 16px rgba(15, 42, 36, 0.08);
}

.mobile-bar__filters {
  min-width: 0;
  border-radius: 14px;
  font-weight: 800;
}

.mobile-bar__badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 22px;
  height: 22px;
  padding: 0 6px;
  border-radius: var(--radius-pill);
  background: var(--accent);
  color: var(--on-accent);
  font-size: 12px;
  font-weight: 800;
}

.sheet {
  display: flex;
  flex-direction: column;
  width: 100vw;
  max-width: 640px;
  max-height: 90vh;
  background: var(--surface);
  color: var(--text);
  border-radius: 24px 24px 0 0;
}

.sheet__grip {
  width: 44px;
  height: 5px;
  margin: 10px auto 0;
  border-radius: var(--radius-pill);
  background: #d0e1d8;
}

.sheet__head {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 10px 16px 6px;
}

.sheet__title {
  flex: 1;
  margin: 0;
  font-size: 22px;
  line-height: 1.2;
}

.sheet__clear {
  padding: 0 10px;
  font-size: 15px;
  font-weight: 800;
}

.sheet__close {
  background: var(--bg);
}

.sheet__body {
  overflow-y: auto;
  padding: 8px 16px 16px;
}

.sheet__sort {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-top: 20px;
}

.sheet__sort-title {
  font-size: 14px;
  font-weight: 800;
  color: var(--text-secondary);
}

.sheet__sort-control :deep(.sort-control__select) {
  flex: 1 1 auto;
  min-height: 48px;
  padding: 0 12px;
  border-radius: 14px;
  font-size: 16px;
}

.sheet__sort-control :deep(.sort-control__dirs) {
  gap: 4px;
  padding: 4px;
  background: var(--bg);
  border-radius: 14px;
}

.sheet__sort-control :deep(.sort-control__dir) {
  min-height: 44px;
  border-radius: 10px;
}

.sheet__actions {
  display: flex;
  padding: 12px 16px 20px;
  border-top: 1px solid var(--divider);

  .primary-btn {
    min-height: 52px;
    border-radius: 16px;
    font-size: 17px;
    font-weight: 800;
  }
}
</style>

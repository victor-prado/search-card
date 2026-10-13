<template>
  <q-page class="search-page">
    <section class="page-container search-page__top">
      <SearchHero />
      <SearchBox
        :mode="state.mode"
        :query="state.query"
        @update:mode="(mode) => update({ mode })"
        @search="(query) => update({ query })"
        @open="openSuggestion"
      />
    </section>

    <div class="page-container search-page__body">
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

      <section ref="resultsEl" aria-label="Resultados" class="results">
        <div class="results__head">
          <div class="results__summary">
            <span class="results__count font-display" aria-live="polite">{{ countLabel }}</span>
            <span v-for="label in chips" :key="label" class="results__chip">{{ label }}</span>
          </div>
          <div v-if="isDesktop" class="results__sort">
            <label :for="`${uid}-sort`" class="results__sort-label">Ordenar por</label>
            <select :id="`${uid}-sort`" class="select-control" :value="sortValue" @change="onSort">
              <option v-for="o in sortOptions" :key="o.value" :value="o.value">
                {{ o.label }}
              </option>
            </select>
          </div>
        </div>

        <q-linear-progress
          :style="{ visibility: loading ? 'visible' : 'hidden' }"
          indeterminate
          color="secondary"
          class="results__progress"
        />

        <div v-if="error" class="results__message" role="alert">
          <p class="results__message-title">{{ error.title }}</p>
          <p v-if="error.detail" class="text-muted">{{ error.detail }}</p>
          <button type="button" class="outline-btn" @click="load">Tentar de novo</button>
        </div>

        <template v-else-if="page">
          <div v-if="page.content.length === 0" class="results__message">
            <p class="results__message-title">Nenhuma carta encontrada.</p>
            <p class="text-muted">Confira a grafia ou afrouxe os filtros.</p>
            <button v-if="hasFilters" type="button" class="outline-btn" @click="clearFilters">
              Limpar filtros
            </button>
          </div>
          <template v-else>
            <CardResults
              :cards="page.content"
              :compact="!isDesktop"
              :class="{ 'results--stale': loading }"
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
          <p class="results__note">
            Preços são estimativas da impressão representativa de cada carta, atualizados uma vez
            por dia.
          </p>
        </template>
      </section>
    </div>

    <!-- Mobile: filters and sort live in a bar at the bottom; filters open in a sheet -->
    <div v-if="!isDesktop" class="mobile-bar">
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
      <label :for="`${uid}-msort`" class="sr-only">Ordenar por</label>
      <select
        :id="`${uid}-msort`"
        class="select-control mobile-bar__sort"
        :value="sortValue"
        @change="onSort"
      >
        <option v-for="o in sortOptions" :key="o.value" :value="o.value">
          Ordenar: {{ SORT_SHORT_LABELS[o.value] }}
        </option>
      </select>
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
import { computed, onBeforeUnmount, ref, useId, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import CardResults from '@/components/CardResults.vue';
import FilterPanel from '@/components/FilterPanel.vue';
import SearchBox from '@/components/SearchBox.vue';
import SearchHero from '@/components/SearchHero.vue';
import { ApiError, cardApi, isCanceled } from '@/services/api';
import type { CardSort, CardSuggestion, CardSummary, Page } from '@/types/api';
import { debounce } from '@/utils/debounce';
import {
  SORT_LABELS,
  SORT_SHORT_LABELS,
  activeFilterLabels,
  canSortByRelevance,
  emptyFilters,
  filterCount,
  fromQuery,
  toQuery,
  toSearchParams,
  type SearchFilters,
  type SearchState,
} from '@/utils/search-state';

/**
 * Search screen (mockup "Busca de cartas"): the route's query string is the state, so every search
 * is a shareable link and "back" from a card returns to the same results.
 */
const route = useRoute();
const router = useRouter();
const $q = useQuasar();
const uid = useId();

const isDesktop = computed(() => $q.screen.gt.sm);
const state = computed(() => fromQuery(route.query));

/** Applies a change; anything but a page change goes back to the first page. */
function update(patch: Partial<SearchState>) {
  const next = { ...state.value, page: 0, ...patch };
  void router.replace({ query: toQuery(next) });
}

const activeFilters = computed(() => filterCount(state.value.filters));
const hasFilters = computed(() => activeFilters.value > 0);
const chips = computed(() => activeFilterLabels(state.value));

/**
 * Opens a suggested card. The typed text goes into the URL first, so "back" returns to that search
 * (two navigations at once would cancel each other, hence the await).
 */
async function openSuggestion(card: CardSuggestion, query: string) {
  if (query !== state.value.query) {
    await router.replace({ query: toQuery({ ...state.value, query, page: 0 }) });
  }
  await router.push({ name: 'card', params: { id: card.id } });
}

function clearFilters() {
  update({ filters: emptyFilters() });
}

// ─── results ─────────────────────────────────────────────

const page = ref<Page<CardSummary> | null>(null);
const loading = ref(false);
const error = ref<{ title: string; detail?: string | undefined } | null>(null);
const resultsEl = ref<HTMLElement>();
let request: AbortController | undefined;

const params = computed(() => toSearchParams(state.value));

function describe(e: unknown) {
  if (e instanceof ApiError && e.status === null) {
    return { title: 'Não foi possível falar com o servidor.', detail: 'Verifique sua conexão.' };
  }
  if (e instanceof ApiError && e.status === 400) {
    return { title: 'A busca tem um filtro inválido.', detail: e.detail };
  }
  return { title: 'Algo deu errado ao buscar as cartas.', detail: 'Tente de novo em instantes.' };
}

async function load() {
  request?.abort();
  const controller = (request = new AbortController());
  loading.value = true;
  error.value = null;
  try {
    page.value = await cardApi.search(params.value, { signal: controller.signal });
  } catch (e) {
    if (isCanceled(e)) return;
    error.value = describe(e);
  } finally {
    if (!controller.signal.aborted) loading.value = false;
  }
}

watch(() => JSON.stringify(params.value), load, { immediate: true });

const countLabel = computed(() => {
  if (!page.value) return loading.value ? 'Buscando…' : '';
  const n = page.value.totalElements;
  return `${n.toLocaleString('pt-BR')} ${n === 1 ? 'carta' : 'cartas'}`;
});

function goToPage(n: number) {
  update({ page: n - 1 });
  resultsEl.value?.scrollIntoView({ block: 'start', behavior: 'smooth' });
}

// ─── sort ────────────────────────────────────────────────

const sortOptions = computed(() =>
  (Object.keys(SORT_LABELS) as CardSort[])
    .filter((s) => s !== 'relevance' || canSortByRelevance(state.value))
    .map((s) => ({ value: s, label: SORT_LABELS[s] })),
);

const defaultSort = computed<CardSort>(() =>
  canSortByRelevance(state.value) ? 'relevance' : 'name',
);

const sortValue = computed(() => {
  const s = state.value.sort;
  return s && sortOptions.value.some((o) => o.value === s) ? s : defaultSort.value;
});

function onSort(e: Event) {
  const value = (e.target as HTMLSelectElement).value as CardSort;
  update({ sort: value === defaultSort.value ? null : value });
}

// ─── mobile filter sheet ─────────────────────────────────

const sheetOpen = ref(false);
const sheetPanel = ref<InstanceType<typeof FilterPanel>>();
const draft = ref<SearchFilters>(emptyFilters());
const draftCount = ref<number | null>(null);
let countRequest: AbortController | undefined;

function openSheet() {
  draft.value = { ...state.value.filters };
  draftCount.value = page.value?.totalElements ?? null;
  sheetOpen.value = true;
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
  update({ filters: draft.value });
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

.select-control {
  min-height: var(--control-height);
  padding: 0 12px;
  background: var(--surface);
  color: var(--text);
  border: 2px solid var(--border);
  border-radius: var(--radius);
  font: inherit;
  font-size: 15px;
  font-weight: 600;

  &:focus {
    outline: none;
    border-color: var(--accent);
    box-shadow: 0 0 0 3px var(--focus-ring);
  }
}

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
  font-size: 20px;
  font-weight: 700;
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
  gap: 16px;
  margin-bottom: 10px;
}

.results__summary {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.results__count {
  font-size: 22px;
  font-weight: 700;

  @media (max-width: 599px) {
    margin-right: 4px;
    font-size: 18px;
  }
}

.results__chip {
  padding: 4px 10px;
  border-radius: var(--radius-pill);
  background: var(--surface-active);
  color: var(--text);
  font-size: 13px;
  font-weight: 700;

  @media (max-width: 599px) {
    padding: 3px 9px;
    font-size: 12px;
  }
}

.results__sort {
  display: flex;
  align-items: center;
  gap: 8px;
}

.results__sort-label {
  font-size: 13px;
  color: var(--text-muted);
}

.results__progress {
  margin-bottom: 4px;
  border-radius: 2px;
}

.results--stale {
  opacity: 0.6;
  transition: opacity 0.15s;
}

.results__message {
  padding: 32px 24px;
  text-align: center;
  background: var(--surface);
  border-radius: var(--radius-lg);

  p {
    margin: 0 0 8px;
  }

  .outline-btn {
    margin-top: 8px;
  }
}

.results__message-title {
  font-weight: 600;
}

.results__pages {
  display: flex;
  justify-content: center;
  margin-top: 16px;
}

.results__note {
  margin: 12px 0 0;
  font-size: 13px;
  color: var(--text-muted);
}

// ─── mobile ───

.mobile-bar {
  position: sticky;
  bottom: 0;
  z-index: 5;
  display: flex;
  gap: 10px;
  padding: 14px 16px 22px;
  background: var(--surface);
  border-top: 1px solid var(--border);
  box-shadow: 0 -4px 16px rgba(36, 22, 74, 0.08);
}

.mobile-bar__filters,
.mobile-bar__sort {
  flex: 1 1 0;
  min-width: 0;
}

.mobile-bar__sort {
  min-height: 48px;
  padding: 0 8px;
  border-radius: 12px;
  font-size: 14px;
}

.mobile-bar__badge {
  padding: 1px 7px;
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
  background: #dcd6e6;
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
  font-size: 24px;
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

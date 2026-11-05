<template>
  <!-- Mobile filter sheet (mockup "Gaveta de filtros"): a draft of the filters and the sort that
       only applies on "Ver N resultados", with the count of the draft kept up to date -->
  <q-dialog v-model="open" position="bottom" @hide="countRequest?.abort()">
    <div class="sheet">
      <div class="sheet__grip" aria-hidden="true"></div>
      <div class="sheet__head">
        <h2 class="sheet__title font-display">{{ title }}</h2>
        <button type="button" class="link-btn sheet__clear" @click="draft = emptyFilters()">
          Limpar
        </button>
        <button
          type="button"
          class="icon-btn sheet__close"
          :aria-label="`Fechar ${title.toLowerCase()}`"
          @click="open = false"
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
        <FilterPanel ref="panel" v-model="draft" />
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
            @update:dir="(dir) => (draftSort = { ...draftSort, ...withDirection(draftState, dir) })"
          />
        </div>
      </div>
      <div class="sheet__actions">
        <button type="button" class="primary-btn" @click="apply">{{ applyLabel }}</button>
      </div>
    </div>
  </q-dialog>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue';
import FilterPanel from '@/components/FilterPanel.vue';
import SortControl from '@/components/SortControl.vue';
import { cardApi, isCanceled } from '@/services/api';
import { debounce } from '@/utils/debounce';
import {
  effectiveSort,
  emptyFilters,
  sortDirection,
  sortOptions,
  toSearchParams,
  withDirection,
  withSort,
  type SearchFilters,
  type SearchState,
} from '@/utils/search-state';

/**
 * The filter sheet of phones and tablets. Opening it starts a draft from [state] (its filters and
 * sort); "Ver N resultados" emits the draft and closes, and closing any other way drops it.
 */
const props = withDefaults(
  defineProps<{
    /** The search the draft starts from (and whose words and mode the count uses). */
    state: SearchState;
    title?: string;
    /** The count to show before the first one comes back, when [state]'s results are known. */
    initialCount?: number | null;
  }>(),
  { title: 'Filtros', initialCount: null },
);
const emit = defineEmits<{
  apply: [patch: Pick<SearchState, 'filters' | 'sort' | 'dir'>];
}>();
const open = defineModel<boolean>('open', { default: false });

const panel = ref<InstanceType<typeof FilterPanel>>();
const draft = ref<SearchFilters>(emptyFilters());
const draftSort = ref<Pick<SearchState, 'sort' | 'dir'>>({ sort: null, dir: null });
const draftState = computed(() => ({ ...props.state, ...draftSort.value }));
const draftCount = ref<number | null>(null);
const sorts = computed(() => sortOptions(props.state));
let countRequest: AbortController | undefined;

/** Each opening starts over from the search, not from what was left in a closed sheet. */
watch(
  open,
  (isOpen) => {
    if (!isOpen) return;
    draft.value = { ...props.state.filters };
    draftSort.value = { sort: props.state.sort, dir: props.state.dir };
    draftCount.value = props.initialCount;
    if (props.initialCount == null) countDraft();
  },
  { immediate: true },
);

/** How many cards the draft filters would give — the "Ver N resultados" button. */
async function fetchDraftCount() {
  countRequest?.abort();
  const controller = (countRequest = new AbortController());
  try {
    const params = toSearchParams({ ...props.state, filters: draft.value, page: 0 }, 1);
    draftCount.value = (await cardApi.search(params, { signal: controller.signal })).totalElements;
  } catch (e) {
    if (!isCanceled(e)) draftCount.value = null;
  }
}

const countDraft = debounce(() => void fetchDraftCount(), 250);

watch(draft, () => open.value && countDraft(), { deep: true });

const applyLabel = computed(() => {
  const n = draftCount.value;
  if (n == null) return 'Ver resultados';
  return `Ver ${n.toLocaleString('pt-BR')} ${n === 1 ? 'resultado' : 'resultados'}`;
});

function apply() {
  panel.value?.flush();
  countDraft.cancel();
  open.value = false;
  emit('apply', { filters: draft.value, ...draftSort.value });
}

onBeforeUnmount(() => {
  countRequest?.abort();
  countDraft.cancel();
});
</script>

<style scoped lang="scss">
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

.sheet__clear {
  padding: 0 10px;
  font-size: 15px;
  font-weight: 800;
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
}

.primary-btn {
  display: inline-flex;
  flex: 1 1 auto;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-height: 52px;
  padding: 0 18px;
  border: 0;
  border-radius: 16px;
  background: var(--accent);
  color: var(--on-accent);
  font: inherit;
  font-size: 17px;
  font-weight: 800;
  cursor: pointer;

  &:hover {
    background: var(--accent-hover);
  }
}
</style>

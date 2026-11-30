<template>
  <!-- The printings of the "Impressão" combobox (proposal 015): a filter field, the order and the
       Portuguese-only switch, then the list. The field drives the list as a combobox: arrows move the
       active option, Enter chooses it, Esc closes -->
  <div class="plist" :class="[`plist--${variant}`, { 'plist--keyboard': keyboard }]">
    <div class="plist__controls">
      <div
        v-if="variant === 'sheet'"
        role="group"
        aria-label="Ordenar impressões"
        class="plist__segmented"
      >
        <button
          v-for="s in SORTS"
          :key="s.value"
          type="button"
          class="plist__segment"
          :aria-pressed="sort === s.value"
          @click="sort = s.value"
        >
          {{ s.label }}
        </button>
      </div>
      <label class="plist__search">
        <svg
          width="16"
          height="16"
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
        <span class="sr-only">Filtrar impressões</span>
        <input
          ref="input"
          v-model="query"
          type="search"
          role="combobox"
          aria-autocomplete="list"
          aria-expanded="true"
          :aria-controls="listId"
          :aria-activedescendant="activeId"
          placeholder="Filtrar por edição ou ano…"
          autocomplete="off"
          enterkeyhint="done"
          @keydown="onKey"
        />
      </label>
      <div v-if="variant === 'menu'" class="plist__pills">
        <button
          v-for="s in SORTS"
          :key="s.value"
          type="button"
          class="plist__pill"
          :aria-pressed="sort === s.value"
          @click="sort = s.value"
        >
          {{ s.label }}
        </button>
        <button
          type="button"
          class="plist__pill"
          :aria-pressed="portugueseOnly"
          @click="portugueseOnly = !portugueseOnly"
        >
          Em português
        </button>
      </div>
      <label v-else class="plist__check">
        <input v-model="portugueseOnly" type="checkbox" />
        Só as que saíram em português
      </label>
    </div>

    <p v-if="loading" class="plist__state" role="status">Carregando as impressões…</p>
    <div v-else-if="failed" class="plist__state" role="alert">
      Não foi possível carregar as impressões.
      <button type="button" class="plist__retry" @click="emit('retry')">Tentar de novo</button>
    </div>
    <p v-else-if="!shown.length" class="plist__state" role="status">
      Nenhuma impressão com esse filtro.
    </p>
    <ul
      v-show="!loading && !failed && shown.length"
      :id="listId"
      ref="list"
      role="listbox"
      aria-label="Impressões"
      class="plist__options"
    >
      <li
        v-for="(p, i) in shown"
        :id="optionId(i)"
        :key="p.id"
        role="option"
        :aria-selected="p.id === currentId"
        class="plist__option"
        :class="{ 'plist__option--active': i === active }"
        @click="choose(i)"
        @mousemove="active = i"
      >
        <CardThumb :image-url="p.imageUrl" alt="" :width="30" />
        <span class="plist__text">
          <span class="plist__name">{{ p.setName }}</span>
          <span class="plist__line">
            {{ printingLine(p.setCode, p.releasedAt) }} · nº {{ p.collectorNumber }}
            <RarityBadge v-if="p.rarity" :rarity="p.rarity" :size="11" class="plist__rarity" />
            <span v-if="p.inPortuguese" class="plist__tag plist__tag--pt">em português</span>
            <span v-if="p.representative" class="plist__tag plist__tag--repr">representativa</span>
          </span>
        </span>
        <span class="plist__price tabular-nums">{{
          formatPriceIn(priceIn(p, currency), currency)
        }}</span>
        <svg
          class="plist__check-mark"
          width="18"
          height="18"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          stroke-width="3"
          stroke-linecap="round"
          stroke-linejoin="round"
          aria-hidden="true"
        >
          <path v-if="p.id === currentId" d="M5 12.5l4.5 4.5L19 7.5" />
        </svg>
      </li>
    </ul>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref, useId, watch } from 'vue';
import CardThumb from '@/components/CardThumb.vue';
import RarityBadge from '@/components/RarityBadge.vue';
import type { CardPrinting } from '@/types/api';
import { formatPriceIn, priceCurrency, priceIn } from '@/utils/format';
import { filterPrintings, printingLine, sortPrintings, type PrintingSort } from '@/utils/printings';

/**
 * The list inside the "Impressão" combobox: a menu under it on desktops, a bottom sheet on phones and
 * tablets ([variant]). Emits the chosen printing with what the `printing_select` event reports.
 */
const props = defineProps<{
  printings: readonly CardPrinting[] | null;
  loading: boolean;
  failed: boolean;
  /** The printing shown now (marked with ✓); null when none of them is. */
  currentId: string | null;
  variant: 'menu' | 'sheet';
}>();
const emit = defineEmits<{
  select: [printing: CardPrinting, index: number, sort: PrintingSort, portugueseOnly: boolean];
  retry: [];
  close: [];
}>();

const SORTS: Array<{ value: PrintingSort; label: string }> = [
  { value: 'newest', label: 'Mais novas' },
  { value: 'cheapest', label: 'Mais baratas' },
];

const query = ref('');
const sort = ref<PrintingSort>('newest');
const portugueseOnly = ref(false);

const shown = computed(() =>
  filterPrintings(
    sortPrintings(props.printings ?? [], sort.value),
    query.value,
    portugueseOnly.value,
  ),
);
/** One currency for the whole list, as in the search results (proposal 009). */
const currency = computed(() => priceCurrency(props.printings ?? []));

const uid = useId();
const listId = `${uid}-list`;
const optionId = (i: number) => `${uid}-opt-${i}`;
const active = ref(-1);
/** The arrows were used: show where they are (a mouse or a finger needs no outline). */
const keyboard = ref(false);
const activeId = computed(() => (active.value >= 0 ? optionId(active.value) : undefined));

const input = ref<HTMLInputElement>();
const list = ref<HTMLUListElement>();

/** Starts on the printing shown now, so the arrows go on from it. */
function resetActive() {
  active.value = shown.value.findIndex((p) => p.id === props.currentId);
}
watch(shown, resetActive);
watch(() => props.printings, resetActive);

function scrollToActive() {
  void nextTick(() =>
    list.value
      ?.querySelector(`#${CSS.escape(optionId(active.value))}`)
      ?.scrollIntoView({ block: 'nearest' }),
  );
}

function choose(i: number) {
  const p = shown.value[i];
  if (p) emit('select', p, i, sort.value, portugueseOnly.value);
}

function onKey(e: KeyboardEvent) {
  const last = shown.value.length - 1;
  if (e.key === 'ArrowDown' || e.key === 'ArrowUp' || e.key === 'Home' || e.key === 'End') {
    if (last < 0) return;
    e.preventDefault();
    keyboard.value = true;
    if (e.key === 'ArrowDown') active.value = Math.min(last, active.value + 1);
    else if (e.key === 'ArrowUp') active.value = Math.max(0, active.value - 1);
    else active.value = e.key === 'Home' ? 0 : last;
    scrollToActive();
  } else if (e.key === 'Enter' && active.value >= 0) {
    e.preventDefault();
    choose(active.value);
  } else if (e.key === 'Escape') {
    e.preventDefault();
    emit('close');
  }
}

/** Desktops: the filter field takes the focus when the menu opens (phones: no keyboard over the list). */
function focus() {
  input.value?.focus();
}
defineExpose({ focus });

onMounted(() => {
  resetActive();
  scrollToActive();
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

.plist {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-height: 0;
}

.plist__controls {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.plist--sheet .plist__controls {
  gap: 10px;
  padding: 0 16px 12px;
  border-bottom: 1px solid var(--divider);
}

.plist__search {
  display: flex;
  align-items: center;
  gap: 8px;
  min-height: 44px;
  padding: 0 10px;
  background: var(--bg);
  border: 2px solid var(--border);
  border-radius: var(--radius);
  color: var(--accent);

  &:focus-within {
    border-color: var(--brand);
  }

  input {
    flex: 1;
    min-width: 0;
    border: 0;
    outline: none;
    background: transparent;
    color: var(--text);
    font: 600 16px var(--font-sans);
  }
}

.plist__pills {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.plist__pill {
  position: relative;
  min-height: 32px;
  padding: 0 12px;
  border: 0;
  border-radius: var(--radius-pill);
  background: var(--surface-active);
  color: var(--accent);
  font: 800 13px var(--font-sans);
  cursor: pointer;

  // A 44 px touch target without changing the look
  &::after {
    content: '';
    position: absolute;
    inset: -6px 0;
  }

  &[aria-pressed='true'] {
    background: var(--accent);
    color: var(--on-accent);
  }
}

.plist__segmented {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 4px;
  padding: 4px;
  background: var(--surface-active);
  border-radius: var(--radius);
}

.plist__segment {
  min-height: 40px;
  border: 0;
  border-radius: 9px;
  background: transparent;
  color: var(--text-secondary);
  font: 800 14px var(--font-sans);
  cursor: pointer;

  &[aria-pressed='true'] {
    background: var(--accent);
    color: var(--on-accent);
  }
}

.plist__check {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 44px;
  font-size: 15px;
  font-weight: 700;

  input {
    width: 20px;
    height: 20px;
    accent-color: var(--accent);
  }
}

.plist__state {
  margin: 0;
  padding: 16px 10px;
  color: var(--text-secondary);
  font-size: 14px;
}

.plist__retry {
  margin-left: 4px;
  padding: 0;
  border: 0;
  background: none;
  color: var(--accent);
  font: 800 14px var(--font-sans);
  text-decoration: underline;
  cursor: pointer;
}

.plist__options {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin: 0;
  padding: 0;
  list-style: none;
  overflow-y: auto;
}

.plist--menu .plist__options {
  max-height: 360px;
}

.plist--sheet .plist__options {
  flex: 1;
  padding: 8px;
}

.plist__option {
  display: flex;
  flex: none;
  align-items: center;
  gap: 10px;
  min-height: 44px;
  padding: 8px 10px;
  border-radius: 10px;
  cursor: pointer;

  &[aria-selected='true'] {
    background: var(--surface-hover);
  }

  &.plist__option--active {
    background: var(--surface-active);
  }

  // Moving with the arrows: the active option also gets the focus outline
  .plist--keyboard &.plist__option--active {
    outline: 2px solid var(--accent);
    outline-offset: -2px;
  }
}

.plist__text {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.plist__name {
  font-size: 14px;
  font-weight: 800;
  line-height: 1.25;
}

.plist__line {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 2px 8px;
  font-size: 12px;
  color: var(--text-secondary);
}

.plist__rarity {
  font-size: 12px;
}

.plist__tag {
  padding: 1px 7px;
  border-radius: var(--radius-pill);
  font-size: 12px;
  font-weight: 800;
}

.plist__tag--pt {
  background: var(--surface-active);
  color: var(--accent);

  // On a highlighted row, which has that same green
  .plist__option--active &,
  [aria-selected='true'] > .plist__text & {
    background: var(--surface);
  }
}

.plist__tag--repr {
  background: var(--tip-bg);
  color: var(--ink);
}

.plist__price {
  flex: none;
  font-size: 14px;
  font-weight: 800;
}

.plist__check-mark {
  flex: none;
  color: var(--accent);
}

@media (forced-colors: active) {
  .plist__option--active {
    outline-color: Highlight;
  }
}
</style>

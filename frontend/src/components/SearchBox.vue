<template>
  <div class="search-box" :class="{ 'search-box--compact': compact }">
    <div v-if="!compact" role="group" aria-label="Modo de busca" class="search-box__modes">
      <button
        v-for="m in MODES"
        :key="m.value"
        type="button"
        class="search-box__mode"
        :aria-pressed="mode === m.value"
        @click="setMode(m.value)"
      >
        <span class="gt-xs">{{ m.label }}</span>
        <span class="xs">{{ m.short }}</span>
      </button>
    </div>

    <label :for="inputId" class="search-box__label">{{ label }}</label>
    <div class="search-box__combo">
      <div class="search-box__field" :class="{ 'search-box__field--open': listOpen }">
        <svg
          width="22"
          height="22"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
          stroke-linecap="round"
          aria-hidden="true"
          class="search-box__icon"
        >
          <circle cx="11" cy="11" r="7" />
          <path d="M20 20l-3.5-3.5" />
        </svg>
        <input
          :id="inputId"
          ref="input"
          v-model="text"
          type="search"
          role="combobox"
          autocomplete="off"
          spellcheck="false"
          enterkeyhint="search"
          :placeholder="placeholder"
          :aria-expanded="listOpen"
          :aria-controls="listId"
          aria-autocomplete="list"
          :aria-activedescendant="active >= 0 ? optionId(active) : undefined"
          class="search-box__input"
          @input="onInput"
          @keydown="onKeydown"
          @focus="focused = true"
          @blur="focused = false"
        />
        <span v-if="!compact" class="search-box__hint tabular-nums gt-sm">{{ hint }}</span>
        <button
          v-if="text && !compact"
          type="button"
          class="search-box__clear"
          aria-label="Limpar busca"
          @click="clear"
        >
          <svg
            width="16"
            height="16"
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

      <!-- mousedown.prevent keeps the focus in the input, so a click lands before blur closes the list -->
      <ul
        v-show="listOpen"
        :id="listId"
        role="listbox"
        aria-label="Sugestões"
        class="search-box__list"
        @mousedown.prevent
      >
        <li
          v-for="(s, i) in suggestions"
          :id="optionId(i)"
          :key="s.id"
          role="option"
          :aria-selected="active === i"
          class="search-box__option"
          :class="{ 'search-box__option--active': active === i }"
          @click="openCard(s)"
          @mousemove="active = i"
        >
          <!-- The name that matched what was typed on top; the other name (PRD §3.5) and the type below -->
          <div class="search-box__option-text">
            <div>
              <template v-for="(part, k) in highlight(names(s).shown)" :key="k">
                <strong v-if="part.match" class="search-box__match">{{ part.text }}</strong>
                <template v-else>{{ part.text }}</template>
              </template>
            </div>
            <div v-if="details(s)" class="search-box__option-type">{{ details(s) }}</div>
          </div>
          <ManaCost v-if="s.manaCost" :cost="s.manaCost" class="search-box__option-cost" />
        </li>
        <li
          :id="optionId(suggestions.length)"
          role="option"
          :aria-selected="active === suggestions.length"
          class="search-box__option search-box__option--all"
          :class="{ 'search-box__option--active': active === suggestions.length }"
          @click="submit"
          @mousemove="active = suggestions.length"
        >
          Ver todos os resultados para “{{ text.trim() }}”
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
            <path d="M5 12h14M13 6l6 6-6 6" />
          </svg>
        </li>
      </ul>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, ref, useId, watch } from 'vue';
import ManaCost from '@/components/ManaCost.vue';
import { cardApi, isCanceled } from '@/services/api';
import type { CardSuggestion } from '@/types/api';
import { debounce } from '@/utils/debounce';
import { findIgnoringAccents, translatedName } from '@/utils/format';
import type { SearchMode } from '@/utils/search-state';

/**
 * The search field (mockup: "Nome da carta" / "Texto da carta" toggle + one input). Name mode suggests
 * cards while typing (debounced, < 200 ms on the backend); picking one emits `open`. The
 * typed text is committed with `search` on Enter, on "Ver todos os resultados" and, with
 * `autoCommit` (the default), after a pause — the home page waits for Enter, so a pause in the
 * typing does not leave it. `compact` is the "Buscar outra carta" field of the detail header: name
 * mode only, without the toggle, the hint and the clear button.
 */
const props = withDefaults(
  defineProps<{ mode: SearchMode; query: string; autoCommit?: boolean; compact?: boolean }>(),
  {
    autoCommit: true,
    compact: false,
  },
);
const emit = defineEmits<{
  'update:mode': [mode: SearchMode];
  /** `via`: Enter (or "Ver todos"), or the pause while typing — for the usage metrics. */
  search: [query: string, via: 'enter' | 'debounce'];
  /**
   * A suggestion was picked; `query` is the typed text, which may not be committed yet, and `index`
   * its position in the list.
   */
  open: [card: CardSuggestion, query: string, index: number];
}>();

const MODES = [
  { value: 'name', label: 'Nome da carta', short: 'Nome' },
  { value: 'oracle', label: 'Texto da carta', short: 'Texto' },
] as const;

const SUGGEST_DELAY = 200;
const COMMIT_DELAY = 500;
const SUGGESTIONS = 8;

const uid = useId();
const inputId = `${uid}-q`;
const listId = `${uid}-list`;
const optionId = (i: number) => `${uid}-opt-${i}`;

const input = ref<HTMLInputElement>();
const text = ref(props.query);
const focused = ref(false);
const suggestions = ref<CardSuggestion[]>([]);
const active = ref(-1);
let controller: AbortController | undefined;

const label = computed(() => {
  if (props.compact) return 'Buscar outra carta';
  return props.mode === 'name' ? 'Buscar pelo nome da carta' : 'Buscar no texto da carta';
});
const placeholder = computed(() => {
  if (props.compact) return 'Buscar outra carta…';
  return props.mode === 'name'
    ? 'Ex.: Lightning Bolt ou Raio'
    : 'Ex.: draw a card ou compre um card';
});
const hint = computed(() =>
  props.mode === 'name'
    ? 'em inglês ou português, tolera erros'
    : 'no texto em inglês ou português',
);
const listOpen = computed(
  () =>
    focused.value &&
    props.mode === 'name' &&
    suggestions.value.length > 0 &&
    text.value.trim() !== '',
);

// The committed query can change from outside (Limpar, back button): show it
watch(
  () => props.query,
  (q) => {
    if (q !== text.value.trim()) text.value = q;
  },
);

const commit = debounce(() => emit('search', text.value.trim(), 'debounce'), COMMIT_DELAY);

async function fetchSuggestions(q: string) {
  controller?.abort();
  controller = new AbortController();
  try {
    suggestions.value = await cardApi.autocomplete(q, SUGGESTIONS, { signal: controller.signal });
    active.value = -1;
  } catch (e) {
    // Suggestions are a convenience: a failure just shows none (the search itself reports errors)
    if (!isCanceled(e)) suggestions.value = [];
  }
}

const suggest = debounce((q: string) => void fetchSuggestions(q), SUGGEST_DELAY);

function onInput() {
  if (props.autoCommit) commit();
  const q = text.value.trim();
  if (props.mode === 'name' && q.length >= 2) {
    suggest(q);
  } else {
    suggest.cancel();
    controller?.abort();
    suggestions.value = [];
  }
}

function closeList() {
  suggest.cancel();
  controller?.abort();
  suggestions.value = [];
  active.value = -1;
}

/** What is typed in the field right now, committed or not (the detail header's "Busca avançada" takes it). */
defineExpose({ typed: () => text.value.trim() });

function submit() {
  commit.cancel();
  closeList();
  emit('search', text.value.trim(), 'enter');
}

function clear() {
  text.value = '';
  submit();
  input.value?.focus();
}

function setMode(mode: SearchMode) {
  if (mode === props.mode) return;
  closeList();
  emit('update:mode', mode);
}

function openCard(s: CardSuggestion) {
  const index = suggestions.value.indexOf(s);
  commit.cancel();
  closeList();
  emit('open', s, text.value.trim(), index);
}

function onKeydown(e: KeyboardEvent) {
  const count = suggestions.value.length + 1; // + "Ver todos"
  if (e.key === 'ArrowDown' && listOpen.value) {
    e.preventDefault();
    active.value = (active.value + 1) % count;
  } else if (e.key === 'ArrowUp' && listOpen.value) {
    e.preventDefault();
    active.value = active.value <= 0 ? count - 1 : active.value - 1;
  } else if (e.key === 'Escape' && listOpen.value) {
    e.preventDefault();
    closeList();
  } else if (e.key === 'Enter') {
    e.preventDefault();
    const picked = listOpen.value ? suggestions.value[active.value] : undefined;
    if (picked) openCard(picked);
    else submit();
  }
}

/** Which name a suggestion shows on top — the one that matched — and the other one, if any. */
function names(s: CardSuggestion): { shown: string; other: string | null } {
  const portuguese = translatedName(s.name, s.printedName);
  return s.matchedLang === 'pt' && portuguese
    ? { shown: portuguese, other: s.name }
    : { shown: s.name, other: portuguese };
}

/** The line under the name: "Raio · Instant". */
function details(s: CardSuggestion): string {
  return [names(s).other, s.typeLine].filter(Boolean).join(' · ');
}

/**
 * Splits a name around the typed text so the match can be bolded, ignoring accents ("contramag" in
 * "Contramágica"); fuzzy matches stay plain.
 */
function highlight(name: string) {
  const range = findIgnoringAccents(name, text.value.trim());
  if (!range) return [{ text: name, match: false }];
  const [start, end] = range;
  return [
    { text: name.slice(0, start), match: false },
    { text: name.slice(start, end), match: true },
    { text: name.slice(end), match: false },
  ].filter((p) => p.text);
}

onBeforeUnmount(() => {
  commit.cancel();
  closeList();
});
</script>

<style scoped lang="scss">
// ─── "Nome da carta" / "Texto da carta": a segmented control (mockup) ───

.search-box__modes {
  display: inline-flex;
  gap: 4px;
  margin-bottom: 12px;
  padding: 4px;
  background: var(--surface-active);
  border-radius: 14px;

  @media (max-width: 599px) {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

.search-box__mode {
  position: relative;
  min-height: 40px;
  padding: 0 16px;
  border: 0;
  border-radius: 10px;
  background: transparent;
  color: var(--text-secondary);
  font: inherit;
  font-size: 15px;
  font-weight: 700;
  cursor: pointer;

  &:hover {
    color: var(--text);
  }

  &[aria-pressed='true'] {
    background: var(--accent);
    color: var(--on-accent);
  }

  @media (max-width: 599px) {
    font-weight: 800;
  }
}

// The field says what it searches with the toggle and the hint; the label is for screen readers
.search-box__label {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip: rect(0 0 0 0);
}

.search-box__combo {
  position: relative;
}

.search-box__field {
  display: flex;
  align-items: center;
  gap: 12px;
  min-height: 56px;
  padding: 0 18px;
  background: var(--surface);
  border: 2px solid var(--brand);
  border-radius: 999px; // a pill: the field stands out from the cards and buttons (proposta 015)

  &:focus-within {
    border-color: var(--accent);
    box-shadow: 0 0 0 4px var(--focus-ring);
  }

  @media (max-width: 599px) {
    min-height: 52px;
    gap: 10px;
    padding: 0 6px 0 14px;
  }
}

.search-box__icon {
  flex: 0 0 auto;
  color: var(--accent);
}

.search-box__input {
  flex-grow: 1;
  min-width: 0;
  background: transparent;
  border: 0;
  outline: none;
  color: var(--text);
  font: inherit;
  font-size: 18px;
  font-weight: 600;

  &::placeholder {
    color: var(--text-muted);
    font-weight: 400;
  }

  &::-webkit-search-cancel-button {
    display: none;
  }

  @media (max-width: 599px) {
    font-size: 17px;
  }
}

.search-box__hint {
  flex: 0 0 auto;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-secondary);
}

.search-box__clear {
  position: relative;
  flex: 0 0 auto;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  border: 0;
  border-radius: 50%;
  background: var(--bg);
  color: var(--text);
  cursor: pointer;

  &:hover {
    background: var(--surface-active);
  }
}

// ─── suggestions (mockup "Busca + autocompletar") ───

.search-box__list {
  position: absolute;
  z-index: 10;
  top: 100%;
  left: 0;
  right: 0;
  display: flex;
  flex-direction: column;
  max-height: min(70vh, 560px);
  overflow-y: auto;
  margin: 8px 0 0;
  padding: 8px;
  list-style: none;
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow);
}

.search-box__option {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  min-height: 56px;
  padding: 6px 12px;
  border-radius: var(--radius);
  cursor: pointer;
}

.search-box__option--active {
  background: #e8f5ee;
}

.search-box__option-text {
  flex-grow: 1;
  min-width: 0;
  font-size: 16px;
  font-weight: 600;
}

.search-box__option-type {
  font-size: 13px;
  font-weight: 400;
  color: var(--text-secondary);
}

.search-box__match {
  color: var(--accent);
  font-weight: 800;
}

.search-box__option-cost {
  --mana-size: 17px;
  flex: none;
}

.search-box__option--all {
  justify-content: flex-start;
  gap: 8px;
  min-height: 52px;
  margin-top: 4px;
  border-top: 1px solid var(--divider);
  border-radius: 0 0 var(--radius) var(--radius);
  color: var(--accent);
  font-size: 15px;
  font-weight: 800;
}

// ─── compact: the detail header field (mockup "Detalhe da carta — desktop") ───

.search-box--compact {
  .search-box__field {
    gap: 10px;
    min-height: 46px;
    padding: 0 14px;
    background: var(--bg);
    border-color: var(--border);
    color: var(--text-secondary);

    &:focus-within {
      border-color: var(--brand);
    }
  }

  .search-box__icon {
    width: 20px;
    height: 20px;
    color: inherit;
  }

  .search-box__input {
    font-size: 16px;
  }

  .search-box__list {
    left: auto;
    width: max(100%, 420px);
  }
}

// 40px as in the mockup, with a 44px touch target around them
.search-box__mode::after,
.search-box__clear::after {
  content: '';
  position: absolute;
  inset: -2px;
}
</style>

<template>
  <!-- Home page (mockup "Início"), like a search engine's: the brand, what the app does, the field;
       the filters stay folded under "Filtros avançados" -->
  <section class="home" :class="{ 'home--compact': compact }">
    <img
      :src="simbolo"
      alt=""
      aria-hidden="true"
      :width="compact ? 88 : 112"
      :height="compact ? 88 : 112"
      class="home__symbol"
      draggable="false"
    />
    <p class="home__brand font-display">
      <span>Mana <span class="home__brand-accent">Bem</span></span>
      <span class="home__beta" aria-label="versão beta">Beta</span>
    </p>
    <h1 class="home__title font-display">Pra você mandar bem no Magic</h1>
    <p class="home__lead">
      <template v-if="compact">
        Ache qualquer carta pelo nome ou pelo texto, em inglês ou português. Veja o que ela faz, o
        preço e em que formatos pode jogar.
      </template>
      <template v-else>
        Ache qualquer carta de Magic: The Gathering pelo nome ou pelo texto, em inglês ou português.
        Veja o que ela faz, quanto custa mais ou menos e em que formatos pode jogar.
      </template>
    </p>

    <SearchBox
      :mode="mode"
      query=""
      :auto-commit="false"
      class="home__search"
      @update:mode="(m) => emit('update:mode', m)"
      @search="(q, via) => emit('search', q, via)"
      @open="(card, q, i) => emit('open', card, q, i)"
    />

    <!-- Phones: the filter sheet of the search page; desktop: a panel unfolds below -->
    <button
      type="button"
      class="home__advanced"
      :aria-expanded="compact ? undefined : advancedOpen"
      :aria-controls="compact ? undefined : panelId"
      :aria-haspopup="compact ? 'dialog' : undefined"
      @click="toggleAdvanced"
    >
      <svg
        width="18"
        height="18"
        viewBox="0 0 24 24"
        fill="none"
        stroke="currentColor"
        stroke-width="2.4"
        stroke-linecap="round"
        aria-hidden="true"
      >
        <path d="M4 6h16M7 12h10M10 18h4" />
      </svg>
      Filtros avançados
      <svg
        v-if="!compact"
        width="16"
        height="16"
        viewBox="0 0 24 24"
        fill="none"
        stroke="currentColor"
        stroke-width="2.6"
        stroke-linecap="round"
        stroke-linejoin="round"
        aria-hidden="true"
        class="home__chevron"
        :class="{ 'home__chevron--open': advancedOpen }"
      >
        <path d="M6 9l6 6 6-6" />
      </svg>
    </button>

    <div
      v-if="!compact"
      v-show="advancedOpen"
      :id="panelId"
      role="region"
      aria-label="Filtros avançados"
      class="home__panel"
    >
      <FilterPanel ref="panel" v-model="draft" grid />
      <div class="home__actions">
        <button type="button" class="home__clear" @click="draft = emptyFilters()">Limpar</button>
        <button type="button" class="home__apply" @click="apply">Ver cartas</button>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { ref, useId } from 'vue';
import simbolo from '@/assets/marca/simbolo.svg';
import FilterPanel from '@/components/FilterPanel.vue';
import SearchBox from '@/components/SearchBox.vue';
import { usage } from '@/services/api/usage';
import type { CardSuggestion } from '@/types/api';
import { emptyFilters, type SearchFilters, type SearchMode } from '@/utils/search-state';

/**
 * What the search page shows before anything is searched (`isHome`). Typing waits for Enter or a
 * suggestion; on the desktop the filters unfold here and apply on "Ver cartas", even without words.
 */
const props = defineProps<{ mode: SearchMode; compact: boolean }>();
const emit = defineEmits<{
  'update:mode': [mode: SearchMode];
  search: [query: string, via: 'enter' | 'debounce'];
  open: [card: CardSuggestion, query: string, index: number];
  /** "Ver cartas" in the desktop panel. */
  apply: [filters: SearchFilters];
  /** "Filtros avançados" on a phone: the page opens its filter sheet. */
  'open-filters': [];
}>();

const panelId = `${useId()}-filters`;
const advancedOpen = ref(false);
const draft = ref<SearchFilters>(emptyFilters());
const panel = ref<InstanceType<typeof FilterPanel>>();

function toggleAdvanced() {
  if (props.compact) {
    usage.track('advanced_filters_open', { from: 'home' });
    emit('open-filters');
    return;
  }
  advancedOpen.value = !advancedOpen.value;
  if (advancedOpen.value) usage.track('advanced_filters_open', { from: 'home' });
}

function apply() {
  panel.value?.flush();
  emit('apply', { ...draft.value });
}
</script>

<style scoped lang="scss">
.home {
  display: flex;
  flex-direction: column;
  align-items: center;
  max-width: 736px; // the field 672px wide, as in the mockup, inside the 32px gutters
  margin: 0 auto;
  padding-top: 56px;
  padding-bottom: 64px;
  text-align: center;

  &--compact {
    padding-top: 24px;
    padding-bottom: 24px;
  }
}

.home__symbol {
  display: block;
}

.home__brand {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 12px 0 0;
  font-size: 52px;
  line-height: 1;
  color: var(--ink);

  .home--compact & {
    gap: 10px;
    margin-top: 10px;
    font-size: 40px;
  }
}

.home__brand-accent {
  color: var(--brand);
}

.home__beta {
  padding: 3px 9px;
  border-radius: var(--radius-pill);
  background: var(--surface-active);
  color: var(--accent);
  font-family: var(--font-sans);
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 1px;
  line-height: 1.4;
  text-transform: uppercase;
}

.home__title {
  margin: 20px 0 0;
  font-size: 26px;
  line-height: 1.2;

  .home--compact & {
    margin-top: 16px;
    font-size: 22px;
  }
}

.home__lead {
  max-width: 600px;
  margin: 12px 0 28px;
  font-size: 18px;
  line-height: 1.55;
  color: var(--text-secondary);

  .home--compact & {
    margin: 10px 0 22px;
    font-size: 16px;
    line-height: 1.5;
  }
}

.home__search {
  width: 100%;
  text-align: left;

  // The mode toggle is centered over the field, as in the mockup
  :deep(.search-box__modes) {
    display: flex;
    width: fit-content;
    margin-left: auto;
    margin-right: auto;
  }

  .home--compact & :deep(.search-box__modes) {
    display: grid;
    width: auto;
  }
}

.home__advanced {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  min-height: 44px;
  margin-top: 16px;
  padding: 0 14px;
  border: 0;
  border-radius: var(--radius);
  background: transparent;
  color: var(--accent);
  font: inherit;
  font-size: 15px;
  font-weight: 800;
  cursor: pointer;

  &:hover {
    background: var(--surface-active);
  }
}

.home__chevron {
  transition: transform 0.15s;

  &--open {
    transform: rotate(180deg);
  }

  @media (prefers-reduced-motion: reduce) {
    transition: none;
  }
}

.home__panel {
  width: 100%;
  box-sizing: border-box;
  margin-top: 12px;
  padding: 20px;
  background: var(--surface);
  border-radius: 18px;
  text-align: left;
}

.home__actions {
  display: flex;
  justify-content: flex-end;
  align-items: center;
  gap: 16px;
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid var(--border);
}

.home__clear {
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

.home__apply {
  min-height: 44px;
  padding: 0 20px;
  border: 0;
  border-radius: var(--radius);
  background: var(--accent);
  color: var(--on-accent);
  font: inherit;
  font-size: 15px;
  font-weight: 800;
  cursor: pointer;

  &:hover {
    background: var(--accent-hover);
  }
}
</style>

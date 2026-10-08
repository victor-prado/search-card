<template>
  <div class="filter-panel">
    <fieldset class="filter-panel__group">
      <legend class="filter-panel__legend">Cor</legend>
      <div class="filter-panel__colors">
        <button
          v-for="c in COLOR_OPTIONS"
          :key="c"
          type="button"
          class="color-btn font-mono"
          :class="`color-btn--${c.toLowerCase()}`"
          :aria-label="COLOR_LABELS[c]"
          :aria-pressed="modelValue.colors.includes(c)"
          :title="COLOR_LABELS[c]"
          @click="set({ colors: toggleColor(modelValue.colors, c) })"
        >
          {{ c }}
        </button>
      </div>
    </fieldset>

    <div>
      <label :for="`${uid}-ident`" class="filter-panel__legend">Identidade de cor</label>
      <select
        :id="`${uid}-ident`"
        class="filter-panel__control"
        :value="modelValue.colorScope"
        @change="set({ colorScope: ($event.target as HTMLSelectElement).value as ColorScope })"
      >
        <option value="colors">Qualquer</option>
        <option value="identity_at_most">No máximo as cores marcadas</option>
        <option value="identity_exact">Exatamente as cores marcadas</option>
      </select>
    </div>

    <div>
      <label :for="`${uid}-type`" class="filter-panel__legend">Linha de tipo</label>
      <input
        :id="`${uid}-type`"
        v-model="type"
        type="text"
        class="filter-panel__control"
        placeholder="Ex.: Creature, Instant, Elf"
        autocomplete="off"
        @input="commitType"
        @keydown.enter="flushType"
      />
    </div>

    <fieldset class="filter-panel__group">
      <legend class="filter-panel__legend">Valor de mana (CMC)</legend>
      <div class="filter-panel__cmc">
        <label :for="`${uid}-cmcmin`" class="filter-panel__sub">mín.</label>
        <input
          :id="`${uid}-cmcmin`"
          v-model="cmcMin"
          type="number"
          min="0"
          inputmode="numeric"
          placeholder="0"
          class="filter-panel__control filter-panel__control--number font-mono"
          @input="commitCmc"
        />
        <label :for="`${uid}-cmcmax`" class="filter-panel__sub">máx.</label>
        <input
          :id="`${uid}-cmcmax`"
          v-model="cmcMax"
          type="number"
          min="0"
          inputmode="numeric"
          placeholder="16"
          class="filter-panel__control filter-panel__control--number font-mono"
          @input="commitCmc"
        />
      </div>
      <p v-if="cmcInverted" class="filter-panel__error" role="alert">
        O mínimo não pode ser maior que o máximo.
      </p>
    </fieldset>

    <fieldset class="filter-panel__group">
      <legend class="filter-panel__legend">Raridade</legend>
      <div class="filter-panel__rarities">
        <label v-for="r in RARITY_OPTIONS" :key="r" class="filter-panel__check">
          <input
            type="checkbox"
            :checked="isRarityChecked(modelValue.rarities, r)"
            @change="set({ rarities: toggleRarity(modelValue.rarities, r) })"
          />
          {{ RARITY_LABELS[r] }}
        </label>
      </div>
    </fieldset>

    <div>
      <label :for="`${uid}-format`" class="filter-panel__legend">Legal no formato</label>
      <select
        :id="`${uid}-format`"
        class="filter-panel__control"
        :value="modelValue.format ?? ''"
        @change="set({ format: ($event.target as HTMLSelectElement).value || null })"
      >
        <option value="">Qualquer formato</option>
        <option v-for="f in formatOptions" :key="f.key" :value="f.key">{{ f.label }}</option>
      </select>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, ref, useId, watch } from 'vue';
import { debounce } from '@/utils/debounce';
import { COLOR_LABELS, FORMATS, RARITY_LABELS, formatLabel } from '@/utils/format';
import {
  COLOR_OPTIONS,
  RARITY_OPTIONS,
  isRarityChecked,
  toggleColor,
  toggleRarity,
  type ColorScope,
  type SearchFilters,
} from '@/utils/search-state';

/**
 * The mockup's filter fields (color, color identity, type line, CMC range, rarity, format).
 * Buttons, checkboxes and selects apply at once; typed fields after a short pause.
 */
const props = defineProps<{ modelValue: SearchFilters }>();
const emit = defineEmits<{ 'update:modelValue': [filters: SearchFilters] }>();

const TYPING_DELAY = 400;
const uid = useId();

function set(patch: Partial<SearchFilters>) {
  emit('update:modelValue', { ...props.modelValue, ...patch });
}

// A format from a shared link may not be in the list; keep it selectable
const formatOptions = computed(() => {
  const current = props.modelValue.format;
  return current && !FORMATS.some((f) => f.key === current)
    ? [...FORMATS, { key: current, label: formatLabel(current) }]
    : FORMATS;
});

// ─── typed fields: local drafts, committed after a pause ───

const type = ref(props.modelValue.type);
const cmcMin = ref(toText(props.modelValue.cmcMin));
const cmcMax = ref(toText(props.modelValue.cmcMax));

function toText(n: number | null) {
  return n == null ? '' : String(n);
}

/** `v-model` on a number input may hand back a number or a string. */
function toNumber(v: string | number): number | null {
  if (v === '' || v == null) return null;
  const n = Number(v);
  return Number.isFinite(n) && n >= 0 ? n : null;
}

const cmcInverted = computed(() => {
  const min = toNumber(cmcMin.value);
  const max = toNumber(cmcMax.value);
  return min != null && max != null && min > max;
});

const commitType = debounce(() => set({ type: type.value }), TYPING_DELAY);

function flushType() {
  commitType.cancel();
  set({ type: type.value });
}

// An inverted range would be a 400 from the API: wait until it is fixed
const commitCmc = debounce(() => {
  if (!cmcInverted.value) set({ cmcMin: toNumber(cmcMin.value), cmcMax: toNumber(cmcMax.value) });
}, TYPING_DELAY);

// Outside changes (Limpar, back button) replace the drafts
watch(
  () => props.modelValue,
  (f) => {
    if (f.type !== type.value.trim()) type.value = f.type;
    if (f.cmcMin !== toNumber(cmcMin.value)) cmcMin.value = toText(f.cmcMin);
    if (f.cmcMax !== toNumber(cmcMax.value)) cmcMax.value = toText(f.cmcMax);
  },
);

/** Commits typed values still waiting for their pause (e.g. before applying the mobile sheet). */
function flush() {
  commitType.cancel();
  commitCmc.cancel();
  set({
    type: type.value,
    ...(cmcInverted.value
      ? {}
      : { cmcMin: toNumber(cmcMin.value), cmcMax: toNumber(cmcMax.value) }),
  });
}

defineExpose({ flush });

onBeforeUnmount(() => {
  commitType.cancel();
  commitCmc.cancel();
});
</script>

<style scoped lang="scss">
.filter-panel {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.filter-panel__group {
  border: 0;
  margin: 0;
  padding: 0;
  min-width: 0;
}

.filter-panel__legend {
  display: block;
  margin-bottom: 8px;
  padding: 0;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-secondary);
}

.filter-panel__sub {
  font-size: 13px;
  color: var(--text-muted);
}

.filter-panel__control {
  box-sizing: border-box;
  width: 100%;
  min-height: 44px;
  padding: 0 12px;
  background: var(--bg);
  color: var(--text);
  border: 1px solid var(--border);
  border-radius: var(--radius);
  font: inherit;
  font-size: 14px;

  &:focus {
    outline: none;
    border-color: var(--accent);
  }

  &::placeholder {
    color: var(--text-muted);
    opacity: 0.7;
  }

  @media (max-width: 1023px) {
    font-size: 15px;
  }
}

.filter-panel__control--number {
  width: 70px;
  padding: 0 10px;

  @media (max-width: 1023px) {
    flex: 1 1 0;
    width: auto;
    min-width: 0;
  }
}

.filter-panel__colors {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;

  @media (max-width: 1023px) {
    display: grid;
    grid-template-columns: repeat(6, minmax(0, 1fr));
  }
}

.color-btn {
  width: 38px;
  height: 44px;
  border-radius: var(--radius);
  border: 2px solid var(--border);
  background: transparent;
  color: var(--text);
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;

  @media (max-width: 1023px) {
    width: auto;
  }

  &:focus-visible {
    outline: 2px solid var(--accent-hover);
    outline-offset: 2px;
  }

  @each $c in w, u, b, r, g, c {
    &--#{$c}[aria-pressed='true'] {
      background: var(--mana-#{$c});
      border-color: var(--mana-#{$c});
      color: var(--on-mana-#{$c});
    }
  }
}

.filter-panel__cmc {
  display: flex;
  align-items: center;
  gap: 10px;
}

.filter-panel__error {
  margin: 8px 0 0;
  font-size: 13px;
  color: var(--mana-r);
}

.filter-panel__rarities {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 2px 8px;
  font-size: 14px;

  @media (max-width: 1023px) {
    font-size: 15px;
  }
}

.filter-panel__check {
  display: flex;
  align-items: center;
  gap: 8px;
  min-height: 36px;
  cursor: pointer;

  input {
    width: 18px;
    height: 18px;
    accent-color: var(--accent);
  }

  @media (max-width: 1023px) {
    min-height: 44px;
  }
}

select.filter-panel__control {
  color-scheme: dark;
}
</style>

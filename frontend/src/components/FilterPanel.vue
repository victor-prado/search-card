<template>
  <div class="filter-panel" :class="{ 'filter-panel--grid': grid }">
    <fieldset class="filter-panel__group">
      <legend class="filter-panel__legend">Cor</legend>
      <!-- Each color is its mana symbol (docs/marca); picked, the button gets the green border and ring -->
      <div class="filter-panel__colors">
        <button
          v-for="c in COLOR_OPTIONS"
          :key="c"
          type="button"
          class="color-btn"
          :aria-label="COLOR_LABELS[c]"
          :aria-pressed="modelValue.colors.includes(c)"
          @click="set({ colors: toggleColor(modelValue.colors, c) })"
        >
          <ColorSymbol :color="c" class="color-btn__symbol" />
          <span aria-hidden="true">{{ COLOR_LABELS[c] }}</span>
        </button>
      </div>
    </fieldset>

    <div class="filter-panel__field">
      <label :for="`${uid}-ident`" class="filter-panel__legend">Relação com as cores</label>
      <select
        :id="`${uid}-ident`"
        class="filter-panel__control"
        :value="modelValue.colorScope"
        :aria-describedby="`${uid}-ident-tip`"
        @change="set({ colorScope: ($event.target as HTMLSelectElement).value as ColorScope })"
      >
        <option v-for="(label, scope) in COLOR_SCOPE_LABELS" :key="scope" :value="scope">
          {{ label }}
        </option>
      </select>
      <!-- The tip: what the marked colors find with this option -->
      <p :id="`${uid}-ident-tip`" class="filter-panel__tip" aria-live="polite">
        <img :src="gota" alt="" aria-hidden="true" width="16" height="17" />
        <span>{{ colorScopeHint(modelValue.colorScope, modelValue.colors) }}</span>
      </p>
    </div>

    <div class="filter-panel__field">
      <label :for="`${uid}-type`" class="filter-panel__legend">Linha de tipo</label>
      <input
        :id="`${uid}-type`"
        v-model="type"
        type="text"
        class="filter-panel__control"
        :class="{ 'filter-panel__control--filled': type.trim() }"
        placeholder="Ex.: Creature, Instant, Elf"
        autocomplete="off"
        @input="commitType"
        @keydown.enter="flushType"
      />
    </div>

    <fieldset class="filter-panel__group">
      <legend class="filter-panel__legend">Valor de mana (CMC)</legend>
      <div class="filter-panel__cmc">
        <input
          v-model="cmcMin"
          type="number"
          min="0"
          inputmode="numeric"
          placeholder="0"
          aria-label="Valor de mana mínimo"
          class="filter-panel__control tabular-nums"
          :class="{ 'filter-panel__control--filled': cmcMin !== '' }"
          :aria-invalid="cmcInverted"
          @input="commitCmc"
        />
        <span class="filter-panel__sub" aria-hidden="true">até</span>
        <input
          v-model="cmcMax"
          type="number"
          min="0"
          inputmode="numeric"
          placeholder="16"
          aria-label="Valor de mana máximo"
          class="filter-panel__control tabular-nums"
          :class="{ 'filter-panel__control--filled': cmcMax !== '' }"
          :aria-invalid="cmcInverted"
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
          <RarityBadge :rarity="r" />
        </label>
      </div>
    </fieldset>

    <div class="filter-panel__field">
      <label :for="`${uid}-format`" class="filter-panel__legend">Legal no formato</label>
      <select
        :id="`${uid}-format`"
        class="filter-panel__control"
        :class="{ 'filter-panel__control--filled': modelValue.format }"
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
import gota from '@/assets/marca/gota.svg';
import ColorSymbol from '@/components/ColorSymbol.vue';
import RarityBadge from '@/components/RarityBadge.vue';
import { debounce } from '@/utils/debounce';
import { COLOR_LABELS, FORMATS, formatLabel } from '@/utils/format';
import {
  COLOR_OPTIONS,
  COLOR_SCOPE_LABELS,
  RARITY_OPTIONS,
  colorScopeHint,
  isRarityChecked,
  toggleColor,
  toggleRarity,
  type ColorScope,
  type SearchFilters,
} from '@/utils/search-state';

/**
 * The mockup's filter fields (color — the mana symbols —, relation to the colors with its tip, type line,
 * CMC range, rarity, format).
 * Buttons, checkboxes and selects apply at once; typed fields after a short pause.
 */
/** `grid`: three columns, for the home page's "Filtros avançados" panel (mockup "Início"). */
const props = defineProps<{ modelValue: SearchFilters; grid?: boolean }>();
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
  gap: 20px;

  @media (max-width: 1023px) {
    gap: 22px;
  }

  // Color and its relation, type and CMC, rarity (one column) and format, in two rows of three
  &--grid {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    align-items: start;
    gap: 20px 24px;

    .filter-panel__rarities {
      grid-template-columns: minmax(0, 1fr);
      gap: 2px;
    }
  }
}

.filter-panel__group {
  border: 0;
  margin: 0;
  padding: 0;
  min-width: 0;
}

.filter-panel__field {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.filter-panel__legend {
  display: block;
  padding: 0;
  font-size: 13px;
  font-weight: 700;
  color: var(--text-secondary);

  // a fieldset's legend gets no flex gap
  .filter-panel__group > & {
    margin-bottom: 8px;
  }

  @media (max-width: 1023px) {
    font-size: 14px;
    font-weight: 800;
  }
}

.filter-panel__sub {
  flex: none;
  font-size: 14px;
  color: var(--text-secondary);
}

.filter-panel__control {
  box-sizing: border-box;
  width: 100%;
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

  &::placeholder {
    color: var(--text-muted);
    font-weight: 400;
  }

  &[aria-invalid='true'] {
    border-color: var(--danger);
  }

  @media (max-width: 1023px) {
    min-height: 48px;
    border-radius: 14px;
    font-size: 16px;
    font-weight: 700;
  }
}

// A field with a value is outlined in the brand green, as in the mockup
.filter-panel__control--filled {
  border-color: var(--brand);
}

// ─── colors: the dots ───

.filter-panel__colors {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 6px;

  @media (max-width: 1023px) {
    gap: 8px;
  }
}

.color-btn {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 3px;
  min-height: 60px;
  padding: 6px 2px;
  border: 2px solid var(--border);
  border-radius: var(--radius);
  background: var(--surface);
  color: var(--text);
  font: inherit;
  font-size: 12px;
  font-weight: 800;
  cursor: pointer;

  &:hover {
    border-color: var(--border-strong);
  }

  &[aria-pressed='true'] {
    border-color: var(--accent);
    background: #e8f5ee;
    box-shadow: 0 0 0 3px var(--focus-ring);
  }

  @media (max-width: 1023px) {
    min-height: 68px;
    font-size: 13px;
  }
}

// 24 px in the panel, 30 px in the phone's drawer, as in the mockup
.color-btn__symbol {
  font-size: calc(24px / 1.3);

  @media (max-width: 1023px) {
    font-size: calc(30px / 1.3);
  }
}

// ─── the tip ───

.filter-panel__tip {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin: 0;
  padding: 8px 10px;
  background: var(--tip-bg);
  border-radius: 10px;
  font-size: 12px;
  line-height: 1.45;

  img {
    flex: none;
    margin-top: 1px;
  }

  @media (max-width: 1023px) {
    font-size: 13px;
  }
}

.filter-panel__cmc {
  display: flex;
  align-items: center;
  gap: 8px;
}

.filter-panel__error {
  margin: 8px 0 0;
  font-size: 13px;
  color: var(--danger);
}

.filter-panel__rarities {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 6px;
  font-size: 15px;
  font-weight: 600;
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
    margin: 0;
    accent-color: var(--accent);
  }

  @media (max-width: 1023px) {
    min-height: 44px;
  }
}
</style>

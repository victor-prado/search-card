<template>
  <section :aria-labelledby="`${uid}-title`" class="price">
    <!-- A grid: on desktop the periods sit to the right of the value; on phones they go under it
         and the note moves to the bottom, as in the mockup -->
    <div class="price__current">
      <h2 :id="`${uid}-title`" class="price__title">Preço estimado</h2>
      <div class="price__value tabular-nums">{{ headline }}</div>
      <div v-if="inReais && exchangeRate" class="price__usd tabular-nums">
        {{ formatPriceUsd(priceUsd) }} · dólar a {{ formatPriceBrl(exchangeRate.usdBrl) }} em
        {{ formatShortDate(exchangeRate.date) }}
      </div>
    </div>
    <div class="price__note">
      <template v-if="inReais">
        Preço nos EUA (TCGplayer, via Scryfall) convertido pelo dólar do Banco Central · impressão
        representativa · não é preço de venda
      </template>
      <template v-else>
        Impressão representativa · atualizado diariamente · não é preço de venda
      </template>
    </div>
    <div role="group" aria-label="Período" class="price__ranges">
      <button
        v-for="r in RANGES"
        :key="r.days"
        type="button"
        class="price__range tabular-nums"
        :aria-pressed="days === r.days"
        :aria-label="r.label"
        @click="days = r.days"
      >
        {{ r.short }}
      </button>
    </div>

    <div
      ref="plotEl"
      class="chart"
      :class="{ 'chart--stale': loading && series.length > 0 }"
      :style="{ height: `${height}px` }"
    >
      <p v-if="error" class="chart__message" role="alert">
        Não foi possível carregar o histórico de preço.
        <button type="button" class="chart__retry" @click="load">Tentar de novo</button>
      </p>
      <p v-else-if="!loading && layout.points.length === 0" class="chart__message">
        Ainda não há histórico de preço para esta carta neste período.
      </p>
      <template v-else-if="width > 0 && layout.points.length > 0">
        <svg
          class="chart__svg"
          :width="width"
          :height="height"
          :aria-labelledby="`${uid}-summary`"
          role="img"
          tabindex="0"
          @pointermove="onPointer"
          @pointerleave="active = -1"
          @focus="active = layout.points.length - 1"
          @blur="active = -1"
          @keydown="onKey"
        >
          <g aria-hidden="true">
            <line
              :x1="padLeft"
              :x2="width - PAD.right"
              :y1="height - PAD.bottom"
              :y2="height - PAD.bottom"
              class="chart__baseline"
            />
            <template v-for="t in layout.yTicks" :key="t.value">
              <line :x1="padLeft" :x2="width - PAD.right" :y1="t.y" :y2="t.y" class="chart__grid" />
              <text :x="padLeft - 8" :y="t.y" class="chart__tick tabular-nums">
                {{ formatPrice(t.value) }}
              </text>
            </template>
            <polyline v-for="(s, i) in layout.segments" :key="i" :points="s" class="chart__line" />
            <line
              v-if="hovered"
              :x1="hovered.x"
              :x2="hovered.x"
              :y1="PAD.top"
              :y2="height - PAD.bottom"
              class="chart__crosshair"
            />
            <circle v-if="marker" :cx="marker.x" :cy="marker.y" r="4" class="chart__dot" />
          </g>
        </svg>
        <div
          v-if="hovered"
          class="chart__tip"
          :class="{ 'chart__tip--below': hovered.y < TIP_HEIGHT }"
          :style="{ left: `${tipLeft}px`, top: `${hovered.y}px` }"
          aria-hidden="true"
        >
          <strong class="tabular-nums">{{ formatPriceIn(hovered.price, chartCurrency) }}</strong>
          <span>{{ formatShortDate(hovered.date) }}</span>
        </div>
      </template>
    </div>

    <div
      class="chart__axis tabular-nums"
      :style="{ paddingLeft: `${padLeft}px` }"
      aria-hidden="true"
    >
      <span>{{ currentRange.since }}</span
      ><span>hoje</span>
    </div>
    <p :id="`${uid}-summary`" class="sr-only" aria-live="polite">{{ summary }}</p>
    <!-- Only a link: the prices of Brazilian stores stay on LigaMagic (proposal 009) -->
    <a
      :href="ligaMagicUrl(cardName, cardLayout)"
      target="_blank"
      rel="noopener noreferrer"
      class="price__liga"
      @click="usage.track('price_link')"
    >
      Ver preços na LigaMagic<span aria-hidden="true" class="price__liga-arrow">↗</span
      ><span class="sr-only"> (abre em outra aba)</span>
    </a>
  </section>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, useId, watch } from 'vue';
import { cardApi, isCanceled } from '@/services/api';
import { usage } from '@/services/api/usage';
import type { ExchangeRate, PricePoint } from '@/types/api';
import {
  formatPrice,
  formatPriceBrl,
  formatPriceIn,
  formatPriceUsd,
  formatShortDate,
  ligaMagicUrl,
  priceCurrency,
} from '@/utils/format';
import { layoutChart, nearestPoint, priceChange, todayUtc } from '@/utils/price-chart';

/**
 * The price section of the detail page (mockup: "Preço estimado"): the current estimate, a period
 * selector and the trend line of the representative printing. One series, so no legend; a
 * crosshair snaps to the nearest day on hover, and the arrow keys move it when the chart has focus.
 *
 * In reais, converted from Scryfall's dollar by the Banco Central's rate, with the dollar beside it
 * (proposal 009); in dollars only while there is no rate.
 */
const props = withDefaults(
  defineProps<{
    cardId: string;
    /** English name and layout, for the LigaMagic link. */
    cardName: string;
    cardLayout: string;
    priceUsd: number | null;
    priceBrl: number | null;
    exchangeRate: ExchangeRate | null;
    height?: number;
  }>(),
  { height: 150 },
);

const inReais = computed(() => props.priceBrl != null);
const headline = computed(() =>
  props.priceBrl != null ? `≈ ${formatPriceBrl(props.priceBrl)}` : formatPriceUsd(props.priceUsd),
);

const RANGES = [
  { days: 30, short: '30d', label: 'Últimos 30 dias', since: 'há 30 dias' },
  { days: 90, short: '90d', label: 'Últimos 90 dias', since: 'há 90 dias' },
  { days: 365, short: '1a', label: 'Último ano', since: 'há 1 ano' },
] as const;

/** The dot and line caps need a few pixels on each side; the left side also holds the y labels. */
const PAD = { top: 8, right: 8, bottom: 8 };
/** Width of a tick label character (11px IBM Plex Mono) and the gap before the plot. */
const CHAR_WIDTH = 6.7;
const LABEL_GAP = 10;

const uid = useId();
const days = ref<number>(90);
const currentRange = computed(() => RANGES.find((r) => r.days === days.value) ?? RANGES[1]);

// ─── data ────────────────────────────────────────────────

const series = ref<PricePoint[]>([]);
const loading = ref(false);
const error = ref(false);
let request: AbortController | undefined;

async function load() {
  request?.abort();
  const controller = (request = new AbortController());
  loading.value = true;
  error.value = false;
  try {
    series.value = await cardApi.getPriceTrend(props.cardId, days.value, {
      signal: controller.signal,
    });
  } catch (e) {
    if (isCanceled(e)) return;
    series.value = [];
    error.value = true;
  } finally {
    if (!controller.signal.aborted) loading.value = false;
  }
}

watch([() => props.cardId, days], load, { immediate: true });

/** The line in reais once every day has a rate (always, after the first exchange rate sync). */
const chartCurrency = computed(() => priceCurrency(series.value));

// ─── geometry ────────────────────────────────────────────

const plotEl = ref<HTMLElement>();
const width = ref(0);
let observer: ResizeObserver | undefined;

onMounted(() => {
  observer = new ResizeObserver(([entry]) => {
    if (entry) width.value = Math.floor(entry.contentRect.width);
  });
  if (plotEl.value) observer.observe(plotEl.value);
});

const layoutWith = (left: number) =>
  layoutChart(
    series.value,
    { width: width.value, height: props.height, padding: { ...PAD, left } },
    days.value,
    todayUtc(),
    chartCurrency.value,
  );

/** The ticks do not depend on the padding, so a first pass sizes the left side to its labels. */
const padLeft = computed(() => {
  const labels = layoutWith(0).yTicks.map((t) => formatPrice(t.value).length);
  return Math.ceil(Math.max(4, ...labels) * CHAR_WIDTH) + LABEL_GAP;
});
const layout = computed(() => layoutWith(padLeft.value));

// ─── hover / keyboard ────────────────────────────────────

const active = ref(-1);
const hovered = computed(() => layout.value.points[active.value] ?? null);
/** The highlighted point, or the latest one when nothing is hovered. */
const marker = computed(() => hovered.value ?? layout.value.points.at(-1) ?? null);

watch(layout, () => (active.value = -1));

function onPointer(e: PointerEvent) {
  active.value = nearestPoint(layout.value.points, e.offsetX);
}

function onKey(e: KeyboardEvent) {
  const last = layout.value.points.length - 1;
  const moves: Record<string, number> = {
    ArrowLeft: Math.max(0, active.value - 1),
    ArrowRight: Math.min(last, active.value + 1),
    Home: 0,
    End: last,
  };
  const next = moves[e.key];
  if (next === undefined) return;
  e.preventDefault();
  active.value = next;
}

/** Keeps the tooltip inside the chart: beside the edges it shifts in, near the top it goes below. */
const TIP_HALF = 64;
const TIP_HEIGHT = 56;
const tipLeft = computed(() => {
  const x = hovered.value?.x ?? 0;
  return Math.min(Math.max(x, TIP_HALF), width.value - TIP_HALF);
});

/** What a screen reader hears: the period's range and change, or the focused day. */
const summary = computed(() => {
  if (hovered.value) {
    return `${formatShortDate(hovered.value.date)}: ${formatPriceIn(hovered.value.price, chartCurrency.value)}`;
  }
  const prices = layout.value.points.map((p) => p.price);
  if (prices.length === 0) return '';
  const change = priceChange(series.value, chartCurrency.value);
  const changeText =
    change == null ? '' : `, variação de ${Math.round(change * 100).toLocaleString('pt-BR')} %`;
  return (
    `Tendência de preço, ${currentRange.value.label.toLowerCase()}: ` +
    `mínimo ${formatPriceIn(Math.min(...prices), chartCurrency.value)}, ` +
    `máximo ${formatPriceIn(Math.max(...prices), chartCurrency.value)}` +
    changeText
  );
});

onBeforeUnmount(() => {
  request?.abort();
  observer?.disconnect();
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

.price {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  grid-template-areas:
    'current ranges'
    'note ranges'
    'chart chart'
    'axis axis'
    'liga liga';
  align-items: start;
  gap: 0 12px;
  padding: 20px;
  background: var(--surface);
  border-radius: var(--radius-lg);

  @media (max-width: 599px) {
    grid-template-columns: minmax(0, 1fr);
    grid-template-areas: 'current' 'ranges' 'chart' 'axis' 'note' 'liga';
    padding: 16px;
  }
}

.price__current {
  grid-area: current;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.price__title {
  margin: 0;
  font-size: 13px;
  font-weight: 800;
  line-height: 1.5;
  color: var(--text-secondary);
}

.price__value {
  font-family: var(--font-display);
  font-size: 33px;
  font-weight: 800;
  line-height: 1.1;

  @media (max-width: 599px) {
    font-size: 28px;
  }
}

.price__usd {
  font-size: 14px;
  font-weight: 700;
  color: var(--text-secondary);
}

.price__note {
  grid-area: note;
  margin-top: 2px;
  font-size: 13px;
  color: var(--text-secondary);

  @media (max-width: 599px) {
    margin-top: 10px;
    font-size: 12px;
  }
}

// Segmented 30d / 90d / 1a; full width on phones
.price__ranges {
  grid-area: ranges;
  display: flex;
  gap: 4px;
  padding: 4px;
  background: var(--bg);
  border-radius: 12px;

  @media (max-width: 599px) {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    margin-top: 12px;
  }
}

.price__range {
  position: relative;
  min-width: 52px;
  min-height: 40px;
  border: 0;
  border-radius: 9px;
  background: transparent;
  color: var(--text-secondary);
  font: inherit;
  font-size: 14px;
  font-weight: 800;
  cursor: pointer;

  &:hover {
    color: var(--text);
  }

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: 1px;
  }

  &[aria-pressed='true'] {
    background: var(--accent);
    color: var(--on-accent);
  }
}

.chart {
  grid-area: chart;
  position: relative;
  margin-top: 14px;
  transition: opacity 0.15s;
}

.chart--stale {
  opacity: 0.5;
}

.chart__svg {
  display: block;
  overflow: visible;

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: 4px;
    border-radius: 4px;
  }
}

.chart__grid {
  stroke: var(--divider);
  stroke-width: 1;
  stroke-dasharray: 4 6;
  shape-rendering: crispEdges;
}

.chart__baseline {
  stroke: var(--border);
  stroke-width: 1;
  shape-rendering: crispEdges;
}

.chart__tick {
  fill: var(--text-secondary);
  font-size: 11px;
  text-anchor: end;
  dominant-baseline: middle;
}

.chart__line {
  fill: none;
  stroke: var(--brand);
  stroke-width: 3;
  stroke-linejoin: round;
  stroke-linecap: round;
}

.chart__crosshair {
  stroke: var(--border-strong);
  stroke-width: 1;
  shape-rendering: crispEdges;
}

.chart__dot {
  fill: var(--brand);
  stroke: var(--surface);
  stroke-width: 2;
}

.chart__tip {
  position: absolute;
  transform: translate(-50%, calc(-100% - 12px));
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 6px 10px;
  background: var(--surface-raised);
  border: 1px solid var(--border);
  border-radius: 8px;
  box-shadow: var(--shadow-sm);
  font-size: 12px;
  color: var(--text-muted);
  white-space: nowrap;
  pointer-events: none;

  &--below {
    transform: translate(-50%, 12px);
  }

  strong {
    font-size: 14px;
    color: var(--text);
  }
}

.chart__message {
  display: flex;
  align-items: center;
  justify-content: center;
  flex-wrap: wrap;
  gap: 4px 12px;
  height: 100%;
  margin: 0;
  font-size: 14px;
  color: var(--text-muted);
  text-align: center;
}

.chart__retry {
  min-height: 44px;
  background: none;
  border: 0;
  color: var(--accent);
  font: inherit;
  cursor: pointer;
}

.chart__axis {
  grid-area: axis;
  display: flex;
  justify-content: space-between;
  margin-top: 6px;
  font-size: 12px;
  font-weight: 700;
  color: var(--text-secondary);
}

// A text link with a 44px touch target, like the other links of the detail
.price__liga {
  grid-area: liga;
  justify-self: start;
  display: inline-flex;
  align-items: center;
  min-height: 44px;
  margin-top: 8px;
  color: var(--accent);
  font-weight: 800;
  font-size: 14px;
  text-decoration: none;

  &:hover {
    text-decoration: underline;
  }

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: 2px;
    border-radius: 4px;
  }
}

.price__liga-arrow {
  margin-left: 4px;
}

// 40px as in the mockup, with a 44px touch target around each
.price__range::after {
  content: '';
  position: absolute;
  inset: -2px;
}
</style>

<template>
  <!-- Desktop: table (card · cost · rarity · price), as in the mockup -->
  <div v-if="!compact" class="results-table">
    <div class="results-table__inner" role="table" aria-label="Cartas encontradas">
      <div class="results-table__row results-table__head" role="row">
        <span role="columnheader"><span class="sr-only">Imagem</span></span>
        <span role="columnheader">Carta</span>
        <span role="columnheader">Custo</span>
        <span role="columnheader">Raridade</span>
        <span role="columnheader" class="text-right">Preço ({{ currencyLabel }})</span>
      </div>
      <router-link
        v-for="(card, i) in cards"
        :key="card.id"
        :to="{ name: 'card', params: { id: card.id } }"
        class="results-table__row results-table__card"
        role="row"
        @click="emit('open', i)"
      >
        <span role="cell"
          ><CardThumb :image-url="card.imageUrl" :alt="card.name" :width="38"
        /></span>
        <span role="cell" class="results-table__name">
          <CardName :name="card.name" />
          <span v-if="portuguese(card)" class="card-pt">{{ portuguese(card) }}</span>
          <span class="card-type">
            <span class="card-type__line">{{ card.typeLine ?? '—' }}</span>
            <span v-if="isDoubleFaced(card.layout)" class="dfc-badge">DFC</span>
          </span>
        </span>
        <span role="cell"><ManaCost :cost="card.manaCost" /></span>
        <span role="cell" class="results-table__rarity"><RarityBadge :rarity="card.rarity" /></span>
        <span role="cell" class="results-table__price tabular-nums">{{
          formatPrice(priceIn(card, currency))
        }}</span>
      </router-link>
    </div>
  </div>

  <!-- Mobile: one white card per result, cost and rarity on the left, price on the right -->
  <ul v-else class="results-list" aria-label="Cartas encontradas">
    <li v-for="(card, i) in cards" :key="card.id">
      <router-link
        :to="{ name: 'card', params: { id: card.id } }"
        class="results-list__card"
        @click="emit('open', i)"
      >
        <CardThumb :image-url="card.imageUrl" :alt="card.name" :width="42" />
        <div class="results-list__text">
          <CardName :name="card.name" class="results-list__name" />
          <div v-if="portuguese(card)" class="card-pt">{{ portuguese(card) }}</div>
          <div class="card-type">
            <span class="card-type__line">{{ card.typeLine ?? '—' }}</span>
            <span v-if="isDoubleFaced(card.layout)" class="dfc-badge">DFC</span>
          </div>
          <div class="results-list__foot">
            <span class="results-list__stats">
              <ManaCost v-if="card.manaCost" :cost="card.manaCost" />
              <RarityBadge :rarity="card.rarity" :size="13" class="results-list__rarity" />
            </span>
            <span class="tabular-nums results-list__price">{{
              formatPriceIn(priceIn(card, currency), currency)
            }}</span>
          </div>
        </div>
      </router-link>
    </li>
  </ul>
</template>

<script setup lang="ts">
import { computed } from 'vue';
import CardName from '@/components/CardName.vue';
import CardThumb from '@/components/CardThumb.vue';
import ManaCost from '@/components/ManaCost.vue';
import RarityBadge from '@/components/RarityBadge.vue';
import type { CardSummary } from '@/types/api';
import {
  formatPrice,
  formatPriceIn,
  isDoubleFaced,
  priceCurrency,
  priceIn,
  translatedName,
} from '@/utils/format';

/**
 * Search results: a table on desktop, a card list when `compact` (mobile). Rows open the detail. Under
 * the name, the official Portuguese one when there is one (PRD §3.5). Prices in reais (proposal 009),
 * or all in dollars while there is no exchange rate.
 */
const props = defineProps<{ cards: CardSummary[]; compact?: boolean }>();
/** A result was opened, by its index on this page (for the usage metrics). */
const emit = defineEmits<{ open: [index: number] }>();

const portuguese = (card: CardSummary) => translatedName(card.name, card.printedName);

const currency = computed(() => priceCurrency(props.cards));
const currencyLabel = computed(() => (currency.value === 'BRL' ? 'R$' : 'USD'));
</script>

<style scoped lang="scss">
.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip: rect(0 0 0 0);
}

.text-right {
  text-align: right;
}

// ─── shared ───

.card-pt {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-secondary);
}

.card-type {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  font-size: 13px;
  color: var(--text-secondary);
}

.card-type__line {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.dfc-badge {
  flex: none;
  padding: 1px 6px;
  border-radius: var(--radius-sm);
  background: var(--surface-active);
  color: var(--accent);
  font-size: 11px;
  font-weight: 800;
}

// ─── table ───

.results-table {
  overflow-x: auto;
  background: var(--surface);
  border-radius: var(--radius-lg);
}

.results-table__inner {
  min-width: 680px;
}

.results-table__row {
  display: grid;
  grid-template-columns: 38px minmax(0, 1fr) 120px 110px 100px;
  gap: 12px;
  align-items: center;
  padding: 10px 20px;
  border-top: 1px solid var(--divider);
}

.results-table__head {
  padding-top: 14px;
  padding-bottom: 14px;
  border-top: 0;
  font-size: 12px;
  font-weight: 800;
  color: var(--text-secondary);
  text-transform: uppercase;
  letter-spacing: 0.8px;
}

.results-table__card {
  color: var(--text);
  text-decoration: none;
  transition: background-color 0.12s;

  &:last-child {
    border-radius: 0 0 var(--radius-lg) var(--radius-lg);
  }

  &:hover,
  &:focus-visible {
    color: var(--text);
    background: var(--surface-hover);
  }

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: -2px;
  }
}

.results-table__name {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
  font-size: 15px;
}

.results-table__rarity {
  font-size: 14px;
  color: var(--text-secondary);
}

.results-table__price {
  text-align: right;
  font-size: 15px;
  font-weight: 800;
}

// ─── list ───

.results-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.results-list__card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px;
  border-radius: 16px;
  background: var(--surface);
  color: var(--text);
  text-decoration: none;

  &:hover,
  &:focus-visible {
    color: var(--text);
    background: var(--surface-hover);
  }

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: 2px;
  }
}

.results-list__text {
  display: flex;
  flex-direction: column;
  gap: 3px;
  flex: 1 1 auto;
  min-width: 0;
}

.results-list__card .results-list__name {
  font-size: 16px;
  font-weight: 800;
  line-height: 1.25;
}

.results-list__foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: 2px;
}

.results-list__stats {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  min-width: 0;
}

.results-list__rarity {
  font-size: 13px;
  color: var(--text-secondary);
}

.results-list__price {
  flex: none;
  font-size: 15px;
  font-weight: 800;
}
</style>

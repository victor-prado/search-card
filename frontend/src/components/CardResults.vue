<template>
  <!-- Desktop: table (card · cost · rarity · price), as in the mockup -->
  <div v-if="!compact" class="results-table">
    <div class="results-table__inner" role="table" aria-label="Cartas encontradas">
      <div class="results-table__row results-table__head" role="row">
        <span role="columnheader"><span class="sr-only">Imagem</span></span>
        <span role="columnheader">Carta</span>
        <span role="columnheader">Custo</span>
        <span role="columnheader">Raridade</span>
        <span role="columnheader" class="text-right">Preço (USD)</span>
      </div>
      <router-link
        v-for="card in cards"
        :key="card.id"
        :to="{ name: 'card', params: { id: card.id } }"
        class="results-table__row results-table__card"
        role="row"
      >
        <span role="cell"><CardThumb :image-url="card.imageUrl" :alt="card.name" /></span>
        <span role="cell" class="results-table__name">
          <CardName :name="card.name" />
          <span class="results-table__type">
            {{ card.typeLine ?? '—' }}
            <template v-if="isDoubleFaced(card.layout)">
              · <span class="dfc-badge tabular-nums">DFC</span>
            </template>
          </span>
        </span>
        <span role="cell"><ManaCost :cost="card.manaCost" /></span>
        <span role="cell" class="results-table__rarity"><RarityBadge :rarity="card.rarity" /></span>
        <span role="cell" class="results-table__price tabular-nums">{{
          formatPrice(card.priceUsd)
        }}</span>
      </router-link>
    </div>
  </div>

  <!-- Mobile: one card per row with cost and price on the right -->
  <ul v-else class="results-list" aria-label="Cartas encontradas">
    <li v-for="card in cards" :key="card.id">
      <router-link :to="{ name: 'card', params: { id: card.id } }" class="results-list__card">
        <CardThumb :image-url="card.imageUrl" :alt="card.name" :width="42" />
        <div class="results-list__text">
          <CardName :name="card.name" />
          <div class="results-list__meta">
            {{ card.typeLine ?? '—' }} · <RarityBadge :rarity="card.rarity" :size="13" />
            <template v-if="isDoubleFaced(card.layout)">
              · <span class="dfc-badge tabular-nums">DFC</span>
            </template>
          </div>
        </div>
        <div class="results-list__side">
          <ManaCost v-if="card.manaCost" :cost="card.manaCost" />
          <span class="tabular-nums results-list__price">{{ formatPriceUsd(card.priceUsd) }}</span>
        </div>
      </router-link>
    </li>
  </ul>
</template>

<script setup lang="ts">
import CardName from '@/components/CardName.vue';
import CardThumb from '@/components/CardThumb.vue';
import ManaCost from '@/components/ManaCost.vue';
import RarityBadge from '@/components/RarityBadge.vue';
import type { CardSummary } from '@/types/api';
import { formatPrice, formatPriceUsd, isDoubleFaced } from '@/utils/format';

/** Search results: a table on desktop, a card list when `compact` (mobile). Rows open the detail. */
defineProps<{ cards: CardSummary[]; compact?: boolean }>();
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

.dfc-badge {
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
  min-width: 640px;
}

.results-table__row {
  display: grid;
  grid-template-columns: 56px minmax(0, 1fr) 120px 96px 100px;
  gap: 16px;
  align-items: center;
  padding: 12px 18px;
  border-bottom: 1px solid var(--divider);
}

.results-table__head {
  font-size: 12px;
  font-weight: 800;
  color: var(--text-secondary);
  text-transform: uppercase;
  letter-spacing: 0.06em;
}

.results-table__card {
  color: var(--text);
  text-decoration: none;

  &:last-child {
    border-bottom: 0;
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
  min-width: 0;
}

.results-table__type {
  font-size: 13px;
  color: var(--text-muted);
}

.results-table__rarity {
  font-size: 14px;
  color: var(--text-secondary);
}

.results-table__price {
  text-align: right;
  font-size: 14px;
  font-weight: 700;
}

// ─── list ───

.results-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.results-list__card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px;
  border-radius: 12px;
  background: var(--surface);
  color: var(--text);
  text-decoration: none;

  &:hover,
  &:focus-visible {
    color: var(--text);
    background: var(--surface-hover);
  }
}

.results-list__text {
  flex-grow: 1;
  min-width: 0;
}

.results-list__meta {
  font-size: 12px;
  color: var(--text-muted);
}

.results-list__side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6px;
  flex: 0 0 auto;
}

.results-list__price {
  font-size: 13px;
}
</style>

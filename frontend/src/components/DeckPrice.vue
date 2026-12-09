<template>
  <section :aria-labelledby="`${uid}-title`" class="deck-price cantoneiras">
    <h2 :id="`${uid}-title`" class="deck-price__title marca">Preço estimado do deck</h2>
    <div class="deck-price__total tabular-nums">{{ headline }}</div>
    <div v-if="deck.totalBrl != null && deck.exchangeRate" class="deck-price__usd tabular-nums">
      {{ formatPriceUsd(deck.totalUsd) }} · dólar a
      {{ formatPriceBrl(deck.exchangeRate.usdBrl) }} em
      {{ formatShortDate(deck.exchangeRate.date) }}
    </div>
    <p class="deck-price__note">{{ note }}</p>
  </section>
</template>

<script setup lang="ts">
import { computed, useId } from 'vue';
import type { DeckDetail } from '@/types/api';
import { formatPriceBrl, formatPriceUsd, formatShortDate } from '@/utils/format';

/**
 * The price of a whole tournament deck (proposta 016): the sum of today's price of each card's representative
 * printing, sideboard (or commanders) included, in reais (proposal 009); in dollars only while there is no rate. An
 * estimate.
 */
const props = defineProps<{ deck: DeckDetail }>();

const uid = useId();

const headline = computed(() =>
  props.deck.totalBrl != null
    ? `≈ ${formatPriceBrl(props.deck.totalBrl)}`
    : formatPriceUsd(props.deck.totalUsd),
);

const note = computed(() => {
  const d = props.deck;
  const missing = d.cardsWithoutPrice
    ? `${d.cardsWithoutPrice} ${d.cardsWithoutPrice === 1 ? 'carta sem preço ficou' : 'cartas sem preço ficaram'} de fora`
    : null;
  return [
    'Soma dos preços de hoje nos EUA (TCGplayer, via Scryfall) da impressão representativa de cada carta, ' +
      (d.cards.some((c) => c.commander) ? 'com os comandantes' : 'com o sideboard') +
      (d.totalBrl != null ? ', convertida pelo dólar do Banco Central' : ''),
    'preço por cópia ao lado de cada carta',
    missing,
    'não é preço de venda',
  ]
    .filter(Boolean)
    .join(' · ');
});
</script>

<style scoped lang="scss">
.deck-price {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 18px 20px;
  background: var(--surface);
  border-radius: var(--radius-lg);

  @media (max-width: 599px) {
    padding: 14px 16px;
  }
}

.deck-price__title {
  margin: 0;
  font-size: 13px;
  font-weight: 800;
  color: var(--text-secondary);
}

.deck-price__total {
  font-family: 'Baloo 2', 'Nunito Sans', sans-serif;
  font-size: 33px;
  font-weight: 800;
  line-height: 1.1;

  @media (max-width: 599px) {
    font-size: 28px;
  }
}

.deck-price__usd {
  font-size: 14px;
  font-weight: 700;
  color: var(--text-secondary);
}

.deck-price__note {
  margin: 4px 0 0;
  font-size: 13px;
  line-height: 1.45;
  color: var(--text-secondary);
}
</style>

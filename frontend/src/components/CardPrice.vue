<template>
  <section :aria-labelledby="`${uid}-title`" class="price cantoneiras">
    <div class="price__current">
      <h2 :id="`${uid}-title`" class="price__title marca">Preço estimado</h2>
      <div class="price__value tabular-nums">{{ headline }}</div>
      <div v-if="inReais && exchangeRate" class="price__usd tabular-nums">
        {{ formatPriceUsd(priceUsd) }} · dólar a {{ formatPriceBrl(exchangeRate.usdBrl) }} em
        {{ formatShortDate(exchangeRate.date) }}
      </div>
    </div>
    <p class="price__note">
      <template v-if="inReais">
        Preço de hoje nos EUA (TCGplayer, via Scryfall) convertido pelo dólar do Banco Central ·
        {{ printingNote }} · não é preço de venda
      </template>
      <template v-else>
        {{ printingNote[0]!.toUpperCase() + printingNote.slice(1) }} · atualizado diariamente · não
        é preço de venda
      </template>
    </p>
    <!-- Only a link: the prices of Brazilian stores stay on LigaMagic (proposal 009) -->
    <a
      :href="ligaMagicUrl(cardName, cardLayout)"
      target="_blank"
      rel="noopener noreferrer"
      class="price__liga"
      @click="usage.track('price_link')"
    >
      Ver na LigaMagic<span aria-hidden="true" class="price__liga-arrow">↗</span
      ><span class="sr-only"> (abre em outra aba)</span>
    </a>
  </section>
</template>

<script setup lang="ts">
import { computed, useId } from 'vue';
import { usage } from '@/services/api/usage';
import type { ExchangeRate } from '@/types/api';
import { formatPriceBrl, formatPriceUsd, formatShortDate, ligaMagicUrl } from '@/utils/format';

/**
 * The price section of the detail page (mockup: "Preço estimado"): today's estimate for the
 * representative printing, or the one chosen in "Impressão" (proposal 015), with no history (proposal 010). In reais, converted from Scryfall's dollar
 * by the Banco Central's rate, with the dollar beside it (proposal 009); in dollars only while there
 * is no rate.
 */
const props = defineProps<{
  /** English name and layout, for the LigaMagic link. */
  cardName: string;
  cardLayout: string;
  priceUsd: number | null;
  priceBrl: number | null;
  exchangeRate: ExchangeRate | null;
  /** "Innistrad (ISD)" when another printing than the representative one is shown (proposal 015). */
  printing?: string | null;
}>();

const uid = useId();
const printingNote = computed(() =>
  props.printing ? `impressão de ${props.printing}` : 'impressão representativa',
);
const inReais = computed(() => props.priceBrl != null);
const headline = computed(() =>
  props.priceBrl != null ? `≈ ${formatPriceBrl(props.priceBrl)}` : formatPriceUsd(props.priceUsd),
);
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
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 10px;
  padding: 20px;
  background: var(--surface);
  border-radius: var(--radius-lg);

  @media (max-width: 599px) {
    padding: 16px;
  }
}

.price__current {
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
  margin: 0;
  font-size: 13px;
  color: var(--text-secondary);

  @media (max-width: 599px) {
    font-size: 12px;
  }
}

// A text link with a 44px touch target, like the other links of the detail
.price__liga {
  display: inline-flex;
  align-items: center;
  min-height: 44px;
  margin-top: -6px;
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
</style>

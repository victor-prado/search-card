<template>
  <section :aria-labelledby="`${uid}-title`">
    <h2 :id="`${uid}-title`" class="legal__title font-display">
      Legalidade<span class="legal__title-rest"> por formato</span>
    </h2>
    <ul class="legal__grid">
      <li v-for="row in rows" :key="row.key" class="legal__row">
        <span class="legal__format">{{ row.name }}</span>
        <span class="legal__badge" :class="`legal__badge--${row.status}`">{{ row.label }}</span>
      </li>
    </ul>
    <p class="legal__note">
      Os formatos mais jogados, no papel e no MTG Arena, como informados pelo Scryfall.
    </p>
  </section>
</template>

<script setup lang="ts">
import { computed, useId } from 'vue';
import type { Legality } from '@/types/api';
import { LEGALITY_LABELS, shownLegalities } from '@/utils/format';

/**
 * The formats most played, on paper and on MTG Arena, in the app's order — Commander leading (mockup:
 * "Legalidade por formato"). The others Scryfall reports are left out (`shownLegalities`).
 */
const props = defineProps<{ legalities: Record<string, Legality> }>();

const uid = useId();

const rows = computed(() =>
  shownLegalities(props.legalities).map(({ key, label, status }) => ({
    key,
    status,
    name: label,
    label: LEGALITY_LABELS[status] ?? status,
  })),
);
</script>

<style scoped lang="scss">
.legal__title {
  margin: 0 0 12px;
  font-size: 22px;
  font-weight: 800;
  line-height: 1.3;

  @media (max-width: 599px) {
    margin-bottom: 10px;
    font-size: 20px;
  }
}

// Phones: just "Legalidade", as in the mockup; the full name stays for screen readers
.legal__title-rest {
  @media (max-width: 599px) {
    position: absolute;
    width: 1px;
    height: 1px;
    overflow: hidden;
    clip: rect(0 0 0 0);
  }
}

.legal__grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(180px, 1fr));
  gap: 10px;
  margin: 0;
  padding: 0;
  list-style: none;

  @media (max-width: 599px) {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px;
  }
}

.legal__row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  min-width: 0;
  padding: 10px 14px;
  background: var(--surface);
  border-radius: var(--radius);

  @media (max-width: 599px) {
    gap: 6px;
    padding: 10px 12px;
  }
}

.legal__format {
  min-width: 0;
  font-size: 15px;
  font-weight: 700;
  line-height: 1.3;
  overflow-wrap: anywhere;
}

.legal__badge {
  flex: 0 0 auto;
  padding: 2px 10px;
  border-radius: var(--radius-pill);
  font-size: 12px;
  font-weight: 800;

  @media (max-width: 599px) {
    padding: 1px 8px;
    font-size: 11px;
  }

  &--legal {
    background: var(--primary);
    color: var(--on-primary);
  }

  // The mockup only shows Legal and Não legal; Restrita and Banida follow the brand's sun and error colors
  &--restricted {
    background: var(--sun-soft);
    color: var(--ink);
  }

  &--banned {
    background: var(--danger);
    color: #ffffff;
  }

  &--not_legal {
    border: 1.5px solid var(--border-strong);
    color: var(--text-secondary);
  }
}

.legal__format {
  @media (max-width: 599px) {
    font-size: 14px;
  }
}

.legal__note {
  margin: 12px 0 0;
  font-size: 13px;
  color: var(--text-secondary);

  @media (max-width: 599px) {
    font-size: 12px;
  }
}
</style>

<template>
  <section :aria-labelledby="`${uid}-title`" class="rulings cantoneiras">
    <div class="rulings__head filete-titulo">
      <h2 :id="`${uid}-title`" class="rulings__title font-display">
        Notas de regras <span class="rulings__count">· {{ rulings.length }}</span>
      </h2>
      <p class="rulings__note">{{ note }}</p>
    </div>
    <ul :id="`${uid}-list`" class="rulings__list">
      <li v-for="(ruling, i) in shown" :key="i" class="rulings__item">
        <span class="rulings__date">{{ formatFullDate(ruling.publishedAt) }}</span>
        <span lang="en" class="rulings__text"><CardText :text="ruling.comment" /></span>
      </li>
    </ul>
    <button
      v-if="hidden > 0"
      type="button"
      class="rulings__more"
      :aria-expanded="open"
      :aria-controls="`${uid}-list`"
      @click="toggle"
    >
      {{ open ? 'Ver menos' : moreRulingsLabel(hidden) }}
      <svg
        class="rulings__arrow"
        :class="{ 'rulings__arrow--open': open }"
        width="18"
        height="18"
        viewBox="0 0 24 24"
        fill="none"
        stroke="currentColor"
        stroke-width="2.6"
        stroke-linecap="round"
        stroke-linejoin="round"
        aria-hidden="true"
      >
        <path d="M6 9l6 6 6-6" />
      </svg>
    </button>
  </section>
</template>

<script setup lang="ts">
import { useQuasar } from 'quasar';
import { computed, ref, useId, watch } from 'vue';
import CardText from '@/components/CardText.vue';
import { usage } from '@/services/api/usage';
import type { CardRuling } from '@/types/api';
import { RULINGS_SHOWN, formatFullDate, moreRulingsLabel } from '@/utils/format';

/**
 * The card's Wizards rulings (proposal 007, mockup "Detalhe da carta"), in English as published: the first
 * [RULINGS_SHOWN], and "Ver mais N notas" for the rest, so a card with many does not push the page away.
 */
const props = defineProps<{ rulings: CardRuling[] }>();

const $q = useQuasar();
const uid = useId();

const open = ref(false);
// Another card: start closed again
watch(
  () => props.rulings,
  () => (open.value = false),
);

const hidden = computed(() => Math.max(props.rulings.length - RULINGS_SHOWN, 0));
const shown = computed(() => (open.value ? props.rulings : props.rulings.slice(0, RULINGS_SHOWN)));

// Phones read it under the Portuguese text, so it says why the notes are in English
const note = computed(() =>
  $q.screen.xs
    ? 'Da Wizards of the Coast. Só existem em inglês.'
    : 'Da Wizards of the Coast, em inglês',
);

function toggle() {
  open.value = !open.value;
  if (open.value) usage.track('rulings_more');
}
</script>

<style scoped lang="scss">
.rulings {
  display: flex;
  flex-direction: column;
  padding: 20px;
  background: var(--surface);
  border-radius: var(--radius-lg);

  @media (max-width: 599px) {
    padding: 16px 16px 4px;
  }
}

// Desktop: the title, and the note on the right; phones: the note under the title
.rulings__head {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: space-between;
  gap: 2px 16px;

  @media (max-width: 599px) {
    flex-direction: column;
    align-items: stretch;
  }
}

.rulings__title {
  margin: 0;
  font-size: 22px;
  font-weight: 800;
  line-height: 1.3;

  @media (max-width: 599px) {
    font-size: 20px;
  }
}

.rulings__count {
  // The mockup's green grey, as the back face of the title: ≥ 3:1, enough for text this large
  color: #7a948b;
}

.rulings__note {
  margin: 0;
  font-size: 13px;
  line-height: 1.45;
  color: var(--text-secondary);
}

.rulings__list {
  margin: 0;
  padding: 0;
  list-style: none;
}

// Desktop: the date in its own column, beside the text; phones: above it
.rulings__item {
  display: grid;
  grid-template-columns: 136px minmax(0, 1fr);
  gap: 16px;
  padding: 14px 0;
  border-top: 1px solid var(--divider);

  // The double rule of the title is right above the first one
  &:first-child {
    border-top: 0;
  }

  @media (max-width: 599px) {
    display: flex;
    flex-direction: column;
    gap: 4px;
    padding: 12px 0;
  }
}

.rulings__date {
  padding-top: 2px;
  font-size: 13px;
  font-weight: 800;
  color: var(--text-secondary);

  @media (max-width: 599px) {
    padding-top: 0;
    font-size: 12px;
  }
}

.rulings__text {
  font-size: 15px;
  line-height: 1.55;
  overflow-wrap: anywhere;
}

.rulings__more {
  align-self: flex-start;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-height: 44px;
  margin: 4px 0 0 -12px;
  padding: 0 12px;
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

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: 1px;
  }

  @media (max-width: 599px) {
    margin-bottom: 8px;
  }
}

.rulings__arrow {
  transition: transform 0.15s;

  &--open {
    transform: rotate(180deg);
  }

  @media (prefers-reduced-motion: reduce) {
    transition: none;
  }
}
</style>

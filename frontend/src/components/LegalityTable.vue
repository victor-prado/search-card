<template>
  <section :aria-labelledby="`${uid}-title`" class="legal cantoneiras">
    <div class="legal__head filete-titulo">
      <h2 :id="`${uid}-title`" class="legal__title font-display">Formatos</h2>
      <!-- Visual only: each pill also says its status in text, for screen readers -->
      <span class="legal__legend" aria-hidden="true">
        <span class="legal__key legal__key--legal"
          ><svg viewBox="0 0 24 24" width="11" height="11"><path :d="CHECK" /></svg
        ></span>
        legal
        <span class="legal__key legal__key--not_legal"
          ><svg viewBox="0 0 24 24" width="9" height="9"><path :d="CROSS" /></svg
        ></span>
        não legal
      </span>
    </div>
    <ul class="legal__pills">
      <li
        v-for="pill in pills"
        :key="pill.key"
        class="legal__pill"
        :class="`legal__pill--${pill.status}`"
      >
        <svg
          v-if="pill.status !== 'restricted'"
          class="legal__icon"
          viewBox="0 0 24 24"
          :width="pill.status === 'not_legal' ? 12 : 14"
          :height="pill.status === 'not_legal' ? 12 : 14"
          aria-hidden="true"
        >
          <path v-if="pill.status === 'legal'" :d="CHECK" />
          <path v-else-if="pill.status === 'not_legal'" :d="CROSS" />
          <template v-else>
            <circle cx="12" cy="12" r="8.5" />
            <path d="M6 18L18 6" />
          </template>
        </svg>
        {{ pill.name }}<span v-if="pill.text" class="legal__status">{{ pill.text }}</span
        ><span v-if="pill.srText" class="sr-only">{{ pill.srText }}</span>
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
import { legalityPill, shownLegalities } from '@/utils/format';

/**
 * The formats most played, on paper and on MTG Arena, as pills in the app's order — Commander leading
 * (mockup: "Formatos"). Legal is filled with ✓, not legal an outline with ✕; banned (dashed red outline)
 * and restricted say so in words. The status never rests on color alone. The others Scryfall reports are
 * left out (`shownLegalities`).
 */
const props = defineProps<{ legalities: Record<string, Legality> }>();

const uid = useId();

const CHECK = 'M5 12.5l4.5 4.5L19 7.5';
const CROSS = 'M6 6l12 12M18 6L6 18';

const pills = computed(() =>
  shownLegalities(props.legalities).map(({ key, label, status }) => ({
    key,
    status,
    name: label,
    ...legalityPill(status),
  })),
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

.legal {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 20px;
  background: var(--surface);
  border-radius: var(--radius-lg);

  @media (max-width: 599px) {
    padding: 16px;
  }
}

.legal__head {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: space-between;
  gap: 4px 16px;
}

.legal__title {
  margin: 0;
  font-size: 22px;
  font-weight: 800;
  line-height: 1.3;

  @media (max-width: 599px) {
    font-size: 20px;
  }
}

.legal__legend {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 13px;
  color: var(--text-secondary);
}

.legal__key {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;

  svg {
    fill: none;
    stroke: currentColor;
    stroke-width: 3.2;
    stroke-linecap: round;
    stroke-linejoin: round;
  }

  &--legal {
    width: 18px;
    height: 18px;
    background: var(--primary);
    color: var(--on-primary);

    @media (forced-colors: active) {
      border: 2px solid;
    }
  }

  &--not_legal {
    width: 15px;
    height: 15px;
    margin-left: 8px;
    border: 1.5px solid var(--legal-outline);
    color: var(--text-muted);
  }
}

.legal__pills {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.legal__pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 5px 12px 5px 10px;
  border: 1.5px solid transparent;
  border-radius: var(--radius-pill);
  font-size: 14px;
  font-weight: 700;
  line-height: 1.3;

  &--legal {
    background: var(--primary);
    border-color: var(--primary);
    color: var(--on-primary);

    // Windows high contrast drops the fill: a heavier border keeps legal apart from the outlines
    @media (forced-colors: active) {
      border-width: 3px;
    }
  }

  &--not_legal {
    border-color: var(--legal-outline);
    color: var(--text-muted);
  }

  // A dashed outline, not a red fill: with red-green color blindness a red fill reads like the green one
  &--banned {
    border: 2px dashed var(--legal-banned);
    color: var(--legal-banned);
  }

  &--restricted {
    padding-left: 12px;
    background: var(--sun-soft);
    border-color: var(--sun-soft);
    color: var(--ink);
  }
}

.legal__icon {
  flex: none;
  fill: none;
  stroke: currentColor;
  stroke-width: 3.2;
  stroke-linecap: round;
  stroke-linejoin: round;

  .legal__pill--banned & {
    stroke-width: 2.8;
  }
}

.legal__note {
  margin: 0;
  font-size: 13px;
  color: var(--text-secondary);

  @media (max-width: 599px) {
    font-size: 12px;
  }
}
</style>

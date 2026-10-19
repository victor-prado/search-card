<template>
  <!-- A message with the dimmed symbol (mockup "Sem resultado"): nothing found, an error, a missing page.
       The grey drop, a dash in place of the check and grey dots; decorative: the title says it all. -->
  <div class="brand-message" :role="alert ? 'alert' : 'status'">
    <img
      :src="simboloApagado"
      alt=""
      aria-hidden="true"
      :width="isPhone ? 140 : 150"
      :height="isPhone ? 140 : 150"
      class="brand-message__mark"
      draggable="false"
    />
    <component :is="`h${level}`" class="brand-message__title font-display">{{ title }}</component>
    <p v-if="text" class="brand-message__text">{{ text }}</p>
    <div v-if="actions.length" class="brand-message__actions">
      <template v-for="a in actions" :key="a.label">
        <router-link
          v-if="a.to"
          :to="a.to"
          class="brand-message__btn"
          :class="{ 'brand-message__btn--primary': a.primary }"
          >{{ a.label }}</router-link
        >
        <button
          v-else
          type="button"
          class="brand-message__btn"
          :class="{ 'brand-message__btn--primary': a.primary }"
          @click="a.onClick?.()"
        >
          {{ a.label }}
        </button>
      </template>
    </div>
  </div>
</template>

<script setup lang="ts">
import { useQuasar } from 'quasar';
import { computed } from 'vue';
import type { RouteLocationRaw } from 'vue-router';
import simboloApagado from '@/assets/marca/simbolo-apagado.svg';

export interface MessageAction {
  label: string;
  /** A link; otherwise a button that calls `onClick`. */
  to?: RouteLocationRaw;
  onClick?: () => void;
  primary?: boolean;
}

withDefaults(
  defineProps<{
    title: string;
    text?: string | undefined;
    actions?: MessageAction[];
    /** Heading level: 1 when it is the page's only content, 2 under the search screen's h1. */
    level?: 1 | 2;
    /** Errors are announced right away; "nothing found" politely. */
    alert?: boolean;
  }>(),
  { text: undefined, actions: () => [], level: 2, alert: false },
);

const $q = useQuasar();
const isPhone = computed(() => $q.screen.lt.sm);
</script>

<style scoped lang="scss">
.brand-message {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 16px;
  padding: 48px 24px;
  text-align: center;
  background: var(--surface);
  border-radius: var(--radius-xl);

  @media (max-width: 599px) {
    gap: 18px;
    padding: 40px 28px;
    background: transparent;
  }
}

.brand-message__mark {
  display: block;
  flex: none;
}

.brand-message__title {
  margin: 0;
  font-size: 29px;
  font-weight: 800;
  line-height: 1.1;

  @media (max-width: 599px) {
    font-size: 22px;
    line-height: 1.15;
  }
}

.brand-message__text {
  max-width: 480px;
  margin: 0;
  font-size: 17px;
  line-height: 1.55;
  color: var(--text-secondary);

  @media (max-width: 599px) {
    font-size: 16px;
    line-height: 1.5;
  }
}

.brand-message__actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 10px;
  margin-top: 8px;

  @media (max-width: 599px) {
    flex-direction: column;
    align-self: stretch;
    margin-top: 6px;
  }
}

.brand-message__btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-height: 48px;
  padding: 0 22px;
  background: var(--surface);
  border: 2px solid var(--border);
  border-radius: 14px;
  color: var(--accent);
  font: inherit;
  font-size: 16px;
  font-weight: 800;
  text-decoration: none;
  cursor: pointer;

  &:hover {
    background: var(--surface-hover);
  }

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: 2px;
  }
}

.brand-message__btn--primary {
  background: var(--accent);
  border-color: var(--accent);
  color: var(--on-accent);

  &:hover {
    background: var(--accent-hover);
    border-color: var(--accent-hover);
  }
}
</style>

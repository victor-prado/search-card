<template>
  <!-- Zé with something to say (mockup "Sem resultado"): nothing found, an error, a missing page -->
  <div class="ze-message" :role="alert ? 'alert' : 'status'">
    <ZeManinha :expressao="expressao" :size="isPhone ? 158 : 169" :alt="ALTS[expressao]" />
    <component :is="`h${level}`" class="ze-message__title font-display">{{ title }}</component>
    <p v-if="text" class="ze-message__text">{{ text }}</p>
    <div v-if="actions.length" class="ze-message__actions">
      <template v-for="a in actions" :key="a.label">
        <router-link
          v-if="a.to"
          :to="a.to"
          class="ze-message__btn"
          :class="{ 'ze-message__btn--primary': a.primary }"
          >{{ a.label }}</router-link
        >
        <button
          v-else
          type="button"
          class="ze-message__btn"
          :class="{ 'ze-message__btn--primary': a.primary }"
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
import ZeManinha, { type Expressao } from '@/components/ZeManinha.vue';

export interface ZeAction {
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
    actions?: ZeAction[];
    expressao?: Expressao;
    /** Heading level: 1 when it is the page's only content, 2 under the search screen's h1. */
    level?: 1 | 2;
    /** Errors are announced right away; "nothing found" politely. */
    alert?: boolean;
  }>(),
  { text: undefined, actions: () => [], expressao: 'ops', level: 2, alert: false },
);

const ALTS: Record<Expressao, string> = {
  feliz: 'Zé Maninha sorrindo',
  piscadinha: 'Zé Maninha piscando',
  pensando: 'Zé Maninha pensando',
  comemorando: 'Zé Maninha comemorando',
  ops: 'Zé Maninha com cara de ops',
};

const $q = useQuasar();
const isPhone = computed(() => $q.screen.lt.sm);
</script>

<style scoped lang="scss">
.ze-message {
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

.ze-message__title {
  margin: 0;
  font-size: 29px;
  font-weight: 700;
  line-height: 1.1;

  @media (max-width: 599px) {
    font-size: 22px;
    line-height: 1.15;
  }
}

.ze-message__text {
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

.ze-message__actions {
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

.ze-message__btn {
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

.ze-message__btn--primary {
  background: var(--accent);
  border-color: var(--accent);
  color: var(--on-accent);

  &:hover {
    background: var(--accent-hover);
    border-color: var(--accent-hover);
  }
}
</style>

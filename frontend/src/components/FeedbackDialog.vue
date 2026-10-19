<template>
  <!-- "Opine" (mockup "Opine — diálogo"): full screen on phones -->
  <q-dialog
    v-model="isOpen"
    :maximized="isPhone"
    aria-labelledby="feedback-title"
    @before-show="onOpen"
    @hide="onHide"
  >
    <div class="feedback" :class="{ 'feedback--phone': isPhone }">
      <form v-if="state !== 'sent'" class="feedback__form" novalidate @submit.prevent="send">
        <div class="feedback__head">
          <img :src="simbolo" alt="" aria-hidden="true" width="46" height="46" draggable="false" />
          <h2 id="feedback-title" class="feedback__title font-display">Conta pra gente</h2>
          <button
            v-close-popup
            type="button"
            class="feedback__close"
            aria-label="Fechar"
            :disabled="sending"
          >
            <svg
              width="20"
              height="20"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2.6"
              stroke-linecap="round"
              aria-hidden="true"
            >
              <path d="M6 6l12 12M18 6L6 18" />
            </svg>
          </button>
        </div>

        <p class="feedback__intro">
          O Mana Bem está em beta e sua opinião ajuda a decidir o que vem depois. Responda só o que
          quiser: a gente lê tudo.
        </p>

        <label class="feedback__field">
          <span class="feedback__label">Para que você usaria o Mana Bem?</span>
          <textarea
            v-model="draft.usage"
            rows="3"
            class="feedback__input feedback__input--usage"
            :maxlength="FEEDBACK_LIMITS.text"
            :readonly="sending"
            placeholder="Ex.: consultar uma carta no meio da partida, ver se ela vale no meu formato…"
          ></textarea>
          <span v-if="nearLimit(draft.usage)" class="feedback__count">
            {{ draft.usage.length }}/{{ FEEDBACK_LIMITS.text }}
          </span>
        </label>

        <label class="feedback__field">
          <span class="feedback__label">Diga o que quiser</span>
          <textarea
            v-model="draft.message"
            rows="5"
            class="feedback__input feedback__input--message"
            :maxlength="FEEDBACK_LIMITS.text"
            :readonly="sending"
            placeholder="Ideias, problemas, elogios… fique à vontade."
          ></textarea>
          <span v-if="nearLimit(draft.message)" class="feedback__count">
            {{ draft.message.length }}/{{ FEEDBACK_LIMITS.text }}
          </span>
        </label>

        <label class="feedback__field">
          <span class="feedback__label">
            Seu nome <span class="feedback__optional">(opcional)</span>
          </span>
          <input
            v-model="draft.name"
            type="text"
            autocomplete="name"
            class="feedback__input feedback__input--name"
            :maxlength="FEEDBACK_LIMITS.name"
            :readonly="sending"
            placeholder="Como quer ser chamado"
            aria-describedby="feedback-name-hint"
          />
          <span id="feedback-name-hint" class="feedback__hint">
            Se deixar, a gente pode agradecer você pelo nome na página Sobre.
          </span>
        </label>

        <p class="feedback__privacy">
          Guardamos só o que você escrever aqui, sem e-mail nem login. Mudou de ideia? Mande outro
          recado pedindo para apagar.
        </p>

        <!-- Honeypot: off screen and out of the tab order, so only bots fill it (the backend then stores nothing) -->
        <div class="feedback__trap" aria-hidden="true">
          <label>
            Deixe este campo em branco
            <input
              v-model="draft.website"
              type="text"
              name="website"
              tabindex="-1"
              autocomplete="off"
            />
          </label>
        </div>

        <!-- Not in the mockup: the dimmed symbol above the buttons, and the draft stays for another try -->
        <div v-if="error" class="feedback__error" role="alert">
          <img
            :src="simboloApagado"
            alt=""
            aria-hidden="true"
            width="44"
            height="44"
            draggable="false"
          />
          <p>{{ error }}</p>
        </div>
        <p v-else-if="slow" class="feedback__slow" role="status">
          Acordando o servidor. Pode levar até um minuto…
        </p>

        <div class="feedback__actions">
          <button v-close-popup type="button" class="feedback__btn" :disabled="sending">
            Cancelar
          </button>
          <button
            type="submit"
            class="feedback__btn feedback__btn--primary"
            :class="{ 'feedback__btn--busy': sending }"
            :disabled="!canSend || sending"
            :title="canSend ? undefined : 'Responda pelo menos uma pergunta para enviar'"
          >
            <q-spinner v-if="sending" size="18px" class="feedback__spinner" />
            {{ sending ? 'Enviando…' : error ? 'Tentar de novo' : 'Enviar' }}
          </button>
        </div>
      </form>

      <div v-else class="feedback__sent" role="status">
        <img
          :src="simboloFaiscas"
          alt=""
          aria-hidden="true"
          width="120"
          height="120"
          draggable="false"
        />
        <h2 id="feedback-title" class="feedback__sent-title font-display">{{ thanks.title }}</h2>
        <p class="feedback__sent-text">{{ thanks.text }}</p>
        <button
          ref="doneButton"
          v-close-popup
          type="button"
          class="feedback__btn feedback__btn--primary"
        >
          Voltar ao Mana Bem
        </button>
      </div>
    </div>
  </q-dialog>
</template>

<script setup lang="ts">
import { useQuasar } from 'quasar';
import { computed, nextTick, ref } from 'vue';
import simbolo from '@/assets/marca/simbolo.svg';
import simboloApagado from '@/assets/marca/simbolo-apagado.svg';
import simboloFaiscas from '@/assets/marca/simbolo-faiscas.svg';
import { useFeedbackDialog } from '@/composables/feedback-dialog';
import { feedbackApi } from '@/services/api';
import {
  FEEDBACK_LIMITS,
  canSendFeedback,
  emptyFeedback,
  feedbackError,
  feedbackPayload,
  feedbackThanks,
} from '@/utils/feedback';

/**
 * The "Opine" dialog, sent to POST /api/feedback: form → sending → thanks (by name, if
 * given). A failed send keeps what was written and offers "Tentar de novo". What was written also
 * stays when the dialog is closed without sending; it is cleared only after a successful send.
 */
const { isOpen } = useFeedbackDialog();
const $q = useQuasar();
const isPhone = computed(() => $q.screen.xs);

type State = 'form' | 'sending' | 'sent';
const state = ref<State>('form');
const draft = ref(emptyFeedback());
const error = ref<string | null>(null);
/** The free backend may be asleep: after a few seconds, say so instead of looking stuck. */
const slow = ref(false);
const thanks = ref(feedbackThanks(''));
const doneButton = ref<HTMLButtonElement | null>(null);

const sending = computed(() => state.value === 'sending');
const canSend = computed(() => canSendFeedback(draft.value));

/** The counter shows up only near the limit. */
const nearLimit = (text: string) => text.length > FEEDBACK_LIMITS.text - 200;

let slowTimer: ReturnType<typeof setTimeout> | undefined;
let request: AbortController | null = null;

function onOpen() {
  state.value = 'form';
  error.value = null;
}

function onHide() {
  request?.abort();
  clearTimeout(slowTimer);
  if (state.value !== 'sent') state.value = 'form';
  slow.value = false;
}

async function send() {
  if (!canSend.value || sending.value) return;
  state.value = 'sending';
  error.value = null;
  slow.value = false;
  slowTimer = setTimeout(() => (slow.value = true), SLOW_AFTER_MS);
  request = new AbortController();
  const signal = request.signal;
  try {
    await feedbackApi.send(feedbackPayload(draft.value), { signal });
    thanks.value = feedbackThanks(draft.value.name);
    draft.value = emptyFeedback();
    state.value = 'sent';
    await nextTick();
    doneButton.value?.focus();
  } catch (e) {
    if (signal.aborted) return;
    error.value = feedbackError(e);
    state.value = 'form';
  } finally {
    clearTimeout(slowTimer);
    slow.value = false;
  }
}

const SLOW_AFTER_MS = 4000;
</script>

<style scoped lang="scss">
.feedback {
  box-sizing: border-box;
  width: min(560px, calc(100vw - 32px));
  max-height: calc(100vh - 48px);
  overflow-y: auto;
  padding: 24px 28px 28px;
  background: var(--surface);
  color: var(--text);
  border-radius: var(--radius-xl);
  box-shadow: 0 24px 60px rgba(15, 42, 36, 0.35);
}

// Full screen on phones (mockup: below 600px), buttons side by side at the bottom
.feedback--phone {
  display: flex;
  flex-direction: column;
  width: 100vw;
  max-height: none;
  min-height: 100%;
  padding: 16px 16px 20px;
  border-radius: 0;
  box-shadow: none;

  .feedback__form {
    flex: 1;
  }

  .feedback__actions {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    margin-top: auto;
  }
}

.feedback__form {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.feedback__head {
  display: flex;
  align-items: center;
  gap: 12px;
}

.feedback__title {
  flex: 1;
  margin: 0;
  font-size: 22px;
  line-height: 1.15;
}

.feedback__close {
  flex: none;
  align-self: flex-start;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  border: 0;
  border-radius: 12px;
  background: var(--bg);
  color: var(--text);
  cursor: pointer;
}

.feedback__intro {
  margin: 0;
  font-size: 16px;
  line-height: 1.55;
  color: var(--text-secondary);
}

.feedback__field {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.feedback__label {
  font-size: 15px;
  font-weight: 800;
}

.feedback__optional {
  font-weight: 600;
  color: var(--text-secondary);
}

.feedback__input {
  box-sizing: border-box;
  width: 100%;
  padding: 12px 14px;
  border: 2px solid var(--border);
  border-radius: 14px;
  background: var(--surface);
  color: var(--text);
  font: 600 16px/1.5 var(--font-sans);

  &::placeholder {
    color: var(--text-muted);
  }

  &:focus {
    outline: none;
    border-color: var(--brand);
    box-shadow: 0 0 0 4px var(--focus-ring);
  }

  &[readonly] {
    background: var(--bg);
  }
}

textarea.feedback__input {
  resize: vertical;
}

.feedback__input--usage {
  min-height: 96px;
}

.feedback__input--message {
  min-height: 128px;
}

.feedback__input--name {
  min-height: 48px;
  padding-top: 0;
  padding-bottom: 0;
}

.feedback__hint,
.feedback__count,
.feedback__privacy {
  font-size: 13px;
  line-height: 1.45;
  color: var(--text-secondary);
}

.feedback__privacy {
  margin: -6px 0 0;
}

.feedback__count {
  align-self: flex-end;
  margin-top: -4px;
}

.feedback__trap {
  position: absolute;
  left: -10000px;
  width: 1px;
  height: 1px;
  overflow: hidden;
}

.feedback__error {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border-radius: 14px;
  background: var(--tip-bg);

  p {
    margin: 0;
    font-size: 15px;
    font-weight: 700;
    line-height: 1.45;
  }
}

.feedback__slow {
  margin: 0;
  font-size: 15px;
  line-height: 1.45;
  color: var(--text-secondary);
}

.feedback__actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 4px;
}

.feedback__btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-height: 48px;
  padding: 0 22px;
  border: 2px solid var(--border);
  border-radius: 14px;
  background: var(--surface);
  color: var(--accent);
  font: 800 16px var(--font-sans);
  cursor: pointer;

  &:disabled {
    cursor: not-allowed;
  }
}

.feedback__btn--primary {
  padding: 0 26px;
  border-color: var(--accent);
  background: var(--accent);
  color: var(--on-accent);

  &:hover:not(:disabled) {
    border-color: var(--ink);
    background: var(--ink);
  }

  &:disabled:not(.feedback__btn--busy) {
    border-color: var(--surface-active);
    background: var(--surface-active);
    color: #5c7570;
  }
}

.feedback__btn--busy {
  cursor: progress;
}

.feedback__sent {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14px;
  padding: 16px 0 4px;
  text-align: center;

  .feedback__btn {
    margin-top: 4px;
    padding: 0 28px;
  }
}

.feedback--phone .feedback__sent {
  flex: 1;
  justify-content: center;
}

.feedback__sent-title {
  margin: 0;
  font-size: 24px;
  line-height: 1.15;
}

.feedback__sent-text {
  max-width: 400px;
  margin: 0;
  font-size: 16px;
  line-height: 1.55;
  color: var(--text-secondary);
}
</style>

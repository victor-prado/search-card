<template>
  <q-page class="page-container detail">
    <a :href="backHref" class="detail__back" @click.prevent="goBack">
      <svg
        width="18"
        height="18"
        viewBox="0 0 24 24"
        fill="none"
        stroke="currentColor"
        stroke-width="2"
        stroke-linecap="round"
        stroke-linejoin="round"
        aria-hidden="true"
      >
        <path d="M15 6l-6 6 6 6" />
      </svg>
      {{ backLabel }}
    </a>

    <q-linear-progress
      :style="{ visibility: loading ? 'visible' : 'hidden' }"
      indeterminate
      color="secondary"
      class="detail__progress"
    />

    <div v-if="error" class="detail__message" role="alert">
      <p class="detail__message-title">{{ error.title }}</p>
      <p v-if="error.detail" class="text-muted">{{ error.detail }}</p>
      <button v-if="error.retry" type="button" class="outline-btn" @click="load">
        Tentar de novo
      </button>
      <router-link v-else :to="{ name: 'search' }" class="outline-btn">Buscar cartas</router-link>
    </div>

    <div v-else-if="card" class="detail__body" :class="{ 'detail--stale': loading }">
      <!-- Image column: the Scryfall image as is (no crop or overlay) and the artist credit (PRD §8) -->
      <div class="detail__media">
        <img
          v-if="image && !imageFailed"
          :key="image.url"
          class="detail__image"
          :src="image.url"
          :alt="imageAlt"
          width="488"
          height="680"
          decoding="async"
          @error="imageFailed = true"
        />
        <div v-else class="detail__image detail__image--empty">
          <span class="font-display">{{ card.name }}</span>
          <span class="text-muted">Imagem indisponível</span>
        </div>
        <button
          v-if="images.length > 1"
          type="button"
          class="outline-btn detail__flip"
          :aria-pressed="shown === 1"
          @click="flip"
        >
          <svg
            width="18"
            height="18"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2"
            stroke-linecap="round"
            stroke-linejoin="round"
            aria-hidden="true"
          >
            <path d="M3 12a9 9 0 0 1 15.5-6.2L21 8" />
            <path d="M21 3v5h-5" />
            <path d="M21 12a9 9 0 0 1-15.5 6.2L3 16" />
            <path d="M3 21v-5h5" />
          </svg>
          {{ shown === 0 ? 'Ver verso' : 'Ver frente' }}
        </button>
        <div class="detail__credits">
          <span v-if="card.artist">Ilustração: {{ card.artist }}</span>
          <span v-if="printing">Impressão representativa: {{ printing }}</span>
        </div>
      </div>

      <div class="detail__info">
        <div>
          <div class="detail__title-row">
            <h1 class="detail__title font-display">
              {{ name.front
              }}<span v-if="name.back" class="detail__title-back"> // {{ name.back }}</span>
            </h1>
            <ManaCost v-if="singleFaced && card.manaCost" :cost="card.manaCost" />
          </div>
          <div class="detail__chips">
            <span v-for="chip in chips" :key="chip" class="detail__chip tabular-nums">{{
              chip
            }}</span>
          </div>
        </div>

        <CardFaces :card="card" :highlight="images.length > 1 ? shown : undefined" />

        <PriceTrendChart :card-id="card.id" :price="card.priceUsd" :height="isPhone ? 90 : 150" />

        <LegalityTable :legalities="card.legalities" />
      </div>
    </div>
  </q-page>
</template>

<script setup lang="ts">
import { useQuasar } from 'quasar';
import { computed, onBeforeUnmount, ref, watch } from 'vue';
import { useRouter } from 'vue-router';
import CardFaces from '@/components/CardFaces.vue';
import LegalityTable from '@/components/LegalityTable.vue';
import ManaCost from '@/components/ManaCost.vue';
import PriceTrendChart from '@/components/PriceTrendChart.vue';
import { ApiError, cardApi, isCanceled } from '@/services/api';
import type { CardDetail } from '@/types/api';
import { cardImages, displayFaces } from '@/utils/card-faces';
import { layoutLabel, rarityLabel, splitCardName } from '@/utils/format';

/**
 * Card detail screen (mockup "Detalhe da carta"): the representative image with a flip button for
 * double-faced cards, every face's rules text, the price trend and the legality table.
 */
const props = defineProps<{ id: string }>();

const router = useRouter();
const $q = useQuasar();
const isPhone = computed(() => $q.screen.xs);

// ─── back link ───────────────────────────────────────────

/** Where the browser's "back" goes (vue-router keeps it in the history state). */
const previous = computed(() => {
  const back: unknown = router.options.history.state.back;
  return typeof back === 'string' ? back : null;
});
const fromSearch = computed(() => previous.value != null && !previous.value.startsWith('/cards/'));

const backHref = computed(() => router.resolve({ name: 'search' }).href);
const backLabel = computed(() => {
  if (!fromSearch.value) return 'Buscar cartas';
  return isPhone.value ? 'Busca' : 'Voltar aos resultados';
});

/** Back to the same results (query string, scroll) when we came from them; else a fresh search. */
function goBack() {
  if (fromSearch.value) router.back();
  else void router.push({ name: 'search' });
}

// ─── card ────────────────────────────────────────────────

const card = ref<CardDetail | null>(null);
const loading = ref(false);
const error = ref<{ title: string; detail?: string; retry: boolean } | null>(null);
let request: AbortController | undefined;

function describe(e: unknown) {
  if (e instanceof ApiError && e.isNotFound) {
    return {
      title: 'Carta não encontrada.',
      detail: 'O link pode estar errado, ou a carta saiu do catálogo do Scryfall.',
      retry: false,
    };
  }
  if (e instanceof ApiError && e.status === null) {
    return {
      title: 'Não foi possível falar com o servidor.',
      detail: 'Verifique sua conexão.',
      retry: true,
    };
  }
  return {
    title: 'Algo deu errado ao carregar a carta.',
    detail: 'Tente de novo em instantes.',
    retry: true,
  };
}

async function load() {
  request?.abort();
  const controller = (request = new AbortController());
  loading.value = true;
  error.value = null;
  try {
    card.value = await cardApi.getCard(props.id, { signal: controller.signal });
    shown.value = 0;
    imageFailed.value = false;
  } catch (e) {
    if (isCanceled(e)) return;
    card.value = null;
    error.value = describe(e);
  } finally {
    if (!controller.signal.aborted) loading.value = false;
  }
}

watch(() => props.id, load, { immediate: true });

const name = computed(() => splitCardName(card.value?.name ?? ''));
const singleFaced = computed(() => (card.value ? displayFaces(card.value).length === 1 : true));

/** Layout (`Transform · DFC`), mana value and color identity, as chips under the title. */
const chips = computed(() => {
  const c = card.value;
  if (!c) return [];
  const identity = c.colorIdentity.length ? c.colorIdentity.join('') : 'incolor';
  return [
    layoutLabel(c.layout),
    c.cmc != null ? `CMC ${c.cmc.toLocaleString('pt-BR')}` : null,
    `Identidade: ${identity}`,
  ].filter((chip): chip is string => chip != null);
});

/** `MH2 · Comum` — the representative printing is shown as information, not a choice. */
const printing = computed(() => {
  const c = card.value;
  if (!c?.setCode) return null;
  return c.rarity
    ? `${c.setCode.toUpperCase()} · ${rarityLabel(c.rarity)}`
    : c.setCode.toUpperCase();
});

// ─── image ───────────────────────────────────────────────

const images = computed(() => (card.value ? cardImages(card.value) : []));
/** Index of the face whose image is shown (double-faced cards flip between them). */
const shown = ref(0);
const imageFailed = ref(false);
const image = computed(() => images.value[shown.value] ?? images.value[0] ?? null);

const imageAlt = computed(() => {
  const c = card.value;
  if (!c) return '';
  const faces = displayFaces(c);
  return images.value.length > 1 ? (faces[shown.value]?.name ?? c.name) : c.name;
});

function flip() {
  shown.value = (shown.value + 1) % images.value.length;
  imageFailed.value = false;
}

// ─── document title ──────────────────────────────────────

const baseTitle = document.title;
watch(card, (c) => (document.title = c ? `${c.name} · ${baseTitle}` : baseTitle));

onBeforeUnmount(() => {
  request?.abort();
  document.title = baseTitle;
});
</script>

<style scoped lang="scss">
.detail {
  padding-top: 24px;
  padding-bottom: 48px;

  @media (max-width: 599px) {
    padding-top: 12px;
    padding-bottom: 24px;
  }
}

.detail__back {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  min-height: 44px;
  font-size: 14px;
  text-decoration: none;

  @media (max-width: 599px) {
    gap: 6px;
    font-size: 15px;
  }
}

.detail__progress {
  margin: 4px 0 8px;
  border-radius: 2px;
}

.detail__body {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  gap: 40px;

  @media (max-width: 599px) {
    gap: 20px;
  }
}

.detail--stale {
  opacity: 0.6;
  transition: opacity 0.15s;
}

// ─── image column ───

.detail__media {
  flex: 0 0 320px;
  display: flex;
  flex-direction: column;
  gap: 12px;

  @media (max-width: 599px) {
    flex: 1 1 100%;
    align-items: center;
    gap: 8px;
  }
}

.detail__image {
  display: block;
  width: 320px;
  height: auto;
  aspect-ratio: 488 / 680;
  // Scryfall's own rendering: the card's printed corners, nothing more
  border-radius: 4.75% / 3.5%;
  background: var(--surface-active);

  @media (max-width: 599px) {
    width: 250px;
  }
}

.detail__image--empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 24px;
  border: 1px solid var(--border);
  text-align: center;
  font-size: 13px;

  .font-display {
    font-size: 20px;
    font-weight: 700;
  }
}

.detail__flip {
  @media (max-width: 599px) {
    width: 250px;
  }
}

.detail__credits {
  display: flex;
  flex-direction: column;
  gap: 2px;
  font-size: 13px;
  color: var(--text-muted);

  @media (max-width: 599px) {
    flex-flow: row wrap;
    justify-content: center;
    gap: 0 12px;
    font-size: 12px;
    text-align: center;
  }
}

// ─── info column ───

.detail__info {
  flex: 1 1 520px;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 28px;

  @media (max-width: 599px) {
    gap: 20px;
  }
}

.detail__title-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
}

.detail__title {
  margin: 0;
  font-size: 40px;
  font-weight: 700;
  line-height: 1.1;
  letter-spacing: -0.015em;
  overflow-wrap: anywhere;

  @media (max-width: 599px) {
    font-size: 30px;
    letter-spacing: 0;
  }
}

.detail__title-back {
  color: var(--text-muted);
}

.detail__chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 10px;
}

.detail__chip {
  padding: 3px 8px;
  border-radius: var(--radius-pill);
  background: var(--surface-active);
  color: var(--text);
  font-size: 13px;
  font-weight: 700;
}

// ─── messages ───

.detail__message {
  max-width: 560px;
  margin: 24px auto 0;
  padding: 32px 24px;
  text-align: center;
  background: var(--surface);
  border-radius: var(--radius-lg);

  p {
    margin: 0 0 8px;
  }

  .outline-btn {
    margin-top: 8px;
  }
}

.detail__message-title {
  font-weight: 600;
}

.outline-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-height: 48px;
  padding: 0 18px;
  border-radius: 12px;
  background: var(--surface);
  border: 2px solid var(--border);
  color: var(--text);
  font: inherit;
  font-size: 15px;
  font-weight: 700;
  text-decoration: none;
  cursor: pointer;

  &:hover {
    background: var(--surface-hover);
    color: var(--text);
  }
}
</style>

<template>
  <q-page class="page-container detail">
    <a v-if="!isPhone" :href="backHref" class="detail__back" @click.prevent="goBack">
      <svg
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
        <path d="M15 5l-7 7 7 7" />
      </svg>
      {{ backLabel }}
    </a>

    <q-linear-progress
      :style="{ visibility: loading ? 'visible' : 'hidden' }"
      indeterminate
      color="secondary"
      class="detail__progress"
    />

    <ZeMessage
      v-if="error"
      alert
      :level="1"
      class="detail__message"
      :title="error.title"
      :text="error.detail"
      :actions="
        error.retry
          ? [{ label: 'Tentar de novo', primary: true, onClick: load }]
          : [{ label: 'Buscar cartas', primary: true, to: { name: 'search' } }]
      "
    />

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
          class="detail__flip"
          :aria-pressed="shown === 1"
          @click="flip"
        >
          <svg
            width="18"
            height="18"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2.4"
            stroke-linecap="round"
            stroke-linejoin="round"
            aria-hidden="true"
          >
            <path d="M4 12a8 8 0 0 1 14-5.3L20 9" />
            <path d="M20 4v5h-5" />
            <path d="M20 12a8 8 0 0 1-14 5.3L4 15" />
            <path d="M4 20v-5h5" />
          </svg>
          {{ shown === 0 ? 'Ver verso' : 'Ver frente' }}
        </button>
        <div class="detail__credits">
          <span v-if="card.artist" class="detail__artist">Ilustração: {{ card.artist }}</span>
          <span v-if="card.setCode" class="detail__printing">
            <!-- Phones: one line, "Ilustração: … · SET · ◆ Comum" (the label stays for screen readers) -->
            <span class="detail__printing-label">Impressão representativa: </span
            >{{ card.setCode.toUpperCase() }}
            <template v-if="card.rarity"
              >· <RarityBadge :rarity="card.rarity" :size="13"
            /></template>
          </span>
        </div>
        <!-- Zé's tip: the second face is one tap away -->
        <aside v-if="images.length > 1" class="detail__tip" aria-label="Dica do Zé">
          <svg width="34" height="38" viewBox="0 0 100 112" aria-hidden="true">
            <path
              d="M50 4 C44 16 14 46 14 70 C14 92 30 108 50 108 C70 108 86 92 86 70 C86 46 56 16 50 4 Z"
              fill="#7B5CFF"
            />
            <circle cx="39" cy="72" r="6" fill="#24164A" />
            <path
              d="M55 72 Q61 66 67 72"
              stroke="#24164A"
              stroke-width="5.5"
              stroke-linecap="round"
              fill="none"
            />
            <path
              d="M42 84 Q50 93 58 84"
              stroke="#24164A"
              stroke-width="5.5"
              stroke-linecap="round"
              fill="none"
            />
          </svg>
          <p>
            <strong>Dica do Zé:</strong> esta carta tem duas faces. Use “{{
              shown === 0 ? 'Ver verso' : 'Ver frente'
            }}” para ver a outra.
          </p>
        </aside>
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
          <div v-if="singleFaced && card.typeLine" class="detail__type">{{ card.typeLine }}</div>
          <div class="detail__chips">
            <span v-for="chip in chips" :key="chip" class="detail__chip tabular-nums">{{
              chip
            }}</span>
            <span class="detail__chip">
              Identidade:
              <template v-if="identity.length">
                <i
                  v-for="c in identity"
                  :key="c"
                  class="ms ms-cost ms-shadow detail__identity"
                  :class="manaIcon(c)"
                  aria-hidden="true"
                ></i>
                <span class="sr-only">{{ colorList(identity).toLowerCase() }}</span>
              </template>
              <template v-else>incolor</template>
            </span>
          </div>
        </div>

        <CardFaces :card="card" :highlight="images.length > 1 ? shown : undefined" />

        <PriceTrendChart :card-id="card.id" :price="card.priceUsd" :height="isPhone ? 110 : 160" />

        <LegalityTable :legalities="card.legalities" />
      </div>
    </div>
  </q-page>
</template>

<script setup lang="ts">
import { useQuasar } from 'quasar';
import { computed, onBeforeUnmount, ref, watch } from 'vue';
import CardFaces from '@/components/CardFaces.vue';
import LegalityTable from '@/components/LegalityTable.vue';
import ManaCost from '@/components/ManaCost.vue';
import PriceTrendChart from '@/components/PriceTrendChart.vue';
import RarityBadge from '@/components/RarityBadge.vue';
import ZeMessage from '@/components/ZeMessage.vue';
import { ApiError, cardApi, isCanceled } from '@/services/api';
import { useBackToSearch } from '@/composables/back-to-search';
import type { CardDetail } from '@/types/api';
import { cardImages, displayFaces } from '@/utils/card-faces';
import { colorList, layoutLabel, splitCardName } from '@/utils/format';
import { manaIcon } from '@/utils/mana';

/**
 * Card detail screen (mockup "Detalhe da carta"): the representative image with a flip button for
 * double-faced cards, every face's rules text, the price trend and the legality table.
 */
const props = defineProps<{ id: string }>();

const $q = useQuasar();
const isPhone = computed(() => $q.screen.xs);

// ─── back link (in the header on phones) ─────────────────

const { fromSearch, href: backHref, goBack } = useBackToSearch();
const backLabel = computed(() => (fromSearch.value ? 'Voltar aos resultados' : 'Buscar cartas'));

// ─── card ────────────────────────────────────────────────

const card = ref<CardDetail | null>(null);
const loading = ref(false);
const error = ref<{ title: string; detail?: string; retry: boolean } | null>(null);
let request: AbortController | undefined;

function describe(e: unknown) {
  if (e instanceof ApiError && e.isNotFound) {
    return {
      title: 'Ops, o Zé não achou essa carta',
      detail: 'O link pode estar errado, ou a carta saiu do catálogo do Scryfall.',
      retry: false,
    };
  }
  if (e instanceof ApiError && e.status === null) {
    return {
      title: 'Ops, o Zé não conseguiu falar com o servidor',
      detail: 'Verifique sua conexão e tente de novo.',
      retry: true,
    };
  }
  return {
    title: 'Ops, algo deu errado ao abrir a carta',
    detail: 'Não é com você: tente de novo em instantes.',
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

/** Layout (`Transform · DFC`) and mana value as chips under the title; identity follows them. */
const chips = computed(() => {
  const c = card.value;
  if (!c) return [];
  return [
    layoutLabel(c.layout),
    c.cmc != null ? `CMC ${c.cmc.toLocaleString('pt-BR')}` : null,
  ].filter((chip): chip is string => chip != null);
});

/** Color identity with the official mana symbols, in WUBRG order. */
const identity = computed(() =>
  (['W', 'U', 'B', 'R', 'G'] as const).filter((c) => card.value?.colorIdentity.includes(c)),
);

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
.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip: rect(0 0 0 0);
}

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
  gap: 6px;
  min-height: 44px;
  font-size: 15px;
  font-weight: 700;
  text-decoration: none;
}

.detail__progress {
  margin: 4px 0 8px;
  border-radius: 2px;
}

.detail__body {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  gap: 32px;

  @media (max-width: 599px) {
    gap: 16px;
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
  // A shadow around the card, as in the mockup; the image itself stays untouched (PRD §8)
  filter: drop-shadow(0 10px 20px rgba(36, 22, 74, 0.25));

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
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-height: 48px;
  background: var(--surface);
  border: 2px solid var(--brand);
  border-radius: 14px;
  color: var(--accent);
  font: inherit;
  font-size: 15px;
  font-weight: 800;
  cursor: pointer;

  &:hover {
    background: var(--surface-hover);
  }

  &:focus-visible {
    outline: none;
    box-shadow: 0 0 0 4px var(--focus-ring);
  }

  @media (max-width: 599px) {
    width: 250px;
  }
}

.detail__credits {
  display: flex;
  flex-direction: column;
  font-size: 13px;
  line-height: 1.6;
  color: var(--text-secondary);

  // Phones: one centered line, "Ilustração: … · SET · ◆ Comum"
  @media (max-width: 599px) {
    flex-flow: row wrap;
    justify-content: center;
    text-align: center;

    .detail__artist + .detail__printing::before {
      content: '\00a0·\00a0';
    }

    .detail__printing-label {
      position: absolute;
      width: 1px;
      height: 1px;
      overflow: hidden;
      clip: rect(0 0 0 0);
    }
  }
}

.detail__tip {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  margin-top: 8px;
  padding: 14px 16px;
  background: var(--tip-bg);
  border-radius: 16px;

  svg {
    flex: none;
  }

  p {
    margin: 0;
    font-size: 14px;
    line-height: 1.45;
  }

  @media (max-width: 599px) {
    align-self: stretch;
    margin-top: 0;
  }
}

// ─── info column ───

.detail__info {
  flex: 999 1 560px;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 20px;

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
  font-size: 44px;
  font-weight: 700;
  line-height: 1.05;
  letter-spacing: -0.5px;
  overflow-wrap: anywhere;

  @media (max-width: 599px) {
    font-size: 32px;
    line-height: 1.1;
    letter-spacing: 0;
  }
}

.detail__title-back {
  // The mockup's lilac grey: ≥ 3:1 on the background, enough for text this large
  color: #8a80a3;
}

.detail__type {
  margin-top: 2px;
  font-size: 15px;
  font-weight: 600;
  color: var(--text-secondary);
}

.detail__chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 10px;
}

.detail__chip {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 3px 10px;
  border-radius: 8px;
  background: var(--surface-active);
  color: var(--text);
  font-size: 13px;
  font-weight: 800;
}

.detail__identity {
  font-size: 13px;
}

// ─── messages ───

.detail__message {
  max-width: 720px;
  margin: 8px auto 0;
}
</style>

<template>
  <q-page class="page-container detail">
    <a :href="backHref" class="detail__back" @click.prevent="goBack">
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

    <BrandMessage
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
          <span class="font-display">{{ shownCard!.name }}</span>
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
          <span v-if="shownCard!.artist" class="detail__artist"
            >Ilustração: {{ shownCard!.artist }}</span
          >
          <!-- The Portuguese printing's image: which printing it is (its rarity is not stored). The label
               stays visible on phones: without it the line would not say it is another printing -->
          <span v-if="translatedPrinting" class="detail__printing detail__printing--translated"
            >Impressão em português: {{ translatedPrinting }}</span
          >
          <span v-else-if="card.setCode" class="detail__printing">
            <!-- Phones: one line, "Ilustração: … · SET" (the label stays for screen readers) -->
            <span class="detail__printing-label">Impressão representativa: </span
            >{{ card.setCode.toUpperCase() }}
          </span>
        </div>
        <!-- The tip: the second face is one tap away -->
        <aside v-if="images.length > 1" class="detail__tip cantoneiras" aria-label="Dica">
          <img :src="gota" alt="" aria-hidden="true" width="34" height="35" draggable="false" />
          <p>
            <strong>Dica:</strong> esta carta tem duas faces. Use “{{
              shown === 0 ? 'Ver verso' : 'Ver frente'
            }}” para ver a outra.
          </p>
        </aside>
      </div>

      <!-- From 1100px (proposal 015): two columns of their own, the text (title, faces, rulings) and a rail
           (formats, price). Narrower, both give way (display: contents) and the order is the one of
           before: faces, formats, rulings, price -->
      <div class="detail__info">
        <div class="detail__text">
          <div class="detail__head">
            <div class="detail__title-row">
              <h1 class="detail__title font-display">
                {{ name.front
                }}<span v-if="name.back" class="detail__title-back"> // {{ name.back }}</span>
              </h1>
              <ManaCost v-if="singleFaced && card.manaCost" :cost="card.manaCost" />
            </div>
            <div v-if="singleFaced && shownCard!.typeLine" class="detail__type">
              {{ shownCard!.typeLine }}
            </div>
            <!-- The card's facts as one line of text, not chips that look like buttons (proposal 015) -->
            <ul class="detail__facts" aria-label="Dados da carta">
              <li v-for="fact in facts" :key="fact" class="tabular-nums">{{ fact }}</li>
              <li class="detail__fact-identity">
                <template v-if="identity.length">
                  Identidade
                  <i
                    v-for="c in identity"
                    :key="c"
                    class="ms ms-cost ms-shadow detail__identity"
                    :class="manaIcon(c)"
                    aria-hidden="true"
                  ></i>
                  <span class="sr-only">{{ colorList(identity).toLowerCase() }}</span>
                </template>
                <template v-else>Identidade incolor</template>
              </li>
              <!-- The representative printing's rarity -->
              <li v-if="card.rarity"><RarityBadge :rarity="card.rarity" :size="13" /></li>
            </ul>

            <!-- English (Oracle) or the official Portuguese printing (PRD §3.5) -->
            <div v-if="translation" class="detail__language">
              <div role="group" aria-label="Idioma do texto" class="detail__languages">
                <button
                  v-for="l in LANGUAGES"
                  :key="l.value"
                  type="button"
                  class="detail__language-option"
                  :aria-pressed="language === l.value"
                  @click="setLanguage(l.value)"
                >
                  {{ l.label }}
                </button>
              </div>
              <p class="detail__language-note">{{ languageNote }}</p>
            </div>
            <p v-else class="detail__language-note detail__language-note--alone">
              Esta carta não foi impressa em português. O texto aparece em inglês, como no Oracle.
            </p>
          </div>

          <CardFaces
            class="detail__faces"
            :card="shownCard!"
            :highlight="images.length > 1 ? shown : undefined"
          />
          <CardRulings v-if="rulings.length" class="detail__rulings" :rulings="rulings" />
        </div>

        <div class="detail__rail">
          <LegalityTable class="detail__formats" :legalities="card.legalities" />
          <CardPrice
            class="detail__price"
            :card-name="card.name"
            :card-layout="card.layout"
            :price-usd="card.priceUsd"
            :price-brl="card.priceBrl"
            :exchange-rate="card.exchangeRate"
          />
        </div>
      </div>
    </div>

    <!-- The end of the booklet (proposal 014): where cordel booklets print "fim" -->
    <CardVignette v-if="card && !error" />
  </q-page>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue';
import gota from '@/assets/marca/gota-gravada.svg';
import CardFaces from '@/components/CardFaces.vue';
import CardPrice from '@/components/CardPrice.vue';
import CardRulings from '@/components/CardRulings.vue';
import CardVignette from '@/components/CardVignette.vue';
import LegalityTable from '@/components/LegalityTable.vue';
import ManaCost from '@/components/ManaCost.vue';
import RarityBadge from '@/components/RarityBadge.vue';
import BrandMessage from '@/components/BrandMessage.vue';
import { ApiError, cardApi, isCanceled } from '@/services/api';
import { useBackToSearch } from '@/composables/back-to-search';
import { type CardLanguage, useCardLanguage } from '@/composables/card-language';
import type { CardDetail } from '@/types/api';
import {
  cardImages,
  displayFaces,
  hasTranslatedText,
  inLanguage,
  usesTranslatedImage,
} from '@/utils/card-faces';
import { colorList, layoutLabel, splitCardName } from '@/utils/format';
import { manaIcon } from '@/utils/mana';

/**
 * Card detail screen (mockup "Detalhe da carta"): the representative image with a flip button for
 * double-faced cards, every face's rules text, the formats (legality), the Wizards rulings and today's estimated price.
 */
const props = defineProps<{ id: string }>();

// ─── back link ───────────────────────────────────────────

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
      title: 'Carta não encontrada',
      detail: 'O link pode estar errado, ou a carta saiu do catálogo do Scryfall.',
      retry: false,
    };
  }
  if (e instanceof ApiError && e.status === null) {
    return {
      title: 'Não foi possível falar com o servidor',
      detail: 'Verifique sua conexão e tente de novo.',
      retry: true,
    };
  }
  return {
    title: 'Algo deu errado ao abrir a carta',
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

// ─── language: English (Oracle) or the official Portuguese printing ───

const LANGUAGES: Array<{ value: CardLanguage; label: string }> = [
  { value: 'en', label: 'Inglês' },
  { value: 'pt', label: 'Português' },
];

const { language, setLanguage } = useCardLanguage();
const translation = computed(() => card.value?.translations.pt ?? null);
/** In Portuguese: the card as printed, field by field (cost, stats, legality and price stay). */
const inPortuguese = computed(() => language.value === 'pt' && translation.value != null);
const shownCard = computed(() =>
  card.value && inPortuguese.value ? inLanguage(card.value, 'pt') : card.value,
);

const languageNote = computed(() => {
  if (!inPortuguese.value) return 'Texto Oracle, com as erratas atuais';
  return hasTranslatedText(card.value!, 'pt')
    ? 'Texto impresso em português: pode não ter as erratas atuais. As regras valem pelo texto Oracle, em inglês.'
    : 'A impressão em português só traz o nome; o texto aparece em inglês, como no Oracle.';
});

/** "CLB · 2022" when the Portuguese printing's image is shown. */
const translatedPrinting = computed(() => {
  const t = translation.value;
  if (!inPortuguese.value || !t || !usesTranslatedImage(card.value!, 'pt')) return null;
  return [t.setCode?.toUpperCase(), t.releasedAt?.slice(0, 4)].filter(Boolean).join(' · ') || null;
});

const name = computed(() => splitCardName(shownCard.value?.name ?? ''));
const singleFaced = computed(() => (card.value ? displayFaces(card.value).length === 1 : true));

/** Layout (`Transform · duas faces`) and mana value, the line under the title; identity and rarity follow. */
const facts = computed(() => {
  const c = card.value;
  if (!c) return [];
  return [
    layoutLabel(c.layout),
    c.cmc != null ? `Valor de mana ${c.cmc.toLocaleString('pt-BR')}` : null,
  ].filter((fact): fact is string => fact != null);
});

/** The Wizards rulings; an older API without the field counts as none. */
const rulings = computed(() => card.value?.rulings ?? []);

/** Color identity with the official mana symbols, in WUBRG order. */
const identity = computed(() =>
  (['W', 'U', 'B', 'R', 'G'] as const).filter((c) => card.value?.colorIdentity.includes(c)),
);

// ─── image ───────────────────────────────────────────────

const images = computed(() => (shownCard.value ? cardImages(shownCard.value) : []));
/** Index of the face whose image is shown (double-faced cards flip between them). */
const shown = ref(0);
const imageFailed = ref(false);
const image = computed(() => images.value[shown.value] ?? images.value[0] ?? null);

// Another language may bring another image: try it afresh
watch(inPortuguese, () => (imageFailed.value = false));

const imageAlt = computed(() => {
  const c = shownCard.value;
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

  @media (min-width: $detail-columns) {
    flex-basis: 280px;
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
  filter: drop-shadow(0 10px 20px rgba(15, 42, 36, 0.25));

  @media (max-width: 599px) {
    width: 250px;
  }

  @media (min-width: $detail-columns) {
    width: 280px;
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
    font-size: 18px;
    font-weight: 800;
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

  // Phones: one centered line, "Ilustração: … · SET · ◆ Comum". The Portuguese printing's label is
  // too long for it: it goes on its own line, without the dot, instead of wrapping with the dot first
  @media (max-width: 599px) {
    flex-flow: row wrap;
    justify-content: center;
    text-align: center;

    .detail__artist:has(+ .detail__printing:not(.detail__printing--translated))::after {
      content: '\00a0·\00a0';
    }

    .detail__printing--translated {
      flex-basis: 100%;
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
  --cantoneira: var(--filete-tip);
  --cantoneira-raio: 11px;

  img {
    display: block;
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

  // Three columns: the text and the rail side by side, each a column of its own
  @media (min-width: $detail-columns) {
    flex-direction: row;
    align-items: flex-start;
    gap: 32px;
  }
}

// Narrower than three columns, both boxes give way and their children join the info column
.detail__text,
.detail__rail {
  display: contents;
}

.detail__head {
  order: 1;
}

.detail__faces {
  order: 2;
}

.detail__formats {
  order: 3;
}

.detail__rulings {
  order: 4;
}

.detail__price {
  order: 5;
}

@media (min-width: $detail-columns) {
  .detail__text {
    flex: 1 1 0;
    min-width: 0;
    display: flex;
    flex-direction: column;
    gap: 20px;
  }

  .detail__rail {
    flex: 0 0 260px;
    display: flex;
    flex-direction: column;
    gap: 16px;
  }
}

.detail__title-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;

  // A single-faced card's cost right after its name, not at the other end of the row
  @media (min-width: $detail-columns) {
    justify-content: flex-start;
  }
}

.detail__title {
  margin: 0;
  font-size: 38px;
  font-weight: 800;
  line-height: 1.05;
  overflow-wrap: anywhere;

  @media (max-width: 599px) {
    font-size: 28px;
    line-height: 1.1;
  }

  @media (min-width: $detail-columns) {
    font-size: 36px;
    line-height: 1.1;
  }
}

.detail__title-back {
  // The mockup's green grey: ≥ 3:1 on the background, enough for text this large
  color: #7a948b;
}

.detail__type {
  margin-top: 2px;
  font-size: 15px;
  font-weight: 600;
  color: var(--text-secondary);
}

.detail__facts {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 2px 8px;
  margin: 8px 0 0;
  padding: 0;
  list-style: none;
  font-size: 14px;
  font-weight: 700;
  color: var(--text-secondary);

  li {
    display: inline-flex;
    align-items: center;
    gap: 4px;
  }

  // The separator is drawn, not read: the list already says where each fact ends. At the end of the
  // fact before it, so a wrapped line never starts with the dot
  li:not(:last-child)::after {
    content: '·' / '';
    margin-left: 4px;
  }
}

.detail__identity {
  font-size: 13px;
}

// ─── language ───

.detail__language {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 14px;
  margin-top: 14px;

  @media (max-width: 599px) {
    flex-direction: column;
    align-items: stretch;
  }
}

.detail__languages {
  display: flex;
  gap: 4px;
  padding: 4px;
  background: var(--surface-active);
  border-radius: 12px;

  @media (max-width: 599px) {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

.detail__language-option {
  position: relative;
  min-height: 40px;
  padding: 0 16px;
  border: 0;
  border-radius: 9px;
  background: transparent;
  color: var(--text-secondary);
  font: inherit;
  font-size: 14px;
  font-weight: 800;
  cursor: pointer;

  // 44 px touch target without changing the 40 px look (arquitetura §5.1)
  &::after {
    content: '';
    position: absolute;
    inset: -2px 0;
  }

  &:hover {
    color: var(--text);
  }

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: 1px;
  }

  &[aria-pressed='true'] {
    background: var(--accent);
    color: var(--on-accent);
  }
}

.detail__language-note {
  flex: 1 1 240px;
  margin: 0;
  font-size: 13px;
  line-height: 1.45;
  color: var(--text-secondary);

  // On phones the row turns into a column, where a 240px basis would become 240px of height
  @media (max-width: 599px) {
    flex-basis: auto;
  }
}

.detail__language-note--alone {
  margin-top: 14px;
}

// ─── messages ───

.detail__message {
  max-width: 720px;
  margin: 8px auto 0;
}
</style>

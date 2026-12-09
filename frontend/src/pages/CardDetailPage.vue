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
          <!-- With printings, the combobox below says which one the image is -->
          <template v-if="card.printingsCount > 0" />
          <!-- The Portuguese printing's image: which printing it is (its rarity is not stored). The label
               stays visible on phones: without it the line would not say it is another printing -->
          <span v-else-if="translatedPrinting" class="detail__printing detail__printing--translated"
            >Impressão em português: {{ translatedPrinting }}</span
          >
          <span v-else-if="card.setCode" class="detail__printing">
            <!-- Phones: one line, "Ilustração: … · SET" (the label stays for screen readers) -->
            <span class="detail__printing-label">Impressão representativa: </span
            >{{ card.setCode.toUpperCase() }}
          </span>
        </div>
        <!-- Every printing of the card (proposal 015): choosing one swaps the image, the credit and the price -->
        <PrintingSelect
          v-if="card.printingsCount > 0"
          :count="card.printingsCount"
          :title="current.title"
          :line="current.line"
          :thumb-url="image?.url ?? null"
          :printings="printings"
          :loading="printingsLoading"
          :failed="printingsFailed"
          :current-id="current.id"
          class="detail__printings"
          @open="openPrintings"
          @retry="loadPrintings"
          @select="selectPrinting"
        />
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

      <div class="detail__info">
        <div>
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
            <!-- The representative printing's rarity, as a chip beside the identity -->
            <span v-if="card.rarity" class="detail__chip">
              <RarityBadge :rarity="card.rarity" :size="13" />
            </span>
          </div>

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

        <CardFaces :card="shownCard!" :highlight="images.length > 1 ? shown : undefined" />

        <!-- Text, formats, rulings, price: one under the other, full width -->
        <LegalityTable :legalities="card.legalities" />
        <!-- Tournament decks (propostas 016 e 017): only when the card was played lately -->
        <CardTournaments
          v-if="tournaments && tournaments.formats.length"
          :tournaments="tournaments"
          :card-id="card.id"
        />
        <CardRulings v-if="rulings.length" :rulings="rulings" />

        <CardPrice
          :card-name="card.name"
          :card-layout="card.layout"
          :price-usd="shownCard!.priceUsd"
          :price-brl="shownCard!.priceBrl"
          :exchange-rate="card.exchangeRate"
          :printing="selected ? `${selected.setName} (${selected.setCode.toUpperCase()})` : null"
        />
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
import CardTournaments from '@/components/CardTournaments.vue';
import CardVignette from '@/components/CardVignette.vue';
import LegalityTable from '@/components/LegalityTable.vue';
import ManaCost from '@/components/ManaCost.vue';
import PrintingSelect from '@/components/PrintingSelect.vue';
import RarityBadge from '@/components/RarityBadge.vue';
import BrandMessage from '@/components/BrandMessage.vue';
import { ApiError, cardApi, deckApi, isCanceled } from '@/services/api';
import { usage } from '@/services/api/usage';
import { useBackToSearch } from '@/composables/back-to-search';
import { type CardLanguage, useCardLanguage } from '@/composables/card-language';
import type { CardDetail, CardPrinting, CardTournaments as Tournaments } from '@/types/api';
import {
  cardImages,
  displayFaces,
  hasTranslatedText,
  inLanguage,
  usesTranslatedImage,
} from '@/utils/card-faces';
import {
  colorList,
  formatPriceBrl,
  formatPriceUsd,
  layoutLabel,
  splitCardName,
} from '@/utils/format';
import { manaIcon } from '@/utils/mana';
import {
  findPrinting,
  printingLine,
  printingParam,
  printingPosition,
  withPrinting,
  type PrintingSort,
} from '@/utils/printings';
import { useRoute, useRouter } from 'vue-router';

/**
 * Card detail screen (mockup "Detalhe da carta"): the representative image with a flip button for
 * double-faced cards, every face's rules text, the formats (legality), the tournament decks (proposta 016), the
 * Wizards rulings and today's estimated price.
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
    printings.value = null;
    printingsFailed.value = false;
    // A link to a printing needs the list to show it
    if (route.query.impressao && card.value.printingsCount > 0) void loadPrintings();
    // After the card, not before it: the section comes below the formats
    void loadTournaments(card.value.id);
  } catch (e) {
    if (isCanceled(e)) return;
    card.value = null;
    error.value = describe(e);
  } finally {
    if (!controller.signal.aborted) loading.value = false;
  }
}

watch(() => props.id, load, { immediate: true });

// ─── tournament decks (proposta 016) ───────────────────────

/** How much the card is played in tournaments; null until it loads, or when it fails (the section just stays away). */
const tournaments = ref<Tournaments | null>(null);
let tournamentsRequest: AbortController | undefined;

async function loadTournaments(id: string) {
  tournamentsRequest?.abort();
  const controller = (tournamentsRequest = new AbortController());
  tournaments.value = null;
  try {
    const t = await deckApi.cardTournaments(id, { signal: controller.signal });
    tournaments.value = t;
    // Once per card shown, with the format it is most played in
    const top = t.formats[0]?.format;
    if (top === 'pauper' || top === 'modern' || top === 'commander')
      usage.track('tournament_section_view', { format: top });
  } catch {
    // Canceled by another card, or failed: the section is extra, the page goes on without it
  }
}

// ─── language: English (Oracle) or the official Portuguese printing ───

const LANGUAGES: Array<{ value: CardLanguage; label: string }> = [
  { value: 'en', label: 'Inglês' },
  { value: 'pt', label: 'Português' },
];

const { language, setLanguage } = useCardLanguage();
const translation = computed(() => card.value?.translations.pt ?? null);
/** In Portuguese: the card as printed, field by field (cost, stats, legality and price stay). */
const inPortuguese = computed(() => language.value === 'pt' && translation.value != null);
/** The card's text in the chosen language, before any other printing's image and price. */
const textCard = computed(() =>
  card.value && inPortuguese.value ? inLanguage(card.value, 'pt') : card.value,
);
/**
 * What the page shows: [textCard] with the chosen printing's image, artist and price (proposal 015).
 * A printing's own image wins over the Portuguese one: the image always matches the printing named.
 */
const shownCard = computed(() =>
  textCard.value && selected.value ? withPrinting(textCard.value, selected.value) : textCard.value,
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
  if (selected.value || !inPortuguese.value || !t || !usesTranslatedImage(card.value!, 'pt'))
    return null;
  return printingLine(t.setCode, t.releasedAt) || null;
});

// ─── printings (proposal 015) ────────────────────────────

const route = useRoute();
const router = useRouter();
/** Every paper printing, newest first; null until the combobox first opens (or a link names one). */
const printings = ref<CardPrinting[] | null>(null);
const printingsLoading = ref(false);
const printingsFailed = ref(false);
let printingsRequest: AbortController | undefined;

async function loadPrintings() {
  const c = card.value;
  if (!c) return;
  printingsRequest?.abort();
  const controller = (printingsRequest = new AbortController());
  printingsLoading.value = true;
  printingsFailed.value = false;
  try {
    printings.value = await cardApi.printings(c.id, { signal: controller.signal });
  } catch (e) {
    if (isCanceled(e)) return;
    printingsFailed.value = true;
  } finally {
    if (!controller.signal.aborted) printingsLoading.value = false;
  }
}

function openPrintings() {
  usage.track('printings_open');
  if (printings.value == null && !printingsLoading.value) void loadPrintings();
}

/** The printing `?impressao=` names; null for the representative one (or an unknown value). */
const selected = computed(() => {
  const param = route.query.impressao;
  const found = findPrinting(printings.value ?? [], typeof param === 'string' ? param : null);
  return found && !found.representative ? found : null;
});

/** Choosing the representative printing drops the parameter; another one replaces it, so "back" still goes to the search. */
function selectPrinting(p: CardPrinting, index: number, sort: PrintingSort, ptOnly: boolean) {
  usage.track('printing_select', {
    position: printingPosition(index),
    sort,
    pt_only: ptOnly ? 'true' : 'false',
  });
  shown.value = 0;
  imageFailed.value = false;
  const impressao = p.representative ? undefined : printingParam(p);
  void router.replace({ query: { ...route.query, impressao } });
}

/** What the closed combobox says: the printing chosen, the Portuguese one shown, or the representative one. */
const current = computed(() => {
  const c = card.value!;
  const p = selected.value;
  if (p) {
    return {
      id: p.id,
      title: p.setName,
      line: [printingLine(p.setCode, p.releasedAt), priceLabel(p.priceBrl, p.priceUsd)]
        .filter(Boolean)
        .join(' · '),
    };
  }
  if (translatedPrinting.value) {
    return { id: null, title: 'Impressão em português', line: translatedPrinting.value };
  }
  const representative = printings.value?.find((r) => r.representative);
  return {
    id: representative?.id ?? null,
    title: c.setName ?? 'Impressão representativa',
    line: [printingLine(c.setCode, c.releasedAt), priceLabel(c.priceBrl, c.priceUsd)]
      .filter(Boolean)
      .join(' · '),
  };
});

function priceLabel(brl: number | null, usd: number | null): string | null {
  if (brl != null) return formatPriceBrl(brl);
  return usd != null ? formatPriceUsd(usd) : null;
}

const name = computed(() => splitCardName(shownCard.value?.name ?? ''));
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

// Another language or printing may bring another image: try it afresh
watch([inPortuguese, selected], () => (imageFailed.value = false));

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
  printingsRequest?.abort();
  tournamentsRequest?.abort();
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
  filter: drop-shadow(0 10px 20px rgba(15, 42, 36, 0.25));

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
  font-size: 38px;
  font-weight: 800;
  line-height: 1.05;
  overflow-wrap: anywhere;

  @media (max-width: 599px) {
    font-size: 28px;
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

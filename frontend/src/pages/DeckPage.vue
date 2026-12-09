<template>
  <q-page class="page-container deck">
    <a :href="backHref" class="deck__back" @click.prevent="goBack">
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
      class="deck__progress"
    />

    <BrandMessage
      v-if="error"
      alert
      :level="1"
      class="deck__message"
      :title="error.title"
      :text="error.detail"
      :actions="
        error.retry
          ? [{ label: 'Tentar de novo', primary: true, onClick: load }]
          : [{ label: 'Buscar cartas', primary: true, to: { name: 'search' } }]
      "
    />

    <template v-else-if="deck">
      <div class="deck__head" :class="{ 'deck--stale': loading }">
        <h1 class="deck__title font-display">
          {{ deck.event.name
          }}<span v-if="place" class="deck__title-place"
            ><span class="deck__title-dot"> · </span>{{ place }}</span
          >
        </h1>
        <div class="deck__chips">
          <span class="deck__chip">{{
            isCommander ? 'Commander (cEDH)' : formatLabel(deck.event.format)
          }}</span>
          <span class="deck__chip">{{ formatFullDate(deck.event.playedOn) }}</span>
          <span v-if="deck.event.players" class="deck__chip"
            >{{ deck.event.players }} jogadores</span
          >
          <span class="deck__chip tabular-nums"
            >{{ size.main }} cartas<template v-if="size.side">
              · {{ size.side }} no sideboard</template
            ></span
          >
        </div>
      </div>

      <div class="deck__columns" :class="{ 'deck--stale': loading }">
        <q-resize-observer @resize="(s) => (width = s.width)" />

        <div class="deck__lists">
          <!-- Without room beside the lists, the price comes first, under the title -->
          <DeckPrice v-if="!showPreview" :deck="deck" />
          <!-- Commander (proposta 017): the commander, or the two, with the image, before the main deck -->
          <section
            v-if="leaders.length"
            :aria-labelledby="`${uid}-leaders`"
            class="deck__card deck__card--leaders cantoneiras"
          >
            <h2 :id="`${uid}-leaders`" class="deck__card-title font-display marca">
              {{ leaders.length === 1 ? 'Comandante' : 'Comandantes' }}
              <span v-if="leaders.length > 1" class="deck__count">· {{ leaders.length }}</span>
            </h2>
            <ul class="deck__leaders">
              <li
                v-for="c2 in leaders"
                :key="c2.id"
                class="deck__leader"
                :class="{ 'deck__leader--origin': c2.id === originId }"
              >
                <img
                  v-if="c2.imageUrl"
                  :src="c2.imageUrl"
                  alt=""
                  width="488"
                  height="680"
                  loading="lazy"
                  decoding="async"
                  class="deck__leader-image"
                />
                <span class="deck__name">
                  <router-link
                    :to="{ name: 'card', params: { id: c2.id } }"
                    class="deck__link deck__leader-name"
                    @mouseenter="preview(c2)"
                    @focus="preview(c2)"
                    >{{ c2.name }}</router-link
                  >
                  <span v-if="c2.id === originId" class="sr-only">
                    (a carta de onde você veio)</span
                  >
                  <span
                    v-if="translatedName(c2.name, c2.printedName)"
                    lang="pt-BR"
                    class="deck__name-pt"
                    >{{ c2.printedName }}</span
                  >
                </span>
                <span class="deck__leader-line">
                  <ManaCost v-if="c2.manaCost" :cost="c2.manaCost" class="deck__cost" />
                  <span class="deck__price tabular-nums"
                    ><span class="sr-only">{{ currencyLabel }} </span
                    >{{ formatPrice(priceIn(c2, currency)) }}</span
                  >
                </span>
              </li>
            </ul>
          </section>
          <!-- The main deck in one card, split by kind of card (two columns when there is room) -->
          <section :aria-labelledby="`${uid}-main`" class="deck__card cantoneiras">
            <h2 :id="`${uid}-main`" class="deck__card-title font-display marca">
              Deck principal <span class="deck__count">· {{ size.main - leaderCount }}</span>
            </h2>
            <p v-if="deck.incomplete" class="deck__incomplete">
              Alguma carta desta lista não foi reconhecida e ficou de fora.
            </p>
            <div class="deck__groups" :class="{ 'deck__groups--two': twoColumnsWide }">
              <div v-for="(column, c) in columns" :key="c" class="deck__column">
                <div v-for="group in column" :key="group.key" class="deck__group">
                  <h3 class="deck__group-title">
                    {{ group.label }} <span class="deck__count">· {{ group.count }}</span>
                  </h3>
                  <ul class="deck__list">
                    <li
                      v-for="c2 in group.cards"
                      :key="c2.id"
                      class="deck__row"
                      :class="{ 'deck__row--origin': c2.id === originId }"
                    >
                      <span class="deck__qty tabular-nums">{{ c2.quantity }}</span>
                      <span class="deck__name">
                        <router-link
                          :to="{ name: 'card', params: { id: c2.id } }"
                          class="deck__link"
                          @mouseenter="preview(c2)"
                          @focus="preview(c2)"
                          >{{ c2.name }}</router-link
                        >
                        <span v-if="c2.id === originId" class="sr-only">
                          (a carta de onde você veio)</span
                        >
                        <span
                          v-if="translatedName(c2.name, c2.printedName)"
                          lang="pt-BR"
                          class="deck__name-pt"
                          >{{ c2.printedName }}</span
                        >
                      </span>
                      <ManaCost v-if="c2.manaCost" :cost="c2.manaCost" class="deck__cost" />
                      <span v-else />
                      <span class="deck__price tabular-nums"
                        ><span class="sr-only">{{ currencyLabel }} </span
                        >{{ formatPrice(priceIn(c2, currency)) }}</span
                      >
                    </li>
                  </ul>
                </div>
              </div>
            </div>
          </section>

          <section
            v-if="side"
            :aria-labelledby="`${uid}-side`"
            class="deck__card deck__card--side cantoneiras"
          >
            <h2 :id="`${uid}-side`" class="deck__card-title font-display marca">
              Sideboard <span class="deck__count">· {{ side.count }}</span>
            </h2>
            <ul class="deck__list">
              <li
                v-for="c2 in side.cards"
                :key="c2.id"
                class="deck__row"
                :class="{ 'deck__row--origin': c2.id === originId }"
              >
                <span class="deck__qty tabular-nums">{{ c2.quantity }}</span>
                <span class="deck__name">
                  <router-link
                    :to="{ name: 'card', params: { id: c2.id } }"
                    class="deck__link"
                    @mouseenter="preview(c2)"
                    @focus="preview(c2)"
                    >{{ c2.name }}</router-link
                  >
                  <span v-if="c2.id === originId" class="sr-only">
                    (a carta de onde você veio)</span
                  >
                  <span
                    v-if="translatedName(c2.name, c2.printedName)"
                    lang="pt-BR"
                    class="deck__name-pt"
                    >{{ c2.printedName }}</span
                  >
                </span>
                <ManaCost v-if="c2.manaCost" :cost="c2.manaCost" class="deck__cost" />
                <span v-else />
                <span class="deck__price tabular-nums"
                  ><span class="sr-only">{{ currencyLabel }} </span
                  >{{ formatPrice(priceIn(c2, currency)) }}</span
                >
              </li>
            </ul>
          </section>
        </div>

        <!-- Beside the lists when there is room: the card preview, the price and where the list comes from -->
        <div class="deck__aside" :class="{ 'deck__aside--sticky': showPreview }">
          <!-- The preview, as on MTGGoldfish and mtgdecks.net: decorative, the link already names the card.
               Only with room for it, so phones never load the images -->
          <div v-if="showPreview && previewCard" class="deck__preview" aria-hidden="true">
            <img
              v-if="previewCard.imageUrl"
              :key="previewCard.imageUrl"
              :src="previewCard.imageUrl"
              alt=""
              width="488"
              height="680"
              decoding="async"
              class="deck__preview-image"
            />
            <div v-else class="deck__preview-image deck__preview-image--empty">
              <span class="font-display">{{ previewCard.name }}</span>
            </div>
            <span class="deck__preview-hint">Passe o mouse num nome para ver a carta</span>
          </div>

          <DeckPrice v-if="showPreview" :deck="deck" />

          <section :aria-labelledby="`${uid}-source`" class="deck__card cantoneiras">
            <h2 :id="`${uid}-source`" class="deck__small-title marca">De onde vem esta lista</h2>
            <template v-if="fromTopDeck">
              <p class="deck__source">
                Publicada no TopDeck.gg, a plataforma de torneios usada no Commander competitivo.
                Não guardamos o nome de quem jogou.
              </p>
              <p class="deck__credit">
                Dados fornecidos por
                <a
                  href="https://topdeck.gg"
                  target="_blank"
                  rel="noopener"
                  class="deck__credit-link"
                  >TopDeck.gg</a
                >.
              </p>
            </template>
            <p v-else class="deck__source">
              Publicada no site do Magic Online, o Magic: The Gathering digital da Wizards of the
              Coast e da Daybreak Games. Não guardamos o nome de quem jogou.
            </p>
            <a :href="deck.event.url" target="_blank" rel="noopener noreferrer" class="deck__mtgo">
              {{ fromTopDeck ? 'Ver o torneio no TopDeck.gg' : 'Ver no Magic Online'
              }}<span aria-hidden="true" class="deck__mtgo-arrow">↗</span
              ><span class="sr-only"> (abre em outra aba)</span>
            </a>
          </section>
        </div>
      </div>
    </template>

    <CardVignette v-if="deck && !error" />
  </q-page>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, ref, useId, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import BrandMessage from '@/components/BrandMessage.vue';
import CardVignette from '@/components/CardVignette.vue';
import DeckPrice from '@/components/DeckPrice.vue';
import ManaCost from '@/components/ManaCost.vue';
import { ApiError, deckApi, isCanceled } from '@/services/api';
import { usage } from '@/services/api/usage';
import type { DeckCard, DeckDetail } from '@/types/api';
import {
  COMMANDER,
  commanders,
  deckPlace,
  deckSize,
  mainDeckGroups,
  sideboard,
  twoColumns,
} from '@/utils/decks';
import {
  formatFullDate,
  formatLabel,
  formatPrice,
  priceCurrency,
  priceIn,
  splitCardName,
  translatedName,
} from '@/utils/format';

/**
 * A tournament deck (proposta 016, mockup "Deck de torneio"): the event and how the deck did, the main deck in one
 * card split by kind of card, the sideboard in another, the price per copy and of the whole deck, and where the
 * list comes from. A cEDH deck from TopDeck.gg (proposta 017, mockup "Deck de cEDH") shows its commanders first,
 * with their images, has no sideboard and credits TopDeck.gg. With room beside the lists, a preview of the card under the mouse, as on MTGGoldfish and
 * mtgdecks.net; without it (phones, tablets, a narrow window), no preview: a tap opens the card.
 */
const props = defineProps<{ id: string }>();

const route = useRoute();
const router = useRouter();
const uid = useId();

// ─── deck ────────────────────────────────────────────────

const deck = ref<DeckDetail | null>(null);
const loading = ref(false);
const error = ref<{ title: string; detail?: string; retry: boolean } | null>(null);
let request: AbortController | undefined;
let counted: string | null = null;

function describe(e: unknown) {
  if (e instanceof ApiError && (e.isNotFound || e.status === 400)) {
    return {
      title: 'Deck não encontrado',
      detail:
        'O link pode estar errado, ou o torneio já saiu da lista (guardamos os últimos 6 meses do Magic Online e as últimas 4 semanas de cEDH).',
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
    title: 'Algo deu errado ao abrir o deck',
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
    deck.value = await deckApi.deck(props.id, { signal: controller.signal });
    previewId.value = null;
    if (counted !== props.id) {
      counted = props.id;
      usage.track('deck_open', { from: originId.value ? 'card' : 'direct' });
    }
  } catch (e) {
    if (isCanceled(e)) return;
    deck.value = null;
    error.value = describe(e);
  } finally {
    if (!controller.signal.aborted) loading.value = false;
  }
}

watch(() => props.id, load, { immediate: true });

const place = computed(() => (deck.value ? deckPlace(deck.value) : null));
const size = computed(() => deckSize(deck.value?.cards ?? []));
const groups = computed(() => mainDeckGroups(deck.value?.cards ?? []));
const side = computed(() => sideboard(deck.value?.cards ?? []));
const isCommander = computed(() => deck.value?.event.format === COMMANDER);
const fromTopDeck = computed(() => deck.value?.event.source === 'topdeck');
const leaders = computed(() => commanders(deck.value?.cards ?? []));
const leaderCount = computed(() => leaders.value.reduce((n, c) => n + c.quantity, 0));

// ─── layout: the preview column only fits from 944 px (600 of lists + 24 + 320) ───

const width = ref(0);
const showPreview = computed(() => width.value >= 944);
/** Two columns of kinds in the main deck card when it is wide enough for them. */
const twoColumnsWide = computed(() => width.value >= 700);
const columns = computed(() => (twoColumnsWide.value ? twoColumns(groups.value) : [groups.value]));

// ─── where the deck was opened from ───────────────────────

/** The card the deck was opened from (`?carta=`), highlighted in the list; null for a deck opened straight. */
const originId = computed(() => {
  const carta = route.query.carta;
  return typeof carta === 'string' && carta ? carta : null;
});
const originCard = computed(() => deck.value?.cards.find((c) => c.id === originId.value) ?? null);

const backLabel = computed(() => {
  if (!originId.value) return 'Buscar cartas';
  return originCard.value
    ? `Voltar para ${splitCardName(originCard.value.name).front}`
    : 'Voltar para a carta';
});
const backHref = computed(() =>
  originId.value
    ? router.resolve({ name: 'card', params: { id: originId.value } }).href
    : router.resolve({ name: 'search' }).href,
);

/** Back to the card it came from as it was, when the history has it; otherwise to it (or to a new search). */
function goBack() {
  const state = window.history.state as { back?: unknown } | null;
  if (originId.value && state?.back) router.back();
  else void router.push(backHref.value);
}

// ─── preview ─────────────────────────────────────────────

const previewId = ref<string | null>(null);
/** The card under the mouse or the focus; first the one the deck was opened from, else the first of the list. */
const previewCard = computed(
  () =>
    deck.value?.cards.find((c) => c.id === previewId.value) ??
    originCard.value ??
    deck.value?.cards.find((c) => !c.sideboard) ??
    null,
);

function preview(card: DeckCard) {
  previewId.value = card.id;
}

// ─── price ───────────────────────────────────────────────

const currency = computed(() => priceCurrency(deck.value?.cards ?? []));
const currencyLabel = computed(() => (currency.value === 'BRL' ? 'R$' : 'US$'));

// ─── document title ──────────────────────────────────────

const baseTitle = document.title;
watch(deck, (d) => {
  document.title = d
    ? `${[d.event.name, place.value].filter(Boolean).join(' · ')} · ${baseTitle}`
    : baseTitle;
});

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

.deck {
  padding-top: 24px;
  padding-bottom: 48px;

  @media (max-width: 599px) {
    padding-top: 12px;
    padding-bottom: 24px;
  }
}

.deck__back {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-height: 44px;
  font-size: 15px;
  font-weight: 700;
  text-decoration: none;
}

.deck__progress {
  margin: 4px 0 8px;
  border-radius: 2px;
}

.deck--stale {
  opacity: 0.6;
  transition: opacity 0.15s;
}

.deck__message {
  max-width: 720px;
  margin: 8px auto 0;
}

// ─── commanders (proposta 017) ───

.deck__leaders {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(140px, 160px));
  gap: 16px;
  margin: 0;
  padding: 0 0 18px;
  list-style: none;

  @media (max-width: 599px) {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    padding-bottom: 14px;
  }
}

.deck__leader {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-width: 0;
}

.deck__leader-image {
  width: 100%;
  height: auto;
  aspect-ratio: 488 / 680;
  border-radius: 4.75% / 3.5%;
  box-shadow: 0 6px 12px rgba(26, 16, 53, 0.22);
}

.deck__leader-name {
  font-size: 15px;
  font-weight: 800;
}

.deck__leader--origin {
  padding: 6px;
  margin: -6px;
  background: var(--surface-active);
  border-radius: 10px;
}

.deck__leader-line {
  display: flex;
  align-items: center;
  gap: 8px;
}

.deck__credit {
  margin: 0;
  font-size: 13px;
  color: var(--text-secondary);
}

.deck__credit-link {
  font-weight: 800;
  color: var(--accent);
  text-decoration: none;

  &:hover {
    text-decoration: underline;
  }
}

// ─── title ───

.deck__head {
  display: flex;
  flex-direction: column;
  gap: 10px;
  margin-bottom: 20px;
}

.deck__title {
  margin: 0;
  font-size: 38px;
  font-weight: 800;
  line-height: 1.05;
  overflow-wrap: anywhere;

  @media (max-width: 599px) {
    font-size: 30px;
    line-height: 1.1;
  }
}

.deck__title-place {
  // The mockup's green grey, as the back face of a card's title: ≥ 3:1, enough for text this large
  color: #7a948b;

  // Phones: the place on its own line, without the dot, instead of breaking "3º / lugar"
  @media (max-width: 599px) {
    display: block;

    .deck__title-dot {
      display: none;
    }
  }
}

.deck__chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.deck__chip {
  padding: 3px 10px;
  border-radius: 8px;
  background: var(--surface-active);
  font-size: 13px;
  font-weight: 800;
}

// ─── columns ───

.deck__columns {
  position: relative;
  display: flex;
  flex-wrap: wrap;
  align-items: stretch;
  gap: 24px;

  @media (max-width: 599px) {
    gap: 16px;
  }
}

.deck__lists {
  flex: 999 1 600px;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.deck__aside {
  flex: 1 1 320px;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 16px;

  // Beside the lists: the whole column follows the scroll, so the price never slides over the preview
  &--sticky {
    position: sticky;
    top: 16px;
    align-self: flex-start;
  }
}

.deck__card {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 18px 20px;
  background: var(--surface);
  border-radius: var(--radius-lg);

  @media (max-width: 599px) {
    padding: 14px 16px;
  }
}

.deck__card-title {
  margin: 0 0 6px;
  font-size: 20px;
  font-weight: 800;

  @media (max-width: 599px) {
    font-size: 18px;
  }
}

.deck__count {
  // Not the title's green grey: in the small subtitles it would fall under 4.5:1
  color: var(--text-muted);
}

.deck__incomplete {
  margin: 0 0 6px;
  font-size: 13px;
  color: var(--text-secondary);
}

.deck__groups {
  display: flex;
  flex-direction: column;

  &--two {
    flex-direction: row;
    gap: 32px;

    .deck__column {
      flex: 1 1 0;
      min-width: 0;
    }
  }
}

.deck__group {
  display: flex;
  flex-direction: column;
  gap: 4px;
  padding-bottom: 16px;
}

.deck__group-title {
  margin: 0;
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 1px;
  text-transform: uppercase;
  color: var(--accent);

  .deck__count {
    letter-spacing: 0;
  }
}

.deck__list {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.deck__row {
  display: grid;
  grid-template-columns: 30px minmax(0, 1fr) auto 56px;
  align-items: center;
  gap: 10px;
  min-height: 40px;
  margin: 0 -8px;
  padding: 4px 8px;
  border-radius: 10px;
  font-size: 15px;

  @media (max-width: 599px) {
    grid-template-columns: 26px minmax(0, 1fr) auto 48px;
  }

  &--origin {
    background: var(--surface-active);
  }
}

.deck__qty {
  font-weight: 800;
  text-align: right;
}

.deck__name {
  min-width: 0;
}

.deck__link {
  color: var(--text);
  font-weight: 700;
  text-decoration: none;

  &:hover,
  &:focus-visible {
    text-decoration: underline;
  }

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: 2px;
    border-radius: 2px;
  }
}

.deck__name-pt {
  display: block;
  overflow: hidden;
  font-size: 12px;
  font-weight: 600;
  color: var(--text-secondary);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.deck__cost {
  --mana-size: 13px;
}

.deck__price {
  font-size: 14px;
  font-weight: 700;
  text-align: right;
}

// ─── preview ───

.deck__preview {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
}

.deck__preview-image {
  display: block;
  width: 100%;
  max-width: 260px;
  height: auto;
  aspect-ratio: 488 / 680;
  // Scryfall's own rendering: the card's printed corners, nothing more (PRD §8)
  border-radius: 4.75% / 3.5%;
  background: var(--surface-active);
  filter: drop-shadow(0 10px 20px rgba(15, 42, 36, 0.25));

  &--empty {
    display: flex;
    align-items: center;
    justify-content: center;
    padding: 16px;
    text-align: center;
  }
}

.deck__preview-hint {
  font-size: 13px;
  color: var(--text-secondary);
}

// ─── price and source ───

.deck__small-title {
  margin: 0;
  font-size: 13px;
  font-weight: 800;
  color: var(--text-secondary);
}

.deck__source {
  margin: 4px 0 0;
  font-size: 14px;
  line-height: 1.5;
}

.deck__mtgo {
  display: inline-flex;
  align-items: center;
  min-height: 44px;
  color: var(--accent);
  font-size: 14px;
  font-weight: 800;
  text-decoration: none;

  &:hover {
    text-decoration: underline;
  }
}

.deck__mtgo-arrow {
  margin-left: 4px;
}
</style>

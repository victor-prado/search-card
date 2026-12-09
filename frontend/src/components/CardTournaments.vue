<template>
  <section :aria-labelledby="`${uid}-title`" class="tournaments cantoneiras">
    <div class="tournaments__head">
      <h2 :id="`${uid}-title`" class="tournaments__title font-display marca">Em torneios</h2>
      <p class="tournaments__note">
        Últimas 4 semanas {{ tournamentSources(tournaments.formats) }}
      </p>
    </div>

    <ul class="tournaments__formats">
      <li v-for="f in tournaments.formats" :key="f.format" class="tournaments__format">
        <strong class="tournaments__format-name">{{ formatLabel(f.format) }}</strong>
        <span class="tournaments__bar" aria-hidden="true">
          <span class="tournaments__bar-fill" :style="{ width: `${barWidth(f.share)}%` }" />
        </span>
        <span v-if="f.format === COMMANDER" class="tournaments__share">
          <strong class="tabular-nums">{{ sharePercent(f.share) }}</strong>
          dos decks de cEDH
        </span>
        <span v-else class="tournaments__share">
          <strong class="tabular-nums">{{ sharePercent(f.share) }}</strong>
          dos decks · {{ formatShareDetail(f) }}
        </span>
        <span
          v-if="f.format === COMMANDER && (f.commanding || f.commanders.length)"
          class="tournaments__commander"
        >
          <span v-if="f.commanding">
            Comandante em
            <strong class="tabular-nums">{{ sharePercent(f.commanding.share) }}</strong> dos decks ·
            melhor resultado:
            <router-link :to="deckRoute(f.commanding.best.id)" class="tournaments__link">{{
              deckResult(f.commanding.best)
            }}</router-link>
          </span>
          <span v-if="f.commanders.length">
            {{ f.commanding ? 'Nas 99 de outros, mais com' : 'Mais com' }}
            <template v-for="(pick, i) in f.commanders" :key="i">
              <span v-if="i > 0" aria-hidden="true"> · </span>
              <template v-for="(c, j) in pick.cards" :key="c.id">
                <template v-if="j > 0"> e </template>
                <router-link :to="cardRoute(c.id)" class="tournaments__link">{{
                  commanderShortName(c.name)
                }}</router-link>
              </template>
            </template>
          </span>
        </span>
      </li>
    </ul>

    <h3 class="tournaments__subtitle">Decks recentes com esta carta</h3>
    <ul class="tournaments__decks">
      <li v-for="d in tournaments.decks" :key="d.id">
        <router-link :to="deckRoute(d.id)" class="tournaments__deck">
          <span class="tournaments__deck-text">
            <span class="tournaments__deck-event">{{ d.event }}</span>
            <span class="tournaments__deck-line"
              >{{ formatShortDate(d.playedOn) }} · {{ deckResult(d) }}</span
            >
          </span>
          <span class="tournaments__deck-copies">{{ deckSide(d) }}</span>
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
            class="tournaments__deck-arrow"
          >
            <path d="M9 5l7 7-7 7" />
          </svg>
        </router-link>
      </li>
    </ul>

    <p v-if="hasCommander" class="tournaments__source">
      Listas publicadas no site do Magic Online (Pauper e Modern) e no TopDeck.gg (cEDH, torneios
      com 16 ou mais jogadores), sem o nome de quem jogou. Dados de cEDH fornecidos por
      <a href="https://topdeck.gg" target="_blank" rel="noopener" class="tournaments__link"
        >TopDeck.gg</a
      >.
    </p>
    <p v-else class="tournaments__source">
      Listas publicadas no site do Magic Online, sem o nome de quem jogou.
    </p>
  </section>
</template>

<script setup lang="ts">
import { computed, useId } from 'vue';
import type { RouteLocationRaw } from 'vue-router';
import type { CardTournaments, DeckSummary } from '@/types/api';
import {
  COMMANDER,
  commanderShortName,
  commandersLabel,
  copiesLabel,
  deckResult,
  formatShareDetail,
  sharePercent,
  tournamentSources,
} from '@/utils/decks';
import { formatLabel, formatShortDate } from '@/utils/format';

/**
 * The "Em torneios" section of the card detail (propostas 016 e 017, mockup): in how many decks of the last 4 weeks
 * of Magic Online events (Pauper, Modern) and TopDeck.gg cEDH events the card shows up, by format, and its newest
 * decks, each opening the deck page. In Commander, with which commanders it is played and, for a commander, how
 * much it leads decks. The page shows it only when the card was played.
 */
const props = defineProps<{
  tournaments: CardTournaments;
  /** The card shown, so the deck page can point back to it and highlight it. */
  cardId: string;
}>();

const uid = useId();

/** A sliver for a share that rounds to zero, so the bar never looks empty next to a number. */
const barWidth = (share: number) => Math.max(Math.round(share * 100), share > 0 ? 1 : 0);

const hasCommander = computed(() => props.tournaments.formats.some((f) => f.format === COMMANDER));

/** Right of a deck: the copies; in Commander (always one), who leads it, or `comandante` when the card does. */
function deckSide(d: DeckSummary): string {
  if (d.format !== COMMANDER || !d.commanders.length) return copiesLabel(d.copies);
  return d.commanders.some((c) => c.id === props.cardId)
    ? 'comandante'
    : `com ${commandersLabel(d.commanders)}`;
}

const cardRoute = (id: string): RouteLocationRaw => ({ name: 'card', params: { id } });

const deckRoute = (id: number): RouteLocationRaw => ({
  name: 'deck',
  params: { id: String(id) },
  query: { carta: props.cardId },
});
</script>

<style scoped lang="scss">
.tournaments {
  display: flex;
  flex-direction: column;
  padding: 20px;
  background: var(--surface);
  border-radius: var(--radius-lg);

  @media (max-width: 599px) {
    padding: 16px 16px 12px;
  }
}

.tournaments__head {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  justify-content: space-between;
  gap: 2px 16px;
  margin-bottom: 8px;

  @media (max-width: 599px) {
    flex-direction: column;
    align-items: stretch;
  }
}

.tournaments__title {
  margin: 0;
  font-size: 22px;
  font-weight: 800;
  line-height: 1.3;

  @media (max-width: 599px) {
    font-size: 20px;
  }
}

.tournaments__note,
.tournaments__source {
  margin: 0;
  font-size: 13px;
  line-height: 1.45;
  color: var(--text-secondary);
}

.tournaments__formats,
.tournaments__decks {
  margin: 0;
  padding: 0;
  list-style: none;
}

// Desktop: the format, the bar and the numbers on one line; phones: the bar under them
.tournaments__format {
  display: grid;
  grid-template-columns: 96px minmax(120px, 1fr) minmax(0, 1.4fr);
  align-items: center;
  gap: 6px 16px;
  padding: 12px 0;
  border-top: 1px solid var(--divider);
  font-size: 15px;

  @media (max-width: 599px) {
    grid-template-columns: auto minmax(0, 1fr);
    gap: 6px 8px;
    padding: 10px 0;
    font-size: 14px;

    .tournaments__bar {
      grid-row: 2;
      grid-column: 1 / -1;
    }

    .tournaments__share {
      text-align: right;
    }

    .tournaments__commander {
      grid-row: 3;
      grid-column: 1 / -1;
      font-size: 13px;
    }
  }
}

// Commander: the commanders it is played with, and how much it leads, under the bar and the numbers
.tournaments__commander {
  grid-column: 2 / -1;
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 14px;
  line-height: 1.45;
  color: var(--text-secondary);

  strong {
    color: var(--text);
  }
}

.tournaments__link {
  font-weight: 800;
  color: var(--accent);
  text-decoration: none;

  &:hover {
    text-decoration: underline;
  }

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: 2px;
    border-radius: 2px;
  }
}

.tournaments__bar {
  display: block;
  height: 10px;
  overflow: hidden;
  border-radius: 999px;
  background: var(--divider);
}

.tournaments__bar-fill {
  display: block;
  height: 100%;
  border-radius: 999px;
  background: var(--brand);

  // Windows high contrast: the bar keeps its shape (the number says it all anyway)
  @media (forced-colors: active) {
    background: CanvasText;
  }
}

.tournaments__share strong {
  font-size: 17px;

  @media (max-width: 599px) {
    font-size: 16px;
  }
}

.tournaments__subtitle {
  margin: 14px 0 2px;
  font-size: 12px;
  font-weight: 800;
  letter-spacing: 1px;
  text-transform: uppercase;
  color: var(--accent);
}

.tournaments__deck {
  display: flex;
  align-items: center;
  gap: 12px;
  min-height: 56px;
  padding: 8px 0;
  border-top: 1px solid var(--divider);
  color: var(--text);
  text-decoration: none;

  &:hover .tournaments__deck-event {
    text-decoration: underline;
  }

  &:focus-visible {
    outline: 2px solid var(--accent);
    outline-offset: 2px;
    border-radius: 4px;
  }
}

.tournaments__deck-text {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 1px;
}

.tournaments__deck-event {
  font-size: 15px;
  font-weight: 800;
}

.tournaments__deck-line,
.tournaments__deck-copies {
  font-size: 13px;
  color: var(--text-secondary);
}

.tournaments__deck-copies {
  max-width: 40%;
  font-weight: 700;
  text-align: right;
  text-wrap: balance;
}

.tournaments__deck-arrow {
  flex: none;
  color: var(--accent);
}

.tournaments__source {
  padding-top: 10px;
  border-top: 1px solid var(--divider);
}
</style>

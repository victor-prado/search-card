/**
 * The closed list of behaviour events this app may send (proposal 008), with each property and its
 * allowed values. Mirrors `usage/UsageEvents.kt` in the backend, which drops anything else, and
 * docs/uso.md — keep the three in step.
 */
export const USAGE_EVENTS = {
  // How a search ended, summed up here: opened a card (and at which position), searched again within
  // 60 s without opening one, or left
  search_outcome: {
    outcome: ['clicked', 'refined', 'abandoned'],
    position: ['1', '2-5', '6-20', 'next_page'],
    mode: ['name', 'text', 'browse'],
  },
  // How a search started: a suggestion (and its position), Enter, or the pause while typing
  search_entry: {
    via: ['suggestion', 'enter', 'debounce'],
    suggestion_position: ['1', '2-3', '4-10'],
  },
  // One per active filter of an applied search, and whether that search found anything
  filter_used: {
    filter: ['color', 'color_scope', 'type', 'cmc', 'rarity', 'format', 'sort'],
    result: ['some', 'none'],
  },
  // Once a day, with the visit
  client: {
    device: ['phone', 'tablet', 'desktop'],
    display: ['browser', 'standalone'],
  },
  api_error: {
    endpoint: ['search', 'autocomplete', 'detail', 'printings', 'tournaments', 'deck', 'feedback'],
    kind: ['network', 'timeout', '4xx', '5xx'],
  },
  // How long a search took, as the browser saw it
  search_time: { duration: ['<0.5s', '0.5-2s', '>2s'] },
  // The detail switched to Portuguese (proposal 002)
  detail_lang_pt: {},
  // "Ver na LigaMagic" opened from the detail (proposal 009)
  price_link: {},
  // "Ver mais N notas" opened in the detail's rulings (proposal 007)
  rulings_more: {},
  // The advanced filters opened: "Filtros avançados" on the home page or "Busca avançada" on the card
  // detail (proposal 012)
  advanced_filters_open: { from: ['home', 'card'] },
  // The "Impressão" combobox opened in the detail (proposal 015)
  printings_open: {},
  // Another printing chosen in it: its position in the list as shown, the order used and whether only the
  // Portuguese ones were listed
  printing_select: {
    position: ['1', '2-5', '6-20', '21+'],
    sort: ['newest', 'cheapest'],
    pt_only: ['true', 'false'],
  },
  // The "Em torneios" section showed in the detail (proposta 016), once per card, with the format the card is
  // most played in
  tournament_section_view: { format: ['pauper', 'modern', 'commander'] },
  // A tournament deck page opened: from the card detail's section, or straight (a link, a reload)
  deck_open: { from: ['card', 'direct'] },
} as const;

type Events = typeof USAGE_EVENTS;

export type UsageEventName = keyof Events;

/** One allowed value of property [P] of event [N]. */
export type UsageValue<
  N extends UsageEventName,
  P extends keyof Events[N],
> = Events[N][P] extends readonly string[] ? Events[N][P][number] : never;

/** The properties of event [N]: each optional, each limited to its allowed values. */
export type UsageProps<N extends UsageEventName> = { [P in keyof Events[N]]?: UsageValue<N, P> };

export interface UsageEvent {
  name: UsageEventName;
  props?: Record<string, string>;
}

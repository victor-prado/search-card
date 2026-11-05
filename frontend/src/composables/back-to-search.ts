import { computed } from 'vue';
import { useRouter } from 'vue-router';
import { fromQuery, type SearchState } from '@/utils/search-state';

/**
 * The detail screen's way back: to the same results (query string, scroll) when the card was opened
 * from a search, else to a fresh search. Used by the detail page and the "Sobre" page; the detail
 * header's "Busca avançada" starts from that search (`previousSearch`).
 */
export function useBackToSearch() {
  const router = useRouter();

  /** Where the browser's "back" goes (vue-router keeps it in the history state). */
  const previous = computed(() => {
    const back: unknown = router.options.history.state.back;
    return typeof back === 'string' ? back : null;
  });
  const fromSearch = computed(
    () => previous.value != null && !previous.value.startsWith('/cards/'),
  );

  /**
   * The search the card was opened from, or null (opened by a link, or from another card). Read at
   * the moment of the call, not cached: the layout that asks lives across navigations.
   */
  function previousSearch(): SearchState | null {
    const back: unknown = router.options.history.state.back;
    if (typeof back !== 'string' || back.startsWith('/cards/')) return null;
    const route = router.resolve(back);
    return route.name === 'search' ? fromQuery(route.query) : null;
  }

  const href = computed(() => router.resolve({ name: 'search' }).href);

  function goBack() {
    if (fromSearch.value) router.back();
    else void router.push({ name: 'search' });
  }

  return { fromSearch, previousSearch, href, goBack };
}

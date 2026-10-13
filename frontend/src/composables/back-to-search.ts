import { computed } from 'vue';
import { useRouter } from 'vue-router';

/**
 * The detail screen's way back: to the same results (query string, scroll) when the card was opened
 * from a search, else to a fresh search. Used by the detail page and, on phones, by the header.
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

  const href = computed(() => router.resolve({ name: 'search' }).href);

  function goBack() {
    if (fromSearch.value) router.back();
    else void router.push({ name: 'search' });
  }

  return { fromSearch, href, goBack };
}

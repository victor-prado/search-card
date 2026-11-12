import { onBeforeUnmount, ref, type Ref } from 'vue';

/**
 * The card detail in three columns (proposal 015): the same width as `$detail-columns` in
 * `css/quasar.variables.scss`, which lays the columns out. Quasar's own breakpoints (1024px…) are not it.
 */
export const DETAIL_COLUMNS = '(min-width: 1100px)';

/** Whether a media query matches now, following it while the component lives. */
export function useMediaQuery(query: string): Ref<boolean> {
  const list = typeof window !== 'undefined' && window.matchMedia ? window.matchMedia(query) : null;
  const matches = ref(list?.matches ?? false);
  const update = (e: MediaQueryListEvent) => (matches.value = e.matches);
  list?.addEventListener('change', update);
  onBeforeUnmount(() => list?.removeEventListener('change', update));
  return matches;
}

import { computed, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { usage } from '@/services/api/usage';

/** Which text the detail page shows: the English Oracle text or the official Portuguese printing (PRD §3.5). */
export type CardLanguage = 'en' | 'pt';

const STORAGE_KEY = 'mana-bem:card-language';

function stored(): CardLanguage | null {
  try {
    const value = localStorage.getItem(STORAGE_KEY);
    return value === 'pt' || value === 'en' ? value : null;
  } catch {
    return null; // private window, blocked storage…
  }
}

function store(lang: CardLanguage) {
  try {
    localStorage.setItem(STORAGE_KEY, lang);
  } catch {
    // Only a convenience: the choice still holds for this page
  }
}

/**
 * The language of the card text: `?lang=pt` in a shared link wins, then this visitor's last choice,
 * then English — the Oracle text is the reference. Choosing one remembers it and puts `?lang=pt` in the
 * URL (replacing the entry, so "back" still returns to the search).
 */
export function useCardLanguage() {
  const route = useRoute();
  const router = useRouter();
  const remembered = ref(stored());

  const language = computed<CardLanguage>(() =>
    route.query.lang === 'pt'
      ? 'pt'
      : route.query.lang === 'en'
        ? 'en'
        : (remembered.value ?? 'en'),
  );

  function setLanguage(lang: CardLanguage) {
    if (lang === 'pt' && language.value !== 'pt') usage.track('detail_lang_pt');
    remembered.value = lang;
    store(lang);
    const query = { ...route.query, lang: lang === 'pt' ? 'pt' : undefined };
    void router.replace({ query });
  }

  return { language, setLanguage };
}

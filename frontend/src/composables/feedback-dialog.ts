import { ref } from 'vue';

// One dialog for the whole app (in MainLayout), opened from the header and the "Sobre" page
const isOpen = ref(false);

/** The "Dar feedback" dialog: `isOpen` is its v-model, `open` is for the buttons that show it. */
export function useFeedbackDialog() {
  return { isOpen, open: () => (isOpen.value = true) };
}

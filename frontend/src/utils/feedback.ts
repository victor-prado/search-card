import { ApiError } from '@/services/api/http';
import type { FeedbackForm } from '@/types/api';

/** The backend's limits (FeedbackService): each answer and the name. */
export const FEEDBACK_LIMITS = { text: 2000, name: 60 } as const;

/** What the dialog holds while the person types. */
export interface FeedbackDraft {
  usage: string;
  message: string;
  name: string;
  /** Honeypot: hidden from people (see FeedbackDialog) */
  website: string;
}

export const emptyFeedback = (): FeedbackDraft => ({
  usage: '',
  message: '',
  name: '',
  website: '',
});

/** "Enviar" needs text in one of the two questions (mockup "Dar feedback"). */
export const canSendFeedback = (draft: FeedbackDraft): boolean =>
  draft.usage.trim() !== '' || draft.message.trim() !== '';

/** Trimmed, with blank fields left out. */
export function feedbackPayload(draft: FeedbackDraft): FeedbackForm {
  const form: FeedbackForm = {};
  const usage = draft.usage.trim();
  const message = draft.message.trim();
  const name = draft.name.trim().replace(/\s+/g, ' ');
  if (usage) form.usage = usage;
  if (message) form.message = message;
  if (name) form.name = name;
  if (draft.website) form.website = draft.website;
  return form;
}

/** Zé's thanks after sending, by name when there is one. */
export function feedbackThanks(name: string): { title: string; text: string } {
  const n = name.trim().replace(/\s+/g, ' ');
  return {
    title: n ? `Valeu, ${n}! O Zé recebeu seu recado` : 'Valeu! O Zé recebeu seu recado',
    text:
      'Cada ideia e cada problema relatado ajudam a deixar o Mana Bem melhor.' +
      (n ? ' Seu nome pode aparecer nos agradecimentos da página Sobre.' : ''),
  };
}

/** What Zé says when sending fails; the draft stays in the form for another try. */
export function feedbackError(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 429) {
      return 'Muitos recados seguidos daqui. Espere um pouco e tente de novo — o que você escreveu continua aqui.';
    }
    if (error.status === null) {
      return 'O Zé não conseguiu falar com o servidor. Confira a internet e tente de novo.';
    }
    if (error.status === 400) {
      return 'Algo no recado não passou. Confira se escreveu em uma das perguntas e tente de novo.';
    }
  }
  return 'Algo deu errado ao enviar. Tente de novo daqui a pouco.';
}

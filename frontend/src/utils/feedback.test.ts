import { describe, expect, it } from 'vitest';
import { ApiError } from '@/services/api/http';
import {
  canSendFeedback,
  emptyFeedback,
  feedbackError,
  feedbackPayload,
  feedbackThanks,
} from './feedback';

const draft = (fields: Partial<ReturnType<typeof emptyFeedback>>) => ({
  ...emptyFeedback(),
  ...fields,
});

describe('canSendFeedback', () => {
  it('needs text in one of the two questions; the name alone is not enough', () => {
    expect(canSendFeedback(emptyFeedback())).toBe(false);
    expect(canSendFeedback(draft({ usage: '  \n ', name: 'Ana' }))).toBe(false);
    expect(canSendFeedback(draft({ usage: 'consultar cartas' }))).toBe(true);
    expect(canSendFeedback(draft({ message: 'Muito bom' }))).toBe(true);
  });
});

describe('feedbackPayload', () => {
  it('trims and leaves blank fields out', () => {
    expect(
      feedbackPayload(draft({ usage: '  ver preços ', message: ' ', name: '  Ana   Maria ' })),
    ).toEqual({
      usage: 'ver preços',
      name: 'Ana Maria',
    });
    expect(feedbackPayload(draft({ message: 'oi' }))).toEqual({ message: 'oi' });
  });

  it('passes the honeypot along, so the backend can drop bots', () => {
    expect(feedbackPayload(draft({ message: 'oi', website: 'https://spam.example' }))).toEqual({
      message: 'oi',
      website: 'https://spam.example',
    });
  });
});

describe('feedbackThanks', () => {
  it('thanks by name when there is one, and says where the name may appear', () => {
    expect(feedbackThanks('  Ana ')).toEqual({
      title: 'Valeu, Ana! Recebemos seu recado',
      text: 'Cada ideia e cada problema relatado ajudam a deixar o Mana Bem melhor. Seu nome pode aparecer nos agradecimentos da página Sobre.',
    });
    expect(feedbackThanks(' ')).toEqual({
      title: 'Valeu! Recebemos seu recado',
      text: 'Cada ideia e cada problema relatado ajudam a deixar o Mana Bem melhor.',
    });
  });
});

describe('feedbackError', () => {
  it('explains each failure in Portuguese, without the backend English', () => {
    expect(feedbackError(new ApiError(429, { detail: 'Too many requests' }))).toMatch(
      /^Muitos recados seguidos/,
    );
    expect(feedbackError(new ApiError(null, null))).toMatch(
      /Não foi possível falar com o servidor/,
    );
    expect(
      feedbackError(new ApiError(400, { detail: 'Write something in usage or message' })),
    ).toMatch(/^Algo no recado não passou/);
    expect(feedbackError(new ApiError(500, null))).toBe(
      'Algo deu errado ao enviar. Tente de novo daqui a pouco.',
    );
    expect(feedbackError(new Error('boom'))).toBe(
      'Algo deu errado ao enviar. Tente de novo daqui a pouco.',
    );
  });
});

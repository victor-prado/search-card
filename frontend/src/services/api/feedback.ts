import type { AxiosInstance } from 'axios';
import type { RequestOptions } from './cards';
import { http } from './http';
import type { FeedbackForm } from '@/types/api';

/**
 * On Render's free plan the backend sleeps after 15 idle minutes and takes about a minute to wake
 * up: a feedback sent then must wait for it instead of failing at the usual 10 s.
 */
export const FEEDBACK_TIMEOUT_MS = 90_000;

/** Typed client for the feedback endpoints (arquitetura §4.3). Errors reject with `ApiError`. */
export function createFeedbackApi(client: AxiosInstance) {
  return {
    /** 201 on success; 400 when both answers are empty or too long; 429 after too many from one IP. */
    async send(form: FeedbackForm, options: RequestOptions = {}): Promise<void> {
      await client.post('/feedback', form, { timeout: FEEDBACK_TIMEOUT_MS, ...options });
    },

    /** Names to thank on the "Sobre" page: only those approved by hand, once each, oldest first. */
    async thanks(options: RequestOptions = {}): Promise<string[]> {
      const res = await client.get<string[]>('/thanks', options);
      return res.data;
    },
  };
}

export type FeedbackApi = ReturnType<typeof createFeedbackApi>;

export const feedbackApi = createFeedbackApi(http);

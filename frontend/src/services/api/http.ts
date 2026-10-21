import axios, { type AxiosInstance } from 'axios';
import type { ProblemDetail } from '@/types/api';
import { apiEndpoint, errorKind } from '@/utils/behavior';
import { usage } from './usage';

/**
 * A failed API call. `status` is the HTTP status, or `null` when the backend could not be reached
 * (network error, timeout). `detail` comes from the RFC 9457 body and says what to fix on a 400.
 * Canceled requests are not wrapped: check them with `isCanceled`.
 */
export class ApiError extends Error {
  constructor(
    readonly status: number | null,
    readonly problem: ProblemDetail | null,
    options?: { cause?: unknown },
  ) {
    super(
      problem?.detail ?? problem?.title ?? (status ? `HTTP ${status}` : 'Network error'),
      options,
    );
    this.name = 'ApiError';
  }

  get detail(): string | undefined {
    return this.problem?.detail;
  }

  get isNotFound(): boolean {
    return this.status === 404;
  }
}

/** True when a request was aborted through its `AbortSignal` (e.g. a stale autocomplete). */
export const isCanceled = (error: unknown): boolean => axios.isCancel(error);

function toApiError(error: unknown): Error {
  if (axios.isCancel(error) || !axios.isAxiosError(error)) {
    return error instanceof Error ? error : new Error(String(error));
  }
  const data: unknown = error.response?.data;
  const problem = data && typeof data === 'object' ? (data as ProblemDetail) : null;
  return new ApiError(error.response?.status ?? null, problem, { cause: error });
}

/** Called for each failed request (not the canceled ones): the URL, the status (null = no answer) and whether it timed out. */
export type HttpErrorListener = (url: string, status: number | null, timedOut: boolean) => void;

/**
 * Axios instance for the backend: base URL, timeout, Spring-friendly array params
 * (`colors=U&colors=R`, not `colors[]=`) and errors turned into `ApiError`.
 */
export function createHttp(baseURL: string, onError?: HttpErrorListener): AxiosInstance {
  const http = axios.create({ baseURL, timeout: 10_000, paramsSerializer: { indexes: null } });
  http.interceptors.response.use(undefined, (error: unknown) => {
    if (onError && axios.isAxiosError(error) && !axios.isCancel(error)) {
      const timedOut = error.code === 'ECONNABORTED' || error.code === 'ETIMEDOUT';
      onError(error.config?.url ?? '', error.response?.status ?? null, timedOut);
    }
    return Promise.reject(toApiError(error));
  });
  return http;
}

/** The base URL comes from QCLI_API_BASE_URL (see .env.example); by default, the backend running locally. */
export const http = createHttp(
  import.meta.env.QCLI_API_BASE_URL || 'http://localhost:8080/api',
  (url, status, timedOut) => {
    // Usage metrics (proposal 008): which call failed and how, nothing else
    const endpoint = apiEndpoint(url);
    if (endpoint) usage.track('api_error', { endpoint, kind: errorKind(status, timedOut) });
  },
);

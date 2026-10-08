import axios, { type AxiosInstance } from 'axios';
import type { ProblemDetail } from '@/types/api';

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

/**
 * Axios instance for the backend: base URL, timeout, Spring-friendly array params
 * (`colors=U&colors=R`, not `colors[]=`) and errors turned into `ApiError`.
 */
export function createHttp(baseURL: string): AxiosInstance {
  const http = axios.create({ baseURL, timeout: 10_000, paramsSerializer: { indexes: null } });
  http.interceptors.response.use(undefined, (error: unknown) => Promise.reject(toApiError(error)));
  return http;
}

/** The base URL comes from QCLI_API_BASE_URL (see .env.example); by default, the backend running locally. */
export const http = createHttp(import.meta.env.QCLI_API_BASE_URL || 'http://localhost:8080/api');

import { defineBoot } from '#q-app';
import type { AxiosInstance } from 'axios';
import { http } from '@/services/api';

declare module 'vue' {
  interface ComponentCustomProperties {
    $api: AxiosInstance;
  }
}

/** Exposes the backend client (services/api/http.ts) as `$api`; prefer importing `cardApi` instead. */
export default defineBoot(({ app }) => {
  app.config.globalProperties.$api = http;
});

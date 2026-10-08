import { defineBoot } from '#q-app';
import axios, { type AxiosInstance } from 'axios';

declare module 'vue' {
  interface ComponentCustomProperties {
    $api: AxiosInstance;
  }
}

/**
 * Client for the backend API (Spring Boot, `/api`). The base URL comes from QCLI_API_BASE_URL
 * (see .env.example); by default, the backend running locally.
 */
const api = axios.create({
  baseURL: import.meta.env.QCLI_API_BASE_URL || 'http://localhost:8080/api',
  timeout: 10_000,
});

export default defineBoot(({ app }) => {
  app.config.globalProperties.$api = api;
});

export { api };

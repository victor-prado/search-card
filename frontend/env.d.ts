/**
 * Add types (that are not auto-magically added by Quasar CLI already)
 * for your custom variables to avoid TypeScript errors, like dynamic
 * process.env variables or definitions in dotenv files configured ONLY
 * for the /quasar.config file itself.
 *
 * https://quasar.dev/quasar-cli-vite/handling-import-meta-env#type-inference
 *
 * @example
 * interface ImportMetaEnv {
 *   readonly MY_VAR: string;
 *   readonly MY_OTHER_VAR: string;
 * }
 */
interface ImportMetaEnv {
  /** Backend API base URL, e.g. http://localhost:8080/api (see .env.example). */
  readonly QCLI_API_BASE_URL?: string;
  /** "Apoie o projeto" link (Ko-fi / Buy Me a Coffee); the link is hidden when empty. */
  readonly QCLI_SUPPORT_URL?: string;
}

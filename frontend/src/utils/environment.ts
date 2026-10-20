/**
 * Which deploy this build is for, from QCLI_ENVIRONMENT (see .env.example). Only the staging site on
 * Render sets it (render.yaml, task 66); production, local development and the tests leave it empty.
 */
export const isStaging = import.meta.env.QCLI_ENVIRONMENT === 'staging';

/** Prefix of the tab title on staging, so its tabs are never mistaken for production ones. */
export const STAGING_TITLE_PREFIX = '[Homologação] ';

/** The production site, linked from the staging bar. */
export const PRODUCTION_URL = 'https://mtg-card-search-web.onrender.com';

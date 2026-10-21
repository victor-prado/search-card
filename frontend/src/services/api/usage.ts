import { createSearchTracker, device } from '@/utils/behavior';
import { checkVisit } from '@/utils/usage';
import type { UsageEvent, UsageEventName, UsageProps } from '@/utils/usage-events';

/** Sent at most this often while the app is open, or sooner when the queue fills up. */
export const FLUSH_INTERVAL_MS = 30_000;
const FLUSH_AT = 20;
/** The backend takes at most 50 per report; beyond that (e.g. long offline), events are dropped. */
const MAX_QUEUE = 50;
const STORAGE_KEY = 'mana-bem:visits';

interface Deps {
  /** POST /api/usage URL. */
  url: string;
  post: (url: string, body: string) => Promise<unknown>;
  beacon: (url: string, body: string) => boolean;
  storage: Pick<Storage, 'getItem' | 'setItem'> | null;
  now: () => Date;
  setTimer: (fn: () => void, ms: number) => unknown;
}

/**
 * Usage metrics from the browser (proposals 003 and 008): the daily visit and behaviour events, queued
 * and sent in batches as `text/plain` JSON — what `navigator.sendBeacon` can send to another origin
 * without a CORS preflight. Never throws and never shows anything: metrics must not get in the way.
 */
export function createUsageReporter(deps: Deps) {
  let queue: UsageEvent[] = [];
  let timer: unknown = null;

  function send(body: object, beacon: boolean) {
    const json = JSON.stringify(body);
    try {
      if (beacon && deps.beacon(deps.url, json)) return;
      deps.post(deps.url, json).catch(() => undefined);
    } catch {
      // Metrics are best effort
    }
  }

  function flush(beacon = false) {
    timer = null;
    if (queue.length === 0) return;
    const events = queue;
    queue = [];
    send({ events }, beacon);
  }

  return {
    /** Queues an event from the closed list; sent within [FLUSH_INTERVAL_MS], or sooner. */
    track<N extends UsageEventName>(name: N, props?: UsageProps<N>) {
      if (queue.length >= MAX_QUEUE) return;
      queue.push(props ? { name, props: props as Record<string, string> } : { name });
      if (queue.length >= FLUSH_AT) flush();
      else if (timer === null) timer = deps.setTimer(() => flush(), FLUSH_INTERVAL_MS);
    },

    /** When the page is hidden or closed: what is left goes in a beacon, which survives the unload. */
    flush,

    /**
     * Once a day per browser: reports the visit (with [events], e.g. the device), worked out from the
     * days this browser kept. Does nothing the second time on the same day.
     */
    reportVisit(events: UsageEvent[] = []) {
      let stored: unknown;
      try {
        stored = JSON.parse(deps.storage?.getItem(STORAGE_KEY) ?? 'null');
      } catch {
        stored = null;
      }
      const { flags, days } = checkVisit(stored, deps.now());
      if (!flags) return;
      try {
        deps.storage?.setItem(STORAGE_KEY, JSON.stringify(days));
      } catch {
        // Private window: each visit looks like the first, which only overcounts a little
      }
      send({ visit: flags, events }, false);
    },
  };
}

export type UsageReporter = ReturnType<typeof createUsageReporter>;

function safeStorage(): Storage | null {
  try {
    return typeof localStorage === 'undefined' ? null : localStorage;
  } catch {
    return null;
  }
}

const base = import.meta.env.QCLI_API_BASE_URL || 'http://localhost:8080/api';

export const usage = createUsageReporter({
  url: `${base}/usage`,
  post: (url, body) =>
    fetch(url, {
      method: 'POST',
      body,
      headers: { 'Content-Type': 'text/plain' },
      keepalive: true,
    }),
  beacon: (url, body) =>
    typeof navigator !== 'undefined' && typeof navigator.sendBeacon === 'function'
      ? navigator.sendBeacon(url, new Blob([body], { type: 'text/plain' }))
      : false,
  storage: safeStorage(),
  now: () => new Date(),
  setTimer: (fn, ms) => setTimeout(fn, ms),
});

/** How each search ends (proposal 008), across the search page and the card it opens. */
export const searchTracker = createSearchTracker(
  (name, props) => usage.track(name, props),
  () => Date.now(),
);

/** The `client` event sent with the daily visit: device by width, and whether the PWA is installed. */
export function clientEvent(): UsageEvent {
  let standalone = false;
  try {
    standalone = window.matchMedia('(display-mode: standalone)').matches;
  } catch {
    // Old browsers: counted as the browser
  }
  return {
    name: 'client',
    props: { device: device(window.innerWidth), display: standalone ? 'standalone' : 'browser' },
  };
}

import { describe, expect, it } from 'vitest';
import { createUsageReporter } from './usage';

function setup(stored: Record<string, string> = {}) {
  const posts: unknown[] = [];
  const beacons: unknown[] = [];
  const timers: (() => void)[] = [];
  const storage = {
    getItem: (k: string) => stored[k] ?? null,
    setItem: (k: string, v: string) => void (stored[k] = v),
  };
  const reporter = createUsageReporter({
    url: 'https://api.example/api/usage',
    post: (_url, body) => (posts.push(JSON.parse(body)), Promise.resolve()),
    beacon: (_url, body) => (beacons.push(JSON.parse(body)), true),
    storage,
    now: () => new Date(2026, 9, 21, 10),
    setTimer: (fn) => timers.push(fn),
  });
  return { reporter, posts, beacons, timers, stored };
}

describe('usage reporter', () => {
  it('reports the visit once a day, with the events given', () => {
    const { reporter, posts, stored } = setup();
    reporter.reportVisit([{ name: 'client', props: { device: 'phone' } }]);
    reporter.reportVisit();
    expect(posts).toEqual([
      {
        visit: { firstThisWeek: true, visitedLastWeek: false, firstEver: true },
        events: [{ name: 'client', props: { device: 'phone' } }],
      },
    ]);
    expect(JSON.parse(stored['mana-bem:visits'] ?? '[]')).toEqual(['2026-10-21']);
  });

  it('sends events in a batch when the timer fires, not one by one', () => {
    const { reporter, posts, timers } = setup();
    reporter.track('detail_lang_pt');
    reporter.track('search_time', { duration: '<0.5s' });
    expect(posts).toEqual([]);
    expect(timers).toHaveLength(1);
    timers[0]!();
    expect(posts).toEqual([
      {
        events: [{ name: 'detail_lang_pt' }, { name: 'search_time', props: { duration: '<0.5s' } }],
      },
    ]);
  });

  it('sends right away when 20 events are waiting', () => {
    const { reporter, posts } = setup();
    for (let i = 0; i < 20; i++) reporter.track('detail_lang_pt');
    expect(posts).toHaveLength(1);
    expect((posts[0] as { events: unknown[] }).events).toHaveLength(20);
  });

  it('uses a beacon when the page is hidden, and nothing when there is nothing to send', () => {
    const { reporter, posts, beacons } = setup();
    reporter.flush(true);
    expect(beacons).toEqual([]);
    reporter.track('detail_lang_pt');
    reporter.flush(true);
    expect(beacons).toEqual([{ events: [{ name: 'detail_lang_pt' }] }]);
    expect(posts).toEqual([]);
  });

  it('never throws, even when storage and the network fail', () => {
    const reporter = createUsageReporter({
      url: 'x',
      post: () => Promise.reject(new Error('offline')),
      beacon: () => {
        throw new Error('no beacon');
      },
      storage: {
        getItem: () => '{broken',
        setItem: () => {
          throw new Error('quota');
        },
      },
      now: () => new Date(),
      setTimer: () => 0,
    });
    expect(() => reporter.reportVisit()).not.toThrow();
    reporter.track('detail_lang_pt');
    expect(() => reporter.flush(true)).not.toThrow();
  });
});

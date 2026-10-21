-- Usage metrics (proposals 003 and 007): totals only. No column identifies a person, a browser or an
-- IP; the browser sums up what it saw and the server only adds. Days and weeks are in America/Sao_Paulo,
-- weeks start on Monday (ISO).

-- Daily counters: searches by mode, empty results, autocomplete, card views, visits announced by browsers
CREATE TABLE usage_daily (
    day    DATE        NOT NULL,
    metric VARCHAR(60) NOT NULL,
    value  BIGINT      NOT NULL,
    PRIMARY KEY (day, metric)
);

-- Behaviour events from the browser, from a closed list (usage/UsageEvents.kt). props holds the event's
-- properties as "key=value" pairs sorted by key and joined by ";", e.g. "mode=name;outcome=clicked;position=1"
CREATE TABLE usage_events (
    day   DATE         NOT NULL,
    name  VARCHAR(40)  NOT NULL,
    props VARCHAR(200) NOT NULL,
    count BIGINT       NOT NULL,
    PRIMARY KEY (day, name, props)
);

-- Card details opened per week. No foreign key: the counts outlive a card that leaves the catalog, and
-- the representative printing (the id) may change
CREATE TABLE usage_card_views (
    week    DATE        NOT NULL,
    card_id VARCHAR(64) NOT NULL,
    count   BIGINT      NOT NULL,
    PRIMARY KEY (week, card_id)
);

-- Terms of searches without filters that found nothing, normalized (lower case, no accents, single
-- spaces, at most 100 characters); kept for 8 weeks
CREATE TABLE usage_zero_results (
    week  DATE         NOT NULL,
    mode  VARCHAR(10)  NOT NULL,
    term  VARCHAR(100) NOT NULL,
    count BIGINT       NOT NULL,
    PRIMARY KEY (week, mode, term)
);

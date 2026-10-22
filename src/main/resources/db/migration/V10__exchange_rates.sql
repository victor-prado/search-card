-- Dollar exchange rate for the prices in reais (proposal 009, arquitetura §4.5.2): the Banco Central's
-- PTAX sell rate, one row per business day. Filled by the sync job; a day without a row (weekend, holiday)
-- uses the latest one before it. Rebuildable from the Banco Central's open data
CREATE TABLE exchange_rates (
    rate_date  DATE          PRIMARY KEY,
    usd_brl    NUMERIC(10,4) NOT NULL,
    fetched_at TIMESTAMPTZ   NOT NULL DEFAULT now()
);

-- V16 — Commander competitivo (proposta 017): os decks de cEDH do TopDeck.gg entram nas mesmas tabelas da V15, com
-- source = 'topdeck' e format = 'commander'. Num deck de Commander, o comandante (e o parceiro, quando há dois) é
-- uma linha de deck_cards como as outras, marcada aqui; o resto do deck é o principal, sem sideboard.
ALTER TABLE deck_cards ADD COLUMN commander BOOLEAN NOT NULL DEFAULT false;

-- Os comandantes de um deck ("Mais com: …" e os decks recentes do detalhe): poucas linhas por deck
CREATE INDEX idx_deck_cards_commanders ON deck_cards (deck_id) WHERE commander;

-- A retenção é por fonte (180 dias no MTGO, 4 semanas no TopDeck.gg)
CREATE INDEX idx_tournaments_source_date ON tournaments (source, played_on);

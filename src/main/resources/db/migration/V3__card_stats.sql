-- V3 — campos do detalhe da carta que o mockup mostra e o schema do PRD não tinha (arquitetura §5.1).
-- Texto, não número: o Scryfall usa valores como '*', '1+*', '*²', '.5', 'X', '1d4+1'.

ALTER TABLE cached_cards
    ADD COLUMN power VARCHAR(10),
    ADD COLUMN toughness VARCHAR(10),
    ADD COLUMN loyalty VARCHAR(10),
    ADD COLUMN defense VARCHAR(10),           -- battles
    ADD COLUMN color_indicator JSONB;         -- cartas sem custo de mana que ainda têm cor (ex.: Dryad Arbor)

ALTER TABLE card_faces
    ADD COLUMN power VARCHAR(10),
    ADD COLUMN toughness VARCHAR(10),
    ADD COLUMN loyalty VARCHAR(10),
    ADD COLUMN defense VARCHAR(10),
    ADD COLUMN colors JSONB,                  -- cores da face (o Scryfall só envia em faces com imagem própria)
    ADD COLUMN color_indicator JSONB;         -- ex.: o verso de Delver of Secrets, que não tem custo, é azul

-- O catálogo atual não tem esses campos: invalida os syncs anteriores para que o próximo regrave tudo,
-- mesmo que o bulk do Scryfall não tenha mudado (o histórico continua na tabela).
UPDATE sync_runs SET status = 'SUPERSEDED' WHERE status = 'SUCCESS';

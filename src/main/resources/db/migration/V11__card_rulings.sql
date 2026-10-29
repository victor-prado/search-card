-- V11 — notas de regras (rulings) da Wizards de cada carta (proposta 007, arquitetura §4.5.3), tiradas do
-- bulk "rulings" do Scryfall. Como as traduções, um atributo da carta, ligado pelo oracle_id; o sync troca a
-- tabela inteira. Reconstruível pelo sync.
CREATE TABLE card_rulings (
    oracle_id VARCHAR(64) NOT NULL REFERENCES cached_cards (oracle_id) ON DELETE CASCADE ON UPDATE CASCADE,
    position INT NOT NULL,                    -- ordem da nota na carta, como vem no bulk (0 = primeira)
    published_at DATE NOT NULL,
    comment TEXT NOT NULL,                    -- em inglês, como a Wizards publica; nada é traduzido
    PRIMARY KEY (oracle_id, position)         -- também serve à leitura das notas de uma carta
);

-- V7 — o artista da impressão em português (tarefa 39). O detalhe pode mostrar a imagem dessa impressão,
-- e o crédito tem que ser de quem a ilustrou (PRD §8): em ~10% das traduções não é o artista da
-- impressão representativa.
ALTER TABLE card_translations ADD COLUMN artist VARCHAR(255);

-- O sync das traduções só roda de 7 em 7 dias; sem o último sucesso registrado, ele roda no próximo
-- sync e preenche a coluna nova. As traduções atuais ficam até lá (o frontend só mostra a imagem em
-- português quando tem o artista).
DELETE FROM sync_runs WHERE kind = 'translations_pt';

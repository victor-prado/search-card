-- V12 — sem histórico de preço (proposta 010, tarefa 94): o detalhe mostra só o preço de hoje
-- (cached_cards.price_usd) e, desde a tarefa 93, o sync não grava mais o snapshot diário. A tabela era a que
-- mais crescia no banco (~30 mil linhas por dia). Apagar não tem volta: o que foi gravado não se reconstrói.
DROP TABLE price_history;

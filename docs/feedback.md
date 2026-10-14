# Feedback e agradecimentos

O diálogo "Dar feedback" grava na tabela `feedback` (`POST /api/feedback`). Quem deixa o nome pode aparecer nos **Agradecimentos** da página Sobre, mas só depois que você aprova o nome à mão: a rota é pública e sem login, então um nome nunca vai ao ar sozinho (palavrão, nome de outra pessoa, spam).

A página Sobre lê `GET /api/thanks`, que devolve os nomes com `thanks_approved = true`, uma vez cada (sem diferenciar maiúsculas), na ordem do primeiro feedback aprovado de cada pessoa. A resposta fica em cache por 5 minutos: uma aprovação aparece na página em até 5 minutos.

## Como conectar no banco do Render

Não há editor de SQL no painel do Render, e o backend (plano gratuito) não tem Shell — nem `psql` na imagem. Conecte do seu computador:

1. No [painel](https://dashboard.render.com), abra o banco `mtg-card-search-db` → **Connect** → aba **External**.
2. Copie o **PSQL Command** e rode no terminal (precisa do cliente do Postgres: `brew install libpq` no Mac, `postgresql-client` no Linux). Sem instalar nada, com Docker:

   ```bash
   docker run --rm -it postgres:17-alpine psql "<External Database URL>"
   ```

3. Se a conexão for recusada, confira a lista de IPs liberados (**Access Control**) na página do banco.

Um cliente gráfico (DBeaver, TablePlus, pgAdmin) também serve, com a mesma External Database URL.

Use só as consultas abaixo. Não crie nem altere tabelas à mão: o Flyway não saberia delas e o backend falharia ao subir.

## Consultas

```sql
-- Todos os feedbacks, do mais novo para o mais antigo
SELECT id, created_at, name, thanks_approved, usage, message FROM feedback ORDER BY id DESC;

-- Nomes esperando aprovação
SELECT id, created_at, name, usage, message
FROM feedback
WHERE name IS NOT NULL AND NOT thanks_approved
ORDER BY id;

-- Aprovar (os ids da consulta acima)
UPDATE feedback SET thanks_approved = true WHERE id IN (12, 15);

-- O que está na página Sobre agora (o mesmo que GET /api/thanks)
SELECT DISTINCT ON (lower(name)) name, id FROM feedback
WHERE thanks_approved AND name IS NOT NULL ORDER BY lower(name), id;

-- Corrigir a grafia antes de aprovar (o nome aparece como foi digitado, só sem espaços sobrando)
UPDATE feedback SET name = 'Ana Souza' WHERE id = 12;

-- Tirar alguém da lista (todas as linhas com o mesmo nome, porque a lista junta repetidos)
UPDATE feedback SET thanks_approved = false WHERE lower(name) = lower('Ana Souza');

-- Apagar a pedido da pessoa (privacidade): o feedback inteiro
DELETE FROM feedback WHERE id IN (12);
```

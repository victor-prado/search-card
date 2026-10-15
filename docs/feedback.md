# Feedback e agradecimentos

O diálogo "Dar feedback" grava na tabela `feedback` (`POST /api/feedback`). Quem deixa o nome pode aparecer nos **Agradecimentos** da página Sobre, mas só depois que você aprova o nome à mão: a rota é pública e sem login, então um nome nunca vai ao ar sozinho (palavrão, nome de outra pessoa, spam).

A página Sobre lê `GET /api/thanks`, que devolve os nomes com `thanks_approved = true`, uma vez cada (sem diferenciar maiúsculas), na ordem do primeiro feedback aprovado de cada pessoa. A resposta fica em cache por 5 minutos: uma aprovação aparece na página em até 5 minutos.

## Aviso por e-mail: cópia em issue do GitHub

Cada feedback gravado vira também uma issue num repositório privado do GitHub: uma segunda cópia fora do banco e um e-mail do GitHub a cada recado novo. A issue sai depois da resposta ao usuário (ele nunca espera o GitHub), e uma falha do GitHub só aparece no log do backend (`Could not copy feedback N to GitHub`) — o feedback já está no banco. O que a pessoa escreveu vai em blocos de código, para não virar menção (`@alguém`) nem referência (`#3`); quando há nome, a issue traz o `UPDATE` pronto para aprovar.

Para ligar (uma vez):

1. **Repositório:** crie um repositório **privado** só para isso (ex.: `victor-prado/mana-bem-feedback`). Em *Settings → Notifications* do GitHub, confira que o e-mail de "Participating/Watching" está ligado e dê *Watch → All activity* no repositório.
2. **Token:** *Settings → Developer settings → Personal access tokens → Fine-grained tokens → Generate new token*: acesso **só a esse repositório**, permissão **Issues: Read and write** (e nada mais), validade de até um ano — anote quando vence.
3. **Render:** no serviço `mtg-card-search`, *Environment*, preencha `FEEDBACK_GITHUB_TOKEN` (o token) e `FEEDBACK_GITHUB_REPO` (`dono/nome`) e salve; o backend reinicia. No log da subida deve aparecer `Feedback is copied to GitHub issues in dono/nome`.

Sem as duas variáveis a cópia fica desligada e nada mais muda (`Feedback copy to GitHub is off` no log). Quando o token vencer, as issues param e o log mostra `Could not copy feedback … 401`: gere outro e troque a variável.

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

## Conferir em produção

Depois de um deploy que mexa no feedback (ou ao ligar a cópia no GitHub):

1. **Envio:** no site, "Dar feedback" → escreva algo, deixe um nome de teste e envie. Com o backend dormindo, o Zé avisa que está acordando o servidor; o envio espera até 90 s.
2. **Banco:** `SELECT id, name, thanks_approved, created_at FROM feedback ORDER BY id DESC LIMIT 5;` mostra a linha nova.
3. **GitHub** (se ligado): a issue "Feedback N" aparece no repositório e chega o e-mail. No log do backend: `Feedback N copied to GitHub issue #M`.
4. **Agradecimentos:** aprove o nome (`UPDATE … SET thanks_approved = true WHERE id = N;`); em até 5 minutos ele aparece em `/sobre`.
5. **Limite por IP:** de um mesmo aparelho, envie mais 5 recados curtos em seguida. O 6º da hora deve dar "Muitos recados seguidos daqui"; os anteriores, não. Um envio de **outra rede** (ex.: o celular no 4G) logo depois deve passar. Se todos passarem, o backend não está vendo o IP real (cada envio conta como de alguém novo); se a outra rede também for barrada, todo mundo está dividindo o mesmo limite. Nos dois casos, confira o `FEEDBACK_CLIENT_IP_HEADER` (arquitetura §4.3). Em 2026-10-15, antes de ler o `CF-Connecting-IP`, 7 envios seguidos passaram; depois da correção, o 6º do mesmo aparelho foi barrado e um envio de outra rede passou.
6. **Limpeza:** apague os recados de teste (`DELETE FROM feedback WHERE id IN (…);`) e feche as issues correspondentes.

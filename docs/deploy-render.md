# Deploy no Render

Tudo é descrito no [`render.yaml`](../render.yaml) (um *Blueprint*): o Render lê o arquivo e cria três recursos na região **Virginia**: o banco (`0.1c-256mb`) e o backend (`0.5c-512mb`) em planos pagos, e o frontend (static site) no plano **gratuito**.

| Recurso | Tipo | O que é |
|---|---|---|
| `mtg-card-search-db` | Postgres 17 | O catálogo. O backend recebe a conexão em `DATABASE_URL`. |
| `mtg-card-search` | Web service (Docker) | O backend, construído pelo [`Dockerfile`](../Dockerfile). Health check em `/actuator/health`. |
| `mtg-card-search-web` | Static site | O frontend (PWA), servido pela CDN do Render. |

**No ar:** o site em <https://mtg-card-search-web.onrender.com>, a API em <https://mtg-card-search-lt1p.onrender.com/api>.

Depois de criado, todo push na `main` refaz o deploy do que mudou, **depois que o CI passa** (ver [Deploy só com o CI verde](#deploy-só-com-o-ci-verde)). Mudanças só em `frontend/` não reconstroem o backend, e vice-versa (`buildFilter`).

## Deploy só com o CI verde

Desde a tarefa 65, os dois serviços têm `autoDeployTrigger: checksPass` no `render.yaml`: o Render espera os checks do GitHub do commit novo da `main` e só publica se **todos** passarem. Os checks vêm do workflow [`.github/workflows/ci.yml`](../.github/workflows/ci.yml) (tarefa 64), que roda a cada push em qualquer branch:

| Job | O que roda |
|---|---|
| Backend | `./gradlew test` com Java 21 e um Postgres 17 (banco `searchcard_test`) |
| Frontend | em `frontend/`, com Node 24: `npm ci`, `lint:check`, `typecheck`, `test`, `build:pwa` e `test:e2e` (Chromium, API simulada) |
| CLAUDE.md size | conta as palavras do `CLAUDE.md` e só avisa (anotação amarela) acima de 1.200; nunca falha nem segura o deploy |

O Actions nunca publica nada: quem faz o deploy continua sendo o Render.

- **Fluxo:** push na branch de feature → esperar o CI verde na aba *Actions* (ou no ✓ do commit) → merge *fast-forward* na `main`. O push na `main` roda o CI de novo no mesmo commit (alguns minutos) e o Render publica quando ele termina.
- **Vários commits num push: vale o último.** O `buildFilter` de cada serviço olha os arquivos do último commit do push, não os do push inteiro (visto em 2026-10-21: a `main` foi de `6d88535` para `38b975c`, cujo último commit só mexia em `src/`; o backend publicou e o site, com mudanças em `frontend/` nos commits anteriores, não). Depois de cada push na `staging` ou na `main`, confira os dois serviços — o backend por uma rota nova ou pelo horário em *Events*, o site pelo nome do `assets/index-*.js` na página — e, se um não publicou, *Manual Deploy* → *Deploy latest commit* nele. Uma saída sem passo manual, se isso passar a incomodar: um *deploy hook* do Render chamado pelo CI.
- **CI vermelho na `main`:** nada é publicado; a produção fica no último deploy bom. Corrija numa branch e faça o merge de novo. Numa emergência, *Manual Deploy* no painel do serviço publica sem esperar os checks.
- **Sem check nenhum, o Render também não publica.** Se o workflow for removido ou desligado, volte o `autoDeployTrigger` para `commit`.
- **Todos os checks contam:** um app do GitHub que passe a postar checks nos commits (outro CI, um revisor automático) também precisa passar.
- **Opcional — proteção da `main` no GitHub:** *Settings* → *Branches* → regra para `main` com *Require status checks to pass* (os jobs `Backend` e `Frontend`). Assim o próprio GitHub recusa um push na `main` sem CI verde no commit. A trava do Render já protege quem usa o app; esta protege também o histórico da `main`.
- **Minutos do Actions:** cada execução leva alguns minutos nos dois jobs juntos. Em repositório privado, o plano gratuito tem uma cota mensal (ver *Settings* → *Billing*); um push novo na mesma branch cancela a execução anterior (`concurrency`).

## Primeira vez

1. **Ligar o Render ao GitHub:** no [Dashboard](https://dashboard.render.com), conecte sua conta do GitHub e dê acesso ao repositório `victor-prado/search-card`.
2. **Criar o Blueprint:** *Blueprints* → *New Blueprint Instance* → escolha o repositório (branch `main`). O Render mostra os três recursos e pede duas variáveis (`sync: false` no YAML):

   | Variável | Serviço | Valor |
   |---|---|---|
   | `CORS_ALLOWED_ORIGINS` | `mtg-card-search` | `https://mtg-card-search-web.onrender.com` |
   | `QCLI_API_BASE_URL` | `mtg-card-search-web` | `https://mtg-card-search-lt1p.onrender.com/api` |

   O backend também lê `FEEDBACK_GITHUB_TOKEN` e `FEEDBACK_GITHUB_REPO` (cópia do feedback em issues do GitHub); podem ficar vazias — ver [`feedback.md`](feedback.md).

   E lê `TOPDECK_API_KEY`, a chave da API do TopDeck.gg para os decks de cEDH (proposta 017, `arquitetura.md` §4.5.6), também `sync: false`, na produção e no staging: gerada (grátis) na conta do TopDeck.gg, entra crua, sem `Bearer`. Vazia, o sync dos decks de cEDH fica desligado e o resto funciona; preenchida depois, vale no próximo deploy do backend, e o primeiro sync lê as 4 semanas inteiras (~4 min).

   O Render só usa o nome puro (`<nome>.onrender.com`) quando ele está livre em toda a plataforma; senão acrescenta um sufixo. Foi o caso do backend: `mtg-card-search.onrender.com` é de outro serviço (responde `{"detail":"Not Found"}`), e o nosso ficou em `mtg-card-search-lt1p.onrender.com`. Numa instância nova do Blueprint, confira as URLs reais e corrija as duas variáveis no passo 4. Clique em *Apply*.
3. **Acompanhar o primeiro deploy** (aba *Logs* do `mtg-card-search`):
   - o build da imagem leva alguns minutos;
   - a aplicação sobe em menos de 45 s (era isso na instância gratuita, com 0,1 CPU; sem o CDS do Dockerfile eram ~3 min);
   - o Flyway cria o schema (`Successfully applied 7 migrations`);
   - logo depois, o primeiro sync baixa o catálogo do Scryfall: `Oracle Cards sync finished: Completed(cardsUpserted=…)`. Leva ~1,5 min e usa ~380 MB dos 512 MB. Durante o sync a API já responde, mas a busca volta vazia.
   - em seguida, o sync das traduções em português: `Syncing Portuguese translations from All Cards…` e, depois, `Portuguese translations sync finished: Completed(translations=…)` (~25 mil). Ver [Traduções em português](#traduções-em-português).
4. **Conferir as URLs:** abra o static site. Se a busca mostrar erro de conexão, compare as URLs reais dos dois serviços com as variáveis do passo 2. `QCLI_API_BASE_URL` entra no build: depois de trocá-la, faça *Manual Deploy* → *Clear build cache & deploy* no `mtg-card-search-web`. `CORS_ALLOWED_ORIGINS` vale no próximo restart do backend.

## Como verificar

```bash
curl https://mtg-card-search-lt1p.onrender.com/actuator/health          # {"status":"UP",…}
curl "https://mtg-card-search-lt1p.onrender.com/api/cards/search?q=lightning%20bolt&size=1"
# Nome em português (tarefa 36): a primeira sugestão é Lightning Bolt, com "printedName":"Raio","matchedLang":"pt"
curl "https://mtg-card-search-lt1p.onrender.com/api/cards/autocomplete?q=raio&limit=3"
# Detalhe com a tradução (tarefas 37 e 39): translations.pt com printedName "Raio" e artist "Irina Nordsol"
curl "https://mtg-card-search-lt1p.onrender.com/api/cards/search?q=raio&size=1"   # pega o id…
curl "https://mtg-card-search-lt1p.onrender.com/api/cards/<id>"                    # …e abre o detalhe
```

No site: busque uma carta, abra o detalhe e recarregue a página (o `/cards/<id>` precisa voltar, não dar 404). Confira também a atribuição ao Scryfall no rodapé.

## Staging (homologação)

Um segundo ambiente, igual à produção, publicado da branch `staging` (tarefa 66): serve para ver uma mudança rodando no Render — migração sobre o catálogo cheio, variáveis, memória, service worker, o visual no celular — antes de quem usa o app. Os três recursos ficam no fim do [`render.yaml`](../render.yaml), em planos gratuitos:

| Recurso | Tipo | O que é |
|---|---|---|
| `mtg-card-search-db-staging` | Postgres 17, gratuito | O banco do staging. Expira 30 dias depois de criado (ver abaixo). |
| `mtg-card-search-staging` | Web service (Docker), gratuito | O backend do staging. Hiberna após 15 min parado; o primeiro acesso espera ~1 min. |
| `mtg-card-search-web-staging` | Static site | O site do staging, com a faixa "Homologação" (`QCLI_ENVIRONMENT=staging`, tarefa 67) e fora dos buscadores (`X-Robots-Tag: noindex`). |

**Fluxo:** branch de trabalho → CI verde → *fast-forward* na `staging` (o Render publica o staging) → você confere no site de homologação → *fast-forward* da `main` na `staging` (o Render publica a produção). A `main` fica sempre igual a algo que já rodou no staging. Mudança só em documentação pode ir para as duas de uma vez.

Diferenças da produção: as traduções em português ficam desligadas (`TRANSLATION_SYNC_ENABLED=false`; o All Cards tem ~400 MB e, com 0,1 CPU, leva vários minutos), o feedback não vira issue no GitHub (fica só no banco do staging), o resumo semanal de uso fica desligado (`USAGE_REPORT_ENABLED=false`) e nenhum dado da produção é copiado — o catálogo se enche pelo sync (`SYNC_RUN_ON_STARTUP=true`).

### Primeira vez

1. **Criar a branch `staging` no GitHub** a partir da `main`, *antes* de o `render.yaml` com o staging chegar à `main`: o Render precisa da branch para criar os serviços.
2. **Sync do Blueprint:** com o `render.yaml` novo na `main`, o Blueprint cria os três recursos (ou clique em *Manual Sync* na página do Blueprint, se o *Auto Sync* estiver desligado).
3. **Preencher as duas URLs no painel.** Num Blueprint que já existe, o Render ignora as variáveis `sync: false` dos serviços novos: elas entram à mão, em *Environment* de cada serviço. Confira as URLs reais (o Render pode acrescentar um sufixo, como fez no backend da produção):

   | Variável | Serviço | Valor |
   |---|---|---|
   | `CORS_ALLOWED_ORIGINS` | `mtg-card-search-staging` | `https://mtg-card-search-web-staging.onrender.com` (sem barra no fim) |
   | `QCLI_API_BASE_URL` | `mtg-card-search-web-staging` | `https://mtg-card-search-staging.onrender.com/api` |

   As URLs acima são as do staging criado em 2026-10-20 (sem sufixo); numa instância nova do Blueprint, confira as reais.

   `QCLI_API_BASE_URL` entra no build: depois de preenchê-la, *Manual Deploy* → *Clear build cache & deploy* no site. `CORS_ALLOWED_ORIGINS` só vale num deploy novo do backend: *Manual Deploy* → *Deploy latest commit* (em 2026-10-20, salvar a variável não bastou — o backend seguiu com o padrão `http://localhost:9000` e a busca do site falhava com 403 até o deploy manual). Com 0,1 CPU o deploy leva alguns minutos; até o *Deploy live*, a instância antiga continua respondendo, sem a variável, e os *Graceful shutdown* nos logs são dela.

   Para conferir o CORS: `curl -s -D - -o /dev/null -H "Origin: <site do staging>" "<backend do staging>/api/cards/search?q=x&size=1"` deve trazer `access-control-allow-origin` com a URL do site (e não um 403).
4. **Conferir:** nos *Logs* do backend do staging, o Flyway e o sync do catálogo (com 0,1 CPU, alguns minutos); depois, abra o site do staging, veja a faixa "Homologação" e faça uma busca. `curl -I <site do staging>` mostra `x-robots-tag: noindex`.

### Quando o banco expirar

O Render avisa por e-mail antes. O banco expirado fica inacessível e é apagado 14 dias depois; o backend do staging passa a falhar ao subir. Para recriar: apague o `mtg-card-search-db-staging` no painel e clique em *Manual Sync* no Blueprint, que deve criar um banco novo com o mesmo nome e apontar o `DATABASE_URL` do backend para ele (conferido em 2026-12-01: o *Manual Sync* recriou o banco e o backend voltou a subir com ele). Faça um *Manual Deploy* do backend do staging: o Flyway cria o schema e o sync enche o catálogo. O feedback de teste e o histórico de preço do staging se perdem — não fazem falta.

### O que o staging não testa

- **Mudanças no `render.yaml`:** o Blueprint só lê o arquivo da `main`, então plano, variáveis e serviços novos valem para os dois ambientes ao mesmo tempo. São raras; confira com cuidado o diff antes do merge.
- **Desempenho:** o backend do staging tem 0,1 CPU, um quinto do da produção, e o banco gratuito é mais fraco. Lentidão no staging não quer dizer lentidão em produção.
- **Traduções**, a não ser que você ligue `TRANSLATION_SYNC_ENABLED` no painel do backend do staging.

## Banco: plano pago

O banco está no plano `0.1c-256mb`, com 1 GB de disco (`diskSizeGB`), desde 2026-10-14. O gratuito expirava 30 dias após a criação e não tinha backup: o catálogo se reconstrói com o sync, mas o feedback dos usuários (tarefa 29) não. Confira no painel do banco se os backups estão ligados. Depois do primeiro sync, o banco ocupa ~86 MB. Até 2026-11 quem mais crescia era o `price_history` (~30 mil linhas/dia), apagado pela migração V12 (proposta 010); confira o uso do disco no painel de tempos em tempos.

## Traduções em português

O backend guarda a tradução oficial de cada carta impressa em português (PRD §3.5), lida do bulk **All Cards** do Scryfall (~400 MB compactado, 3 GB aberto) — ver `arquitetura.md` §4.5.1.

- **Quando roda:** logo depois de cada sync do catálogo, mas só baixa o arquivo se o último sync de traduções com sucesso tiver mais de `TRANSLATION_SYNC_MAX_AGE` (7 dias, no `render.yaml`). Nas outras vezes (o sync diário, cada deploy ou restart), só consulta o banco e escreve `Portuguese translations synced at …; next sync after …` no log.
- **Quanto custa** (medido localmente num só núcleo, com as opções de JVM do `Dockerfile`): 49 s e 47 s de CPU, então no Render, com 0,5 CPU, **~2 min** (no plano gratuito, com 0,1 CPU, passava de 8 min), durante os quais a API fica mais lenta. A memória do processo chegou a 433 MB (o catálogo, a 357 MB), dentro dos 512 MB da instância — os mesmos no plano gratuito e no `0.5c-512mb`. No plano pago, a aba *Metrics* do serviço mostra a memória: confira o pico na primeira semana. A prova de que coube é o sync terminar (`Portuguese translations sync finished`, linha `SUCCESS` em `sync_runs`) e o seguinte não baixar de novo — foi o que aconteceu em produção em 2026-10-16, ainda no gratuito. Se o Render reiniciar o backend por falta de memória durante esse sync (*Events* → "Out of memory", ou o sync recomeçando a cada restart sem nunca terminar), desligue com `TRANSLATION_SYNC_ENABLED=false`: o catálogo e as traduções que já estão no banco continuam.
- **Disco:** `card_translations` ocupa ~17 MB (dados e índices) logo depois do primeiro sync, e mais depois dos seguintes: em produção, 25 MB depois de dois (2026-10-16; localmente, 29 MB). O sync apaga e regrava a tabela inteira numa transação, então as linhas antigas e as novas existem ao mesmo tempo; o autovacuum libera o espaço das antigas para o sync seguinte, mas não o devolve ao disco. Estabiliza em torno de 2× os dados (~35–40 MB) e não cresce a cada semana. Para conferir em produção:

  ```sql
  SELECT pg_size_pretty(pg_total_relation_size('card_translations')) AS traducoes,
         pg_size_pretty(pg_database_size(current_database())) AS banco,
         (SELECT count(*) FROM card_translations) AS cartas,
         (SELECT count(*) FROM card_translations WHERE artist IS NOT NULL) AS com_artista;
  SELECT kind, status, finished_at - started_at AS duracao, cards_upserted, error
  FROM sync_runs ORDER BY id DESC LIMIT 5;
  ```
- **Falha:** fica no log (`Portuguese translations sync failed`) e numa linha `FAILED` em `sync_runs` (`kind = 'translations_pt'`); o catálogo não muda, as traduções anteriores ficam, e o próximo sync (o diário, ou o de um deploy ou restart) tenta de novo.
- **Conferido em produção em 2026-10-16** (depois do deploy da V7): o sync que ela forçou já tinha rodado — os artistas estavam preenchidos (Lightning Bolt: "Irina Nordsol" na CLB em português, "Milivoj Ćeran" na representativa). "raio" no autocomplete traz Lightning Bolt primeiro (`matchedLang: "pt"`); o detalhe em português mostra "Raio", a nota sobre erratas, a imagem e o crédito da CLB, no desktop e no celular; Fire // Ice só com os nomes; uma carta de 2027 (Gargantos) com o aviso de que não foi impressa em português. Tempo do servidor, descontados ~190 ms de rede: autocomplete quase nada; busca específica (`contramagica`) quase nada; busca ampla ~200 ms (`light`, `raio`) a ~350 ms (`dragon`) — ver `docs/performance.md`. O plano gratuito não mostra a memória, mas o sync terminou e o backend não baixou de novo ao acordar; `card_translations` com 25 MB.
- **Forçar um sync agora** (por exemplo, para preencher uma coluna nova, como fez a migração V7): apague o registro do último sucesso e reinicie o backend (*Manual Deploy* → *Restart service*) ou espere o sync diário (6h, `SYNC_CRON`).

  ```sql
  DELETE FROM sync_runs WHERE kind = 'translations_pt';
  ```

  Para conectar no banco, ver [`feedback.md`](feedback.md#como-conectar-no-banco-do-render).

## Planos dos serviços

- **Backend: `0.5c-512mb`** (0,5 CPU, 512 MB; o antigo "Starter") desde 2026-10-19 — `plan` no `render.yaml`. Troque o plano no YAML e não só no painel: o Blueprint aplica o que está no arquivo. Não hiberna, então a API responde sempre sem esperar ninguém acordar e o sync diário (`SYNC_CRON`, 6h) roda no horário. `SYNC_RUN_ON_STARTUP=true` continua: depois de cada deploy ou restart, o backend confere se o Scryfall publicou um bulk novo e só baixa se mudou — um banco novo se enche sem esperar o dia seguinte. Os limites de memória da JVM no `Dockerfile` foram feitos para 512 MB e continuam valendo. O plano pago também abre a aba *Metrics* (CPU e memória) e o *Shell* do serviço. Preços em [render.com/pricing](https://render.com/pricing).
- **Frontend: gratuito.** O static site não hiberna.
- **Antes, no gratuito** (até 2026-10-19, conferido na documentação do Render em 2026-10-08): o backend hibernava após 15 min sem tráfego e a primeira requisição depois disso esperava a aplicação subir (~1 min ao todo); hibernado, o sync diário não rodava, e era o `SYNC_RUN_ON_STARTUP` que conferia o Scryfall a cada acordar. Com 0,1 CPU, a API aquecida respondia em 0,01–0,2 s e as primeiras requisições após subir levavam 1–2 s.

## Testar a imagem localmente

Simula a instância do Render (`0.5c-512mb`: 512 MB, 0,5 CPU) contra o Postgres do compose, com um banco novo:

```bash
docker build -t mtg-card-search:local .
docker compose exec postgres psql -U searchcard -c "CREATE DATABASE searchcard_render"
docker run --rm --network host --memory=512m --cpus=0.5 -e PORT=10000 \
  -e DATABASE_URL=postgresql://searchcard:searchcard@localhost:5432/searchcard_render \
  -e SYNC_RUN_ON_STARTUP=true mtg-card-search:local
```

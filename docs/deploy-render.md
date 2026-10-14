# Deploy no Render

Tudo é descrito no [`render.yaml`](../render.yaml) (um *Blueprint*): o Render lê o arquivo e cria três recursos na região **Virginia**: o banco no plano pago `0.1c-256mb` e os dois serviços no plano **gratuito**.

| Recurso | Tipo | O que é |
|---|---|---|
| `mtg-card-search-db` | Postgres 17 | O catálogo. O backend recebe a conexão em `DATABASE_URL`. |
| `mtg-card-search` | Web service (Docker) | O backend, construído pelo [`Dockerfile`](../Dockerfile). Health check em `/actuator/health`. |
| `mtg-card-search-web` | Static site | O frontend (PWA), servido pela CDN do Render. |

**No ar:** o site em <https://mtg-card-search-web.onrender.com>, a API em <https://mtg-card-search-lt1p.onrender.com/api>.

Depois de criado, todo push na `main` refaz o deploy do que mudou. Mudanças só em `frontend/` não reconstroem o backend, e vice-versa (`buildFilter`).

## Primeira vez

1. **Ligar o Render ao GitHub:** no [Dashboard](https://dashboard.render.com), conecte sua conta do GitHub e dê acesso ao repositório `victor-prado/search-card`.
2. **Criar o Blueprint:** *Blueprints* → *New Blueprint Instance* → escolha o repositório (branch `main`). O Render mostra os três recursos e pede duas variáveis (`sync: false` no YAML):

   | Variável | Serviço | Valor |
   |---|---|---|
   | `CORS_ALLOWED_ORIGINS` | `mtg-card-search` | `https://mtg-card-search-web.onrender.com` |
   | `QCLI_API_BASE_URL` | `mtg-card-search-web` | `https://mtg-card-search-lt1p.onrender.com/api` |

   O backend também lê `FEEDBACK_GITHUB_TOKEN` e `FEEDBACK_GITHUB_REPO` (cópia do feedback em issues do GitHub); podem ficar vazias — ver [`feedback.md`](feedback.md).

   O Render só usa o nome puro (`<nome>.onrender.com`) quando ele está livre em toda a plataforma; senão acrescenta um sufixo. Foi o caso do backend: `mtg-card-search.onrender.com` é de outro serviço (responde `{"detail":"Not Found"}`), e o nosso ficou em `mtg-card-search-lt1p.onrender.com`. Numa instância nova do Blueprint, confira as URLs reais e corrija as duas variáveis no passo 4. Clique em *Apply*.
3. **Acompanhar o primeiro deploy** (aba *Logs* do `mtg-card-search`):
   - o build da imagem leva alguns minutos;
   - a aplicação sobe em ~45 s. A instância gratuita tem só 0,1 CPU; sem o CDS do Dockerfile eram ~3 min;
   - o Flyway cria o schema (`Successfully applied 4 migrations`);
   - logo depois, o primeiro sync baixa o catálogo do Scryfall: `Oracle Cards sync finished: Completed(cardsUpserted=…)`. Leva ~1,5 min e usa ~380 MB dos 512 MB. Durante o sync a API já responde, mas a busca volta vazia.
4. **Conferir as URLs:** abra o static site. Se a busca mostrar erro de conexão, compare as URLs reais dos dois serviços com as variáveis do passo 2. `QCLI_API_BASE_URL` entra no build: depois de trocá-la, faça *Manual Deploy* → *Clear build cache & deploy* no `mtg-card-search-web`. `CORS_ALLOWED_ORIGINS` vale no próximo restart do backend.

## Como verificar

```bash
curl https://mtg-card-search-lt1p.onrender.com/actuator/health          # {"status":"UP",…}
curl "https://mtg-card-search-lt1p.onrender.com/api/cards/search?q=lightning%20bolt&size=1"
```

No site: busque uma carta, abra o detalhe e recarregue a página (o `/cards/<id>` precisa voltar, não dar 404). Confira também a atribuição ao Scryfall no rodapé.

## Banco: plano pago

O banco está no plano `0.1c-256mb`, com 1 GB de disco (`diskSizeGB`), desde 2026-10-14. O gratuito expirava 30 dias após a criação e não tinha backup: o catálogo se reconstrói com o sync, mas o histórico de preço (`price_history`) e o feedback dos usuários (tarefa 29) não. Confira no painel do banco se os backups estão ligados. Depois do primeiro sync, o banco ocupa ~86 MB; quem mais cresce é o `price_history` (~30 mil linhas/dia, ver `arquitetura.md` §6), então confira o uso do disco no painel de tempos em tempos.

## Limites do plano gratuito (serviços)

Conferidos na documentação do Render em 2026-10-08:

- **O backend hiberna após 15 min sem tráfego.** A primeira requisição depois disso espera a aplicação subir (~1 min ao todo). Hibernado, o sync diário (`SYNC_CRON`) não roda. Por isso `SYNC_RUN_ON_STARTUP=true`: a cada vez que acorda, o backend confere se o Scryfall publicou um bulk novo e só baixa se mudou.
- **0,1 CPU:** depois de aquecida, a API responde em 0,01–0,2 s. As primeiras requisições após subir levam 1–2 s.
- O static site não hiberna.

Para tirar o backend do gratuito (PRD §7, no lançamento), troque `plan: free` no `render.yaml`. O menor plano pago de web service é `0.5c-512mb`; confira os preços em [render.com/pricing](https://render.com/pricing). Com o backend pago, o sync diário volta a rodar no horário e `SYNC_RUN_ON_STARTUP` pode voltar a `false`.

## Testar a imagem localmente

Simula a instância gratuita (512 MB, 0,1 CPU) contra o Postgres do compose, com um banco novo:

```bash
docker build -t mtg-card-search:local .
docker compose exec postgres psql -U searchcard -c "CREATE DATABASE searchcard_render"
docker run --rm --network host --memory=512m --cpus=0.1 -e PORT=10000 \
  -e DATABASE_URL=postgresql://searchcard:searchcard@localhost:5432/searchcard_render \
  -e SYNC_RUN_ON_STARTUP=true mtg-card-search:local
```

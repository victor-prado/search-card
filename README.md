<p align="center">
  <img src="docs/marca/png/logo-mana-bem.png" alt="Mana Bem" width="396">
</p>

<p align="center"><strong>Pra você mandar bem no Magic.</strong><br>
Busca de cartas de Magic: The Gathering pensada para quem joga no Brasil, também em português.</p>

<p align="center"><a href="https://manabem.com.br"><strong>manabem.com.br</strong></a> · em beta, com usuários reais</p>

---

## O que é

Consultar uma carta de Magic hoje passa por sites em inglês, cheios de anúncios ou com sintaxe própria, e quem joga no Brasil lembra muitas cartas pelo nome em português e não acha por ele. O Mana Bem é uma PWA, feita para o celular, que resolve isso:

- **Busca pelo nome ou pelo texto da carta, em inglês ou português**, sem acento e tolerante a erro de digitação ("raio" acha Lightning Bolt, "contramagica" acha Counterspell).
- **Filtros** por cor, identidade de cor (Commander), tipo, valor de mana, raridade e formato.
- **Detalhe da carta:** texto Oracle e o texto impresso em português, faces das cartas de duas faces, legalidade nos formatos, notas de regras da Wizards, as impressões de cada carta e o preço estimado em reais.
- **Em torneios:** em quantos decks do Magic Online (Pauper e Modern) a carta aparece, e a página de cada deck.
- **Grátis, sem anúncio e sem conta.** Não guarda dado pessoal: as métricas de uso são só totais.

Uma carta é um resultado: a busca devolve cartas, não impressões. Só a tradução oficial da Wizards, nunca tradução automática.

## Por dentro

| | |
|---|---|
| **Backend** | Kotlin + Spring Boot 4, Spring Data JPA, Flyway |
| **Banco** | PostgreSQL 16+ com `pg_trgm` e `unaccent`: a busca bilíngue responde na casa dos 20 ms ([medições](docs/performance.md)) |
| **Frontend** | Quasar (Vue 3 + TypeScript), PWA que funciona em conexão ruim |
| **Dados** | Sync diário dos *bulk files* do [Scryfall](https://scryfall.com) em streaming (o All Cards tem 3 GB aberto), cotação do dólar pela PTAX do Banco Central e as listas de decks do Magic Online. A busca do usuário nunca chama serviço externo |
| **Qualidade** | Testes de backend com Postgres real, Vitest, E2E com Playwright no desktop e no celular, e acessibilidade (WCAG 2.1 AA, axe-core) em todas as telas |
| **Entrega** | CI no GitHub Actions a cada push; deploy no Render só com o CI verde, passando antes por um ambiente de homologação |

## Como o projeto é feito

Cada funcionalidade começa como uma **proposta escrita**, com o problema, as alternativas e a decisão, antes de virar código: estão em [`docs/produto/propostas/`](docs/produto/propostas/), sob a [visão do produto](docs/produto/visao.md). A [arquitetura](arquitetura.md) descreve como o sistema é hoje, e as decisões de tela seguem um [mockup](docs/mockup/mockup.html) e uma [identidade visual](docs/marca/README.md) próprios.

O desenvolvimento é feito com o [Claude Code](https://claude.com/claude-code) como par de programação: eu defino o produto, escrevo e aprovo as propostas, tomo as decisões e reviso; ele escreve boa parte do código comigo. As instruções que ele segue estão no [`CLAUDE.md`](CLAUDE.md), e as tarefas, no Taskmaster (`.taskmaster/`).

Feito por **Victor do Prado Rosa** — [LinkedIn](https://www.linkedin.com/in/victor-do-prado-rosa-1129b5102/). Mana Bem é um projeto de fã, não oficial: Magic: The Gathering é da Wizards of the Coast, e os dados e imagens das cartas vêm do Scryfall.


## Configurando o ambiente de desenvolvimento

Este guia parte do zero: não assume nada instalado além de um terminal. Os comandos são para **Linux** (testado no Ubuntu). No **macOS** eles funcionam igual, trocando `apt` por [Homebrew](https://brew.sh). No **Windows**, instale o [WSL2 com Ubuntu](https://learn.microsoft.com/windows/wsl/install) e siga o guia dentro do terminal do Ubuntu.

### Visão geral do que você vai instalar

| Ferramenta | Para quê |
|---|---|
| Git | Baixar o código e versionar mudanças |
| JDK 21 (via SDKMAN) | Compilar e rodar o backend Kotlin/Spring |
| Docker + Docker Compose | Rodar o PostgreSQL localmente, sem instalá-lo na máquina |
| Node.js (via nvm) | Rodar o frontend Quasar e as ferramentas de IA |
| IntelliJ IDEA | Editor/IDE recomendado |
| Claude Code | Assistente de IA no terminal usado no desenvolvimento |
| Taskmaster | Gerenciador de tarefas do projeto (lê/escreve em `.taskmaster/`) |
| Context7 (opcional) | Documentação atualizada de bibliotecas para o Claude Code |

### 1. Git

```bash
sudo apt update
sudo apt install -y git curl zip unzip
git config --global user.name "Seu Nome"
git config --global user.email "seu@email.com"
```

Para enviar código ao GitHub, configure uma chave SSH: [guia do GitHub](https://docs.github.com/authentication/connecting-to-github-with-ssh).

### 2. Baixar o projeto

```bash
git clone git@github.com:victor-prado/search-card.git
# ou, sem chave SSH: git clone https://github.com/victor-prado/search-card.git
cd search-card
```

Todos os comandos a partir daqui são executados **dentro da pasta `search-card`**.

### 3. Java (JDK 21)

O [SDKMAN](https://sdkman.io) instala e alterna versões do Java sem mexer no sistema:

```bash
curl -s "https://get.sdkman.io" | bash
# feche e abra o terminal
sdk install java 21-tem
java -version          # deve mostrar 21.x
```

Você **não** precisa instalar o Gradle: o projeto usa o *Gradle Wrapper* (`./gradlew`), que baixa a versão certa sozinho.

### 4. Docker

Siga o guia oficial para a sua distribuição — [Docker Engine no Ubuntu](https://docs.docker.com/engine/install/ubuntu/) (ou o [Docker Desktop](https://docs.docker.com/desktop/) no macOS/Windows). Depois, para usar o Docker sem `sudo`:

```bash
sudo usermod -aG docker $USER
# saia da sessão e entre de novo (ou reinicie)
docker run hello-world   # testa a instalação
docker compose version   # o Compose já vem junto
```

### 5. Node.js (via nvm)

```bash
curl -o- https://raw.githubusercontent.com/nvm-sh/nvm/master/install.sh | bash
# feche e abra o terminal
nvm install --lts
node -v
```

### 6. Variáveis de ambiente (`.env`)

Segredos e configurações locais ficam em um arquivo `.env`, que **nunca** vai para o git. O repositório traz um modelo:

```bash
cp .env.example .env
```

Abra o `.env` e preencha:

- **Postgres (`POSTGRES_*`):** os valores padrão já funcionam para desenvolvimento local.
- **Aplicação (`SCRYFALL_USER_AGENT`, `SYNC_*`, `CORS_ALLOWED_ORIGINS`):** os valores padrão também funcionam; veja o passo 9 para o sync.
- **Chaves de IA (`*_API_KEY`):** usadas só pelo Taskmaster. Basta preencher as dos provedores configurados em `.taskmaster/config.json` (no mínimo `ANTHROPIC_API_KEY`, obtida em [console.anthropic.com](https://console.anthropic.com)). As demais podem ficar vazias.

> Peça os valores reais a quem mantém o projeto ou guarde os seus num gerenciador de senhas. Nunca cole chaves em issues, commits ou chats.

### 7. Banco de dados

> Cola completa de comandos (preparar a máquina, consultar, zerar, problemas comuns): [`docs/banco-local.md`](docs/banco-local.md).

```bash
docker compose up -d     # sobe o Postgres em segundo plano
docker compose ps        # confere se está "running"
docker compose down      # para (os dados ficam salvos no volume)
```

Na primeira vez, o container cria dois bancos: `searchcard` (o da aplicação) e `searchcard_test` (usado só pelo `./gradlew test`, para os testes nunca mexerem nos seus dados).

O banco é só um cache dos dados do Scryfall: se algo der errado, `docker compose down -v` apaga tudo e o próximo sync reconstrói.

### 8. Backend

```bash
./gradlew bootRun        # sobe a API em http://localhost:8080
./gradlew test           # roda os testes
```

As migrações do banco (Flyway, em `src/main/resources/db/migration/`) são aplicadas automaticamente quando a aplicação sobe. Os testes precisam do Postgres no ar (passo 7).

Teste de carga (k6 via Docker, com o catálogo carregado — passo 9): `docker run --rm -i --network host -e API=http://localhost:8080 grafana/k6:1.3.0 run - < perf/search-load.js`. Medições e metas em [`docs/performance.md`](docs/performance.md).

### 9. Carregar as cartas (sync do Scryfall)

O banco começa vazio. As cartas vêm do arquivo *Oracle Cards* que o Scryfall publica diariamente — uma linha por carta, cerca de 35 mil. Com o Postgres no ar:

```bash
SYNC_RUN_ON_STARTUP=true ./gradlew bootRun
```

A aplicação sobe, baixa o arquivo (~25 MB) e grava as cartas e as faces em uns 15 segundos. Acompanhe no log:

```text
Syncing Oracle Cards updated at 2026-10-07T09:01:59.955Z from https://data.scryfall.io/...
Oracle Cards sync finished: Completed(cardsUpserted=34665, cardsSkipped=4043, ...)
```

Depois disso a aplicação continua rodando; pare com `Ctrl+C`. Para conferir:

```bash
docker compose exec postgres psql -U searchcard -d searchcard -c 'SELECT count(*) FROM cached_cards'
```

- Precisa de acesso à internet (`api.scryfall.com` e `data.scryfall.io`); a busca do usuário nunca chama o Scryfall, só o sync.
- Rodar de novo só baixa algo se o Scryfall publicou um arquivo novo; o último sync fica registrado na tabela `sync_runs`.
- Sem `SYNC_RUN_ON_STARTUP=true`, o sync roda sozinho uma vez por dia, no horário de `SYNC_CRON` (padrão: 6h), enquanto a aplicação estiver no ar.
- `cardsSkipped` são objetos que não são cartas de jogo (tokens, art series, emblemas…), deixados de fora de propósito.

### 10. Frontend

Com o backend no ar (passo 8):

```bash
cd frontend
npm install
npm run dev              # abre o app em http://localhost:9000 com recarga automática
npm run test:e2e         # testes E2E no navegador (API simulada; não precisa do backend)
```

Scripts, variáveis e build da PWA: [`frontend/README.md`](frontend/README.md).

### 11. IDE (IntelliJ IDEA)

1. Instale o [IntelliJ IDEA](https://www.jetbrains.com/idea/download/) (a [JetBrains Toolbox](https://www.jetbrains.com/toolbox-app/) facilita atualizações).
2. **File → Open** e escolha a pasta `search-card`. O IntelliJ detecta o projeto Gradle e baixa as dependências.
3. Em **File → Project Structure → SDK**, selecione o JDK 21 instalado pelo SDKMAN (`~/.sdkman/candidates/java/`).
4. Opcional: ative o **Settings Sync** (ícone de engrenagem → *Settings Sync*) para ter as mesmas configurações de IDE em todas as suas máquinas. A pasta `.idea/` não é versionada.

---

## Ferramentas de IA

O projeto é desenvolvido com o **Claude Code** e o **Taskmaster**. Elas são opcionais para quem só quer rodar o código, mas recomendadas para trabalhar do mesmo jeito.

### Claude Code

```bash
curl -fsSL https://claude.ai/install.sh | bash
claude                   # na pasta do projeto; faça login na primeira execução
```

Ao abrir na pasta do projeto, o Claude Code lê automaticamente:

- **`CLAUDE.md`** — instruções do projeto (escopo, stack, convenções), que referenciam a visão do produto (`docs/produto/visao.md`) e o `arquitetura.md`.
- **`.mcp.json`** — servidores MCP do projeto. Na primeira vez ele pergunta se você confia neles; aprove o `taskmaster-ai`.

Mais em [docs.claude.com/claude-code](https://docs.claude.com/en/docs/claude-code/overview).

### Taskmaster

As tarefas do projeto ficam versionadas em `.taskmaster/tasks/`, e a configuração (modelos de IA usados) em `.taskmaster/config.json` — **não é preciso rodar `task-master init`**: ao clonar, você já tem tudo.

Há duas formas de usar, e elas se complementam:

- **Dentro do Claude Code (MCP):** já configurado pelo `.mcp.json`; nada a instalar. Basta pedir em linguagem natural ("qual a próxima tarefa?", "marque a tarefa 3 como concluída").
- **No terminal (CLI):**

  ```bash
  npm install -g task-master-ai
  task-master list                                 # lista as tarefas
  task-master next                                 # mostra a próxima tarefa a fazer
  task-master show 3                               # detalhes da tarefa 3
  task-master set-status --id=3 --status=done      # atualiza o status
  ```

Em ambos os casos as chaves de API vêm do `.env` (passo 6).

Como as tarefas estão no git, **faça `git pull` antes de começar e commite as mudanças em `.taskmaster/tasks/`** junto com o código, para que outras máquinas vejam o mesmo estado.

### Context7 (opcional)

Servidor MCP que dá ao Claude Code documentação atualizada de bibliotecas (Spring Boot, Quasar, etc.). Ele já está declarado no `.mcp.json` do repositório; a chave, que é pessoal, vem da variável de ambiente `CONTEXT7_API_KEY` e nunca entra no git. A chave é gratuita em [context7.com](https://context7.com).

- **Na sua máquina:** exporte a variável no shell (ex.: `export CONTEXT7_API_KEY=...` no `~/.bashrc`). Sem ela o Context7 funciona sem chave, com limite de uso menor.
- **Nas sessões do Claude Code na nuvem:** nas configurações do ambiente, crie a variável `CONTEXT7_API_KEY` e libere `mcp.context7.com` no acesso à rede, mantendo marcada a opção que inclui os gerenciadores de pacotes (sem ela o Gradle, o npm e o Taskmaster deixam de funcionar).

O `CLAUDE.md` já instrui o Claude Code a consultar o Context7 sempre que o assunto for uma biblioteca ou ferramenta; sem ele disponível, o Claude Code simplesmente segue sem essa consulta.

---

## Fluxo de trabalho

- **`main` é o branch estável** (é dele que o Render faz deploy). Trabalhe em branches: `git switch -c feat/nome-da-feature`. Depois do merge na `main`, apague a branch (local e no GitHub).
- **Antes de criar uma migração** do Flyway, faça `git pull` — os números de versão (`V1__`, `V2__`…) são compartilhados e não podem colidir.
- **Nunca edite uma migração que já foi aplicada**; crie uma nova.
- **Nunca commite o `.env`** (o `.gitignore` já impede).

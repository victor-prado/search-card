# search-card

Busca e consulta de cartas de Magic: The Gathering — oracle text, imagem e preço representativos, legalidade em todos os formatos e tendência de preço. Uma carta, um resultado; sem conta, sem anúncios. Dados do [Scryfall](https://scryfall.com).

- **Backend:** Kotlin + Spring Boot 4.x, PostgreSQL 16+ (`pg_trgm`), Flyway
- **Frontend:** Quasar (Vue 3 + TypeScript), PWA

Requisitos em [PRD.md](PRD.md) · arquitetura em [arquitetura.md](arquitetura.md).

> **Em desenvolvimento:** o backend já compila, mas ainda não tem funcionalidades. Os passos marcados com 🚧 dependem de arquivos que ainda não foram criados (`frontend/`).

---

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
- **Chaves de IA (`*_API_KEY`):** usadas só pelo Taskmaster. Basta preencher as dos provedores configurados em `.taskmaster/config.json` (no mínimo `ANTHROPIC_API_KEY`, obtida em [console.anthropic.com](https://console.anthropic.com)). As demais podem ficar vazias.

> Peça os valores reais a quem mantém o projeto ou guarde os seus num gerenciador de senhas. Nunca cole chaves em issues, commits ou chats.

### 7. Banco de dados

> Cola completa de comandos (preparar a máquina, consultar, zerar, problemas comuns): [`docs/banco-local.md`](docs/banco-local.md).

```bash
docker compose up -d     # sobe o Postgres em segundo plano
docker compose ps        # confere se está "running"
docker compose down      # para (os dados ficam salvos no volume)
```

O banco é só um cache dos dados do Scryfall: se algo der errado, `docker compose down -v` apaga tudo e o próximo sync reconstrói.

### 8. Backend

```bash
./gradlew bootRun        # sobe a API em http://localhost:8080
./gradlew test           # roda os testes
```

As migrações do banco (Flyway, em `src/main/resources/db/migration/`) são aplicadas automaticamente quando a aplicação sobe.

### 9. Frontend 🚧

```bash
cd frontend
npm install
npx quasar dev           # abre o app no navegador com recarga automática
```

### 10. IDE (IntelliJ IDEA)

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

- **`CLAUDE.md`** — instruções do projeto (escopo, stack, convenções), que referenciam o `PRD.md` e o `arquitetura.md`.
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

Servidor MCP que dá ao Claude Code documentação atualizada de bibliotecas (Spring Boot, Quasar, etc.). Como usa uma chave pessoal, é configurado por usuário, não no repositório:

```bash
claude mcp add --scope user --transport http context7 https://mcp.context7.com/mcp \
  --header "CONTEXT7_API_KEY: <sua-chave>"
```

A chave é gratuita em [context7.com](https://context7.com). O `CLAUDE.md` já instrui o Claude Code a consultar o Context7 sempre que o assunto for uma biblioteca ou ferramenta; sem ele configurado, o Claude Code simplesmente segue sem essa consulta.

---

## Fluxo de trabalho

- **`main` é o branch estável** (é dele que o Render faz deploy). Trabalhe em branches: `git checkout -b feature/nome-da-feature`.
- **Antes de criar uma migração** do Flyway, faça `git pull` — os números de versão (`V1__`, `V2__`…) são compartilhados e não podem colidir.
- **Nunca edite uma migração que já foi aplicada**; crie uma nova.
- **Nunca commite o `.env`** (o `.gitignore` já impede).

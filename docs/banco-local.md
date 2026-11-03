# Banco local — cola de comandos

Postgres 17 via Docker Compose (`docker-compose.yml` na raiz). Rode tudo **na raiz do repo**.
Usuário, senha e banco: `searchcard` (vêm do `.env`; sem `.env`, valem os mesmos padrões).

## Preparar a máquina (uma vez só)

```bash
sudo apt install docker-compose-v2   # "docker compose" (v2); o docker-compose 1.x não funciona no Ubuntu 24.04
sudo usermod -aG docker $USER        # usar o Docker sem sudo
# saia da sessão e entre de novo (ou reinicie) — e reabra o Claude Code depois disso
docker compose version               # confere
```

> Estar no grupo `docker` equivale, na prática, a ter acesso de root na máquina.

## Dia a dia

```bash
docker compose up -d                 # sobe o Postgres em segundo plano
docker compose ps                    # status — espere aparecer "healthy"
docker compose logs -f postgres      # acompanha o log (Ctrl+C sai)
docker compose down                  # para (os dados ficam no volume)
```

## Criar / atualizar as tabelas

As tabelas vêm das migrações Flyway em `src/main/resources/db/migration/`, aplicadas quando a aplicação sobe:

```bash
./gradlew bootRun                    # com o banco no ar; o log mostra o Flyway aplicando as migrações
```

Não crie tabelas à mão com `psql`: o Flyway não saberia delas e falharia ao subir.

## Carregar as cartas (sync do Scryfall)

```bash
SYNC_RUN_ON_STARTUP=true ./gradlew bootRun   # baixa o bulk Oracle Cards e grava ~35 mil cartas (~15 s)
```

Rodar de novo só baixa algo se o Scryfall publicou um bulk novo (o último sync fica em `sync_runs`).
Sem a variável, o sync roda só no horário de `SYNC_CRON` (padrão: 6h).

## Banco de testes

`./gradlew test` usa o banco `searchcard_test`, no mesmo container, para nunca mexer no catálogo de
desenvolvimento. Ele é criado automaticamente quando o volume é novo (`docker/postgres/create-test-db.sql`).
Se o seu volume é anterior a isso (o teste falha com `database "searchcard_test" does not exist`):

```bash
docker compose exec postgres psql -U searchcard -d searchcard -c 'CREATE DATABASE searchcard_test'
```

## Consultar o banco

```bash
docker compose exec postgres psql -U searchcard -d searchcard           # abre o psql (\q sai)
docker compose exec postgres psql -U searchcard -d searchcard -c '\dt'  # lista as tabelas
docker compose exec postgres psql -U searchcard -d searchcard -c 'SELECT version, description, success FROM flyway_schema_history'
```

Esperado após as migrações: `cached_cards`, `card_faces`, `sync_runs`, as tabelas das traduções, das notas de regras, das cotações, do feedback e das métricas de uso, e `flyway_schema_history`.

De um cliente gráfico (DBeaver, IntelliJ): `jdbc:postgresql://localhost:5432/searchcard`, usuário e senha `searchcard`.

## Zerar tudo

```bash
docker compose down -v               # apaga o volume com todos os dados
docker compose up -d && ./gradlew bootRun   # recria o banco e as tabelas
```

Sem problema: o banco local é um cache do Scryfall e o sync o reconstrói. O feedback e as métricas gravados localmente são só de teste.

## Problemas comuns

| Sintoma | Causa / solução |
|---|---|
| `permission denied ... docker.sock` | Usuário fora do grupo `docker` — ver "Preparar a máquina" e entrar na sessão de novo |
| `unknown shorthand flag: 'd'` ou `'q'` | Falta o Compose v2 — `sudo apt install docker-compose-v2` |
| `ModuleNotFoundError: No module named 'distutils'` | Você rodou o `docker-compose` antigo (com hífen); use `docker compose` |
| `port is already allocated` (5432) | Já há um Postgres na máquina — pare-o ou mude `POSTGRES_PORT` no `.env` |
| `Connection to localhost:5432 refused` no `bootRun` | O banco não está no ar — `docker compose up -d` |

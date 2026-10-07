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

## Consultar o banco

```bash
docker compose exec postgres psql -U searchcard -d searchcard           # abre o psql (\q sai)
docker compose exec postgres psql -U searchcard -d searchcard -c '\dt'  # lista as tabelas
docker compose exec postgres psql -U searchcard -d searchcard -c 'SELECT version, description, success FROM flyway_schema_history'
```

Esperado após a V1: `cached_cards`, `card_faces`, `price_history` e `flyway_schema_history`.

De um cliente gráfico (DBeaver, IntelliJ): `jdbc:postgresql://localhost:5432/searchcard`, usuário e senha `searchcard`.

## Zerar tudo

```bash
docker compose down -v               # apaga o volume com todos os dados
docker compose up -d && ./gradlew bootRun   # recria o banco e as tabelas
```

Sem problema: o banco é só um cache do Scryfall e o sync o reconstrói. O único dado que se perde é o histórico de preços (`price_history`).

## Problemas comuns

| Sintoma | Causa / solução |
|---|---|
| `permission denied ... docker.sock` | Usuário fora do grupo `docker` — ver "Preparar a máquina" e entrar na sessão de novo |
| `unknown shorthand flag: 'd'` ou `'q'` | Falta o Compose v2 — `sudo apt install docker-compose-v2` |
| `ModuleNotFoundError: No module named 'distutils'` | Você rodou o `docker-compose` antigo (com hífen); use `docker compose` |
| `port is already allocated` (5432) | Já há um Postgres na máquina — pare-o ou mude `POSTGRES_PORT` no `.env` |
| `Connection to localhost:5432 refused` no `bootRun` | O banco não está no ar — `docker compose up -d` |

# 002 — Cartas em português

**Status:** lançada (2026-10, tarefas 34–41). Escrita depois, a partir do PRD v4 §3.5.

## O problema

Quem joga no Brasil conhece muitas cartas pelo nome em português e não as achava por ele; e quem lê
melhor em português só tinha o texto em inglês.

## Evidência

Intuição de quem joga no Brasil; 73% do catálogo tem impressão oficial em português (medido em
2026-10-15).

## A menor versão

- Busca pelo nome em português, sem diferenciar acentos ("raio" acha Lightning Bolt).
- Busca pelo texto impresso em português ("compre um card"), todos os termos num idioma só.
- No detalhe, um seletor Inglês / Português com o nome, o tipo e o texto impressos e, quando o
  Scryfall tem uma real, a imagem da impressão em português, com o artista dela.
- Uma tradução por carta: a melhor impressão em português que o Scryfall tem.

## Como saber se deu certo

Buscas por nomes em português encontram a carta; o seletor é usado. (Ainda não medido — ver a
[proposta 003](003-metricas-de-uso.md).)

## Fora desta proposta

Outros idiomas; tradução das cartas sem impressão em português; trocar a interface de idioma.

## Princípios da visão

- Princípio 1: a tradução é um atributo da carta, não uma impressão — continua um resultado por carta.
- Princípio 2: só o texto impresso oficial. A tradução automática do Oracle foi considerada e
  descartada: o app passaria a gerar texto de carta, e um erro pode enganar numa regra.

## Decisões

- **Texto impresso não é Oracle:** pode ser anterior a erratas. O detalhe começa em inglês e, em
  português, avisa; o Oracle continua a um clique.
- **Carta sem impressão em português:** tudo em inglês, com um aviso. O Scryfall não tem impressão em
  português depois de *Modern Horizons 3* (junho de 2024), então a cobertura vai cair com o tempo.
- **Sync separado e no máximo semanal** do bulk All Cards (~400 MB), para não pesar no sync diário do
  catálogo. Detalhes na [arquitetura](../../../arquitetura.md) §4.5.1.

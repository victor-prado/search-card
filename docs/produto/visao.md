# Visão do produto — Mana Bem

> A referência de produto do projeto. Muda pouco, e de propósito: cada feature nova entra como uma
> [proposta](README.md), não como uma edição aqui. Este documento só muda quando um princípio ou o
> escopo muda, e então diz o que mudou e por quê. Substituiu o [PRD v4](historico/prd-v4.md) em
> 2026-10-20.

## Para quem é

Para quem joga Magic: The Gathering no Brasil e quer consultar uma carta rápido: o que ela faz,
quanto custa mais ou menos e em que formatos pode ser usada. Também em português, quando a carta
foi impressa assim.

## O problema

Consultar uma carta hoje passa por sites em inglês, cheios de anúncios ou feitos para quem já sabe
exatamente o que procura (a busca do Scryfall é ótima, mas tem sintaxe própria). Quem joga no Brasil
lembra muitas cartas pelo nome em português e não acha por ele.

## O que o Mana Bem é hoje

Uma busca de cartas e uma página de detalhe, numa PWA que funciona bem no celular:

- busca pelo nome, em inglês ou em português, tolerante a erro de digitação, e pelo texto da carta;
- filtros por cor, identidade de cor, tipo, valor de mana, raridade e formato;
- detalhe com texto Oracle (e o texto impresso em português, quando existe), faces das cartas de
  duas faces, preço estimado e a legalidade em cada formato, e a escolha entre as impressões da
  carta;
- os decks de torneio do Magic Online (Pauper e Modern) e do Commander competitivo (cEDH, pelo
  TopDeck.gg): no detalhe, em quantos decks das últimas 4 semanas a carta aparece (no Commander, também
  como comandante e com que comandantes), e uma página para cada deck, só de leitura;
- um canal de feedback anônimo ("Opine").

Está em **beta**, com as primeiras pessoas usando.

## Princípios

Valem para qualquer feature, nova ou antiga. Uma proposta que contrarie um deles precisa dizer
por que, e mudar este documento junto.

1. **Uma carta = um resultado.** A busca devolve cartas, não impressões. Cada carta tem uma imagem
   e um preço representativos; no detalhe, dá para trocar pela imagem e pelo preço de outra
   impressão, mas o texto e a legalidade são sempre os da carta.
2. **Só tradução oficial.** O português é o que foi impresso pela Wizards. Nada de tradução
   automática: um texto errado pode enganar numa regra.
3. **Grátis e sem anúncio.** Consultar cartas não custa nada, sem limite.
4. **Sem dado pessoal que não seja preciso.** Hoje não guardamos nenhum: não há conta, o feedback
   não guarda e-mail nem IP, e as métricas de uso são só totais, sem nada que identifique a pessoa
   ([`docs/uso.md`](../uso.md)). Se contas vierem, guardam só o que a feature precisa.
5. **Rápido e leve no celular.** A busca responde em menos de um segundo e o app funciona numa
   conexão ruim.
6. **Respeito ao Scryfall e à Wizards.** Atribuição visível, imagens sem alteração, crédito do
   artista, preço sempre como estimativa; a busca do usuário nunca chama o Scryfall.

## O que está fora, por enquanto

Esta é a visão de hoje; o uso real pode mudá-la. Cada item volta a ser discutido por uma proposta.

**Ainda não** — devem vir, quando o básico estiver firme e o uso pedir:

- **Contas e login** ([proposta 004](propostas/004-contas.md)) — base para as duas seguintes.
- **Gerenciar a coleção** ([proposta 005](propostas/005-colecao.md)).
- **Gerenciar decks** ([proposta 006](propostas/006-decks.md)).
- **Monetização** — só depois de contas, e nunca cobrando pela consulta de cartas (princípio 3).

**Não**, a não ser que o feedback mostre o contrário:

- **Filtro por edição e uma linha por impressão na busca** — contrariam o princípio 1. (Ver as
  impressões no detalhe entrou pela [proposta 015](propostas/015-impressoes-no-detalhe.md).)
- **Buscas salvas** — uma busca já é um link que pode ser guardado ou compartilhado.
- **Spring Security** — sem contas, não há o que proteger. Volta a ser avaliado junto com a
  proposta de contas, que quase certamente vai precisar dele (ou de algo equivalente).

## Como saber se está dando certo

- **Gente voltando:** quem usa uma semana volta na seguinte.
- **Mais gente usando:** o número de pessoas por semana cresce.

Os dois são medidos sem coletar dado pessoal (princípio 4) pelas métricas de uso
([proposta 003](propostas/003-metricas-de-uso.md)), num resumo que sai toda segunda; o
comportamento ([proposta 008](propostas/008-metricas-de-comportamento.md)) mostra onde melhorar. O
feedback do "Opine" e o que se ouve de quem usa continuam valendo.

## Histórico

- **2026-12-09** — "O que o Mana Bem é hoje": entram os decks de Commander competitivo (cEDH) do
  TopDeck.gg ([proposta 017](propostas/017-commander-competitivo-topdeck.md)), de torneios com 16 ou
  mais jogadores, das últimas 4 semanas, públicos e só de leitura, sem o nome de quem jogou. Não mexe
  no "Ainda não": gerenciar os próprios decks continua sendo a proposta 006. Por quê: o Commander é o
  formato mais jogado no Brasil, e o Magic Online não tem as listas dele.

- **2026-12-01** — "O que o Mana Bem é hoje": entram os decks de torneio do Magic Online
  ([proposta 016](propostas/016-decks-de-torneio.md)), públicos e só de leitura, sem o nome de quem
  jogou. Não mexe no "Ainda não": gerenciar os próprios decks continua sendo a proposta 006, com contas.
  Por quê: saber se uma carta é jogada, e em quê, é uma consulta comum de quem joga, e hoje leva a
  sites em inglês e com anúncios.

- **2026-11-30** — princípio 1, "O que o Mana Bem é hoje" e o "Não": o detalhe passa a deixar
  escolher a impressão ([proposta 015](propostas/015-impressoes-no-detalhe.md)), e o navegador de
  impressões sai do "Não". A busca continua com uma carta por resultado; o filtro por edição
  continua fora. Por quê: ver a arte de outra edição, as edições em português e a versão mais barata
  é uma consulta comum de quem joga, e cabe no detalhe sem mudar a busca.

- **2026-11-03** — "O que o Mana Bem é hoje": o detalhe mostra só o preço de hoje, sem a
  tendência ([proposta 010](propostas/010-sem-historico-de-preco.md)): o gráfico não mostrou uso e o
  histórico é o que mais cresce no banco.
- **2026-10-21** — princípio 4 e "Como saber se está dando certo": o app passa a contar visitas,
  buscas e comportamento, só em totais (propostas 003 e 008).
- **2026-10-20** — esta visão substitui o PRD v4. Contas, coleção, decks e monetização passam de
  "cortados" para "ainda não"; o resto do escopo do PRD continua. As decisões técnicas do PRD
  (stack, schema, hospedagem) estão na [arquitetura](../../arquitetura.md).

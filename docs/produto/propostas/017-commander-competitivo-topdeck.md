# 017 — Commander competitivo (TopDeck.gg)

**Status:** aprovada

## O problema

Commander é o formato mais jogado no Brasil, e a seção "Em torneios" ([proposta 016](016-decks-de-torneio.md))
só mostra Pauper e Modern, porque o Magic Online não publica listas de Commander. Quem joga cEDH
(Commander competitivo) e quer saber se uma carta é jogada, e com quais comandantes, precisa ir a
sites como o EDHTop16, em inglês.

## Evidência

- Pedido do autor (2026-12-02), depois do lançamento da proposta 016: ter mais fontes de decks, como
  o mtgdecks.net tem.
- Commander abre a lista de formatos do detalhe (`FORMATS`) porque é o mais jogado no Brasil.
- Ainda não há feedback do "Opine" pedindo isso, nem dados de uso da seção "Em torneios" — o
  critério da 016 só é medido um mês depois do lançamento (ver "Decisões").

## A fonte

O [TopDeck.gg](https://topdeck.gg) é uma plataforma de torneios usada pela maior parte do cEDH
competitivo. Tem uma API REST pública ([documentação](https://topdeck.gg/api/docs),
[v2](https://topdeck.gg/docs/tournaments-v2)) que devolve a classificação e as listas dos torneios
encerrados, filtrando por jogo, formato e datas. Pelo que a documentação diz:

- é **grátis, com crédito e link visíveis** para o TopDeck.gg em qualquer projeto que a use;
- as listas só aparecem depois que o torneio acaba (ou quando o organizador libera antes);
- há limite de requisições por rota.

O [EDHTop16](https://www.edhtop16.com/about), o ranking de cEDH mais conhecido, usa os dados do
TopDeck.gg e tem uma API GraphQL pública; mas ler direto da fonte é mais simples e não depende de um
intermediário.

Tudo isso precisa ser verificado antes de qualquer código (primeira tarefa): se precisa de chave e
como ela é pedida, os termos, os limites, o formato de uma lista de Commander (comandante,
companheiro, as 99), como os nomes das cartas vêm escritos e o volume de torneios e decks por mês.

## A menor versão

**Na seção "Em torneios" do detalhe**, uma linha de Commander, com o que faz sentido nesse formato.
Num deck de 100 cartas com uma cópia de cada, "3,6 cópias em média" não diz nada, e "% dos decks"
pesa menos do que **com quais comandantes** a carta é jogada:

- "Em 18% dos decks de cEDH", sem a média de cópias;
- os três comandantes que mais a usam ("Mais com: Kinnan, Rograkh e Thrasios, Tymna"), quando a
  carta não é ela própria um comandante;
- quando a carta **é** comandante: em quantos decks ela comanda e a melhor colocação recente;
- os decks recentes, como hoje, com o comandante no lugar do formato.

**Na página do deck**, o comandante (e o parceiro ou companheiro) num cartão no topo, antes do deck
principal, com a imagem. O resto da página continua igual: tipos, preço, prévia, de onde vem a lista
— com o crédito e o link para o torneio no TopDeck.gg.

**Escopo inicial:** só torneios de cEDH (Commander competitivo) com listas públicas, das últimas 4
semanas, como Pauper e Modern.

### Dados

- **Sync:** um job novo, depois do MTGO, pela API (não lendo páginas), com a pausa que os limites
  pedirem. Grava na mesma `tournaments` (`source = 'topdeck'`), `decks` e `deck_cards`; o
  comandante fica marcado na linha da carta (uma coluna nova, numa migração), e o formato é
  `commander`.
- **Nome → carta:** o mesmo `MtgoCardNames`, a conferir com os nomes do TopDeck.gg.
- **Sem dado pessoal:** como na 016, o nome do jogador não é guardado.
- **Volume:** medir na verificação. Um deck de Commander tem ~100 linhas (o triplo de um de Pauper),
  e o limite do Postgres é 1 GB (arquitetura §6); com os ~100 MB previstos para a 016, talvez seja
  preciso uma retenção menor para o cEDH.

## Como saber se deu certo

- Na seção "Em torneios", `deck_open` vindo de cartas de Commander em proporção parecida com a de
  Pauper e Modern (o critério da 016 é 5% das vezes em que a seção aparece).
- `tournament_section_view` com `format=commander` entre as visualizações da seção.
- Se ficar perto de zero, o sync do TopDeck.gg é desligado e as linhas de Commander apagadas.

## Fora desta proposta

- **Commander casual** (o de mesa, de bracket baixo): o TopDeck.gg é sobretudo competitivo, e listas
  de mesa de cozinha não dizem o que "é jogado".
- Página por comandante, ranking de comandantes e estatísticas de vitória (o que o EDHTop16 já faz).
- Outros formatos do TopDeck.gg (os que o MTGO já cobre, ou os de outros jogos).
- Melee.gg (API só por pedido) e LigaMagic (sem API; só com permissão): ficam para outra proposta.
- Agregadores (MTGTop8, MTGGoldfish, mtgdecks.net), como na 016.

## Princípios da visão

- **1. Uma carta = um resultado:** respeitado; a busca não muda.
- **3. Grátis e sem anúncio:** respeitado, e é a condição da API.
- **4. Sem dado pessoal:** respeitado; nada de quem jogou.
- **6. Respeito às fontes:** crédito e link visíveis para o TopDeck.gg, como os termos pedem, além
  do Scryfall.

A visão não muda: Commander competitivo é mais um formato dos decks de torneio que a 016 trouxe.

## Decisões

- **2026-12-02:** proposta criada a pedido do autor, depois de comparar as fontes: o TopDeck.gg tem
  API pública e grátis e cobre o Commander competitivo, que o MTGO não cobre; Melee.gg (API por
  pedido) e LigaMagic (sem API) ficam para depois. O autor pode querer esperar o primeiro mês de uso
  da seção "Em torneios" (o critério da 016) antes de aprovar.
- **2026-12-07:** aprovada pelo autor, com o TopDeck.gg como fonte e só o cEDH, sem esperar o
  primeiro mês de uso da seção "Em torneios". Virou as tarefas 130–138 no Taskmaster. A primeira
  (tarefa 130) confere os termos, a chave, os limites, o formato das listas e o volume antes de
  qualquer código; se o TopDeck.gg não servir, a proposta é descartada com o motivo.
- **2026-12-09, verificação do TopDeck.gg (tarefa 130):**
  - **Acesso:** a API (`https://topdeck.gg/api`, v2) pede uma chave grátis, criada no portal de
    desenvolvedor com a conta do autor, no header `Authorization` sem prefixo; sem ela, `401`. A
    chave fica fora do repositório: no ambiente de desenvolvimento, como segredo de rede, e no
    Render, como variável secreta. Os torneios encerrados vêm de `POST /v2/tournaments` com
    `game`, `format` e datas (`start`/`end` em segundos, ou `last` em dias).
  - **Termos** ([Developer Terms](https://topdeck.gg/developer-terms), de 2026-10-27): a API é
    grátis; os dados públicos dos eventos podem ser mostrados com crédito e link visíveis para o
    TopDeck.gg onde aparecem ("Data provided by TopDeck.gg"); guardar só o que a feature usa e
    "cachear com responsabilidade"; nada de vender os dados, publicidade, perfil de jogador ou
    scraping. Sem sugerir parceria com eles.
  - **Limites:** 5 pedidos por minuto na busca de torneios, 50 na leitura de um torneio e 1 milhão
    de documentos por dia. A busca de 4 semanas de `EDH` tem 80 MB numa resposta só; o sync diário
    pede só os últimos dias.
  - **Formato:** `EDH` é o Commander competitivo (o casual é `Casual EDH`, outro formato). Nem
    todo torneio se chama cEDH: dos 572 com listas em 4 semanas, 334 dizem cEDH no nome.
  - **O que vem:** por torneio, nome, data, número de jogadores e corte; a classificação na ordem
    final (`standings`), com vitórias, empates e derrotas; as listas só depois do fim. Em 68% dos
    jogadores, a lista estruturada (`deckObj`): `Commanders` e `Mainboard`, cada carta com a
    quantidade e o **`oracle_id` do Scryfall** (nenhuma linha sem ele em 800 mil) — não precisa
    casar nomes. `leader` traz o comandante, os parceiros como `"A / B"` em ordem alfabética
    (2.506 dos 8.256 decks). `Stickers` e `Attractions` são ignorados. O nome e o id do jogador,
    a origem da lista (Moxfield) e o endereço do evento são descartados na leitura.
  - **Volume:** em 4 semanas, 572 torneios com listas, 8.256 decks e 800 mil linhas (~100 por
    deck), 7× o MTGO; nos 180 dias da 016, ~750 MB, acima do que cabe no 1 GB.
  - Fixtures anônimas (dois torneios, sem nomes, ids nem local) em `src/test/resources/topdeck/`.
  - Liberados no ambiente de desenvolvimento: `topdeck.gg`, `www.topdeck.gg`.
- **2026-12-09, decisões do autor depois da verificação:** entram os torneios `EDH` com **16 ou
  mais jogadores** (314 torneios e ~7 mil decks em 4 semanas, ~100 MB) e ficam **4 semanas**, o
  período da seção "Em torneios"; depois disso, o link de um deck de cEDH vira "Deck não
  encontrado". O MTGO continua com 180 dias.


# 016 — Decks de torneio

**Status:** ideia

## O problema

Quem joga quer saber se uma carta é jogada de verdade, e em quais decks, antes de comprar ou de
montar um deck. Hoje o Mana Bem mostra o que a carta faz, quanto custa e onde é legal, mas não
mostra se ela é jogada. Para isso a pessoa precisa ir a sites como o mtgdecks.net ou o MTGTop8, em
inglês e com anúncios.

Esta proposta é sobre **decks públicos de torneio**, só para leitura e sem conta. Ela não trata de
montar e guardar os próprios decks, que é a [proposta 006](006-decks.md) e depende de contas (a 006
deixa "deck público" fora dela).

## Evidência

- Pedido do autor (2026-12-01): usa o mtgdecks.net para pesquisar decks e gostaria de ter isso no
  app.
- Ainda não há feedback do "Opine" pedindo isso. A menor versão abaixo serve para medir o
  interesse antes de investir na página de metagame.

## A menor versão

**Dentro do detalhe da carta**, uma seção "Em torneios", abaixo dos formatos:

- Em quais formatos a carta aparece e com que frequência, nas últimas 4 semanas: "Em 23% dos decks
  de Pauper · 3,1 cópias em média". Separa o deck principal do sideboard quando fizer diferença
  ("principalmente no sideboard").
- Até cinco decks recentes com a carta: evento, data e colocação, cada um com um link para a lista.
- Sem dados no período, a seção não aparece. Isso vale para a maioria das cartas.

**Página do deck** (`/decks/:id`): a lista do deck principal e a do sideboard, agrupadas por tipo,
com o custo em símbolos de mana (como na busca) e o preço estimado de cada carta e do deck inteiro,
em reais (proposta 009). Cada carta leva ao detalhe dela. A página traz um link para a fonte
original e o crédito dela.

**Escopo inicial:** uma fonte só e dois formatos. Pauper e Modern são candidatos, porque são muito
jogados no Brasil e têm listas publicadas com frequência. A decisão depende de qual fonte for
viável (ver abaixo).

**Métricas** (lista fechada, proposta 008):

- `deck_open`: abertura da página de um deck, com `from` = `card` quando veio do detalhe.
- `tournament_section_view`: a seção apareceu no detalhe. Serve de denominador para a taxa de
  cliques.

### Dados

- **Fonte:** é a pergunta que decide se a proposta é viável. Antes de qualquer código, verificar os
  termos de uso e a forma de acesso de cada candidata e registrar a decisão em "Decisões":
  - as listas oficiais do MTGO publicadas pela Wizards (desafios e ligas): a candidata mais limpa;
  - Melee.gg e outros sistemas de torneio: conferir se há API e quais são os termos;
  - LigaMagic, que traz torneios brasileiros: só com permissão ou parceria;
  - agregadores como o mtgdecks.net e o MTGTop8: **não**, sem autorização explícita (princípio 6).

  Se nenhuma fonte servir de forma limpa, a proposta é descartada com esse motivo.
- **Sync:** um job próprio no `SyncScheduler`, num `try` próprio e com um novo `kind` em
  `sync_runs`, como os outros. Ele busca só os eventos novos desde o último sucesso. A busca e o
  detalhe nunca chamam a fonte (princípio 6, como o Scryfall).
- **Tabelas novas:**
  - `tournaments`: fonte, id na fonte, nome, formato, data e link;
  - `decks`: torneio, colocação ou campanha, e o nome do arquétipo quando a fonte der;
  - `deck_cards`: deck, `oracle_id` (FK com `ON UPDATE CASCADE`, como as outras), quantidade e se
    está no deck principal ou no sideboard.
- **Nome → carta:** as listas trazem o nome em inglês, que é casado com `cached_cards.name`
  (inclusive as cartas de duas faces escritas só pela frente). As que não casarem são contadas no
  `sync_runs` e descartadas, e o deck fica marcado como incompleto.
- **Sem dado pessoal novo** (princípio 4): o nome do piloto não é guardado. Se a página do deck
  precisar dele, mostra só o que a fonte publica, com o link para ela.
- **Volume:** medir antes de decidir quanto histórico guardar. Um deck tem ~30 linhas distintas, e
  algumas centenas de decks por semana por formato cabem folgado, mas o limite do Postgres é 1 GB
  (arquitetura §6). Proposta inicial: guardar 6 meses e apagar o resto no próprio sync.
- **API:**
  - `GET /api/cards/{id}/tournaments`: a frequência por formato e os decks recentes, pedida pelo
    detalhe depois de carregar (o detalhe não fica mais lento);
  - `GET /api/decks/{id}`: a lista do deck.

## Como saber se deu certo

- `deck_open` em pelo menos 5% das vezes em que a seção aparece, um mês depois do lançamento.
- Se ficar perto de zero, a seção e as tabelas saem (como o histórico de preço na proposta 010).
- Se passar bem disso, vale a página de metagame por formato (ver "Fora desta proposta").
- O detalhe e a busca continuam rápidos (princípio 5): a busca não lê as tabelas novas.

## Fora desta proposta

- **Página de metagame por formato**, com os arquétipos e a participação de cada um, como no
  mtgdecks.net. Vem depois, se a menor versão for usada. Precisa classificar os arquétipos (pelo
  nome da fonte ou por regras de cartas-chave), e essa é a parte mais trabalhosa.
- **Buscar decks** por arquétipo, carta, evento ou piloto.
- Mais fontes e formatos além dos dois iniciais, e torneios de loja enviados pelos usuários.
- Exportar a lista (para o MTGO, o Arena ou texto) e copiar um deck para "meus decks", que depende
  da proposta 006.
- Os decks dentro da busca de cartas: a busca continua devolvendo cartas (princípio 1).

## Princípios da visão

- **1. Uma carta = um resultado:** respeitado. Um deck é uma lista de cartas (`oracle_id`), não de
  impressões, e a busca não muda.
- **3. Grátis e sem anúncio:** respeitado.
- **4. Sem dado pessoal:** respeitado. Não há conta e o nome do piloto não é guardado.
- **5. Rápido e leve:** os dados entram por um sync, e o detalhe pede a seção à parte.
- **6. Respeito às fontes:** estendido às fontes de decks, com uso só onde os termos permitem,
  crédito visível e um link para a origem.

A visão não muda: "deck público" está fora da 006, não no "Não" da visão. Se a proposta for
aprovada, "O que o Mana Bem é hoje" ganha uma linha ao lançar.

## Decisões

- **2026-12-01:** proposta criada a pedido do autor, separada da 006 porque não depende de contas.
  Começa pelo detalhe da carta, e não pela página de metagame, para medir o interesse com pouco
  trabalho. A primeira tarefa, se aprovada, é verificar as fontes.

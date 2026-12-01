# 016 — Decks de torneio

**Status:** lançada (2026-12-01)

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

**Página do deck** (`/decks/:id`): o deck principal num cartão, com as cartas separadas por tipo, e
o sideboard em outro, com o custo em símbolos de mana (como na busca) e o preço estimado de cada carta
e do deck inteiro, em reais (proposta 009). Cada carta leva ao detalhe dela. No desktop, um painel
fixo ao lado da lista mostra a imagem da carta, como no MTGGoldfish e no mtgdecks.net: começa na
carta de onde a pessoa veio e troca quando o mouse passa sobre um nome (ou o teclado chega nele), e
acompanha a rolagem da página. Quando a tela não tem largura para essa coluna ao lado da lista (no
celular, no tablet ou numa janela estreita), não há prévia, e o toque abre o detalhe. A página traz
um link para a fonte original e o crédito dela.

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

### O que se aprendeu

- **O site do MTGO é lento e instável:** de meio segundo a mais de 30 s por página, às vezes mandando
  para o índice uma página que existe. O sync passou a gravar cada evento na hora, a tentar cada
  página duas vezes e a ler de novo nas rodadas seguintes o que falhou, enquanto está nas últimas 4
  semanas. A primeira carga (139 eventos, 3.783 decks) levou 18 minutos, todos de espera pelo site.
- **Os nomes casam quase sempre:** 958 de 960 numa amostra, e nenhuma carta sem par na primeira carga
  real. O MTGO escreve as cartas de duas faces só pela frente, as split com `/` e algumas cartas de
  Universes Beyond com o nome "Universes Within" (`Darval, Whose Web Protects`), que o Scryfall
  resolve pelo nome impresso de uma impressão digital.
- **Mais decks do que o estimado:** as Leagues publicam todo dia, e são ~3,8 mil decks por 4 semanas
  nos dois formatos, não ~2,9 mil; em 6 meses, `deck_cards` deve chegar a ~100 MB.
- **A prévia da carta mudou no mockup:** primeiro uma imagem ao lado do nome; o autor preferiu o padrão
  dos sites de referência, um painel fixo que troca com o mouse, e só quando há largura para ele.

## Fora desta proposta

- **Página de metagame por formato**, com os arquétipos e a participação de cada um, como no
  mtgdecks.net. Vem depois, se a menor versão for usada. Precisa classificar os arquétipos (pelo
  nome da fonte ou por regras de cartas-chave), e essa é a parte mais trabalhosa.
- **Buscar decks** por arquétipo, carta, evento ou piloto.
- Mais fontes e formatos além dos dois iniciais, e torneios de loja enviados pelos usuários.
- Exportar a lista (para o MTGO, o Arena ou texto) e copiar um deck para "meus decks", que depende
  da proposta 006.
- Os decks dentro da busca de cartas: a busca continua devolvendo cartas (princípio 1).
- **O apelido de quem jogou**, que o MTGGoldfish e o mtgdecks.net mostram. É o nome de usuário que o
  próprio MTGO publica, quase sempre um nick, e ajuda a reconhecer jogadores e streamers. Mas é dado
  pessoal (também pela LGPD, mesmo público) e contraria o princípio 4 como ele está escrito hoje.
  Se voltar, uma proposta muda o princípio 4 e traz o apelido só na página do deck, sem busca nem
  página por jogador, e com retirada a pedido pelo "Opine".
- A prévia da carta em outras listas (a busca, as impressões): fica para depois, se for usada aqui.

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
- **2026-12-01:** aprovada pelo autor, com as listas oficiais do Magic Online (mtgo.com) como fonte
  e Pauper e Modern como formatos iniciais. Virou as tarefas 120–129 no Taskmaster. A primeira
  (tarefa 120) confere os termos, o formato das páginas e o volume antes de qualquer código; se o
  MTGO não servir, a proposta é descartada com o motivo.
- **2026-12-01, verificação do MTGO (tarefa 120):**
  - **Acesso:** o índice `www.mtgo.com/decklists` mostra só os eventos mais recentes, e
    `www.mtgo.com/decklists/AAAA/MM` lista todos os do mês (o arquivo vai até 2015). Cada evento tem
    uma página (`/decklist/<nome>-<data><id>`) com os dados num JSON embutido
    (`window.MTGO.decklists.data`), sem API. Não há `robots.txt`.
  - **O que vem:** nos Challenges, o formato (`CPAUPER`), a data, os decks e a colocação final
    (`final_rank`, por jogador); nas Leagues, uma amostra de 10 decks 5-0 por publicação, sem o
    formato (sai do nome do evento). Cada carta traz nome, quantidade e se é do sideboard. O nome e
    o id do jogador vêm junto e são descartados na leitura.
  - **Volume** (novembro de 2026): Pauper, 18 Challenges 32, 10 Challenges 16 e 30 Leagues, ~1.000
    decks no mês; Modern, ~1.900. Com 28,5 linhas por deck, 6 meses dos dois formatos dão ~18 mil
    decks e ~500 mil linhas em `deck_cards`, umas dezenas de MB: cabe no limite de 1 GB.
  - **Nomes:** de 960 nomes distintos numa amostra de 10 eventos, 927 casam com o nome inteiro do
    Oracle Cards, 30 pela frente da carta de duas faces e 1 com o `/` das split (`Wear/Tear`). Dois não
    casam: são os nomes das versões "Universes Within" do MTGO (`Darval, Whose Web Protects` = Spider-Man,
    Web-Slinger), que o Scryfall guarda no `printed_name` da impressão digital (set OM1). O sync das
    impressões descarta as digitais, então esses nomes precisam de uma tabela de apelidos (tarefa 123).
  - **Termos:** o MTGO é operado pela Daybreak Games. Os termos dela (atualizados em 2026-07-13)
    permitem sites de fãs não comerciais que compartilham "informações sobre os jogos", e citações
    com um link de volta. Mas proíbem "rotinas de programação" que "minerem ou raspem" dados, numa
    lista sobre código malicioso, e não há API pública do MTGO. A Política de Conteúdo de Fãs da
    Wizards cobre o uso das cartas e da marca (grátis, com o aviso de projeto não oficial), não a
    leitura automática. Agregadores como o MTGGoldfish e o mtgdecks.net leem essas listas há anos.
    O risco parece baixo para um job sem fins comerciais, uma vez por dia, com uma pausa entre as
    páginas, crédito e link, mas a leitura dos termos é do autor.
  - **Exemplos para os testes:** `src/test/resources/mtgo/` (um Challenge e uma League de Pauper e um
    Challenge de Modern com os nomes difíceis), cortados e com os jogadores trocados por nomes falsos.
- **2026-12-01, termos:** o autor decidiu seguir com o MTGO, lido direto da fonte, como fazem há
  anos o MTGGoldfish e o mtgdecks.net, que além disso são monetizados (o Mana Bem não é, princípio
  3). Para pesar pouco no site: um sync por dia, só os eventos novos, uma página por vez com uma
  pausa entre elas, o `User-Agent` do projeto, e crédito com um link para cada evento. As listas
  dos dois agregadores não são usadas: só o método.
- **2026-12-01, mockup (tarefa 121):** o deck principal num cartão só, separado por tipo, e o
  sideboard em outro. O apelido de quem jogou fica de fora por enquanto (anotado em "Fora desta
  proposta"). Entra a prévia da carta na página do deck, no desktop, no padrão dos sites de
  referência: um painel fixo que troca de carta com o mouse, em vez de uma imagem que abre ao lado
  do nome.

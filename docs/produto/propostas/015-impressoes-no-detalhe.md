# 015 — Impressões no detalhe da carta

**Status:** lançada (2026-12-01)

## O problema

O detalhe mostra uma impressão só de cada carta, a representativa que o Scryfall escolhe. Quem quer
ver a arte de outra edição, saber em que edições a carta saiu (e quais saíram em português) ou
achar a versão mais barata não consegue: precisa ir ao Scryfall ou à LigaMagic.

## Evidência

- Intuição e pedido do autor (2026-11-30).
- A proposta 010 já tinha explorado "trocar a edição no detalhe" e deixado para depois, porque estava
  no "Não" da visão.
- Não há ainda feedback do "Opine" pedindo isso; os eventos abaixo dizem se as pessoas usam.

## A menor versão

O visual está no [mockup](../../mockup/mockup.html): "Detalhe da carta (DFC) — desktop", "Impressões
— combobox aberto, desktop", "Detalhe da carta — mobile" e "Impressões — gaveta, mobile".

- **A busca não muda:** continua uma carta por resultado, com a imagem e o preço da impressão
  representativa. As impressões só aparecem no detalhe.
- **Combobox "Impressão"** logo abaixo da imagem e do crédito do artista, com o total ("Impressão ·
  7 no total"). Fechado, mostra a impressão que está na tela: miniatura, nome da edição, código,
  ano e preço em reais. Começa na representativa.
- **Aberto no desktop:** uma lista sob o combobox, com um campo "Filtrar por edição ou ano…", a
  ordem "Mais novas" (padrão) ou "Mais baratas" e o filtro "Em português". Cada opção: miniatura,
  edição, código, ano, raridade, os selos "em português" (a edição saiu também em português) e
  "representativa", e o preço; a escolhida com ✓. Teclado e leitor de tela como num combobox com
  lista (`role="combobox"` + `listbox`).
- **Aberto no celular:** uma gaveta de baixo ("Impressão · 58"), com a mesma busca, a ordem e a caixa
  "Só as que saíram em português".
- **Escolher uma impressão** troca a imagem, o crédito do artista, a edição e o preço (o aviso do
  preço diz de qual impressão é). Texto Oracle, faces, formatos e notas de regras são da carta e não
  mudam. A escolha vai para a URL como `?impressao=<set>-<número>` (`?impressao=mid-47`), com
  `router.replace`, para um link abrir na mesma impressão; sem o parâmetro, a representativa.
- **Português escolhido:** sem impressão escolhida, a imagem em português continua a de hoje (a da
  tradução). Com uma impressão escolhida, vale a imagem dela, como o Scryfall a traz.
- **Preço:** o de hoje de cada impressão, não foil, em reais (proposta 009). Sem preço, "—".
- **Métricas** (lista fechada, proposta 008): `printings_open` ao abrir o combobox e
  `printing_select` ao escolher uma impressão (com a posição na lista e a ordem usada).

### Dados

- **Impressões:** do bulk **Default Cards** do Scryfall (uma linha por impressão, em inglês ou na
  única língua em que saiu), num job próprio no `SyncScheduler`, como as notas de regras: pula
  quando o `updated_at` não mudou, lê fora da transação e troca a tabela numa transação curta.
  Guarda por impressão: id do Scryfall, `oracle_id`, set, nome da edição, número, data, raridade,
  imagem, artista e preço em dólar. Os layouts fora do catálogo (§4.5 da arquitetura) e as
  impressões só digitais ficam de fora.
- **"Em português":** o sync das traduções (All Cards, semanal) já lê toda linha em português; passa
  a guardar também os sets em que cada carta saiu em português.
- **API:** `GET /api/cards/{id}/printings`, só quando o combobox abre (o detalhe não fica mais
  pesado). Tamanho do arquivo, tempo do sync no Render e espaço no banco: medir antes de decidir o
  horário do job (o limite do Postgres é 1 GB).

## Como saber se deu certo

- `printings_open` em pelo menos 10% dos detalhes abertos, um mês depois do lançamento; e
  `printing_select` na maioria das aberturas.
- Se ficar perto de zero, o combobox sai e a tabela das impressões é apagada (como o histórico de
  preço na proposta 010).
- A busca continua respondendo em menos de um segundo (princípio 5): ela não lê a tabela nova.

### O que se aprendeu

- **Medir antes de decidir o horário:** o Default Cards parecia pesado (657 MB aberto), mas leva ~13 s
  de CPU num núcleo; o sync diário saiu sem discussão. Guardar as ~100 mil linhas em memória, como as
  notas de regras, é que não cabia: a tabela é trocada em streaming, numa transação só.
- **A impressão em português casa pelo set e pelo número** com a em inglês (38.890 de 38.896): bastou
  uma coluna de chaves em `card_translations`, sem tabela nova.
- **Representativa digital:** em ~1,9 mil cartas a impressão que o Scryfall escolhe é do MTGO ou do
  Arena e não está na lista de papel; o combobox abre sem nenhuma marcada. 809 cartas só existem online
  e ficam sem combobox.
- **O Render só olha o último commit do push:** os commits da proposta foram para a `staging` e a `main`
  em dois pushes (o último com backend e o último com frontend), para os dois serviços se reconstruírem
  sozinhos.
- **O banco gratuito do staging expirou** no meio da homologação; recriado pelo *Manual Sync* do
  Blueprint (`docs/deploy-render.md`).

## Fora desta proposta

- **Filtro por edição na busca e uma linha por impressão nos resultados:** continuam no "Não" da
  visão.
- **Preço foil e de outras moedas ou lojas.**
- **A imagem em português de cada edição:** só a impressão da tradução tem imagem em português.
- **Comparar impressões lado a lado** ou um gráfico de preço por edição.

## Princípios da visão

- **Princípio 1 (uma carta = um resultado):** muda. A busca continua devolvendo cartas, mas o
  detalhe passa a deixar escolher a impressão. A visão diz isso no princípio, e o "navegador de
  impressões" sai do "Não"; o filtro por edição fica.
- **Princípio 5 (rápido e leve):** as impressões só são pedidas quando o combobox abre.
- **Princípio 6 (Scryfall e Wizards):** a imagem de cada impressão vai sem alteração, com o crédito
  do artista dela, e o preço continua estimativa.

## Decisões

- **2026-11-30 — combobox em vez de uma seção:** a primeira prévia tinha uma seção "Impressões" entre
  as notas de regras e o preço; o combobox perto da imagem deixa claro o que muda ao escolher e não
  alonga o detalhe. A seção saiu.
- **2026-11-30 — sync das impressões todo dia** (tarefa 113): medido, o Default Cards leva ~13 s de CPU
  num núcleo (~30 s no Render) e a tabela, 40 MB; cabe no sync diário, quando o arquivo muda, e os preços
  das impressões ficam tão atuais quanto o da carta. Números na arquitetura, §4.5.4.
- **2026-11-30 — só no detalhe:** a busca segue com uma carta por resultado, para não perder o que o
  princípio 1 protege (resultados sem repetição).

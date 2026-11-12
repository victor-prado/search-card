# 015 — Detalhe em três colunas

**Status:** em andamento

## O problema

No desktop, o detalhe da carta empilha cinco cartões do mesmo peso (texto, formatos, notas de
regras e preço) numa coluna à direita da imagem. Nada diz o que é mais importante, o preço fica
no fim da página, a coluna da imagem acaba cedo e deixa um vazio embaixo dela, e os selos
(CMC, identidade, raridade) parecem botões.

## Evidência

- Intuição do autor: "ainda acho que tem algo pra melhorar no design da página de detalhes,
  especialmente no desktop".
- Exploração visual com o detalhe do Delver of Secrets em 1280 px, com quatro arranjos: uma ficha
  ao lado da carta, o essencial no topo, três colunas e três colunas com os formatos em cima do
  preço. O último foi o escolhido.

## A menor versão

Só no detalhe; as três colunas, a partir de 1100 px. O mockup (`docs/mockup/mockup.html`: o detalhe no desktop e o
da busca avançada) já mostra assim:

1. **Três colunas:** a carta (imagem de 280 px, "Ver verso", créditos e a dica) | o texto
   (título, a linha de dados, o idioma, as faces uma embaixo da outra e as notas de regras) | um
   trilho de 260 px com os formatos e, embaixo deles, o preço.
2. **Uma linha de dados no lugar dos selos:** "Transform · duas faces · Valor de mana 1 ·
   Identidade (símbolo) · ◆ Comum", em texto, abaixo do título, em todas as larguras (também no
   celular, onde hoje os selos aparecem e o mockup não os mostra). Na carta de uma face, a linha de
   tipo continua sob o título e, no desktop, o custo de mana fica logo depois do nome, não na outra
   ponta.
3. **Formatos em lista:** no trilho, uma linha por formato, com o nome à esquerda e o status à
   direita ("✓ legal", "✕ não legal", "⊘ banida", "restrita a 1 cópia"), os do MTG Arena
   separados por um subtítulo e "Legal em N de M" ao lado do título. Os status continuam com
   ícone e texto, nunca só com a cor.
4. **O cordel em segredo continua** (proposta 014): cantoneiras nas faces, nas notas, nos formatos,
   no preço e na dica; o filete fino só na face mostrada; a marca curta sob os títulos; o fim de
   folheto no pé da página.

Abaixo de 1100 px, o detalhe fica como hoje, menos a linha de dados: imagem e informações em duas
colunas (em uma, no celular), com os formatos em pílulas e a ordem faces, formatos, notas, preço.

## Como saber se deu certo

- O axe-core continua sem violações no detalhe (`e2e/a11y.spec.ts`), também no alto contraste do
  Windows.
- Quem usa o desktop não estranha: o Opine não traz reclamação do detalhe, e o clique em "Ver na
  LigaMagic" (`price_link`, `docs/uso.md`) não cai nas quatro semanas depois do lançamento, com o
  preço mais perto do topo.

## Fora desta proposta

- **O celular e o tablet:** continuam como estão.
- **Trilho fixo na rolagem (sticky):** fica para depois, se o preço ainda parecer escondido.
- **Mudar o conteúdo:** os mesmos dados de hoje; nenhum campo novo na API.

## Princípios da visão

- **Princípio 5 (leve no celular):** nada muda no celular; no desktop, só CSS e marcação.
- **Princípio 6 (Scryfall e Wizards):** a imagem, o crédito do artista e o aviso de preço estimado
  continuam onde se vê.
- Não contraria nenhum princípio e não muda a visão.

## Decisões

- **2026-11-12 — os formatos em cima do preço no trilho:** os formatos são a consulta mais
  frequente depois do texto; o preço fica logo abaixo, ainda acima da dobra na maioria das telas
  largas.
- **2026-11-12 — a dica das duas faces continua** sob a imagem: a coluna da carta tem espaço
  sobrando para ela.
- **2026-11-12 — a partir de 1100 px:** abaixo disso a coluna do meio ficaria estreita demais para
  o texto (menos de ~460 px).
- **2026-11-12 — o mockup editado por script,** como nas propostas 013 e 014: as duas telas de
  detalhe do desktop trocaram os selos pela linha de dados, as faces em grade por faces empilhadas
  e os formatos em pílulas pela lista no trilho.

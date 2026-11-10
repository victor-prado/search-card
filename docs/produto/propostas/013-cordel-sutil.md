# 013 — Cordel sutil

**Status:** lançada (2026-11-10)

## O problema

O Mana Bem funciona, mas não tem cara. A tela é limpa e correta, e poderia ser de qualquer app de
consulta. Quem abre não lembra dela depois, e nada diz que é um app feito no Brasil, para quem joga
aqui. O Scryfall, a referência de quem joga, tem personalidade de sobra, e é isso que faz a gente
gostar de voltar a ele.

## Evidência

- Intuição do autor, comparando com o Scryfall: o charme dele vem de o visual ter um jeito próprio,
  e não de ter mais informação.
- Exploração visual em três rodadas, a partir da tela de detalhe:
  1. Quatro estilos: Gibi, Cordel, Noite na Mata e Figurinha.
  2. O Cordel refeito com a marca, mais três estilos novos: Caderno, Letreiro e Guia de campo.
  3. O Cordel em versão sutil, com cada toque ligável para comparar com a tela de hoje.

  O Cordel foi o escolhido. As versões cheias ficaram caricatas: faixas de pontas cortadas,
  contornos pretos grossos, papel amarelado e selo girado. A serrilha de xilogravura no cabeçalho e
  no rodapé também saiu.

## A menor versão

Um sotaque de folheto de cordel por cima da identidade Joinha, que continua inteira: a gota com o
certo, as cinco cores, a paleta Mata e sol, a Baloo 2 e a Nunito Sans, os cantos arredondados. O
mockup (`docs/mockup/mockup.html`) já tem os quatro toques:

1. **Papel:** o fundo da página (`--bg`) passa de `#F2F8F4` para `#F6F7EF`, um creme esverdeado. Os
   cartões, o cabeçalho, os campos e os botões claros (`--surface`) passam de branco para um branco
   morno, `#FFFDF7`. É só uma troca de token, e vale em todas as telas.
2. **Gota gravada:** a face da sombra da gota, hoje verde chapado (`#0F5240`), vira hachura de
   gravura, com dois cortes de goiva brancos na face clara. Vale para a gota e o símbolo a partir de
   32 px: logo, dicas, contagem de resultados, carregando, estados e Sobre. Abaixo disso (favicon,
   filtro de cores) fica a gota lisa, porque a hachura vira borrão. O certo, as cinco bolinhas e as cores não mudam.
   A gota apagada ganha a mesma hachura em cinza.
3. **Filetes:** no detalhe, cada cartão (faces, formatos, notas de regras, preço e a dica) ganha um
   filete fino por dentro, 5 px afastado da borda. O título de cada seção ganha um filete duplo
   embaixo, como nas capas de folheto. A primeira nota de regras perde a linha de cima, que ficava
   colada no filete.
4. **Vinheta:** sob o nome da carta, no detalhe, um ornamento pequeno: dois filetes duplos com a
   gota lisa de 14 px no meio. É decorativo e fica fora do leitor de tela.

## Como saber se deu certo

- O axe-core continua sem violações em todas as telas (`e2e/a11y.spec.ts`), e o contraste dos
  textos e do contorno da pílula "não legal" segue nos mínimos de hoje (conta em "Decisões").
- A volta semanal e o número de pessoas por semana não caem nas quatro semanas depois do lançamento
  (o resumo de segunda, `docs/uso.md`).
- Quem usa nota a diferença sem estranhar: o Opine traz comentário sobre o visual, e nenhum diz que
  ficou mais difícil de ler.

### O que se aprendeu

- **Ver antes de ler:** três rodadas de exploração em páginas com a tela de detalhe inteira, e a
  última com cada toque ligável e um botão para comparar com a tela de hoje, foram o que decidiu o
  estilo: as versões cheias, que pareciam boas descritas, ficaram caricatas na tela.
- **Os versos caíram ao ler os textos de perto,** tela por tela, contra o que a explicação de cada
  uma já diz (decisão "sem versos").
- **Duas propostas com o mesmo número:** enquanto esta corria, a busca avançada no detalhe foi
  lançada como 012, com as tarefas 99–103. Esta virou a 013, com as tarefas 104–109, e a branch foi
  refeita sobre a `main`. Antes de numerar uma proposta ou uma tarefa, `git fetch` e conferir a
  `main`, como já se faz com as migrações.
- **Commit só de documentação no fim do push:** o Render não reconstruiu o site, nem no staging
  nem na produção, e foi preciso o *Manual Deploy* (`docs/deploy-render.md`).

## Fora desta proposta

- **Filetes e vinheta fora do detalhe.** Na busca, na página inicial e no Sobre, só o papel e a gota
  gravada. Estender o resto depois de ver o detalhe no ar.
- **Versos** (quadras nas telas de estado, uma linha na dica das cartas de duas faces): saíram
  antes de chegar ao app. Ver "Decisões".
- **As versões cheias da exploração:** faixa com as pontas cortadas nos títulos, contornos pretos,
  sombra deslocada, selo de preço redondo e girado, papel amarelado, a fonte de tipo de madeira
  (Alfa Slab One). Ficaram caricatas.
- **Serrilha de xilogravura** no cabeçalho e no rodapé: o cabeçalho e o rodapé ficam como hoje.
- **Trama no papel:** a textura de linhas quase invisíveis da exploração. Fica só a cor, sem imagem
  de fundo.
- **Modo escuro** e **temas de época**: o Noite na Mata, da exploração, pode virar outra proposta.
- **Ilustrações em xilogravura** (de verdade, encomendadas): só se o estilo pegar.

## Princípios da visão

- **Princípio 5 (leve no celular):** nada de fonte nem imagem nova. O papel é uma cor, a hachura é
  um `pattern` SVG de poucos bytes e os filetes são `box-shadow` e `border`.
- **Princípio 6 (Scryfall e Wizards):** os filetes ficam nos cartões de texto, nunca em volta ou
  por cima da imagem da carta, que continua sem alteração. Nada imita o visual do Scryfall nem
  símbolos oficiais do Magic na marca.
- Não contraria nenhum princípio e não muda a visão.

## Decisões

- **2026-11-10 — sotaque, não fantasia:** a identidade Joinha continua inteira. O cordel entra
  como textura, para não competir com a carta, que é o que a pessoa veio ver.
- **2026-11-10 — o tom do papel garante o contraste:** o `#F5F5EC` da exploração deixava o
  contorno da pílula "não legal" (`#7A948B`) em 2,98:1, abaixo dos 3:1 da WCAG 1.4.11. O
  `#F6F7EF` dá 3,03:1, o `#536B65` (`--text-muted`) fica em 5,3:1 e o `#3F5550`, em 7,3:1. Nos
  cartões (`#FFFDF7`): 3,21:1, 5,6:1 e 7,9:1.
- **2026-11-10 — a gota gravada é da marca:** entra como variação no `docs/marca/gerar-marca.py`
  (SVG e PNG), como a apagada e a com faíscas, e na tabela de variações do `docs/marca/README.md`.
  Os ícones do PWA e o favicon continuam com a gota lisa.
- **2026-11-10 — sem versos:** a primeira versão desta proposta tinha uma quadra entre o título e a
  explicação das telas de estado (sem resultado, erro de conexão, página e carta inexistentes) e uma
  linha em verso na dica das cartas de duas faces. Saíram antes da implementação: as telas de estado
  ficam com o texto de hoje. Olhando os textos de perto, as quadras não cabiam em todos os casos (a
  de sem resultado só servia para a busca por nome; a de erro culpava o servidor, quando quase
  sempre é a conexão de quem usa), falavam em primeira pessoa, contra a voz da marca, sem
  personagem, e num erro a brincadeira pode irritar.
- **2026-11-10 — o mockup editado por script:** a troca dos tokens, a hachura e os filetes foram
  aplicados ao `mockup.html` de uma vez, por um script de uso único, e não pelo
  `gerar-mockup-joinha.py`, que ficou na troca de identidade. O padrão da hachura fica num `<svg>`
  escondido no começo do `<body>`, e as gotas de 32 px ou mais apontam para ele.

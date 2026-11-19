# 015 — Títulos em Sora e busca em pílula

**Status:** aprovada

## O problema

A Baloo 2 dos títulos é redonda e cheia, simpática, mas o autor quer uma cara mais atual para o
Mana Bem. O campo de busca, a peça central do app, tem os mesmos cantos arredondados dos cartões e
não se destaca como o lugar onde tudo começa.

## Evidência

- Intuição do autor.
- Exploração visual na tela de design do mockup (2026-11-19), com todas as telas lado a lado:
  doze fontes de título comparadas em pranchetas (redondas, grotescas, de cartaz e místicas) e
  aplicadas em todas as telas, uma de cada vez (Almendra, Syne Mono, Ojuju, Limelight, Rubik,
  Alfa Slab One, Bricolage Grotesque e Sora). A Sora foi a escolhida. O campo de busca passou por
  cantos retos antes de ficar em pílula.

## A menor versão

O mockup (`docs/mockup/mockup.html`) já mostra assim, em todas as telas:

1. **Sora nos títulos:** a Sora (700 e 800) entra no lugar da Baloo 2 em tudo que usa a fonte de
   títulos: o nome "Mana Bem", os títulos das telas e das seções, o nome da carta no detalhe, os
   estados e o diálogo "Opine". O texto corrido continua em Nunito Sans.
2. **A marca acompanha:** o logo com o nome em contorno (`docs/marca/svg/logo-mana-bem*.svg` e os
   PNGs) é gerado de novo com a Sora 800 por `gerar-marca.py`. A gota, o certo e as cores não
   mudam.
3. **Campo de busca em pílula:** o campo de busca, nos dois modos e no "Buscar outra carta" do
   cabeçalho do detalhe, fica com as pontas totalmente redondas. O resto (o seletor Nome/Texto, os
   botões, os filtros, as sugestões) continua com os cantos de hoje.

## Como saber se deu certo

- O axe-core continua sem violações em todas as telas (`e2e/a11y.spec.ts`), também no alto
  contraste do Windows.
- Os nomes longos de carta ("Bonecrusher Giant // Stomp") cabem no detalhe e nos resultados do
  celular a 390 px sem cortar nem passar da largura.
- Quem usa não estranha: o Opine não traz reclamação do visual, e a volta semanal não cai nas
  quatro semanas depois do lançamento (o resumo de segunda, `docs/uso.md`).

## Fora desta proposta

- **Trocar a fonte do texto:** a Nunito Sans fica.
- **Mudar a gota, a paleta ou o Cordel:** ficam como nas propostas 013 e 014.
- **Arredondar outros controles:** só o campo de busca vira pílula.

## Princípios da visão

- **Princípio 5 (leve no celular):** a Sora entra no lugar da Baloo 2, auto-hospedada como ela
  (`@fontsource`, só os pesos 700 e 800 e o subconjunto latino no cache do PWA): o peso total
  quase não muda.
- Não contraria nenhum princípio e não muda a visão.

## Decisões

- **2026-11-19 — Sora, não uma fonte mística:** as fontes de grimório (Almendra, Uncial,
  góticas) puxavam a marca para longe da gota com o certo e do "Pra você mandar bem", e as góticas
  cansam em nomes longos. A Sora é geométrica e larga, com o 700 e o 800 de verdade (sem negrito
  sintetizado, que as fontes de um peso só, como a Limelight e a Alfa Slab One, pediriam).
- **2026-11-19 — pílula só no campo de busca:** é o que diferencia o campo do resto da tela; o
  seletor e os botões ao lado continuam com os cantos de 10–14 px. Substitui os cantos retos que o
  mockup teve por um dia.

# 015 — Busca em pílula

**Status:** aprovada

## O problema

O campo de busca, a peça central do app, tem os mesmos cantos arredondados dos cartões e dos
botões, e não se destaca como o lugar onde tudo começa.

## Evidência

- Intuição do autor.
- Exploração visual na tela de design do mockup (2026-11-18 e 19), com todas as telas lado a lado:
  o campo passou por cantos retos antes de ficar em pílula.

## A menor versão

O campo de busca, na página inicial, nos resultados (nos dois modos) e no "Buscar outra carta" do
cabeçalho do detalhe, fica com as pontas totalmente redondas, no desktop e no celular. O resto (o
seletor Nome/Texto, os botões, os filtros, as sugestões) continua com os cantos de hoje. O mockup
(`docs/mockup/mockup.html`) já mostra assim.

## Como saber se deu certo

- O axe-core continua sem violações em todas as telas (`e2e/a11y.spec.ts`).
- Quem usa não estranha: o Opine não traz reclamação do campo, e a volta semanal não cai nas quatro
  semanas depois do lançamento (o resumo de segunda, `docs/uso.md`).

## Fora desta proposta

- **Trocar as fontes:** a Baloo 2 nos títulos e a Nunito Sans no texto ficam (ver as Decisões).
- **Arredondar outros controles:** só o campo de busca vira pílula.

## Princípios da visão

Não toca em nenhum princípio e não muda a visão.

## Decisões

- **2026-11-19 — pílula só no campo de busca:** é o que diferencia o campo do resto da tela; o
  seletor e os botões ao lado continuam com os cantos de 10–14 px. Substitui os cantos retos que o
  mockup teve por um dia.
- **2026-11-19 — a Baloo 2 fica:** a proposta começou trocando também a fonte dos títulos pela
  Sora, escolhida na tela de design depois de comparar doze fontes (redondas, grotescas, de cartaz
  e místicas). Ela chegou à homologação, com o logo gerado de novo, e o autor preferiu voltar à
  Baloo 2. As tarefas 113 e 114 foram canceladas, e a proposta ficou só com o campo em pílula.

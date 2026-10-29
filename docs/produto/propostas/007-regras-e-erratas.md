# 007 — Regras e erratas na carta

**Status:** em andamento (aprovada em 2026-10-29, tarefas 87–89)

## O problema

Quem consulta uma carta quer saber como ela funciona de verdade: as notas de regras da Wizards
(rulings) e onde o texto que tem na mão, muitas vezes o impresso em português, foge do efeito que vale.
Hoje o detalhe mostra o Oracle e o texto impresso, mas não os rulings, e para comparar os dois textos é
preciso alternar o seletor de idioma.

## Evidência

Dois feedbacks do "Opine" (2026-10):

- "acho que eu usaria parecido com um gatherer só que com a adição de ver o preço das cartas, o
  gatherer é o database da wizards, ele da as infos das cartas e regras aplicadas como dredge […]
  apesar deles terem as coisas em ptbr os textos das regras não estão"
- "Para procurar erratas de cartas, ainda mais que a nossa tradução para o PT-BR tem alguns termos e
  interpretações que foge do efeito da carta em English"

A página da carta no Gatherer (ex.: Darkblast, RAV #82, em pt-br) mostra o texto impresso, o Oracle, a
legalidade e os rulings, estes só em inglês. Do que o Gatherer mostra ali, o Mana Bem não tem só os
rulings.

## A menor versão

- **Rulings em inglês** no detalhe da carta, cada um com a data, abaixo do texto e antes da
  legalidade. Sem rulings, a seção não aparece.
- Fonte: o bulk `rulings` do Scryfall, os mesmos textos do Gatherer (na Darkblast, os 6 de
  2024-01-12, palavra por palavra). Medido em 2026-10-21: 5,4 MB compactado, 79,7 mil rulings de
  20,1 mil cartas (99,9% da Wizards, 69 do próprio Scryfall), 16 MB de texto.
- Ligados à carta pelo `oracle_id`, como as traduções: continua um resultado por carta.
- **No [mockup](../../mockup/mockup.html)** (telas "Detalhe da carta", desktop e celular): a seção
  "Notas de regras", com o total. Abaixo das faces, um embaixo do outro e com a largura toda, no desktop e no
  celular: formatos (a legalidade), notas e preço. Cada nota traz a data e o texto em inglês (`lang="en"`);
  o subtítulo diz que são da Wizards e em inglês. Até três notas aparecem abertas; com mais, "Ver
  mais N notas" mostra o resto. Com o Português escolhido no seletor de idioma, a seção não muda.
  Os textos do mockup são ilustrativos.

## Como saber se deu certo

Quem pediu volta a usar o app para isso, e o "Opine" para de pedir "regras" na carta. Um evento novo
na lista fechada da [proposta 008](008-metricas-de-comportamento.md), o clique em "Ver mais N
notas", mostra se a seção é lida além das primeiras notas.

## Fora desta proposta

- Buscar pelo texto dos rulings.
- Trechos das Comprehensive Rules (o Gatherer também não põe na página da carta).

## Perguntas em aberto

- **Oracle e impresso lado a lado:** um modo "Comparar" no detalhe, com o texto impresso em português
  de um lado e o Oracle do outro (no celular, um embaixo do outro), para achar onde a tradução foge do
  efeito. Os dados já estão no banco, então seria só frontend. Ainda não está claro se vale mais que o
  seletor atual, que alterna os dois textos com um clique.
- **Marcar cartas com errata** ("esta carta mudou desde a impressão"): o Scryfall não traz o texto
  impresso das impressões em inglês, só o Oracle, então não há como saber automaticamente.
  Comparar o português com o Oracle seria comparar idiomas diferentes.
- **Rulings em português:** a Wizards não os traduz, nem no Gatherer. Traduzir à mão (e revisar a cada
  ruling novo) ou por máquina contraria o princípio 2 e exigiria mudar a visão. Decidir depois de ver
  se a seção em inglês é usada.

## Princípios da visão

- Princípio 1: os rulings são um atributo da carta, ligados pelo `oracle_id`.
- Princípio 2: os rulings ficam em inglês, como a Wizards publica; nada é traduzido.
- Princípio 6: os rulings vêm do bulk do Scryfall, baixado pelo sync; a busca do usuário não chama o
  Scryfall. A seção diz que os rulings são da Wizards.
- Peso do banco: 16 MB de texto perto do limite de 1 GB ([arquitetura](../../../arquitetura.md) §6),
  pequeno ao lado do `price_history`.

## Decisões

- **2026-10-29 — só os rulings da Wizards** (`source: wotc`): os 69 do Scryfall ficam de fora, e a
  seção pode dizer sem ressalva que as notas são da Wizards. Se fizerem falta, voltam com a fonte
  indicada.
- **2026-10-29 — no desktop, legalidade e notas lado a lado, e o preço embaixo** (legalidade à
  esquerda): as duas são consulta de regra, e o preço, com o gráfico, pede a largura toda. No
  celular, as notas logo abaixo do texto, antes do preço.
- **2026-10-29 — a mesma ordem no celular, e "Formatos":** depois de ver no staging, a ordem é texto,
  formatos, notas e preço também no celular (antes, as notas vinham logo depois do texto e a
  legalidade no fim). A legalidade ocupa pouco e responde primeiro "posso usar no meu formato?". O
  título "Legalidade" vira "Formatos", mais curto e mais claro.
- **2026-10-29 — no desktop também um embaixo do outro:** os formatos em cima das notas, com a
  largura toda (quatro por linha), em vez de lado a lado. A mesma ordem do celular, e os formatos
  viram uma faixa curta, fácil de ler de relance; as notas ganham espaço para a data ao lado do
  texto. A página fica mais comprida e o preço desce.
- **2026-10-29 — até três notas abertas**, o resto em "Ver mais N notas": há cartas com mais de 20
  rulings, e a seção não pode empurrar o resto da página para longe.
- **2026-10-29 — o subtítulo não cita o Gatherer:** só diz de quem são as notas e que estão em
  inglês. Quem não conhece o Gatherer não ganha nada com a comparação.
- **2026-10-29 — sync diário, pulado quando o bulk não mudou:** o arquivo é pequeno (5,4 MB), então
  roda junto do catálogo, como o Oracle Cards, pelo `updated_at` do bulk; a tabela é trocada inteira
  numa transação curta, como as traduções.

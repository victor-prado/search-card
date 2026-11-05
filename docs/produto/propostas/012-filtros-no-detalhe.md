# 012 — Busca avançada no detalhe da carta

**Status:** lançada (2026-11-05)

## O problema

Na página de uma carta, o cabeçalho só tem o campo "Buscar outra carta", que busca pelo nome. Quem
está olhando uma carta e quer começar outra busca com filtros ("azul, até 2 de mana, legal no
Pauper") precisa voltar para a página inicial ou para os resultados e abrir os filtros de lá. No
celular é pior: o cabeçalho do detalhe só tem o "Busca" para voltar, nem o campo de busca.

## Evidência

- Intuição e o uso do próprio autor (pedido de 2026-11-05).
- Já existe o evento `advanced_filters_open` (proposta 008), mas só na página inicial: não diz se as
  pessoas abririam os filtros fora dela. Esta proposta passa a contar de onde foram abertos.

## A menor versão

O visual está no [mockup](../../mockup/mockup.html): "Detalhe da carta (DFC) — desktop", "Busca
avançada no detalhe — desktop", "Detalhe da carta — mobile" e "Busca avançada no detalhe — mobile".

- **Desktop:** ao lado do campo "Buscar outra carta", um botão **"Busca avançada"** (o ícone de
  linhas e a seta, como o "Filtros avançados" da página inicial) abre, logo abaixo do cabeçalho e
  sobre a página, o mesmo painel em três colunas da página inicial (`FilterPanel` em grade) com
  "Limpar" e "Ver cartas".
- **Celular — cabeçalho novo no detalhe:** à esquerda, o símbolo do Mana Bem (só a gota, sem o nome
  e o selo Beta; leva ao início); no meio, o campo "Buscar outra carta…" (o mesmo do desktop: só
  por nome, a sugestão abre a carta, Enter abre a busca); à direita, o botão de busca avançada (só o
  ícone, 44 px, `aria-label="Busca avançada"`). O cabeçalho continua com 68 px. O botão abre a
  mesma gaveta da busca, com o título "Busca avançada", "Ordenar por" e a contagem ao vivo em
  "Ver N resultados".
- **Voltar no celular:** o "‹ Busca" sai do cabeçalho e vira "‹ Voltar aos resultados" no topo da
  página, como no desktop (e "Buscar cartas" quando a carta foi aberta por link direto).
- **Aplicar** leva à busca (`/` com a query string) com os filtros escolhidos e, se houver, o nome
  digitado no campo do cabeçalho — uma entrada nova no histórico (`push`), para "voltar" retornar à
  carta.
- **Ponto de partida:** os filtros da busca de onde a carta foi aberta (se veio de uma), senão
  vazios — quem olha uma carta de Commander azul provavelmente quer outra do mesmo jeito. Uma linha
  no topo do painel do desktop diz isso. "Limpar" zera.
- **Métricas:** `advanced_filters_open` ganha a propriedade `from` (`home` | `card`), na lista
  fechada do backend e do frontend e no resumo semanal.
- Só frontend, além da lista de eventos: a API e a busca não mudam. As outras telas (início,
  resultados, Sobre) mantêm o cabeçalho de hoje.

## Como saber se deu certo

- `advanced_filters_open` com `from=card` aparece no resumo semanal; se ficar perto de zero depois
  de um mês, o botão pode sair (ou ficar só no desktop).
- As buscas que começam no detalhe não aumentam o `search_outcome=abandoned`.
- O axe-core continua sem violações no detalhe, no desktop e no celular.

### O que se aprendeu

- **Uma prévia antes do código poupou retrabalho:** o desenho do cabeçalho do celular mudou na
  revisão da prévia (o "‹ Busca" virou o campo de busca) e o nome do botão também ("Filtros
  avançados" → "Busca avançada"), antes de qualquer linha de código.
- **O layout vive entre navegações:** a busca de origem (`previousSearch`) precisa ser lida na hora
  de abrir; um `computed` no `MainLayout` ficaria preso à primeira página que o abriu.
- **No tablet, a gaveta:** entre 600 e 1023 px o cabeçalho é o do desktop, mas o botão abre a
  gaveta, como a página inicial faz nessas larguras; o painel de três colunas não cabe.
- **O nome do arquivo de teste importa:** o projeto `mobile` do Playwright ignora tudo que casa com
  `/search\.spec/`, então `advanced-search.spec.ts` não rodava no celular; virou
  `detail-advanced.spec.ts`.
- O uso (`advanced_filters_open` com `from=card`) só aparece no resumo da segunda seguinte; a
  pergunta de "Como saber se deu certo" fica para daqui a um mês.

## Fora desta proposta

- **Filtros que acompanham a carta** ("cartas parecidas com esta": mesmas cores, mesmo tipo) —
  é outra ideia, de recomendação.
- **Busca pelo texto no cabeçalho do detalhe:** o campo continua só por nome; o modo Texto segue na
  página de busca.
- **Mudar o painel ou os filtros em si:** são os mesmos da busca.
- **Cabeçalho novo nas outras telas do celular:** só o detalhe muda.

## Princípios da visão

- **Princípio 1:** não entra filtro por edição; o painel é o mesmo de hoje.
- **Princípio 4:** a métrica nova é só mais um valor de uma propriedade da lista fechada, em totais.
- **Princípio 5:** sem endpoint novo; a contagem da gaveta usa a busca que já existe, com o mesmo
  debounce.

## Decisões

- **2026-11-05 — reaproveitar, não duplicar:** a gaveta do celular hoje vive dentro da
  `CardSearchPage` (rascunho, contagem ao vivo, ordenação). Ela sai para um componente próprio antes,
  sem mudar o comportamento, e é usada nas duas telas. O painel do desktop segue o da página inicial.
- **2026-11-05 — partir da busca anterior:** o detalhe já sabe de onde veio (`useBackToSearch`); os
  filtros dela são o rascunho inicial. Aberta por link direto, a carta começa com os filtros vazios.
- **2026-11-05 — "Busca avançada", não "Filtros avançados":** no detalhe, o botão começa uma busca
  nova, não filtra o que está na tela. A página inicial continua com "Filtros avançados", e a gaveta
  aberta pelos resultados continua "Filtros".
- **2026-11-05 — o campo de busca também no celular:** o cabeçalho do detalhe no celular troca o
  "‹ Busca" e o logo centrado pelo símbolo, o campo e o botão, para buscar outra carta sem voltar.
  O caminho de volta desce para "Voltar aos resultados" no topo da página, como no desktop.
- **2026-11-05 — o mockup a partir de uma prévia:** antes de implementar, uma prévia em HTML, feita
  das telas do próprio mockup, mostrou o botão e o cabeçalho novo do celular; aprovada, as telas
  entraram no `mockup.html` (editado direto, como as telas recentes) e a prévia foi apagada. A nota do
  painel usa o texto dos chips da busca ("Legal em Commander"), como o app.

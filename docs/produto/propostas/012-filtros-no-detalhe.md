# 012 — Filtros avançados no detalhe da carta

**Status:** aprovada (2026-11-05)

## O problema

Na página de uma carta, o cabeçalho só tem o campo "Buscar outra carta", que busca pelo nome. Quem
está olhando uma carta e quer começar outra busca com filtros ("azul, até 2 de mana, legal no
Pauper") precisa voltar para a página inicial ou para os resultados e abrir os filtros de lá. No
celular é pior: o cabeçalho do detalhe só tem o "Busca" para voltar.

## Evidência

- Intuição e o uso do próprio autor (pedido de 2026-11-05).
- Já existe o evento `advanced_filters_open` (proposta 008), mas só na página inicial: não diz se as
  pessoas abririam os filtros fora dela. Esta proposta passa a contar de onde foram abertos.

## A menor versão

- **Desktop:** ao lado do campo "Buscar outra carta", um botão "Filtros avançados" (o mesmo ícone de
  linhas da página inicial) abre, logo abaixo do cabeçalho, o mesmo painel em três colunas da página
  inicial (`FilterPanel` em grade) com "Limpar" e "Ver cartas".
- **Celular:** no cabeçalho do detalhe, à direita (no lugar do espaçador que centraliza o logo), um
  botão de filtros que abre a mesma gaveta da busca, com "Ordenar por" e a contagem ao vivo em
  "Ver N resultados".
- **Aplicar** leva à busca (`/` com a query string) com os filtros escolhidos e, se houver, o nome
  digitado no campo do cabeçalho — uma entrada nova no histórico (`push`), para "voltar" retornar à
  carta.
- **Ponto de partida:** os filtros da busca de onde a carta foi aberta (se veio de uma), senão
  vazios — quem olha uma carta de Commander azul provavelmente quer outra do mesmo jeito. "Limpar"
  zera.
- **Métricas:** `advanced_filters_open` ganha a propriedade `from` (`home` | `card`), na lista
  fechada do backend e do frontend e no resumo semanal.
- Só frontend, além da lista de eventos: a API e a busca não mudam.

## Como saber se deu certo

- `advanced_filters_open` com `from=card` aparece no resumo semanal; se ficar perto de zero depois
  de um mês, o botão pode sair (ou ficar só no desktop).
- As buscas que começam no detalhe não aumentam o `search_outcome=abandoned`.
- O axe-core continua sem violações no detalhe, no desktop e no celular.

## Fora desta proposta

- **Filtros que acompanham a carta** ("cartas parecidas com esta": mesmas cores, mesmo tipo) —
  é outra ideia, de recomendação.
- **Busca pelo texto no cabeçalho do detalhe:** o campo continua só por nome; o modo Texto segue na
  página de busca.
- **Mudar o painel ou os filtros em si:** são os mesmos da busca.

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

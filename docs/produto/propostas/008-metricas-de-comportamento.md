# 008 — Métricas de comportamento

**Status:** em andamento (aprovada em 2026-10-21)

## O problema

As métricas de uso ([proposta 003](003-metricas-de-uso.md)) dizem *se* o app vai bem; não dizem
*onde* melhorar. Não sabemos se a busca acha o que a pessoa quer, se os filtros servem, em que
aparelho o app é usado nem onde ele falha.

## Evidência

Nenhum dado de uso existe; o feedback do Opine é raro e geral.

## A menor versão

Uma primeira leva de eventos, cada um respondendo a uma pergunta que leva a uma decisão:

| Pergunta | Evento | Valores | Decisão que ajuda |
|---|---|---|---|
| A busca acha o que a pessoa quer? | `search_outcome` | `outcome`: clicou (`clicked`), refez a busca em até 60 s sem abrir carta (`refined`), saiu (`abandoned`); `position` da carta aberta: `1`, `2-5`, `6-20`, `next_page`; `mode`: `name`, `text` | Ajustar a relevância |
| O autocomplete ajuda? | `search_entry` | `via`: `suggestion`, `enter`, `debounce`; `suggestion_position`: `1`, `2-3`, `4-10` | Quantas sugestões e em que ordem |
| Quais filtros são usados? | `filter_used` | `filter`: `color`, `color_scope`, `type`, `cmc`, `rarity`, `format`, `sort`; `result`: `some`, `none` | Simplificar o painel, mudar padrões |
| Celular ou desktop? | `client` | `device`: `phone`, `tablet`, `desktop`; `display`: `browser`, `standalone` (PWA instalado) | Onde investir no layout |
| Onde dói? | `api_error`, `search_time` | `endpoint`: `search`, `autocomplete`, `detail`, `prices`, `feedback`; `kind`: `network`, `timeout`, `4xx`, `5xx`; `duration`: `<0.5s`, `0.5-2s`, `>2s` | Correções e desempenho |

O resumo semanal da 003 ganha uma seção de comportamento com esses números.

## Como saber se deu certo

Uma mudança no app passa a poder ser julgada pelos números: por exemplo, depois de mexer na
relevância, a taxa de buscas que terminam em clique na primeira posição sobe.

## Fora desta proposta

- **Gravação de sessão, mapas de calor e clique a clique:** exigiriam acompanhar uma pessoa
  (princípio 4).
- **Próximas levas**, quando houver uma pergunta concreta: o que é usado no detalhe (virar a face,
  período do gráfico, idioma, chegar até a legalidade), modo nome × texto e o atalho do resultado
  vazio, Opine aberto × enviado.

## Princípios da visão

Princípio 4: o navegador entende a sequência e manda só o resultado já resumido (por exemplo,
"abriu a carta na posição 2–5"); o servidor nunca vê duas ações da mesma pessoa ligadas entre si.
Só nomes e valores de uma lista fechada, sem texto livre.

## Decisões

- **2026-10-21 — o navegador resume a sequência:** medir "a busca terminou em clique na 3ª posição"
  normalmente exige ligar eventos por uma sessão com ID; aqui o navegador acompanha a busca e manda
  um evento só quando ela termina.
- **Lista fechada única**, no backend (`UsageEvents.kt`), no frontend (`utils/usage-events.ts`) e em
  `docs/uso.md`, que serve de lista pública do que é medido; o resto é descartado.
- **Envio em lote** a cada 30 s, ao juntar 20 eventos e quando a aba fica oculta (`sendBeacon`), não
  uma requisição por clique.
- **Complemento sem código:** observar 4 ou 5 pessoas usando o app por 15 minutos mostra o que
  nenhum número mostra.

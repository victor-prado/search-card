# Métricas de uso

O que o Mana Bem conta sobre o próprio uso, como ver e como desligar. Por que é assim: propostas
[003](produto/propostas/003-metricas-de-uso.md) (uso) e [008](produto/propostas/008-metricas-de-comportamento.md)
(comportamento).

**Só totais, sem identificar ninguém.** Nenhuma tabela tem IP, ID, cookie ou dado do navegador. O
navegador guarda no `localStorage` só as datas das próprias visitas (`mana-bem:visits`), que nunca
saem do aparelho; ele resume o que viu e o servidor só soma. O IP do limitador de envios fica só na
memória.

## Onde ver

- **Toda segunda de manhã** (8h51 em São Paulo), uma issue no repositório privado do feedback com os
  números da semana anterior: navegadores, quem voltou, buscas, termos sem resultado, cartas mais
  abertas e o comportamento. Usa o mesmo token do feedback (`FEEDBACK_GITHUB_TOKEN` e
  `FEEDBACK_GITHUB_REPO`, ver [`feedback.md`](feedback.md)); sem eles, o resumo sai só no log.
- **À mão**, no banco (como conectar: [`feedback.md`](feedback.md#como-conectar-no-banco-do-render)),
  com as consultas abaixo.
- Os contadores ficam em memória e vão para o banco a cada minuto: o que aconteceu no último minuto
  ainda não aparece.

## O que é contado

Dias e semanas no fuso de São Paulo; a semana começa na segunda.

### No servidor (`usage_daily`, por dia)

| Métrica | O que conta |
|---|---|
| `visit.daily` | Navegadores que abriram o app no dia (cada um avisa uma vez por dia) |
| `visit.week_first` | … dos quais era a primeira visita da semana — somado na semana, **navegadores na semana** |
| `visit.week_returning` | … e que também vieram na semana anterior — **gente voltando** |
| `visit.first_ever` | … e que nunca tinham vindo |
| `search.name` · `search.text` · `search.browse` | Buscas por nome, pelo texto da carta, ou só com filtros (só a primeira página; inclui as feitas enquanto se digita) |
| `search.<modo>.empty` | … que não acharam nada |
| `autocomplete` · `autocomplete.empty` · `autocomplete.matched_pt` | Pedidos de sugestão; sem nenhuma; com a primeira pelo nome em português |
| `detail.views` | Detalhes de carta abertos |

A contagem ao vivo da gaveta de filtros do celular (uma busca de um resultado só) não conta como busca.

### Por semana

- `usage_card_views`: cartas abertas, por carta.
- `usage_zero_results`: termos das buscas **sem filtros** que não acharam nada, em minúsculas, sem
  acento e com até 100 caracteres. **Apagados depois de 8 semanas.**

### Eventos do navegador (`usage_events`, por dia)

A lista fechada — o backend descarta o resto. Fica em `usage/UsageEvents.kt` e
`frontend/src/utils/usage-events.ts`; mude os três (com este documento) juntos.

| Evento | Propriedades | Responde |
|---|---|---|
| `search_outcome` | `outcome`: `clicked`, `refined` (outra busca em até 60 s sem abrir carta), `abandoned`; `position`: `1`, `2-5`, `6-20`, `next_page`; `mode`: `name`, `text`, `browse` | A busca acha o que a pessoa quer? |
| `search_entry` | `via`: `suggestion`, `enter`, `debounce`; `suggestion_position`: `1`, `2-3`, `4-10` | O autocomplete ajuda? |
| `filter_used` | `filter`: `color`, `color_scope`, `type`, `cmc`, `rarity`, `format`, `sort`; `result`: `some`, `none` | Quais filtros são usados? |
| `client` | `device`: `phone`, `tablet`, `desktop`; `display`: `browser`, `standalone` (PWA instalado) | Celular ou computador? |
| `api_error` | `endpoint`: `search`, `autocomplete`, `detail`, `printings`, `tournaments`, `deck`, `feedback`; `kind`: `network`, `timeout`, `4xx`, `5xx` | Onde o app falha? |
| `search_time` | `duration`: `<0.5s`, `0.5-2s`, `>2s` | A busca está lenta? |
| `detail_lang_pt` | — | O português no detalhe é usado? |
| `price_link` | — | O preço convertido basta, ou a pessoa vai atrás do preço das lojas na LigaMagic? (proposta 009) |
| `rulings_more` | — | As notas de regras do detalhe são lidas além das três primeiras? (proposta 007) |
| `printings_open` | — | A escolha de impressão do detalhe é aberta? (proposta 015: o critério é pelo menos 10% dos detalhes) |
| `printing_select` | `position` na lista como mostrada: `1`, `2-5`, `6-20`, `21+`; `sort`: `newest`, `cheapest`; `pt_only`: `true`, `false` | Quem abre escolhe outra impressão? A mais barata, uma em português, uma recente? |
| `tournament_section_view` | `format`: `pauper`, `modern`, `commander` (o formato em que a carta é mais jogada; `commander` é o cEDH do TopDeck.gg, proposta 017) | Quantas vezes a seção "Em torneios" aparece no detalhe? Uma vez por carta aberta (proposta 016) |
| `deck_open` | `from`: `card` (pela seção "Em torneios" do detalhe), `direct` (por um link ou recarregando a página) | Quem vê a seção abre os decks? (proposta 016: o critério é pelo menos 5% das vezes em que a seção aparece) |
| `advanced_filters_open` | `from`: `home` ("Filtros avançados" na página inicial), `card` ("Busca avançada" no detalhe, proposta 012); sem `from`, os enviados antes de 2026-11, todos da página inicial | Quem chega abre os filtros avançados ou só digita? E no detalhe, alguém começa uma busca nova com filtros? |

`props` guarda as propriedades como `chave=valor` em ordem alfabética, separadas por `;`
(ex.: `mode=name;outcome=clicked;position=1`), para manter a combinação.

## Consultas

```sql
-- Navegadores por semana e quantos voltaram da anterior
SELECT date_trunc('week', day)::date AS semana,
       SUM(value) FILTER (WHERE metric = 'visit.week_first')     AS navegadores,
       SUM(value) FILTER (WHERE metric = 'visit.week_returning') AS voltaram,
       SUM(value) FILTER (WHERE metric = 'visit.first_ever')     AS novos
FROM usage_daily GROUP BY 1 ORDER BY 1 DESC;

-- Buscas por dia e quantas não acharam nada
SELECT day, metric, value FROM usage_daily WHERE metric LIKE 'search.%' ORDER BY day DESC, metric;

-- Termos sem resultado desta semana
SELECT mode, term, count FROM usage_zero_results
WHERE week = date_trunc('week', now() AT TIME ZONE 'America/Sao_Paulo')::date ORDER BY count DESC LIMIT 30;

-- Cartas mais abertas na semana passada
SELECT COALESCE(c.name, v.card_id) AS carta, v.count FROM usage_card_views v
LEFT JOIN cached_cards c ON c.id = v.card_id
WHERE v.week = date_trunc('week', now() AT TIME ZONE 'America/Sao_Paulo')::date - 7 ORDER BY v.count DESC LIMIT 20;

-- Como as buscas terminaram nos últimos 7 dias
SELECT props, SUM(count) FROM usage_events
WHERE name = 'search_outcome' AND day > current_date - 7 GROUP BY props ORDER BY 2 DESC;
```

## Variáveis

| Variável | Padrão | Uso |
|---|---|---|
| `USAGE_ENABLED` | `true` | `false` desliga tudo: nada é contado e `POST /api/usage` só responde 204 |
| `USAGE_RATE_LIMIT_MAX` / `USAGE_RATE_LIMIT_WINDOW` | `30` / `10m` | Envios do navegador por IP |
| `USAGE_REPORT_ENABLED` | `true` (`false` no staging) | O resumo semanal |
| `USAGE_REPORT_CRON` | `0 51 8 * * MON` | Quando ele sai (cron do Spring, horário de São Paulo) |
| `USAGE_REPORT_ON_STARTUP` | `false` | `true` manda o resumo também ao subir — para ver sem esperar a segunda |

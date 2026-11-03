# 010 — Sem histórico de preço

**Status:** em andamento

## O problema

O detalhe da carta mostra um gráfico com a tendência do preço (30 dias, 90 dias ou 1 ano). Não
sabemos se alguém usa, e ele custa caro: o `price_history`, que alimenta o gráfico, ganha ~30 mil
linhas por dia e é a tabela que vai levar o banco ao limite de 1 GB do plano em cerca de um ano
([arquitetura](../../../arquitetura.md) §6).

## Evidência

- Intuição: quem consulta uma carta quer saber quanto ela custa hoje; a variação de preço interessa
  mais a quem compra e vende, que usa outras ferramentas.
- Nenhum pedido de feedback no "Opine" falou do gráfico, e não há métrica de uso dele (nenhum evento
  conta a troca de período nem a interação com o gráfico).
- O crescimento do `price_history` é o item "em aberto" mais antigo do banco.

## A menor versão

- **Detalhe só com o preço de hoje:** o bloco "Preço estimado" perde o seletor de período e o
  gráfico. Continuam o valor em reais, o dólar com a cotação usada, o aviso de que é uma estimativa
  (agora "Preço de hoje nos EUA…") e o link "Ver na LigaMagic".
- **Depois, o backend:** sai o endpoint `GET /api/cards/{id}/prices`, o sync deixa de gravar o
  snapshot diário e a tabela é apagada (tarefas 92 a 94), nessa ordem, para os PWAs antigos em cache
  não quebrarem.

## Como saber se deu certo

- Ninguém sente falta: nenhum feedback no "Opine" pedindo o gráfico de volta nas semanas seguintes.
- O banco para de crescer com o sync: o tamanho no painel do Render fica estável.

## Fora desta proposta

- **Trocar a edição no detalhe** (ver o preço de cada impressão): explorada junto, mas fica para
  depois; hoje está no "Não" da visão.
- **Guardar menos dias ou só as mudanças de preço:** manteria o gráfico com menos dados, mas não
  responde se ele é útil. Se o feedback pedir a tendência de volta, a discussão recomeça por aqui.

## Princípios da visão

- **Princípio 5 (rápido e leve):** o detalhe faz uma requisição a menos.
- **Princípio 6:** o preço continua uma estimativa, dizendo de onde vem.
- A visão deixa de citar "a tendência" no que o Mana Bem é hoje.

## Decisões

- **2026-11-03 — tirar o histórico, sem trocar por outra coisa:** a hipótese é que o preço de hoje
  basta; o custo de manter o histórico (banco, sync, código) não se paga sem sinal de uso.
- **2026-11-03 — tela primeiro, dados por último:** o frontend sai antes do endpoint, e o endpoint
  antes de parar de gravar; o `DROP TABLE` é a última tarefa (94), porque não tem volta.
- **2026-11-03 — tabela apagada pela migração V12** (tarefa 94), junto com o código que a gravava e
  lia.
- **Pendente — os dados já gravados em produção:** guardar uma cópia do histórico antes de a V12
  rodar lá, ou apagar sem cópia. A V12 só vai para a `main` depois dessa decisão.

# 009 — Preço em reais

**Status:** aprovada (2026-10-22)

## O problema

O preço é das coisas que mais agradam no app, mas aparece em dólar: quem joga no Brasil precisa
converter de cabeça, e o número não diz de onde vem. Quem quer o preço das lojas daqui não tem
caminho a partir do Mana Bem.

## Evidência

- Conversa com quem usa: o preço agrada, o dólar confunde.
- Hoje o preço é o `usd` do Scryfall: o preço de mercado do TCGplayer (EUA) da impressão
  representativa.
- Em 2026-10-22, conferimos à mão, nas lojas brasileiras, nove cartas de R$ 10 a R$ 800 (Sheoldred,
  the Apocalypse, Rhystic Study, The One Ring, Smothering Tithe, Cyclonic Rift, Orcish Bowmasters,
  Thoughtseize, Sol Ring, Counterspell). O dólar convertido pela PTAX do dia já é uma estimativa
  boa do preço no Brasil; a estimativa é que cerca de 10% das cartas fujam dela.

## A menor versão

- **Preço em reais em todo lugar onde hoje há dólar:** na tabela e nos cartões da busca, no detalhe
  e no gráfico de tendência. O valor em US$ continua no detalhe, em tom secundário, ao lado do valor
  em reais.
- **Rótulo honesto:** "≈ R$ 340 · preço nos EUA convertido pelo dólar do dia". O aviso de preço
  estimado diz de onde vem o número: "Referência do mercado americano (TCGplayer, via Scryfall),
  convertida pela cotação do Banco Central. Nas lojas brasileiras pode ser diferente."
- **Link "Ver preços na LigaMagic"** no detalhe, para a página da carta lá pelo nome em inglês. É só
  um link, sem dado deles e sem comissão.
- **Gráfico:** cada dia convertido pela cotação daquele dia, então a linha mostra também o efeito
  do câmbio, que é o que se sente aqui.
- **Cotação:** a PTAX de venda do Banco Central (API Olinda, dados abertos), buscada pelo job de
  sync e guardada por data.

## Como saber se deu certo

- O feedback do Opine deixa de citar o dólar, e ninguém reclama de o preço ser muito diferente do
  das lojas.
- Um evento novo na lista fechada da [proposta 008](008-metricas-de-comportamento.md), o clique no
  link da LigaMagic, mostra se ele é usado; muito uso diz que o preço convertido não basta e reabre a discussão de um preço brasileiro de verdade.

## Fora desta proposta

- **Taxa sobre a conversão** ("custo Brasil"): a conferência de 2026-10-22 não mostrou necessidade,
  e um fator fixo erraria para mais e para menos conforme a carta.
- **Preço das lojas brasileiras.** A LigaMagic não tem API e diz que não vai ter, e seus termos
  protegem os dados; raspar o site contraria o princípio 6. A MYP Cards também não tem API pública.
  O caminho realista é uma parceria com uma loja (arquivo diário de estoque e preço em troca de um
  link rastreado), mas isso é monetização: entra numa proposta própria, que precisa mudar a visão
  ("monetização só depois de contas").
- **Outras referências** (Cardmarket em euro, CardTrader): a conversão do dólar já responde à
  pergunta, e mais um número confunde.
- **Escolher a moeda** (reais ou dólar): sem conta, seria mais uma preferência no navegador; o US$
  ao lado, no detalhe, basta por enquanto.

## Princípios da visão

- **Princípio 6:** o preço continua sendo uma estimativa e diz de onde vem; a LigaMagic aparece só
  como link.
- **Princípio 5:** a busca não chama nada de fora. A cotação vem pelo sync e fica no banco, como o
  catálogo.

## Decisões

- **2026-10-22 — conversão simples, sem taxa:** a conferência à mão das cartas da amostra mostrou que
  o dólar convertido já fica perto do preço daqui; uma taxa trocaria um erro pequeno e explicável
  por outro, maior em parte das cartas.
- **2026-10-22 — PTAX de venda do Banco Central:** é a referência oficial, gratuita e publicada por
  dia útil. Sem cotação no dia (fim de semana, feriado, falha da API), vale a última disponível.
- **2026-10-22 — o histórico continua em dólar:** `price_history` não muda; a conversão é feita na
  leitura, com uma tabela pequena de cotações por data (~250 linhas por ano). Ordenar por preço
  continua pelo dólar, o que dá a mesma ordem.
- **2026-10-22 — link e não dado para a LigaMagic:** é a fonte mais usada no Brasil, e um link
  respeita os termos dela e ainda leva a pessoa ao preço real.
- **2026-10-23 — o link da LigaMagic pelo nome como ela escreve:** a página da carta lá
  (`?view=cards/card&card=`) é pelo nome em inglês, mas cada tipo de carta tem a sua grafia,
  conferida à mão no staging: split com o nome inteiro (`Fire // Ice`; pela metade, "Fire" cai numa
  busca enorme), aventura com barra simples (`Bonecrusher Giant / Stomp`) e duas faces pela frente
  (`Delver of Secrets`). Outros tipos (flip, por exemplo) vão pela frente, sem conferência.

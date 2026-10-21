# 003 — Métricas de uso

**Status:** em andamento (aprovada em 2026-10-21)

## O problema

A [visão](../visao.md) mede o sucesso por gente voltando e mais gente usando, mas hoje nada disso é
medido. Também não sabemos o que as pessoas buscam nem o que não encontram.

## Evidência

Nenhum número existe hoje; as decisões de produto dependem só do feedback.

## A menor versão

Contadores no próprio backend, só com totais, sem identificar ninguém:

- **Visitas, lembradas pelo navegador:** o app guarda no `localStorage` só as datas das próprias
  visitas, que nunca saem do aparelho. Uma vez por dia avisa o backend com três sim/não — primeira
  visita desta semana? esteve aqui na semana passada? primeira vez de todas? — e o backend só soma.
  Sem ID, IP ou cookie.
- **Contados no servidor:** buscas por modo (nome/texto), buscas sem resultado, buscas que acharam
  pelo nome em português, sugestões do autocomplete, detalhes abertos por carta.
- **Termos das buscas sem resultado** (só das buscas sem filtro), normalizados e guardados por 8
  semanas: o melhor sinal do que falta no app.
- **Resumo semanal** numa issue do repositório privado do feedback, toda segunda de manhã, e as
  consultas SQL em `docs/uso.md`.
- **Texto de privacidade** no Sobre ("De onde vêm os dados") dizendo que o app conta visitas e
  buscas sem identificar ninguém.

A mesma estrutura recebe os eventos de comportamento da [proposta 008](008-metricas-de-comportamento.md).

## Como saber se deu certo

Toda segunda dá para responder, sem abrir o banco: quantos navegadores usaram o app na semana,
quantos voltaram da anterior e quais buscas não acharam nada.

## Fora desta proposta

Qualquer rastreamento individual, anúncios, dados vendidos ou compartilhados; origem das visitas
(Google, redes sociais) e tipo de aparelho além do que a 008 mede.

## Princípios da visão

Princípio 4: nada que identifique a pessoa é guardado ou enviado; o servidor só soma. O princípio 4
da visão e os textos do app mudam junto para dizer o que é contado.

## Decisões

- **2026-10-21 — contadores próprios, não Plausible nem Umami:** sem cookie, essas ferramentas só
  reconhecem o visitante dentro de um dia ou de um período curto, e o retorno de uma semana para a
  outra é o sinal principal da visão; além disso, mandam dados a terceiros e costumam ser bloqueadas
  por bloqueadores de anúncio (a API do próprio app não é). Custo zero. Se um dia for preciso saber
  de onde vêm as visitas, o Umami (plano gratuito) pode se somar sem desfazer nada.
- **O navegador lembra, o servidor soma:** quem limpa o navegador ou usa dois aparelhos conta duas
  vezes. Para tendência semana a semana, não importa.
- **Fuso de São Paulo e semana ISO** (segunda a domingo) para os dias e semanas dos contadores.
- **Gravação em lote a cada minuto:** uma busca não ganha escrita no banco; um travamento perde no
  máximo um minuto de contagem.
- **2026-10-21 — o texto vai no Sobre, não no Opine:** a frase do Opine ("Guardamos só o que você
  escrever aqui") fala do formulário e continua verdadeira; o que o app conta é dito no Sobre, logo
  depois de onde vêm os dados, e o mockup acompanha.
- **Limite de envios por IP**, como o do feedback, para ninguém inflar os números; o IP fica só na
  memória do limitador.

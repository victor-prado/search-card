# 011 — Símbolos no texto da carta

**Status:** lançada (2026-11-05)

## O problema

O texto da carta aparece como vem do Scryfall: `{T}: Add {C}{C}.` em vez do símbolo de virar e dos
dois símbolos de mana incolor. Quem joga lê os símbolos de olho, como estão impressos na carta; as
chaves e as letras atrapalham a leitura e parecem erro do app — principalmente em habilidades
ativadas, custos híbridos ou phyrexianos (`{W/P}`) e energia (`{E}`).

## Evidência

- Intuição e o uso do próprio autor: o custo de mana já aparece com os símbolos oficiais
  (`ManaCost`, tarefa 21), e o texto logo abaixo, não — a diferença salta aos olhos.
- O Oracle do Scryfall usa a mesma notação de chaves em boa parte das cartas com habilidade
  ativada (todo `{T}:`), e as notas de regras da Wizards também (`{2}`, `{T}`).

## A menor versão

- No detalhe, o texto de cada face (Oracle em inglês **e** o texto impresso em português) mostra
  cada `{…}` com o símbolo oficial do `mana-font`, do tamanho da letra e alinhado ao texto, como na
  carta impressa. O que a fonte não tiver vira o mesmo círculo com texto do `ManaCost`.
- As notas de regras do detalhe fazem o mesmo.
- Leitor de tela: cada símbolo tem um nome em português ("virar", "mana branca", "dois de mana
  genérica", "mana azul ou vermelha"…), e não "chave T chave".
- O dado não muda: a API continua mandando o texto do Scryfall; a troca é só na tela.

## Como saber se deu certo

- Nenhuma carta conhecida mostra chaves no detalhe (conferido à mão numa lista de casos difíceis:
  Sol Ring, Birds of Paradise, Gitaxian Probe, Aetherworks Marvel, Who // What // When // Where //
  Why, uma carta Un com `{½}`) — em inglês e em português.
- O axe-core continua sem violações no detalhe (`e2e/a11y.spec.ts`).
- O Opine não traz reclamação de texto com chaves.

### O que se aprendeu

- **O Oracle nem sempre repete o símbolo:** na Aetherworks Marvel, a carta impressa tem seis
  símbolos de energia, e o Oracle de hoje diz "Pay six {E}". O app desenha o que o Oracle traz,
  sem juntar símbolos; é a errata atual, e o seletor já diz "Texto Oracle, com as erratas atuais".
- **O texto em português usa as mesmas chaves** (`{T}`, `{C}`…): os símbolos aparecem também
  com o Português escolhido, conferido em produção.
- **A carta dos testes é derivada:** os E2E usam `SYMBOLS_CARD`, a Lightning Bolt capturada com o
  texto trocado, porque nenhuma fixture tinha símbolos e não havia acesso à API para capturar uma.

## Fora desta proposta

- **Símbolos de lealdade** (`+1:`, `−2:` dos planeswalkers): não vêm entre chaves; desenhá-los como
  o escudo da carta é outra mudança, de layout, a discutir depois.
- **Texto de lembrete em itálico** (o que está entre parênteses): ajudaria a leitura, mas é outra
  convenção, e alguns parênteses não são lembrete.
- **Símbolos na busca e no autocomplete:** a lista não mostra o texto da carta. A busca por texto
  continua aceitando `{T}` digitado como texto.
- **Mudar o dado no banco ou na API:** a notação de chaves é o padrão do Scryfall e é o que a busca
  por texto usa.

## Princípios da visão

- **Princípio 2 (só tradução oficial):** o texto em português continua o impresso; só os símbolos
  passam a ser desenhados, como na própria carta.
- **Princípio 5 (leve no celular):** o `mana-font` já está no PWA (187 KB, para o custo de mana);
  não entra fonte nem imagem nova.
- **Princípio 6:** os símbolos são os oficiais, os mesmos do custo; o texto não é alterado.

## Decisões

- **2026-11-04 — trocar na tela, não no dado:** o texto do Scryfall com chaves é a referência (e o
  que a busca por texto encontra); o frontend só o desenha.
- **2026-11-04 — o mesmo mapa do custo de mana:** o texto usa `manaIcon` de `utils/mana.ts`, que já
  confere todos os símbolos contra o CSS do `mana-font`; um símbolo novo do Scryfall cai no círculo
  com texto, nunca some.
- **2026-11-04 — o que vira símbolo:** só a notação do Scryfall, em maiúsculas (`{T}`, `{2/W}`,
  `{W/U/P}`, `{CHAOS}`, `{½}`); qualquer outra coisa entre chaves fica como texto. O texto
  impresso em português usa a mesma notação: conferido em produção depois do lançamento.
- **2026-11-04 — energia sem círculo:** `{E}`, o caos de Planechase e o tíquete de Unfinity vêm
  impressos sem o círculo cinza; o texto os desenha assim, e o resto (mana, `{T}`, `{Q}`) no círculo.
- **2026-11-04 — o mockup ganha um trecho à parte:** nem o Delver do detalhe no desktop nem o Raio
  do celular têm símbolo no texto, e inventar um texto para uma carta real enganaria. O detalhe do
  mockup ganhou, logo abaixo, um trecho com o Sol Ring (`{T}: Add {C}{C}.`), com os símbolos do
  `mana-font` em 0,8em da letra, como no app. Editado direto no `mockup.html`, como as telas
  recentes, e não pelo `gerar-mockup-joinha.py`, que ficou na troca de identidade.

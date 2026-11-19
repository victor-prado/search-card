# Marca — Mana Bem (Joinha)

*Pra você mandar bem no Magic.* O símbolo é uma **gota de mana com um sinal de certo**: o "manda bem" em forma de desenho. Embaixo, as cinco cores do Magic como uma nota de cinco estrelas. Nome em Sora, paleta Mata e sol.

As telas com a marca aplicada estão em [`docs/mockup/mockup.html`](../mockup/mockup.html), gerado do mockup da Gota Arcana por [`exploracao/gerar-mockup-joinha.py`](exploracao/gerar-mockup-joinha.py), que registra o mapeamento de cores, letra, símbolos e textos. Depois da troca de identidade, as telas novas (página inicial, notas de regras, formatos, símbolos no texto, busca avançada no detalhe) foram editadas direto no `mockup.html`: rodar o gerador de novo apagaria essas mudanças.

**Decidida em 2026-10-19; o app migrou nas tarefas 53–60.** O app, os arquivos de [`svg/`](svg/) e [`png/`](png/) e o [`gerar-marca.py`](gerar-marca.py) são da Joinha. A Gota Arcana, anterior, está em [`historico/gota-arcana.md`](historico/gota-arcana.md) (telas em [`docs/mockup/historico/mockup-arcana.html`](../mockup/historico/mockup-arcana.html)); a identidade do Zé Maninha, anterior às duas, em [`historico/README.md`](historico/README.md).

## O símbolo

- **A gota:** verde de mata, com a face direita na sombra e um sinal de certo branco dentro, de traço grosso e pontas arredondadas.
- **Gravada** ([proposta 013](../produto/propostas/013-cordel-sutil.md), o Cordel sutil): a partir de 32 px, a face da sombra é uma hachura em diagonal, como numa xilogravura, e a face clara tem dois cortes de goiva brancos. O certo, as cinco cores e as cores não mudam. Abaixo de 32 px, a hachura vira borrão: fica a gota lisa.
- **As cinco cores:** bolinhas em fila embaixo da gota, na ordem da roda de cores do Magic — branco, azul, preto, vermelho e verde —, como uma nota de cinco estrelas. Contorno da cor do fundo, para separar as bolinhas da gota e umas das outras.

| Cor do Magic | Hex |
|---|---|
| Branco | `#EFE3BE` |
| Azul | `#2A6FD0` |
| Preto | `#3B3447` |
| Vermelho | `#D2373F` |
| Verde | `#1E8C55` |

Não há mascote: os estados do app usam o próprio símbolo.

| Variação | Quando usar |
|---|---|
| Símbolo (gota com o certo e as cinco cores) | Logo, Sobre, ilustração do topo da busca |
| Só a gota com o certo | Abaixo de ~38 px: gravada a partir de 32 px (dicas, carregando); lisa abaixo disso (favicon, logo pequeno, ao lado da contagem de resultados, filtro de cores) |
| Gota com o arco de sol girando em volta | Carregando (para com `prefers-reduced-motion`) |
| Gota apagada (cinza, com a hachura cinza, um traço no lugar do certo, bolinhas cinza) | Sem resultado, erro, carta ou página inexistente |
| Símbolo com faíscas de sol | Deu certo (agradecimento do "Opine") |
| Três cartas verdes com moldura de sol + o símbolo num círculo branco | Destaque do topo da busca |

Voz do app: amiga e direta, sem personagem — "6 cartas encontradas", "Nenhuma carta encontrada", "Recebemos seu recado".

## Cores

| Nome | Hex | Uso |
|---|---|---|
| Verde | `#1B7A5A` | Marca, gota, borda do campo de busca, linha do gráfico. Texto em branco: 5,3:1 |
| Verde escuro | `#14654A` | Botões, links, selecionado, pílula Legal. Em branco: 7,0:1 |
| Verde fundo | `#0F5240` | Face na sombra da gota, botões principais. Texto branco: 9,1:1 |
| Brilho | `#DDF6EA` | Realces claros |
| Verde claro | `#8FD9B6` · `#4FB389` | Verde sobre fundo escuro (links do rodapé, 9,3:1 na Mata fechada); detalhes. `#4FB389` não leva texto em fundo claro (2,6:1) |
| Sol | `#F2B33D` | Faíscas, arco do carregando, molduras das cartas, filete do rodapé. Sobre a Mata fechada, 8,2:1 |
| Sol escuro | `#D89B1C` | Contornos sobre fundo claro. **Só contorno e ornamento:** em branco dá 2,4:1, não serve para texto |
| Sol claro | `#FFD77A` | Botão "Opine", com texto Mata fechada (11,1:1) |
| Mata fechada | `#0F2A24` | Texto, rodapé e fundo escuro |
| Texto secundário | `#3F5550` | Texto de apoio (7,4:1 no fundo) |
| Fundo | `#F2F8F4` | Página |
| Faixa · Borda | `#DCEFE4` · `#D5E4DC` | Segmentados, chips, selo DFC · bordas |
| Dica | `#FFF3D6` | Caixas de dica |
| As cinco cores | ver tabela acima | Símbolo e filtros de cor |

Cores de aviso e das pílulas de legalidade: erro e Banida em vermelho, Legal no verde escuro, Restrita no sol claro (com texto Mata fechada), Não legal só com contorno. O mockup só desenha Legal e Não legal.

Todas as trocas de cor da Gota Arcana para a Joinha estão no dicionário `PALETA` do [`gerar-mockup-joinha.py`](exploracao/gerar-mockup-joinha.py) — é o mapa para os tokens de `frontend/src/css/app.scss` na migração.

## Tipografia

- **Sora** (700/800) — nome e títulos, desde a [proposta 015](../produto/propostas/015-sora-e-busca-em-pilula.md). Geométrica e larga, com cara de app atual e o negrito de verdade nos dois pesos. O nome vai em caixa normal, com o "Bem" em verde: "Mana **Bem**". Google Fonts, licença OFL. Antes dela, a Baloo 2 (redonda e cheia; a Cinzel da Gota Arcana era séria demais para o nome).
- **Nunito Sans** — texto corrido (400) e rótulos/botões (700/800), como antes. Google Fonts, licença OFL.

## Na interface

- **Cores das cartas** (custo de mana, símbolos no texto da carta e nas notas de regras, indicador de cor, filtro de cor e o chip da cor escolhida): símbolos de mana **oficiais** (`mana-font`) — o jogador espera os que já conhece. No filtro, cada símbolo tem o nome simples embaixo (Branco, Azul, Preto, Vermelho, Verde, Incolor = o C); marcado, o botão precisa de um sinal além da cor (borda verde e o anel).
- **As bolinhas** ficam para a marca: embaixo da gota e na explicação do símbolo, na página Sobre.
- **Raridade:** o diamante na cor da raridade — Comum preto, Incomum prata, Rara dourado, Mítica laranja-avermelhado —, sempre com o nome ao lado. O diamante fica só para a raridade.
- **Cartas:** no app, a imagem real do Scryfall, sem cortes; no mockup, uma silhueta genérica de carta.
- Nada de símbolos oficiais, verso de carta ou logo do Magic como identidade da marca (Política de Conteúdo de Fãs da Wizards): a marca é a gota com o certo.

## Regras rápidas

- Respiro em volta do logo: no mínimo metade da altura da gota.
- As cinco bolinhas a partir de ~38 px de altura; abaixo disso, só a gota com o certo.
- Tamanho mínimo: 100 px de largura (logo) e 16 px (gota).
- A gota gravada a partir de 32 px; abaixo, a lisa. O favicon e os ícones do PWA são sempre lisos.
- Não esticar, não trocar as cores, não girar o logo nem mudar a ordem das cores.
- No fundo escuro: nome em branco, "Bem" em verde claro (`#8FD9B6`), sol nas faíscas e no arco.

## Arquivos

Gerados por [`gerar-marca.py`](gerar-marca.py) (SVGs, também em `frontend/src/assets/marca/` e `frontend/public/icons/favicon.svg`) e [`gerar-png.mjs`](gerar-png.mjs) (PNGs e `favicon.ico`, também em `frontend/public/`). Para mudar uma forma ou cor, mude o script e rode os dois — não edite os arquivos à mão. O nome está em contorno (Sora 800 do `@fontsource` do frontend): os SVGs não dependem da fonte instalada.

```sh
python3 docs/marca/gerar-marca.py    # precisa de fonttools e brotli
node docs/marca/gerar-png.mjs        # PLAYWRIGHT_CHROMIUM=/caminho/do/chrome, se o do Playwright não estiver instalado
```

| Arquivo | Uso |
|---|---|
| `svg/logo-mana-bem.svg` · `png/logo-mana-bem.png` | Logo principal (símbolo + "Mana Bem", o "Bem" em verde), fundo claro |
| `svg/logo-mana-bem-fundo-escuro.svg` · `png/…-fundo-escuro.png` | Logo sobre a Mata fechada: nome em branco, "Bem" em verde claro |
| `svg/simbolo.svg` · `png/simbolo.png` | A gota com o certo e as cinco cores, sem o nome |
| `svg/gota.svg` · `png/gota.png` | Só a gota com o certo, lisa — abaixo de 32 px |
| `svg/gota-gravada.svg` · `png/gota-gravada.png` | Só a gota com o certo, gravada — de 32 a ~38 px (dicas, carregando) |
| `svg/simbolo-apagado.svg` | Sem resultado, erro, página inexistente |
| `svg/simbolo-faiscas.svg` | Deu certo (agradecimento do "Opine") |
| `svg/favicon.svg` · `png/favicon-16.png` · `png/favicon-32.png` · `png/favicon.ico` | Ícone da aba (só a gota) |
| `svg/icone-app.svg` · `png/icone-app-512.png` · `-192` | Ícone do app (PWA): o símbolo sobre a Mata fechada, cantos arredondados |
| `svg/icone-app-maskable.svg` · `png/icone-app-maskable-512.png` · `png/icone-app-180.png` | Fundo cheio com margem segura: *maskable* do PWA e `apple-touch-icon` (o iOS arredonda os cantos sozinho) |

A gota com o arco de sol girando (carregando) não é arquivo: é desenhada em `SearchLoading.vue`, para a animação parar com `prefers-reduced-motion` (tarefa 57).

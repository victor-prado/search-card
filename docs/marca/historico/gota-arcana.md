# Marca — Mana Bem (Gota Arcana)

> **Identidade anterior**, substituída no mockup pela Joinha em 2026-10-19 — a atual está em [`docs/marca/README.md`](../README.md). O app usa esta marca (tarefas 42–51) até a migração para a Joinha; os arquivos em `docs/marca/svg/`, `png/` e `frontend/` ainda são estes até lá. As telas estão em [`docs/mockup/historico/mockup-arcana.html`](../../mockup/historico/mockup-arcana.html).

*Pra você mandar bem no Magic.* O símbolo é uma **gota de mana lapidada como joia**, num anel de ouro velho com as cinco cores do Magic como pedras. Nome em Cinzel, paleta de joia.

O processo de escolha (quatro caminhos, antes e depois da paleta) está em [`exploracao/logo-paralelo.html`](../exploracao/logo-paralelo.html), e o mapeamento da identidade do Zé para esta em [`exploracao/gerar-mockup-arcana.py`](../exploracao/gerar-mockup-arcana.py). A identidade do Zé está em [`README.md`](README.md).

## O símbolo

- **A gota de cristal:** ametista, com a face direita na sombra e um diamante claro no coração, com um reflexo branco. Mana como pedra preciosa. É ametista porque não é de uma cor só: o app serve a qualquer deck.
- **O anel:** ouro velho, como o engaste de uma joia, com um segundo anel pontilhado por dentro.
- **As cinco pedras:** losangos com contorno de ouro, na ordem real da roda de cores do Magic — branco no topo, depois azul, preto, vermelho e verde no sentido horário.

| Pedra | Cor do Magic | Hex |
|---|---|---|
| Pérola | branco | `#ECE0BC` |
| Safira | azul | `#1F5FAE` |
| Ônix | preto | `#3B3447` |
| Rubi | vermelho | `#B3242F` |
| Esmeralda | verde | `#13784C` |

Não há mascote: os estados do app usam o próprio símbolo.

| Variação | Quando usar |
|---|---|
| Emblema (gota no anel com as pedras) | Logo, Sobre, ilustração do topo da busca |
| Só a gota | Abaixo de ~38 px (favicon, logo pequeno, ao lado da contagem de resultados) |
| Emblema com o arco de ouro girando | Carregando (para com `prefers-reduced-motion`) |
| Emblema apagado (gota tracejada, anel e pedras cinza) | Sem resultado, erro, carta ou página inexistente |
| Emblema com faíscas douradas | Deu certo (agradecimento do "Opine") |
| Três cartas com moldura de ouro + emblema | Destaque do topo da busca |

Voz do app: amiga e direta, sem personagem — "6 cartas encontradas", "Nenhuma carta encontrada", "Recebemos seu recado".

## Arquivos

Na tarefa 54 o `gerar-marca.py` passou a desenhar a Joinha e estes arquivos foram substituídos (os `emblema*.svg` viraram `simbolo*.svg`); os da Gota Arcana estão no git até o commit `af888fe`.

Gerados por [`gerar-marca.py`](../gerar-marca.py) (SVGs, também em `frontend/src/assets/marca/` e `frontend/public/icons/favicon.svg`) e [`gerar-png.mjs`](../gerar-png.mjs) (PNGs e `favicon.ico`, também em `frontend/public/`). Para mudar uma forma ou cor, mude o script e rode os dois — não edite os arquivos à mão. O nome está em contorno (Cinzel 700 do `@fontsource` do frontend): os SVGs não dependem da fonte instalada.

| Arquivo | Uso |
|---|---|
| `svg/logo-mana-bem.svg` · `png/logo-mana-bem.png` | Logo principal (emblema + "MANA BEM"), fundo claro |
| `svg/logo-mana-bem-fundo-escuro.svg` · `png/…-fundo-escuro.png` | Logo sobre a Noite: nome em marfim, ouro claro |
| `svg/emblema.svg` · `png/emblema.png` | A gota no anel com as cinco pedras, sem o nome |
| `svg/gota.svg` · `png/gota.png` | Só a gota — abaixo de ~38 px |
| `svg/emblema-apagado.svg` | Sem resultado, erro, página inexistente |
| `svg/emblema-faiscas.svg` | Deu certo (agradecimento do "Opine") |
| `svg/boas-vindas.svg` | Topo da busca: três cartas com moldura de ouro e o emblema |
| `svg/favicon.svg` · `png/favicon-16.png` · `png/favicon-32.png` · `png/favicon.ico` | Ícone da aba (só a gota) |
| `svg/icone-app.svg` · `png/icone-app-512.png` · `-192` | Ícone do app (PWA): emblema em ouro claro sobre a Noite, cantos arredondados |
| `svg/icone-app-maskable.svg` · `png/icone-app-maskable-512.png` · `png/icone-app-180.png` | Fundo cheio com margem segura: *maskable* do PWA e `apple-touch-icon` (o iOS arredonda os cantos sozinho) |

O emblema com o arco de ouro girando (carregando) não é arquivo: é desenhado em `SearchLoading.vue` (o `emblema.svg` com um arco por cima), para a animação parar com `prefers-reduced-motion`.

## Cores

| Nome | Hex | Uso |
|---|---|---|
| Ametista | `#5B34C9` | Marca, gota, borda do campo de busca, linha do gráfico. Aceita texto branco (7,6:1) |
| Ametista profunda | `#4A2AB0` | Botões, links, selecionado, pílula Legal |
| Ametista sombra | `#3A1D8C` | Face na sombra da gota |
| Brilho | `#EAE2FF` | Diamante da gota |
| Lilás | `#B7A0FF` · `#8F72E8` | Ametista sobre fundo escuro; contornos e detalhes. `#8F72E8` não leva texto em fundo claro (3,7:1) |
| Ouro velho | `#A8822F` | Anel, contorno das pedras, molduras, filete do rodapé. **Só contorno e ornamento:** em branco dá 3,6:1, não serve para texto pequeno |
| Ouro claro | `#D4AF5A` | Ouro sobre fundo escuro (faíscas, frase do logo no escuro) |
| Ouro do texto | `#7A5C1E` | Frase do logo no claro, quando o ouro precisa ser texto (6,2:1 em branco) |
| Ouro do botão | `#D8B25C` | Botão "Opine", com texto Noite (8,9:1) |
| Noite | `#1A1035` | Texto, rodapé e fundo escuro |
| Texto secundário | `#4A4260` | Texto de apoio |
| Fundo | `#F4F2F8` | Página |
| Faixa · Borda | `#E7E3EF` · `#E0DAEA` | Segmentados, chips, selo DFC · bordas |
| Dica | `#F6EFDD` | Caixas de dica |
| As pedras | ver tabela acima | Símbolo e filtros de cor |

Cores de aviso e das pílulas de legalidade: sucesso `#17875A`, erro e Banida `#D23B3B`, Legal na ametista profunda, Restrita no ouro do botão (com texto Noite), Não legal só com contorno. O mockup só desenha Legal e Não legal.

## Tipografia

- **Cinzel** (600/700) — nome e títulos. Romana de inscrição: ar de grimório sem virar fonte de RPG. No logo, caixa alta com espaçamento de 0,06em ("MANA BEM"); nos títulos, 0,01em. Google Fonts, licença OFL.
- **Nunito Sans** — texto corrido (400) e rótulos/botões (700/800). Google Fonts, licença OFL.

## Na interface

- **Filtros de cor:** cada cor é a sua pedra (losango com contorno de ouro e o nome da cor ao lado). Marcada, ela precisa de um sinal além da cor (anel ou check — a pedra não tem carinha para sorrir). Incolor é um círculo cinza tracejado — não é pedra.
- **Informação de carta** (custo de mana, indicador de cor): símbolos de mana **oficiais**, não as pedras — o jogador espera os que já conhece (`mana-font`).
- **Raridade:** o diamante na cor da raridade — Comum preto, Incomum prata, Rara dourado, Mítica laranja-avermelhado —, sempre com o nome ao lado. Não confundir com as pedras das cores: a raridade é um selo pequeno ao lado do nome, as pedras só aparecem no símbolo e nos filtros.
- **Cartas:** no app, a imagem real do Scryfall, sem cortes; no mockup, uma silhueta genérica de carta.
- Nada de símbolos oficiais, verso de carta ou logo do Magic como identidade da marca (Política de Conteúdo de Fãs da Wizards): a marca é a gota de cristal.

## Regras rápidas

- Respiro em volta do logo: no mínimo metade da altura da gota.
- Anel com as pedras a partir de ~38 px de altura; abaixo disso, só a gota.
- Tamanho mínimo: 100 px de largura (logo) e 16 px (gota).
- Não esticar, não trocar as cores, não girar o logo nem mudar a ordem das pedras.
- No fundo escuro: nome em marfim (`#F3EBD9`), ouro claro no anel e na frase.

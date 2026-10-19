# Marca — Mana Bem (histórico: Zé Maninha)

> **Identidade anterior**, substituída pela Gota Arcana na tarefa 42 (e esta pela Joinha em 2026-10-19, ver [`gota-arcana.md`](gota-arcana.md)) — a atual está em [`docs/marca/README.md`](../README.md). Fica aqui como registro: o app usou esta marca das tarefas 18 a 41.

*Pra você mandar bem no Magic.* Logo, mascote (Zé Maninha e as Manas) e ícones do app. Os SVGs têm o texto em contorno: não dependem da fonte instalada.
Canvas com o processo e as regras de uso: https://claude.ai/artifact/JueDBhuBECXD3GXZQ1UkwT · as telas com esta marca aplicada estão em [`docs/mockup/historico/mockup-ze.html`](../../mockup/historico/mockup-ze.html).

## Zé Maninha e as Manas

O Zé é uma gotinha de mana, o caçula de uma família de cinco irmãs: **as Manas**. Cada uma é uma cor de mana. Único menino da casa, cresceu ouvindo todo mundo chamar ele de "maninha", e o apelido pegou. O roxo do Zé é a mistura de tudo um pouco: ele não é de uma cor só, por isso ajuda jogador de qualquer deck.

As cinco gotinhas em volta da cabeça dele são as irmãs. Onde o Zé vai, elas vão junto, feito uma coroa. ("Mana", no Norte do Brasil, quer dizer irmã: o Zé é feito de mana e cercado de manas.)

| Irmã | Cor | Hex | Jeito |
|---|---|---|---|
| Alva | branco | `#F2DC9B` | A certinha. Sabe de cor o que é legal em cada formato. |
| Iara | azul | `#4A9BEA` | A estudiosa. Lê o texto de toda carta duas vezes. |
| Breu | preto | `#5C5370` | A ambiciosa. Sempre de olho no preço das cartas. |
| Brasa | vermelho | `#E5533D` | A esquentada. Ataca primeiro, pensa depois. |
| Mata | verde | `#2FA36B` | A raiz. Ama criatura grande e terreno de sobra. |

Voz do Zé: amigo de mesa — curto, leve e sem enrolação ("Achei 12 cartas pra você!", "Ops, o Zé não achou nada. Tenta outro nome?").

## Arquivos

| Arquivo | Uso |
|---|---|
| `svg/logo-mana-bem.svg` · `png/logo-mana-bem.png` | Logo principal (Zé com as Manas + nome), fundo claro |
| `svg/logo-mana-bem-fundo-escuro.svg` · `png/…-fundo-escuro.png` | Logo sobre fundo escuro (Tinta `#24164A` ou mais escuro) |
| `svg/gotinha.svg` · `png/gotinha.png` | Zé Maninha com as Manas, sem o nome |
| `svg/gotinha-simples.svg` | Só a gotinha, sem coroa, brilho nem bochechas — abaixo de ~38 px |
| `svg/favicon.svg` · `png/favicon-16.png` · `png/favicon-32.png` · `png/favicon.ico` | Ícone da aba do navegador (só a gotinha) |
| `svg/icone-app.svg` · `png/icone-app-512.png` · `-192` · `-180` | Ícone do app (PWA; o 180 é o `apple-touch-icon`) |
| `svg/icone-app-maskable.svg` · `png/icone-app-maskable-512.png` | Ícone *maskable* do PWA (fundo cheio, margem segura) |
| `svg/ze-maninha-*.svg` · `png/ze-maninha-*.png` | Expressões, com as Manas: feliz, piscadinha, pensando, comemorando, ops |

## Expressões do Zé Maninha

| Expressão | Quando usar |
|---|---|
| feliz | Padrão, logo, boas-vindas |
| piscadinha | Dicas e novidades |
| pensando | Carregando, buscando |
| comemorando | Achou, deu certo |
| ops | Erro, nada encontrado |

## Cores

| Nome | Hex | Uso |
|---|---|---|
| Roxo Mana | `#7B5CFF` | Marca, gotinha (não use com texto branco pequeno) |
| Roxo Profundo | `#5B3FE0` | Botões e links |
| Tinta | `#24164A` | Texto, fundo escuro |
| Amarelo Zé | `#FFC14D` | Ícone do app, destaques |
| Lavanda | `#F5F2FB` | Fundo claro |
| Lilás | `#C3B3FF` | Roxo sobre fundo escuro |
| Bochecha | `#FF8FB0` | Só no mascote |
| Sucesso / Erro | `#17875A` / `#D23B3B` | Avisos |
| As Manas | ver tabela acima | Coroa do Zé e filtros de cor |

## Tipografia

- **Fredoka** Bold (700) — títulos e logo. Google Fonts, licença OFL.
- **Nunito Sans** — texto corrido (400) e rótulos/botões (700). Google Fonts, licença OFL.

## Na interface

- **Filtros de cor:** cada cor é a irmã correspondente (gotinha com carinha + nome da cor); selecionada, ela sorri. Incolor é um círculo cinza tracejado — não é irmã.
- **Informação de carta** (custo de mana, indicador de cor): símbolos de mana **oficiais**, não as irmãs — o jogador espera os que já conhece. No app, pelo pacote `mana-font` ou pelos SVGs do `/symbology` do Scryfall (baixados pelo sync).
- **Raridade:** o diamante (losango lapidado) na cor da raridade — Comum preto, Incomum prata, Rara dourado, Mítica laranja-avermelhado —, sempre com o nome ao lado (a cor sozinha não basta para quem tem daltonismo). Não existe símbolo oficial de raridade: no Magic ela é a cor do símbolo da edição.
- **Cartas:** no app, a imagem real do Scryfall, sem cortes; no mockup, uma silhueta genérica de carta.
- Nada de símbolos oficiais, verso de carta ou logo do Magic como identidade da marca (Política de Conteúdo de Fãs da Wizards): a marca são o Zé e as Manas.

## Regras rápidas

- Respiro em volta do logo: no mínimo metade da altura da gotinha.
- Coroa das Manas a partir de ~38 px de altura (com olhinhos a partir de ~60 px); abaixo disso, só a gotinha.
- Tamanho mínimo: 100 px de largura (logo) e 16 px (gotinha).
- Não esticar, não trocar as cores, não girar o logo. O Zé (e as irmãs) podem se mexer em ilustrações; o logo, não.

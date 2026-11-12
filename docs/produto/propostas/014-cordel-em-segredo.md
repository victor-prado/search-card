# 014 — Cordel em segredo

**Status:** lançada (2026-11-12)

## O problema

Com o [Cordel sutil](013-cordel-sutil.md) no ar, o detalhe da carta mostra o cordel em todo lugar:
um filete por dentro de cada cartão, uma linha dupla de ponta a ponta sob cada título e uma
vinheta sob o nome da carta. O estilo agradou, mas no detalhe ele ainda chama atenção. A ideia é
que o cordel seja um segredo da página: à primeira vista a tela é limpa, e quem olha com calma
encontra os sinais de folheto.

## Evidência

- Intuição do autor, depois de ver o Cordel sutil em produção.
- Exploração visual com o detalhe inteiro no desktop e no celular, comparando três modos (no ar
  hoje, em segredo e sem cordel), com cada toque ligável. O modo "em segredo" foi o escolhido.

## A menor versão

Só no detalhe da carta. O papel e a gota gravada da proposta 013 continuam iguais em todo o app.
O mockup (`docs/mockup/mockup.html`, o detalhe no desktop e no celular, e o da busca avançada) já mostra assim:

1. **Cantoneiras:** no lugar do filete que contorna o cartão, só os quatro cantos dele: um filete
   duplo de 16 px em cada canto, 6 px para dentro da borda, no tom das divisórias (`--divider`;
   na dica, o amarelo do filete dela). Valem para as faces, os formatos, as notas de regras, o
   preço e a dica, como os cantos de moldura das capas de folheto.
2. **Filete só na face mostrada:** a face que está na imagem, a de borda verde, é o único cartão
   com o filete fino inteiro por dentro. Nas cartas de uma face, nenhum cartão tem.
3. **Marca curta no título:** a linha dupla de ponta a ponta sob "Formatos" e "Notas de regras"
   vira um filete duplo de 28 px logo abaixo do título, alinhado à esquerda, em `--border-strong`.
   O rótulo "Preço estimado" ganha a mesma marca. A primeira nota de regras volta a ter a linha de
   cima.
4. **Fim de folheto:** a vinheta sai de baixo do nome da carta e vai para o pé da página, centrada
   antes do rodapé: dois filetes duplos de 44 px com a gota no meio, onde os folhetos põem o "fim".

## Como saber se deu certo

- O axe-core continua sem violações no detalhe (`e2e/a11y.spec.ts`), também no alto contraste do
  Windows.
- Quem usa não estranha: o Opine não traz reclamação do visual do detalhe, e a volta semanal não
  cai nas quatro semanas depois do lançamento (o resumo de segunda, `docs/uso.md`).

### O que se aprendeu

- **Ordem dos commits no push:** desta vez a `staging` e a `main` foram primeiro para o commit da
  tarefa 111, o último que mexe em `frontend/`, e a documentação veio depois. O Render reconstruiu
  o site sozinho, sem o *Manual Deploy* que a 013 precisou.
- **Push que cancela o CI:** o `ci.yml` cancela a execução em andamento quando chega um push novo
  na mesma branch (`cancel-in-progress`). O CI da tarefa 110 foi cancelado pelo push da 111; para
  não perder o da 111, o commit de documentação esperou numa branch local até o CI dela ficar
  verde.
- **O mockup estava cortado:** a tela "Busca avançada no detalhe — desktop" terminava no meio desde
  a proposta 012, e só apareceu ao aplicar os toques nela. Vale conferir que o `mockup.html` fecha
  todas as tags depois de editá-lo.

## Fora desta proposta

- **Fora do detalhe:** a busca, a página inicial e o Sobre já só têm o papel e a gota gravada.
- **Mudar o papel ou a gota gravada:** ficam como na proposta 013.
- **Uma surpresa interativa** (algo que aparece ao passar o mouse ou ao tocar): o segredo é só
  visual, sem nada que dependa de interação.

## Princípios da visão

- **Princípio 5 (leve no celular):** nada de imagem nova; as cantoneiras são uma pseudo-borda
  com máscara em CSS.
- **Princípio 6 (Scryfall e Wizards):** nada toca na imagem da carta.
- Não contraria nenhum princípio e não muda a visão.

## Decisões

- **2026-11-12 — substitui os toques da 013 no detalhe:** o filete inteiro em todos os cartões,
  a linha dupla de largura toda sob os títulos e a vinheta sob o nome saem; o que fica do cordel no
  detalhe é o desta proposta. A 013 continua valendo para o papel e a gota gravada.
- **2026-11-12 — a gota do fim de folheto é a lisa:** com 20 px, a hachura da gravada vira borrão
  (a regra da marca é gravada a partir de 32 px), como na vinheta da 013.
- **2026-11-12 — alto contraste do Windows:** lá as bordas viram a cor do sistema, e as
  cantoneiras ficariam fortes, sem o efeito de segredo; elas somem (`forced-colors: active`). A
  marca curta e o fim de folheto, que também são bordas, ficam.
- **2026-11-12 — o mockup editado por script,** como na 013: as classes `cantoneiras`, `marca` e
  `fim-de-folheto` estão no `<style>` do `mockup.html`, e o detalhe do desktop e do celular as usa,
  como também o detalhe por trás do painel na "Busca avançada no detalhe — desktop" (o painel não).
  Essa tela estava cortada desde o mockup da proposta 012: terminava nas notas de regras, sem o
  preço, o rodapé e o fecho das tags, e as telas seguintes ficavam dentro dela. Ganhou o resto do
  detalhe, igual ao da tela do detalhe.

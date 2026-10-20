# 001 — Feedback anônimo ("Opine")

**Status:** lançada (2026-10, tarefas 28–33). Escrita depois, a partir do PRD v4 §3.4.

## O problema

Com o app em beta, não havia como quem usa dizer o que achou, nem como saber para que as pessoas
querem o Mana Bem.

## Evidência

Intuição: o app acabava de entrar em beta, sem nenhum canal com quem usa.

## A menor versão

Um diálogo "Opine" ("Conta pra gente") no cabeçalho e na página Sobre, com duas perguntas — para que
você usaria o Mana Bem e "diga o que quiser" — e um nome opcional. Cada recado vai para o banco e
vira uma issue num repositório privado do GitHub, que avisa por e-mail. Quem deixa o nome pode
aparecer nos agradecimentos da página Sobre, depois de aprovado à mão.

## Como saber se deu certo

Chegam recados, e algum deles muda uma decisão de produto.

## Fora desta proposta

Resposta a quem mandou (não há contato), votação de ideias, feedback público.

## Princípios da visão

Princípio 4 (sem dado pessoal): o formulário é anônimo — sem conta, e-mail nem IP guardado (o IP só
fica na memória do limitador de envios). Não é uma conta de usuário.

## Decisões

- **Nome só depois de aprovado à mão** ("pode aparecer", não "vai aparecer"); quem quiser sai pedindo
  num novo recado. Moderação em [`docs/feedback.md`](../../feedback.md).
- **Cópia no GitHub:** o feedback não se reconstrói pelo sync, como o catálogo; a issue é uma segunda
  cópia e o aviso por e-mail.
- **Limite de 5 recados por IP por hora** e uma armadilha para robôs, sem captcha.

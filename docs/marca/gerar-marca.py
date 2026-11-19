"""Gera os SVGs da marca Joinha (tarefa 54).

    python3 docs/marca/gerar-marca.py       # na raiz do repo; precisa de fonttools e brotli
    node docs/marca/gerar-png.mjs           # depois, os PNGs (Chromium do Playwright do frontend)

Escreve em docs/marca/svg/, frontend/src/assets/marca/ e frontend/public/icons/favicon.svg.
As formas são as do mockup (docs/marca/exploracao/gerar-mockup-joinha.py). O nome "Mana Bem"
sai em contorno, a partir da Sora 800 do @fontsource do frontend (proposta 015): os SVGs não dependem da fonte.
A Gota Arcana, que este script gerava antes, está em docs/marca/historico/gota-arcana.md.

A gota gravada (proposta 013, tarefa 104) troca o verde chapado da face da sombra por uma hachura
de gravura e põe dois cortes de goiva na face clara; o certo, as cinco cores e as cores não mudam.
Vale a partir de 32 px: a gota lisa (gota.svg) fica para o favicon e os usos pequenos, e os
ícones do PWA continuam lisos.
"""
import os
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen

RAIZ = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
FONTE = os.path.join(RAIZ, 'frontend/node_modules/@fontsource/sora/files/sora-latin-800-normal.woff2')

DROP = 'M50 4 C44 16 14 46 14 70 C14 92 30 108 50 108 C70 108 86 92 86 70 C86 46 56 16 50 4 Z'
DROP_R = 'M50 4 C56 16 86 46 86 70 C86 92 70 108 50 108 Z'
CHECK = 'M32 66 L45 79 L70 50'
FAISCA = 'M0 -8 Q1.6 -1.6 8 0 Q1.6 1.6 0 8 Q-1.6 1.6 -8 0 Q-1.6 -1.6 0 -8 Z'
VERDE, FUNDO, MATA, SOL = '#1B7A5A', '#0F5240', '#0F2A24', '#F2B33D'
VERDE_CLARO, BRANCO = '#8FD9B6', '#FFFFFF'
# As cinco cores, na ordem da roda: branco, azul, preto, vermelho e verde
CORES = ['#EFE3BE', '#2A6FD0', '#3B3447', '#D2373F', '#1E8C55']
# Gota gravada: a hachura da face da sombra (fundo, traço) e os dois cortes de goiva da face clara
HACHURA = {'mb-hachura': ('#14654A', FUNDO), 'mb-hachura-apagada': ('#B3BFB9', '#9DABA4')}
GOIVAS = 'M28 56 Q31 46 38 37 M23 74 Q23 67 26 61'


def hachura(apagada=False):
    """O padrão da gota gravada, em diagonal, no quadro da gota: acompanha a escala dela."""
    nome = 'mb-hachura-apagada' if apagada else 'mb-hachura'
    fundo, traco = HACHURA[nome]
    return (f'<defs><pattern id="{nome}" patternUnits="userSpaceOnUse" width="8" height="8" patternTransform="rotate(38)">'
            f'<rect width="8" height="8" fill="{fundo}"/><line x1="0" y1="0" x2="0" y2="8" stroke="{traco}" stroke-width="4.4"/>'
            '</pattern></defs>')


def gota(x, y, k, apagada=False, gravada=False):
    """A gota com o certo, centrada em (x, y) com escala k (no quadro dela, 100×112, centro em 50,56).

    Gravada, a face da sombra vira hachura (o SVG precisa do hachura() correspondente) e a face clara
    ganha os cortes de goiva."""
    clara, sombra = ('#C9D3CE', '#B3BFB9') if apagada else (VERDE, FUNDO)
    if gravada:
        sombra = 'url(#mb-hachura-apagada)' if apagada else 'url(#mb-hachura)'
    corpo = f'<path d="{DROP}" fill="{clara}"/>'
    if gravada:
        corpo += f'<path d="{GOIVAS}" fill="none" stroke="#FFFFFF" stroke-width="2.6" stroke-linecap="round" opacity="0.55"/>'
    corpo += f'<path d="{DROP_R}" fill="{sombra}"/>'
    if apagada:
        corpo += '<path d="M38 62 L62 62" stroke="#FFFFFF" stroke-width="9" stroke-linecap="round"/>'
    else:
        corpo += f'<path d="{CHECK}" fill="none" stroke="#FFFFFF" stroke-width="11" stroke-linecap="round" stroke-linejoin="round"/>'
    return f'<g transform="translate({x} {y}) scale({k}) translate(-50 -56)">{corpo}</g>'


def pontos(contorno=BRANCO, apagado=False):
    """As cinco cores em bolinhas embaixo da gota, com o contorno da cor do fundo."""
    cores = ['#E3E6E4'] * 5 if apagado else CORES
    return ''.join(f'<circle cx="{28 + i * 16}" cy="108" r="6" fill="{c}" stroke="{contorno}" stroke-width="1.8"/>'
                   for i, c in enumerate(cores))


def simbolo(contorno=BRANCO, apagado=False, gravado=False):
    """A gota com o certo e as cinco cores, no quadro 120×120."""
    defs = hachura(apagado) if gravado else ''
    if apagado:
        return defs + gota(60, 50, 0.8, apagada=True, gravada=gravado) + pontos('#B3BFB9', apagado=True)
    return defs + gota(60, 50, 0.8, gravada=gravado) + pontos(contorno)


def faiscas():
    return ''.join(f'<path transform="translate({x} {y}) scale({k})" d="{FAISCA}" fill="{SOL}"/>'
                   for x, y, k in [(14, 14, 1.1), (106, 16, 0.9), (110, 76, 1.2), (8, 80, 0.8), (90, 2, 0.7)])


class Nome:
    """"Mana Bem" em contorno, na Sora 800, em caixa normal: um path por palavra, para o "Bem" em verde."""

    def __init__(self, tamanho):
        self.fonte = TTFont(FONTE)
        self.k = tamanho / self.fonte['head'].unitsPerEm
        self.capitular = self.fonte['OS/2'].sCapHeight * self.k

    def palavra(self, texto, x):
        glifos, cmap, hmtx = self.fonte.getGlyphSet(), self.fonte.getBestCmap(), self.fonte['hmtx']
        pen = SVGPathPen(glifos)
        for ch in texto:
            g = cmap[ord(ch)]
            glifos[g].draw(TransformPen(pen, (self.k, 0, 0, -self.k, x, 0)))
            x += hmtx[g][0] * self.k
        return pen.getCommands(), x

    def desenha(self, cor_mana, cor_bem):
        """(corpo, largura), com a linha de base em y = 0."""
        mana, x = self.palavra('Mana ', 0)
        bem, x = self.palavra('Bem', x)
        return f'<path d="{mana}" fill="{cor_mana}"/><path d="{bem}" fill="{cor_bem}"/>', x


def svg(largura, altura, viewbox, corpo, titulo=None):
    rotulo = f' role="img" aria-label="{titulo}"><title>{titulo}</title>' if titulo else ' aria-hidden="true">'
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="{largura}" height="{altura}" viewBox="{viewbox}"{rotulo}{corpo}</svg>\n'


def logo(escuro=False):
    """Símbolo de 120 + nome de 52 px, com as maiúsculas centradas no símbolo (como o cabeçalho do mockup)."""
    nome = Nome(52)
    letras, w = nome.desenha(*((BRANCO, VERDE_CLARO) if escuro else (MATA, VERDE)))
    largura = round(120 + 24 + w + 4)
    base = 60 + nome.capitular / 2
    fundo = f'<rect x="-8" y="-8" width="{largura + 16}" height="136" rx="16" fill="{MATA}"/>' if escuro else ''
    corpo = fundo + simbolo(MATA if escuro else BRANCO, gravado=True) + f'<g transform="translate(144 {base:.2f})">{letras}</g>'
    vb = f'-8 -8 {largura + 16} 136' if escuro else f'-2 -2 {largura + 4} 124'
    return svg(largura + (16 if escuro else 4), 136 if escuro else 124, vb, corpo, 'Mana Bem')


def icone(maskable=False):
    """Ícone do app: o símbolo sobre a Mata fechada. O maskable tem fundo cheio e margem segura."""
    if maskable:
        fundo, k = f'<rect width="512" height="512" fill="{MATA}"/>', 2.6
    else:
        fundo, k = f'<rect width="512" height="512" rx="116" fill="{MATA}"/>', 3.4
    t = 256 - 60 * k
    # O símbolo vai de ~8 a ~116 na altura: sobe 2 unidades para ficar no meio
    return svg(512, 512, '0 0 512 512', fundo + f'<g transform="translate({t:.1f} {t - 2 * k:.1f}) scale({k})">{simbolo(MATA)}</g>', 'Mana Bem')


SAIDAS = {
    # Lisa: abaixo de 32 px (favicon, filtro de cores, contagem de resultados, logo pequeno)
    'gota.svg': svg(100, 104, '6 0 108 112', gota(60, 56, 1)),
    # Gravados (proposta 013): a partir de 32 px
    'gota-gravada.svg': svg(100, 104, '6 0 108 112', hachura() + gota(60, 56, 1, gravada=True)),
    'simbolo.svg': svg(120, 120, '0 0 120 120', simbolo(gravado=True)),
    'simbolo-apagado.svg': svg(120, 120, '0 0 120 120', simbolo(apagado=True, gravado=True)),
    'simbolo-faiscas.svg': svg(132, 132, '-6 -8 132 132', faiscas() + simbolo(gravado=True)),
}
DOCS = {
    'logo-mana-bem.svg': logo(),
    'logo-mana-bem-fundo-escuro.svg': logo(escuro=True),
    'favicon.svg': SAIDAS['gota.svg'],
    'icone-app.svg': icone(),
    'icone-app-maskable.svg': icone(maskable=True),
}


def grava(pasta, nome_arquivo, conteudo):
    os.makedirs(pasta, exist_ok=True)
    with open(os.path.join(pasta, nome_arquivo), 'w') as f:
        f.write(conteudo)


for n, c in SAIDAS.items():
    grava(os.path.join(RAIZ, 'docs/marca/svg'), n, c)
    grava(os.path.join(RAIZ, 'frontend/src/assets/marca'), n, c)
for n, c in DOCS.items():
    grava(os.path.join(RAIZ, 'docs/marca/svg'), n, c)
grava(os.path.join(RAIZ, 'frontend/public/icons'), 'favicon.svg', DOCS['favicon.svg'])
print('ok:', ', '.join(sorted(list(SAIDAS) + list(DOCS))))

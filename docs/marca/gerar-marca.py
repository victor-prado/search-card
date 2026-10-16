"""Gera os SVGs da marca Gota Arcana (tarefa 44).

    python3 docs/marca/gerar-marca.py       # na raiz do repo; precisa de fonttools e brotli
    node docs/marca/gerar-png.mjs           # depois, os PNGs (Chromium do Playwright do frontend)

Escreve em docs/marca/svg/, frontend/src/assets/marca/ e frontend/public/icons/favicon.svg.
As formas são as do mockup (docs/marca/exploracao/gerar-mockup-arcana.py). O nome "MANA BEM"
sai em contorno, a partir da Cinzel 700 do @fontsource do frontend: os SVGs não dependem da fonte.
"""
import os
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen

RAIZ = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
FONTE = os.path.join(RAIZ, 'frontend/node_modules/@fontsource/cinzel/files/cinzel-latin-700-normal.woff2')

DROP = 'M50 4 C44 16 14 46 14 70 C14 92 30 108 50 108 C70 108 86 92 86 70 C86 46 56 16 50 4 Z'
AMETISTA, SOMBRA, VEIO, BRILHO, BRILHO_SOMBRA = '#5B34C9', '#3A1D8C', '#8F72E8', '#EAE2FF', '#B7A0FF'
OURO, OURO_CLARO, NOITE, MARFIM = '#A8822F', '#D4AF5A', '#1A1035', '#F3EBD9'
# As cinco pedras, na ordem da roda de cores: branco no topo, depois azul, preto, vermelho e verde
PEDRAS = [(60, 12, '#ECE0BC'), (107.6, 46.5, '#1F5FAE'), (89.4, 102.5, '#3B3447'), (30.6, 102.5, '#B3242F'), (12.4, 46.5, '#13784C')]


def gota(apagada=False):
    """A gota de cristal no quadro 100×112 (a ponta em 50,4; a base em 50,108)."""
    if apagada:
        return (f'<path d="{DROP}" fill="#ECE8F3" stroke="{VEIO}" stroke-width="5" stroke-dasharray="9 7"/>'
                f'<path d="M50 44 L66 72 L50 100 L34 72 Z" fill="none" stroke="{BRILHO_SOMBRA}" stroke-width="4" stroke-linejoin="round"/>')
    return (f'<path d="{DROP}" fill="{AMETISTA}"/>'
            f'<path d="M50 4 C56 16 86 46 86 70 C86 92 70 108 50 108 Z" fill="{SOMBRA}"/>'
            f'<path d="M50 4 V44 M34 72 L14 70 M66 72 L86 70 M50 100 V108" stroke="{VEIO}" stroke-opacity=".75" stroke-width="2.5" fill="none"/>'
            f'<path d="M50 44 L66 72 L50 100 L34 72 Z" fill="{BRILHO}"/><path d="M50 44 L66 72 L50 100 Z" fill="{BRILHO_SOMBRA}"/>'
            '<path d="M44 62 L50 50" stroke="#FFFFFF" stroke-width="3" stroke-linecap="round"/>')


def emblema(ouro=OURO, apagado=False):
    """A gota no anel com as cinco pedras, no quadro 120×120 (centro do anel em 60,62)."""
    anel = '#B9AFC8' if apagado else ouro
    out = (f'<circle cx="60" cy="62" r="50" fill="none" stroke="{anel}" stroke-width="2.5"/>'
           f'<circle cx="60" cy="62" r="43" fill="none" stroke="{anel}" stroke-width="1" stroke-opacity=".55" stroke-dasharray="2 4"/>'
           f'<g transform="translate(28 24) scale(.64)">{gota(apagado)}</g>')
    for x, y, cor in PEDRAS:
        cor = '#D9D2E8' if apagado else cor
        out += (f'<path d="M{x} {y - 7} L{x + 7} {y} L{x} {y + 7} L{x - 7} {y} Z" fill="{cor}" '
                f'stroke="{anel}" stroke-width="2" stroke-linejoin="round"/>')
    return out


def faiscas():
    out = ''
    for x, y, k in [(16, 18, 1.1), (104, 20, .9), (110, 92, 1.2), (8, 96, .8), (60, -2, .8)]:
        out += f'<path transform="translate({x} {y}) scale({k})" d="M0 -8 Q1.6 -1.6 8 0 Q1.6 1.6 0 8 Q-1.6 1.6 -8 0 Q-1.6 -1.6 0 -8 Z" fill="{OURO_CLARO}"/>'
    return out


def boas_vindas():
    """Três cartas genéricas com moldura de ouro e o emblema (sem verso oficial: política de fãs)."""
    cartas = ''
    for rot, dx in [(-16, -38), (0, 0), (16, 38)]:
        cartas += (f'<g transform="translate({115 + dx} 96) rotate({rot})"><rect x="-34" y="-48" width="68" height="96" rx="7" fill="#2A1A5E" stroke="{OURO_CLARO}" stroke-width="2.5"/>'
                   f'<rect x="-27" y="-41" width="54" height="82" rx="4" fill="none" stroke="{OURO_CLARO}" stroke-opacity=".45" stroke-width="1.2"/></g>')
    return cartas + f'<g transform="translate(70 40) scale(.75)"><circle cx="60" cy="62" r="58" fill="#FFFFFF"/>{emblema()}</g>'


def nome(tamanho, espaco=0.06):
    """"MANA BEM" em contorno: (path, largura) com a linha de base em y = tamanho * 0.72."""
    fonte = TTFont(FONTE)
    upm = fonte['head'].unitsPerEm
    glifos, cmap, hmtx = fonte.getGlyphSet(), fonte.getBestCmap(), fonte['hmtx']
    k = tamanho / upm
    base = tamanho * 0.72
    pen = SVGPathPen(glifos)
    x = 0.0
    texto = 'MANA BEM'
    for i, ch in enumerate(texto):
        g = cmap[ord(ch)]
        glifos[g].draw(TransformPen(pen, (k, 0, 0, -k, x, base)))
        x += hmtx[g][0] * k
        if i < len(texto) - 1:
            x += espaco * tamanho
    return pen.getCommands(), x


def svg(largura, altura, viewbox, corpo, titulo=None):
    rotulo = f' role="img" aria-label="{titulo}"><title>{titulo}</title>' if titulo else ' aria-hidden="true">'
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="{largura}" height="{altura}" viewBox="{viewbox}"{rotulo}{corpo}</svg>\n'


def logo(escuro=False):
    """Emblema de 120 + nome de 52 px, centrados na altura (como o cabeçalho do mockup)."""
    d, w = nome(52)
    cor, ouro = (MARFIM, OURO_CLARO) if escuro else (NOITE, OURO)
    largura = round(120 + 24 + w + 4)
    fundo = f'<rect x="-8" y="-8" width="{largura + 16}" height="140" rx="16" fill="{NOITE}"/>' if escuro else ''
    corpo = (fundo + emblema(ouro) +
             f'<path transform="translate(144 {62 - 52 * 0.36:.2f})" d="{d}" fill="{cor}"/>')
    vb = f'-8 -8 {largura + 16} 140' if escuro else f'-2 -2 {largura + 4} 128'
    return svg(largura + (16 if escuro else 4), 140 if escuro else 128, vb, corpo, 'Mana Bem')


def icone(maskable=False):
    """Ícone do app: o emblema em ouro claro sobre a Noite. O maskable tem fundo cheio e margem segura."""
    if maskable:
        fundo, k = f'<rect width="512" height="512" fill="{NOITE}"/>', 2.6
    else:
        fundo, k = f'<rect width="512" height="512" rx="116" fill="{NOITE}"/>', 3.4
    t = 256 - 60 * k
    return svg(512, 512, '0 0 512 512', fundo + f'<g transform="translate({t:.1f} {t - 2 * k:.1f}) scale({k})">{emblema(OURO_CLARO)}</g>', 'Mana Bem')


SAIDAS = {
    'gota.svg': svg(100, 104, '6 0 108 112', f'<g transform="translate(10 2)">{gota()}</g>'),
    'emblema.svg': svg(120, 120, '-2 -2 124 124', emblema()),
    'emblema-apagado.svg': svg(120, 120, '-8 -6 136 136', emblema(apagado=True)),
    'emblema-faiscas.svg': svg(140, 150, '-10 -14 140 150', faiscas() + emblema()),
    'boas-vindas.svg': svg(230, 180, '0 0 230 180', boas_vindas()),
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

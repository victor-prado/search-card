"""Gera o mockup da marca Joinha a partir do mockup da Gota Arcana (adotada em 2026-10-19).

    python3 -I docs/marca/exploracao/gerar-mockup-joinha.py docs/mockup/historico/mockup-arcana.html docs/mockup/mockup.html

Gota com um sinal de certo e as cinco cores embaixo, como uma nota de cinco estrelas; paleta
Mata e sol (verde de mata e amarelo de sol); títulos em Baloo 2. Troca os SVGs do símbolo, as
pedras dos filtros (viram bolinhas), as cores, a letra e os textos da marca; o resto do mockup
fica como está. Registra o mapeamento da Gota Arcana para a Joinha, como o gerar-mockup-arcana.py fez
com a marca do Zé.
"""
import re
import sys

src, out = sys.argv[1], sys.argv[2]
s = open(src, encoding='utf-8').read()

DROP = 'M50 4 C44 16 14 46 14 70 C14 92 30 108 50 108 C70 108 86 92 86 70 C86 46 56 16 50 4 Z'
DROP_R = 'M50 4 C56 16 86 46 86 70 C86 92 70 108 50 108 Z'
CHECK = 'M32 66 L45 79 L70 50'
COLORS = ['#EFE3BE', '#2A6FD0', '#3B3447', '#D2373F', '#1E8C55']
VERDE, FUNDO, MATA, SOL, SOL_CLARO = '#1B7A5A', '#0F5240', '#0F2A24', '#F2B33D', '#FFD77A'


def gota(x, y, k, cor=VERDE, sombra=FUNDO, certo='#FFFFFF'):
    return (f'<g transform="translate({x} {y}) scale({k}) translate(-50 -56)"><path d="{DROP}" fill="{cor}"/>'
            f'<path d="{DROP_R}" fill="{sombra}"/><path d="{CHECK}" fill="none" stroke="{certo}" stroke-width="11" '
            'stroke-linecap="round" stroke-linejoin="round"/></g>')


def pontos(contorno='#FFFFFF', cores=COLORS):
    return ''.join(f'<circle cx="{28 + i * 16}" cy="108" r="6" fill="{c}" stroke="{contorno}" stroke-width="1.8"/>'
                   for i, c in enumerate(cores))


def simbolo(w, h, extra_attrs='', corpo=None):
    corpo = corpo or gota(60, 50, 0.8) + pontos()
    return f'<svg width="{w}" height="{h}"{extra_attrs} viewBox="0 0 120 120">{corpo}</svg>'


def troca_svg(m):
    t = m.group(0)
    if 'M50 4 C44' not in t:
        return t
    head = t[:t.index('>') + 1]
    w = re.search(r'width="(\d+)"', head).group(1)
    h = re.search(r'height="(\d+)"', head).group(1)
    style = ' style="flex: none"' if 'flex: none' in head else ''
    if '<rect' in t:  # boas-vindas: três cartas e o símbolo
        cartas = ''.join(
            f'<g transform="translate({115 + dx} 96) rotate({rot})"><rect x="-34" y="-48" width="68" height="96" rx="9" fill="{FUNDO}" stroke="{SOL}" stroke-width="2.5"/>'
            f'<rect x="-27" y="-41" width="54" height="82" rx="5" fill="none" stroke="{SOL_CLARO}" stroke-opacity=".5" stroke-width="1.2"/></g>'
            for rot, dx in [(-16, -38), (0, 0), (16, 38)])
        selo = f'<g transform="translate(70 30) scale(.75)"><circle cx="60" cy="62" r="60" fill="#FFFFFF"/>{gota(60, 52, 0.72)}{pontos()}</g>'
        return f'<svg width="{w}" height="{h}" aria-hidden="true"{style} viewBox="0 0 230 180">{cartas}{selo}</svg>'
    if 'animate' in t:  # carregando: arco de sol girando em volta da gota
        corpo = (f'<circle cx="60" cy="60" r="52" fill="none" stroke="#DCEFE4" stroke-width="6"/>'
                 f'<circle cx="60" cy="60" r="52" fill="none" stroke="{SOL}" stroke-width="6" stroke-linecap="round" stroke-dasharray="80 247">'
                 '<animateTransform attributeName="transform" type="rotate" from="0 60 60" to="360 60 60" dur="1.4s" repeatCount="indefinite"/></circle>'
                 + gota(60, 60, 0.7))
        return simbolo(w, h, ' aria-hidden="true"' + style, corpo)
    if 'apagada' in head:  # vazio e erro: a gota apagada, sem o certo
        cinza = ['#E3E6E4'] * 5
        corpo = (f'<g transform="translate(60 50) scale(0.8) translate(-50 -56)"><path d="{DROP}" fill="#C9D3CE"/>'
                 f'<path d="{DROP_R}" fill="#B3BFB9"/><path d="M38 62 L62 62" stroke="#FFFFFF" stroke-width="9" stroke-linecap="round"/></g>'
                 + pontos('#B3BFB9', cinza))
        return simbolo(w, h, ' role="img" aria-label="Gota apagada"' + style, corpo)
    if 'viewBox="-10 -14' in head:  # agradecimento: com faíscas de sol
        faisca = 'M0 -8 Q1.6 -1.6 8 0 Q1.6 1.6 0 8 Q-1.6 1.6 -8 0 Q-1.6 -1.6 0 -8 Z'
        brilhos = ''.join(f'<path transform="translate({x} {y}) scale({k})" d="{faisca}" fill="{SOL}"/>'
                          for x, y, k in [(14, 14, 1.1), (106, 16, 0.9), (110, 76, 1.2), (8, 80, 0.8), (90, 2, 0.7)])
        return simbolo(w, h, ' aria-hidden="true"' + style, brilhos + gota(60, 50, 0.8) + pontos())
    if 'viewBox="6 0 108 112"' in head:  # a gotinha sozinha (contagem, dica)
        return simbolo(w, h, ' aria-hidden="true"' + style, gota(60, 60, 0.98))
    if 'role="img"' in head:
        return simbolo(w, h, ' role="img" aria-label="Símbolo do Mana Bem: uma gota com um sinal de certo e as cinco cores"' + style)
    return simbolo(w, h, ' aria-hidden="true"' + style)


s = re.sub(r'<svg\b[^>]*>.*?</svg>', troca_svg, s, flags=re.S)

# Pedras (losangos com contorno de ouro) viram bolinhas, como no símbolo.
GEM_OLD = ['#ECE0BC', '#1F5FAE', '#3B3447', '#B3242F', '#13784C']


def troca_pedra(m):
    t = m.group(0)
    head = t[:t.index('>') + 1]
    for old, new in zip(GEM_OLD, COLORS):
        if f'fill="{old}"' in t:
            return (head + f'<circle cx="50" cy="58" r="40" fill="{new}" stroke="#0F2A24" stroke-opacity=".2" stroke-width="6"/>'
                    '<circle cx="36" cy="44" r="9" fill="#FFFFFF" fill-opacity=".35"/></svg>')
    return t


s = re.sub(r'<svg\b[^>]*viewBox="0 0 100 112"[^>]*>.*?</svg>', troca_pedra, s, flags=re.S)

# Nomes das pedras viram as cores.
s = re.sub(r'(Pérola|Safira|Ônix|Rubi|Esmeralda) <span[^>]*>· (\w+)</span>', lambda m: m.group(2).capitalize(), s)

# Letra: Cinzel → Baloo 2; nome em caixa normal, "Bem" em verde.
s = s.replace('family=Cinzel:wght@600;700', 'family=Baloo+2:wght@700;800')
s = s.replace("'Cinzel', Georgia, serif", "'Baloo 2', 'Nunito Sans', sans-serif")
s = re.sub(r"(font-family: 'Baloo 2'[^\"]*?)font-weight: 700", r"\1font-weight: 800", s)
s = s.replace('letter-spacing: 0.06em', 'letter-spacing: 0').replace('letter-spacing: 0.01em', 'letter-spacing: 0')
s = s.replace('>MANA BEM<', f'>Mana <span style="color: {VERDE}">Bem</span><')

# Paleta: joia → Mata e sol.
PALETA = {
    '#1A1035': MATA, '#5B34C9': VERDE, '#4A2AB0': '#14654A', '#3A1D8C': FUNDO,
    '#A8822F': '#D89B1C', '#D4AF5A': SOL, '#D8B25C': SOL_CLARO,
    '#F2D488': '#FFE3A0', '#A8862F': '#B07A0C', '#6E5418': '#6B4A06', '#C9A04A': '#E0A52A',
    '#F6EFDD': '#FFF3D6', '#F0E2B6': '#FFE7AE', '#EAD6A4': '#FADB94',
    '#4A4260': '#3F5550', '#E0DAEA': '#D5E4DC', '#E7E3EF': '#DCEFE4', '#F4F2F8': '#F2F8F4',
    '#B7A0FF': '#8FD9B6', '#8F72E8': '#4FB389', '#EAE2FF': '#DDF6EA', '#EFEAFB': '#E8F5EE',
    '#ECE8F3': '#E3EEE8', '#B9AFC8': '#A9C2B8', '#D9D2E8': '#CCE0D5', '#1B1530': '#0B201B',
    '#F2F0F7': '#F0F6F2', '#DCD6E6': '#D0E1D8', '#DCD0FF': '#C5EBD8', '#8A80A3': '#7A948B',
    '#6E6585': '#5C7570', '#2A1A5E': '#134A3A', '#4E4566': '#415A53',
}
s = re.sub(r'#[0-9A-Fa-f]{6}\b', lambda m: PALETA.get(m.group(0).upper(), m.group(0)), s)

# Textos da marca.
s = s.replace('Por que uma gota de cristal?', 'Por que uma gota com um certo?')
s = re.sub(r'O símbolo do Mana Bem é uma gota de mana lapidada como joia\..*?o app serve a qualquer deck\.',
           'O símbolo do Mana Bem é uma gota de mana com um sinal de certo: é o "manda bem" em forma de desenho. '
           'Embaixo, <strong>as cinco cores do Magic</strong>, na ordem da roda, como uma nota de cinco estrelas. '
           'A gota é verde de mata, com o amarelo do sol nos detalhes.', s, flags=re.S)
s = re.sub(r'<p><strong>Histórico:</strong>.*?vêm do Scryfall\.</p>',
           '<p>Telas de busca, detalhe de cartas e sobre, no desktop e no mobile, e o diálogo de feedback, com a identidade visual <strong>Joinha</strong> do Mana Bem: uma gota de mana com um sinal de certo e as cinco cores embaixo, '
           'como uma nota de cinco estrelas; paleta Mata e sol (verde de mata e amarelo de sol) e títulos em Baloo 2 (<code>docs/marca/</code>). '
           'Os estados de carregando, vazio e erro usam o próprio símbolo. Os mockups anteriores estão em <code>historico/</code>: '
           '<a href="historico/mockup-arcana.html">o da Gota Arcana</a> e <a href="historico/mockup-ze.html">o do Zé Maninha</a>. '
           'Imagens de cartas e preços são ilustrativos; no app, imagens, preços e legalidade vêm do Scryfall.</p>', s, count=1, flags=re.S)
s = s.replace('<title>Mana Bem — Mockup (Gota Arcana, histórico)</title>', '<title>Mana Bem — Mockup</title>')

# Métricas de uso (propostas 003 e 008): o Sobre diz o que o app conta, logo depois de onde vêm os dados.
METRICAS = ('Para saber se o app está ajudando e onde melhorar, ele conta visitas e buscas: só totais, sem cookie, '
            'sem login e sem nada que identifique você.')
s = re.sub(r'(<p style="([^"]*)">Os dados e as imagens das cartas vêm do .*?não são preço de venda\.</p>)',
           lambda m: m.group(1) + f'\n      <p style="{m.group(2)}">{METRICAS}</p>', s, flags=re.S)

# Formatos na ordem de popularidade no Brasil, Commander primeiro, como no app (tarefa 63; FORMAT_ORDER
# no CardDetailService e FORMATS em frontend/src/utils/format.ts). O select continua em Modern, o do chip.
FORMATOS = ['Commander', 'Pauper', 'Standard', 'Modern', 'Pioneer', 'Legacy', 'Vintage', 'Oathbreaker']
s = s.replace('<option>Modern</option><option>Pauper</option><option>Commander</option>',
              ''.join(f'<option{" selected" if f == "Modern" else ""}>{f}</option>' for f in FORMATOS[:7]))


def ordena_legalidade(bloco):
    linhas = bloco.split('\n')
    return '\n'.join(sorted(linhas, key=lambda l: FORMATOS.index(re.search(r'>(\w+) <span', l)[1])))


s, n = re.subn(r'(?:[ \t]*<div style="[^"]*">(?:%s) <span style="[^"]*">[^<]*</span></div>\n?){8}' % '|'.join(FORMATOS),
               lambda m: ordena_legalidade(m.group(0).rstrip('\n')) + '\n', s)
assert n == 2, n

open(out, 'w', encoding='utf-8').write(s)

# Gerou o mockup Gota Arcana a partir do mockup do Zé (hoje docs/mockup/historico/mockup-ze.html):
#   python3 gerar-mockup-arcana.py docs/mockup/historico/mockup-ze.html saida.html
# Rodado uma vez; desde a tarefa 42 o resultado é docs/mockup/mockup.html e é editado à mão.
# Fica como registro do mapeamento de cores, fontes e textos (Zé -> Arcana).
import re, sys
src, dst = sys.argv[1], sys.argv[2]
s = open(src).read()
DROP = 'M50 4 C44 16 14 46 14 70 C14 92 30 108 50 108 C70 108 86 92 86 70 C86 46 56 16 50 4 Z'
GOLD, GOLD_D = '#A8822F', '#D4AF5A'
GEM = {'#F2DC9B': '#ECE0BC', '#4A9BEA': '#1F5FAE', '#5C5370': '#3B3447', '#E5533D': '#B3242F', '#2FA36B': '#13784C'}
STUDS = [(60, 12, '#ECE0BC'), (107.6, 46.5, '#1F5FAE'), (89.4, 102.5, '#3B3447'), (30.6, 102.5, '#B3242F'), (12.4, 46.5, '#13784C')]

def gota(tx, ty, k, dim=False):
    if dim:
        return (f'<g transform="translate({tx} {ty}) scale({k})"><path d="{DROP}" fill="#ECE8F3" stroke="#8F72E8" stroke-width="5" stroke-dasharray="9 7"/>'
                f'<path d="M50 44 L66 72 L50 100 L34 72 Z" fill="none" stroke="#B7A0FF" stroke-width="4" stroke-linejoin="round"/></g>')
    return (f'<g transform="translate({tx} {ty}) scale({k})"><path d="{DROP}" fill="#5B34C9"/>'
            '<path d="M50 4 C56 16 86 46 86 70 C86 92 70 108 50 108 Z" fill="#3A1D8C"/>'
            '<path d="M50 4 V44 M34 72 L14 70 M66 72 L86 70 M50 100 V108" stroke="#8F72E8" stroke-opacity=".75" stroke-width="2.5" fill="none"/>'
            '<path d="M50 44 L66 72 L50 100 L34 72 Z" fill="#EAE2FF"/><path d="M50 44 L66 72 L50 100 Z" fill="#B7A0FF"/>'
            '<path d="M44 62 L50 50" stroke="#FFFFFF" stroke-width="3" stroke-linecap="round"/></g>')

def stud(x, y, c, r=7, sw=2, gold=GOLD):
    return f'<path d="M{x} {y-r} L{x+r} {y} L{x} {y+r} L{x-r} {y} Z" fill="{c}" stroke="{gold}" stroke-width="{sw}" stroke-linejoin="round"/>'

def emblema(dim=False, extra=''):
    ring = '#B9AFC8' if dim else GOLD
    out = (f'<circle cx="60" cy="62" r="50" fill="none" stroke="{ring}" stroke-width="2.5"/>'
           f'<circle cx="60" cy="62" r="43" fill="none" stroke="{ring}" stroke-width="1" stroke-opacity=".55" stroke-dasharray="2 4"/>')
    out += extra + gota(28, 24, .64, dim)
    for x, y, c in STUDS:
        out += stud(x, y, '#D9D2E8' if dim else c, gold=ring)
    return out

def svg(attrs, vb, body):
    attrs = re.sub(r'\sviewBox="[^"]*"', '', attrs)
    return f'<svg{attrs} viewBox="{vb}">{body}</svg>'

def faiscas():
    out = ''
    for x, y, k in [(16, 18, 1.1), (104, 20, .9), (110, 92, 1.2), (8, 96, .8), (60, -2, .8)]:
        out += (f'<path transform="translate({x} {y}) scale({k})" d="M0 -8 Q1.6 -1.6 8 0 Q1.6 1.6 0 8 Q-1.6 1.6 -8 0 Q-1.6 -1.6 0 -8 Z" fill="{GOLD_D}"/>')
    return out

def heroi():
    cards = ''
    for rot, dx in [(-16, -38), (0, 0), (16, 38)]:
        cards += (f'<g transform="translate({115+dx} 96) rotate({rot})"><rect x="-34" y="-48" width="68" height="96" rx="7" fill="#2A1A5E" stroke="{GOLD_D}" stroke-width="2.5"/>'
                  f'<rect x="-27" y="-41" width="54" height="82" rx="4" fill="none" stroke="{GOLD_D}" stroke-opacity=".45" stroke-width="1.2"/></g>')
    return cards + f'<g transform="translate(70 40) scale(.75)"><circle cx="60" cy="62" r="58" fill="#FFFFFF"/>{emblema()}</g>'

def replace_svg(m):
    b = m.group(0)
    head = re.match(r'<svg\b([^>]*)>', b)
    attrs = head.group(1)
    if DROP not in b:
        return b
    n = b.count(DROP)
    w = int(re.search(r'width="(\d+)"', attrs).group(1))
    if n >= 6:
        if 'cara de ops' in attrs:
            attrs = attrs.replace('Zé Maninha com cara de ops', 'Gota de cristal apagada')
            return svg(attrs, '-8 -6 136 136', emblema(dim=True))
        if 'Zé Maninha e as Manas' in attrs:
            attrs = attrs.replace('Zé Maninha e as Manas', 'Símbolo do Mana Bem: a gota de cristal no anel das cinco cores')
            return svg(attrs, '-8 -6 136 136', emblema())
        if w == 230:
            return svg(attrs, '0 0 230 180', heroi())
        if '#A890FF' in b:  # carregando
            arc = f'<circle cx="60" cy="62" r="50" fill="none" stroke="{GOLD_D}" stroke-width="6" stroke-linecap="round" stroke-dasharray="70 245"><animateTransform attributeName="transform" type="rotate" from="0 60 62" to="360 60 62" dur="1.6s" repeatCount="indefinite"/></circle>'
            return svg(attrs, '-4 -4 128 128', emblema(extra=arc))
        if '#FF8FB0' in b and w >= 100:  # comemorando
            return svg(attrs, '-10 -14 140 150', faiscas() + emblema())
        return svg(attrs, '-2 -2 124 124', emblema())
    fill = re.search(r'<path d="' + re.escape(DROP) + r'" fill="(#[0-9A-Fa-f]{6})"', b).group(1).upper()
    if fill == '#7B5CFF':
        return svg(attrs, '6 0 108 112', gota(0, 0, 1.2) if False else gota(10, 2, 1))
    gem = GEM.get(fill, fill)
    body = (f'<path d="M50 6 L92 58 L50 108 L8 58 Z" fill="{gem}" stroke="{GOLD}" stroke-width="7" stroke-linejoin="round"/>'
            f'<path d="M50 6 L92 58 L50 58 Z" fill="#FFFFFF" fill-opacity=".22"/><path d="M8 58 L50 108 L50 58 Z" fill="#000000" fill-opacity=".14"/>')
    return svg(attrs, '0 0 100 112', body)

s = re.sub(r'<svg\b[^>]*>.*?</svg>', replace_svg, s, flags=re.S)

# Logo wordmark
s = re.sub(r'<span style="font-family: \'Fredoka\', sans-serif; font-weight: 700; font-size: (\d+)px; letter-spacing: -0.5px">Mana <span style="color: #7B5CFF">Bem</span></span>',
           lambda m: f'<span style="font-family: \'Cinzel\', Georgia, serif; font-weight: 700; font-size: {round(int(m.group(1))*0.78)}px; letter-spacing: 0.06em; line-height: 1; white-space: nowrap">MANA BEM</span>', s)
s = s.replace('Mana <span style="color: #7B5CFF">Bem</span>', 'MANA BEM')

# Títulos: Fredoka -> Cinzel
def fonte(m):
    st = m.group(0)
    if 'Fredoka' not in st:
        return st
    def size(mm):
        px = int(mm.group(1)); k = .86 if px >= 26 else .92
        return f'font-size: {round(px*k)}px'
    st = re.sub(r'font-size: (\d+)px', size, st)
    st = st.replace("font-family: 'Fredoka', sans-serif; font-weight: 700", "font-family: 'Cinzel', Georgia, serif; font-weight: 700; letter-spacing: 0.01em")
    st = st.replace("'Fredoka', sans-serif", "'Cinzel', Georgia, serif")
    return st
s = re.sub(r'style="[^"]*"', fonte, s)
s = s.replace("'Fredoka', sans-serif", "'Cinzel', Georgia, serif")
s = s.replace('family=Fredoka:wght@600;700', 'family=Cinzel:wght@600;700')

# Paleta
CORES = {'#24164A': '#1A1035', '#7B5CFF': '#5B34C9', '#5B3FE0': '#4A2AB0', '#C3B3FF': '#B7A0FF', '#A890FF': '#8F72E8',
         '#E2DAFF': '#DCD0FF', '#F0EBFF': '#EFEAFB', '#FFC14D': '#D8B25C', '#FFB23E': '#C9A04A', '#FFF4DC': '#F6EFDD',
         '#FFE9A8': '#F0E2B6', '#FFD39B': '#EAD6A4', '#F5F2FB': '#F4F2F8', '#E9E4F3': '#E7E3EF', '#E4DDF2': '#E0DAEA',
         '#EEE9F7': '#ECE8F3', '#DCD5F0': '#D9D2E8', '#F3EFFA': '#F2F0F7'}
s = re.sub(r'#[0-9A-Fa-f]{6}\b', lambda m: CORES.get(m.group(0).upper(), m.group(0)), s)
s = s.replace('rgba(36, 22, 74,', 'rgba(26, 16, 53,')
# rodapé: ouro na atribuição
s = s.replace('<footer style="background: #1A1035; color: #D9D2E8">', '<footer style="background: #1A1035; color: #D9D2E8; border-top: 3px solid #A8822F">')

# Textos sem o Zé
TXT = [
    ('O Zé achou 6 cartas', '6 cartas encontradas'),
    ('Dica do Zé:', 'Dica:'),
    ('Ops, o Zé não achou nada', 'Nenhuma carta encontrada'),
    ('O Zé está procurando…', 'Procurando…'),
    ('cada relato ajuda o Zé a melhorar.', 'cada relato ajuda o Mana Bem a melhorar.'),
    ('Responda só o que quiser: o Zé lê tudo.', 'Responda só o que quiser: a gente lê tudo.'),
    ('O Zé recebeu seu recado', 'Recebemos seu recado'),
    ('Quem é o Zé Maninha?', 'Por que uma gota de cristal?'),
    ('O Zé é uma gotinha de mana, o caçula de cinco irmãs: <strong>as Manas</strong>. Cada uma é uma cor de mana. Único menino da casa, cresceu sendo chamado de “maninha”, e o apelido pegou. Ele não é de uma cor só, por isso ajuda qualquer deck. As irmãs vão sempre junto, na cabeça dele.',
     'O símbolo do Mana Bem é uma gota de mana lapidada como joia. Em volta, um anel com <strong>as cinco cores do Magic</strong>, cada uma uma pedra, na ordem da roda de cores. A gota é ametista porque não é de uma cor só: o app serve a qualquer deck.'),
    ('Alva <span', 'Pérola <span'), ('Iara <span', 'Safira <span'), ('Breu <span', 'Ônix <span'),
    ('Brasa <span', 'Rubi <span'), ('Mata <span', 'Esmeralda <span'),
    ('<title>Mana Bem — Mockup</title>', '<title>Mockup Mana Bem Arcana</title>'),
    ('<h1>Mana Bem — mockup</h1>', '<h1>Mana Bem — mockup com a identidade Gota Arcana</h1>'),
]
for a, b in TXT:
    if a not in s:
        print('NÃO ACHEI:', a[:60])
    s = s.replace(a, b)
s = re.sub(r'(<header class="capa">\s*<h1>[^<]*</h1>\s*<p>).*?</p>', r'\1Proposta paralela de identidade, sobre as mesmas telas do mockup atual: o logo Gota Arcana (a gota de cristal no anel das cinco cores), paleta de joia — ametista, ouro velho, noite e as cinco cores como pedras — e títulos em Cinzel. O Zé sai das telas; os estados de carregando, vazio e erro usam o próprio símbolo. Para comparar com <a href="mockup.html">o mockup atual</a>. Imagens de cartas e preços são ilustrativos.</p>', s, count=1, flags=re.S)
open(dst, 'w').write(s)
print('Zé restantes:', len(re.findall('Zé', s)), '| Fredoka:', s.count('Fredoka'))

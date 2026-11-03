"""Mockup exploratório: o detalhe da carta sem o histórico de preço.

    python3 -I docs/mockup/exploracao/gerar-sem-historico-de-preco.py docs/mockup/mockup.html docs/mockup/exploracao/sem-historico-de-preco.html

Pega as telas de detalhe do mockup.html (desktop e mobile) e troca só o bloco de preço: sem o
seletor de período e sem o gráfico, fica o preço de hoje da impressão representativa. O resto da
tela não muda. Hipótese, não aprovada.
"""
import sys

src, out = sys.argv[1], sys.argv[2]
s = open(src, encoding='utf-8').read()
MUTED, ACCENT = '#3F5550', '#14654A'


def section(id_):
    start = s.rindex('<section', 0, s.index(f'id="{id_}"'))
    nxt = s.find('<section class="tela', start + 10)
    nxt = nxt if nxt != -1 else s.index('</main>', start)
    return s[start:s.rindex('</section>', start, nxt) + len('</section>')]


def preco(brl, usd, carta, radius, pad, size, mobile):
    return f'''<div style="background: #FFFFFF; border-radius: {radius}px; padding: {pad}px; display: flex; flex-direction: column; gap: 10px">
          <div style="display: flex; flex-direction: column; gap: 2px">
            <div style="font-size: 13px; font-weight: 800; color: {MUTED}">Preço estimado</div>
            <div style="font-family: 'Baloo 2', 'Nunito Sans', sans-serif; font-weight: 800; letter-spacing: 0; font-size: {size}px; line-height: 1.1">≈ R$ {brl}</div>
            <div style="font-size: 14px; font-weight: 700; color: {MUTED}">US$ {usd} · dólar a R$ 5,04 em 22 de out.</div>
          </div>
          <div style="font-size: {12 if mobile else 13}px; color: {MUTED}">Preço de hoje nos EUA (TCGplayer, via Scryfall) convertido pelo dólar do Banco Central · impressão representativa · não é preço de venda</div>
          <a href="https://www.ligamagic.com.br/?view=cards%2Fcard&card={carta}" style="color: {ACCENT}; font-weight: 800; font-size: 14px; text-decoration: none">Ver na LigaMagic <span aria-hidden="true">↗</span></a>
        </div>'''


def troca_preco(sec, novo, mobile):
    i = sec.index('Preço estimado</div>')
    marca = ('<div style="background: #FFFFFF; border-radius: 16px; padding: 16px; display: flex; flex-direction: column; gap: 12px">' if mobile
             else '<div style="background: #FFFFFF; border-radius: 18px; padding: 20px; display: flex; flex-direction: column; gap: 14px">')
    a = sec.rindex(marca, 0, i)
    b = sec.index('</div>', sec.index('</a>', sec.index('Ver na LigaMagic', i))) + len('</div>')
    assert 'Período' in sec[a:b] and 'Tendência' in sec[a:b]
    return sec[:a] + novo + sec[b:]


d = section('detalhe-desktop').replace('href="#busca-desktop"', 'href="#"')
d = d.replace('Detalhe da carta (DFC) — desktop', 'Detalhe da carta, sem histórico de preço — desktop')
d = troca_preco(d, preco('1,06', '0,21', 'Delver+of+Secrets', 18, 20, 33, False), False)

m = section('detalhe-mobile').replace('href="#autocompletar-mobile"', 'href="#"').replace('href="#sobre-mobile"', 'href="#"')
m = m.replace('>Detalhe da carta</h3>', '>Detalhe da carta, sem histórico de preço — mobile</h3>')
m = m.replace('min-height: 1780px', 'min-height: 1600px')
m = troca_preco(m, preco('5,54', '1,10', 'Lightning+Bolt', 16, 16, 28, True), True)

capa = '''<header class="capa">
<h1>Mana Bem — detalhe sem histórico de preço</h1>
<p><strong>Exploração, não aprovada.</strong> O detalhe da carta como é hoje, só sem o histórico: o bloco de preço perde o seletor de período (30d / 90d / 1a) e o gráfico de tendência, e mostra o preço de hoje da impressão representativa, em reais, com o dólar e a cotação, o aviso de estimativa e o link para a LigaMagic. O resto da tela não muda.</p>
<p>Sem o gráfico, o app deixaria de chamar <code>GET /api/cards/{id}/prices</code> no detalhe; se a ideia for adiante, o que fazer com o <code>price_history</code> (parar de gravar, guardar menos dias) é outra decisão.</p>
<ul><li><a href="#detalhe-desktop">Detalhe — desktop</a></li><li><a href="#detalhe-mobile">Detalhe — mobile</a></li></ul>
</header>'''

head = s[:s.index('</style>')].replace('<title>Mana Bem — Mockup</title>', '<title>Mana Bem — Sem histórico de preço</title>')
html = (head + '</style>\n</head>\n<body>\n' + capa +
        '\n<main>\n<div class="grupo grupo--desktop">\n<h2 class="grupo__titulo">Desktop</h2>\n' + d +
        '\n</div>\n<div class="grupo grupo--mobile">\n<h2 class="grupo__titulo">Mobile</h2>\n<div class="grupo__telas">\n' + m +
        '\n</div>\n</div>\n</main>\n</body>\n</html>\n')
open(out, 'w', encoding='utf-8').write(html)

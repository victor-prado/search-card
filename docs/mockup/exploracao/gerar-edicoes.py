"""Mockup exploratório: trocar a edição no detalhe, sem histórico de preço.

    python3 -I docs/mockup/exploracao/gerar-edicoes.py docs/mockup/mockup.html docs/mockup/exploracao/edicoes.html

Hipótese, não aprovada: o "navegador de impressões" está no "Não" da visão.
"""
import re, sys
src, out = sys.argv[1], sys.argv[2]
s = open(src, encoding='utf-8').read()
lines = s.split('\n')

def section(id_):
    start = s.index(f'<section class="tela tela--' ) if False else s.index(f'id="{id_}"')
    start = s.rindex('<section', 0, start)
    nxt = s.find('<section class="tela', start + 10)
    nxt = nxt if nxt != -1 else s.index('</main>', start)
    end = s.rindex('</section>', start, nxt) + len('</section>')
    return s[start:end]

head = s[:s.index('</style>')]
INK, MUTED, BRAND, ACCENT, LIGHT, BG, BORDER = '#0F2A24', '#3F5550', '#1B7A5A', '#14654A', '#DCEFE4', '#F2F8F4', '#D5E4DC'

RAR = {'Comum': ('#3A3536', '#111011', '#111011'), 'Incomum': ('#DCE6EC', '#76838E', '#4D5862'),
       'Rara': ('#FFE3A0', '#B07A0C', '#6B4A06'), 'Mítica': ('#E0A52A', '#C93A1A', '#8A2410')}
_n = [0]
def rar(nome, size=12):
    a, b, st = RAR[nome]; _n[0] += 1; i = f'rar-ed-{_n[0]}'
    return (f'<svg width="{size}" height="{size}" viewBox="0 0 24 24" aria-hidden="true" style="flex: none; vertical-align: -1px">'
            f'<defs><linearGradient id="{i}" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="{a}"></stop><stop offset="1" stop-color="{b}"></stop></linearGradient></defs>'
            f'<path d="M12 2 L21 9 L12 22 L3 9 Z" fill="url(#{i})" stroke="{st}" stroke-width="1.4" stroke-linejoin="round"></path>'
            '<path d="M3 9 H21 M8 9 L12 2 L16 9 L12 22 Z" fill="none" stroke="#FFFFFF" stroke-opacity="0.35" stroke-width="0.9" stroke-linejoin="round"></path></svg>')

def icone(code, size=32):
    return (f'<span aria-hidden="true" style="flex: none; width: {size}px; height: {size}px; border-radius: 50%; background: {INK}; color: #FFFFFF; '
            f'display: inline-flex; align-items: center; justify-content: center; font: 800 {9 if len(code) > 3 else 10}px \'Nunito Sans\', sans-serif; letter-spacing: 0.3px">{code}</span>')

CHEVRON = ('<svg class="edicoes__seta" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" '
           'stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" style="flex: none; transition: transform .15s"><path d="M6 9l6 6 6-6"></path></svg>')
CHECK = ('<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#14654A" stroke-width="3" stroke-linecap="round" '
         'stroke-linejoin="round" aria-hidden="true" style="flex: none"><path d="M5 12l5 5 9-10"></path></svg>')

def linha(ed, atual, padrao):
    code, nome, ano, rr, brl = ed
    sel = code == atual
    estilo = (f'background: {LIGHT}; border: 2px solid {BRAND}' if sel else 'background: transparent; border: 2px solid transparent')
    tag = (f' <span style="padding: 1px 7px; border-radius: 999px; background: {BG}; border: 1px solid {BORDER}; font-size: 11px; font-weight: 800; color: {ACCENT}; white-space: nowrap">padrão</span>' if code == padrao else '')
    return (f'<li><a href="#"{" aria-current=\"true\"" if sel else ""} style="display: grid; grid-template-columns: 32px minmax(0, 1fr) auto 18px; gap: 10px; align-items: center; '
            f'min-height: 52px; padding: 6px 10px; border-radius: 12px; {estilo}; color: {INK}; text-decoration: none; box-sizing: border-box">'
            f'{icone(code)}<span style="display: flex; flex-direction: column; min-width: 0"><span style="font-weight: 800; font-size: 14px; line-height: 1.3">{nome}{tag}</span>'
            f'<span style="font-size: 12px; color: {MUTED}; display: inline-flex; align-items: center; gap: 4px; white-space: nowrap">{code} · {ano} · {rar(rr, 11)} {rr}</span></span>'
            f'<span style="font-weight: 800; font-size: 14px; white-space: nowrap">≈ R$ {brl}</span>'
            f'{CHECK if sel else "<span></span>"}</a></li>')

def lista(eds, atual, padrao):
    return ('<ul style="list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: 4px">'
            + ''.join(linha(e, atual, padrao) for e in eds) + '</ul>')

def picker(eds, atual, padrao, aberto):
    code, nome, ano, rr, brl = next(e for e in eds if e[0] == atual)
    sub = f'{code} · {ano}' + (' · edição padrão' if atual == padrao else '')
    return f'''
        <div style="display: flex; flex-direction: column; gap: 6px">
          <div id="edicao-rotulo-{atual}" style="font-size: 12px; font-weight: 800; letter-spacing: 1px; text-transform: uppercase; color: {MUTED}">Edição</div>
          <details class="edicoes"{" open" if aberto else ""} style="position: relative">
            <summary aria-labelledby="edicao-rotulo-{atual}" style="display: flex; align-items: center; gap: 10px; min-height: 56px; padding: 6px 12px; border: 2px solid {BRAND}; border-radius: 14px; background: #FFFFFF; cursor: pointer">
              {icone(code)}<span style="flex: 1; display: flex; flex-direction: column; min-width: 0"><span style="font-weight: 800; font-size: 15px; line-height: 1.25">{nome}</span><span style="font-size: 12px; color: {MUTED}">{sub}</span></span>
              <span style="font-size: 13px; font-weight: 800; color: {ACCENT}; white-space: nowrap">{len(eds)} edições</span>{CHEVRON}
            </summary>
            <div style="position: absolute; z-index: 5; top: calc(100% + 8px); left: 0; width: 460px; box-sizing: border-box; background: #FFFFFF; border: 1px solid {BORDER}; border-radius: 16px; padding: 10px; box-shadow: 0 10px 28px rgba(15, 42, 36, 0.16)">
              <div style="font-size: 12px; color: {MUTED}; padding: 2px 6px 8px">Da mais nova à mais antiga · preço estimado de cada uma</div>
              {lista(eds, atual, padrao)}
            </div>
          </details>
        </div>'''

def preco_card(code, nome, brl, usd, eds, radius, pad, size, mobile=False):
    vals = sorted(float(e[4].replace('.', '').replace(',', '.')) for e in eds)
    fmt = lambda v: f'{v:,.2f}'.replace(',', 'X').replace('.', ',').replace('X', '.')
    return f'''<div style="background: #FFFFFF; border-radius: {radius}px; padding: {pad}px; display: flex; flex-direction: column; gap: 10px">
          <div style="display: flex; flex-direction: column; gap: 2px">
            <div style="font-size: 13px; font-weight: 800; color: {MUTED}">Preço estimado · {nome} ({code})</div>
            <div style="font-family: 'Baloo 2', 'Nunito Sans', sans-serif; font-weight: 800; letter-spacing: 0; font-size: {size}px; line-height: 1.1">≈ R$ {brl}</div>
            <div style="font-size: 14px; font-weight: 700; color: {MUTED}">US$ {usd} · dólar a R$ 5,04 em 22 de out.</div>
          </div>
          <div style="font-size: {12 if mobile else 13}px; color: {MUTED}">Preço de hoje nos EUA (TCGplayer, via Scryfall) convertido pelo dólar do Banco Central · desta edição · não é preço de venda</div>
          <div style="font-size: 14px; background: {BG}; border-radius: 12px; padding: 10px 12px">Nas {len(eds)} edições, de <strong>≈ R$ {fmt(vals[0])}</strong> a <strong>≈ R$ {fmt(vals[-1])}</strong>. Troque a edição para ver o preço de cada uma.</div>
          <a href="https://www.ligamagic.com.br/?view=cards%2Fcard&card=PLACEHOLDER" style="color: {ACCENT}; font-weight: 800; font-size: 14px; text-decoration: none">Ver na LigaMagic <span aria-hidden="true">↗</span></a>
        </div>'''

def troca_preco(sec, novo, mobile):
    i = sec.index('Preço estimado</div>')
    marca = ('<div style="background: #FFFFFF; border-radius: 16px; padding: 16px; display: flex; flex-direction: column; gap: 12px">' if mobile
             else '<div style="background: #FFFFFF; border-radius: 18px; padding: 20px; display: flex; flex-direction: column; gap: 14px">')
    a = sec.rindex(marca, 0, i)
    fim = sec.index('</a>', sec.index('Ver na LigaMagic', i))
    b = sec.index('</div>', fim) + len('</div>')
    return sec[:a] + novo + sec[b:]

def rep(sec, old, new, count=1):
    assert old in sec, old[:80]
    return sec.replace(old, new, count)

# ---------------- Desktop (Delver of Secrets) ----------------
DELVER = [('DBL', 'Innistrad: Double Feature', 2022, 'Incomum', '0,50'),
          ('MID', 'Innistrad: Midnight Hunt', 2021, 'Incomum', '0,76'),
          ('MB1', 'Mystery Booster', 2019, 'Comum', '1,51'),
          ('ISD', 'Innistrad', 2011, 'Comum', '1,06')]
USD = {'DBL': '0,10', 'MID': '0,15', 'MB1': '0,30', 'ISD': '0,21'}
base_d = section('detalhe-desktop').replace('href="#busca-desktop"', 'href="#"')
CREDITO = f'<div style="font-size: 13px; line-height: 1.6; color: #3F5550">Ilustração: [ARTISTA]<br>Impressão representativa: [SET]</div>'
RAR_CHIP_OLD = 'stroke-linejoin="round"></path></svg>Comum</span>'

def desktop(id_, titulo, atual, aberto, arte=None):
    sec = base_d.replace('id="detalhe-desktop"', f'id="{id_}"').replace('detalhe-desktop-titulo', f'{id_}-titulo')
    sec = sec.replace('aria-labelledby="regras-desktop"', f'aria-labelledby="regras-{id_}"').replace('id="regras-desktop"', f'id="regras-{id_}"')
    sec = sec.replace('id="rar-chip"', f'id="rar-chip-{id_}"').replace('url(#rar-chip)', f'url(#rar-chip-{id_})')
    sec = rep(sec, 'Detalhe da carta (DFC) — desktop', titulo)
    code, nome, ano, rr, brl = next(e for e in DELVER if e[0] == atual)
    artista = '[ARTISTA]' if atual == 'ISD' else f'[ARTISTA DA {atual}]'
    sec = rep(sec, CREDITO, f'<div style="font-size: 13px; line-height: 1.6; color: #3F5550">Ilustração: {artista}</div>' + picker(DELVER, atual, 'ISD', aberto))
    sec = rep(sec, 'aria-label="Delver of Secrets — imagem da face frente (Scryfall)"', f'aria-label="Delver of Secrets — imagem da face frente, edição {code} (Scryfall)"')
    if arte:
        for a, b in arte: sec = rep(sec, a, b)
    if rr != 'Comum':
        sec = re.sub(r'<span style="display: inline-flex; align-items: center; gap: 5px; background: #DCEFE4; border-radius: 8px; padding: 3px 10px; font-size: 13px; font-weight: 800"><svg.*?</svg>Comum</span>',
                     f'<span style="display: inline-flex; align-items: center; gap: 5px; background: #DCEFE4; border-radius: 8px; padding: 3px 10px; font-size: 13px; font-weight: 800">{rar(rr, 13)}{rr}</span>', sec, count=1)
    if atual != 'ISD':
        aviso = (f'\n          <div style="display: flex; flex-wrap: wrap; align-items: center; gap: 6px 12px; background: #FFF3D6; border-radius: 12px; padding: 8px 14px; font-size: 14px">'
                 f'<span>Vendo a edição <strong>{nome} ({code})</strong>: imagem, artista, raridade e preço dela. O texto é o Oracle.</span>'
                 f'<a href="#" style="color: {ACCENT}; font-weight: 800; text-decoration: none">Voltar à edição padrão</a></div>')
        sec = rep(sec, '          <!-- Idioma do texto', aviso + '\n          <!-- Idioma do texto')
    sec = troca_preco(sec, preco_card(code, nome, brl, USD[code], DELVER, 18, 20, 33).replace('PLACEHOLDER', 'Delver+of+Secrets'), False)
    return sec

ARTE_MID = [('fill="#6FA8E6"', 'fill="#8A7FD6"'), ('fill="#2D5E96"', 'fill="#3D2F7A"'), ('fill="#1E4473"', 'fill="#231A4D"'), ('fill="#BFE0FF"', 'fill="#F2E7B8"')]
d1 = desktop('edicao-desktop', 'Detalhe com o seletor de edição aberto — desktop', 'ISD', True)
d2 = desktop('edicao-outra-desktop', 'Outra edição escolhida (MID) — desktop', 'MID', False, ARTE_MID)

# ---------------- Mobile (Lightning Bolt, em inglês) ----------------
BOLT = [('CLB', 'Battle for Baldur\'s Gate', 2022, 'Comum', '5,54'),
        ('STA', 'Strixhaven Mystical Archive', 2021, 'Rara', '9,07'),
        ('2XM', 'Double Masters', 2020, 'Incomum', '6,05'),
        ('A25', 'Masters 25', 2018, 'Incomum', '7,56'),
        ('M10', 'Magic 2010', 2009, 'Comum', '8,57'),
        ('4ED', 'Fourth Edition', 1995, 'Comum', '12,10'),
        ('LEA', 'Limited Edition Alpha', 1993, 'Comum', '2.016,00')]
m = section('detalhe-mobile').replace('id="detalhe-mobile"', 'id="edicao-mobile"').replace('detalhe-mobile-titulo', 'edicao-mobile-titulo')
m = m.replace('aria-labelledby="regras-mobile"', 'aria-labelledby="regras-edicao-mobile"').replace('id="regras-mobile"', 'id="regras-edicao-mobile"')
m = m.replace('href="#autocompletar-mobile"', 'href="#"').replace('href="#sobre-mobile"', 'href="#"')
m = rep(m, '>Detalhe da carta</h3>', '>Detalhe com o botão de edição — mobile</h3>')
m = rep(m, 'min-height: 1780px', 'min-height: 1640px')
m = rep(m, 'aria-label="Raio — imagem da impressão em português (Scryfall)"', 'aria-label="Lightning Bolt — imagem da edição CLB (Scryfall)"')
m = rep(m, 'font-weight="800" fill="#0F2A24">Raio</text>', 'font-weight="800" fill="#0F2A24">Lightning Bolt</text>')
m = rep(m, 'fill="#0F2A24">Mágica Instantânea</text>', 'fill="#0F2A24">Instant</text>')
botao_m = f'''<div style="font-size: 13px; color: #3F5550">Ilustração: [ARTISTA]</div>
      <a href="#edicao-folha-mobile" style="align-self: stretch; display: flex; align-items: center; gap: 10px; min-height: 56px; padding: 6px 12px; border: 2px solid {BRAND}; border-radius: 14px; background: #FFFFFF; color: {INK}; text-decoration: none">
        {icone('CLB')}<span style="flex: 1; display: flex; flex-direction: column; min-width: 0"><span style="font-size: 11px; font-weight: 800; letter-spacing: 1px; text-transform: uppercase; color: {MUTED}">Edição</span><span style="font-weight: 800; font-size: 15px; line-height: 1.25">Battle for Baldur's Gate</span><span style="font-size: 12px; color: {MUTED}">CLB · 2022 · edição padrão</span></span>
        <span style="font-size: 13px; font-weight: 800; color: {ACCENT}; white-space: nowrap">7 edições</span>{CHEVRON}
      </a>'''
m = rep(m, '<div style="font-size: 13px; color: #3F5550">Ilustração: [ARTISTA] · Impressão em português: CLB · 2022</div>', botao_m)
m = rep(m, 'line-height: 1.1">Raio</h1>', 'line-height: 1.1">Lightning Bolt</h1>')
m = rep(m, 'font-weight: 600">Mágica Instantânea</div>', 'font-weight: 600">Instant</div>')
m = rep(m, '<button aria-pressed="false" style="border: 0; border-radius: 9px; padding: 0 16px; min-height: 40px; background: transparent; color: #3F5550; font: 800 14px \'Nunito Sans\', sans-serif; cursor: pointer">Inglês</button>',
        '<button aria-pressed="true" style="border: 0; border-radius: 9px; padding: 0 16px; min-height: 40px; background: #14654A; color: #FFFFFF; font: 800 14px \'Nunito Sans\', sans-serif; cursor: pointer">Inglês</button>')
m = rep(m, '<button aria-pressed="true" style="border: 0; border-radius: 9px; padding: 0 16px; min-height: 40px; background: #14654A; color: #FFFFFF; font: 800 14px \'Nunito Sans\', sans-serif; cursor: pointer">Português</button>',
        '<button aria-pressed="false" style="border: 0; border-radius: 9px; padding: 0 16px; min-height: 40px; background: transparent; color: #3F5550; font: 800 14px \'Nunito Sans\', sans-serif; cursor: pointer">Português</button>')
m = rep(m, 'Texto impresso em português: pode não ter as erratas atuais. As regras valem pelo texto Oracle, em inglês.', 'Texto Oracle, com as erratas atuais')
m = re.sub(r'\n    <!-- Português escolhido:.*?-->', '', m)
m = rep(m, 'Raio causa 3 pontos de dano a qualquer alvo.', 'Lightning Bolt deals 3 damage to any target.')
m = troca_preco(m, preco_card('CLB', "Battle for Baldur's Gate", '5,54', '1,10', BOLT, 16, 16, 28, True).replace('PLACEHOLDER', 'Lightning+Bolt'), True)

# Folha de edições (mobile): a parte de cima do detalhe, escurecida, e a folha por baixo
topo = m[m.index('<header style="background: #FFFFFF; border-bottom: 1px solid #D5E4DC; padding: 8px 12px'):m.index('<div style="font-size: 13px; color: #3F5550">Ilustração: [ARTISTA]</div>')]
topo = topo.replace('</svg>\n      ', '</svg>\n    </div></main>', 1) if False else topo
folha = f'''<section class="tela tela--mobile" id="edicao-folha-mobile" aria-labelledby="edicao-folha-mobile-titulo">
<h3 class="tela__titulo" id="edicao-folha-mobile-titulo">Escolher a edição — mobile</h3>
<div class="moldura moldura--mobile">
<div style="position: relative; width: 390px; height: 844px; overflow: hidden; background: #F2F8F4; font-family: 'Nunito Sans', sans-serif; color: #0F2A24">
  <div aria-hidden="true">{topo}</div></div></div>
  <div aria-hidden="true" style="position: absolute; inset: 0; background: rgba(15, 42, 36, 0.55)"></div>
  <div role="dialog" aria-modal="true" aria-labelledby="folha-titulo" style="position: absolute; left: 0; right: 0; bottom: 0; max-height: 78%; display: flex; flex-direction: column; background: #FFFFFF; border-radius: 24px 24px 0 0; box-shadow: 0 -8px 30px rgba(15, 42, 36, 0.2)">
    <div aria-hidden="true" style="width: 40px; height: 5px; border-radius: 3px; background: {BORDER}; margin: 10px auto 4px"></div>
    <div style="display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; padding: 6px 16px 10px">
      <div><h2 id="folha-titulo" style="margin: 0; font-family: 'Baloo 2', 'Nunito Sans', sans-serif; font-weight: 800; font-size: 22px">Escolha a edição</h2>
      <div style="font-size: 13px; color: {MUTED}">7 edições · da mais nova à mais antiga</div></div>
      <a href="#edicao-mobile" aria-label="Fechar" style="display: inline-flex; align-items: center; justify-content: center; width: 44px; height: 44px; border-radius: 12px; color: {ACCENT}"><svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18"></path></svg></a>
    </div>
    <div style="overflow-y: auto; padding: 0 10px 10px">{lista(BOLT, 'CLB', 'CLB')}</div>
    <div style="border-top: 1px solid #E3EEE8; padding: 10px 16px 16px; font-size: 12px; line-height: 1.45; color: {MUTED}">A edição muda a imagem, o artista, a raridade e o preço. O texto é sempre o Oracle.</div>
  </div>
</div>
</div>
</section>'''
# o topo copiado abre <header>…</header> e <main><div>…<svg>…</svg>; fecha o que ficou aberto
folha = folha.replace(f'<div aria-hidden="true">{topo}</div></div></div>', f'<div aria-hidden="true">{topo}</div></main></div>')

capa = f'''<header class="capa">
<h1>Mana Bem — trocar a edição no detalhe</h1>
<p><strong>Exploração, não aprovada.</strong> Hipótese para uma proposta futura: a busca continua com <strong>uma carta = um resultado</strong> e o detalhe abre na edição padrão (a impressão representativa do Scryfall), mas a pessoa pode escolher outra edição. Hoje o "navegador de impressões" está no "Não" da visão; esta tela ajuda a conversar com os usuários antes de decidir.</p>
<p><strong>Sem histórico de preço:</strong> o bloco de preço perde o seletor de período e o gráfico, e mostra só o preço de hoje da edição escolhida, com a faixa de preço entre as edições. Na lista, cada edição mostra o seu preço.</p>
<ul><li><a href="#edicao-desktop">Seletor aberto — desktop</a></li><li><a href="#edicao-outra-desktop">Outra edição escolhida — desktop</a></li><li><a href="#edicao-mobile">Botão de edição — mobile</a></li><li><a href="#edicao-folha-mobile">Escolher a edição — mobile</a></li></ul>
<p style="margin-top: 16px"><strong>O que muda com a edição:</strong> imagem, artista, raridade e preço; a URL ganha <code>?set=mid</code> (com <code>router.replace</code>, como o <code>?lang=pt</code>). <strong>O que não muda:</strong> texto Oracle, faces, custo, identidade, formatos e notas de regras — são da carta, não da edição. Com o Português escolhido, a imagem continua a da impressão em português; escolher uma edição volta o seletor para Inglês. Edições, artistas e preços são ilustrativos; no app, cada edição teria o símbolo oficial (ícone SVG do Scryfall) no lugar do círculo com o código.</p>
</header>'''

css = '''.edicoes > summary { list-style: none; }
.edicoes > summary::-webkit-details-marker { display: none; }
.edicoes > summary:hover { background: #F2F8F4 !important; }
.edicoes[open] .edicoes__seta { transform: rotate(180deg); }
.edicoes a:hover { background: #F2F8F4; }
'''
html = (head.replace('<title>Mana Bem — Mockup</title>', '<title>Mana Bem — Trocar a edição</title>') + css + '</style>\n</head>\n<body>\n' + capa +
        '\n<main>\n<div class="grupo grupo--desktop">\n<h2 class="grupo__titulo">Desktop</h2>\n' + d1 + '\n' + d2 +
        '\n</div>\n<div class="grupo grupo--mobile">\n<h2 class="grupo__titulo">Mobile</h2>\n<div class="grupo__telas">\n' + m + '\n' + folha +
        '\n</div>\n</div>\n</main>\n</body>\n</html>\n')
open(out, 'w', encoding='utf-8').write(html)

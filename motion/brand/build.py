"""Neon Noir brand build: the motion-broll engine with the app's fonts, palette and cursor.

usage: python motion/brand/build.py motion/dist motion/clips/01-hero.html [...]

A clip fragment becomes one self-contained page with seek(t), like motion/engine/build.py, but with
Manrope from the app (its Epilogue TTFs are empty files, so the app itself falls back to the system sans), the app's near-black surface, and brand.css helpers (wordmark,
poster cards, badges). {{img:name.jpg}} embeds motion/inputs/name.jpg so the page stays offline.
"""
import base64
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
ENGINE = ROOT / 'motion' / 'engine'
FONTS = ROOT / 'app' / 'src' / 'main' / 'res' / 'font'
BRAND = pathlib.Path(__file__).resolve().parent

FACES = [
    ('Manrope', 'manrope_regular.ttf', 400),
    ('Manrope', 'manrope_medium.ttf', 500),
    ('Manrope', 'manrope_semibold.ttf', 600),
    ('Manrope', 'manrope_bold.ttf', 700),
    ('Manrope', 'manrope_extrabold.ttf', 800),
]

CURSOR = ('<svg id="cursor" viewBox="0 0 40 56"><path d="M3 3 L3 41 L12.5 32 L19 47 L25.5 44.2 L19.2 29.8 L32 29.8 Z" '
          'fill="#FAFAFA" stroke="#0A0A0A" stroke-width="2.6" stroke-linejoin="round"/></svg>')


def font_css():
    css = []
    for family, file, weight in FACES:
        data = base64.b64encode((FONTS / file).read_bytes()).decode()
        css.append(f"@font-face{{font-family:'{family}';src:url(data:font/ttf;base64,{data}) format('truetype');font-weight:{weight}}}")
    return ''.join(css)


def base_css():
    base = (ENGINE / 'base.css').read_text(encoding='utf-8')
    base = re.sub(r"@font-face\{[^}]*\}", '', base)
    return font_css() + base + (BRAND / 'brand.css').read_text(encoding='utf-8')


def build(src, dst):
    frag = pathlib.Path(src).read_text(encoding='utf-8')
    m = re.search(r'<title>(.*?)</title>', frag)
    title = m.group(1) if m else pathlib.Path(src).stem

    def slot(n):
        found = re.search(rf'<div data-slot="{n}">(.*?)</div><!--/{n}-->', frag, re.S)
        return found.group(1) if found else ''

    def embed(m):
        f = BRAND.parent / 'inputs' / m.group(1)
        mime = 'image/png' if f.suffix.lower() == '.png' else 'image/jpeg'
        return f'data:{mime};base64,' + base64.b64encode(f.read_bytes()).decode()
    frag = re.sub(r'\{\{img:([^}]+)\}\}', embed, frag)
    css = ''.join(re.findall(r'<style>(.*?)</style>', frag, re.S))
    js = ''.join(re.findall(r'<script>(.*?)</script>', frag, re.S))
    motion = (ENGINE / 'motion.js').read_text(encoding='utf-8')
    brand_js = (BRAND / 'brand.js').read_text(encoding='utf-8')
    html = (f'<!doctype html><html><head><meta charset="utf-8"><title>{title}</title><style>{base_css()}{css}</style></head><body>\n'
            f'<div id="wrap"><div id="stage"><div id="world">{slot("world")}<div id="shape">{slot("shape")}</div>{slot("over")}</div>{CURSOR}</div></div>\n'
            f'<script>{motion}</script><script>{brand_js}</script><script>{js}</script></body></html>')
    pathlib.Path(dst).write_text(html, encoding='utf-8')


if __name__ == '__main__':
    out = pathlib.Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    for s in sys.argv[2:]:
        d = out / (pathlib.Path(s).stem + '.html')
        build(s, d)
        print('built', d)

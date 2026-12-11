#!/usr/bin/env python3
"""TSV (key, ru, en[, zh, kk]) -> res/values*/strings.xml. Переводы zh/kk берутся из strings_zh.tsv / strings_kk.tsv."""
import os, sys, html
ROOT = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(ROOT, '..', 'app', 'src', 'main', 'res')
def load(name):
    p = os.path.join(ROOT, name)
    if not os.path.exists(p): return {}
    out = {}
    for line in open(p, encoding='utf-8'):
        parts = line.rstrip('\n').split('\t')
        if len(parts) >= 2 and parts[0]: out[parts[0]] = parts[1:]
    return out
src = load('strings_src.tsv')
def esc(s):
    s = s.replace('&', '&amp;').replace('<', '&lt;').replace('>', '&gt;')
    if s.startswith('@') or s.startswith('?'): s = '\\' + s
    s = s.replace('"', '\\"')
    if "'" in s and "\\'" not in s: s = s.replace("'", "\\'")
    return s
def write(folder, mapping):
    os.makedirs(os.path.join(RES, folder), exist_ok=True)
    lines = ['<?xml version="1.0" encoding="utf-8"?>', '<resources>']
    for k, v in mapping.items():
        attrs = ''
        if '%' in v and '%1$' not in v:
            attrs = ' formatted="false"'; v = v.replace('%%', '%')
        if k == 'app_name' and folder not in ('values', 'values-en'): v = src['app_name'][1]
        lines.append(f'    <string name="{k}"{attrs}>{esc(v)}</string>')
    lines.append('</resources>')
    open(os.path.join(RES, folder, 'strings.xml'), 'w', encoding='utf-8').write('\n'.join(lines) + '\n')
write('values', {k: v[0] for k, v in src.items()})
write('values-en', {k: v[1] for k, v in src.items()})
for lang, folder in (('zh', 'values-zh-rCN'), ('kk', 'values-kk')):
    tr = load(f'strings_{lang}.tsv')
    m = {k: tr[k][0] for k in src if k in tr and tr[k][0].strip()}; m['app_name'] = src['app_name'][1]
    if m: write(folder, m)
    print(lang, len(m), '/', len(src))

#!/usr/bin/env python3
"""Черновой перевод строк локальной открытой моделью (Qwen3-4B-Instruct, Apache-2.0) через llama.cpp.
Использование: python3 translate_llm.py zh|kk  (модель: /opt/llm/qwen3-4b-q4km.gguf или $LLM_GGUF)"""
import os, sys, json, re
from llama_cpp import Llama
lang = sys.argv[1]
names = {'zh': 'Simplified Chinese (简体中文)', 'kk': 'Kazakh (қазақ тілі, Cyrillic script)'}
ROOT = os.path.dirname(os.path.abspath(__file__))
rows = [l.rstrip('\n').split('\t') for l in open(os.path.join(ROOT, 'strings_src.tsv'), encoding='utf-8') if l.strip()]
out_path = os.path.join(ROOT, f'strings_{lang}.tsv')
done = {}
if os.path.exists(out_path):
    for l in open(out_path, encoding='utf-8'):
        p = l.rstrip('\n').split('\t')
        if len(p) == 2: done[p[0]] = p[1]
llm = Llama(model_path=os.environ.get('LLM_GGUF', '/opt/llm/qwen3-4b-q4km.gguf'), n_ctx=4096, n_threads=os.cpu_count(), verbose=False)
todo = [r for r in rows if r[0] not in done and r[0] != 'app_name']
B = 12
for i in range(0, len(todo), B):
    chunk = todo[i:i+B]
    src = {r[0]: r[2] for r in chunk}
    ref = {r[0]: r[1] for r in chunk}
    prompt = (f"Translate the UI strings of a mobile app about handheld game consoles into {names[lang]}.\n"
              "Keep placeholders like %1$s, %1$d, %2$s and symbols ≈ ₸ ″ exactly. Keep brand names (Steam, Switch, PS5, Game Pass, Android) in Latin. Be short and natural.\n"
              f"English source JSON:\n{json.dumps(src, ensure_ascii=False)}\nRussian reference JSON:\n{json.dumps(ref, ensure_ascii=False)}\n"
              "Reply with ONLY a JSON object with the same keys.")
    r = llm.create_chat_completion(messages=[{"role": "user", "content": prompt}], temperature=0.2, max_tokens=1500)
    txt = r['choices'][0]['message']['content']
    m = re.search(r'\{[\s\S]*\}', txt)
    try:
        res = json.loads(m.group(0)) if m else {}
    except Exception:
        res = {}
    with open(out_path, 'a', encoding='utf-8') as f:
        for k in src:
            v = str(res.get(k, '')).replace('\n', ' ').replace('\t', ' ').strip()
            if v: f.write(f'{k}\t{v}\n')
    print(f'{lang}: {min(i+B, len(todo))}/{len(todo)}', flush=True)

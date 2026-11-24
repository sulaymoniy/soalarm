"""Add texts in English, Uzbek and Russian at once.

Usage: python tools/i18n/add_strings.py new.tsv
Each line: key<TAB>English<TAB>O'zbekcha<TAB>Русский   (use \\n for a line break).
Then regenerates the English fallbacks (Defaults.kt) used by unit tests.
"""
import os
import re
import subprocess
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..')
RES = os.path.join(ROOT, 'app/src/main/res')


def xml_value(v):
    e = v.replace('\\n', '\n')
    lead = e != e.strip()
    e = e.replace('\\', '\\\\').replace('&', '&amp;').replace('<', '&lt;').replace('>', '&gt;')
    e = e.replace('"', '\\"').replace("'", "\\'").replace('\n', '\\n')
    if e[:1] in ('@', '?'):
        e = '\\' + e
    return '"' + e + '"' if lead else e


def main(path):
    rows = []
    for line in open(path, encoding='utf-8'):
        line = line.rstrip('\n')
        if not line.strip() or line.startswith('#'):
            continue
        parts = line.split('\t')
        assert len(parts) == 4, line
        rows.append(parts)
    for i, folder in enumerate(['values', 'values-uz', 'values-ru']):
        f = os.path.join(RES, folder, 'strings.xml')
        s = open(f, encoding='utf-8').read()
        add = []
        for key, *texts in rows:
            if re.search(rf'name="{re.escape(key)}"', s):
                s = re.sub(rf'\n\s*<string name="{re.escape(key)}"[^>]*>.*?</string>', '', s)
            v = texts[i]
            fmt = ' formatted="false"' if '%' in v and not re.search(r'%\d\$', v) else ''
            add.append(f'    <string name="{key}"{fmt}>{xml_value(v)}</string>')
        s = s.replace('</resources>', '\n'.join(add) + '\n</resources>')
        open(f, 'w', encoding='utf-8').write(s)
    subprocess.run([sys.executable, os.path.join(os.path.dirname(__file__), 'gen_defaults.py')], check=True)
    print(len(rows), 'texts added')


if __name__ == '__main__':
    main(sys.argv[1])

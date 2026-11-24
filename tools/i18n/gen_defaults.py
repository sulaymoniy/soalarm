"""values/strings.xml (+ plurals) -> i18n/Defaults.kt: English fallbacks for JVM unit tests."""
import re
import xml.etree.ElementTree as ET

import os
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..')
RES = os.path.join(ROOT, 'app/src/main/res/values/strings.xml')
OUT = os.path.join(ROOT, 'app/src/main/java/com/sulaymoniy/soalarm/i18n/Defaults.kt')


def unescape(v):
    v = v or ''
    if len(v) >= 2 and v[0] == '"' and v[-1] == '"':
        v = v[1:-1]
    out = []
    i = 0
    while i < len(v):
        c = v[i]
        if c == '\\' and i + 1 < len(v):
            nx = v[i + 1]
            out.append({'n': '\n', 't': '\t'}.get(nx, nx))
            i += 2
            continue
        out.append(c)
        i += 1
    return ''.join(out)


def k(v):
    return '"' + v.replace('\\', '\\\\').replace('"', '\\"').replace('$', '\\$').replace('\n', '\\n').replace('\t', '\\t') + '"'


root = ET.parse(RES).getroot()
strings = [(e.get('name'), unescape(e.text)) for e in root.findall('string')]
plurals = []
for p in root.findall('plurals'):
    items = {i.get('quantity'): unescape(i.text) for i in p.findall('item')}
    plurals.append((p.get('name'), items.get('one', items.get('other')), items.get('other')))

chunks = [strings[i:i + 200] for i in range(0, len(strings), 200)]
lines = [
    'package com.sulaymoniy.soalarm.i18n',
    '',
    'import com.sulaymoniy.soalarm.R',
    '',
    '// Generated from res/values/strings.xml: the English texts, used only where Android',
    '// resources are missing (JVM unit tests). Regenerate after changing strings.xml.',
    'internal object Defaults {',
    '    private val texts: Map<Int, String> by lazy {',
    '        HashMap<Int, String>(1024).apply {',
]
for n in range(len(chunks)):
    lines.append(f'            part{n}(this)')
lines += ['        }', '    }', '']
lines.append('    private val plurals: Map<Int, Pair<String, String>> by lazy {')
lines.append('        mapOf(')
for name, one, other in plurals:
    lines.append(f'            R.plurals.{name} to ({k(one)} to {k(other)}),')
lines += ['        )', '    }', '']
lines.append('    fun text(id: Int): String? = texts[id]')
lines.append('')
lines.append('    fun plural(id: Int, n: Int): String? = plurals[id]?.let { if (n == 1) it.first else it.second }')
for n, ch in enumerate(chunks):
    lines.append('')
    lines.append(f'    private fun part{n}(m: HashMap<Int, String>) {{')
    for name, v in ch:
        lines.append(f'        m[R.string.{name}] = {k(v)}')
    lines.append('    }')
lines.append('}')
open(OUT, 'w', encoding='utf-8').write('\n'.join(lines) + '\n')
print(len(strings), 'strings,', len(plurals), 'plurals')

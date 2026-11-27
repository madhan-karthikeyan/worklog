#!/usr/bin/env python3
"""Generate the bounded, fixed-key extraction grammar; semantic checks remain in Kotlin."""
import json
from pathlib import Path
root = Path(__file__).resolve().parent.parent
schema = json.loads((root / 'docs/extraction.schema.json').read_text())
rules = {'space': r'[ \t\n\r]*', 'string': r'''"\\\"" ([^"\\\x00-\x1f] | "\\" (["\\/bfnrt] | "u" [0-9a-fA-F]{4}))* "\\\"" space'''}
# Use the upstream JSON string rule to avoid escape ambiguities.
rules['string'] = r'''"\"" ([^"\\\x00-\x1f] | "\\" (["\\/bfnrt] | "u" [0-9a-fA-F]{4}))* "\"" space'''
def lit(value): return json.dumps(json.dumps(value, ensure_ascii=False),ensure_ascii=False) + ' space'
def visit(s, name):
 if name in rules: return name
 if '$ref' in s: return visit(schema['$defs'][s['$ref'].split('/')[-1]], s['$ref'].split('/')[-1].lower())
 typ=s.get('type')
 if isinstance(typ,list):
  rules[name]=visit(dict(s,type=typ[0]),name+'-value')+' | "null" space';return name
 if 'const' in s: rule=lit(s['const'])
 elif 'enum' in s: rule=' | '.join(lit(v) for v in s['enum'])
 elif typ=='object':
  parts=['"{" space']
  for i,(key,v) in enumerate(s['properties'].items()):
   if i:parts+=['"," space']
   parts += [lit(key), '":" space',visit(v,name+'-'+key.lower())]
  parts+=['"}" space'];rule=' '.join(parts)
 elif typ=='array':
  item=visit(s['items'],name+'-item'); maximum=s.get('maxItems',40)
  rule='"[" space ('+item+' ("," space '+item+'){0,'+str(maximum-1)+'})? "]" space'
 elif typ=='string':
  if s.get('format') == 'uuid': rule='string'
  else: return 'string'
 elif typ=='integer': rule='[0-9] space'
 else:raise ValueError(s)
 rules[name]=rule;return name
visit(schema,'root')
grammar='\n'.join(k+' ::= '+v for k,v in rules.items())+'\n'
(root/'native/extraction.gbnf').write_text(grammar)
(root/'native/grammar.h').write_text('static const char * extraction_grammar = R"GRAMMAR('+grammar+')GRAMMAR";\n')

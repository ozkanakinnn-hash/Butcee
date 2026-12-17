#!/usr/bin/env python3
"""Build deterministic offline translation dictionary from reviewed TSV."""
import json,pathlib
root=pathlib.Path(__file__).resolve().parents[1]
languages=['es','de','pt_BR','fr','ar'];table={}
for name in ['locale_ui.tsv','locale_catalog.tsv']:
    for i,line in enumerate((root/'data'/name).read_text().splitlines(),1):
        parts=line.split('|')
        if len(parts)!=6:raise ValueError((name,i,line))
        table[parts[0]]=dict(zip(languages,parts[1:]))
cat=json.loads((root/'data/catalog.json').read_text())
for item in cat['recipes']:
    en=item['en']
    if en not in table:
        for suffix in [' waffle',' sundae']:
            if en.endswith(suffix):
                prefix=en[:-len(suffix)]
                key=next((k for k in table if k.lower()==prefix.lower()),None)
                if key:
                    vals=table[key];is_waffle=suffix==' waffle'
                    forms=['Waffle de ' if is_waffle else 'Copa de ','Waffel mit ' if is_waffle else 'Eisbecher mit ','Waffle de ' if is_waffle else 'Taça de ','Gaufre ' if is_waffle else 'Coupe ','وافل ' if is_waffle else 'كأس آيس كريم ']
                    table[en]={lang:forms[i]+vals[lang] for i,lang in enumerate(languages)}
                    break
for group in ['ingredients','upgrades','recipes','customers']:
    missing=[item['en'] for item in cat[group] if item['en'] not in table]
    if missing:raise ValueError((group,missing))
(root/'data/locale_translations.json').write_text(json.dumps(table,ensure_ascii=False,indent=2)+'\n')
print(len(table),'localized strings,',len(table)*len(languages),'translations')

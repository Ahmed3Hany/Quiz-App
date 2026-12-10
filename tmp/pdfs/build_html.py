from html import escape
from pathlib import Path
from build_manuals import EN, AR, OUT

CSS = '''
@page { size: A4; margin: 15mm 17mm 16mm; }
* { box-sizing: border-box; }
body { margin: 0; color: #20334d; font-family: Arial, Tahoma, sans-serif; font-size: 10.3pt; line-height: 1.38; }
.page { height: 266mm; position: relative; break-after: page; page-break-after: always; padding-bottom: 11mm; }
.page:last-child { break-after: auto; page-break-after: auto; }
.top { border-bottom: 2px solid #45c3d4; padding: 0 0 7px; margin-bottom: 15px; color: #2670d8; font-size: 9pt; font-weight: 700; letter-spacing: .6px; }
h1 { margin: 0 0 8px; color: #17365d; font-size: 22pt; line-height: 1.14; }
.intro { font-size: 11pt; color: #5f7188; margin: 0 0 14px; }
h2 { margin: 15px 0 6px; color: #17365d; font-size: 13pt; }
ol, ul { margin: 4px 0 9px; padding-left: 23px; }
li { margin: 0 0 7px; padding-left: 2px; }
li strong { color: #17365d; }
.callout { margin-top: 11px; padding: 9px 12px; border-left: 4px solid #2670d8; background: #eaf2fb; color: #17365d; font-size: 9.7pt; font-weight: 600; }
.footer { position: absolute; bottom: 0; left: 0; right: 0; border-top: 1px solid #d9e2ee; padding-top: 5px; color: #5f7188; font-size: 8.5pt; }
.rtl { direction: rtl; text-align: right; font-family: Tahoma, Arial, sans-serif; }
.rtl ol, .rtl ul { padding-right: 23px; padding-left: 0; }
.rtl li { padding-right: 2px; padding-left: 0; }
.rtl .callout { border-left: 0; border-right: 4px solid #2670d8; }
.rtl .footer { text-align: right; }
'''

def page_html(page, idx, rtl):
    cls='page rtl' if rtl else 'page'
    h='دليل المستخدم' if rtl else 'USER MANUAL'
    items=''.join(f'<li><strong>{escape(title)}:</strong> {escape(body)}</li>' for title,body in page['steps'])
    bullets=''.join(f'<li>{escape(item)}</li>' for item in page['bullets'])
    footer=f"Quiz Application  |  دليل المستخدم  |  {idx}" if rtl else f"Quiz Application User Manual  |  {idx}"
    return f'''<section class="{cls}" dir="{'rtl' if rtl else 'ltr'}">
      <div class="top">{h} &nbsp; / &nbsp; {idx:02d}</div>
      <h1>{escape(page['title'])}</h1>
      <p class="intro">{escape(page['intro'])}</p>
      <ol>{items}</ol>
      <h2>{escape(page['sub'])}</h2>
      <ul>{bullets}</ul>
      <div class="callout">{escape(page['callout'])}</div>
      <div class="footer">{escape(footer)}</div>
    </section>'''

def make(pages, rtl, name):
    title='دليل مستخدم Quiz Application' if rtl else 'Quiz Application User Manual'
    chunks=''.join(page_html(x,i+1,rtl) for i,x in enumerate(pages))
    content=f'''<!doctype html><html lang="{'ar' if rtl else 'en'}"><head><meta charset="utf-8"><title>{title}</title><style>{CSS}</style></head><body>{chunks}</body></html>'''
    path=OUT/name; path.write_text(content,encoding='utf-8'); print(path)

if __name__=='__main__':
    make(EN,False,'Quiz_Application_User_Manual_EN.html')
    make(AR,True,'Quiz_Application_User_Manual_AR.html')

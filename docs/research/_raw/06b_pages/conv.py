import sys,re,html
b=open(sys.argv[1],'rb').read()
m=re.search(rb'charset=["\']?([\w-]+)',b[:5000])
enc=(m.group(1).decode() if m else 'utf-8')
try: t=b.decode(enc,errors='ignore')
except: t=b.decode('utf-8',errors='ignore')
for tag in ("script","style","noscript"):
    t=re.sub(r"<%s.*?</%s>"%(tag,tag)," ",t,flags=re.S|re.I)
t=re.sub(r"<br\s*/?>|</p>|</div>|</li>|</h\d>","\n",t,flags=re.I)
t=re.sub(r"<[^>]+>"," ",t); t=html.unescape(t)
t=re.sub(r"[ \t\r]+"," ",t); t=re.sub(r"\n\s*\n+","\n",t)
pat=sys.argv[2] if len(sys.argv)>2 else None
for line in t.split("\n"):
    if (not pat or re.search(pat,line)) and len(line.strip())>3: print(line.strip()[:500])

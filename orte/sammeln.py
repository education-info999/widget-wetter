"""Sucht zu Städten und besonderen Orten Fotos auf Wikimedia Commons. Läuft in GitHub Actions; das Ergebnis wird von Hand gesichtet."""
import json,re,time,sys,os,io,zipfile,unicodedata,math,concurrent.futures as cf,requests
A=sys.argv[1]; os.makedirs(A+'/b',exist_ok=True)
S=requests.Session(); S.headers['User-Agent']='WetterLengenfeldTest/1.0 (https://github.com/education-info999/widget-wetter)'
def hole(u,p=None,n=5):
    for i in range(n):
        try:
            r=S.get(u,params=p,timeout=60)
            if r.status_code in(429,500,502,503,504): time.sleep(float(r.headers.get('Retry-After',4*(i+1))));continue
            r.raise_for_status();return r
        except requests.RequestException as e: f=e;time.sleep(3*(i+1))
    print('!!',u[:90],p and str(p)[:150]);return None
def sparql(q):
    r=hole('https://query.wikidata.org/sparql',{'query':q,'format':'json'});return r.json()['results']['bindings'] if r else []
def pkt(s): x,y=s[6:-1].split();return float(y),float(x)
def km(a,b): return math.hypot((a[0]-b[0])*111.2,(a[1]-b[1])*111.2*math.cos(math.radians(a[0])))
orte=[]
# ---- deutsche Gemeinden mit amtlichem Schlüssel
z={}
for r in sparql('SELECT ?x ?l ?a (MAX(?p) AS ?pop) (SAMPLE(?c) AS ?co) WHERE{?x wdt:P439 ?a;wdt:P1082 ?p;wdt:P625 ?c;rdfs:label ?l.FILTER(LANG(?l)="de")FILTER(?p>18000)}GROUP BY ?x ?l ?a'):
    q=r['x']['value'].split('/')[-1];z[q]=dict(id=q,name=r['l']['value'],ags=r['a']['value'],pop=float(r['pop']['value']),pos=pkt(r['co']['value']))
de=sorted(z.values(),key=lambda x:-x['pop']);ein=set()
de=[x for x in de if len(x['ags'])==8 and not(x['ags'] in ein or ein.add(x['ags']))]
by=[x for x in de if x['ags'].startswith('09')][:100]
print('Bayern',len(by),by[-1]['name'],by[-1]['pop'],'| DE',de[99]['name'],de[99]['pop'])
for x in by: orte.append({**x,'art':'bayern'})
for x in de[:100]:
    if x['id'] not in {o['id'] for o in orte}: orte.append({**x,'art':'deutschland'})
# ---- Europa ohne Deutschland, höchstens 9 Städte je Land
g=hole('https://download.geonames.org/export/dump/cities15000.zip').content
L='AL AD AT BE BA BG BY CH CY CZ DK EE ES FI FR GB GR HR HU IE IS IT LI LT LU LV MC MD ME MK MT NL NO PL PT RO RS RU SE SI SK SM TR UA XK'.split();k=[]
for l in zipfile.ZipFile(io.BytesIO(g)).read('cities15000.txt').decode().split('\n'):
    t=l.split('\t')
    if len(t)>14 and t[8] in L and t[7]!='PPLX' and (t[8]!='TR' or float(t[5])<29.3 and float(t[4])>40.5) and (t[8]!='RU' or float(t[5])<50): k.append((int(t[14]),t[0],t[1],t[8],(float(t[4]),float(t[5]))))
k.sort(reverse=True);eu=[];n={}
for p,i,na,c,pos in k:
    if n.get(c,0)>=9 or any(km(pos,e[4])<12 for e in eu): continue
    n[c]=n.get(c,0)+1;eu.append((p,i,na,c,pos))
    if len(eu)>=100:break
m={r['g']['value']:(r['x']['value'].split('/')[-1],r['l']['value']) for r in sparql('SELECT ?x ?g ?l WHERE{VALUES ?g{%s}?x wdt:P1566 ?g;rdfs:label ?l.FILTER(LANG(?l)="de")}'%' '.join('"%s"'%e[1] for e in eu))}
for p,i,na,c,pos in eu:
    q,l=m.get(i,('',na));orte.append(dict(id=q,name=l,pop=p,pos=pos,art='europa',land=c))
# ---- besondere Orte
for l in open('orte/besondere.txt',encoding='utf8'):
    if l[0]=='#' or not l.strip():continue
    n,t,rad,a=l.strip().split('|');orte.append(dict(name=n,titel=t,km=float(rad),art={'s':'see','b':'berg','w':'wahrzeichen'}[a],id=''))
b=[o for o in orte if 'titel' in o]
for i in range(0,len(b),40):
    r=hole('https://de.wikipedia.org/w/api.php',{'action':'query','format':'json','redirects':1,'prop':'coordinates|pageprops|pageimages','piprop':'name','pilimit':50,'colimit':'max','ppprop':'wikibase_item','titles':'|'.join(o['titel'] for o in b[i:i+40])}).json()['query']
    um={x['from']:x['to'] for x in r.get('normalized',[])+r.get('redirects',[])};s={p['title']:p for p in r['pages'].values()}
    for o in b[i:i+40]:
        t=o['titel']
        for _ in range(3): t=um.get(t,t)
        p=s.get(t,{});c=p.get('coordinates')
        o['id']=p.get('pageprops',{}).get('wikibase_item','');o['bild0']=p.get('pageimage','').replace('_',' ')
        if c:o['pos']=(c[0]['lat'],c[0]['lon'])
        if not c or not o['id']:print('OHNE',o['name'],t,o['id'],c)
# ---- Wikidata: Bild, Luftbild, Kategorie, Ort
ids=[o['id'] for o in orte if o['id']];E={}
for i in range(0,len(ids),50):
    r=hole('https://www.wikidata.org/w/api.php',{'action':'wbgetentities','format':'json','props':'claims','ids':'|'.join(ids[i:i+50])})
    if r:E.update(r.json().get('entities',{}))
def cl(q,p): return [x['mainsnak']['datavalue']['value'] for x in E.get(q,{}).get('claims',{}).get(p,[]) if 'datavalue' in x['mainsnak']]
java=open('app/src/de/lengenfeld/wetter/Foto.java',encoding='utf8').read()
rx=lambda n:re.compile(re.search(r'Pattern '+n+r' = Pattern\.compile\("(.*?)", U\)',java).group(1).replace('\\\\','\\'),re.I)
NIE,LUFT,WEIT,WAHR=map(rx,('NIE','LUFT','WEIT','WAHR'))
NIE2=re.compile(r'wappen|coat of arms|karte\b|\bmaps?\b|logo|\bflag|\bplan\b|montage|collage|gemälde|painting|drawing|zeichnung|stich\b|engraving|portr[aä]t|interior|innen|inside|altar|orgel|modell?\b|satellit|satellite|landsat|sentinel|nasa|iss0|screenshot|\bsign\b|schild|plaque|tafel|\b1[5-9]\d\d\b|postcard|postkarte|ansichtskarte|black and white|stereo|360|equirect|fisheye|construction|baustelle|gerüst|scaffold|by night|at night|nacht\b|nachts|sunset|sonnenuntergang|dusk|blue hour|blaue stunde|dawn|people|protest|konzert|football|match|detail|treppe|stairs|skulptur|statue of|fenster|window|relief|ceiling|decke\b|tomb|grab\b|panneau|menu',re.I)
AUSW=dict(re.findall(r'\{"(Q\d+)", "([^"]+)"\}',java))
def schl(s):
    s=s.lower().replace('ß','ss');s=unicodedata.normalize('NFD',s);return re.sub(r'[\u0300-\u036f]','',s)
INFO={'prop':'imageinfo','iiprop':'url|size|mime|extmetadata','iiextmetadatafilter':'Artist|LicenseShortName|Assessments|DateTimeOriginal','iiurlwidth':1280}
def suche(o):
    ge={};stadt='titel' not in o;nie=NIE if stadt else NIE2
    namen=[re.sub(r' \(.*','',o['name'])]+[re.sub(r' \(.*','',x) for x in cl(o['id'],'P373')]
    def werte(r,v):
        for p in ((r.json() if r else {}).get('query',{}) or {}).get('pages',{}).values():
            i=(p.get('imageinfo') or [None])[0]
            if not i or p['title'] in ge:continue
            t=p['title'].split(':',1)[1];w,h=i['width'],i['height'];s=w/max(1,h)
            if not re.search(r'\.jpe?g$|\.png$',t,re.I) or nie.search(t) and v<150 or w<1100 or s<1.2 or s>4.2:continue
            e=i.get('extmetadata',{});G=e.get('Assessments',{}).get('value','');j=re.search(r'\b(1[89]\d\d|20\d\d)\b',str(e.get('DateTimeOriginal',{}).get('value','')))
            if j and int(j.group())<2004:continue
            l=bool(LUFT.search(t));x=v+26*l+18*bool(WEIT.search(t))+(14 if stadt and WAHR.search(t) else 0)
            gen=any(len(n)>2 and schl(n) in schl(t) for n in namen);x+=8 if gen else(-22 if l else -6)
            if stadt and re.search(r'stra(ß|ss)e|street|\bweg\b|\bpark\b|garten|siedlung|bezirk|bei ',t,re.I):x-=9
            x+=16 if 'featured' in G else 10 if 'quality' in G else 6 if 'valued' in G else 0
            x+=8 if 1.4<=s<=2.3 else -10 if s>3 else -2 if s<1.35 else 2;x+=min(6,math.log(w/1000)*4)
            ar=re.sub(r'\s+',' ',re.sub(r'<[^>]*>','',e.get('Artist',{}).get('value',''))).strip()[:60]
            ge[p['title']]=dict(t=t,u=i['thumburl'].split('?')[0],p=round(x,1),von=ar,liz=e.get('LicenseShortName',{}).get('value','')[:20])
    def tit(l,v):
        l=[x for x in l if x and '|' not in x]
        if l:werte(hole('https://commons.wikimedia.org/w/api.php',{'action':'query','format':'json','titles':'|'.join('File:'+x for x in l[:40]),**INFO}),v)
    def such(q,v,n=50): werte(hole('https://commons.wikimedia.org/w/api.php',{'action':'query','format':'json','generator':'search','gsrnamespace':6,'gsrlimit':n,'gsrsearch':'filetype:bitmap '+q,**INFO}),v)
    if o['id'] in AUSW:tit([AUSW[o['id']]],200)
    tit(cl(o['id'],'P8592')+cl(o['id'],'P18'),34 if stadt else 30)
    if not stadt:tit([o.get('bild0','')],26)
    kat=(cl(o['id'],'P373') or [''])[0].replace('"','')
    if kat and stadt:
        such('incategory:"'+'|'.join(f'{a} {kat}' for a in('Aerial photographs of','Skylines of','Skyline of','Quality images of'))+'"',14)
        such('incategory:"'+'|'.join([f'{a} {kat}' for a in('Panoramics of','Panoramics in','Panoramas of','Views of','Cityscapes of')]+[kat])+'"',8)
    elif kat:such('incategory:"'+'|'.join([f'{a} {kat}' for a in('Aerial photographs of','Quality images of','Panoramics of','Views of')]+[kat])+'"',12)
    if o['id']:such('haswbstatement:P180='+o['id'],6)
    such(f'intitle:"{namen[0]}" (Luftbild OR Panorama OR aerial OR'+(' Skyline OR Altstadt OR Stadtansicht)' if stadt else ' See OR lake OR view OR Blick)'),4)
    l=sorted(ge.values(),key=lambda x:-x['p'])[:8]
    return l
def eins(i):
    o=orte[i]
    try:o['f']=suche(o)
    except Exception as e:print('FEHLER',o['name'],repr(e)[:200]);o['f']=[]
    for k,f in enumerate(o['f'][:6]):
        r=hole(f['u'].replace('/1280px-','/330px-'))
        if r:open(f'{A}/b/{i:03d}_{k}.jpg','wb').write(r.content)
    return i
with cf.ThreadPoolExecutor(4) as x:
    for n,i in enumerate(x.map(eins,range(len(orte)))):
        if n%50==0:print(n,flush=True)
json.dump(orte,open(A+'/orte.json','w'),ensure_ascii=False,indent=0)
print(len(orte),'ohne Bild:',[o['name'] for o in orte if not o['f']])

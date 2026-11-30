import sys
out=sys.argv[1]
MONO="font-family: 'IBM Plex Mono', monospace"
DISP="font-family: 'Bricolage Grotesque', sans-serif"
def page(title,body,overlay=""):
    return f'''<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<title>{title}</title>
<script src="./support.js"></script>
</head>
<body>
<x-dc>
<helmet>
<link href="https://fonts.googleapis.com/css2?family=Bricolage+Grotesque:opsz,wght@12..96,600;12..96,700&family=IBM+Plex+Mono:wght@400;500&family=IBM+Plex+Sans:wght@400;500;600&display=swap" rel="stylesheet">
<style>
body{{margin:0}}
button{{font:inherit;color:inherit;cursor:pointer}}
</style>
</helmet>
<div style="position: relative; width: 390px; height: 844px; box-sizing: border-box; padding: 24px 16px 16px; display: flex; flex-direction: column; gap: 12px; background: #111815; color: #e7eee9; font-family: 'IBM Plex Sans', system-ui, sans-serif; font-size: 14px; line-height: 1.3">
{body}{overlay}
</div>
</x-dc>
<script type="text/x-dc" data-dc-script data-props='{{"$preview":{{"width":390,"height":844}}}}'>
class Component extends DCLogic {{
renderVals() {{
return {{}};
}}
}}
</script>
</body>
</html>
'''
TOP=f'''<section aria-label="Day, time and weather" style="flex: none; display: flex; justify-content: space-between; align-items: flex-end; gap: 12px; padding: 4px 4px 6px">
<div style="display: flex; flex-direction: column; gap: 2px">
<span style="{DISP}; font-size: 24px; font-weight: 700; color: #f0b84a">Sunday</span>
<span style="font-size: 15px; color: #96a59d">15 November</span>
<span style="{DISP}; font-size: 92px; font-weight: 700; line-height: 0.95; letter-spacing: -0.02em; font-variant-numeric: tabular-nums">13:12</span>
</div>
<div style="display: flex; flex-direction: column; align-items: flex-end; gap: 2px; padding-bottom: 8px">
<svg role="img" aria-label="Partly cloudy" width="52" height="52" viewBox="0 0 24 24" fill="none" stroke="#f0b84a" stroke-width="1.700" stroke-linecap="round" stroke-linejoin="round"><circle cx="8" cy="8" r="3"></circle><path d="M8 2v1.500M2 8h1.500M3.800 3.800l1 1M12.200 3.800l-1 1"></path><path stroke="#e7eee9" d="M9 20h8.500a3.500 3.500 0 0 0 .400-6.980A5 5 0 0 0 8.300 14.300 3 3 0 0 0 9 20z"></path></svg>
<span style="{DISP}; font-size: 48px; font-weight: 700; line-height: 1">24°</span>
<span style="font-size: 14px">Partly cloudy</span>
<span style="{MONO}; font-size: 12px; color: #96a59d">18° to 27°, Porto Alegre</span>
</div>
</section>'''
LOG=f'''<section aria-label="Daily log" style="flex: none; display: grid; grid-template-columns: 1.150fr 1fr 1.150fr; gap: 8px; height: 76px">
<button aria-label="Water, 750 of 1000 ml. Add water" style="display: flex; flex-direction: column; justify-content: space-between; align-items: stretch; text-align: left; padding: 9px 10px; border-radius: 14px; border: 1px solid #2c3933; background: #19221e">
<span style="display: flex; justify-content: space-between; align-items: center; font-size: 12px; color: #96a59d">Water<svg aria-hidden="true" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="#5cc3cf" stroke-width="2.500" stroke-linecap="round"><path d="M12 5v14M5 12h14"></path></svg></span>
<span style="{DISP}; font-size: 20px; font-weight: 700; line-height: 1">750<span style="font-family: 'IBM Plex Sans', sans-serif; font-size: 11px; font-weight: 400; color: #96a59d"> / 1000 ml</span></span>
<span aria-hidden="true" style="display: block; height: 5px; border-radius: 99px; background: #2c3933; overflow: hidden"><span style="display: block; width: 75%; height: 100%; border-radius: 99px; background: #5cc3cf"></span></span>
</button>
<button aria-pressed="true" style="display: flex; flex-direction: column; justify-content: space-between; align-items: flex-start; text-align: left; padding: 9px 10px; border-radius: 14px; border: 1.500px solid #6cc48d; background: #1b3326">
<span style="font-size: 12px; color: #e7eee9">Sunscreen</span>
<span style="display: flex; align-items: center; gap: 5px; font-size: 13px; font-weight: 600; color: #6cc48d"><svg aria-hidden="true" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="#6cc48d" stroke-width="2.500" stroke-linecap="round" stroke-linejoin="round"><path d="M5 12l5 5L20 7"></path></svg>08:10</span>
</button>
<div style="display: flex; flex-direction: column; border-radius: 14px; border: 1px solid #2c3933; background: #19221e; overflow: hidden">
<span style="font-size: 12px; color: #96a59d; padding: 7px 10px 5px">Skin cream</span>
<div style="display: flex; gap: 4px; flex: 1; padding: 0 4px 4px">
<button aria-pressed="true" aria-label="Skin cream, morning, done" style="flex: 1; min-height: 44px; border-radius: 10px; border: 1.500px solid #6cc48d; background: #1b3326; color: #6cc48d; font-weight: 600; font-size: 13px; padding: 0">AM</button>
<button aria-pressed="false" aria-label="Skin cream, night, not done" style="flex: 1; min-height: 44px; border-radius: 10px; border: 1.500px solid #96a59d; background: transparent; color: #e7eee9; font-weight: 500; font-size: 13px; padding: 0">PM</button>
</div>
</div>
</section>'''
def row(t,name,sub,first=False):
    return f'''<div style="display: flex; gap: 10px; align-items: center; padding: 5px 10px;{'' if first else ' border-top: 1px solid #2c3933;'}">
<span style="{MONO}; font-size: 13px; width: 44px">{t}</span>
<span style="flex: 1; font-weight: 500; font-size: 14px">{name}</span>
<span style="font-size: 12px; color: #96a59d">{sub}</span>
</div>'''
AGENDA=f'''<section aria-label="Agenda" style="flex: none; display: flex; flex-direction: column; gap: 6px; background: #19221e; border: 1px solid #2c3933; border-radius: 16px; padding: 10px">
<div style="display: flex; justify-content: space-between; align-items: baseline; padding: 0 2px">
<h2 style="margin: 0; font-size: 12px; font-weight: 500; color: #96a59d">Now and next 2 hours</h2>
<span style="{MONO}; font-size: 11px; color: #96a59d">13:12 to 15:12</span>
</div>
<div style="display: flex; gap: 10px; align-items: center; padding: 8px 10px; border-radius: 12px; background: #3a2f17; border: 1.500px solid #f0b84a">
<span style="{MONO}; font-size: 11px; font-weight: 500; letter-spacing: 0.08em; color: #f0b84a; width: 44px">NOW</span>
<span style="flex: 1; font-weight: 600; font-size: 15px">Lunch</span>
<span style="font-size: 12px">until 14:00, 48 min left</span>
</div>
{row("14:30","Walk the dog","in 1 h 18 min",True)}
{row("15:00","Weekly review","in 1 h 48 min")}
</section>'''
def letters(sel=None,ls="ABCDEFGHIJKLMNOPQRSTUVWXYZ"):
    o='<div aria-label="Apps by letter" style="display: flex; gap: 5px; overflow-x: auto; scrollbar-width: none; flex: none">\n'
    for c in ls:
        if c==sel: o+=f'<button aria-pressed="true" aria-label="{c}, selected. Tap again to go back to folders" style="flex: none; width: 34px; height: 44px; border-radius: 11px; border: 1.500px solid #f0b84a; background: #f0b84a; color: #111815; {MONO}; font-size: 15px; font-weight: 500; padding: 0">{c}</button>\n'
        else: o+=f'<button aria-pressed="false" style="flex: none; width: 34px; height: 44px; border-radius: 11px; border: 1px solid #2c3933; background: #19221e; color: #e7eee9; {MONO}; font-size: 15px; padding: 0">{c}</button>\n'
    return o+'</div>'
P=['#f0b84a','#96a59d','#5d6b64','#e7eee9','#6cc48d','#5cc3cf']
def folder(name,n,k):
    cells=''.join(f'<span style="border-radius: 5px; background: {P[(k+i)%6]}"></span>' if i<n else '<span></span>' for i in range(4))
    return f'''<button aria-label="Folder {name}, {n} apps" style="display: flex; flex-direction: column; align-items: center; gap: 3px; padding: 0; border: 0; background: transparent">
<span aria-hidden="true" style="display: grid; grid-template-columns: 1fr 1fr; gap: 5px; width: 58px; height: 58px; box-sizing: border-box; padding: 8px; border-radius: 17px; background: #19221e; border: 1px solid #2c3933">{cells}</span>
<span style="font-size: 12px">{name}</span>
</button>'''
QUEST=f'''<button aria-label="Side Quests, open the quest log" style="display: flex; flex-direction: column; align-items: center; gap: 3px; padding: 0; border: 0; background: transparent">
<span aria-hidden="true" style="display: grid; place-items: center; width: 58px; height: 58px; box-sizing: border-box; border-radius: 17px; background: #3a2f17; border: 1.500px solid #f0b84a"><svg width="26" height="26" viewBox="0 0 24 24" fill="none" stroke="#f0b84a" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 21s7-6.200 7-11.500A7 7 0 0 0 5 9.500C5 14.800 12 21 12 21z"></path><path d="M12 6.500v4"></path><path d="M12 13.200v.100"></path></svg></span>
<span style="font-size: 12px; color: #f0b84a">Quests</span>
</button>'''
F=[("Work",4),("Talk",4),("Money",3),("Media",4),("Go",3),("Photos",2),("Tools",4),("Health",2),("Shop",3),("Games",2),("Home",3)]
def apps(inner,lb):
    return f'''<section aria-label="Apps" style="flex: 1 1 0; min-height: 0; display: flex; flex-direction: column; gap: 10px">
{lb}
<div style="display: grid; grid-template-columns: repeat(4, 1fr); gap: 8px; flex: 1; align-content: space-between">
{inner}
</div>
</section>'''
folders='\n'.join(folder(n,c,i) for i,(n,c) in enumerate(F))+'\n'+QUEST
def app(n,c):
    return f'''<button aria-label="Open {n}" style="display: flex; flex-direction: column; align-items: center; gap: 3px; padding: 0; border: 0; background: transparent">
<span aria-hidden="true" style="display: grid; place-items: center; width: 58px; height: 58px; box-sizing: border-box; border-radius: 17px; background: #19221e; border: 1px solid #2c3933"><span style="width: 28px; height: 28px; border-radius: 8px; background: {c}"></span></span>
<span style="font-size: 12px">{n}</span>
</button>'''
mapps='\n'.join(app(n,P[i%6]) for i,n in enumerate(['Maps','Messages','Meet','Mobills','Music']))+'\n<span style="grid-column: 1 / -1; align-self: end; font-size: 12px; color: #96a59d">5 apps start with M. Tap M again to go back to folders.</span>'
def opt(name,ml,icon):
    return f'''<button style="display: flex; flex-direction: column; align-items: flex-start; gap: 6px; padding: 14px; min-height: 92px; border-radius: 16px; border: 1px solid #2c3933; background: #111815; color: #e7eee9; text-align: left">
<svg aria-hidden="true" width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="#5cc3cf" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">{icon}</svg>
<span style="font-weight: 600; font-size: 16px">{name}</span>
<span style="{MONO}; font-size: 13px; color: #96a59d">{ml}</span>
</button>'''
SHEET=f'''
<div style="position: absolute; inset: 0; background: rgba(8, 12, 10, 0.72); display: flex; flex-direction: column; justify-content: flex-end">
<div role="dialog" aria-label="Add water" style="background: #19221e; border-top: 1px solid #2c3933; border-radius: 24px 24px 0 0; padding: 20px 16px 24px; display: flex; flex-direction: column; gap: 14px">
<div style="display: flex; justify-content: space-between; align-items: baseline">
<h2 style="margin: 0; {DISP}; font-size: 22px; font-weight: 700">Add water</h2>
<span style="{MONO}; font-size: 12px; color: #96a59d">750 of 1000 ml today</span>
</div>
<div style="display: grid; grid-template-columns: 1fr 1fr; gap: 10px">
{opt("Glass","250 ml",'<path d="M6 3h12l-1.500 18h-9L6 3z"></path><path d="M6.700 10h10.600"></path>')}
{opt("Can","350 ml",'<rect x="7" y="4" width="10" height="17" rx="2"></rect><path d="M9 4l1-2h4l1 2"></path>')}
{opt("Bottle","500 ml",'<path d="M10 2h4v4l2 3v11a2 2 0 0 1-2 2h-4a2 2 0 0 1-2-2V9l2-3V2z"></path><path d="M8 13h8"></path>')}
<div style="display: flex; flex-direction: column; gap: 6px; padding: 14px; min-height: 92px; box-sizing: border-box; border-radius: 16px; border: 1px solid #2c3933; background: #111815">
<label for="custom-ml" style="font-weight: 600; font-size: 16px">Custom</label>
<div style="display: flex; gap: 8px; align-items: center">
<input id="custom-ml" type="number" inputmode="numeric" placeholder="ml" style="width: 100%; min-width: 0; height: 44px; box-sizing: border-box; border-radius: 10px; border: 1px solid #96a59d; background: #19221e; color: #e7eee9; font: inherit; padding: 0 10px">
<button style="flex: none; height: 44px; padding: 0 12px; border-radius: 10px; border: 1.500px solid #5cc3cf; background: #17343a; color: #5cc3cf; font-weight: 600">Add</button>
</div>
</div>
</div>
<button style="height: 48px; border-radius: 14px; border: 1px solid #96a59d; background: transparent; color: #e7eee9; font-weight: 500; font-size: 15px">Cancel</button>
</div>
</div>'''
base='\n'.join([TOP,LOG,AGENDA])
home=base+'\n'+apps(folders,letters())
files={'Main':page('Home screen',home),'WaterPopup':page('Add water popup',home,SHEET),'LetterM':page('Letter selected',base+'\n'+apps(mapps,letters('M','HIJKLMNOPQRSTUVWXYZ')))}
for k,h in files.items():
    h=h.replace('.500px','.5px')
    assert chr(8212) not in h
    for t in ['div','button','span','section','svg']: assert h.count('<'+t+' ')+h.count('<'+t+'>')==h.count('</'+t+'>'),(k,t)
    open(f'{out}/{k}.dc.html','w').write(h); print(k,len(h))

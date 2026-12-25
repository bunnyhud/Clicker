#!/usr/bin/env python3
"""Generate original offline-only audio and wallpaper assets for the app."""
from pathlib import Path
import json, random, wave
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
ROOT=Path("app/src/main/assets"); AUDIO=ROOT/"audio"; WALL=ROOT/"wallpapers"
AUDIO.mkdir(parents=True,exist_ok=True); WALL.mkdir(parents=True,exist_ok=True)
RATE=22050; SECONDS=180; CHUNK=5
TRACKS=[("rain_window","rain"),("ocean_evening","ocean"),("forest_morning","forest"),("soft_fire","fire"),("night_crickets","crickets"),("river_stones","river"),("wind_pines","wind"),("cafe_murmur","cafe"),("pink_focus","pink"),("deep_focus","deep"),("summer_meadow","meadow"),("distant_thunder","thunder"),("arctic_wind","arctic"),("space_drift","space")]
rng=np.random.default_rng(20261225)
for track,kind in TRACKS:
 path=AUDIO/(track+".wav")
 with wave.open(str(path),"wb") as out:
  out.setnchannels(1);out.setsampwidth(2);out.setframerate(RATE)
  for start in range(0,SECONDS,CHUNK):
   count=min(CHUNK,SECONDS-start);t=np.arange(start*RATE,(start+count)*RATE,dtype=np.float32)/RATE
   n=len(t);noise=rng.standard_normal(n).astype(np.float32);slow=np.sin(2*np.pi*t/19.0).astype(np.float32)
   if kind in ("rain","thunder","arctic","pink"):
    soft=np.convolve(noise,np.ones(45,dtype=np.float32)/45,mode="same");y=(noise*.20+soft*.48)*(.72+.18*np.sin(2*np.pi*t/7))
    if kind=="thunder":y+=.16*np.sin(2*np.pi*(36+8*slow)*t)*np.exp(-((t%37)-12)**2/55)
    if kind=="arctic":y+=.10*np.sin(2*np.pi*73*t+slow)
    if kind=="pink":y=soft*1.25
   elif kind in ("ocean","river","wind","forest","meadow"):
    soft=np.convolve(noise,np.ones(180,dtype=np.float32)/180,mode="same");y=soft*1.7*(.35+.55*(.5+.5*np.sin(2*np.pi*t/(13 if kind=="ocean" else 8))))
    if kind=="river":y+=noise*.07
    if kind in ("forest","meadow"):
     for base in (1.3,2.1,3.7):
      pulse=np.maximum(0,np.sin(2*np.pi*t/(base*7)+start/base))**18;y+=pulse*.16*np.sin(2*np.pi*(1700+base*120)*t)
    if kind=="wind":y+=.09*np.sin(2*np.pi*92*t+slow)
   elif kind=="fire":
    pops=(rng.random(n)<.0015).astype(np.float32);y=noise*.055+np.convolve(noise,np.ones(24,dtype=np.float32)/24,mode="same")*.42
    y+=np.convolve(pops,np.ones(220,dtype=np.float32),mode="same")*.12
   elif kind=="crickets":
    y=noise*.025
    for f,phase in ((3100,0),(3550,1.2),(4200,2.3)):
     pulse=np.maximum(0,np.sin(2*np.pi*t/(.82+phase*.025)+phase))**18;y+=pulse*.12*np.sin(2*np.pi*f*t)
   elif kind=="cafe":y=np.convolve(noise,np.ones(95,dtype=np.float32)/95,mode="same")*.9+noise*.025+.04*np.sin(2*np.pi*185*t)+.025*np.sin(2*np.pi*247*t)
   elif kind=="deep":y=.18*np.sin(2*np.pi*55*t)+.12*np.sin(2*np.pi*82.4*t+slow)+np.convolve(noise,np.ones(320,dtype=np.float32)/320,mode="same")*.8
   else:y=.12*np.sin(2*np.pi*(110+4*np.sin(t/11))*t)+.10*np.sin(2*np.pi*164.8*t+slow)+noise*.035
   fade=np.minimum(1,np.minimum((t%SECONDS)/3,(SECONDS-(t%SECONDS))/3));y=np.tanh(y*1.8)*fade*.72
   out.writeframes((np.clip(y,-1,1)*32767).astype("<i2").tobytes())
 print("audio",track,path.stat().st_size)
palettes={"aurora":((5,18,48),(17,104,126),(111,64,158)),"ocean":((4,36,67),(13,126,150),(112,207,198)),"sunrise":((36,40,89),(236,121,99),(255,202,135)),"forest":((8,44,43),(30,115,91),(154,174,107)),"violet":((30,18,66),(112,62,143),(225,135,174)),"desert":((78,43,35),(188,111,70),(242,197,126)),"mountain":((17,38,70),(76,120,151),(192,205,202)),"night":((5,12,35),(35,50,98),(116,91,157)),"pastel":((115,163,197),(198,166,194),(244,208,184)),"emerald":((4,55,52),(19,124,104),(133,190,133)),"cosmos":((9,10,37),(65,42,120),(183,91,151)),"dawn":((48,73,112),(135,164,188),(246,197,151))}
W,H=720,1280
for idx,(name,colors) in enumerate(palettes.items()):
 top,mid,bot=colors;im=Image.new("RGB",(W,H));px=im.load()
 for y in range(H):
  p=y/(H-1);q=p/.58 if p<.58 else (p-.58)/.42;a,b=(top,mid) if p<.58 else (mid,bot);c=tuple(int(a[k]*(1-q)+b[k]*q) for k in range(3))
  for x in range(W):px[x,y]=c
 layer=Image.new("RGBA",(W,H),(0,0,0,0));d=ImageDraw.Draw(layer);random.seed(1200+idx)
 for j in range(8):
  x=random.randint(-180,W+100);y=random.randint(100,H+300);r=random.randint(100,330);d.ellipse((x-r,y-r,x+r,y+r),fill=(*colors[j%3],random.randint(16,45)))
 layer=layer.filter(ImageFilter.GaussianBlur(65));im=Image.alpha_composite(im.convert("RGBA"),layer);d=ImageDraw.Draw(im,"RGBA")
 for j in range(45):
  x=random.randrange(W);y=random.randrange(H);r=random.choice((1,2,3));d.ellipse((x-r,y-r,x+r,y+r),fill=(255,255,255,random.randint(30,145)))
 if name in ("mountain","desert","forest"):
  d.polygon([(0,850),(180,510),(340,830),(500,470),(720,850),(720,1280),(0,1280)],fill=(*bot,90))
  d.polygon([(0,1010),(220,740),(430,1040),(610,720),(720,900),(720,1280),(0,1280)],fill=(*mid,105))
 im.convert("RGB").save(WALL/(name+".jpg"),"JPEG",quality=91,optimize=True)
plans=[{"title":"Чтение","description":"10 минут спокойного чтения","days":7,"category":"Внимание"},{"title":"Вода и паузы","description":"Делать короткие перерывы","days":7,"category":"Забота"},{"title":"Порядок вокруг","description":"Разобрать одну небольшую зону","days":7,"category":"Дом"},{"title":"Дневник мыслей","description":"Записать одну мысль за день","days":7,"category":"Рефлексия"},{"title":"Язык каждый день","description":"Повторять новые слова","days":14,"category":"Обучение"},{"title":"Рисование","description":"Сделать небольшой набросок","days":14,"category":"Творчество"},{"title":"Прогулка","description":"Побыть на свежем воздухе","days":14,"category":"Отдых"},{"title":"Цифровой порядок","description":"Разобрать файлы и уведомления","days":14,"category":"Организация"},{"title":"Утреннее планирование","description":"Записать три важных дела","days":14,"category":"Планирование"},{"title":"Новый навык","description":"Практиковаться понемногу","days":30,"category":"Обучение"},{"title":"Музыкальная практика","description":"Время любимому инструменту","days":30,"category":"Творчество"},{"title":"Осознанный отдых","description":"Выделить время без спешки","days":30,"category":"Отдых"},{"title":"Благодарность","description":"Записать хорошее событие дня","days":30,"category":"Рефлексия"},{"title":"Творческий проект","description":"Двигать личный проект шаг за шагом","days":30,"category":"Творчество"},{"title":"Повторение знаний","description":"Коротко повторять изученное","days":30,"category":"Обучение"},{"title":"Планирование недели","description":"Подвести итоги и наметить следующий шаг","days":30,"category":"Планирование"}]
(ROOT/"habit_plans.json").write_text(json.dumps(plans,ensure_ascii=False,indent=2),encoding="utf-8")

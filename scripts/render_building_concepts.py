"""Rebuild the two Soulfire material plates with Pillow and NumPy."""
import io
import json

import zipfile
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / 'docs/building_concepts'
TEX = OUT / 'textures'
JAR = ROOT / 'build/moddev/artifacts/neoforge-21.1.250-client-extra-aka-minecraft-resources.jar'
BR, FACE, CAP, GL, PANE, LAMP, GR, BAS, END = (
    'soul_bricks', 'chiseled_soul_bricks', 'chiseled_soul_bricks_top',
    'soul_glass', 'soul_glass_pane_top', 'soulfire_lamp', 'soul_grate',
    'soul_veined_basalt_side', 'soul_veined_basalt_top')
A = {}
NN = Image.Resampling.NEAREST
FLAME = ['#0e5a78', '#18a8c8', '#56f0ff', '#e8ffff']


def vanilla():
    with zipfile.ZipFile(JAR) as jar:
        for key in ('soul_soil', 'soul_sand', 'basalt_side', 'basalt_top',
                    'bone_block_side', 'bone_block_top', 'soul_lantern', 'soul_fire_0'):
            folder = 'item' if key == 'soul_lantern' else 'block'
            raw = jar.read(f'assets/minecraft/textures/{folder}/{key}.png')
            img = Image.open(io.BytesIO(raw)).convert('RGBA')
            A[key] = img.crop((0, 0, 16, 16))


def gray_basalt(key):
    value = np.asarray(A[key].convert('L'),dtype=float)
    rgb = np.stack((value*.98,value*1.01,value*1.04),axis=-1)
    return Image.fromarray(np.clip(rgb,0,255).astype('uint8')).convert('RGBA')


def textures():
    # Quantize the valley's irregular sediment clusters into a fired clay ramp.
    grain = np.asarray(A['soul_soil'].convert('L'))
    tone = np.digitize(grain, np.quantile(grain, [.16, .46, .76]))
    ramp = np.array([[66,54,49],[76,63,56],[84,71,63],[92,79,69]])
    stone = Image.fromarray(ramp[tone].astype('uint8')).convert('RGBA')
    brick = stone.copy()
    d = ImageDraw.Draw(brick)
    for y, joints in [(0,(2,11)), (5,(6,14)), (11,(1,9))]:
        h = {0:5,5:6,11:5}[y]
        d.line((0,y,15,y),fill='#333a39')
        for j in joints:
            d.line((j,y+1,j,y+h-1),fill='#393733')
            for k in range(1,5):
                d.point(((j+k)%16,y+1), fill='#726157' if k<4 else '#60534a')
            d.point(((j+1)%16,y+2),fill='#695a50')
    A[BR] = brick
    cap = stone.copy()
    d = ImageDraw.Draw(cap)
    for inset, color in [(0,'#393735'),(1,'#76665a'),(2,'#45403a')]:
        d.rectangle((inset,inset,15-inset,15-inset),outline=color)
    A[CAP] = cap
    # Individually stepped brows, hollow eyes and a tapering open jaw.
    face = cap.copy()
    glyph = [
        '   hhhhh    ','  hsssssht  ',' hsshhhssht ',' hhdsssdhht ',
        ' hxxdsdxxdt ',' hdxdhdxdst ','  hshdhssdt ','  hhdxxdhdt ',
        '   hxxxxdt  ','   hdxxdht  ','    hddht   ','     hht    ']
    colors = dict(h='#887467',s='#67574c',t='#454039',d='#3c3834',x='#292b2b')
    for y,row in enumerate(glyph,2):
        for x,c in enumerate(row,2):
            if c in colors: face.putpixel((x,y),tuple(bytes.fromhex(colors[c][1:]))+(255,))
    ImageDraw.Draw(face).point([(4,6),(10,6),(7,11)],fill='#405855')
    A[FACE] = face
    glass = Image.new('RGBA',(16,16),(55,103,110,55))
    d = ImageDraw.Draw(glass)
    d.rectangle((0,0,15,15),outline=(42,71,74,138))
    for x,y in [(0,0),(14,0),(0,14),(14,14)]:
        d.rectangle((x,y,x+1,y+1),fill=(54,70,71,215))
        d.point((x,y),fill=(122,152,148,226))
    for x,y,w in [(2,5,2),(4,4,3),(7,3,1),(9,11,3),(12,10,2)]:
        d.line((x,y,x+w-1,y),fill=(149,211,214,89))
    for x,y,w in [(2,10,4),(5,9,4),(8,8,3)]:
        d.line((x,y,x+w-1,y),fill=(103,151,155,65))
    A[GL] = glass
    pane = Image.new('RGBA',(16,16))
    for y in (7,8):
        ImageDraw.Draw(pane).line((0,y,15,y),fill=('#516768','#93aca8')[y-7])
    A[PANE] = pane
    grate = Image.new('RGBA',(16,16),'#434848')
    d = ImageDraw.Draw(grate)
    for x in (0,8):
        for y in (0,8):
            d.rectangle((x,y,x+7,y+7),outline='#353a3a')
            d.line((x+1,y+1,x+6,y+1),fill='#6b706c')
            d.line((x+1,y+2,x+1,y+6),fill='#566463')
            d.rectangle((x+2,y+2,x+7,y+7),fill=(0,0,0,0))
            d.line((x+2,y+7,x+6,y+7),fill='#42747a')
            d.point((x+7,y+7),fill='#708886')
    A[GR] = grate
    lamp = []
    veins = []
    path = [7,7,6,6,6,7,7,7,8,8,8,7,7,6,6,7]
    for frame in range(4):
        img = Image.new('RGBA',(16,16),'#333c3e')
        d = ImageDraw.Draw(img)
        for i,col in [(1,'#717a76'),(2,'#283d43'),(3,'#276b7b')]:
            d.rectangle((i,i,15-i,15-i),outline=col)
        for x in range(4,12):
            crest = [9,7,5,8,7,4,6,8][(x-4+frame)%8]
            for y in range(4,12):
                idx = min(3, max(0,(y-crest+2)//2))
                if y==11 and x in (4,5,10,11): idx=1
                d.point((x,y),fill=FLAME[idx])
        for x,y in [(1,1),(13,1),(1,13),(13,13)]:
            d.rectangle((x,y,x+1,y+1),fill='#4b5556')
            d.point((x,y),fill='#949d94')
        d.point((8,8-frame%3),fill=FLAME[2+frame%2])
        lamp.append(img)
        img = gray_basalt('basalt_side')
        d = ImageDraw.Draw(img)
        for y,x in enumerate(path):
            level = (y+4*frame)%16
            d.point((x,y),fill=FLAME[2 if level==8 else 1 if 6<=level<=10 else 0])
            if y in (4,5,6,12): d.point((x+1,y),fill='#354f55')
        d.line([(11,0),(11,3),(10,4),(10,6)],fill='#35565e')
        veins.append(img)
    for key,frames,ticks in [(LAMP,lamp,6),(BAS,veins,9)]:
        strip = Image.new('RGBA',(16,64))
        for i,img in enumerate(frames): strip.paste(img,(0,16*i))
        strip.save(TEX/f'{key}.png')
        (TEX/f'{key}.png.mcmeta').write_text(json.dumps({'animation':{'frametime':ticks}},indent=2)+'\n')
        A[key] = frames[0]
    top = gray_basalt('basalt_top')
    d = ImageDraw.Draw(top)
    d.line([(7,0),(7,3),(6,4),(6,6),(8,7),(9,7)],fill=FLAME[0])
    d.line([(7,15),(7,12),(9,11),(9,9)],fill=FLAME[0])
    d.point([(6,5),(8,11)],fill='#459aa8')
    A[END] = top
    for key in (BR,FACE,CAP,GL,PANE,GR,END): A[key].save(TEX/f'{key}.png')


# Orthographic textured cuboids. Each visible quad has its own depth and UV
# coordinates. Translucent faces composite back to front over the depth buffer.
class Scene:
    def __init__(self):
        self.faces = []
        self.lights = []

    def quad(self,p,u,v,key,shade,uv=(1,1),offset=(0,0)):
        self.faces.append((np.array(p,float),np.array(u,float),np.array(v,float),key,shade,uv,offset))

    def box(self,x,y,z,key,w=1,h=1,l=1,top=None):
        top = top or {FACE:CAP,BAS:END,'bone_block_side':'bone_block_top'}.get(key,key)
        self.quad((x,y+h,z),(w,0,0),(0,0,l),top,1.08,(w,l),(x,z))
        self.quad((x,y+h,z+l),(w,0,0),(0,-h,0),key,.89,(w,h),(x,-y-h))
        self.quad((x+w,y+h,z+l),(0,0,-l),(0,-h,0),key,.70,(l,h),(-z-l,-y-h))
        if key==LAMP: self.lights.append((x+w/2,y+h/2,z+l/2))
        if key==GL:
            self.quad((x,y+h,z),(w,0,0),(0,-h,0),key,.82,(w,h))
            self.quad((x,y+h,z+l),(0,0,-l),(0,-h,0),key,.74,(l,h))

    def fire(self,x,y,z,h=1):
        self.quad((x,y+h,z+.5),(1,0,0),(0,-h,0),'soul_fire_0',1)
        self.quad((x+.5,y+h,z+1),(0,0,-1),(0,-h,0),'soul_fire_0',1)
        self.lights.append((x+.5,y+.32,z+.5))

    def render(self,W,H):
        proj = np.array([[.866,0,-.866],[.5,-1,.5]])
        points = np.array([proj@q for p,u,v,*_ in self.faces for q in (p,p+u,p+v,p+u+v)])
        lo,hi = points.min(0),points.max(0)
        scale = min((W-12)/(hi[0]-lo[0]),(H-12)/(hi[1]-lo[1]))
        origin = (np.array([W,H])-scale*(lo+hi))/2
        img = np.zeros((H,W,4),np.uint8)
        depth = np.full((H,W),-np.inf)
        lights = np.array(self.lights)
        def order(face):
            p,u,v,key,*_ = face
            return key==GL,(p+(u+v)/2).sum()
        for p,u,v,key,shade,uv,offset in sorted(self.faces,key=order):
            start = origin+scale*(proj@p)
            axes = scale*(proj@np.stack([u,v],axis=1))
            corners = [start+axes@a for a in [(0,0),(0,1),(1,0),(1,1)]]
            x0,y0 = np.floor(np.min(corners,0)).astype(int)
            x1,y1 = np.ceil(np.max(corners,0)).astype(int)
            yy,xx = np.mgrid[y0:y1,x0:x1]
            a,b = np.linalg.inv(axes)@np.array([xx.ravel()+.5-start[0],yy.ravel()+.5-start[1]])
            mask = (a>=0)&(a<1)&(b>=0)&(b<1)
            a,b = a[mask],b[mask]
            X,Y = xx.ravel()[mask],yy.ravel()[mask]
            pos = p+a[:,None]*u+b[:,None]*v
            tex = np.asarray(A[key])
            col = tex[np.floor((b*uv[1]+offset[1])*16).astype(int)%16,
                      np.floor((a*uv[0]+offset[0])*16).astype(int)%16].copy()
            Z = pos@np.array([1.,1.,1.])
            visible = (Z>=depth[Y,X]-1e-7)&(col[:,3]>0)
            X,Y,Z,pos,col = [a[visible] for a in (X,Y,Z,pos,col)]
            rgb = col[:,:3].astype(float)
            if key not in (LAMP,'soul_fire_0'):
                power = np.zeros(len(pos))
                for light in lights:
                    power += 1/(1+2*((pos-light)**2).sum(1))**1.65
                rgb = rgb*shade+np.minimum(power,1.6)[:,None]*[4,56,65]
            col[:,:3]=np.clip(rgb,0,255)
            if key==GL:
                dst = img[Y,X].astype(float)/255
                alpha = col[:,3:4]/255
                final = alpha+dst[:,3:4]*(1-alpha)
                col[:,:3]=(col[:,:3]*alpha+dst[:,:3]*255*dst[:,3:4]*(1-alpha))/final
                col[:,3]=(final[:,0]*255).round()
            else: depth[Y,X]=Z
            img[Y,X]=col
        return Image.fromarray(img)


def vignette():
    s = Scene()
    # Cutaway foundation, chipped at the perimeter, with a recessed fire bed.
    for x in range(13):
        for z in range(13):
            if (x,z) in {(0,0),(12,0),(0,12),(12,12),(1,12),(12,1)}: continue
            height = .65 if (x+z)%5==1 and (x in (0,12) or z in (0,12)) else 1
            s.box(x,0,z,'soul_soil',h=height)
            if 2<=x<=10 and 1<=z<=10 and x!=6: s.box(x,1,z,BR)
    for z in range(1,11):
        s.fire(6,1,z,.86)
        s.box(6,1.91,z,GR,h=.09)
    for x in (2,3,4,5,7,8,9,10):
        s.box(x,1,11,BR,h=.5)
    # Two aisles with a broken right-hand colonnade leave the trench visible.
    for x,z,height in [(2,2,4),(2,6,4),(2,9,4),(9,2,4),(9,6,3)]:
        s.box(x-.15,2,z-.15,BR,1.3,.32,1.3)
        s.box(x,2.32,z,FACE)
        s.box(x+.09,3.32,z+.09,BAS,.82,height,.82)
        s.box(x-.12,3.32+height,z-.12,CAP,1.24,.4,1.24)
    s.box(2,7.72,2,BR,1,.55,8)
    s.box(2,7.72,2,BR,8,.55,1)
    s.box(2,8.27,2,CAP,8,.22,1.08)
    for x in (3,5,7):
        s.box(x,6.72,2,BR,1,.98,.8)
        s.box(x+.12,6.66,2.8,LAMP,.76,.76,.25)
    s.box(2.42,2.1,3,GL,.16,4.75,6)
    for z in (3,6,9): s.box(2.38,2,z,BAS,.24,4.98,.12)
    for x,z in [(3,10),(9,9)]:
        s.box(x,2,z,FACE)
        s.box(x,3,z,BR,h=.38)
        s.fire(x,3.38,z)
    s.box(9,2,7,BR,.5,.65,2)
    for z in (3,5,7):
        s.box(.2,1,z,'bone_block_side',.55,1.5,.52)
        s.box(.2,2.5,z,'bone_block_side',1.18,.45,.52)
    return s


def detail(i):
    s=Scene()
    if i==0:
        s.box(0,0,0,BR,3,.5,2)
        s.box(0,.5,0,BR,3,1,1)
        s.box(0,.5,1,FACE)
        s.box(0,1.5,1,BR,h=.32)
        s.fire(0,1.82,1)
    elif i==1:
        s.box(0,0,0,'soul_soil',3,.32,2)
        for x in range(3):
            s.fire(x,.32,1,.88)
            s.box(x,1.24,1,GR,h=.12)
        s.box(0,.32,0,BR,2,1,1)
        s.box(2,.32,0,LAMP)
    else:
        s.box(0,0,0,BR,3,.32,2)
        s.box(0,.32,0,BAS,h=2)
        s.box(2,.32,0,BAS,h=2)
        s.fire(1,.32,0,1.5)
        s.box(0,.32,1.65,GL,3,2,.12)
    return s


BG='#101b20'
CARD='#1b292d'
WHITE='#f2ead9'
MUTED='#abc1bd'
GOLD='#c7a983'
AQUA='#78d8dc'
CJK='/usr/share/fonts/truetype/wqy/wqy-zenhei.ttc'
ROMAN='/usr/share/fonts/truetype/dejavu/DejaVuSerif.ttf'
MONO='/usr/share/fonts/truetype/dejavu/DejaVuSansMono.ttf'


def label(im,x,y,text,size,color=WHITE,font=CJK):
    f=ImageFont.truetype(font,size)
    d=ImageDraw.Draw(im)
    bounds=d.textbbox((x,y),text,font=f,anchor='lt')
    assert bounds[0]>=0 and bounds[2]<=im.width and bounds[3]<=im.height,(text,bounds)
    d.text((x,y),text,font=f,fill=color,anchor='lt')


def paste(im,layer,x,y):
    im.paste(layer,(x,y),layer)


def sample(im,key,x,y,size,repeat=1):
    raw=A[key] if isinstance(key,str) else key
    tile=Image.new('RGBA',(16*repeat,16*repeat))
    for i in range(repeat):
        for j in range(repeat): tile.paste(raw,(16*i,16*j))
    if raw.getextrema()[3][0]<255:
        yy,xx=np.indices((size,size))
        gray=np.where((xx//10+yy//10)%2,66,48).astype('uint8')
        im.paste(Image.fromarray(gray).convert('RGB'),(x,y))
    paste(im,tile.resize((size,size),NN),x,y)


def header(im,num,en,cn):
    label(im,66,43,'SOULFIRE   /   MATERIAL STUDIES',24,AQUA,MONO)
    label(im,65,95,cn,64)
    label(im,68,180,en,30,GOLD,ROMAN)
    label(im,2090,55,f'PLATE   {num} / 02',22,MUTED,MONO)
    ImageDraw.Draw(im).line((66,235,2334,235),fill='#546360',width=2)


def catalog():
    im=Image.new('RGB',(2400,1600),BG)
    header(im,'01','An atlas of fired earth and cold light','灵魂沙峡谷 · 建材图录')
    keys=[BR,FACE,GL,LAMP,GR,BAS]
    names=['魂烧砖','雕纹魂面砖','幽魂玻璃','魂焰晶灯','魂焰格栅','魂纹玄武岩']
    english=['Soul Bricks','Chiseled Soul Bricks','Soul Glass','Soulfire Lamp','Soul Grate','Soul-veined Basalt']
    for row,heading in enumerate(['方向一   魂土 / 魂砂烧制体系','方向二   冷焰透光与光源体系']):
        y=264+row*530
        label(im,66,y,heading,34)
        label(im,1775,y+6,['FIRED EARTH   /   I','COLD LIGHT   /   II'][row],24,GOLD,MONO)
        for j in range(3):
            i=row*3+j
            k=keys[i]
            x=66+j*764
            t=y+60
            d=ImageDraw.Draw(im)
            d.rectangle((x,t,x+740,t+442),fill=CARD)
            d.rectangle((x,t,x+740,t+3),fill=GOLD if row==0 else AQUA)
            label(im,x+24,t+22,names[i],39)
            label(im,x+24,t+76,english[i],24,MUTED,ROMAN)
            sample(im,k,x+24,t+131,128)
            sample(im,k,x+174,t+131,144,3)
            label(im,x+24,t+282,'16 × 16',20,MUTED,MONO)
            label(im,x+174,t+282,'3 × 3 平铺',20,MUTED)
            s=Scene()
            if k==GR:
                s.fire(0,0,0,.85)
                s.box(0,.9,0,k,h=.12)
            else: s.box(0,0,0,k)
            paste(im,s.render(290,213),x+395,t+101)
            d.line((x+24,t+318,x+716,t+318),fill='#425050')
            if k in (LAMP,BAS):
                strip=Image.open(TEX/f'{k}.png')
                for n in range(4):
                    sample(im,strip.crop((0,n*16,16,n*16+16)),x+26+n*74,t+337,64)
                label(im,x+26,t+411,'动画帧    0     /     1     /     2     /     3',16,MUTED)
                if k==BAS: sample(im,END,x+555,t+338,64)
                label(im,x+375,t+360,'截面' if k==BAS else '晶格内焰 · 四帧呼吸',22,GOLD)
            elif k==BR:
                for n,title in enumerate(['整块','楼梯','半砖','墙']):
                    s=Scene()
                    if n==1:
                        s.box(0,0,0,BR,h=.5)
                        s.box(0,.5,0,BR,h=.5,l=.5)
                    elif n==3:
                        s.box(.25,0,0,BR,.5,.78,1)
                        s.box(.18,0,.18,BR,.64,1,.64)
                    else: s.box(0,0,0,BR,h=.5 if n==2 else 1)
                    paste(im,s.render(90,83),x+20+176*n,t+332)
                    label(im,x+113+176*n,t+368,title,20,MUTED)
            elif k==FACE:
                sample(im,CAP,x+24,t+337,80)
                label(im,x+135,t+363,'顶 / 底面   ·   双层浅雕石框',23,MUTED)
            elif k==GL:
                s=Scene()
                s.box(0,0,.4375,GL,l=.125,top=PANE)
                paste(im,s.render(120,100),x+18,t+329)
                sample(im,PANE,x+160,t+343,64)
                label(im,x+252,t+365,'玻璃板   /   窄边截面',23,MUTED)
            else:
                s=detail(1)
                paste(im,s.render(197,112),x+23,t+325)
                label(im,x+245,t+365,'镂空锻铁   /   蓝火地沟',23,MUTED)
    y=1344
    label(im,66,y,'峡谷色卡',34)
    label(im,243,y+9,'VALLEY PALETTE   /   MINECRAFT 1.21.1',20,GOLD,MONO)
    swatches=['soul_soil','basalt_side','soul_lantern','soul_fire_0']+keys
    for i,(key,name) in enumerate(zip(swatches,['原版魂土','原版玄武岩','原版灵魂灯笼','原版灵魂火']+names)):
        x=66+229*i
        sample(im,key,x,1406,96)
        label(im,x,1522,name,23,MUTED if i<4 else WHITE)
    im.save(OUT/'01_soulfire_blocks_catalog.png')


def architecture():
    im=Image.new('RGB',(2400,1500),BG)
    header(im,'02','The Coldflame Cloister','灵魂沙峡谷 · 冷焰神殿回廊')
    yy,xx=np.mgrid[:1180,:1510]
    haze=np.exp(-((xx-780)/600)**2-((yy-650)/480)**2)
    field=np.uint8(np.array([20,32,36])+haze[:,:,None]*[16,28,28])
    im.paste(Image.fromarray(field),(66,270))
    label(im,93,296,'建筑剖景   /   AXONOMETRIC',23,GOLD)
    scene=vignette().render(1450,1050)
    paste(im,scene,96,325)
    label(im,95,1390,'魂土地台   ·   冷焰中沟   ·   双列柱廊',26,MUTED)
    for i,(title,caption) in enumerate([
        ('直燃墙角','魂烧砖顶面燃火，雕面露出深凹眼窝。'),
        ('透火地沟','锻铁孔隙显出蓝火，晶灯嵌在沟沿。'),
        ('烟青帷幕','隔着薄玻璃，仍可辨认火心与柱理。')]):
        x,y=1610,270+i*405
        ImageDraw.Draw(im).rectangle((x,y,2333,y+370),fill=CARD)
        label(im,x+22,y+22,f'0{i+1}   /   DETAIL',19,AQUA,MONO)
        label(im,x+22,y+64,title,37)
        paste(im,detail(i).render(460,248),x+237,y+54)
        label(im,x+23,y+317,caption,24,MUTED)
    im.save(OUT/'02_soulfire_architecture_vignette.png')


def validate():
    for key in (BR,FACE,CAP,GL,PANE,LAMP,GR,BAS,END):
        with Image.open(TEX/f'{key}.png') as im:
            animated=key in (BAS,LAMP)
            assert im.mode=='RGBA' and im.size==(16,64 if animated else 16)
            if animated:
                assert len({im.crop((0,i,16,i+16)).tobytes() for i in range(0,64,16)})==4
                assert json.loads((TEX/f'{key}.png.mcmeta').read_text())['animation']['frametime']>0
            alpha=np.asarray(im)[:,:,3]
            if key==GR: assert set(np.unique(alpha))=={0,255}
            if key==GL: assert np.all((alpha[2:14,2:14]>=45)&(alpha[2:14,2:14]<=90))
    for filename,size in [('01_soulfire_blocks_catalog.png',(2400,1600)),
                          ('02_soulfire_architecture_vignette.png',(2400,1500))]:
        with Image.open(OUT/filename) as im:
            assert im.size==size
            im.verify()


if __name__=='__main__':
    TEX.mkdir(parents=True,exist_ok=True)
    vanilla()
    textures()
    catalog()
    architecture()
    validate()

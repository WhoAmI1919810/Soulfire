#!/usr/bin/env python3
"""Soul Sovereign model study. Run from any directory with Python 3 and NumPy."""
import base64
import io
import json
import math
import struct
import sys
import zlib
from functools import lru_cache
from pathlib import Path

sys.dont_write_bytecode = True
try:
    import numpy as np
except ModuleNotFoundError:
    sys.path.append('/opt/roblox-hub/.venv/lib/python%d.%d/site-packages' % sys.version_info[:2])
    import numpy as np
from render_asset_reference import Canvas, IsoRenderer, ASSETS, ROOT, load_png_rgba

OUT = ROOT / 'docs/boss_concepts'
palette = dict(obs='#27213B', crack='#6D22C7', violet='#B84BFF', pink='#E63E86',
               coal='#766E69', robe='#372D56', trim='#839B9F', ice='#49F0FF',
               blue='#12C9EE', white='#A8FCFF', hot='#F5D6FF', dark='#6D22C7',
               metal='#2E313D', black='#151420', wood='#755548', skin='#B88C74',
               tile='#383849', tnt='#A84249', paper='#D6C9AE', glass='#49F0FF', deep='#0B89A8', frost='#D6FFFF', amethyst='#9D3BFF', soil='#554B47')
glowing = {'ice','blue','white','violet','pink','hot','dark','glass','deep','frost','amethyst'}
def rgb(h):
    return np.frombuffer(bytes.fromhex(h[1:]), dtype=np.uint8)
def rgba(h):
    return (*tuple(rgb(h)/255),1)
def source(name):
    return load_png_rgba(ASSETS/'textures'/f'{name}.png')
sources = {n:source(n) for n in ('entity/soul_lantern_entity','entity/cindered_skeleton',
           'entity/soul_blaze','item/soul_staff','item/crying_soul_crystal')}

@lru_cache(None)
def texture(mat):
    rng=np.random.default_rng(281+list(palette).index(mat))
    y,x=np.indices((64,64))
    coarse=rng.normal(size=(32,32)).repeat(2,0).repeat(2,1)
    tone=1+.10*coarse+.09*rng.normal(size=x.shape)
    if mat=='robe':
        tone+=.16*np.cos(x*1.7)+.10*np.cos((x+y//5)*.8)
    if mat=='coal':
        ash=sources['entity/cindered_skeleton'][8:16,8:16,:3].mean(2)
        tone+=.3*(ash[y%8,x%8]-ash.mean())/max(1,ash.std())
    if mat in ('ice','violet','wood'):
        name={'ice':'item/crying_soul_crystal','violet':'item/soul_staff','wood':'entity/soul_blaze'}[mat]
        sample=sources[name]
        s=sample[y%sample.shape[0],x%sample.shape[1]]
        tone+=np.where(s[:,:,3]>0,(s[:,:,:3].mean(2)-95)/650,0)
    a=np.zeros((64,64,4),np.uint8)
    a[:,:,:3]=np.clip(tone[:,:,None]*rgb(palette[mat]),0,255)
    a[:,:,3]=92 if mat=='glass' else 255
    if mat=='tile':
        mortar=(y%6==0)|((x+6*(y//6%2))%12==0)
        a[mortar,:3]=(32,31,42)
    if mat=='obs':
        a[:,:,:3]=np.clip(a[:,:,:3]*1.16+[8,6,13],0,255)
        for i in range(33):
            xx,yy=rng.integers(0,64,2)
            for j in range(rng.integers(2,8)):
                a[(yy+j)%64,xx%64,:3]=rgb('#6D22C7' if j>1 else '#9966AC')
                xx+=rng.choice([0,0,-1,1])
    if mat=='trim':
        a[(x+y)%5==0,:3]=rgb('#493B52')
    return a

# Author relative pivots in an upright studio frame (+Z toward the viewer).
# Store only the native ModelPart frame (+Y down, nose -Z) in the tree.
def flip(v): return [float(v[0]),float(-v[1]),float(-v[2])]
def part(name,p=(0,0,0),rot=(0,0,0)):
    return dict(name=name,pivot=flip(p),rotation_rad=flip(np.radians(rot)),cubes=[],children=[])
def child(parent,name,p=(0,0,0),rot=(0,0,0)):
    q=part(name,p,rot); parent['children'].append(q); return q
def box(q,p,s,m):
    q['cubes'].append(dict(origin=[a-b/2 for a,b in zip(flip(p),s)],size=list(s),
                           deformation=0,rotation_rad=[0,0,0],material=m))
def slant(q,name,p,s,m,rot):
    a=child(q,name,p,rot); box(a,(0,0,0),s,m); return a
def gem(q,name,p,k,m):
    g=child(q,name,p,(0,22,0))
    for i,w in enumerate([1,3,5,3,1]):
        box(g,(0,(i-2)*k,0),(w*k,k,w*k),m if i!=3 else {'violet':'pink','blue':'ice'}.get(m,m))
    return g
# Each strip is a solid stepped tongue. The outer columns rise at different
# heights; a narrower front layer leaves the teal (or violet) silhouette visible.
def flame(q,name,p,k=1,enemy=False,rot=(0,0,0)):
    node=child(q,name,p,rot)
    edge,middle,bright,core=('dark','violet','pink','hot') if enemy else ('deep','blue','ice','frost')
    strips=[
        ((0,.6,0),(3.6,1.2,2.4),edge),
        ((-.35,1.7,0),(3.5,1.15,2),edge),
        ((-1.45,2.75,0),(1.3,1.55,1.45),middle),
        ((-1.82,3.8,0),(.72,.85,1),edge),
        ((.58,2.4,0),(1.55,2.15,1.65),middle),
        ((1,3.92,0),(1.05,1.45,1.2),middle),
        ((.65,4.97,0),(.65,.8,.8),bright),
        ((0,1.1,.97),(2.25,1.5,.6),middle),
        ((-.21,1.74,1.07),(1.05,1.65,.6),bright),
        ((-.4,.98,1.36),(.6,.85,.34),core)]
    for center,size,material in strips:
        box(node,np.multiply(center,k),np.multiply(size,k),material)
    return node

def fire_fx(pos,k=1,rot=(0,0,0)):
    q=part('vfx')
    flame(q,'soul_fire',pos,k,rot=rot)
    return list(bake(q))

def cage(q,k=1,charged=False):
    def b(p,s,m): box(q,np.array(p)*k,(np.array(s)*k).tolist(),m)
    for y,w,h,m in [(-5,8,1,'trim'),(-4,10,2,'obs'),(4,10,2,'obs'),(5.4,7,1,'trim'),(6.3,5,1,'obs')]:
        b((0,y,0),(w,h,w),m)
    for x in (-1,1):
        for z in (-1,1):
            slant(q,f'post_{x}_{z}',np.array((x*3.9,0,z*3.9))*k,
                  np.array((1.2,8,1.2))*k,'obs',(z*6,0,-x*6))
            b((x*4,2.6,z*4),(1.65,1.4,1.65),'coal')
    flame(q,'wick',(0,-3*k,0),k*(1.37 if charged else 1.15),enemy=True)
    for side in (-1,1):
        for level in (-1,1):
            slant(q,f'guard_{side}_{level}',np.array((side*3.35,level*2.5,4))*k,
                  np.array((2.8,.7,.85))*k,'coal',(0,0,side*level*32))
        b((side*4,-3.3,4.28),(.55,2,.38),'crack')
    for x in (-1,1): b((x*1.5,7.4,0),(.8,2,.8),'metal')
    b((0,8.5,0),(3.8,.8,.8),'metal')
def staff(q):
    box(q,(0,1,0),(1.65,32,1.65),'obs')
    for y in (-12,-7,4,10):
        box(q,(0,y,0),(1.9,3.6,1.9),'deep')
        box(q,(-.14,y+.35,.87),(1.55,2.3,.4),'blue')
        box(q,(-.46,y+.7,1.08),(.55,1.4,.3),'white')
    for y in [-14,-7,-2,2,11,14,16]:
        box(q,(0,y,0),(2.4,1.2,2.4),'metal')
    for s in (-1,1):
        slant(q,f'fork_{s}',(s*2.4,17,0),(1.8,6,2),'blue',(0,0,-s*25))
        slant(q,f'tine_{s}',(s*3.7,20.5,0),(1,3,1.5),'white',(0,0,-s*10))
    gem(q,'crying_crystal',(0,18.6,0),.67,'crack')
    box(q,(0,19.1,1.5),(1,.65,.35),'amethyst')
    flame(q,'crystal_flame',(0,19.4,0),1.16)
def skull(q):
    box(q,(0,1,0),(7.5,5.2,6),'coal')
    box(q,(0,-2,0),(5.7,1.9,4.8),'coal')
    for s in (-1,1):
        box(q,(s*2,0,3.08),(2.6,2,.65),'black')
        box(q,(s*2,-.1,3.47),(1.55,.8,.35),'ice')
        box(q,(s*2.4,-1.25,3.13),(.65,1.5,.4),'blue' if s<0 else 'crack')
        box(q,(s*2.35,.57,3.45),(.53,.67,.4),'blue')
        box(q,(s*2.55,1.36,3.31),(.29,.35,.3),'ice')
    box(q,(0,-1,3.15),(1,1.4,.5),'black')
    for x in [-2,-.6,1,2.2]: box(q,(x,-2.4,2.55),(.7,1,.8),'coal')
def sovereign():
    root=part('root',(0,0,0)); body=child(root,'mantle',(0,26,0))
    box(body,(0,4,-2),(5,14,3),'obs')
    box(body,(0,9,-.6),(14,3,5),'robe')
    box(body,(0,-.7,0),(10,2.6,6),'obs')
    box(body,(0,-.1,0),(10.6,.8,6.6),'trim')
    heart=gem(body,'heart',(0,3.25,2.65),.86,'deep')
    flame(heart,'heart_fire',(0,-1.6,1.35),1.28)
    box(heart,(-1.65,-1.42,1.6),(.55,2,.5),'crack')
    plume=flame(heart,'exposed_plume',(0,.8,2.1),1.65,rot=(18,0,-15))
    plume['visible']=False
    for i in range(9):
        angle=i*2.4
        slant(plume,'splinter_'+str(i),(7*math.sin(angle),i*.95,4*math.cos(angle)),
              (.55,1.4,.55),'ice' if i%3 else 'frost',(12,0,i*31))
    head=child(body,'hood',(0,15,0))
    skull(head)
    for p,s in [((0,4.5,0),(10,2,9)),((0,1,-3.8),(10,6,2)),((-4.6,.7,0),(2,7,8)),((4.6,.1,-.4),(2,8,7))]:
        box(head,p,s,'robe')
    for i in range(5):
        ang=math.tau*i/5
        a=slant(head,f'crown_{i}',(6*math.sin(ang),8.4+.7*math.cos(ang),4*math.cos(ang)),
                (1.6,4.2,1.6),'obs',(13*math.cos(ang),0,-21*math.sin(ang)))
        box(a,(0,1.9,0),(1.2,1.2,1.2),'crack')
        flame(a,'crown_fire_'+str(i),(0,-.7,.6),.61,rot=(0,i*22,0))
        box(a,(0,-3.1,0),(.55,1,.55),'violet')
    for side,s in [('right',-1),('left',1)]:
        rib=child(body,side+'_ribs',(s*5,6,0))
        for i in range(3):
            slant(rib,'rib'+str(i),(0,2-i*2.6,1.8),(2,1.35,5),'coal',(0,s*15,-s*12))
            slant(rib,'tip'+str(i),(-s*1.1,1.5-i*2.6,4),(3.1,1.15,1.25),'coal',(0,0,s*21))
        arm=child(body,side+'_arm',(s*8.5,9,0),(0,0,s*17))
        box(arm,(0,-3,0),(2.7,7,3),'coal')
        box(arm,(0,.6,0),(8,3.4,7),'obs')
        slant(arm,'pauldron',(s*.6,2.2,0),(6.7,1.8,6),'coal',(0,0,s*12))
        for j in range(2):
            slant(arm,'spur'+str(j),(s*(1.6+j*1.6),3+j*.3,-.9+j*1.8),(1.4,4+j,1.5),'coal',(10,0,-s*(25+j*10)))
        box(arm,(s*.6,.65,3.55),(3.3,.57,.4),'deep')
        box(arm,(s*1.55,.97,3.65),(1.3,.53,.36),'ice')
        box(arm,(s*2,-3,-1),(3,6,3.5),'robe')
        hand=child(arm,side+'_hand',(0,-6,.3),(-38,0,s*7))
        box(hand,(0,-2,0),(2.8,4.8,2.8),'obs')
        box(hand,(0,-4.5,0),(3.4,2.3,3.4),'coal')
        grip=child(hand,'staff' if s<0 else 'chain',(0,-4.6,.5),(38,0,-s*24))
        if s<0: staff(grip)
        else:
            for i in range(3):
                for j in (-1,1):
                    box(grip,(j*.63,-i*1.4,0),(.5,1.6,.7),'metal')
                box(grip,(0,-i*1.4-.75,0),(1.6,.5,.7),'trim')
            cage(child(grip,'hand_lantern',(0,-10.1,0)),.72)
    for i in range(11):
        a=math.tau*i/11
        length=[12,15,12,17,15,13,16,14,12,16,14][i]
        t=child(body,f'vestment_{i}',(5*math.sin(a),-1,3.4*math.cos(a)),(-9,math.degrees(a),(-1)**i*6))
        box(t,(0,-length/2,0),(3.4,length,1.2),'robe')
        box(t,(-1.22,-length/2,.67),(.55,length, .4),'trim')
        for j in range(3):
            box(t,(.25+(.5 if j==1 else 0),-length+3+j*.8,.7),(.7,.8,.4),'blue' if j==1 else 'deep')
        if i%2==0:
            flame(t,'hem_fire_'+str(i),(.35,-length-.9,1.3),.54,rot=(0,i*8,0))
            box(t,(.9,-length-2,1.2),(.48,.63,.46),'ice')
        box(t,(.5,-length-.8,0),(1.45,1.7,1),'robe')
    shell=child(body,'carapace',(0,5,0))
    for i in range(9):
        a=math.tau*i/9
        t=child(shell,'ward_'+str(i),(11.7*math.sin(a),1+2*math.cos(a),7.1*math.cos(a)),(0,math.degrees(a),(-1)**i*12))
        box(t,(0,0,0),(3.3,4.8,.5),'glass')
        box(t,(0,2.3,.3),(3.2,.48,.5),'ice')
        box(t,(0,2.58,.1),(6.8,.46,.65),'deep')
        box(t,(-1.5,2.69,.28),(2.8,.46,.54),'blue')
        box(t,(.58,.9,.3),(.52,1.6,.45),'blue')
    return root

def walk(q):
    yield q
    for c in q['children']: yield from walk(c)
boss=sovereign()
def pose(rot=None,move=None): return {'rotation_delta_rad':flip(np.radians(rot or (0,0,0))), 'pivot_delta':flip(move or (0,0,0))}
poses={'idle':{},'exposed':{'mantle':pose((18,0,-9)), 'hood':pose((24,0,0)), 'staff':pose((0,0,55)),
       'heart':pose(move=(0,0,3)), 'right_arm':pose((20,0,10)), 'left_arm':pose((20,0,-10)),
       'right_ribs':pose((0,-30,-18)), 'left_ribs':pose((0,30,18))},
       'sweep':{'right_arm':pose((0,20,-68)), 'staff':pose((0,0,-52)), 'mantle':pose((0,22,0))},
       'volley':{'left_arm':pose((-45,0,18))},'chant':{'right_arm':pose((-125,0,-20)), 'staff':pose((120,0,0))},
       'step':{'mantle':pose((0,-20,-9))},'sigil':{'left_arm':pose((-64,0,20))},
       'nova':{'left_arm':pose((-68,0,25))}}
poses['exposed']['exposed_plume']={'visible':True}
for i in range(9):
    a=math.tau*i/9
    poses['exposed']['ward_'+str(i)]=pose((35,22,48),(7*math.sin(a),3*math.cos(2*a),6*math.cos(a)))
def matrot(r):
    x,y,z=r; a,b,c=np.cos(r); d,e,f=np.sin(r)
    return np.array([[c*b,c*e*d-f*a,c*e*a+f*d],[f*b,f*e*d+c*a,f*e*a-c*d],[-e,b*d,b*a]])
def bake(q,state=None,base=None):
    state=state or {}; base=np.eye(4) if base is None else base
    p=state.get(q['name'],{})
    if not p.get('visible',q.get('visible',True)): return
    t=np.eye(4); t[:3,3]=flip(np.add(q['pivot'],p.get('pivot_delta',0)))
    t[:3,:3]=matrot(flip(np.add(q['rotation_rad'],p.get('rotation_delta_rad',0))))
    world=base@t
    for c in q['cubes']:
        s=np.array(c['size']); center=flip(c['origin']+s/2)
        yield (world[:3,:3]@center+world[:3,3],s,world[:3,:3],c['material'])
    for n in q['children']: yield from bake(n,state,world)
def offset(q,pos=(0,0,0),scale=1,yaw=0,state=None):
    t=np.eye(4); t[:3,:3]=matrot((0,math.radians(yaw),0))*scale;t[:3,3]=pos
    return list(bake(q,state,t))
def simple(p,s,m,rot=(0,0,0)):
    return (np.array(p),np.array(s),matrot(np.radians(rot)),m)
def ring(p,r,m,count=28,thick=.5,span=1,vertical=False):
    out=[]
    for i in range(count):
        a=math.tau*span*i/count
        if vertical:
            out.append(simple((p[0]+r*math.cos(a),p[1]+r*math.sin(a),p[2]),(thick,r*math.tau*span/count*.83,thick),m,(0,0,math.degrees(a))))
        else:
            out.append(simple((p[0]+r*math.sin(a),p[1],p[2]+r*math.cos(a)),(r*math.tau*span/count*.83,thick,thick),m,(0,math.degrees(a),0)))
    return out
# Faces in studio space, clockwise texture axes (right, down).
faces=[((0,0,1),(1,0,0),(0,-1,0)),((0,0,-1),(-1,0,0),(0,-1,0)),
       ((1,0,0),(0,0,-1),(0,-1,0)),((-1,0,0),(0,0,1),(0,-1,0)),
       ((0,1,0),(1,0,0),(0,0,1)),((0,-1,0),(1,0,0),(0,0,-1))]
faces=np.array(faces)
lantern_tex=sources['entity/soul_lantern_entity']
def blur(img,r):
    for axis in (0,1):
        pads=[(0,0)]*3;pads[axis]=(r+1,r)
        cs=np.pad(img,pads).cumsum(axis,dtype=np.float32)
        img=np.diff(cs,axis=axis) if r==0 else (np.take(cs,range(2*r+1,cs.shape[axis]),axis=axis)-np.take(cs,range(cs.shape[axis]-2*r-1),axis=axis))/(2*r+1)
    return img
def render(objects,w,h,yaw=16,pitch=12,scale=None,center=None,shadow=True,floor_lights=()):
    cam=IsoRenderer(1,1,yaw,pitch,1); R=cam.rot
    corners=np.array([[x,y,z] for x in (-.5,.5) for y in (-.5,.5) for z in (-.5,.5)])
    points=np.concatenate([(corners*s)@rot.T+p for p,s,rot,m in objects])@R.T
    lo=points.min(0);hi=points.max(0)
    scale=scale or min(w*.88/max(.1,hi[0]-lo[0]),h*.89/max(.1,hi[1]-lo[1]))
    mid=(lo+hi)/2 if center is None else R@center
    yy,xx=np.ogrid[:h,:w]
    radius=((xx-w*.5)/(w*.55))**2+((yy-h*.49)/(h*.66))**2
    bg=np.array([15,16,28])+np.exp(-radius*1.55)[:,:,None]*np.array([24,22,39])
    if shadow:
        ground=np.exp(-((xx-w*.5)/(w*.27))**2-((yy-h*.91)/(h*.035))**2)
        bg*=1-.45*ground[:,:,None]
    color=bg.astype(np.float32); depth=np.full((h,w),-1e9); light=np.zeros_like(color)
    def project(v):
        a=(v@R.T-mid)*scale
        return np.array([w/2+a[0],h/2-a[1],a[2]])
    def is_glass(m):return m in ('glass','ghost')
    for p,s,rot,m in sorted(objects,key=lambda obj:(is_glass(obj[3]),(R@obj[0])[2] if is_glass(obj[3]) else 0)):
        for fi,(normal,right,down) in enumerate(faces):
            n=rot@normal
            if (R@n)[2]<.001:continue
            u=rot@(s*right);v=rot@(s*down)
            start=p+rot@(s*.5*normal)-(u+v)*.5
            o=project(start); du=project(start+u)-o;dv=project(start+v)-o
            poly=np.array([o,o+du,o+du+dv,o+dv])
            x0,y0=np.maximum(0,np.floor(poly[:,:2].min(0)).astype(int))
            x1,y1=np.minimum([w,h],np.ceil(poly[:,:2].max(0)).astype(int))
            if x1<=x0 or y1<=y0:continue
            Y,X=np.ogrid[y0:y1,x0:x1]; dx=X+.5-o[0];dy=Y+.5-o[1]
            det=du[0]*dv[1]-du[1]*dv[0]
            U=(dx*dv[1]-dy*dv[0])/det;V=(du[0]*dy-du[1]*dx)/det
            z=o[2]+U*du[2]+V*dv[2]; area=np.s_[y0:y1,x0:x1]
            mask=(U>=0)&(U<1)&(V>=0)&(V<1)&(z>depth[area])
            if not mask.any(): continue
            uf,vf=U[mask],V[mask];width=abs(s@right);height=abs(s@down)
            if m.startswith('friendly'):
                typ=m[-1]
                rect=({'b':(0,0,6,7),'c':(6,0,4,2),'h':(10,0,4,3)} if fi<4 else
                      {'b':(0,7,6,6),'c':(6,2,4,4),'h':(10,0,4,3)})[typ]
                a,b,d,e=rect
                sample=lantern_tex[(b+vf*e).astype(int),(a+uf*d).astype(int)]
            else:
                tex=texture('glass' if m=='ghost' else m)
                sample=tex[(vf*height).astype(int)%64,(uf*width).astype(int)%64]
            iy,ix=np.where(mask);valid=sample[:,3]>8
            iy=iy[valid]+y0;ix=ix[valid]+x0;sample=sample[valid]
            lum=m in glowing or m.startswith('friendly')
            shade=.84+.16*max(0,n@[-.34,.74,.57]) if lum else .54+.48*max(0,n@[-.34,.74,.57])
            col=sample[:,:3]*shade
            if floor_lights and m=='tile' and fi==4:
                hit=start+uf[valid,None]*u+vf[valid,None]*v
                for lx,lz,radius,hue in floor_lights:
                    dist=((hit[:,0]-lx)/radius)**2+((hit[:,2]-lz)/(radius*.8))**2
                    col+=np.exp(-2*dist)[:,None]*rgb(palette[hue])*.38
            if is_glass(m):
                alpha=.37 if m=='glass' else .12
                color[iy,ix]=col*alpha+color[iy,ix]*(1-alpha)
            else:
                color[iy,ix]=col;depth[iy,ix]=z[iy-y0,ix-x0]
                light[iy,ix]=col*(.38 if m in ('pink','hot','dark','violet') else .78 if lum else 0)
    small=light[::3,::3]
    glow=blur(small,max(1,int(scale*.35)))+blur(small,max(2,int(scale*1.15)))*.75
    color+=glow.repeat(3,0).repeat(3,1)[:h,:w]*.49
    result=np.empty((h,w,4),np.uint8); result[:,:,:3]=np.clip(color,0,255);result[:,:,3]=255
    return result

def friendly():
    return [simple((0,3.5,0),(6,7,6),'friendlyb'),simple((0,8,0),(4,2,4),'friendlyc'),
            simple((0,10.5,0),(4,3,.02),'friendlyh'),simple((0,10.5,0),(.02,3,4),'friendlyh')]
def player(shield=False,sword=False,stride=False,silhouette=False):
    q=part('player')
    for p,s,m in [((0,16,0),(8,10,4),'blue'),((0,25,0),(8,8,8),'skin'),((0,28.3,0),(8.2,2,8.2),'wood'),
                  ((0,24,-3.6),(8,6,1),'wood')]:
        box(q,p,s,'metal' if silhouette else m)
    for sign in (-1,1):
        leg=child(q,str(sign),(sign*2,11,0),(sign*27 if stride else 0,0,0))
        box(leg,(0,-5.5,0),(3.9,11,4),'metal' if silhouette else 'robe')
        arm=child(q,'arm'+str(sign),(sign*5.6,20,0),(-56 if shield or sword else -12,0,sign*12))
        box(arm,(0,-3,0),(3,6,3),'metal' if silhouette else 'blue')
        box(arm,(0,-7.5,0),(3,3,3),'metal' if silhouette else 'skin')
        if sign==1 and shield:
            a=child(arm,'shield',(0,-7,4),(56,35,0))
            box(a,(0,0,0),(9,13,1.4),'metal');box(a,(0,.6,.8),(7.5,10.5,.6),'wood')
            box(a,(0,1,1.2),(1.2,10,.6),'trim')
        if sign==1 and sword:
            a=child(arm,'sword',(0,-7,1),(65,0,-35))
            box(a,(0,6,0),(1.8,12,1),'white');box(a,(0,.6,0),(4.5,1,1.2),'metal')
    return q
def tnt():
    q=part('tnt')
    box(q,(0,7.5,0),(16,15,16),'tnt')
    box(q,(0,8,0),(16.2,5,16.2),'paper')
    for x,glyph in zip([-5,0,5],['T','N','T']):
        pattern=['11111','00100','00100','00100','00100'] if glyph=='T' else ['10001','11001','10101','10011','10001']
        for row,line in enumerate(pattern):
            for col,value in enumerate(line):
                if value=='1':box(q,(x+(col-2)*.81,9.6-row*.81,8.22),(.82,.82,.4),'black')
    for x in (-5,0,5):
        for z in (-5,0,5):box(q,(x,15.25,z),(4,1,4),'wood')
    flame(q,'fuse',(0,15.8,0),1.4)
    for i,(x,z) in enumerate([(-6,5),(6,-4),(5,6)]):
        flame(q,'edge_'+str(i),(x,15.4,z),.58+i*.09,rot=(0,i*45,0))
    return q
def altar(full):
    q=part('altar')
    for y,w,h,m in [(1,23,2,'obs'),(2.3,21,1,'trim'),(5,18,5,'obs'),(8,22,2,'coal'),(9,20,1,'obs')]:
        box(q,(0,y,0),(w,h,w),m)
    for i,(x,z) in enumerate([(-6,4),(6,4),(0,-5)]):
        box(q,(x,10,z),(6,1,6),'black')
        if full:
            head=child(q,'relic'+str(i),(x,13,z)); skull(head)
            for c in head['cubes']:
                if c['material'] in ('violet','crack'): c['material']='ice'
    if full:
        for i,(x,z) in enumerate([(-9,8),(9,8),(-9,-8),(9,-8),(0,1)]):
            flame(q,'ritual_'+str(i),(x,10,z),1.4 if i==4 else .64,rot=(0,i*31,0))
    gem(q,'seal',(0,5,9.5),.66,'ice' if full else 'crack')
    return q
def pillar(x,z,height=32):
    a=[]
    for y,width,h,m in [(1,12,2,'obs'),(3,10,2,'tile'),(height/2,7,height-5,'tile'),(height-2,10,3,'obs'),(height,12,1.5,'coal')]:
        a.append(simple((x,y,z),(width,h,width),m))
    for side in [-1,1]:
        a.append(simple((x+side*4,height*.52,z+3),(1.5,height*.73,2),'coal',(0,0,side*7)))
    a.append(simple((x,height+1.2,z),(6,1.4,6),'obs'))
    return a+fire_fx((x,height+1.8,z),.8)
def floor():
    return [simple(((i-3)*15,-1,(j-1.5)*15),(14.8,2,14.8),'soil' if (i+4*j)%11==2 else 'tile') for i in range(7) for j in range(4)]
def arena(i):
    poseset=['sweep','volley','chant','step','sigil','nova']
    a=floor()+pillar(-43,-21,32)+pillar(39,-22,37)+pillar(3,-26,27)
    a+=offset(boss,(-23,0,-2),.78,22,poses[poseset[i]])
    a+=offset(player(i==0,i==1,i in (3,4)),(30,0,7),.85,-68)
    if i==0:
        for j in range(24):
            t=j/23
            a.append(simple((-19+42*t,13+6*math.sin(t*math.pi),10+9*math.sin(t*math.pi)),(2,1+t,1.1),'ice' if j%3 else 'white',(0,0,10-25*t)))
            if j%3==1:
                a+=fire_fx((-19+42*t,13+6*math.sin(t*math.pi),10+9*math.sin(t*math.pi)),.45+.45*math.sin(t*math.pi),rot=(0,0,53))
                a.append(simple((-21+42*t,17+6*math.sin(t*math.pi),10),(.65,.9,.6),'blue'))
    if i==1:
        for j in range(3):
            x=-9+12*j;y=17+4*(j%2);a+=fire_fx((x,y,5),1.02,rot=(0,0,74 if j!=1 else -74))
            for k in range(4): a.append(simple((x-2-k*1.25,y,5),(.8,.65,.65),'blue'))
        for j in range(12): a.append(simple((20-j*3,14+j*.65,11),(1.5,.7,.8),'white'))
        a+=ring((-19,23,8),3.6,'ice',12,.65,1,True)
    if i==2:
        a+=ring((-22,23,2),8,'blue',24,.8,1,True)+ring((-22,23,2),9.6,'crack',25,.65,.8,True)
        for j in range(38):
            t=j/37;a.append(simple((29-49*t,14+7*t+2*math.sin(t*7),7),(1.6,.45,.5),'ice'))
            if j%6==0:a+=fire_fx((29-49*t,14+7*t+2*math.sin(t*7),7),.34)
        for j in range(27):
            t=j/26*math.tau*2
            a.append(simple((30+6*math.cos(t),3+j*.8,7+6*math.sin(t)),(1,.8,1),'ice'))
    if i==3:
        for x in (-10,3):
            a += [(p,s,r,'ghost') for p,s,r,m in offset(boss,(x,0,-2),.72,20)]
        a+=ring((14,1,-2),7,'ice')
        for j in range(6):
            a+=fire_fx((14+4*math.cos(j),1+j%3,4*math.sin(j)-2),.75,rot=(0,j*30,0))
            a.append(simple((14+4*math.sin(j),8+j*3,-2),(.8,1,.8),'ice'))
        for x in [9,13,18]:a.append(simple((x,17,-2),(2,33,2),'glass'))
    if i==4:
        for x,z,height in [(-1,9,5),(15,-4,20),(20,16,12)]:
            a+=ring((x,1,z),7,'ice',21,.9)
            a+=fire_fx((x,1,z),height/5.3)
            a+=fire_fx((x-3,1,z+2),height/11,rot=(0,40,18))
    if i==5:
        a+=offset(lamp(1.55,True),(3,13,3))
        a+=ring((3,7,3),18,'pink',32,1.2)
        a+=pillar(19,5,29)
    return a
def crystal(m):
    q=part('shard');gem(q,'cut',(0,0,0),1,m);return q
def lamp(k,c=False):
    q=part('lantern');cage(q,k,c);return q
INK='#F0EDF4';MUTED='#AFACC4';CY='#82EEF6';PK='#F3A8D0'
def label(c,x,y,s,size=18,col=INK,bold=False):
    c.draw_text(s,x,y,'WenQuanYi Zen Hei '+('Bold ' if bold else '')+str(size),rgba(col))
def panel(c,x,y,w,h):
    c.rounded_rect(x,y,w,h,4,rgba('#131524'),rgba('#393447'),1.5)
def header(num,title,en):
    c=Canvas(2400,1560);c.rounded_rect(0,0,2400,1560,0,rgba('#0D0E18'))
    label(c,48,19,'S O U L F I R E     /     N E T H E R   A R C H I V E',15,CY)
    label(c,48,49,title,43,INK,True);label(c,1510,62,en,25,MUTED)
    label(c,2220,32,num+' / 03',23,PK)
    c.rounded_rect(48,135,2304,2,0,rgba('#565064'))
    return c
def plate(c,x,y,w,h,objs,**kw):
    c.blit_rgba(render(objs,w,h,**kw),x,y)
def title(c,x,y,code,name):
    label(c,x,y,code,16,CY);label(c,x,y+33,name,28,INK,True)
def finish(c,n):
    names=['design','skills','summons']
    c.save(OUT/f'0{n}_soul_sovereign_{names[n-1]}.png')
def sheet1():
    c=header('01','泣魂执火者','THE SOUL SOVEREIGN')
    panel(c,48,159,1020,900)
    plate(c,56,168,1004,880,offset(boss),yaw=-18,pitch=10)
    title(c,78,183,'01A    /    SOUL CARAPACE','幽蓝魂甲')
    label(c,80,990,'65% 非魂爆减伤   ·   累计脆裂值 = 3',20,CY)
    panel(c,1088,159,626,900)
    plate(c,1096,255,610,674,offset(boss,state=poses['exposed']),yaw=19,pitch=12)
    title(c,1112,181,'01B    /    EXPOSED','暴露僵直态')
    label(c,1112,943,'6.5 s    /    全伤害 1.35×',24,PK)
    label(c,1112,996,'碎甲外翻，魂核外泄，打断当前咏唱。',18,MUTED)
    panel(c,1734,159,618,900)
    title(c,1760,181,'01C    /    RELIQUARIES','双手持具')
    q=part('staff');staff(q)
    plate(c,1750,286,272,475,offset(q),yaw=-21,pitch=9)
    plate(c,2030,286,306,475,offset(lamp(1)),yaw=24,pitch=14)
    label(c,1760,784,'右手 · 执火招魂长杖',19,CY)
    label(c,2043,784,'左手 · 泣曜巨灯',19,PK)
    label(c,1760,850,'晶尖吐出冰白蓝焰，裂底露出泣曜紫核。\n幽蓝烈焰棒分节，由深灰下界合金箍紧。',18,MUTED)
    label(c,1760,954,'短链悬灯，暗紫火舌围住一线淡焰心。',17,MUTED)
    panel(c,48,1080,1410,434);title(c,68,1096,'01D    /    ORTHOGRAPHIC','正交投影与比例')
    sc=4.5
    for j,(name,yaw) in enumerate([('正面  FRONT',0),('右侧  RIGHT',-90),('背面  BACK',180)]):
        x=70+j*338;plate(c,x,1194,324,260,offset(boss),scale=sc,center=(0,26,0),yaw=yaw,pitch=0)
        label(c,x+87,1464,name,16,MUTED)
    plate(c,1092,1194,120,260,offset(player(silhouette=True)),scale=sc,center=(0,26,0),yaw=0,pitch=0)
    label(c,1073,1464,'玩家  1.8 格 / 29 px',16,MUTED)
    for i in range(4):
        y=1441-i*16*sc
        c.rounded_rect(1235,y,26,2,0,rgba(CY));label(c,1272,y-13,f'{i} m / {16*i} px',15,MUTED)
    panel(c,1478,1080,874,434)
    label(c,1503,1100,'骨骼枢轴   /   MODEL PART',23,INK,True)
    label(c,1503,1151,'root → mantle (0, −26, 0) → hood (0, −15, 0)\n           ├ heart · ribs · carapace · vestments\n           └ arm (±8.5, −9, 0) → hand → staff / chain → lantern',18,MUTED)
    for i,(name,m) in enumerate([('深蓝焰','deep'),('魂火','blue'),('炽蓝','ice'),('焰心','frost'),('曜石','obs'),('炭骨','coal'),('敌灯紫','violet'),('紫红','pink')]):
        x=1504+105*i;c.rounded_rect(x,1322,91,32,0,rgba(palette[m]))
        label(c,x,1366,name,17);label(c,x,1401,palette[m],13,MUTED)
    label(c,1504,1461,'16 texels = 1 格     /     枢轴为父节点局部坐标',16,CY)
    finish(c,1)

skills=[
('I    /    0.6 s','魂镰横扫','杖尖压低，宽幅蓝弧贴地横切。','命中 +1 魂燃   /   举盾全挡'),
('I    /    2–3 枚','缓速追魂弹','慢弹逐枚逼近，挥剑将蓝焰沿亮迹送回。','弹反命中：反挂 +2 魂燃，打断后摇'),
('I    /    1.5 s','镜像魂爆咏唱','吸气共鸣，玩家周身蓝火加速，细丝牵向胸核。','石柱断视线 / 抢先引爆 / 镇魂伤前乘 1/(p+1)'),
('MOVE    /    10–12 s','魂步换位','开阔落点提前 0.8 s 亮柱，残影沿地面移入。','重组魂甲或距离 >16 格时发动'),
('II    /    1.2 s','地面魂纹阵','三圈魂纹先亮后喷，侧移离开蓝火中心。','命中 +1 魂燃   /   完整地面保留'),
('II    /    5.0 s','巨灯大爆与反爆','石柱完全遮蔽 → 免伤  ·  Explosion.getSeenPercent','蓝焰 TNT 炸读条灯 → 反噬重伤，强制暴露')]
def sheet2():
    c=header('02','读招与反制','COMBAT  /  SIX BEATS')
    label(c,54,160,'常态魂甲 65% DR     →     魂爆 / 灯爆 / 魂燃 TNT 累计脆裂 = 3     →     暴露 6.5 s · 1.35×     →     重组魂甲   /   ≤50% HP 转入二阶段',23,CY)
    for i,(phase,name,cue,counter) in enumerate(skills):
        x=48+i%3*775;y=233+i//3*626
        panel(c,x,y,753,604)
        label(c,x+21,y+12,f'0{i+1}     /     '+phase,17,PK if i>3 else CY)
        label(c,x+20,y+45,name,29,INK,True)
        plate(c,x+10,y+109,733,352,arena(i),yaw=-9,pitch=18)
        if i==2:
            for j,(desc,mini) in enumerate([
                ('断视线',pillar(0,0,26)+offset(player(),(6,0,-3),.75,-30)),
                ('抢先引爆',offset(boss,scale=.6,state=poses['exposed'])+ring((0,17,2),10,'ice',16,.9,1,True)),
                ('镇魂',offset(player(),scale=.85)+ring((0,12,2),10,'ice',16,.9,1,True))]):
                px=x+23+j*130
                plate(c,px,y+366,116,77,mini,yaw=18,pitch=9)
                label(c,px+15,y+441,desc,12,CY)
        if i==5:
            obj=offset(tnt(),(-15,0,0),.75)+offset(lamp(1,True),(-1,10,0))+ring((0,9,1),10,'ice',22,.95,.9,True)+fire_fx((-7,7,2),1.6,rot=(0,0,-52))+offset(boss,(19,0,0),.44,state=poses['exposed'])
            for j in range(7):
                angle=j*math.tau/7
                obj.append(simple((7*math.cos(angle),12+7*math.sin(angle),3),
                                  (1.35,2.5,1.4),'crack',(12,0,27*j)))
            plate(c,x+549,y+111,191,138,obj)
            label(c,x+553,y+114,'TNT 反爆',13,CY)
        label(c,x+21,y+482,cue,17,MUTED)
        label(c,x+21,y+536,counter,18,INK)
    label(c,52,1503,'灵魂沙峡谷   /   黑石巨骨竞技场',16,MUTED)
    label(c,1940,1503,'全技能  0  方块破坏',19,CY)
    finish(c,2)
def sheet3():
    c=header('03','灯火、遗物与祭坛','SUMMONS  /  FIELD OBJECTS')
    panel(c,48,158,2304,695)
    title(c,72,177,'03A    /    SAME SCALE','敌我提灯 · 同地面等比例')
    label(c,1610,202,'幽蓝为友方魂火     /     紫红为敌对灯焰',21,MUTED)
    objs=[]
    for i in range(21):
        objs.append(simple(((i-10)*10,-1.2,0),(9.9,2.4,22),'tile'))
    objs+=fire_fx((-77.5,12,0),.8)+fire_fx((-74,11,1),.53)
    objs+=[(p+[-76,4,0],s,r,m) for p,s,r,m in friendly()]
    objs+=ring((-76,7,0),7,'ice',16,.4)
    for x,k,charge in [(-26,.97,False),(25,1.88,False),(77,1.88,True)]:
        objs+=offset(lamp(k,charge),(x,6*k+3,0))
        for j in range(13):
            a=j*2.4;objs.append(simple((x+math.cos(a)*(7+j%3)*k,(4+j*.85)*k,math.sin(a)*6*k),(.45*k,(.75+j%3*.4)*k,.45*k),'dark' if j%3 else 'violet'))
        if charge:
            objs+=ring((x,13,0),15,'pink',32,.65)+ring((x,17,0),13,'violet',28,.5)
    plate(c,67,272,2259,364,objs,yaw=0,pitch=14,
          floor_lights=[(-76,0,10,"ice"),(-26,0,9,"dark"),(25,0,16,"violet"),(77,0,18,"violet")])
    for j,(n,sub,col) in enumerate([('玩家 · 招魂提灯','6×7×6 灯体  /  4×2×4 灯帽',CY),('敌方 · 暗魂核','约 10×12×10 px  /  每约 20 s 召 2 颗',PK),('敌方 · 巨型紫灯','约 20×28×20 px  /  部署悬停 · 约 24 HP',PK),('临爆 · 五秒充能','冲击环外扩，焰心转为炽白紫红。',PK)]):
        x=80+j*565;label(c,x,664,n,23,col,True);label(c,x,715,sub,16,MUTED)
    label(c,80,786,'SoulLanternEntity  ·  soulfire:soul_lantern_item',16,CY)
    label(c,646,786,'可连锁魂爆反炸 Boss，掉落余魂。',16,PK)
    label(c,1450,786,'共同比例尺',15,MUTED)
    c.rounded_rect(1612,801,round(min(2259*.88/210,364*.89/35)*16),3,0,rgba(CY))
    label(c,1780,786,'16 px / 1 格',16,CY)
    for i,(name,code) in enumerate([('泣魂祭坛','RITUAL  /  03B'),('不灭枯骨头颅','RELIC  /  03C'),('魂燃 TNT','ORDNANCE  /  03D')]):
        x=48+i*775;y=875;panel(c,x,y,753,636);title(c,x+22,y+15,code,name)
        if i==0:
            for j,full in enumerate([False,True]):
                a=offset(altar(full))
                if full:a+=ring((0,17,0),10,'ice',24,.6)
                plate(c,x+12+j*365,y+123,358,263,a,yaw=19 if full else -24,pitch=24)
                label(c,x+26+365*j,y+400,['0 / 3    沉睡','3 / 3    聚魂'][j],17,CY)
            words=['嵌满三颅，聚魂 3 秒后唤醒。支持重复召唤。','硬度 −1.0F   /   抗爆 3600000','活塞响应   PushReaction.BLOCK']
        elif i==1:
            q=part('relic');skull(q)
            for n in walk(q):
                for cube in n['cubes']:
                    if cube['material'] in ('violet','crack'):cube['material']='ice'
            plate(c,x+16,y+120,442,295,offset(q),yaw=24,pitch=14)
            plate(c,x+466,y+120,267,295,offset(q,(0,4,0))+[simple((0,-1,0),(16,3,16),'tile')],yaw=-35,pitch=23)
            words=['炭灰骨面，眼窝留有幽蓝余烬。','玩家击杀或净化掉落   /   4%–6% + 抢夺','集齐 3 颗，嵌入祭坛。']
        else:
            a=offset(tnt())
            for j in range(8):a.append(simple((math.sin(j*2)*3,20+j*.6,math.cos(j)*2),(.7,1,.7),'ice'))
            plate(c,x+13,y+120,727,299,a,yaw=-23,pitch=18)
            words=['引信燃起蓝焰，竞技场方块完整保留。','炸已魂燃 Boss   →   一发碎壳','炸读条巨型紫灯   →   反爆、反噬与暴露']
        for j,line in enumerate(words):label(c,x+23,y+460+j*49,line,18,MUTED if j==0 else INK)
    finish(c,3)
def blueprint():
    import copy
    tree=copy.deepcopy(boss);tree['pivot'][1]=24
    atlas=np.zeros((512,512,4),np.uint8); x=y=row=0
    for node in walk(tree):
        for cube in node['cubes']:
            w,h,d=cube['size']; aw=math.ceil(2*w+2*d)+2;ah=math.ceil(h+d)+2
            if x+aw>512:x=0;y+=row;row=0
            assert y+ah<=512
            cube['texOffs']=[x,y]
            tex=texture(cube['material'])
            for u,v,fw,fh in [(0,d,d,h),(d,d,w,h),(d+w,d,d,h),(2*d+w,d,w,h),(d,0,w,d),(d+w,0,w,d)]:
                a,b=math.ceil(u),math.ceil(v)
                for j in range(b,math.ceil(v+fh)):
                    for i in range(a,math.ceil(u+fw)):
                        atlas[y+j,x+i]=tex[(j-b)%64,(i-a)%64]
            x+=aw;row=max(row,ah)
    def chunk(kind,data):
        return struct.pack('>I',len(data))+kind+data+struct.pack('>I',zlib.crc32(kind+data))
    png=b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',512,512,8,6,0,0,0))
    png+=chunk(b'IDAT',zlib.compress(b''.join(b'\0'+r.tobytes() for r in atlas),9))+chunk(b'IEND',b'')
    data=dict(entity='The Soul Sovereign',minecraft='1.21.1',neoforge='21.1.250',pixels_per_block=16,
              texture_size=[512,512],atlas_png_base64=base64.b64encode(png).decode(),palette=palette,
              emissive_materials=sorted(glowing),
              visibility='Apply each node visible flag (defaults true) at bind and each pose visible override at animation time.',
              coordinates='Native ModelPart local px, +Y down, front -Z, ground y=24. Right arm -X. Rotations XYZ radians, composed Z Y X.',
              bake='Add root as a child of MeshDefinition.getRoot(). Recursively addOrReplaceChild(name, builder, PartPose.offsetAndRotation(pivot,rotation_rad)). For each cube use texOffs(u,v).addBox(origin,size,new CubeDeformation(deformation)). Rotated cubes already have their own pivot nodes. LayerDefinition.create(mesh,512,512).',
              render='Draw opaque first, translucent carapace second. Embedded PNG alpha supplies shell opacity. Emissive materials can be redrawn full-bright.',
              animations={'semantics':'Key poses are additive to bind pose. Interpolate rotation_delta_rad and pivot_delta linearly from idle to the named key. Exposed holds for 6.5 s. Restore bind pose before evaluating a new frame.','key_poses':poses},
              counts=dict(parts=len(list(walk(tree))),cubes=sum(len(p['cubes']) for p in walk(tree))),tree=tree)
    (OUT/'soul_sovereign_blueprint.json').write_text(json.dumps(data,indent=2,ensure_ascii=False,default=lambda o:o.item())+'\n')
    print(data['counts'])
if __name__=='__main__':
    OUT.mkdir(parents=True,exist_ok=True)
    blueprint()
    sheet1()
    sheet2()
    sheet3()

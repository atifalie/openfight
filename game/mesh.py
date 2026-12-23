"""Generate the original OpenFight carbine and its articulated parts. +Z points forward."""
import numpy as np,struct,math
from math import sin,cos,pi
import sys,subprocess
if len(sys.argv)==1:
 for idx in range(5):subprocess.run([sys.executable,__file__,str(idx)],check=True)
 sys.exit()
weapon=int(sys.argv[1])
name=['kestrel','wasp','hammer','lynx','viper'][weapon]
verts=[]
part=0
steel=0x373c40; rail=0x24282a; edge=0x606463; void=0x101314; alloy=0x454b4e; tan=0x9b805f; rubber=0x1b1e1d; cloth=0x504e3e; glove=0x38372e
def tri(a,b,c,color,mat=0,ns=None):
 a,b,c=[np.array(k) for k in (a,b,c)]
 n=np.cross(b-a,c-a);n=n/max(np.linalg.norm(n),1e-7)
 for i,v in enumerate((a,b,c)):
  normal=n if ns is None else ns[i]
  verts.append((*v,*normal,*[(color>>k&255)/255 for k in (16,8,0)],part,mat))
def quad(a,b,c,d,color,mat=0):
 tri(a,b,c,color,mat);tri(a,c,d,color,mat)
def profile(x,y,z,w,h,r):
 return [(x+u,y+v,z) for u,v in [(-w+r,-h),(w-r,-h),(w,-h+r),(w,h-r),(w-r,h),(-w+r,h),(-w,h-r),(-w,-h+r)]]
def connect(a,b,col,mat=0):
 for i in range(len(a)):quad(a[i-1],a[i],b[i],b[i-1],col,mat)
def caps(a,b,col,mat=0):
 for i in range(1,len(a)-1):
  tri(a[0],a[i],a[i+1],col,mat);tri(b[0],b[i+1],b[i],col,mat)
def box(x,y,z,w,h,d,col,r=.08,mat=0):
 r=min(r,w*.45,h*.45,d*.45);w/=2;h/=2;d/=2
 a=profile(x,y,z-d,w-r*.33,h-r*.33,r*.68);b=profile(x,y,z-d+r*.33,w,h,r)
 c=profile(x,y,z+d-r*.33,w,h,r);e=profile(x,y,z+d,w-r*.33,h-r*.33,r*.68)
 connect(a,b,col,mat);connect(b,c,col,mat);connect(c,e,col,mat);caps(a,e,col,mat)
def cyl(x,y,z,r,l,col,axis=2,n=16,mat=0):
 def ring(j):
  def pos(t):
   a,b=r*cos(t),r*sin(t)
   return [(x+j,y+a,z+b),(x+a,y+j,z+b),(x+a,y+b,z+j)][axis]
  return [pos(i*2*pi/n) for i in range(n)]
 a,b=ring(-l/2),ring(l/2);connect(a,b,col,mat);caps(a,b,col,mat)
def oval(x,y,z,w,h,d,col,mat=2):
 def node(i,j):
  t=i*pi/10;f=j*2*pi/18
  a,b,c=sin(t)*cos(f),cos(t),sin(t)*sin(f)
  n=np.array([a/w,b/h,c/d]);n/=np.linalg.norm(n)
  return ((x+w*a,y+h*b,z+d*c),n)
 for i in range(10):
  for j in range(18):
   a,b,c,e=node(i,j),node(i+1,j),node(i+1,j+1),node(i,j+1)
   for group in [(a,b,c),(a,c,e)]:tri(*[k[0] for k in group],col,mat,[k[1] for k in group])
def hood(z,d,w,h,t,col):
 a=profile(0,0,z,w,h,.85);b=profile(0,0,z+d,w,h,.85)
 c=profile(0,0,z,w-t,h-t,.63);e=profile(0,0,z+d,w-t,h-t,.63)
 connect(a,b,col);connect(c,e,rail);connect(a,c,col);connect(b,e,col)
# Loft continuous finger cross sections along a flexed grip
def digit(points,radii,base):
 pts=np.array(points,dtype=float);loops=[]
 for k,p in enumerate(pts):
  tangent=pts[min(k+1,len(pts)-1)]-pts[max(k-1,0)];tangent/=np.linalg.norm(tangent)
  side=np.cross(tangent,[0,0,1]);side/=max(np.linalg.norm(side),1e-6)
  up=np.cross(side,tangent)
  loop=[]
  for j in range(14):
   a=j*pi/7;n=cos(a)*side+sin(a)*up
   loop.append((p+radii[k]*n,n))
  loops.append(loop)
 for k,(a,b) in enumerate(zip(loops,loops[1:])):
  for j in range(14):
   color=base if k not in (3,7) else 0x181917
   for group in ((a[j-1],a[j],b[j]),(a[j-1],b[j],b[j-1])):
    tri(*[p[0] for p in group],color,2,[p[1] for p in group])
if weapon<3:
 # Upper, stock, rear hinge, machined top rail
 box(0,-6.6,29,4.85,5.1,26,steel,.72)
 box(0,-9.3,32,4.3,3.1,21,rail,.55)
 cyl(0,-7,12,1.87,12,rail);box(0,-7.6,10,4.5,5,8,rubber,.76)
 for z in (15,15.6,16.3,18,39,41,43,44):cyl(0,-6.7,z,2.27,.38,alloy)
 box(0,-3.97,38 if weapon==1 else 43,3.52,.62,42 if weapon==1 else 52,rail)
 for z in np.arange(17,59 if weapon==1 else 69,.98):box(0,-3.52,z,3.5,.45,.65,alloy,.12)
 box(0,-5.8,18,6.6,1.2,2.3,rail,.28)
 for side in (-1,1):
  x=side*2.44
  box(x,-6.45,29,.14,2.12,13,void)
  box(x*1.02,-5.25,30,.22,.27,16,edge)
  box(x*1.01,-8.3,31,.22,.35,18,alloy)
  for z in (19,22,37,40):
   cyl(x,-7.92,z,.36,.28,edge,0,10);cyl(x*1.065,-7.92,z,.19,.09,void,0,6)
 def pipe(z,d,r,t,col):
  def loop(at,r):return [(r*cos(i*pi/24),r*sin(i*pi/24),at) for i in range(48)]
  a,b,c,e=loop(z,r),loop(z+d,r),loop(z,r-t),loop(z+d,r-t)
  connect(a,b,col);connect(c,e,void);connect(a,c,alloy);connect(b,e,col)
 muzzle=[81.8,69,94][weapon]
 if weapon==0:
  # Floating fore-end with vent slots, heat shield, muzzle
  cyl(0,-6.5,61,1.13,38,rail)
  box(0,-6.48,56.2,4.82,5.22,25.4,tan,.91,5)
  for z in np.arange(46,68,2.3):
   for sign in (-1,1):
    box(sign*2.416,-5.5,z,.07,.72,1.81,void,.03)
    box(sign*2.416,-7.4,z,.07,.61,1.81,rail,.03)
  for z in (44,45,66,68):box(0,-6.5,z,4.99,5.4,.42,rail,.18)
  for z,r,l in [(69,1.69,1.2),(72,1.23,.7),(76,1.45,1),(79,1.52,5.6)]:
   cyl(0,-6.5,z,r,l,steel)
  for z in (77,78.4,79.8,81.1):cyl(0,-6.5,z,1.56,.39,void)
  # Holographic optic with open aperture, beveled edges, battery dial and mount
  box(0,-3.04,29,7,1.1,9,rail,.24)
  box(0,-2.56,29,6.4,.66,7.82,steel,.15)
  hood(26,5.4,3.43,2.71,.64,steel)
  hood(25.87,.17,3.36,2.64,.15,edge);hood(25.8,.27,2.91,2.19,.23,rubber)
  hood(30.82,.64,2.79,2.06,.19,void)
  for i in (-1,1):
   cyl(i*2.45,-2.83,24.46,.35,.22,edge);cyl(i*2.45,-2.83,24.32,.195,.1,void,2,6)
   cyl(i*3.53,-1.03,28.2,1.16,.71,rail,0,22)
   for j in range(16):
    a=j*pi/8;box(i*3.73,-1.03+1.14*cos(a),28.2+1.14*sin(a),.58,.16,.16,alloy)
   cyl(i*3.95,-1.03,28.2,.9,.14,steel,0,22)
  box(0,-2.82,24.37,2.7,.53,.36,void)
  for j in range(5):box(-.75+j*.38,-2.82,24.16,.24,.21,.04,0x98c5a1,mat=3)
 elif weapon==1:
  # Compact stamped upper, vented front sleeve and open reflex sight
  box(0,-6.4,51,5.15,5.7,18,0x4d524f,.78)
  box(0,-5.1,41,5.65,2.24,13,0x4b534c,.38)
  for side in (-1,1):
   for i in range(7):
    box(side*2.58,-5.89,44.8+2.18*i,.13,1.68,1.08,void,.04)
   box(side*2.61,-7.7,53,.24,.54,12,rail)
   box(side*2.66,-6.14,38,.4,1.16,7,0x8a714c)
  cyl(0,-6.5,64,2.02,10,rail,2,24)
  for z in range(60,70,2):cyl(0,-6.5,z,2.15,.42,alloy,2,24)
  box(0,-2.89,29,6.5,1.53,6.4,rail,.28)
  hood(26,1.7,3.17,2.47,.36,0x52594f)
  hood(25.86,.21,3.12,2.42,.11,edge)
  for sign in (-1,1):
   box(sign*3.1,-1.98,27,.63,2.43,3.4,0x363b37)
   cyl(sign*2.39,-2.81,25.65,.38,.45,edge)
   cyl(sign*2.39,-2.81,25.39,.21,.15,rail,2,6)
  box(0,-2.72,25.46,1.2,.25,.25,0x9bce86,mat=3)
 else:
  # Heavy precision chassis with a tubular optic and bronze clamping rings
  box(0,-6.9,55,6.6,6.45,27,0x605646,.86)
  for sign in (-1,1):
   box(sign*3.31,-6,52,.26,1.5,18,rail)
   for j in range(10):box(sign*3.52,-6.02,44+j*1.74,.38,1.42,.69,0x6e6758)
  cyl(0,-6.5,80,1.93,28,rail,2,28)
  for z in (69,70,73,86,87,89,91,93):cyl(0,-6.5,z,2.1,.69,alloy,2,24)
  box(0,-3.4,33,6,2.24,19,rail,.36)
  pipe(25.7,18,3.35,.58,steel)
  for z in (25.38,26,27,30,31.3,38,39.3,42,43):pipe(z,.66,3.58,.82,0x736854 if z in (30,38) else rail)
  for i in range(28):
   a=i*pi/14;box(3.47*cos(a),3.47*sin(a),27,.31,.34,2,alloy)
  cyl(0,3.61,32.5,1.77,2.16,rail,1,24)
  cyl(0,4.5,32.5,1.89,.69,0x70624c,1,28)
  for i in (-1,1):cyl(3.44*i,0,33,1.64,2.3,rail,0,24)
 # Mag well, grip and trigger
 box(0,-10.8,39,4.69,5.2,8.45,steel,.58)
 box(0,-13.1,39,5.04,.85,9,rail,.25)
 box(0,-14,24,3.9,9,5.3,rubber,.72)
 box(0,-13.18,30,1.45,.57,9.6,rail);box(0,-11.32,30,.56,2.9,.65,steel)
 # Wrap seam, coarse fabric ribs, sight housing trim, rail screws, machined recesses
 for i in range(12 if weapon==0 else 0):
  z=52+i*1.04
  box(0,-6.52,z,5.08,5.67,.97,0x896a46 if i%3 else 0x7b6146,.4,5)
 for sign in (-1,1):
  for j in range(6 if weapon==0 else 0):
   z=25.7+j*1.22
   box(sign*3.47,1.19,z,.1,.38,.68,rail,.04)
  for j in range(13 if weapon==0 else 0):
   box(sign*3.408,-.76,26.5+j*.33,.13,1.41,.135,alloy,.05)
  for j in range(4):
   x=sign*(1.28+.22*j)
   box(x,-2.8,24.4,.09,.28,.07,0x939181,.02)
  for j in range(5):
   cyl(sign*2.504,-9.82,36.27+j*1.21,.22,.15,rail,0,10)
  for z in (24.9,30,32.8):
   cyl(sign*3.24,-3.12,z,.34,.84,alloy,0,16)
   cyl(sign*3.69,-3.12,z,.21,.09,void,0,6)
 for j in range(6):
  z=17.9+j*.98
  cyl(0,-3.274,z,.23,.03,rail,1,10)
 box(0,-4.89,16,4.65,.9,.48,steel,.14)
 for j in range(14):box(-2.01+j*.31,-4.89,15.73,.12,.76,.09,rail,.035)
 for sign in (-1,1):
  box(sign*2.42,-5.79,17.91,1.3,.91,2.41,steel,.22)
  for j in range(6):box(sign*(1.97+j*.21),-5.8,16.68,.09,.72,.1,void,.035)
 part=1
 if weapon==0:
  box(0,-18.2,39,4.25,14.8,7.62,0x444843,.47)
  for i in range(5):box(0,-14.9-i*2.15,39,4.5,.45,7.85,rail,.16)
  for side in (-1,1):
   for off in (-2,0,2):box(side*2.13,-19.2,39+off,.25,11,.58,rail)
  box(0,-25.6,39,4.66,1.1,8.25,rubber,.29)
 elif weapon==1:
  box(0,-19.1,39,3.8,17.4,5.86,0x272b2b,.52)
  for k in range(10):box(0,-14.2-k*1.31,39,3.97,.23,6,0x505554)
  box(0,-27.65,39,4.34,1.2,6.52,0x786544,.21)
 else:
  box(0,-16,39,4.98,9.98,8.4,0x76684f,.61)
  for off in (-2,0,2):
   for side in (-1,1):box(side*2.5,-16.85,39+off,.2,6.54,.67,rail)
  box(0,-20.9,39,5.46,.91,8.88,rail)
 part=2
 for i in (-1,1):
  box(i*2.51,-6.44,31,.24,1.54,8.9,0x787870,.1);box(i*2.74,-6.25,29,.53,.65,2.4,rail)
 box(0,-4.39,16,6.9,.76,1.2,steel,.2)
 part=3
 oval(-2.8,-8.5,53.8,3.09,3.54,5.48,0x30302a)
 oval(-4.8,-10.42,51.52,3.8,3.3,4.21,0x393a31)
 for i in range(4):
  z=50.72+i*2.02;rise=[-.5,.19,.4,.11][i]
  digit([(-4.28,-9.18,z),(-3,-9.74,z),(-1.5,-10.01,z),(-.4,-10.05,z),(.01,-10.05,z),(1.5,-9.94,z),(2.62,-9.43,z),(3.18,-8.6,z),(3.23,-8.32,z),(3.28,-7.42+rise,z),(3.15,-6.81+rise,z),(3.04,-6.48+rise,z)],[.95,1.15,1.02,.94,.86,1,.94,.84,.78,.87,.59,.06],0x34342e)
  oval(-4.65,-8.33,z,1.12,1.66,.96,0x21231e)
  oval(-5.48,-8.29,z,.52,1.25,.74,0x35362e)
  for j in range(4):box(-5.84,-9.15+j*.48,z-.58,.09,.29,.08,0x90836b,.024,2)
 digit([(-4.55,-8.65,51),(-4.18,-7.79,51.8),(-3.9,-6.35,52.5),(-3.69,-5.75,53.1),(-3.62,-5.43,53.5),(-3.4,-4.33,54.3),(-2.81,-3.58,55.34),(-2.46,-3.34,55.92),(-2.19,-3.25,56.06),(-1.62,-3.6,56.9),(-.94,-3.65,57.42),(-.72,-3.71,57.63)],[1.28,1.46,1.43,1.37,1.21,1.34,1.32,1.2,1.12,1.16,.79,.07],0x33342a)
 oval(-5.88,-10.93,50.14,3.48,3.4,3.14,0x22241e)
 # Wrist closure, elastic bindings and stitching on the back of the glove
 for j in range(8):
  z=50.3+j*.92
  box(-5.78,-9.7,z,.18,.19,.56,0x88795c,.05,2)
 for j in range(3):
  z=52.5+j*.99
  oval(-4.3,-6.53,z,.59,.96,.54,0x242621)
 part=4
 def sleeve(t):
  x=-6-24*t;y=-11.8-12*t;z=51-34*t
  a=[]
  for j in range(24):
   u=j*pi/12
   r=4.13+2.43*t+.37*sin(39*t+2*sin(u*2+11*t))+.19*cos(7*u+9*t)+(.26 if .08<t<.16 else 0)
   a.append((x+r*cos(u)*.84,y+r*sin(u),z-r*cos(u)*.56))
  return a
 for i in range(64):
  t=i/64
  a,b=sleeve(t),sleeve((i+1)/64)
  col=0x494837 if i>9 else 0x222420
  if i in (1,3,5,9,10,11):col=0x171815
  if i in (6,7,8):col=0x35342d
  def norm(v,j):
   u=j*pi/12;return (.84*cos(u),sin(u),-.56*cos(u))
  for j in range(24):
   color=0x2d3027 if j in (7,18) and i>9 else col
   p1,p2,p3,p4=a[j-1],a[j],b[j],b[j-1]
   n0,n1=norm(t,j-1),norm(t,j)
   def drape(n,t,j):
    slope=.29*cos(39*t+2*sin(j*pi/6+11*t))
    return np.array(n)+np.array([.56,.33,.82])*slope
   n0,n1=drape(n0,t,j-1),drape(n1,t,j)
   tri(p1,p2,p3,color,4,[n0,n1,n1]);tri(p1,p3,p4,color,4,[n0,n1,n0])

else:
 # Pistol frames use the same camera units as the long guns.
 big=weapon==4
 back=34
 front=58 if big else 53
 muzzle=front+1.2
 finish=0x939590 if big else 0x383f44
 frame=0x292b2c if big else 0x615748
 part=0
 # Frame, beavertail, dust cover, grip, guard and magazine release
 box(0,-5.55,back+(front-back)/2,3.8,2,front-back-.2,frame,.46)
 box(0,-5.12,34.4,3.85,.78,3.2,frame,.32)
 for i in range(12):
  box(0,-6.22-i*.82,38.9-i*.185,3.7,.94,6.1,frame,.34)
 box(0,-10.6,37.6,3.98,8.7,4.2,rubber,.6,2)
 for x in [-1,1]:
  for i in range(16):box(x*1.986,-7.1-i*.51,37.83,.09,.19,3.4,rail,.04)
  cyl(x*2,-7.2,40.2,.41,.24,steel,0)
  box(x*1.98,-5.48,40.2,.24,.43,3.84,void)
  for j in range(8):box(x*2.11,-5.44,38.75+j*.34,.08,.4,.13,alloy)
 box(0,-10.22,44.6,1.66,.55,6.8,frame,.22)
 box(0,-8.17,47.82,1.66,4.46,.59,frame,.25)
 for i in range(9):box(0,-6.47-i*.34,43.35-.55*sin(i*.38),.8,.47,.56,rail,.14)
 for i in range(4):box(0,-6.67,front-1.26-i*.91,3.26,.42,.56,steel)
 # Barrel, recoil spring and exposed chamber
 cyl(0,-2.93,front-6.5,1.02,15,void,n=32)
 cyl(0,-2.93,front+.52,1.09,.45,alloy,n=32)
 cyl(0,-4.31,front-.22,.43,1.14,steel)
 part=2
 width=4.14 if big else 3.88
 box(0,-3.04,(back+front)/2,width,3.66,front-back,finish,.6)
 box(0,-3.12,back-.12,2.91,2.86,.32,rail,.43)
 box(0,-3.03,back-.32,2.36,2.37,.21,steel,.34)
 for j in range(6):box(0,-2.23-j*.33,back-.44,1.82,.08,.07,void)
 for side in [-1,1]:
  for j in range(9 if big else 7):
   z=back+.64+j*.57
   box(side*width*.5,-3.04,z,.12,2.69,.27,rail,.04)
   box(side*(width*.5+.055),-3.04,z+.13,.065,2.64,.064,edge,.02)
  for j in range(5):box(side*width*.5,-3.1,front-1-j*.6,.1,2.2,.28,rail,.04)
  box(side*width*.5,-3.2,front-8.3,.08,.59,4.45,rail)
  for j in range(8):box(side*(width*.5+.05),-3.2,front-9.9+j*.4,.04,.24,.17,0xc9b88e)
  box(side*1.38,-1.36,(back+front)/2,.12,.09,front-back-.55,edge)
 box(.22,-1.23,43.8,2.4,.22,5.1,void)
 box(.22,-1.12,43.8,2.14,.17,4.66,0x806641 if big else alloy)
 for i in range(3):box(0,-1.21,front-2.9-i*1.22,1.42,.12,.78,rail if big else steel)
 # Notched rear sight and luminous front blade
 box(0,-1.05,35.5,3.63,.47,1.85,void)
 for side in [-1,1]:
  box(side*1.13,-.5,35.5,1.13,1.05,1.57,rail,.16)
  cyl(side*1.11,-.39,34.69,.165,.09,0xe5dfaf,n=12,mat=3)
 box(0,-.61,front-1.2,.49,1.13,1.4,rail)
 cyl(0,-.27,front-1.92,.155,.08,0x8affae,n=12,mat=3)
 if big:
  box(0,-4.88,34.1,1.28,1.22,2.9,void)
  cyl(0,-4.56,32.48,.68,1.22,alloy,0)
 part=1
 box(0,-11.43,37.3,2.96,10,4.6,steel,.28)
 box(0,-16.61,37.3,4.33,.86,6.28,rubber,.31)
 box(0,-17.05,37.3,3.61,.2,5.24,edge)
 for j in range(7):cyl(-1.49,-7.5-j*1.15,37.35,.28,.12,void,0)
 # Supporting hand wraps around the grip and moves with the magazine.
 part=3
 oval(-3.14,-11.46,37,2.68,4.18,4.44,glove)
 digit([(-4.6,-11,37),(-4.1,-9.35,38),(-3.54,-8.1,39.4),(-2.99,-7.14,41),(-2.7,-6.93,42.45),(-2.67,-6.83,43.7),(-2.66,-6.94,44.23)],[1.37,1.46,1.28,1.2,1.05,.83,.07],glove)
 for j in range(3):
  y=-11.54-1.4*j
  digit([(-4.36,y,37.6),(-4.47,y,39.6),(-3.87,y,41),(-2.91,y,41.52),(-1.2,y,41.9),(.86,y,41.72),(1.8,y,41.31),(2.5,y,40.65),(2.58,y,40.48)],[.85,.92,.9,.78,.85,.83,.78,.56,.08],0x414034)
  oval(-5.19,y,38.71,.78,.71,1.33,0x20221e)
 part=4
 for i in range(31):
  def wrist(k):
   f=k/31;r=3.12+2.05*f+.25*sin(f*40)
   return [(-4.4-13*f+r*cos(t*pi/16),-13.45-13*f+r*sin(t*pi/16),36.5-24*f-.42*r*(cos(t*pi/16)+sin(t*pi/16))) for t in range(32)]
  connect(wrist(i),wrist(i+1),cloth if i>6 else 0x202320,4)
 part=5
 pistol_hand=len(verts)
part=5
oval(2,-14,24,3.7,5.2,4.3,glove)
for i in range(4):
 y=-11.38-i*1.59;z=25.75
 digit([(2.7,y,z-1),(2.24,y,z+.31),(1.44,y,z+.86),(.89,y,z+1.04),(.68,y,z+1.06),(-.12,y,z+1.08),(-1.59,y,z+.96),(-2.41,y,z+.66),(-2.53,y,z+.49),(-2.85,y,z-.66),(-2.81,y,z-1.34),(-2.68,y,z-1.65)],[.89,1,.91,.78,.73,.86,.87,.79,.75,.8,.6,.045],0x34342d)
def right(t,j):
 u=j*pi/24
 radius=3.6+2.4*t+.27*sin(33*t+2.3*sin(u*2.1+7*t))+.14*cos(6*u+6*t)
 n=np.array([cos(u)*.85,sin(u),cos(u)*.55-.31*sin(u)])
 n=n/np.linalg.norm(n)
 return np.array([3.6+17*t,-15.2-13*t,22-24*t])+radius*n,n
for i in range(48):
 for j in range(48):
  a,b,c,d=right(i/48,j),right(i/48,j+1),right((i+1)/48,j+1),right((i+1)/48,j)
  col=0x414335 if i>6 else 0x1b1c1b
  for group in ((a,b,c),(a,c,d)):tri(*[k[0] for k in group],col,4,[k[1] for k in group])
if weapon>=3:
 for k in range(pistol_hand,len(verts)):
  v=list(verts[k]);v[1]+=3.27;v[2]+=14.3;verts[k]=tuple(v)
part=6
cyl(0,0,0,.46,2.99,0xd8a346);cyl(0,0,-1.42,.51,.12,0x9d7434)
# Reflective glass drawn after opaque surfaces
part=0
if weapon<3:
 lens=profile(0,0,26.23,2.79,2.09,.55) if weapon!=2 else [(2.78*cos(i*pi/24),2.78*sin(i*pi/24),26.23) for i in range(48)]
 for i in range(1,len(lens)-1):tri(lens[0],lens[i],lens[i+1],0xffffff,6)
part=7
# Smoke quad reuses the muzzle transform
for u,v in [(-1,-1),(1,-1),(1,1),(-1,-1),(1,1),(-1,1)]:
 verts.append((0,-6.5 if weapon<3 else -2.93,muzzle,u,v,0,1,1,1,8,8))
# Last two triangles form a translucent camera-facing flash, anchored to the barrel end.
for u,v in [(-1,-1),(1,-1),(1,1),(-1,-1),(1,1),(-1,1)]:
 verts.append((0,-6.5 if weapon<3 else -2.93,muzzle,u,v,0,1,1,1,7,7))
# Deduplicate attributes for indexed rendering while preserving draw order
v=np.round(np.asarray(verts,dtype='<f4'),5)
v[v==0]=0
unique,indices=np.unique(v,axis=0,return_inverse=True)
assert len(unique)<65536 and np.isfinite(v).all()
assert np.allclose(unique[indices.reshape(-1)],v)
with open('assets/'+name+'.mesh','wb') as f:
 f.write(struct.pack('<II',len(unique),len(v)))
 f.write(unique.astype('<f4').tobytes());f.write(indices.astype('<u2').tobytes())
print(name,len(verts)//3,'triangles',len(unique),'unique vertices of',len(v))

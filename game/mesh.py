"""Generate the original OpenFight carbine and its articulated parts. +Z points forward."""
import numpy as np,struct,math
from math import sin,cos,pi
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
# Upper, stock, rear hinge, machined top rail
box(0,-6.6,29,4.85,5.1,26,steel,.72)
box(0,-9.3,32,4.3,3.1,21,rail,.55)
cyl(0,-7,12,1.87,12,rail);box(0,-7.6,10,4.5,5,8,rubber,.76)
for z in (15,15.6,16.3,18,39,41,43,44):cyl(0,-6.7,z,2.27,.38,alloy)
box(0,-3.97,43,3.52,.62,52,rail)
for z in np.arange(17,69,.98):box(0,-3.52,z,3.5,.45,.65,alloy,.12)
box(0,-5.8,18,6.6,1.2,2.3,rail,.28)
for side in (-1,1):
 x=side*2.44
 box(x,-6.45,29,.14,2.12,13,void)
 box(x*1.02,-5.25,30,.22,.27,16,edge)
 box(x*1.01,-8.3,31,.22,.35,18,alloy)
 for z in (19,22,37,40):
  cyl(x,-7.92,z,.36,.28,edge,0,10);cyl(x*1.065,-7.92,z,.19,.09,void,0,6)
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
# Mag well, grip and trigger
box(0,-10.8,39,4.69,5.2,8.45,steel,.58)
box(0,-13.1,39,5.04,.85,9,rail,.25)
box(0,-14,24,3.9,9,5.3,rubber,.72)
box(0,-13.18,30,1.45,.57,9.6,rail);box(0,-11.32,30,.56,2.9,.65,steel)
# Wrap seam, coarse fabric ribs, sight housing trim, rail screws, machined recesses
for i in range(12):
 z=52+i*1.04
 box(0,-6.52,z,5.08,5.67,.97,0x896a46 if i%3 else 0x7b6146,.4,5)
for sign in (-1,1):
 for j in range(6):
  z=25.7+j*1.22
  box(sign*3.47,1.19,z,.1,.38,.68,rail,.04)
 for j in range(13):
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
box(0,-18.2,39,4.25,14.8,7.62,0x444843,.47)
for i in range(5):box(0,-14.9-i*2.15,39,4.5,.45,7.85,rail,.16)
for side in (-1,1):
 for off in (-2,0,2):box(side*2.13,-19.2,39+off,.25,11,.58,rail)
box(0,-25.6,39,4.66,1.1,8.25,rubber,.29)
part=2
for i in (-1,1):
 box(i*2.51,-6.44,31,.24,1.54,8.9,0x787870,.1);box(i*2.74,-6.25,29,.53,.65,2.4,rail)
box(0,-4.39,16,6.9,.76,1.2,steel,.2)
part=3
# Support glove and cuff
oval(-2.6,-8.32,54,3.31,3.72,5.5,glove)
for i in range(4):
 oval(1.42,-9.23,50.85+2.04*i,2.26,1.34,1.12,glove)
 oval(2.71,-7.82,50.85+2.04*i,1.02,1.86,1.02,cloth)
oval(-2.89,-5.94,54,1.48,1.62,4.39,cloth)
oval(-1.9,-4.04,55,1.58,1.22,3.21,glove)
for i in range(4):oval(-4.72,-8.62,51.1+i*1.85,1.27,1.92,.92,rubber)
oval(-5.35,-10.7,52,3.49,3.4,4.14,cloth)
# Reinforced knuckles, cuff, leather panels and contrast stitching
for i in range(4):
 z=51.1+i*1.85
 oval(-5.51,-8.54,z,.73,1.54,.8,0x292821,2)
 oval(-5.93,-8.47,z,.41,1.21,.62,0x171916,2)
 for j in range(4):
  box(-5.99,-9.37+j*.53,z-.54,.12,.3,.09,0x90836b,.03,2)
for i in range(3):
 oval(-3.93,-5.46,51.9+i*1.31,.51,.81,.73,0x23231c)
oval(-4.34,-6.41,54.2,.62,1.08,2.56,0x282a23)
oval(-5.93,-10.52,50.32,3.69,3.12,2.9,0x272720)
part=4
def sleeve(t):
 x=-6-24*t;y=-11.8-12*t;z=51-34*t
 a=[]
 for j in range(24):
  u=j*pi/12
  r=4.16+2.55*t+.32*sin(44*t+2*sin(u*2+11*t))+.15*cos(7*u+9*t)
  a.append((x+r*cos(u)*.84,y+r*sin(u),z-r*cos(u)*.56))
 return a
for i in range(64):
 t=i/64
 a,b=sleeve(t),sleeve((i+1)/64)
 col=0x494837 if i>9 else 0x222420
 if i in (1,3,8,10,11):col=0x111310
 def norm(v,j):
  u=j*pi/12;return (.84*cos(u),sin(u),-.56*cos(u))
 for j in range(24):
  color=0x2d3027 if j in (7,18) and i>9 else col
  p1,p2,p3,p4=a[j-1],a[j],b[j],b[j-1]
  n0,n1=norm(t,j-1),norm(t,j)
  tri(p1,p2,p3,color,4,[n0,n1,n1]);tri(p1,p3,p4,color,4,[n0,n1,n0])

part=5
oval(2,-14,24,3.7,5.2,4.3,glove)
for i in range(4):oval(-.78,-11.6-i*1.49,25.6,2.65,1.05,1.5,cloth)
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
for i in range(4):
 oval(-2.31,-11.6-i*1.49,25.6,1.28,.81,1.4,0x25251f)
 oval(-2.85,-11.6-i*1.49,24.6,.73,.59,.92,0x1b1d18)

part=6
cyl(0,0,0,.46,2.99,0xd8a346);cyl(0,0,-1.42,.51,.12,0x9d7434)
# Reflective glass drawn after opaque surfaces
part=0
lens=profile(0,0,26.23,2.79,2.09,.55)
for i in range(1,len(lens)-1):tri(lens[0],lens[i],lens[i+1],0xffffff,6)
part=7
# Last two triangles form a translucent camera-facing flash, anchored to the barrel end.
for u,v in [(-1,-1),(1,-1),(1,1),(-1,-1),(1,1),(-1,1)]:
 verts.append((0,-6.5,81.8,u,v,0,1,1,1,7,7))
np.asarray(verts,dtype='<f4').tofile('assets/carbine.mesh')
print(len(verts)//3,'triangles')

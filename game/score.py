import wave,numpy as np,subprocess
rng=np.random.default_rng(81)
sr=32000
def write(name,x):
 with wave.open('build/'+name+'.wav','wb') as f:
  f.setparams((1,2,sr,0,'NONE','NONE'));f.writeframes((np.tanh(x)*30000).astype('<i2').tobytes())
 subprocess.run(['ffmpeg','-loglevel','error','-y','-i','build/'+name+'.wav','-c:a','libvorbis','-q:a','5','assets/'+name+'.ogg'],check=True)
def tone(f,t):return np.sin(2*np.pi*f*t)
t=np.arange(sr)/sr
for i,f in enumerate([900,1460,460,210,155,3200,660,125]):
 x=(tone(f*.18,t)+tone(f*.63,t)*.4+np.sin(2*np.pi*f*(1-np.exp(-t*19))/19)*1.3+rng.normal(size=sr)*[.4,.25,.9,1.8,.5,.25,.1,1.2][i])*np.exp(-t*[14,24,7,6,4,19,8,6][i])
 if i==6:x=sum(tone(h,t)*.35 for h in [392,494,587,784])*np.exp(-t*4)
 write('fx'+str(i),x)
beat=.48;N=int(sr*beat*64);mix=np.zeros(N)
def add(at,x):
 idx=(int(at*sr)+np.arange(len(x)))%N
 mix[idx]+=x
for i in range(64):
 f=[55,41.203,65.406,49][(i//8)%4]
 if i%8==0:
  u=np.arange(int(sr*beat*8))/sr
  add(i*beat,sum(tone(f*m,u)*.063 for m in [2,3,4,6,8.01])*np.sin(np.pi*u/u[-1])**.5)
 add(i*beat,.6*np.sin(2*np.pi*(46*t+4*(1-np.exp(-t*44))))*np.exp(-12*t))
 if i%4==2:add(i*beat,(rng.normal(size=sr)*.25+.22*tone(180,t))*np.exp(-t*17))
 for d in [0,.5]:
  add((i+d)*beat,.27*tone(f,t)*np.exp(-t*9))
  add((i+d+.25)*beat,rng.normal(size=sr)*.085*np.exp(-t*65))
  n=f*[4,6,8,12,8,6,12,16][(2*i+int(d*2))%8]
  add((i+d)*beat,(tone(n,t)+.35*tone(2*n,t))*.105*np.exp(-t*6)*(1-np.exp(-t*120)))
write('orbit',mix)
# Original layered transients, reflections, and magazine clicks
for k,base in enumerate([76,103,51]):
 n=rng.normal(size=sr)
 body=np.convolve(n,np.ones(29)/5.4,'same')
 tail=np.convolve(n,np.ones(77)/9,'same')
 x=1.55*n*np.exp(-110*t)+1.32*body*np.exp(-t*(29+k*2))+.85*np.sin(6.283*(base*t+2.3*(1-np.exp(-72*t))))*np.exp(-t*29)+tail*.32*np.exp(-t*(8 if k!=1 else 15))
 for a,s in [(.043,.22),(.091,.115),(.166,.065),(.24,.04)]:x+=s*np.roll(x,int(sr*a))
 write('fx'+str(k),x)
for index,clicks in enumerate([[(0,560),(.063,211)],[(0,364),(.051,810)],[(0,260),(.089,620)]]):
 x=t*0
 for a,f in clicks:
  x+=np.roll((rng.normal(size=sr)*.52+.31*tone(f,t)+.22*tone(f*3.71,t))*np.exp(-t*92),int(a*sr))
 write("fx"+str(index+8),x[:sr//4])
# Short, layered transients and pitch-dependent reflections for each loadout.
for k,(base,decay,tailTime) in enumerate([(82,28,7.8),(121,43,12.4),(59,21,5.4)]):
 n=rng.normal(size=sr)
 def band(width):
  return np.convolve(n,np.hanning(width)/np.sqrt(width*.38),'same')
 thud=np.sin(2*np.pi*(base*t+3.8*(1-np.exp(-58*t))))
 shot=(n-band(8)*.28)*1.7*np.exp(-128*t)+(.96*band(24)+.77*thud)*np.exp(-t*decay)+.47*band(76)*np.exp(-t*tailTime)
 for off,gain in [(.037,.24),(.079,.11),(.133,.07),(.226,.055)]:
  shot+=np.roll(shot,int(sr*off))*gain
 shot+=np.roll((tone(985+93*k,t)*.25+n*.26)*np.exp(-92*t),int(sr*(.071 if k!=1 else .045)))
 write('fx'+str(k),shot)
 for j,tones in enumerate([[(0,448),(.055,227)],[(0,285),(.037,731)],[(0,244),(.089,583)]]):
  clip=t*0
  for off,f in tones:
   f*=[1,1.32,.78][k]
   clip+=np.roll((n*.33+band(10)*.43+tone(f,t)*.42+tone(f*3.81,t)*.15)*np.exp(-t*(75-8*k)),int(sr*off))
  write('fx'+str(8+3*k+j),clip[:sr//4])

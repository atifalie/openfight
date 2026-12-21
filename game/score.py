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

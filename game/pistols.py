import wave,numpy as np,subprocess
rng=np.random.default_rng(81)
sr=32000
def write(name,x):
 with wave.open('build/'+name+'.wav','wb') as f:
  f.setparams((1,2,sr,0,'NONE','NONE'));f.writeframes((np.tanh(x)*30000).astype('<i2').tobytes())
 subprocess.run(['ffmpeg','-loglevel','error','-y','-i','build/'+name+'.wav','-c:a','libvorbis','-q:a','5','assets/'+name+'.ogg'],check=True)
def tone(f,t):return np.sin(2*np.pi*f*t)
t=np.arange(sr)/sr
for k,base in enumerate([154,88]):
 noise=rng.normal(size=sr)
 punch=np.sin(2*np.pi*(base*t+1.6*(1-np.exp(-145*t))))
 low=np.convolve(noise,np.hanning(36)/3.7,'same')
 shot=(noise*1.86*np.exp(-165*t)+(.91*low+1.25*punch)*np.exp(-(41-17*k)*t)+.27*low*np.exp(-(13-5*k)*t))
 for sec,volume in [(.041,.26),(.086,.12),(.171,.068)]:shot+=np.roll(shot,int(sr*sec))*volume
 shot+=np.roll((noise*.39+tone(1870-k*375,t)*.32)*np.exp(-107*t),int(sr*.073))
 write('fx'+str(17+k),shot)
 for j,f in enumerate([490,670,1270]):
  click=(noise*.34+tone(f-k*90,t)*.55+tone(f*2.25,t)*.2)*np.exp(-t*(93-13*j))
  write('fx'+str(19+k*3+j),(click+np.roll(click,int(sr*(.028+.022*j)))*.55)[:sr//4])

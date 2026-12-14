import sys,subprocess,numpy as np,os
mode,src,dst=sys.argv[1],sys.argv[2],sys.argv[3]
raw=subprocess.run(['ffmpeg','-v','error','-i',src,'-ac','1','-ar','44100','-f','f32le','-'],capture_output=True,check=True).stdout
a=np.frombuffer(raw,np.float32).copy(); SR=44100
if mode=='step':   # one-shot at a fixed loudness (vanilla step files sit near -30 dB RMS)
    nz=np.where(np.abs(a)>10**(-55/20))[0]; a=a[nz[0]:nz[-1]+1]
    fade=min(int(0.06*SR),len(a)//4); a[-fade:]*=np.linspace(1,0,fade)**2; a[:32]*=np.linspace(0,1,32)
    target=float(sys.argv[4]) if len(sys.argv)>4 else -30.0
    # loudness of the body (ignore the quiet tail) so short and long clips match
    act=a[np.abs(a)>np.abs(a).max()*0.05]
    a*=10**(target/20)/np.sqrt(np.mean(act**2))
    if np.abs(a).max()>0.89: a*=0.89/np.abs(a).max()
elif mode=='loop':   # seamless loop: crossfade the tail over the head (equal power)
    x=float(sys.argv[4]) if len(sys.argv)>4 else 1.5
    n=int(x*SR); t=np.linspace(0,np.pi/2,n)
    head,tail=a[:n],a[-n:]
    a=np.concatenate([tail*np.cos(t)+head*np.sin(t), a[n:-n]])
    a*=0.89/np.abs(a).max()
elif mode=='oneshot':
    nz=np.where(np.abs(a)>10**(-60/20))[0]; a=a[nz[0]:nz[-1]+1]
    fade=min(int(0.3*SR),len(a)//4); a[-fade:]*=np.linspace(1,0,fade)**2; a[:64]*=np.linspace(0,1,64)
    a*=0.89/np.abs(a).max()
os.makedirs(os.path.dirname(dst),exist_ok=True)
subprocess.run(['ffmpeg','-v','error','-y','-f','f32le','-ar','44100','-ac','1','-i','-','-c:a','libvorbis','-q:a','5',dst],input=a.astype(np.float32).tobytes(),check=True)

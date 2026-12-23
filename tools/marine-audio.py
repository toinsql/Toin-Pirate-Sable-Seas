"""Rebuild from the two Commons files in build/. Requires numpy and ffmpeg."""
from pathlib import Path
import subprocess as sp
import numpy as np

rate = 32000
out = Path("src/main/resources/assets/sableseas/sounds")
rng = np.random.default_rng(808)
def read(name):
    pcm = sp.check_output(["ffmpeg","-v","error","-i","build/"+name+".ogg","-ac","1",
                           "-ar",str(rate),"-f","f32le","-"])
    return np.frombuffer(pcm,"<f4")

def band(x, lo, hi):
    f = np.fft.rfftfreq(len(x),1/rate)
    gain = 1/np.sqrt((1+(lo/np.maximum(f,1))**6)*(1+(f/hi)**4))
    y = np.fft.irfft(np.fft.rfft(x)*gain,n=len(x))
    return y/y.std()

def loop(record,start,seconds,lo,hi,fade=4):
    n = seconds*rate
    k = fade*rate
    x = band(record[start*rate:start*rate+n+k],lo,hi)
    # Equal power crossfade at the wrap point, preserving the original waveform on both sides.
    a = np.arange(k)*np.pi/(2*k)
    y = x[:n].copy()
    y[:k] = x[n:]*np.cos(a)+x[:k]*np.sin(a)
    return y

def save(name,x,rms):
    y = .89*np.tanh(x*rms/(.89*x.std()))
    sp.run(["ffmpeg","-v","error","-y","-f","f32le","-ar",str(rate),"-ac",
            str(1 if y.ndim==1 else y.shape[1]),"-i","-","-c:a","libvorbis","-q:a","4",
            str(out/(name+".ogg"))],input=y.astype("<f4").tobytes(),check=True)
    print(name,round(len(y)/rate,2),round(20*np.log10(y.std()),1),round(abs(y).max(),2))

water = read("Waves")
fjord = read("Oceanwavescrushing")
# A diffuse stereo bed. Independent close ripples over the same low swell.
swell = loop(water,32,31,46,480)
save("open_sea", np.column_stack([.64*swell+.71*loop(water,i,31,140,5100)
                                   for i in (4,180)]),.117)
save("surf",loop(fjord,6,53,62,10500,6),.145)
save("bow_wash",.8*loop(water,64,19,90,9200)+.61*loop(water,202,19,370,10500),.142)
save("submerged_sea",loop(water,10,17,38,247)+.2*loop(water,249,17,310,790),.13)
# A short impact chosen at the leading edge of three separate swashes.
for i,start in enumerate([8,72,92]):
    wave=water[(start-1)*rate:(start+2)*rate]
    peak=np.argmax(np.mean(wave.reshape(-1,640)**2,axis=1))*640
    t=np.arange(rate*2)/rate
    x=water[(start-1)*rate+peak-3200:][:len(t)]
    save("bow_hit"+str(i+1),band(x,67,8200)*(1-np.exp(-t*48))*np.exp(-t*2.15)*(1-t/2),.097)
# Stick-slip impulses excite a handful of damped plank resonances.
for i in range(4):
    x=np.zeros(rate*3)
    t=np.arange(int(rate*.19))/rate
    modes=np.array([86,148,298,426,736,1290])*rng.uniform(.79,1.27)
    for j in range(2+i%2):
        start=.05+j*.72
        length=rng.uniform(.28,.67)
        at=0
        while at<length:
            u=at/length
            f=modes*(1+.091*np.sin(u*4+j)+.028*rng.normal())
            y=sum(w*np.sin(2*np.pi*h*t)*np.exp(-t*(46+h*.066))
                  for w,h in zip([.72,1,.7,.51,.27,.16],f))
            y+=rng.normal(0,.24,len(t))*np.exp(-t*265)
            k=int((start+at)*rate)
            x[k:k+len(t)]+=y*(.16+np.sin(u*np.pi))**.53*rng.uniform(.15,1.27)
            at+=rng.uniform(.004,.017)+.055*(u-.54)**2
            if rng.random()<.15: at+=rng.uniform(.008,.067)
    save("timber"+str(i+1),band(x[:k+len(t)],68,3500),.091)

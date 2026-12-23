"""Synthesize short sail and rigging cues. Run from the repo root with NumPy and FFmpeg."""
from pathlib import Path
import numpy as np
import subprocess as sp

rate=32000
rng=np.random.default_rng(1972)
out=Path("src/main/resources/assets/sableseas/sounds")

def start(seconds):
    global x
    x=np.zeros(int(rate*seconds))

def burst(at,length,amp,lo,hi,attack,decay,tone=0):
    i=int(at*rate)
    n=min(int(length*rate),len(x)-i)
    if n<2: return
    t=np.arange(n)/rate
    f=np.fft.rfftfreq(n,1/rate)
    gain=1/np.sqrt((1+(lo/np.maximum(f,1))**6)*(1+(f/hi)**6))
    noise=np.fft.irfft(np.fft.rfft(rng.normal(size=n))*gain,n=n)
    y=noise/max(.0001,noise.std())
    if tone:
        y+=np.sin(2*np.pi*t*tone*(1+.28*np.exp(-t*38)))*1.6
    env=(1-np.exp(-t/attack))*np.exp(-t/decay)*np.minimum(1,(length-t)/.025)
    x[i:i+n]+=amp*y*env

def cloth(at,power,size):
    burst(at,.46,power,86,820*size,.007,.073,89*size)
    burst(at+.012,.4,power*.57,520,3900*size,.018,.105)
    for k in range(24):
        burst(at+rng.exponential(.062),.055,power*rng.uniform(.04,.23),310,6200,.001,.01)

def click(at,amp):
    burst(at,.09,amp,340,1900,.00035,.012,415)
    burst(at,.12,amp*.6,110,650,.001,.034,175)

def save(name,volume=.13):
    x[-420:]*=np.linspace(1,0,420)
    y=.86*np.tanh(x*volume/(.86*x.std()))
    sp.run(['ffmpeg','-v','error','-y','-f','f32le','-ar',str(rate),'-ac','1','-i','-',
        '-c:a','libvorbis','-q:a','4',str(out/(name+'.ogg'))],input=y.astype('<f4').tobytes(),check=True)

for i in range(3):
    for opening in [True,False]:
        start(.74)
        burst(0,.73,.52,180,2550,.12,.25)
        for k in range(4):
            pos=k if opening else 3-k
            cloth(.021+.118*k+rng.uniform(-.018,.018),.17+.075*pos,.77+.16*pos)
        save(('unfurl' if opening else 'furl')+str(i+1))
    start(.92)
    burst(.01,.82,.54,65,1300,.07,.14)
    cloth(.02,.59,.77)
    cloth(.189+rng.uniform(0,.12),1.04,.87)
    cloth(.42,.36,1.15)
    save('canvas_snap'+str(i+1),.12)
    start(.55)
    burst(.016,.49,.6,270,3300,.06,.14)
    for k in range(5): click(.012+.089*k,.3+rng.uniform(0,.18))
    save('haul'+str(i+1),.115)
start(.54)
cloth(.012,.46,.89)
click(.1,.68)
click(.163,.32)
save('belay')
start(.75)
burst(0,.61,.64,520,6300,.034,.22)
for at in np.cumsum(rng.uniform(.005,.025,26)):
    burst(at,.095,rng.uniform(.21,.86),470,7600,.0001,.012,890)
cloth(.34,.8,.82)
save('canvas_tear')

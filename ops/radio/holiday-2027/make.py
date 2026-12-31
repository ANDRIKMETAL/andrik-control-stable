from PIL import Image,ImageDraw,ImageFont
from pathlib import Path
import math
P=Path(__file__).parent
im=Image.new('RGB',(480,480),'#081520'); d=ImageDraw.Draw(im)
d.rounded_rectangle((7,7,472,472),radius=33,fill='#0a1a27',outline='#e3ba73',width=9)
def text(y,t,size,fill):
 f=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',size)
 d.text((240,y),t,font=f,anchor='mm',fill=fill)
def flake(cx,cy,r):
 for k in range(6):
  a=k*math.pi/3; x=cx+r*math.cos(a);y=cy+r*math.sin(a)
  d.line((cx,cy,x,y),fill='#b5e7f2',width=5)
  for b in (-1,1):
   a2=a+math.pi+b*math.pi/4
   d.line((cx+.65*r*math.cos(a),cy+.65*r*math.sin(a),cx+.65*r*math.cos(a)+r*.26*math.cos(a2),cy+.65*r*math.sin(a)+r*.26*math.sin(a2)),fill='#b5e7f2',width=4)
flake(240,58,32);flake(63,70,20);flake(417,70,20)
text(153,'С НОВЫМ',52,'#f1e7d3')
text(261,'2027',119,'#f6cf79')
text(358,'ГОДОМ!',59,'#f1e7d3')
text(432,'ANDRIK RADIO',25,'#9ccdd8')
im.resize((160,160),Image.Resampling.LANCZOS).save(P/'badge.png')

"""Render the production Video Master shader on a synthetic GLES2 texture."""
import pathlib
import runpy

base=pathlib.Path(__file__).resolve().parent
env=runpy.run_path(str(base/"corner_blur_gles.py"))
env["bind"](env["gl"],("glUniform4f",None,env["si"],*([env["fl"]]*4)))
env["bind"](env["gl"],("glUniform1f",None,env["si"],env["fl"]))
source=(base/"corner_blur_gles.py").read_text()
setup=source[source.index('source = (Path('):source.index('gl.glViewport(0, 0, w, h)')]
setup=setup[setup.index('program = gl.glCreateProgram()'):]
setup=setup.replace('source, re.S','(vertex if identifier=="VERTEX" else fragment), re.S')
env["vertex"]=(base.parent/"code/CornerBlur.java").read_text()
env["fragment"]=(base.parent/"code/MasterEffect.java").read_text()
exec(setup,env)
gl=env["gl"];p=env["program"];w=env["w"];h=env["h"];u=gl.glGetUniformLocation
gl.glUniform4f(u(p,b"uBox"),.2,.25,.68,.75)
gl.glUniform1f(u(p,b"uBlur"),1)
gl.glUniform1f(u(p,b"uLook"),0)
def draw():
    gl.glViewport(0,0,w,h);gl.glDrawArrays(5,0,4)
    pixels=(env["byte"]*(w*h*4))()
    gl.glReadPixels(0,0,w,h,0x1908,0x1401,pixels)
    assert gl.glGetError()==0
    return bytes(pixels)
initial=env["initial"];blur=draw()
outside=[];inside=[]
for j in range(h):
    for i in range(w):
        x,y=(i+.5)/w,(j+.5)/h
        t=4*(j*w+i)
        if x<.2 or x>.68 or y<.25 or y>.75: outside.append(abs(blur[t]-initial[t]))
        if .25<x<.63 and .31<y<.69: inside.append(abs(blur[t]-initial[t]))
assert max(outside)==0 and sum(inside)/len(inside)>40
gl.glUniform1f(u(p,b"uBlur"),0)
assert draw()==initial
gl.glUniform1f(u(p,b"uLook"),1)
assert draw()[0]>initial[0]
print("MASTER GLES PASS: selected region only, unchanged disabled frame, grade applied")

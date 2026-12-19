"""Compile and exercise actual CornerBlur GLES2 shaders, using a synthetic texture."""
import ctypes as c
from pathlib import Path
import os
import re

os.environ.setdefault("EGL_PLATFORM", "surfaceless")
egl, gl = (c.CDLL(lib) for lib in ("libEGL.so.1", "libGLESv2.so.2"))
ip, vp, ui, si, byte, fl = c.POINTER(c.c_int), c.c_void_p, c.c_uint, c.c_int, c.c_ubyte, c.c_float

def bind(lib, signature):
    name, result, *args = signature
    f = getattr(lib, name)
    f.restype, f.argtypes = result, args
    return f

for sig in [
    ("eglGetDisplay", vp, vp), ("eglInitialize", ui, vp, ip, ip),
    ("eglChooseConfig", ui, vp, ip, c.POINTER(vp), si, ip), ("eglBindAPI", ui, ui),
    ("eglCreatePbufferSurface", vp, vp, vp, ip), ("eglCreateContext", vp, vp, vp, vp, ip),
    ("eglMakeCurrent", ui, vp, vp, vp, vp),
]:
    bind(egl, sig)

for sig in [
    ("glCreateShader", ui, ui), ("glShaderSource", None, ui, si, c.POINTER(c.c_char_p), ip),
    ("glCompileShader", None, ui), ("glGetShaderiv", None, ui, ui, ip),
    ("glGetShaderInfoLog", None, ui, si, ip, c.c_char_p), ("glCreateProgram", ui),
    ("glAttachShader", None, ui, ui), ("glLinkProgram", None, ui),
    ("glGetProgramiv", None, ui, ui, ip), ("glUseProgram", None, ui),
    ("glGetAttribLocation", si, ui, c.c_char_p), ("glVertexAttribPointer", None, ui, si, ui, byte, si, vp),
    ("glEnableVertexAttribArray", None, ui), ("glGetUniformLocation", si, ui, c.c_char_p),
    ("glUniform1i", None, si, si), ("glGenTextures", None, si, c.POINTER(ui)),
    ("glBindTexture", None, ui, ui), ("glTexParameteri", None, ui, ui, si),
    ("glTexImage2D", None, ui, si, si, si, si, si, ui, ui, vp), ("glViewport", None, si, si, si, si),
    ("glDrawArrays", None, ui, si, si), ("glReadPixels", None, si, si, si, si, ui, ui, vp), ("glGetError", ui),
]:
    bind(gl, sig)

def ints(*values):
    return (si * len(values))(*values)

d = egl.eglGetDisplay(None)
assert d and egl.eglInitialize(d, None, None)
cfg, n = vp(), si(0)
assert egl.eglChooseConfig(d, ints(0x3033, 1, 0x3040, 4, 0x3024, 8, 0x3023, 8, 0x3022, 8, 0x3021, 8, 0x3038), c.byref(cfg), 1, c.byref(n)) and n.value == 1
assert egl.eglBindAPI(0x30A0)
w, h = 192, 128
surface = egl.eglCreatePbufferSurface(d, cfg, ints(0x3057, w, 0x3056, h, 0x3038))
ctx = egl.eglCreateContext(d, cfg, None, ints(0x3098, 2, 0x3038))
assert surface and ctx and egl.eglMakeCurrent(d, surface, surface, ctx)

source = (Path(__file__).resolve().parents[1] / "code/CornerBlur.java").read_text()
program = gl.glCreateProgram()
for identifier, shader_type in (("VERTEX", 0x8B31), ("FRAGMENT", 0x8B30)):
    match = re.search(r'String ' + identifier + '="""(.*?)"""', source, re.S)
    shader = gl.glCreateShader(shader_type)
    text = c.c_char_p(match.group(1).encode())
    gl.glShaderSource(shader, 1, c.byref(text), None)
    gl.glCompileShader(shader)
    ok, log = si(), c.create_string_buffer(4096)
    gl.glGetShaderiv(shader, 0x8B81, c.byref(ok))
    gl.glGetShaderInfoLog(shader, len(log), None, log)
    assert ok.value, log.value.decode()
    gl.glAttachShader(program, shader)
gl.glLinkProgram(program)
ok = si()
gl.glGetProgramiv(program, 0x8B82, c.byref(ok))
assert ok.value
gl.glUseProgram(program)
p = gl.glGetAttribLocation(program, b"aPosition")
assert p >= 0
vertices = (fl * 16)(-1, -1, 0, 1, 1, -1, 0, 1, -1, 1, 0, 1, 1, 1, 0, 1)
gl.glVertexAttribPointer(p, 4, 0x1406, 0, 0, vertices)
gl.glEnableVertexAttribArray(p)
tex = ui()
gl.glGenTextures(1, c.byref(tex))
gl.glBindTexture(0x0DE1, tex)
for prop, val in ((0x2800, 0x2601), (0x2801, 0x2601), (0x2802, 0x812F), (0x2803, 0x812F)):
    gl.glTexParameteri(0x0DE1, prop, val)
initial = bytes(v for j in range(h) for i in range(w) for v in (0xff*((i+j)%2),)*3 + (255,))
gl.glTexImage2D(0x0DE1, 0, 0x1908, w, h, 0, 0x1908, 0x1401, c.create_string_buffer(initial))
sampler = gl.glGetUniformLocation(program, b"uFrame")
assert sampler >= 0
gl.glUniform1i(sampler, 0)
gl.glViewport(0, 0, w, h)
gl.glDrawArrays(5, 0, 4)
out = (byte * (w*h*4))()
gl.glReadPixels(0, 0, w, h, 0x1908, 0x1401, out)
assert gl.glGetError() == 0
deltas = [(i, j, abs(out[4*(j*w+i)]-initial[4*(j*w+i)])) for j in range(h) for i in range(w)]
inside = [delta for i, j, delta in deltas if (i+.5)/w < .17 and (j+.5)/h > .91]
outside = [delta for i, j, delta in deltas if (i+.5)/w >= .19 or (j+.5)/h <= .88]
assert sum(inside)/len(inside) > 40 and max(outside) == 0
print(f"PASS: actual GLES2 program; mean change in mask {sum(inside)/len(inside):.1f}/255, max outside {max(outside)}")

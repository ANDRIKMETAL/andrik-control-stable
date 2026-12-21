package com.andrikmetal.eyelocal;

/** Original ES 2 fragment bodies: one compiled, mode-specific branch and at most nine texture samples. */
final class MontageVideoFxShader {
 private MontageVideoFxShader(){}
 static final String VERTEX="""
  attribute vec4 aPosition;
  varying vec2 vUv;
  void main() {
    gl_Position = aPosition;
    vUv = aPosition.xy * 0.5 + 0.5;
  }
  """;
 private static final String HEADER="""
  #ifdef GL_FRAGMENT_PRECISION_HIGH
  precision highp float;
  #else
  precision mediump float;
  #endif
  varying vec2 vUv;
  uniform sampler2D uInput;
  uniform float uAmount;
  """;
 private static final String COMMON="""
  const float TAU = 6.28318530718;
  float luma(vec3 x) { return dot(x, vec3(0.2126, 0.7152, 0.0722)); }
  vec3 sat(vec3 x, float strength) { return mix(vec3(luma(x)), x, strength); }
  vec3 contrast(vec3 x, float k) { return (x - 0.26) * k + 0.26; }
  vec3 at(vec2 p) { return texture2D(uInput, clamp(p, vec2(0.0), vec2(1.0))).rgb; }
  float grain(vec2 p) {
    vec3 q = fract(vec3(p.x, p.y, p.x) * vec3(0.1031, 0.1013, 0.11369));
    q += dot(q, q.yzx + 19.19);
    return fract((q.x + q.y) * q.z);
  }
  void main() {
    vec4 inputColor = texture2D(uInput, vUv);
    vec3 base = inputColor.rgb;
    vec3 fx = base;
  """;
 private static final String COLOR_FOOTER="""
    gl_FragColor = vec4(max(vec3(0.0), mix(base, fx, uAmount)), inputColor.a);
  }
  """;
 // Actual geometric warps: intensity controls displacement, not a dissolve of the old and new frames.
 private static final String WARP_FOOTER="""
    gl_FragColor = vec4(max(vec3(0.0), fx), inputColor.a);
  }
  """;
 static String fragment(int mode){
  int id=MontageVideoFxPolicy.safeMode(mode);
  if(id==MontageVideoFxPolicy.NONE)throw new IllegalArgumentException("No-op FX needs no shader");
  return HEADER+(MontageVideoFxPolicy.usesTexel(id)?"uniform vec2 uTexel;\n":"")+
   (MontageVideoFxPolicy.usesTime(id)?"uniform float uTime;\n":"")+COMMON+body(id)+(id>=MontageVideoFxPolicy.BREATHE&&id<=MontageVideoFxPolicy.TWIST?WARP_FOOTER:COLOR_FOOTER);
 }
 private static String body(int id){
  return switch(id){
   case MontageVideoFxPolicy.NOIR->"""
    float gray = luma(base);
    fx = vec3((gray - 0.24) * 1.30 + 0.21);
    """;
   case MontageVideoFxPolicy.SEPIA->"""
    float gray = luma(base);
    fx = (gray * 0.91 + 0.041) * vec3(1.19, 0.93, 0.63);
    """;
   case MontageVideoFxPolicy.GOLD->"""
    float highlights = smoothstep(0.20, 0.82, luma(base));
    fx = sat(base, 1.13) * vec3(1.10, 1.00, 0.82)
      + vec3(0.050, 0.021, 0.0) * (0.50 + highlights * 0.50);
    """;
   case MontageVideoFxPolicy.ICE->"""
    float shade = 1.0 - smoothstep(0.16, 0.80, luma(base));
    fx = sat(base, 0.83)*vec3(0.82, 1.01, 1.15) + vec3(0.005, 0.016, 0.067)*shade;
    """;
   case MontageVideoFxPolicy.TEAL_ORANGE->"""
    float light = smoothstep(0.14, 0.64, luma(base));
    vec3 toneBias = mix(vec3(-0.027, 0.032, 0.034), vec3(0.089, 0.027, -0.033), light);
    fx = contrast(sat(base, 0.90), 1.08) + toneBias;
    """;
   case MontageVideoFxPolicy.BLEACH->"""
    float gray = luma(base);
    fx = contrast(mix(vec3(gray), base, 0.30), 1.32);
    fx += vec3(max(0.0, gray - 0.56) * 0.12);
    """;
   case MontageVideoFxPolicy.PURPLE->"""
    float gray = luma(base);
    vec3 tint = mix(vec3(0.17, 0.055, 0.36),vec3(1.25, 0.57, 1.12),smoothstep(0.05,0.82,gray));
    fx = mix(base * vec3(1.12,0.77,1.34), tint*gray+vec3(0.028,0.0,0.046), 0.50);
    """;
   case MontageVideoFxPolicy.FOREST->"""
    float gray = luma(base);
    fx = sat(base, 0.80) * vec3(0.91,1.09,0.75)
      + vec3(0.006,0.045,0.012)*(1.0-smoothstep(0.28,0.81,gray));
    """;
   case MontageVideoFxPolicy.MOON->"""
    float gray = luma(base);
    fx = mix(vec3(gray),base,0.55) * vec3(0.50,0.65,0.95)+vec3(0.0,0.007,0.020);
    """;
   case MontageVideoFxPolicy.CROSS_PROCESS->"""
    vec3 x = max(base, vec3(0.0));
    vec3 curved = vec3(pow(x.r,0.78), pow(x.g,1.12), pow(x.b,0.86));
    fx = contrast(curved*vec3(1.00,1.05,0.73)+vec3(0.024,-0.010,0.065),1.12);
    """;
   case MontageVideoFxPolicy.FADED->"""
    fx = sat(base,0.64)*vec3(0.88,0.82,0.73) + vec3(0.091,0.080,0.079);
    """;
   case MontageVideoFxPolicy.VIGNETTE->"""
    vec2 delta = (vUv - 0.5) * vec2(1.0, 0.95);
    float edge = smoothstep(0.18, 0.71, length(delta));
    fx = base * (1.0 - 0.70 * edge);
    """;
   case MontageVideoFxPolicy.GRAIN->"""
    vec2 pixel = floor(vUv * vec2(600.0, 356.0));
    float speck = grain(pixel) - 0.5;
    float drift = 0.86 + 0.14 * sin(uTime * TAU / 4.0 + grain(pixel+0.19) * TAU);
    float shade = 0.47 + 0.53*(1.0-smoothstep(0.25, 0.90,luma(base)));
    fx = base + vec3(speck * drift * shade * 0.092);
    """;
   case MontageVideoFxPolicy.COLOR_FRINGE->"""
    vec2 delta = (vUv - 0.5)*uTexel*(5.0+13.0*uAmount);
    fx = vec3(at(vUv+delta).r, base.g, at(vUv-delta).b);
    """;
   case MontageVideoFxPolicy.POSTER->"""
    float levels = mix(11.0, 4.5, uAmount);
    vec3 normalizedColor = max(vec3(0.0), base);
    vec3 perceptual = sqrt(normalizedColor);
    vec3 quantized = floor(perceptual * levels + 0.30) / levels;
    fx = quantized*quantized;
    """;
   case MontageVideoFxPolicy.MOSAIC->"""
    float px = mix(4.0, 24.0, uAmount);
    vec2 cell = uTexel * px;
    vec2 center = (floor(vUv / cell) + 0.5) * cell;
    fx = at(center);
    """;
   case MontageVideoFxPolicy.SOFT->"""
    vec2 d = uTexel * (1.0 + 2.8 * uAmount);
    vec3 around = at(vUv+d*vec2(1.0, 0.0))+at(vUv+d*vec2(-1.0,0.0))
      +at(vUv+d*vec2(0.0,1.0))+at(vUv+d*vec2(0.0,-1.0));
    vec3 corners = at(vUv+d)+at(vUv-d)+at(vUv+d*vec2(-1.0,1.0))+at(vUv+d*vec2(1.0,-1.0));
    fx = base*0.25 + around*0.125 + corners*0.0625;
    """;
   case MontageVideoFxPolicy.SHARP->"""
    vec2 d = uTexel * 1.6;
    vec3 neighborhood = 0.25 * (at(vUv + vec2(d.x,0.0))+at(vUv-vec2(d.x,0.0))
       +at(vUv+vec2(0.0,d.y))+at(vUv-vec2(0.0,d.y)));
    vec3 detail = clamp(base - neighborhood,vec3(-0.14),vec3(0.14));
    fx = base + 1.09 * detail;
    """;
   case MontageVideoFxPolicy.GLOW->"""
    vec2 d = uTexel * (2.5 + 6.0*uAmount);
    vec3 n = (at(vUv+d)+at(vUv-d)+at(vUv+vec2(d.x,-d.y))+at(vUv+vec2(-d.x,d.y))) * 0.25;
    fx = base + max(n - 0.32, vec3(0.0)) * vec3(0.23,0.18,0.12);
    """;
   case MontageVideoFxPolicy.INK->"""
    vec2 d = uTexel * 2.0;
    float gx=luma(at(vUv+vec2(d.x,0.0)))-luma(at(vUv-vec2(d.x,0.0)));
    float gy=luma(at(vUv+vec2(0.0,d.y)))-luma(at(vUv-vec2(0.0,d.y)));
    float edge = smoothstep(0.055, 0.34, length(vec2(gx,gy)));
    vec3 poster = floor(max(vec3(0.0),base)*7.0+0.40)/7.0;
    fx = mix(poster,vec3(0.025,0.032,0.062),edge*0.90);
    """;
   case MontageVideoFxPolicy.BREATHE->"""
    float breathe = 0.5 - 0.5*cos(uTime*TAU/5.0);
    float scale = 1.0 + breathe*(0.035+0.071*uAmount);
    fx = at((vUv-0.5)/scale+0.5);
    """;
   case MontageVideoFxPolicy.SWAY->"""
    vec2 path = vec2(sin(uTime*TAU/8.0),cos(uTime*TAU/10.0));
    vec2 q = (vUv-0.5)*0.90 + 0.5 + path*(0.010+0.030*uAmount);
    fx = at(q);
    """;
   case MontageVideoFxPolicy.RIPPLE->"""
    vec2 q = (vUv-0.5)*0.93+0.5;
    q.x += sin(vUv.y*19.0 - uTime*TAU/4.0)*(0.004+0.013*uAmount);
    q.y += cos(vUv.x*17.0 + uTime*TAU/5.0)*(0.003+0.007*uAmount);
    fx = at(q);
    """;
   case MontageVideoFxPolicy.TWIST->"""
    vec2 q = (vUv-0.5)*0.92;
    float weight = 1.0-smoothstep(0.05,0.69,length(q));
    float angle = weight * (0.10+0.26*uAmount)*sin(uTime*TAU/6.0);
    float cs = cos(angle), sn = sin(angle);
    vec2 warped = vec2(cs*q.x-sn*q.y, sn*q.x+cs*q.y);
    fx = at(warped+0.5);
    """;
   case MontageVideoFxPolicy.LIGHT_LEAK->"""
    float wave = 0.5+0.5*sin(uTime*TAU/8.0);
    vec2 p = vec2(-0.16+0.20*wave,0.50+0.31*cos(uTime*TAU/10.0));
    float leak = 1.0-smoothstep(0.02,0.51,length((vUv-p)*vec2(1.0,0.76)));
    fx = base + mix(vec3(0.16,0.014,0.052),vec3(0.21,0.11,0.018),wave)*leak;
    """;
   default->throw new IllegalArgumentException("Unknown video FX");
  };
 }
}

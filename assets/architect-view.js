import * as T from './vendor/three-r170.module.min.js';

const cyan = 0x26dfed, pink = 0xf45caa, amber = 0xffae35, green = 0x52ffa2;
const colors = [cyan, amber, pink];

// The sky stays centred on the camera. All towers and grid lines use the
// world's static mesh batching, while the instruments remain interactive.
export function architectView({mesh, mat, box, torus, cyl, geometry, materials}) {
 const crystal = new T.OctahedronGeometry(1);
 const skyGeo = new T.SphereGeometry(180, 32, 16);
 const sky = new T.ShaderMaterial({
  uniforms: {room: {value: 0}},
  side: T.BackSide, depthWrite: false,
  vertexShader: `
   varying vec3 dir;
   void main(){
    dir=position;
    gl_Position=projectionMatrix*vec4(mat3(viewMatrix)*position,1.);
   }`,
  fragmentShader: `
   uniform float room;
   varying vec3 dir;
   void main(){
    vec3 n=normalize(dir);
    float h=abs(n.y);
    vec3 color=mix(vec3(.045,.048,.16), vec3(.38,.23,.58),exp(-4.*h));
    color+=vec3(.04,.31,.48)*exp(-9.*abs(n.y+.18));
    if(room==1.) color=color.zyx*vec3(1.,1.,1.35);
    if(room==2.) color*=vec3(1.7,.58,1.);
    float d=distance(n,normalize(vec3(.05,.095,1.)));
    color+=vec3(.64,.22,.11)*exp(-3.9*d);
    color=mix(color,vec3(.13,.06,.24),1.-smoothstep(.162,.166,d));
    color+=vec3(1.,.72,.35)*exp(-200.*abs(d-.164));
    color+=vec3(.71,.32,.26)*exp(-360.*abs(d-.19));
    vec2 grid=n.xz/(abs(n.y)+.3)*120.;
    float star=fract(sin(dot(floor(grid),vec2(12.9898,78.233)))*43758.5453);
    color+=step(.987,star)*(1.-smoothstep(.0,.11,length(fract(grid)-.5)))*min(1.,h*3.);
    gl_FragColor=vec4(color,1.);
   }`
 });
 geometry.add(crystal); geometry.add(skyGeo); materials.add(sky);

 return function build(root, s) {
  sky.uniforms.room.value = s.zone;
  const dome = new T.Mesh(skyGeo, sky);
  dome.frustumCulled = false;
  dome.renderOrder = -1;
  root.add(dome);
  const updates = [];
  const block = (...args) => mesh(root, box, ...args);
  const accent = [cyan, amber, pink][s.zone];
  for (const side of [-1, 1]) {
   for (let i = 0; i < 45; i++) {
    const x = side * (19 + (i * 13 % 19)), z = i * 3.5 - 35;
    const top = 2 + Math.sin(i * 68 + side) * 10 + (Math.abs(x) - 19) * .55;
    const w = 1.8 + (i % 5) * .55;
    block(0x12122f, x, top-22, z, w, 44, w);
    block(0x292651, x, top-.7, z, w+.16, .95, w+.16);
    block(i % 4 ? 0x35467b : accent, x, top-.27, z, w+.18, .07, w+.18, .48);
    block(i % 4 ? 0x35467b : accent, x-side*w/2, top-7, z, .045, 10, .09, .48);
    for(let n = 0; n < 7; n++) {
     const tint = (n+i)%5 ? 0x35467b : accent;
     block(tint, x-side*w*.25, top-2-n*.8, z-w/2, w*.28, .09, .05, .48);
    }
   }
  }
  for (const f of s.geo.platforms) {
   if (f.weaponCrate) continue;
   if (f.bridge) {
    const q = s.switches.find(q => q.bridge === f);
    const group = new T.Group(); root.add(group);
    mesh(group, box, 0x16465c, f.x, f.h-.3, f.z, f.w, .6, f.d);
    const rungs = [];
    for (let j = 0; j < 10; j++)
     rungs.push(mesh(group, box, cyan, f.x, f.h+.02, f.z-5.4+j*1.2, f.w-.4, .035, .08, .68));
    for (const side of [-1,1])
     mesh(group, box, cyan, side*(f.w/2-.06), .02, f.z, .12, .05, f.d, .65);
    updates.push(t => {
     group.visible = !f.gone;
     if (group.visible) rungs.forEach((r,j) => {
      r.scale.z = .08 + .7 * Math.max(0, 1-Math.abs((t-(q.openedAt ?? -2))*10-j)*.55);
     });
    });
    continue;
   }
   const edge = f.high ? cyan : f.guarded || f.secret ? amber : f.arena ? pink : 0x9176fa;
   const tile = f.high ? 0x154863 : f.guarded ? 0x593043 : 0x222447;
   block(tile, f.x, f.h-.3, f.z, f.w, .6, f.d);
   block(0x10122c, f.x, f.h-1, f.z, f.w-.6, 1, f.d-.6);
   for (const k of [-1,1]) {
    block(edge, f.x+k*(f.w/2-.08), f.h+.014, f.z, .11, .04, f.d, .55);
    block(edge, f.x, f.h+.014, f.z+k*(f.d/2-.08), f.w, .04, .11, .55);
    block(edge, f.x, f.h-.33, f.z+k*f.d/2, f.w*.68, .06, .04, .55);
   }
   for (let i = 2; i < f.w; i+=2) block(0x404675, f.x-f.w/2+i, f.h+.004, f.z, .022, .01, f.d);
   for (let i = 2; i < f.d; i+=2) block(0x404675, f.x, f.h+.004, f.z-f.d/2+i, f.w, .01, .022);
  }
  // Each note has its own silhouette and colour. Meshes are grouped
  // so the scenery batcher won't freeze an animated element.
  for (const q of s.switches) {
   if (s.zone === 0) {
    for (const pad of q.pads) {
     const group = new T.Group(); root.add(group);
     group.position.set(pad.x, pad.h, pad.z);
     const color = colors[pad.symbol];
     mesh(group, cyl, 0x11152c, 0, .04, 0, 1.45, .08, 1.45);
     const border = mesh(group, torus, color, 0, .095, 0, 1.35, 1.35, .6, .7);
     border.rotation.x = Math.PI/2;
     const glyph = new T.Group(); group.add(glyph);
     if (pad.symbol === 2) {
      mesh(glyph, torus, color, 0, 0, 0, .65, .65, 1.4, .82);
     } else {
      const n = pad.symbol === 0 ? 4 : 3;
      for (let i = 0; i < n; i++) {
       const angle = Math.PI*(2*i+1)/n, r = .82*Math.cos(Math.PI/n);
       const line = mesh(glyph, box, color, r*Math.sin(angle), r*Math.cos(angle), 0,
        1.64*Math.sin(Math.PI/n)+.08, .13, .13, .82);
       line.rotation.z = -angle;
      }
     }
     const halo = mesh(group, torus, color, 0, .095, 0, 1.15, 1.15, .55, .4);
     halo.rotation.x = Math.PI/2;
     updates.push(t => {
      const current = q.id === s.flags.length;
      const index = q.code.indexOf(pad.symbol);
      const played = q.active || current && index >= 0 && index < s.blocks.step;
      const next = current && q.code[s.blocks.step] === pad.symbol;
      halo.visible = next;
      halo.scale.x = halo.scale.y = 1.05 + .15*Math.sin(t*4);
      border.material = mat(played ? green : color, current || played ? .7 : .1);
      glyph.position.y = played ? .17 : 1.14 + Math.sin(t*2+pad.symbol)*.08;
      glyph.rotation.x = played ? Math.PI/2 : .34;
      glyph.visible = !q.active;
     });
    }
   } else {
    const group = new T.Group(); root.add(group);
    group.position.set(q.x, q.h, q.z);
    const shard = s.zone === 1, color = shard ? amber : cyan;
    const core = mesh(group, crystal, color, 0, 1.4, 0, .46, .84, .46, .48);
    const ring = mesh(group, torus, color, 0, 1.4, 0, 1, 1, .6, .66);
    const base = mesh(group, torus, color, 0, .08, 0, 1.15, 1.15, .45, .66);
    base.rotation.x = Math.PI/2;
    if (!shard) {
     for (const k of [-1,1]) mesh(group, box, 0x494171, k*.95, .65, 0, .27, 1.3, .45);
    }
    updates.push(t => {
     group.visible = !blocksFinished(s,q);
     const locked = q.guarded && s.living.length;
     ring.material = mat(locked ? pink : color, .66);
     ring.rotation.z = locked ? Math.PI/4 : 0;
     ring.scale.x = locked ? .52 : 1;
     core.rotation.y = t*1.8;
     ring.position.y = core.position.y = 1.42+.14*Math.sin(t*2);
     ring.rotation.y = Math.sin(t)*.55;
     if (!shard && q.active) {
      ring.visible = core.visible = false;
      base.scale.x = base.scale.y = 1.15+Math.max(0,t-(q.openedAt ?? -2))*18;
     }
    });
   }
  }
  const gate = new T.Group(); root.add(gate);
  gate.position.set(s.exit.x, s.exit.y+1.5, s.exit.z);
  for (let i = 0; i < 4; i++) {
   const a = i*Math.PI/2;
   mesh(gate, box, 0x9071d1, 1.86*Math.sin(a), 1.86*Math.cos(a), 0, 1.1, .18, .24, .38).rotation.z = -a;
  }
  updates.push(t => { gate.rotation.z = t*.35; });
  return t => { for (const update of updates) update(t); };
 };
}

function blocksFinished(s, q) {
 if (s.zone === 1) return q.active || s.exitOpen;
 return s.exitOpen || q.active && s.time - (q.openedAt ?? -2) >= .75;
}

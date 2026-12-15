(() => {
'use strict';
if (window.__ANDRIK_COUNTRY_MAP_R352__) return;
window.__ANDRIK_COUNTRY_MAP_R352__ = true;
const map = document.getElementById('worldMap');
const list = document.getElementById('worldCountries');
if (!map || !list) return;
const runtime = window.__andrikWorldMapRuntime || {};
const fmt = value => new Intl.NumberFormat('ru-RU').format(Math.max(0, Number(value || 0)));
const esc = value => String(value ?? '').replace(/[&<>"']/g, m => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[m]));
const translate = value => runtime.translateCountry ? runtime.translateCountry(value) : String(value || '');
const flag = code => {
const upper = String(code || '').toUpperCase();
if (!/^[A-Z]{2}$/.test(upper)) return '🌍';
return String.fromCodePoint(...[...upper].map(ch => 127397 + ch.charCodeAt(0)));
};
const activeLayer = () => String(window.__andrikEcosystemActiveLayer || map.dataset.ecosystemLayer || 'youtube');
const state = () => { try { return window.andrikEcosystemMap?.state?.() || null; } catch (_) { return null; } };
const selectedButton = () => list.querySelector('.world-country-button.is-selected,.world-country-selected-card.is-selected,[aria-pressed="true"]');
const selectedCountry = () => String(runtime.getSelection?.() || map.dataset.focusCountry || '').trim();
const selectedCode = () => {
 const raw=selectedCountry(), country=raw.toLowerCase();
 const shapes=window.__ANDRIK_COUNTRY_SHAPES_R341__||{};
 const aliases={'украина':'UA','ukraine':'UA','україна':'UA','россия':'RU','russia':'RU','russian federation':'RU','сша':'US','united states':'US','united states of america':'US','германия':'DE','germany':'DE','беларусь':'BY','belarus':'BY','словакия':'SK','slovakia':'SK','чехия':'CZ','czechia':'CZ','австрия':'AT','austria':'AT','индонезия':'ID','indonesia':'ID'};
 if(aliases[country])return aliases[country];
 if(/^[a-z]{2}$/i.test(raw)&&shapes[raw.toUpperCase()])return raw.toUpperCase();
 for(const [code,shape] of Object.entries(shapes)){
  if(country&&(country===String(shape?.name||'').trim().toLowerCase()||country===String(translate(shape?.name||'')).trim().toLowerCase()))return code;
 }
 const code=String(runtime.resolveCountryCode?.(raw)||'').toUpperCase();
 if(/^[A-Z]{2}$/.test(code)&&shapes[code])return code;
 const button=selectedButton();
 let buttonName='';try{buttonName=decodeURIComponent(button?.dataset?.country||'')}catch(_){}
 const direct=String(button?.dataset?.code||'').toUpperCase();
 return (!raw||buttonName===raw)&&/^[A-Z]{2}$/.test(direct)?direct:'';
};
const isDeep = () => document.body.classList.contains('is-country-deep-active') || map.dataset.countryDeep === 'true' || runtime.isDeep?.() === true;
let savedTotal = '';
let savedPeriod = '';
let transitionTimer = 0;
let returningToWorld = false;
function layerRows(s, layer) {
if (!s) return [];
return Array.isArray(s[layer]?.rows) ? s[layer].rows : [];
}
function countryTotal(country, layer) {
const s = state();
if (!s || !country) return 0;
if (layer === 'all') {
const b = s.breakdown instanceof Map ? s.breakdown.get(country) : null;
return Math.max(0, Number(b?.youtube || 0) + Number(b?.site || 0) + Number(b?.instagram || 0) + Number(b?.music || 0) + Number(b?.push || 0));
}
return layerRows(s, layer).filter(row => translate(row?.country || row?.name || '') === country)
.reduce((sum, row) => sum + Math.max(0, Number(row?.value ?? row?.views ?? row?.activeUsers ?? 0)), 0);
}
function weeklyValue(code, layer) {
const detail = window.__andrikEcosystemLayerDetail;
if (!detail || String(detail.layer || '') !== layer) return 0;
const row = (detail.weekly || []).find(item => String(item?.country || '').toUpperCase() === code);
return Math.max(0, Number(row?.value || 0));
}
function pointsFor(country, layer) {
const s = state();
if (!s || !country || layer === 'youtube') return [];
let points = [];
if (layer === 'all') points = Array.isArray(s.all?.points) ? s.all.points : [...(s.site?.points || []), ...(s.instagram?.points || []), ...(s.music?.points || []), ...(s.push?.points || [])];
else points = [...(s[layer]?.points || [])];
const merged = new Map();
for (const point of points) {
const raw=String(point?.country || point?.code || '');
if (translate(raw) !== translate(country) && raw.toUpperCase() !== selectedCode()) continue;
const lat = Number(point?.latitude), lon = Number(point?.longitude);
if (point?.latitude == null || point?.longitude == null || !Number.isFinite(lat) || !Number.isFinite(lon) || Math.abs(lat)>90 || Math.abs(lon)>180) continue;
const city = String(point?.city || '').trim();
const region = String(point?.region || '').trim();
const label = city || region || 'Город / регион';
const key = `${label}|${lat.toFixed(2)}|${lon.toFixed(2)}`;
const prev = merged.get(key) || {lat, lon, value:0, city, region, label};
prev.value += Math.max(0, Number(point?.value || 0));
if (!prev.city && city) prev.city = city;
if (!prev.region && region) prev.region = region;
if (!prev.label || prev.label === 'Город / регион') prev.label = label;
merged.set(key, prev);
}
return [...merged.values()].sort((a,b) => b.value - a.value).slice(0, 30);
}
// Equirectangular display with a 55-degree standard parallel for northern Russia.
const RU_RELIEF_Y_SCALE=1/Math.cos(55*Math.PI/180);
const ruDisplayY=y=>300+(y-300)*RU_RELIEF_Y_SCALE;
function projectPoint(shape, lon, lat) {
let [minx,miny,maxx,maxy] = shape.bbox || [-180,-90,180,90];
if (shape.shifted && lon < 0) lon += 360;
const dx = Math.max(1e-9, maxx - minx), dy = Math.max(1e-9, maxy - miny);
const scale = Math.min(1000/dx, 600/dy) * .88;
const ox = (1000 - dx*scale)/2, oy = (600 - dy*scale)/2;
return [ox + (lon-minx)*scale, 600 - (oy + (lat-miny)*scale)];
}

const cityGeoCache=new Map(),cityGeoPending=new Set();
// Match only actual saved history rows; coordinates describe city centres, never visitors.
const ruCityCentres={
 'москва':[55.7522,37.6156], 'кемерово':[55.3542,86.1043], 'ульяновск':[54.3282,48.3866],
 'оренбург':[51.7671,55.0988], 'владивосток':[43.1056,131.8735],
 'санкт-петербург':[59.9386,30.3141], 'тверь':[56.86,35.89]
};
function mergeRussianHistory(points,rows){
 const normalize=name=>String(window.AndrikCityRu?.localize(name)||name||'').trim().toLowerCase();
 const seen=new Set(points.map(p=>normalize(p.city)));
 const out=points.slice();
 for(const r of rows||[]){
  const key=normalize(r.city), geo=ruCityCentres[key],value=Number(r.opens||0);
  if(!geo||seen.has(key)||!Number.isFinite(value)||value<=0)continue;
  seen.add(key);out.push({city:r.city,region:r.region||'',lat:geo[0],lon:geo[1],value,reference:true,coordinateSource:'public-city-centre'});
 }
 return out;
}
function cityGeoFallback(code,layer){
  if(!['all','site','technical','music'].includes(layer))return null;
  const k=code+'|'+layer, cached=cityGeoCache.get(k);
  if(cached && Date.now()-cached.at<180000)return cached;
  if(!cityGeoPending.has(k)){
    cityGeoPending.add(k);
    const headers={accept:'application/json'};
    try{const key=localStorage.getItem('andrik-comments-admin-key-persistent')||sessionStorage.getItem('andrik-comments-admin-key')||'';if(key&&key!=='__ANDRIK_OWNER_SESSION__')headers.authorization='Bearer '+key}catch(_){}
    const load=async params=>{const r=await fetch('/api/control/country-city-history?'+new URLSearchParams(params),{credentials:'include',cache:'no-store',headers});const d=await r.json();if(!r.ok||!d.ok)throw Error('city geography');return d};
    const normal=load({country:code,map:'1',layer});
    const history=code==='RU'&&layer==='all'?load({country:code,mode:'all',traffic:'all'}):Promise.resolve(null);
    Promise.allSettled([normal,history]).then(([a,b])=>{
      const d=a.status==='fulfilled'?a.value:null;
      const historic=b.status==='fulfilled'?b.value:null;
      let points=Array.isArray(d?.points)?d.points:[];
      if(historic)points=mergeRussianHistory(points,historic.rows);
      cityGeoCache.set(k,{at:Date.now(),points,period:d?.period||'30d',error:!d&&!historic});
    }).catch(()=>cityGeoCache.set(k,{at:Date.now(),points:[],error:true}))
    .finally(()=>{cityGeoPending.delete(k);if(isDeep()&&selectedCode()===code&&(activeLayer()===layer||layer==='all'))requestAnimationFrame(renderCountryMap)});
  }
  return cached||null;
}
// NASA GIBS WMS 1.1.1 geographic projection; local Earth texture is always a fallback.
const reliefWarm=new Map();
function warmRelief(code){
 const shape=(window.__ANDRIK_COUNTRY_SHAPES_R341__||{})[code];if(!shape?.bbox||reliefWarm.has(code))return;
 const images=[];for(let i=0;i<(shape.bbox[2]>180?2:1);i++){const img=new Image();img.decoding='async';img.src='/api/map-relief-v1/'+code+'/'+i+'.jpg';images.push(img)}
 reliefWarm.set(code,images);if(reliefWarm.size>12)reliefWarm.delete(reliefWarm.keys().next().value);
}
function reliefMarkup(shape){
  const [minx,miny,maxx,maxy]=shape.bbox;
  const scale=Math.min(1000/(maxx-minx),600/(maxy-miny))*.88;
  const ox=(1000-(maxx-minx)*scale)/2,oy=(600-(maxy-miny)*scale)/2;
  const x=ox+(-180-minx)*scale,y=600-oy-(90-miny)*scale;
  const width=360*scale,height=180*scale;
  const imageAt=xx=>'<image class="country-relief-image country-relief-fallback" href="/assets/andrik-earth-atmos-2048-20261215.jpg" x="'+xx+'" y="'+y+'" width="'+width+'" height="'+height+'" preserveAspectRatio="none"/>';
  const pieces=[];
  function detail(west,east,shift){
    if(east-west<.001)return;
    const south=Math.max(-90,miny),north=Math.min(90,maxy);
    if(north<=south)return;
    const dx=east-west,dy=north-south;
    const res=Math.min(1536/dx,1024/dy);
    const iw=Math.max(16,Math.round(dx*res)),ih=Math.max(16,Math.round(dy*res));
    const q=new URLSearchParams({SERVICE:'WMS',VERSION:'1.1.1',REQUEST:'GetMap',LAYERS:'BlueMarble_ShadedRelief_Bathymetry',STYLES:'',SRS:'EPSG:4326',BBOX:[west,south,east,north].map(v=>v.toFixed(5)).join(','),WIDTH:String(iw),HEIGHT:String(ih),FORMAT:'image/jpeg'});
    const url='/api/map-relief-v1/'+selectedCode()+'/'+(shift?1:0)+'.jpg';
    const backup='https://gibs.earthdata.nasa.gov/wms/epsg4326/best/wms.cgi?'+q;
    pieces.push('<image class="country-relief-image country-relief-hd" data-relief-key="'+esc(url)+'" data-relief-backup="'+esc(backup)+'" href="'+esc(url)+'" x="'+(ox+(west+shift-minx)*scale)+'" y="'+(600-oy-(north-miny)*scale)+'" width="'+(dx*scale)+'" height="'+(dy*scale)+'" preserveAspectRatio="none"/>');
  }
  detail(Math.max(-180,minx),Math.min(180,maxx),0);
  if(maxx>180)detail(Math.max(-180,minx-360),Math.min(180,maxx-360),360);
  return '<defs><clipPath id="andrik-country-relief-clip"><path clip-rule="evenodd" d="'+shape.path+'"/></clipPath></defs><g clip-path="url(#andrik-country-relief-clip)" pointer-events="none">'+imageAt(x)+(shape.shifted?imageAt(x+width):'')+pieces.join('')+'</g>';
}

// Extrude the actual polygon edges instead of drawing disconnected outlines.
const countryDepthCache = new WeakMap();
function countryYScale(shape,code){
 if(code==='RU')return RU_RELIEF_Y_SCALE;
 if(code==='US'||!shape?.bbox)return 1;
 const [minx,miny,maxx,maxy]=shape.bbox;
 const h=(maxy-miny)*Math.min(1000/Math.max(.000001,maxx-minx),600/Math.max(.000001,maxy-miny))*.88;
 const latitude=(miny+maxy)/2*Math.PI/180;
 return Math.max(1,Math.min(1.65,1/Math.max(.4,Math.cos(latitude)),490/Math.max(1,h)));
}
function countryDepthMarkup(shape,depth=42,shift=5){
 const path=shape.path;
 let memo=countryDepthCache.get(shape);if(!memo){memo=new Map();countryDepthCache.set(shape,memo)}
 const key=depth.toFixed(2)+'|'+shift.toFixed(2);
 if(memo.has(key))return memo.get(key);
 const bands=['','',''];
 for(const ring of path.match(/M[^M]+/g)||[]){
  const points=[...ring.matchAll(/[ML](-?[\d.]+),(-?[\d.]+)/g)].map(m=>[Number(m[1]),Number(m[2])]);
  for(let i=0;i<points.length;i++){
   let [x,y]=points[i], [u,v]=points[(i+1)%points.length];
   const cross=(u-x)*depth-(v-y)*shift;
   if(Math.abs(cross)<.01)continue;
   const band=(v-y)>Math.abs(u-x)*.55?0:(v-y)<-Math.abs(u-x)*.55?2:1;
   if(cross<0){[x,u]=[u,x];[y,v]=[v,y]}
   const f=n=>Number(n.toFixed(2));
   bands[band]+='M'+f(x)+','+f(y)+'L'+f(u)+','+f(v)+'L'+f(u+shift)+','+f(v+depth)+'L'+f(x+shift)+','+f(y+depth)+'Z';
  }
 }
 const markup='<g class="country-mini3d-depth" pointer-events="none"><path class="country-mini3d-shadow" transform="translate('+ (shift+2)+' '+(depth+7)+')" fill-rule="evenodd" d="'+path+'"/><path class="country-mini3d-base" transform="translate('+shift+' '+depth+')" fill-rule="evenodd" d="'+path+'"/>'+bands.map((d,i)=>'<path class="country-mini3d-side country-mini3d-side-'+i+'" d="'+d+'"/>').join('')+'<path class="country-mini3d-rim" transform="translate('+shift+' '+depth+')" fill-rule="evenodd" d="'+path+'"/></g>';
 memo.set(key,markup);return markup;
}
function countryFaceMarkup(shape){
 return '<path class="country-shape-r352" fill-rule="evenodd" d="'+shape.path+'"/>';
}

// Lower 48 as the primary map, Alaska and Hawaii as clearly labelled insets.
function renderUSPanels(shape,markerParts,labelPositions){
 const panels=[
  {id:'main',b:[435,250,520,235],x:10,y:15,w:980,h:435,label:''},
  {id:'ak',b:[48,65,382,174],x:24,y:452,w:265,h:135,label:'Аляска'},
  {id:'hi',b:[145,482,70,53],x:318,y:466,w:145,h:110,label:'Гавайи'}
 ];
 return panels.map(p=>{
  const [bx,by,bw,bh]=p.b,s=Math.min((p.w-12)/bw,(p.h-26)/bh);
  const tx=p.x+(p.w-bw*s)/2-bx*s,ty=p.y+(p.h-26-bh*s)/2-by*s;
  const inside=(x,y)=>x>=bx&&x<=bx+bw&&y>=by&&y<=by+bh;
  const dots=markerParts.filter(m=>inside(m.x,m.y)).map(m=>m.markup).join('');
  const labels=labelPositions.filter(m=>inside(m.mx,m.my)).map(m=>'<text class="country-relief-city-name" x="'+m.x.toFixed(1)+'" y="'+m.y.toFixed(1)+'" text-anchor="middle" style="font-size:'+Math.min(32,23/s).toFixed(1)+'px!important">'+esc(m.text)+'</text>').join('');
  const clip='andrik-us-panel-'+p.id,relief=reliefMarkup(shape).replaceAll('andrik-country-relief-clip','andrik-country-relief-clip-'+p.id);
  return '<defs><clipPath id="'+clip+'"><rect x="'+p.x+'" y="'+p.y+'" width="'+p.w+'" height="'+p.h+'"/></clipPath></defs><g clip-path="url(#'+clip+')"><g transform="translate('+tx+' '+ty+') scale('+s+')">'+countryDepthMarkup(shape,32/s,4/s)+countryFaceMarkup(shape)+relief+'<path class="country-relief-outline" d="'+shape.path+'"/>'+dots+'<g pointer-events="none">'+labels+'</g></g></g>'+(p.label?'<text class="country-us-inset-label" x="'+(p.x+p.w/2)+'" y="'+(p.y+p.h-3)+'" text-anchor="middle">'+p.label+'</text>':'');
 }).join('');
}
function ensureOverlay() {
const stage = map.querySelector('.world-map-stage');
if (!stage) return null;
let overlay = stage.querySelector('.country-map-r352');
if (!overlay) {
overlay = document.createElement('div');
overlay.className = 'country-map-r352';
stage.appendChild(overlay);
}
return overlay;
}
function restoreOverviewLabels(){
const totalNode = document.getElementById('worldMapTotalValue');
const period = document.getElementById('worldMapPeriodR246');
if (savedTotal && totalNode) totalNode.textContent = savedTotal;
if (savedPeriod && period) period.textContent = savedPeriod;
savedTotal=''; savedPeriod='';
}
function finishWorldReturn(){
clearTimeout(transitionTimer);
transitionTimer = 0;
const overlay = map.querySelector('.country-map-r352');
overlay?.classList.remove('is-leaving');
document.body.classList.remove('is-country-returning','is-country-entering');
returningToWorld = false;
if (typeof runtime.goWorld === 'function') runtime.goWorld();
else {
try { runtime.clearSelection?.(); } catch (_) {}
document.body.classList.remove('is-country-deep-active','is-country-focus-active');
delete map.dataset.countryDeep;
delete map.dataset.focusCountry;
map.classList.remove('is-country-focused');
restoreOverviewLabels();
window.dispatchEvent(new CustomEvent('andrik:country-focus-changed',{detail:{focused:false,country:''}}));
}
}
function clearToWorld(){
if (returningToWorld) return;
returningToWorld = true;
const overlay = map.querySelector('.country-map-r352');
document.body.classList.remove('is-country-entering');
document.body.classList.add('is-country-returning');
overlay?.classList.add('is-leaving');
clearTimeout(transitionTimer);
transitionTimer = setTimeout(finishWorldReturn, 18);
}
function startCountryEnter(){
returningToWorld = false;
document.body.classList.remove('is-country-returning');
document.body.classList.add('is-country-entering');
clearTimeout(transitionTimer);
transitionTimer = setTimeout(()=>{
document.body.classList.remove('is-country-entering');
transitionTimer = 0;
}, 280);
}
function renderCountryMap() {
if (!isDeep()) {
delete map.dataset.countryRendered;
const overlay = map.querySelector('.country-map-r352');
if (!overlay) { restoreOverviewLabels(); return; }
// Preserve decoded country imagery while hidden; update only on changed data.
restoreOverviewLabels();
return;
}
const overlay = ensureOverlay();
if (!overlay) return;
const country = selectedCountry();
const code = selectedCode();
const layer = activeLayer();
if (!country || !code) return;
if(overlay.dataset.code&&overlay.dataset.code!==code){delete overlay.dataset.ready;delete map.dataset.countryRendered;}

const totalNode = document.getElementById('worldMapTotalValue');
const period = document.getElementById('worldMapPeriodR246');
if (!savedTotal && totalNode) savedTotal = totalNode.textContent || '';
if (!savedPeriod && period) savedPeriod = period.textContent || '';
const shapes = window.__ANDRIK_COUNTRY_SHAPES_R341__ || {};
const shape = shapes[code];
const weekly = weeklyValue(code, layer);
const total = countryTotal(country, layer);
let points = pointsFor(country, layer);
const fallback=cityGeoFallback(code,layer);
const names={all:'Вся экосистема',site:'Сайт',technical:'Технический трафик',youtube:'YouTube',instagram:'Instagram',music:'Music',push:'Push'};
let sourceNote='';
function appendPoints(data,context=false){
 if(!data?.points?.length)return;
 const seen=new Set(points.map(p=>String(p.city||p.label||'').trim().toLowerCase()));
 for(const p of data.points){
  const key=String(p.city||'').trim().toLowerCase();
  if(!key||seen.has(key)||p.lat==null||p.lon==null||!Number.isFinite(Number(p.lat))||!Number.isFinite(Number(p.lon)))continue;
  seen.add(key);
  points.push({...p,lat:Number(p.lat),lon:Number(p.lon),label:p.city,history:true,context:context||p.reference===true});
 }
 points=points.slice(0,40);
}
appendPoints(fallback);
// Historical markers remain hollow; their source is available in the tooltip.
if(layer!=='all'){
 const context=cityGeoFallback(code,'all');
 appendPoints(context,true);
 if(!points.length&&cityGeoPending.has(code+'|all'))sourceNote='Загрузка городов…';
}
if(!points.length&&!sourceNote)sourceNote=cityGeoPending.has(code+'|'+layer)?'Загрузка городов…':fallback?.error?'География временно недоступна':'Нет сохранённых координат городов';
overlay.dataset.layer = layer;
overlay.dataset.code = code;
const signature = JSON.stringify([code,layer,weekly,total,points.map(p=>[p.lat,p.lon,p.value,p.label||p.city||p.region||'',p.history,p.context]),sourceNote]);
if (overlay.dataset.signature !== signature || !overlay.querySelector('svg')) {
let svg='';
if (shape?.path) {
const max = Math.max(1, ...points.map(p => p.value || 0));
const labelPositions=[],markerParts=[];
const countryScaleY=countryYScale(shape,code);
let dots = points.map((point,index) => {
const [x,rawY] = projectPoint(shape, point.lon, point.lat);
const y=300+(rawY-300)*countryScaleY;
if (!(x >= 0 && x <= 1000 && y >= 0 && y <= 600)) return '';
const r = point.context?9:8 + Math.round((Math.max(0,point.value)/max)*7);
const rawLabel = String(point.label || point.city || point.region || '').trim();
const label = esc(displayCityNameR367(rawLabel));
const valueNumber = Math.max(0, Number(point.value || 0));
const value = fmt(valueNumber);
const hitR = Math.max(22, r + 12);
const text=displayCityNameR367(rawLabel);
const half=Math.min(170,Math.max(28,text.length*(code==='US'?4.5:6.4)));
const labelX=code==='RU'?Math.max(half+44,Math.min(956-half,x)):Math.max(half+7,Math.min(993-half,x));
const labelY=[y-23,y+32,y-49].find(yy=>yy>45&&yy<555&&!labelPositions.some(p=>Math.abs(p.x-labelX)<p.h+half+8&&Math.abs(p.y-yy)<30));
const canLabel=labelPositions.length<12&&Number.isFinite(labelY);
if(canLabel)labelPositions.push({x:labelX,y:labelY,h:half,text,mx:x,my:y});
const caption='';
const markup = `<g class="country-city-marker-r360${point.context?' country-reference-marker':''}" data-scope="${point.context?'reference':'layer'}" data-city="${label}" data-value="${valueNumber}" data-index="${index}" tabindex="0" focusable="true" role="button" aria-label="${label}${point.context?' · история проекта':': '+value+' включений'}">
            <title>${label}${point.context?' · история проекта':': '+value}</title><circle class="country-city-hit-r369" cx="${x.toFixed(1)}" cy="${y.toFixed(1)}" r="${hitR.toFixed(1)}"/>
            <circle class="country-city-halo-r360" cx="${x.toFixed(1)}" cy="${y.toFixed(1)}" r="${(r+11).toFixed(1)}"/>
            <circle class="country-point-r352 country-city-point-r360" cx="${x.toFixed(1)}" cy="${y.toFixed(1)}" r="${r}"/>${caption}
          </g>`;
markerParts.push({x,y,markup});return markup;
}).join('');
if (!dots) dots = '';
const countryViewBox = code === 'RU' ? '35 62 930 490' : '0 0 1000 620';
const labels=labelPositions.map(p=>'<text class="country-relief-city-name" x="'+p.x.toFixed(1)+'" y="'+p.y.toFixed(1)+'" text-anchor="middle">'+esc(p.text)+'</text>').join('');
svg = `<svg viewBox="${countryViewBox}" role="img" aria-label="Карта страны ${esc(country)}">${code==='US'?renderUSPanels(shape,markerParts,labelPositions):`<g${countryScaleY!==1?` transform="translate(0 300) scale(1 ${countryScaleY}) translate(0 -300)"`:''}>${countryDepthMarkup(shape,42/countryScaleY,5)}${countryFaceMarkup(shape)}${reliefMarkup(shape)}<path class="country-relief-outline" fill-rule="evenodd" d="${shape.path}"/></g>${dots}<g pointer-events="none">${labels}</g>`}</svg>
          <div class="country-city-stat-r365" hidden aria-live="polite"></div>`;
} else {
svg = `<svg viewBox="0 0 1000 600" role="img" aria-label="Карта страны ${esc(country)}"><rect x="90" y="80" width="820" height="440" rx="80" fill="rgba(20,58,78,.55)" stroke="#92dbff" stroke-width="4" stroke-dasharray="12 12"/></svg>`;
}
overlay.innerHTML = svg+(!points.length&&sourceNote?'<div class="country-relief-note">'+esc(sourceNote)+'</div>':'')+(shape?.path?'<span class="country-relief-credit">NASA Blue Marble / GIBS</span>':'');
for(const img of overlay.querySelectorAll('image[data-relief-backup]')){
 img.addEventListener('error',()=>{const backup=img.getAttribute('data-relief-backup');if(backup&&img.getAttribute('href')!==backup)img.setAttribute('href',backup)},{once:true});
}
overlay.dataset.signature = signature;
delete overlay.dataset.selectedCity;
}
if(overlay.querySelector('svg')){overlay.dataset.ready='true';map.dataset.countryRendered=code;}
if (totalNode && totalNode.textContent!==fmt(total)) totalNode.textContent = fmt(total);
if (period && period.textContent!==`${country} · ${names[layer]||layer}`) period.textContent = `${country} · ${names[layer]||layer}`;
}
function cityCountWord(value){
const n=Math.abs(Math.trunc(Number(value||0)));
const n10=n%10, n100=n%100;
if(n10===1 && n100!==11) return 'включение';
if(n10>=2 && n10<=4 && !(n100>=12 && n100<=14)) return 'включения';
return 'включений';
}
const CITY_NAMES_R367 = new Map(Object.entries({
'kyiv':'Киев','kiev':'Киев','київ':'Киев','киев':'Киев',
'dnipro':'Днепр','dnepr':'Днепр','dnipropetrovsk':'Днепр','дніпро':'Днепр','днепр':'Днепр',
'odesa':'Одесса','odessa':'Одесса','одеса':'Одесса','одесса':'Одесса',
'mykolaiv':'Николаев','nikolaev':'Николаев','миколаїв':'Николаев','николаев':'Николаев',
'donetsk':'Донецк','донецьк':'Донецк','донецк':'Донецк',
'kharkiv':'Харьков','kharkov':'Харьков','харків':'Харьков','харьков':'Харьков',
'zaporizhzhia':'Запорожье','zaporozhye':'Запорожье','запоріжжя':'Запорожье','запорожье':'Запорожье',
'lviv':'Львов','львів':'Львов','львов':'Львов',
'kherson':'Херсон','херсон':'Херсон',
'mariupol':'Мариуполь','маріуполь':'Мариуполь','мариуполь':'Мариуполь',
'kryvyi rih':'Кривой Рог','krivoy rog':'Кривой Рог','кривий ріг':'Кривой Рог','кривой рог':'Кривой Рог',
'voronezh':'Воронеж','воронеж':'Воронеж',
'moscow':'Москва','moskva':'Москва','москва':'Москва',
'saint petersburg':'Санкт-Петербург','st petersburg':'Санкт-Петербург','санкт-петербург':'Санкт-Петербург',
'rostov-on-don':'Ростов-на-Дону','rostov on don':'Ростов-на-Дону','ростов-на-дону':'Ростов-на-Дону',
'krasnodar':'Краснодар','краснодар':'Краснодар',
'volgograd':'Волгоград','волгоград':'Волгоград',
'kazan':'Казань','казань':'Казань',
'samara':'Самара','самара':'Самара',
'yekaterinburg':'Екатеринбург','ekaterinburg':'Екатеринбург','екатеринбург':'Екатеринбург',
'novosibirsk':'Новосибирск','новосибирск':'Новосибирск',
'kosice':'Кошице','košice':'Кошице','кошице':'Кошице',
'bratislava':'Братислава','братислава':'Братислава'
}));
function displayCityNameR367(raw){
const original=String(raw||'').trim();
if(!original) return 'Город / регион';
const key=original.toLocaleLowerCase('ru').replace(/\s+/g,' ').trim();
return window.AndrikCityRu?.localize(original)||CITY_NAMES_R367.get(key)||original;
}
function flashCityNameR367(marker){
const overlay=marker?.closest?.('.country-map-r352');
const svg=overlay?.querySelector('svg');
const point=marker?.querySelector('.country-city-point-r360');
if(!overlay||!svg||!point) return;
svg.querySelectorAll('.country-city-name-flash-r367').forEach(node=>node.remove());
const city=displayCityNameR367(marker.dataset.city||'');
let x=Number(point.getAttribute('cx')||0);
let y=Number(point.getAttribute('cy')||0)-26;
const vb=svg.viewBox?.baseVal;
if(vb && vb.width>0 && vb.height>0){
const padX=Math.min(70,vb.width*.09);
const padY=Math.min(38,vb.height*.12);
x=Math.max(vb.x+padX,Math.min(vb.x+vb.width-padX,x));
y=Math.max(vb.y+padY,Math.min(vb.y+vb.height-padY,y));
}
const text=document.createElementNS('http://www.w3.org/2000/svg','text');
text.classList.add('country-city-name-flash-r367');
text.setAttribute('x',x.toFixed(1));
text.setAttribute('y',y.toFixed(1));
text.setAttribute('text-anchor','middle');
text.setAttribute('dominant-baseline','central');
text.textContent=city;
svg.appendChild(text);
requestAnimationFrame(()=>text.classList.add('is-visible-r367'));
clearTimeout(overlay.__cityNameHideR367);
overlay.__cityNameHideR367=setTimeout(()=>{
text.classList.remove('is-visible-r367');
text.classList.add('is-hiding-r367');
setTimeout(()=>text.remove(),420);
},2400);
}
function selectCityMarker(marker){
if(!marker) return;
const overlay=marker.closest('.country-map-r352');
if(!overlay) return;
overlay.querySelectorAll('.country-city-marker-r360.is-city-selected-r365')
.forEach(node=>node.classList.remove('is-city-selected-r365'));
marker.classList.add('is-city-selected-r365');
const city=displayCityNameR367(marker.dataset.city||'Город / регион');
const value=Math.max(0,Number(marker.dataset.value||0));
const panel=overlay.querySelector('.country-city-stat-r365');
if(panel){
panel.textContent=marker.dataset.scope==='reference'?`${city} · история проекта`:`${city} · ${fmt(value)} ${cityCountWord(value)}`;
panel.hidden=false;
}
overlay.dataset.selectedCity=city;
overlay.querySelectorAll('.country-city-name-flash-r367').forEach(node=>node.remove());
clearTimeout(overlay.__cityStatHideR368);
clearTimeout(overlay.__cityStatRemoveR368);
if(panel){
panel.classList.remove('is-hiding-r368');
panel.classList.add('is-visible-r368');
overlay.__cityStatHideR368=setTimeout(()=>{
panel.classList.remove('is-visible-r368');
panel.classList.add('is-hiding-r368');
overlay.__cityStatRemoveR368=setTimeout(()=>{
panel.hidden=true;
panel.classList.remove('is-hiding-r368');
},360);
},3000);
}
}
map.addEventListener('click',event=>{
const marker=event.target?.closest?.('.country-city-marker-r360');
if(!marker || !map.contains(marker)) return;
event.preventDefault();
event.stopPropagation();
selectCityMarker(marker);
},true);
map.addEventListener('keydown',event=>{
if(event.key!=='Enter' && event.key!==' ') return;
const marker=event.target?.closest?.('.country-city-marker-r360');
if(!marker || !map.contains(marker)) return;
event.preventDefault();
event.stopPropagation();
selectCityMarker(marker);
},true);
function closeGrowthOverlays(){
const panel = document.getElementById('countryGrowthPanel');
const toggle = document.getElementById('countryGrowthToggle');
const viewport = document.getElementById('analyticsSwipeViewport');
const pane = document.querySelector('.analytics-map-pane');
if (panel && !panel.hidden) panel.hidden = true;
if (toggle) toggle.setAttribute('aria-expanded','false');
document.body.classList.remove('is-country-growth-open');
document.documentElement.classList.remove('is-country-growth-open');
viewport?.classList.remove('is-growth-open');
pane?.classList.remove('is-growth-open');
}
function ensureActionsVisible(){
if (!selectedCountry()) return;
const actions = document.getElementById('mapFocusActions');
if (actions) {
actions.hidden=false;
actions.setAttribute('aria-hidden','false');
actions.classList.add('is-visible');
}
}
window.__andrikRenderCountryNow=renderCountryMap;
let syncFrame=0;
function sync(){ if(syncFrame)return;syncFrame=requestAnimationFrame(()=>{syncFrame=0;closeGrowthOverlays();ensureActionsVisible();renderCountryMap()}); }
window.addEventListener('andrik:country-deep-changed',event=>{
if (event?.detail?.active) {startCountryEnter();renderCountryMap();}
else {
document.body.classList.remove('is-country-entering','is-country-returning');
returningToWorld = false;
}
sync();
});
window.addEventListener('andrik:country-focus-changed',event=>{if(event.detail?.focused){const code=selectedCode();if(code)warmRelief(code)}sync()});
window.addEventListener('andrik:ecosystem-layer-changed',sync);
const syncIfDeep=()=>{ if(isDeep()) sync(); };
window.addEventListener('andrik:country-growth-data',syncIfDeep);
window.addEventListener('andrik:audience-data',syncIfDeep);
window.addEventListener('pageshow',()=>setTimeout(sync,80),{passive:true});
// Recover if a data refresh replaces the map stage while country mode is active.
new MutationObserver(records=>{if(isDeep()&&records.some(r=>[...r.addedNodes].some(n=>n.nodeType===1&&(n.matches?.('.world-map-canvas,.world-map-stage')||n.querySelector?.('.world-map-stage')))))renderCountryMap()}).observe(map,{childList:true,subtree:true});
setTimeout(sync,250);
})();

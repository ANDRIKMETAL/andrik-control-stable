import {createGameShare} from './game-share-r1471.js?v=r1472';
import {createStoryArt,transitionArt,STORY_KEY} from './story-art-r1461.js?v=r1550';

import {buildRuinsWorld,animateRuinsWorld,makeRuinsEnemy,poseRuinsEnemy,makeRuinsBoss,poseRuinsBoss} from './lira-ruins-r1284.js';
import * as T from './vendor/three-r170.module.min.js';
import {material,box,sphere,cylinder,cone,ring,mesh,character,animateCharacter,dog,motorcycle,ship,collectible,crate,barrel,release,bat,animateBat,abyssOctopus,animateOctopus,gripHandlebars,gripRifle} from './lira-models-r1239.js?v=55.00-r1606';
import {buildWorld,moveWorld} from './lira-world-r1190.js?v=55.00-r1239';
const game=window.LiraGame;
window.lira3DBootPromise=game?boot():Promise.reject(new Error('Не загружено игровое ядро'));window.lira3DBootPromise.catch(()=>{});
async function boot(){
const root=document.createElement('div');root.id='lira3dRoot';
root.innerHTML=`<style>#liraMenu.is-levels{align-items:flex-start;padding-top:42px;padding-bottom:42px}#liraMenu.is-levels h1{font-size:32px;margin-bottom:8px}#liraMenu.is-levels .lira3d-help{display:none}#liraLevelList{grid-template-columns:repeat(2,minmax(0,1fr))}#liraLevelList button:last-child{grid-column:auto}#liraMenu .lira3d-menu-content{width:min(1120px,92%);display:grid;grid-template-columns:minmax(300px,38%) minmax(320px,1fr);gap:min(3vw,32px);align-items:center}#liraMenu .lira3d-menu-preview{margin:0;border:1px solid rgba(213,228,238,.28);border-radius:22px;overflow:hidden;box-shadow:0 28px 80px rgba(0,0,0,.42);background:#080d16}#liraMenu .lira3d-menu-preview img{display:block;width:100%;height:100%;aspect-ratio:16/9;object-fit:cover}#liraMenu .lira3d-menu-panel{display:flex;flex-direction:column;align-items:flex-start;gap:0}#liraMenu .lira3d-menu-panel .lira3d-brand,#liraMenu .lira3d-menu-panel h1,#liraMenu .lira3d-menu-panel p,#liraMenu .lira3d-menu-panel .lira3d-menu-actions,#liraMenu .lira3d-menu-panel .lira3d-help,#liraMenu .lira3d-menu-panel .lira3d-edition{width:100%}@media(max-width:920px){#liraMenu .lira3d-menu-content{grid-template-columns:1fr;gap:18px}#liraMenu .lira3d-menu-preview{max-width:min(92vw,720px);justify-self:center}}@media(max-height:500px){#liraMenu.is-levels .lira3d-brand,#liraMenu.is-levels h1,#liraMenu.is-levels #liraMenuText{display:none}#liraMenu .lira3d-menu-preview{display:none}#liraMenu{background:linear-gradient(90deg,rgba(4,7,15,.82),rgba(4,7,15,.70)),url(/assets/dreaming-lira-preview-r1303.webp) center/cover no-repeat}}</style><canvas id="lira3dCanvas" aria-label="Трёхмерный мир Dreaming of Líra" tabindex="0"></canvas><div class="lira3d-vignette"></div><div id="liraSpaceFlash" aria-hidden="true" style="position:absolute;inset:0;z-index:6;pointer-events:none;opacity:0;background:radial-gradient(circle at 48% 50%,rgba(255,255,255,1) 0%,rgba(223,250,255,.98) 18%,rgba(115,221,255,.72) 45%,rgba(25,104,184,.22) 72%,rgba(0,0,0,0) 100%);mix-blend-mode:screen"></div><div class="lira3d-boot-splash" id="liraBootSplash3d" aria-hidden="true"><img src="/assets/dreaming-lira-preview-r1303.webp" alt="Dreaming of Líra"></div>
 <div class="lira3d-top"><div class="lira3d-status"><header>LÍRA <span id="liraLives">♥ 3</span></header><div class="lira3d-bar" role="meter" aria-label="Здоровье" aria-valuemin="0" aria-valuemax="100" id="liraHealth"><i></i></div><div class="lira3d-bar super" role="meter" aria-label="Суперудар" aria-valuemin="0" aria-valuemax="100" id="liraSuper"><i></i></div><div class="lira3d-meta"><span id="liraScore">000000</span><span id="liraStars">★ 0</span></div></div><div class="lira3d-level"><small id="liraChapter"></small><strong id="liraLevel"></strong><span id="liraProgress"></span></div><div class="lira3d-tools"><select class="lira3d-tool" id="liraLang" aria-label="Язык / Language"><option value="ru">RU</option><option value="en">EN</option></select><select class="lira3d-tool" id="liraQuality" aria-label="Качество графики"><option value="auto">Авто</option><option value="high">Высокое</option><option value="low">Экономное</option></select><button class="lira3d-tool" id="liraSound" aria-label="Выключить звук" title="Звук" aria-pressed="true">♪</button><button class="lira3d-tool" id="liraFullscreen" aria-label="Полный экран" title="Полный экран">⛶</button><button class="lira3d-tool" id="liraPause" aria-label="Пауза" title="Пауза">Ⅱ</button></div></div>
 <div class="lira3d-bottom"><span><b>WASD / ↑↓←→</b> движение &nbsp; <b>A</b> прыжок &nbsp; <b>B</b> меч / предмет &nbsp; <b>S</b> супер</span><span><b>◆</b> улучшения в паузе &nbsp; <b>Enter</b> пауза</span></div>
 <div class="lira3d-message" id="liraMessage" role="status"></div><div id="liraCinematic" aria-hidden="true" style="position:absolute;inset:0;z-index:7;pointer-events:none;display:none;align-items:center;justify-content:center;background:linear-gradient(90deg,rgba(5,8,14,.94) 0%,rgba(8,12,18,.88) 40%,rgba(10,15,22,.54) 100%)"><div style="width:min(92vw,1100px);display:grid;grid-template-columns:minmax(260px,42vw) 1fr;gap:min(3vw,34px);align-items:center;padding:min(4vw,34px)"><div style="height:min(52vw,62vh);max-height:72vh;border:2px solid rgba(171,207,232,.5);box-shadow:0 28px 80px rgba(0,0,0,.5);background:#0a1018;overflow:hidden;border-radius:18px"><img id="liraCinematicImg" alt="Dream splash" style="width:100%;height:100%;object-fit:cover;display:block"></div><div><div id="liraCinematicSmall" style="font:600 clamp(13px,1.7vw,18px)/1.2 Arial,sans-serif;letter-spacing:.26em;text-transform:uppercase;color:#9acfe5;margin-bottom:12px">LEVEL SPLASH</div><div id="liraCinematicTitle" style="font:700 clamp(28px,4.7vw,62px)/1.02 Arial,sans-serif;letter-spacing:.05em;text-transform:uppercase;color:#f2f7fb;text-shadow:0 8px 30px rgba(0,0,0,.38)"></div><div id="liraCinematicSub" style="margin-top:16px;font:500 clamp(16px,2.3vw,26px)/1.35 Arial,sans-serif;color:#d3dde7;max-width:28ch"></div></div></div></div><div class="lira3d-boss" id="liraBoss" hidden><span></span><i></i></div>
 <section class="lira3d-menu is-title" id="liraMenu" aria-label="Меню игры"><img class="lira3d-title-art" src="/assets/dreaming-lira-preview-r1303.webp" alt="" aria-hidden="true"><a class="lira3d-home" href="/">← ANDRIK METAL</a><div class="lira3d-menu-content"><figure class="lira3d-menu-preview"><img src="/assets/dreaming-lira-preview-r1303.webp" alt="Dreaming of Líra — мотоциклетная погоня, Океан, Башня и Космос"></figure><div class="lira3d-menu-panel"><div class="lira3d-brand">ANDRIK · SEVEN EXPLORABLE 3D WORLDS</div><h1 id="liraMenuTitle">Dreaming of<em>Líra</em></h1><p id="liraMenuText">История Лиры в семи мирах. В глубине Океана — Восьмирукий, на станции — осадный робот АРЕС. Полёт на разведчике, гонка на водных скутерах, меч или двуручная бита и живые миры.</p><div id="liraLevelList" class="lira3d-level-list" hidden></div><div class="lira3d-menu-actions"><button class="lira3d-button primary" id="liraStart">Войти в сон <span>→</span></button><button class="lira3d-button" id="liraLevels">Миры</button><button class="lira3d-button" id="liraNew">Новая игра</button></div><div class="lira3d-help" id="liraHelp"><kbd>WASD / стрелки</kbd> — движение · <kbd>Space ×2</kbd> — двойной прыжок<br><kbd>F</kbd> — выбранное оружие и нога, удержание — гитара · <kbd>E</kbd> — действие<br>Телефон: крестовина слева — движение без поворота, справа вращай камеру. A — прыжок, B — оружие / гитара, C — действие / крик. A+B вместе — уклонение (ПК: R).<br>◆ — общая прокачка Лиры в меню паузы.<br>В паузе выбери меч или биту. Голубые бонусы из ящиков — отдельная прокачка оружия.<br>После победы над боссом на улицах начинается кульминация — мотоциклетная погоня.<br>В Океане и Космосе после второго участка — транспортный эпизод.<br>Прогресс сохраняется автоматически в этом браузере.</div><div class="lira3d-edition">FULL 3D · SEVEN WORLDS · R1472</div></div></div></section><div class="lira3d-rotate">Для удобной игры поверни телефон горизонтально.</div>`;
// Grapple escape meter is rendered above the 3D world, not over the controls.
const grappleMeter=document.createElement('div');grappleMeter.id='liraGrappleMeter';grappleMeter.setAttribute('role','status');grappleMeter.setAttribute('aria-live','off');
grappleMeter.style.cssText='position:absolute;left:50%;top:19%;transform:translateX(-50%);z-index:12;width:min(310px,72vw);padding:10px 13px;border:1px solid #e4b996;border-radius:12px;background:rgba(9,13,24,.92);color:#fff4df;font:700 13px Arial,sans-serif;text-align:center;pointer-events:none;display:none;box-shadow:0 8px 28px #0009';
grappleMeter.innerHTML='<div id="liraGrappleLabel">TAP B TO ESCAPE</div><div style="height:12px;margin-top:8px;border-radius:8px;background:#532b39;overflow:hidden"><div id="liraGrappleFill" style="height:100%;width:0%;background:#f5bd78;transition:width .07s"></div></div>';
root.append(grappleMeter);
const comboBadge=document.createElement('div');comboBadge.id='liraComboBadge';
comboBadge.style.cssText='position:absolute;right:18px;top:25%;z-index:11;padding:8px 13px;border:1px solid #e3bb78;border-radius:10px;background:rgba(10,14,24,.8);color:#ffe5ac;font:bold 16px Arial,sans-serif;pointer-events:none;display:none;text-shadow:0 2px 6px #000';
root.append(comboBadge);
const chamberHUD=document.createElement('div');chamberHUD.id='liraSecretChamber';
chamberHUD.style.cssText='position:absolute;inset:9% 8%;z-index:18;display:none;align-items:center;justify-content:center;flex-direction:column;text-align:center;pointer-events:none;border:2px solid #85cde0;border-radius:18px;background:radial-gradient(circle,#263452 0%,#050713 85%);color:#e5f6ff;font:700 18px Arial,sans-serif;box-shadow:0 0 50px #000c';
root.append(chamberHUD);
document.getElementById('gameShell').append(root);createGameShare(root.querySelector('#liraMenu'),{screen:true});
window.addEventListener('lira-ready-r1472',()=>{if(new URL(location.href).searchParams.get('play')==='1')primaryAction();},{once:true});
const legacyControls=document.getElementById('mobileControls');if(legacyControls){legacyControls.hidden=true;legacyControls.inert=true;legacyControls.setAttribute('aria-hidden','true');legacyControls.style.setProperty('display','none','important');for(const b of legacyControls.querySelectorAll('button'))b.disabled=true;}
window.AndrikI18n?.watch?.(root);const langChoice=root.querySelector('#liraLang');if(langChoice){langChoice.value=window.AndrikI18n?.locale||'ru';langChoice.addEventListener('change',e=>window.AndrikI18n?.set?.(e.target.value));}
const canvas=root.querySelector('canvas'),renderer=new T.WebGLRenderer({canvas,antialias:!matchMedia('(pointer:coarse)').matches,alpha:false,powerPreference:'default'});
renderer.outputColorSpace=T.SRGBColorSpace;renderer.toneMapping=T.ACESFilmicToneMapping;renderer.toneMappingExposure=1.38;renderer.shadowMap.type=T.PCFSoftShadowMap;
const scene=new T.Scene();scene.background=new T.Color('#101b29');scene.fog=new T.FogExp2('#172230',.0015);
const camera=new T.PerspectiveCamera(41,16/9,1,5000);
const hemi=new T.HemisphereLight('#c1d8ed','#6e6154',3.0);scene.add(hemi);
const sun=new T.DirectionalLight('#d7e9ff',3.3);sun.position.set(-90,370,200);sun.castShadow=true;sun.shadow.mapSize.set(1024,1024);sun.shadow.camera.left=-380;sun.shadow.camera.right=380;sun.shadow.camera.top=350;sun.shadow.camera.bottom=-250;sun.shadow.camera.far=1100;sun.shadow.bias=-.001;sun.shadow.normalBias=.6;scene.add(sun,sun.target);
const rim=new T.DirectionalLight('#e1b878',1.5);rim.position.set(250,120,-180);scene.add(rim);
const spot=new T.PointLight('#f8ca87',2800,180,2);spot.position.set(45,94,-35);scene.add(spot);
const worldCache=new Map(),dynamic=new T.Group();scene.add(dynamic);let world,mode='',frameCount=0,quality='auto',lastFrame=performance.now(),slow=0,autoLow=false,sound=true,confirmNew=false,menuMode='',lastUI=0,lastSnapshot;
const reduced=matchMedia('(prefers-reduced-motion: reduce)').matches,coarse=matchMedia('(pointer: coarse)').matches;
const pool=new Map(),used=new Set();
// R1304: three independent 3D adventures, followed by three side-view 3D worlds.
const campaignOrder=[1,'portrait',6,2,3,4,5],campaignKey='andrik-campaign-r1304';
const chapterNumber=id=>campaignOrder.indexOf(id)+1;
const bonusWorld=id=>false;
let portraitActive=false,campaign,activeBonus=false,activeChapter=null,routeBusy=false;const story=createStoryArt(document.getElementById('gameShell'),{onVisibility:()=>game.clearInput()});
function savedJson(key){try{return JSON.parse(localStorage.getItem(key))||null;}catch{return null;}}
const priorThree=savedJson('andrik-campaign-r1280');
const priorSix=savedJson('andrik-campaign-r1302');
const oldSave=savedJson('dreaming-of-lira-save');
function initialCampaign(){
 const unlocked=[1],completed=[];
 // Preserve actual cleared original 3D chapters, not inferred progress from the old side-view campaign.
 for(const id of ['portrait',6]){
   if(priorThree?.unlocked?.includes(id)||priorThree?.completed?.includes(id))unlocked.push(id);
   if(priorThree?.completed?.includes(id))completed.push(id);
 }
 if(priorThree?.completed?.includes(1))completed.push(1);
 const all3=[1,'portrait',6].every(id=>completed.includes(id));
 if(all3){
   unlocked.push(2);
   // Keep side-view progress, but never substitute the old levels for Portrait / Ruins.
   const oldMax=Math.max(1,Number(oldSave?.unlockedLevel)||1);
   if(oldMax>=3)unlocked.push(3);
   if(oldMax>=4)unlocked.push(4);
 }
 return {unlocked:[...new Set(unlocked)],completed:[...new Set(completed)],last:all3?2:unlocked[unlocked.length-1]};
}
campaign=savedJson(campaignKey)||initialCampaign();
if(!Array.isArray(campaign.unlocked))campaign.unlocked=[1];
if(!Array.isArray(campaign.completed))campaign.completed=[];
campaign.unlocked=[...new Set(campaign.unlocked.filter(id=>campaignOrder.includes(id)))];
campaign.completed=[...new Set(campaign.completed.filter(id=>campaignOrder.includes(id)))];
if(!campaign.unlocked.includes(1))campaign.unlocked.unshift(1);
if(!campaignOrder.includes(campaign.last))campaign.last=1;
for(const id of campaign.completed){const next=campaignOrder[campaignOrder.indexOf(id)+1];if(next!==undefined&&!campaign.unlocked.includes(next))campaign.unlocked.push(next);}
function storeCampaign(){try{localStorage.setItem(campaignKey,JSON.stringify(campaign));}catch{}}
const nextForResume=()=>{
 const id=campaign.last||1;
 if(!campaign.completed.includes(id))return id;
 return campaignOrder.slice(chapterNumber(id)).find(next=>campaign.unlocked.includes(next)&&!campaign.completed.includes(next))
   ?? campaignOrder.find(next=>campaign.unlocked.includes(next)&&!campaign.completed.includes(next));
};
function completeCampaign(id){
 if(!campaignOrder.includes(id))return;
 if(!campaign.completed.includes(id))campaign.completed.push(id);
 const next=campaignOrder[chapterNumber(id)];
 if(next!==undefined&&!campaign.unlocked.includes(next))campaign.unlocked.push(next);
 storeCampaign();
}
function returnToChapters(){
 portraitActive=false;activeBonus=false;activeChapter=null;game.clearInput();game.sound(false);if(!game.snapshot().started)game.start();game.hold();game.levels();menuMode='';updateUI(game.snapshot());
 document.body.classList.add('menu-open');
}
async function launch3DChapter(id,fresh=false){
 if(portraitActive)return;
 if(!game.snapshot().started)game.start();
 game.hold();game.clearInput();game.sound(false);
 portraitActive=true;activeBonus=false;document.body.classList.remove('menu-open');
 try{
  const url=[2,3,4,5].includes(id)?'./worlds-3d-r1308.js?v=destruction-r1620':id===1?'./city-3d-r1308.js?v=destruction-r1620':'./portrait-r1308.js?v=destruction-r1620';
  const {launchPortrait}=await import(url);
  activeChapter=launchPortrait({world:id,fresh,ruins:id===6,onWin:()=>completeCampaign(id),
    onExit(){returnToChapters();},
    async onContinue(){
      completeCampaign(id);portraitActive=false;activeChapter=null;game.clearInput();game.sound(false);
      const key=transitionArt(id),action=key?await story.show(key):'continue';
      if(action!=='continue'){returnToChapters();return;}
      const next=campaignOrder[chapterNumber(id)];
      if(next===undefined)returnToChapters();else selectCampaign(next);
    }
  });
 }catch(e){
  console.error('R1304 chapter launch',id,e);returnToChapters();
  alert('Не удалось загрузить 3D-мир / Could not launch the 3D chapter: '+(e?.message||String(e)));
 }
}
async function selectCampaign(id,fresh=false){
 if(routeBusy||portraitActive||story.visible)return;
 if(coarse&&innerWidth<innerHeight){window.AndrikLiraLaunch?.requestLandscape?.();return;}
 if(!game.snapshot().started)window.AndrikLiraLaunch?.requestLandscape?.();
 if(!campaignOrder.includes(id))id=1;
 if(!campaign.unlocked.includes(id))return;
 const saveKey=({1:'andrik-city-3d-r1289',portrait:'andrik-portrait-r1280',6:'andrik-ruins-3d-r1285'})[id]||('andrik-world-'+id+'-r1306');if(savedJson(saveKey)?.won)fresh=true;
 campaign.last=id;storeCampaign();game.clearInput();
 if(id===1&&(fresh||!savedJson('andrik-city-3d-r1289')&&!campaign.completed.includes(1)&&!savedJson(STORY_KEY)?.introSeen)){
  routeBusy=true;game.hold();game.sound(false);const action=await story.show('intro');routeBusy=false;
  if(action!=='continue'){returnToChapters();return;}
  try{localStorage.setItem(STORY_KEY,JSON.stringify({version:1,introSeen:true}));}catch{}
 }
 if(!bonusWorld(id)){launch3DChapter(id,fresh);return;}
 portraitActive=false;activeBonus=true;game.sound(sound);
 // The previous 2D state engine is only physics; all output comes from Three.js.
 game.campaignLevel(id);
 document.body.classList.remove('menu-open');
 menuMode='';
}
function primaryAction(){
 const s=game.snapshot();
 if(menuMode==='levels'){game.leaveLevels();menuMode='';updateUI(game.snapshot());return;}
 if(menuMode==='confirm'){
  confirmNew=false;campaign={unlocked:[1],completed:[],last:1};
  try{localStorage.removeItem('andrik-lyra-growth-r1449');localStorage.removeItem(campaignKey);localStorage.removeItem(STORY_KEY);for(const id of [2,3,4,5])localStorage.removeItem('andrik-world-'+id+'-r1306');localStorage.removeItem('andrik-city-3d-r1289');localStorage.removeItem('andrik-portrait-r1280');localStorage.removeItem('andrik-ruins-3d-r1285');}catch{}
  storeCampaign();selectCampaign(1,true);return;
 }
 if(s.victory&&activeBonus){
  completeCampaign(campaign.last);
  const next=campaignOrder[chapterNumber(campaign.last)];
  if(next===undefined){returnToChapters();}else selectCampaign(next);
  return;
 }
 if(menuMode==='over'){selectCampaign(campaign.last,true);return;}
 if(s.started&&s.paused&&menuMode==='pause'&&activeBonus){game.start();return;}
 const next=nextForResume();
 if(next===undefined){returnToChapters();return;}
 selectCampaign(next,false);
}
const names={1:'STREETS · ГОРОД СНА',portrait:'PORTRAIT · ПОРТРЕТ',6:'RUINS · РУИНЫ ЭПОХ',2:'OCEAN · ОКЕАН',3:'SPACE · КОСМОС',4:'TOWER · БАШНЯ',5:'BLOCKS · БЛОКИ'};
const descriptions={1:'Улицы · враги, босс, мотоциклетная погоня',portrait:'Зеркала · тайны памяти и живые картины',6:'Руины · двойной прыжок и Хранитель эпох',2:'Океан · 3D-причалы, маяки и прилив',3:'Космос · 3D-станции, реакторы и низкая гравитация',4:'Башня · винтовой 3D-подъём и уступы',5:'Блоки · 3D-арена, код плит и падающие фигуры'};
const cinematicArt={fight:'/assets/lira-fight.webp',jump:'/assets/lira-jump.webp',guitar:'/assets/lira-guitar.webp',chain:'/assets/lira-chain.webp'};
const el=id=>document.getElementById(id);
// R1445: the HTML cover hands off directly to the title menu; no timed second popup.
el('liraBootSplash3d')?.remove();
const fit=()=>{const w=root.clientWidth,h=root.clientHeight;if(!w||!h)return;renderer.setSize(w,h,false);camera.aspect=w/h;camera.updateProjectionMatrix();};
function qualityApply(){const low=quality==='low'||quality==='auto'&&(coarse||autoLow);renderer.setPixelRatio(Math.min(devicePixelRatio||1,low?1:1.5));renderer.shadowMap.enabled=!low;fit();}
try{quality=localStorage.getItem('lira-3d-quality')||'auto';if(!['auto','high','low'].includes(quality))quality='auto';}catch{}
el('liraQuality').value=quality;el('liraQuality').onchange=e=>{quality=e.target.value;try{localStorage.setItem('lira-3d-quality',quality);const prefs=JSON.parse(localStorage.getItem('andrik-game-settings-r1448'))||{};prefs.quality=quality;localStorage.setItem('andrik-game-settings-r1448',JSON.stringify(prefs));}catch{}qualityApply();};qualityApply();new ResizeObserver(fit).observe(root);
function object(key,create){used.add(key);let obj=pool.get(key);if(!obj){obj=create();pool.set(key,obj);dynamic.add(obj);}obj.visible=true;return obj;}
function located(key,create,x,y,z=0,scale=1){const o=object(key,create);o.position.set(x,y,z);o.scale.setScalar(scale);return o;}
function actor(key,p,x,y,z=0,kind='lira',opts={}){const o=located(key,()=>kind==='dog'?dog():character(kind),x,y,z,kind==='boss'?1.5:opts.scale||1);if(kind!=='dog')animateCharacter(o,p,lastSnapshot.elapsed,{...opts,reduced,guitarCue:kind==='lira'?lastSnapshot.guitarCue:null});else{o.rotation.y=(p.face||1)<0?Math.PI:0;o.position.y+=Math.abs(Math.sin(lastSnapshot.elapsed*15))*1.4;}return o;}
function pickup(key,p,x,y,z,kind){if(p.taken||p.picked||p.dead)return;const o=located(key,()=>collectible(kind),x,y+Math.sin(lastSnapshot.elapsed*3+x)*2,z);o.rotation.y=lastSnapshot.elapsed*1.3;}
function solid(key,x,y,z,w,h,d,color){const o=object(key,()=>box(new T.Group(),0,0,0,1,1,1,material(color,.55,.3)));o.position.set(x,y,z);o.scale.set(w,h,d);o.material=material(color,.55,.3);return o;}
function orb(key,x,y,z,size,color){const o=object(key,()=>sphere(new T.Group(),0,0,0,1,1,1,material(color,.35,.35,.7)));o.position.set(x,y,z);o.scale.setScalar(size);return o;}
function floorZ(y=205){return (y-205)*1.65;}
function setMode(next){if(mode===next)return;mode=next;if(world)scene.remove(world.group);if(!worldCache.has(mode))worldCache.set(mode,mode==='ruins'?buildRuinsWorld():buildWorld(mode));world=worldCache.get(mode);scene.add(world.group);scene.background.set(mode==='ruins'?'#443323':mode==='bar'?'#100d17':'#111e2d');scene.fog.color.copy(scene.background);hemi.intensity=mode==='bar'?2.2:3.0;rim.color.set(mode==='ruins'?'#d59466':mode==='ocean'?'#8ac4d8':'#ceab78');}
function renderSuperFxR1183(s,p){
const atk=p?.attack,kind=atk?.kind||'';
if(!/guitar|super/i.test(kind))return;
const t=Math.max(0,Math.min(1,atk.t/Math.max(.001,atk.duration))),face=(p.face||1)>=0?1:-1;
const rise=Math.sin(Math.min(1,t/.82)*Math.PI),impact=Math.exp(-Math.pow((t-.48)/.14,2));
const baseX=p.x+face*(10+t*18),baseY=(p.z||0)+39,baseZ=floorZ(p.y);
for(let i=0;i<3;i++){
const delay=i*.12,u=Math.max(0,Math.min(1,(t-delay)/Math.max(.001,.72-delay)));
if(u<=0)continue;
const r=located('r1183-super-ring-v-'+i,()=>ring(new T.Group(),0,0,0,1,.024,material(i===1?'#e9b85d':'#c8e9f2',.18,.72,1.25)),baseX+face*i*5,baseY+i*3,baseZ+3);
r.rotation.set(0,0,face*(i-1)*.08);r.scale.setScalar(10+u*(62+i*12));
}
const ground=located('r1183-super-ring-ground',()=>ring(new T.Group(),0,0,0,1,.026,material('#f2c66d',.2,.68,1.2)),p.x,1.2,baseZ);
ground.rotation.set(Math.PI/2,0,0);ground.scale.setScalar(15+t*105);
for(let i=0;i<7;i++){
const a=i*Math.PI*2/7+t*11,rad=13+rise*(20+(i%3)*5),sy=baseY-10+(i%3)*9+Math.sin(t*18+i)*5;
const sp=orb('r1183-super-spark-'+i,baseX+Math.cos(a)*rad,sy,baseZ+5+Math.sin(a)*10,1.4+impact*2.2,i%2?'#f5c66a':'#d9f3ff');
sp.rotation.set(t*8+i,t*6,0);
}
const core=orb('r1183-super-core',baseX,baseY-1,baseZ+8,3.5+impact*8,'#fff0b3');
const light=object('r1183-super-light',()=>new T.PointLight('#ffd17b',0,210,2));
light.position.set(baseX,baseY+8,baseZ+24);light.intensity=1200+impact*7200+rise*1700;
}
function renderSwordFxR1187(s,p){
const atk=p?.attack,kind=atk?.kind||'';
if(!/sword/i.test(kind))return;
const t=Math.max(0,Math.min(1,atk.t/Math.max(.001,atk.duration))),face=(p.face||1)>=0?1:-1;
const phase=Math.max(0,Math.min(1,(t-.08)/.76));
const glow=Math.sin(phase*Math.PI);
if(glow<=.015)return;
const cut=Math.max(0,Math.min(1,(t-.12)/.56));
const x=p.x+face*(13+cut*17),y=(p.z||0)+43-Math.sin(cut*Math.PI)*4,z=floorZ(p.y)+7;
const colors=['#effcff','#9be8ff','#f1c86c'];
for(let i=0;i<3;i++){
const arc=object('r1187-sword-arc-'+i,()=>{
const g=new T.Group();
const m=new T.Mesh(new T.TorusGeometry(1,.045+i*.010,6,34,Math.PI*.92),new T.MeshBasicMaterial({color:colors[i],transparent:true,opacity:.8,blending:T.AdditiveBlending,depthWrite:false,toneMapped:false}));
m.userData.ownedMaterial=true;g.add(m);return g;
});
arc.position.set(x+face*i*2,y+i*.7,z+i*.45);
arc.rotation.set(/Spin|Side/.test(kind)?Math.PI/2:0,0,(/Rise/.test(kind)?-1:1)*(face>0?-Math.PI*.47:Math.PI*.47)+(/Cross/.test(kind)?(i-1)*.65:0));
arc.scale.set(/Thrust/.test(kind)?10+i*2:24+i*4,/Thrust/.test(kind)?26:16+i*2.8,1);
if(arc.children[0]?.material)arc.children[0].material.opacity=glow*(.58-i*.12);
}
const tipX=p.x+face*(22+cut*28),tipY=(p.z||0)+41-Math.sin(cut*Math.PI)*7;
for(let i=0;i<5;i++){
const a=(i-2)*.34+cut*2.4,rad=4+i*1.8;
const sp=orb('r1187-sword-spark-'+i,tipX+Math.cos(a)*rad,tipY+Math.sin(a)*rad,z+2+i*.35,.7+glow*(1.1+(i%2)*.5),i%2?'#d9f7ff':'#ffd47a');
sp.rotation.set(s.elapsed*7+i,s.elapsed*5,0);
}
const light=object('r1187-sword-light',()=>new T.PointLight('#bdeeff',0,145,2));
light.position.set(tipX,tipY+5,z+12);light.intensity=glow*3600;
}
function renderOceanCreatureR1206(key,e,s){
if(e.type==='boss'){const g=located(key+'-abyss',abyssOctopus,e.x,e.z||0,floorZ(e.y));animateOctopus(g,e,s.elapsed);return;}
const boss=e.type==='boss',brute=e.type==='brute',alive=e.alive!==false;
const g=located(key,()=>{const r=new T.Group();
const body=sphere(r,0,34,0,boss?16:brute?12.5:10,boss?18:brute?14:12,boss?16:brute?12.5:10,material(boss?'#355f73':brute?'#2f5565':'#2d5060',.42,.16,.25));
const mantle=sphere(r,0,24,0,boss?11.5:brute?9:7.5,boss?9.5:brute?7.5:6.3,boss?11.5:brute?9:7.5,material('#122430',.58,.22,.08));
const eyes=[];for(const side of [-1,1]){const eye=sphere(r,side*(boss?5:4),39,10,boss?2.7:2.1,boss?2.7:2.1,boss?2.2:1.8,material('#e9f5f7',.2,.15,.45));const pupil=sphere(r,side*(boss?5:4),39.2,11.6,boss?1.05:.82,boss?1.05:.82,.95,material('#0a1016',.3,.2));eyes.push(eye,pupil);}
const suckers=[];for(let i=-1;i<=1;i++)suckers.push(sphere(r,i*(boss?5.2:4.1),22,10,boss?1.9:1.4,boss?1.9:1.4,1.2,material('#c9d6d2',.3,.05,.08)));
const tentacles=[];for(let i=0;i<8;i++){const side=(i-3.5)/(boss?3.2:3.7);const t=new T.Group();t.position.set(side*(boss?7.4:5.7),18,-4+i%2*2);r.add(t);const upper=cylinder(t,0,-8,0,boss?1.65:1.35,18,material(boss?'#77d8ea':'#67bed3',.38,.06,.18));const lower=cylinder(t,0,-21,0,boss?1.15:.92,17,material(boss?'#8ae6f7':'#7ad0e2',.36,.04,.14));tentacles.push({root:t,upper,lower});}
const arms=[];for(const side of [-1,1]){const a=new T.Group();a.position.set(side*(boss?13:10),31,0);r.add(a);const seg1=cylinder(a,0,-6,0,boss?1.95:1.45,17,material('#8ce6fa',.34,.08,.16));const seg2=cylinder(a,0,-17,0,boss?1.35:1.0,15,material('#a6f1ff',.32,.06,.12));arms.push({root:a,seg1,seg2,side});}
const ringFx=ring(r,0,28,0,boss?22:16,.4,material('#8cd8f0',.16,.18,1.15));ringFx.rotation.x=Math.PI/2;ringFx.visible=boss;
r.userData={tentacles,arms,ringFx,body,mantle};return r;},e.x,(e.z||0),floorZ(e.y));
const u=g.userData,face=(e.face||1)>=0?1:-1,pulse=Math.sin(s.elapsed*5.6+(e.x||0)*.02),fight=e.attack?Math.sin(Math.max(0,Math.min(1,e.attack.t/Math.max(.001,e.attack.duration||.42)))*Math.PI):0;
g.rotation.y=face>0?1.04:-1.04;g.position.y=(e.z||0)+(boss?1.5:0)+Math.abs(Math.sin(s.elapsed*3.4+(e.x||0)*.01))*(boss?1.8:1.2);g.scale.setScalar(alive?1:Math.max(.1,(e.deathTimer||0)/.35));
if(!alive)g.rotation.z=(1-(e.deathTimer||0)/.7)*face*.55;
if(u.tentacles)u.tentacles.forEach((t,i)=>{t.root.rotation.z=Math.sin(s.elapsed*6+i*.55+pulse*.6)*.32+(fight?face*.16:0);t.root.rotation.x=.12+Math.cos(s.elapsed*5+i*.6)*.08;});
if(u.arms)u.arms.forEach((a,i)=>{a.root.rotation.set(-.2+.14*Math.sin(s.elapsed*4+i),0,a.side*(boss?.45:.28)+(fight?a.side*face*.35:0));});
if(u.ringFx)u.ringFx.scale.setScalar(1+.05*Math.sin(s.elapsed*6));
if(alive&&e.hp<e.maxHp){solid(key+'-hpbg',e.x,boss?108:78,floorZ(e.y),29,2,1,'#272e36');solid(key+'-hp',e.x-14.5+(e.hp/e.maxHp)*14.5,boss?108:78,floorZ(e.y)+.2,29*Math.max(0,e.hp/e.maxHp),2,1,'#b45660');}
}
function destructionR1237(key,fx,wood=false){
const t=Math.max(0,Math.min(1,fx.t/fx.duration)),x=fx.x,z=floorZ(fx.y);
if(!wood){
const core=orb(key+'core',x,18+t*22,z,Math.max(.2,Math.sin(t*Math.PI)*(32-18*t)),'#ffb52e');core.scale.y*=1.5;
const shock=located(key+'ring',()=>ring(new T.Group(),0,0,0,1,.025,material('#ff7432',.5,.1,1.8)),x,2,z);shock.rotation.x=-Math.PI/2;shock.scale.setScalar(8+t*92);
}
const count=quality==='low'||autoLow?8:16;
for(let i=0;i<count;i++){
const a=i*2.39996,speed=wood?25+i%4*9:35+i%5*10,px=x+Math.cos(a)*speed*t,pz=z+Math.sin(a)*speed*t;
const py=Math.max(2,12+(wood?85:120)*t-(wood?100:105)*t*t),size=Math.max(.15,(1-t)*(wood?1:3));
if(wood){const o=solid(key+'chip'+i,px,py,pz,(4+i%3*4)*size,2*size,3*size,i%2?'#a18050':'#67452d');o.rotation.set(t*7+i,t*9,t*5);}
else{const o=orb(key+'flame'+i,px,py,pz,size*(2+i%3),i%3?'#ff6b25':'#ffce55');o.scale.y*=1.5;}
}
}
function caveMarkerR1237(s){
if(!s.ocean.cavern&&!s.ocean.cavernDone){
const hole=located('cave-hole',()=>cylinder(new T.Group(),0,0,0,1,1,material('#020714')),1878,.5,floorZ(237));hole.scale.set(29,1,21);
const edge=located('cave-edge',()=>ring(new T.Group(),0,0,0,1,.04,material('#67d9df',.5,.1,.6)),1878,1.5,floorZ(237));edge.rotation.x=-Math.PI/2;edge.scale.set(30,22,1);
const arrow=located('cave-arrow',()=>cone(new T.Group(),0,0,0,5,12,material('#83e4f5',.5,.1,.8)),1878,33+Math.sin(s.elapsed*3)*4,floorZ(237));arrow.rotation.z=Math.PI;
}else if(s.ocean.cavern){
const open=!s.enemies.some(e=>e.alive);solid('cave-exit',1030,38,0,18,76,8,open?'#58d3c4':'#6e4c50');
if(open){const portal=located('cave-portal',()=>ring(new T.Group(),0,0,0,1,.06,material('#83e4f5',.2,.4,1.4)),1030,40,8);portal.scale.set(22,37,1);}
}
}
function streetWeaponR1238(actor,e){
if(!actor)return;const limb=actor.userData.limbs[1];let w=actor.userData.streetWeapon;
if(!w){w=new T.Group();limb.fore.add(w);w.position.y=-11;actor.userData.streetWeapon=w;
if(e.type==='gang'){cylinder(w,0,5,0,2.2,10,material('#367c5e',.3));cylinder(w,0,12,0,1,4,'#84b89b');}
else if(e.type==='police'){box(w,0,2,0,2,6,2,'#27262a');cone(w,0,10,0,2,13,material('#cadbe0',.2,.8));}
else cylinder(w,0,12,0,2,35,'#805737');
}
}
function renderCopR1238(e,s){
const z=floorZ(207);
located('boss-truck-r1238',()=>{const g=new T.Group();box(g,0,33,0,145,49,61,'#283845');box(g,36,58,0,59,22,54,'#344c5b');box(g,40,63,28,42,12,2,'#78adc1');box(g,40,63,-28,42,12,2,'#78adc1');box(g,-38,69,0,58,4,60,'#6c7b81');
for(const x of [-48,48])for(const zz of [-32,32]){const r=ring(g,x,17,zz,12,5,material('#0a1018'));r.scale.z=.8;}box(g,-72,28,0,7,8,66,'#91a0a7');sphere(g,47,73,0,7,3,12,material('#d34146',.2,.1,1));return g;},5660,0,z);
const cop=actor('cop-roof-'+e.id,{...e,attack:null,z:0},5660,71,z,'police',{walking:false,scale:1.85,presentationYaw:-Math.PI/2});
const rifle=located('cop-rifle',()=>{const g=new T.Group();box(g,0,0,0,42,6,6,'#151e25');box(g,21,-1,0,14,8,6,'#46413a');box(g,-30,1,0,23,2,2,'#66747a');box(g,0,-7,0,6,13,4,'#202b35');return g;},5630,128,z+8);
gripRifle(cop,rifle);
if(e.muzzleR1238>0)orb('cop-muzzle',5587,129,z+8,7,'#ffdc63');
if(e.burstR1238?.warning>0){const b=e.burstR1238;for(let i=0;i<12;i++){const u=i/11;orb('cop-aim'+i,5587+(b.tx-5587)*u,2,floorZ(207+(b.ty-207)*u),1.4,'#ef6960');}}
}
function renderCityR1238(s,cam){
const c=s.cityR1238;if(!c)return;
for(const v of c.covers)if(near(v.x,cam)){solid('cover'+v.x,v.x,v.h/2,floorZ(v.y),v.w,v.h,v.d*1.65,'#77838a');solid('cover-stripe'+v.x,v.x,v.h*.72,floorZ(v.y)+v.d*.83,v.w+1,7,1,'#e4b85e');}
for(const d of c.drops){const g=located('supply'+d.id,()=>{const g=new T.Group();sphere(g,0,4,0,4,5,4,'#69884c');box(g,0,10,0,3,4,2,'#dfbf66');return g;},d.x,d.z+4,floorZ(d.y));g.rotation.z=Math.sin(s.elapsed*3)*.15;if(d.z>15){const chute=orb('chute'+d.id,d.x,d.z+25,floorZ(d.y),13,'#e9d9b4');chute.scale.y=.35;}const r=located('supply-ring'+d.id,()=>ring(new T.Group(),0,0,0,1,.08,material('#b3e788',.5,.1,1)),d.x,2,floorZ(d.y));r.rotation.x=-Math.PI/2;r.scale.setScalar(13);}
for(const q of c.shots){const o=orb('city-projectile'+q.id,q.x,q.z,floorZ(q.y),q.kind==='bullet'?2:4,q.kind==='bullet'?'#ffcf65':q.kind==='grenade'?'#96b352':'#72bf9c');if(q.kind==='bullet')o.scale.x=4;else o.rotation.z=s.elapsed*9;
if(q.kind==='bottle'){const r=located('bottle-target'+q.id,()=>ring(new T.Group(),0,0,0,1,.055,material('#f1a856',.5,.1,.6)),q.tx,1.5,floorZ(q.ty));r.rotation.x=-Math.PI/2;r.scale.setScalar(20);}}
c.blasts.forEach((b,i)=>{const u=b.t/b.duration;for(let j=0;j<8;j++){const a=j*Math.PI/4;orb('city-blast'+i+'-'+j,b.x+Math.cos(a)*u*40,b.z+8+Math.sin(u*Math.PI)*25,floorZ(b.y)+Math.sin(a)*u*35,(1-u)*(b.glass?2:10),b.glass?'#99d5bf':j%2?'#ff792c':'#ffd067');}});
}
function renderGround(s,cam){
const p=s.player;
if(s.level===1&&!s.bar.active)renderCityR1238(s,cam);
actor('lira',s.level===6&&p.attack?.kind==='ruinsKneeR1283'?{...p,attack:{...p.attack,kind:'runKickR1239'}}:p,p.x,p.z||0,floorZ(p.y),'lira',{walking:s.bar.active?(Math.abs(p.x-(renderGround.lastX??p.x))>.01):undefined,running:!!p.runningR1204});renderGround.lastX=p.x;
renderSwordFxR1187(s,p);
renderSuperFxR1183(s,p);
if(s.level===1&&!s.bike.active){
if(!s.bar.active){
if((s.bar?.ready||s.bar?.entry?.active)&&near(1106,cam)){const door=solid('r1204-city-door',1106,42,floorZ(204),28,84,5,'#173448');const halo=object('r1204-city-door-light',()=>new T.PointLight('#67d8ff',0,180,2));halo.position.set(1106,43,floorZ(204)+8);halo.intensity=(s.bar?.entry?.active?6200:3300)+Math.sin(s.elapsed*8)*650;const rr=located('r1204-city-door-ring',()=>ring(new T.Group(),0,0,0,1,.035,material('#9cecff',.15,.4,1.7)),1106,42,floorZ(204)+7);rr.rotation.y=Math.PI/2;rr.scale.setScalar(18+Math.sin(s.elapsed*6)*3);}
if(s.bar?.done&&near(1725,cam)){solid('r1204-city-return-door',1725,41,floorZ(211),27,82,5,'#172a36');}
}else{
const allGone=(s.bar.enemies||[]).every(e=>!e.alive),allLoot=(s.bar.items||[]).every(it=>it.taken);
if(allGone&&allLoot){const door=solid('r1204-bar-exit-door',468,42,floorZ(205),30,84,5,'#25405b');const halo=object('r1204-bar-exit-light',()=>new T.PointLight('#82e7ff',0,180,2));halo.position.set(468,44,floorZ(205)+8);halo.intensity=5000+Math.sin(s.elapsed*9)*850;}
}
}
if(s.level===6){
 for(const [i,doorX] of [1095,2205,3030].entries()){
  if(!near(doorX,cam)||s.ruins.secretRoomsDone?.[i])continue;
  const portal=located('secret-portal-r1615-'+i,()=>{const group=new T.Group();
   const ring=new T.Mesh(new T.TorusGeometry(24,2.2,8,28),new T.MeshStandardMaterial({color:'#71d9f3',emissive:'#17677e',emissiveIntensity:1.3,metalness:.7}));
   ring.scale.y=1.4;group.add(ring);
   const veil=new T.Mesh(new T.CircleGeometry(22,28),new T.MeshBasicMaterial({color:'#4a83b4',transparent:true,opacity:.18,side:T.DoubleSide,depthWrite:false}));
   veil.scale.y=1.4;group.add(veil);return group;
  },doorX,42,floorZ(205));
  portal.rotation.y=Math.sin(s.elapsed*1.4)*.1;portal.scale.setScalar(.95+Math.sin(s.elapsed*3)*.035);
 }
 for(const secret of s.ruins.secrets||[]){if(secret.taken||!near(secret.x,cam))continue;
  const relic=located('secret-r1613-'+secret.id,()=>{const group=new T.Group();const core=new T.Mesh(new T.OctahedronGeometry(9),new T.MeshStandardMaterial({color:'#9adff4',emissive:'#146e9c',emissiveIntensity:1.8,metalness:.5,roughness:.2}));group.add(core);const halo=new T.Mesh(new T.TorusGeometry(14,1.3,6,24),new T.MeshBasicMaterial({color:'#7feaff'}));group.add(halo);return group;},secret.x,35,floorZ(secret.y));
  relic.rotation.y=s.elapsed*.9;relic.position.y=35+Math.sin(s.elapsed*3)*4;
 }
 for(const shrine of s.ruins.shrines||[]){if(!near(shrine.x,cam))continue;
  const base=solid('shrine-r1613-'+shrine.x,shrine.x,7,floorZ(212),25,14,20,shrine.used?'#364b4d':'#2c5366');
  const flame=located('shrine-eye-r1613-'+shrine.x,()=>new T.Mesh(new T.SphereGeometry(6,10,8),new T.MeshBasicMaterial({color:'#6ee9ff'})),shrine.x,26,floorZ(212));
  flame.visible=!shrine.used;flame.scale.setScalar(.85+Math.sin(s.elapsed*4)*.15);
 }
}
const enemies=s.bar.active?s.bar.enemies:s.level===6?[...s.ruins.enemies,...(s.ruins.boss?[s.ruins.boss]:[])]:s.enemies;
for(const e of enemies){if(e.x<cam-90||e.x>cam+620||e.alive===false&&(e.deathTimer||0)<=0)continue;
if(s.level===6){
 const boss=e.type==='boss'||e===s.ruins.boss;
 const g=located('epoch-r1282-'+e.id,()=>e.shadowDoubleR1609?character('lira'):boss?makeRuinsBoss():makeRuinsEnemy(e.kindR1282||'stone'),e.x,e.z||0,floorZ(e.y));
 if(e.shadowDoubleR1609){
  // A cracked spectral mirror frames the arrival; fragments fade as the duel progresses.
  const mirror=located('shadow-mirror-r1610',()=>{const group=new T.Group();
   const frame=new T.Mesh(new T.TorusGeometry(32,2.1,8,32),new T.MeshStandardMaterial({color:'#2b182b',metalness:.75,roughness:.28,emissive:'#5a0924',emissiveIntensity:.8}));
   frame.scale.y=1.55;group.add(frame);
   const glass=new T.Mesh(new T.CircleGeometry(30,32),new T.MeshBasicMaterial({color:'#7c153d',transparent:true,opacity:.21,side:T.DoubleSide,depthWrite:false}));
   glass.scale.y=1.55;group.add(glass);return group;
  },Math.min(3070,e.x+46),60,floorZ(e.y)-12);
  mirror.rotation.y=Math.PI*.12;
  mirror.visible=(e.alive&&((e.shadowIntroR1611||0)>0||e.shadowPhaseR1609===1))||(s.ruins.shadowFinale>0);
  if(s.ruins.shadowFinale>0){mirror.rotation.z=s.elapsed*1.4;mirror.scale.setScalar(1+s.ruins.shadowFinale*.2);mirror.traverse(o=>{if(o.material?.opacity!==undefined&&o.material.transparent)o.material.opacity=Math.max(0,.21*(s.ruins.shadowFinale/3.4));});}
  if(!e.alive&&s.ruins.shadowFinale>0){const burst=located('shadow-shards-r1612',()=>{const group=new T.Group();for(let i=0;i<12;i++){const shard=new T.Mesh(new T.TetrahedronGeometry(3+i%3,0),new T.MeshBasicMaterial({color:i%2?'#e13761':'#a2c4e9',transparent:true,opacity:.8}));shard.userData.i=i;group.add(shard);}return group;},e.x,58,floorZ(e.y));burst.visible=true;for(const shard of burst.children){const i=shard.userData.i,progress=1-s.ruins.shadowFinale/3.4,angle=i*Math.PI/6;shard.position.set(Math.cos(angle)*progress*85,Math.sin(angle)*progress*60,Math.sin(angle*2)*progress*25);shard.rotation.set(progress*8,progress*5,progress*11);shard.material.opacity=Math.max(0,1-progress);}}
  if(e.shadowIntroR1611>0){const progress=1-e.shadowIntroR1611/1.8;g.position.x+=Math.max(0,1-progress)*28;g.scale.setScalar(Math.max(.05,progress));mirror.scale.setScalar(1+Math.sin(s.elapsed*9)*.045);}
  else g.scale.setScalar(1);
  if(e.shadowAttackT_R1611>0){
   const swing=Math.sin((1-e.shadowAttackT_R1611/.55)*Math.PI);
   g.rotation.z=(e.face||1)*swing*(e.shadowAttackKindR1611==='guitar'?.24:.34);
   const weapon=located('shadow-weapon-r1611',()=>{const group=new T.Group();
    const neck=new T.Mesh(new T.BoxGeometry(2,37,3),new T.MeshStandardMaterial({color:'#6e1126',metalness:.55,roughness:.3}));
    neck.position.y=15;group.add(neck);
    const body=new T.Mesh(new T.BoxGeometry(13,17,4),new T.MeshStandardMaterial({color:'#aa1237',metalness:.65,roughness:.25,emissive:'#42071a'}));
    body.position.y=-4;group.add(body);return group;
   },e.x+(e.face||1)*12,47,floorZ(e.y)+6);
   weapon.visible=true;weapon.rotation.z=(e.face||1)*(.65+swing*1.5);weapon.scale.setScalar(e.shadowAttackKindR1611==='bat'?.72:1);
  }
  if(e.shadowVictoryR1611>0)g.rotation.z+=Math.sin(s.elapsed*10)*.08;
  // Same silhouette and equipment as Lyra; blackened outfit, glowing red eyes and sinister motion.
  if(!g.userData.shadowStyledR1609){
   g.userData.shadowStyledR1609=true;
   g.traverse(o=>{if(!o.isMesh||!o.material)return;const mat=o.material.clone();o.material=mat;
    if(mat.color){const n=o.name.toLowerCase();if(/eye/.test(n)){mat.color.set('#ff1838');if(mat.emissive)mat.emissive.set('#ed0928');}
    else if(!/skin|face|hair/.test(n))mat.color.lerp(new T.Color('#100d1b'),.76);}
   });
   const eyes=new T.Group();
   for(const x of [-3.1,3.1]){const glow=new T.Mesh(new T.SphereGeometry(1.15,8,8),new T.MeshBasicMaterial({color:'#ff123b'}));glow.position.set(x,57,9.8);eyes.add(glow);}
   g.add(eyes);g.userData.shadowEyesR1609=eyes;
  }
  animateCharacter(g,{...e,vx:e.shadowDodgeR1609>0?110:0,walkPhase:s.elapsed*8,attack:e.attackAnimR1185||null},s.elapsed,{walking:true,running:e.shadowPhaseR1609===3});
  g.userData.shadowEyesR1609.visible=e.alive!==false;
  g.userData.shadowEyesR1609.position.y=Math.sin(s.elapsed*5)*.35;
  if(e.shadowDodgeR1609>0)g.rotation.z=Math.sin(s.elapsed*22)*.11;
 }else if(boss)poseRuinsBoss(g,e,s.elapsed);else poseRuinsEnemy(g,e,s.elapsed);
 if(!boss&&e.alive!==false&&e.hp<e.maxHp){solid('epoch-hp-bg-'+e.id,e.x,118,floorZ(e.y),34,2,1,'#372822');solid('epoch-hp-'+e.id,e.x-17+17*e.hp/e.maxHp,118,floorZ(e.y)+1,34*e.hp/e.maxHp,2,1,'#e1a64d');}
 continue;
 }
const kind=e.type==='dog'||e.r955Dog?'dog':e.type==='boss'||e===s.ruins.boss?'boss':s.level===6?'roman':e.type==='police'||e.type==='riot'?e.type:'gang';
const enemyAttack=(e.attack&&typeof e.attack==='object')?e.attack:(e.attackAnimR1185||null);
const forcedFace=kind==='dog'?(p.x>=e.x?1:-1):(e.face||1);
const enemyPose=enemyAttack?{...e,face:forcedFace,attack:enemyAttack}:{...e,face:forcedFace};
if(e.r955Boss==='night-enforcer'){renderCopR1238(e,s);continue;}
if(s.level===2 && kind!=='dog') renderOceanCreatureR1206('enemy-'+e.id, enemyPose, s);
else actor('enemy-'+e.id,enemyPose,e.x,e.z||0,floorZ(e.y),kind,{walking:!enemyAttack,attack:enemyAttack?(e.r955Boss==='night-enforcer'?'clubSmashR1203':'punch'):undefined,retreat:(e.retreatT||0)>0});
if(e.r955Boss==='night-enforcer'&&e.alive!==false){
const club=object('r1203-boss-club-'+e.id,()=>{const g=new T.Group();cylinder(g,0,0,0,3.8,70,material('#4e301f',.74,.08));sphere(g,0,35,0,8,10,8,material('#252a2f',.43,.58));for(let i=0;i<6;i++)cone(g,(i%2?1:-1)*5,36+(i%3)*5,(i%3-1)*4,1.5,7,material('#8b9297',.28,.75));return g;});
const face=forcedFace,atk=e.attack&&e.attack.kind==='clubSmashR1203'?Math.max(0,Math.min(1,e.attack.t/Math.max(.001,e.attack.duration))):0;
const swing=e.attack?Math.sin(atk*Math.PI):0;club.position.set(e.x+face*(17+11*swing),62-15*swing,floorZ(e.y)+7);club.rotation.set(0,0,face*(-.55+1.45*swing));
}
if(s.level===1&&!s.bar.active&&['gang','police','riot'].includes(e.type)){const a=pool.get('enemy-'+e.id);streetWeaponR1238(a,e);}
if(e.alive!==false&&e.hp<e.maxHp){solid('hpbg-'+e.id,e.x,kind==='boss'?112:79,floorZ(e.y),29,2,1,'#272e36');solid('hp-'+e.id,e.x-14.5+(e.hp/e.maxHp)*14.5,kind==='boss'?112:79,floorZ(e.y)+.2,29*Math.max(0,e.hp/e.maxHp),2,1,'#b45660');}
}
if(!s.bar.active&&s.level<=2){
for(const c of s.crates)if(!c.broken&&near(c.x,cam))located('crate-'+c.id,crate,c.x,0,floorZ(c.y));
for(const h of s.hearts)if(near(h.x,cam))pickup('heart-'+h.id,h,h.x,13,floorZ(h.y),'heart');
for(const st of s.groundStars)if(near(st.x,cam))pickup('star-'+st.id,st,st.x,22,floorZ(st.y),'star');
for(const l of s.lifeUps)if(l.level===s.level&&near(l.x,cam))pickup('life-'+l.id,l,l.x,18,floorZ(l.y),'life');
}
if(s.bar.active){
const tender=actor('bar-bartender-r1205',{face:1,vx:0,vy:0,walkPhase:0},240,45,-105,'gang',{walking:false,scale:.95,presentationYaw:.08});
const td=tender.userData,sw=Math.sin(s.elapsed*5.1),cw=Math.cos(s.elapsed*5.1);
if(td?.limbs?.length>=2){td.limbs[0].arm.rotation.set(-1.02,0,.32);td.limbs[0].fore.rotation.set(-.72,0,-.16);td.limbs[1].arm.rotation.set(-.92+.08*sw,0,-.30);td.limbs[1].fore.rotation.set(-.82+.18*cw,0,.18*sw);td.head.rotation.y=.08*sw;}
const bottle=located('bar-bartender-bottle-r1205',()=>{const g=new T.Group();cylinder(g,0,7,0,2.4,13,material('#4f8c80',.28,.2,.2));cylinder(g,0,15,0,1.2,4,material('#9bc9bd',.24,.12,.18));return g;},246,81+sw*1.1,-88);bottle.rotation.z=.16*sw;
const cloth=solid('bar-bartender-cloth-r1205',232+sw*4,79+cw*1.5,-83,8,1.8,7,'#d7d1c6');cloth.rotation.z=.25*sw;const halo=object('bar-bartender-light-r1206',()=>new T.PointLight('#ffd39a',0,120,2));halo.position.set(240,78,-60);halo.intensity=2800+Math.sin(s.elapsed*7)*320;
for(const it of s.bar.items)pickup('bar-item-'+it.id,it,it.x,13,floorZ(it.y),'item');for(let i=0;i<s.bar.shots.length;i++){const p=s.bar.shots[i];solid('barshot-'+i,p.x,22,floorZ(p.y+20),15,1.5,2,'#c4d9e1');}
}
if(s.level===2){caveMarkerR1237(s);for(let i=0;i<s.ocean.explosions.length;i++)if(near(s.ocean.explosions[i].x,cam))destructionR1237('ocean-blast'+i,s.ocean.explosions[i]);for(const b of s.ocean.barrels)if(!b.exploded&&near(b.x,cam))located('barrel-'+b.id,barrel,b.x,0,floorZ(b.y));for(const a of s.ocean.pickups)if(near(a.x,cam))pickup('ocean-item-'+a.id,a,a.x,18,floorZ(a.y),'item');for(let i=0;i<s.ocean.chains.length;i++){const c=s.ocean.chains[i];if(c.dead||!near(c.x,cam))continue;for(let j=0;j<10;j++){const q=j/9;orb('chain-'+i+'-'+j,c.x+(c.tx-c.x)*q,24+Math.sin(q*Math.PI)*14,floorZ(c.y+40+(c.ty-c.y-30)*q),5-j*.3,c.t>.32?'#91dedc':'#426d7a');}}}
if(s.level===6){
 if(new URLSearchParams(location.search).get('ruinsDebug')==='1'){
  for(const e of s.ruins.enemies){if(e.alive&&near(e.x,cam)){
   const marker=located('epoch-debug-hit-'+e.id,()=>ring(new T.Group(),0,0,0,1,.06,material('#56d8ba',.4,.3,.6)),e.x,1.6,floorZ(e.y));marker.rotation.x=-Math.PI/2;marker.scale.set(e.width*.7,e.depth*.6,1);
  }}
  const e=s.ruins.boss;if(e){const marker=located('epoch-debug-boss-box',()=>ring(new T.Group(),0,0,0,1,.06,material('#f2b04f',.4,.3,.6)),e.x,1.8,floorZ(e.y));marker.rotation.x=-Math.PI/2;marker.scale.set(e.width*.72,e.depth*.6,1);}
 }
 for(let i=0;i<(s.ruins.mechanisms||[]).length;i++){
  const mm=s.ruins.mechanisms[i],r=located('chronoseal-'+i,()=>ring(new T.Group(),0,0,0,1,.14,material('#ffbb58',.3,.32,.5)),mm.x,88+Math.sin(s.elapsed*2+i)*2,floorZ(215)+3);
  r.scale.setScalar(15);r.rotation.y=s.elapsed*.5;
  const core=orb('chronocore-'+i,mm.x,76,floorZ(215),mm.active?3:7,mm.active?'#54c8b8':'#ffaa4b');
  if(mm.active)r.visible=false;
 }
 if(s.ruins.boss?.alive){const e=s.ruins.boss;
  if(e.state==='telegraph'){
   const r=located('epoch-telegraph',()=>ring(new T.Group(),0,0,0,1,.04,material('#ffa64f',.1,.6,1.2)),e.x,1.5,floorZ(e.y));r.rotation.x=-Math.PI/2;
   r.scale.setScalar(e.attackKind==='sweep'?107:e.attackKind==='smash'?81:120);
  }
  if(e.state==='vulnerable')orb('epoch-core-weak',e.x,126,floorZ(e.y)+35,24+Math.sin(s.elapsed*10)*3,'#f7ca67');
 }
for(const o of s.ruins.obstacles)if(near(o.x,cam)){
 const barrier=located('epoch-obstacle-'+o.id,()=>{const g=new T.Group();const m=material(o.type==='fire'?'#a96b35':'#887053',.78,.12);box(g,0,9,0,o.w*.78,18,27,m);for(let i=0;i<3;i++){const q=box(g,-o.w*.28+i*o.w*.28,20+i%2*8,0,8,19,17,material(i%2?'#b18b53':'#6c573e'));q.rotation.z=i*.16;}return g;},o.x,0,floorZ(o.y));
 if(o.type==='fire')orb('epoch-trap-'+o.id,o.x,17+Math.sin(s.elapsed*9)*3,floorZ(o.y),7,'#f6a04f');
}
for(const c of s.ruins.crows)if(c.alive&&near(c.x,cam)){const bird=located('crow-'+c.id,()=>{const g=new T.Group();sphere(g,0,0,0,6,3,3,'#171e28');const a=box(g,-6,0,0,13,1,6,'#1e2630'),b=box(g,6,0,0,13,1,6,'#1e2630');g.userData.wings=[a,b];return g;},c.x,205-c.y,-10);bird.userData.wings.forEach((w,i)=>w.rotation.z=Math.sin(s.elapsed*14)*(i?1:-1)*.6);}
}
if(s.level===1&&s.r1203){
for(const it of s.r1203.loot||[]){if(it.taken||!near(it.x,cam))continue;if(it.kind==='ruby')pickup('r1203-ruby-'+it.id,it,it.x,18,floorZ(it.y),'ruby');else if(it.kind==='bottle'){const q=located('r1203-bottle-'+it.id,()=>{const g=new T.Group();cylinder(g,0,7,0,2.5,13,material('#477d78',.32,.24,.18));cylinder(g,0,15,0,1.4,4,material('#86c1b7',.26,.16,.2));return g;},it.x,0,floorZ(it.y));q.rotation.z=.08;}else if(it.kind==='stick'){const q=located('r1203-stick-'+it.id,()=>{const g=new T.Group();cylinder(g,0,22,0,2.5,45,material('#6d452b',.72,.06));return g;},it.x,0,floorZ(it.y));q.rotation.z=.42;}}
for(const b of s.r1203.barrels||[])if(!b.exploded&&near(b.x,cam))located('r1203-barrel-'+b.id,barrel,b.x,0,floorZ(b.y));
for(const q of s.r1203.throws||[])if(!q.dead&&near(q.x,cam)){const o=located('r1203-throw-'+q.id,()=>{const g=new T.Group();cylinder(g,0,0,0,2.3,12,material('#4e8a82',.3,.2,.24));return g;},q.x,22,floorZ(q.y));o.rotation.z=s.elapsed*11;}
}
for(let i=0;i<s.projectiles.length;i++){const b=s.projectiles[i];if(!b.dead&&near(b.x,cam))orb('bullet-'+i,b.x,18,floorZ(b.y),3.2,'#e0b576');}
if(s.gate&&near(s.gate,cam)&&!s.bar.active){const g=located('gate',()=>{const g=new T.Group();for(let z=-55;z<65;z+=15)cylinder(g,0,8,z,.6,16,material('#c5a269',.4,.2,.4));return g;},s.gate,0,0);}
for(let i=0;i<s.effects.length;i++){const fx=s.effects[i];if(!near(fx.x,cam))continue;if(/crateDust|barrelBlast/.test(fx.kind)){destructionR1237('debris'+i,fx,/crate/.test(fx.kind));continue;}const t=Math.min(1,fx.t/fx.duration);const pulse=/pulse|wave|ring|riff|super|guitar/i.test(fx.kind);if(fx.kind==='r1282-bolt'){const o=orb('epoch-bolt-'+i,fx.x,25,floorZ(fx.y),fx.reflected?7:5,fx.reflected?'#55f7e5':'#e8b55f');o.scale.x=1.5;continue;}if(fx.kind==='r1282-fracture'){const q=located('epoch-fracture-'+i,()=>ring(new T.Group(),0,0,0,1,.055,material('#e75a32',.28,.5,1.1)),fx.x,2,floorZ(fx.y));q.rotation.x=-Math.PI/2;q.scale.setScalar(35);continue;}if(fx.kind==='r1282-slow'){const q=located('epoch-slow-'+i,()=>ring(new T.Group(),0,0,0,1,.045,material('#52baac',.26,.5,.8)),fx.x,1.5,floorZ(fx.y));q.rotation.x=-Math.PI/2;q.scale.setScalar(33);continue;}if(pulse){const r=located('effect-ring-'+i,()=>ring(new T.Group(),0,0,0,1,.018,material('#b6d4df',.3,.3,1)),fx.x,1.5,floorZ(fx.y));r.rotation.x=-Math.PI/2;r.scale.setScalar(15+t*90);}else{const r=located('effect-spark-'+i,()=>mesh(new T.Group(),new T.OctahedronGeometry(1),material('#eed9ad',.4,.2,1.4)),fx.x,16+(1-t)*10,floorZ(fx.y));r.scale.setScalar(3+5*(1-t));r.rotation.z=s.elapsed*4;}}
}
function near(x,c){return Number.isFinite(x)&&x>c-80&&x<c+650;}
function renderBike(s){
const b=s.bike,intro=b.intro||{active:false,t:0,duration:1};
if(intro.active){
const u=Math.max(0,Math.min(1,intro.t/Math.max(.001,intro.duration)));
const parkedX=118,walkEnd=.56,mountEnd=.88;
located('bike',()=>motorcycle(),parkedX,0,floorZ(210));
if(u<walkEnd){
const q=u/walkEnd,e=q*q*(3-2*q),x=48+(94-48)*e;
actor('rider', {face:1,vx:88,vy:0,walkPhase:s.elapsed*10}, x,0,floorZ(210),'lira',{walking:true,scale:.68});
}else{
const q=Math.max(0,Math.min(1,(u-walkEnd)/(mountEnd-walkEnd))),e=q*q*(3-2*q);
const x=94+(108-94)*e,y=8*e;
const mountRider=actor('rider',{face:1},x,y,floorZ(210),'lira',{mount:e,ride:e>.94,presentationYaw:Math.PI/2,scale:.68});if(e>.94)gripHandlebars(mountRider,pool.get('bike'));
}
const lamp=object('bike-intro-light',()=>new T.PointLight('#f0c477',0,120,2));lamp.position.set(154,34,floorZ(210));lamp.intensity=500+Math.sin(s.elapsed*4)*120;
return;
}
const bike=located('bike',()=>motorcycle(),118,b.z,floorZ(b.y));
const wheelie=Math.min(.16,Math.max(0,b.z)/160);bike.rotation.z=wheelie;
const bikeAtk=b.attack>0?{kind:'swordSlashR950',t:Math.max(0,.36-b.attack),duration:.36}:null;
const rider=actor('rider',{...s.player,face:1,attack:bikeAtk},108,b.z+8,floorZ(b.y),'lira',{ride:true,attack:bikeAtk?'swordSlashR950':b.super>0?'guitarSmash':null,scale:.68,presentationYaw:Math.PI/2});
rider.rotation.z=wheelie;gripHandlebars(rider,bike,!!bikeAtk||b.super>0);
for(const zY of [192,220]){const zz=floorZ(zY);for(let i=0;i<8;i++){const x=20+i*78-((b.distance*.31)%78);solid('r1204-lane-'+zY+'-'+i,x,.12,zz,36,.3,2,'#d7d7c7');}}
if(b.super>0){const u=Math.max(0,Math.min(1,1-b.super/.72));for(let i=0;i<3;i++){const rg=located('r1204-bike-super-ring-'+i,()=>ring(new T.Group(),0,0,0,1,.04,material(i%2?'#ffffff':'#ff6a6a',.12,.4,2.1)),118,34,floorZ(b.y));rg.rotation.x=-Math.PI/2;rg.scale.setScalar(18+u*(52+i*26));}const ll=object('r1204-bike-super-light',()=>new T.PointLight('#fff4e0',0,360,2));ll.position.set(118,48,floorZ(b.y)+5);ll.intensity=(1-u)*9000;}
if(Number.isFinite(b.logD)){const lx=118+(b.logD-b.distance)*.35;if(near(lx,0)){const log=located('r1204-final-log',()=>{const g=new T.Group();cylinder(g,0,9,0,8,112,material('#5f3b24',.72,.08));return g;},lx,0,floorZ(206));log.rotation.x=Math.PI/2;log.rotation.z=.08;}}
if(b.fall>0){const q=Math.max(0,Math.min(1,(b.fall-.01)/1.47));bike.rotation.z=.25+q*1.15;bike.position.y-=q*14;rider.rotation.z=.35+q*1.35;rider.position.x+=q*28;rider.position.y+=Math.sin(q*Math.PI)*18-q*20;}
for(const r of b.rivals){
const x=118+(r.d-b.distance)*.31;if((!r.alive&&!(r.superKO_R1204>0))||!near(x,0))continue;
const laneY=([178,206,234][Math.max(0,Math.min(2,Number(r.lane)||0))]??206),ry=floorZ(laneY),rear=!!(r.engaged&&r.attackT>0),face=rear?-1:1;
const rb=located('bike-rival-'+r.id,()=>motorcycle(r.kind==='police'),x,0,ry);
const ko=Math.max(0,Number(r.superKO_R1204)||0),koP=ko?1-ko/.72:0;
if(ko){rb.rotation.z=-Math.min(1,koP)*1.15;rb.position.y=-koP*12;}
const atk=rear?{kind:'punch',t:.42-r.attackT,duration:.42}:null;
const rr=actor('bike-rider-'+r.id,{face,attack:atk,invuln:0},x-10,8-koP*10,ry,r.kind==='police'?'police':'gang',{ride:true,presentationYaw:Math.PI/2,scale:.68});
if(ko)rr.rotation.z=-koP*1.25;else gripHandlebars(rr,rb,rear);
if(rear&&!ko){const club=located('bike-rival-club-'+r.id,()=>{const g=new T.Group();box(g,0,0,0,34,2.6,2.6,r.kind==='police'?'#383b40':'#765033');return g;},x-34,32,ry+2);club.rotation.z=-.18;}
}
for(let i=0;i<b.pits.length;i++){
const p=b.pits[i],x=118+(p.d-b.distance)*.35;if(!near(x,0))continue;const z=floorZ(([178,206,234][Math.max(0,Math.min(2,Number(p.lane)||0))]??206));
if(p.type==='ramp'){
const ramp=located('ramp-'+i,()=>{const g=new T.Group();const base=new T.Shape();base.moveTo(-18,0);base.lineTo(-10,18);base.lineTo(18,0);base.lineTo(-18,0);const geo=new T.ExtrudeGeometry(base,{depth:38,bevelEnabled:false});geo.center();const m=material('#8a562d',.72,.06);const mesh1=new T.Mesh(geo,m);mesh1.castShadow=true;mesh1.receiveShadow=true;g.add(mesh1);for(let n=-10;n<=10;n+=10){const stripe=new T.Mesh(new T.BoxGeometry(3,20,40),material('#d7b36d',.45,.08));stripe.position.set(n,5,0);stripe.rotation.z=.62;stripe.castShadow=true;g.add(stripe);}return g;},x,0,z);ramp.rotation.y=Math.PI/2;
const glow=object('ramp-light-'+i,()=>new T.PointLight('#ffd27f',0,86,2));glow.position.set(x,20,z);glow.intensity=560+Math.sin(s.elapsed*8+i)*120;
}else {solid('pit-'+i,x,.7,z,p.w*.58,.6,42,'#010207');
for(const side of [-1,1]){solid('pit-rim-'+i+side,x,1.2,z+side*22,p.w*.58+4,1,2,'#a29479');}
for(let k=-1;k<=1;k++){solid('pit-warning-'+i+k,x-30+k*9,1.3,z-25,5,1,3,'#edb74e');}}
}
for(let i=0;i<b.posts.length;i++){
const p=b.posts[i],x=118+(p.d-b.distance)*.35;if(!near(x,0))continue;const z=floorZ(p.y);
solid('post-base-'+i,x,17,z,9,34,10,'#39434d');
solid('post-yellow-'+i,x,24,z,10,6,11,'#e8b657');
solid('post-red-'+i,x,12,z,10,6,11,'#c84d49');
const l=object('post-light-'+i,()=>new T.PointLight('#ffc45f',0,68,2));l.position.set(x,31,z);l.intensity=620+Math.sin(s.elapsed*7+i)*120;
}
}
function renderSpaceSuperR1185(s,v){
const sp=v.super;if(!sp)return;
const t=Math.max(0,Math.min(1,sp.t/Math.max(.001,sp.duration))),x=v.x,y=270-v.y;
const charge=Math.min(1,t/.42),blast=Math.max(0,Math.min(1,(t-.36)/.34)),fade=Math.max(0,1-Math.max(0,t-.62)/.38);
for(let i=0;i<4;i++){
const u=Math.max(0,Math.min(1,(t-i*.055)/.72));if(u<=0)continue;
const rr=located('space-super-ring-'+i,()=>ring(new T.Group(),0,0,0,1,.035,material(i%2?'#fff0a8':'#9eefff',.15,.45,2.0)),x,y,4-i*1.5);
rr.rotation.z=s.elapsed*(i%2?1.8:-1.4);rr.scale.setScalar(13+u*(38+i*18));
}
const core=orb('space-super-core',x,y,6,5+charge*12+blast*24,'#fff4c2');core.scale.z=.55+blast*1.8;
const wave=located('space-super-wave',()=>ring(new T.Group(),0,0,0,1,.05,material('#d6fbff',.12,.38,2.4)),x+blast*155,y,0);wave.scale.setScalar(8+blast*105);wave.rotation.y=Math.PI/2;
for(let i=0;i<10;i++){const a=i*Math.PI*2/10+s.elapsed*7,rad=14+charge*38+blast*28;const q=orb('space-super-spark-'+i,x+Math.cos(a)*rad,y+Math.sin(a)*rad*.65,8+(i%3)*3,1.5+blast*2.8,i%2?'#ffd76f':'#baf4ff');q.scale.z=2.2;}
const light=object('space-super-light',()=>new T.PointLight('#dff8ff',0,520,2));light.position.set(x+blast*40,y,45);light.intensity=(2200+charge*5000+blast*13500)*fade;
}
function renderSpace(s){
const v=s.space,r=located('space-ship',()=>ship('lira'),v.x,270-v.y,0);r.rotation.x=Math.sin(s.elapsed*2)*.06+(v.roll>0?s.elapsed*20:0);
if(v.super){
const t=Math.max(0,Math.min(1,v.super.t/Math.max(.001,v.super.duration))),charge=Math.min(1,t/.40),burst=Math.max(0,Math.min(1,(t-.39)/.22)),settle=Math.max(0,Math.min(1,(t-.62)/.30));
r.rotation.z=Math.sin(t*Math.PI*14)*.12*(1-t)+Math.sin(burst*Math.PI)*.16;
r.rotation.y=-charge*.08+Math.sin(burst*Math.PI)*.18;
r.position.x+=-charge*10+Math.sin(burst*Math.PI)*24*(1-settle);
r.scale.setScalar(1+Math.sin(Math.min(1,t/.55)*Math.PI)*.16+Math.sin(burst*Math.PI)*.12);
}
renderSpaceSuperR1185(s,v);
for(const e of v.enemies){if(!e.alive)continue;const g=located('space-enemy-'+e.id,()=>e.kind==='asteroid'?mesh(new T.Group(),new T.DodecahedronGeometry(17,1),material('#676573',.93)):ship(e.kind),e.x,270-e.y,0,e.kind==='eye'?1.2:.85);g.rotation.x=s.elapsed*.7;if(e.kind==='asteroid')g.rotation.y=s.elapsed;}
for(const [arr,prefix,color] of [[v.shots,'shot','#a4dae3'],[v.enemyShots,'foeshot','#eaaa76']])for(let i=0;i<arr.length;i++){const b=arr[i];if(!b.dead){const o=orb(prefix+i,b.x,270-b.y,0,b.r||3,color);if(b.kind==='laser')o.scale.set(18,1.5,1.5);}}
for(let i=0;i<v.pickups.length;i++){const p=v.pickups[i];pickup('space-pick'+i,p,p.x,270-p.y,0,'item');}
for(let i=0;i<v.stars.length;i++){const p=v.stars[i];pickup('space-star'+i,p,p.x,270-p.y,0,'star');}
for(let i=0;i<v.lifeUps.length;i++){const p=v.lifeUps[i];if(Number.isFinite(p.x))pickup('space-life'+i,p,p.x,270-p.y,0,'life');}
if(v.boss&&v.boss.hp>0){const b=v.boss;const o=located('space-boss',()=>{const g=new T.Group();sphere(g,0,0,0,40,36,19,material('#707c85',.45,.7));sphere(g,-5,0,20,18,21,6,material('#3a262c'));sphere(g,-10,0,25,9,13,4,material('#deac77',.4,.2,.6));for(let i=0;i<8;i++){const a=i*Math.PI/4;const spike=cone(g,Math.cos(a)*44,Math.sin(a)*40,0,6,30,material('#394750',.5,.6));spike.rotation.z=a-Math.PI/2;}return g;},b.x||395,270-(b.y||135),0);o.rotation.y=Math.sin(s.elapsed)*.15;}
}
function renderTower(s){const v=s.tower,sy=y=>34+y-v.camera;
const towerAttack=v.sword>0?{kind:'swordSlashR950',t:Math.max(0,.48-v.sword),duration:.48}:null;
actor('tower-lira',{face:v.face,attack:towerAttack,invuln:v.invuln},v.x,sy(v.y),10,'lira',{air:!v.grounded,scale:.7,walking:v.grounded&&!!v.move,look:v.look});
if(towerAttack)renderSwordFxR1187(s,{x:v.x,y:210,z:sy(v.y)-12,face:v.face,attack:towerAttack});
for(const b of v.bats||[]){const y=sy(b.y);if(y<-65||y>385)continue;const o=located('tower-bat-'+b.id,bat,b.x,y,18,b.dead?Math.max(.1,b.deathT/.32):.75);animateBat(o,s.elapsed+b.id,b.dead);o.rotation.y=Math.max(-.65,Math.min(.65,b.vx/100));}
v.platforms.forEach((p,i)=>{const y=sy(p.y);if(y< -50||y>360)return;solid('platform-'+i,p.x+p.w/2,y-5,0,p.w,10,35,'#64747d');solid('platform-edge-'+i,p.x+p.w/2,y+.1,18,p.w,1.5,1, '#b4b6a4');});
for(const e of v.enemies)if(e.alive&&sy(e.y)>-60&&sy(e.y)<360)actor('tower-foe-'+e.id,{face:e.dir,walkPhase:s.elapsed*8},e.x,sy(e.y),9,'gang',{walking:true,scale:.55});
for(const c of v.crates)if(!c.broken&&sy(c.y)>-40&&sy(c.y)<350)located('tower-crate-'+c.id,crate,c.x,sy(c.y),12,.75);
for(const [arr,kind]of[[v.hearts,'heart'],[v.stars,'star'],[v.lifeUps,'life']])arr.forEach((p,i)=>{if(sy(p.y)>-30&&sy(p.y)<340)pickup('tower-'+kind+i,p,p.x,sy(p.y),13,kind);});
v.hazards.forEach((p,i)=>{const o=located('tower-hazard-'+i,()=>mesh(new T.Group(),new T.DodecahedronGeometry(1),material('#817582',.82)),p.x,sy(p.y),15,p.r||6);o.rotation.set(s.elapsed,s.elapsed*.7,0);});
}
function renderTetris(s){const v=s.tetris,colors=['#70d6e8','#cc5368','#e1a94d','#8a79db','#62b78c','#d96a4c','#7ab2e6'];
for(let y=0;y<v.grid.length;y++)for(let x=0;x<10;x++){const c=v.grid[y][x];if(c){solid('block-'+x+'-'+y,168+x*16,207-y*16,7,14.5,14.5,14,c.color);if(c.star)pickup('block-star-'+x+'-'+y,{},168+x*16,207-y*16,16,'star');}}
for(let i=0;i<v.cells.length;i++){const c=v.cells[i];if(c.y<0)continue;solid('fall-block-'+i,168+c.x*16,207-c.y*16,7,14.5,14.5,14,colors[v.piece.kind%colors.length]);if(c.star)pickup('fall-star-'+i,{},168+c.x*16,207-c.y*16,16,'star');}
actor('tetris-lira',{face:1},87,20,20,'lira',{scale:1.25,dance:true});
}
function updateUI(s){
const superButton=document.querySelector('[data-action="super"]');if(superButton){superButton.classList.toggle('ready',s.superMeter>=s.superCost);superButton.setAttribute('aria-label',s.superMeter>=s.superCost?'Суперудар готов':'Суперудар: нужно '+s.superCost+' заряда');}
const health=Math.round(s.player.hp/s.player.maxHp*100);el('liraHealth').firstElementChild.style.width=health+'%';el('liraHealth').setAttribute('aria-valuenow',String(health));el('liraSuper').firstElementChild.style.width=s.superMeter+'%';el('liraSuper').setAttribute('aria-valuenow',String(Math.round(s.superMeter)));
el('liraLives').textContent='♥ '+s.lives;el('liraScore').textContent=String(s.score).padStart(6,'0');el('liraStars').textContent=s.level===1&&s.r1203?`♦ ${s.r1203.rubies%20}/20 · LV ${s.r1203.skill}${s.r1203.weapon?' · '+s.r1203.weapon.toUpperCase()+' '+s.r1203.charges:''}`:'★ '+s.stars;
const activeLevel=campaign.last;el('liraChapter').textContent='СОН '+String(Math.max(1,chapterNumber(activeLevel))).padStart(2,'0')+' / 07';el('liraLevel').textContent=names[activeLevel]||names[1];
el('liraProgress').textContent=s.bike.active?(s.bike.intro?.active?'Подойди к мотоциклу · садись':'Погоня · '+Math.min(100,Math.floor(s.bike.distance/9800*100))+'%'):s.level===4?'Высота '+Math.max(0,Math.floor(s.tower.y))+' / 2280':s.level===5?'Этап '+s.tetris.stage+' / 5 · Линий '+s.tetris.lines:(descriptions[activeLevel]||descriptions[1]);
if(s.level===1&&!s.bike.active&&!s.bar.active&&s.enemies.some(e=>e.alive&&e.r955Boss==='night-enforcer'))el('liraProgress').textContent='Укрытия · B — граната ×'+s.cityR1238.ammo;
let notice=s.message;
 if(s.level===6){
  let dbg=document.getElementById('liraRuinsR1282Debug');
  const enabled=new URLSearchParams(location.search).get('ruinsDebug')==='1';
  if(enabled&&!dbg){dbg=document.createElement('pre');dbg.id='liraRuinsR1282Debug';dbg.style.cssText='position:absolute;bottom:12%;right:2%;z-index:20;padding:7px 10px;color:#f3d8a6;background:#161006dd;font:11px/1.4 monospace;pointer-events:none';root.append(dbg);}
  if(dbg){dbg.hidden=!enabled;const b=s.ruins.boss;dbg.textContent=enabled?`EPOCHS R1282\nBOSS: ${b?.state||'INACTIVE'}\nPHASE: ${b?.phase||'-'}\nATTACK: ${b?.attackKind||'-'}\nTIMER: ${(b?.stateTime||0).toFixed(2)} / ${(b?.stateDuration||0).toFixed(2)}\nSEALS: ${(s.ruins.mechanisms||[]).filter(m=>m.active).length}/3`:'';}
 }if(s.cinematic?.t>0)notice=s.cinematic.title+' · '+(s.cinematic.subtitle||'');if(s.space.insert?.t>0&&s.level===3)notice=s.space.insert.title+' · '+s.space.insert.sub;
const chamber=s.ruins?.secretRoom;
chamberHUD.style.display=chamber?'flex':'none';
if(chamber)chamberHUD.innerHTML='<div style="font-size:24px;margin-bottom:20px">ТАЙНАЯ КОМНАТА</div><div style="font-size:16px">ПРОБУДИ ТРИ ПЕЧАТИ</div><div style="font-size:36px;margin:18px 0;color:#9ef5d6">'+('● '.repeat(chamber.step))+('○ '.repeat(3-chamber.step))+'</div><div style="font-size:14px">A · АКТИВИРОВАТЬ &nbsp; B · ОТМЕНИТЬ</div><div style="font-size:14px;margin-top:12px">'+Math.ceil(14-chamber.time)+' СЕК.</div>';
comboBadge.style.display=s.combo?.count>=2&&s.combo?.time>0&&!s.paused?'block':'none';if(s.combo?.count>=2)comboBadge.textContent='COMBO ×'+s.combo.count;
const gm=s.grab;grappleMeter.style.display=gm?.active&&!s.paused?'block':'none';
if(gm?.active){root.querySelector('#liraGrappleLabel').textContent='TAP B TO ESCAPE  '+gm.taps+'/'+gm.required+' · '+gm.remaining.toFixed(1)+'s';root.querySelector('#liraGrappleFill').style.width=(100*gm.taps/gm.required)+'%';}
el('liraMessage').textContent=notice;el('liraMessage').classList.toggle('visible',!!notice&&s.started&&!s.paused);
const cineBox=el('liraCinematic'),cineImg=el('liraCinematicImg');
if(cineBox&&cineImg&&s.cinematic?.t>0&&cinematicArt[s.cinematic.artKey]){cineImg.src=cinematicArt[s.cinematic.artKey];el('liraCinematicTitle').textContent=s.cinematic.title||'';el('liraCinematicSub').textContent=s.cinematic.subtitle||'';el('liraCinematicSmall').textContent=(s.cinematic.title||'').includes('BOSS')?'BOSS SPLASH':'LEVEL SPLASH';cineBox.style.display='flex';cineBox.style.opacity=String(Math.max(.001,Math.min(1,s.cinematic.t/Math.max(.001,s.cinematic.duration))));} else if(cineBox) cineBox.style.display='none';
const boss=s.level===3?s.space.boss:s.level===6?s.ruins.boss:s.enemies.find(e=>e.type==='boss'&&e.alive);
el('liraBoss').hidden=!boss||boss.hp<=0||!s.started; if(boss){el('liraBoss').querySelector('i').style.width=Math.max(0,boss.hp/(boss.maxHp||780)*100)+'%';el('liraBoss').querySelector('span').textContent=s.level===2?'ABYSSAL OCTOPUS':s.level===6?'ХРАНИТЕЛЬ ЭПОХ':s.level===3?'THE VOID':'NIGHT ENFORCER';}
if(activeBonus&&s.started&&s.victory)completeCampaign(campaign.last);
const next=confirmNew?'confirm':s.levelSelect?'levels':!s.started?'title':s.gameOver?'over':s.victory?'win':s.paused?'pause':'none';
if(next!==menuMode){menuMode=next;el('liraMenu').classList.toggle('is-levels',next==='levels');el('liraMenu').classList.toggle('is-title',next==='title');const shown=next!=='none';el('liraMenu').hidden=!shown;document.body.classList.toggle('menu-open',shown);el('liraLevelList').hidden=next!=='levels';const hasSave=s.saved||campaign.completed.length>0||['andrik-city-3d-r1289','andrik-portrait-r1280','andrik-ruins-3d-r1285'].some(key=>savedJson(key));el('liraNew').hidden=next==='confirm'||next==='levels'||(!s.started&&!hasSave);el('liraLevels').hidden=next==='levels'||(next==='title'&&nextForResume()===undefined);
el('liraMenuTitle').innerHTML=next==='title'?'Dreaming of<em>Líra</em>':next==='pause'?'Сон<em>на паузе</em>':next==='levels'?'Семь<em>миров</em>':next==='win'?'Сон<em>пройден</em>':next==='confirm'?'Новый<em>сон?</em>':'Попробуй<em>снова</em>';
el('liraMenuText').innerHTML=next==='title'?'Полная 3D-кампания: Streets → Portrait → Ruins → Ocean → Space → Tower → Blocks.':next==='pause'?'Прогресс сохранён. Продолжи, когда будешь готов. После победы на улицах тебя ждёт побег на мотоцикле.':next==='levels'?('Пройдено '+campaign.completed.length+' из '+campaignOrder.length+' · Выбери открытый мир.'):next==='win'?(campaign.completed.length<7?'Следующий мир уже открыт. Продолжай путь.':'Все семь миров пройдены. Ты пробудился.') :next==='confirm'?'Текущее прохождение будет заменено. Начать с первого мира?':'Сон ещё не окончен. Продолжи с начала этого мира.';
el('liraStart').innerHTML=(next==='title'?(nextForResume()===undefined?'Выбрать мир':hasSave?'Продолжить сон':'Войти в сон'):next==='levels'?'Назад':next==='confirm'?'Начать заново':next==='win'?(campaign.completed.length<7?'Следующий мир':'Открыть миры'):next==='over'?'Попробовать снова':'Продолжить')+' <span>→</span>';
el('liraLevels').textContent=next==='confirm'?'Отмена':next==='levels'?'Миры':'Выбрать мир';
if(next==='levels'){
 el('liraLevelList').replaceChildren();
 for(const [index,id] of campaignOrder.entries()){
  const b=document.createElement('button');b.className='lira3d-button';
  b.disabled=!campaign.unlocked.includes(id);
  b.innerHTML='<small>СОН '+String(index+1).padStart(2,'0')+(b.disabled?' · ЗАКРЫТ':campaign.completed.includes(id)?' · ✓':'')+'</small>'+names[id];
  b.onclick=()=>{confirmNew=false;selectCampaign(id,false);};
  el('liraLevelList').append(b);
 }
}
if(shown&&coarse)el('liraHelp').innerHTML='Крестовина слева — движение без разворота · справа — камера.<br>A — прыжок ×2 · B — меч / бита, удержание — гитара.<br>C — действие / крик · A+B вместе — уклонение.<br>Оружие и улучшения — в паузе.';
}
}
el('liraStart').onclick=primaryAction;
el('liraNew').onclick=()=>{confirmNew=!confirmNew;menuMode='';};
el('liraLevels').onclick=()=>{if(confirmNew){confirmNew=false;menuMode='';updateUI(game.snapshot());return;}if(activeChapter){activeChapter.close();return;}returnToChapters();};
el('liraPause').onclick=()=>game.pause();
el('liraSound').onclick=()=>{sound=!sound;game.sound(sound);el('liraSound').textContent=sound?'♪':'×';el('liraSound').setAttribute('aria-pressed',String(sound));el('liraSound').setAttribute('aria-label',sound?'Выключить звук':'Включить звук');};
el('liraFullscreen').onclick=async()=>{try{if(document.fullscreenElement)await document.exitFullscreen();else await document.getElementById('gameShell').requestFullscreen();}catch{el('liraMessage').textContent='Полный экран недоступен в этом браузере';el('liraMessage').classList.add('visible');}};
root.addEventListener('keydown',e=>{if(e.target.closest('button,select,a'))e.stopPropagation();});
window.addEventListener('keydown',e=>{if(portraitActive||!document.body.classList.contains('lira3d')||e.target?.closest?.('button,select,a'))return;if(['Escape','Enter','KeyP'].includes(e.code)){e.preventDefault();e.stopImmediatePropagation();if(confirmNew){confirmNew=false;menuMode='';}else{const s=game.snapshot();if(!s.started||s.paused||s.gameOver||s.victory)primaryAction();else game.pause();}}},true);
canvas.addEventListener('webglcontextlost',e=>{e.preventDefault();game.pause();window.dispatchEvent(new CustomEvent('lira3d-error',{detail:'Браузер потерял WebGL-контекст. Прогресс сохранён. Нажми повторный запуск.'}));});
document.body.classList.add('lira3d');
function render(s){
if(portraitActive||story.visible||window.AndrikLiraLaunch?.visible?.())return;
// Scene completion is handled by 3D chapter callbacks, never by the hidden legacy simulation.
lastSnapshot=s;used.clear();const nextMode=s.level===2&&s.ocean.cavern?'cavern':s.bar.active?'bar':s.bike.active?'bike':({1:'city',2:'ocean',3:'space',4:'tower',5:'tetris',6:'ruins'})[s.level];setMode(nextMode);
const now=performance.now(),dt=now-lastFrame;lastFrame=now;frameCount++;
if(s.started&&!s.paused&&!document.hidden&&dt>40&&dt<200)slow++;else slow=Math.max(0,slow-.3);
if(quality==='auto'&&!autoLow&&slow>90){autoLow=true;qualityApply();}
const t=s.started?s.elapsed:now/1000;const planar=s.level>=3&&s.level<=5,cam=s.bike.active?0:s.bar.active?0:planar?0:s.cameraX;
moveWorld(world,s.bike.active?s.bike.distance*.7:cam,t);
if(s.level===6)animateRuinsWorld(world,t);
if(s.bike.active){world.group.position.x=-s.bike.distance*.7;}else world.group.position.x=0;
if(planar){camera.fov=36;camera.position.set(240,135,425);camera.lookAt(240,135,0);scene.fog.density=.0008;}
else{camera.fov=36;camera.position.set(cam+240,210,460);camera.lookAt(cam+240,43,0);scene.fog.density=.0010;}
if(camera.aspect<1&&!planar){camera.position.z=600;camera.position.y=300;camera.lookAt(cam+220,50,0);}
if(s.level===6&&s.started){
 // Perspective 3/4 over the existing 2.5D mechanics. No independent steering basis.
 const p=s.player, x=p.x;camera.fov=54;
 camera.position.set(x+108,145,camera.aspect<1?335:280);
 camera.lookAt(x+18,57,floorZ(p.y));
 scene.fog.density=.00075;
 }
if(s.level===1&&!s.bike.active&&!s.bar.active&&s.enemies.some(e=>e.alive&&e.r955Boss==='night-enforcer')){camera.position.set(cam+240,255,camera.aspect<1?690:545);camera.lookAt(cam+240,78,0);}
camera.updateProjectionMatrix();
if(s.shake>0&&!reduced&&s.started&&!s.paused){camera.position.x+=Math.sin(t*47)*Math.min(s.shake,6)*.2;camera.position.y+=Math.sin(t*53)*Math.min(s.shake,6)*.15;}
sun.position.set(cam-90,370,200);sun.target.position.set(cam+220,0,0);spot.position.x=cam+45;
if(s.bike.active)renderBike(s);else if(s.level===3)renderSpace(s);else if(s.level===4)renderTower(s);else if(s.level===5)renderTetris(s);else if(!s.started){actor('title-lira',{face:-.3},360,0,25,'lira',{scale:1.65,presentationYaw:-.17});}else renderGround(s,cam);
for(const [key,o]of pool)if(!used.has(key))o.visible=false;
if(frameCount%180===0)for(const [key,o]of pool)if(!used.has(key)){dynamic.remove(o);release(o);pool.delete(key);}
if(now-lastUI>80||!frameCount){updateUI(s);lastUI=now;}
const flashBoost=Math.max(0,Math.min(reduced?.15:.85,(s.flash||0)*2.8));
renderer.toneMappingExposure=1.38+flashBoost;
rim.intensity=1.3+flashBoost*5.4;
spot.intensity=2800+flashBoost*10500;
const sf=el('liraSpaceFlash');
if(sf){let op=0;const sp=s.space?.super;if(sp){const u=Math.max(0,Math.min(1,sp.t/Math.max(.001,sp.duration)));op=Math.max(0,1-Math.abs(u-.41)/.115)*.96;if(u>.50)op=Math.max(op,Math.max(0,1-u)*.16);}sf.style.opacity=String(reduced?op*.18:op);}
renderer.render(scene,camera);
canvas.dataset.scene=mode;canvas.dataset.quality=renderer.shadowMap.enabled?'high':'low';canvas.dataset.objects=String(renderer.info.render.calls);
}
game.attachRenderer(render);render(game.snapshot());
}

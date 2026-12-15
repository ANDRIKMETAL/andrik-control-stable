#!/usr/bin/env node
import fs from 'node:fs';
import process from 'node:process';
import {spawn,spawnSync} from 'node:child_process';
import {Readable} from 'node:stream';
import {pipeline} from 'node:stream/promises';

const CONFIG='/etc/andrik-radio-web-r627.json';
const AGENT_VERSION_R803='R1279-FB-GUARD+R1278-TCP+R1269-HOST-MIC-R1396+R1265-R2-GOLD-RESTORE+R1264-FULLSCREEN-CONTROL+R1263-FACEBOOK-SYNC+R1356-RELAY-AWARE+R1319-HOST-PUMP+R1307-TIKTOK-INGEST+R1639-CLIP-SYNC+R1640-ROTATION';
const DIAG_DIR_R803='/var/cache/andrik-radio-r622/diagnostics';
const DIAG_AGENT_LOG_R803=DIAG_DIR_R803+'/r803-agent-events.ndjson';
const DIAG_AGENT_MAX_BYTES_R803=1024*1024;
const DIAG_AGENT_RING_LIMIT_R803=80;
const CONFIG_CANDIDATES=[CONFIG,'/etc/andrik-radio-web.json','/etc/andrik-radio-web-r629.json','/etc/andrik-radio-web-r630.json','/etc/andrik-radio-web-r631.json'];
const TICKER_FILE='/var/cache/andrik-radio-r622/live-ticker.txt';
const VISUAL_DIR='/var/cache/andrik-radio-r622/visuals';
const VISUAL_PROTECT_FILES=[`${VISUAL_DIR}/.protect-local-visuals-r656`,`${VISUAL_DIR}/.protect-local-visuals-r655`];
function visualsProtected(){return VISUAL_PROTECT_FILES.some(path=>fs.existsSync(path));}
const RADIO_ENV='/etc/andrik-radio.env';
const VISUAL_MANUAL_MARKER='/var/cache/andrik-radio-r622/visuals/.manual-visual-r658';
const VISUAL_AUTO_R658='/usr/local/sbin/andrik-visual-auto-r703';
const AIR_RESTORE_R925='/usr/local/sbin/andrik-radio-air-restore-r925';
const R2_GOLD_RESTORE_R1265='/usr/local/sbin/andrik-radio-r2-gold-restore-r1265';
const R2_GOLD_ARCHIVE_R1265='ANDRIK-GOLD-COMPACT-20261007T193449Z.tar.gz';
const R2_GOLD_SHA256_R1265='3f9fa3ae4835929bd91373df4739feabef5d1791328f7ab2ffd4ea432861184d';
const R2_GOLD_WORKDIR_R1265='/var/cache/andrik-radio-r622/gold-restore-r1265';
const SCREEN_RESTORE_R926='/usr/local/sbin/andrik-radio-screen-restore-r926';
const FULLSCREEN_R1383='/usr/local/sbin/andrik-radio-fullscreen-r1383';
const SAFE_CACHE_CLEAN_R867='/usr/local/sbin/andrik-radio-safe-cache-clean-r867';
const SAFE_PROCESS_CLEAN_R1026='/usr/local/sbin/andrik-radio-safe-cleanup-r1026';
const LOUDNESS_NEW_R1098='/usr/local/sbin/andrik-radio-loudness-new-r1098';
const LOUDNESS_UNIT_R1137='andrik-loudness-r1098.service';
const LOUDNESS_DIR_R1137='/var/cache/andrik-radio-r622/audio';
const LOUDNESS_LOG_R1137='/var/log/andrik-loudness-r1098.log';
const LOUDNESS_UNIT_FILE_R1137='/etc/systemd/system/andrik-loudness-r1098.service';
const LOUDNESS_SCANNER_R1137='/usr/local/lib/andrik-radio-loudness-scan-r1098.py';
let loudnessStatusCacheR1137={at:0,value:null};
const AUDIO_SYNC_R949='/usr/local/sbin/andrik-audio-sync-r949';
const AUDIO_SYNC_STATE_R949='/var/lib/andrik-radio/audio-sync-r949.json';
const VISUAL_FILES=Object.freeze({morning:'stream-morning-master-r703.mp4',day:'stream-day-master-r620.mp4',evening:'stream-evening-master-r620.mp4',night:'stream-night-master-r620.mp4'});
const DEFAULT_TICKER='ANDRIK METAL RADIO 24/7   •   ANDRIKMETAL.COM   •   НОВЫЕ СИНГЛЫ И АЛЬБОМЫ ANDRIK   •   ПОДПИСЫВАЙТЕСЬ • СТАВЬТЕ ЛАЙКИ • КОММЕНТИРУЙТЕ   •   ';
const BASE=process.env.ANDRIK_CONTROL_BASE||'https://andrikmetal.com';
const TIKTOK_ENV_R1304='/etc/andrik-radio-tiktok.env';
let lastTikTokBootstrapAtR1304=0;
const FACEBOOK_ENV_R1263='/etc/andrik-radio-facebook.env';
const FACEBOOK_RELAY_UNIT_R1263='andrik-facebook-relay-r1356.service';
const FACEBOOK_RELAY_STATUS_R1263='/run/andrik-facebook-relay-r1356.json';
const FACEBOOK_RELAY_CONSUMER_PORT_R1263=19362;

let hostPumpR1319={active:false,mode:'camera',sessionId:'',nextSeq:0,authorization:'',startedAt:0,lastChunkAt:0,bytes:0,chunks:0,lastError:''};
function stopHostPumpR1319(reason='stop'){
  const previous={...hostPumpR1319};
  hostPumpR1319={active:false,mode:'camera',sessionId:'',nextSeq:0,authorization:'',startedAt:0,lastChunkAt:0,bytes:0,chunks:0,lastError:reason};
  return previous;
}
async function localHostChunkR1319(sessionId,seq,bytes){
  const micOnly=hostPumpR1319.mode==='mic';
  const localPath=micOnly?'/control/host-mic-chunk-r1396':'/control/host-chunk-r1319';
  const r=await fetch(`http://127.0.0.1:8080${localPath}?session=${encodeURIComponent(sessionId)}&seq=${encodeURIComponent(seq)}`,{
    method:'POST',headers:{'content-type':'application/octet-stream','user-agent':micOnly?'ANDRIK-Radio-Web-Agent-R1396':'ANDRIK-Radio-Web-Agent-R1319'},body:bytes,signal:AbortSignal.timeout(8000)
  });
  const text=await r.text();let data={};try{data=JSON.parse(text)}catch(_){data={ok:false,error:text||`HTTP ${r.status}`}}
  if(!r.ok||!data.ok){const e=new Error(data.error||`host-local-http-${r.status}`);e.data=data;throw e}
  return data;
}
async function ackHostChunkR1319(headers,sessionId,seq){
  const r=await fetch(`${BASE}/api/radio-agent-r1253/host-chunk?session=${encodeURIComponent(sessionId)}&seq=${encodeURIComponent(seq)}`,{method:'DELETE',headers:{authorization:headers.authorization,'user-agent':'ANDRIK-Radio-Web-Agent-R1319'},signal:AbortSignal.timeout(8000)});
  if(!r.ok&&r.status!==404)throw new Error(`host-ack-http-${r.status}`);
}
async function hostPumpLoopR1319(headers,sessionId,mode='camera'){
  const auth=headers.authorization||'';
  hostPumpR1319={active:true,mode:mode==='mic'?'mic':'camera',sessionId,nextSeq:0,authorization:auth,startedAt:Date.now(),lastChunkAt:0,bytes:0,chunks:0,lastError:''};
  while(hostPumpR1319.active&&hostPumpR1319.sessionId===sessionId){
    const seq=hostPumpR1319.nextSeq;
    try{
      const r=await fetch(`${BASE}/api/radio-agent-r1253/host-chunk?session=${encodeURIComponent(sessionId)}&seq=${encodeURIComponent(seq)}`,{headers:{authorization:auth,'user-agent':'ANDRIK-Radio-Web-Agent-R1319'},signal:AbortSignal.timeout(8000)});
      if(r.status===204||r.status===404){await sleep(140);continue}
      if(!r.ok)throw new Error(`host-chunk-http-${r.status}`);
      const bytes=new Uint8Array(await r.arrayBuffer());
      if(!bytes.byteLength){await sleep(100);continue}
      await localHostChunkR1319(sessionId,seq,bytes);
      await ackHostChunkR1319({authorization:auth},sessionId,seq);
      if(!hostPumpR1319.active||hostPumpR1319.sessionId!==sessionId)break;
      hostPumpR1319.nextSeq=seq+1;hostPumpR1319.lastChunkAt=Date.now();hostPumpR1319.bytes+=bytes.byteLength;hostPumpR1319.chunks++;
    }catch(error){
      hostPumpR1319.lastError=diagSanitizeR803(error?.message||error,300);
      if(/host-session-mismatch|host mode is not armed|host-mic-session-mismatch/i.test(String(error?.message||error))){
        hostPumpR1319.active=false;
        fetch(`${BASE}/api/radio-agent-r1253/host-cleanup?session=${encodeURIComponent(sessionId)}`,{method:'DELETE',headers:{authorization:auth,'user-agent':'ANDRIK-Radio-Web-Agent-R1319'},signal:AbortSignal.timeout(12000)}).catch(()=>{});
        break;
      }
      // R2 keeps an un-ACKed chunk, so retrying the same sequence is safe.
      await sleep(350);
    }
  }
}
function startHostPumpR1319(headers,sessionId,mode='camera'){
  stopHostPumpR1319('restart');
  hostPumpLoopR1319(headers,sessionId,mode).catch(error=>{hostPumpR1319.lastError=diagSanitizeR803(error?.message||error,300);hostPumpR1319.active=false});
  return true;
}

const sleep=ms=>new Promise(r=>setTimeout(r,ms));
const clean=v=>String(v??'').trim();
let agentDiagRingR803=[];
let previousObservedR803=null;
let lastIncidentFingerprintR803='';
let lastIncidentAtR803=0;
function diagSanitizeR803(value,max=1400){
  let text=String(value??'').replace(/[\r\t]+/g,' ').replace(/\n+/g,' | ').replace(/\s+/g,' ').trim();
  text=text.replace(/rtmps?:\/\/[^\s"']+/gi,'rtmps://[redacted]');
  text=text.replace(/(?:Bearer\s+)[A-Za-z0-9._~+\/-]+/gi,'Bearer [redacted]');
  text=text.replace(/\/var\/cache\/andrik-radio-r622\/[^\s"']+/g,m=>'<cache>/'+m.split('/').pop());
  text=text.replace(/\/opt\/andrik-radio\/[^\s"']+/g,m=>'<app>/'+m.split('/').pop());
  return text.slice(0,max);
}
function loadAgentDiagR803(){
  try{
    if(!fs.existsSync(DIAG_AGENT_LOG_R803))return;
    const lines=fs.readFileSync(DIAG_AGENT_LOG_R803,'utf8').trim().split(/\n+/).slice(-DIAG_AGENT_RING_LIMIT_R803);
    agentDiagRingR803=lines.map(x=>{try{return JSON.parse(x)}catch(_){return null}}).filter(Boolean);
  }catch(_){}
}
function appendAgentDiagR803(event,data={}){
  try{
    fs.mkdirSync(DIAG_DIR_R803,{recursive:true});
    const safe={};
    for(const [k,v] of Object.entries(data||{})){
      if(v===null||v===undefined||typeof v==='boolean'||typeof v==='number')safe[k]=v;
      else safe[k]=diagSanitizeR803(typeof v==='object'?JSON.stringify(v):v,k==='journal'?6000:2400);
    }
    const rec={at:new Date().toISOString(),event:diagSanitizeR803(event,80),agentPid:process.pid,...safe};
    agentDiagRingR803.push(rec);
    if(agentDiagRingR803.length>DIAG_AGENT_RING_LIMIT_R803)agentDiagRingR803=agentDiagRingR803.slice(-DIAG_AGENT_RING_LIMIT_R803);
    try{
      if(fs.existsSync(DIAG_AGENT_LOG_R803)&&fs.statSync(DIAG_AGENT_LOG_R803).size>DIAG_AGENT_MAX_BYTES_R803){
        try{fs.unlinkSync(DIAG_AGENT_LOG_R803+'.previous')}catch(_){}
        fs.renameSync(DIAG_AGENT_LOG_R803,DIAG_AGENT_LOG_R803+'.previous');
      }
    }catch(_){}
    fs.appendFileSync(DIAG_AGENT_LOG_R803,JSON.stringify(rec)+'\n','utf8');
    return rec;
  }catch(_){return null}
}
function snapshotR803(status,reason){
  const ff=run('ps',['-C','ffmpeg','-o','pid=,ppid=,%cpu=,%mem=,stat=,etime=','--sort=-%cpu'],10000);
  const svc=run('systemctl',['show','andrik-radio.service','-p','MainPID','-p','TasksCurrent','-p','MemoryCurrent','-p','CPUUsageNSec','--no-pager'],10000);
  const journal=run('journalctl',['-u','andrik-radio.service','--since','-25 seconds','--no-pager','-o','short-iso','-n','60'],12000);
  return {
    reason,
    service:status?.service||'',producer:Boolean(status?.producer),publisher:Boolean(status?.publisher),
    videoFeederRunning:Boolean(status?.videoFeederRunning),clipActive:Boolean(status?.clipActive),
    current:status?.current||'',next:status?.next||'',rtmps:Number(status?.rtmpsEstablishedConnectionsR792||0),
    transportHealthy:status?.transportHealthy!==false,lastError:status?.lastError||'',lastFfmpegLine:status?.lastFfmpegLine||'',
    metrics:status.metricsR1183,runtime:status.runtimeMetricsR1160K,load:status.metricsR1183?.load?.join(' ')||'',ffmpeg:ff.output,serviceStats:svc.output,journal:journal.output
  };
}
function mergeDiagnosticsR803(serverDiag){
  const server=serverDiag&&typeof serverDiag==='object'?serverDiag:{};
  const serverEvents=Array.isArray(server.events)?server.events:[];
  const all=[...serverEvents,...agentDiagRingR803]
    .filter(x=>x&&x.at)
    .sort((a,b)=>String(a.at).localeCompare(String(b.at)))
    .slice(-120);
  return {version:'R1183',lastEventAt:all.at(-1)?.at||server.lastEventAt||null,latest:all.at(-1)||server.latest||null,events:all,logFile:'r803-agent-events.ndjson + r802-events.ndjson'};
}
function observeStatusR803(status){
  const prev=previousObservedR803;
  const err=clean(status?.lastError||'');
  const ff=clean(status?.lastFfmpegLine||'');
  const severe=/visual feeder exit|packet corrupt|invalid nal|missing picture|corrupt input|broken pipe|non-monoton|timestamp|restart|ffmpeg|no live h264 feeder|r813|clean idr|watchdog|non-existing PPS|decode_slice_header|no frame|queue blocking|NO-PROGRESS/i.test(err+' '+ff);
  const stateDrop=Boolean(prev)&&(prev.publisher&&!status.publisher||prev.producer&&!status.producer||prev.videoFeederRunning&&!status.videoFeederRunning&&!status.clipActive||prev.service==='active'&&status.service!=='active');
  const changedError=Boolean(err||ff)&&(!prev||err!==prev.lastError||ff!==prev.lastFfmpegLine);
  const publisherChanged=Boolean(prev?.publisherPid&&status.runtimeMetricsR1160K?.publisherPid&&prev.publisherPid!==status.runtimeMetricsR1160K.publisherPid);
  if((severe&&changedError)||stateDrop||publisherChanged){
    const reason=publisherChanged?'publisher-pid-changed':stateDrop?'runtime-state-drop':'error-change';
    const fingerprint=[reason,err,ff,status?.service,status?.publisher,status?.producer,status?.videoFeederRunning].join('|');
    const now=Date.now();
    if(!lastIncidentAtR803||now-lastIncidentAtR803>=30000){
      appendAgentDiagR803('agent-incident',snapshotR803(status,reason));
      lastIncidentFingerprintR803=fingerprint;lastIncidentAtR803=now;
    }
  }
  previousObservedR803={publisherPid:status.runtimeMetricsR1160K?.publisherPid||0,service:status?.service||'',publisher:Boolean(status?.publisher),producer:Boolean(status?.producer),videoFeederRunning:Boolean(status?.videoFeederRunning),lastError:err,lastFfmpegLine:ff};
  const merged=mergeDiagnosticsR803(status?.diagnosticsR802||status?.diagnosticsR803);
  // R1219: one canonical diagnostics ring. R802/R813/R814 were aliases of this exact
  // object and made Control ingest the same journal four times.
  delete status.diagnosticsR802;delete status.diagnosticsR813;delete status.diagnosticsR814;
  status.diagnosticsR803=merged;
  return status;
}
loadAgentDiagR803();
let busy=null;
let lastYoutubeEnsureAtR721=0;

async function maybeEnsureYoutubeLiveR721(headers,status){
  if(!status || status.service!=='active' || !status.publisher)return null;
  const now=Date.now();
  // R720: check YouTube LIVE every ~120 s while the encoder is publishing, so the public LIVE badge
  // is recovered quickly after a transient YouTube/API state drop.
  if(now-lastYoutubeEnsureAtR721<120000)return null;
  lastYoutubeEnsureAtR721=now;
  try{
    const d=await jsonFetch(BASE+'/api/radio-agent-r721/youtube-ensure',{method:'POST',headers,body:'{}'});
    const live=Boolean(d?.active)||String(d?.lifeCycleStatus||'').toLowerCase()==='live';
    if(!live && d?.pending)lastYoutubeEnsureAtR721=Date.now()-40000; // retry in ~20 s while YouTube moves CREATED/READY/TESTING -> LIVE
    if(d?.recovered || !live || d?.ok===false){
      console.log(new Date().toISOString(),'YouTube LIVE self-heal:',JSON.stringify(d));
    }
    return d;
  }catch(e){
    lastYoutubeEnsureAtR721=Date.now()-40000; // retry in ~20 s after temporary Control/API failure
    console.error(new Date().toISOString(),'YouTube LIVE self-heal:',e.message||e);
    return null;
  }
}

function migrateConfig(){
  if(fs.existsSync(CONFIG))return;
  for(const candidate of CONFIG_CANDIDATES.slice(1)){
    try{const d=JSON.parse(fs.readFileSync(candidate,'utf8'));if(clean(d?.token)){fs.copyFileSync(candidate,CONFIG);fs.chmodSync(CONFIG,0o600);return;}}catch(_){}
  }
}
function readConfig(){migrateConfig();try{return JSON.parse(fs.readFileSync(CONFIG,'utf8'))}catch(_){return {}}}
function writeConfig(data){fs.writeFileSync(CONFIG,JSON.stringify(data,null,2)+'\n',{mode:0o600});try{fs.chmodSync(CONFIG,0o600)}catch(_){}}
async function jsonFetch(url,options={}){const r=await fetch(url,options);const d=await r.json().catch(()=>({}));if(!r.ok)throw new Error(clean(d.error||d.message||`HTTP ${r.status}`));return d}
async function localControlR721(path){return jsonFetch('http://127.0.0.1:8080'+path,{method:'POST',headers:{'content-type':'application/json','user-agent':'ANDRIK-Radio-Web-Agent-R803'}})}

function validateFacebookTargetR1263(value){
  try{
    const v=clean(value),u=new URL(v);
    if(u.protocol!=='rtmps:'||u.hostname.toLowerCase()!=='live-api-s.facebook.com')return false;
    if(!/^\/rtmp\/FB-/i.test(u.pathname||''))return false;
    return !/\s/.test(v);
  }catch(_){return false}
}
function persistFacebookTargetR1263(target){
  const value=clean(target);
  if(!validateFacebookTargetR1263(value))throw new Error('invalid-facebook-target-from-secure-control');
  const tmp=FACEBOOK_ENV_R1263+'.tmp-'+process.pid+'-'+Date.now();
  fs.writeFileSync(tmp,`# ANDRIK R1263 secure Control sync\nFACEBOOK_STREAM_URL=${value}\n`,{mode:0o600});
  try{
    if(fs.existsSync(FACEBOOK_ENV_R1263)){
      const st=fs.statSync(FACEBOOK_ENV_R1263);
      try{fs.chownSync(tmp,st.uid,st.gid)}catch(_){}
    }
    fs.chmodSync(tmp,0o600);
    fs.renameSync(tmp,FACEBOOK_ENV_R1263);
    fs.chmodSync(FACEBOOK_ENV_R1263,0o600);
  }catch(e){try{fs.unlinkSync(tmp)}catch(_){};throw e}
  return true;
}
async function syncFacebookTargetR1263(headers){
  const d=await jsonFetch(BASE+'/api/radio-agent-r1250/facebook-bootstrap',{method:'GET',headers});
  if(!d?.configured||!d?.target)throw new Error('Facebook Persistent Stream Key не сохранён в Secure Control');
  persistFacebookTargetR1263(d.target);
  appendAgentDiagR803('facebook-r1263-config-synced',{configured:true,source:d.source||'',updatedAt:d.updatedAt||null});
  return {configured:true,source:d.source||'',updatedAt:d.updatedAt||null};
}
function facebookRelayStatusR1263(){
  let status=null;
  try{status=JSON.parse(fs.readFileSync(FACEBOOK_RELAY_STATUS_R1263,'utf8'))}catch(_){}
  const unit=run('systemctl',['is-active',FACEBOOK_RELAY_UNIT_R1263],8000);
  const sockets=run('ss',['-ltn'],8000).output||'';
  return {installed:fs.existsSync('/etc/systemd/system/'+FACEBOOK_RELAY_UNIT_R1263),active:unit.ok&&/^active\b/.test(unit.output),consumerListening:sockets.includes('127.0.0.1:'+FACEBOOK_RELAY_CONSUMER_PORT_R1263),producer:Boolean(status?.producer),consumer:Boolean(status?.consumer)};
}
async function ensureFacebookRelayR1263(){
  let r=facebookRelayStatusR1263();
  if(!r.installed)return r;
  if(!r.active||!r.consumerListening){
    const start=await runAsync('systemctl',['start',FACEBOOK_RELAY_UNIT_R1263],20000);
    if(!start.ok)throw new Error('R1356 relay не запускается: '+start.output);
    for(let i=0;i<15;i++){await sleep(200);r=facebookRelayStatusR1263();if(r.active&&r.consumerListening)break}
  }
  if(!r.active||!r.consumerListening)throw new Error('R1356 relay не готов на 127.0.0.1:19362');
  return r;
}

function localTikTokTargetPresentR1304(){
  try{
    if(!fs.existsSync(TIKTOK_ENV_R1304))return false;
    const t=fs.readFileSync(TIKTOK_ENV_R1304,'utf8');
    return /^\s*TIKTOK_STREAM_URL\s*=\s*rtmps?:\/\//mi.test(t) || (/^\s*TIKTOK_(?:RTMP_)?SERVER(?:_URL)?\s*=.+$/mi.test(t)&&/^\s*TIKTOK_(?:STREAM|LIVE|RTMP)?_?KEY\s*=.+$/mi.test(t));
  }catch(_){return false}
}
function persistTikTokTargetR1304(target){
  const value=clean(target);
  if(!/^rtmps?:\/\//i.test(value))throw new Error('invalid TikTok ingest target');
  fs.writeFileSync(TIKTOK_ENV_R1304,`# ANDRIK R1305 secure auto-import\nTIKTOK_STREAM_URL=${value}\n`,{mode:0o600});
  try{fs.chmodSync(TIKTOK_ENV_R1304,0o600)}catch(_){}
}
async function maybeAutoBootstrapTikTokR1304(headers,status){
  const now=Date.now();
  const tt=status?.tiktokR1303||{};
  if(tt?.running)return null;
  if(now-lastTikTokBootstrapAtR1304<30000)return null;
  lastTikTokBootstrapAtR1304=now;
  try{
    if(!localTikTokTargetPresentR1304()){
      const d=await jsonFetch(BASE+'/api/radio-agent-r1305/tiktok-bootstrap',{method:'GET',headers});
      if(!d?.configured||!d?.target)return null;
      persistTikTokTargetR1304(d.target);
      appendAgentDiagR803('tiktok-r1304-config-imported',{configured:true});
    }
    // R1305: the radio server owns the daily schedule. The agent only imports the
    // secret ingest and asks the local scheduler to reconcile; it never forces 24/7 LIVE.
    const d=await localControlR721('/control/tiktok-schedule-reconcile');
    appendAgentDiagR803('tiktok-r1305-schedule-reconcile',{running:Boolean(d?.running||d?.tiktok?.running),inside:Boolean(d?.schedule?.inside||d?.tiktok?.schedule?.inside)});
    return d;
  }catch(error){
    // Zero-touch bootstrap retries quietly; never log a target/key.
    appendAgentDiagR803('tiktok-r1304-bootstrap-wait',{error:diagSanitizeR803(error?.message||error,240)});
  }
  return null;
}

function run(cmd,args=[],timeout=30000){const r=spawnSync(cmd,args,{encoding:'utf8',timeout,maxBuffer:1024*1024*2});const out=[r.stdout,r.stderr].filter(Boolean).join('\n').trim();return {ok:r.status===0,output:out||`${cmd} exit ${r.status}`,status:r.status};}
function runAsync(cmd,args=[],timeout=240000){
  return new Promise(resolve=>{
    const child=spawn(cmd,args,{stdio:['ignore','pipe','pipe']});
    let out='',err='',done=false;
    const finish=(ok,status)=>{if(done)return;done=true;clearTimeout(timer);resolve({ok,output:[out,err].filter(Boolean).join('\n').trim()||`${cmd} exit ${status}`,status});};
    const timer=setTimeout(()=>{try{child.kill('SIGTERM')}catch(_){};setTimeout(()=>{try{child.kill('SIGKILL')}catch(_){}},2500).unref();finish(false,'timeout');},timeout);
    child.stdout.on('data',d=>{out=(out+String(d)).slice(-150000)});
    child.stderr.on('data',d=>{err=(err+String(d)).slice(-150000)});
    child.once('error',e=>finish(false,e.code||1));
    child.once('exit',(code,signal)=>finish(code===0,code??signal??1));
  });
}
function audioSyncStateR949(){
  try{
    const d=JSON.parse(fs.readFileSync(AUDIO_SYNC_STATE_R949,'utf8'));
    const ms=Number(d?.targetMs);
    return {targetMs:Number.isFinite(ms)?Math.max(-2000,Math.min(2000,ms)):0,updatedAt:d?.updatedAt||null,files:Number(d?.files||0),source:d?.source||'r973-bidirectional-2s'};
  }catch(_){return {targetMs:0,updatedAt:null,files:0,source:'r958-default'};}
}
function currentTicker(){try{return clean(fs.readFileSync(TICKER_FILE,'utf8'))}catch(_){return DEFAULT_TICKER}}
function diskRootR1015(){
  try{
    const r=run('df',['-B1','-P','/'],8000);
    if(!r.ok)return {ok:false,error:clean(r.output)};
    const lines=String(r.output||'').trim().split(/\r?\n/).filter(Boolean);
    const row=lines.at(-1)||'';
    const m=row.match(/^(\S+)\s+(\d+)\s+(\d+)\s+(\d+)\s+(\d+)%\s+(.+)$/);
    if(!m)return {ok:false,error:'df-parse-failed',raw:row};
    return {ok:true,filesystem:m[1],totalBytes:Number(m[2]),usedBytes:Number(m[3]),availableBytes:Number(m[4]),usedPercent:Number(m[5]),mount:clean(m[6])||'/'};
  }catch(error){return {ok:false,error:clean(error?.message||error)};}
}
function recoveryStateR1015(){
  const latestLink='/opt/andrik-radio/backups/GOLD-FULL-LATEST.tar.gz';
  const latestText='/opt/andrik-radio/backups/GOLD-FULL-LATEST.txt';
  let latestGold='';
  try{if(fs.existsSync(latestLink))latestGold=fs.realpathSync(latestLink)}catch(_){}
  if(!latestGold){try{const x=clean(fs.readFileSync(latestText,'utf8'));if(x)latestGold=x}catch(_){}}
  return {
    screenReady:fs.existsSync(SCREEN_RESTORE_R926),
    goldReady:fs.existsSync(AIR_RESTORE_R925),
    safeR974:fs.existsSync('/usr/local/sbin/andrik-fullscreen-visual-r974'),
    latestGold:latestGold?latestGold.split('/').pop():'',
    latestGoldPath:latestGold
  };
}
function writeTicker(text){const value=clean(text).replace(/[\r\n\t]+/g,' ').replace(/\s+/g,' ').slice(0,240).trim();fs.mkdirSync('/var/cache/andrik-radio-r622',{recursive:true});const tmp=TICKER_FILE+'.tmp';fs.writeFileSync(tmp,value,'utf8');fs.renameSync(tmp,TICKER_FILE);return value;}
function loudnessTailR1137(maxBytes=65536){
  try{
    if(!fs.existsSync(LOUDNESS_LOG_R1137))return '';
    const st=fs.statSync(LOUDNESS_LOG_R1137);const len=Math.min(Number(st.size||0),maxBytes);if(len<=0)return '';
    const fd=fs.openSync(LOUDNESS_LOG_R1137,'r');const buf=Buffer.alloc(len);
    try{fs.readSync(fd,buf,0,len,Math.max(0,Number(st.size||0)-len));}finally{fs.closeSync(fd)}
    return buf.toString('utf8');
  }catch(_){return ''}
}
function loudnessStatusR1137(){
  const now=Date.now();
  if(loudnessStatusCacheR1137.value && now-Number(loudnessStatusCacheR1137.at||0)<15000)return loudnessStatusCacheR1137.value;
  try{
    const installed=fs.existsSync(LOUDNESS_NEW_R1098)&&fs.existsSync(LOUDNESS_SCANNER_R1137)&&fs.existsSync(LOUDNESS_UNIT_FILE_R1137);
    const unitText=fs.existsSync(LOUDNESS_UNIT_FILE_R1137)?fs.readFileSync(LOUDNESS_UNIT_FILE_R1137,'utf8'):'';
    const safeProfile=/CPUQuota=8%/.test(unitText)&&/Nice=19/.test(unitText)&&/IOSchedulingClass=idle/.test(unitText);
    const names=fs.existsSync(LOUDNESS_DIR_R1137)?fs.readdirSync(LOUDNESS_DIR_R1137).filter(x=>/\.mp3$/i.test(x)):[];
    let valid=0;
    for(const name of names){
      try{
        const mp3=`${LOUDNESS_DIR_R1137}/${name}`;const side=mp3+'.r747-loudnorm.json';
        const st=fs.statSync(mp3);const row=JSON.parse(fs.readFileSync(side,'utf8'));
        const ok=Number(row?.size)===Number(st.size)&&Math.abs(Number(row?.mtimeMs)-Number(st.mtimeMs))<=2&&['input_i','input_lra','input_tp','input_thresh','target_offset'].every(k=>Number.isFinite(Number(row?.[k])));
        if(ok)valid++;
      }catch(_){ }
    }
    const total=names.length,missing=Math.max(0,total-valid);
    const unitState=run('systemctl',['is-active',LOUDNESS_UNIT_R1137],3000).output.trim().toLowerCase();
    const active=['active','activating','reloading'].includes(unitState);
    const tail=loudnessTailR1137();const lines=tail.split(/\r?\n/).map(x=>x.trim()).filter(Boolean);
    const lastLine=lines.at(-1)||'';

    // R1184/R1139: only the current run may describe the current file.
    // A historical ANALYZE line must never appear as "Сейчас" while READY.
    let runStart=-1;
    for(let i=lines.length-1;i>=0;i--){
      if(/\] R11(?:37|39) START\b/i.test(lines[i])){runStart=i;break}
    }
    const runLines=runStart>=0?lines.slice(runStart):lines;
    let currentTrack='';
    if(active){
      for(let i=runLines.length-1;i>=0;i--){
        const line=runLines[i];
        const m=line.match(/\] \[\d+\/\d+\] ANALYZE (.+)$/);
        if(m){currentTrack=m[1];break}
        if(/\] \[\d+\/\d+\] (?:SAVED|DEFERRED|FAILED)\b|\] COOLDOWN\b|\] R11(?:37|39) DONE\b/i.test(line))break;
      }
    }

    let lastPause=-1,lastHealthOk=-1;
    for(let i=0;i<runLines.length;i++){
      if(/PAUSE health guard/i.test(runLines[i]))lastPause=i;
      if(/HEALTH OK/i.test(runLines[i]))lastHealthOk=i;
    }
    const genuinelyPaused=active&&lastPause>lastHealthOk;

    let state='READY';
    if(!installed)state='NOT_INSTALLED';
    else if(missing===0)state='COMPLETE';
    else if(genuinelyPaused)state='PAUSED';
    else if(active)state='RUNNING';

    const value={profile:'R1139-SAFE-LOUDNESS',installed,safeProfile,state,unitState,total,valid,missing,currentTrack,lastLine,updatedAt:new Date().toISOString()};
    loudnessStatusCacheR1137={at:now,value};return value;
  }catch(error){
    const value={profile:'R1137-SAFE-LOUDNESS',installed:false,safeProfile:false,state:'ERROR',total:0,valid:0,missing:0,currentTrack:'',lastLine:clean(error?.message||error),updatedAt:new Date().toISOString()};
    loudnessStatusCacheR1137={at:now,value};return value;
  }
}
// R1183: host counters from /proc; no extra ffmpeg/ps process on a healthy poll.
let previousCpuR1183=null,lastMinuteR1183=0,historyR1183=[];
const HISTORY_R1183=DIAG_DIR_R803+'/r1183-metrics-16h.json';
try{const rows=JSON.parse(fs.readFileSync(HISTORY_R1183,'utf8'));if(Array.isArray(rows))historyR1183=rows.slice(-960)}catch(_){}
function metricsR1183(){
 const value={capturedAt:new Date().toISOString(),hostCpuPercent:null,cores:null,load:null,availableMemoryBytes:null,uptimeSeconds:null};
 try{
  const cpu=fs.readFileSync('/proc/stat','utf8'),ticks=cpu.split('\n')[0].trim().split(/\s+/).slice(1,9).map(Number);
  const total=ticks.reduce((a,b)=>a+b,0),idle=ticks[3]+ticks[4];
  if(previousCpuR1183&&total>previousCpuR1183.total)value.hostCpuPercent=Math.round((1-(idle-previousCpuR1183.idle)/(total-previousCpuR1183.total))*1000)/10;
  previousCpuR1183={total,idle};value.cores=(cpu.match(/^cpu\d+ /gm)||[]).length;
  value.load=fs.readFileSync('/proc/loadavg','utf8').trim().split(/\s+/).slice(0,3).map(Number);
  value.availableMemoryBytes=Number(fs.readFileSync('/proc/meminfo','utf8').match(/^MemAvailable:\s+(\d+)/m)?.[1]||0)*1024;
  value.uptimeSeconds=Number(fs.readFileSync('/proc/uptime','utf8').split(' ')[0]);
 }catch(error){value.error=diagSanitizeR803(error?.message||error)}
 return value;
}
function sampleHistoryR1183(status){
 const now=Date.now();if(now-lastMinuteR1183<60000)return;lastMinuteR1183=now;
 const r=status.runtimeMetricsR1160K||{};
 const row={...status.metricsR1183,current:status.current,clip:status.clipActive,publisherPid:r.publisherPid??null,videoPid:r.videoPid??null,nodeRss:r.memoryBytes?.rss??null,audioBytes:r.audioBytesSubmitted??null,videoFrames:r.actualVideoFramesSubmitted??null,audioQueued:r.audioPipeQueuedBytes??null,videoQueued:r.videoPipeQueuedBytes??null,leadMs:r.submittedLeadMs??null,drops:status.audioMasterVideoDropsR1085??null,duplicates:status.audioMasterVideoDuplicatesR1085??null};
 historyR1183.push(row);historyR1183=historyR1183.filter(x=>Date.parse(x.capturedAt)>now-16*3600000).slice(-960);
 try{fs.mkdirSync(DIAG_DIR_R803,{recursive:true});fs.writeFileSync(HISTORY_R1183+'.tmp',JSON.stringify(historyR1183));fs.renameSync(HISTORY_R1183+'.tmp',HISTORY_R1183)}catch(_){}
}

// ANDRIK R1279 FACEBOOK RETRY GUARD — WEB-AGENT ONLY, no radio source edits.
const FACEBOOK_GUARD_FILE_R1279='/var/lib/andrik-radio-web-agent/facebook-retry-guard-r1279.json';
const FACEBOOK_GUARD_WINDOW_R1279=600000;
const FACEBOOK_GUARD_MAX_RESTARTS_R1279=3;
let facebookGuardR1279={enabled:false,updatedAt:null,lastStopAt:null,lastStopReason:'',lastError:''};
let facebookGuardSeenRestartsR1279=null;
let facebookGuardBurstR1279=[];
let facebookGuardStoppingR1279=false;
try {
  const saved=JSON.parse(fs.readFileSync(FACEBOOK_GUARD_FILE_R1279,'utf8'));
  if(saved && typeof saved==='object') {
    facebookGuardR1279={enabled:saved.enabled===true,updatedAt:saved.updatedAt||null,lastStopAt:saved.lastStopAt||null,lastStopReason:String(saved.lastStopReason||''),lastError:''};
  }
} catch(_){}
function facebookGuardSaveR1279(){
  const dir='/var/lib/andrik-radio-web-agent';
  fs.mkdirSync(dir,{recursive:true,mode:0o700});
  const tmp=FACEBOOK_GUARD_FILE_R1279+'.'+process.pid+'.tmp';
  try {
    fs.writeFileSync(tmp,JSON.stringify({enabled:facebookGuardR1279.enabled,updatedAt:facebookGuardR1279.updatedAt,lastStopAt:facebookGuardR1279.lastStopAt,lastStopReason:facebookGuardR1279.lastStopReason}),{mode:0o600});
    fs.renameSync(tmp,FACEBOOK_GUARD_FILE_R1279);
    fs.chmodSync(FACEBOOK_GUARD_FILE_R1279,0o600);
  } finally {try{fs.unlinkSync(tmp)}catch(_){}}
}
function facebookGuardPublicR1279(){
  return {...facebookGuardR1279,version:'R1279',mode:'three-unexpected-restarts-in-600s',recentRestarts:facebookGuardBurstR1279.length,threshold:FACEBOOK_GUARD_MAX_RESTARTS_R1279,windowSeconds:600,stopping:facebookGuardStoppingR1279};
}
function facebookGuardSetR1279(enabled,fb){
  facebookGuardR1279.enabled=Boolean(enabled);
  facebookGuardR1279.updatedAt=new Date().toISOString();
  facebookGuardR1279.lastError='';
  facebookGuardSeenRestartsR1279=Number.isFinite(Number(fb?.restartCount))?Number(fb.restartCount):null;
  facebookGuardBurstR1279=[];
  facebookGuardSaveR1279();
  appendAgentDiagR803('facebook-r1279-guard-switch',{enabled:facebookGuardR1279.enabled});
  return facebookGuardPublicR1279();
}
async function facebookGuardTickR1279(status){
  const fb=status?.facebookR1313;
  if(!fb || !Number.isFinite(Number(fb.restartCount)))return;
  const count=Number(fb.restartCount), now=Date.now();
  if(facebookGuardSeenRestartsR1279===null || count<facebookGuardSeenRestartsR1279){
    facebookGuardSeenRestartsR1279=count;
    facebookGuardBurstR1279=[];
    return;
  }
  const delta=Math.min(5,Math.max(0,count-facebookGuardSeenRestartsR1279));
  facebookGuardSeenRestartsR1279=count;
  facebookGuardBurstR1279=facebookGuardBurstR1279.filter(t=>now-t<FACEBOOK_GUARD_WINDOW_R1279);
  if(!facebookGuardR1279.enabled || facebookGuardStoppingR1279)return;
  if(!fb.enabled){facebookGuardBurstR1279=[];return;}
  const uptime=Number(fb.uptimeSeconds||0);
  // Count unexpected short-lived failures only, never intentionally stopped sessions.
  if(delta && fb.lastExit?.intentional!==true && (!fb.running || uptime<120)){
    for(let i=0;i<delta;i++)facebookGuardBurstR1279.push(now);
  }
  // A live stream with >2 minutes uptime is healthy enough to clear old failures.
  if(fb.running && uptime>=120)facebookGuardBurstR1279=[];
  if(facebookGuardBurstR1279.length<FACEBOOK_GUARD_MAX_RESTARTS_R1279)return;
  facebookGuardStoppingR1279=true;
  try{
    const answer=await localControlR721('/control/facebook-stop');
    // If the stop endpoint did not disable desired state, do not pretend success.
    if(answer?.enabled!==false)throw new Error('facebook-stop did not confirm enabled=false');
    facebookGuardR1279.lastStopAt=new Date().toISOString();
    facebookGuardR1279.lastStopReason='3 неожиданных перезапуска за 10 минут';
    facebookGuardR1279.lastError='';
    facebookGuardR1279.updatedAt=facebookGuardR1279.lastStopAt;
    facebookGuardBurstR1279=[];
    facebookGuardSaveR1279();
    appendAgentDiagR803('facebook-r1279-guard-stop',{restartCount:count,reason:facebookGuardR1279.lastStopReason});
  }catch(error){
    facebookGuardR1279.lastError=diagSanitizeR803(error?.message||error,300);
    appendAgentDiagR803('facebook-r1279-guard-stop-failed',{error:facebookGuardR1279.lastError});
  }finally{facebookGuardStoppingR1279=false;}
}

// R1278 FACEBOOK TCP EGRESS TELEMETRY — read-only OS sampling; no FFmpeg/server changes.
const facebookTcpHistoryR1278=[];
let facebookTcpPreviousR1278=null;
let facebookTcpLastR1278=null;
function facebookTcpEgressR1278(fb){
  const now=Date.now(), at=new Date(now).toISOString(), pid=Number(fb?.pid||0);
  if(!fb?.running||!Number.isInteger(pid)||pid<=0){
    facebookTcpPreviousR1278=null;
    facebookTcpLastR1278={available:false,source:'tcp-acked',pid:0,at,reason:'facebook-not-running',history:facebookTcpHistoryR1278.slice(-360)};
    return facebookTcpLastR1278;
  }
  if(facebookTcpLastR1278?.pid===pid && now-Date.parse(facebookTcpLastR1278.at||'')<8000)return facebookTcpLastR1278;
  let output='';
  try{
    const result=spawnSync('ss',['-tinpH'],{encoding:'utf8',timeout:1400,maxBuffer:2*1024*1024});
    if(result.status!==0||result.error)throw new Error('ss-unavailable');
    output=String(result.stdout||'');
  }catch(_){
    facebookTcpPreviousR1278=null;
    facebookTcpLastR1278={available:false,source:'tcp-acked',pid,at,reason:'ss-unavailable',history:facebookTcpHistoryR1278.slice(-360)};
    return facebookTcpLastR1278;
  }
  let total=0,connections=0;const signatures=[];
  const blocks=output.split(/\n(?=\S)/);
  const pidPattern=new RegExp('\\bpid='+pid+'\\b');
  for(const block of blocks){
    const head=block.split('\n',1)[0]||'';
    if(!/^ESTAB\s/.test(head)||!pidPattern.test(head)||!/:443(?:\s|$)/.test(head))continue;
    const match=block.match(/\bbytes_acked:(\d+)\b/)||block.match(/\bbytes_sent:(\d+)\b/);
    if(!match)continue;
    const bytes=Number(match[1]);if(!Number.isSafeInteger(bytes)||bytes<0)continue;
    total+=bytes;connections++;
    signatures.push(head.split(' users:')[0]);
  }
  if(!connections){
    facebookTcpPreviousR1278=null;
    facebookTcpLastR1278={available:false,source:'tcp-acked',pid,at,reason:'tcp-connection-not-found',history:facebookTcpHistoryR1278.slice(-360)};
    return facebookTcpLastR1278;
  }
  const signature=signatures.sort().join('|');
  let mbps=null;
  const prior=facebookTcpPreviousR1278;
  if(prior&&prior.pid===pid&&prior.signature===signature&&total>=prior.total&&now>prior.now){
    mbps=(total-prior.total)*8/1000000/((now-prior.now)/1000);
    if(!Number.isFinite(mbps)||mbps<0||mbps>200)mbps=null;
  }
  facebookTcpPreviousR1278={pid,signature,total,now};
  if(mbps!==null){
    facebookTcpHistoryR1278.push({at,mbps:Math.round(mbps*1000)/1000});
    if(facebookTcpHistoryR1278.length>360)facebookTcpHistoryR1278.splice(0,facebookTcpHistoryR1278.length-360);
  }
  facebookTcpLastR1278={available:true,source:'tcp-acked',pid,at,mbps,connectionCount:connections,socketBytes:total,history:facebookTcpHistoryR1278.slice(-360)};
  return facebookTcpLastR1278;
}

async function localStatus(){
  try{
    const r=await fetch('http://127.0.0.1:8080/status',{signal:AbortSignal.timeout(2500)});const d=await r.json();const c=d.current||{},n=d.next||{};
    const status={service:run('systemctl',['is-active','andrik-radio.service'],8000).output.trim(),producer:Boolean(d.producerRunning),publisher:Boolean(d.publisherRunning),videoFeederRunning:Boolean(d.videoFeederRunning),clipActive:Boolean(d.clipActive),current:c.title||'',next:n.title||'',upcomingR943:Array.isArray(d.upcomingR943)?d.upcomingR943.slice(0,6):(Array.isArray(d.upcomingR942)?d.upcomingR942.slice(0,6):[]),upcomingR942:Array.isArray(d.upcomingR943)?d.upcomingR943.slice(0,6):(Array.isArray(d.upcomingR942)?d.upcomingR942.slice(0,6):[]),audio:d.audioMode||'',version:d.version||'',visualPeriod:d.visualPeriod||'',visualPath:d.visualPath||'',forceVisualSlot:d.forceVisualSlot||'',visualAutoSchedule:Boolean(d.visualAutoSchedule),visualProtected:visualsProtected(),lastError:clean(d.lastError||''),lastFfmpegLine:clean(d.lastFfmpegLine||''),lastExit:d.lastExit||null,diagnosticsR803:d.diagnosticsR803||d.diagnosticsR802||null,
      rtmpsEstablishedConnectionsR792:Number(d.rtmpsEstablishedConnectionsR792||0),
      rtmpsExpectedConnectionsR792:Number(d.rtmpsExpectedConnectionsR792||0),
      transportHealthy:d.transportHealthy!==false,
      tiktokR1305:d.tiktokR1305||d.tiktokR1303||null,
      tiktokR1303:d.tiktokR1303||d.tiktokR1305||null,
      tiktokScheduleR1305:d.tiktokScheduleR1305||d.tiktokR1305?.schedule||d.tiktokR1303?.schedule||null,
      tiktokConfiguredR1305:Boolean(d.tiktokConfiguredR1305??d.tiktokConfiguredR1303),
      tiktokConfiguredR1303:Boolean(d.tiktokConfiguredR1303??d.tiktokConfiguredR1305),
      tiktokEnabledR1305:Boolean(d.tiktokEnabledR1305??d.tiktokEnabledR1303),
      tiktokEnabledR1303:Boolean(d.tiktokEnabledR1303??d.tiktokEnabledR1305),
      tiktokRunningR1305:Boolean(d.tiktokRunningR1305??d.tiktokRunningR1303),
      tiktokRunningR1303:Boolean(d.tiktokRunningR1303??d.tiktokRunningR1305),
      tiktokPidR1303:Number(d.tiktokPidR1303||0),
      tiktokProfileR1305:clean(d.tiktokProfileR1305||d.tiktokProfileR1303||''),
      tiktokProfileR1303:clean(d.tiktokProfileR1303||d.tiktokProfileR1305||''),
      tiktokCropR1305:clean(d.tiktokCropR1305||d.tiktokCropR1303||''),
      tiktokCropR1303:clean(d.tiktokCropR1303||d.tiktokCropR1305||''),
      facebookR1313:d.facebookR1313||null,
      facebookConfiguredR1313:Boolean(d.facebookConfiguredR1313??d.facebookR1313?.configured),
      facebookEnabledR1313:Boolean(d.facebookEnabledR1313??d.facebookR1313?.enabled),
      facebookRunningR1313:Boolean(d.facebookRunningR1313??d.facebookR1313?.running),
      facebookPidR1313:Number(d.facebookPidR1313||d.facebookR1313?.pid||0),
      facebookProfileR1313:clean(d.facebookProfileR1313||''),
      hostR1319:d.hostR1319||null,hostModeR1319:Boolean(d.hostModeR1319??d.hostR1319?.armed),hostRunningR1319:Boolean(d.hostRunningR1319??d.hostR1319?.running),hostOutputReadyR1319:Boolean(d.hostOutputReadyR1319??d.hostR1319?.outputReady),
      hostPumpR1319:{active:Boolean(hostPumpR1319.active),mode:hostPumpR1319.mode,sessionId:hostPumpR1319.sessionId,nextSeq:hostPumpR1319.nextSeq,bytes:hostPumpR1319.bytes,chunks:hostPumpR1319.chunks,lastChunkAt:hostPumpR1319.lastChunkAt?new Date(hostPumpR1319.lastChunkAt).toISOString():null,lastError:hostPumpR1319.lastError},
      streamProfileR814:d.streamProfileR814||d.streamProfileR813||null,streamProfileR813:d.streamProfileR813||{
        video:{codec:'H.264 / AVC',encoder:'libx264',profile:'High 4.1',width:1920,height:1080,fps:Number(d.videoFps||25),bitrate:String(d.videoBitrate||'6000k'),gopFrames:Number(d.videoGop||50),bFrames:0,pixelFormat:'yuv420p'},
        audio:{codec:'AAC-LC',sampleRate:Number(d.audioSampleRate||44100),channels:2,channelLayout:'stereo',bitrate:String(d.audioBitrate||'160k')},
        transport:{container:'FLV',protocol:'RTMPS',lanes:Number(d.rtmpsEstablishedConnectionsR792||0),expectedLanes:Number(d.rtmpsExpectedConnectionsR792||2),dualIngest:Boolean(d.youtubeDualIngestEnabled)}
      },
      runtimeMetricsR1160K:d.runtimeMetricsR1160K||null,
      clipSyncControlR1638:true,
      clipSyncMaxMsR1639:2000,
      watchdogR1293:d.watchdogR1293||null,
      transportWatchdogMode:d.transportWatchdogMode||null,
      transportSelfHealPending:Boolean(d.transportSelfHealPending),
      transportSelfHealCount:Number(d.transportSelfHealCount||0),
      lastTransportFatalAt:d.lastTransportFatalAt||null,
      lastTransportFatalReason:clean(d.lastTransportFatalReason||''),
      publisherBackpressureSince:d.publisherBackpressureSince||null,
      publisherBackpressureRecoveries:Number(d.publisherBackpressureRecoveries||0),
      lastPublisherBackpressureAt:d.lastPublisherBackpressureAt||null,
      safeRestartBackupHoldActiveR1287:Boolean(d.safeRestartBackupHoldActiveR1287),
      auditRevisionR1160L:d.auditRevisionR1160L||d.auditRevisionR1160K||null,
      audioMasterMode:d.audioMasterMode||null,
      audioMasterVideoDropsR1085:d.audioMasterVideoDropsR1085??null,
      audioMasterVideoDuplicatesR1085:d.audioMasterVideoDuplicatesR1085??null,
      lastPostVideoPhaseR1160L:d.lastPostVideoPhaseR1160L||null,
      ffmpegLogCountersR1160K:d.ffmpegLogCountersR1160K||null,
      metricsR1183:metricsR1183(),
      videoHandoffMode:d.videoHandoffMode||'',
      lastR813Handoff:d.lastR813Handoff||null,
      r813CleanHandoffCount:Number(d.r813CleanHandoffCount||d.streamProfileR813?.handoff?.cleanCount||0),streamStartedAt:d.streamStartedAt||'',libraryTracks:Number(d.libraryTracks||0),libraryAlbumTracks:Number(d.libraryAlbumTracks||0),librarySingleTracks:Number(d.librarySingleTracks||0),duplicateSinglesSkipped:Number(d.duplicateSinglesSkipped||0),libraryVideos:Number(d.libraryVideos||0),libraryBumpers:Number(d.libraryBumpers||0),librarySpecial:Number(d.librarySpecial||0),librarySpecial30:Number(d.librarySpecial30||0),librarySpecial60:Number(d.librarySpecial60||0),lastLibraryRefresh:d.lastLibraryRefresh||'',inventoryTelemetry:'R805-LIVE-LIBRARY-COUNTERS',ticker:currentTicker(),audioDelayMsR949:audioSyncStateR949().targetMs,audioDelayUpdatedAtR949:audioSyncStateR949().updatedAt,audioDelayFilesR949:audioSyncStateR949().files,diskRootR1015:diskRootR1015(),recoveryR1015:recoveryStateR1015(),loudnessR1137:loudnessStatusR1137(),busy:busy?{id:busy.id,action:busy.action,since:busy.since}:null};
    status.facebookTcpEgressR1278=facebookTcpEgressR1278(status.facebookR1313);
    status.facebookRetryGuardR1279=facebookGuardPublicR1279();
    sampleHistoryR1183(status);status.metricsHistoryR1183=historyR1183.slice(-4);
    return observeStatusR803(status);
  }catch(error){
    const status={service:run('systemctl',['is-active','andrik-radio.service'],8000).output.trim(),producer:false,publisher:false,videoFeederRunning:false,clipActive:false,current:'',next:'',libraryTracks:0,libraryAlbumTracks:0,librarySingleTracks:0,duplicateSinglesSkipped:0,libraryVideos:0,libraryBumpers:0,librarySpecial:0,librarySpecial30:0,librarySpecial60:0,lastLibraryRefresh:'',inventoryTelemetry:'R805-LIVE-LIBRARY-COUNTERS',ticker:currentTicker(),audioDelayMsR949:audioSyncStateR949().targetMs,audioDelayUpdatedAtR949:audioSyncStateR949().updatedAt,audioDelayFilesR949:audioSyncStateR949().files,diskRootR1015:diskRootR1015(),recoveryR1015:recoveryStateR1015(),loudnessR1137:loudnessStatusR1137(),busy:busy?{id:busy.id,action:busy.action,since:busy.since}:null,error:'local-status-unavailable',lastError:clean(error?.message||error),lastFfmpegLine:'',diagnosticsR803:null,rtmpsEstablishedConnectionsR792:0,rtmpsExpectedConnectionsR792:2,transportHealthy:false,
      streamProfileR814:null,streamProfileR813:{video:{codec:'H.264 / AVC',encoder:'libx264',profile:'High 4.1',width:1920,height:1080,fps:25,bitrate:'6000k',gopFrames:50,bFrames:0,pixelFormat:'yuv420p'},audio:{codec:'AAC-LC',sampleRate:44100,channels:2,channelLayout:'stereo',bitrate:'160k'},transport:{container:'FLV',protocol:'RTMPS',lanes:0,expectedLanes:2,dualIngest:true}},
      videoHandoffMode:'',lastR813Handoff:null,r813CleanHandoffCount:0};
    return observeStatusR803(status);
  }
}
async function pair(code){code=clean(code).toUpperCase().replace(/[^A-Z0-9]/g,'');if(code.length<8)throw new Error('Нужен короткий аварийный код привязки.');const d=await jsonFetch(BASE+'/api/radio-agent-r627/pair/consume',{method:'POST',headers:{'content-type':'application/json','user-agent':'ANDRIK-Radio-Web-Agent-R803'},body:JSON.stringify({code})});writeConfig({token:d.token,pairedAt:new Date().toISOString(),base:BASE,version:AGENT_VERSION_R803});console.log('ГОТОВО ✅ OVH привязан.');}
function normalizeSlot(value){const slot=clean(value).toLowerCase();return Object.prototype.hasOwnProperty.call(VISUAL_FILES,slot)?slot:'';}
function updateForceVisualSlot(slot=''){
  slot=normalizeSlot(slot);
  let src='';try{src=fs.readFileSync(RADIO_ENV,'utf8')}catch(_){}
  const lines=src.split(/\r?\n/).filter(line=>!/^\s*FORCE_VISUAL_SLOT\s*=/.test(line));
  if(slot)lines.push(`FORCE_VISUAL_SLOT=${slot}`);
  const tmp=RADIO_ENV+'.r650.tmp';
  fs.writeFileSync(tmp,lines.filter((x,i,a)=>i<a.length-1||x!=='').join('\n').replace(/\n*$/,'')+'\n',{mode:0o600});
  fs.renameSync(tmp,RADIO_ENV);try{fs.chmodSync(RADIO_ENV,0o600)}catch(_){}
  return slot;
}
function updateVisualAutoScheduleR658(enabled){
  let src='';try{src=fs.readFileSync(RADIO_ENV,'utf8')}catch(_){}
  const lines=src.split(/\r?\n/).filter(line=>!/^\s*VISUAL_AUTO_SCHEDULE_R658\s*=/.test(line));
  lines.push(`VISUAL_AUTO_SCHEDULE_R658=${enabled?'1':'0'}`);
  const tmp=RADIO_ENV+'.r658-auto.tmp';
  fs.writeFileSync(tmp,lines.filter((x,i,a)=>i<a.length-1||x!=='').join('\n').replace(/\n*$/,'')+'\n',{mode:0o600});
  fs.renameSync(tmp,RADIO_ENV);try{fs.chmodSync(RADIO_ENV,0o600)}catch(_){}
}
function localVisualInfo(slot){
  slot=normalizeSlot(slot);if(!slot)return null;
  const final=`${VISUAL_DIR}/${VISUAL_FILES[slot]}`;
  try{
    const st=fs.statSync(final);if(st.size<2*1024*1024)return null;
    const probe=run('ffprobe',['-v','error','-select_streams','v:0','-show_entries','stream=codec_name,width,height,display_aspect_ratio','-of','default=nw=1',final],20000);
    if(!probe.ok)return null;
    return {slot,size:st.size,probe:probe.output,path:final,kept:true};
  }catch(_){return null;}
}
async function downloadVisualR650(slot,headers,{force=false}={}){
  slot=normalizeSlot(slot);if(!slot)throw new Error('invalid visual slot');
  fs.mkdirSync(VISUAL_DIR,{recursive:true});
  const existing=localVisualInfo(slot);
  // R658: normal sync/bootstrap MUST NOT replace any working local MORNING/DAY/EVENING/NIGHT master.
  // Only an explicit "visual-now" request may force a replacement.
  if(!force && visualsProtected() && existing)return existing;
  const final=`${VISUAL_DIR}/${VISUAL_FILES[slot]}`;const tmp=`${final}.r658-${process.pid}-${Date.now()}.part`;
  const r=await fetch(`${BASE}/api/radio-agent-r650/visual?slot=${encodeURIComponent(slot)}&download=1`,{headers:{authorization:headers.authorization,'user-agent':'ANDRIK-Radio-Web-Agent-R803'},signal:AbortSignal.timeout(180000)});
  if(!r.ok){
    if(slot==='morning' && r.status===404)return {slot,size:0,probe:'not assigned yet · DAY fallback 06:00-12:00',path:final,kept:true,optional:true};
    throw new Error(`R2 ${slot}: HTTP ${r.status}`);
  }
  if(!r.body)throw new Error(`R2 ${slot}: empty body`);
  try{
    await pipeline(Readable.fromWeb(r.body),fs.createWriteStream(tmp,{mode:0o600}));
    const st=fs.statSync(tmp);if(st.size<2*1024*1024)throw new Error(`R2 ${slot}: file too small (${st.size})`);
    const probe=run('ffprobe',['-v','error','-select_streams','v:0','-show_entries','stream=codec_name,width,height,display_aspect_ratio','-of','default=nw=1',tmp],20000);
    if(!probe.ok)throw new Error(`R2 ${slot}: ffprobe failed`);
    fs.renameSync(tmp,final);return {slot,size:st.size,probe:probe.output,path:final,kept:false};
  }catch(e){try{fs.unlinkSync(tmp)}catch(_){}throw e;}
}
async function syncVisualsR650(headers){const out=[];for(const slot of ['morning','day','evening','night'])out.push(await downloadVisualR650(slot,headers,{force:false}));return out;}
async function downloadR2GoldR1265(headers){
  fs.mkdirSync(R2_GOLD_WORKDIR_R1265,{recursive:true});
  const archive=`${R2_GOLD_WORKDIR_R1265}/${R2_GOLD_ARCHIVE_R1265}`;
  const tmp=`${archive}.part-${process.pid}-${Date.now()}`;
  const shaUrl=`${BASE}/api/radio-agent-r1265/gold?part=sha256`;
  const archiveUrl=`${BASE}/api/radio-agent-r1265/gold?part=archive`;
  const common={authorization:headers.authorization,'user-agent':'ANDRIK-Radio-Web-Agent-R1265'};
  let remoteSha='';
  try{
    const sr=await fetch(shaUrl,{headers:common,signal:AbortSignal.timeout(30000)});
    if(!sr.ok)throw new Error(`R2 GOLD SHA HTTP ${sr.status}`);
    const shaText=await sr.text();
    remoteSha=(shaText.match(/\b[0-9a-f]{64}\b/i)||[])[0]?.toLowerCase()||'';
    if(remoteSha!==R2_GOLD_SHA256_R1265)throw new Error(`R2 GOLD SHA unexpected: ${remoteSha||'missing'}`);
    const r=await fetch(archiveUrl,{headers:common,signal:AbortSignal.timeout(420000)});
    if(!r.ok)throw new Error(`R2 GOLD archive HTTP ${r.status}`);
    if(!r.body)throw new Error('R2 GOLD archive empty body');
    await pipeline(Readable.fromWeb(r.body),fs.createWriteStream(tmp,{mode:0o600}));
    const st=fs.statSync(tmp);
    if(st.size<100*1024*1024)throw new Error(`R2 GOLD archive too small (${st.size})`);
    const vr=run('sha256sum',[tmp],120000);
    if(!vr.ok)throw new Error(`sha256sum failed: ${vr.output}`);
    const localSha=String(vr.output||'').trim().split(/\s+/)[0]?.toLowerCase()||'';
    if(localSha!==R2_GOLD_SHA256_R1265)throw new Error(`downloaded GOLD SHA mismatch: ${localSha||'missing'}`);
    fs.renameSync(tmp,archive);
    return {archive,sha256:localSha,size:st.size};
  }catch(e){try{fs.unlinkSync(tmp)}catch(_){}throw e;}
}
async function execute(action,command={},headers={}){
  // R665 OVH-native control. No /usr/local/sbin/andrik-youtube dependency.
  if(action==='encoder-stop'||action==='stop'){
    const r=await runAsync('systemctl',['stop','andrik-radio.service'],90000);
    return {ok:r.ok,output:`OVH ENCODER STOP ${r.ok?'✅':'❌'}\n${r.output}`};
  }
  if(action==='encoder-start'||action==='start'){
    const r=await runAsync('systemctl',['start','andrik-radio.service'],90000);
    return {ok:r.ok,output:`OVH ENCODER START ${r.ok?'✅':'❌'}\n${r.output}`};
  }
  if(action==='gold-restore'){
    if(!fs.existsSync(R2_GOLD_RESTORE_R1265))return {ok:false,output:`R2 GOLD RESTORE ❌\nMissing ${R2_GOLD_RESTORE_R1265}`};
    let pack=null;
    try{
      pack=await downloadR2GoldR1265(headers);
      const r=await runAsync(R2_GOLD_RESTORE_R1265,[pack.archive,pack.sha256],720000);
      return {ok:r.ok,output:`R2 COMPACT GOLD ${r.ok?'✅':'❌'}\n${R2_GOLD_ARCHIVE_R1265}\nSHA256 ${pack.sha256}\n${r.output}`};
    }catch(e){return {ok:false,output:`R2 COMPACT GOLD ❌\n${e?.message||e}`};}
    finally{if(pack?.archive){try{fs.unlinkSync(pack.archive)}catch(_){}}}
  }
  if(action==='screen-restore'){
    if(!fs.existsSync(SCREEN_RESTORE_R926))return {ok:false,output:`ВОССТАНОВИТЬ ЭКРАН ❌\nMissing ${SCREEN_RESTORE_R926}`};
    const r=await runAsync(SCREEN_RESTORE_R926,[],210000);
    return {ok:r.ok,output:`ВОССТАНОВИТЬ ЭКРАН ${r.ok?'✅':'❌'}\n${r.output}`};
  }
  if(action==='fullscreen-r1383'){
    if(!fs.existsSync(FULLSCREEN_R1383))return {ok:false,output:`R1383 GLOBAL FULLSCREEN ❌\nMissing ${FULLSCREEN_R1383}`};
    const r=await runAsync(FULLSCREEN_R1383,[],210000);
    return {ok:r.ok,output:`R1383 GLOBAL FULLSCREEN ${r.ok?'✅':'❌'}\n${r.output}`};
  }
  if(action==='cache-clean'){
    if(!fs.existsSync(SAFE_CACHE_CLEAN_R867))return {ok:false,output:`SAFE CACHE CLEAN ❌\nMissing ${SAFE_CACHE_CLEAN_R867}`};
    const r=await runAsync(SAFE_CACHE_CLEAN_R867,[],90000);
    return {ok:r.ok,output:`SAFE CACHE CLEAN ${r.ok?'✅':'❌'}\n${r.output}`};
  }
  if(action==='soft-restart'){
    const before=run('systemctl',['show','andrik-radio.service','-p','MainPID','--value'],10000).output.trim();
    const r=await runAsync('systemctl',['restart','andrik-radio.service'],90000);
    if(!r.ok)return {ok:false,output:`SOFT RESTART ❌\n${r.output}`};
    await sleep(9000);
    let fit='';
    try{fit=JSON.stringify(await localControlR721('/control/full-fit'))}catch(e){fit=`full-fit warning: ${e.message||e}`}
    const after=run('systemctl',['show','andrik-radio.service','-p','MainPID','--value'],10000).output.trim();
    return {ok:true,output:`SOFT RESTART ✅\nPID ${before||'—'} -> ${after||'—'}\n${fit}`};
  }
  if(action==='recover'||action==='restart'||action==='auto-safe'){
    const r=await runAsync('systemctl',['restart','andrik-radio.service'],90000);
    return {ok:r.ok,output:`OVH ENCODER RESTART ${r.ok?'✅':'❌'}\n${r.output}`};
  }
  if(action==='full-fit'){
    try{
      const d=await localControlR721('/control/full-fit');
      return {ok:true,output:`FULL FRAME FIT / NO CROP ✅\nR721 feeder reloaded · RTMPS publisher NOT restarted\n${JSON.stringify(d)}`};
    }catch(e){return {ok:false,output:`FULL FRAME FIT ❌\n${e.message||e}`};}
  }
  if(action==='rotation-mix-r1640'){
    const {mp3,clips}=command;
    if(!Number.isInteger(mp3)||mp3<1||mp3>10||!Number.isInteger(clips)||clips<1||clips>5)return {ok:false,output:'R1640 invalid mix'};
    const dir='/etc/andrik-radio',file=dir+'/rotation-mix-r1640.json';
    let temp='';
    try{
      const before=await jsonFetch('http://127.0.0.1:8080/status',{signal:AbortSignal.timeout(3000)});
      const r=before.runtimeMetricsR1160K;
      if(r?.rotationControlR1640?.supported!==true||!before.publisherRunning||before.transportHealthy!==true||!r.nodePid||!r.publisherPid)throw new Error('R1640 radio not ready; no changes');
      fs.mkdirSync(dir,{recursive:true,mode:0o755});
      if(!fs.lstatSync(dir).isDirectory()||fs.lstatSync(dir).isSymbolicLink())throw new Error('unsafe config directory');
      temp=dir+'/.rotation-mix-'+process.pid+'-'+Date.now();
      fs.writeFileSync(temp,JSON.stringify({mp3,clips})+'\n',{mode:0o644,flag:'wx'});
      fs.chmodSync(temp,0o644);
      fs.renameSync(temp,file);temp='';
      const after=await jsonFetch('http://127.0.0.1:8080/status',{signal:AbortSignal.timeout(3000)});
      const a=after.runtimeMetricsR1160K;
      if(a?.rotationControlR1640?.desired?.mp3!==mp3||a?.rotationControlR1640?.desired?.clips!==clips||a.nodePid!==r.nodePid||a.publisherPid!==r.publisherPid||!after.publisherRunning||after.transportHealthy!==true)throw new Error('Setting saved; live verification failed, inspect status');
      return {ok:true,output:'R1640 saved '+mp3+' MP3 / '+clips+' clips; boundary application, no restart.'};
    }catch(e){return {ok:false,output:'R1640: '+String(e?.message||e)};}
    finally{if(temp){try{fs.unlinkSync(temp)}catch(_){}}}
  }
  if(action==='clip-sync-r1638'){
    const ms=command.advanceMs;
    if(!Number.isInteger(ms)||ms<0||ms>2000||ms%10!==0)return {ok:false,output:'R1638 invalid value'};
    const dir='/etc/andrik-radio',file=dir+'/clip-sync-ms';
    let temp='';
    try{
      const before=await jsonFetch('http://127.0.0.1:8080/status',{signal:AbortSignal.timeout(3000)});
      const r=before.runtimeMetricsR1160K;
      if(r?.musicClipR1480?.supported!==true||ms>Number(r.musicClipR1480.maxMs||1000)||!before.publisherRunning||before.transportHealthy!==true||!r.nodePid||!r.publisherPid)throw new Error('R1638 radio not ready; no changes');
      fs.mkdirSync(dir,{recursive:true,mode:0o755});
      if(!fs.lstatSync(dir).isDirectory()||fs.lstatSync(dir).isSymbolicLink())throw new Error('unsafe config directory');
      temp=dir+'/.clip-sync-ms-'+process.pid+'-'+Date.now();
      fs.writeFileSync(temp,String(ms)+'\n',{mode:0o644,flag:'wx'});
      fs.chmodSync(temp,0o644);
      fs.renameSync(temp,file);
      temp='';
      const after=await jsonFetch('http://127.0.0.1:8080/status',{signal:AbortSignal.timeout(3000)});
      const a=after.runtimeMetricsR1160K;
      if(a?.musicClipR1480?.advanceMs!==ms||a.nodePid!==r.nodePid||a.publisherPid!==r.publisherPid||!after.publisherRunning||after.transportHealthy!==true)throw new Error('Saved setting; live verification failed, inspect status');
      return {ok:true,output:'R1638 saved '+ms+' ms; applies at next music clip. Same node/publisher PID; no media writes or restart.'};
    }catch(e){return {ok:false,output:'R1638: '+String(e?.message||e)};}
    finally{if(temp){try{fs.unlinkSync(temp)}catch(_){}}}
  }
  if(action==='audio-delay'){
    const delayMs=Number(command.delayMs);
    if(!Number.isFinite(delayMs)||delayMs<-2000||delayMs>2000||delayMs%50!==0)return {ok:false,output:'AUDIO OFFSET ❌ invalid value (-2000..+2000 ms step 50)'};
    if(!fs.existsSync(AUDIO_SYNC_R949))return {ok:false,output:`AUDIO DELAY ❌\nMissing ${AUDIO_SYNC_R949}`};
    const r=await runAsync(AUDIO_SYNC_R949,[String(delayMs)],300000);
    const signed=delayMs>0?`+${delayMs}`:String(delayMs);return {ok:r.ok,output:`AUDIO OFFSET ${signed} ms ${r.ok?'✅':'❌'}\nRADIO NOT RESTARTED\n${r.output}`};
  }
  if(action==='track-remove'){
    const key=clean(command.key||'').replace(/^\/+/, '');
    const title=clean(command.title||'');
    if(!/^(?:singles|albums\/[^/]+)\/[^/]+\.mp3$/i.test(key)||key.includes('..')||key.includes('\\'))return {ok:false,output:'TRACK REMOVE ❌ invalid track key'};
    try{
      const d=await localControlR721(`/control/track-remove?key=${encodeURIComponent(key)}&title=${encodeURIComponent(title)}`);
      return {ok:Boolean(d?.ok),output:`TRACK REMOVE ${d?.ok?'✅':'❌'}\n${title||key}\nR2 + WEBSITE PRESERVED\n${JSON.stringify(d)}`};
    }catch(e){return {ok:false,output:`TRACK REMOVE ❌\n${e.message||e}`};}
  }
  if(action==='queue-move'){
    const offset=Math.max(0,Math.min(5,Number(command.offset)||0));
    const direction=clean(command.direction).toLowerCase();
    const itemId=clean(command.itemId||'');
    if(!['up','down','next'].includes(direction))return {ok:false,output:'QUEUE MOVE ❌ invalid direction'};
    try{const d=await localControlR721(`/control/queue-move?offset=${encodeURIComponent(offset)}&direction=${encodeURIComponent(direction)}&itemId=${encodeURIComponent(itemId)}`);return {ok:Boolean(d?.ok),output:`QUEUE MOVE ${direction.toUpperCase()} ${d?.ok?'✅':'❌'}
${JSON.stringify(d)}`};}
    catch(e){return {ok:false,output:`QUEUE MOVE ❌
${e.message||e}`};}
  }
  // R989-LOAD-AND-SAFE-NEXT
  if(action==='load-r988'){
    const r=await runAsync('/usr/local/sbin/andrik-radio-load-r988',[],8000);
    return {ok:r.ok,output:r.ok?`R988_LOAD ${r.output}`:`R988_LOAD_ERROR\n${r.output}`};
  }
  if(action==='cleanup-r1026'){
    if(!fs.existsSync(SAFE_PROCESS_CLEAN_R1026))return {ok:false,output:`R1026 CLEANUP ❌\nMissing ${SAFE_PROCESS_CLEAN_R1026}`};
    const r=await runAsync(SAFE_PROCESS_CLEAN_R1026,[],30000);
    return {ok:r.ok,output:r.ok?`R1026_CLEANUP ${r.output}`:`R1026_CLEANUP_ERROR\n${r.output}`};
  }
  if(action==='loudness-new-r1098'){
    if(!fs.existsSync(LOUDNESS_NEW_R1098))return {ok:false,output:`R1137 SAFE LOUDNESS ❌\nMissing ${LOUDNESS_NEW_R1098}`};
    const r=await runAsync(LOUDNESS_NEW_R1098,[],30000);
    loudnessStatusCacheR1137={at:0,value:null}; return {ok:r.ok,output:r.ok?`R1137_SAFE_LOUDNESS ${r.output}`:`R1137_SAFE_LOUDNESS_ERROR\n${r.output}`};
  }
  if(action==='queue-pick-r989'){
    const mediaType=clean(command.mediaType||'').toLowerCase();
    const key=clean(command.key||'').replace(/^\/+/, '');
    const title=clean(command.title||'');
    if(!['track','clip'].includes(mediaType))return {ok:false,output:'R989 QUEUE PICK ❌ invalid media type'};
    if(!key||key.includes('..')||key.includes('\\'))return {ok:false,output:'R989 QUEUE PICK ❌ invalid key'};
    try{
      const d=await localControlR721(`/control/queue-pick-r989?type=${encodeURIComponent(mediaType)}&key=${encodeURIComponent(key)}&title=${encodeURIComponent(title)}`);
      return {ok:Boolean(d?.ok),output:`R989_QUEUE ${JSON.stringify(d)}`};
    }catch(e){return {ok:false,output:`R989 QUEUE PICK ❌\n${e.message||e}`};}
  }
  if(action==='tiktok-start-r1303'){
    try{const d=await localControlR721('/control/tiktok-start');return {ok:Boolean(d?.running),output:`TIKTOK START R1303 ${d?.running?'✅':'❌'}\n${JSON.stringify(d)}`};}
    catch(e){return {ok:false,output:`TIKTOK START R1303 ❌\n${e.message||e}`};}
  }
  if(action==='tiktok-stop-r1303'){
    try{const d=await localControlR721('/control/tiktok-stop');return {ok:!Boolean(d?.running),output:`TIKTOK STOP R1303 ${!d?.running?'✅':'❌'}\n${JSON.stringify(d)}`};}
    catch(e){return {ok:false,output:`TIKTOK STOP R1303 ❌\n${e.message||e}`};}
  }
  if(action==='facebook-sync-r1263'){
    try{
      await syncFacebookTargetR1263(headers);
      const relay=await ensureFacebookRelayR1263();
      return {ok:true,output:`FACEBOOK CONFIG SYNC R1263 ✅\nVPS env updated · R1356 relay ${relay.installed?(relay.active&&relay.consumerListening?'READY':'CHECK'):'N/A'} · radio NOT restarted · key hidden`};
    }catch(e){return {ok:false,output:`FACEBOOK CONFIG SYNC R1263 ❌\n${e.message||e}`};}
  }
  if(['facebook-start-r1313','facebook-start-r1319','facebook-start'].includes(action)){
    try{
      await syncFacebookTargetR1263(headers);
      const relay=await ensureFacebookRelayR1263();
      const d=await localControlR721('/control/facebook-start');
      return {ok:Boolean(d?.running),output:`FACEBOOK START R1263 ${d?.running?'✅':'❌'}\nKEY SYNC ✅ · R1356 ${relay.installed?'READY':'N/A'} · RADIO RESTART: NO\n${JSON.stringify(d)}`};
    }catch(e){return {ok:false,output:`FACEBOOK START R1263 ❌\n${e.message||e}`};}
  }
  if(action==='facebook-guard-on-r1279'||action==='facebook-guard-off-r1279'){
    try{
      const currentStatus=await localStatus();
      const guard=facebookGuardSetR1279(action==='facebook-guard-on-r1279',currentStatus.facebookR1313);
      return {ok:true,output:`FACEBOOK GUARD R1279 ${guard.enabled?'ON':'OFF'} ✅\n${JSON.stringify(guard)}`};
    }catch(e){return {ok:false,output:'FACEBOOK GUARD R1279 ERROR: '+String(e?.message||e)};}
  }
  if(['facebook-stop-r1313','facebook-stop-r1319','facebook-stop'].includes(action)){
    try{const d=await localControlR721('/control/facebook-stop');return {ok:!Boolean(d?.running),output:`FACEBOOK STOP R1263 ${!d?.running?'✅':'❌'}\nR1356 relay remains isolated · YouTube untouched\n${JSON.stringify(d)}`};}
    catch(e){return {ok:false,output:`FACEBOOK STOP R1263 ❌\n${e.message||e}`};}
  }
  if(action==='host-mic-start-r1396'){
    const duck=Math.max(20,Math.min(65,Number(command.duck)||35));
    try{
      const d=await localControlR721(`/control/host-mic-start-r1396?duck=${encodeURIComponent(duck)}`);
      if(!d?.sessionId)return {ok:false,output:`HOST MIC START R1396 ❌\nNo sessionId\n${JSON.stringify(d)}`};
      startHostPumpR1319(headers,d.sessionId,'mic');
      return {ok:true,output:`HOST MIC START R1396 ✅\n${JSON.stringify(d)}`};
    }catch(e){return {ok:false,output:`HOST MIC START R1396 ❌\n${e.message||e}`};}
  }
  if(action==='host-mic-stop-r1396'){
    const previous=stopHostPumpR1319('mic-manual-stop');
    try{
      const d=await localControlR721('/control/host-mic-stop-r1396');
      if(previous.sessionId)fetch(`${BASE}/api/radio-agent-r1253/host-cleanup?session=${encodeURIComponent(previous.sessionId)}`,{method:'DELETE',headers:{authorization:headers.authorization,'user-agent':'ANDRIK-Radio-Web-Agent-R1396'},signal:AbortSignal.timeout(12000)}).catch(()=>{});
      return {ok:true,output:`HOST MIC STOP R1396 ✅\n${JSON.stringify(d)}`};
    }catch(e){return {ok:false,output:`HOST MIC STOP R1396 ❌\n${e.message||e}`};}
  }
  if(action==='host-mic-enable-r1396'){
    try{const d=await localControlR721(`/control/host-mic-enable-r1396?enabled=${command.enabled?'1':'0'}`);return {ok:true,output:`HOST MIC ENABLE R1396 ✅\n${JSON.stringify(d)}`};}
    catch(e){return {ok:false,output:`HOST MIC ENABLE R1396 ❌\n${e.message||e}`};}
  }
  if(action==='host-mic-status-r1396'){
    try{const d=await localControlR721('/control/host-mic-status-r1396');return {ok:true,output:`HOST MIC STATUS R1396\n${JSON.stringify({...d,pump:{active:hostPumpR1319.active,mode:hostPumpR1319.mode,nextSeq:hostPumpR1319.nextSeq,bytes:hostPumpR1319.bytes,chunks:hostPumpR1319.chunks,lastError:hostPumpR1319.lastError}})}`};}
    catch(e){return {ok:false,output:`HOST MIC STATUS R1396 ❌\n${e.message||e}`};}
  }
  if(action==='host-start-r1319'){
    const targets=Array.isArray(command.targets)?command.targets.join(','):clean(command.targets||'tiktok');
    const duck=Math.max(20,Math.min(65,Number(command.duck)||35));
    try{
      const d=await localControlR721(`/control/host-start-r1319?targets=${encodeURIComponent(targets)}&duck=${encodeURIComponent(duck)}`);
      if(!d?.sessionId)return {ok:false,output:`HOST START R1319 ❌\nNo sessionId\n${JSON.stringify(d)}`};
      startHostPumpR1319(headers,d.sessionId,'camera');
      return {ok:true,output:`HOST START R1319 ✅\n${JSON.stringify(d)}`};
    }catch(e){return {ok:false,output:`HOST START R1319 ❌\n${e.message||e}`};}
  }
  if(action==='host-stop-r1319'){
    const previous=stopHostPumpR1319('manual-stop');
    try{
      const d=await localControlR721('/control/host-stop-r1319');
      if(previous.sessionId){
        fetch(`${BASE}/api/radio-agent-r1253/host-cleanup?session=${encodeURIComponent(previous.sessionId)}`,{method:'DELETE',headers:{authorization:headers.authorization,'user-agent':'ANDRIK-Radio-Web-Agent-R1319'},signal:AbortSignal.timeout(12000)}).catch(()=>{});
      }
      return {ok:true,output:`HOST STOP R1319 ✅\n${JSON.stringify(d)}`};
    }catch(e){return {ok:false,output:`HOST STOP R1319 ❌\n${e.message||e}`};}
  }
  if(action==='host-status-r1319'){
    try{const d=await localControlR721('/control/host-status-r1319');return {ok:true,output:`HOST STATUS R1319\n${JSON.stringify({...d,pump:{active:hostPumpR1319.active,nextSeq:hostPumpR1319.nextSeq,bytes:hostPumpR1319.bytes,chunks:hostPumpR1319.chunks,lastError:hostPumpR1319.lastError}})}`};}
    catch(e){return {ok:false,output:`HOST STATUS R1319 ❌\n${e.message||e}`};}
  }
  if(action==='tiktok-schedule-r1305'){
    const start=clean(command.start||''),end=clean(command.end||''),enabled=Boolean(command.enabled);
    if(!/^\d{2}:\d{2}$/.test(start)||!/^\d{2}:\d{2}$/.test(end)||start===end)return {ok:false,output:'TIKTOK SCHEDULE R1305 ❌ invalid start/end'};
    try{
      const d=await localControlR721(`/control/tiktok-schedule?enabled=${enabled?'1':'0'}&start=${encodeURIComponent(start)}&end=${encodeURIComponent(end)}`);
      return {ok:Boolean(d?.ok),output:`TIKTOK SCHEDULE R1305 ${d?.ok?'✅':'❌'}\n${JSON.stringify(d)}`};
    }catch(e){return {ok:false,output:`TIKTOK SCHEDULE R1305 ❌\n${e.message||e}`};}
  }
  if(action==='tiktok-ingest-refresh-r1307'){
    try{
      const d=await jsonFetch(BASE+'/api/radio-agent-r1305/tiktok-bootstrap',{method:'GET',headers});
      if(!d?.configured||!d?.target)return {ok:false,output:'TIKTOK INGEST R1307 ❌ no secure target available'};
      persistTikTokTargetR1304(d.target);
      const rec=await localControlR721('/control/tiktok-schedule-reconcile').catch(()=>null);
      appendAgentDiagR803('tiktok-r1307-ingest-refreshed',{configured:true,source:d?.source||'secure-control-r1307',running:Boolean(rec?.running||rec?.tiktok?.running)});
      return {ok:true,output:`TIKTOK INGEST R1307 ✅\nSecure RTMP imported to OVH (secret hidden).\n${JSON.stringify({configured:true,source:d?.source||'secure-control-r1307',running:Boolean(rec?.running||rec?.tiktok?.running)})}`};
    }catch(e){return {ok:false,output:`TIKTOK INGEST R1307 ❌\n${diagSanitizeR803(e?.message||e,260)}`};}
  }
  if(action==='status'){
    const svc=run('systemctl',['is-active','andrik-radio.service'],10000);
    let local='';
    try{local=JSON.stringify(await localStatus(),null,2)}catch(e){local=String(e?.message||e)}
    return {ok:/^active$/m.test(svc.output.trim()),output:`OVH RADIO STATUS\nservice: ${svc.output.trim()}\n\n${local}`};
  }
  if(action==='visual-sync'){
    const rows=await syncVisualsR650(headers);
    return {ok:true,output:'VISUAL SYNC OK ✅\n'+rows.map(x=>`${x.slot}: ${(x.size/1024/1024).toFixed(1)} MB · ${x.probe.replace(/\n/g,' · ')}`).join('\n')};
  }
  if(action==='visual-now'){
    const slot=normalizeSlot(command.slot);if(!slot)return {ok:false,output:'Неверный visual slot'};
    const x=await downloadVisualR650(slot,headers,{force:true});
    try{fs.mkdirSync(VISUAL_DIR,{recursive:true});fs.writeFileSync(VISUAL_MANUAL_MARKER,slot+'\n',{mode:0o600})}catch(_){}
    updateVisualAutoScheduleR658(false);
    updateForceVisualSlot(slot);
    try{
      const d=await localControlR721(`/control/visual-now?slot=${encodeURIComponent(slot)}`);
      return {ok:true,output:`VISUAL NOW ${slot.toUpperCase()} ✅ · MANUAL MODE\n${(x.size/1024/1024).toFixed(1)} MB\n${x.probe}\n\nRTMPS НЕ ПЕРЕЗАПУСКАЛСЯ · ${JSON.stringify(d)}`};
    }catch(e){return {ok:false,output:`VISUAL NOW ${slot.toUpperCase()} ❌\n${e.message||e}`};}
  }
  if(action==='visual-next'){
    const slot=normalizeSlot(command.slot);if(!slot)return {ok:false,output:'Неверный visual slot'};
    // R1130: force-download the selected R2 source atomically now, but do NOT
    // replace the currently running feeder. The radio consumes it at next MP3 start.
    const x=await downloadVisualR650(slot,headers,{force:true});
    try{fs.mkdirSync(VISUAL_DIR,{recursive:true});fs.writeFileSync(VISUAL_MANUAL_MARKER,slot+'\n',{mode:0o600})}catch(_){}
    updateVisualAutoScheduleR658(false);
    updateForceVisualSlot(slot);
    try{
      const d=await localControlR721(`/control/visual-next?slot=${encodeURIComponent(slot)}`);
      return {ok:Boolean(d?.ok),output:`VISUAL NEXT TRACK ${slot.toUpperCase()} ✅\n${(x.size/1024/1024).toFixed(1)} MB\n${x.probe}\nARMED FOR NEXT NORMAL MP3 · CURRENT FEEDER UNTOUCHED · RTMPS UNTOUCHED\n${JSON.stringify(d)}`};
    }catch(e){return {ok:false,output:`VISUAL NEXT TRACK ${slot.toUpperCase()} ❌\n${e.message||e}`};}
  }
  if(action==='visual-auto'){
    try{fs.unlinkSync(VISUAL_MANUAL_MARKER)}catch(_){}
    updateVisualAutoScheduleR658(true);
    updateForceVisualSlot('');
    try{
      const d=await localControlR721('/control/visual-auto');
      return {ok:true,output:`VISUAL AUTO R721 ✅\nMORNING/DAY/EVENING/NIGHT switches inside the live feeder · RTMPS stays open\n${JSON.stringify(d)}`};
    }catch(e){return {ok:false,output:`VISUAL AUTO R721 ❌\n${e.message||e}`};}
  }
  return {ok:false,output:'Неизвестная команда: '+action};
}
async function submitResult(headers,id,result){
  const after=await localStatus();
  await jsonFetch(BASE+'/api/radio-agent-r627/result',{method:'POST',headers,body:JSON.stringify({id,ok:result.ok,output:result.output,status:after})});
}
async function daemon(){
  appendAgentDiagR803('agent-r803-start',{agentVersion:AGENT_VERSION_R803,serviceUnit:process.env.SYSTEMD_UNIT||''});
  while(true){
    try{
      const cfg=readConfig();
      if(!cfg.token){console.error(new Date().toISOString(),'agent: paired token not found; waiting');await sleep(10000);continue;}
      const headers={'content-type':'application/json','authorization':'Bearer '+cfg.token,'user-agent':'ANDRIK-Radio-Web-Agent-R803'};
      const status=await localStatus();
      await facebookGuardTickR1279(status);
      status.facebookRetryGuardR1279=facebookGuardPublicR1279();
      await maybeAutoBootstrapTikTokR1304(headers,status);
      // Heartbeat always continues, even while start/recover is running.
      const d=await jsonFetch(BASE+'/api/radio-agent-r627/poll',{method:'POST',headers,body:JSON.stringify({version:AGENT_VERSION_R803,status})});
      if(d.ticker && typeof d.ticker.text==='string' && clean(d.ticker.text)!==clean(status.ticker))writeTicker(d.ticker.text);
      // R870-NO-AUTO-YOUTUBE: background create/rebind disabled.
      // await maybeEnsureYoutubeLiveR721(headers,status);
      if(d.command && !busy){
        const {id,action}=d.command;
        busy={id,action,since:new Date().toISOString()};
        console.log(new Date().toISOString(),'command start',action,id);
        execute(action,d.command,headers).then(async result=>{
          try{await submitResult(headers,id,result);console.log(new Date().toISOString(),'command end',action,result.ok?'OK':'ERROR')}catch(e){console.error(new Date().toISOString(),'result:',e.message||e)}finally{busy=null;}
        }).catch(e=>{console.error(new Date().toISOString(),'command:',e.message||e);busy=null;});
      }
    }catch(e){console.error(new Date().toISOString(),'agent:',e.message||e)}
    await sleep(10000);
  }
}
async function bootstrapVisuals(){
  const cfg=readConfig();if(!cfg.token)throw new Error('OVH agent token not found — R627 pairing is required');
  const headers={'authorization':'Bearer '+cfg.token,'user-agent':'ANDRIK-Radio-Web-Agent-R803'};
  const rows=await syncVisualsR650(headers);
  let d;
  if(fs.existsSync(VISUAL_MANUAL_MARKER)){
    let slot='';try{slot=normalizeSlot(fs.readFileSync(VISUAL_MANUAL_MARKER,'utf8'))}catch(_){}
    d=slot?await localControlR721(`/control/visual-now?slot=${encodeURIComponent(slot)}`):await localControlR721('/control/visual-auto');
  }else d=await localControlR721('/control/visual-auto');
  console.log('R2 VISUALS ✅',rows.map(x=>`${x.slot} ${(x.size/1024/1024).toFixed(1)}MB${x.kept?' KEEP':''}`).join(' · '));
  console.log('R721 runtime switch ✅',JSON.stringify(d));
}
async function main(){
  const cmd=clean(process.argv[2]||'status').toLowerCase();
  if(cmd==='pair')return pair(process.argv[3]);
  if(cmd==='daemon')return daemon();
  if(cmd==='bootstrap-visuals')return bootstrapVisuals();
  if(cmd==='visual-now' || cmd==='visual-next' || cmd==='visual-auto' || cmd==='visual-sync'){
    const cfg=readConfig();if(!cfg.token)throw new Error('OVH agent token not found — pairing is required');
    const headers={'content-type':'application/json','authorization':'Bearer '+cfg.token,'user-agent':'ANDRIK-Radio-Web-Agent-R803'};
    const result=await execute(cmd,{slot:process.argv[3]||''},headers);
    console.log(result.output);if(!result.ok)process.exitCode=4;return;
  }
  if(cmd==='status'){const cfg=readConfig();console.log(cfg.token?'PAIRED ✅':'NOT PAIRED ❌');console.log(await localStatus());return}
  console.log('ANDRIK Radio Web Agent R926 · commands: daemon | status | bootstrap-visuals | visual-sync | visual-now <slot> | visual-next <slot> | visual-auto');
}
main().catch(e=>{console.error('ОШИБКА:',e.message||e);process.exitCode=1});

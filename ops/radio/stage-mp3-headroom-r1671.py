#!/usr/bin/env python3
"""Stage a candidate against the audited R1661 radio source. No deployment."""
import argparse
from pathlib import Path
p=argparse.ArgumentParser()
p.add_argument('source',type=Path)
p.add_argument('output',type=Path)
a=p.parse_args()
s=a.source.read_text(encoding='utf-8')
def once(old,new):
 global s
 assert s.count(old)==1, f'Unexpected source around {old[:72]}'
 s=s.replace(old,new,1)
assert '+R1661-CONTINUITY\'' in s
once('+R1661-CONTINUITY\'','+R1661-CONTINUITY+R1671-BG-HEADROOM\'')
once('function liveBackgroundPressureR1528(){\n  const {load,cpu}=vpsPressureR1528();\n  if(cpu!==null&&cpu>=80)', '''// R1671: reserve CPU only from elective render jobs. Never signal an on-air child.
const BACKGROUND_START_LIMIT_R1671=72;
function backgroundGuardStateR1671(cpu, paused, streak){
  const valid=Number.isFinite(cpu)&&cpu>=0&&cpu<=100;
  if(!paused)return {action:!valid||cpu>=78?'pause':'',streak:0};
  const next=valid&&cpu<=67?streak+1:0;
  return {action:next>=2?'resume':'',streak:next};
}
function liveBackgroundPressureR1528(){
  const {load,cpu}=vpsPressureR1528();
  if(cpu!==null&&cpu>=BACKGROUND_START_LIMIT_R1671)''')
once("function musicClipPressureR1634({cpu,load}){\n  if(cpu!==null&&cpu>=80)return 'cpu';\n  if(cpu===null)return load===null?'metrics-unavailable':load>=1.8?'load':'';",
"""function musicClipPressureR1634({cpu,load}){
  if(cpu===null)return 'metrics-unavailable';
  if(cpu>=BACKGROUND_START_LIMIT_R1671)return 'cpu';""")
once("""  let highSamplesR1635=0,pausedR1635=false;
  const onGuard=livePrepThrottleR1129&&!stationInsert?child=>{
    const {cpu}=vpsPressureR1528();
    if(cpu===null)return;
    highSamplesR1635=cpu>=90?highSamplesR1635+1:0;
    try{
      if(!pausedR1635&&highSamplesR1635>=2&&child.kill('SIGSTOP')){pausedR1635=true;clipProgressR1634.paused=true;}
      else if(pausedR1635&&cpu<78&&child.kill('SIGCONT')){pausedR1635=false;clipProgressR1634.paused=false;}
    }catch(_){}
  }:null;""",
"""  let coolSamplesR1671=0,pausedR1635=false;
  // This child belongs to the nice(19) preparation command below, never the active feeder.
  const onGuard=livePrepThrottleR1129&&!stationInsert?child=>{
    const decision=backgroundGuardStateR1671(vpsPressureR1528().cpu,pausedR1635,coolSamplesR1671);
    coolSamplesR1671=decision.streak;
    try{
      if(decision.action==='pause'&&child.kill('SIGSTOP')){pausedR1635=true;clipProgressR1634.paused=true;}
      else if(decision.action==='resume'&&child.kill('SIGCONT')){pausedR1635=false;clipProgressR1634.paused=false;coolSamplesR1671=0;}
    }catch(_){}
  }:null;""")
with a.output.open('x',encoding='utf-8') as f:f.write(s)

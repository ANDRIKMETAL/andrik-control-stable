package com.andrikmetal.eyelocal;

import android.widget.*;

final class MontageClipPanel extends LinearLayout {
 MontageClipPanel(Home home){super(home);setOrientation(VERTICAL);}
 void show(MontageProject p,MontageProject.Segment s,int index,boolean rhythmic,boolean showGain){
  removeAllViews();
  if(s==null){MontageUi.label(this,"Выбери клип на таймлайне.",14,MontageUi.SUB);return;}
  MontageUi.label(this,"Клип "+(index+1)+" · "+p.durationText(s.duration)+" · "+s.width+"×"+s.height,17,MontageUi.INK).setAccessibilityHeading(true);
  MontageUi.add(this,s.sceneName.isEmpty()?"План сцены":s.sceneName+(s.sceneLocked?" · закреплена":""),false,()->p.editScene(s));
  if(!s.sceneNote.isEmpty())MontageUi.label(this,s.sceneNote,14,MontageUi.SUB);
  p.installTrim(s,new LinearLayout(getContext()));
  p.row(this,"Начало здесь",()->p.applyMark(true),"Конец здесь",()->p.applyMark(false));
  MontageUi.add(this,"Разделить у указателя",false,p::split);
  if(rhythmic)MontageUi.add(this,"Разделить по ближайшему удару",false,p::splitOnBeat);
  Spinner rate=p.choice(this,"Скорость клипа",ClipRatePolicy.labels());
  rate.setSelection(ClipRatePolicy.index(s.rate));p.watch(rate,i->p.changeRate(s,rate,i));
  MontageUi.add(this,"Кадр и зум"+(s.reframes.isEmpty()?"":" · "+s.reframes.size()),false,()->p.showReframe(s));
  MontageUi.add(this,"Видеоэффекты · "+MontageVideoFxPolicy.name(s.videoFx),false,()->p.showVideoEffects(s));
  MontageUi.add(this,"Появление и уход"+(s.edgeMotion.active()?" · настроено":""),false,()->p.showClipMotion(s));
  MontageUi.label(this,"Цветокоррекция",16,MontageUi.INK).setAccessibilityHeading(true);
  MontageUi.add(this,"Клип: "+p.clipLook(s),false,()->p.gradeClip(s));
  MontageUi.add(this,"Цвет всех сцен",false,p::gradeScenes);
  LinearLayout extra=MontageUi.disclosure(this,"Дополнительно",false);
  Spinner turn=p.choice(extra,"Поворот",new String[]{"Без поворота","90° вправо","180°","90° влево"});
  turn.setSelection(s.turn);p.watch(turn,i->p.changeLook(s,true,i));
  CheckBox muted=new CheckBox(getContext());muted.setText(s.audio?"Убрать звук этого клипа":"В клипе нет звука");
  muted.setTextColor(MontageUi.SUB);muted.setChecked(s.mute);muted.setEnabled(s.audio);
  muted.setMinHeight(MontageUi.dp(getContext(),48));extra.addView(muted);
  muted.setOnCheckedChangeListener((w,set)->p.changeMute(s,set));
  if(showGain)p.volume(extra,"Громкость клипа",s.gain,i->p.changeClipGain(s,i));
 }
}

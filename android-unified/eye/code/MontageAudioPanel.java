package com.andrikmetal.eyelocal;

import android.widget.*;
import java.util.function.LongConsumer;

final class MontageAudioPanel extends LinearLayout {
 final AudioShiftBar shift;
 final TextView shiftClock,status,beatInfo,auditionLabel,musicStatus,mixLevels;
 final LinearLayout beatTools,accentStrip,musicVolume;
 final ProgressBar progress;
 final Button accentScan,waveScan,beatScan,audition,accentAdd,accentRemove,mixMode;
 final HorizontalScrollView accentScroll;
 final MusicWaveView wave;
 TextView studioControls(Runnable configureMusicFade,Runnable chooseEditEffect,Runnable removeEffect){
  LinearLayout extra=MontageUi.disclosure(this,"Огибающая и эффекты",false);
  MontageUi.add(extra,"Настроить появление и затухание музыки",false,configureMusicFade);
  MontageUi.add(extra,"Выбрать или настроить звуковой эффект",false,chooseEditEffect);
  MontageUi.add(extra,"Убрать звуковой эффект",false,removeEffect);
  return MontageUi.label(extra,"",14,MontageUi.SUB);
 }
 MontageAudioPanel(Home h,Runnable choose,Runnable remove,Runnable mix,Runnable scanAccent,Runnable scanWave,
                   Runnable scanBeat,Runnable earlier,Runnable later,Runnable clearBeat,LongConsumer pickPoint,
                   Runnable listen,Runnable addMark,Runnable removeMark){
  super(h);setOrientation(VERTICAL);
  MontageUi.label(this,"Звук",17,MontageUi.INK).setAccessibilityHeading(true);
  MontageUi.pair(this,MontageUi.button(h,"Выбрать музыку",true,choose),MontageUi.button(h,"Убрать музыку",false,remove));
  musicStatus=MontageUi.label(this,"",14,MontageUi.SUB);
  mixMode=MontageUi.add(this,"Смешать музыку со звуком клипов",false,mix);
  musicVolume=MontageUi.column(h);addView(musicVolume);
  mixLevels=MontageUi.label(this,"",14,MontageUi.SUB);
  shiftClock=MontageUi.label(this,"",14,MontageUi.TEAL);
  shift=new AudioShiftBar(h);int p=MontageUi.dp(h,16);shift.setPadding(p,0,p,0);
  shift.setContentDescription("Сдвиг начала музыки");shift.setMinimumHeight(MontageUi.dp(h,48));
  shift.setKeyProgressIncrement(100);addView(shift,new LayoutParams(-1,-2));
  waveScan=MontageUi.add(this,"Построить звуковую волну",false,scanWave);
  wave=new MusicWaveView(h,pickPoint);addView(wave,new LayoutParams(-1,MontageUi.dp(h,58)));
  audition=MontageUi.add(this,"Прослушать здесь",false,listen);
  auditionLabel=MontageUi.label(this,"",14,MontageUi.SUB);
  LinearLayout rhythm=MontageUi.disclosure(this,"Ритм и метки",false);
  status=MontageUi.label(rhythm,"",14,MontageUi.SUB);
  progress=new ProgressBar(h,null,android.R.attr.progressBarStyleHorizontal);
  progress.setIndeterminate(true);progress.setContentDescription("Анализ музыки");
  rhythm.addView(progress,new LayoutParams(-1,MontageUi.dp(h,8)));
  accentScan=MontageUi.add(rhythm,"Найти акценты",false,scanAccent);
  beatScan=MontageUi.add(rhythm,"Beat Sync · Оценить BPM",false,scanBeat);
  beatInfo=MontageUi.label(rhythm,"",14,MontageUi.TEAL);
  beatTools=MontageUi.column(h);rhythm.addView(beatTools);
  MontageUi.pair(beatTools,MontageUi.button(h,"Сетка раньше на 20 мс",false,earlier),MontageUi.button(h,"Сетка позже на 20 мс",false,later));
  MontageUi.add(beatTools,"Убрать сетку",false,clearBeat);
  accentScroll=new HorizontalScrollView(h);
  accentStrip=new LinearLayout(h);accentScroll.addView(accentStrip);rhythm.addView(accentScroll);
  accentAdd=MontageUi.button(h,"Добавить метку",false,addMark);
  accentRemove=MontageUi.button(h,"Убрать метку",false,removeMark);
  MontageUi.pair(rhythm,accentAdd,accentRemove);
 }
}

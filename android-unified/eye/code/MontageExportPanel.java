package com.andrikmetal.eyelocal;

import android.widget.*;

final class MontageExportPanel extends LinearLayout {
 final Spinner aspect,quality,framing;
 final TextView framingReason,estimate,fastInfo;
 final Button bitrate,fps,save,fast,transition;
 MontageExportPanel(Home h,MontageProject editor,Runnable chooseRate,Runnable chooseFps,Runnable normal,Runnable quick){
  super(h);setOrientation(VERTICAL);
  MontageUi.label(this,"4. Сохраните готовое видео",17,MontageUi.INK).setAccessibilityHeading(true);
  MontageUi.label(this,"Выберите размер кадра и качество. Нажмите «Сохранить MP4». Исходники не изменяются.",13,MontageUi.SUB);
  aspect=editor.choice(this,"Размер кадра",new String[]{"Как у первого клипа","Вертикальный 9:16","Горизонтальный 16:9","Квадрат 1:1"});
  framing=editor.choice(this,"Заполнение",new String[]{"Весь кадр · с полями","Заполнить · обрезка по центру"});
  framingReason=MontageUi.label(this,"Заполнение доступно для форматов 9:16, 16:9 и 1:1.",14,MontageUi.SUB);
  quality=editor.choice(this,"Разрешение",new String[]{"До 1080p","До 720p"});

  estimate=MontageUi.label(this,"",14,MontageUi.TEAL);
  save=MontageUi.add(this,"Сохранить MP4",true,normal);
  fast=MontageUi.add(this,"Обрезать MP4 без перекодирования",false,quick);fast.setVisibility(GONE);
  fastInfo=MontageUi.label(this,"",14,MontageUi.SUB);fastInfo.setVisibility(GONE);
  LinearLayout extra=MontageUi.disclosure(this,"Дополнительные параметры",false);
  transition=MontageUi.add(extra,"Переходы",false,editor::showTransitions);
  fps=MontageUi.add(extra,"Частота кадров · Авто",false,chooseFps);
  bitrate=MontageUi.add(extra,"Видеобитрейт · Авто",false,chooseRate);
  MontageUi.add(this,"Остановить обработку",false,h::stopAll);
 }
 void fastState(boolean show,boolean checking){
  fast.setVisibility(show?VISIBLE:GONE);fast.setEnabled(show);
  fastInfo.setText(checking?"Проверяю совместимость обрезки без перекодирования…":"");
  fastInfo.setVisibility(checking?VISIBLE:GONE);
 }
}

package com.andrikmetal.eyelocal;

import android.widget.*;

final class MontageTimelinePanel extends LinearLayout {
 final TextView summary,audio;
 private final ProgressBar stripAudio;
 final HorizontalScrollView scroll;
 final LinearLayout strip;
 MontageTimelinePanel(Home home){
  super(home);setOrientation(VERTICAL);
  MontageUi.label(this,"Таймлайн",17,MontageUi.INK).setAccessibilityHeading(true);
  summary=MontageUi.label(this,"",14,MontageUi.TEAL);summary.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
  scroll=new HorizontalScrollView(home);scroll.setHorizontalScrollBarEnabled(true);
  strip=new LinearLayout(home);scroll.addView(strip);addView(scroll,new LayoutParams(-1,-2));
  audio=MontageUi.label(this,"",14,MontageUi.TEAL);
  audio.setBackground(MontageUi.bg(home,MontageUi.CARD));audio.setPadding(MontageUi.dp(home,10),MontageUi.dp(home,7),MontageUi.dp(home,10),MontageUi.dp(home,7));
  stripAudio=new ProgressBar(home,null,android.R.attr.progressBarStyleHorizontal);stripAudio.setMax(1000);
  stripAudio.setProgressTintList(android.content.res.ColorStateList.valueOf(0xff515057));
  stripAudio.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(MontageUi.TEAL));
  stripAudio.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  addView(stripAudio,new LayoutParams(-1,MontageUi.dp(home,7)));

 }
 void music(boolean present,long delay,long total){
  stripAudio.setVisibility(present&&total>0?VISIBLE:GONE);
  stripAudio.setProgress(total<=0?0:(int)Math.max(0,Math.min(1000,delay*1000/total)));
  audio.setText(present?"Музыкальная дорожка · старт "+MontagePolicy.clock(delay):"Музыкальная дорожка · нет");
 }
}

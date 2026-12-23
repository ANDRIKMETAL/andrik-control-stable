package com.andrikmetal.eyelocal;

import android.content.Context;
import android.content.res.Configuration;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;

/** Two persistent cells: same controls, listeners and focus in either orientation.
 * Based on measured width, so even a narrow window in landscape stays usable. */
final class VideoWidePair extends LinearLayout {
 private final boolean preview;
 private boolean side;
 VideoWidePair(Context c){this(c,false);}
 VideoWidePair(Context c,boolean preview){super(c);this.preview=preview;setOrientation(VERTICAL);setBaselineAligned(false);setGravity(Gravity.CENTER_VERTICAL);}
 void cell(View v){addView(v,new LayoutParams(-1,-2));}
 boolean sideBySide(){return side;}
 @Override protected void onMeasure(int ws,int hs){
  Configuration config=getResources().getConfiguration();
  int w=MeasureSpec.getSize(ws)-getPaddingLeft()-getPaddingRight();
  side=config.orientation==Configuration.ORIENTATION_LANDSCAPE&&getChildCount()==2
    &&MeasureSpec.getMode(ws)!=MeasureSpec.UNSPECIFIED&&w>=Home.px(getContext(),Math.round(390*Math.max(1f,config.fontScale)));
  int orientation=side?HORIZONTAL:VERTICAL;if(getOrientation()!=orientation)setOrientation(orientation);
  for(int i=0;i<getChildCount();i++){
   View v=getChildAt(i); LayoutParams lp=(LayoutParams)v.getLayoutParams();
   int width=side?0:-1;float weight=side?(preview&&i==0?1.5f:1f):0f;int gap=side&&i==0?Home.px(getContext(),8):0;
   int height=preview&&i==0?Home.px(getContext(),side?Math.max(72,Math.min(260,config.screenHeightDp-148)):260):-2;
   if(lp.width!=width||lp.height!=height||lp.weight!=weight||lp.getMarginEnd()!=gap){
    lp.width=width;lp.height=height;lp.weight=weight;lp.setMarginEnd(gap);lp.resolveLayoutDirection(getLayoutDirection());v.forceLayout();
   }
  }
  super.onMeasure(ws,hs);
 }
}

package com.andrikmetal.eyelocal;

import android.graphics.Color;
import android.graphics.Typeface;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Small, accessible progressive-disclosure helpers; never changes media or processing defaults. */
final class GuidedUi {
 private GuidedUi(){}
 static TextView note(LinearLayout parent,String text){
  TextView v=new TextView(parent.getContext());v.setText(text);v.setTextColor(Home.SUBTLE);v.setTextSize(13);
  int p=Home.px(parent.getContext(),5);v.setPadding(0,p,0,p);parent.addView(v,new LinearLayout.LayoutParams(-1,-2));return v;
 }
 static TextView step(LinearLayout parent,String text){
  TextView v=note(parent,text);v.setTypeface(Typeface.DEFAULT_BOLD);v.setTextColor(Home.ACCENT);
  v.setTextSize(15);v.setAccessibilityHeading(true);return v;
 }
 static LinearLayout disclosure(LinearLayout parent,String title,boolean open){
  Button toggle=Home.button(parent.getContext(),title,Home.CARD,()->{});
  toggle.setGravity(android.view.Gravity.START|android.view.Gravity.CENTER_VERTICAL);
  toggle.setCompoundDrawablesRelativeWithIntrinsicBounds(null,null,Home.arrow(parent.getContext()),null);
  var lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,Home.px(parent.getContext(),4),0,Home.px(parent.getContext(),4));
  parent.addView(toggle,lp);
  LinearLayout body=new LinearLayout(parent.getContext());body.setOrientation(LinearLayout.VERTICAL);
  int pad=Home.px(parent.getContext(),8);body.setPadding(pad,0,pad,pad);
  parent.addView(body,new LinearLayout.LayoutParams(-1,-2));body.setVisibility(open?View.VISIBLE:View.GONE);
  toggle.setSelected(open);toggle.setContentDescription(title+(open?", открыто":", закрыто"));
  toggle.setOnClickListener(v->{boolean show=body.getVisibility()!=View.VISIBLE;body.setVisibility(show?View.VISIBLE:View.GONE);
   toggle.setText((show?"Скрыть: ":"")+title);toggle.setSelected(show);toggle.setContentDescription(title+(show?", открыто":", закрыто"));});
  return body;
 }
}

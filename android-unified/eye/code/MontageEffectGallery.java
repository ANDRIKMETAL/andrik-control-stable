package com.andrikmetal.eyelocal;

import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/** Staged choices. Only the Apply button calls a project mutator. */
final class MontageEffectGallery {
 record Sample(ProjectPreview player,long fromMs,long toMs){}
 final Home home;
 final LinearLayout box, controls;
 final TextView label;
 private final Handler timer=new Handler(Looper.getMainLooper());
 private final FrameLayout frame;
 private final Button play;
 private final LinearLayout grid;
 private final ArrayList<Button> tiles=new ArrayList<>();
 private IntFunction<Sample> factory;
 private ProjectPreview player;
 private int selected, kind;
 private AlertDialog dialog;
 private boolean closed;
 private final Runnable load=this::load;
 MontageEffectGallery(Home home,String title,Bitmap left,Bitmap right,Runnable apply,Runnable close){
  this.home=home;this.left=left;this.right=right;
  box=MontageUi.column(home);box.setPadding(dp(12),dp(4),dp(12),dp(8));box.setBackgroundColor(MontageUi.PAGE);
  TextView heading=MontageUi.label(box,title,17,MontageUi.INK);
  heading.setAccessibilityHeading(true);
  frame=new FrameLayout(home);frame.setBackgroundColor(0xff000000);
  int screenHeight=(int)(home.getResources().getDisplayMetrics().heightPixels/home.getResources().getDisplayMetrics().density);
  box.addView(frame,new LinearLayout.LayoutParams(-1,dp(Math.max(80,Math.min(190,screenHeight/4)))));
  still();
  var transport=new LinearLayout(home);transport.setGravity(Gravity.CENTER_VERTICAL);box.addView(transport);
  label=new TextView(home);label.setTextColor(MontageUi.SUB);label.setTextSize(13);label.setText("Нажми карточку, чтобы посмотреть");
  transport.addView(label,new LinearLayout.LayoutParams(0,-2,1));
  play=MontageUi.button(home,"▶",false,()->{if(player==null||player.inlineFailed())queue();else player.inlineToggle();});
  play.setContentDescription("Воспроизвести образец");transport.addView(play,new LinearLayout.LayoutParams(dp(54),-2));
  var scroll=new ScrollView(home);scroll.setFillViewport(false);
  box.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  var contents=MontageUi.column(home);scroll.addView(contents);
  controls=MontageUi.column(home);contents.addView(controls);
  grid=MontageUi.column(home);contents.addView(grid);
  var actions=new LinearLayout(home);box.addView(actions);
  for(Button b:new Button[]{MontageUi.button(home,"Отмена",false,()->dialog.dismiss()),
     MontageUi.button(home,"Применить",true,()->{dialog.dismiss();apply.run();})}){
   var p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(2),dp(3),dp(2),0);actions.addView(b,p);
  }
  dialog=new AlertDialog.Builder(home).create();dialog.setView(box,0,0,0,0);
  dialog.setOnDismissListener(d->{closed=true;timer.removeCallbacks(load);release();close.run();});
 }
 private Bitmap left,right;
 private int dp(int n){return MontageUi.dp(home,n);}
 private void still(){
  frame.removeAllViews();
  if(left==null)return;
  var image=new ImageView(home);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setImageBitmap(left);
  image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
  frame.addView(image,new FrameLayout.LayoutParams(-1,-1));
 }
 void show(){
  dialog.show();
  if(dialog.getWindow()!=null){
   dialog.getWindow().setGravity(Gravity.BOTTOM);
   dialog.getWindow().setLayout(-1,Math.round(home.getResources().getDisplayMetrics().heightPixels*.94f));
  }
 }
 void dismiss(){dialog.dismiss();}
 void preview(IntFunction<Sample> source){factory=source;}
 void gallery(String[] all,int[] ids,int active,int kind,IntConsumer change){
  selected=active;this.kind=kind;grid.removeAllViews();tiles.clear();
  int columns=home.getResources().getConfiguration().fontScale>=1.35f?2:3;
  LinearLayout row=null;
  for(int n=0;n<ids.length;n++){
   final int id=ids[n];
   if(n%columns==0){row=new LinearLayout(home);grid.addView(row,new LinearLayout.LayoutParams(-1,-2));}
   Button tile=MontageUi.button(home,all[id],active==id,()->{
    mark(id);change.accept(id);queue();
   });
   tile.setTag(id);tile.setTextSize(12);tile.setMinWidth(0);tile.setMinimumWidth(0);
   tile.setPadding(dp(3),dp(5),dp(3),dp(5));tile.setAllCaps(false);tile.setSelected(id==active);
   tile.setGravity(Gravity.CENTER);art(tile,id);
   tiles.add(tile);var p=new LinearLayout.LayoutParams(0,-1,1);p.setMargins(dp(2),dp(3),dp(2),dp(3));row.addView(tile,p);
  }
  if(row!=null)for(int n=row.getChildCount();n<columns;n++)row.addView(new View(home),new LinearLayout.LayoutParams(0,1,1));
 }
 private void art(Button tile,int id){
  Drawable d=new TileArt(id,kind);d.setBounds(0,0,dp(65),dp(38));tile.setCompoundDrawablePadding(dp(4));tile.setCompoundDrawables(null,d,null,null);
 }
 private void mark(int id){
  selected=id;
  for(Button tile:tiles){
   boolean active=tile.getTag().equals(id);tile.setSelected(active);
   tile.setBackground(MontageUi.bg(home,active?MontageUi.RED:MontageUi.CARD));
  }
 }
 void thumbnails(Bitmap first,Bitmap second){
  if(closed)return;
  if(first!=null)left=first;if(second!=null)right=second;
  for(Button tile:tiles)art(tile,(Integer)tile.getTag());
  if(player==null&&!closed)still();
 }
 void reset(){
  timer.removeCallbacks(load);release();still();
  play.setText("▶");play.setContentDescription("Воспроизвести образец");
  label.setText("Нажми карточку, чтобы посмотреть");
 }
 void queue(){
  if(closed)return;
  reset();
  label.setText("Готовлю предпросмотр…");
  timer.postDelayed(load,115);
 }
 private void load(){
  if(closed||home.isFinishing()||home.isDestroyed())return;
  try{
   Sample sample=factory==null?null:factory.apply(selected);
   if(sample==null){label.setText("Для предпросмотра нужны доступные клипы");return;}
   player=sample.player;
   player.embedAudition(frame,label,play,sample.fromMs,sample.toMs);
  }catch(IllegalArgumentException ex){
   label.setText(ex.getMessage()==null?"Проверь границы клипа":ex.getMessage());
  }
 }
 private void release(){if(player!=null){player.dismiss();player=null;}}
 private final class TileArt extends Drawable {
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
  final int id,kind;
  TileArt(int id,int kind){this.id=id;this.kind=kind;}
  @Override public void draw(Canvas c){
   var b=getBounds();var area=new RectF(b);
   p.setColor(0xff091620);p.setColorFilter(null);c.drawRoundRect(area,4,4,p);
   if(left!=null){
    if(kind==2&&right!=null){
     // Illustrate both sides of a cut; the large player above renders the actual effect.
     float x=area.centerX();c.drawBitmap(left,null,new RectF(area.left,area.top,x,area.bottom),p);
     c.drawBitmap(right,null,new RectF(x,area.top,area.right,area.bottom),p);
    }else{
     if(kind==0&&(id==1||id==6||id==11)){var m=new ColorMatrix();m.setSaturation(id==1?0f:.55f);p.setColorFilter(new ColorMatrixColorFilter(m));}
     c.drawBitmap(left,null,area,p);p.setColorFilter(null);
    }
   }
   p.setColor(0x870b1928);c.drawRoundRect(area,4,4,p);
   p.setColor(0xffe6f4fb);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(dp(21));
   String[] edge={"⊘","◐","◒","⊕","⊖","←","→","↑","↓","↻","≋"};
   String[] joins={"⊘","│","◐","◒","◒","←","→","↑","↓","⊕","⊖","◧","⬒","↔","↻","◎"};
   String glyph=kind==1?edge[Math.min(id,edge.length-1)]:kind==2?joins[Math.min(id,joins.length-1)]:
    id==0?"⊘":id<=11?"◈":id<=20?"✧":"≈";
   c.drawText(glyph,area.centerX(),area.centerY()-(p.ascent()+p.descent())/2,p);
  }
  @Override public void setAlpha(int alpha){}
  @Override public void setColorFilter(android.graphics.ColorFilter colorFilter){}
  @Override public int getOpacity(){return android.graphics.PixelFormat.TRANSLUCENT;}
 }
}

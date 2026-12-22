package com.andrikmetal.eyelocal;

import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.nio.file.Files;
import java.time.Duration;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowMediaPlayer;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public final class MasterAuditionTest {
 @Test public void replaysSameEightSecondsThenStopsWithOnlyOneAudiblePlayer()throws Exception{
  var app=RuntimeEnvironment.getApplication();
  var clock=shadowOf(Looper.getMainLooper());
  var state=new AtomicReference<MasterCompare.State>();
  var pair=new MasterCompare.PlayerPair(app,new Handler(Looper.getMainLooper()),state::set);
  var players=new ArrayList<ShadowMediaPlayer>();
  ShadowMediaPlayer.setMediaInfoProvider(source->new ShadowMediaPlayer.MediaInfo(20000,0));
  ShadowMediaPlayer.setCreateListener((p,s)->{s.setSeekDelay(0);players.add(s);});
  File master=new File(app.getCacheDir(),"audition.wav");
  Files.write(master.toPath(),new byte[]{1,2});
  var original=Uri.parse("content://andrik.test/original");
  var a=new MasterAnalysis(8000,1);var b=new MasterAnalysis(8000,1);
  for(int n=0;n<8000*20;n++){
   float value=(float)(.09*Math.sin(2*Math.PI*880*n/8000));
   a.add(value,0);b.add(n<8000*11?value/2:value*2,0);
  }
  try{
   pair.bind(1,original,master,-18,-12,true,a.finish().clipLevels(),b.finish().clipLevels());
   clock.idle();
   assertTrue(state.get().ready());
   assertEquals(1,state.get().active());
   assertFalse("No automatic sound",state.get().playing());
   assertEquals(0,players.get(0).getLeftVolume(),.001);
   assertEquals(.501,players.get(1).getLeftVolume(),.002);
   pair.seek(2000);clock.idle();pair.audition();clock.idle();
   assertTrue(state.get().comparing());assertTrue(state.get().playing());
   assertEquals(0,state.get().active());assertEquals(2000,state.get().position());
   assertEquals(.5,players.get(0).getLeftVolume(),.001); // A louder for this excerpt
   assertEquals(0,players.get(1).getLeftVolume(),.001);
   clock.idleFor(Duration.ofMillis(8000));
   assertTrue(state.get().comparing());assertEquals(1,state.get().active());
   assertEquals(2000,state.get().position());assertTrue(state.get().playing());
   assertEquals(0,players.get(0).getLeftVolume(),.001);
   assertEquals(1,players.get(1).getLeftVolume(),.001);
   clock.idleFor(Duration.ofMillis(8000));
   assertFalse(state.get().playing());assertFalse(state.get().comparing());
   assertEquals(2000,state.get().position());
   pair.toggle();clock.idle();
   assertEquals(.501,players.get(1).getLeftVolume(),.002);
   pair.select(0);clock.idle();
   assertEquals(0,state.get().active());assertTrue(state.get().playing());
   pair.audition();clock.idle();pair.pause();
   clock.idleFor(Duration.ofSeconds(18));
   assertFalse(state.get().playing());assertFalse(state.get().comparing());
   pair.seek(19800);clock.idle();pair.audition();clock.idle();
   assertEquals(12000,state.get().position());
   clock.idleFor(Duration.ofSeconds(16));
   assertFalse(state.get().playing());assertEquals(1,state.get().active());
   assertEquals(12000,state.get().position());
   pair.bind(2,original,null,-18,Double.NaN,false,null,null);
   clock.idle();pair.audition();clock.idle();
   assertEquals(0,state.get().active());assertFalse(state.get().playing());
   var intro=new MasterAnalysis(8000,1);
   for(int n=0;n<8000*20;n++)intro.add(n<8000*10?0:(float)(.1*Math.sin(2*Math.PI*880*n/8000)),0);
   var m=intro.finish();
   pair.bind(3,original,master,m.lufsI(),m.lufsI(),true,m.clipLevels(),m.clipLevels());
   clock.idle();pair.audition();clock.idle();
   assertTrue("Skip an empty intro",state.get().position()>=9700&&state.get().position()<=10000);
   pair.pause();pair.seek(0);clock.idle();pair.audition();clock.idle();
   assertEquals("Explicit seek to zero must win",0,state.get().position());
  }finally{pair.release();Files.deleteIfExists(master.toPath());}
 }
}

package com.andrikmetal.eyelocal;

import android.net.Uri;
import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.transformer.*;
import java.util.ArrayList;
import java.util.List;

@UnstableApi
final class TimelineAudio {
 static EditedMediaItemSequence delayed(Uri music,long musicUs,long totalMs,long delayMs,int gain,Uri previewSilence){
  List<Long> parts=TimelineDragPolicy.musicPieces(totalMs,delayMs,musicUs);
  ArrayList<EditedMediaItem> items=new ArrayList<>(parts.size()+1);
  if(previewSilence!=null)items.add(new EditedMediaItem.Builder(MediaItem.fromUri(previewSilence))
    .setRemoveVideo(true).setDurationUs(delayMs*1000).build());
  EditedMediaItemSequence.Builder b=new EditedMediaItemSequence.Builder(items);
  if(previewSilence==null)b.addGap(delayMs*1000);
  for(long length:parts){
   MediaItem.Builder item=new MediaItem.Builder().setUri(music);
   if(length<musicUs)item.setClippingConfiguration(new MediaItem.ClippingConfiguration.Builder().setEndPositionMs(length/1000).build());
   b.addItem(new EditedMediaItem.Builder(item.build()).setDurationUs(musicUs).setRemoveVideo(true)
    .setEffects(new Effects(MontageGain.processors(gain),List.of())).build());
  }
  return b.build();
 }
}

package com.andrikmetal.eyelocal;

import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.RgbMatrix;

/** Fades RGB through black without overlapping clips or changing their audio/duration. */
@UnstableApi
final class DipToBlack implements RgbMatrix {
 private final long clipStartUs;
 private final long clipDurationUs;
 private final long fadeInUs;
 private final long fadeOutUs;

 // Media3 Transformer 1.6.1 adds the preceding item durations to decoded frame timestamps
 // before applying item effects. This offset is on the composition timeline, NOT the input file.
 DipToBlack(long clipStartUs,long clipDurationUs,long fadeInUs,long fadeOutUs) {
  DipToBlackTiming.validate(clipStartUs,clipDurationUs,fadeInUs,fadeOutUs);
  this.clipStartUs=clipStartUs;
  this.clipDurationUs=clipDurationUs;
  this.fadeInUs=fadeInUs;
  this.fadeOutUs=fadeOutUs;
 }

 @Override public float[] getMatrix(long presentationTimeUs,boolean useHdr) {
  float gain=DipToBlackTiming.gain(presentationTimeUs,clipStartUs,clipDurationUs,fadeInUs,fadeOutUs);
  // RgbMatrix expects a column-major linear RGB transform on both SDR and HDR paths.
  return new float[]{gain,0,0,0, 0,gain,0,0, 0,0,gain,0, 0,0,0,1};
 }
}

package com.andrikmetal.eyelocal;

/** Timing for a duration-preserving RGB dip on a sequential video timeline. */
final class DipToBlackTiming {
 private DipToBlackTiming() {}

 static long fadeUs(long requestedUs, long outgoingUs, long incomingUs) {
  if(requestedUs < 0 || outgoingUs <= 0 || incomingUs <= 0)
   throw new IllegalArgumentException("Invalid transition lengths");
  return Math.min(requestedUs, Math.min(outgoingUs, incomingUs) / 4);
 }

 static void validate(long startUs, long durationUs, long fadeInUs, long fadeOutUs) {
  if(startUs < 0 || durationUs <= 0 || startUs > Long.MAX_VALUE - durationUs ||
     fadeInUs < 0 || fadeOutUs < 0 ||
     fadeInUs > durationUs / 4 || fadeOutUs > durationUs / 4)
   throw new IllegalArgumentException("Invalid dip-to-black interval");
 }

 static float gain(long timeUs, long startUs, long durationUs, long fadeInUs, long fadeOutUs) {
  long endUs = startUs + durationUs;
  if(fadeInUs > 0 && timeUs <= startUs) return 0f;
  if(fadeOutUs > 0 && timeUs >= endUs) return 0f;
  if(fadeInUs > 0 && timeUs < startUs + fadeInUs)
   return (float)((double)(timeUs - startUs) / fadeInUs);
  if(fadeOutUs > 0 && timeUs > endUs - fadeOutUs)
   return (float)((double)(endUs - timeUs) / fadeOutUs);
  return 1f;
 }
}

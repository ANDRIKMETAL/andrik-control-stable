package com.andrikmetal.eyelocal;
import android.graphics.Matrix;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.effect.MatrixTransformation;

/** On project clock, after manual framing and before titles. Shared by preview and export. */
@UnstableApi
final class MontagePunchEffect implements MatrixTransformation {
 private final MontagePunch.Plan plan;
 MontagePunchEffect(MontagePunch.Plan plan){this.plan=plan;}
 @Override public Matrix getMatrix(long timeUs){
  float scale=plan.zoom(timeUs/1000d);
  Matrix matrix=new Matrix();matrix.setScale(scale,scale);return matrix;
 }
}

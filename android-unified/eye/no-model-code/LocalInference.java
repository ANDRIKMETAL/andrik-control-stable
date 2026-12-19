package com.andrikmetal.eyelocal;
import android.content.Context;
import android.net.Uri;
final class LocalInference implements AutoCloseable {
 static final boolean INCLUDED=false;
 interface Callback { void onResult(boolean ok,String result); }
 LocalInference(Context c){}
 boolean isReady(){return false;}
 boolean isBusy(){return false;}
 boolean importModel(Uri u,Callback cb){return false;}
 boolean ask(String question, Callback cb){return false;}
 void cancel(){}
 @Override public void close(){}
}

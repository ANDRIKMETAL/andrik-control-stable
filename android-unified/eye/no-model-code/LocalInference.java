package com.andrikmetal.eyelocal;
import android.content.Context;
import android.net.Uri;
final class LocalInference implements AutoCloseable {
 static final boolean INCLUDED=false;
 interface Callback { void onResult(boolean ok,String result); }
 LocalInference(Context c){}
 LocalModels.Profile active(){return LocalModels.Profile.BASE;}
 boolean installed(LocalModels.Profile p){return false;}
 boolean canActivate(LocalModels.Profile p){return false;}
 boolean activate(LocalModels.Profile p){return false;}
 boolean isReady(){return false;}
 boolean isBusy(){return false;}
 long storedBytes(LocalModels.Profile p){return 0;}
 long availableRamBytes(){return -1;}
 long copiedBytes(){return 0;}
 long peakPssKiB(){return -1;}
 long elapsedMs(){return -1;}
 boolean importModel(Uri u,Callback cb){return false;}
 boolean importModel(Uri u,LocalModels.Profile p,Callback cb){return false;}
 boolean remove(LocalModels.Profile p,Callback cb){return false;}
 boolean probe(LocalModels.Profile p,Callback cb){return false;}
 boolean ask(String question, Callback cb){return false;}
 void cancel(){}
 @Override public void close(){}
}

package com.andrikmetal.eyelocal;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.regex.Pattern;

/** Process-private, read-only view of locally rendered photo clips and private MP4 imports. */
public final class StudioPhotoProvider extends ContentProvider {
 private static final String DIRECTORY="studio-photos";
 private static final Pattern NAME=Pattern.compile("[a-f0-9]{32}\\.mp4");
 private static final Pattern AUDIO_NAME=Pattern.compile("[a-f0-9]{32}\\.wav");
 private static String authority(Context context){return context.getPackageName()+".studio-photo";}
 static File root(Context context){return new File(context.getFilesDir(),DIRECTORY);}
 static Uri uri(Context context,String name){
  if(!NAME.matcher(name).matches())throw new IllegalArgumentException("Invalid local photo clip");
  return new Uri.Builder().scheme("content").authority(authority(context)).appendPath("clip").appendPath(name).build();
 }
 static File importRoot(Context context){return new File(context.getFilesDir(),"montage-imports");}
 static Uri importUri(Context context,String name){
  if(!NAME.matcher(name).matches())throw new IllegalArgumentException("Invalid imported clip");
  return new Uri.Builder().scheme("content").authority(authority(context)).appendPath("import").appendPath(name).build();
 }
 static File reverseRoot(Context context){return new File(context.getFilesDir(),"montage-reverse");}
 static Uri reverseUri(Context context,String name){
  if(!NAME.matcher(name).matches())throw new IllegalArgumentException("Invalid reversed clip");
  return new Uri.Builder().scheme("content").authority(authority(context)).appendPath("reverse").appendPath(name).build();
 }
 static File audioRoot(Context context){return new File(context.getFilesDir(),"montage-audio");}
 static Uri audioUri(Context context,String name){
  if(!AUDIO_NAME.matcher(name).matches())throw new IllegalArgumentException("Invalid extracted audio");
  return new Uri.Builder().scheme("content").authority(authority(context)).appendPath("audio").appendPath(name).build();
 }
 static File previewAudioRoot(Context context){return new File(context.getCacheDir(),"montage-preview-pcm");}
 static Uri previewAudioUri(Context context,String name){
  if(!AUDIO_NAME.matcher(name).matches())throw new IllegalArgumentException("Invalid preview audio");
  return new Uri.Builder().scheme("content").authority(authority(context)).appendPath("preview-audio").appendPath(name).build();
 }
 private static boolean audioCategory(String category){return "audio".equals(category)||"preview-audio".equals(category);}
 private static File existing(Context context,Uri uri){
  if(uri==null||!"content".equals(uri.getScheme())||!authority(context).equals(uri.getAuthority())
   ||uri.getEncodedQuery()!=null||uri.getEncodedFragment()!=null)return null;
  var parts=uri.getPathSegments();
  if(parts.size()!=2)return null;
  String category=parts.get(0);
  if(!(audioCategory(category)?AUDIO_NAME:NAME).matcher(parts.get(1)).matches())return null;
  File directory="clip".equals(category)?root(context):"import".equals(category)?importRoot(context):"reverse".equals(category)?reverseRoot(context):"audio".equals(category)?audioRoot(context):"preview-audio".equals(category)?previewAudioRoot(context):null;
  if(directory==null||!("/"+category+"/"+parts.get(1)).equals(uri.getEncodedPath()))return null;
  File file=new File(directory,parts.get(1));
  return file.isFile()&&file.length()>0?file:null;
 }
 static boolean contains(Context context,Uri uri){return existing(context,uri)!=null;}
 // Permanent, user-created extraction only. Preview cache entries are never tracks.
 static boolean isExtraction(Context context,Uri uri){
  if(uri==null||!authority(context).equals(uri.getAuthority()))return false;
  String name=uri.getLastPathSegment();
  return name!=null&&AUDIO_NAME.matcher(name).matches()&&audioUri(context,name).equals(uri);
 }
 static boolean isPreviewAudio(Context context,Uri uri){
  if(uri==null||!authority(context).equals(uri.getAuthority()))return false;
  String name=uri.getLastPathSegment();
  return name!=null&&AUDIO_NAME.matcher(name).matches()&&previewAudioUri(context,name).equals(uri);
 }
 static File detachedAudio(Context context,Uri uri){
  File file=existing(context,uri);return file!=null&&audioCategory(uri.getPathSegments().get(0))?file:null;
 }
 @Override public boolean onCreate(){return true;}
 @Override public String getType(Uri uri){return existing(getContext(),uri)==null?null:audioCategory(uri.getPathSegments().get(0))?"audio/wav":"video/mp4";}
 @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
  File file=existing(getContext(),uri);
  if(!"r".equals(mode)||file==null)throw new FileNotFoundException("No readable local photo clip");
  return ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY);
 }
 @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String sort){
  String[] columns=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
  MatrixCursor reply=new MatrixCursor(columns,1);
  File file=existing(getContext(),uri);
  if(file==null)return reply;
  Object[] row=new Object[columns.length];
  for(int n=0;n<columns.length;n++){
   if(OpenableColumns.SIZE.equals(columns[n]))row[n]=file.length();
   else if(OpenableColumns.DISPLAY_NAME.equals(columns[n]))row[n]=(switch(uri.getPathSegments().get(0)){case "import"->"Импорт · ";case "reverse"->"Реверс · ";case "audio"->"Звук клипа · ";case "preview-audio"->"Предпросмотр · ";default->"Фото · ";})+file.getName().substring(0,8)+(file.getName().endsWith(".wav")?".wav":".mp4");
  }
  reply.addRow(row);return reply;
 }
 @Override public Uri insert(Uri uri,ContentValues values){throw new UnsupportedOperationException("Read-only");}
 @Override public int delete(Uri uri,String where,String[] args){throw new UnsupportedOperationException("Read-only");}
 @Override public int update(Uri uri,ContentValues values,String where,String[] args){throw new UnsupportedOperationException("Read-only");}
}

package android.os;
import java.util.LinkedHashMap;
import java.util.Set;
public final class Bundle {
 private final LinkedHashMap<String,Object> v=new LinkedHashMap<>();
 public Object get(String s){return v.get(s);}
 public Bundle getBundle(String s){return (Bundle)v.get(s);}
 public Set<String> keySet(){return v.keySet();}
 public String getString(String s){return (String)v.get(s);}
 public int getInt(String s){return v.get(s) instanceof Integer n?n:0;}
 public long getLong(String s){return v.get(s) instanceof Long n?n:0L;}
 public void putString(String k,String x){v.put(k,x);}
 public void putInt(String k,int x){v.put(k,x);}
 public void putLong(String k,long x){v.put(k,x);}
 public void putBoolean(String k,boolean x){v.put(k,x);}
 public void putBundle(String k,Bundle x){v.put(k,x);}
}

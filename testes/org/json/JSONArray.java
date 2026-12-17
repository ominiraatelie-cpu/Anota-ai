package org.json;
import java.util.*;
/** Stub minimo de org.json SO para testes na JVM (nao entra no APK). */
public class JSONArray {
  final List<Object> lista=new ArrayList<>();
  public JSONArray put(Object v){ lista.add(v==null?JSONObject.NULL:v); return this; }
  public int length(){ return lista.size(); }
  public Object opt(int i){ return i>=0&&i<lista.size()?lista.get(i):null; }
  public Object remove(int i){ return i>=0&&i<lista.size()?lista.remove(i):null; }
  public String optString(int i){ Object v=i>=0&&i<lista.size()?lista.get(i):null;
    return v==null||v==JSONObject.NULL?"":String.valueOf(v); }
  public JSONObject optJSONObject(int i){ Object v=i<lista.size()?lista.get(i):null;
    return v instanceof JSONObject?(JSONObject)v:null; }
  public String toString(){ StringBuilder sb=new StringBuilder("["); boolean primeiro=true;
    for(Object v:lista){ if(!primeiro)sb.append(","); primeiro=false; sb.append(JSONObject.serializar(v)); }
    return sb.append("]").toString(); }
}

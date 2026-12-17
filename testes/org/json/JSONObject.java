package org.json;
import java.util.*;
/** Stub minimo de org.json SO para testes na JVM (nao entra no APK). */
public class JSONObject {
  public static final Object NULL=new Object(){ public String toString(){return "null";} };
  final LinkedHashMap<String,Object> mapa=new LinkedHashMap<>();
  public JSONObject(){}
  public JSONObject(String s){ Object v=new Parser(s).valor(); if(v instanceof JSONObject) mapa.putAll(((JSONObject)v).mapa); }
  public JSONObject put(String k,Object v){ mapa.put(k,v==null?NULL:v); return this; }
  public JSONObject put(String k,int v){ return put(k,(Object)(long)v); }
  public JSONObject put(String k,long v){ return put(k,(Object)v); }
  public JSONObject put(String k,boolean v){ return put(k,(Object)v); }
  public boolean has(String k){ return mapa.containsKey(k); }
  public Object remove(String k){ return mapa.remove(k); }
  public boolean isNull(String k){ return !mapa.containsKey(k)||mapa.get(k)==NULL; }
  public String optString(String k){ return optString(k,""); }
  public String optString(String k,String padrao){ Object v=mapa.get(k); return v==null||v==NULL?padrao:String.valueOf(v); }
  public int optInt(String k){ return optInt(k,0); }
  public int optInt(String k,int padrao){ Object v=mapa.get(k); return v instanceof Number?((Number)v).intValue():padrao; }
  public long optLong(String k){ return optLong(k,0); }
  public long optLong(String k,long padrao){ Object v=mapa.get(k); return v instanceof Number?((Number)v).longValue():padrao; }
  public boolean optBoolean(String k){ Object v=mapa.get(k); return v instanceof Boolean&&(Boolean)v; }
  public JSONArray optJSONArray(String k){ Object v=mapa.get(k); return v instanceof JSONArray?(JSONArray)v:null; }
  public JSONObject optJSONObject(String k){ Object v=mapa.get(k); return v instanceof JSONObject?(JSONObject)v:null; }
  public Iterator<String> keys(){ return mapa.keySet().iterator(); }
  public Object opt(String k){ return mapa.get(k); }
  public static String quote(String s){ return aspas(s==null?"":s); }
  public String toString(){ StringBuilder sb=new StringBuilder("{"); boolean primeiro=true;
    for(Map.Entry<String,Object> e:mapa.entrySet()){ if(!primeiro)sb.append(","); primeiro=false;
      sb.append(aspas(e.getKey())).append(":").append(serializar(e.getValue())); }
    return sb.append("}").toString(); }
  static String aspas(String s){ return "\""+s.replace("\\","\\\\").replace("\"","\\\"")
      .replace("\n","\\n").replace("\r","\\r").replace("\t","\\t")+"\""; }
  static String serializar(Object v){ if(v==null||v==NULL)return "null";
    if(v instanceof String)return aspas((String)v); return String.valueOf(v); }
  static final class Parser{ final String s; int i; Parser(String s){this.s=s;}
    void espacos(){ while(i<s.length()&&Character.isWhitespace(s.charAt(i)))i++; }
    Object valor(){ espacos(); if(i>=s.length())return NULL; char c=s.charAt(i);
      if(c=='{'){ i++; JSONObject o=new JSONObject(); espacos();
        if(i<s.length()&&s.charAt(i)=='}'){i++;return o;}
        while(true){ String k=(String)valor(); espacos(); i++; o.put(k,valor()); espacos();
          if(s.charAt(i)=='}'){i++;break;} i++; } return o; }
      if(c=='['){ i++; JSONArray a=new JSONArray(); espacos();
        if(i<s.length()&&s.charAt(i)==']'){i++;return a;}
        while(true){ a.put(valor()); espacos(); if(s.charAt(i)==']'){i++;break;} i++; } return a; }
      if(c=='"'){ i++; StringBuilder sb=new StringBuilder();
        while(i<s.length()&&s.charAt(i)!='"'){ char ch=s.charAt(i++);
          if(ch=='\\'){ char e=s.charAt(i++);
            sb.append(e=='n'?'\n':e=='t'?'\t':e=='r'?'\r':e=='u'?(char)Integer.parseInt(s.substring(i,i+=4),16):e); }
          else sb.append(ch); }
        i++; return sb.toString(); }
      int ini=i; while(i<s.length()&&",}] \t\n\r".indexOf(s.charAt(i))<0)i++;
      String t=s.substring(ini,i);
      if(t.equals("true"))return Boolean.TRUE; if(t.equals("false"))return Boolean.FALSE;
      if(t.equals("null"))return NULL;
      try{ return Long.parseLong(t); }catch(Exception e){ return Double.parseDouble(t); } } }
}

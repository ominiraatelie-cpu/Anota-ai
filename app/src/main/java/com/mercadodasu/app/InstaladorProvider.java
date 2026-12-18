package com.mercadodasu.app;
import android.content.ContentProvider; import android.content.ContentValues;
import android.database.Cursor; import android.net.Uri; import android.os.ParcelFileDescriptor;
import java.io.File; import java.io.FileNotFoundException;
// Serve o APK baixado (cache/atualizacao.apk) para o instalador do Android
// e recebe a foto do cupom inteiro (cache/foto-cupom.jpg) da camera, como
// alternativa quando a consulta a SEFAZ falha (a Muse le a foto).
public class InstaladorProvider extends ContentProvider {
  public boolean onCreate(){ return true; }
  public ParcelFileDescriptor openFile(Uri uri,String modo) throws FileNotFoundException{
    String nome=uri.getLastPathSegment();
    // so nome simples dentro do cache (sem "/", "..", nada fora dele)
    if(nome==null||!nome.matches("[A-Za-z0-9._-]{1,80}")||nome.contains(".."))
      throw new FileNotFoundException("nome invalido");
    File f=new File(getContext().getCacheDir(),nome);
    if(modo!=null&&modo.contains("w"))
      return ParcelFileDescriptor.open(f,
        ParcelFileDescriptor.MODE_WRITE_ONLY
        |ParcelFileDescriptor.MODE_CREATE
        |ParcelFileDescriptor.MODE_TRUNCATE);
    return ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);
  }
  public String getType(Uri uri){ String n=uri.getLastPathSegment();
    if(n!=null&&n.endsWith(".csv"))return "text/csv";
    if(n!=null&&n.endsWith(".json"))return "application/json";
    if(n!=null&&(n.endsWith(".jpg")||n.endsWith(".jpeg")))return "image/jpeg";
    return "application/vnd.android.package-archive"; }
  public Cursor query(Uri u,String[] p,String s,String[] a,String o){ return null; }
  public Uri insert(Uri u,ContentValues v){ return null; }
  public int delete(Uri u,String s,String[] a){ return 0; }
  public int update(Uri u,ContentValues v,String s,String[] a){ return 0; }
}

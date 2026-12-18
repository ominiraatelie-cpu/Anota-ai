package com.mercadodasu.app;
import android.content.Context; import android.graphics.*;
import com.googlecode.tesseract.android.TessBaseAPI;
import java.io.*;

/** OCR da chave impressa no cupom (Tesseract embarcado, offline).
    So roda quando ela pede (fotografar a chave / foto da galeria sem
    QR); qualquer falha volta "" e o caminho QR/digitar continua.
    A chave nao e guardada em lugar nenhum. */
final class OcrChave{
  private OcrChave(){}

  private static TessBaseAPI abrir(Context ctx){
    try{
      File base=new File(ctx.getFilesDir(),"ocr");
      File tessdata=new File(base,"tessdata");
      if(!tessdata.exists())tessdata.mkdirs();
      File dados=new File(tessdata,"eng.traineddata");
      if(!dados.exists()||dados.length()<1000000){
        try(InputStream in=ctx.getAssets().open("tessdata/eng.traineddata");
            OutputStream out=new FileOutputStream(dados)){
          byte[] buf=new byte[65536]; int n;
          while((n=in.read(buf))>0)out.write(buf,0,n);
        }
      }
      TessBaseAPI api=new TessBaseAPI();
      return api.init(base.getAbsolutePath(),"eng")?api:null;
    }catch(Throwable e){ return null; }
  }
  /** Texto inteiro da foto do cupom, pra ler as linhas "Desconto no
      item N - valor" no aparelho (sem mandar pra Muse ler na mao).
      Falha volta "" e a reserva (enviar as fotos) continua. */
  static String lerTextoCupom(Context ctx,Bitmap foto){
    if(foto==null)return "";
    TessBaseAPI api=null;
    try{
      api=abrir(ctx); if(api==null)return "";
      api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO);
      api.setImage(preparar(foto));
      String texto=api.getUTF8Text();
      return texto==null?"":texto;
    }catch(Throwable e){ return ""; }
     finally{ try{ if(api!=null)api.recycle(); }catch(Throwable e){} }
  }
  /** OCR so da etiqueta: AUTO pra leitura normal e SPARSE pra
      etiqueta de atacadista em colunas (atacado/clube/varejo),
      onde o AUTO as vezes devolve so uma coluna. Nao mexe no
      OCR do cupom/chave. */
  static String lerTextoEtiqueta(Context ctx,Bitmap foto,
      boolean esparso){
    TessBaseAPI api=abrirEtiqueta(ctx);
    try{ return lerEtiqueta(api,foto,esparso); }
    finally{ fecharEtiqueta(api); } }
  /** Sessao de OCR da etiqueta: abrir/init do Tesseract a cada
      passada pesava (video Su v2.28: 33s ate a conferencia).
      Uma sessao pras passadas da mesma etiqueta. */
  static TessBaseAPI abrirEtiqueta(Context ctx){ return abrir(ctx); }
  static String lerEtiqueta(TessBaseAPI api,Bitmap foto,
      boolean esparso){
    if(api==null||foto==null)return "";
    try{
      api.setPageSegMode(esparso
        ?TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT
        :TessBaseAPI.PageSegMode.PSM_AUTO);
      api.setImage(prepararEtiqueta(foto));
      String texto=api.getUTF8Text();
      return texto==null?"":texto;
    }catch(Throwable e){ return ""; } }
  static void fecharEtiqueta(TessBaseAPI api){
    try{ if(api!=null)api.recycle(); }catch(Throwable e){} }
  /** Etiqueta nao precisa de 1600 de largura: teto 1280 e
      coluna pequena sobe so ate 800 — OCR bem mais rapido no
      G52 sem perder os precos grandes da etiqueta. */
  static Bitmap prepararEtiqueta(Bitmap foto){
    int w=foto.getWidth(),h=foto.getHeight();
    double escala=w>1280?1280.0/w:(w<800?800.0/w:1.0);
    Bitmap b=escala==1.0?foto:Bitmap.createScaledBitmap(foto,
      Math.max(1,(int)(w*escala)),Math.max(1,(int)(h*escala)),true);
    Bitmap cinza=Bitmap.createBitmap(b.getWidth(),b.getHeight(),
      Bitmap.Config.ARGB_8888);
    Canvas cv=new Canvas(cinza);
    ColorMatrix cm=new ColorMatrix();
    cm.setSaturation(0);
    Paint p=new Paint();
    p.setColorFilter(new ColorMatrixColorFilter(cm));
    cv.drawBitmap(b,0,0,p);
    return cinza; }
  static String lerChave(Context ctx,Bitmap foto){
    if(foto==null)return "";
    TessBaseAPI api=null;
    try{
      api=abrir(ctx); if(api==null)return "";
      api.setVariable(TessBaseAPI.VAR_CHAR_WHITELIST,"0123456789 ");
      // duas passadas: pagina inteira e metade de baixo (a chave
      // fica perto do QR, no fim do cupom)
      String[] textos=new String[2];
      api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO);
      api.setImage(preparar(foto));
      textos[0]=api.getUTF8Text();
      String chave=Logica.extrairChaveOcr(textos[0]);
      if(chave.length()==44)return chave;
      Bitmap metade=Bitmap.createBitmap(foto,0,foto.getHeight()/3,
        foto.getWidth(),foto.getHeight()-foto.getHeight()/3);
      api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK);
      api.setImage(preparar(metade));
      textos[1]=api.getUTF8Text();
      return Logica.extrairChaveOcr(textos[1]);
    }catch(Throwable e){ return ""; }
     finally{ try{ if(api!=null)api.recycle(); }catch(Throwable e){} }
  }
  /** Cinza + contraste + tamanho bom pro OCR (largura ~1600). */
  static Bitmap preparar(Bitmap foto){
    int w=foto.getWidth(),h=foto.getHeight();
    double escala=w<1600?1600.0/w:(w>2400?2400.0/w:1.0);
    Bitmap b=escala==1.0?foto:Bitmap.createScaledBitmap(foto,
      Math.max(1,(int)(w*escala)),Math.max(1,(int)(h*escala)),true);
    Bitmap cinza=Bitmap.createBitmap(b.getWidth(),b.getHeight(),
      Bitmap.Config.ARGB_8888);
    Canvas cv=new Canvas(cinza);
    ColorMatrix cm=new ColorMatrix();
    cm.setSaturation(0);
    Paint p=new Paint();
    p.setColorFilter(new ColorMatrixColorFilter(cm));
    cv.drawBitmap(b,0,0,p);
    return cinza;
  }
}

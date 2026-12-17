package com.mercadodasu.app;
import android.app.Activity; import android.content.Intent; import android.graphics.*;
import android.hardware.camera2.*; import android.hardware.camera2.params.MeteringRectangle; import android.media.Image; import android.media.ImageReader;
import android.os.*; import android.util.Size; import android.view.*;
import android.widget.*;
import com.google.zxing.*; import com.google.zxing.common.HybridBinarizer;
import java.nio.ByteBuffer; import java.util.*;

/** Leitor do cupom pela camera (Camera2 + ZXing + OCR), dentro do app.
    Le o QR Code OU o codigo de barras da chave OU, pelo botao
    "Fotografar a chave", os 44 digitos impressos (OCR). QR manda:
    ele e tentado em todo quadro; a chave so entra se o QR nao ler. */
public class QrActivity extends Activity {
  TextureView preview; CameraDevice camera; CameraCaptureSession sessao;
  ImageReader leitor; HandlerThread fio; Handler handlerFio;
  volatile boolean achou=false; long ultimaTentativa=0; int tentativa=0;
  CaptureRequest.Builder pedidoAtual; Surface superficiePreview;
  Rect sensor; float zoom=1f; boolean lanterna=false; TextView dica;
  volatile byte[] ultimoQuadro=null; volatile int quadW=0,quadH=0,quadStride=0;
  boolean lendoOcr=false;
  // modo "cupom": fotografar o cupom INTEIRO numa foto so, com zoom
  // (Su: "poe zoom pra nao precisar enviar varias fotos")
  boolean modoCupom=false;
  // modo "produto": codigo de barras do produto (EAN), pra descricao
  boolean modoProduto=false;

  @Override protected void onCreate(Bundle b){ super.onCreate(b);
    modoCupom="cupom".equals(getIntent().getStringExtra("modo"));
    modoProduto="produto".equals(getIntent().getStringExtra("modo"));
    LinearLayout raiz=new LinearLayout(this); raiz.setOrientation(LinearLayout.VERTICAL);
    raiz.setBackgroundColor(0xFF0C3542);
    // cabecalho enxuto numa linha so: titulo + digitar chave + fechar
    // (Su: "esse modal do qr code ta ocupando espaço demais")
    LinearLayout cab=new LinearLayout(this);
    cab.setOrientation(LinearLayout.HORIZONTAL);
    cab.setGravity(Gravity.CENTER_VERTICAL);
    cab.setPadding(dp(14),dp(8),dp(6),0);
    TextView titulo=new TextView(this);
    titulo.setText(modoCupom?"📸 Cupom inteiro":modoProduto?"📷 Código do produto":"📷 Ler o cupom");
    titulo.setTextColor(Color.WHITE); titulo.setTextSize(17);
    titulo.setTypeface(Typeface.DEFAULT_BOLD);
    cab.addView(titulo,new LinearLayout.LayoutParams(0,
      ViewGroup.LayoutParams.WRAP_CONTENT,1));
    if(!modoCupom&&!modoProduto){
      Button bDigitar=botaoCamera("⌨");
      bDigitar.setContentDescription("Digitar a chave");
      bDigitar.setOnClickListener(v->{ Intent i=new Intent();
        i.putExtra("digitarChave",true); setResult(RESULT_OK,i); finish(); });
      cab.addView(bDigitar,new LinearLayout.LayoutParams(dp(48),dp(44)));
    }
    Button bFechar=botaoCamera("✕");
    bFechar.setContentDescription("Fechar");
    bFechar.setOnClickListener(v->{ setResult(RESULT_CANCELED); finish(); });
    cab.addView(bFechar,new LinearLayout.LayoutParams(dp(48),dp(44)));
    raiz.addView(cab);
    dica=new TextView(this);
    dica.setText(modoCupom
      ?"Enquadra o cupom todo · pinça pra zoom"
      :modoProduto?"Aponta pro código de barras · toque pra focar"
      :"Aponta pro QR Code · toque pra focar");
    dica.setTextColor(0xFFBFE3F2); dica.setTextSize(13);
    dica.setSingleLine(true);
    dica.setEllipsize(android.text.TextUtils.TruncateAt.END);
    dica.setPadding(dp(14),0,dp(14),dp(6)); raiz.addView(dica);
    preview=new TextureView(this);
    if(modoCupom){
      // enquadramento guiado: moldura estreita e alta, formato cupom
      FrameLayout moldura=new FrameLayout(this);
      moldura.addView(preview,new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT));
      View borda=new View(this);
      android.graphics.drawable.GradientDrawable gd=
        new android.graphics.drawable.GradientDrawable();
      gd.setColor(Color.TRANSPARENT);
      gd.setStroke(6,0xFF7FC4E8); gd.setCornerRadius(24);
      borda.setBackground(gd);
      FrameLayout.LayoutParams lpBorda=new FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT);
      lpBorda.setMargins(70,24,70,24);
      moldura.addView(borda,lpBorda);
      raiz.addView(moldura,new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,0,1));
    } else {
      raiz.addView(preview,new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,0,1));
    }
    // UMA fileira compacta de botoes: galeria | chave | lanterna | zoom
    // (cupom: lanterna | zoom | ler descontos)
    LinearLayout linha=new LinearLayout(this);
    linha.setOrientation(LinearLayout.HORIZONTAL);
    linha.setPadding(dp(8),dp(8),dp(8),dp(10));
    Button bLuz=botaoCamera("🔦 Luz");
    bLuz.setOnClickListener(v->{ lanterna=!lanterna;
      bLuz.setText(lanterna?"🔦 Acesa":"🔦 Luz"); aplicarPedido(); });
    Button bMenos=botaoCamera("−");
    bMenos.setContentDescription("Menos zoom");
    bMenos.setOnClickListener(v->{ zoom=Math.max(1f,zoom/1.4f); aplicarPedido(); });
    Button bMais=botaoCamera("+");
    bMais.setContentDescription("Mais zoom");
    bMais.setOnClickListener(v->{ zoom=Math.min(4f,zoom*1.4f); aplicarPedido(); });
    if(modoProduto){
      Button bDigitarCod=botaoCamera("⌨ Digitar código");
      bDigitarCod.setOnClickListener(v->{ Intent i=new Intent();
        i.putExtra("digitarCodigo",true); setResult(RESULT_OK,i); finish(); });
      linha.addView(bLuz,peso()); linha.addView(espaco());
      linha.addView(bMenos,pesoCurto()); linha.addView(espaco());
      linha.addView(bMais,pesoCurto()); linha.addView(espaco());
      linha.addView(bDigitarCod,new LinearLayout.LayoutParams(0,dp(52),2));
    } else if(modoCupom){
      Button bOcr=botaoCamera("📸 Ler descontos");
      bOcr.setOnClickListener(v->fotografarCupom());
      linha.addView(bLuz,peso()); linha.addView(espaco());
      linha.addView(bMenos,pesoCurto()); linha.addView(espaco());
      linha.addView(bMais,pesoCurto()); linha.addView(espaco());
      linha.addView(bOcr,new LinearLayout.LayoutParams(0,dp(52),2));
    } else {
      Button bGaleria=botaoCamera("🖼 Galeria");
      bGaleria.setOnClickListener(v->{ Intent i=new Intent();
        i.putExtra("galeria",true); setResult(RESULT_OK,i); finish(); });
      Button bChave=botaoCamera("🔢 Chave");
      bChave.setContentDescription("Fotografar a chave impressa");
      bChave.setOnClickListener(v->fotografarChaveOcr());
      linha.addView(bGaleria,peso()); linha.addView(espaco());
      linha.addView(bChave,peso()); linha.addView(espaco());
      linha.addView(bLuz,peso()); linha.addView(espaco());
      linha.addView(bMenos,pesoCurto()); linha.addView(espaco());
      linha.addView(bMais,pesoCurto());
    }
    raiz.addView(linha);
    setContentView(raiz);
    // toque pra focar + pinca pra zoom
    final ScaleGestureDetector pinca=new ScaleGestureDetector(this,
      new ScaleGestureDetector.SimpleOnScaleGestureListener(){
        public boolean onScale(ScaleGestureDetector d){
          zoom=Math.max(1f,Math.min(4f,zoom*d.getScaleFactor()));
          aplicarPedido(); return true; } });
    preview.setOnTouchListener((v,ev)->{
      pinca.onTouchEvent(ev);
      if(ev.getAction()==MotionEvent.ACTION_UP&&ev.getPointerCount()==1)
        focarEm(ev.getX()/Math.max(1,v.getWidth()),
          ev.getY()/Math.max(1,v.getHeight()));
      return true; });
    preview.setSurfaceTextureListener(new TextureView.SurfaceTextureListener(){
      public void onSurfaceTextureAvailable(SurfaceTexture s,int w,int h){ abrirCamera(); }
      public void onSurfaceTextureSizeChanged(SurfaceTexture s,int w,int h){}
      public boolean onSurfaceTextureDestroyed(SurfaceTexture s){ fecharCamera(); return true; }
      public void onSurfaceTextureUpdated(SurfaceTexture s){}
    });
  }
  int dp(int v){ return Math.round(v*
    getResources().getDisplayMetrics().density); }
  Button botaoCamera(String rotulo){
    Button b=new Button(this); b.setText(rotulo); b.setTextSize(14);
    b.setAllCaps(false); b.setPadding(dp(2),0,dp(2),0);
    b.setMinWidth(0); b.setMinimumWidth(0); return b; }
  LinearLayout.LayoutParams peso(){ return new LinearLayout.LayoutParams(
    0,dp(52),1); }
  LinearLayout.LayoutParams pesoCurto(){ return new LinearLayout.LayoutParams(
    0,dp(52),0.55f); }
  Space espaco(){ Space s=new Space(this);
    s.setLayoutParams(new LinearLayout.LayoutParams(dp(6),1)); return s; }
  @Override protected void onPause(){ fecharCamera(); super.onPause(); }
  @Override protected void onResume(){ super.onResume();
    if(preview!=null&&preview.isAvailable()&&camera==null) abrirCamera(); }

  void abrirCamera(){
    try{
      CameraManager cm=(CameraManager)getSystemService(CAMERA_SERVICE);
      String idEscolhida=null; Size tamanho=new Size(1280,720);
      for(String id:cm.getCameraIdList()){
        CameraCharacteristics cc=cm.getCameraCharacteristics(id);
        Integer lente=cc.get(CameraCharacteristics.LENS_FACING);
        if(lente!=null&&lente==CameraCharacteristics.LENS_FACING_BACK){
          idEscolhida=id;
          sensor=cc.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE);
          android.hardware.camera2.params.StreamConfigurationMap mapa=
            cc.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
          if(mapa!=null){ Size[] tamanhos=mapa.getOutputSizes(ImageFormat.YUV_420_888);
            if(tamanhos!=null) for(Size t:tamanhos)
              // resolucao maior = QR pequeno legivel de mais longe
              if(t.getWidth()<=1920&&t.getWidth()>=tamanho.getWidth()) tamanho=t; }
          break;
        }
      }
      if(idEscolhida==null){ erro("Este celular não tem câmera traseira disponível."); return; }
      fio=new HandlerThread("qr-camera"); fio.start(); handlerFio=new Handler(fio.getLooper());
      leitor=ImageReader.newInstance(tamanho.getWidth(),tamanho.getHeight(),
        ImageFormat.YUV_420_888,3);
      leitor.setOnImageAvailableListener(r->tentarDecodificar(r),handlerFio);
      final Size tam=tamanho;
      cm.openCamera(idEscolhida,new CameraDevice.StateCallback(){
        public void onOpened(CameraDevice cam){ camera=cam; iniciarPreview(tam); }
        public void onDisconnected(CameraDevice cam){ cam.close(); }
        public void onError(CameraDevice cam,int erro){ cam.close();
          runOnUiThread(()->erro("A câmera não abriu. Tenta pela foto do cupom ou digitando a chave.")); }
      },handlerFio);
    }catch(SecurityException e){ erro("Sem permissão de câmera. Dá pra usar a foto do cupom ou digitar a chave."); }
     catch(Exception e){ erro("A câmera não abriu. Tenta pela foto do cupom ou digitando a chave."); }
  }
  void iniciarPreview(Size tam){
    try{
      SurfaceTexture st=preview.getSurfaceTexture();
      st.setDefaultBufferSize(tam.getWidth(),tam.getHeight());
      superficiePreview=new Surface(st);
      List<Surface> superficies=Arrays.asList(superficiePreview,leitor.getSurface());
      camera.createCaptureSession(superficies,new CameraCaptureSession.StateCallback(){
        public void onConfigured(CameraCaptureSession s){ sessao=s; aplicarPedido(); }
        public void onConfigureFailed(CameraCaptureSession s){
          runOnUiThread(()->erro("A câmera não configurou. Tenta pela foto do cupom.")); }
      },handlerFio);
    }catch(Exception e){ erro("A câmera não abriu. Tenta pela foto do cupom ou digitando a chave."); }
  }
  /** (Re)aplica preview com zoom/lanterna atuais. */
  void aplicarPedido(){
    if(camera==null||sessao==null||superficiePreview==null)return;
    try{
      pedidoAtual=camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
      pedidoAtual.addTarget(superficiePreview);
      pedidoAtual.addTarget(leitor.getSurface());
      pedidoAtual.set(CaptureRequest.CONTROL_AF_MODE,
        CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
      if(sensor!=null&&zoom>1f){
        int w=(int)(sensor.width()/zoom),h=(int)(sensor.height()/zoom);
        int x=sensor.left+(sensor.width()-w)/2;
        int y=sensor.top+(sensor.height()-h)/2;
        pedidoAtual.set(CaptureRequest.SCALER_CROP_REGION,
          new Rect(x,y,x+w,y+h)); }
      pedidoAtual.set(CaptureRequest.FLASH_MODE,lanterna
        ?CaptureRequest.FLASH_MODE_TORCH:CaptureRequest.FLASH_MODE_OFF);
      sessao.setRepeatingRequest(pedidoAtual.build(),null,handlerFio);
    }catch(Exception e){}
  }
  void focarEm(float fx,float fy){
    if(camera==null||sessao==null||sensor==null)return;
    try{
      int cx=sensor.left+(int)(sensor.width()*fx);
      int cy=sensor.top+(int)(sensor.height()*fy);
      int lado=Math.max(80,sensor.width()/8);
      Rect area=new Rect(Math.max(sensor.left,cx-lado/2),
        Math.max(sensor.top,cy-lado/2),
        Math.min(sensor.right,cx+lado/2),
        Math.min(sensor.bottom,cy+lado/2));
      CaptureRequest.Builder p=camera.createCaptureRequest(
        CameraDevice.TEMPLATE_PREVIEW);
      p.addTarget(superficiePreview); p.addTarget(leitor.getSurface());
      p.set(CaptureRequest.CONTROL_AF_MODE,
        CaptureRequest.CONTROL_AF_MODE_AUTO);
      p.set(CaptureRequest.CONTROL_AF_REGIONS,
        new MeteringRectangle[]{new MeteringRectangle(area,1000)});
      p.set(CaptureRequest.CONTROL_AE_REGIONS,
        new MeteringRectangle[]{new MeteringRectangle(area,1000)});
      p.set(CaptureRequest.CONTROL_AF_TRIGGER,
        CaptureRequest.CONTROL_AF_TRIGGER_START);
      if(sensor!=null&&zoom>1f){
        int w=(int)(sensor.width()/zoom),h=(int)(sensor.height()/zoom);
        int x=sensor.left+(sensor.width()-w)/2;
        int y=sensor.top+(sensor.height()-h)/2;
        p.set(CaptureRequest.SCALER_CROP_REGION,new Rect(x,y,x+w,y+h)); }
      p.set(CaptureRequest.FLASH_MODE,lanterna
        ?CaptureRequest.FLASH_MODE_TORCH:CaptureRequest.FLASH_MODE_OFF);
      sessao.capture(p.build(),new CameraCaptureSession.CaptureCallback(){
        public void onCaptureCompleted(CameraCaptureSession s,
            CaptureRequest r,TotalCaptureResult res){ aplicarPedido(); }
      },handlerFio);
      dica.setText("Focando aí… mantém o cupom paradinho");
    }catch(Exception e){}
  }
  void tentarDecodificar(ImageReader r){
    Image img=null;
    try{
      img=r.acquireLatestImage();
      if(img==null||achou) return;
      long agora=System.currentTimeMillis();
      if(agora-ultimaTentativa<(modoProduto?110:180)) return;
      ultimaTentativa=agora; tentativa++;
      Image.Plane plano=img.getPlanes()[0];
      ByteBuffer buf=plano.getBuffer();
      byte[] dados=new byte[buf.remaining()]; buf.get(dados);
      int largura=img.getWidth(), altura=img.getHeight();
      int stride=plano.getRowStride();
      ultimoQuadro=dados; quadW=largura; quadH=altura; quadStride=stride;
      if(modoCupom)return; // fotografando cupom: QR nao interrompe
      // alterna estrategias: quadro inteiro, centro ampliado,
      // invertido (reflexo) — QR primeiro, codigo de barras depois
      String conteudo=null;
      if(modoProduto){
        // EAN e 1D: o sensor entrega o quadro deitado e, com o celular
        // em pe, as barrinhas ficam deitadas no buffer — o ZXing le
        // linha a linha e NAO achava (Su teve que digitar o molho).
        // Tenta girado 90 (o certo em pe), normal, centro girado e
        // invertido, tudo no mesmo quadro.
        conteudo=decodificar(fonteGirada(dados,largura,altura,stride,1));
        if(conteudo==null)conteudo=decodificar(new PlanarYUVLuminanceSource(
          dados,stride,altura,0,0,largura,altura,false));
        if(conteudo==null)conteudo=decodificar(
          fonteGirada(dados,largura,altura,stride,0.62));
        if(conteudo==null)conteudo=decodificar(
          fonteGirada(dados,largura,altura,stride,1).invert());
      }
      int modo=tentativa%3;
      if(modoProduto){ /* ja tentou acima */ }
      else if(modo==0)conteudo=decodificar(new PlanarYUVLuminanceSource(
        dados,stride,altura,0,0,largura,altura,false));
      else if(modo==1){ int cw=largura*3/5,ch=altura*3/5;
        conteudo=decodificar(new PlanarYUVLuminanceSource(
          dados,stride,altura,(largura-cw)/2,(altura-ch)/2,cw,ch,false)); }
      else if(!modoProduto)conteudo=decodificar(new PlanarYUVLuminanceSource(
        dados,stride,altura,0,0,largura,altura,false).invert());
      if(modoProduto&&conteudo!=null&&Logica.eanValido(conteudo)){
        achou=true;
        final String achado=Logica.soDigitos(conteudo);
        runOnUiThread(()->{ Intent i=new Intent();
          i.putExtra("codigoBarras",achado);
          setResult(RESULT_OK,i); finish(); });
      } else if(conteudo!=null&&Logica.extrairChave(conteudo).length()==44
          &&Logica.chaveValida(Logica.extrairChave(conteudo))){
        achou=true;
        final String achado=conteudo;
        runOnUiThread(()->{ Intent i=new Intent(); i.putExtra("conteudo",achado);
          setResult(RESULT_OK,i); finish(); });
      }
    }catch(Exception e){ /* quadro sem leitura: continua tentando */ }
     finally{ if(img!=null) img.close(); }
  }
  /** Quadro Y girado 90 graus (fator<1 = so o centro), p/ EAN 1D. */
  LuminanceSource fonteGirada(byte[] dados,int largura,int altura,
      int stride,double fator){
    int cw=(int)(largura*fator),ch=(int)(altura*fator);
    int x0=(largura-cw)/2,y0=(altura-ch)/2;
    byte[] girado=new byte[cw*ch];
    for(int y=0;y<ch;y++)for(int x=0;x<cw;x++)
      girado[x*ch+(ch-1-y)]=dados[(y0+y)*stride+(x0+x)];
    return new PlanarYUVLuminanceSource(girado,ch,cw,0,0,ch,cw,false); }
  String decodificar(LuminanceSource fonte){
    Map<DecodeHintType,Object> dicas=new EnumMap<>(DecodeHintType.class);
    dicas.put(DecodeHintType.TRY_HARDER,Boolean.TRUE);
    // QR do cupom OU CODE_128 da chave; no modo produto, EAN/UPC
    dicas.put(DecodeHintType.POSSIBLE_FORMATS,modoProduto
      ?Arrays.asList(BarcodeFormat.EAN_13,BarcodeFormat.EAN_8,
        BarcodeFormat.UPC_A,BarcodeFormat.UPC_E)
      :Arrays.asList(BarcodeFormat.QR_CODE,BarcodeFormat.CODE_128));
    try{ return new MultiFormatReader()
      .decode(new BinaryBitmap(new HybridBinarizer(fonte)),dicas).getText(); }
    catch(Exception e){ return null; }
  }
  Bitmap bitmapQuadro(byte[] dados,int w,int h,int stride){
    Bitmap bmp=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
    int[] px=new int[w*h];
    for(int y=0;y<h;y++)for(int x=0;x<w;x++){
      int v=dados[y*stride+x]&0xFF;
      px[y*w+x]=0xFF000000|(v<<16)|(v<<8)|v; }
    bmp.setPixels(px,0,w,0,0,w,h);
    Matrix m=new Matrix(); m.postRotate(90);
    return Bitmap.createBitmap(bmp,0,0,w,h,m,true);
  }
  /** Foto unica do cupom inteiro (alta resolucao do quadro, zoom ja
      aplicado no recorte): OCR le "Desconto no item N" aqui mesmo e
      devolve so os descontos. A foto vai comprimida pro cache apenas
      como reserva (enviar pra Muse se o OCR nao achar nada) e e
      apagada depois de lida/enviada — celular dela cheio, nada de
      guardar foto a toa. */
  void fotografarCupom(){
    if(lendoOcr||achou)return;
    final byte[] dados=ultimoQuadro;
    if(dados==null){ Toast.makeText(this,
      "Espera a câmera abrir e enquadra o cupom inteiro.",
      Toast.LENGTH_LONG).show(); return; }
    lendoOcr=true;
    dica.setText("Lendo os descontos do cupom… segura paradinho");
    final int w=quadW,h=quadH,stride=quadStride;
    new Thread(()->{
      List<long[]> achados=new ArrayList<>();
      try{
        Bitmap girado=bitmapQuadro(dados,w,h,stride);
        // reserva comprimida: maior lado 1800, JPEG 72
        Bitmap reduzida=girado;
        int maior=Math.max(girado.getWidth(),girado.getHeight());
        if(maior>1800){ double f=1800.0/maior;
          reduzida=Bitmap.createScaledBitmap(girado,
            Math.max(1,(int)(girado.getWidth()*f)),
            Math.max(1,(int)(girado.getHeight()*f)),true); }
        try(java.io.OutputStream out=new java.io.FileOutputStream(
            new java.io.File(getCacheDir(),"foto-cupom.jpg"))){
          reduzida.compress(Bitmap.CompressFormat.JPEG,72,out);
        }catch(Exception e){}
        String texto=OcrChave.lerTextoCupom(this,girado);
        achados=Logica.extrairDescontosCupomOcr(texto);
        if(achados.isEmpty()){
          // segunda passada na foto reduzida/comprimida
          texto=OcrChave.lerTextoCupom(this,reduzida);
          achados=Logica.extrairDescontosCupomOcr(texto);
        }
      }catch(Throwable e){}
      final List<long[]> finais=achados;
      runOnUiThread(()->{
        lendoOcr=false; achou=true;
        long[] nums=new long[finais.size()];
        long[] vals=new long[finais.size()];
        for(int k=0;k<finais.size();k++){
          nums[k]=finais.get(k)[0]; vals[k]=finais.get(k)[1]; }
        Intent i=new Intent();
        i.putExtra("descontosNum",nums);
        i.putExtra("descontosVal",vals);
        setResult(RESULT_OK,i); finish();
      });
    }).start();
  }
  /** Botao OCR: usa o quadro atual, le os 44 digitos impressos e
      devolve a chave pra ela conferir (MainActivity confirma). */
  void fotografarChaveOcr(){
    if(lendoOcr||achou)return;
    final byte[] dados=ultimoQuadro;
    if(dados==null){ Toast.makeText(this,
      "Espera a câmera abrir e enquadra a chave impressa.",
      Toast.LENGTH_LONG).show(); return; }
    lendoOcr=true;
    dica.setText("Lendo os dígitos da chave… segura paradinho");
    final int w=quadW,h=quadH,stride=quadStride;
    new Thread(()->{
      String chave="";
      try{
        // quadro YUV (plano Y) -> bitmap cinza, girado p/ retrato
        Bitmap bmp=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        int[] px=new int[w*h];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
          int v=dados[y*stride+x]&0xFF;
          px[y*w+x]=0xFF000000|(v<<16)|(v<<8)|v; }
        bmp.setPixels(px,0,w,0,0,w,h);
        Matrix m=new Matrix(); m.postRotate(90);
        Bitmap girado=Bitmap.createBitmap(bmp,0,0,w,h,m,true);
        chave=OcrChave.lerChave(this,girado);
        if(chave.length()!=44)chave=OcrChave.lerChave(this,bmp);
      }catch(Throwable e){}
      final String achada=chave;
      runOnUiThread(()->{
        lendoOcr=false;
        if(achada.length()==44&&!achou){ achou=true;
          Intent i=new Intent(); i.putExtra("conteudo",achada);
          i.putExtra("viaOcr",true);
          setResult(RESULT_OK,i); finish(); }
        else{ dica.setText("Não consegui ler os dígitos — aproxima, "
          +"foca tocando na tela e tenta de novo, ou aponta pro QR.");
          Toast.makeText(this,"Não li a chave nessa foto. "
            +"Tenta mais de perto, sem reflexo.",
            Toast.LENGTH_LONG).show(); } });
    }).start();
  }
  void fecharCamera(){
    try{ if(sessao!=null)sessao.close(); }catch(Exception e){}
    try{ if(camera!=null)camera.close(); }catch(Exception e){}
    try{ if(leitor!=null)leitor.close(); }catch(Exception e){}
    sessao=null; camera=null; leitor=null;
    if(fio!=null){ fio.quitSafely(); fio=null; }
  }
  void erro(String msg){
    Toast.makeText(this,msg,Toast.LENGTH_LONG).show();
    setResult(RESULT_CANCELED); finish();
  }
}

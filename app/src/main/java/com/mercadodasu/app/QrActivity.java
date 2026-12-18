package com.mercadodasu.app;
import android.app.Activity; import android.content.Intent; import android.graphics.*;
import android.hardware.camera2.*; import android.hardware.camera2.params.MeteringRectangle; import android.media.Image; import android.media.ImageReader;
import android.os.*; import android.util.Size; import android.view.*;
import android.widget.*;
import com.google.zxing.*; import com.google.zxing.common.GlobalHistogramBinarizer;
import com.google.zxing.common.HybridBinarizer;
import java.nio.ByteBuffer; import java.util.*; import java.util.concurrent.*;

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
  boolean lendoOcr=false; View bordaMoldura=null;
  // QR rapido: 2 fios enxutos decodificando em paralelo (quadro
  // inteiro rapido + centro/barras de vez em quando), sem travar
  // a camera; teto de 2 tarefas, quadro velho e descartado.
  ExecutorService fiosQr=null; Semaphore vagasQr=new Semaphore(2);
  long inicioLeituraQr=0; int ultimoFeedbackQr=-1;
  // mao balancando (Su 18/12/2026): melhor nitidez recente do
  // centro e o quadro menos borrado segurado enquanto espera um
  // nitido (teto ~350ms, depois decodifica o melhor que tiver)
  double melhorNitidezQr=0; long melhorNitidezEmQr=0;
  long segurandoDesdeQr=0; byte[] quadroSeguradoQr=null;
  int seguradoWQr=0,seguradoHQr=0,seguradoStrideQr=0;
  double nitidezSeguradoQr=0;
  int orientacaoSensor=90; Size tamanhoCamera=null;
  int[] modosAf=null; float distanciaMinimaFoco=0;
  long ultimoFocoQr=0; boolean focoManual=false;
  // modo "cupom": fotografar o cupom INTEIRO numa foto so, com zoom
  // (Su: "poe zoom pra nao precisar enviar varias fotos")
  boolean modoCupom=false;
  // modo "produto": codigo de barras do produto (EAN), pra descricao
  boolean modoProduto=false;
  // modo "etiqueta": preco da gondola por foto (Su autorizou guardar
  // comprimida no backend isolado; nunca galeria, temp apagado sempre)
  boolean modoEtiqueta=false;
  // modo "receita": foto da receita/print, OCR no aparelho,
  // foto em memoria so, nunca galeria (Su 17/12/2026)
  boolean modoReceita=false;
  // etiqueta automatica: OCR continuo dos quadros, sem ela tocar
  // em botao; nome+preco estaveis em 2 leituras abrem a
  // confirmacao sozinhos. Botao vira reserva manual.
  Handler handlerPrincipal=new Handler(Looper.getMainLooper());
  volatile boolean lendoEtiqueta=false;
  volatile boolean manualEtiquetaPendente=false;
  int geracaoEtiqueta=0;
  String assinaturaEtiquetaAnterior="";
  int repeticoesEtiqueta=0;
  // passadas acumuladas da automatica: uma passada de OCR por
  // ciclo, precos juntados entre quadros (antes cada ciclo
  // repetia ate 7 OCRs e levava 33s — video Su v2.28)
  List<Logica.Etiqueta> leiturasEtiquetaAcumuladas=new ArrayList<>();
  int etapaEtiquetaAutomatica=0;
  long ultimoFocoEtiqueta=0;
  Runnable cicloEtiqueta=null;
  Button bAcaoEtiqueta=null,bToggleCodigo=null,bToggleEtiqueta=null;
  TextView tituloCamera=null;

  @Override protected void onCreate(Bundle b){ super.onCreate(b);
    modoCupom="cupom".equals(getIntent().getStringExtra("modo"));
    modoProduto="produto".equals(getIntent().getStringExtra("modo"));
    modoEtiqueta="etiqueta".equals(getIntent().getStringExtra("modo"));
    modoReceita="receita".equals(getIntent().getStringExtra("modo"));
    apagarTempEtiqueta();
    LinearLayout raiz=new LinearLayout(this); raiz.setOrientation(LinearLayout.VERTICAL);
    raiz.setBackgroundColor(0xFF0C3542);
    // cabecalho enxuto numa linha so: titulo + digitar chave + fechar
    // (Su: "esse modal do qr code ta ocupando espaço demais")
    LinearLayout cab=new LinearLayout(this);
    cab.setOrientation(LinearLayout.HORIZONTAL);
    cab.setGravity(Gravity.CENTER_VERTICAL);
    cab.setPadding(dp(14),dp(8),dp(6),0);
    TextView titulo=new TextView(this); tituloCamera=titulo;
    titulo.setText(modoReceita?"🍳 Receita por foto":modoCupom?"📸 Cupom inteiro":modoProduto?"📷 Código do produto":modoEtiqueta?"🏷️ Etiqueta da gôndola":"📷 Ler o cupom");
    titulo.setTextColor(Color.WHITE); titulo.setTextSize(17);
    titulo.setTypeface(Typeface.DEFAULT_BOLD);
    cab.addView(titulo,new LinearLayout.LayoutParams(0,
      ViewGroup.LayoutParams.WRAP_CONTENT,1));
    if(!modoCupom&&!modoProduto&&!modoEtiqueta&&!modoReceita){
      Button bDigitar=botaoCamera("⌨");
      bDigitar.setContentDescription("Digitar a chave");
      bDigitar.setOnClickListener(v->{ Intent i=new Intent();
        i.putExtra("digitarChave",true); setResult(RESULT_OK,i); finish(); });
      cab.addView(bDigitar,new LinearLayout.LayoutParams(dp(48),dp(44)));
    }
    Button bFechar=botaoCamera("✕");
    bFechar.setContentDescription("Fechar");
    bFechar.setOnClickListener(v->{ pararEtiquetaAutomatica();
      apagarTempEtiqueta();
      setResult(RESULT_CANCELED); finish(); });
    cab.addView(bFechar,new LinearLayout.LayoutParams(dp(48),dp(44)));
    raiz.addView(cab);
    dica=new TextView(this);
    dica.setText(modoReceita
      ?"Enquadra a receita inteira · foto não fica no celular"
      :modoCupom
      ?"Enquadra o cupom todo · pinça pra zoom"
      :modoProduto?"Aponta pro código de barras · toque pra focar"
      :modoEtiqueta?"Enquadra a etiqueta na faixa larga e toca em Tirar foto · foto não fica no celular"
      :"Lendo o QR… QR dentro do quadrado · toque pra focar");
    if(modoEtiqueta)dica.setSingleLine(false);
    dica.setTextColor(0xFFBFE3F2); dica.setTextSize(13);
    dica.setSingleLine(true);
    dica.setEllipsize(android.text.TextUtils.TruncateAt.END);
    dica.setPadding(dp(14),0,dp(14),dp(6)); raiz.addView(dica);
    if(modoEtiqueta){
      // experiencia foto rapida (referencia prints Su 17/12/2026,
      // sem copiar marca/visual): alterna no topo entre codigo
      // de barras (ela digita o preco) e etiqueta (IA le o preco)
      LinearLayout alterna=new LinearLayout(this);
      alterna.setOrientation(LinearLayout.HORIZONTAL);
      alterna.setPadding(dp(10),dp(2),dp(10),dp(8));
      bToggleCodigo=botaoCamera("Código de barras\nvocê digita o preço");
      bToggleEtiqueta=botaoCamera("Etiqueta de preço\nIA lê o preço");
      bToggleCodigo.setTextSize(13); bToggleEtiqueta.setTextSize(13);
      bToggleCodigo.setOnClickListener(v->trocarModoEtiqueta(false));
      bToggleEtiqueta.setOnClickListener(v->trocarModoEtiqueta(true));
      alterna.addView(bToggleCodigo,new LinearLayout.LayoutParams(0,dp(54),1));
      alterna.addView(espaco());
      alterna.addView(bToggleEtiqueta,new LinearLayout.LayoutParams(0,dp(54),1));
      raiz.addView(alterna); }
    preview=new TextureView(this);
    if(modoCupom||modoEtiqueta||modoReceita||(!modoProduto)){
      // enquadramento guiado: moldura do cupom/etiqueta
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
      if(modoEtiqueta){
        // etiqueta de atacadista e larga (3 valores lado a lado):
        // faixa horizontal ocupando quase toda a largura
        lpBorda.width=ViewGroup.LayoutParams.MATCH_PARENT;
        lpBorda.height=dp(330);
        lpBorda.gravity=Gravity.CENTER;
        lpBorda.setMargins(dp(10),0,dp(10),0); }
      else if(modoCupom||modoReceita)lpBorda.setMargins(70,24,70,24);
      else { // QR e quadrado: moldura quadrada centrada, nunca
        // retangulo vertical enorme (video Su 17/12/2026)
        lpBorda.width=dp(300); lpBorda.height=dp(300);
        lpBorda.gravity=Gravity.CENTER; }
      bordaMoldura=borda;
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
    if(modoEtiqueta){
      // foto e o caminho principal (Su 17/12/2026: no meio do
      // mercado, ficar paradinho pra automatica e ruim): botao
      // grande, captura e le a foto. Automatica e so bonus.
      Button bEtiqueta=botaoCamera("📸 Tirar foto da etiqueta");
      bAcaoEtiqueta=bEtiqueta;
      bEtiqueta.setTextSize(17);
      bEtiqueta.setTypeface(Typeface.DEFAULT_BOLD);
      bEtiqueta.setContentDescription(
        "Tirar foto da etiqueta e ler nome e preços da foto");
      bEtiqueta.setOnClickListener(v->{
        if(modoEtiqueta)fotografarEtiqueta();
        else{ Intent i=new Intent();
          i.putExtra("digitarCodigo",true);
          setResult(RESULT_OK,i); finish(); } });
      linha.addView(bLuz,peso()); linha.addView(espaco());
      linha.addView(bMenos,pesoCurto()); linha.addView(espaco());
      linha.addView(bMais,pesoCurto()); linha.addView(espaco());
      linha.addView(bEtiqueta,new LinearLayout.LayoutParams(0,dp(64),3));
    } else if(modoProduto){
      Button bDigitarCod=botaoCamera("⌨ Digitar código");
      bDigitarCod.setOnClickListener(v->{ Intent i=new Intent();
        i.putExtra("digitarCodigo",true); setResult(RESULT_OK,i); finish(); });
      linha.addView(bLuz,peso()); linha.addView(espaco());
      linha.addView(bMenos,pesoCurto()); linha.addView(espaco());
      linha.addView(bMais,pesoCurto()); linha.addView(espaco());
      linha.addView(bDigitarCod,new LinearLayout.LayoutParams(0,dp(52),2));
    } else if(modoReceita){
      Button bRec=botaoCamera("📸 Tirar foto da receita");
      bRec.setTextSize(16); bRec.setTypeface(Typeface.DEFAULT_BOLD);
      bRec.setContentDescription(
        "Tirar foto da receita e ler ingredientes e preparo");
      bRec.setOnClickListener(v->fotografarReceita());
      linha.addView(bLuz,peso()); linha.addView(espaco());
      linha.addView(bMenos,pesoCurto()); linha.addView(espaco());
      linha.addView(bMais,pesoCurto()); linha.addView(espaco());
      linha.addView(bRec,new LinearLayout.LayoutParams(0,dp(56),3));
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
    if(bToggleEtiqueta!=null)pintarToggleEtiqueta();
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
      public void onSurfaceTextureAvailable(SurfaceTexture s,int w,int h){
        ajustarPreview(w,h); abrirCamera(); }
      public void onSurfaceTextureSizeChanged(SurfaceTexture s,int w,int h){
        ajustarPreview(w,h); }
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
  @Override protected void onPause(){ pararEtiquetaAutomatica();
    apagarTempEtiqueta(); fecharCamera(); super.onPause(); }
  @Override protected void onResume(){ super.onResume();
    if(preview!=null&&preview.isAvailable()&&camera==null) abrirCamera();
    if(modoEtiqueta&&!achou)agendarEtiquetaAutomatica(650); }

  void pintarToggleEtiqueta(){
    if(bToggleCodigo==null||bToggleEtiqueta==null)return;
    bToggleEtiqueta.setBackgroundColor(modoEtiqueta?0xFF1B7FB8:0xFFDCEEF7);
    bToggleEtiqueta.setTextColor(modoEtiqueta?Color.WHITE:0xFF0C3542);
    bToggleCodigo.setBackgroundColor(!modoEtiqueta?0xFF1B7FB8:0xFFDCEEF7);
    bToggleCodigo.setTextColor(!modoEtiqueta?Color.WHITE:0xFF0C3542); }
  void trocarModoEtiqueta(boolean etiqueta){
    if(etiqueta==modoEtiqueta)return;
    modoEtiqueta=etiqueta; modoProduto=!etiqueta;
    pintarToggleEtiqueta();
    if(tituloCamera!=null)tituloCamera.setText(etiqueta
      ?"🏷️ Etiqueta da gôndola":"📷 Código do produto");
    if(dica!=null)dica.setText(etiqueta
      ?"Enquadra a etiqueta na faixa larga e toca em Tirar foto · foto não fica no celular"
      :"Aponta pro código de barras · você digita o preço depois");
    if(bAcaoEtiqueta!=null)bAcaoEtiqueta.setText(etiqueta
      ?"📸 Tirar foto da etiqueta":"⌨ Digitar código");
    if(etiqueta)agendarEtiquetaAutomatica(400);
    else pararEtiquetaAutomatica(); }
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
          Integer ori=cc.get(CameraCharacteristics.SENSOR_ORIENTATION);
          if(ori!=null)orientacaoSensor=ori;
          modosAf=cc.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES);
          Float minFoco=cc.get(
            CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE);
          if(minFoco!=null)distanciaMinimaFoco=minFoco;
          android.hardware.camera2.params.StreamConfigurationMap mapa=
            cc.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
          if(mapa!=null){ Size[] tamanhos=mapa.getOutputSizes(ImageFormat.YUV_420_888);
            if(tamanhos!=null){
              if(!modoCupom&&!modoProduto&&!modoEtiqueta){
                // QR: ~1280 le com folga e responde rapido no G52;
                // 1920 so pesava o ZXing (Su: demorava reconhecer)
                int[] larguras=new int[tamanhos.length];
                for(int i=0;i<tamanhos.length;i++)larguras[i]=tamanhos[i].getWidth();
                int alvo=Logica.escolherLarguraCameraQr(larguras);
                int melhorNota=Integer.MAX_VALUE;
                for(Size t:tamanhos){
                  double aspecto=(double)t.getWidth()/Math.max(1,t.getHeight());
                  int nota=Math.abs(t.getWidth()-alvo)*2
                    +(int)(Math.abs(aspecto-16.0/9.0)*300);
                  if(nota<melhorNota){ melhorNota=nota; tamanho=t; } }
              } else for(Size t:tamanhos)
                // cupom/etiqueta/produto: resolucao maior ajuda OCR/EAN
                if(t.getWidth()<=1920&&t.getWidth()>=tamanho.getWidth()) tamanho=t;
            } }
          break;
        }
      }
      if(idEscolhida==null){ erro("Este celular não tem câmera traseira disponível."); return; }
      fio=new HandlerThread("qr-camera"); fio.start(); handlerFio=new Handler(fio.getLooper());
      leitor=ImageReader.newInstance(tamanho.getWidth(),tamanho.getHeight(),
        ImageFormat.YUV_420_888,3);
      leitor.setOnImageAvailableListener(r->tentarDecodificar(r),handlerFio);
      tamanhoCamera=tamanho;
      ajustarPreview(preview.getWidth(),preview.getHeight());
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
  /** Preview sem esticar: buffer deitado girado pra tela em pe,
      recorte central (quadro borrado/esticado demorava ler). */
  void ajustarPreview(int larguraView,int alturaView){
    if(preview==null||larguraView<=0||alturaView<=0
        ||tamanhoCamera==null)return;
    float bufferW=tamanhoCamera.getHeight();
    float bufferH=tamanhoCamera.getWidth();
    float escala=Math.max(larguraView/bufferW,alturaView/bufferH);
    Matrix m=new Matrix();
    m.setScale(bufferW*escala/larguraView,
      bufferH*escala/alturaView,larguraView/2f,alturaView/2f);
    preview.setTransform(m); }
  int modoAfContinuo(){
    if(modosAf!=null)for(int modo:modosAf)
      if(modo==CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO)
        return modo;
    return CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE; }
  /** (Re)aplica preview com zoom/lanterna atuais. */
  void aplicarPedido(){
    if(camera==null||sessao==null||superficiePreview==null)return;
    try{
      pedidoAtual=camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
      pedidoAtual.addTarget(superficiePreview);
      pedidoAtual.addTarget(leitor.getSurface());
      focoManual=false;
      pedidoAtual.set(CaptureRequest.CONTROL_AF_MODE,modoAfContinuo());
      pedidoAtual.set(CaptureRequest.CONTROL_AE_MODE,
        CaptureRequest.CONTROL_AE_MODE_ON);
      pedidoAtual.set(CaptureRequest.CONTROL_AWB_MODE,
        CaptureRequest.CONTROL_AWB_MODE_AUTO);
      try{ pedidoAtual.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
        new android.util.Range<Integer>(15,30)); }catch(Exception e){}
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
      ultimoFocoQr=System.currentTimeMillis(); focoManual=true;
      // tela em pe, sensor deitado: gira a coordenada do toque
      float sx,sy;
      if(orientacaoSensor==90){ sx=fy; sy=1f-fx; }
      else if(orientacaoSensor==270){ sx=1f-fy; sy=fx; }
      else if(orientacaoSensor==180){ sx=1f-fx; sy=1f-fy; }
      else { sx=fx; sy=fy; }
      int cx=sensor.left+(int)(sensor.width()*sx);
      int cy=sensor.top+(int)(sensor.height()*sy);
      int lado=Math.max(80,Math.min(sensor.width(),sensor.height())/6);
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
      p.set(CaptureRequest.CONTROL_AE_MODE,
        CaptureRequest.CONTROL_AE_MODE_ON);
      p.set(CaptureRequest.CONTROL_AWB_MODE,
        CaptureRequest.CONTROL_AWB_MODE_AUTO);
      if(sensor!=null&&zoom>1f){
        int w=(int)(sensor.width()/zoom),h=(int)(sensor.height()/zoom);
        int x=sensor.left+(sensor.width()-w)/2;
        int y=sensor.top+(sensor.height()-h)/2;
        p.set(CaptureRequest.SCALER_CROP_REGION,new Rect(x,y,x+w,y+h)); }
      p.set(CaptureRequest.FLASH_MODE,lanterna
        ?CaptureRequest.FLASH_MODE_TORCH:CaptureRequest.FLASH_MODE_OFF);
      // pedido repetido com AF_AUTO + gatilho: o foco fica onde ela
      // tocou (antes um capture solto + continuo cancelava na hora)
      sessao.setRepeatingRequest(p.build(),
        new CameraCaptureSession.CaptureCallback(){
          public void onCaptureCompleted(CameraCaptureSession ss,
              CaptureRequest r,TotalCaptureResult res){
            Integer estadoAf=res.get(
              CaptureResult.CONTROL_AF_STATE);
            if(estadoAf!=null&&(estadoAf
                ==CaptureResult.CONTROL_AF_STATE_FOCUSED_LOCKED
                ||estadoAf
                ==CaptureResult.CONTROL_AF_STATE_PASSIVE_FOCUSED))
              runOnUiThread(()->{ if(!achou&&dica!=null)
                dica.setText(modoEtiqueta
                  ?"Focado ✓ enquadra e toca em Tirar foto"
                  :"Focado ✓ mantém o QR dentro do quadrado"); });
          } },handlerFio);
      p.set(CaptureRequest.CONTROL_AF_TRIGGER,
        CaptureRequest.CONTROL_AF_TRIGGER_START);
      sessao.capture(p.build(),null,handlerFio);
      dica.setText(modoEtiqueta
        ?"Focando aí… enquadra e toca em Tirar foto"
        :"Focando aí… mantém o cupom paradinho");
    }catch(Exception e){}
  }
  void tentarDecodificar(ImageReader r){
    Image img=null;
    try{
      img=r.acquireLatestImage();
      if(img==null||achou) return;
      long agora=System.currentTimeMillis();
      if(agora-ultimaTentativa<(modoProduto?110:65)) return;
      ultimaTentativa=agora; tentativa++;
      Image.Plane plano=img.getPlanes()[0];
      ByteBuffer buf=plano.getBuffer();
      byte[] dados=new byte[buf.remaining()]; buf.get(dados);
      int largura=img.getWidth(), altura=img.getHeight();
      int stride=plano.getRowStride();
      ultimoQuadro=dados; quadW=largura; quadH=altura; quadStride=stride;
      if(modoCupom||modoEtiqueta||modoReceita)return; // foto manual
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
      if(!modoProduto){
        // QR em paralelo enxuto: nao bloqueia a camera esperando
        // o ZXing; estrategia rapida manda, resto so as vezes.
        feedbackLendoQr();
        // mao balancando: quadro muito borrado nao gasta a vaga —
        // segura o menos borrado e espera um nitido por ate
        // ~350ms; mao firme (nitidez estavel) decodifica na hora
        double nitidez=Logica.nitidezCentro(dados,largura,altura,stride);
        if(agora-melhorNitidezEmQr>1500)melhorNitidezQr=nitidez;
        if(nitidez>=melhorNitidezQr){
          melhorNitidezQr=nitidez; melhorNitidezEmQr=agora; }
        long esperando=segurandoDesdeQr==0?0:agora-segurandoDesdeQr;
        if(Logica.segurarQuadroBorrado(nitidez,melhorNitidezQr,esperando)
            &&vagasQr.availablePermits()>0){
          if(segurandoDesdeQr==0)segurandoDesdeQr=agora;
          if(quadroSeguradoQr==null||nitidez>nitidezSeguradoQr){
            quadroSeguradoQr=dados; seguradoWQr=largura;
            seguradoHQr=altura; seguradoStrideQr=stride;
            nitidezSeguradoQr=nitidez; }
          return;
        }
        // estourou o teto sem quadro nitido: decodifica o menos
        // borrado segurado, se ele for melhor que o atual
        byte[] quadroEscolhido=dados;
        int wEscolhido=largura,hEscolhido=altura,stEscolhido=stride;
        if(quadroSeguradoQr!=null&&nitidezSeguradoQr>nitidez){
          quadroEscolhido=quadroSeguradoQr; wEscolhido=seguradoWQr;
          hEscolhido=seguradoHQr; stEscolhido=seguradoStrideQr; }
        segurandoDesdeQr=0; quadroSeguradoQr=null; nitidezSeguradoQr=0;
        if(vagasQr.tryAcquire()){
          final byte[] quadro=quadroEscolhido;
          final int w=wEscolhido,h=hEscolhido,st=stEscolhido;
          final String estrategia=Logica.estrategiaLeituraQr(tentativa,
            inicioLeituraQr==0?0:agora-inicioLeituraQr);
          if(fiosQr==null||fiosQr.isShutdown())
            fiosQr=Executors.newFixedThreadPool(2);
          fiosQr.execute(()->{
            try{
              if(achou)return;
              LuminanceSource fonte;
              if("centro".equals(estrategia)){
                int lado=Math.min(w,h)*18/25;
                fonte=new PlanarYUVLuminanceSource(quadro,st,h,
                  (w-lado)/2,(h-lado)/2,lado,lado,false);
              } else fonte=new PlanarYUVLuminanceSource(
                quadro,st,h,0,0,w,h,false);
              if("invertido".equals(estrategia))fonte=fonte.invert();
              String achadoQr=decodificarQr(fonte,estrategia);
              if(achadoQr!=null&&!achou
                  &&Logica.extrairChave(achadoQr).length()==44
                  &&Logica.chaveValida(Logica.extrairChave(achadoQr))){
                achou=true;
                runOnUiThread(()->{ Intent i=new Intent();
                  i.putExtra("conteudo",achadoQr);
                  setResult(RESULT_OK,i); finish(); });
              }
            }finally{ vagasQr.release(); }
          });
        }
        return;
      }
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
  /** Feedback visual enquanto le: pontinhos andando, sem toast. */
  void feedbackLendoQr(){
    long agora=System.currentTimeMillis();
    if(inicioLeituraQr==0){ inicioLeituraQr=agora; ultimoFocoQr=agora; }
    // borrado por mais de 4s: refoca no centro sozinho, sem ela
    // precisar tocar (video: ~35s de foco borrado)
    if(!achou&&agora-ultimoFocoQr>4000){
      ultimoFocoQr=agora;
      runOnUiThread(()->focarEm(0.5f,0.5f)); }
    int passo=(int)((agora-inicioLeituraQr)/450)%4;
    if(passo==ultimoFeedbackQr)return;
    ultimoFeedbackQr=passo;
    final String pontos=passo==0?"":passo==1?".":passo==2?"..":"...";
    final int passoF=passo;
    runOnUiThread(()->{ if(!achou&&dica!=null)dica.setText(
      "Lendo o QR"+pontos+" QR dentro do quadrado · toque pra focar");
      if(!achou&&bordaMoldura!=null)
        bordaMoldura.setAlpha(passoF%2==0?1f:0.45f); });
  }
  /** QR rapido: so QR sem TRY_HARDER no caminho comum; barras =
      CODE_128 da chave; caprichada = TRY_HARDER QR+barras, raro. */
  String decodificarQr(LuminanceSource fonte,String estrategia){
    Map<DecodeHintType,Object> dicas=new EnumMap<>(DecodeHintType.class);
    if("barras".equals(estrategia))
      dicas.put(DecodeHintType.POSSIBLE_FORMATS,
        Arrays.asList(BarcodeFormat.CODE_128));
    else if("caprichada".equals(estrategia)){
      dicas.put(DecodeHintType.TRY_HARDER,Boolean.TRUE);
      dicas.put(DecodeHintType.POSSIBLE_FORMATS,
        Arrays.asList(BarcodeFormat.QR_CODE,BarcodeFormat.CODE_128));
    } else dicas.put(DecodeHintType.POSSIBLE_FORMATS,
        Arrays.asList(BarcodeFormat.QR_CODE));
    dicas.put(DecodeHintType.CHARACTER_SET,"UTF-8");
    try{ return new MultiFormatReader()
      .decode(new BinaryBitmap(new HybridBinarizer(fonte)),dicas).getText(); }
    catch(Exception e){
      // caprichada: segundo binarizador no mesmo quadro — as vezes
      // salva QR lavado pelo balanco da mao que o hibrido perde
      if(!"caprichada".equals(estrategia))return null;
      try{ return new MultiFormatReader().decode(
        new BinaryBitmap(new GlobalHistogramBinarizer(fonte)),dicas)
        .getText(); }
      catch(Exception e2){ return null; } }
  }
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
  /** Foto da receita: quadro em memoria, OCR no aparelho,
      devolve so o texto lido. Nada salvo em arquivo/galeria. */
  void fotografarReceita(){
    if(lendoOcr||achou)return;
    final byte[] dados=ultimoQuadro;
    if(dados==null){ Toast.makeText(this,
      "Espera a câmera abrir e enquadra a receita inteira.",
      Toast.LENGTH_LONG).show(); return; }
    lendoOcr=true;
    dica.setText("Lendo a receita… segura paradinho");
    final int w=quadW,h=quadH,stride=quadStride;
    new Thread(()->{
      String texto="";
      try{ Bitmap girado=bitmapQuadro(dados,w,h,stride);
        texto=OcrChave.lerTextoCupom(this,girado);
      }catch(Throwable e){}
      final String lido=texto;
      runOnUiThread(()->{ lendoOcr=false; achou=true;
        Intent i=new Intent();
        i.putExtra("receitaTexto",lido==null?"":lido);
        setResult(RESULT_OK,i); finish(); });
    }).start(); }
  void apagarTempEtiqueta(){
    try{ new java.io.File(getCacheDir(),"foto-etiqueta.jpg").delete(); }
    catch(Exception e){} }
  /** Etiqueta da gondola: quadro da camera propria em memoria,
      OCR no aparelho, foto comprimida num temp INTERNO so pra
      atravessar pra confirmacao — temp apagado sempre (leitura,
      erro ou cancelar), nunca galeria. Apos ela confirmar, a foto
      comprimida vai pro backend isolado do Anota Ai guardar.
      Leitura automatica (Su 17/12/2026): abre ja lendo os
      quadros; nome+preco estaveis em 2 leituras seguidas abrem
      a confirmacao sem tocar em botao. "Ler agora" e reserva. */
  /** Etapas de OCR da etiqueta, da mais barata pra mais cara:
      0 faixa, 1 faixa esparsa (colunas do atacadista),
      2 banda dos precos, 3-5 cada coluna, 6 quadro inteiro. */
  Bitmap bitmapPassadaEtiqueta(Bitmap foto,int etapa){
    int w=foto.getWidth(),h=foto.getHeight();
    Bitmap faixa=Bitmap.createBitmap(foto,w/50,h*27/100,
      Math.max(1,w*24/25),Math.max(1,h*46/100));
    int fw=faixa.getWidth(),fh=faixa.getHeight();
    if(etapa<=1)return faixa;
    if(etapa==2)return Bitmap.createBitmap(faixa,0,fh*38/100,
      fw,Math.max(1,fh*62/100));
    if(etapa>=3&&etapa<=5){
      int col=etapa-3;
      int x=Math.max(0,fw*col/3-fw/25);
      int larg=Math.min(fw-x,fw/3+fw/12);
      return Bitmap.createBitmap(faixa,x,0,
        Math.max(1,larg),fh); }
    return foto; }
  Logica.Etiqueta lerPassadaEtiqueta(
      com.googlecode.tesseract.android.TessBaseAPI api,
      Bitmap foto,int etapa){
    return Logica.interpretarEtiquetaOcr(OcrChave.lerEtiqueta(
      api,bitmapPassadaEtiqueta(foto,etapa),etapa==1||etapa==2)); }
  /** Manual "Ler agora": passadas em sequencia numa sessao so
      de OCR, parando assim que a leitura vier completa. */
  Logica.Etiqueta lerEtiquetaFoto(Bitmap foto,boolean completa){
    Logica.Etiqueta et=new Logica.Etiqueta();
    com.googlecode.tesseract.android.TessBaseAPI api=
      OcrChave.abrirEtiqueta(this);
    try{
      List<Logica.Etiqueta> leituras=new ArrayList<>();
      int ultima=completa?6:0;
      for(int etapa=0;etapa<=ultima;etapa++){
        if(etapa==6&&Logica.pontuacaoEtiqueta(et)>=34)break;
        leituras.add(lerPassadaEtiqueta(api,foto,etapa));
        et=Logica.mesclarEtiquetas(leituras);
        if(Logica.etiquetaCompleta(et))break; }
    }catch(Throwable e){
      et.aviso="Não consegui ler a foto — digita item e preço."; }
    finally{ OcrChave.fecharEtiqueta(api); }
    return et; }
  void entregarEtiqueta(Logica.Etiqueta et,Bitmap foto){
    String base64="";
    java.io.File temp=new java.io.File(getCacheDir(),
      "foto-etiqueta.jpg");
    try{
      // comprimida: maior lado 1280, JPEG 55 (cabe no estado)
      Bitmap reduzida=foto;
      int maior=Math.max(foto.getWidth(),foto.getHeight());
      if(maior>1280){ double f=1280.0/maior;
        reduzida=Bitmap.createScaledBitmap(foto,
          Math.max(1,(int)(foto.getWidth()*f)),
          Math.max(1,(int)(foto.getHeight()*f)),true); }
      try(java.io.OutputStream out=
          new java.io.FileOutputStream(temp)){
        reduzida.compress(Bitmap.CompressFormat.JPEG,55,out);
      }
      byte[] bytes=java.nio.file.Files.readAllBytes(temp.toPath());
      base64=android.util.Base64.encodeToString(bytes,
        android.util.Base64.NO_WRAP);
    }catch(Throwable e){}finally{ apagarTempEtiqueta(); }
    final Logica.Etiqueta achada=et;
    final String foto64=base64;
    runOnUiThread(()->{
      lendoOcr=false; lendoEtiqueta=false; achou=true;
      pararEtiquetaAutomatica(); apagarTempEtiqueta();
      Intent i=new Intent();
      i.putExtra("etiquetaNome",achada.nome);
      i.putExtra("etiquetaMarca",achada.marca);
      i.putExtra("etiquetaPreco",achada.precoCentavos);
      i.putExtra("etiquetaQtd",achada.qtd);
      i.putExtra("etiquetaTamanho",achada.tamanho);
      i.putExtra("etiquetaSabor",achada.sabor);
      i.putExtra("etiquetaFragrancia",achada.fragrancia);
      i.putExtra("etiquetaAviso",achada.aviso);
      i.putExtra("etiquetaAlternativas",achada.alternativas);
      i.putExtra("etiquetaPrecos",achada.precosSerializados());
      i.putExtra("etiquetaFotoBase64",foto64);
      setResult(RESULT_OK,i); finish();
    }); }
  void agendarEtiquetaAutomatica(long atrasoMs){
    if(!modoEtiqueta||achou)return;
    if(cicloEtiqueta==null)cicloEtiqueta=()->tentarEtiquetaAutomatica();
    handlerPrincipal.removeCallbacks(cicloEtiqueta);
    handlerPrincipal.postDelayed(cicloEtiqueta,atrasoMs); }
  void pararEtiquetaAutomatica(){
    geracaoEtiqueta++;
    leiturasEtiquetaAcumuladas=new ArrayList<>();
    etapaEtiquetaAutomatica=0;
    assinaturaEtiquetaAnterior=""; repeticoesEtiqueta=0;
    manualEtiquetaPendente=false;
    if(cicloEtiqueta!=null)
      handlerPrincipal.removeCallbacks(cicloEtiqueta); }
  void tentarEtiquetaAutomatica(){
    if(!modoEtiqueta||achou||lendoOcr||lendoEtiqueta
        ||manualEtiquetaPendente)return;
    Bitmap quadro=null;
    try{ quadro=preview.getBitmap(); }catch(Exception e){}
    if(quadro==null||camera==null){
      agendarEtiquetaAutomatica(400); return; }
    lendoEtiqueta=true;
    final int geracao=geracaoEtiqueta;
    final Bitmap foto=quadro;
    final int etapa=Math.min(6,etapaEtiquetaAutomatica);
    new Thread(()->{
      com.googlecode.tesseract.android.TessBaseAPI api=
        OcrChave.abrirEtiqueta(this);
      Logica.Etiqueta passada;
      try{ passada=lerPassadaEtiqueta(api,foto,etapa); }
      finally{ OcrChave.fecharEtiqueta(api); }
      final Logica.Etiqueta lidaPassada=passada;
      runOnUiThread(()->{
        lendoEtiqueta=false;
        if(geracao!=geracaoEtiqueta||achou)return;
        if(manualEtiquetaPendente){
          manualEtiquetaPendente=false;
          fotografarEtiqueta(); return; }
        // etiqueta trocou na frente da camera: recomeca a soma
        Logica.Etiqueta antes=Logica.mesclarEtiquetas(
          leiturasEtiquetaAcumuladas);
        if(!antes.nome.isEmpty()&&!lidaPassada.nome.isEmpty()
            &&!antes.nome.equals(lidaPassada.nome)){
          leiturasEtiquetaAcumuladas=new ArrayList<>();
          etapaEtiquetaAutomatica=0;
          assinaturaEtiquetaAnterior=""; repeticoesEtiqueta=0; }
        leiturasEtiquetaAcumuladas.add(lidaPassada);
        Logica.Etiqueta lida=Logica.mesclarEtiquetas(
          leiturasEtiquetaAcumuladas);
        boolean esgotou=etapa>=6
          ||(etapa>=5&&Logica.pontuacaoEtiqueta(lida)>=34);
        String assinatura=Logica.assinaturaEtiqueta(lida);
        if(assinatura.isEmpty()){
          long agora=System.currentTimeMillis();
          if(ultimoFocoEtiqueta==0)ultimoFocoEtiqueta=agora;
          else if(agora-ultimoFocoEtiqueta>6000){
            ultimoFocoEtiqueta=agora; focarEm(0.5f,0.5f); }
          if(dica!=null)dica.setText(
            "Enquadra a etiqueta na faixa larga e toca em "
            +"Tirar foto · foto não fica no celular");
          etapaEtiquetaAutomatica=esgotou?0:etapa+1;
          if(esgotou)leiturasEtiquetaAcumuladas=new ArrayList<>();
          agendarEtiquetaAutomatica(200); return; }
        if(assinatura.equals(assinaturaEtiquetaAnterior))
          repeticoesEtiqueta++;
        else{ assinaturaEtiquetaAnterior=assinatura;
          repeticoesEtiqueta=1; }
        if(Logica.etiquetaConfirmarAutomatica(
            lida,repeticoesEtiqueta,esgotou)){
          if(dica!=null)dica.setText("Li "+lida.nome
            +(lida.marca.isEmpty()?"":" · "+lida.marca)
            +" ✓ abrindo a conferência…");
          lendoOcr=true;
          final Logica.Etiqueta entregar=lida;
          new Thread(()->entregarEtiqueta(entregar,foto)).start();
          return; }
        if(dica!=null)dica.setText("Li "+lida.nome
          +(lida.marca.isEmpty()?"":" · "+lida.marca)
          +" — ou toca em Tirar foto pra ler na hora");
        etapaEtiquetaAutomatica=etapa+1;
        agendarEtiquetaAutomatica(150);
      });
    }).start(); }
  /** Caminho principal: foto em alta resolucao do quadro da
      camera (nao o preview da tela), OCR le a foto com as
      passadas ate completar os 3 precos. Foto fora da galeria;
      temp apagado, comprimida so pro banco isolado ao confirmar. */
  void fotografarEtiqueta(){
    if(achou||lendoOcr)return;
    if(lendoEtiqueta){
      manualEtiquetaPendente=true;
      dica.setText("Tirando a foto da etiqueta…");
      return; }
    final byte[] dados=ultimoQuadro;
    Bitmap quadro=null;
    if(dados==null)try{ quadro=preview.getBitmap(); }catch(Exception e){}
    if(dados==null&&quadro==null){ Toast.makeText(this,
      "Espera a câmera abrir e enquadra a etiqueta.",
      Toast.LENGTH_LONG).show(); return; }
    pararEtiquetaAutomatica();
    lendoOcr=true;
    dica.setText("Lendo a foto da etiqueta…");
    final int w=quadW,h=quadH,stride=quadStride;
    final Bitmap reserva=quadro;
    new Thread(()->{
      Bitmap foto=reserva;
      if(dados!=null)try{ foto=bitmapQuadro(dados,w,h,stride); }
        catch(Throwable e){}
      if(foto==null)foto=reserva;
      entregarEtiqueta(lerEtiquetaFoto(foto,true),foto);
    }).start(); }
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
    try{ if(fiosQr!=null)fiosQr.shutdownNow(); }catch(Exception e){}
    fiosQr=null; inicioLeituraQr=0; ultimoFeedbackQr=-1;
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

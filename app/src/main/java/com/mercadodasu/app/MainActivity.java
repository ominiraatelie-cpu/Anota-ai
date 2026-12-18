package com.mercadodasu.app;
import android.Manifest; import android.app.*; import android.content.*; import android.content.pm.PackageManager;
import android.graphics.*; import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable; import android.graphics.drawable.StateListDrawable;
import android.content.res.ColorStateList; import android.net.Uri; import android.os.*;
import android.speech.*; import android.speech.tts.TextToSpeech; import android.text.*;
import android.graphics.BitmapFactory; import android.media.AudioManager; import android.media.ExifInterface;
import com.google.zxing.*; import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import android.view.*; import android.widget.*; import android.webkit.*;
import org.json.*; import java.io.*; import java.net.*; import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
  // Cores centralizadas: trocar a paleta = trocar SO estas constantes (+ estilos.xml e icone).
  // Azul ceu escolhido pela Su: gradiente #5B9BD5 -> #2F6FB3 (sem o verde que ela odeia).
  static final int COR=0xFF1976B8, COR_ESC=0xFF1976B8, COR_CLARA=0xFFD9EEFB, COR_SUAVE=0xFFEAF4FB,
    COR_TEXTO_CAB=0xFF3F5F78, VERMELHO=0xFFC62828, CINZA=0xFF3F5F78, FUNDO=0xFFEAF4FB, BORDA_CARD=0xFFC9DEEE,
    CEU_CLARO=0xFF1976B8, CEU_ESCURO=0xFF1976B8;
  Estado estado; SharedPreferences prefs; LinearLayout conteudo; TextView txtTotal, txtLimite, txtSync;
  LinearLayout[] abasNav=null; String listaComprando="falta"; static final String[] TELAS_NAV={"listas","carrinho","estoque","historico","comparativo"};
  LinearLayout barraListas=null; Button[] botoesListas=null; String ultimaLista="falta";
  ScrollView rolagemPrincipal=null; String telaRolagemAnterior=null;
  ProgressBar barra; String tela="falta"; JSONObject notaQr=null; boolean fecharListaQr=true; SpeechRecognizer reconhecedor; TextToSpeech tts;
  boolean maosLivres=false, ouvindo=false, modoCompras=false, buscaAberta=false;
  // push-to-talk: segurar o botao = ouvir; soltar = anotar (pedido da Su)
  boolean segurandoMic=false, micTravado=false; long apertouMicEm=0, gravacaoDesde=0; LinearLayout linhaEnviarMic=null; Button btnEnviarMic=null; String falaAcumulada="", parcialAtual="";
  Button btnMic=null; TextView dicaMic=null; TextView rotuloMic=null; LinearLayout barraHistorico=null; LinearLayout faixaMic=null;
  Button btnMaosLivres=null; Toast avisoAtual=null; String ultimoAviso="";
  long ultimoAvisoEm=0; int geracaoAvisoVoz=0;
  // Microfone sem barulho (Su 17/12/2026): o apito e do reconhecedor do
  // Android a cada start/stop/rearme. Silencia so as saidas onde o apito
  // mora, por instantes, e restaura o volume exato dela sempre.
  boolean audioApitoSilenciado=false; int[] volumesAntesApito=null;
  int geracaoSilencioApito=0, falhasSeguidasVoz=0, geracaoEscuta=0;
  LinearLayout barraAdicionar=null; Button btnAdicionar=null;
  Button btnSeletor=null;
  LinearLayout barraAcoesQr=null; Button btnCancelarNota=null, btnSubirNota=null;
  boolean emConteudo=false; // desenhando os cards: letra/respiro seguem o tamanho do card
  // Atualizacao em UM toque (regressao relatada pela Su em 15/12/2026:
  // "voltou o botao de clicar duas vezes pra atualizar"): trava de
  // reentrada + progresso visivel + retomada automatica apos permissao.
  boolean atualizando=false, aguardandoPermissaoInstalar=false;
  // Consulta QR com prazo/cancelar (v1.18 travou sem saida na SEFAZ)
  boolean consultandoQr=false;
  // codigo de barras do produto: campos do formulario aberto que a
  // leitura preenche (nome/marca/categoria) + onde guardar ean/tamanho
  EditText pendenteNomeProd=null, pendenteMarcaProd=null, pendenteCampoEan=null;
  Spinner pendenteCatProd=null; String[] pendenteCodigoProd=null; volatile HttpURLConnection conQrAtual=null;
  // Foto do cupom em PARTES (Su: "mas se o cupom nao couber na tela??" -
  // cupom de 33 itens nao cabe numa foto legivel so): ela fotografa de
  // cima pra baixo com sobreposicao, ate MAX_PARTES, e envia tudo junto.
  static final int MAX_PARTES_FOTO_CUPOM=6;
  final List<Bitmap> partesFotoCupom=new ArrayList<>();
  int refazendoParteFoto=-1; AlertDialog dlgFotoCupom=null;
  // consulta completa da SEFAZ (desconto por item pelo QR, pedido da
  // Su): chave so em memoria, nunca gravada; trava de reentrada
  String ultimaChaveQr=""; boolean buscandoDescontoCompleto=false;
  // Pagina-resumo do QR + sessao dela (so em memoria): a consulta
  // completa entra pelo link que o resumo oferece, com os mesmos
  // cookies, antes das entradas oficiais (v1.24: GET unico na .aspx
  // falhou sem causa e o formulario nunca abriu)
  String ultimaUrlResumoQr="", ultimoHtmlResumoQr="";
  final Map<String,String> cookiesResumoQr=new LinkedHashMap<>();
  // Conferencia do cupom preparada em background (ANR 15/12: recalcular
  // reconhecimento/plano/casamento na tela congelava o app). A tela so
  // desenha conferenciaQr pronto; estadoConferencia = estado usado no
  // preparo (se a sincronizacao trocar o estado, aplicar recalcula fora
  // da UI). travaEstado serializa preparo/aplicar/fusao entre threads.
  Estado.ConferenciaQr conferenciaQr=null; Estado estadoConferencia=null;
  String telaAntesNota="historico";
  boolean aplicandoQr=false;
  final Object travaEstado=new Object();
  Button btnAtualizar=null; AlertDialog dlgAtualizacao=null; TextView txtProgressoAtualizacao=null;
  File apkPendenteInstalar=null;
  String busca=""; View barraBusca; java.util.ArrayDeque<String> pilhaDesfazer=new java.util.ArrayDeque<>(); String ultimoJson=null; java.util.Set<String> mesesAbertos=new java.util.HashSet<>(), mesesFechados=new java.util.HashSet<>(), comprasAbertas=new java.util.HashSet<>(), estoqueAberto=new java.util.HashSet<>(); boolean conferenciaAberta=false; String ultimoResumo=null; String ultimoResumoVisto=null; String ultimoResumoTela=null; long ultimoResumoEm=0; String filtroLocal=""; String filtroTipo=""; JSONObject ultimoItem=null; String estadoAntesVoz=null;
  final Handler handler=new Handler(Looper.getMainLooper());

  float densidadeCache=0;
  int dp(int v){ if(densidadeCache==0)
      densidadeCache=getResources().getDisplayMetrics().density;
    return (int)(v*densidadeCache); }
  // ===== PADRAO VISUAL UNICO (cobranca da Su: "Padrao nao existe nesse app??") =====
  // Toda tela usa ESTES tokens: card, botao, titulo, apoio, quantidade, valor.
  static final int RAIO_CARD=16, RAIO_BOTAO=14, PAD_CARD_H=0, PAD_CARD_V=13,
    ESPACO_CARD=0, ALT_BOTAO=50, ALT_BOTAO_LINHA=44, COR_TEXTO=0xFF12324A,
    LARANJA=0xFFE65100, VERDE_CAIU=0xFF1B7A43, COR_CAT=0xFF0D3A5C, FUNDO_INFILTRADO=0xFFFFF3E0;
  static final float TAM_NOME_ITEM=18, TAM_APOIO=15, TAM_BOTAO=17, TAM_BOTAO_LINHA=15;
  GradientDrawable fundo(int cor,int raio){ GradientDrawable g=new GradientDrawable(); g.setColor(cor); g.setCornerRadius(dp(raio)); return g; }
  GradientDrawable fundoComBorda(int cor,int raio,int borda,int espessura){
    GradientDrawable g=new GradientDrawable(); g.setColor(cor);
    g.setCornerRadius(dp(raio)); g.setStroke(dp(espessura),borda); return g; }
  // TOQUE RESPONDE NA HORA (Su: "demorando pra responder ao toque"):
  // botao escurece no instante em que o dedo encosta (state_pressed),
  // antes de qualquer redesenho — ela VE que o toque pegou.
  int escurecer(int cor){ float f=0.8f;
    return Color.rgb((int)(Color.red(cor)*f),(int)(Color.green(cor)*f),
      (int)(Color.blue(cor)*f)); }
  android.graphics.drawable.Drawable fundoBotao(int cor,int raio,int borda){
    GradientDrawable normal=borda!=0?fundoComBorda(cor,raio,borda,2):fundo(cor,raio);
    int corApertado=cor==Color.WHITE?COR_SUAVE:escurecer(cor);
    GradientDrawable apertado=borda!=0
      ?fundoComBorda(corApertado,raio,borda,2):fundo(corApertado,raio);
    StateListDrawable s=new StateListDrawable();
    s.addState(new int[]{android.R.attr.state_pressed},apertado);
    s.addState(new int[]{},normal); return s; }
  /** Ripple azul clarinho no card tocavel, preso ao raio do card. */
  RippleDrawable rippleCard(){
    GradientDrawable mascara=new GradientDrawable();
    mascara.setColor(Color.WHITE); mascara.setCornerRadius(dp(RAIO_CARD));
    return new RippleDrawable(
      ColorStateList.valueOf(0x402B8FD9),null,mascara); }
  /** LISTA LIMPA aprovada pela Su (\u2764\uFE0F 16/12/2026, "muito card"):
      uma linha por item, sem caixinha/borda/sombra em volta — so o
      divisor fininho embaixo e respiro, igual a previa. */
  static final int DIVISOR_LINHA=0xFFE6F0F8;
  Drawable fundoLinha(final int corFundo,final boolean divisor){
    return new Drawable(){
      final Paint pincel=new Paint(Paint.ANTI_ALIAS_FLAG);
      public void draw(Canvas c){
        // opaco sempre (video Su 18/12/2026: lista vazando na tela
        // do estoque rolando): transparente vira branco solido
        pincel.setColor(corFundo==Color.TRANSPARENT
          ?Color.WHITE:corFundo);
        c.drawRect(getBounds(),pincel);
        if(divisor){ pincel.setColor(DIVISOR_LINHA);
          c.drawRect(getBounds().left,getBounds().bottom-Math.max(1,dp(1)),
            getBounds().right,getBounds().bottom,pincel); } }
      public void setAlpha(int a){ pincel.setAlpha(a); }
      public void setColorFilter(ColorFilter cf){ pincel.setColorFilter(cf); }
      public int getOpacity(){ return PixelFormat.OPAQUE; } }; }
  /** Nav inferior branca da previa: so a linha azul no topo da ativa. */
  Drawable fundoLinhaNav(final boolean ativa){
    return new Drawable(){
      final Paint pincel=new Paint(Paint.ANTI_ALIAS_FLAG);
      public void draw(Canvas c){
        pincel.setColor(Color.WHITE); c.drawRect(getBounds(),pincel);
        if(ativa){ pincel.setColor(COR);
          c.drawRect(getBounds().left,getBounds().top,
            getBounds().right,getBounds().top+Math.max(2,dp(3)),pincel); } }
      public void setAlpha(int a){ pincel.setAlpha(a); }
      public void setColorFilter(ColorFilter cf){ pincel.setColorFilter(cf); }
      public int getOpacity(){ return PixelFormat.OPAQUE; } }; }
  GradientDrawable fundoCard(){ GradientDrawable g=new GradientDrawable();
    g.setColor(Color.WHITE); return g; }
  void aplicarCard(View v){ v.setBackground(fundoLinha(Color.WHITE,true));
    v.setElevation(0); v.setForeground(null); v.setPressed(false);
    v.setPadding(dpCard(PAD_CARD_H),dpCard(PAD_CARD_V),dpCard(PAD_CARD_H),dpCard(PAD_CARD_V)); }
  /** Destaque (aviso/voz/mes): veu azul clarinho sem borda, sem virar card. */
  void aplicarCardDestaque(View v){ v.setBackground(fundoLinha(COR_CLARA,false));
    v.setElevation(0); v.setForeground(null); v.setPressed(false);
    v.setPadding(dpCard(12),dpCard(PAD_CARD_V),dpCard(12),dpCard(PAD_CARD_V)); }
  LinearLayout.LayoutParams margemCard(){ LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
    lp.bottomMargin=dpCard(ESPACO_CARD); return lp; }
  // cache: texto()/botao() consultam letra e tamanho da lista a cada
  // view do redesenho; ler SharedPreferences centenas de vezes por
  // tela era custo a toa. Cache cai quando ela troca a escolha.
  String tamanhoCardCache=null;
  String tamanhoCard(){ if(tamanhoCardCache==null&&prefs!=null)
      tamanhoCardCache=Logica.tamanhoCardValido(prefs.getString("tamanhoCard",null));
    return tamanhoCardCache!=null?tamanhoCardCache:"normal"; }
  float escalaFonteCard(){ return Logica.escalaFonteCard(tamanhoCard()); }
  float escalaRespiroCard(){ return Logica.escalaRespiroCard(tamanhoCard()); }
  int dpCard(int v){ return Math.max(2,Math.round(dp(v)*escalaRespiroCard())); }
  int dpAltCard(int v){ return Math.round(dp(v)*escalaFonteCard()); }
  /** Nome de item/receita/ingrediente SEMPRE no padrao, em qualquer tela. */
  String nome(JSONObject o){ return Estado.nomeExibicao(o); }
  /** Emoji do item (Su 17/12/2026: "senti falta dos emojis, tava
      fofo"): largura fixa e discreta antes do nome, alinhado em
      todas as linhas; quantidade/valor continuam a direita. */
  TextView textoEmoji(String nomeItem,String categoria){
    TextView t=texto(Logica.emojiItem(nomeItem,categoria),18,COR_TEXTO,false);
    t.setGravity(Gravity.CENTER); t.setSingleLine(true);
    t.setIncludeFontPadding(false);
    LinearLayout.LayoutParams lpEmoji=new LinearLayout.LayoutParams(dp(32),
      ViewGroup.LayoutParams.WRAP_CONTENT);
    lpEmoji.rightMargin=dp(10); t.setLayoutParams(lpEmoji);
    return t; }
  String nomeTxt(String n){ return Logica.nomePadrao(n); }
  /** "Café · Caboclo" — marca preferida no pendente, comprada no peguei. */
  String rotulo(JSONObject o){ return Estado.rotuloItem(o); }
  /** Quantidade sempre "3x" (com o sinal de multiplicacao). */
  String qtdFmt(int q){ return q+"\u00d7"; }
  String plural(int n,String singular,String plural){ return n+" "+(n==1?singular:plural); }
  float escalaLetraCache=-1f;
  float escalaLetra(){ if(escalaLetraCache<0){
      // padrao de abertura: letra MEDIA (Su 17/12/2026). Valor
      // antigo gravado migra pro nivel mais perto; escolha nova
      // dela (letraEscolhida) nunca e apagada pela migracao.
      boolean escolhida=prefs!=null&&(prefs.getBoolean("letraEscolhida",false)
        ||prefs.contains("escalaLetra"));
      Float gravada=(prefs!=null&&prefs.contains("escalaLetra"))
        ?prefs.getFloat("escalaLetra",Logica.LETRA_MEDIA):null;
      escalaLetraCache=Logica.escalaLetraPadrao(gravada,escolhida); }
    return escalaLetraCache; }
  TextView texto(String s,float tam,int cor,boolean negrito){ TextView t=new TextView(this); t.setText(s); t.setTextSize(tam*escalaLetra()*(emConteudo?escalaFonteCard():1f));
    t.setTextColor(cor); if(negrito)t.setTypeface(Typeface.DEFAULT_BOLD); return t; }
  /** Fonte da spec na letra escolhida: na MEDIA (padrao), o item
      de 18 da spec abre a 19,4 — nem minusculo, nem enorme. */
  /** Medida da previa aprovada: na letra MEDIA o tamanho e o da
      imagem (22/34/19...), Menor/Maior escalam em volta dela. */
  TextView textoPrevia(String s,float tam,int cor,boolean negrito){
    TextView t=new TextView(this); t.setText(s);
    t.setTextSize(tam*escalaLetra()/Logica.LETRA_MEDIA);
    t.setTextColor(cor);
    if(negrito)t.setTypeface(Typeface.create("sans-serif-medium",
      Typeface.BOLD));
    return t; }
  TextView textoSpec(String s,float tam,int cor,boolean negrito){
    TextView t=new TextView(this); t.setText(s);
    t.setTextSize(tam*escalaLetra()
      *(emConteudo?escalaFonteCard():1f));
    t.setTextColor(cor); if(negrito)t.setTypeface(Typeface.DEFAULT_BOLD);
    return t; }
  Button botao(String s,int corFundo,int corTexto){ Button b=new Button(this); b.setText(s);
    b.setTextSize(TAM_BOTAO*escalaLetra()*(emConteudo?escalaFonteCard():1f));
    b.setTextColor(corTexto);
    if(corFundo==Color.WHITE||corFundo==COR_SUAVE)
      b.setBackground(fundoBotao(corFundo,RAIO_BOTAO,BORDA_CARD));
    else b.setBackground(fundoBotao(corFundo,RAIO_BOTAO,0));
    if(emConteudo)b.setPadding(dpCard(12),dpCard(10),dpCard(12),dpCard(10));
    else b.setPadding(dp(12),dp(10),dp(12),dp(10));
    b.setAllCaps(false); b.setMinHeight(0); b.setMinimumHeight(0);
    b.setMinWidth(0); b.setMinimumWidth(0);
    // texto de botao NUNCA cortado (print da Su: "falta" cortado embaixo):
    // uma linha so, respiro da fonte ligado, gravidade centrada
    b.setSingleLine(true); b.setIncludeFontPadding(true);
    b.setGravity(Gravity.CENTER); return b; }
  /** Botoes padrao: primario azul, secundario branco, excluir branco/vermelho,
      suave azul clarinho (+/-, chips). Mesma fonte; altura ALT_BOTAO (acao
      principal) ou ALT_BOTAO_LINHA (fileira dentro de card). */
  Button botaoPrimario(String s){ return botao(s,COR,Color.WHITE); }
  Button botaoSecundario(String s){ return botao(s,Color.WHITE,COR_ESC); }
  Button botaoExcluir(String s){ return botao(s,Color.WHITE,VERMELHO); }
  /** Chip/atalho: branco de verdade + borda azul ceu + texto escuro.
      Antes era azul clarinho sem borda sobre o fundo azul: "apagado, azul
      no azul, sem borda ao redor" (Su, atalhos do semanal na Falta). */
  Button botaoSuave(String s){ return botao(s,Color.WHITE,COR_TEXTO); }
  /** Flag da Su: chip pequeno com borda, legivel, sem azul no azul. */
  TextView chipFlag(String rotulo,boolean porFora){
    TextView t=texto(rotulo,14,porFora?0xFF8D5A00:COR_ESC,true);
    // lista limpa: flag e texto simples, sem caixinha em volta
    t.setPadding(0,dp(3),0,dp(3));
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
    lp.topMargin=dp(4); lp.bottomMargin=dp(2); t.setLayoutParams(lp);
    return t; }
  TextView chipTipoCompra(JSONObject r){
    String tipo=Estado.tipoCompra(r);
    String rotulo=Estado.flagTipo(tipo);
    if(Estado.TIPO_MISTA.equals(tipo))
      rotulo+=" · 🛒 "+Logica.fmt(Estado.mensalDaCompra(r))
        +" · 🧺 "+Logica.fmt(Estado.porForaDaCompra(r));
    return chipFlag(rotulo,Estado.TIPO_POR_FORA.equals(tipo)); }
  Button botaoLinha(Button b){ b.setTextSize(TAM_BOTAO_LINHA*escalaLetra()*escalaFonteCard());
    b.setPadding(dpCard(6),dpCard(8),dpCard(6),dpCard(8)); return b; }
  /** Acao pequena de detalhe aberto: respiro sem botao enorme
      ocupando a tela (print do estoque, Su 16/12/2026). */
  Button botaoDetalhe(String s){ Button b=botaoSecundario(s);
    b.setTextSize(15f*escalaLetra()*escalaFonteCard());
    b.setPadding(dp(10),dp(6),dp(10),dp(6)); return b; }
  LinearLayout.LayoutParams lpBotaoDetalhe(boolean primeiro){
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.WRAP_CONTENT,dp(40));
    if(!primeiro)lp.leftMargin=dp(8); return lp; }
  /** Acao do detalhe do estoque: pequena de verdade e repartindo a
      fileira por igual (print v1.64 da Su: botoes grandes em duas
      fileiras desalinhadas). Texto SEMPRE numa linha so, sem cortar:
      fonte um pouco menor e, quando a largura/fonte nao comporta os
      4 lado a lado (360 ou fonte grande), a fileira vira 2+2
      alinhado em vez de quebrar "- Usou" no meio do botao. */
  Button botaoAcaoEstoque(String s){ Button b=botaoSecundario(s);
    b.setTextSize(14f*escalaLetra()*escalaFonteCard());
    b.setSingleLine(true); b.setEllipsize(null); b.setMinHeight(dp(44));
    b.setPadding(dp(2),dp(4),dp(2),dp(4)); return b; }
  LinearLayout.LayoutParams lpAcaoEstoque(boolean primeiro){
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
      0,ViewGroup.LayoutParams.WRAP_CONTENT,1);
    if(!primeiro)lp.leftMargin=dp(6); return lp; }
  /** Fileira de acoes numa linha so, sem cortar texto (Receitas:
      "🏠 Jogar faltas" quebrava em 2 linhas): largura repartida
      pelo texto medido de cada botao e fonte encolhe o necessario
      pra caber na largura da tela, nunca reticencias/corte. */
  void fileiraUmaLinha(LinearLayout linha,Button... botoes){
    float densidade=getResources().getDisplayMetrics().density;
    float disponivel=(getResources().getConfiguration().screenWidthDp
      -48)*densidade;
    float[] medidos=new float[botoes.length]; float total=0;
    for(int k=0;k<botoes.length;k++){
      botoes[k].setSingleLine(true); botoes[k].setEllipsize(null);
      medidos[k]=botoes[k].getPaint()
        .measureText(botoes[k].getText().toString())+dp(16);
      total+=medidos[k]; }
    if(total>disponivel&&total>0){
      float fator=disponivel/total;
      for(Button b:botoes)b.setTextSize(
        android.util.TypedValue.COMPLEX_UNIT_PX,
        b.getTextSize()*fator); }
    for(int k=0;k<botoes.length;k++){
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
        0,dp(44),medidos[k]);
      if(k>0)lp.leftMargin=dp(6);
      linha.addView(botoes[k],lp); } }
  /** Os 4 botoes cabem lado a lado com o rotulo inteiro numa linha?
      Rotulo mais largo ("✏️ Editar") ~4,7em da fonte efetiva; a
      fileira perde 80dp de margens/recuo e 18dp de espacos. */
  boolean acoesEstoqueQuatroColunas(){
    float efetiva=escalaLetra()*escalaFonteCard()
      *getResources().getConfiguration().fontScale;
    int largura=getResources().getConfiguration().screenWidthDp;
    return largura>=118+248*efetiva; }
  /** Fileira(s) de acoes do estoque: todos lado a lado quando cabe,
      senao 2 por linha (2+2), sempre bordas alinhadas. */
  LinearLayout fileiraAcoesEstoque(int padTopo,int padBaixo,
      Button... botoes){
    LinearLayout caixa=new LinearLayout(this);
    caixa.setOrientation(LinearLayout.VERTICAL);
    caixa.setPadding(0,dp(padTopo),0,dp(padBaixo));
    // 5 botoes nunca numa fileira so (print v2.53: "Editar met..."
    // cortado): 3+2; 4 botoes 2+2; ate 3 lado a lado quando cabe.
    int colunas=botoes.length>3?(botoes.length+1)/2
      :acoesEstoqueQuatroColunas()?botoes.length:2;
    for(int i=0;i<botoes.length;i+=colunas){
      LinearLayout linha=new LinearLayout(this);
      linha.setOrientation(LinearLayout.HORIZONTAL);
      linha.setGravity(Gravity.CENTER_VERTICAL);
      if(i>0){ LinearLayout.LayoutParams lpLinha=
          new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT);
        lpLinha.topMargin=dp(6); linha.setLayoutParams(lpLinha); }
      for(int j=i;j<Math.min(i+colunas,botoes.length);j++)
        linha.addView(botoes[j],lpAcaoEstoque(j==i));
      caixa.addView(linha); }
    return caixa; }
  /** EAN so no detalhe aberto, discreto e uma vez: codigo invalido
      ou codigo interno da nota nunca aparece como EAN. */
  String eanDoItem(JSONObject o){
    if(o==null)return "";
    String ean=Logica.soDigitos(o.optString("codigoBarras",""));
    return Logica.eanValido(ean)?ean:""; }
  TextView textoEan(String ean){ TextView t=texto("EAN "+ean,13.5f,CINZA,false);
    t.setPadding(0,dp(3),0,0); return t; }
  void adicionarEan(LinearLayout caixa,JSONObject o){
    String ean=eanDoItem(o); if(!ean.isEmpty())caixa.addView(textoEan(ean)); }
  /** Texto de apoio padrao: 15sp cinza, em todas as telas. */
  TextView textoApoio(String s){ return texto(s,TAM_APOIO,CINZA,false); }
  /** Cabecalho de categoria padrao: maiusculas ESCURAS e fortes
      (Su no PC: "o nome das categorias, escure"), mesmo respiro. */
  TextView tituloCategoria(String cat){
    TextView t=textoSpec(cat,17,COR_CAT,true);
    t.setPadding(0,dpCard(16),0,dpCard(4)); return t; }
  // recolher categoria (Su: seletor "pra deixar OCULTO"): tocar no
  // nome do corredor oculta os itens dele, so o titulo fica; escolha
  // gravada por tela+categoria, tocar de novo mostra.
  boolean categoriaRecolhida(String cat){
    return prefs!=null&&prefs.getBoolean("recolhida_"+tela+"_"
      +Logica.semAcento(cat),false); }
  View tituloCategoriaRecolhivel(final String cat,int qtd){
    boolean recolhida=categoriaRecolhida(cat);
    LinearLayout linha=new LinearLayout(this);
    linha.setOrientation(LinearLayout.HORIZONTAL);
    linha.setGravity(Gravity.CENTER_VERTICAL);
    linha.setBackgroundColor(Color.WHITE); // opaco: sem fantasma rolando
    TextView t=tituloCategoria(cat
      +(recolhida?"  ·  "+qtd+" oculto"+(qtd==1?"":"s"):""));
    t.setContentDescription(cat+(recolhida?", oculta, toca na seta pra mostrar"
      :", toca na seta pra ocultar"));
    linha.addView(t,new LinearLayout.LayoutParams(
      0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
    // Su 17/12/2026: so a setinha, sem botao Ocultar/Mostrar enorme.
    // Area de toque continua confortavel (44dp) mesmo com a seta pequena.
    TextView seta=textoPrevia(recolhida?"▸":"▾",20,COR_CAT,true);
    seta.setGravity(Gravity.CENTER);
    seta.setContentDescription((recolhida?"Mostrar ":"Ocultar ")+cat);
    linha.addView(seta,new LinearLayout.LayoutParams(dp(44),dp(44)));
    linha.setClickable(true);
    linha.setOnClickListener(v->{ prefs.edit().putBoolean(
      "recolhida_"+tela+"_"+Logica.semAcento(cat),!recolhida).apply();
      desenhar(); });
    return linha; }
  boolean blocoOculto(){ return prefs!=null
    &&prefs.getBoolean("oculto_"+tela,false)
    &&!"comparativo".equals(tela)
    &&(Logica.opcoesOrdenacao(tela).length>0||"receitas".equals(tela)); }
  LinearLayout.LayoutParams alturaBotao(int alt,int topo){
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,dp(alt)); lp.topMargin=dp(topo); return lp; }

  /** Acao em pilula da previa aprovada (Lista/Comprei). */
  Button botaoAcaoPrevia(String rotulo,boolean comprei){
    Button b=new Button(this); b.setText(rotulo);
    b.setTextSize(14*escalaLetra()/Logica.LETRA_MEDIA);
    b.setTextColor(comprei?0xFF176B3A:0xFF245F86);
    b.setBackground(fundoBotao(comprei?0xFFE8F6EE:0xFFEEF6FC,99,0));
    b.setPadding(dp(11),dp(6),dp(11),dp(6)); b.setAllCaps(false);
    b.setMinWidth(0); b.setMinimumWidth(0); b.setMinHeight(0);
    b.setMinimumHeight(0); b.setSingleLine(true);
    b.setGravity(Gravity.CENTER); return b; }
  /** Quadradinho da lista (Su 17/12/2026): azul cheio quando
      clica = sobe pro carrinho no Cheguei; vazio = fica fora,
      anotado. Sem bandeirinha. */
  TextView botaoFlagCarrinho(final JSONObject i){
    boolean sel=Estado.flagCarrinho(i);
    TextView f=textoPrevia("",17,Color.WHITE,false);
    f.setGravity(Gravity.CENTER); f.setIncludeFontPadding(false);
    f.setBackground(fundoBotao(sel?COR:Color.WHITE,9,sel?0:BORDA_CARD));
    f.setContentDescription(sel
      ?"Desmarcar quadradinho de "+nome(i)+": sai do carrinho"
      :"Marcar quadradinho em "+nome(i)+": entra no carrinho");
    f.setOnClickListener(v->{ boolean novo=estado.alternarFlagCarrinho(i);
      mudou(); toast(novo?nome(i)+" entrou no carrinho 🛒"
        :nome(i)+" saiu do carrinho — continua anotado na lista"); });
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(38),dp(38));
    lp.rightMargin=dp(9); f.setLayoutParams(lp);
    return f; }
  View instrucaoFlag(){ return instrucaoFlag(tela); }
  View instrucaoFlag(String contexto){
    // instrucao uma vez so, curta, com a contagem (previa aprovada)
    int[] sel=estado.selecaoCarrinho(contexto);
    TextView t=texto("Marca o quadradinho do que vai ao carrinho.  "
      +sel[0]+" de "+sel[1]+" marcados",14.5f,CINZA,false);
    t.setPadding(0,dp(12),0,dp(2));
    return t; }
  /** Selo "comprar X" da lista: sugestao meta - tem (Su 18/12/2026).
      Meta completa = "já tem o bastante" apagadinho. */
  TextView seloComprarLista(JSONObject i){
    boolean completa=estado.metaCompletaLista(i);
    int comprar=estado.sugestaoCompraLista(i);
    TextView selo=texto(completa?"já tem o bastante"
      :"comprar "+comprar+(estado.unidadeSugestaoLista(i).startsWith("pacote")
        ?" "+estado.unidadeSugestaoLista(i):""),
      14.5f,completa?CINZA:COR_ESC,true);
    selo.setSingleLine(true); selo.setGravity(Gravity.END);
    if(!completa){ selo.setBackground(fundo(COR_SUAVE,99));
      selo.setPadding(dp(12),dp(5),dp(12),dp(5)); }
    return selo; }
  Button botaoPequeno(String s){ Button b=new Button(this); b.setText(s); b.setTextSize(14.5f*escalaLetra());
    b.setTextColor(COR_ESC); b.setBackground(fundoBotao(Color.WHITE,99,BORDA_CARD));
    b.setPadding(dp(10),dp(6),dp(10),dp(6)); b.setAllCaps(false);
    b.setMinWidth(0); b.setMinimumWidth(0); b.setMinHeight(0); b.setMinimumHeight(0); return b; }
  /** Confirmacao de exclusao PADRAO (previa aprovada 18/12/2026):
      "Excluir X?" + frase do que acontece, Cancelar a esquerda,
      Excluir vermelho nomeado a direita. Igual em lista, estoque
      e historico. Excluir do carrinho nao confirma: tem a faixa
      Desfazer aprovada. */
  void confirmarExclusao(String titulo,String consequencia,
      String rotuloExcluir,final Runnable acao){
    AlertDialog d=new AlertDialog.Builder(this)
      .setTitle(titulo).setMessage(consequencia)
      .setNegativeButton("Cancelar",null)
      .setPositiveButton(rotuloExcluir,(dd,w)->acao.run())
      .create();
    d.setOnShowListener(x->{ encolherBotoesDialogo(d);
      Button excluir=d.getButton(AlertDialog.BUTTON_POSITIVE);
      if(excluir!=null)excluir.setTextColor(VERMELHO);
      Button cancelar=d.getButton(AlertDialog.BUTTON_NEGATIVE);
      if(cancelar!=null)cancelar.setTextColor(COR_ESC); });
    mostrarModalOpaco(d); }
  /** Linha de menu em tamanho normal (previa aprovada): icone,
      nome, dica curta e seta — sem botao enorme. */
  void linhaMenu(LinearLayout caixa,String icone,String titulo,
      String dica,final Runnable acao,final AlertDialog[] dlg){
    LinearLayout linha=new LinearLayout(this);
    linha.setOrientation(LinearLayout.HORIZONTAL);
    linha.setGravity(Gravity.CENTER_VERTICAL);
    linha.setPadding(dp(4),dp(10),dp(4),dp(10));
    linha.setBackground(fundoLinha(Color.WHITE,true));
    linha.setClickable(true);
    linha.setContentDescription(titulo
      +(dica==null||dica.isEmpty()?"":". "+dica));
    TextView ico=textoPrevia(icone,20,COR_ESC,false);
    ico.setGravity(Gravity.CENTER); ico.setIncludeFontPadding(false);
    linha.addView(ico,new LinearLayout.LayoutParams(dp(38),
      ViewGroup.LayoutParams.WRAP_CONTENT));
    LinearLayout meio=new LinearLayout(this);
    meio.setOrientation(LinearLayout.VERTICAL);
    meio.addView(textoPrevia(titulo,17,COR_TEXTO,false));
    if(dica!=null&&!dica.isEmpty())
      meio.addView(textoPrevia(dica,14,0xFF52738C,false));
    linha.addView(meio,new LinearLayout.LayoutParams(0,
      ViewGroup.LayoutParams.WRAP_CONTENT,1));
    TextView seta=textoPrevia("›",22,0xFF9DB8CC,false);
    seta.setGravity(Gravity.CENTER);
    linha.addView(seta,new LinearLayout.LayoutParams(dp(28),
      ViewGroup.LayoutParams.WRAP_CONTENT));
    linha.setOnClickListener(v->{ if(dlg[0]!=null)dlg[0].dismiss();
      acao.run(); });
    caixa.addView(linha,new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT)); }
  /** Menu que abre de baixo (previa aprovada): folha branca com
      cantos de cima arredondados, titulo uma vez so, rolagem
      quando nao cabe. Margem lateral unica de 20. */
  void mostrarSheet(String titulo,LinearLayout caixa,
      AlertDialog[] dlg){
    LinearLayout folhaMenu=new LinearLayout(this);
    folhaMenu.setOrientation(LinearLayout.VERTICAL);
    folhaMenu.setPadding(dp(20),dp(10),dp(20),dp(18));
    View pegador=new View(this);
    pegador.setBackground(fundo(0xFFC9DEEE,99));
    LinearLayout.LayoutParams lpPeg=new LinearLayout.LayoutParams(dp(44),dp(5));
    lpPeg.gravity=Gravity.CENTER_HORIZONTAL; lpPeg.bottomMargin=dp(12);
    folhaMenu.addView(pegador,lpPeg);
    TextView tit=textoPrevia(titulo,20,COR_TEXTO,true);
    tit.setPadding(0,0,0,dp(8)); folhaMenu.addView(tit);
    ScrollView rolMenu=new ScrollView(this);
    rolMenu.setVerticalFadingEdgeEnabled(false);
    rolMenu.setOverScrollMode(View.OVER_SCROLL_NEVER);
    rolMenu.addView(caixa);
    folhaMenu.addView(rolMenu);
    dlg[0]=new AlertDialog.Builder(this).setView(folhaMenu).create();
    if(dlg[0].getWindow()!=null){
      GradientDrawable fundoSheet=new GradientDrawable();
      fundoSheet.setColor(Color.WHITE);
      fundoSheet.setCornerRadii(new float[]{dp(24),dp(24),dp(24),dp(24),0,0,0,0});
      dlg[0].getWindow().setBackgroundDrawable(fundoSheet);
      dlg[0].getWindow().setDimAmount(0.45f);
      dlg[0].getWindow().setGravity(Gravity.BOTTOM);
      dlg[0].getWindow().setLayout(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT); }
    dlg[0].setOnDismissListener(x->esconderTeclado());
    dlg[0].show(); }
  /** Espaco do quadradinho/check na linha Opcao B: nome comeca
      sempre na mesma margem (38 + 9), com ou sem quadradinho. */
  View espacoSlotLinha(){
    Space esp=new Space(this);
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(38),dp(38));
    lp.rightMargin=dp(9); esp.setLayoutParams(lp); return esp; }
  @Override protected void onCreate(Bundle b){ super.onCreate(b);
    prefs=getSharedPreferences("mercado",MODE_PRIVATE);
    String salvo=prefs.getString("estado",null);
    estado=salvo==null?Estado.listaBase():Estado.deJson(salvo);
    // TRAVAMENTO v2.4 (Su: "app travando, nem consegui ver"): a
    // sequencia de organizacao rodava INTEIRA a cada abertura e de
    // novo a cada redesenho da Semanal, na thread da tela. Agora roda
    // uma vez e carimba o estado; abertura seguinte vai direto pra tela.
    if(!estado.organizacaoAtual()){
      estado.deduplicar(); // corrige a lista dobrada da v1.1 no aparelho
      estado.garantirMarcasBase(); // marcas da nota de 13/12 (so preenche vazio)
      estado.garantirTipos(); // flag mensal x por fora nas compras antigas
      estado.garantirDescontos(); // desconto so discriminado; rateio desfeito (Su)
      estado.garantirMarcasNotas(); // marca/nome/EAN pelos codigos das notas nov/dez
      estado.garantirTamanhos(); // tamanho da embalagem da nota (500ml x 1,2L)
      estado.garantirAuditoriaEstoque(); // suco/marca unica + organizacao
      estado.garantirPapelRolos(); // papel higienico conta em rolos
      estado.marcarOrganizacaoAtual();
      salvarLocal(); }
    // compra QR arquivada pos-reset engolida pela lapide do reset
    // (novembro 17/12/2026): recupera do estado local e ja grava,
    // sincronizacao sobe sozinha sem ela recadastrar a nota
    if(estado.recuperarComprasReset()>0)salvarLocal();
    estado.receitas(); // garante a aba Receitas (exemplo editavel)
    tts=new TextToSpeech(this,st->{ if(st==TextToSpeech.SUCCESS)tts.setLanguage(new Locale("pt","BR")); });
    ultimoJson=estado.paraJson();
    ConferenciaReceiver.agendar(this);
    // NENHUMA caixinha de permissão na abertura (reclamação da Su: aparecia
    // toda hora). Aviso dia 30 se liga/desliga na tela Estoque do armário;
    // microfone se pede ao tocar em Falar com a Muse.
    if(getIntent()!=null&&"estoque".equals(getIntent().getStringExtra("abrir")))
      tela="estoque";
    montarTela(); sincronizar(false);
  }
  @Override protected void onResume(){ super.onResume(); sincronizar(false);
    // Voltou da tela de permissao do Android: instala sozinho, sem ela
    // precisar tocar em Atualizar de novo.
    if(aguardandoPermissaoInstalar&&apkPendenteInstalar!=null&&apkPendenteInstalar.exists()
        &&getPackageManager().canRequestPackageInstalls()){
      aguardandoPermissaoInstalar=false;
      handler.postDelayed(()->instalarApk(apkPendenteInstalar),400);
    } }
  @Override protected void onNewIntent(Intent intent){
    super.onNewIntent(intent); setIntent(intent);
    if(intent!=null&&"estoque".equals(intent.getStringExtra("abrir"))){
      tela="estoque"; desenhar(); }
  }
  @Override protected void onPause(){ super.onPause();
    // economia KV: debounce maior, mas sair do app nao atrasa o envio
    if(syncAgendado!=null){ handler.removeCallbacks(syncAgendado);
      syncAgendado=null; executarSyncSeLivre(); }
    if(dialogoApelido!=null&&dialogoApelido.isShowing())dialogoApelido.dismiss();
    // Saiu da tela/app: escuta para na hora, sem apito em segundo plano.
    boolean estavaMaosLivres=maosLivres; maosLivres=false; pararEscuta();
    if(estavaMaosLivres)montarTela(); }
  @Override protected void onDestroy(){ if(dialogoApelido!=null)dialogoApelido.dismiss();
    maosLivres=false; pararEscuta(); restaurarAudioApito();
    if(reconhecedor!=null)reconhecedor.destroy(); if(tts!=null)tts.shutdown(); super.onDestroy(); }

  /** Um aviso por vez: cancela o anterior e nao repete o mesmo texto
      em sequencia cobrindo Falar item/nav (video dela 17/12/2026). */
  void toast(String msg){
    long agora=System.currentTimeMillis();
    if(msg.equals(ultimoAviso)&&agora-ultimoAvisoEm<4000)return;
    ultimoAviso=msg; ultimoAvisoEm=agora;
    if(avisoAtual!=null)avisoAtual.cancel();
    avisoAtual=Toast.makeText(this,msg,Toast.LENGTH_SHORT);
    avisoAtual.show(); }
  /** Modal opaco (video v2.33): fundo branco solido, texto da tela
      atras nao atravessa o modal. */
  void esconderTeclado(){
    try{ android.view.inputmethod.InputMethodManager imm=
        (android.view.inputmethod.InputMethodManager)
        getSystemService(INPUT_METHOD_SERVICE);
      View foco=getCurrentFocus();
      if(imm!=null&&foco!=null)
        imm.hideSoftInputFromWindow(foco.getWindowToken(),0);
      if(foco!=null)foco.clearFocus(); }catch(Exception e){} }
  void mostrarModalOpaco(AlertDialog d){
    if(d.getWindow()!=null){
      d.getWindow().setBackgroundDrawable(fundo(Color.WHITE,24));
      d.getWindow().setDimAmount(0.45f); }
    d.setOnDismissListener(x->esconderTeclado());
    d.show(); }
  /** Aviso de voz mora na faixa da dica, sem toast sobreposto. */
  void avisoVoz(String msg){
    if(dicaMic==null){ toast(msg); return; }
    if(avisoAtual!=null)avisoAtual.cancel();
    final int geracao=++geracaoAvisoVoz;
    dicaMic.setText(msg); dicaMic.setTextColor(COR_ESC);
    dicaMic.setVisibility(View.VISIBLE);
    handler.postDelayed(()->{
      if(geracao==geracaoAvisoVoz)pintarBotaoMic(); },4500); }
  void salvarLocal(){ prefs.edit().putString("estado",estado.paraJson()).apply(); }
  void salvarLocal(String json){ prefs.edit().putString("estado",json).apply(); }
  void mudou(){ estado.tocar(); String atual=estado.paraJson();
    if(ultimoJson!=null&&!ultimoJson.equals(atual)){ pilhaDesfazer.push(ultimoJson);
      while(pilhaDesfazer.size()>20)pilhaDesfazer.removeLast(); }
    ultimoJson=atual; salvarLocal(atual); desenhar(); sincronizar(true); }
  void desfazerUltima(){ if(pilhaDesfazer.isEmpty()){
      Toast.makeText(this,"Nada pra desfazer",Toast.LENGTH_SHORT).show(); return; }
    estado=Estado.deJson(pilhaDesfazer.pop()); ultimoJson=estado.paraJson(); ultimoResumo=null;
    salvarLocal(); desenhar(); sincronizar(true);
    Toast.makeText(this,"Desfeito ↩",Toast.LENGTH_SHORT).show(); }

  boolean montarPendente=false;
  void montarTela(){
    if(segurandoMic){ montarPendente=true; return; }
    montarPendente=false;
    // TELAS MOSTRADAS A SU (v2.5) REPLICADAS NO NATIVO: folha branca
    // margem 10, raio 18 so no topo, padding 18/16, cabecalho DENTRO
    // da folha, nome do app centrado (correcao dela 17/12/2026),
    // titulo 30 + seletor + + redondo, abas em pilula, falar 62.
    FrameLayout quadro=new FrameLayout(this);
    GradientDrawable fundoCeu=new GradientDrawable(
      GradientDrawable.Orientation.TOP_BOTTOM,
      new int[]{0xFFD9EEFB,0xFFEAF6FD,0xFFEAF6FD});
    quadro.setBackground(fundoCeu);
    LinearLayout raiz=new LinearLayout(this); raiz.setOrientation(LinearLayout.VERTICAL);
    getWindow().setNavigationBarColor(Color.WHITE);
    if(android.os.Build.VERSION.SDK_INT>=27)
      getWindow().getDecorView().setSystemUiVisibility(
        View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    raiz.setOnApplyWindowInsetsListener((v,insets)->{
      v.setPadding(0,insets.getSystemWindowInsetTop(),0,
        insets.getSystemWindowInsetBottom());
      return insets; });
    // folha unica das telas mostradas: margem 10, raio 18 no topo
    LinearLayout folha=new LinearLayout(this);
    folha.setOrientation(LinearLayout.VERTICAL);
    GradientDrawable fundoFolha=new GradientDrawable();
    fundoFolha.setColor(Color.WHITE);
    fundoFolha.setCornerRadii(new float[]{dp(24),dp(24),dp(24),dp(24),0,0,0,0});
    folha.setBackground(fundoFolha);
    folha.setPadding(dp(20),dp(18),dp(20),0);
    folha.setClipChildren(true); folha.setClipToPadding(true);
    LinearLayout.LayoutParams lpFolha=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,0,1);
    lpFolha.setMargins(dp(10),dp(10),dp(10),0);
    // nome do app de volta pro centro (Su 17/12/2026), sem fileira
    LinearLayout linhaMarca=new LinearLayout(this);
    linhaMarca.setOrientation(LinearLayout.HORIZONTAL);
    linhaMarca.setGravity(Gravity.CENTER_VERTICAL);
    Space espMarca=new Space(this);
    linhaMarca.addView(espMarca,new LinearLayout.LayoutParams(dp(86),dp(42)));
    TextView nomeApp=textoPrevia("Anota Aí",22,COR_TEXTO,true);
    nomeApp.setGravity(Gravity.CENTER); nomeApp.setSingleLine(true);
    linhaMarca.addView(nomeApp,new LinearLayout.LayoutParams(
      0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
    Button btnConfig=new Button(this); btnConfig.setText("⚙ Config.");
    btnConfig.setTextSize(14); btnConfig.setSingleLine(true); btnConfig.setTextColor(0xFF39769F);
    btnConfig.setBackground(fundoBotao(Color.WHITE,99,BORDA_CARD));
    btnConfig.setAllCaps(false); btnConfig.setMinWidth(0);
    btnConfig.setMinimumWidth(0); btnConfig.setMinHeight(0);
    btnConfig.setMinimumHeight(0); btnConfig.setPadding(0,0,0,dp(2));
    btnConfig.setGravity(Gravity.CENTER);
    btnConfig.setContentDescription("Configurações");
    btnConfig.setOnClickListener(v->abrirConfiguracoes());
    linhaMarca.addView(btnConfig,new LinearLayout.LayoutParams(dp(86),dp(42)));
    folha.addView(linhaMarca);
    // topo: titulo grande da tela + seletor + botao + redondo
    LinearLayout cab=new LinearLayout(this); cab.setOrientation(LinearLayout.VERTICAL);
    cab.setBackgroundColor(Color.WHITE); cab.setClipChildren(true); cab.setClipToPadding(true);
    cab.setElevation(0); // sem sombra: fantasma sobre item rolando (video v2.39)
    cab.setPadding(0,dp(14),0,0);
    LinearLayout linhaTitulo=new LinearLayout(this); linhaTitulo.setOrientation(LinearLayout.HORIZONTAL);
    linhaTitulo.setGravity(Gravity.CENTER_VERTICAL);
    txtTotal=textoPrevia("",34,COR_TEXTO,true);
    txtTotal.setSingleLine(true);
    linhaTitulo.addView(txtTotal,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
    // UM seletor discreto (Su 17/12/2026: "nao gostei desse monte de
    // emojis na primeira linha"): ordenar/tamanho/ocultar/atualizar/
    // letra/desfazer/maos livres moram dentro dele, topo enxuto.
    btnSeletor=new Button(this); btnSeletor.setText("⇅ Opções");
    btnSeletor.setTextSize(14); btnSeletor.setSingleLine(true); btnSeletor.setTextColor(COR_ESC);
    btnSeletor.setBackground(fundoBotao(Color.WHITE,99,BORDA_CARD));
    btnSeletor.setAllCaps(false); btnSeletor.setMinWidth(0);
    btnSeletor.setMinimumWidth(0); btnSeletor.setMinHeight(0);
    btnSeletor.setMinimumHeight(0); btnSeletor.setPadding(0,0,0,dp(2));
    btnSeletor.setGravity(Gravity.CENTER);
    btnSeletor.setContentDescription("Seletor e opções da tela");
    btnSeletor.setOnClickListener(v->abrirSeletor());
    LinearLayout.LayoutParams lpSel=new LinearLayout.LayoutParams(dp(92),dp(44));
    lpSel.rightMargin=dp(10); linhaTitulo.addView(btnSeletor,lpSel);
    btnAdicionar=new Button(this); btnAdicionar.setText("+");
    btnAdicionar.setTextSize(28); btnAdicionar.setTextColor(Color.WHITE);
    btnAdicionar.setBackground(fundoBotao(COR,99,0)); btnAdicionar.setElevation(dp(3));
    btnAdicionar.setAllCaps(false); btnAdicionar.setMinWidth(0); btnAdicionar.setMinimumWidth(0);
    btnAdicionar.setMinHeight(0); btnAdicionar.setMinimumHeight(0);
    btnAdicionar.setPadding(0,0,0,dp(2)); btnAdicionar.setGravity(Gravity.CENTER);
    btnAdicionar.setContentDescription("Adicionar item");
    btnAdicionar.setOnClickListener(v->adicionarDigitando());
    linhaTitulo.addView(btnAdicionar,new LinearLayout.LayoutParams(dp(44),dp(44)));
    cab.addView(linhaTitulo);
    txtLimite=textoPrevia("",16,0xFF3F5F78,false);
    txtLimite.setSingleLine(false);
    txtLimite.setIncludeFontPadding(true);
    txtLimite.setPadding(0,dp(7),0,dp(2));
    cab.addView(txtLimite);
    txtSync=texto("",12.5f,COR_TEXTO_CAB,false);
    txtSync.setSingleLine(false);
    txtSync.setIncludeFontPadding(true);
    txtSync.setPadding(0,dp(2),0,dp(2));
    txtSync.setVisibility(View.GONE); // so aparece se der problema
    cab.addView(txtSync);
    barra=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
    barra.setMax(1000); barra.getProgressDrawable().setColorFilter(COR,PorterDuff.Mode.SRC_IN);
    LinearLayout.LayoutParams lpBarra=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(8));
    lpBarra.topMargin=dp(6); cab.addView(barra,lpBarra);
    folha.addView(cab);
    // LISTAS: Semanal / Mensal / Receitas em pilula (previa aprovada)
    barraListas=new LinearLayout(this);
    barraListas.setOrientation(LinearLayout.HORIZONTAL);
    barraListas.setBackgroundColor(Color.WHITE);
    barraListas.setElevation(0); // sem sombra sobre a lista rolando
    barraListas.setClipChildren(true); barraListas.setClipToPadding(true);
    barraListas.setPadding(0,dp(14),0,dp(10));
    String[][] listasOps={{"falta","Semanal"},{"lista","Mensal"},
      {"receitas","Receitas"}};
    botoesListas=new Button[listasOps.length];
    for(int k=0;k<listasOps.length;k++){
      final String destino=listasOps[k][0];
      Button b=new Button(this); b.setText(listasOps[k][1]);
      b.setTextSize(16*escalaLetra()/Logica.LETRA_MEDIA); b.setAllCaps(false);
      b.setMinWidth(0); b.setMinimumWidth(0); b.setMinHeight(0); b.setMinimumHeight(0);
      b.setPadding(dp(17),dp(10),dp(17),dp(10)); b.setGravity(Gravity.CENTER);
      b.setOnClickListener(v->{ if(!destino.equals(tela))pararMaosLivresAoTrocarTela();
        tela=destino; ultimaLista=destino;
        desenhar(); });
      botoesListas[k]=b;
      if(k>0){ Space spL=new Space(this);
        barraListas.addView(spL,new LinearLayout.LayoutParams(dp(8),1)); }
      barraListas.addView(b,new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT)); }
    LinearLayout.LayoutParams lpAbas=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
    folha.addView(barraListas,lpAbas);
    // busca: filtra enquanto digita, sem botao; campo persistente pra nao perder o foco
    LinearLayout linhaBusca=new LinearLayout(this); linhaBusca.setOrientation(LinearLayout.HORIZONTAL);
    linhaBusca.setBackgroundColor(Color.WHITE);
    linhaBusca.setPadding(0,dp(8),0,dp(8)); linhaBusca.setGravity(Gravity.CENTER_VERTICAL);
    final EditText campoBusca=campo("🔎 Buscar item na lista",busca,InputType.TYPE_CLASS_TEXT);
    campoBusca.setTextSize(17*escalaLetra()); campoBusca.setSingleLine(true);
    campoBusca.addTextChangedListener(new TextWatcher(){
      public void beforeTextChanged(CharSequence c,int a,int b,int d){}
      public void onTextChanged(CharSequence c,int a,int b,int d){}
      public void afterTextChanged(Editable e){ String nova=e.toString().trim();
        if(!nova.equals(busca)){ busca=nova; if("lista".equals(tela))desenhar(); } } });
    linhaBusca.addView(campoBusca,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
    barraBusca=linhaBusca; folha.addView(linhaBusca);
    // filtro do Historico FIXO fora da rolagem
    barraHistorico=new LinearLayout(this);
    barraHistorico.setOrientation(LinearLayout.VERTICAL);
    barraHistorico.setBackgroundColor(Color.WHITE);
    barraHistorico.setPadding(0,dp(8),0,dp(8));
    barraHistorico.setVisibility(View.GONE);
    folha.addView(barraHistorico);
    // folha branca unica sobre o fundo azul clarinho. Respiro final
    // grande (conteudo + espacador no desenhar): o falar flutuante
    // NUNCA cobre o ultimo item, nem em lista longa/fonte grande.
    ScrollView rol=new ScrollView(this);
    rolagemPrincipal=rol;
    rol.setPadding(0,0,0,0); rol.setClipToPadding(true);
    rol.setClipChildren(true); rol.setBackgroundColor(Color.WHITE);
    // rolagem limpa, sem fantasma: sem fading edge, sem overscroll
    // brilhando e sem barra de rolagem por cima da quantidade
    rol.setVerticalFadingEdgeEnabled(false);
    rol.setHorizontalFadingEdgeEnabled(false);
    rol.setOverScrollMode(View.OVER_SCROLL_NEVER);
    rol.setVerticalScrollBarEnabled(false);
    rol.setScrollbarFadingEnabled(true);
    conteudo=new LinearLayout(this);
    conteudo.setOrientation(LinearLayout.VERTICAL);
    conteudo.setClipChildren(true); conteudo.setClipToPadding(true);
    conteudo.setBackgroundColor(Color.WHITE);
    conteudo.setPadding(0,dp(12),0,dp(24));
    rol.addView(conteudo,new ViewGroup.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
    folha.addView(rol,new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,0,1));
    raiz.addView(folha,lpFolha);
    // gravacao travada (toque no falar): Enviar anota, Cancelar descarta
    linhaEnviarMic=new LinearLayout(this); linhaEnviarMic.setOrientation(LinearLayout.HORIZONTAL);
    linhaEnviarMic.setPadding(dp(16),dp(6),dp(16),dp(6));
    linhaEnviarMic.setBackgroundColor(0xFFEAF6FD);
    Button btnCancelarMic=botao("✕ Cancelar",Color.WHITE,VERMELHO);
    btnCancelarMic.setTextSize(17*escalaLetra());
    btnCancelarMic.setOnClickListener(v->cancelarGravacao());
    btnEnviarMic=botao("➤ Enviar",COR,Color.WHITE);
    btnEnviarMic.setTextSize(17*escalaLetra());
    btnEnviarMic.setOnClickListener(v->enviarGravacao());
    linhaEnviarMic.addView(btnCancelarMic,new LinearLayout.LayoutParams(0,dp(50),1f));
    Space spEnv=new Space(this); linhaEnviarMic.addView(spEnv,new LinearLayout.LayoutParams(dp(8),1));
    linhaEnviarMic.addView(btnEnviarMic,new LinearLayout.LayoutParams(0,dp(50),1.4f));
    linhaEnviarMic.setVisibility(micTravado?View.VISIBLE:View.GONE);
    raiz.addView(linhaEnviarMic);
    TextView dica=texto(maosLivres
      ?"🙌 Escutando… fala “Muse, …” comando após comando"
      :"Toca no microfone e fala — ou segura e solta pra anotar 🎤",
      14,maosLivres?COR_ESC:CINZA,maosLivres);
    dica.setGravity(Gravity.CENTER);
    dica.setPadding(dp(16),dp(2),dp(16),dp(4));
    dica.setBackgroundColor(0xFFEAF6FD);
    dicaMic=dica; dica.setVisibility((maosLivres||modoCompras)
      ?View.VISIBLE:View.GONE); raiz.addView(dica);
    // Cancelar nota / Subir nota FIXOS embaixo na conferencia do
    // QR (previa aprovada): visiveis sem rolar a nota inteira
    barraAcoesQr=new LinearLayout(this);
    barraAcoesQr.setOrientation(LinearLayout.HORIZONTAL);
    barraAcoesQr.setPadding(dp(20),dp(10),dp(20),dp(10));
    barraAcoesQr.setBackgroundColor(Color.WHITE);
    btnCancelarNota=botaoSecundario("✕ Cancelar nota");
    btnCancelarNota.setTextColor(VERMELHO);
    btnCancelarNota.setOnClickListener(v->cancelarNota());
    btnSubirNota=botaoPrimario("✓ Subir nota");
    barraAcoesQr.addView(btnCancelarNota,
      new LinearLayout.LayoutParams(0,dp(54),1));
    Space espQr=new Space(this);
    barraAcoesQr.addView(espQr,new LinearLayout.LayoutParams(dp(10),1));
    barraAcoesQr.addView(btnSubirNota,
      new LinearLayout.LayoutParams(0,dp(54),1));
    barraAcoesQr.setVisibility(View.GONE);
    raiz.addView(barraAcoesQr);
    // navegacao inferior da previa: icone + nome, ativa em pilula
    LinearLayout nav=new LinearLayout(this); nav.setOrientation(LinearLayout.HORIZONTAL);
    nav.setBackgroundColor(Color.WHITE);
    nav.setPadding(dp(4),dp(8),dp(4),dp(12));
    String[][] navOps={{"📋","Listas"},{"🛒","Carrinho"},{"📦","Estoque"},
      {"🕘","Histórico"},{"📈","Comparativo"}};
    String[] navDestinos={null,"carrinho","estoque","historico","comparativo"};
    abasNav=new LinearLayout[5];
    for(int k=0;k<5;k++){
      final String destino=navDestinos[k];
      LinearLayout itemNav=new LinearLayout(this);
      itemNav.setOrientation(LinearLayout.VERTICAL);
      itemNav.setGravity(Gravity.CENTER);
      itemNav.setClickable(true);
      itemNav.setContentDescription(navOps[k][1]);
      TextView icNav=textoPrevia(navOps[k][0],20,CINZA,false);
      icNav.setGravity(Gravity.CENTER); icNav.setIncludeFontPadding(false);
      TextView txNav=textoPrevia(navOps[k][1],14,CINZA,false);
      txNav.setGravity(Gravity.CENTER); txNav.setIncludeFontPadding(false);
      txNav.setSingleLine(true);
      txNav.setPadding(0,dp(3),0,0);
      itemNav.addView(icNav); itemNav.addView(txNav);
      itemNav.setOnClickListener(v->{ String nova=destino==null
          ?Logica.destinoListas(ultimaLista):destino;
        if(!nova.equals(tela))pararMaosLivresAoTrocarTela(); tela=nova;
        desenhar(); });
      abasNav[k]=itemNav;
      LinearLayout.LayoutParams lpNav=new LinearLayout.LayoutParams(0,dp(56),1f);
      if(k>0)lpNav.leftMargin=dp(2);
      nav.addView(itemNav,lpNav); }
    View divisorNav=new View(this); divisorNav.setBackgroundColor(0xFFE3EDF5);
    raiz.addView(divisorNav,new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,Math.max(1,dp(1))));
    raiz.addView(nav);
    quadro.addView(raiz,new FrameLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT));
    // falar redondo flutuante: segura e fala, solta e anota;
    // toque curto trava a gravacao (Enviar/Cancelar acima da nav)
    Button mic=new Button(this);
    mic.setText("🎤"); mic.setTextSize(28); mic.setTextColor(Color.WHITE);
    mic.setAllCaps(false); mic.setMinWidth(0); mic.setMinimumWidth(0);
    mic.setMinHeight(0); mic.setMinimumHeight(0); mic.setPadding(0,0,0,0);
    mic.setGravity(Gravity.CENTER);
    mic.setContentDescription("Falar com a Muse: segura e fala, solta pra anotar; toque trava a gravação");
    btnMic=mic; pintarBotaoMic();
    mic.setOnTouchListener((v,ev)->{
      if(v.getParent()!=null)
        v.getParent().requestDisallowInterceptTouchEvent(true);
      String acao=Logica.acaoToqueMic(ev.getActionMasked());
      if("apertar".equals(acao)){ v.setPressed(true); apertarMic(); }
      else if("soltar".equals(acao)){ v.setPressed(false); soltarMic(); }
      return true; });
    faixaMic=new LinearLayout(this);
    faixaMic.setOrientation(LinearLayout.HORIZONTAL);
    faixaMic.setGravity(Gravity.CENTER_VERTICAL|Gravity.END);
    faixaMic.setPadding(dp(16),dp(4),dp(20),dp(4));
    faixaMic.setBackgroundColor(Color.WHITE);
    // Etiqueta mora no Carrinho (acoesCarrinho), uma casa so:
    // sem duplicar na faixa do microfone (previa aprovada)
    btnMaosLivres=botaoSecundario(maosLivres
      ?"■ Parar mãos livres":"🙌 Mãos livres");
    btnMaosLivres.setTextSize(14*escalaLetra());
    // ligar maos livres e no Carrinho; fora dele a faixa so
    // mostra o Parar quando ja esta ligado
    btnMaosLivres.setVisibility(maosLivres?View.VISIBLE:View.GONE);
    btnMaosLivres.setOnClickListener(v->alternarMaosLivres());
    faixaMic.addView(btnMaosLivres,new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.WRAP_CONTENT,dp(44)));
    Space spMaos=new Space(this);
    faixaMic.addView(spMaos,new LinearLayout.LayoutParams(dp(8),1));
    rotuloMic=textoPrevia("Falar item",15,0xFF3F5F78,true);
    rotuloMic.setSingleLine(true);
    rotuloMic.setPadding(dp(6),0,dp(10),0);
    faixaMic.addView(rotuloMic);
    faixaMic.addView(mic,new LinearLayout.LayoutParams(dp(60),dp(60)));
    // faixa do mic entra ANTES da nav: a rolagem termina acima dela
    raiz.addView(faixaMic,raiz.getChildCount()-2);
    setContentView(quadro); desenhar();
  }

  void mostrarSync(String msg,boolean problema){
    if(txtSync==null)return;
    txtSync.setText(msg);
    txtSync.setVisibility(problema?View.VISIBLE:View.GONE); }
  void alternarLetra(){
    float nova=Logica.proximaEscalaLetra(escalaLetra());
    prefs.edit().putFloat("escalaLetra",nova)
      .putBoolean("letraEscolhida",true).apply();
    escalaLetraCache=nova; montarTela();
    Toast.makeText(this,"Letra: "+Logica.rotuloLetra(nova),
      Toast.LENGTH_SHORT).show(); }
  void alternarVoz(){ boolean novo=!prefs.getBoolean("tts",false);
    prefs.edit().putBoolean("tts",novo).apply();
    Toast.makeText(this,novo?"Confirmação falada ligada"
      :"Confirmação falada desligada",Toast.LENGTH_SHORT).show(); }
  void alternarMaosLivres(){
    if(!maosLivres){
      new AlertDialog.Builder(this).setTitle("🙌 Modo mercado mãos-livres")
        .setMessage("Escuto comando após comando, sem apito. Fala começando com “Muse”.\n\n⚠ Gasta bateria enquanto estiver ligado. Se ficar em silêncio, desligo sozinho.")
        .setPositiveButton("Ligar e escutar",(d,w)->{ maosLivres=true; montarTela(); pedirMicrofone(true); })
        .setNegativeButton("Cancelar",null).show();
    } else { maosLivres=false; pararEscuta(); montarTela();
      avisoVoz("Mãos livres desligado. Toca em Falar item, fala e toca Enviar."); } }
  /** Titulo de grupo nas Configuracoes (linha normal, sem
      botao enorme — previa aprovada 18/12/2026). */
  void grupoMenu(LinearLayout caixa,String titulo){
    TextView t=textoSpec(titulo,14,COR_ESC,true);
    t.setPadding(dp(4),dp(16),dp(4),dp(2));
    caixa.addView(t); }
  void abrirSeletor(){
    LinearLayout caixa=new LinearLayout(this);
    caixa.setOrientation(LinearLayout.VERTICAL);
    AlertDialog[] dlg=new AlertDialog[1];
    if("falta".equals(tela)||"lista".equals(tela)){
      // Menu Opcoes enxuto (previa aprovada): 4 linhas, abre de
      // baixo, uma casa por acao. Ordenar/tamanho/busca/pre-lista
      // moram em Configuracoes; QR no Historico, Etiqueta e Maos
      // livres no Carrinho, Limite no painel do Carrinho.
      final String contexto=tela;
      String local=estado.localCompra();
      linhaMenu(caixa,"↗","Compartilhar lista",
        "manda a lista pra outra pessoa",
        this::abrirCompartilharFamilia,dlg);
      linhaMenu(caixa,"⧉","Copiar lista em texto",
        "pra colar onde quiser",
        ()->copiarListaTexto(contexto),dlg);
      linhaMenu(caixa,"📖","Catálogo de itens",
        "tudo que você já anotou um dia",
        ()->abrirCatalogo(contexto),dlg);
      linhaMenu(caixa,"📍","Local do mercado",
        local.isEmpty()?"qual mercado está valendo"
          :"valendo: "+nomeTxt(local),
        this::editarLocal,dlg);
      TextView notaCasa=textoPrevia(
        "Cada ação num lugar só: Ler QR fica no Histórico · "
        +"Etiqueta e Mãos livres no Carrinho · Limite no painel "
        +"do Carrinho.",14,0xFF245F86,false);
      notaCasa.setBackground(fundo(COR_SUAVE,14));
      notaCasa.setPadding(dp(14),dp(11),dp(14),dp(11));
      LinearLayout.LayoutParams lpNota=new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT);
      lpNota.topMargin=dp(12); caixa.addView(notaCasa,lpNota);
      mostrarSheet("Opções da lista",caixa,dlg);
      return; }
    // Receitas: mesmos ajustes de antes, em linha normal
    linhaMenu(caixa,"▦","Tamanho da lista",
      Logica.rotuloTamanhoCard(tamanhoCard()),
      this::escolherTamanhoCard,dlg);
    linhaMenu(caixa,blocoOculto()?"👁":"🙈",
      blocoOculto()?"Mostrar o bloco":"Ocultar o bloco","",
      ()->{ prefs.edit().putBoolean("oculto_"+tela,!blocoOculto()).apply();
        desenhar(); },dlg);
    mostrarSheet("Opções",caixa,dlg);
  }

  /** Configuracoes (engrenagem da previa aprovada): casa propria do
      que estava espalhado no seletor — App, Voz, Compra e Avisos,
      agrupado e rotulado. Reaproveita as funcoes existentes. */
  void abrirConfiguracoes(){
    LinearLayout caixa=new LinearLayout(this);
    caixa.setOrientation(LinearLayout.VERTICAL);
    AlertDialog[] dlg=new AlertDialog[1];
    grupoMenu(caixa,"Aparência");
    linhaMenu(caixa,"A","Tamanho da letra",
      Logica.rotuloLetra(escalaLetra()),this::alternarLetra,dlg);
    linhaMenu(caixa,"▦","Tamanho da lista",
      Logica.rotuloTamanhoCard(tamanhoCard()),
      this::escolherTamanhoCard,dlg);
    if(Logica.opcoesOrdenacao(tela).length>0)
      linhaMenu(caixa,"⇅","Ordenar esta tela",
        Logica.rotuloOrdenacao(tela,ordenacaoAtual())
          .replaceAll("^[^A-Za-zÀ-ÿ]+",""),
        this::escolherOrdenacao,dlg);
    if((Logica.opcoesOrdenacao(tela).length>0||"receitas".equals(tela))
        &&!"comparativo".equals(tela))
      linhaMenu(caixa,blocoOculto()?"👁":"🙈",
        blocoOculto()?"Mostrar o bloco":"Ocultar o bloco","",
        ()->{ prefs.edit().putBoolean("oculto_"+tela,!blocoOculto()).apply();
          desenhar(); },dlg);
    if("lista".equals(tela)){
      grupoMenu(caixa,"Lista mensal");
      linhaMenu(caixa,"🔎",buscaAberta?"Fechar busca":"Buscar item",
        "filtra a lista enquanto digita",
        ()->{ buscaAberta=!buscaAberta;
          if(!buscaAberta)busca=""; desenhar(); },dlg);
      JSONObject pre=estado.preLista();
      boolean prePendente=pre!=null&&"pendente".equals(pre.optString("status"));
      linhaMenu(caixa,"📋",prePendente?"Revisar pré-lista"
          :"Pré-lista de "+nomeMesSeguinte(),
        "monta a lista do mês que vem pelo armário",
        ()->{ JSONObject atual=estado.preLista();
          if(atual==null||!"pendente".equals(atual.optString("status"))
              ||!"mensal".equals(atual.optString("fonte")))
            estado.gerarPreLista();
          tela="prelista"; mudou(); },dlg);
      linhaMenu(caixa,"+","Item infiltrado",
        "entrou na compra sem estar na lista",
        ()->novoItemManual(true),dlg);
    }
    if("falta".equals(tela)){
      grupoMenu(caixa,"Lista semanal");
      linhaMenu(caixa,"🛒","Jogar tudo na lista mensal",
        "passa a Semanal inteira pra Mensal",
        this::jogarTudoFaltaNaLista,dlg);
    }
    grupoMenu(caixa,"App");
    linhaMenu(caixa,"⬆","Atualizar o app","versão "+versaoAtualNome(),
      this::verificarAtualizacao,dlg);
    linhaMenu(caixa,"↩","Desfazer última ação","",
      this::desfazerUltima,dlg);
    linhaMenu(caixa,"⧉","Guardar cópia do histórico",
      "CSV ou JSON, pra backup",this::exportarHistorico,dlg);
    grupoMenu(caixa,"Voz e avisos");
    linhaMenu(caixa,prefs.getBoolean("tts",false)?"🔊":"🔇",
      "Confirmação falada",
      prefs.getBoolean("tts",false)?"ligada — fala \u201cAnotado.\u201d":"desligada",
      this::alternarVoz,dlg);
    boolean avisoLigado="ligado".equals(Logica.estadoAvisoDia30(
      prefs.getString("avisoDia30Escolha",null),
      android.os.Build.VERSION.SDK_INT<33||checkSelfPermission(
        Manifest.permission.POST_NOTIFICATIONS)
        ==PackageManager.PERMISSION_GRANTED,
      android.os.Build.VERSION.SDK_INT));
    linhaMenu(caixa,avisoLigado?"🔔":"🔕","Aviso dia 30",
      avisoLigado?"ligado às "+prefs.getInt("horaConferencia",10)+"h"
        :"desligado",this::alternarAvisoDia30,dlg);
    mostrarSheet("Configurações",caixa,dlg); }
  /** Compartilhar com a familia: envia a lista atual em texto pelo
      compartilhamento do Android (WhatsApp etc.), com total e
      divisao quando ela informar. Sem prometer tempo real. */
  /** Linhas da lista em texto (compartilhar/copiar): item e
      quantidade sugerida, sem marca nem valor — igual a lista. */
  java.util.List<String> linhasListaTexto(boolean mensal){
    java.util.List<String> linhas=new ArrayList<>();
    if(mensal){
      JSONArray itensComp=estado.itens();
      for(int k=0;k<itensComp.length();k++){
        JSONObject i=itensComp.optJSONObject(k);
        if(i==null||i.optBoolean("excluido")||Estado.itemSemanal(i)
            ||"faltante".equals(i.optString("status")))continue;
        linhas.add(("peguei".equals(i.optString("status"))?"✓ ":"")
          +Logica.emojiItem(nome(i),i.optString("categoria","Outros"))
          +" "+nome(i)+" — "+Logica.rotuloQuantidade(
            estado.quantidadeComprarItem(i),i.optString("unidade","un"))); }
    } else {
      JSONArray faltas=estado.faltas();
      for(int k=0;k<faltas.length();k++){ JSONObject f=faltas.optJSONObject(k);
        if(f!=null&&!f.optBoolean("excluido"))
          linhas.add(Logica.emojiItem(nome(f),f.optString("categoria","Outros"))
            +" "+nome(f)+" — "+Logica.rotuloQuantidade(f.optInt("qtd",1),
              f.optString("unidade","un"))); } }
    return linhas; }
  /** Copiar lista em texto (previa aprovada, no lugar de
      "Exportar"): cola onde quiser, sem jargao. */
  void copiarListaTexto(String contexto){
    boolean mensal="lista".equals(contexto);
    java.util.List<String> linhas=linhasListaTexto(mensal);
    if(linhas.isEmpty()){
      toast("Lista vazia: adiciona um item antes de copiar."); return; }
    StringBuilder textoCopiar=new StringBuilder();
    textoCopiar.append(mensal?"Lista mensal":"Lista semanal").append("\n");
    for(String l:linhas)textoCopiar.append("• ").append(l).append("\n");
    android.content.ClipboardManager clip=
      (android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
    if(clip!=null)clip.setPrimaryClip(
      android.content.ClipData.newPlainText("Lista de compras",
        textoCopiar.toString().trim()));
    toast("Lista copiada em texto ✓ — cola onde quiser"); }
  void abrirCompartilharFamilia(){
    boolean mensal="lista".equals(tela)
      ||(!"falta".equals(tela)&&"lista".equals(ultimaLista));
    java.util.List<String> linhas=linhasListaTexto(mensal);
    LinearLayout form=new LinearLayout(this);
    form.setOrientation(LinearLayout.VERTICAL);
    form.setPadding(dp(20),dp(6),dp(20),dp(6));
    TextView explica=textoApoio(linhas.isEmpty()
      ?"A lista está vazia. Adiciona os itens e compartilha."
      :"Manda a lista "+(mensal?"mensal":"semanal")
        +" em texto pra família. Se for dividir "
        +"uma compra ou evento, põe o total e quantas pessoas.");
    form.addView(explica);
    form.addView(rotuloCampo("Nome da compra ou evento (opcional)"));
    final EditText campoTitulo=campo("Ex.: Churrasco de domingo","",
      InputType.TYPE_CLASS_TEXT);
    form.addView(campoTitulo);
    form.addView(rotuloCampo("Total da compra (R$, opcional)"));
    long carrinho=estado.totalCarrinho(mensal?"lista":"falta");
    if(carrinho<=0)carrinho=estado.estimativaLista(
      mensal?"lista":"falta")[0];
    final EditText campoTotal=campoDinheiro("Total (R$)",carrinho);
    form.addView(campoTotal);
    form.addView(rotuloCampo("Dividir por quantas pessoas?"));
    final EditText campoPessoas=campo("Pessoas","",
      InputType.TYPE_CLASS_NUMBER);
    form.addView(campoPessoas);
    AlertDialog dlg=new AlertDialog.Builder(this)
      .setTitle("Compartilhar lista").setView(form)
      .setPositiveButton("Compartilhar",null)
      .setNegativeButton("Cancelar",null).create();
    dlg.setOnShowListener(d->dlg.getButton(AlertDialog.BUTTON_POSITIVE)
      .setOnClickListener(v->{
        if(linhas.isEmpty()){ toast("Lista vazia: adiciona um item antes de compartilhar."); return; }
        long total=Logica.parsePrecoDigitado(campoTotal.getText().toString());
        int pessoas=0;
        try{ pessoas=Integer.parseInt(
          campoPessoas.getText().toString().trim()); }catch(Exception e){}
        if(pessoas<0||pessoas>100){ toast("Quantas pessoas? Põe um número de 1 a 100."); return; }
        if(pessoas>1&&total<=0){ toast("Pra dividir, põe o total da compra."); return; }
        String textoComp=Logica.textoCompartilharFamilia(
          campoTitulo.getText().toString(),linhas,total,pessoas);
        Intent enviar=new Intent(Intent.ACTION_SEND);
        enviar.setType("text/plain");
        enviar.putExtra(Intent.EXTRA_SUBJECT,"Lista de compras");
        enviar.putExtra(Intent.EXTRA_TEXT,textoComp);
        dlg.dismiss();
        startActivity(Intent.createChooser(enviar,
          "Compartilhar lista")); }));
    dlg.show(); }
  void jogarTudoFaltaNaLista(){
    JSONArray fs=estado.faltas(); int n=0;
    for(int k=0;k<fs.length();k++){ JSONObject f=fs.optJSONObject(k);
      if(f!=null&&!f.optBoolean("excluido")
          &&!"receita".equals(f.optString("origem"))){
        estado.jogarFaltaNaLista(f); n++; } }
    tela="lista"; ultimaLista="lista"; mudou();
    Toast.makeText(this,plural(n,"item","itens")
      +" da falta entraram na lista do mercado",
      Toast.LENGTH_LONG).show(); }
  String ordenacaoAtual(){ return Logica.ordenacaoValida(tela,
    prefs==null?null:prefs.getString("ordenacao_"+tela,null)); }
  void escolherOrdenacao(){
    final String[][] ops=Logica.opcoesOrdenacao(tela);
    if(ops.length==0)return;
    String atual=ordenacaoAtual(); int sel=0;
    String[] rotulos=new String[ops.length];
    for(int k=0;k<ops.length;k++){ rotulos[k]=ops[k][1];
      if(ops[k][0].equals(atual))sel=k; }
    new AlertDialog.Builder(this).setTitle("⇅ Ordenar por")
      .setSingleChoiceItems(rotulos,sel,(d,w)->{
        prefs.edit().putString("ordenacao_"+tela,ops[w][0]).apply();
        d.dismiss(); desenhar(); })
      .setNegativeButton("Cancelar",null).show(); }
  void escolherTamanhoCard(){
    final String[][] ops=Logica.opcoesTamanhoCard();
    String atual=tamanhoCard(); int sel=1;
    String[] rotulos=new String[ops.length];
    for(int k=0;k<ops.length;k++){ rotulos[k]=ops[k][1];
      if(ops[k][0].equals(atual))sel=k; }
    new AlertDialog.Builder(this).setTitle("▦ Tamanho da lista")
      .setSingleChoiceItems(rotulos,sel,(d,w)->{
        prefs.edit().putString("tamanhoCard",ops[w][0]).apply(); tamanhoCardCache=ops[w][0];
        d.dismiss(); desenhar(); })
      .setNegativeButton("Cancelar",null).show(); }
  int compararNome(JSONObject a,JSONObject b){
    return Logica.semAcento(a.optString("nome"))
      .compareTo(Logica.semAcento(b.optString("nome"))); }
  int compararCategoriaNome(JSONObject a,JSONObject b){
    int ca=Estado.ordemCategoria(a.optString("categoria","Outros"));
    int cb=Estado.ordemCategoria(b.optString("categoria","Outros"));
    if(ca!=cb)return Integer.compare(ca,cb);
    return compararNome(a,b); }
  /** Preco pago cada do item do estoque (maior entre as marcas com
      preco); sem preco conhecido = -1, vai pro fim. */
  // precos do armario numa passada so por redesenho (toque rapido):
  // mapa montado no inicio de desenharEstoque, consultado por card
  Map<String,long[]> precosEstoqueAtual=null;
  long[] precoInfoEstoque(String nome,String marca){
    if(precosEstoqueAtual!=null)
      return estado.precoEstoqueDoMapa(precosEstoqueAtual,nome,marca);
    return estado.ultimoPrecoEstoque(nome,marca); }
  long precoEstoque(JSONObject i){
    long melhor=-1; JSONArray vs=Estado.variantesEstoque(i);
    for(int k=0;k<vs.length();k++){ JSONObject v=vs.optJSONObject(k);
      if(v==null||v.optBoolean("excluido"))continue;
      long p=precoInfoEstoque(i.optString("nome"),
        Logica.marcaPadrao(v.optString("marca","")))[0];
      if(p>melhor)melhor=p; }
    if(melhor<0)melhor=precoInfoEstoque(i.optString("nome"),"")[0];
    return melhor; }
  String contextoCompraAtual(){
    if("carrinho".equals(tela))return listaComprando;
    if(modoCompras)return listaComprando;
    if("falta".equals(tela)||"lista".equals(tela))return tela;
    return ultimaLista; }
  Button botaoCheguei(String contexto){
    boolean comprandoAqui=modoCompras&&contexto.equals(listaComprando);
    int[] sel=estado.selecaoCarrinho(contexto);
    Button b=botaoPrimario(comprandoAqui?"✓ Terminei — conferir no caixa"
      :sel[0]==0
        ?"🛒 Cheguei no mercado\ncompra livre, sem lista — espelho do caixa"
        :"🛒 Cheguei no mercado   "+sel[0]+" de "+sel[1]
          +"\nsubir os "+sel[0]+" selecionados");
    b.setSingleLine(false); b.setEllipsize(null);
    b.setPadding(dp(14),dp(10),dp(14),dp(10));
    b.setTextSize(16*escalaLetra()/Logica.LETRA_MEDIA);
    b.setBackground(fundoBotao(comprandoAqui?0xFF1B7A43:COR,15,0));
    b.setElevation(dp(3));
    b.setOnClickListener(v->{
      if(comprandoAqui)terminarModoCompras();
      else { // Cheguei desvinculado da lista (Su 18/12/2026):
        // sem selecionado = compra livre; com selecionado sobe a lista
        listaComprando=estado.selecaoCarrinho(contexto)[0]==0
          &&estado.progressoCarrinho(contexto)[0]==0?"livre":contexto;
        if(!"livre".equals(listaComprando))ultimaLista=contexto;
        tela="carrinho"; iniciarModoCompras(); } });
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,
      ViewGroup.LayoutParams.WRAP_CONTENT);
    lp.topMargin=dp(14); lp.bottomMargin=dp(4);
    b.setMinHeight(dp(52));
    b.setLayoutParams(lp);
    return b; }
  void desenhar(){
    boolean trocouTela=telaRolagemAnterior==null
      ||!telaRolagemAnterior.equals(tela);
    telaRolagemAnterior=tela;
    final int rolagemAntes=trocouTela||rolagemPrincipal==null?0
      :rolagemPrincipal.getScrollY();
    if(abasNav!=null) for(int k=0;k<abasNav.length;k++){
      boolean ativa=TELAS_NAV[k].equals(tela)
        ||("listas".equals(TELAS_NAV[k])&&("falta".equals(tela)
          ||"lista".equals(tela)||"receitas".equals(tela)
          ||"prelista".equals(tela)))
        // conferir cupom e do Historico, nao das Listas (video Su)
        ||("historico".equals(TELAS_NAV[k])&&"qr".equals(tela));
      abasNav[k].setBackground(ativa?fundo(0xFFEAF4FB,14):null);
      for(int j=0;j<abasNav[k].getChildCount();j++){
        TextView filho=(TextView)abasNav[k].getChildAt(j);
        filho.setTextColor(ativa?COR:0xFF52738C);
        filho.setTypeface(ativa&&j==1?Typeface.DEFAULT_BOLD
          :Typeface.DEFAULT); } }
    boolean nasListas="falta".equals(tela)||"lista".equals(tela)
      ||"receitas".equals(tela);
    if(btnMaosLivres!=null)btnMaosLivres.setVisibility(
      maosLivres?View.VISIBLE:View.GONE);
    if(nasListas)ultimaLista=tela;
    if(barraListas!=null){
      barraListas.setVisibility(nasListas?View.VISIBLE:View.GONE);
      String[] destinosListas={"falta","lista","receitas"};
      if(botoesListas!=null)for(int k=0;k<botoesListas.length;k++){
        boolean ativaLista=destinosListas[k].equals(tela);
        botoesListas[k].setBackground(fundo(ativaLista?COR:0xFFEAF4FB,999));
        botoesListas[k].setTextColor(ativaLista?Color.WHITE:0xFF3F5F78);
        botoesListas[k].setTypeface(ativaLista
          ?Typeface.DEFAULT_BOLD:Typeface.DEFAULT); } }
    txtTotal.setText("carrinho".equals(tela)?"Carrinho"
      :nasListas?"Listas"
      :"historico".equals(tela)?"Histórico"
      :"comparativo".equals(tela)?"Comparativo"
      :"qr".equals(tela)?"Conferir cupom"
      :"prelista".equals(tela)?"Pré-lista"
      :"Estoque");
    // lista sem valor (Su 18/12/2026): sem limite/previsto no topo
    // da Mensal — limite mora no painel do Carrinho
    barra.setVisibility(View.GONE);
    txtLimite.setOnClickListener(null);
    String contextoTopo=contextoCabecalho();
    txtLimite.setText(contextoTopo);
    txtLimite.setVisibility(contextoTopo.isEmpty()
      ?View.GONE:View.VISIBLE);
    if(Config.ENDPOINT.isEmpty()) mostrarSync("Lista salva neste celular · sincronização aguardando ativação",true);
    if(barraBusca!=null)barraBusca.setVisibility("lista".equals(tela)&&buscaAberta?View.VISIBLE:View.GONE);
    // "+" no topo: rotulo da tela; historico/QR/pre-lista nao tem inclusao aqui
    String rotuloAdd=Logica.rotuloAdicionar(tela);
    if(btnAdicionar!=null){
      btnAdicionar.setVisibility(rotuloAdd.isEmpty()?View.INVISIBLE:View.VISIBLE);
      btnAdicionar.setContentDescription(rotuloAdd.isEmpty()
        ?"Adicionar":rotuloAdd.replace("+ ","Adicionar: ")); }
    boolean naConferenciaQr="qr".equals(tela);
    // Opcoes mora nas Listas (menu de 4 linhas) e em Receitas;
    // Carrinho/Estoque/Historico/Comparativo tem as acoes na
    // propria tela ou em Configuracoes, sem menu duplicado
    if(btnSeletor!=null)btnSeletor.setVisibility(
      nasListas||"receitas".equals(tela)?View.VISIBLE:View.GONE);
    if(faixaMic!=null)faixaMic.setVisibility(
      naConferenciaQr||"carrinho".equals(tela)?View.GONE:View.VISIBLE);
    if(barraAcoesQr!=null){
      boolean mostrarAcoesQr=naConferenciaQr&&notaQr!=null
        &&conferenciaQr!=null;
      barraAcoesQr.setVisibility(mostrarAcoesQr
        ?View.VISIBLE:View.GONE);
      if(mostrarAcoesQr&&btnSubirNota!=null){
        boolean jaArquivadaQr=conferenciaQr.existente!=null;
        boolean temNovidadeQr=conferenciaQr.plano!=null
          &&conferenciaQr.plano.optBoolean("temNovidade");
        boolean aguardandoEscolhaQr=!jaArquivadaQr
          &&notaQr.optBoolean("classeIncerta")
          &&!notaQr.optBoolean("classeEscolhida");
        if(jaArquivadaQr&&temNovidadeQr){
          btnSubirNota.setText("✓ Completar a compra");
          btnSubirNota.setEnabled(true); btnSubirNota.setAlpha(1f);
          btnSubirNota.setOnClickListener(
            v->aplicarQrEmBackground(true));
        } else if(jaArquivadaQr){
          btnSubirNota.setText("✓ Já está no histórico");
          btnSubirNota.setEnabled(false); btnSubirNota.setAlpha(0.55f);
          btnSubirNota.setOnClickListener(null);
        } else {
          btnSubirNota.setText(aguardandoEscolhaQr
            ?"Escolha Mensal ou Extra":"✓ Subir nota");
          btnSubirNota.setEnabled(!aguardandoEscolhaQr);
          btnSubirNota.setAlpha(aguardandoEscolhaQr?0.55f:1f);
          btnSubirNota.setOnClickListener(
            v->aplicarQrEmBackground(false)); } } }
    // Historico/Comparativo: voz continua, mas faixa compacta — a
    // acao principal ali e Ler QR/comparar, nao uma faixa branca
    // gigante empurrando o conteudo (print Su v2.23).
    boolean faixaCompacta="historico".equals(tela)
      ||"comparativo".equals(tela);
    if(faixaMic!=null)faixaMic.setPadding(dp(16),
      dp(faixaCompacta?1:4),dp(20),dp(faixaCompacta?1:4));
    if(btnMic!=null){ LinearLayout.LayoutParams lpMic=
        (LinearLayout.LayoutParams)btnMic.getLayoutParams();
      int tamMic=dp(faixaCompacta?46:60);
      if(lpMic.width!=tamMic||lpMic.height!=tamMic){
        lpMic.width=tamMic; lpMic.height=tamMic;
        btnMic.setLayoutParams(lpMic); }
      btnMic.setTextSize(faixaCompacta?22:28); }
    if(rotuloMic!=null)rotuloMic.setTextSize(
      (faixaCompacta?14:15)*escalaLetra()/Logica.LETRA_MEDIA);
    if(dicaMic!=null&&naConferenciaQr)dicaMic.setVisibility(View.GONE);
    boolean oculto=blocoOculto();
    if(oculto&&btnAdicionar!=null)btnAdicionar.setVisibility(View.INVISIBLE);
    if(oculto&&barraBusca!=null)barraBusca.setVisibility(View.GONE);
    if(barraHistorico!=null&&!"historico".equals(tela))
      barraHistorico.setVisibility(View.GONE);
    if(trocouTela)esconderTeclado();
    conteudo.removeAllViews();
    conteudo.setBackgroundColor(Color.WHITE);
    if(rolagemPrincipal!=null){
      rolagemPrincipal.setBackgroundColor(Color.WHITE);
      if(trocouTela)rolagemPrincipal.scrollTo(0,0); }
    conteudo.invalidate(); conteudo.requestLayout();
    emConteudo=true;
    if(blocoOculto()){
      LinearLayout c=new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
      aplicarCardDestaque(c);
      c.addView(texto("🙈 Bloco oculto",17,COR_ESC,true));
      c.addView(textoApoio("Toca em Mostrar pra ver de novo."));
      c.setLayoutParams(margemCard()); conteudo.addView(c);
      emConteudo=false;
      if(trocouTela&&rolagemPrincipal!=null)
        rolagemPrincipal.post(()->rolagemPrincipal.scrollTo(0,0));
      return; }
    // faixa de aviso temporaria (Su 18/12/2026): some sozinha em
    // ~6s, nao segue pra outras abas; Desfazer vale enquanto visivel
    if(ultimoResumo!=null&&!ultimoResumo.equals(ultimoResumoVisto)){
      ultimoResumoVisto=ultimoResumo; ultimoResumoTela=tela;
      ultimoResumoEm=System.currentTimeMillis();
      final String resumoAgendado=ultimoResumo;
      handler.postDelayed(()->{
        if(resumoAgendado.equals(ultimoResumo)
            &&System.currentTimeMillis()-ultimoResumoEm>=5800){
          ultimoResumo=null; ultimoResumoVisto=null; desenhar(); } },
        6000); }
    if(ultimoResumo!=null&&(trocouTela
        &&!tela.equals(ultimoResumoTela)
        ||System.currentTimeMillis()-ultimoResumoEm>6500)){
      ultimoResumo=null; ultimoResumoVisto=null; }
    if(ultimoResumo!=null) conteudo.addView(cartaoVoz());
    if("qr".equals(tela)&&notaQr!=null) desenharConferenciaQr();
    else if("carrinho".equals(tela)) desenharCarrinho();
    else if("historico".equals(tela)) desenharHistorico(); else if("falta".equals(tela)) desenharFaltas();
    else if("receitas".equals(tela)) desenharReceitas();
    else if("comparativo".equals(tela)) desenharComparativo();
    else if("estoque".equals(tela)) desenharEstoque();
    else if("prelista".equals(tela)) desenharPreLista(); else desenharLista();
    // respiro final curto (item 25): a faixa do microfone fica
    // fora da rolagem, nao cobre o ultimo item
    Space respiroFinal=new Space(this);
    conteudo.addView(respiroFinal,new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,dp(16)));
    emConteudo=false;
    // Trocar de aba/tela abre no topo: a ScrollView reaproveitada
    // guardava a posicao e a Semanal parecia vazia (print Su:
    // estimativa de 7 itens, itens acima fora da vista). Redesenho
    // da mesma tela mantem a posicao (marcar quadradinho etc.).
    if(rolagemPrincipal!=null)
      rolagemPrincipal.post(()->rolagemPrincipal.scrollTo(0,
        trocouTela?0:rolagemAntes));
  }
  String contextoCabecalho(){
    // um nome por tela (item 12): subtitulo so quando traz
    // informacao nova, sem repetir o titulo nem a pilula
    if("carrinho".equals(tela)) return modoCompras
      ?("livre".equals(listaComprando)?"Compra livre"
        :"falta".equals(listaComprando)?"Semanal":"Mensal")
        +" · você está no mercado"
      :"Cheguei no mercado: compra livre ou com lista";
    if("lista".equals(tela)) return modoCompras&&"lista".equals(listaComprando)
      ?"Comprando a lista mensal · fala item e preço":"";
    if("falta".equals(tela)) return modoCompras&&"falta".equals(listaComprando)
      ?"Comprando a lista semanal · fala item e preço":"";
    if("receitas".equals(tela)){ int n=0; JSONArray r=estado.receitas();
      for(int k=0;k<r.length();k++){ JSONObject x=r.optJSONObject(k);
        if(x!=null&&!x.optBoolean("excluido"))n++; }
      return plural(n,"receita","receitas"); }
    if("comparativo".equals(tela)) return subtituloComparativo();
    if("prelista".equals(tela)) return "Sem valores · revisa e confirma";
    return ""; }
  /** Aviso curto discreto (Su: card Anotado horrivel ocupando a
      tela): uma linha so, sem card grande, Desfazer pequeno. */
  View cartaoVoz(){
    LinearLayout c=new LinearLayout(this);
    c.setOrientation(LinearLayout.HORIZONTAL);
    c.setGravity(Gravity.CENTER_VERTICAL);
    c.setPadding(dp(4),dp(6),dp(4),dp(6));
    TextView aviso=texto("✓ "+ultimoResumo,14.5f,COR_ESC,false);
    aviso.setSingleLine(true);
    aviso.setEllipsize(android.text.TextUtils.TruncateAt.END);
    c.addView(aviso,new LinearLayout.LayoutParams(0,
      ViewGroup.LayoutParams.WRAP_CONTENT,1));
    Button desfazer=botaoAcaoPrevia("↩ Desfazer",false);
    desfazer.setTextColor(VERMELHO);
    desfazer.setOnClickListener(v->{ if(estadoAntesVoz!=null){
      estado=Estado.deJson(estadoAntesVoz); ultimoResumo=null;
      ultimoResumoVisto=null;
      mudou(); } });
    c.addView(desfazer);
    Button fecharAviso=botaoAcaoPrevia("✕",false);
    fecharAviso.setContentDescription("Fechar aviso");
    fecharAviso.setOnClickListener(v->{ ultimoResumo=null;
      ultimoResumoVisto=null; desenhar(); });
    c.addView(fecharAviso);
    return c; }
  void editarLocal(){
    LinearLayout form=new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL);
    form.setPadding(dp(20),dp(10),dp(20),dp(6));
    form.addView(rotuloCampo("Local do mercado"));
    final EditText e=campo("Local do mercado",
      estado.localCompra(),InputType.TYPE_CLASS_TEXT);
    form.addView(e);
    final AlertDialog d=new AlertDialog.Builder(this).setTitle("Local do mercado").setView(form).create();
    java.util.List<String> sugestoes=estado.locaisSugeridos();
    if(!sugestoes.isEmpty()){ form.addView(texto("Já usados:",13,CINZA,true));
      LinearLayout linha=null;
      for(int k=0;k<sugestoes.size();k++){ final String nome=sugestoes.get(k);
        if(k%2==0){ linha=new LinearLayout(this); linha.setOrientation(LinearLayout.HORIZONTAL);
          linha.setPadding(0,dp(8),0,0); form.addView(linha); }
        Button chip=botaoDetalhe("📍 "+nomeTxt(nome));
        chip.setOnClickListener(v->{ estado.definirLocal(nome);
          prefs.edit().putString("ultimoMercado",nome).apply(); d.dismiss(); mudou();
          Toast.makeText(this,"Local do mercado: "+nome,Toast.LENGTH_SHORT).show(); });
        linha.addView(chip,lpBotaoDetalhe(k%2==0)); } }
    Button salvar=botaoPrimario("Salvar local");
    LinearLayout.LayoutParams lpS=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(50));
    lpS.topMargin=dp(14); form.addView(salvar,lpS);
    salvar.setOnClickListener(v->{ String nome=e.getText().toString().trim();
      estado.definirLocal(nome);
      if(!nome.isEmpty())prefs.edit().putString("ultimoMercado",nome).apply();
      d.dismiss(); mudou();
      Toast.makeText(this,nome.isEmpty()?"Local limpo":"Local do mercado: "+nome,Toast.LENGTH_SHORT).show(); });
    LinearLayout linhaSec=new LinearLayout(this); linhaSec.setOrientation(LinearLayout.HORIZONTAL);
    linhaSec.setPadding(0,dp(10),0,0);
    Button limpar=botaoDetalhe("Limpar"); limpar.setTextColor(VERMELHO);
    limpar.setOnClickListener(v->{ estado.definirLocal(""); d.dismiss(); mudou(); });
    Button cancelar=botaoDetalhe("Cancelar");
    cancelar.setOnClickListener(v->d.dismiss());
    linhaSec.addView(limpar,lpBotaoDetalhe(true));
    linhaSec.addView(cancelar,lpBotaoDetalhe(false));
    form.addView(linhaSec);
    d.show();
  }

  /** Carrinho estilo Mapew no desenho da Su (azul ceu, folha
      branca, respiro): total gigante, limite e faltam, com botoes
      nomeados Falar item / Etiqueta / Adicionar manual visiveis
      dentro do painel, sem cobrir item nenhum. */
  View painelCarrinho(String contexto){
    // IGUAL a previa aprovada pela Su 17/12/2026 ("perfeita"):
    // folha branca, TOTAL DO CARRINHO, gigante, limite/faltam,
    // lista completa verde. Botoes Falar/Etiqueta/Manual no fim
    // da lista (acoesCarrinho), uma vez so.
    long total=estado.totalCarrinho(contexto);
    int[] prog=estado.progressoCarrinho(contexto);
    LinearLayout painel=new LinearLayout(this);
    painel.setOrientation(LinearLayout.VERTICAL);
    painel.setBackgroundColor(Color.WHITE);
    painel.setPadding(0,dp(18),0,dp(6));
    TextView rotulo=texto("TOTAL DO CARRINHO",13,0xFF52738C,true);
    rotulo.setLetterSpacing(0.18f); painel.addView(rotulo);
    TextView gigante=texto(Logica.fmt(total),44,COR_ESC,true);
    gigante.setPadding(0,dp(4),0,0); painel.addView(gigante);
    painel.addView(texto(prog[0]+(prog[0]==1?" item":" itens")
      +" no carrinho",15,0xFF52738C,false));
    // limite separado por contexto (Su 18/12/2026): painel mostra
    // o limite DESTA aba; 0 = sem limite, sem barra ate ela definir
    long limite=estado.limite(contexto);
    long faltam=Logica.faltamLimite(limite,total);
    LinearLayout linhaLimite=new LinearLayout(this);
    linhaLimite.setOrientation(LinearLayout.HORIZONTAL);
    linhaLimite.setGravity(Gravity.CENTER_VERTICAL);
    linhaLimite.setPadding(0,dp(16),0,0);
    String rotuloLimite=limite>0
      ?"Limite "+Logica.fmt(limite)+" · "
        +(faltam>=0?"faltam "+Logica.fmt(faltam)
          :"⚠ passou "+Logica.fmt(-faltam))
        +" · "+prog[0]+" de "+Math.max(prog[1],prog[0])+" pegos"
      :"Sem limite definido · "+prog[0]+" de "
        +Math.max(prog[1],prog[0])+" pegos";
    linhaLimite.addView(texto(rotuloLimite,14.5f,
        limite>0&&faltam<0?VERMELHO:CINZA,false),
      new LinearLayout.LayoutParams(0,
        ViewGroup.LayoutParams.WRAP_CONTENT,1));
    Button btnLimite=botaoAcaoPrevia("✏️ Limite",false);
    btnLimite.setContentDescription("Editar limite "
      +("falta".equals(contexto)?"semanal"
        :"livre".equals(contexto)?"da compra livre":"mensal"));
    btnLimite.setOnClickListener(v->editarLimite(contexto));
    linhaLimite.addView(btnLimite);
    painel.addView(linhaLimite);
    if(limite>0){
      ProgressBar barraLimite=new ProgressBar(this,null,
        android.R.attr.progressBarStyleHorizontal);
      barraLimite.setMax(1000);
      barraLimite.setProgress((int)Math.min(1000,total*1000/limite));
      barraLimite.getProgressDrawable().setColorFilter(
        faltam<0?VERMELHO:COR,PorterDuff.Mode.SRC_IN);
      LinearLayout.LayoutParams lpBarra=new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,dp(7));
      lpBarra.topMargin=dp(8); lpBarra.bottomMargin=dp(6);
      painel.addView(barraLimite,lpBarra); }
    if(Logica.listaCompleta(prog[0],prog[1])){
      LinearLayout completa=new LinearLayout(this);
      completa.setOrientation(LinearLayout.VERTICAL);
      completa.setBackground(fundo(0xFFE3F4E8,16));
      completa.setPadding(dp(16),dp(12),dp(16),dp(12));
      completa.addView(texto("✅ Lista completa",17,0xFF176B3A,true));
      completa.addView(texto(prog[0]+" de "+prog[1]
        +" no carrinho, nada esquecido",14,0xFF3F5F4A,false));
      LinearLayout.LayoutParams lpCompleta=new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT);
      lpCompleta.topMargin=dp(14); lpCompleta.bottomMargin=dp(8);
      painel.addView(completa,lpCompleta);
    }
    return painel; }
  /** Linha do item pegou igual a previa: check verde (toca = tirar
      do carrinho), emoji, nome riscado, sub, valor a direita. */
  View linhaCarrinhoPegou(final JSONObject i){
    // Opcao B aprovada: carrinho em fundo azul claro, check verde,
    // nome na mesma margem da lista (slot 38+9, emoji 32+10)
    LinearLayout c=new LinearLayout(this);
    c.setOrientation(LinearLayout.HORIZONTAL);
    c.setGravity(Gravity.CENTER_VERTICAL);
    c.setBackground(fundo(COR_SUAVE,14));
    c.setPadding(0,dp(11),0,dp(11));
    TextView check=texto("✓",17,Color.WHITE,true);
    check.setGravity(Gravity.CENTER);
    check.setBackground(fundo(0xFF1FA855,8));
    check.setContentDescription("Desfazer "+nome(i)+": volta pra lista");
    check.setOnClickListener(v->{ estadoAntesVoz=estado.paraJson();
      String aviso=estado.desfazerComprado(i);
      ultimoResumo=aviso; ultimoItem=null; mudou(); });
    LinearLayout.LayoutParams lpCheck=new LinearLayout.LayoutParams(dp(38),dp(38));
    lpCheck.rightMargin=dp(9); c.addView(check,lpCheck);
    c.addView(textoEmoji(nome(i),i.optString("categoria","Outros")));
    LinearLayout meio=new LinearLayout(this);
    meio.setOrientation(LinearLayout.VERTICAL);
    String marcaLinha=Estado.marcaDoItem(i);
    TextView tn=texto(nome(i)+(marcaLinha.isEmpty()?"":" · "+marcaLinha),
      18,CINZA,false);
    tn.setSingleLine(true);
    tn.setEllipsize(android.text.TextUtils.TruncateAt.END);
    tn.setPaintFlags(tn.getPaintFlags()|Paint.STRIKE_THRU_TEXT_FLAG);
    meio.addView(tn);
    long precoGondolaLinha=i.optLong("precoGondolaCentavos")>0
      ?i.optLong("precoGondolaCentavos"):i.optLong("precoCentavos");
    String sub=i.optBoolean("porPeso")
      ?i.optInt("pesoGramas")+" g"
      :Logica.rotuloQuantidade(i.optInt("qtd",1),
        i.optString("unidade","un"))
        +(precoGondolaLinha>0?" × "+Logica.fmt(precoGondolaLinha):"")
        +(i.optString("tamanhoEmbalagem","").isEmpty()?""
          :" · "+i.optString("tamanhoEmbalagem"));
    meio.addView(texto(sub,13.5f,CINZA,false));
    c.addView(meio,new LinearLayout.LayoutParams(0,
      ViewGroup.LayoutParams.WRAP_CONTENT,1));
    TextView valor=texto(Logica.fmt(Estado.subtotalItem(i)),17,COR_ESC,true);
    valor.setSingleLine(true); valor.setPadding(dp(10),0,dp(8),0);
    c.addView(valor);
    // comprado: so Excluir (check verde e o desfazer) — Comprei
    // duplicado espremia o nome ate quebrar "Ov/os" (print Su)
    Button excluirCarrinho=botaoAcaoPrevia("🗑 Excluir",false);
    excluirCarrinho.setTextColor(VERMELHO);
    excluirCarrinho.setContentDescription(
      "Excluir "+nome(i)+" do carrinho");
    excluirCarrinho.setOnClickListener(v->{
      estadoAntesVoz=estado.paraJson();
      String aviso=estado.excluirDoCarrinho(i);
      ultimoResumo=aviso; ultimoItem=null; mudou(); });
    c.addView(excluirCarrinho);
    c.setOnClickListener(v->abrirItem(i));
    return c; }
  /** Botoes do Carrinho nomeados e juntos numa fileira so
      (Su 17/12/2026, print): Etiqueta, Maos livres e Falar
      item, tres larguras iguais, fonte que encolhe pra caber
      sem cortar no Moto G52 nem com letra maior. */
  void acoesCarrinho(String contexto){
    LinearLayout linha=new LinearLayout(this);
    linha.setOrientation(LinearLayout.HORIZONTAL);
    linha.setPadding(0,dp(16),0,0);
    Button etiqueta=botaoSecundario("📷 Etiqueta");
    etiqueta.setContentDescription(
      "Ler etiqueta da gôndola por foto, sem salvar na galeria");
    etiqueta.setOnClickListener(v->pedirCameraEtiqueta());
    Button maos=botaoSecundario(maosLivres
      ?"■ Parar mãos livres":"🙌 Mãos livres");
    maos.setContentDescription(maosLivres
      ?"Parar mãos livres":"Ligar mãos livres no mercado");
    maos.setOnClickListener(v->alternarMaosLivres());
    Button falar=botaoPrimario("🎤 Falar item");
    falar.setContentDescription(
      "Falar item: toca, fala item e preço, toca de novo pra anotar");
    falar.setOnTouchListener((v,ev)->{
      if(v.getParent()!=null)
        v.getParent().requestDisallowInterceptTouchEvent(true);
      String acao=Logica.acaoToqueMic(ev.getActionMasked());
      if("apertar".equals(acao)){ v.setPressed(true); apertarMic(); }
      else if("soltar".equals(acao)){ v.setPressed(false); soltarMic(); }
      return true; });
    Button[] botoes={etiqueta,maos,falar};
    for(int k=0;k<botoes.length;k++){
      Button b=botoes[k];
      b.setSingleLine(true);
      b.setPadding(dp(4),dp(4),dp(4),dp(4));
      b.setMinWidth(0); b.setMinimumWidth(0);
      // encolhe a fonte pra caber inteiro, nunca corta o nome
      b.setAutoSizeTextTypeUniformWithConfiguration(
        11,Math.round(15*escalaLetra()/Logica.LETRA_MEDIA),1,
        android.util.TypedValue.COMPLEX_UNIT_SP);
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
        0,dp(54),1);
      if(k>0)lp.leftMargin=dp(6);
      linha.addView(b,lp); }
    conteudo.addView(linha);
    Button manual=new Button(this);
    manual.setText("+  Adicionar item manual");
    manual.setTextSize(16*escalaLetra()/Logica.LETRA_MEDIA);
    manual.setTextColor(COR); manual.setAllCaps(false);
    GradientDrawable tracejado=new GradientDrawable();
    tracejado.setColor(Color.WHITE); tracejado.setCornerRadius(dp(14));
    tracejado.setStroke(Math.max(1,dp(1)),0xFF9CC8E8,dp(6),dp(4));
    manual.setBackground(tracejado);
    manual.setOnClickListener(v->{
      if("falta".equals(contexto))novaFaltaManual();
      else novoItemManual("livre".equals(contexto)); });
    LinearLayout.LayoutParams lpM=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,dp(52));
    lpM.topMargin=dp(10); conteudo.addView(manual,lpM); }
  /** Estimativa no rodape da lista (ideia Mapew): valor pelos
      precos conhecidos, itens e quantos ainda nao tem preco. */
  int ocultosNaCategoria(String contexto){
    return ocultosNaCategoria(contexto,false); }
  int ocultosNaCategoria(String contexto,boolean soFlag){
    int n=0;
    if("falta".equals(contexto)){
      JSONArray fs=estado.faltas();
      for(int k=0;k<fs.length();k++){ JSONObject f=fs.optJSONObject(k);
        if(f==null||f.optBoolean("excluido"))continue;
        if(soFlag&&!Estado.flagCarrinho(f))continue;
        if("receita".equals(f.optString("origem"))){
          String nomeRec=f.optString("receitaNome","Receita");
          String chaveRec="lista_receita_oculta_"
            +Logica.semAcento(nomeRec).replaceAll("[^a-z0-9]+","_");
          if(recolhidoPref(chaveRec,false))n++;
        } else {
          String cat=f.optString("categoria","");
          if(cat.isEmpty())cat=Logica.categoriaSugerida(nome(f));
          if(categoriaRecolhida(cat))n++; } }
    } else {
      JSONArray a=estado.itens();
      for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
        if(i==null||i.optBoolean("excluido")||Estado.itemSemanal(i)
            ||"peguei".equals(i.optString("status"))
            ||"faltante".equals(i.optString("status")))continue;
        if(soFlag&&!Estado.flagCarrinho(i))continue;
        String cat=i.optString("categoria","");
        if(cat.isEmpty())cat=Logica.categoriaSugerida(nome(i));
        if(categoriaRecolhida(cat))n++; } }
    return n; }
  /** Seletor de quantidade -/+ com unidade (Su v2.30: catalogo e
      campo rapido adicionavam sem perguntar quantidade). */
  View seletorQuantidade(final int[] qtd,final String[] unidade){
    return seletorQuantidade(qtd,unidade,false); }
  View seletorQuantidade(final int[] qtd,final String[] unidade,
      boolean compacto){
    LinearLayout linha=new LinearLayout(this);
    linha.setOrientation(LinearLayout.HORIZONTAL);
    linha.setGravity(Gravity.CENTER_VERTICAL);
    Button menos=botaoSecundario("−");
    menos.setTextSize(20); menos.setContentDescription("Diminuir quantidade");
    final TextView rotulo=textoPrevia(
      Logica.rotuloQuantidade(qtd[0],unidade[0]),16,COR_TEXTO,true);
    rotulo.setGravity(Gravity.CENTER); rotulo.setSingleLine(true);
    rotulo.setMinWidth(dp(compacto?48:62));
    Button mais=botaoSecundario("+");
    mais.setTextSize(20); mais.setContentDescription("Aumentar quantidade");
    menos.setOnClickListener(v->{ qtd[0]=Math.max(1,qtd[0]-1);
      rotulo.setText(Logica.rotuloQuantidade(qtd[0],unidade[0])); });
    mais.setOnClickListener(v->{ qtd[0]=Math.min(999,qtd[0]+1);
      rotulo.setText(Logica.rotuloQuantidade(qtd[0],unidade[0])); });
    linha.addView(menos,new LinearLayout.LayoutParams(
      dp(compacto?36:42),dp(44)));
    linha.addView(rotulo);
    linha.addView(mais,new LinearLayout.LayoutParams(
      dp(compacto?36:42),dp(44)));
    return linha; }
  /** Aba Carrinho / Cheguei no mercado (Su: aba separada, visivel e
      nomeada; Listas anotam, Carrinho compra, Estoque e armario). */
  void desenharCarrinho(){
    String contexto=listaComprando;
    LinearLayout escolha=new LinearLayout(this);
    escolha.setOrientation(LinearLayout.HORIZONTAL);
    escolha.setPadding(0,dp(10),0,0);
    String[][] ops={{"livre","🛒 Livre"},{"falta","🏠 Semanal"},{"lista","🗓 Mensal"}};
    for(int k=0;k<ops.length;k++){ final String destino=ops[k][0];
      boolean ativa=destino.equals(contexto);
      Button b=botaoSecundario(ops[k][1]);
      b.setTextSize(16*escalaLetra()/Logica.LETRA_MEDIA);
      b.setBackground(fundoBotao(ativa?COR:0xFFEAF4FB,999,ativa?0:BORDA_CARD));
      b.setTextColor(ativa?Color.WHITE:COR_ESC);
      b.setOnClickListener(v->{ if(modoCompras&&!destino.equals(listaComprando)){
          toast("Termina esta compra antes de trocar de lista 🙂"); return; }
        listaComprando=destino;
        if(!"livre".equals(destino))ultimaLista=destino; desenhar(); });
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1);
      if(k>0)lp.leftMargin=dp(8);
      escolha.addView(b,lp); }
    if(!modoCompras){
      // Marcou o check na lista, item ENTRA no carrinho (Su
      // 18/12/2026): aba mostra marcados (falta pegar) e peguei
      // mesmo antes do Cheguei; Cheguei abre a compra livre/com lista.
      conteudo.addView(escolha);
      conteudo.addView(botaoCheguei(contexto));
      int[] selCar=estado.selecaoCarrinho(contexto);
      int[] progCar=estado.progressoCarrinho(contexto);
      if(progCar[0]==0&&selCar[0]==0)conteudo.addView(textoApoio(
        "Compra livre: toca Cheguei e vai anotando o que pegar "
        +"(voz, etiqueta ou manual), espelho do caixa pra conferir "
        +"a nota. Lista é opcional: marcou o quadradinho na lista, "
        +"o item entra aqui."));
    }
    conteudo.addView(painelCarrinho(contexto));
    acoesCarrinho(contexto);
    if("livre".equals(contexto)){
      // compra livre: peguei de qualquer origem + marcados das
      // listas como opcional (subir se ela quiser)
      boolean algumLivre=false;
      JSONArray aLivre=estado.itens();
      for(int k=0;k<aLivre.length();k++){ JSONObject i=aLivre.optJSONObject(k);
        if(i!=null&&!i.optBoolean("excluido")
            &&"peguei".equals(i.optString("status"))){
          algumLivre=true; conteudo.addView(linhaCarrinhoPegou(i)); } }
      if(!algumLivre)conteudo.addView(textoApoio(
        "Carrinho vazio. Fala o item e o preço, lê a etiqueta ou "
        +"adiciona manual — sem precisar de lista."));
    } else if("falta".equals(contexto)){
      java.util.Set<String> jaComprados=new java.util.HashSet<>();
      JSONArray itensJa=estado.itens();
      for(int k=0;k<itensJa.length();k++){
        JSONObject ij=itensJa.optJSONObject(k);
        if(ij!=null&&!ij.optBoolean("excluido")
            &&Estado.itemSemanal(ij)
            &&"peguei".equals(ij.optString("status")))
          jaComprados.add(Logica.semAcento(
            Logica.tipoProduto(nome(ij),Estado.marcaDoItem(ij)))); }
      JSONArray fs=estado.faltas(); boolean alguma=false;
      for(int k=0;k<fs.length();k++){ final JSONObject f=fs.optJSONObject(k);
        if(f==null||f.optBoolean("excluido")
            ||!Estado.flagCarrinho(f)
            ||jaComprados.contains(Logica.semAcento(
              Logica.tipoProduto(nome(f),
                Estado.marcaPreferida(f)))))continue; alguma=true;
        LinearLayout c=new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        aplicarCard(c); c.setPadding(0,dp(12),0,dp(11));
        LinearLayout linha=new LinearLayout(this);
        linha.setOrientation(LinearLayout.HORIZONTAL);
        linha.setGravity(Gravity.CENTER_VERTICAL);
        linha.addView(espacoSlotLinha());
        linha.addView(textoEmoji(nome(f),f.optString("categoria","Outros")));
        LinearLayout meio=new LinearLayout(this);
        meio.setOrientation(LinearLayout.VERTICAL);
        meio.addView(textoPrevia(nome(f),18,COR_TEXTO,false));
        meio.addView(texto(Logica.rotuloQuantidade(f.optInt("qtd",1),
          f.optString("unidade","un"))+" · falta pegar",14,CINZA,false));
        linha.addView(meio,new LinearLayout.LayoutParams(
          0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        Button comprei=botaoAcaoPrevia("✓ Comprei",true);
        comprei.setOnClickListener(v->dialogoCompreiCarrinho(f));
        linha.addView(comprei);
        Button excluirCar=botaoAcaoPrevia("🗑 Excluir",false);
        excluirCar.setTextColor(VERMELHO);
        excluirCar.setContentDescription("Excluir "+nome(f)
          +" do carrinho: volta pra lista desmarcado");
        excluirCar.setOnClickListener(v->{
          estadoAntesVoz=estado.paraJson();
          String aviso=estado.excluirDoCarrinho(f);
          ultimoResumo=aviso; ultimoItem=null; mudou(); });
        linha.addView(excluirCar);
        linha.setOnClickListener(v->abrirFalta(f));
        c.addView(linha); conteudo.addView(c); }
      JSONArray a=estado.itens();
      for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
        if(i!=null&&!i.optBoolean("excluido")&&Estado.itemSemanal(i)
            &&"peguei".equals(i.optString("status"))){
          alguma=true; conteudo.addView(linhaCarrinhoPegou(i)); } }
      if(!alguma)conteudo.addView(textoApoio(
        "Nada marcado na Semanal. Marca o quadradinho em Listas → Semanal."));
    } else {
      JSONArray a=estado.itens(); boolean algum=false;
      java.util.List<JSONObject> vis=new ArrayList<>();
      for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
        if(i!=null&&!i.optBoolean("excluido")&&!Estado.itemSemanal(i)
            &&("peguei".equals(i.optString("status"))
              ||Estado.flagCarrinho(i)))vis.add(i); }
      vis.sort((x,y)->{ int px="peguei".equals(x.optString("status"))?1:0;
        int py="peguei".equals(y.optString("status"))?1:0;
        return px!=py?Integer.compare(px,py):compararCategoriaNome(x,y); });
      for(JSONObject i:vis){ algum=true;
        conteudo.addView("peguei".equals(i.optString("status"))
          ?linhaCarrinhoPegou(i):linhaItem(i,true)); }
      if(!algum)conteudo.addView(textoApoio(
        "Nada marcado na Mensal. Marca o quadradinho em Listas → Mensal.")); }
    if(modoCompras)conteudo.addView(botaoCheguei(contexto));
    if(estado.totalCarrinho(contexto)>0&&!modoCompras){
      Button fechar=botaoPrimario("✓ Terminei — conferir no caixa");
      fechar.setOnClickListener(v->fecharCompra(contexto));
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,dp(ALT_BOTAO));
      lp.topMargin=dp(10); conteudo.addView(fechar,lp); } }
  /** Fatos do item uma vez so (previa aprovada): tem em casa,
      meta e comprar em tres caixinhas no topo do dialogo. */
  View fatosItem(JSONObject i){
    JSONObject est=estado.acharEstoque(nome(i));
    String tem=est==null?"—":String.valueOf(Estado.temTotalEstoque(est));
    String meta=est==null||est.optInt("meta")<=0?"—"
      :String.valueOf(est.optInt("meta"));
    int comprar=estado.sugestaoCompraLista(i);
    String comprarTxt=comprar+(estado.unidadeSugestaoLista(i)
      .startsWith("pacote")?" "+estado.unidadeSugestaoLista(i):"");
    String[][] fatos={{tem,"tem em casa"},{meta,"meta"},
      {comprarTxt,"comprar"}};
    LinearLayout linha=new LinearLayout(this);
    linha.setOrientation(LinearLayout.HORIZONTAL);
    linha.setPadding(0,dp(14),0,dp(4));
    for(int k=0;k<fatos.length;k++){
      LinearLayout caixaFato=new LinearLayout(this);
      caixaFato.setOrientation(LinearLayout.VERTICAL);
      caixaFato.setGravity(Gravity.CENTER);
      caixaFato.setBackground(fundo(COR_SUAVE,14));
      caixaFato.setPadding(dp(6),dp(10),dp(6),dp(10));
      TextView valor=textoPrevia(fatos[k][0],20,COR_TEXTO,true);
      valor.setGravity(Gravity.CENTER); valor.setSingleLine(true);
      caixaFato.addView(valor);
      TextView rotuloFato=textoPrevia(fatos[k][1],13,0xFF52738C,false);
      rotuloFato.setGravity(Gravity.CENTER); rotuloFato.setSingleLine(true);
      caixaFato.addView(rotuloFato);
      LinearLayout.LayoutParams lpFato=new LinearLayout.LayoutParams(
        0,ViewGroup.LayoutParams.WRAP_CONTENT,1);
      if(k>0)lpFato.leftMargin=dp(8);
      linha.addView(caixaFato,lpFato); }
    return linha; }
  /** Cabecalho do dialogo do item: nome uma vez, onde esta,
      fatos e EAN discreto. */
  void cabecalhoDialogoItem(LinearLayout caixa,JSONObject i,String onde){
    LinearLayout linhaNome=new LinearLayout(this);
    linhaNome.setOrientation(LinearLayout.HORIZONTAL);
    linhaNome.setGravity(Gravity.CENTER_VERTICAL);
    linhaNome.addView(textoEmoji(nome(i),
      i.optString("categoria","Outros")));
    TextView tn=textoPrevia(nome(i),22,COR_TEXTO,true);
    linhaNome.addView(tn,new LinearLayout.LayoutParams(0,
      ViewGroup.LayoutParams.WRAP_CONTENT,1));
    caixa.addView(linhaNome);
    TextView subOnde=textoPrevia(onde,15,0xFF52738C,false);
    subOnde.setPadding(dp(42),dp(2),0,0); caixa.addView(subOnde);
    caixa.addView(fatosItem(i));
    adicionarEan(caixa,i); }
  Button botaoDialogoItem(String rotulo,int tipo){
    Button b=tipo==0?botaoPrimario(rotulo)
      :tipo==2?botaoExcluir(rotulo):botaoSecundario(rotulo);
    b.setTextSize(16*escalaLetra()/Logica.LETRA_MEDIA);
    return b; }
  LinearLayout.LayoutParams lpBotaoDialogo(int topo){
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,dp(52));
    lp.topMargin=dp(topo); return lp; }
  /** Zona de exclusao no fim do dialogo (previa aprovada):
      divisor, rotulo e botoes vermelhos juntos, longe do Comprei. */
  void zonaExcluirDialogo(LinearLayout caixa){
    View divisor=new View(this);
    divisor.setBackgroundColor(DIVISOR_LINHA);
    LinearLayout.LayoutParams lpDiv=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,Math.max(1,dp(1)));
    lpDiv.topMargin=dp(18); lpDiv.bottomMargin=dp(10);
    caixa.addView(divisor,lpDiv);
    caixa.addView(textoPrevia("Excluir",14,VERMELHO,true)); }
  LinearLayout fileiraExcluirDialogo(LinearLayout caixa,
      Button esquerda,Button direita){
    LinearLayout linha=new LinearLayout(this);
    linha.setOrientation(LinearLayout.HORIZONTAL);
    linha.setPadding(0,dp(8),0,0);
    linha.addView(esquerda,new LinearLayout.LayoutParams(0,dp(52),1));
    if(direita!=null){
      LinearLayout.LayoutParams lpDir=new LinearLayout.LayoutParams(0,dp(52),1);
      lpDir.leftMargin=dp(8); linha.addView(direita,lpDir); }
    caixa.addView(linha); return linha; }
  /** Comprei da Mensal: MESMO fluxo curto da Semanal (item 20) —
      quantidade, unidade e preco de gondola, risca e soma no
      carrinho. NAO vai pro armario. Editar completo fica no
      dialogo do item, tocando no nome. */
  void dialogoCompreiItem(final JSONObject i){
    LinearLayout caixa=new LinearLayout(this);
    caixa.setOrientation(LinearLayout.VERTICAL);
    caixa.setPadding(dp(20),dp(8),dp(20),0);
    caixa.addView(texto("Risca e soma no carrinho. "
      +"Não vai pro armário ainda.",15,CINZA,false));
    final int[] qtd={Math.max(1,estado.sugestaoCompraLista(i))};
    final String[] unidade={Logica.unidadeValida(i.optString("unidade","un"))};
    caixa.addView(rotuloCampo("Quantidade"));
    LinearLayout linhaQ=new LinearLayout(this);
    linhaQ.setOrientation(LinearLayout.HORIZONTAL);
    linhaQ.setGravity(Gravity.CENTER_VERTICAL);
    linhaQ.addView(seletorQuantidade(qtd,unidade));
    final Spinner spUnidade=seletorUnidade(unidade[0]);
    spUnidade.setOnItemSelectedListener(
      new android.widget.AdapterView.OnItemSelectedListener(){
        public void onItemSelected(android.widget.AdapterView<?> pai,
            View v,int pos,long id){ unidade[0]=Logica.UNIDADES[pos]; }
        public void onNothingSelected(android.widget.AdapterView<?> pai){} });
    LinearLayout.LayoutParams lpSp=new LinearLayout.LayoutParams(0,dp(48),1);
    lpSp.leftMargin=dp(8); linhaQ.addView(spUnidade,lpSp);
    caixa.addView(linhaQ);
    boolean porPeso=i.optBoolean("porPeso")||estado.nomePorPeso(nome(i));
    final EditText campoPeso=porPeso?campo("Peso em gramas (pode deixar vazio)",
      i.optInt("pesoGramas")>0?String.valueOf(i.optInt("pesoGramas")):"",
      InputType.TYPE_CLASS_NUMBER):null;
    if(porPeso){ caixa.addView(rotuloCampo("Peso (gramas)"));
      caixa.addView(campoPeso); }
    long precoRef=i.optLong("precoCentavos");
    if(precoRef<=0)precoRef=i.optLong("precoRefCentavos");
    if(precoRef<=0)precoRef=estado.referencia(nome(i),
      Estado.marcaPreferida(i));
    final EditText campoPreco=campoDinheiro(
      porPeso?"Preço total de gôndola (R$)":"Preço de gôndola, cada um (R$)",
      precoRef);
    caixa.addView(rotuloCampo(porPeso
      ?"Preço total de gôndola (R$)":"Preço de gôndola, cada um (R$)"));
    caixa.addView(campoPreco);
    new AlertDialog.Builder(this)
      .setTitle("✓ Comprei "+nome(i))
      .setView(caixa)
      .setPositiveButton("✓ Comprei",(d,w)->{
        estadoAntesVoz=estado.paraJson();
        int peso=campoPeso==null?0:Math.max(0,parseIntSeguro(
          campoPeso.getText().toString(),0));
        long preco=Logica.parsePrecoDigitado(campoPreco.getText().toString());
        try{
          i.put("qtd",Math.max(1,qtd[0]));
          i.put("unidade",Logica.unidadeValida(unidade[0]));
          i.put("porPeso",porPeso);
          if(peso>0)i.put("pesoGramas",peso);
          if(preco>0){
            if(porPeso&&peso>0){
              i.put("totalCentavos",preco);
              i.put("precoKgCentavos",Math.round(preco*1000.0/peso));
              i.put("precoCentavos",Math.round(
                (double)preco/Math.max(1,qtd[0])));
              i.put("precoGondolaCentavos",Math.round(
                (double)preco/Math.max(1,qtd[0])));
            } else {
              i.put("precoCentavos",preco);
              i.put("precoGondolaCentavos",preco);
              i.put("totalCentavos",JSONObject.NULL); } }
          i.put("status","peguei");
          i.put("pegueiEm",System.currentTimeMillis());
          i.put("readicionadoEm",System.currentTimeMillis());
          i.put("excluidaManual",false);
          i.put("guardadoArmario",false);
          i.put("atualizadoEm",System.currentTimeMillis());
          if("livre".equals(i.optString("origem","")))
            estado.vincularSemanalDaFalta(i);
          JSONObject falta=estado.acharFalta(nome(i)
            +(Estado.saborItem(i).isEmpty()?"":" "+Estado.saborItem(i)));
          if(falta!=null)estado.resolverFalta(falta);
        }catch(Exception e){}
        boolean aMais=estado.levandoAMais(i,qtd[0],unidade[0]);
        long subtotal=Estado.subtotalItem(i);
        String aviso="✓ Comprei "+qtd[0]+"× "+nome(i)
          +" — foi pro carrinho"
          +(subtotal>0?" · "+Logica.fmt(subtotal)+" (gôndola)"
            :" · falta o preço de gôndola")
          +". Não foi pro armário ainda.";
        ultimoResumo=aviso; ultimoItem=i;
        listaComprando=Estado.itemSemanal(i)?"falta":"lista";
        if(!"livre".equals(listaComprando))ultimaLista=listaComprando;
        tela="carrinho"; mudou(); toast(aviso);
        if(aMais)toast("⚠ Você está levando a mais que o necessário pra meta."); })
      .setNegativeButton("Cancelar",null).show(); }
  /** Comprei: confirma quantidade/unidade/preco de gondola e move
      pro carrinho. NAO vai pro armario; desfazer restaura a lista. */
  void dialogoCompreiCarrinho(final JSONObject f){
    LinearLayout caixa=new LinearLayout(this);
    caixa.setOrientation(LinearLayout.VERTICAL);
    caixa.setPadding(dp(20),dp(8),dp(20),0);
    caixa.addView(texto("Risca e soma no carrinho. "
      +"Não vai pro armário ainda.",15,CINZA,false));
    final int[] qtd={Math.max(1,f.optInt("qtd",1))};
    final String[] unidade={Logica.unidadeValida(f.optString("unidade","un"))};
    caixa.addView(rotuloCampo("Quantidade"));
    LinearLayout linhaQ=new LinearLayout(this);
    linhaQ.setOrientation(LinearLayout.HORIZONTAL);
    linhaQ.setGravity(Gravity.CENTER_VERTICAL);
    linhaQ.addView(seletorQuantidade(qtd,unidade));
    final Spinner spUnidade=seletorUnidade(unidade[0]);
    spUnidade.setOnItemSelectedListener(
      new android.widget.AdapterView.OnItemSelectedListener(){
        public void onItemSelected(android.widget.AdapterView<?> pai,
            View v,int pos,long id){ unidade[0]=Logica.UNIDADES[pos]; }
        public void onNothingSelected(android.widget.AdapterView<?> pai){} });
    LinearLayout.LayoutParams lpSp=new LinearLayout.LayoutParams(0,dp(48),1);
    lpSp.leftMargin=dp(8); linhaQ.addView(spUnidade,lpSp);
    caixa.addView(linhaQ);
    boolean porPeso=f.optBoolean("porPeso")||estado.nomePorPeso(nome(f));
    final EditText campoPeso=porPeso?campo("Peso em gramas (pode deixar vazio)",
      "",InputType.TYPE_CLASS_NUMBER):null;
    if(porPeso){ caixa.addView(rotuloCampo("Peso (gramas)"));
      caixa.addView(campoPeso); }
    long precoRef=f.optLong("precoReferenciaCentavos");
    if(precoRef<=0)precoRef=estado.referencia(nome(f),
      Estado.marcaPreferida(f));
    final EditText campoPreco=campoDinheiro(
      porPeso?"Preço total de gôndola (R$)":"Preço de gôndola, cada um (R$)",
      precoRef);
    caixa.addView(rotuloCampo(porPeso
      ?"Preço total de gôndola (R$)":"Preço de gôndola, cada um (R$)"));
    caixa.addView(campoPreco);
    new AlertDialog.Builder(this)
      .setTitle("✓ Comprei "+nome(f))
      .setView(caixa)
      .setPositiveButton("✓ Comprei",(d,w)->{
        estadoAntesVoz=estado.paraJson();
        int peso=campoPeso==null?0:Math.max(0,parseIntSeguro(
          campoPeso.getText().toString(),0));
        long preco=Logica.parsePrecoDigitado(campoPreco.getText().toString());
        String aviso=estado.comprarFalta(f,qtd[0],peso,preco,unidade[0]);
        ultimoResumo=aviso;
        ultimoItem=null;
        JSONArray a=estado.itens();
        for(int k=a.length()-1;k>=0;k--){ JSONObject i=a.optJSONObject(k);
          if(i!=null&&Estado.itemSemanal(i)
              &&"peguei".equals(i.optString("status"))
              &&Logica.semAcento(i.optString("nome"))
                .equals(Logica.semAcento(nome(f)))){ ultimoItem=i; break; } }
        listaComprando="falta"; tela="carrinho";
        mudou(); toast(aviso); })
      .setNegativeButton("Cancelar",null).show(); }
  /** Catalogo proprio: UMA linha por TIPO+TAMANHO, tamanho
      discriminado (Margarina 500 g e 1 kg), marca nao aparece
      nem separa (Su 17/12/2026). Buscar, categorias, quantidade
      -/+ e + adiciona tipo+tamanho na lista atual. */
  void abrirCatalogo(final String contexto){
    LinearLayout form=new LinearLayout(this);
    form.setOrientation(LinearLayout.VERTICAL);
    form.setPadding(dp(20),dp(8),dp(20),dp(8));
    final EditText buscaCat=campo("🔎 Buscar no catálogo","",
      InputType.TYPE_CLASS_TEXT);
    form.addView(buscaCat);
    final LinearLayout listaCat=new LinearLayout(this);
    listaCat.setOrientation(LinearLayout.VERTICAL);
    ScrollView rolCat=new ScrollView(this);
    rolCat.addView(listaCat);
    form.addView(rolCat,new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,dp(430)));
    final java.util.List<JSONObject> todos=estado.catalogoItens();
    final java.util.Map<String,int[]> quantidadesCat=new java.util.HashMap<>();
    final Runnable[] desenharCat=new Runnable[1];
    desenharCat[0]=()->{
      listaCat.removeAllViews();
      String q=Logica.semAcento(buscaCat.getText().toString()).trim();
      String categoriaAtual=null; int mostrados=0;
      for(JSONObject itemCat:todos){
        String nomeCat=itemCat.optString("nome","");
        String tamanhoCat=itemCat.optString("tamanho","");
        if(!q.isEmpty()&&!Logica.semAcento(nomeCat).contains(q)
            &&!Logica.semAcento(tamanhoCat).contains(q))continue;
        String cat=itemCat.optString("categoria","Outros");
        if(!cat.equals(categoriaAtual)){
          categoriaAtual=cat;
          TextView titCat=texto(cat,16,COR_CAT,true);
          titCat.setPadding(0,dp(14),0,dp(2));
          listaCat.addView(titCat); }
        mostrados++;
        LinearLayout linhaCat=new LinearLayout(this);
        linhaCat.setOrientation(LinearLayout.HORIZONTAL);
        linhaCat.setGravity(Gravity.CENTER_VERTICAL);
        linhaCat.setPadding(0,dp(8),0,dp(8));
        LinearLayout meioCat=new LinearLayout(this);
        meioCat.setOrientation(LinearLayout.VERTICAL);
        meioCat.addView(texto(Logica.emojiItem(nomeCat,cat)+" "+nomeCat,
          17,COR_TEXTO,false));
        meioCat.addView(texto((tamanhoCat.isEmpty()?"":tamanhoCat+" · ")
          +itemCat.optString("unidade","un"),13,CINZA,false));
        linhaCat.addView(meioCat,new LinearLayout.LayoutParams(
          0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        String chaveCat=Logica.semAcento(nomeCat)+"|"
          +Logica.semAcento(tamanhoCat);
        final int[] qtdCat=quantidadesCat.computeIfAbsent(
          chaveCat,k->new int[]{1});
        final String[] unidadeCat={
          Logica.unidadeValida(itemCat.optString("unidade","un"))};
        linhaCat.addView(seletorQuantidade(qtdCat,unidadeCat,true));
        Button mais=botaoPrimario("+");
        mais.setTextSize(20);
        mais.setContentDescription("Adicionar "+nomeCat
          +(tamanhoCat.isEmpty()?"":" "+tamanhoCat)+" na lista");
        mais.setOnClickListener(v->{
          int qtdAdd=Math.max(1,qtdCat[0]);
          if("falta".equals(contexto)){
            JSONObject fAdd=estado.adicionarFaltaTamanho(
              nomeCat,qtdAdd,tamanhoCat);
            try{ fAdd.put("unidade",unidadeCat[0]);
              fAdd.put("atualizadoEm",System.currentTimeMillis());
            }catch(Exception e){}
            mudou(); toast(Logica.rotuloQuantidade(qtdAdd,unidadeCat[0])
              +" de "+nomeCat+" na Semanal 🏠");
          } else {
            JSONObject existente=estado.acharPorNome(
              tamanhoCat.isEmpty()?nomeCat:nomeCat+" "+tamanhoCat);
            if(existente!=null&&!existente.optBoolean("excluido")
                &&!Estado.itemSemanal(existente)
                &&!"peguei".equals(existente.optString("status"))){
              try{ existente.put("qtd",
                  Math.max(1,existente.optInt("qtd",1))+qtdAdd);
                existente.put("unidade",unidadeCat[0]);
                if(!tamanhoCat.isEmpty())
                  existente.put("tamanhoEmbalagem",tamanhoCat);
                existente.put("atualizadoEm",System.currentTimeMillis());
              }catch(Exception e){}
            } else {
              JSONObject novoCat=Estado.novoItem(nomeCat,cat,qtdAdd,
                estado.referencia(nomeCat,""),"");
              try{ novoCat.put("unidade",unidadeCat[0]);
                if(!tamanhoCat.isEmpty())
                  novoCat.put("tamanhoEmbalagem",tamanhoCat);
              }catch(Exception e){}
              estado.adicionar(novoCat); }
            mudou(); toast(Logica.rotuloQuantidade(qtdAdd,unidadeCat[0])
              +" de "+nomeCat+" na Mensal 🛒"); }
          desenharCat[0].run(); });
        LinearLayout.LayoutParams lpMais=new LinearLayout.LayoutParams(dp(46),dp(48));
        lpMais.leftMargin=dp(6);
        linhaCat.addView(mais,lpMais);
        listaCat.addView(linhaCat); }
      if(mostrados==0)listaCat.addView(textoApoio(
        "Nada no seu catálogo com esse nome ainda.")); };
    buscaCat.addTextChangedListener(new TextWatcher(){
      public void beforeTextChanged(CharSequence s,int a,int b,int c){}
      public void onTextChanged(CharSequence s,int a,int b,int c){}
      public void afterTextChanged(Editable e){ desenharCat[0].run(); } });
    desenharCat[0].run();
    new AlertDialog.Builder(this).setTitle("Catálogo de itens")
      .setView(form).setPositiveButton("Pronto",null).show(); }

  /** Campo rapido no topo da lista: digita com autocomplete,
      escolhe quantidade -/+ e unidade, toca + Adicionar.
      Aceita "2 leite 4,50" (quantidade digitada manda). */
  View campoRapidoTopo(final String contexto){
    LinearLayout caixa=new LinearLayout(this);
    caixa.setOrientation(LinearLayout.VERTICAL);
    caixa.setBackgroundColor(Color.WHITE);
    caixa.setPadding(0,dp(4),0,dp(6));
    LinearLayout linha=new LinearLayout(this);
    linha.setOrientation(LinearLayout.HORIZONTAL);
    linha.setGravity(Gravity.CENTER_VERTICAL);
    final EditText campoRapido=campo("＋  O que falta pegar?","",
      InputType.TYPE_CLASS_TEXT);
    campoRapido.setBackground(fundo(Color.WHITE,99));
    campoRapido.setPadding(dp(16),dp(12),dp(16),dp(12));
    final String[] marcaRapida={""};
    final String[] categoriaRapida={""};
    final int[] qtdRapida={1};
    final String[] unidadeRapida={"un"};
    Button adicionar=botaoPrimario("+ Adicionar");
    adicionar.setTextSize(15*escalaLetra()/Logica.LETRA_MEDIA);
    adicionar.setOnClickListener(v->{
      String textoRapido=campoRapido.getText().toString().trim();
      if(textoRapido.isEmpty()){
        toast("Me diz o que falta pegar 🙂");
        campoRapido.requestFocus(); return; }
      String[] rapido=Logica.interpretarAdicaoRapida(textoRapido);
      String[] nomeMarca=Logica.extrairMarca(rapido[0]);
      String marcaItem=marcaRapida[0].isEmpty()
        ?nomeMarca[1]:marcaRapida[0];
      boolean qtdDigitada=textoRapido.matches("^\\d+\\s+.*");
      int q=qtdDigitada?Math.max(1,Integer.parseInt(rapido[1]))
        :Math.max(1,qtdRapida[0]);
      long precoRapido=Long.parseLong(rapido[2]);
      if("falta".equals(contexto)){
        JSONObject existenteF=estado.acharFalta(nomeMarca[0]);
        int antesF=existenteF!=null?existenteF.optInt("qtd",1):0;
        JSONObject f=estado.adicionarFalta(nomeMarca[0],q,marcaItem);
        try{ f.put("qtd",antesF+q);
          f.put("unidade",unidadeRapida[0]);
          if(!categoriaRapida[0].isEmpty())
            f.put("categoria",categoriaRapida[0]);
          if(precoRapido>0)
            f.put("precoReferenciaCentavos",precoRapido);
          f.put("atualizadoEm",System.currentTimeMillis());
        }catch(Exception e){}
        mudou(); toast(Logica.rotuloQuantidade(q,unidadeRapida[0])
          +" de "+nomeMarca[0]+" na Semanal 🏠");
      } else {
        JSONObject existente=estado.acharPorNome(nomeMarca[0]);
        if(existente!=null&&!existente.optBoolean("excluido")
            &&!Estado.itemSemanal(existente)
            &&!"peguei".equals(existente.optString("status"))){
          try{ existente.put("qtd",
              Math.max(1,existente.optInt("qtd",1))+q);
            existente.put("unidade",unidadeRapida[0]);
            if(precoRapido>0)
              existente.put("precoRefCentavos",precoRapido);
            existente.put("atualizadoEm",System.currentTimeMillis());
          }catch(Exception e){}
        } else {
          long ref=precoRapido>0?precoRapido
            :estado.referencia(nomeMarca[0],marcaItem);
          JSONObject i=Estado.novoItem(nomeMarca[0],
            categoriaRapida[0].isEmpty()
              ?Logica.categoriaSugerida(nomeMarca[0]):categoriaRapida[0],
            q,ref,marcaItem);
          try{ i.put("unidade",unidadeRapida[0]); }catch(Exception e){}
          estado.adicionar(i); }
        mudou(); toast(Logica.rotuloQuantidade(q,unidadeRapida[0])
          +" de "+nomeMarca[0]+" na Mensal 🛒"); } });
    campoRapido.setOnEditorActionListener((v,acao,ev)->{
      adicionar.performClick(); return true; });
    linha.addView(campoRapido,new LinearLayout.LayoutParams(
      0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
    LinearLayout.LayoutParams lpAdd=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.WRAP_CONTENT,dp(50));
    lpAdd.leftMargin=dp(8);
    linha.addView(adicionar,lpAdd);
    caixa.addView(linha);
    LinearLayout linhaQtd=new LinearLayout(this);
    linhaQtd.setOrientation(LinearLayout.HORIZONTAL);
    linhaQtd.setGravity(Gravity.CENTER_VERTICAL);
    linhaQtd.setPadding(0,dp(6),0,0);
    linhaQtd.addView(texto("Quantidade",15,COR_TEXTO,true));
    Space spQ=new Space(this);
    linhaQtd.addView(spQ,new LinearLayout.LayoutParams(dp(8),1));
    linhaQtd.addView(seletorQuantidade(qtdRapida,unidadeRapida));
    final Spinner spUnidadeRapida=seletorUnidade(unidadeRapida[0]);
    spUnidadeRapida.setOnItemSelectedListener(
      new android.widget.AdapterView.OnItemSelectedListener(){
        public void onItemSelected(android.widget.AdapterView<?> pai,
            View v,int pos,long id){ unidadeRapida[0]=Logica.UNIDADES[pos]; }
        public void onNothingSelected(android.widget.AdapterView<?> pai){} });
    LinearLayout.LayoutParams lpSpR=new LinearLayout.LayoutParams(0,dp(48),1);
    lpSpR.leftMargin=dp(8);
    linhaQtd.addView(spUnidadeRapida,lpSpR);
    caixa.addView(linhaQtd);
    LinearLayout caixaSug=caixaAutocomplete(caixa);
    ligarAutocomplete(campoRapido,caixaSug,sug->{
      campoRapido.setText(sug.optString("nome",""));
      marcaRapida[0]=sug.optString("marca","");
      categoriaRapida[0]=sug.optString("categoria","");
      String unSug=Logica.unidadeValida(sug.optString("unidade","un"));
      unidadeRapida[0]=unSug;
      for(int k=0;k<Logica.UNIDADES.length;k++)
        if(Logica.UNIDADES[k].equals(unSug))spUnidadeRapida.setSelection(k); });
    LinearLayout.LayoutParams lpCaixa=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,
      ViewGroup.LayoutParams.WRAP_CONTENT);
    lpCaixa.topMargin=dp(10); lpCaixa.bottomMargin=dp(4);
    caixa.setLayoutParams(lpCaixa);
    return caixa; }
  void desenharLista(){
    conteudo.addView(campoRapidoTopo("lista"));
    conteudo.addView(instrucaoFlag("lista"));
    // itens logo em seguida, na ordem do seletor (corredor ou nome);
    // carrinho semanal nao polui a Mensal
    JSONArray itens=estado.itens(); boolean algum=false;
    List<JSONObject> visiveis=new ArrayList<>();
    for(int k=0;k<itens.length();k++){JSONObject i=itens.optJSONObject(k);
      if(i!=null&&!i.optBoolean("excluido")&&!Estado.itemSemanal(i)
        &&(busca.isEmpty()||Logica.semAcento(i.optString("nome")).contains(Logica.semAcento(busca))))visiveis.add(i);}
    if("nome".equals(ordenacaoAtual())){
      visiveis.sort((a,b)->compararNome(a,b));
      for(JSONObject i:visiveis){ algum=true; conteudo.addView(linhaItem(i)); }
    } else {
      for(String cat:Estado.CATEGORIAS){ List<JSONObject> daCat=new ArrayList<>();
        for(JSONObject i:visiveis)
          if(cat.equals(i.optString("categoria","Outros")))daCat.add(i);
        if(daCat.isEmpty())continue; algum=true;
        Collections.sort(daCat,(a,b)->{ int pa="peguei".equals(a.optString("status"))?1:("faltante".equals(a.optString("status"))?2:0);
          int pb="peguei".equals(b.optString("status"))?1:("faltante".equals(b.optString("status"))?2:0);
          if(pa!=pb)return Integer.compare(pa,pb);
          return Integer.compare(ordemBase(a.optString("nome")),ordemBase(b.optString("nome"))); });
        conteudo.addView(tituloCategoriaRecolhivel(cat,daCat.size()));
        if(!categoriaRecolhida(cat))
          for(JSONObject i:daCat) conteudo.addView(linhaItem(i));
      }
    }
    if(!algum){ LinearLayout vazio=colunaCard();
      vazio.addView(texto(busca.isEmpty()?"🛒 Lista vazia":"🔎 Nada encontrado",19,COR_ESC,true));
      TextView subV=textoApoio(busca.isEmpty()
        ?"Fala no microfone ou toca no + no topo."
        :"Nada com \""+busca+"\" na lista mensal.");
      subV.setPadding(0,dp(4),0,0); vazio.addView(subV); conteudo.addView(vazio); }
    if(estado.historicoVisivel().length()>0){ Button repetir=botaoDetalhe("🔁 Repetir última compra");
      repetir.setOnClickListener(v->{ int n=estado.repetirUltimaCompra(); mudou();
        Toast.makeText(this,n+" itens da última compra entraram na lista",Toast.LENGTH_LONG).show(); });
      LinearLayout.LayoutParams lpR=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,dp(40));
      lpR.topMargin=dp(10); conteudo.addView(repetir,lpR); }
    if(algum&&!modoCompras){
      conteudo.addView(botaoCheguei("lista")); }
    if(estado.totalCarrinho("lista")>0&&!modoCompras){ Button fechar=botaoPrimario("Fechar compra no caixa");
      fechar.setOnClickListener(v->fecharCompra("lista"));
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(ALT_BOTAO));
      lp.topMargin=dp(10); conteudo.addView(fechar,lp); }
  }
  // ===== modo compras: ela fala, o app risca/soma/compara =====
  void iniciarModoCompras(){
    if("livre".equals(listaComprando)&&"carrinho".equals(tela)){ /* livre fica */ }
    else if("falta".equals(tela)||"lista".equals(tela))listaComprando=tela;
    else if(!"falta".equals(ultimaLista)&&!"lista".equals(ultimaLista))
      listaComprando="livre";
    else listaComprando=ultimaLista;
    modoCompras=true; tela="carrinho";
    if(!"livre".equals(listaComprando))ultimaLista=listaComprando;
    // Padrao silencioso: aperta Falar item, fala, aperta Enviar.
    // Maos livres NAO liga sozinho; so no botao explicito.
    maosLivres=false; pararEscuta(); montarTela(); pintarBotaoMic();
  }
  void terminarModoCompras(){
    String contexto=modoCompras?listaComprando:contextoCompraAtual();
    listaComprando=contexto; tela="carrinho";
    if(!"livre".equals(contexto))ultimaLista=contexto;
    modoCompras=false; maosLivres=false; pararEscuta(); montarTela();
    long carrinho=estado.totalCarrinho(contexto), limite=estado.limite(contexto);
    long infiltrados=0, referencia=0; int riscados=0, faltantes=0;
    JSONArray a=estado.itens();
    StringBuilder faltou=new StringBuilder();
    for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido"))continue;
      boolean semanal=Estado.itemSemanal(i);
      if("falta".equals(contexto)&&!semanal)continue;
      if("lista".equals(contexto)&&semanal)continue;
      if("peguei".equals(i.optString("status"))){ riscados++;
        if(i.optBoolean("infiltrado"))infiltrados+=Estado.subtotalItem(i);
        else if(!i.optBoolean("porPeso")){
          long refG=estado.referenciaGondolaAnterior(i.optString("nome"),
            Estado.marcaDoItem(i),Estado.tamanhoItem(i)[3]);
          long gondola=i.optLong("precoGondolaCentavos")>0
            ?i.optLong("precoGondolaCentavos"):i.optLong("precoCentavos");
          if(refG>0&&gondola>0)
            referencia+=(gondola-refG)*i.optInt("qtd",1); } }
      else if(Estado.flagCarrinho(i)){ faltantes++;
        if(faltou.length()>0)faltou.append(", ");
        faltou.append(nome(i)); } }
    if("falta".equals(contexto)){
      JSONArray fs=estado.faltas();
      for(int k=0;k<fs.length();k++){ JSONObject f=fs.optJSONObject(k);
        if(f!=null&&!f.optBoolean("excluido")
            &&Estado.flagCarrinho(f)){ faltantes++;
          if(faltou.length()>0)faltou.append(", ");
          faltou.append(nome(f)); } } }
    if(carrinho<=0||riscados==0){
      final String contextoZero=contexto;
      new AlertDialog.Builder(this).setTitle("Carrinho zerado")
        .setMessage(riscados==0
          ?"Nada foi riscado ainda, então não vou arquivar compra de R$ 0,00 no histórico."
          :"Tem item riscado sem preço, então o carrinho está R$ 0,00. Não vou arquivar assim; volta e informa o preço de gôndola.")
        .setPositiveButton("Continuar comprando",(d,w)->{
          listaComprando=contextoZero;
          if(!"livre".equals(contextoZero))ultimaLista=contextoZero;
          tela="carrinho"; iniciarModoCompras(); })
        .setNegativeButton("Sair sem arquivar",(d,w)->{
          estadoAntesVoz=estado.paraJson();
          String aviso=estado.sairSemArquivar(contextoZero);
          ultimoResumo=aviso; ultimoItem=null; mudou(); })
        .show();
      return; }
    StringBuilder resumo=new StringBuilder();
    resumo.append("Valor previsto da nota: ").append(Logica.fmt(carrinho))
      .append("  ·  ").append(plural(riscados,"item riscado","itens riscados"));
    if(limite>0){
      long faltam=Logica.faltamLimite(limite,carrinho);
      resumo.append(faltam>=0?"\nFaltaram "+Logica.fmt(faltam)+" pro limite de "+Logica.fmt(limite)
        :"\n⚠ Passou "+Logica.fmt(-faltam)+" do limite de "+Logica.fmt(limite)); }
    if("lista".equals(contexto)&&infiltrados>0)
      resumo.append("\n🧺 Infiltrados na mensal: ").append(Logica.fmt(infiltrados));
    if(referencia!=0)
      resumo.append(referencia>0
        ?"\n📈 Gôndola "+Logica.fmt(referencia)+" a mais que na compra anterior"
        :"\n▼ Gôndola "+Logica.fmt(-referencia)+" a menos que na compra anterior");
    if(faltantes>0)resumo.append("\nNão riscou (").append(faltantes).append("): ").append(faltou);
    resumo.append("\n\nAgora lê o QR do cupom: tem que bater com o previsto. Se a nota cobrar a mais que a gôndola, eu te aviso item a item.");
    final String contextoFinal=contexto;
    new AlertDialog.Builder(this).setTitle("✓ Terminei")
      .setMessage(resumo.toString())
      .setPositiveButton("📷 Ler QR do cupom",(d,w)->abrirLeitorQr())
      .setNeutralButton("Fechar manual",(d,w)->fecharCompra(contextoFinal))
      .setNegativeButton("Continuar comprando",(d,w)->{
        listaComprando=contextoFinal;
        if(!"livre".equals(contextoFinal))ultimaLista=contextoFinal;
        tela="carrinho"; iniciarModoCompras(); })
      .show();
  }
  int ordemBase(String nome){ for(int k=0;k<Estado.BASE.length;k++)
      if(Logica.semAcento((String)Estado.BASE[k][0]).equals(Logica.semAcento(nome)))return k;
    return 1000; }
  View linhaItem(final JSONObject i){ return linhaItem(i,false); }
  View linhaItem(final JSONObject i,final boolean noCarrinho){
    LinearLayout c=new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
    aplicarCard(c);
    c.setPadding(0,dpCard(13),0,dpCard(11));
    LinearLayout topoItem=new LinearLayout(this);
    topoItem.setOrientation(LinearLayout.HORIZONTAL);
    topoItem.setGravity(Gravity.CENTER_VERTICAL);
    String status=i.optString("status");
    boolean pegou="peguei".equals(status);
    boolean comFlag=Estado.flagCarrinho(i);
    // Opcao B: lista branca (marcado ou nao); no Carrinho, fundo
    // azul claro pra nao confundir intencao com compra
    c.setBackground(fundo(noCarrinho?COR_SUAVE:Color.WHITE,14));
    LinearLayout meio=new LinearLayout(this); meio.setOrientation(LinearLayout.VERTICAL);
    // Na lista nao tem marca nem valor (Su 18/12/2026): so o item
    // e o selo "comprar X". Marca/valor moram no Carrinho, ao pegar.
    boolean metaCompleta=!noCarrinho&&!pegou&&estado.metaCompletaLista(i);
    String marcaLinha=pegou&&noCarrinho?Estado.marcaDoItem(i):"";
    TextView tn=textoSpec("",18,pegou||!comFlag?CINZA:COR_TEXTO,false);
    android.text.SpannableString rot=new android.text.SpannableString(
      nome(i)+(marcaLinha.isEmpty()?"":" · "+marcaLinha)
      +(i.optBoolean("infiltrado")?" · infiltrado":""));
    if(!marcaLinha.isEmpty()||i.optBoolean("infiltrado"))
      rot.setSpan(new android.text.style.ForegroundColorSpan(CINZA),
        nome(i).length(),rot.length(),
        android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    tn.setText(rot);
    if(pegou)tn.setPaintFlags(tn.getPaintFlags()|Paint.STRIKE_THRU_TEXT_FLAG);
    meio.addView(tn);
    String sub="";
    if(noCarrinho&&pegou&&i.optBoolean("porPeso")) sub=i.optInt("pesoGramas")+" g × "+Logica.fmt(i.optLong("precoKgCentavos"))+"/kg";
    else if(noCarrinho&&pegou) sub=qtdFmt(i.optInt("qtd",1))
      +(i.optLong("precoCentavos")>0
      ?"  ·  "+Logica.fmt(i.optLong("precoCentavos"))+" cada (gôndola)"
      :"  ·  falta o preço");
    if("faltante".equals(status))sub=(sub.isEmpty()?"":sub+"  ·  ")+"→ vai pra próxima lista";
    if(!sub.isEmpty())meio.addView(texto(sub,14,CINZA,false));
    if(!pegou&&!metaCompleta&&!noCarrinho)
      topoItem.addView(botaoFlagCarrinho(i));
    else topoItem.addView(espacoSlotLinha());
    topoItem.addView(textoEmoji(nome(i),i.optString("categoria","Outros")));
    topoItem.addView(meio,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
    if(pegou&&!noCarrinho){
      // pegou na lista: riscado, sem marca/valor (valor no Carrinho)
      Button tirarLista=botaoAcaoPrevia("🗑 Excluir",false);
      tirarLista.setTextColor(VERMELHO);
      tirarLista.setContentDescription("Excluir "+nome(i)+" do carrinho");
      tirarLista.setOnClickListener(v->{ estadoAntesVoz=estado.paraJson();
        String aviso=estado.excluirDoCarrinho(i);
        ultimoResumo=aviso; ultimoItem=null; mudou(); });
      topoItem.addView(tirarLista); }
    else if(pegou){ TextView valor=textoSpec(Logica.fmt(Estado.subtotalItem(i)),18,COR,true);
      valor.setSingleLine(true); valor.setPadding(dp(10),0,dp(8),0); topoItem.addView(valor);
      Button tirar=botaoAcaoPrevia("Excluir",false); tirar.setTextColor(VERMELHO);
      tirar.setContentDescription("Excluir "+nome(i)+" do carrinho");
      tirar.setOnClickListener(v->{ estadoAntesVoz=estado.paraJson();
        String aviso=estado.excluirDoCarrinho(i);
        ultimoResumo=aviso; ultimoItem=null; mudou(); });
      topoItem.addView(tirar); }
    else if(!noCarrinho){ topoItem.addView(seloComprarLista(i)); }
    else { int comprarDir=estado.quantidadeComprarItem(i);
      TextView qtdDir=textoSpec(comprarDir<=0?"comprar 0"
        :Logica.rotuloQuantidade(comprarDir,i.optString("unidade","un")),
        18,COR,true);
      qtdDir.setGravity(Gravity.END); qtdDir.setSingleLine(true);
      qtdDir.setPadding(dp(10),0,0,0); topoItem.addView(qtdDir); }
    c.addView(topoItem);
    if(!pegou){
      // Comprei e Excluir nomeados na linha (Su: cade o excluir na
      // lista) — sem esconder no modal
      LinearLayout acoesItem=new LinearLayout(this);
      acoesItem.setOrientation(LinearLayout.HORIZONTAL);
      acoesItem.setPadding(dp(89),dp(9),0,0);
      Button compreiItem=botaoAcaoPrevia("✓ Comprei",true);
      compreiItem.setContentDescription("Comprei "+nome(i));
      compreiItem.setOnClickListener(v->dialogoCompreiItem(i));
      acoesItem.addView(compreiItem);
      Button excluirItem=botaoAcaoPrevia("🗑 Excluir",false);
      excluirItem.setTextColor(VERMELHO);
      excluirItem.setContentDescription(noCarrinho
        ?"Excluir "+nome(i)+" do carrinho: volta pra lista desmarcado"
        :"Excluir "+nome(i)+" da lista");
      excluirItem.setOnClickListener(v->{
        if(noCarrinho){
          estadoAntesVoz=estado.paraJson();
          String aviso=estado.excluirDoCarrinho(i);
          ultimoResumo=aviso; ultimoItem=null; mudou();
          return; }
        confirmarExclusao("Excluir "+nome(i)+" da lista?",
          "Ele sai da lista mensal de vez e não volta sozinho ao "
          +"sincronizar. O estoque e o histórico não mudam.",
          "Excluir",()->{
            estadoAntesVoz=estado.paraJson();
            estado.excluirItemLista(i);
            try{ JSONObject ref=new JSONObject();
              ref.put("nome",nome(i));
              if(!Estado.saborItem(i).isEmpty())
                ref.put("sabor",Estado.saborItem(i));
              estado.excluirFaltaManual(ref);
            }catch(Exception e){}
            mudou(); toast(nome(i)+" saiu da lista 🗑"); }); });
      LinearLayout.LayoutParams lpExcI=new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT,
        ViewGroup.LayoutParams.WRAP_CONTENT);
      lpExcI.leftMargin=dp(8);
      acoesItem.addView(excluirItem,lpExcI);
      c.addView(acoesItem); }
    c.setOnClickListener(v->abrirItem(i));
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
    c.setLayoutParams(lp); return c;
  }
  /** Chip pequeno de filtro: uma linha, texto inteiro, sem ocupar meia
      tela (print da Su: duas fileiras de botoes enormes antes das compras). */
  Button chipPequeno(String rotulo,boolean ativo){
    Button chip=botao(rotulo,ativo?COR:Color.WHITE,ativo?Color.WHITE:COR_ESC);
    chip.setTextSize(15f*escalaLetra());
    chip.setPadding(dp(10),dp(2),dp(10),dp(2));
    return chip; }
  /** Apelido do local (chip curto): toque longo no chip ou no local do
      card. Vazio volta pro primeiro nome. Nao edita a compra — e so o
      nome de exibicao, vale ate pra compra QR travada. */
  AlertDialog dialogoApelido=null;
  void editarApelidoLocal(final String local){
    if(dialogoApelido!=null&&dialogoApelido.isShowing())dialogoApelido.dismiss();
    LinearLayout form=new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL);
    form.setPadding(dp(18),dp(8),dp(18),0);
    form.addView(texto(local,16,CINZA,false));
    final EditText e=campo("Nome curto do local",
      estado.apelidoLocal(local),InputType.TYPE_CLASS_TEXT);
    form.addView(e);
    dialogoApelido=new AlertDialog.Builder(this).setTitle("📍 Apelido do local").setView(form)
      .setPositiveButton("Salvar",(d,w)->{ estado.definirApelidoLocal(local,e.getText().toString());
        mudou(); toast("Local aparece como: "+estado.apelidoLocal(local)); })
      .setNegativeButton("Cancelar",null)
      .setOnDismissListener(d->dialogoApelido=null).show(); }

  String nomeMesComparativo(String chave){
    String[] meses={"janeiro","fevereiro","março","abril","maio","junho",
      "julho","agosto","setembro","outubro","novembro","dezembro"};
    if(chave==null||chave.length()<7)return "";
    int m=Integer.parseInt(chave.substring(5,7));
    String nome=meses[Math.max(0,Math.min(11,m-1))];
    return nome.substring(0,1).toUpperCase(Locale.ROOT)+nome.substring(1); }
  /** Subtitulo da previa: "Novembro → dezembro · Assaí · preço que
      você pagou" (mes anterior capitalizado, atual minusculo). */
  String subtituloComparativo(){
    JSONObject comp=estado.comparativoUltimasMensais();
    if(comp.optInt("compras")<2)
      return "Preço que você pagou, mês a mês";
    String antes=nomeMesComparativo(comp.optString("mesAnterior"));
    String agora=nomeMesComparativo(comp.optString("mesAtual"))
      .toLowerCase(Locale.ROOT);
    return antes+" → "+agora+" · preço que você pagou"; }
  /** Aba Comparativo IGUAL a previa aprovada pela Su (16/12/2026,
      "QUE LINDOOOOO pq nao deixa igualzinho???"): resumo azul,
      ▼ CAIU / ▲ SUBIU, uma linha por item sem card, emoji a esquerda,
      nome+marca, preco anterior → atual embaixo, diferenca colorida
      a direita. Tocando abre o mes a mes e o menor preco ja pago. */
  void desenharComparativo(){
    // desenho aprovado 18/12/2026: grupo item+marca+tamanho, linha
    // mercado/data/gôndola-ou-pago, selo "mais barato", diferenca
    // subtitulo ja diz o que compara; aqui so a pista do toque
    conteudo.addView(textoApoio(
      "Toque num item pra ver a evolução."));
    JSONArray grupos=estado.comparativoPorItem();
    if(grupos.length()==0){
      LinearLayout vazio=colunaCard();
      vazio.addView(texto("📈 Ainda não dá pra comparar",19,COR_ESC,true));
      TextView subV=textoApoio("Quando o mesmo item, da mesma marca "
        +"e do mesmo tamanho, aparecer em duas compras, eu mostro "
        +"aqui onde foi mais barato.");
      subV.setPadding(0,dp(4),0,0); vazio.addView(subV);
      conteudo.addView(vazio); return; }
    SimpleDateFormat dfComp=new SimpleDateFormat("dd/MM/yyyy",
      new Locale("pt","BR"));
    for(int k=0;k<grupos.length();k++){
      final JSONObject grupo=grupos.optJSONObject(k);
      if(grupo==null)continue;
      String tituloGrupo=nomeTxt(grupo.optString("nome"))
        +(grupo.optString("marca","").isEmpty()?""
          :" · "+grupo.optString("marca"))
        +(grupo.optString("sabor","").isEmpty()?""
          :" · "+grupo.optString("sabor"))
        +(grupo.optString("tamanho","").isEmpty()
          ?" · tamanho não anotado":" · "+grupo.optString("tamanho"));
      TextView cab=textoSpec(tituloGrupo.toUpperCase(Locale.ROOT),
        14,COR_CAT,true);
      cab.setPadding(0,dp(16),0,dp(4));
      conteudo.addView(cab);
      JSONArray linhas=grupo.optJSONArray("linhas");
      if(linhas==null)continue;
      long menor=linhas.length()>0
        ?linhas.optJSONObject(0).optLong("precoCentavos"):0;
      for(int j=0;j<linhas.length();j++){
        JSONObject linhaComp=linhas.optJSONObject(j);
        if(linhaComp==null)continue;
        LinearLayout linha=new LinearLayout(this);
        linha.setOrientation(LinearLayout.HORIZONTAL);
        linha.setGravity(Gravity.CENTER_VERTICAL);
        aplicarCard(linha);
        linha.setPadding(0,dpCard(11),0,dpCard(11));
        LinearLayout meio=new LinearLayout(this);
        meio.setOrientation(LinearLayout.VERTICAL);
        String mercadoComp=linhaComp.optString("mercado","");
        meio.addView(textoSpec(mercadoComp.isEmpty()?"Mercado"
          :estado.apelidoLocal(mercadoComp),17,COR_TEXTO,false));
        meio.addView(texto(dfComp.format(new Date(linhaComp.optLong("data")))
          +" · "+grupo.optString("tipoPreco"),13.5f,CINZA,false));
        linha.addView(meio,new LinearLayout.LayoutParams(
          0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        long precoComp=linhaComp.optLong("precoCentavos");
        if(precoComp<=menor){
          TextView selo=texto("mais barato",13.5f,0xFF1C7A3F,true);
          selo.setSingleLine(true);
          selo.setBackground(fundo(0xFFE6F6EC,99));
          selo.setPadding(dp(10),dp(4),dp(10),dp(4));
          linha.addView(selo);
        } else {
          TextView dif=texto("+"+Logica.fmt(precoComp-menor),
            14.5f,VERMELHO,true);
          dif.setSingleLine(true);
          linha.addView(dif); }
        TextView valorComp=textoSpec(Logica.fmt(precoComp),18,COR_TEXTO,true);
        valorComp.setSingleLine(true);
        valorComp.setPadding(dp(10),0,0,0);
        linha.addView(valorComp);
        TextView setaComp=texto("▸",18,COR_ESC,true);
        setaComp.setPadding(dp(6),0,0,0);
        linha.addView(setaComp);
        linha.setOnClickListener(v->mostrarEvolucao(
          grupo.optString("nome"),grupo.optString("marca")));
        conteudo.addView(linha); } }
  }
  void desenharHistorico(){
    // filtro Mensal/Extra no TOPO, impossivel de perder (no print nao aparecia)
    JSONArray h=estado.historicoVisivel();
    // Acao principal SEMPRE visivel, vazio ou com compras: salvar
    // novembro nao pode fazer o Ler QR sumir (print Su v2.23).
    conteudo.addView(botaoQr());
    if(h.length()==0){ if(barraHistorico!=null)barraHistorico.setVisibility(View.GONE);
      LinearLayout vazio=colunaCard();
      vazio.addView(texto("🧾 Nenhuma compra fechada ainda",19,COR_ESC,true));
      TextView subV=textoApoio("Fecha uma compra ou lê o QR do cupom.");
      subV.setPadding(0,dp(4),0,0); vazio.addView(subV); conteudo.addView(vazio); return; }
    // Filtros COMPACTOS e FIXOS (fora da rolagem): chips pequenos numa
    // linha so; compra aparece logo, nao botao (prints da Su). QR e
    // locais dividem a segunda fileira rolavel horizontalmente.
    java.util.List<String> locaisHist=new ArrayList<>(); java.util.Set<String> vistosHist=new java.util.HashSet<>();
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k); if(r==null)continue;
      String x=Estado.localDoRegistro(r);
      if(!x.isEmpty()&&vistosHist.add(Logica.semAcento(x)))locaisHist.add(x); }
    if(barraHistorico!=null){
      barraHistorico.removeAllViews();
      barraHistorico.setVisibility(View.VISIBLE);
      // Chips quebrando em fileiras que CABEM na tela (print v2.53:
      // "Todos os l..." cortado em rolagem horizontal escondida).
      // Sem rolagem: o que nao cabe na fileira desce pra proxima,
      // rotulo inteiro sempre.
      java.util.List<Button> chipsHist=new ArrayList<>();
      String[][] tiposFiltro={{"","Todas"},{"mensal","🛒 Mensal"},{"por-fora","🧺 Semanal/Extra"}};
      for(int k=0;k<tiposFiltro.length;k++){ final String op=tiposFiltro[k][0];
        Button chip=chipPequeno(tiposFiltro[k][1],filtroTipo.equals(op));
        chip.setOnClickListener(v->{ filtroTipo=op; desenhar(); });
        chipsHist.add(chip); }
      if(locaisHist.size()>1){
        java.util.List<String> opcoes=new ArrayList<>();
        opcoes.add(""); opcoes.addAll(locaisHist);
        for(final String op:opcoes){
          boolean ativo=Logica.semAcento(filtroLocal).equals(Logica.semAcento(op));
          Button chip=chipPequeno(op.isEmpty()?"📍 Todos os lugares"
            :"📍 "+estado.apelidoLocal(op),ativo);
          chip.setOnClickListener(v->{ filtroLocal=op; desenhar(); });
          chipsHist.add(chip); } }
      LinearLayout caixaChips=new LinearLayout(this);
      caixaChips.setOrientation(LinearLayout.VERTICAL);
      caixaChips.setPadding(0,dp(2),0,dp(6));
      float largDisp=(getResources().getConfiguration().screenWidthDp-32)
        *getResources().getDisplayMetrics().density;
      LinearLayout linhaChips=null; float usado=0;
      for(Button chip:chipsHist){
        float larg=chip.getPaint().measureText(chip.getText().toString())
          +dp(24);
        if(linhaChips==null||(usado>0&&usado+dp(8)+larg>largDisp)){
          linhaChips=new LinearLayout(this);
          linhaChips.setOrientation(LinearLayout.HORIZONTAL);
          if(caixaChips.getChildCount()>0){
            LinearLayout.LayoutParams lpLinha=new LinearLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,
              ViewGroup.LayoutParams.WRAP_CONTENT);
            lpLinha.topMargin=dp(8); linhaChips.setLayoutParams(lpLinha); }
          caixaChips.addView(linhaChips); usado=0; }
        LinearLayout.LayoutParams lpChip=new LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.WRAP_CONTENT,dp(36));
        if(usado>0)lpChip.leftMargin=dp(8);
        linhaChips.addView(chip,lpChip);
        usado+=(usado>0?dp(8):0)+larg; }
      barraHistorico.addView(caixaChips); }
    // andamento das fotos do cupom, aqui no app (Su: tudo pelo app,
    // sem avisar no chat): enviada aguardando leitura ou ja lida
    {
      JSONArray fotosHist=estado.raiz.optJSONArray("fotosCupom");
      int aguardandoPartes=0; long lidaRecente=0;
      if(fotosHist!=null)for(int k=0;k<fotosHist.length();k++){
        JSONObject f=fotosHist.optJSONObject(k); if(f==null)continue;
        if("aguardando".equals(f.optString("status"))
            &&!f.optString("jpegBase64").isEmpty())aguardandoPartes++;
        else if("processada".equals(f.optString("status")))
          lidaRecente=Math.max(lidaRecente,f.optLong("atualizadoEm")); }
      String andamento=null;
      if(aguardandoPartes>0)
        andamento="📸 Cupom enviado pra Muse ler — aguardando.";
      else if(lidaRecente>0
          &&System.currentTimeMillis()-lidaRecente<7L*24*3600*1000)
        andamento="✓ Cupom lido — descontos completados abaixo.";
      if(andamento!=null){
        LinearLayout banner=new LinearLayout(this);
        banner.setOrientation(LinearLayout.VERTICAL);
        aplicarCardDestaque(banner);
        banner.addView(texto(andamento,16,COR_ESC,true));
        LinearLayout.LayoutParams lpBanner=new LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.WRAP_CONTENT);
        lpBanner.bottomMargin=dp(10); banner.setLayoutParams(lpBanner);
        conteudo.addView(banner); }
    }
    // agrupa por ano-mes, mais recente primeiro
    TreeMap<String,List<JSONObject>> porMes=new TreeMap<>(Collections.reverseOrder());
    Calendar cal=Calendar.getInstance();
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k); if(r==null)continue;
      if(!filtroLocal.isEmpty()&&!Logica.semAcento(Estado.localDoRegistro(r)).equals(Logica.semAcento(filtroLocal)))continue;
      if(!filtroTipo.isEmpty()){ String tipoR=Estado.tipoCompra(r);
        if(!filtroTipo.equals(tipoR)&&!Estado.TIPO_MISTA.equals(tipoR))continue; }
      cal.setTimeInMillis(r.optLong("data"));
      String chave=String.format(Locale.ROOT,"%04d-%02d",cal.get(Calendar.YEAR),cal.get(Calendar.MONTH)+1);
      porMes.computeIfAbsent(chave,x->new ArrayList<>()).add(r); }
    if(porMes.isEmpty()){ LinearLayout vazio=colunaCard();
      vazio.addView(texto("🧾 Nenhuma compra registrada",19,COR_ESC,true));
      TextView subV=textoApoio(filtroLocal.isEmpty()?""
        :"Nenhuma compra no "+nomeTxt(filtroLocal)+" ainda.");
      subV.setPadding(0,dp(4),0,0); vazio.addView(subV); conteudo.addView(vazio);
      return; }
    String[] meses={"Janeiro","Fevereiro","Março","Abril","Maio","Junho","Julho","Agosto","Setembro","Outubro","Novembro","Dezembro"};
    SimpleDateFormat df=new SimpleDateFormat("dd/MM/yyyy 'às' HH:mm",new Locale("pt","BR"));
    Long totalMesAnterior=null; String nomeMesAnterior=null;
    // comparacao precisa do mes anterior cronologico: calcula totais antes
    Map<String,Long> totais=new HashMap<>();
    for(Map.Entry<String,List<JSONObject>> e:porMes.entrySet()){ long t=0;
      for(JSONObject r:e.getValue())t+=r.optLong("totalCentavos"); totais.put(e.getKey(),t); }
    List<String> chaves=new ArrayList<>(porMes.keySet());
    for(int idx=0;idx<chaves.size();idx++){ String chave=chaves.get(idx);
      List<JSONObject> compras=porMes.get(chave);
      String ordemHist=ordenacaoAtual();
      if("valor".equals(ordemHist))Collections.sort(compras,(a,b)->{
        int c=Long.compare(b.optLong("totalCentavos"),a.optLong("totalCentavos"));
        return c!=0?c:Long.compare(b.optLong("data"),a.optLong("data")); });
      else if("local".equals(ordemHist))Collections.sort(compras,(a,b)->{
        int c=Logica.semAcento(Estado.localDoRegistro(a))
          .compareTo(Logica.semAcento(Estado.localDoRegistro(b)));
        return c!=0?c:Long.compare(b.optLong("data"),a.optLong("data")); });
      else Collections.sort(compras,(a,b)->Long.compare(b.optLong("data"),a.optLong("data")));
      long total=totais.get(chave); int ano=Integer.parseInt(chave.substring(0,4));
      int mes=Integer.parseInt(chave.substring(5,7));
      int anoAtual=Calendar.getInstance().get(Calendar.YEAR);
      String nomeMes=meses[mes-1]+(ano==anoAtual?"":"/"+ano);
      LinearLayout cabMes=new LinearLayout(this); cabMes.setOrientation(LinearLayout.VERTICAL);
      aplicarCard(cabMes); cabMes.setPadding(0,dp(14),0,dp(4));
      // primeiro mes nasce aberto, mas a seta TEM que encolher
      // (Su 17/12/2026: dezembro nao encolhia -- idx==0 forcava)
      boolean aberto=idx==0?!mesesFechados.contains(chave)
        :mesesAbertos.contains(chave);
      LinearLayout topoMes=new LinearLayout(this);
      topoMes.setOrientation(LinearLayout.HORIZONTAL);
      topoMes.setGravity(Gravity.CENTER_VERTICAL);
      topoMes.addView(textoSpec((aberto?"▼ ":"▶ ")+nomeMes,24,COR_TEXTO,true),
        new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
      TextView totalMes=textoSpec(Logica.fmt(total),24,COR_TEXTO,true);
      totalMes.setSingleLine(true); totalMes.setGravity(Gravity.END);
      totalMes.setPadding(dp(10),0,0,0); topoMes.addView(totalMes);
      cabMes.addView(topoMes);
      long[] splitMes=estado.totaisDoMes(ano,mes-1);
      cabMes.addView(textoSpec("Mensal "+Logica.fmt(splitMes[0])
        +(splitMes[1]>0?" · Semanal/Extra "+Logica.fmt(splitMes[1]):""),15,CINZA,false));
      final boolean abertoMes=aberto; final boolean primeiroMes=idx==0;
      cabMes.setOnClickListener(v->{
        if(primeiroMes){ if(abertoMes)mesesFechados.add(chave);
          else mesesFechados.remove(chave); }
        else if(abertoMes)mesesAbertos.remove(chave);
        else mesesAbertos.add(chave);
        desenhar(); });
      if(!aberto&&!compras.isEmpty()){
        // Mes fechado nao vira vazio gigante: a compra mais recente
        // aparece resumida (data/local/tipo/valor), itens so ao abrir.
        JSONObject ultima=compras.get(0);
        for(JSONObject r0:compras)
          if(r0.optLong("data")>ultima.optLong("data"))ultima=r0;
        LinearLayout linhaUltima=new LinearLayout(this);
        linhaUltima.setOrientation(LinearLayout.HORIZONTAL);
        linhaUltima.setGravity(Gravity.CENTER_VERTICAL);
        linhaUltima.setPadding(0,dp(10),0,dp(6));
        String localUltima=Estado.localDoRegistro(ultima);
        String tipoUltima=Estado.TIPO_POR_FORA.equals(
          Estado.tipoCompra(ultima))?"Semanal/Extra"
          :Estado.TIPO_MISTA.equals(Estado.tipoCompra(ultima))
            ?"Mista":"Mensal";
        SimpleDateFormat dfUltima=new SimpleDateFormat(
          "dd/MM",new Locale("pt","BR"));
        linhaUltima.addView(textoSpec(dfUltima.format(
          new Date(ultima.optLong("data")))
          +(localUltima.isEmpty()?"":" · "
            +estado.apelidoLocal(localUltima))
          +" · "+tipoUltima,16,COR_TEXTO,false),
          new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT,1));
        TextView valorUltima=textoSpec(
          Logica.fmt(ultima.optLong("totalCentavos")),16,COR,true);
        valorUltima.setSingleLine(true);
        valorUltima.setGravity(Gravity.END);
        valorUltima.setPadding(dp(10),0,0,0);
        linhaUltima.addView(valorUltima);
        cabMes.addView(linhaUltima); }
      LinearLayout.LayoutParams lpM=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
      lpM.topMargin=dp(4); cabMes.setLayoutParams(lpM); conteudo.addView(cabMes);
      if(!aberto)continue;
      for(JSONObject r:compras){
        LinearLayout c=new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
        aplicarCard(c);
        String mercado=Estado.localDoRegistro(r);
        c.setPadding(0,dpCard(13),0,dpCard(13));
        LinearLayout cabCompra=new LinearLayout(this);
        cabCompra.setOrientation(LinearLayout.HORIZONTAL);
        cabCompra.setGravity(Gravity.CENTER_VERTICAL);
        SimpleDateFormat dfCurto=new SimpleDateFormat("dd/MM/yyyy",new Locale("pt","BR"));
        String tipoRotulo=Estado.TIPO_POR_FORA.equals(Estado.tipoCompra(r))
          ?"Compra semanal/extra":Estado.TIPO_MISTA.equals(Estado.tipoCompra(r))
            ?"Compra mista":"Compra mensal";
        int nItensCompra=r.optJSONArray("itens")==null?0
          :r.optJSONArray("itens").length();
        LinearLayout meioCompra=new LinearLayout(this);
        meioCompra.setOrientation(LinearLayout.VERTICAL);
        meioCompra.addView(textoSpec(dfCurto.format(new Date(r.optLong("data")))
          +(mercado.isEmpty()?"":" · "+estado.apelidoLocal(mercado)),
          17,COR_TEXTO,true));
        meioCompra.addView(texto(tipoRotulo+" · "
          +plural(nItensCompra,"item","itens"),14,CINZA,false));
        cabCompra.addView(meioCompra,
          new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        String idCompra=r.optString("id");
        boolean compraAberta=comprasAbertas.contains(idCompra);
        if(compraAberta&&!mercado.isEmpty()){
          TextView lapisLocal=texto("✏️ Local",14,COR_ESC,true);
          lapisLocal.setContentDescription("Apelido do local "+mercado);
          lapisLocal.setPadding(dp(10),dp(8),dp(2),dp(8));
          lapisLocal.setOnClickListener(v->editarApelidoLocal(mercado));
          cabCompra.addView(lapisLocal); }
        TextView valorCompra=textoSpec(Logica.fmt(r.optLong("totalCentavos")),22,COR_TEXTO,true);
        valorCompra.setSingleLine(true); valorCompra.setGravity(Gravity.END);
        valorCompra.setPadding(dp(10),0,0,0);
        cabCompra.addView(valorCompra);
        c.addView(cabCompra);
        boolean travadaQr=Estado.compraTravadaQr(r);
        if(Estado.TIPO_MISTA.equals(Estado.tipoCompra(r)))
          c.addView(chipTipoCompra(r));
        // Bloco de informacoes no desenho EXATO da Su: 2 POR LINHA em
        // grade, valor juntinho do rotulo, respiro vertical entre linhas
        // e horizontal entre colunas, sem vao branco. Ultima linha
        // (pagou a mais/menos) ocupa a largura toda. Faltando dado, a
        // grade se rearranja 2 por linha sem buraco. Fonte grande:
        // empilha 1 por linha, nunca corta texto.
        java.util.List<String[]> resumoCompra=compraAberta
          ?Estado.linhasResumoCompra(r):new ArrayList<>();
        java.util.List<String[]> grade=new ArrayList<>();
        String[] linhaComparacao=null; String[] linhaSemDono=null;
        for(String[] lr:resumoCompra){
          if(lr[0].startsWith("📈")||lr[0].startsWith("▼")
              ||lr[0].startsWith("Pagou igual"))linhaComparacao=lr;
          else if(lr[0].contains("sem item identificado"))linhaSemDono=lr;
          else grade.add(lr); }
        boolean duasColunas=true; // grade 2 por linha aprovada, tambem na letra maior
        for(int k=0;k<grade.size();k+=duasColunas?2:1){
          LinearLayout linhaGrade=new LinearLayout(this);
          linhaGrade.setOrientation(LinearLayout.HORIZONTAL);
          linhaGrade.setPadding(0,dp(4),0,dp(4));
          TextView celula=texto(grade.get(k)[0],13.5f,CINZA,false);
          linhaGrade.addView(celula,new LinearLayout.LayoutParams(
            0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
          if(duasColunas&&k+1<grade.size()){
            Space respiroGrade=new Space(this);
            linhaGrade.addView(respiroGrade,new LinearLayout.LayoutParams(dp(16),1));
            TextView celula2=texto(grade.get(k+1)[0],13.5f,CINZA,false);
            linhaGrade.addView(celula2,new LinearLayout.LayoutParams(
              0,ViewGroup.LayoutParams.WRAP_CONTENT,1)); }
          else if(duasColunas){ Space respiroGrade=new Space(this);
            linhaGrade.addView(respiroGrade,new LinearLayout.LayoutParams(dp(16),1));
            linhaGrade.addView(new Space(this),new LinearLayout.LayoutParams(
              0,ViewGroup.LayoutParams.WRAP_CONTENT,1)); }
          c.addView(linhaGrade); }
        if(linhaSemDono!=null){
          // desconto que a nota nao discriminou: linha honesta, largura
          // toda, sem ratear pra item nenhum (decisao da Su)
          TextView semDono=texto(linhaSemDono[0],14,CINZA,false);
          semDono.setPadding(0,dp(4),0,dp(4)); c.addView(semDono); }
        if(linhaComparacao!=null){
          int corComp=linhaComparacao[0].startsWith("▼")?0xFF2E7D32:VERMELHO;
          TextView comp=texto(linhaComparacao[0],15,corComp,true);
          comp.setPadding(0,dp(6),0,dp(4)); c.addView(comp); }
        if(compraAberta&&travadaQr)
          c.addView(texto("📷 QR confirmado · compra travada, não editável",
            15,COR_ESC,true));
        LinearLayout linhaVerItens=new LinearLayout(this);
        linhaVerItens.setOrientation(LinearLayout.HORIZONTAL);
        linhaVerItens.setPadding(0,dp(10),0,dp(2));
        Button verItens=botaoAcaoPrevia(compraAberta
          ?"▾ Esconder itens":"🧾 Ver itens",false);
        verItens.setOnClickListener(v->{
          if(comprasAbertas.contains(idCompra))comprasAbertas.remove(idCompra);
          else comprasAbertas.add(idCompra); desenhar(); });
        linhaVerItens.addView(verItens);
        if(travadaQr){
          Button notaConf=botaoAcaoPrevia("🔒 Nota conferida",false);
          notaConf.setContentDescription("Nota conferida por QR, compra travada");
          notaConf.setOnClickListener(v->toast(
            "Compra confirmada por QR: travada, não editável 🔒"));
          LinearLayout.LayoutParams lpNota=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT);
          lpNota.leftMargin=dp(8);
          linhaVerItens.addView(notaConf,lpNota); }
        c.addView(linhaVerItens);
        if(compraAberta&&r.optJSONArray("itens")!=null){
          JSONArray its=r.optJSONArray("itens");
          for(int k=0;k<its.length();k++){ final JSONObject it=its.optJSONObject(k); if(it==null)continue;
            // duas colunas: descricao (quebra a vontade) x valor a direita
            // inquebravel — nunca "= R$" numa linha e o numero orfao na outra
            LinearLayout linhaItemHist=new LinearLayout(this);
            linhaItemHist.setOrientation(LinearLayout.HORIZONTAL);
            linhaItemHist.setGravity(Gravity.CENTER_VERTICAL);
            String linhaDesconto=Estado.linhaDescontoItem(it);
            String eanHist=eanDoItem(it);
            linhaItemHist.setPadding(dp(6),dp(8),dp(6),
              linhaDesconto.isEmpty()&&eanHist.isEmpty()?dp(8):dp(2));
            TextView linha=texto(Estado.descricaoItemHistorico(it,
              Estado.TIPO_MISTA.equals(Estado.tipoCompra(r))),16,COR_TEXTO,false);
            linhaItemHist.addView(textoEmoji(nome(it),
              it.optString("categoria",Logica.categoriaSugerida(nome(it)))));
            linhaItemHist.addView(linha,new LinearLayout.LayoutParams(
              0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
            TextView valorItem=texto(Estado.valorItemHistorico(it),16,COR_TEXTO,true);
            valorItem.setSingleLine(true); valorItem.setGravity(Gravity.END);
            valorItem.setPadding(dp(10),0,0,0);
            linhaItemHist.addView(valorItem);
            linhaItemHist.setOnClickListener(v->mostrarEvolucao(nome(it),Estado.marcaExibicao(it)));
            // sem X por item: apagar item de compra arquivada nao fica a
            // um toque; corrigir compra manual mora dentro do Editar
            c.addView(linhaItemHist);
            if(!linhaDesconto.isEmpty()){
              // linha propria embaixo do item, igual ao cupom (Su):
              // "🏷️ Desconto no item − R$ 2,00 · pagou R$ 2,49 cada"
              TextView tvDesconto=texto(linhaDesconto,14,0xFF2E7D32,false);
              tvDesconto.setPadding(dp(38),dp(2),dp(6),
                eanHist.isEmpty()?dp(10):dp(1));
              c.addView(tvDesconto); }
            if(!eanHist.isEmpty()){
              TextView tvEan=textoEan(eanHist);
              tvEan.setPadding(dp(38),dp(1),dp(6),dp(10));
              c.addView(tvEan); } }
          // total no fim do card aberto, mesmo padrao de duas colunas
          LinearLayout linhaTotal=new LinearLayout(this);
          linhaTotal.setOrientation(LinearLayout.HORIZONTAL);
          linhaTotal.setGravity(Gravity.CENTER_VERTICAL);
          linhaTotal.setPadding(dp(6),dp(10),dp(6),dp(4));
          linhaTotal.addView(texto("Total",16,COR_TEXTO,true),
            new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
          TextView valorTotal=texto(Logica.fmt(r.optLong("totalCentavos")),17,COR_TEXTO,true);
          valorTotal.setSingleLine(true); valorTotal.setGravity(Gravity.END);
          valorTotal.setPadding(dp(10),0,0,0);
          linhaTotal.addView(valorTotal);
          c.addView(linhaTotal);
          // desconto manual e o caminho principal (foto ruim, Su):
          // QR travado so completa discriminado, manual recalcula
          Button colocarDesconto=botaoDetalhe(Estado.compraTravadaQr(r)
            ?"🏷️ Completar desconto":"🏷️ Colocar desconto");
          colocarDesconto.setOnClickListener(v->colocarDescontoManual(r,
            Estado.compraTravadaQr(r),false,()->mudou()));
          LinearLayout.LayoutParams lpDescHist=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,dp(40));
          lpDescHist.topMargin=dp(10); c.addView(colocarDesconto,lpDescHist);
          if(!Estado.compraTravadaQr(r)){
            // editar e excluir moram no card aberto, nunca a um toque
            // solto; QR confirmado nao mostra nenhum dos dois (regra dela)
            LinearLayout linhaAcoesHist=new LinearLayout(this);
            linhaAcoesHist.setOrientation(LinearLayout.HORIZONTAL);
            Button editarCompra=botaoDetalhe("✏️ Editar compra");
            editarCompra.setOnClickListener(v->editarCompraManual(r));
            Button excluirCompra=botaoDetalhe("🗑 Excluir compra");
            excluirCompra.setTextColor(VERMELHO);
            excluirCompra.setOnClickListener(v->confirmarExcluirCompra(r));
            linhaAcoesHist.addView(editarCompra,lpBotaoDetalhe(true));
            linhaAcoesHist.addView(excluirCompra,lpBotaoDetalhe(false));
            LinearLayout.LayoutParams lpEd=new LinearLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
            lpEd.topMargin=dp(8); c.addView(linhaAcoesHist,lpEd); } }
        c.setOnClickListener(v->{ if(comprasAbertas.contains(idCompra))comprasAbertas.remove(idCompra);
          else comprasAbertas.add(idCompra); desenhar(); });
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin=dp(8);
        c.setLayoutParams(lp); conteudo.addView(c); } }
  }
  /** Excluir compra MANUAL do historico (Su: "Em historico exclui
      compra faltou"): confirmacao com data/local/valor antes, some
      de tela/totais/comparativo. QR confirmado nem mostra o botao. */
  void confirmarExcluirCompra(final JSONObject r){
    if(Estado.compraTravadaQr(r)){
      toast("Compra confirmada por QR não pode ser excluída 📷"); return; }
    SimpleDateFormat df=new SimpleDateFormat("dd/MM/yyyy",new Locale("pt","BR"));
    String local=Estado.localDoRegistro(r);
    int nItens=r.optJSONArray("itens")!=null?r.optJSONArray("itens").length():0;
    confirmarExclusao("Excluir a compra de "
        +df.format(new Date(r.optLong("data")))+"?",
      (local.isEmpty()?"":"📍 "+local+" · ")
        +Logica.fmt(r.optLong("totalCentavos"))
        +" · "+plural(nItens,"item","itens")
        +"\n\nEla sai do histórico, dos totais do mês e do "
        +"comparativo de preços de vez.",
      "Excluir compra",()->{
        if(estado.excluirCompraManual(r)){
          comprasAbertas.remove(r.optString("id")); mudou();
          toast("Compra excluída do histórico 🗑"); }
        else toast("Não consegui excluir essa compra"); }); }
  /** Colocar desconto NA MAO (Su 17/12/2026: foto do cupom ruim, campo
      manual e o caminho principal). Total da nota + desconto opcional
      por item, sem ratear. QR arquivado so completa o discriminado. */
  void colocarDescontoManual(final JSONObject compra,
      final boolean qrArquivado,final boolean totalLiquidoNota,
      final Runnable depois){
    if(compra==null)return;
    LinearLayout form=new LinearLayout(this);
    form.setOrientation(LinearLayout.VERTICAL);
    form.setPadding(dp(18),dp(8),dp(18),dp(8));
    form.addView(texto("Se a nota não leu o desconto, coloca aqui. "
      +"Só o total já vale; desconto por item é opcional e nunca "
      +"é rateado pra item nenhum. Pode digitar com ponto: 1.60 vale "
      +"R$ 1,60.",15,CINZA,false));
    TextView rotTotal=texto("Desconto da nota (R$)",16,COR_TEXTO,true);
    rotTotal.setPadding(0,dp(12),0,dp(2)); form.addView(rotTotal);
    final EditText campoTotal=campoDinheiro("Ex.: 11,98",
      compra.optLong("descontoCentavos"));
    form.addView(campoTotal);
    JSONArray its=compra.optJSONArray("itens");
    final java.util.List<EditText> camposItens=new ArrayList<>();
    if(its!=null&&its.length()>0){
      TextView rotItens=texto("Desconto neste item (opcional)",
        16,COR_TEXTO,true);
      rotItens.setPadding(0,dp(14),0,dp(2)); form.addView(rotItens);
      for(int k=0;k<its.length();k++){ JSONObject it=its.optJSONObject(k);
        if(it==null){ camposItens.add(null); continue; }
        String nomeItem=Estado.rotuloItem(it)
          +(Estado.rotuloTamanhoItem(it).isEmpty()?""
            :" · "+Estado.rotuloTamanhoItem(it));
        if(Estado.itemPorPeso(it)){
          long kgDesc=it.optLong("precoKgCentavos")>0
            ?it.optLong("precoKgCentavos"):it.optLong("precoCentavos");
          nomeItem+=" · "+Logica.fmtPesoKg(Estado.pesoGramasItem(it))
            +(kgDesc>0?" · "+Logica.fmt(kgDesc)+"/kg":""); }
        TextView rot=texto(nomeItem+" · cheio "+Logica.fmt(Estado.subtotalItem(it)),
          15,COR_TEXTO,false);
        rot.setPadding(0,dp(8),0,dp(2)); form.addView(rot);
        EditText c=campoDinheiro("Ex.: 1,60",
          it.optLong("descontoCentavos"));
        camposItens.add(c); form.addView(c); } }
    ScrollView rol=new ScrollView(this); rol.addView(form);
    // erro mora DENTRO do modal, acima dos botoes: toast cobria
    // Cancelar/Salvar no print dela (17/12/2026)
    final TextView erroDesconto=texto("",15,VERMELHO,true);
    erroDesconto.setPadding(dp(18),dp(8),dp(18),dp(4));
    erroDesconto.setVisibility(View.GONE);
    LinearLayout raizDesconto=new LinearLayout(this);
    raizDesconto.setOrientation(LinearLayout.VERTICAL);
    raizDesconto.addView(rol,new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,0,1));
    raizDesconto.addView(erroDesconto);
    final AlertDialog dlg=new AlertDialog.Builder(this)
      .setTitle("🏷️ Colocar desconto").setView(raizDesconto)
      .setPositiveButton("Salvar desconto",null)
      .setNegativeButton("Cancelar",null).create();
    dlg.setOnShowListener(d->dlg.getButton(AlertDialog.BUTTON_POSITIVE)
      .setOnClickListener(v->{
        long[] descItens=new long[camposItens.size()];
        for(int k=0;k<camposItens.size();k++)
          descItens[k]=camposItens.get(k)==null?0
            :Logica.parsePrecoDigitado(camposItens.get(k).getText().toString());
        String resultado=Estado.aplicarDescontoManual(compra,
          Logica.parsePrecoDigitado(campoTotal.getText().toString()),
          descItens,qrArquivado,totalLiquidoNota);
        if(resultado.startsWith("ERRO:")){
          erroDesconto.setText("⚠️ "+resultado.substring(5).trim());
          erroDesconto.setVisibility(View.VISIBLE); return; }
        dlg.dismiss();
        if(depois!=null)depois.run();
        if(resultado.startsWith("⚠️"))
          new AlertDialog.Builder(this).setTitle("⚠️ Confere o desconto")
            .setMessage(resultado).setPositiveButton("Entendi",null).show();
        else toast("Desconto guardado ✓"); }));
    dlg.show(); }
  void editarCompraManual(final JSONObject r){
    if(Estado.compraTravadaQr(r)){
      toast("Compra confirmada por QR não pode ser editada 📷"); return; }
    LinearLayout form=new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL);
    form.setPadding(dp(18),dp(8),dp(18),0);
    final EditText local=campo("Local da compra",Estado.localDoRegistro(r),
      InputType.TYPE_CLASS_TEXT); form.addView(local);
    final EditText desconto=campoDinheiro("Desconto da nota (R$)",
      r.optLong("descontoCentavos"));
    form.addView(desconto);
    SimpleDateFormat dfData=new SimpleDateFormat("dd/MM/yyyy",new Locale("pt","BR"));
    final EditText data=campo("Data (dd/mm/aaaa)",dfData.format(new Date(r.optLong("data"))),
      InputType.TYPE_CLASS_TEXT); form.addView(data);
    // tirar item mora AQUI dentro (com confirmacao), nao num X em cada
    // item do historico — compra arquivada nao se apaga a um toque
    final AlertDialog[] dialogoEditar=new AlertDialog[1];
    JSONArray itsEditar=r.optJSONArray("itens");
    if(itsEditar!=null&&itsEditar.length()>0){
      TextView tituloTirar=texto("Tirar item desta compra:",15,CINZA,true);
      tituloTirar.setPadding(0,dp(14),0,dp(4)); form.addView(tituloTirar);
      for(int k=0;k<itsEditar.length();k++){ final JSONObject it=itsEditar.optJSONObject(k);
        if(it==null)continue; final int indiceItem=k;
        LinearLayout linhaTirar=new LinearLayout(this);
        linhaTirar.setOrientation(LinearLayout.HORIZONTAL);
        linhaTirar.setGravity(Gravity.CENTER_VERTICAL);
        linhaTirar.setPadding(0,dp(3),0,dp(3));
        linhaTirar.addView(texto(Estado.descricaoItemHistorico(it,false)
            +" = "+Estado.valorItemHistorico(it),14,COR_TEXTO,false),
          new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        Button tirar=chipPequeno("Tirar",false);
        tirar.setTextColor(VERMELHO);
        tirar.setOnClickListener(v->confirmarExclusao(
          "Excluir "+nome(it)+" da compra?",
          "Ele sai desta compra manual de vez e o total recalcula.",
          "Excluir",()->{
            if(dialogoEditar[0]!=null)dialogoEditar[0].dismiss();
            if(estado.removerItemCompraManual(r,indiceItem)){ mudou();
              toast("Item excluído, total recalculado ✓"); }
            else toast("Compra confirmada por QR não pode ser editada 📷"); }));
        LinearLayout.LayoutParams lpTirar=new LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.WRAP_CONTENT,dp(40));
        lpTirar.leftMargin=dp(8); linhaTirar.addView(tirar,lpTirar);
        form.addView(linhaTirar); } }
    ScrollView rolEditar=new ScrollView(this); rolEditar.addView(form);
    dialogoEditar[0]=new AlertDialog.Builder(this).setTitle("✏️ Editar compra manual").setView(rolEditar)
      .setPositiveButton("Salvar",(d,w)->{
        long novaData=0;
        try{ novaData=dfData.parse(data.getText().toString().trim()).getTime(); }
        catch(Exception e){ toast("Data não confere — usa dd/mm/aaaa"); return; }
        boolean ok=estado.editarCompraManual(r,local.getText().toString(),
          Logica.parsePrecoDigitado(desconto.getText().toString()),novaData);
        if(ok){ mudou(); toast("Compra atualizada ✓"); }
        else toast("Compra confirmada por QR não pode ser editada 📷"); })
      .setNegativeButton("Cancelar",null).create();
    dialogoEditar[0].show(); }
  void mostrarEvolucao(String nome){ mostrarEvolucao(nome,""); }
  /** Oscilacao redesenhada (Su: "esse card da oscilacao tambem ta dificil
      entender"): entendimento em 2 segundos, sem grafico nem jargao.
      Titulo item+marca, ultima vez com preco grande, lista mes -> preco
      com caiu/subiu em palavra clara, menor preco ja pago, seletor de
      marca e comparativo simples quando ha mais de uma marca. */
  void mostrarEvolucao(final String nomeBruto,final String marcaInicial){
    // Evolucao sem repetir (previa aprovada 18/12/2026): preco
    // atual uma vez, resumo numa frase, barrinhas por mes e cada
    // compra numa linha so. Mesma marca+tamanho+fragrancia;
    // pago compara com pago e gondola com gondola, em blocos
    // separados; sem preco por litro/kg.
    final String nome=nomeTxt(nomeBruto);
    java.util.List<String> marcas=estado.marcasDoItem(nome);
    boolean temSemMarca=!estado.seriePrecos(nome,"").isEmpty()
      ||!estado.seriePrecosGondola(nome,"").isEmpty();
    if(marcas.isEmpty()&&!temSemMarca){
      long ref=estado.referencia(nome,marcaInicial);
      new AlertDialog.Builder(this)
        .setTitle(Logica.nomeComMarca(nome,marcaInicial))
        .setMessage(ref>0?"Última vez: "+Logica.fmt(ref)+" cada"
          :"Sem compra fechada ainda.")
        .setPositiveButton("Fechar",null).show();
      return; }
    String marca=Logica.marcaPadrao(marcaInicial);
    if(estado.seriePrecos(nome,marca).isEmpty()
        &&estado.seriePrecosGondola(nome,marca).isEmpty()){
      marca="";
      for(String m:marcas)
        if(!estado.seriePrecos(nome,m).isEmpty()
            ||!estado.seriePrecosGondola(nome,m).isEmpty()){
          marca=m; break; } }
    final String marcaAtual=marca;
    java.util.List<JSONObject> serie=estado.seriePrecos(nome,marcaAtual);
    java.util.List<JSONObject> serieGondola=
      estado.seriePrecosGondola(nome,marcaAtual);
    LinearLayout caixa=new LinearLayout(this);
    caixa.setOrientation(LinearLayout.VERTICAL);
    caixa.setPadding(dp(20),dp(8),dp(20),dp(10));
    // seletor de marca no topo (so quando ha escolha de verdade)
    java.util.List<String> opcoes=new ArrayList<>(marcas);
    if(temSemMarca)opcoes.add("");
    if(opcoes.size()>1){
      LinearLayout linhaSel=null;
      for(int k=0;k<opcoes.size();k++){ final String op=opcoes.get(k);
        if(k%2==0){ linhaSel=new LinearLayout(this);
          linhaSel.setOrientation(LinearLayout.HORIZONTAL);
          linhaSel.setPadding(0,dp(8),0,0); caixa.addView(linhaSel); }
        boolean ativa=Logica.semAcento(op)
          .equals(Logica.semAcento(marcaAtual));
        Button chip=botaoDetalhe(op.isEmpty()?"Sem marca":op);
        if(ativa){ chip.setBackground(fundoBotao(COR,RAIO_BOTAO,0));
          chip.setTextColor(Color.WHITE); }
        chip.setOnClickListener(v->mostrarEvolucao(nome,op));
        linhaSel.addView(chip,lpBotaoDetalhe(k%2==0)); } }
    java.util.List<JSONObject> principal=!serie.isEmpty()
      ?serie:serieGondola;
    boolean principalGondola=serie.isEmpty();
    String tamanhoTitulo="";
    if(!principal.isEmpty())
      tamanhoTitulo=principal.get(principal.size()-1)
        .optString("tamanho","");
    blocoEvolucao(caixa,principal,principalGondola,true);
    // gondola em bloco proprio, so quando conta historia propria
    // (2+ pontos): nunca mistura com o pago
    if(!principalGondola&&serieGondola.size()>1){
      TextView titGondola=textoPrevia("Na gôndola",17,COR_TEXTO,true);
      titGondola.setPadding(0,dp(18),0,dp(2));
      caixa.addView(titGondola);
      caixa.addView(textoPrevia(
        "Preço da prateleira que você ditou, comparado só com gôndola.",
        14,0xFF52738C,false));
      blocoEvolucao(caixa,serieGondola,true,false); }
    ScrollView rol=new ScrollView(this);
    rol.setVerticalFadingEdgeEnabled(false);
    rol.setOverScrollMode(View.OVER_SCROLL_NEVER);
    rol.addView(caixa);
    String tituloEvo=Logica.nomeComMarca(nome,marcaAtual)
      +(tamanhoTitulo.isEmpty()?"":" "+tamanhoTitulo);
    AlertDialog dlgEvo=new AlertDialog.Builder(this)
      .setTitle(tituloEvo).setView(rol)
      .setPositiveButton("Fechar",null).create();
    mostrarModalOpaco(dlgEvo); }
  /** Um bloco da evolucao (pago ou gondola): preco atual uma vez
      (so no bloco principal), resumo numa frase, barrinhas por
      mes do mesmo tamanho e uma linha por compra. */
  void blocoEvolucao(LinearLayout caixa,
      java.util.List<JSONObject> serie,boolean gondola,
      boolean principal){
    if(serie==null||serie.isEmpty())return;
    String[] mesesCurtos={"jan","fev","mar","abr","mai","jun",
      "jul","ago","set","out","nov","dez"};
    SimpleDateFormat dfEvo=new SimpleDateFormat("dd/MM/yyyy",
      new Locale("pt","BR"));
    JSONObject ultimo=serie.get(serie.size()-1);
    String chaveUltimo=ultimo.optString("tamanhoChave","");
    java.util.List<JSONObject> mesmoTamanho=new ArrayList<>();
    for(JSONObject p:serie)
      if(Logica.mesmoTamanhoChave(
          p.optString("tamanhoChave",""),chaveUltimo)
          ||(p.optString("tamanhoChave","").isEmpty()
            &&chaveUltimo.isEmpty()))
        mesmoTamanho.add(p);
    if(mesmoTamanho.isEmpty())mesmoTamanho.add(ultimo);
    if(principal){
      TextView precoAtual=textoPrevia(
        Logica.fmt(ultimo.optLong("precoCentavos")),34,COR_TEXTO,true);
      precoAtual.setPadding(0,dp(10),0,0); caixa.addView(precoAtual);
      String localUltimo=ultimo.optString("local","");
      caixa.addView(textoPrevia((gondola
          ?"último preço de gôndola":"último preço pago")
        +(localUltimo.isEmpty()?"":" · "+estado.apelidoLocal(localUltimo))
        +" em "+dfEvo.format(new Date(ultimo.optLong("data"))),
        15,0xFF52738C,false)); }
    // resumo numa frase, mesmo tamanho, primeiro -> ultimo
    JSONObject primeiro=mesmoTamanho.get(0);
    long difResumo=ultimo.optLong("precoCentavos")
      -primeiro.optLong("precoCentavos");
    int mesesResumo=0;
    try{
      String[] a=primeiro.optString("mes").split("-");
      String[] b=ultimo.optString("mes").split("-");
      mesesResumo=(Integer.parseInt(b[0])-Integer.parseInt(a[0]))*12
        +(Integer.parseInt(b[1])-Integer.parseInt(a[1]));
    }catch(Exception e){}
    String resumoEvo;
    if(mesmoTamanho.size()<2)
      resumoEvo="Primeira compra registrada neste tamanho.";
    else if(difResumo==0)
      resumoEvo="Mesmo preço desde "
        +dfEvo.format(new Date(primeiro.optLong("data")))
        +": "+Logica.fmt(ultimo.optLong("precoCentavos"))+".";
    else resumoEvo=(difResumo>0?"Subiu ":"Caiu ")
      +Logica.fmt(Math.abs(difResumo))
      +(mesesResumo>0?" em "+plural(mesesResumo,"mês","meses"):"")
      +" — de "+Logica.fmt(primeiro.optLong("precoCentavos"))
      +" pra "+Logica.fmt(ultimo.optLong("precoCentavos"))+".";
    TextView tvResumo=textoPrevia(resumoEvo,16,COR_TEXTO,false);
    tvResumo.setPadding(0,dp(10),0,dp(4)); caixa.addView(tvResumo);
    // barrinhas por mes (ultimos 12), ultimo mes azul forte
    java.util.Map<String,JSONObject> porMesEvo=
      new java.util.LinkedHashMap<>();
    for(JSONObject p:mesmoTamanho)porMesEvo.put(p.optString("mes"),p);
    java.util.List<JSONObject> pontosMes=
      new ArrayList<>(porMesEvo.values());
    if(pontosMes.size()>12)
      pontosMes=pontosMes.subList(pontosMes.size()-12,pontosMes.size());
    if(pontosMes.size()>1){
      long menorBarra=Long.MAX_VALUE,maiorBarra=0;
      for(JSONObject p:pontosMes){
        long v=p.optLong("precoCentavos");
        menorBarra=Math.min(menorBarra,v);
        maiorBarra=Math.max(maiorBarra,v); }
      LinearLayout linhaBarras=new LinearLayout(this);
      linhaBarras.setOrientation(LinearLayout.HORIZONTAL);
      linhaBarras.setGravity(Gravity.BOTTOM);
      linhaBarras.setPadding(0,dp(12),0,dp(2));
      for(int k=0;k<pontosMes.size();k++){
        JSONObject p=pontosMes.get(k);
        long v=p.optLong("precoCentavos");
        float fracao=maiorBarra<=menorBarra?0.7f
          :0.35f+0.65f*(v-menorBarra)/(float)(maiorBarra-menorBarra);
        LinearLayout coluna=new LinearLayout(this);
        coluna.setOrientation(LinearLayout.VERTICAL);
        coluna.setGravity(Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        TextView valorBarra=textoPrevia(
          Logica.fmt(v).replace("R$ ",""),12,0xFF52738C,false);
        valorBarra.setGravity(Gravity.CENTER);
        valorBarra.setSingleLine(true);
        coluna.addView(valorBarra);
        View barraEvo=new View(this);
        boolean ultimaBarra=k==pontosMes.size()-1;
        barraEvo.setBackground(fundo(ultimaBarra?COR:COR_CLARA,6));
        LinearLayout.LayoutParams lpBarraEvo=new LinearLayout.LayoutParams(
          dp(26),Math.max(dp(14),Math.round(dp(72)*fracao)));
        lpBarraEvo.topMargin=dp(4); lpBarraEvo.bottomMargin=dp(4);
        lpBarraEvo.gravity=Gravity.CENTER_HORIZONTAL;
        coluna.addView(barraEvo,lpBarraEvo);
        int mesNum=1;
        try{ mesNum=Integer.parseInt(
          p.optString("mes").substring(5,7)); }catch(Exception e){}
        TextView rotuloMes=textoPrevia(
          mesesCurtos[Math.max(0,Math.min(11,mesNum-1))],
          12,0xFF52738C,false);
        rotuloMes.setGravity(Gravity.CENTER);
        coluna.addView(rotuloMes);
        LinearLayout.LayoutParams lpColuna=new LinearLayout.LayoutParams(
          0,ViewGroup.LayoutParams.WRAP_CONTENT,1);
        if(k>0)lpColuna.leftMargin=dp(4);
        linhaBarras.addView(coluna,lpColuna); }
      caixa.addView(linhaBarras); }
    // cada compra numa linha so, mais recente primeiro
    for(int k=serie.size()-1;k>=0;k--){
      JSONObject ponto=serie.get(k);
      long preco=ponto.optLong("precoCentavos");
      String variacao;
      int corVariacao=CINZA;
      if(k==0)variacao="primeira vez";
      else{
        JSONObject anterior=serie.get(k-1);
        boolean comparavel=Logica.mesmoTamanhoChave(
            ponto.optString("tamanhoChave",""),
            anterior.optString("tamanhoChave",""))
          ||(ponto.optString("tamanhoChave","").isEmpty()
            &&anterior.optString("tamanhoChave","").isEmpty());
        if(!comparavel)variacao="tamanho diferente";
        else{
          long dif=preco-anterior.optLong("precoCentavos");
          if(dif==0)variacao="= igual";
          else if(dif>0){ variacao="▲ "+Logica.fmt(dif);
            corVariacao=VERMELHO; }
          else { variacao="▼ "+Logica.fmt(-dif);
            corVariacao=0xFF1B7A43; } } }
      LinearLayout linhaCompra=new LinearLayout(this);
      linhaCompra.setOrientation(LinearLayout.HORIZONTAL);
      linhaCompra.setGravity(Gravity.CENTER_VERTICAL);
      linhaCompra.setBackground(fundoLinha(Color.WHITE,true));
      linhaCompra.setPadding(0,dp(10),0,dp(10));
      TextView tvData=textoPrevia(
        dfEvo.format(new Date(ponto.optLong("data"))),
        15,COR_TEXTO,false);
      tvData.setSingleLine(true);
      linhaCompra.addView(tvData,new LinearLayout.LayoutParams(
        dp(92),ViewGroup.LayoutParams.WRAP_CONTENT));
      String localPonto=ponto.optString("local","");
      TextView tvMercado=textoPrevia(localPonto.isEmpty()?"Mercado"
        :estado.apelidoLocal(localPonto),15,COR_TEXTO,false);
      tvMercado.setSingleLine(true);
      tvMercado.setEllipsize(android.text.TextUtils.TruncateAt.END);
      linhaCompra.addView(tvMercado,new LinearLayout.LayoutParams(
        0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
      TextView tvPreco=textoPrevia(Logica.fmt(preco),16,COR_TEXTO,true);
      tvPreco.setSingleLine(true); tvPreco.setGravity(Gravity.END);
      tvPreco.setPadding(dp(8),0,0,0);
      linhaCompra.addView(tvPreco);
      TextView tvVariacao=textoPrevia(variacao,14,corVariacao,true);
      tvVariacao.setSingleLine(true); tvVariacao.setGravity(Gravity.END);
      tvVariacao.setPadding(dp(8),0,0,0);
      linhaCompra.addView(tvVariacao,new LinearLayout.LayoutParams(
        dp(96),ViewGroup.LayoutParams.WRAP_CONTENT));
      caixa.addView(linhaCompra); }
  }
  void exportarHistorico(){
    new AlertDialog.Builder(this).setTitle("Guardar cópia do histórico")
      .setPositiveButton("CSV (planilha)",(d,w)->compartilharArquivo("historico-anota-ai.csv","text/csv",historicoCsv()))
      .setNeutralButton("JSON (completo)",(d,w)->compartilharArquivo("historico-anota-ai.json","application/json",estado.paraJson()))
      .setNegativeButton("Cancelar",null).show();
  }
  String historicoCsv(){
    StringBuilder sb=new StringBuilder("data;tipo_compra;local_da_compra;item;marca;classe_item;origem;qtd;peso_kg;preco_cheio_cada;subtotal_cheio;desconto_item;pago_cada;pago_total;infiltrado;total_compra;mensal;extra;desconto;limite\n");
    JSONArray h=estado.historicoVisivel(); SimpleDateFormat df=new SimpleDateFormat("yyyy-MM-dd",new Locale("pt","BR"));
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k); if(r==null||r.optJSONArray("itens")==null)continue;
      JSONArray its=r.optJSONArray("itens");
      for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j); if(it==null)continue;
        sb.append(df.format(new Date(r.optLong("data")))).append(";")
          .append(Estado.tipoCompra(r)).append(";").append(Estado.localDoRegistro(r)).append(";")
          .append(nome(it)).append(";").append(Estado.marcaExibicao(it)).append(";")
          .append(Estado.classeItem(it)).append(";")
          .append(it.optString("origem","")).append(";").append(it.optInt("qtd",1)).append(";")
          .append(Estado.itemPorPeso(it)?Logica.fmtPesoKg(Estado.pesoGramasItem(it))
            .replace(" kg",""):"").append(";")
          .append(precoTexto(it.optLong("precoCentavos"))).append(";").append(precoTexto(Estado.subtotalItem(it))).append(";")
          .append(precoTexto(Estado.descontoItem(it))).append(";")
          .append(precoTexto(Estado.precoPagoUnit(it))).append(";")
          .append(precoTexto(Estado.pagoItemCentavos(it))).append(";")
          .append(it.optBoolean("infiltrado")?"sim":"nao").append(";").append(precoTexto(r.optLong("totalCentavos"))).append(";")
          .append(precoTexto(Estado.mensalDaCompra(r))).append(";")
          .append(precoTexto(Estado.porForaDaCompra(r))).append(";")
          .append(precoTexto(r.optLong("descontoCentavos"))).append(";").append(precoTexto(r.optLong("limiteCentavos"))).append("\n"); } }
    return sb.toString();
  }
  void compartilharArquivo(String nome,String tipo,String conteudoArquivo){
    try{ File f=new File(getCacheDir(),nome);
      try(OutputStream os=new FileOutputStream(f)){ os.write(conteudoArquivo.getBytes("UTF-8")); }
      Uri uri=Uri.parse("content://com.mercadodasu.app.fileprovider/"+nome);
      Intent i=new Intent(Intent.ACTION_SEND); i.setType(tipo);
      i.putExtra(Intent.EXTRA_STREAM,uri); i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
      startActivity(Intent.createChooser(i,"Guardar backup do histórico"));
    }catch(Exception e){ Toast.makeText(this,"Não consegui gerar o arquivo agora.",Toast.LENGTH_LONG).show(); }
  }

  /** Formulario digitado abre com teclado no primeiro campo. */
  void mostrarComTeclado(AlertDialog d,EditText campo){
    // modal infiltrado opaco (video Su 18/12/2026: fantasma com
    // teclado): fundo branco solido ANTES de abrir, teclado
    // fecha junto ao fechar o modal
    if(d.getWindow()!=null){
      d.getWindow().setBackgroundDrawable(fundo(Color.WHITE,24));
      d.getWindow().setDimAmount(0.45f);
      d.getWindow().setSoftInputMode(
        android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
        |android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE); }
    d.setOnDismissListener(x->esconderTeclado());
    d.show(); campo.requestFocus();
    campo.setSelection(campo.getText().length()); }
  /** Nome vazio nao salva (16/12/2026: item sem nome entrou pelo PC):
      avisa, mantem o dialogo aberto e volta o foco pro campo. */
  void encolherBotoesDialogo(AlertDialog d){
    for(int tipo:new int[]{AlertDialog.BUTTON_POSITIVE,
        AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL}){
      Button b=d.getButton(tipo);
      if(b!=null){ b.setTextSize(15*escalaLetra());
        b.setMinHeight(dp(40)); b.setMinimumHeight(dp(40));
        b.setPadding(dp(12),dp(4),dp(12),dp(4)); } } }
  void mostrarValidandoNome(AlertDialog d,final EditText campoNome,
      final String aviso,final Runnable acao){
    mostrarComTeclado(d,campoNome);
    encolherBotoesDialogo(d);
    d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
      if(campoNome.getText().toString().trim().isEmpty()){
        toast(aviso); campoNome.requestFocus(); return; }
      acao.run(); d.dismiss(); }); }
  /** "+" do topo: formulario digitado da tela aberta. */
  void adicionarDigitando(){
    if("falta".equals(tela))novaFaltaManual();
    else if("estoque".equals(tela))dialogoEstoque(null);
    else if("receitas".equals(tela))editarReceita(null);
    else if("lista".equals(tela))novoItemManual(false); }
  /** Linha da Falta/Lista da receita: Comprei e Excluir visiveis
      na propria linha (Su: lista comprei excluir). Receita nao tem
      botao Lista: fica no bloco dela, separada. */
  View linhaFaltaCard(final JSONObject f){
    boolean receita="receita".equals(f.optString("origem"));
    boolean comFlag=Estado.flagCarrinho(f);
    LinearLayout c=new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
    aplicarCard(c); c.setPadding(0,dp(12),0,dp(11));
    // Opcao B: lista branca; azul claro e so do Carrinho
    c.setBackground(fundo(Color.WHITE,14));
    LinearLayout linhaFalta=new LinearLayout(this);
    linhaFalta.setOrientation(LinearLayout.HORIZONTAL);
    linhaFalta.setGravity(Gravity.CENTER_VERTICAL);
    LinearLayout colFalta=new LinearLayout(this);
    colFalta.setOrientation(LinearLayout.VERTICAL);
    boolean metaCompletaFalta=!receita&&estado.metaCompletaLista(f);
    TextView tnFalta=textoSpec(nome(f),18,
      metaCompletaFalta||!comFlag?CINZA:COR_TEXTO,false);
    colFalta.addView(tnFalta);
    if(receita||!estado.metaCompletaLista(f))
      linhaFalta.addView(botaoFlagCarrinho(f));
    else linhaFalta.addView(espacoSlotLinha());
    linhaFalta.addView(textoEmoji(nome(f),
      f.optString("categoria","Outros")));
    linhaFalta.addView(colFalta,
      new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
    if(receita){
      TextView qtdFalta=textoPrevia(Logica.rotuloQuantidade(f.optInt("qtd",1),
        f.optString("unidade","un")),19,COR,true);
      qtdFalta.setGravity(Gravity.END); qtdFalta.setSingleLine(true);
      qtdFalta.setMinWidth(dp(28)); linhaFalta.addView(qtdFalta);
    } else linhaFalta.addView(seloComprarLista(f));
    linhaFalta.setOnClickListener(v->abrirFalta(f));
    c.addView(linhaFalta);
    LinearLayout acoesFalta=new LinearLayout(this);
    acoesFalta.setOrientation(LinearLayout.HORIZONTAL);
    acoesFalta.setPadding(dp(89),dp(9),0,0);
    Button compreiFalta=botaoAcaoPrevia("✓ Comprei",true);
    compreiFalta.setOnClickListener(v->dialogoCompreiCarrinho(f));
    LinearLayout.LayoutParams lpCompF=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
    acoesFalta.addView(compreiFalta,lpCompF);
    Button excluirFalta=botaoAcaoPrevia("🗑 Excluir",false);
    excluirFalta.setTextColor(VERMELHO);
    excluirFalta.setContentDescription("Excluir "+nome(f)
      +(receita?" da lista da receita":" da Falta"));
    excluirFalta.setOnClickListener(v->confirmarExclusao(
      "Excluir "+nome(f)+(receita?" da lista da receita?"
        :" da lista semanal?"),
      receita?"Ele sai da lista dessa receita de vez. "
          +"O estoque e o histórico não mudam."
        :"Ele sai da lista semanal de vez e não volta sozinho ao "
          +"sincronizar. O estoque e o histórico não mudam.",
      "Excluir",()->{
        estadoAntesVoz=estado.paraJson();
        estado.excluirFaltaManual(f); mudou();
        toast(nome(f)+" saiu "+(receita?"da lista da receita"
          :"da lista semanal")); }));
    LinearLayout.LayoutParams lpExcF=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
    lpExcF.leftMargin=dp(8);
    acoesFalta.addView(excluirFalta,lpExcF);
    c.addView(acoesFalta);
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,
      ViewGroup.LayoutParams.WRAP_CONTENT);
    c.setLayoutParams(lp);
    return c; }
  void desenharFaltas(){
    conteudo.addView(campoRapidoTopo("falta"));
    // redesenho NAO organiza estado (travamento v2.4): organizacao
    // roda uma vez na abertura/fusao, com carimbo no estado.
    // promocao: item extra repetido vira mensal/semanal se ela quiser
    java.util.List<JSONObject> candidatos=estado.candidatosPromocao();
    if(!candidatos.isEmpty()){
      final JSONObject cand=candidatos.get(0);
      LinearLayout cardPromo=colunaCard();
      cardPromo.addView(texto("🧺 "+nome(cand)+" já entrou "
        +cand.optInt("vezes")+"× como extra",18,COR_ESC,true));
      TextView subPromo=textoApoio("Virou mensal ou semanal?");
      subPromo.setPadding(0,dp(2),0,dp(8)); cardPromo.addView(subPromo);
      LinearLayout linhaPromo=new LinearLayout(this);
      linhaPromo.setOrientation(LinearLayout.HORIZONTAL);
      Button bMensal=botaoDetalhe("🛒 Mensal");
      bMensal.setOnClickListener(v->{ estado.definirDestinoItem(nome(cand),"mensal");
        mudou(); toast(nome(cand)+" entrou na lista mensal 🛒"); });
      Button bSemanal=botaoDetalhe("🧺 Semanal");
      bSemanal.setOnClickListener(v->{ estado.definirDestinoItem(nome(cand),"semanal");
        mudou(); toast(nome(cand)+" virou atalho semanal 🧺"); });
      Button bNao=botaoDetalhe("Agora não"); bNao.setTextColor(VERMELHO);
      bNao.setOnClickListener(v->{ estado.definirDestinoItem(nome(cand),"nao");
        mudou(); });
      linhaPromo.addView(bMensal,lpBotaoDetalhe(true));
      linhaPromo.addView(bSemanal,lpBotaoDetalhe(false));
      linhaPromo.addView(bNao,lpBotaoDetalhe(false));
      cardPromo.addView(linhaPromo);
      conteudo.addView(cardPromo);
    }
    JSONArray faltas=estado.faltas(); boolean alguma=false;
    SimpleDateFormat df=new SimpleDateFormat("dd/MM",new Locale("pt","BR"));
    java.util.List<JSONObject> faltasVis=new java.util.ArrayList<>();
    java.util.Map<String,java.util.List<JSONObject>> listasReceita=
      new java.util.LinkedHashMap<>();
    for(int k=0;k<faltas.length();k++){ JSONObject f=faltas.optJSONObject(k);
      if(f==null||f.optBoolean("excluido"))continue;
      if("receita".equals(f.optString("origem"))){
        String nomeRec=f.optString("receitaNome","Receita");
        if(nomeRec.isEmpty())nomeRec="Receita";
        listasReceita.computeIfAbsent(nomeRec,
          x->new java.util.ArrayList<>()).add(f);
      } else faltasVis.add(f); }
    boolean faltaPorNome="nome".equals(ordenacaoAtual());
    faltasVis.sort((a,b)->{ if(faltaPorNome)return compararNome(a,b);
      String ca=a.optString("categoria",""),cb=b.optString("categoria","");
      if(ca.isEmpty())ca=Logica.categoriaSugerida(nome(a));
      if(cb.isEmpty())cb=Logica.categoriaSugerida(nome(b));
      int oc=Integer.compare(Estado.ordemCategoria(ca),
        Estado.ordemCategoria(cb));
      return oc!=0?oc:compararNome(a,b); });
    // tela inicial limpa: acao principal VISIVEL (jogar tudo), depois
    // categoria e uma linha por item, com Lista/Comprei na propria
    // linha — nada escondido sem pista (Su 17/12/2026).
    // resumo da previa: Falta em casa + N itens
    LinearLayout resumoFalta=new LinearLayout(this);
    resumoFalta.setOrientation(LinearLayout.HORIZONTAL);
    resumoFalta.setGravity(Gravity.BOTTOM);
    resumoFalta.setBackgroundColor(Color.WHITE);
    resumoFalta.setPadding(0,dp(19),0,dp(2));
    resumoFalta.addView(textoPrevia("Falta em casa",18,COR_TEXTO,true),
      new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
    int totalFalta=estado.selecaoCarrinho("falta")[1];
    int ocultosFalta=ocultosNaCategoria("falta");
    resumoFalta.addView(textoPrevia(plural(totalFalta,"item","itens")
      +(ocultosFalta>0?" · "+ocultosFalta
        +(ocultosFalta==1?" oculto":" ocultos"):""),
      14,0xFF52738C,false));
    conteudo.addView(resumoFalta);
    if(!faltasVis.isEmpty()||!listasReceita.isEmpty())
      conteudo.addView(instrucaoFlag());
    // Lista da receita separada das outras (Su 17/12/2026): bloco
    // proprio por receita, recolhivel, sem misturar na Falta semanal
    for(java.util.Map.Entry<String,java.util.List<JSONObject>> grupo
        :listasReceita.entrySet()){
      alguma=true;
      String chaveRec="lista_receita_oculta_"
        +Logica.semAcento(grupo.getKey()).replaceAll("[^a-z0-9]+","_");
      conteudo.addView(cabecalhoRecolhivel(
        "👩‍🍳 Lista da receita · "+grupo.getKey(),chaveRec,false));
      if(recolhidoPref(chaveRec,false))continue;
      java.util.List<JSONObject> itensRec=grupo.getValue();
      itensRec.sort((a,b)->compararNome(a,b));
      for(JSONObject f:itensRec)conteudo.addView(linhaFaltaCard(f)); }
    java.util.List<JSONObject> carrinhoSemanal=new ArrayList<>();
    JSONArray itensSemanal=estado.itens();
    for(int k=0;k<itensSemanal.length();k++){
      JSONObject i=itensSemanal.optJSONObject(k);
      if(i!=null&&!i.optBoolean("excluido")&&Estado.itemSemanal(i)
          &&"peguei".equals(i.optString("status")))
        carrinhoSemanal.add(i); }
    java.util.Map<String,Integer> qtdPorCategoria=new java.util.HashMap<>();
    for(JSONObject f0:faltasVis){
      String cat0=f0.optString("categoria","");
      if(cat0.isEmpty())cat0=Logica.categoriaSugerida(nome(f0));
      qtdPorCategoria.put(cat0,qtdPorCategoria.getOrDefault(cat0,0)+1); }
    String categoriaAtual=null;
    for(final JSONObject f:faltasVis){ alguma=true;
      String categoriaFalta=f.optString("categoria","");
      if(categoriaFalta.isEmpty())
        categoriaFalta=Logica.categoriaSugerida(nome(f));
      String cabecalhoFalta=faltaPorNome?"":categoriaFalta;
      if(!cabecalhoFalta.equals(categoriaAtual)){
        categoriaAtual=cabecalhoFalta;
        if(!faltaPorNome)conteudo.addView(tituloCategoriaRecolhivel(
          cabecalhoFalta,qtdPorCategoria.getOrDefault(cabecalhoFalta,0))); }
      if(!faltaPorNome&&categoriaRecolhida(cabecalhoFalta))continue;
      conteudo.addView(linhaFaltaCard(f)); }
    if(alguma&&!modoCompras){
      conteudo.addView(botaoCheguei("falta")); }
    if(!alguma&&carrinhoSemanal.isEmpty()){
      // estado vazio com UM caminho so (ideia do concorrente, no
      // padrao visual da previa): desenho, frase e um botao.
      LinearLayout vazio=new LinearLayout(this);
      vazio.setOrientation(LinearLayout.VERTICAL);
      vazio.setGravity(Gravity.CENTER_HORIZONTAL);
      vazio.setPadding(dp(20),dp(34),dp(20),dp(30));
      TextView iconeVazio=textoPrevia("🛒",30,COR,false);
      iconeVazio.setGravity(Gravity.CENTER);
      iconeVazio.setBackground(fundo(0xFFD9EEFB,99));
      vazio.addView(iconeVazio,new LinearLayout.LayoutParams(dp(64),dp(64)));
      TextView tituloVazio=textoPrevia("Nada faltando por enquanto",20,COR_TEXTO,true);
      tituloVazio.setGravity(Gravity.CENTER);
      tituloVazio.setPadding(0,dp(16),0,0); vazio.addView(tituloVazio);
      TextView subVazio=textoPrevia(
        "Quando acabar alguma coisa em casa, anota aqui.",15,0xFF52738C,false);
      subVazio.setGravity(Gravity.CENTER);
      subVazio.setPadding(dp(10),dp(6),dp(10),0); vazio.addView(subVazio);
      Button btnVazio=botaoPrimario("+ Adicionar item");
      btnVazio.setTextSize(17*escalaLetra()/Logica.LETRA_MEDIA);
      btnVazio.setBackground(fundoBotao(COR,15,0));
      btnVazio.setOnClickListener(v->novaFaltaManual());
      LinearLayout.LayoutParams lpVazio=new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,dp(54));
      lpVazio.topMargin=dp(20);
      vazio.addView(btnVazio,lpVazio);
      conteudo.addView(vazio);
    }
    java.util.Calendar calHoje=java.util.Calendar.getInstance();
    String mesAtual=calHoje.get(java.util.Calendar.YEAR)+"-"+calHoje.get(java.util.Calendar.MONTH);
    if(calHoje.get(java.util.Calendar.DAY_OF_MONTH)>=28
        &&!mesAtual.equals(prefs.getString("conferenciaFeitaMes",""))){
      LinearLayout avisoConf=colunaCard();
      avisoConf.addView(texto("📅 Conferência do armário",17,COR_ESC,true));
      TextView subConf=texto("Confere o que tem pra montar a pré-lista.",15,CINZA,false);
      subConf.setPadding(0,dp(2),0,dp(8)); avisoConf.addView(subConf);
      Button abrirConf=botaoPrimario("🗄 Conferir o armário");
      abrirConf.setOnClickListener(v->{ tela="estoque"; desenhar(); });
      avisoConf.addView(abrirConf,new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,dp(50)));
      conteudo.addView(avisoConf);
    }
    int abaixoMeta=0; JSONArray estArr=estado.estoque();
    for(int k=0;k<estArr.length();k++){ JSONObject x=estArr.optJSONObject(k);
      if(x!=null&&!x.optBoolean("excluido")&&Estado.precisaComprar(x)>0)abaixoMeta++; }
  }
  /** Seletor de unidade do adicionar (Su): un, pacote, kg, g... */
  Spinner seletorUnidade(String atual){
    Spinner sp=new Spinner(this);
    ArrayAdapter<String> ad=new ArrayAdapter<>(this,
      android.R.layout.simple_spinner_dropdown_item,Logica.UNIDADES);
    sp.setAdapter(ad);
    String valida=Logica.unidadeValida(atual);
    for(int k=0;k<Logica.UNIDADES.length;k++)
      if(Logica.UNIDADES[k].equals(valida))sp.setSelection(k);
    sp.setPadding(0,dp(8),0,dp(8));
    return sp; }
  /** Linha quantidade + unidade no formulario de adicionar. */
  Spinner linhaQuantidadeUnidade(LinearLayout form,EditText qtd,String unidadeAtual){
    form.addView(rotuloCampo("Quantidade e unidade"));
    LinearLayout linha=new LinearLayout(this);
    linha.setOrientation(LinearLayout.HORIZONTAL);
    linha.setGravity(Gravity.CENTER_VERTICAL);
    linha.addView(qtd,new LinearLayout.LayoutParams(0,
      ViewGroup.LayoutParams.WRAP_CONTENT,1));
    Space spU=new Space(this);
    linha.addView(spU,new LinearLayout.LayoutParams(dp(8),1));
    Spinner unidade=seletorUnidade(unidadeAtual);
    linha.addView(unidade,new LinearLayout.LayoutParams(0,
      ViewGroup.LayoutParams.WRAP_CONTENT,1));
    form.addView(linha);
    return unidade; }
  Spinner seletorCategoria(String atual){
    Spinner sp=new Spinner(this);
    ArrayAdapter<String> ad=new ArrayAdapter<>(this,
      android.R.layout.simple_spinner_dropdown_item,Estado.CATEGORIAS);
    sp.setAdapter(ad);
    int idx=Estado.ordemCategoria(atual);
    sp.setSelection(Math.min(idx,Estado.CATEGORIAS.length-1));
    sp.setPadding(0,dp(8),0,dp(8));
    return sp; }

  /** Botao "codigo de barras" nos formularios de adicionar (Su,
      16/12/2026: "facilitaria muito na descricao"): le EAN pela
      camera ou digitado, procura nas compras dela e na base publica
      e preenche nome/marca/tamanho. Devolve {ean,tamanho} p/ gravar. */
  String[] linhaCodigoBarras(LinearLayout form,final EditText nome,
      final EditText marca,final Spinner cat){
    return linhaCodigoBarras(form,nome,marca,cat,""); }
  /** EAN visivel/editavel, compacto: campo + botao pequeno de leitura.
      Sem textao e sem botao enorme ocupando o modal. */
  String[] linhaCodigoBarras(LinearLayout form,final EditText nome,
      final EditText marca,final Spinner cat,String eanAtual){
    final String[] codigo=new String[]{
      Logica.eanValido(Logica.soDigitos(eanAtual))
        ?Logica.soDigitos(eanAtual):"","",""};
    form.addView(rotuloCampo("EAN (opcional)"));
    LinearLayout linha=new LinearLayout(this);
    linha.setOrientation(LinearLayout.HORIZONTAL);
    linha.setGravity(Gravity.CENTER_VERTICAL);
    final EditText campoEan=campo("Código de barras",codigo[0],
      InputType.TYPE_CLASS_NUMBER);
    campoEan.setTextSize(16);
    campoEan.addTextChangedListener(new TextWatcher(){
      public void beforeTextChanged(CharSequence s,int a,int b,int c){}
      public void onTextChanged(CharSequence s,int a,int b,int c){
        codigo[0]=Logica.soDigitos(s.toString()); }
      public void afterTextChanged(Editable s){} });
    linha.addView(campoEan,new LinearLayout.LayoutParams(
      0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
    Button b=botaoDetalhe("📷 Ler");
    b.setOnClickListener(v->{
      pendenteNomeProd=nome; pendenteMarcaProd=marca;
      pendenteCatProd=cat; pendenteCodigoProd=codigo;
      pendenteCampoEan=campoEan;
      new AlertDialog.Builder(this).setTitle("📷 Código de barras")
        .setPositiveButton("📷 Câmera",(d,w)->pedirCameraProduto())
        .setNegativeButton("⌨ Digitar",(d,w)->digitarCodigoProduto())
        .show(); });
    linha.addView(b,lpBotaoDetalhe(false));
    form.addView(linha);
    return codigo; }
  void pedirCameraProduto(){
    if(checkSelfPermission(Manifest.permission.CAMERA)
        !=PackageManager.PERMISSION_GRANTED){
      new AlertDialog.Builder(this).setTitle("📷 Câmera")
        .setMessage("Pra ler o código de barras do produto, o app "
          +"precisa usar a câmera. Ele só usa quando você toca no "
          +"botão, e não guarda foto nenhuma.")
        .setPositiveButton("Permitir",(d,w)->requestPermissions(
          new String[]{Manifest.permission.CAMERA},11))
        .setNegativeButton("Agora não",null).show();
      return; }
    Intent i=new Intent(this,QrActivity.class);
    i.putExtra("modo","produto");
    startActivityForResult(i,47); }
  void digitarCodigoProduto(){
    LinearLayout form=new LinearLayout(this);
    form.setOrientation(LinearLayout.VERTICAL);
    form.setPadding(dp(18),dp(8),dp(18),0);
    form.addView(texto("Os números embaixo das barrinhas do produto.",
      15,CINZA,false));
    final EditText e=campo("Código de barras","",
      InputType.TYPE_CLASS_NUMBER);
    form.addView(e);
    new AlertDialog.Builder(this).setTitle("⌨ Código do produto")
      .setView(form)
      .setPositiveButton("Procurar",(d,w)->
        buscarProduto(e.getText().toString()))
      .setNegativeButton("Cancelar",null).show(); }
  void buscarProduto(String codigoBruto){
    final String ean=Logica.soDigitos(codigoBruto);
    if(!Logica.eanValido(ean)){
      Toast.makeText(this,"Esse código não fecha — confere os "
        +"números embaixo das barrinhas.",Toast.LENGTH_LONG).show();
      return; }
    if(pendenteCodigoProd!=null)pendenteCodigoProd[0]=ean;
    if(pendenteCampoEan!=null)pendenteCampoEan.setText(ean);
    JSONObject local=estado.produtoPorCodigo(ean);
    if(local!=null){ preencherProduto(local); return; }
    if(Config.ENDPOINT.isEmpty()){
      Toast.makeText(this,"Não achei esse código nas suas compras.",
        Toast.LENGTH_LONG).show(); return; }
    Toast.makeText(this,"Procurando o produto na internet…",Toast.LENGTH_SHORT).show();
    new Thread(()->{
      JSONObject achado=null;
      try{
        HttpURLConnection con=(HttpURLConnection)new URL(
          Config.ENDPOINT+"/produto?ean="+ean).openConnection();
        con.setConnectTimeout(10000); con.setReadTimeout(25000);
        con.setRequestProperty("Authorization","Bearer "+Config.TOKEN);
        java.io.BufferedReader br=new java.io.BufferedReader(
          new java.io.InputStreamReader(con.getInputStream(),"UTF-8"));
        StringBuilder corpo=new StringBuilder(); String linha;
        while((linha=br.readLine())!=null)corpo.append(linha);
        JSONObject resp=new JSONObject(corpo.toString());
        if(resp.optBoolean("encontrado"))achado=resp;
      }catch(Exception e){}
      final JSONObject resultado=achado;
      handler.post(()->{
        if(resultado!=null)preencherProduto(resultado);
        else Toast.makeText(this,"Não achei esse produto nem na internet — "
          +"escreve o nome que eu guardo o código pra próxima vez.",
          Toast.LENGTH_LONG).show(); });
    }).start(); }
  void preencherProduto(JSONObject produto){
    String marcaProd=Logica.marcaPadrao(produto.optString("marca",""));
    String nomeProd=Logica.nomeProdutoLimpo(
      produto.optString("nome",""),marcaProd);
    String tamanhoProd=produto.optString("tamanho","").trim();
    if(pendenteNomeProd!=null&&!nomeProd.isEmpty())
      pendenteNomeProd.setText(Logica.nomePadrao(nomeProd));
    if(pendenteMarcaProd!=null&&!marcaProd.isEmpty())
      pendenteMarcaProd.setText(marcaProd);
    if(pendenteCatProd!=null&&!nomeProd.isEmpty())
      pendenteCatProd.setSelection(Estado.ordemCategoria(
        Logica.categoriaSugerida(nomeProd)));
    if(pendenteCodigoProd!=null){
      pendenteCodigoProd[0]=Logica.soDigitos(
        produto.optString("ean",pendenteCodigoProd[0]));
      String[] tam=Logica.tamanhoEmbalagem(tamanhoProd);
      pendenteCodigoProd[1]=Logica.tamanhoConhecido(tam)?tam[2]:tamanhoProd;
      if(pendenteCampoEan!=null)
        pendenteCampoEan.setText(pendenteCodigoProd[0]); }
    String fragProd=produto.optString("fragrancia","");
    if(fragProd.isEmpty())fragProd=Logica.fragranciaProduto(
      produto.optString("nome",""),marcaProd);
    if(pendenteCodigoProd!=null&&pendenteCodigoProd.length>2)
      pendenteCodigoProd[2]=fragProd;
    String rotulo=Logica.nomeComMarca(Logica.nomePadrao(nomeProd),marcaProd);
    Toast.makeText(this,"✓ "+rotulo
      +(fragProd.isEmpty()?"":" · "+fragProd)
      +(tamanhoProd.isEmpty()?"":" · "+tamanhoProd)
      +" ("+produto.optString("fonte","base de produtos")+")",
      Toast.LENGTH_LONG).show();
    // base so trouxe item/marca de produto perfumado: pergunta a
    // fragrancia UMA vez; ao salvar, EAN->fragrancia fica guardado
    // na variante e a proxima leitura reconhece sozinha.
    if(fragProd.isEmpty()&&Logica.ehPerfumado(nomeProd,marcaProd)
        &&pendenteCodigoProd!=null&&pendenteCodigoProd.length>2){
      final String[] codigoFrag=pendenteCodigoProd;
      LinearLayout formFrag=new LinearLayout(this);
      formFrag.setOrientation(LinearLayout.VERTICAL);
      formFrag.setPadding(dp(18),dp(8),dp(18),0);
      formFrag.addView(texto("O código só trouxe "+rotulo
        +". Qual a fragrância? Eu guardo pra próxima vez.",
        15,CINZA,false));
      final EditText campoFrag=campo("Fragrância (ex.: Rosas Brancas e Avelã)",
        "",InputType.TYPE_CLASS_TEXT);
      formFrag.addView(rotuloCampo("Fragrância"));
      formFrag.addView(campoFrag);
      new AlertDialog.Builder(this).setTitle("🌸 Fragrância")
        .setView(formFrag)
        .setPositiveButton("Guardar", (d,w)->{
          String f=campoFrag.getText().toString().trim();
          if(!f.isEmpty())codigoFrag[2]=Logica.fragranciaProduto(
            nomeProd+" fragrancia "+f,marcaProd);
          if(codigoFrag[2].isEmpty())codigoFrag[2]=f;
          toast("Fragrância guardada: "+codigoFrag[2]); })
        .setNegativeButton("Pular",null).show(); } }
  /** Detalhe da Falta: informacao uma vez, EAN discreto, acoes pequenas. */
  void abrirFalta(final JSONObject f){
    // Dialogo do item com hierarquia (previa aprovada): fatos uma
    // vez, Comprei grande azul, Editar/Mover no meio, exclusoes
    // juntas no fim em vermelho, rolagem quando nao cabe.
    boolean receita="receita".equals(f.optString("origem"));
    LinearLayout caixa=new LinearLayout(this);
    caixa.setOrientation(LinearLayout.VERTICAL);
    caixa.setBackgroundColor(Color.WHITE);
    caixa.setPadding(dp(20),dp(16),dp(20),dp(14));
    cabecalhoDialogoItem(caixa,f,receita
      ?"Na lista da receita"
        +(f.optString("receitaNome","").isEmpty()?""
          :" · "+f.optString("receitaNome"))
      :"Na lista semanal");
    final AlertDialog d=new AlertDialog.Builder(this)
      .setView(new ScrollView(this){{ addView(caixa); }}).create();
    Button comprei=botaoDialogoItem("✓ Comprei",0);
    comprei.setOnClickListener(v->{ d.dismiss();
      dialogoCompreiCarrinho(f); });
    caixa.addView(comprei,lpBotaoDialogo(14));
    // Editar: campos rotulados, abre no toque
    final LinearLayout secaoEditar=new LinearLayout(this);
    secaoEditar.setOrientation(LinearLayout.VERTICAL);
    secaoEditar.setVisibility(View.GONE);
    final EditText campoNome=campo("Nome do item",nome(f),
      InputType.TYPE_CLASS_TEXT);
    secaoEditar.addView(rotuloCampo("Nome")); secaoEditar.addView(campoNome);
    final int[] qtdEditar={Math.max(1,f.optInt("qtd",1))};
    final String[] unidadeEditar={
      Logica.unidadeValida(f.optString("unidade","un"))};
    secaoEditar.addView(rotuloCampo("Quantidade"));
    LinearLayout linhaQEditar=new LinearLayout(this);
    linhaQEditar.setOrientation(LinearLayout.HORIZONTAL);
    linhaQEditar.setGravity(Gravity.CENTER_VERTICAL);
    linhaQEditar.addView(seletorQuantidade(qtdEditar,unidadeEditar));
    final Spinner spUnidadeEditar=seletorUnidade(unidadeEditar[0]);
    spUnidadeEditar.setOnItemSelectedListener(
      new android.widget.AdapterView.OnItemSelectedListener(){
        public void onItemSelected(android.widget.AdapterView<?> pai,
            View v,int pos,long id){ unidadeEditar[0]=Logica.UNIDADES[pos]; }
        public void onNothingSelected(android.widget.AdapterView<?> pai){} });
    LinearLayout.LayoutParams lpSpEditar=new LinearLayout.LayoutParams(
      0,dp(48),1);
    lpSpEditar.leftMargin=dp(8);
    linhaQEditar.addView(spUnidadeEditar,lpSpEditar);
    secaoEditar.addView(linhaQEditar);
    final EditText campoMarcaEditar=campoMarca(secaoEditar,nome(f),
      Estado.marcaPreferida(f));
    Button salvarEditar=botaoDialogoItem("Salvar alterações",0);
    salvarEditar.setOnClickListener(v->{
      String nomeNovo=campoNome.getText().toString().trim();
      if(nomeNovo.isEmpty()){ toast("Me diz o nome do item 🙂");
        campoNome.requestFocus(); return; }
      try{ f.put("nome",nomeTxt(nomeNovo));
        f.put("qtd",Math.max(1,qtdEditar[0]));
        f.put("unidade",Logica.unidadeValida(unidadeEditar[0]));
        String marcaNova=Logica.marcaPadrao(
          campoMarcaEditar.getText().toString());
        f.put("marcaPreferida",marcaNova);
        if(!marcaNova.isEmpty())
          estado.definirMarcaPreferida(nomeTxt(nomeNovo),marcaNova);
        f.put("atualizadoEm",System.currentTimeMillis());
      }catch(Exception e){}
      d.dismiss(); mudou(); toast(nome(f)+" atualizado ✓"); });
    secaoEditar.addView(salvarEditar,lpBotaoDialogo(14));
    Button editar=botaoDialogoItem("✏️ Editar item",1);
    editar.setOnClickListener(v->secaoEditar.setVisibility(
      secaoEditar.getVisibility()==View.VISIBLE
        ?View.GONE:View.VISIBLE));
    caixa.addView(editar,lpBotaoDialogo(10));
    caixa.addView(secaoEditar);
    if(!receita){
      Button mover=botaoDialogoItem("Mover pra Mensal",1);
      mover.setOnClickListener(v->{
        String aviso=estado.jogarFaltaNaLista(f);
        d.dismiss(); mudou(); toast(aviso); });
      caixa.addView(mover,lpBotaoDialogo(10)); }
    zonaExcluirDialogo(caixa);
    Button excluirLista=botaoDialogoItem(receita
      ?"Excluir da lista da receita":"Excluir da lista",2);
    excluirLista.setOnClickListener(v->confirmarExclusao(
      "Excluir "+nome(f)+(receita?" da lista da receita?"
        :" da lista semanal?"),
      receita?"Ele sai da lista dessa receita de vez. "
          +"O estoque e o histórico não mudam."
        :"Ele sai da lista semanal de vez e não volta sozinho ao "
          +"sincronizar. O estoque e o histórico não mudam.",
      "Excluir",()->{
        estadoAntesVoz=estado.paraJson();
        estado.excluirFaltaManual(f);
        d.dismiss(); mudou();
        toast(nome(f)+" saiu "+(receita?"da lista da receita"
          :"da lista semanal")); }));
    if(receita){
      fileiraExcluirDialogo(caixa,excluirLista,null);
    } else {
      Button excluirVez=botaoDialogoItem("Excluir de vez",2);
      excluirVez.setOnClickListener(v->confirmarExclusao(
        "Excluir "+nome(f)+" de vez?",
        "Ele sai da lista semanal e da mensal de vez e não volta "
        +"sozinho ao sincronizar. O estoque e o histórico não mudam.",
        "Excluir de vez",()->{
          estadoAntesVoz=estado.paraJson();
          estado.excluirFaltaManual(f);
          JSONObject itemMensal=estado.acharPorNome(nome(f));
          if(itemMensal!=null&&!Estado.itemSemanal(itemMensal)
              &&!"peguei".equals(itemMensal.optString("status")))
            estado.excluirItemLista(itemMensal);
          d.dismiss(); mudou(); toast(nome(f)+" excluído de vez 🗑"); }));
      fileiraExcluirDialogo(caixa,excluirLista,excluirVez); }
    Button fechar=botaoDialogoItem("Fechar",1);
    fechar.setOnClickListener(v->d.dismiss());
    caixa.addView(fechar,lpBotaoDialogo(14));
    mostrarModalOpaco(d); }
  void novaFaltaManual(){
    LinearLayout form=new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL); form.setPadding(dp(18),dp(8),dp(18),0);
    final EditText nome=campo("O que acabou em casa?","",InputType.TYPE_CLASS_TEXT);
    form.addView(rotuloCampo("O que acabou em casa")); form.addView(nome);
    final LinearLayout caixaSugFalta=caixaAutocomplete(form);
    form.addView(textoApoio("Pode escrever junto: 2 leite 4,50"));
    final EditText qtd=campo("Quantidade","1",InputType.TYPE_CLASS_NUMBER);
    final Spinner unidadeFalta=linhaQuantidadeUnidade(form,qtd,"un");
    final EditText marcaFalta=campo("Marca preferida (pode deixar vazio)","",
      InputType.TYPE_CLASS_TEXT);
    form.addView(rotuloCampo("Marca"));
    form.addView(marcaFalta);
    form.addView(rotuloCampo("Categoria"));
    final Spinner catSel=seletorCategoria("Outros"); form.addView(catSel);
    final String[] codigoFalta=linhaCodigoBarras(form,nome,marcaFalta,catSel);
    final boolean[] catFaltaEscolhida={false};
    ligarAutocomplete(nome,caixaSugFalta,sug->{
      nome.setText(sug.optString("nome",""));
      marcaFalta.setText(sug.optString("marca",""));
      catSel.setSelection(Estado.ordemCategoria(
        sug.optString("categoria","Outros")));
      catFaltaEscolhida[0]=true;
      if(!sug.optString("tamanho","").isEmpty())
        codigoFalta[1]=sug.optString("tamanho","");
      if(codigoFalta.length>2){
        String varF=!sug.optString("fragrancia","").isEmpty()
          ?sug.optString("fragrancia",""):sug.optString("sabor","");
        if(!varF.isEmpty())codigoFalta[2]=varF; } });
    nome.setOnFocusChangeListener((v,temFoco)->{ if(!temFoco
        &&!catFaltaEscolhida[0])
      catSel.setSelection(Estado.ordemCategoria(
        Logica.categoriaSugerida(nome.getText().toString()))); });
    ScrollView rolFalta=new ScrollView(this); rolFalta.addView(form);
    AlertDialog dlgFalta=new AlertDialog.Builder(this).setTitle("🏠 Semanal").setView(rolFalta)
      .setPositiveButton("Anotar", null)
      .setNegativeButton("Cancelar",null).create();
    mostrarValidandoNome(dlgFalta,nome,"Me diz o que está faltando 🙂",()->{
        String[] rapidoF=Logica.interpretarAdicaoRapida(
          nome.getText().toString());
        String n=rapidoF[0];
        int q=1; try{q=Math.max(1,Integer.parseInt(qtd.getText().toString()));}catch(Exception e){}
        if(q==1)q=Integer.parseInt(rapidoF[1]);
        String[] nomeMarcaF=Logica.extrairMarca(n);
        String marcaF=Logica.marcaPadrao(marcaFalta.getText().toString());
        if(marcaF.isEmpty())marcaF=nomeMarcaF[1];
        JSONObject f=estado.adicionarFalta(nomeMarcaF[0],q,marcaF);
        try{ f.put("categoria",String.valueOf(catSel.getSelectedItem()));
          f.put("unidade",Logica.unidadeValida(
            String.valueOf(unidadeFalta.getSelectedItem())));
          if(Logica.eanValido(codigoFalta[0]))f.put("codigoBarras",codigoFalta[0]);
          if(!codigoFalta[1].isEmpty())f.put("tamanhoEmbalagem",codigoFalta[1]);
          if(codigoFalta.length>2&&!codigoFalta[2].isEmpty()){
            f.put("sabor",codigoFalta[2]);
            f.put("fragrancia",codigoFalta[2]); }
          long precoRapidoF=Long.parseLong(rapidoF[2]);
          if(precoRapidoF>0)f.put("precoReferenciaCentavos",precoRapidoF);
          f.put("atualizadoEm",System.currentTimeMillis()); }catch(Exception e){}
        mudou(); });
  }
  /** Autocomplete do nome (Su 17/12/2026): digitou 2+ letras,
      aparecem itens do estoque/listas/historico com emoji, marca e
      tamanho; tocar preenche o formulario, nada salva sozinho. */
  LinearLayout caixaAutocomplete(LinearLayout form){
    LinearLayout caixa=new LinearLayout(this);
    caixa.setOrientation(LinearLayout.VERTICAL);
    caixa.setVisibility(View.GONE);
    form.addView(caixa);
    return caixa; }
  void ligarAutocomplete(final EditText campo,final LinearLayout caixa,
      final java.util.function.Consumer<JSONObject> aoTocar){
    ligarAutocomplete(campo,caixa,t->t,aoTocar); }
  void ligarAutocomplete(final EditText campo,final LinearLayout caixa,
      final java.util.function.Function<String,String> consultaDe,
      final java.util.function.Consumer<JSONObject> aoTocar){
    final boolean[] ignorar={false};
    campo.addTextChangedListener(new TextWatcher(){
      public void beforeTextChanged(CharSequence s,int a,int b,int c){}
      public void onTextChanged(CharSequence s,int a,int b,int c){}
      public void afterTextChanged(Editable e){
        if(ignorar[0]){ ignorar[0]=false; return; }
        String consulta=consultaDe.apply(e.toString());
        java.util.List<JSONObject> sugestoes=
          estado.sugestoesAutocomplete(consulta);
        caixa.removeAllViews();
        if(sugestoes.isEmpty()){ caixa.setVisibility(View.GONE); return; }
        TextView rot=texto("Já tem no app — toca pra preencher:",
          13,CINZA,true);
        rot.setPadding(dp(2),dp(8),0,dp(4));
        caixa.addView(rot);
        for(JSONObject sug:sugestoes){
          final JSONObject escolhida=sug;
          Button b=botaoDetalhe(sug.optString("rotulo",""));
          b.setGravity(Gravity.CENTER_VERTICAL|Gravity.LEFT);
          b.setPadding(dp(14),dp(8),dp(14),dp(8));
          b.setMinHeight(dp(48));
          b.setOnClickListener(v->{
            caixa.setVisibility(View.GONE);
            ignorar[0]=true;
            aoTocar.accept(escolhida);
            campo.setSelection(campo.getText().length()); });
          LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT);
          lp.topMargin=dp(6);
          caixa.addView(b,lp); }
        caixa.setVisibility(View.VISIBLE); } }); }
  /** Campo Marca + chips das marcas ja compradas daquele item. */
  EditText campoMarca(LinearLayout form,String nomeItem,String marcaAtual){
    final EditText campo=campo("Marca — pode deixar vazio",
      Logica.marcaPadrao(marcaAtual),InputType.TYPE_CLASS_TEXT);
    form.addView(rotuloCampo("Marca"));
    form.addView(campo);
    java.util.List<String> sugestoes=new ArrayList<>();
    for(String sug:estado.marcasDoItem(nomeItem))
      if(!Logica.semAcento(sug).equals(
          Logica.semAcento(Logica.marcaPadrao(marcaAtual))))
        sugestoes.add(sug);
    if(!sugestoes.isEmpty()){
      form.addView(texto("Outras marcas:",13,CINZA,false));
      LinearLayout linha=null;
      for(int k=0;k<sugestoes.size();k++){ final String sug=sugestoes.get(k);
        if(k%2==0){ linha=new LinearLayout(this);
          linha.setOrientation(LinearLayout.HORIZONTAL);
          linha.setPadding(0,dp(6),0,0); form.addView(linha); }
        Button chip=botaoDetalhe(sug);
        chip.setOnClickListener(v->campo.setText(sug));
        linha.addView(chip,lpBotaoDetalhe(k%2==0)); } }
    return campo; }
  /** Rotulo visivel acima do campo (hint some quando preenche e ela
      ficou sem saber o que era cada numero — print do oleo). */
  TextView rotuloCampo(String s){ TextView t=texto(s,15,COR_TEXTO,true);
    t.setPadding(0,dp(12),0,dp(2)); return t; }
  EditText campo(String dica,String valor,int tipo){ EditText e=new EditText(this); e.setHint(dica); e.setText(valor);
    e.setTextSize(18); e.setInputType(tipo); e.setPadding(dp(12),dp(12),dp(12),dp(12)); return e; }
  String precoTexto(long cent){ return cent==0?""
    :Logica.fmt(cent).replace("R$ ",""); }
  /** Campo de dinheiro com mascara de centavos (Su: digitou 1500
      e foi direto sem virgula): digita so numeros e a virgula
      anda sozinha — 1500 vira 15,00, 150000 vira 1.500,00 — pra
      ela conferir antes de salvar. */
  EditText campoDinheiro(String dica,long centavos){
    EditText e=campo(dica,precoTexto(centavos),
      InputType.TYPE_CLASS_NUMBER);
    e.setKeyListener(android.text.method.DigitsKeyListener
      .getInstance("0123456789"));
    final boolean[] mascarando={false};
    e.addTextChangedListener(new android.text.TextWatcher(){
      public void beforeTextChanged(CharSequence t,int a,int b,int c){}
      public void onTextChanged(CharSequence t,int a,int b,int c){}
      public void afterTextChanged(android.text.Editable t){
        if(mascarando[0])return;
        String mascara=Logica.mascaraCentavos(t.toString());
        if(mascara.equals(t.toString()))return;
        mascarando[0]=true;
        e.setText(mascara);
        e.setSelection(mascara.length());
        mascarando[0]=false; } });
    return e; }

  void abrirItem(final JSONObject i){
    // Dialogo do item com hierarquia (previa aprovada): fatos uma
    // vez, Comprei grande azul, Editar/Mover no meio, exclusoes
    // juntas no fim em vermelho, campos rotulados, rolagem.
    boolean pegou="peguei".equals(i.optString("status"));
    boolean semanal=Estado.itemSemanal(i);
    LinearLayout form=new LinearLayout(this);
    form.setOrientation(LinearLayout.VERTICAL);
    form.setBackgroundColor(Color.WHITE);
    form.setPadding(dp(20),dp(16),dp(20),dp(14));
    String onde=pegou
      ?"No carrinho · "+("livre".equals(i.optString("origem",""))
          ?"compra livre":semanal?"Semanal":"Mensal")
      :semanal?"Na lista semanal":"Na lista mensal";
    if(i.optBoolean("infiltrado"))onde+=" · infiltrado";
    cabecalhoDialogoItem(form,i,onde);
    ScrollView rolDialogo=new ScrollView(this);
    rolDialogo.setVerticalFadingEdgeEnabled(false);
    rolDialogo.setOverScrollMode(View.OVER_SCROLL_NEVER);
    rolDialogo.addView(form);
    final AlertDialog d=new AlertDialog.Builder(this)
      .setView(rolDialogo).create();
    if(!pegou){
      Button comprei=botaoDialogoItem("✓ Comprei",0);
      comprei.setOnClickListener(v->{ d.dismiss();
        dialogoCompreiItem(i); });
      form.addView(comprei,lpBotaoDialogo(14));
    } else {
      Button noCarrinho=botaoDialogoItem("✓ Já está no carrinho",0);
      noCarrinho.setEnabled(false); noCarrinho.setAlpha(0.55f);
      form.addView(noCarrinho,lpBotaoDialogo(14)); }
    // Editar: campos rotulados, abre no toque (nome/marca/qtd/
    // preco/peso de antes, sem perder nenhuma funcao)
    final LinearLayout secaoEditar=new LinearLayout(this);
    secaoEditar.setOrientation(LinearLayout.VERTICAL);
    secaoEditar.setVisibility(View.GONE);
    final EditText nome=campo("Nome do item",nome(i),
      InputType.TYPE_CLASS_TEXT);
    secaoEditar.addView(rotuloCampo("Nome")); secaoEditar.addView(nome);
    final EditText marca=campoMarca(secaoEditar,nome(i),
      Estado.marcaDoItem(i));
    LinearLayout linhaQtd=new LinearLayout(this);
    linhaQtd.setOrientation(LinearLayout.HORIZONTAL);
    linhaQtd.setGravity(Gravity.CENTER_VERTICAL);
    linhaQtd.setPadding(0,dp(10),0,dp(4));
    linhaQtd.addView(texto("Quantidade",16,COR_TEXTO,true),
      new LinearLayout.LayoutParams(0,
        ViewGroup.LayoutParams.WRAP_CONTENT,1));
    Button menos=botao("−",COR_SUAVE,COR_ESC);
    Button mais=botao("+",COR_SUAVE,COR_ESC);
    menos.setTextSize(20); mais.setTextSize(20);
    menos.setContentDescription("Diminuir quantidade");
    mais.setContentDescription("Aumentar quantidade");
    final TextView qtdTxt=texto(qtdFmt(i.optInt("qtd",1)),22,COR_TEXTO,true);
    qtdTxt.setPadding(dp(16),0,dp(16),0);
    qtdTxt.setGravity(Gravity.CENTER);
    final int[] qtd={Math.max(1,i.optInt("qtd",1))};
    menos.setOnClickListener(v->{ qtd[0]=Math.max(1,qtd[0]-1);
      qtdTxt.setText(qtdFmt(qtd[0])); });
    mais.setOnClickListener(v->{ qtd[0]++;
      qtdTxt.setText(qtdFmt(qtd[0])); });
    linhaQtd.addView(menos,new LinearLayout.LayoutParams(dp(44),dp(44)));
    linhaQtd.addView(qtdTxt);
    linhaQtd.addView(mais,new LinearLayout.LayoutParams(dp(44),dp(44)));
    secaoEditar.addView(linhaQtd);
    long precoAtual=i.optLong("precoCentavos");
    final EditText preco=campoDinheiro("Preço de cada um (R$)",precoAtual);
    preco.setTextSize(20);
    secaoEditar.addView(rotuloCampo("Preço de cada um (R$)"));
    secaoEditar.addView(preco);
    if(i.optLong("precoRefCentavos")>0){
      TextView ultima=texto("Última vez: "
        +Logica.fmt(i.optLong("precoRefCentavos"))+" cada",
        14,CINZA,false);
      ultima.setPadding(dp(2),dp(4),dp(2),0);
      secaoEditar.addView(ultima); }
    final CheckBox porPeso=new CheckBox(this);
    porPeso.setText("⚖️ Por peso"); porPeso.setTextSize(16);
    porPeso.setChecked(i.optBoolean("porPeso"));
    porPeso.setPadding(0,dp(10),0,0); secaoEditar.addView(porPeso);
    final LinearLayout camposPeso=new LinearLayout(this);
    camposPeso.setOrientation(LinearLayout.VERTICAL);
    final EditText precoKg=campoDinheiro("Preço do quilo (R$)",
      i.optLong("precoKgCentavos"));
    camposPeso.addView(rotuloCampo("Preço do quilo (R$)"));
    camposPeso.addView(precoKg);
    final EditText peso=campo("Peso em gramas",
      i.optInt("pesoGramas")==0?"":String.valueOf(i.optInt("pesoGramas")),
      InputType.TYPE_CLASS_NUMBER);
    camposPeso.addView(rotuloCampo("Peso (gramas)"));
    camposPeso.addView(peso);
    camposPeso.setVisibility(porPeso.isChecked()
      ?View.VISIBLE:View.GONE);
    porPeso.setOnCheckedChangeListener((b,marcado)->
      camposPeso.setVisibility(marcado?View.VISIBLE:View.GONE));
    secaoEditar.addView(camposPeso);
    Button salvarEditar=botaoDialogoItem("Salvar alterações",0);
    salvarEditar.setOnClickListener(v->{
      if(nome.getText().toString().trim().isEmpty()){
        toast("Me diz o nome do item 🙂"); nome.requestFocus(); return; }
      try{
        i.put("nome",nomeTxt(nome.getText().toString()));
        i.put("qtd",qtd[0]);
        String marcaDigitada=Logica.marcaPadrao(marca.getText().toString());
        i.put("marca",marcaDigitada);
        i.put("marcaPreferida",marcaDigitada);
        estado.definirMarcaPreferida(i.optString("nome"),marcaDigitada);
        i.put("porPeso",porPeso.isChecked());
        i.put("precoKgCentavos",
          Logica.parsePrecoDigitado(precoKg.getText().toString()));
        i.put("pesoGramas",peso.getText().toString().isEmpty()?0
          :parseIntSeguro(peso.getText().toString(),0));
        long p=Logica.parsePrecoDigitado(preco.getText().toString());
        if(p>0){ i.put("precoCentavos",p);
          i.put("precoGondolaCentavos",p);
          i.put("totalCentavos",JSONObject.NULL); }
        i.put("atualizadoEm",System.currentTimeMillis());
        if("livre".equals(i.optString("origem","")))
          estado.vincularSemanalDaFalta(i);
      }catch(Exception e){}
      d.dismiss(); mudou(); toast(nome(i)+" atualizado ✓"); });
    secaoEditar.addView(salvarEditar,lpBotaoDialogo(14));
    Button editar=botaoDialogoItem("✏️ Editar item",1);
    editar.setOnClickListener(v->secaoEditar.setVisibility(
      secaoEditar.getVisibility()==View.VISIBLE
        ?View.GONE:View.VISIBLE));
    form.addView(editar,lpBotaoDialogo(10));
    form.addView(secaoEditar);
    if(!pegou){
      Button mover=botaoDialogoItem(semanal
        ?"Mover pra Mensal":"Mover pra Semanal",1);
      mover.setOnClickListener(v->{
        if(semanal){
          try{ i.put("origem","lista");
            i.put("classe",Estado.TIPO_MENSAL);
            i.put("infiltrado",false);
            i.put("status","pendente");
            i.put("flagCarrinho",false);
            i.put("atualizadoEm",System.currentTimeMillis());
          }catch(Exception e){}
          d.dismiss(); mudou();
          toast(nome(i)+" foi pra lista mensal 🛒");
        } else {
          estado.adicionarFalta(nome(i),
            Math.max(1,estado.sugestaoCompraLista(i)),
            Estado.marcaPreferida(i));
          estado.excluirItemLista(i);
          d.dismiss(); mudou();
          toast(nome(i)+" foi pra lista semanal 🏠"); } });
      form.addView(mover,lpBotaoDialogo(10)); }
    if(pegou&&!i.optBoolean("guardadoArmario")){
      Button guardar=botaoDialogoItem("🗄 Guardar no armário agora",1);
      guardar.setOnClickListener(v->new AlertDialog.Builder(this)
        .setTitle("Guardar no armário?")
        .setMessage("Só agora, com sua confirmação, "
          +nome(i)+" entra no estoque. Ao fechar a compra ou ler o QR, "
          +"não soma de novo.")
        .setPositiveButton("Guardar",(dd,w)->{
          estadoAntesVoz=estado.paraJson();
          String aviso=estado.guardarItemArmario(i);
          ultimoResumo=aviso; ultimoItem=i;
          d.dismiss(); mudou(); toast(aviso); })
        .setNegativeButton("Ainda não",null).show());
      form.addView(guardar,lpBotaoDialogo(10)); }
    LinearLayout linhaSec=new LinearLayout(this);
    linhaSec.setOrientation(LinearLayout.HORIZONTAL);
    linhaSec.setPadding(0,dp(10),0,0);
    if(!pegou){
      Button naoTem=botaoDialogoItem("Não tem / próxima",1);
      naoTem.setOnClickListener(v->{ try{
          i.put("status","faltante");
          i.put("atualizadoEm",System.currentTimeMillis());
          estado.adicionarFalta(i.optString("nome"),i.optInt("qtd",1),
            Estado.marcaPreferida(i));
          d.dismiss(); mudou();
          Toast.makeText(this,nome(i)
            +" foi pra próxima lista e pra lista semanal 🏠",
            Toast.LENGTH_LONG).show();
        }catch(Exception e){} });
      linhaSec.addView(naoTem,new LinearLayout.LayoutParams(0,dp(52),1));
      Space espSec=new Space(this);
      linhaSec.addView(espSec,new LinearLayout.LayoutParams(dp(8),1)); }
    Button evolucao=botaoDialogoItem("Preço mês a mês",1);
    evolucao.setOnClickListener(v->{ d.dismiss();
      mostrarEvolucao(nome(i),Estado.marcaPreferida(i)); });
    linhaSec.addView(evolucao,new LinearLayout.LayoutParams(0,dp(52),1));
    form.addView(linhaSec);
    zonaExcluirDialogo(form);
    if(pegou){
      Button excluirCarrinho=botaoDialogoItem("Excluir do carrinho",2);
      excluirCarrinho.setOnClickListener(v->{
        estadoAntesVoz=estado.paraJson();
        String aviso=estado.excluirDoCarrinho(i);
        ultimoResumo=aviso; ultimoItem=null;
        d.dismiss(); mudou(); toast(aviso); });
      Button excluirVez=botaoDialogoItem("Excluir de vez",2);
      excluirVez.setOnClickListener(v->confirmarExclusao(
        "Excluir "+nome(i)+" de vez?",
        "Ele sai do carrinho e das listas de vez e não volta "
        +"sozinho ao sincronizar. O estoque e o histórico não mudam.",
        "Excluir de vez",()->{
          estadoAntesVoz=estado.paraJson();
          estado.excluirItemLista(i);
          try{ JSONObject ref=new JSONObject();
            ref.put("nome",nome(i));
            if(!Estado.saborItem(i).isEmpty())
              ref.put("sabor",Estado.saborItem(i));
            estado.excluirFaltaManual(ref);
          }catch(Exception e){}
          ultimoItem=null;
          d.dismiss(); mudou(); toast(nome(i)+" excluído de vez 🗑"); }));
      fileiraExcluirDialogo(form,excluirCarrinho,excluirVez);
    } else {
      Button excluirLista=botaoDialogoItem("Excluir da lista",2);
      excluirLista.setOnClickListener(v->confirmarExclusao(
        "Excluir "+nome(i)+(semanal?" da lista semanal?"
          :" da lista mensal?"),
        "Ele sai da lista de vez e não volta sozinho ao "
        +"sincronizar. O estoque e o histórico não mudam.",
        "Excluir",()->{
          estadoAntesVoz=estado.paraJson();
          estado.excluirItemLista(i);
          d.dismiss(); mudou(); toast(nome(i)+" saiu da lista 🗑"); }));
      Button excluirVez=botaoDialogoItem("Excluir de vez",2);
      excluirVez.setOnClickListener(v->confirmarExclusao(
        "Excluir "+nome(i)+" de vez?",
        "Ele sai da lista mensal e da semanal de vez e não volta "
        +"sozinho ao sincronizar. O estoque e o histórico não mudam.",
        "Excluir de vez",()->{
          estadoAntesVoz=estado.paraJson();
          estado.excluirItemLista(i);
          try{ JSONObject ref=new JSONObject();
            ref.put("nome",nome(i));
            if(!Estado.saborItem(i).isEmpty())
              ref.put("sabor",Estado.saborItem(i));
            estado.excluirFaltaManual(ref);
          }catch(Exception e){}
          d.dismiss(); mudou(); toast(nome(i)+" excluído de vez 🗑"); }));
      fileiraExcluirDialogo(form,excluirLista,excluirVez); }
    Button fechar=botaoDialogoItem("Fechar",1);
    fechar.setOnClickListener(v->d.dismiss());
    form.addView(fechar,lpBotaoDialogo(14));
    mostrarModalOpaco(d);
  }
  void novoItemManual(final boolean infiltrado){
    LinearLayout form=new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL); form.setPadding(dp(18),dp(8),dp(18),0);
    final EditText nome=campo(infiltrado?"O que entrou de infiltrado?":"Nome do item","",InputType.TYPE_CLASS_TEXT);
    form.addView(rotuloCampo(infiltrado?"O que entrou de infiltrado":"Nome do item"));
    form.addView(nome);
    final LinearLayout caixaSugNovo=caixaAutocomplete(form);
    form.addView(textoApoio("Pode escrever junto: 2 leite 4,50"));
    final EditText qtd=campo("Quantidade","1",InputType.TYPE_CLASS_NUMBER);
    final Spinner unidadeNovo=linhaQuantidadeUnidade(form,qtd,"un");
    final EditText marcaNovo=campo("Marca (pode deixar vazio)","",InputType.TYPE_CLASS_TEXT);
    form.addView(rotuloCampo("Marca")); form.addView(marcaNovo);
    final EditText preco=campoDinheiro(
      "Preço de cada um (R$, pode deixar vazio)",0);
    form.addView(rotuloCampo("Preço de cada um (R$)"));
    form.addView(preco);
    final String[] codigoNovo=linhaCodigoBarras(form,nome,marcaNovo,null);
    final String[] categoriaNovo={""};
    ligarAutocomplete(nome,caixaSugNovo,sug->{
      nome.setText(sug.optString("nome",""));
      marcaNovo.setText(sug.optString("marca",""));
      categoriaNovo[0]=sug.optString("categoria","");
      if(!sug.optString("tamanho","").isEmpty())
        codigoNovo[1]=sug.optString("tamanho","");
      if(codigoNovo.length>2){
        String varN=!sug.optString("fragrancia","").isEmpty()
          ?sug.optString("fragrancia",""):sug.optString("sabor","");
        if(!varN.isEmpty())codigoNovo[2]=varN; } });
    form.setBackgroundColor(Color.WHITE);
    ScrollView rolNovo=new ScrollView(this);
    rolNovo.setBackgroundColor(Color.WHITE);
    rolNovo.setVerticalFadingEdgeEnabled(false);
    rolNovo.setOverScrollMode(View.OVER_SCROLL_NEVER);
    rolNovo.addView(form);
    AlertDialog dlgNovo=new AlertDialog.Builder(this).setTitle(infiltrado?"⚠ Item infiltrado":"🛒 Novo item").setView(rolNovo)
      .setPositiveButton(infiltrado?"Peguei, soma":"Adicionar na lista",null)
      .setNegativeButton("Cancelar",null).create();
    mostrarValidandoNome(dlgNovo,nome,"Me diz o nome do item 🙂",()->{
        String[] rapido=Logica.interpretarAdicaoRapida(
          nome.getText().toString());
        String n=rapido[0];
        int q=1; try{q=Math.max(1,Integer.parseInt(qtd.getText().toString()));}catch(Exception e){}
        if(q==1)q=Integer.parseInt(rapido[1]);
        String[] nomeMarca=Logica.extrairMarca(n);
        String marcaItem=Logica.marcaPadrao(marcaNovo.getText().toString());
        if(marcaItem.isEmpty())marcaItem=nomeMarca[1];
        long ref=estado.referencia(nomeMarca[0],marcaItem);
        JSONObject i=Estado.novoItem(nomeMarca[0],
          categoriaNovo[0].isEmpty()?Logica.categoriaSugerida(nomeMarca[0])
            :categoriaNovo[0],q,ref,marcaItem);
        long p=Logica.parsePrecoDigitado(preco.getText().toString());
        if(p<=0)p=Long.parseLong(rapido[2]);
        try{ boolean livreManual=infiltrado&&modoCompras
            &&"livre".equals(listaComprando);
          i.put("infiltrado",infiltrado&&!livreManual);
          if(livreManual&&!estado.vincularSemanalDaFalta(i)){
            i.put("origem","livre");
            i.put("classe",Estado.TIPO_POR_FORA); }
          i.put("unidade",Logica.unidadeValida(
            String.valueOf(unidadeNovo.getSelectedItem())));
          if(Logica.eanValido(codigoNovo[0]))i.put("codigoBarras",codigoNovo[0]);
          if(!codigoNovo[1].isEmpty())i.put("tamanhoEmbalagem",codigoNovo[1]);
          if(codigoNovo.length>2&&!codigoNovo[2].isEmpty()){
            i.put("sabor",codigoNovo[2]);
            i.put("fragrancia",codigoNovo[2]); }
          if(p>0||infiltrado){i.put("precoCentavos",p);
            if(p>0)i.put("precoGondolaCentavos",p);
            i.put("status","peguei");} }catch(Exception e){}
        estado.adicionar(i);
        if(Estado.itemSemanal(i)&&"peguei".equals(i.optString("status"))){
          JSONObject faltaManual=estado.acharFalta(i.optString("nome")
            +(i.optString("sabor","").isEmpty()?"":" "+i.optString("sabor","")));
          if(faltaManual!=null)estado.resolverFalta(faltaManual); }
        mudou(); });
  }
  void editarLimite(){ editarLimite(contextoCompraAtual()); }
  void editarLimite(final String contexto){
    String nomeCtx="falta".equals(contexto)?"semanal"
      :"livre".equals(contexto)?"da compra livre":"mensal";
    LinearLayout form=new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL); form.setPadding(dp(20),dp(8),dp(20),0);
    form.addView(rotuloCampo("Limite "+nomeCtx+" (R$)"));
    final EditText e=campoDinheiro("Limite (R$)",estado.limite(contexto));
    e.setTextSize(32); e.setGravity(Gravity.CENTER); form.addView(e);
    form.addView(textoApoio("Deixa vazio ou zero pra ficar sem limite nesta aba."));
    new AlertDialog.Builder(this).setTitle("Limite "+nomeCtx).setView(form)
      .setPositiveButton("Salvar limite",(d,w)->{ long v=Logica.parsePrecoDigitado(e.getText().toString());
        estado.definirLimite(contexto,v); mudou();
        if(v>0){ long faltam=Logica.faltamLimite(v,estado.totalCarrinho(contexto));
          Toast.makeText(this,faltam>=0?("Limite "+nomeCtx+" agora é "+Logica.fmt(v)+" · faltam "+Logica.fmt(faltam))
            :("⚠ Limite "+nomeCtx+" "+Logica.fmt(v)+" ficou abaixo do carrinho: passou "+Logica.fmt(-faltam)),
            Toast.LENGTH_LONG).show(); }
        else Toast.makeText(this,"Sem limite "+nomeCtx,Toast.LENGTH_SHORT).show(); })
      .setNegativeButton("Cancelar",null).show();
  }
  void fecharCompra(){ fecharCompra(contextoCompraAtual()); }
  void fecharCompra(String contexto){
    long carrinho=estado.totalCarrinho(contexto);
    if(carrinho<=0){ avisoVoz(
      "Carrinho zerado: nada pra fechar nem arquivar."); return; }
    LinearLayout form=new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL); form.setPadding(dp(18),dp(8),dp(18),0);
    form.addView(texto("Carrinho: "+Logica.fmt(carrinho),20,COR_TEXTO,true));
    final EditText desconto=campoDinheiro(
      "Desconto do cupom (R$, pode deixar vazio)",0);
    form.addView(rotuloCampo("Desconto do cupom (R$)"));
    form.addView(desconto);
    String localAtual=estado.localCompra();
    final EditText mercado=campo("📍 Local da compra (opcional)",
      localAtual.isEmpty()?prefs.getString("ultimoMercado",""):localAtual,
      InputType.TYPE_CLASS_TEXT);
    form.addView(rotuloCampo("Local da compra"));
    form.addView(mercado);
    java.util.List<String> sugFechar=estado.locaisSugeridos();
    if(!sugFechar.isEmpty()){ LinearLayout linhaSug=null;
      for(int k=0;k<Math.min(4,sugFechar.size());k++){ final String nomeSug=sugFechar.get(k);
        if(k%2==0){ linhaSug=new LinearLayout(this); linhaSug.setOrientation(LinearLayout.HORIZONTAL);
          linhaSug.setPadding(0,dp(8),0,0); form.addView(linhaSug); }
        Button chip=botaoDetalhe("📍 "+nomeTxt(nomeSug));
        chip.setOnClickListener(v->mercado.setText(nomeSug));
linhaSug.addView(chip,lpBotaoDetalhe(k%2==0)); } }
    new AlertDialog.Builder(this).setTitle("🧾 Fechar compra").setView(form)
      .setPositiveButton("Fechar e arquivar",(d,w)->{
        long desc=Logica.parsePrecoDigitado(desconto.getText().toString());
        if(desc<0||desc>carrinho){ avisoVoz(
          "Desconto maior que o total do carrinho: nada foi arquivado.");
          return; }
        String nomeMercado=mercado.getText().toString().trim();
        if(!nomeMercado.isEmpty())prefs.edit().putString("ultimoMercado",nomeMercado).apply();
        JSONObject reg=estado.fecharCompra(desc,nomeMercado,contexto);
        if(reg==null){ avisoVoz(
          "Carrinho zerado: nada foi arquivado."); return; }
        ultimoResumo=null; mudou();
        StringBuilder resumo=new StringBuilder();
        resumo.append(Estado.flagTipo(Estado.tipoCompra(reg)))
          .append("\nTotal: ").append(Logica.fmt(reg.optLong("totalCentavos")))
          .append("\n🛒 Mensal: ").append(Logica.fmt(Estado.mensalDaCompra(reg)))
          .append("  ·  🧺 Semanal/Extra: ").append(Logica.fmt(Estado.porForaDaCompra(reg)));
        if(reg.optLong("infiltradosCentavos")>0)resumo.append("\n🧺 Infiltrados na mensal: ").append(Logica.fmt(reg.optLong("infiltradosCentavos")));
        if(reg.optLong("descontoCentavos")>0)resumo.append("\nDesconto: −").append(Logica.fmt(reg.optLong("descontoCentavos")));
        if(reg.has("comparativoPagoCentavos")&&reg.optInt("comparativoItens")>0){
          long dif=reg.optLong("comparativoPagoCentavos");
          resumo.append(dif>0?"\n📈 Pagou "+Logica.fmt(dif)+" a mais que na compra anterior"
            :dif<0?"\n▼ Pagou "+Logica.fmt(-dif)+" a menos que na compra anterior"
            :"\nPagou igual à compra anterior"); }

        new AlertDialog.Builder(this).setTitle("Compra arquivada ✓").setMessage(resumo.toString())
          .setPositiveButton("Beleza",null).show(); })
      .setNegativeButton("Ainda não",null).show();
  }

  // ---------- pre-lista do mes seguinte ----------
  String nomeMesSeguinte(){
    String[] meses={"janeiro","fevereiro","março","abril","maio","junho","julho",
      "agosto","setembro","outubro","novembro","dezembro"};
    Calendar cal=Calendar.getInstance(); cal.add(Calendar.MONTH,1);
    return meses[cal.get(Calendar.MONTH)];
  }
  String nomeMesChave(String chave){
    String[] meses={"janeiro","fevereiro","março","abril","maio","junho","julho",
      "agosto","setembro","outubro","novembro","dezembro"};
    try{ return meses[Integer.parseInt(chave.substring(5,7))-1]; }
    catch(Exception e){ return nomeMesSeguinte(); }
  }
  LinearLayout colunaCard(){
    LinearLayout c=new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
    aplicarCard(c);
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
    lp.bottomMargin=dp(8); c.setLayoutParams(lp); return c;
  }
  void desenharEstoque(){
    // redesenho nao organiza estado (travamento v2.4)
    precosEstoqueAtual=estado.mapaUltimosPrecosEstoque();
    LinearLayout aviso=colunaCard();
    int hora=prefs.getInt("horaConferencia",10);
    String estadoAvisoTopo=Logica.estadoAvisoDia30(
      prefs.getString("avisoDia30Escolha",null),
      android.os.Build.VERSION.SDK_INT<33||checkSelfPermission(
        Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED,
      android.os.Build.VERSION.SDK_INT);
    TextView linhaConf=texto("📅 Conferência dia 30 · aviso "
      +("ligado".equals(estadoAvisoTopo)?"ligado":"desligado")
      +(conferenciaAberta?"  ▾":"  ▸"),15.5f,COR_TEXTO,true);
    linhaConf.setPadding(0,dp(4),0,dp(4));
    linhaConf.setOnClickListener(v->{ conferenciaAberta=!conferenciaAberta;
      desenhar(); });
    aviso.addView(linhaConf);
    if(conferenciaAberta){
    LinearLayout horas=new LinearLayout(this); horas.setOrientation(LinearLayout.HORIZONTAL);
    horas.setPadding(0,dp(8),0,0);
    for(int h:new int[]{9,10,18}){
      final int hh=h;
      Button bh=botao((h==hora?"✓ ":"")+h+"h",h==hora?COR:Color.WHITE,
        h==hora?Color.WHITE:COR_ESC);
      bh.setOnClickListener(v->{
        prefs.edit().putInt("horaConferencia",hh).apply();
        ConferenciaReceiver.agendar(this);
        toast("Conferência dia 30 às "+hh+"h 📅"); desenhar(); });
      if(h!=9){ Space sp=new Space(this);
        horas.addView(sp,new LinearLayout.LayoutParams(dp(6),1)); }
      horas.addView(bh,new LinearLayout.LayoutParams(0,dp(40),1));
    }
    aviso.addView(horas);
    // interruptor do aviso: a escolha fica gravada e nunca volta na abertura
    String estadoAviso=Logica.estadoAvisoDia30(
      prefs.getString("avisoDia30Escolha",null),
      android.os.Build.VERSION.SDK_INT<33||checkSelfPermission(
        Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED,
      android.os.Build.VERSION.SDK_INT);
    TextView txtAviso=texto("ligado".equals(estadoAviso)?"🔔 Aviso ligado":"🔕 Aviso desligado",14,COR_ESC,true);
    txtAviso.setPadding(0,dp(10),0,dp(4)); aviso.addView(txtAviso);
    Button btnAviso=botaoDetalhe("ligado".equals(estadoAviso)
        ?"Desligar aviso":"🔔 Ligar aviso");
    btnAviso.setOnClickListener(v->alternarAvisoDia30());
    aviso.addView(btnAviso,lpBotaoDetalhe(true)); }
    conteudo.addView(aviso);
    java.util.List<JSONObject> itensEst=new java.util.ArrayList<>();
    for(int k=0;k<estado.estoque().length();k++){
      JSONObject i=estado.estoque().optJSONObject(k);
      if(i!=null&&!i.optBoolean("excluido"))itensEst.add(i);
    }
    String ordemEst=ordenacaoAtual();
    if("nome".equals(ordemEst))itensEst.sort((a,b)->compararNome(a,b));
    else if("quantidade".equals(ordemEst))itensEst.sort((a,b)->{
      int c=Integer.compare(Estado.temTotalEstoque(b),Estado.temTotalEstoque(a));
      return c!=0?c:compararNome(a,b); });
    else if("preco".equals(ordemEst))itensEst.sort((a,b)->{
      int c=Long.compare(precoEstoque(b),precoEstoque(a));
      return c!=0?c:compararNome(a,b); });
    else if("abaixo".equals(ordemEst))itensEst.sort((a,b)->{
      int c=Boolean.compare(Estado.abaixoMinimo(b),Estado.abaixoMinimo(a));
      if(c==0)c=Integer.compare(Estado.precisaComprar(b),Estado.precisaComprar(a));
      return c!=0?c:compararNome(a,b); });
    else itensEst.sort((a,b)->compararCategoriaNome(a,b));
    // previa aprovada: ACABANDO (no minimo, laranja) e TUDO CERTO,
    // por TIPO com as marcas dentro ao abrir. O seletor de ordenacao
    // continua valendo dentro de cada secao.
    java.util.List<JSONObject> acabandoEst=new ArrayList<>(),
      certoEst=new ArrayList<>();
    for(JSONObject i:itensEst)
      (Estado.abaixoMinimo(i)?acabandoEst:certoEst).add(i);
    if(!acabandoEst.isEmpty()){
      conteudo.addView(tituloCategoria("⚠️ ACABANDO"));
      for(JSONObject i:acabandoEst)conteudo.addView(cardEstoque(i)); }
    if(!certoEst.isEmpty()){
      conteudo.addView(tituloCategoria("TUDO CERTO"));
      for(JSONObject i:certoEst)conteudo.addView(cardEstoque(i)); }
    if(itensEst.isEmpty()){
      LinearLayout vazio=colunaCard();
      vazio.addView(texto("🗄 Seu armário está vazio por aqui",18,COR_TEXTO,true));
      TextView subVazio=texto("Toca no + no topo ou fala o que tem em casa.",15,CINZA,false);
      subVazio.setPadding(0,dp(4),0,dp(4)); vazio.addView(subVazio);
      conteudo.addView(vazio);
    }
    Button gerar=botaoPrimario("📋 Conferi! Gerar pré-lista");
    gerar.setOnClickListener(v->{
      java.util.Calendar cal=java.util.Calendar.getInstance();
      prefs.edit().putString("conferenciaFeitaMes",
        cal.get(java.util.Calendar.YEAR)+"-"+cal.get(java.util.Calendar.MONTH)).apply();
      estado.gerarPreLista(); tela="prelista"; mudou();
      toast("Pré-lista pronta só com o que falta 📋");
    });
    LinearLayout.LayoutParams lpGerar=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,dp(ALT_BOTAO));
    lpGerar.topMargin=dp(10); conteudo.addView(gerar,lpGerar);
  }
  View cardEstoque(final JSONObject i){
    LinearLayout c=colunaCard();
    c.setPadding(0,dpCard(13),0,dpCard(13));
    final String nomeItem=i.optString("nome");
    int tem=Estado.temTotalEstoque(i), meta=i.optInt("meta");
    org.json.JSONArray vs=Estado.variantesEstoque(i);
    java.util.List<JSONObject> variantes=new ArrayList<>();
    for(int k=0;k<vs.length();k++){ JSONObject v=vs.optJSONObject(k);
      if(v!=null&&!v.optBoolean("excluido"))variantes.add(v); }
    variantes.sort((a,b)->Integer.compare(b.optInt("tem"),a.optInt("tem")));
    boolean aberto=estoqueAberto.contains(Logica.semAcento(nomeItem));
    boolean acabando=Estado.abaixoMinimo(i);
    boolean rolos=Estado.estoqueEmRolos(i);
    int minimo=Estado.minimoEstoque(i);
    String roloMeta=rolos?(meta==1?" rolo":" rolos"):"";
    String roloMin=rolos?(minimo==1?" rolo":" rolos"):"";
    // previa: TIPO a esquerda, quantidade a direita ("tem 1" laranja
    // acabando; numero azul, com rolos quando conta em rolos)
    LinearLayout l1=new LinearLayout(this); l1.setOrientation(LinearLayout.HORIZONTAL);
    l1.setGravity(Gravity.CENTER_VERTICAL);
    l1.addView(textoEmoji(nome(i),i.optString("categoria","Outros")));
    LinearLayout meioEst=new LinearLayout(this);
    meioEst.setOrientation(LinearLayout.VERTICAL);
    meioEst.addView(textoSpec(nome(i),18,COR_TEXTO,false));
    String subEst="tem "+tem+(rolos?(tem==1?" rolo":" rolos"):"")
      +(meta>0?" · meta "+meta+roloMeta+" · mínimo "+minimo+roloMin:"");
    meioEst.addView(texto(subEst,13.5f,CINZA,false));
    l1.addView(meioEst,new LinearLayout.LayoutParams(
      0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
    int comprarEst=meta>0?Estado.comprarParaMeta(i):0;
    if(comprarEst>0){
      TextView seloEst=texto("comprar "+comprarEst
        +(rolos?(comprarEst==1?" pacote":" pacotes"):""),
        14.5f,acabando?VERMELHO:COR_ESC,true);
      seloEst.setSingleLine(true);
      seloEst.setBackground(fundo(acabando?0xFFFDECEA:COR_SUAVE,99));
      seloEst.setPadding(dp(12),dp(5),dp(12),dp(5));
      l1.addView(seloEst); }
    TextView setaEst=texto(aberto?"▾":"▸",18,COR_ESC,true);
    setaEst.setPadding(dp(8),0,0,0);
    l1.addView(setaEst);
    c.addView(l1);
    if(aberto){
      // marcas DENTRO do tipo, indentadas (previa); meta/minimo/preco/
      // EAN/sabor/peso moram aqui, uma vez so
      LinearLayout detalhe=new LinearLayout(this);
      detalhe.setOrientation(LinearLayout.VERTICAL);
      detalhe.setPadding(dp(16),dp(6),0,dp(2));
      java.util.Set<String> eansMostrados=new java.util.HashSet<>();
      if(meta>0&&variantes.size()>1){
        TextView notaMeta=texto("tem é a soma das marcas",
          14.5f,CINZA,false);
        notaMeta.setPadding(0,0,0,dp(4)); detalhe.addView(notaMeta);
      }
      String unidadeEstTxt=Logica.unidadeValida(i.optString("unidade","un"));
      int pesoTotalEst=Estado.pesoTotalEstoque(i);
      StringBuilder notaExtra=new StringBuilder();
      if(rolos)notaExtra.append("pacote de ")
        .append(Math.max(1,Estado.rolosPorPacote(i)));
      if(!"un".equals(unidadeEstTxt)){
        if(notaExtra.length()>0)notaExtra.append("  ·  ");
        notaExtra.append(Logica.rotuloQuantidade(tem,unidadeEstTxt)); }
      if(pesoTotalEst>0){ if(notaExtra.length()>0)notaExtra.append("  ·  ");
        notaExtra.append("⚖️ ").append(Logica.fmtPesoGramas(pesoTotalEst)); }
      else if(Estado.estoquePorPeso(i)){
        if(notaExtra.length()>0)notaExtra.append("  ·  ");
        notaExtra.append("⚖️ por peso"); }
      if(notaExtra.length()>0){
        TextView nota=texto(notaExtra.toString(),14,CINZA,false);
        nota.setPadding(0,0,0,dp(4)); detalhe.addView(nota); }
      if(variantes.isEmpty()){
        TextView sem=texto("Nenhuma marca anotada ainda.",14,CINZA,false);
        sem.setPadding(0,0,0,dp(4)); detalhe.addView(sem);
      }
      // uma linha por marca/sabor dentro do tipo; acoes em fileira
      // propria repartindo a largura (nunca espreme em 360/fonte grande)
      java.util.List<String> sabores=new ArrayList<>();
      for(JSONObject v0:variantes){ String sb0=v0.optString("sabor","");
        if(!sabores.contains(sb0))sabores.add(sb0); }
      java.util.Collections.sort(sabores);
      for(String saborAtual:sabores){
        if(!saborAtual.isEmpty()){
          TextView cabSabor=texto(saborAtual,15,COR,true);
          cabSabor.setPadding(0,dp(8),0,dp(2)); detalhe.addView(cabSabor); }
        for(final JSONObject v:variantes){
          if(!saborAtual.equals(v.optString("sabor","")))continue;
          final String marcaV=Logica.marcaPadrao(v.optString("marca",""));
          final String saborV=v.optString("sabor","");
          LinearLayout linha=new LinearLayout(this);
          linha.setOrientation(LinearLayout.HORIZONTAL);
          linha.setGravity(Gravity.CENTER_VERTICAL);
          linha.setPadding(0,dp(8),0,dp(2));
          String rotMarca=marcaV.isEmpty()?nome(i):marcaV;
          String tamVar=v.optString("tamanhoEmbalagem","");
          if(!tamVar.isEmpty())rotMarca+=" · "+tamVar;
          long[] precoInfo=precoInfoEstoque(nomeItem,marcaV);
          if(precoInfo[0]>0)rotMarca+="  ·  "+Logica.fmt(precoInfo[0])
            +(precoInfo[1]>0?"":" cada");
          if(v.optInt("pesoGramas")>0)rotMarca+="  ·  ⚖️ "
            +Logica.fmtPesoGramas(v.optInt("pesoGramas"));
          linha.addView(texto(rotMarca,17,COR_TEXTO,false),
            new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
          TextView temV=texto(""+v.optInt("tem")
            +(rolos?(v.optInt("tem")==1?" rolo":" rolos"):""),17,COR,true);
          temV.setSingleLine(true); temV.setPadding(dp(12),0,0,0);
          linha.addView(temV);
          detalhe.addView(linha);
          String eanV=eanDoItem(v);
          if(eanV.isEmpty()
              &&Logica.semAcento(marcaV).equals(
                Logica.semAcento(Estado.marcaPreferida(i))))
            eanV=eanDoItem(i);
          if(!eanV.isEmpty()&&eansMostrados.add(eanV))
            detalhe.addView(textoEan(eanV));
          if(variantes.size()>1){
            Button menos=botaoAcaoEstoque(rolos?"− 1 rolo":"− Usou");
            Button mais=botaoAcaoEstoque(rolos?"+ 1 rolo":"+ Repôs");
            Button editar=botaoAcaoEstoque("✏️ Editar marca");
            Button excluirVar=botaoAcaoEstoque("🗑 Excluir marca");
            excluirVar.setTextColor(VERMELHO);
            excluirVar.setContentDescription("Excluir marca "+rotMarca);
            // baixa/reposicao na variante CERTA (marca+sabor do tipo):
            // nunca cria duplicada nem mexe em outro sabor
            menos.setOnClickListener(x->{
              estado.definirVarianteEstoque(nomeItem,marcaV,
                Math.max(0,v.optInt("tem")-1),-1,-1,saborV); mudou(); });
            mais.setOnClickListener(x->{
              estado.definirVarianteEstoque(nomeItem,marcaV,
                v.optInt("tem")+1,-1,-1,saborV); mudou(); });
            editar.setOnClickListener(x->dialogoVarianteEstoque(i,v));
            excluirVar.setOnClickListener(x->confirmarExcluirVariante(i,v));
            detalhe.addView(fileiraAcoesEstoque(4,4,
              menos,mais,editar,excluirVar));
          }
        }
      }
      if(variantes.size()==1){
        String eanUnico=eanDoItem(variantes.get(0));
        if(eanUnico.isEmpty())eanUnico=eanDoItem(i);
        if(!eanUnico.isEmpty()&&eansMostrados.add(eanUnico))
          detalhe.addView(textoEan(eanUnico));
      }
      // fileira geral: − Usou / + Repôs (uma marca), + Marca, Editar,
      // excluir — repartindo a largura, texto numa linha so (2+2
      // quando 360/fonte grande, ver fileiraAcoesEstoque)
      java.util.List<Button> botoesGerais=new ArrayList<>();
      if(variantes.size()==1){
        final JSONObject v=variantes.get(0);
        final String marcaV=Logica.marcaPadrao(v.optString("marca",""));
        final String saborV=v.optString("sabor","");
        Button menos=botaoAcaoEstoque(rolos?"− 1 rolo":"− Usou");
        Button mais=botaoAcaoEstoque(rolos?"+ 1 rolo":"+ Repôs");
        menos.setOnClickListener(x->{
          estado.definirVarianteEstoque(nomeItem,marcaV,
            Math.max(0,v.optInt("tem")-1),-1,-1,saborV); mudou(); });
        mais.setOnClickListener(x->{
          estado.definirVarianteEstoque(nomeItem,marcaV,
            v.optInt("tem")+1,-1,-1,saborV); mudou(); });
        botoesGerais.add(menos); botoesGerais.add(mais);
      }
      Button addMarca=botaoAcaoEstoque("+ Marca");
      addMarca.setOnClickListener(v->dialogoVarianteEstoque(i,null));
      Button editarMeta=botaoAcaoEstoque("🎯 Meta e mínimo");
      editarMeta.setOnClickListener(v->dialogoEstoque(i));
      botoesGerais.add(addMarca); botoesGerais.add(editarMeta);
      Button excluirItem=botaoAcaoEstoque("🗑 Excluir");
      excluirItem.setTextColor(VERMELHO);
      excluirItem.setContentDescription("Excluir item do armário");
      excluirItem.setOnClickListener(v->confirmarExcluirItemEstoque(i));
      botoesGerais.add(excluirItem);
      detalhe.addView(fileiraAcoesEstoque(8,0,
        botoesGerais.toArray(new Button[0])));
      c.addView(detalhe);
    }
    c.setOnClickListener(v->{
      String chave=Logica.semAcento(nomeItem);
      if(estoqueAberto.contains(chave))estoqueAberto.remove(chave);
      else estoqueAberto.add(chave);
      desenhar(); });
    return c;
  }
  /** Excluir com confirmacao (Su: precisou e nao tinha; discreto,
      so no detalhe aberto, nunca a um toque na linha fechada). */
  void confirmarExcluirItemEstoque(final JSONObject i){
    confirmarExclusao("Excluir "+nome(i)+" do armário?",
      "Sai o item inteiro, com todas as marcas. "
      +"As listas e o histórico não mudam.",
      "Excluir",()->{
        if(estado.excluirItemEstoque(nome(i))){
          estoqueAberto.remove(Logica.semAcento(nome(i)));
          mudou(); toast(nome(i)+" saiu do armário 🗑"); }
        else toast("Não consegui excluir esse item"); }); }
  void confirmarExcluirVariante(final JSONObject item,final JSONObject v){
    String marcaV=Logica.marcaPadrao(v.optString("marca",""));
    String saborV=v.optString("sabor","");
    String rotulo=(marcaV.isEmpty()?"sem marca":marcaV)
      +(saborV.isEmpty()?"":" · "+saborV);
    confirmarExclusao("Excluir "+rotulo+" de "+nome(item)+"?",
      "Sai só essa marca do armário. As outras marcas ficam.",
      "Excluir",()->{
        estado.excluirVarianteEstoque(item.optString("nome"),
          v.optString("marca",""),v.optString("sabor",""));
        mudou(); toast(rotulo+" saiu do armário 🗑"); }); }
  /** Editar/adicionar uma variante (marca) do item agrupado. */
  void dialogoVarianteEstoque(final JSONObject item,final JSONObject variante){
    LinearLayout caixa=new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
    caixa.setPadding(dp(18),dp(8),dp(18),0);
    boolean rolosVar=Estado.estoqueEmRolos(item);
    final EditText campoTemV=campo(rolosVar?"Quantos rolos tem desta marca"
      :"Quantos tem desta marca","",InputType.TYPE_CLASS_NUMBER);
    if(variante!=null)campoTemV.setText(String.valueOf(variante.optInt("tem")));
    final EditText campoMarcaV=campoMarca(caixa,item.optString("nome"),
      variante==null?"":Logica.marcaPadrao(variante.optString("marca","")));
    caixa.addView(rotuloCampo(rolosVar?"Rolos desta marca"
      :"Quantos tem desta marca"));
    caixa.addView(campoTemV);
    boolean perfumadoVar=Logica.ehPerfumado(item.optString("nome",""),
      variante==null?"":variante.optString("marca",""));
    String valorVariante=variante==null?""
      :(!variante.optString("fragrancia","").isEmpty()
        ?variante.optString("fragrancia",""):variante.optString("sabor",""));
    final EditText campoSaborV=campo(perfumadoVar
      ?"Fragrância (ex.: Rosas Brancas e Avelã)":"Sabor (se tiver, ex.: limão)",
      valorVariante,InputType.TYPE_CLASS_TEXT);
    caixa.addView(rotuloCampo(perfumadoVar?"Fragrância":"Sabor (se tiver)"));
    caixa.addView(campoSaborV);
    long valorVarInicial=estado.valorEstoqueParaConfirmar(
      item.optString("nome"),
      variante==null?"":variante.optString("marca",""),0);
    final EditText campoValorV=campoDinheiro(
      "Valor pago cada — pode deixar vazio",valorVarInicial);
    caixa.addView(rotuloCampo("Valor pago cada (se tiver)"));
    caixa.addView(campoValorV);
    EditText nomeDummy=campo("Nome",nome(item),InputType.TYPE_CLASS_TEXT);
    String eanVarAtual=variante==null?"":eanDoItem(variante);
    if(eanVarAtual.isEmpty()&&variante!=null
        &&Logica.semAcento(Logica.marcaPadrao(variante.optString("marca","")))
          .equals(Logica.semAcento(Estado.marcaPreferida(item))))
      eanVarAtual=eanDoItem(item);
    final String[] codigoVar=linhaCodigoBarras(caixa,nomeDummy,
      campoMarcaV,null,eanVarAtual);
    AlertDialog.Builder b=new AlertDialog.Builder(this)
      .setTitle(variante==null?"🏷️ Nova marca — "+nome(item)
        :"🏷️ "+nome(item))
      .setView(caixa)
      .setPositiveButton("Salvar",(d,w)->{
        String marcaV=Logica.marcaPadrao(campoMarcaV.getText().toString());
        int temV=parseIntSeguro(campoTemV.getText().toString(),0);
        if(variante!=null&&!Logica.semAcento(
            Logica.marcaPadrao(variante.optString("marca","")))
            .equals(Logica.semAcento(marcaV)))
          estado.excluirVarianteEstoque(item.optString("nome"),
            variante.optString("marca",""),
            variante.optString("sabor",""));
        String saborSalvar=campoSaborV.getText().toString().trim();
        if(saborSalvar.isEmpty()&&codigoVar.length>2)
          saborSalvar=codigoVar[2];
        if(saborSalvar.isEmpty()&&variante!=null)
          saborSalvar=variante.optString("sabor","");
        JSONObject salvo=estado.definirVarianteEstoque(
          item.optString("nome"),marcaV,temV,-1,-1,saborSalvar);
        try{
          org.json.JSONArray vsSalvo=Estado.variantesEstoque(salvo);
          for(int k=0;k<vsSalvo.length();k++){
            JSONObject vv=vsSalvo.optJSONObject(k);
            if(vv!=null&&!vv.optBoolean("excluido")
                &&Logica.semAcento(Logica.marcaPadrao(
                  vv.optString("marca","")))
                  .equals(Logica.semAcento(marcaV))
                &&Logica.semAcento(vv.optString("sabor",""))
                  .equals(Logica.semAcento(saborSalvar))){
              if(Logica.eanValido(codigoVar[0]))
                vv.put("codigoBarras",codigoVar[0]);
              else if(codigoVar[0].isEmpty())vv.put("codigoBarras","");
              if(!saborSalvar.isEmpty()){
                vv.put("sabor",saborSalvar);
                if(perfumadoVar)vv.put("fragrancia",saborSalvar); }
              if(!codigoVar[1].isEmpty())
                vv.put("tamanhoEmbalagem",codigoVar[1]);
              vv.put("atualizadoEm",System.currentTimeMillis()); } }
          if(Logica.semAcento(marcaV).equals(
              Logica.semAcento(Estado.marcaPreferida(salvo)))){
            if(Logica.eanValido(codigoVar[0]))
              salvo.put("codigoBarras",codigoVar[0]);
            else if(codigoVar[0].isEmpty())salvo.put("codigoBarras",""); }
          salvo.put("atualizadoEm",System.currentTimeMillis());
        }catch(Exception e){}
        long valorVarSalvar=Logica.parsePrecoDigitado(
          campoValorV.getText().toString());
        if(valorVarSalvar>0)estado.registrarValorEstoque(
          item.optString("nome"),marcaV,valorVarSalvar,codigoVar[1]);
        estoqueAberto.add(Logica.semAcento(item.optString("nome")));
        mudou();
        toast("🗄 "+Logica.nomeComMarca(item.optString("nome"),marcaV)
          +": "+Estado.rotuloEstoque(salvo));
      })
      .setNegativeButton("Voltar",null);
    if(variante!=null)b.setNeutralButton("Excluir marca",(d,w)->
      confirmarExcluirVariante(item,variante));
    AlertDialog dlgVar=b.create(); dlgVar.show();
    encolherBotoesDialogo(dlgVar);
  }
  void dialogoCompreiPorPeso(final JSONObject f){
    dialogoCompreiCarrinho(f); }
  /** Confirmacao antes de salvar estoque falado (Su 17/12/2026):
      perguntar MARCA e VALOR, tudo editavel e podendo ficar em
      branco. Marca/valor so pre-preenchidos da fala ou do historico
      da mesma marca; cancelar nao mexe em nada ja conferido. */
  void confirmarEstoqueVoz(final Logica.Comando c,int metaInicial){
    maosLivres=false; pararEscuta();
    JSONObject existente=estado.acharEstoque(c.nome);
    LinearLayout caixa=new LinearLayout(this);
    caixa.setOrientation(LinearLayout.VERTICAL);
    caixa.setPadding(dp(18),dp(6),dp(18),dp(10));
    caixa.addView(texto("Confere antes de salvar. Marca e valor "
      +"podem ficar em branco.",15,CINZA,false));
    final EditText campoNome=campo("Nome do item",c.nome,
      InputType.TYPE_CLASS_TEXT);
    caixa.addView(rotuloCampo("Item")); caixa.addView(campoNome);
    final LinearLayout caixaSugConf=caixaAutocomplete(caixa);
    LinearLayout linhaQtdMeta=new LinearLayout(this);
    linhaQtdMeta.setOrientation(LinearLayout.HORIZONTAL);
    LinearLayout colQtd=new LinearLayout(this);
    colQtd.setOrientation(LinearLayout.VERTICAL);
    int qtdInicial=c.qtdInformada?Math.max(0,c.qtd)
      :(existente!=null?Estado.temTotalEstoque(existente):1);
    final EditText campoQtd=campo("Quantidade — vazio mantém a atual",
      String.valueOf(qtdInicial),InputType.TYPE_CLASS_NUMBER);
    colQtd.addView(rotuloCampo("Quantidade")); colQtd.addView(campoQtd);
    LinearLayout colMeta=new LinearLayout(this);
    colMeta.setOrientation(LinearLayout.VERTICAL);
    final EditText campoMeta=campo("Meta",
      String.valueOf(Math.max(0,metaInicial)),InputType.TYPE_CLASS_NUMBER);
    colMeta.addView(rotuloCampo("🎯 Meta")); colMeta.addView(campoMeta);
    linhaQtdMeta.addView(colQtd,new LinearLayout.LayoutParams(
      0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
    Space spQtdMeta=new Space(this);
    linhaQtdMeta.addView(spQtdMeta,new LinearLayout.LayoutParams(dp(10),1));
    linhaQtdMeta.addView(colMeta,new LinearLayout.LayoutParams(
      0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
    caixa.addView(linhaQtdMeta);
    final EditText campoMarca=campoMarca(caixa,c.nome,c.marca);
    long valorInicial=estado.valorEstoqueParaConfirmar(
      c.nome,c.marca,c.precoUnit);
    final EditText campoValor=campoDinheiro(
      "Valor pago cada — pode deixar vazio",valorInicial);
    caixa.addView(rotuloCampo("Valor pago cada (se tiver)"));
    caixa.addView(campoValor);
    String tamanhoInicial="";
    if(existente!=null)tamanhoInicial=
      existente.optString("tamanhoEmbalagem","");
    if(tamanhoInicial.isEmpty()){
      String[] tamNome=Logica.tamanhoEmbalagem(c.nome);
      if(Logica.tamanhoConhecido(tamNome))tamanhoInicial=tamNome[2]; }
    final EditText campoTamanho=campo("Tamanho (ex.: 500 g, 1 L)",
      tamanhoInicial,InputType.TYPE_CLASS_TEXT);
    caixa.addView(rotuloCampo("Tamanho (se tiver)"));
    caixa.addView(campoTamanho);
    boolean perfumado=Logica.ehPerfumado(c.nome,c.marca);
    String varianteInicial=!c.fragrancia.isEmpty()?c.fragrancia:c.sabor;
    final EditText campoVariante=campo(perfumado
      ?"Fragrância (ex.: Rosas Brancas e Avelã)":"Sabor (se tiver, ex.: limão)",
      varianteInicial,InputType.TYPE_CLASS_TEXT);
    caixa.addView(rotuloCampo(perfumado?"Fragrância":"Sabor (se tiver)"));
    caixa.addView(campoVariante);
    ligarAutocomplete(campoNome,caixaSugConf,sug->{
      campoNome.setText(sug.optString("nome",""));
      campoMarca.setText(sug.optString("marca",""));
      if(sug.optLong("valorCentavos")>0)
        campoValor.setText(precoTexto(sug.optLong("valorCentavos")));
      if(!sug.optString("tamanho","").isEmpty())
        campoTamanho.setText(sug.optString("tamanho",""));
      String varC=!sug.optString("fragrancia","").isEmpty()
        ?sug.optString("fragrancia",""):sug.optString("sabor","");
      if(!varC.isEmpty())campoVariante.setText(varC); });
    ScrollView rolagem=new ScrollView(this); rolagem.addView(caixa);
    AlertDialog dlg=new AlertDialog.Builder(this)
      .setTitle("🗄 Confirmar estoque")
      .setView(rolagem)
      .setPositiveButton("Salvar",null)
      .setNegativeButton("Cancelar",null)
      .create();
    if(dlg.getWindow()!=null)dlg.getWindow().setWindowAnimations(0);
    dlg.setOnShowListener(d->{
      encolherBotoesDialogo(dlg);
      dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
        String nomeSalvar=campoNome.getText().toString().trim();
        if(nomeSalvar.isEmpty()){ toast("Me diz o nome do item 🙂");
          campoNome.requestFocus(); return; }
        String[] nomeMarca=Logica.extrairMarca(nomeSalvar);
        String marcaSalvar=Logica.marcaPadrao(
          campoMarca.getText().toString());
        if(marcaSalvar.isEmpty())marcaSalvar=nomeMarca[1];
        String qtdTexto=campoQtd.getText().toString().trim();
        int qtdSalvar=qtdTexto.isEmpty()?qtdInicial
          :Math.max(0,parseIntSeguro(qtdTexto,qtdInicial));
        int metaSalvar=Math.max(0,parseIntSeguro(
          campoMeta.getText().toString(),metaInicial));
        long valorSalvar=Logica.parsePrecoDigitado(
          campoValor.getText().toString());
        String tamanhoSalvar=campoTamanho.getText().toString().trim();
        String varianteSalvar=campoVariante.getText().toString().trim();
        dlg.dismiss(); // fecha antes de redesenhar, sem fantasma
        JSONObject salvo;
        if(!marcaSalvar.isEmpty()){
          salvo=estado.definirVarianteEstoque(nomeMarca[0],marcaSalvar,
            qtdSalvar,metaSalvar,-1,varianteSalvar);
          estado.definirMarcaPreferida(nomeMarca[0],marcaSalvar);
        } else salvo=estado.definirEstoque(nomeMarca[0],qtdSalvar,
            metaSalvar,null);
        if(valorSalvar>0)estado.registrarValorEstoque(
          nomeMarca[0],marcaSalvar,valorSalvar,tamanhoSalvar);
        if(!tamanhoSalvar.isEmpty()&&salvo!=null){
          try{ if(salvo.optString("tamanhoEmbalagem","").isEmpty())
              salvo.put("tamanhoEmbalagem",tamanhoSalvar);
            salvo.put("atualizadoEm",System.currentTimeMillis());
          }catch(Exception e){} }
        ultimoItem=null;
        ultimoResumo="🗄 "+Logica.nomeComMarca(nomeMarca[0],marcaSalvar)
          +": "+Estado.rotuloEstoque(salvo)
          +(valorSalvar>0?" · "+Logica.fmt(valorSalvar)+" cada":"");
        tela="estoque"; mudou(); toast(ultimoResumo);
      });
    });
    dlg.show();
  }
  void dialogoEstoque(JSONObject existente){
    // Modal enxuto (Su 16/12/2026): so campos relevantes, sem textao.
    // Papel higienico: rolos/meta/pacote — nada de unidade nem peso.
    LinearLayout caixa=new LinearLayout(this);
    caixa.setOrientation(LinearLayout.VERTICAL);
    caixa.setPadding(dp(18),dp(6),dp(18),dp(10));
    boolean rolosEst=existente!=null&&Estado.estoqueEmRolos(existente);
    boolean porPesoAtual=existente!=null&&!rolosEst
      &&(Estado.estoquePorPeso(existente)
        ||estado.nomePorPeso(nome(existente)));
    final EditText campoNome=campo("Nome do item","",InputType.TYPE_CLASS_TEXT);
    final EditText campoTem=campo(rolosEst?"Rolos":"Tem","",
      InputType.TYPE_CLASS_NUMBER);
    final EditText campoMeta=campo(rolosEst?"Meta (rolos)":"Meta","",
      InputType.TYPE_CLASS_NUMBER);
    final EditText campoMinimo=campo(rolosEst?"Mínimo (rolos)":"Mínimo","",
      InputType.TYPE_CLASS_NUMBER);
    if(existente!=null){
      campoNome.setText(nome(existente));
      campoTem.setText(String.valueOf(Estado.temTotalEstoque(existente)));
      campoMeta.setText(String.valueOf(existente.optInt("meta")));
      campoMinimo.setText(String.valueOf(Estado.minimoEstoque(existente)));
    }
    caixa.addView(rotuloCampo("Nome")); caixa.addView(campoNome);
    final LinearLayout caixaSugEst=caixaAutocomplete(caixa);
    LinearLayout linhaTemMeta=new LinearLayout(this);
    linhaTemMeta.setOrientation(LinearLayout.HORIZONTAL);
    LinearLayout colTem=new LinearLayout(this);
    colTem.setOrientation(LinearLayout.VERTICAL);
    colTem.addView(rotuloCampo(rolosEst?"Tem (rolos)":"Tem no total"));
    colTem.addView(campoTem);
    LinearLayout colMeta=new LinearLayout(this);
    colMeta.setOrientation(LinearLayout.VERTICAL);
    colMeta.addView(rotuloCampo(rolosEst?"🎯 Meta (rolos)":"🎯 Meta (lista)"));
    colMeta.addView(campoMeta);
    LinearLayout colMin=new LinearLayout(this);
    colMin.setOrientation(LinearLayout.VERTICAL);
    colMin.addView(rotuloCampo(rolosEst?"⚠️ Mínimo (rolos)":"⚠️ Mínimo (alerta)"));
    colMin.addView(campoMinimo);
    linhaTemMeta.addView(colTem,new LinearLayout.LayoutParams(
      0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
    Space spTemMeta=new Space(this);
    linhaTemMeta.addView(spTemMeta,new LinearLayout.LayoutParams(dp(10),1));
    linhaTemMeta.addView(colMeta,new LinearLayout.LayoutParams(
      0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
    Space spMetaMin=new Space(this);
    linhaTemMeta.addView(spMetaMin,new LinearLayout.LayoutParams(dp(10),1));
    linhaTemMeta.addView(colMin,new LinearLayout.LayoutParams(
      0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
    caixa.addView(linhaTemMeta);
    final EditText campoRolosPacote=campo("12 ou 16","",
      InputType.TYPE_CLASS_NUMBER);
    if(rolosEst){ int rp=Estado.rolosPorPacote(existente);
      campoRolosPacote.setText(String.valueOf(rp>0?rp:12));
      caixa.addView(rotuloCampo("Rolos por pacote"));
      caixa.addView(campoRolosPacote); }
    final EditText campoMarcaEst=campoMarca(caixa,
      existente==null?"":nome(existente),
      existente==null?"":Estado.marcaPreferida(existente));
    long valorEstInicial=existente==null?0
      :estado.valorEstoqueParaConfirmar(nome(existente),
          Estado.marcaPreferida(existente),0);
    final EditText campoValorEst=campoDinheiro(
      "Valor pago cada — pode deixar vazio",valorEstInicial);
    caixa.addView(rotuloCampo("Valor pago cada (se tiver)"));
    caixa.addView(campoValorEst);
    caixa.addView(rotuloCampo("Categoria"));
    final Spinner catEst=seletorCategoria(existente==null?"Outros"
      :existente.optString("categoria","Outros"));
    caixa.addView(catEst);
    final Spinner unidadeEst;
    if(rolosEst)unidadeEst=null;
    else { caixa.addView(rotuloCampo("Unidade"));
      unidadeEst=seletorUnidade(existente==null?"un"
        :existente.optString("unidade","un"));
      caixa.addView(unidadeEst); }
    final CheckBox chkPorPeso;
    final EditText campoPesoEst;
    if(rolosEst){ chkPorPeso=null; campoPesoEst=null; }
    else {
      chkPorPeso=new CheckBox(this);
      chkPorPeso.setText("⚖️ Por peso");
      chkPorPeso.setTextSize(15);
      chkPorPeso.setChecked(porPesoAtual);
      chkPorPeso.setPadding(0,dp(8),0,0);
      caixa.addView(chkPorPeso);
      campoPesoEst=campo("Gramas em casa","",InputType.TYPE_CLASS_NUMBER);
      if(existente!=null&&Estado.pesoTotalEstoque(existente)>0)
        campoPesoEst.setText(String.valueOf(
          Estado.pesoTotalEstoque(existente)));
      final LinearLayout caixaPeso=new LinearLayout(this);
      caixaPeso.setOrientation(LinearLayout.VERTICAL);
      caixaPeso.addView(rotuloCampo("Peso em casa (gramas)"));
      caixaPeso.addView(campoPesoEst);
      caixaPeso.setVisibility(porPesoAtual?View.VISIBLE:View.GONE);
      chkPorPeso.setOnCheckedChangeListener((b,marcado)->
        caixaPeso.setVisibility(marcado?View.VISIBLE:View.GONE));
      caixa.addView(caixaPeso);
    }
    final String[] codigoEst=linhaCodigoBarras(caixa,campoNome,
      campoMarcaEst,catEst,existente==null?"":eanDoItem(existente));
    ligarAutocomplete(campoNome,caixaSugEst,sug->{
      campoNome.setText(sug.optString("nome",""));
      campoMarcaEst.setText(sug.optString("marca",""));
      catEst.setSelection(Estado.ordemCategoria(
        sug.optString("categoria","Outros")));
      if(sug.optLong("valorCentavos")>0)
        campoValorEst.setText(precoTexto(sug.optLong("valorCentavos")));
      if(!sug.optString("tamanho","").isEmpty())
        codigoEst[1]=sug.optString("tamanho","");
      if(codigoEst.length>2){
        String varE=!sug.optString("fragrancia","").isEmpty()
          ?sug.optString("fragrancia",""):sug.optString("sabor","");
        if(!varE.isEmpty())codigoEst[2]=varE; } });
    ScrollView rolagem=new ScrollView(this); rolagem.addView(caixa);
    AlertDialog dlgEst=new AlertDialog.Builder(this)
      .setTitle(existente==null?"🗄 Novo item":"🗄 Editar item")
      .setView(rolagem)
      .setPositiveButton("Salvar",null)
      .setNegativeButton("Voltar",null)
      .create();
    Runnable salvarEstoque=()->{
        String nome=campoNome.getText().toString().trim();
        int tem=parseIntSeguro(campoTem.getText().toString(),0);
        int meta=parseIntSeguro(campoMeta.getText().toString(),tem);
        String[] nomeMarcaE=Logica.extrairMarca(nome);
        String marcaE=Logica.marcaPadrao(campoMarcaEst.getText().toString());
        if(marcaE.isEmpty())marcaE=nomeMarcaE[1];
        // item novo entra no TIPO que ja existe (marca nova vira
        // variante, EAN na variante dela); editar mantem o caminho
        JSONObject salvo=existente==null
          ?estado.registrarProdutoEstoque(nomeMarcaE[0],marcaE,tem,meta,
              codigoEst[0],codigoEst[1],
              codigoEst.length>2?codigoEst[2]:"")
          :estado.definirEstoque(nomeMarcaE[0],tem,meta,null);
        String nomeSalvo=salvo.optString("nome",nomeMarcaE[0]);
        int minimoSalvar=parseIntSeguro(campoMinimo.getText().toString(),
          Estado.minimoPadrao(meta));
        estado.definirMinimoEstoque(nomeSalvo,
          Math.max(0,Math.min(minimoSalvar,meta)));
        estado.definirMarcaPreferida(nomeSalvo,marcaE);
        long valorEstSalvar=Logica.parsePrecoDigitado(
          campoValorEst.getText().toString());
        if(valorEstSalvar>0)estado.registrarValorEstoque(
          nomeSalvo,marcaE,valorEstSalvar,codigoEst[1]);
        if(chkPorPeso!=null)estado.definirPesoEstoque(nomeSalvo,
          Math.max(0,parseIntSeguro(campoPesoEst.getText().toString(),0)),
          chkPorPeso.isChecked());
        try{ salvo.put("categoria",String.valueOf(catEst.getSelectedItem()));
          if(unidadeEst!=null)salvo.put("unidade",Logica.unidadeValida(
            String.valueOf(unidadeEst.getSelectedItem())));
          if(rolosEst){ int rp=parseIntSeguro(
              campoRolosPacote.getText().toString(),12);
            if(rp>0)salvo.put("unidadesPorPacote",rp); }
          if(Logica.eanValido(codigoEst[0])){
            // EAN mora na variante da marca; no item so se ela e a
            // preferida (marca nova nao rouba o EAN do tipo)
            if(existente!=null||Logica.semAcento(marcaE).equals(
                Logica.semAcento(Estado.marcaPreferida(salvo))))
              salvo.put("codigoBarras",codigoEst[0]);
            if(!marcaE.isEmpty()){
              JSONObject varEan=Estado.acharVarianteEstoque(
                salvo,marcaE,Estado.saborItem(salvo));
              if(varEan==null)varEan=Estado.acharVarianteEstoque(
                salvo,marcaE,null);
              if(varEan==null){
                estado.definirVarianteEstoque(nomeSalvo,marcaE,0,-1);
                varEan=Estado.acharVarianteEstoque(salvo,marcaE,null); }
              if(varEan!=null){
                if(codigoEst.length>2&&!codigoEst[2].isEmpty()){
                  varEan.put("sabor",codigoEst[2]);
                  varEan.put("fragrancia",codigoEst[2]); }
                varEan.put("codigoBarras",codigoEst[0]);
                if(!codigoEst[1].isEmpty()
                    &&varEan.optString("tamanhoEmbalagem","").isEmpty())
                  varEan.put("tamanhoEmbalagem",codigoEst[1]); } } }
          else if(codigoEst[0].isEmpty()&&existente!=null)
            salvo.put("codigoBarras","");
          if(existente!=null&&!codigoEst[1].isEmpty())
            salvo.put("tamanhoEmbalagem",codigoEst[1]);
          salvo.put("atualizadoEm",System.currentTimeMillis()); }
        catch(Exception e){}
        mudou();
        toast("🗄 "+Logica.nomeComMarca(nomeMarcaE[0],marcaE)+": "
          +Estado.rotuloEstoque(salvo));
      };
    mostrarValidandoNome(dlgEst,campoNome,"Me diz o nome do item 🙂",
      salvarEstoque);
    dlgEst.getButton(AlertDialog.BUTTON_POSITIVE)
      .setOnClickListener(v->{
        if(campoNome.getText().toString().trim().isEmpty()){
          toast("Me diz o nome do item 🙂"); campoNome.requestFocus();
          return; }
        if(!codigoEst[0].isEmpty()&&!Logica.eanValido(codigoEst[0])){
          toast("EAN não fecha — confere os números.");
          return; }
        salvarEstoque.run(); dlgEst.dismiss(); });
  }
  static int parseIntSeguro(String s,int padrao){
    try{ return Integer.parseInt(s.trim()); }catch(Exception e){ return padrao; }
  }
  void desenharPreLista(){
    if(estado.preLista()!=null&&!"mensal".equals(estado.preLista().optString("fonte")))
      estado.gerarPreLista();
    final JSONObject pre=estado.preLista();
    if(pre==null){ tela="lista"; desenharLista(); return; }
    String mes=nomeMesChave(pre.optString("mes",""));
    conteudo.addView(textoApoio("Revisa item e quantidade."));
    JSONArray itensPre=pre.optJSONArray("itens");
    java.util.List<Integer> ordemPre=new java.util.ArrayList<>();
    if(itensPre!=null) for(int k=0;k<itensPre.length();k++) ordemPre.add(k);
    ordemPre.sort((x,y)->{ JSONObject a=itensPre.optJSONObject(x), b=itensPre.optJSONObject(y);
      int ca=Estado.ordemCategoria(a==null?"Outros":a.optString("categoria","Outros"));
      int cb=Estado.ordemCategoria(b==null?"Outros":b.optString("categoria","Outros"));
      if(ca!=cb)return Integer.compare(ca,cb);
      return nome(a).compareToIgnoreCase(nome(b)); });
    String catAtualPre="";
    for(int k:ordemPre){
      final int indice=k; final JSONObject pi=itensPre.optJSONObject(k);
      if(pi==null)continue;
      String catPre=pi.optString("categoria","Outros");
      if(!catPre.equals(catAtualPre)){ catAtualPre=catPre;
        conteudo.addView(tituloCategoria(catPre)); }
      LinearLayout c=new LinearLayout(this); c.setOrientation(LinearLayout.HORIZONTAL);
      c.setGravity(Gravity.CENTER_VERTICAL); aplicarCard(c);
      
      LinearLayout meio=new LinearLayout(this); meio.setOrientation(LinearLayout.VERTICAL);
      meio.addView(texto(nome(pi),TAM_NOME_ITEM,COR_TEXTO,true));
      if(pi.optInt("tem")>0)meio.addView(texto(
        "tem "+pi.optInt("tem")+" · meta "+pi.optInt("meta"),14,CINZA,false));
      c.addView(textoEmoji(nome(pi),catPre));
      c.addView(meio,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
      Button menos=botao("−",COR_SUAVE,COR_ESC); menos.setTextSize(20);
      TextView qtdTxt=texto(qtdFmt(pi.optInt("qtd",1)),19,COR_TEXTO,true);
      qtdTxt.setPadding(dp(10),0,dp(10),0);
      Button mais=botao("+",COR_SUAVE,COR_ESC); mais.setTextSize(20);
      menos.setOnClickListener(v->{ try{ pi.put("qtd",Math.max(1,pi.optInt("qtd",1)-1)); }
        catch(Exception e){} mudou(); });
      mais.setOnClickListener(v->{ try{ pi.put("qtd",pi.optInt("qtd",1)+1); }
        catch(Exception e){} mudou(); });
      TextView tirar=texto("✕",18,VERMELHO,true); tirar.setPadding(dp(12),dp(6),dp(2),dp(6));
      tirar.setOnClickListener(v->{ itensPre.remove(indice); mudou(); });
      c.addView(menos,new LinearLayout.LayoutParams(dpAltCard(ALT_BOTAO_LINHA),dpAltCard(ALT_BOTAO_LINHA)));
      c.addView(qtdTxt);
      c.addView(mais,new LinearLayout.LayoutParams(dpAltCard(ALT_BOTAO_LINHA),dpAltCard(ALT_BOTAO_LINHA)));
      c.addView(tirar);
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
      c.setLayoutParams(lp); conteudo.addView(c);
    }
    JSONArray cheios=pre.optJSONArray("cheios");
    if(cheios!=null&&cheios.length()>0){
      conteudo.addView(tituloCategoria("Já tem o bastante no armário"));
      for(int k=0;k<cheios.length();k++){ JSONObject pi=cheios.optJSONObject(k);
        if(pi==null)continue;
        LinearLayout c=new LinearLayout(this); c.setOrientation(LinearLayout.HORIZONTAL);
        c.setGravity(Gravity.CENTER_VERTICAL); aplicarCard(c);
        c.addView(texto("✓ "+nome(pi),TAM_NOME_ITEM,CINZA,true),
          new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        c.addView(texto("tem "+pi.optInt("tem")+" · meta "+pi.optInt("meta"),14,CINZA,false));
        c.setLayoutParams(margemCard()); conteudo.addView(c); } }
    Button adicionar=botaoDetalhe("+ Adicionar item");
    adicionar.setOnClickListener(v->{
      LinearLayout form=new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL);
      form.setPadding(dp(18),dp(8),dp(18),0);
      final EditText nome=campo("Nome do item","",InputType.TYPE_CLASS_TEXT); form.addView(nome);
      final LinearLayout caixaSugPre=caixaAutocomplete(form);
      ligarAutocomplete(nome,caixaSugPre,sug->
        nome.setText(sug.optString("nome","")));
      final EditText qtd=campo("Quantidade de sempre","1",InputType.TYPE_CLASS_NUMBER); form.addView(qtd);
      AlertDialog dlgPre=new AlertDialog.Builder(this).setTitle("📋 Item da pré-lista").setView(form)
        .setPositiveButton("Adicionar",null)
        .setNegativeButton("Cancelar",null).create();
      mostrarValidandoNome(dlgPre,nome,"Me diz o nome do item 🙂",()->{
          String n=nome.getText().toString().trim();
          int q=1; try{q=Math.max(1,Integer.parseInt(qtd.getText().toString()));}catch(Exception e){}
          try{ JSONObject item=new JSONObject(); item.put("nome",nomeTxt(n));
            item.put("categoria",Logica.categoriaSugerida(n)); item.put("qtd",q);
            pre.optJSONArray("itens").put(item); }catch(Exception e){}
          mudou(); }); });
    LinearLayout.LayoutParams lpAd=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.WRAP_CONTENT,dp(40));
    lpAd.topMargin=dp(10); conteudo.addView(adicionar,lpAd);
    Button usar=botaoPrimario("✓ Usar como lista de "+mes);
    usar.setOnClickListener(v->new AlertDialog.Builder(this)
      .setTitle("📋 Virar a lista de "+mes+"?")
      .setMessage("Substitui a lista mensal atual. O histórico não muda.")
      .setPositiveButton("Sim, usar essa lista",(d,w)->{
        int n=estado.aplicarPreLista(); tela="lista"; mudou();
        Toast.makeText(this,"Lista de "+mes+" pronta: "+n+" itens, sem valores ✓",
          Toast.LENGTH_LONG).show(); })
      .setNegativeButton("Ainda não",null).show());
    LinearLayout.LayoutParams lpU=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,dp(ALT_BOTAO));
    lpU.topMargin=dp(12); conteudo.addView(usar,lpU);
    Button voltar=botaoDetalhe("← Voltar");
    voltar.setOnClickListener(v->{ tela="lista"; desenhar(); });
    LinearLayout.LayoutParams lpV=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.WRAP_CONTENT,dp(40));
    lpV.topMargin=dp(10); conteudo.addView(voltar,lpV);
  }

  // ---------- receitas ----------

  // ---------- receitas: sugestoes + busca online (Su 17/12/2026) ----------
  // Nada salva sem ela tocar Cozinhar: sugestao/busca so mostra
  // tem/falta exato; Cozinhar salva em Minhas receitas
  // (preparo+fonte) e cria a lista da receita na Semanal.
  JSONArray ingredientesCruzados(String[] rotulos){
    JSONArray ings=new JSONArray();
    java.util.List<String> expandidos=new ArrayList<>();
    for(String rotulo:rotulos){
      // "Canela e acucar" sem quantidade: dois ingredientes, cada
      // um cruza com o estoque (acucar tem, canela falta)
      if(rotulo!=null&&!rotulo.trim().matches("^\\d.*")
          &&rotulo.toLowerCase().contains(" e ")){
        for(String parte:rotulo.split("(?i)\\s+e\\s+"))
          if(!parte.trim().isEmpty())expandidos.add(parte.trim());
      } else expandidos.add(rotulo); }
    for(String rotulo:expandidos){ String[] p=Logica.ingredienteReceita(rotulo);
      if(p[0].isEmpty())continue;
      JSONObject ing=new JSONObject();
      try{ ing.put("nome",p[0]); ing.put("qtd",Integer.parseInt(p[1]));
        ing.put("unidade",p[2]); ing.put("rotulo",p[3]);
        ing.put("tem",estado.temNoEstoque(p[0]));
      }catch(Exception e){}
      ings.put(ing); }
    return ings; }
  void cardSugestaoReceita(String nomeRec,String[] rotulos,
      String preparo,String fonte,String url){
    JSONArray ings=ingredientesCruzados(rotulos);
    LinearLayout c=new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
    aplicarCard(c); c.setPadding(0,dpCard(12),0,dpCard(12));
    c.addView(texto("🍳 "+nomeRec,19,COR_TEXTO,true));
    if(fonte!=null&&!fonte.isEmpty())
      c.addView(texto("Fonte: "+fonte,13,CINZA,false));
    int faltam=0;
    for(int k=0;k<ings.length();k++){ JSONObject ing=ings.optJSONObject(k);
      if(ing==null)continue; boolean tem=ing.optBoolean("tem");
      if(!tem)faltam++;
      String rot=ing.optString("rotulo",nome(ing));
      c.addView(texto((tem?"✅ tem  ":"🛒 falta  ")
        +Logica.emojiItem(nome(ing),Logica.categoriaSugerida(nome(ing)))
        +"  "+rot,15,tem?0xFF176B3A:COR_TEXTO,false)); }
    Button aceitar=botaoPrimario("👩‍🍳 Cozinhar");
    aceitar.setTextSize(16*escalaLetra()/Logica.LETRA_MEDIA);
    aceitar.setContentDescription("Cozinhar "+nomeRec
      +": cria a lista da receita so com o que falta");
    aceitar.setOnClickListener(v->{ int n=estado.cozinharReceita(
        nomeRec,ings,preparo,fonte,url);
      if(prefs!=null)prefs.edit()
        .putBoolean("minhas_receitas_abertas",true).apply();
      receitaBuscadaNome=null; receitaBuscadaRotulos=null;
      tela="falta"; ultimaLista="falta";
      mudou();
      Toast.makeText(this,"👩‍🍳 Lista da receita criada"
        +(n>0?" · "+plural(n,"faltante","faltantes")+" na Semanal"
          :" · você já tem tudo")
        +" · salva em Minhas receitas ❤️",
        Toast.LENGTH_LONG).show(); });
    LinearLayout.LayoutParams lpA=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,dp(50));
    lpA.topMargin=dp(10); c.addView(aceitar,lpA);
    TextView criaLista=textoApoio(
      "Cria a lista da receita só com o que falta");
    criaLista.setGravity(Gravity.CENTER);
    criaLista.setPadding(0,dp(6),0,0); c.addView(criaLista);
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,
      ViewGroup.LayoutParams.WRAP_CONTENT);
    lp.bottomMargin=dp(10); c.setLayoutParams(lp); conteudo.addView(c); }
  /** Busca receita direto do celular (IP dela, igual SEFAZ): site
      de receitas bloqueia servidor, mas abre no aparelho. Le o
      schema.org/Recipe da pagina, com fonte. Worker e reserva. */
  JSONObject receitaDiretaCelular(String busca){
    try{
      String[] site=Logica.siteReceita(busca);
      String prato=site[0], dominio=site[1];
      java.util.List<String> links=new ArrayList<>();
      if(dominio.isEmpty()||"tudogostoso.com.br".equals(dominio)){
        String htmlBusca=baixarTexto(
          "https://www.tudogostoso.com.br/busca?q="
          +java.net.URLEncoder.encode(prato,"UTF-8"));
        if(htmlBusca!=null){
          java.util.regex.Matcher m=java.util.regex.Pattern.compile(
            "href=\"(https://www\\.tudogostoso\\.com\\.br/receita/[^\"]+)\"")
            .matcher(htmlBusca);
          while(m.find()&&links.size()<3)
            if(!links.contains(m.group(1)))links.add(m.group(1)); } }
      if(!dominio.isEmpty()&&links.isEmpty()){
        // igual Google: site:dominio prato, so link daquele site
        String q="site:"+dominio+" receita "+prato;
        String htmlBusca=baixarTexto(
          "https://html.duckduckgo.com/html/?q="
          +java.net.URLEncoder.encode(q,"UTF-8"));
        if(htmlBusca!=null){
          java.util.regex.Matcher m=java.util.regex.Pattern.compile(
            "uddg=([^&\"']+)").matcher(htmlBusca);
          while(m.find()&&links.size()<4){
            try{ String link=java.net.URLDecoder.decode(
                m.group(1),"UTF-8");
              if(Logica.linkDoDominio(link,dominio)
                  &&!links.contains(link))
                links.add(link); }catch(Exception e){} } } }
      for(String link:links){
        String pagina=baixarTexto(link);
        if(pagina==null)continue;
        java.util.regex.Matcher mj=java.util.regex.Pattern.compile(
          "<script[^>]+application/ld\\+json[^>]*>([\\s\\S]*?)</script>")
          .matcher(pagina);
        while(mj.find()){
          try{ JSONObject d=new JSONObject(mj.group(1).trim());
            // @graph: procura Recipe dentro
            java.util.List<JSONObject> fila=new ArrayList<>();
            fila.add(d);
            JSONArray grafo=d.optJSONArray("@graph");
            if(grafo!=null)for(int k=0;k<grafo.length();k++){
              JSONObject g=grafo.optJSONObject(k);
              if(g!=null)fila.add(g); }
            for(JSONObject rec:fila){
              if(!rec.optString("@type").toLowerCase()
                  .contains("recipe"))continue;
              JSONArray ings=rec.optJSONArray("recipeIngredient");
              if(ings==null||ings.length()<2)continue;
              StringBuilder preparo=new StringBuilder();
              Object inst=rec.opt("recipeInstructions");
              if(inst instanceof JSONArray){
                JSONArray arr=(JSONArray)inst;
                for(int k=0;k<arr.length();k++){
                  Object passo=arr.opt(k);
                  String t=passo instanceof JSONObject
                    ?((JSONObject)passo).optString("text")
                    :String.valueOf(passo);
                  if(!t.trim().isEmpty()){
                    if(preparo.length()>0)preparo.append("\n");
                    preparo.append(t.trim()); } }
              } else if(inst!=null)
                preparo.append(String.valueOf(inst));
              JSONObject r=new JSONObject();
              r.put("nome",rec.optString("name",prato));
              r.put("ingredientes",ings);
              r.put("preparo",preparo.toString());
              r.put("fonte",site[2].isEmpty()
                ?"tudogostoso.com.br":site[2]+" · "+dominio);
              r.put("url",link);
              return r; }
          }catch(Exception e){}
        }
      }
    }catch(Exception e){}
    return null; }
  String baixarTexto(String url){
    try{ HttpURLConnection con=(HttpURLConnection)
        new URL(url).openConnection();
      con.setConnectTimeout(10000); con.setReadTimeout(20000);
      con.setRequestProperty("User-Agent",
        "Mozilla/5.0 (Linux; Android 14) AnotaAi");
      con.setRequestProperty("Accept-Language","pt-BR,pt;q=0.9");
      if(con.getResponseCode()<200||con.getResponseCode()>=300)
        return null;
      return ler(con.getInputStream());
    }catch(Exception e){ return null; } }
  void buscarReceitaOnline(String prato){
    if(Config.ENDPOINT.isEmpty()){ toast("Sem internet pra buscar receita"); return; }
    toast("Buscando receita de "+prato+"…");
    new Thread(()->{ try{
      // rota nova mora no Worker direto (proxy do Pages ainda
      // nao conhece /receita); token continua exigido la
      String u="https://anota-ai-su.ominira-atelie.workers.dev/receita?q="
        +java.net.URLEncoder.encode(prato,"UTF-8");
      HttpURLConnection con=(HttpURLConnection)new URL(u).openConnection();
      con.setConnectTimeout(10000); con.setReadTimeout(30000);
      con.setRequestProperty("Authorization","Bearer "+Config.TOKEN);
      int cod=con.getResponseCode();
      String corpo=ler(cod>=200&&cod<300?con.getInputStream()
        :con.getErrorStream());
      JSONObject r=new JSONObject(corpo==null?"{}":corpo);
      String[] sitePedido=Logica.siteReceita(prato);
      boolean fonteErrada=cod>=200&&cod<300
        &&r.optJSONArray("ingredientes")!=null
        &&!sitePedido[1].isEmpty()
        &&!Logica.linkDoDominio(r.optString("url",""),sitePedido[1]);
      if(fonteErrada||!(cod>=200&&cod<300
          &&r.optJSONArray("ingredientes")!=null)){
        JSONObject direta=receitaDiretaCelular(prato);
        if(direta!=null){ r=direta; cod=200; }
        else if(fonteErrada){ cod=404; r=new JSONObject();
          try{ r.put("erro","Não achei essa receita na "
            +sitePedido[2]+" — não vou trocar a fonte"); }
          catch(Exception e){} } }
      final JSONObject rf=r; final int codf=cod;
      handler.post(()->{
        if(codf>=200&&codf<300&&rf.optJSONArray("ingredientes")!=null){
          JSONArray arr=rf.optJSONArray("ingredientes");
          String[] rotulos=new String[arr.length()];
          for(int k=0;k<arr.length();k++)rotulos[k]=arr.optString(k);
          String nomeRec=rf.optString("nome",prato);
          // mostra no topo das Receitas pra ela aceitar ou nao
          receitaBuscadaNome=nomeRec; receitaBuscadaRotulos=rotulos;
          receitaBuscadaPreparo=rf.optString("preparo","");
          receitaBuscadaFonte=rf.optString("fonte","");
          receitaBuscadaUrl=rf.optString("url","");
          tela="receitas"; desenhar();
        } else toast(rf.optString("erro",
          "Não achei essa receita online")); });
    }catch(Exception e){ handler.post(()->
      toast("Não consegui buscar a receita — confere a internet")); }
    }).start(); }
  String receitaBuscadaNome=null,receitaBuscadaPreparo="",
    receitaBuscadaFonte="",receitaBuscadaUrl="";
  String[] receitaBuscadaRotulos=null;
  void topoReceitas(){
    // buscar prato online (ex.: pudim de leite condensado)
    LinearLayout linha=new LinearLayout(this);
    linha.setOrientation(LinearLayout.HORIZONTAL);
    linha.setGravity(Gravity.CENTER_VERTICAL);
    linha.setBackgroundColor(Color.WHITE);
    final EditText campoPrato=campo("🔎 bolo de fubá Panelinha","",
      InputType.TYPE_CLASS_TEXT);
    campoPrato.setSingleLine(true);
    linha.addView(campoPrato,new LinearLayout.LayoutParams(
      0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
    Button buscar=botaoPrimario("Buscar");
    buscar.setTextSize(15*escalaLetra()/Logica.LETRA_MEDIA);
    buscar.setOnClickListener(v->{ String q=campoPrato.getText()
        .toString().trim();
      if(q.isEmpty()){ toast("Me diz o prato 🙂"); return; }
      buscarReceitaOnline(q); });
    LinearLayout.LayoutParams lpB=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.WRAP_CONTENT,dp(50));
    lpB.leftMargin=dp(8); linha.addView(buscar,lpB);
    conteudo.addView(linha);
    conteudo.addView(textoApoio(
      "Prato + site: Panelinha, TudoGostoso, Mais Gostoso…"));
    Button fotoReceita=botaoSecundario("📷 Foto/print da receita");
    fotoReceita.setTextSize(15*escalaLetra()/Logica.LETRA_MEDIA);
    fotoReceita.setContentDescription(
      "Adicionar receita por foto ou print, lendo no aparelho");
    fotoReceita.setOnClickListener(v->escolherFotoReceita());
    LinearLayout.LayoutParams lpFotoRec=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,dp(50));
    lpFotoRec.topMargin=dp(8); conteudo.addView(fotoReceita,lpFotoRec);
    conteudo.addView(textoApoio(
      "Foto não fica no celular nem vai pra galeria. "
      +"Você confere e edita antes de salvar."));
    if(receitaBuscadaNome!=null&&receitaBuscadaRotulos!=null){
      conteudo.addView(texto("🔎 Receita encontrada",
        17,COR_ESC,true));
      cardSugestaoReceita(receitaBuscadaNome,receitaBuscadaRotulos,
        receitaBuscadaPreparo,receitaBuscadaFonte,receitaBuscadaUrl);
    }
    // sugestoes populares ordenadas pelo que ela ja tem no estoque
    String[][] populares={
      {"Bife à parmegiana","500 g de bife","200 g de queijo mussarela",
       "1 lata de molho de tomate","1 xícara de farinha de rosca","2 ovos"},
      {"Pudim de leite condensado","1 lata de leite condensado",
       "1 lata de leite","3 ovos","1 xícara de açúcar"},
      {"Bolo de cenoura","3 cenouras","4 ovos","2 xícaras de açúcar",
       "2 xícaras de farinha de trigo","1 xícara de óleo",
       "1 colher de fermento em pó"},
      {"Strogonoff de frango","500 g de peito de frango",
       "1 caixa de creme de leite","1 lata de molho de tomate",
       "1 cebola","2 dentes de alho"},
      {"Lasanha de carne moída","500 g de carne moída",
       "1 pacote de massa de lasanha","300 g de queijo mussarela",
       "300 g de presunto","1 lata de molho de tomate"},
      {"Panqueca de carne","2 xícaras de farinha de trigo","2 ovos",
       "1 xícara de leite","500 g de carne moída"},
      {"Arroz carreteiro","2 xícaras de arroz","300 g de carne seca",
       "1 cebola","2 dentes de alho","1 tomate"}};
    java.util.List<String[]> ordenadas=new ArrayList<>(
      java.util.Arrays.asList(populares));
    ordenadas.sort((a,b)->Integer.compare(
      contarTemEstoque(b),contarTemEstoque(a)));
    conteudo.addView(cabecalhoRecolhivel("✨ Sugestões pelo seu estoque",
      "sugestoes_receitas_ocultas",false));
    if(recolhidoPref("sugestoes_receitas_ocultas",false)){
      conteudo.addView(cabecalhoMinhasReceitas()); return; }
    conteudo.addView(textoApoio(
      "Nada salva sem você tocar Cozinhar. Cozinhar guarda em "
      +"Minhas receitas e cria a lista da receita na Semanal."));
    int mostradas=0;
    for(String[] sug:ordenadas){
      boolean jaTem=false;
      JSONArray recs=estado.receitas();
      for(int k=0;k<recs.length();k++){ JSONObject r=recs.optJSONObject(k);
        if(r!=null&&!r.optBoolean("excluido")&&!r.optBoolean("exemplo")
          &&Logica.semAcento(r.optString("nome"))
            .equals(Logica.semAcento(sug[0])))jaTem=true; }
      if(jaTem)continue;
      String[] rotulos=java.util.Arrays.copyOfRange(sug,1,sug.length);
      cardSugestaoReceita(sug[0],rotulos,"","","");
      if(++mostradas>=3)break; }
    conteudo.addView(cabecalhoMinhasReceitas());
  }
  boolean recolhidoPref(String chave,boolean padrao){
    return prefs!=null&&prefs.getBoolean(chave,padrao); }
  /** Cabecalho recolhivel com setinha (Su: Receitas oculto pra nao
      ocupar a tela toda). Toque alterna, escolha gravada. */
  View cabecalhoRecolhivel(final String titulo,final String chave,
      boolean padraoOculto){
    boolean oculto=recolhidoPref(chave,padraoOculto);
    LinearLayout linha=new LinearLayout(this);
    linha.setOrientation(LinearLayout.HORIZONTAL);
    linha.setGravity(Gravity.CENTER_VERTICAL);
    linha.setPadding(0,dp(12),0,dp(4));
    linha.addView(texto(titulo,17,COR_ESC,true),
      new LinearLayout.LayoutParams(0,
        ViewGroup.LayoutParams.WRAP_CONTENT,1));
    TextView seta=textoPrevia(oculto?"▸":"▾",20,COR_CAT,true);
    seta.setGravity(Gravity.CENTER);
    seta.setContentDescription((oculto?"Mostrar ":"Ocultar ")+titulo);
    linha.addView(seta,new LinearLayout.LayoutParams(dp(44),dp(44)));
    linha.setClickable(true);
    linha.setOnClickListener(v->{ if(prefs!=null)prefs.edit()
      .putBoolean(chave,!oculto).apply(); desenhar(); });
    return linha; }
  View cabecalhoMinhasReceitas(){
    // subaba: fechada por padrao igual a previa, abre as salvas
    boolean abertas=recolhidoPref("minhas_receitas_abertas",false);
    LinearLayout caixa=new LinearLayout(this);
    caixa.setOrientation(LinearLayout.VERTICAL);
    LinearLayout linha=new LinearLayout(this);
    linha.setOrientation(LinearLayout.HORIZONTAL);
    linha.setGravity(Gravity.CENTER_VERTICAL);
    linha.setPadding(0,dp(12),0,0);
    linha.addView(texto("❤️ Minhas receitas",17,COR_ESC,true),
      new LinearLayout.LayoutParams(0,
        ViewGroup.LayoutParams.WRAP_CONTENT,1));
    TextView seta=textoPrevia(abertas?"▾":"▸",20,COR_CAT,true);
    seta.setGravity(Gravity.CENTER);
    seta.setContentDescription(abertas
      ?"Ocultar Minhas receitas":"Mostrar Minhas receitas");
    linha.addView(seta,new LinearLayout.LayoutParams(dp(44),dp(44)));
    linha.setClickable(true);
    linha.setOnClickListener(v->{ if(prefs!=null)prefs.edit()
      .putBoolean("minhas_receitas_abertas",!abertas).apply();
      desenhar(); });
    caixa.addView(linha);
    caixa.addView(textoApoio("modo de preparo salvo"));
    return caixa; }
  int contarTemEstoque(String[] sug){
    int n=0;
    for(int k=1;k<sug.length;k++)
      if(estado.temNoEstoque(Logica.ingredienteReceita(sug[k])[0]))n++;
    return n; }
  /** Receita por foto/print (Su): camera propria ou print que ja
      esta no celular; OCR no aparelho le ingredientes e preparo,
      ela confere/edita, Cozinhar cria lista separada e salva em
      Minhas receitas. Cancelar descarta, foto fora da galeria. */
  void escolherFotoReceita(){
    new AlertDialog.Builder(this).setTitle("📷 Receita por foto/print")
      .setMessage("Tira foto da receita ou escolhe um print. "
        +"Leio no aparelho e você confere antes de salvar. "
        +"A foto não fica no celular nem vai pra galeria.")
      .setPositiveButton("📸 Tirar foto",(d,w)->pedirCameraReceita())
      .setNeutralButton("🖼 Escolher print",(d,w)->{
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("image/*"); i.addCategory(Intent.CATEGORY_OPENABLE);
        try{ startActivityForResult(i,50); }
        catch(Exception e){ toast("Não achei a galeria neste celular."); } })
      .setNegativeButton("Cancelar",null).show(); }
  void pedirCameraReceita(){
    if(checkSelfPermission(Manifest.permission.CAMERA)
        !=PackageManager.PERMISSION_GRANTED){
      new AlertDialog.Builder(this).setTitle("📷 Câmera")
        .setMessage("Pra ler a receita da foto, o app precisa da "
          +"câmera. A foto não fica no celular nem vai pra galeria.")
        .setPositiveButton("Permitir",(d,w)->requestPermissions(
          new String[]{Manifest.permission.CAMERA},13))
        .setNegativeButton("Agora não",null).show();
      return; }
    Intent i=new Intent(this,QrActivity.class);
    i.putExtra("modo","receita");
    startActivityForResult(i,49); }
  void confirmarReceitaFoto(String textoOcr){
    String[] lida=Logica.receitaDeTextoOcr(textoOcr==null?"":textoOcr);
    LinearLayout form=new LinearLayout(this);
    form.setOrientation(LinearLayout.VERTICAL);
    form.setPadding(dp(18),dp(8),dp(18),0);
    form.addView(texto("Li da foto/print. Confere e edita — "
      +"nada salva sem você tocar Cozinhar ou Salvar.",15,CINZA,false));
    final EditText nome=campo("Nome da receita",lida[0],
      InputType.TYPE_CLASS_TEXT);
    form.addView(rotuloCampo("Nome da receita")); form.addView(nome);
    final EditText ingredientes=campo("Ingredientes, um por linha",
      lida[1],InputType.TYPE_CLASS_TEXT
        |InputType.TYPE_TEXT_FLAG_MULTI_LINE);
    ingredientes.setMinLines(5);
    form.addView(rotuloCampo("Ingredientes, um por linha"));
    form.addView(ingredientes);
    final EditText preparo=campo("Modo de preparo",lida[2],
      InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
    preparo.setMinLines(5);
    form.addView(rotuloCampo("Modo de preparo")); form.addView(preparo);
    ScrollView rol=new ScrollView(this); rol.addView(form);
    java.util.function.Consumer<Boolean> salvar=cozinhar->{
      String n=nome.getText().toString().trim();
      if(n.isEmpty()){ toast("Me diz o nome da receita 🙂"); return; }
      java.util.List<String> linhas=new ArrayList<>();
      for(String linha:ingredientes.getText().toString().split("\n"))
        if(!linha.trim().isEmpty())linhas.add(linha.trim());
      JSONArray ings=ingredientesCruzados(
        linhas.toArray(new String[0]));
      int falt=estado.salvarReceitaCompleta(n,ings,
        preparo.getText().toString().trim(),"Foto/print da Su","",
        cozinhar);
      if(prefs!=null)prefs.edit()
        .putBoolean("minhas_receitas_abertas",true).apply();
      tela="receitas"; mudou();
      toast(cozinhar
        ?"👩‍🍳 Lista da receita criada"
          +(falt>0?" · "+plural(falt,"faltante","faltantes")
            +" na Semanal":" · você já tem tudo")
          +" · salva em Minhas receitas ❤️"
        :"❤️ Receita salva em Minhas receitas"); };
    AlertDialog dlg=new AlertDialog.Builder(this)
      .setTitle("🍳 Conferir receita da foto").setView(rol)
      .setPositiveButton("👩‍🍳 Cozinhar",null)
      .setNeutralButton("❤️ Só salvar",null)
      .setNegativeButton("Cancelar — descarta a foto",null).create();
    dlg.setOnShowListener(d->{
      dlg.getButton(AlertDialog.BUTTON_POSITIVE)
        .setOnClickListener(v->{ if(nome.getText().toString()
            .trim().isEmpty()){ toast("Me diz o nome da receita 🙂");
            nome.requestFocus(); return; }
          salvar.accept(true); dlg.dismiss(); });
      dlg.getButton(AlertDialog.BUTTON_NEUTRAL)
        .setOnClickListener(v->{ if(nome.getText().toString()
            .trim().isEmpty()){ toast("Me diz o nome da receita 🙂");
            nome.requestFocus(); return; }
          salvar.accept(false); dlg.dismiss(); }); });
    dlg.show(); }
  void desenharReceitas(){
    topoReceitas();
    if(!recolhidoPref("minhas_receitas_abertas",false))return;
    JSONArray recs=estado.receitas(); boolean alguma=false;
    for(int k=0;k<recs.length();k++){ final JSONObject rec=recs.optJSONObject(k);
      if(rec==null||rec.optBoolean("excluido"))continue; alguma=true;
      LinearLayout c=new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
      aplicarCard(c);
      c.setPadding(0,dpCard(12),0,dpCard(12));
      c.addView(texto("🍳 "+nome(rec)
        +(rec.optBoolean("exemplo")?"  ·  exemplo":""),19,COR_TEXTO,true));
      if(!rec.optString("pasta").isEmpty()
          ||!rec.optString("fonte").isEmpty())
        c.addView(texto("❤️ "+rec.optString("pasta","Minhas receitas")
          +(rec.optString("fonte").isEmpty()?""
            :" · fonte: "+rec.optString("fonte")),13,CINZA,false));
      JSONArray ings=rec.optJSONArray("ingredientes");
      if(ings==null||ings.length()==0)
        c.addView(texto("Sem ingredientes ainda.",15,CINZA,false));
      else for(int j=0;j<ings.length();j++){ final JSONObject ing=ings.optJSONObject(j);
        if(ing==null)continue;
        final CheckBox caixa=new CheckBox(this);
        caixa.setText(Logica.emojiItem(nome(ing),
          Logica.categoriaSugerida(nome(ing)))+"  "+nome(ing));
        caixa.setTextSize(16*escalaLetra()); caixa.setChecked(ing.optBoolean("tem"));
        caixa.setMinHeight(dp(44));
        caixa.setOnCheckedChangeListener((b,marcado)->{ try{
          ing.put("tem",marcado); rec.put("atualizadoEm",System.currentTimeMillis());
          }catch(Exception e){} mudou(); });
        c.addView(caixa); }
      LinearLayout linha=new LinearLayout(this); linha.setOrientation(LinearLayout.HORIZONTAL);
      linha.setPadding(0,dp(10),0,0);
      Button jogar=botaoAcaoEstoque("👩‍🍳 Cozinhar");
      jogar.setOnClickListener(v->{ int n=estado.jogarFaltasReceita(rec);
        tela="falta"; ultimaLista="falta"; mudou();
        Toast.makeText(this,n==0?"Nada faltando pra essa receita 🎉"
          :"👩‍🍳 Lista da receita · "+nome(rec)+" · "
            +plural(n,"faltante","faltantes")+" na Semanal",Toast.LENGTH_LONG).show(); });
      Button editar=botaoAcaoEstoque("✏️ Editar marca");
      editar.setOnClickListener(v->editarReceita(rec));
      Button excluir=botaoAcaoEstoque("🗑 Excluir"); excluir.setTextColor(VERMELHO);
      excluir.setOnClickListener(v->new AlertDialog.Builder(this)
        .setTitle("🗑 Excluir receita?")
        .setMessage("Excluir “"+nome(rec)+"”?")
        .setPositiveButton("Excluir",(d,w)->{ estado.excluirReceita(rec); mudou();
          Toast.makeText(this,"Receita excluída",Toast.LENGTH_SHORT).show(); })
        .setNegativeButton("Cancelar",null).show());
      fileiraUmaLinha(linha,jogar,editar,excluir);
      c.addView(linha);
      if(!rec.optString("preparo").isEmpty()){
        TextView prep=texto("👩‍🍳 Modo de preparo\n"
          +rec.optString("preparo"),14.5f,COR_TEXTO,false);
        prep.setPadding(0,dp(10),0,0); c.addView(prep); }
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
      c.setLayoutParams(lp); conteudo.addView(c); }
    if(!alguma){ LinearLayout vazio=colunaCard();
      vazio.addView(texto("🍳 Nenhuma receita ainda",19,COR_ESC,true));
      TextView subV=textoApoio("Fala ou toca no + pra anotar.");
      subV.setPadding(0,dp(4),0,0); vazio.addView(subV); conteudo.addView(vazio); }
  }
  void editarReceita(final JSONObject rec){
    LinearLayout form=new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL);
    form.setPadding(dp(18),dp(8),dp(18),0);
    final EditText nome=campo("Nome da receita",
      rec==null?"":nome(rec),InputType.TYPE_CLASS_TEXT);
    form.addView(rotuloCampo("Nome da receita")); form.addView(nome);
    StringBuilder atuais=new StringBuilder();
    if(rec!=null&&rec.optJSONArray("ingredientes")!=null){
      JSONArray ings=rec.optJSONArray("ingredientes");
      for(int k=0;k<ings.length();k++){ JSONObject ing=ings.optJSONObject(k);
        if(ing!=null){ if(atuais.length()>0)atuais.append("\n"); atuais.append(nome(ing)); } } }
    final EditText ingredientes=campo("Ingredientes, um por linha",atuais.toString(),
      InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
    ingredientes.setMinLines(4);
    form.addView(rotuloCampo("Ingredientes, um por linha"));
    form.addView(ingredientes);
    final LinearLayout caixaSugRec=caixaAutocomplete(form);
    ligarAutocomplete(ingredientes,caixaSugRec,
      textoIng->{ String[] linhas=textoIng.split("\n",-1);
        return linhas[linhas.length-1]; },
      sug->{ String atual=ingredientes.getText().toString();
        int corte=atual.lastIndexOf('\n');
        String nomeIng=sug.optString("nome","");
        if(!sug.optString("sabor","").isEmpty()
            &&!Logica.semAcento(nomeIng).contains(
              Logica.semAcento(sug.optString("sabor",""))))
          nomeIng=nomeIng+" "+sug.optString("sabor","");
        ingredientes.setText((corte>=0?atual.substring(0,corte+1):"")
          +nomeIng); });
    Runnable salvarReceita=()->{
        String n=nome.getText().toString().trim();
        List<String> lista=new ArrayList<>();
        for(String linha:ingredientes.getText().toString().split("[\\n,;]"))
          if(!linha.trim().isEmpty())lista.add(linha.trim());
        if(rec==null) estado.adicionarReceita(n,lista);
        else { try{ rec.put("nome",nomeTxt(n)); rec.put("exemplo",false);
            Map<String,Boolean> temAntes=new HashMap<>();
            JSONArray velhos=rec.optJSONArray("ingredientes");
            if(velhos!=null) for(int k=0;k<velhos.length();k++){ JSONObject ing=velhos.optJSONObject(k);
              if(ing!=null)temAntes.put(Logica.semAcento(ing.optString("nome")),ing.optBoolean("tem")); }
            JSONArray novos=new JSONArray();
            for(String nomeIng:lista){ JSONObject ing=new JSONObject();
              ing.put("nome",nomeTxt(nomeIng)); ing.put("qtd",1);
              ing.put("tem",temAntes.getOrDefault(Logica.semAcento(nomeIng),false));
              novos.put(ing); }
            rec.put("ingredientes",novos);
            rec.put("atualizadoEm",System.currentTimeMillis());
          }catch(Exception e){} }
        mudou(); };
    AlertDialog.Builder b=new AlertDialog.Builder(this)
      .setTitle(rec==null?"🍳 Nova receita":"🍳 Editar receita").setView(form)
      .setPositiveButton("Salvar",null)
      .setNegativeButton("Cancelar",null);
    if(rec!=null) b.setNeutralButton("Excluir receita",(d,w)->{
      estado.excluirReceita(rec); mudou(); });
    mostrarValidandoNome(b.create(),nome,"Me diz o nome da receita 🙂",salvarReceita);
  }

  // ---------- QR do cupom (NFC-e) ----------
  Button botaoQr(){
    Button b=botao("📷 Ler QR do cupom",COR,Color.WHITE);
    GradientDrawable grad=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
      new int[]{CEU_CLARO,CEU_ESCURO}); grad.setCornerRadius(dp(16)); b.setBackground(grad);
    b.setOnClickListener(v->abrirLeitorQr());
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,dp(ALT_BOTAO));
    lp.topMargin=dp(2); lp.bottomMargin=dp(8); b.setLayoutParams(lp);
    return b;
  }
  void abrirLeitorQr(){
    // Su: teve que clicar em "ler codigo" — tocar Ler QR ja abre a
    // camera lendo sozinha; Galeria/Chave sao reserva DENTRO da camera
    if(!"qr".equals(tela))telaAntesNota=tela;
    pedirCamera();
  }
  void pedirCamera(){
    if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){
      new AlertDialog.Builder(this).setTitle("📷 Câmera")
        .setMessage("Só uso a câmera quando você toca em Ler QR. Não guardo foto.")
        .setPositiveButton("Permitir",(d,w)->requestPermissions(
          new String[]{Manifest.permission.CAMERA},8))
        .setNegativeButton("Agora não",null).show();
      return; }
    startActivityForResult(new Intent(this,QrActivity.class),41);
  }
  void pedirCameraCupom(){
    if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){
      new AlertDialog.Builder(this).setTitle("📸 Câmera")
        .setMessage("A foto do cupom é comprimida e apagada depois de lida.")
        .setPositiveButton("Permitir",(d,w)->requestPermissions(
          new String[]{Manifest.permission.CAMERA},10))
        .setNegativeButton("Agora não",null).show();
      return; }
    Intent i=new Intent(this,QrActivity.class);
    i.putExtra("modo","cupom");
    startActivityForResult(i,46);
  }
  void pedirCameraEtiqueta(){
    try{ new File(getCacheDir(),"foto-etiqueta.jpg").delete(); }
    catch(Exception e){}
    if(checkSelfPermission(Manifest.permission.CAMERA)
        !=PackageManager.PERMISSION_GRANTED){
      new AlertDialog.Builder(this).setTitle("🏷️ Etiqueta da gôndola")
        .setMessage("Pra ler nome e preço da etiqueta, o app precisa "
          +"da câmera. A foto não fica no celular nem vai pra galeria: "
          +"depois que você confirmar, ela vai comprimida pro banco "
          +"isolado do Anota Aí pra guardar/consultar.")
        .setPositiveButton("Permitir",(d,w)->requestPermissions(
          new String[]{Manifest.permission.CAMERA},12))
        .setNegativeButton("Agora não",null).show();
      return; }
    Intent i=new Intent(this,QrActivity.class);
    i.putExtra("modo","etiqueta");
    startActivityForResult(i,48); }
  /** Confirmacao editavel da etiqueta: OCR sugere, ela confere.
      Sem preco/nome lido, campo manual continua (nada inventado).
      Cancelar descarta a foto; confirmar anota no carrinho e guarda
      a foto comprimida no backend isolado, sem galeria/celular. */
  /** Botao do preco escolhido azul com check; os outros brancos. */
  void pintarPrecosEtiqueta(List<Button> botoes,
      List<Logica.PrecoEtiqueta> precos,long escolhido){
    for(int i=0;i<botoes.size()&&i<precos.size();i++){
      Logica.PrecoEtiqueta pr=precos.get(i);
      boolean sel=escolhido>0&&pr.centavos==escolhido;
      Button b=botoes.get(i);
      b.setText((sel?"✓ ":"")+pr.texto());
      b.setTextColor(sel?Color.WHITE:COR_ESC);
      b.setBackground(fundoBotao(sel?COR:Color.WHITE,RAIO_BOTAO,
        sel?0:BORDA_CARD)); } }
  /** Modo codigo de barras da etiqueta: le o codigo, ela
      digita o preco na confirmacao (referencia prints Su). */
  void digitarCodigoEtiqueta(){
    final EditText e=campo("Código de barras","",
      InputType.TYPE_CLASS_NUMBER);
    new AlertDialog.Builder(this).setTitle("⌨ Código do produto")
      .setView(e)
      .setPositiveButton("Procurar",(d,w)->
        buscarProdutoEtiqueta(e.getText().toString()))
      .setNegativeButton("Cancelar",null).show(); }
  void confirmarCodigoEtiqueta(String nome,String marca,
      String tamanho){
    Intent i=new Intent();
    i.putExtra("etiquetaNome",nome==null?"":nome);
    i.putExtra("etiquetaMarca",marca==null?"":marca);
    i.putExtra("etiquetaTamanho",tamanho==null?"":tamanho);
    i.putExtra("etiquetaPreco",0L); i.putExtra("etiquetaQtd",1);
    i.putExtra("etiquetaAviso",
      "Código lido — digita o preço da gôndola.");
    confirmarEtiqueta(i); }
  void buscarProdutoEtiqueta(String codigoBruto){
    final String ean=Logica.soDigitos(codigoBruto);
    if(!Logica.eanValido(ean)){
      Toast.makeText(this,"Esse código não fecha — confere os "
        +"números embaixo das barrinhas.",Toast.LENGTH_LONG).show();
      return; }
    JSONObject local=estado.produtoPorCodigo(ean);
    if(local!=null){
      confirmarCodigoEtiqueta(
        Logica.nomeProdutoLimpo(local.optString("nome",""),
          Logica.marcaPadrao(local.optString("marca",""))),
        Logica.marcaPadrao(local.optString("marca","")),
        local.optString("tamanho","")); return; }
    if(Config.ENDPOINT.isEmpty()){
      confirmarCodigoEtiqueta("","",""); return; }
    Toast.makeText(this,"Procurando o produto…",
      Toast.LENGTH_SHORT).show();
    new Thread(()->{
      JSONObject achado=null;
      try{
        HttpURLConnection con=(HttpURLConnection)new URL(
          Config.ENDPOINT+"/produto?ean="+ean).openConnection();
        con.setConnectTimeout(10000); con.setReadTimeout(25000);
        con.setRequestProperty("Authorization","Bearer "+Config.TOKEN);
        java.io.BufferedReader br=new java.io.BufferedReader(
          new java.io.InputStreamReader(con.getInputStream(),"UTF-8"));
        StringBuilder corpo=new StringBuilder(); String linha;
        while((linha=br.readLine())!=null)corpo.append(linha);
        JSONObject resp=new JSONObject(corpo.toString());
        if(resp.optBoolean("encontrado"))achado=resp;
      }catch(Exception e){}
      final JSONObject r=achado;
      handler.post(()->confirmarCodigoEtiqueta(
        r==null?"":Logica.nomeProdutoLimpo(r.optString("nome",""),
          Logica.marcaPadrao(r.optString("marca",""))),
        r==null?"":Logica.marcaPadrao(r.optString("marca","")),
        r==null?"":r.optString("tamanho","")));
    }).start(); }
  void confirmarEtiqueta(Intent dados){
    try{ new File(getCacheDir(),"foto-etiqueta.jpg").delete(); }
    catch(Exception e){}
    final String foto64=dados.getStringExtra("etiquetaFotoBase64");
    LinearLayout form=new LinearLayout(this);
    form.setOrientation(LinearLayout.VERTICAL);
    form.setPadding(dp(18),dp(6),dp(18),dp(6));
    String aviso=dados.getStringExtra("etiquetaAviso");
    String alternativas=dados.getStringExtra("etiquetaAlternativas");
    final String precosSerial=dados.getStringExtra("etiquetaPrecos");
    final List<Logica.PrecoEtiqueta> precosLidos=
      Logica.precosEtiquetaDe(precosSerial);
    final long[] precoEscolhido={dados.getLongExtra("etiquetaPreco",0)};
    TextView priv=texto("🔒 Foto não fica no celular nem na galeria. "
      +"Ao confirmar, vai comprimida pro banco isolado do Anota Aí "
      +"pra guardar/consultar. Cancelar descarta.",14,CINZA,false);
    form.addView(priv);
    // print Su v2.27: aviso vermelho velho fragmentado no topo
    // mesmo com atacado ja selecionado. Aviso inteiro, com
    // respiro, e some assim que um preco esta escolhido.
    final TextView av=texto("⚠ "+(aviso==null?"":aviso),15,VERMELHO,true);
    av.setSingleLine(false); av.setEllipsize(null);
    av.setLineSpacing(0,1.15f);
    av.setPadding(0,dp(10),0,dp(2));
    av.setLayoutParams(new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,
      ViewGroup.LayoutParams.WRAP_CONTENT));
    av.setVisibility(Logica.avisoEtiquetaVisivel(
      aviso,precosLidos,precoEscolhido[0])
      ?View.VISIBLE:View.GONE);
    form.addView(av);
    if(alternativas!=null&&!alternativas.isEmpty()){
      TextView alt=texto("Também li: "+alternativas,14,CINZA,false);
      alt.setPadding(0,dp(6),0,0); form.addView(alt); }
    form.addView(rotuloCampo("Item"));
    final EditText campoNome=campo("Nome do item",
      dados.getStringExtra("etiquetaNome"),InputType.TYPE_CLASS_TEXT);
    form.addView(campoNome);
    final EditText campoMarca=campoMarca(form,
      dados.getStringExtra("etiquetaNome"),
      dados.getStringExtra("etiquetaMarca"));
    form.addView(rotuloCampo("Quantidade"));
    final EditText campoQtd=campo("Quantidade",
      String.valueOf(Math.max(1,dados.getIntExtra("etiquetaQtd",1))),
      InputType.TYPE_CLASS_NUMBER);
    form.addView(campoQtd);
    // Etiqueta de atacadista: 2-3 valores (atacado/clube/varejo).
    // Mostra todos com nome; automatico so com regra de quantidade
    // segura, senao ela toca o que vai pagar (nunca menor/maior).
    final Logica.Etiqueta regra=new Logica.Etiqueta();
    regra.precos=precosLidos;
    final boolean[] escolhaManual={false};
    final List<Button> botoesPreco=new ArrayList<>();
    form.addView(rotuloCampo("Preço da gôndola, cada um (R$)"));
    final EditText campoPreco=campoDinheiro("Ex.: 23,99",
      precoEscolhido[0]);
    if(precosLidos.size()>1){
      TextView dica=texto("Toca no valor que você vai pagar:",
        15,CINZA,false);
      dica.setPadding(0,dp(2),0,dp(6)); form.addView(dica);
      for(final Logica.PrecoEtiqueta pr:precosLidos){
        final Button b=botaoSecundario(pr.texto());
        // print Su v2.26: "atacado R$ 13,48 (a partir de 3 un"
        // cortado na direita. Botao de preco quebra em ate 2
        // linhas, fonte um pouco menor, texto inteiro sempre.
        b.setTextSize(16f*escalaLetra()/Logica.LETRA_MEDIA);
        b.setSingleLine(false); b.setMaxLines(2);
        b.setEllipsize(null);
        b.setPadding(dp(10),dp(10),dp(10),dp(10));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin=dp(8); b.setLayoutParams(lp);
        b.setOnClickListener(v->{
          escolhaManual[0]=true; precoEscolhido[0]=pr.centavos;
          av.setVisibility(View.GONE);
          campoPreco.setText(String.format(Locale.ROOT,"%d.%02d",
            pr.centavos/100,Math.abs(pr.centavos%100)));
          pintarPrecosEtiqueta(botoesPreco,precosLidos,precoEscolhido[0]);
        });
        botoesPreco.add(b); form.addView(b); }
      if(precoEscolhido[0]<=0){
        int qIni=1; try{ qIni=Math.max(1,Integer.parseInt(
          campoQtd.getText().toString().trim())); }catch(Exception e){}
        long valeIni=regra.precoParaQuantidade(qIni);
        if(valeIni>0){ precoEscolhido[0]=valeIni;
          av.setVisibility(View.GONE);
          campoPreco.setText(String.format(Locale.ROOT,"%d.%02d",
            valeIni/100,Math.abs(valeIni%100))); } }
      pintarPrecosEtiqueta(botoesPreco,precosLidos,precoEscolhido[0]);
      campoQtd.addTextChangedListener(new TextWatcher(){
        public void beforeTextChanged(CharSequence c,int a,int b,int d){}
        public void onTextChanged(CharSequence c,int a,int b,int d){}
        public void afterTextChanged(Editable ed){
          if(escolhaManual[0])return;
          int q=1; try{ q=Math.max(1,Integer.parseInt(
            ed.toString().trim())); }catch(Exception e){}
          long vale=regra.precoParaQuantidade(q);
          if(vale>0&&vale!=precoEscolhido[0]){
            precoEscolhido[0]=vale;
            av.setVisibility(View.GONE);
            campoPreco.setText(String.format(Locale.ROOT,"%d.%02d",
              vale/100,Math.abs(vale%100)));
            pintarPrecosEtiqueta(botoesPreco,precosLidos,vale); } } });
    }
    form.addView(campoPreco);
    form.addView(rotuloCampo("Tamanho (pode deixar vazio)"));
    final EditText campoTamanho=campo("Ex.: 500 g, 1,2 L",
      dados.getStringExtra("etiquetaTamanho"),
      InputType.TYPE_CLASS_TEXT);
    form.addView(campoTamanho);
    final String sabor=dados.getStringExtra("etiquetaSabor");
    final String fragrancia=dados.getStringExtra("etiquetaFragrancia");
    ScrollView rol=new ScrollView(this); rol.addView(form);
    AlertDialog d=new AlertDialog.Builder(this)
      .setTitle("🏷️ Conferir etiqueta").setView(rol)
      .setPositiveButton("🛒 Anotar no carrinho",null)
      .setNegativeButton("Cancelar",null).create();
    d.setOnShowListener(x->{
      encolherBotoesDialogo(d);
      d.getButton(AlertDialog.BUTTON_POSITIVE)
        .setOnClickListener(v->{
          String nome=campoNome.getText().toString().trim();
          long preco=Logica.parsePrecoDigitado(
            campoPreco.getText().toString());
          int qtd=1;
          try{ qtd=Math.max(1,Integer.parseInt(
            campoQtd.getText().toString().trim())); }catch(Exception e){}
          if(nome.isEmpty()){ toast("Me diz o nome do item 🙂");
            campoNome.requestFocus(); return; }
          if(preco<=0){ toast("Me diz o preço da gôndola 🙂");
            campoPreco.requestFocus(); return; }
          d.dismiss();
          registrarEtiqueta(nome,campoMarca.getText().toString().trim(),
            qtd,preco,campoTamanho.getText().toString().trim(),
            sabor==null?"":sabor,fragrancia==null?"":fragrancia,
            foto64==null?"":foto64,
            precosSerial==null?"":precosSerial);
        }); });
    d.show(); }
  void registrarEtiqueta(String nomeBruto,String marcaBruta,int qtd,
      long preco,String tamanho,String sabor,String fragrancia,
      String foto64,String precosReferencia){
    String contexto=modoCompras||"carrinho".equals(tela)?listaComprando
      :("falta".equals(tela)?"falta":"lista");
    if(!modoCompras){ tela="carrinho";
      if(!"livre".equals(contexto))ultimaLista=contexto;
      listaComprando=contexto; modoCompras=true; maosLivres=false;
      pararEscuta(); montarTela(); }
    estadoAntesVoz=estado.paraJson();
    String marca=Logica.marcaPadrao(marcaBruta);
    String nome=Logica.tipoProduto(nomeBruto,marca);
    if(nome.isEmpty())nome=Logica.nomePadrao(nomeBruto);
    if(sabor.isEmpty())sabor=Logica.saborProduto(nomeBruto,marca);
    JSONObject item=null;
    JSONArray itens=estado.itens();
    for(int k=0;k<itens.length()&&item==null;k++){
      JSONObject cand=itens.optJSONObject(k);
      if(cand==null||cand.optBoolean("excluido"))continue;
      boolean semanal=Estado.itemSemanal(cand);
      if("falta".equals(contexto)&&!semanal)continue;
      if("lista".equals(contexto)&&semanal)continue;
      if(Logica.mesmoProduto(cand.optString("nome",""),
            Estado.marcaDoItem(cand),Estado.tamanhoItem(cand)[3],"",
            nome,marca,Logica.tamanhoEmbalagem(tamanho)[3],"")
          &&Logica.semAcento(Estado.saborItem(cand))
            .equals(Logica.semAcento(sabor))
          &&!("peguei".equals(cand.optString("status"))
            &&Logica.precosPegueiDiferentes(
              Estado.precoPeguei(cand),preco)))item=cand; }
    boolean novo=false;
    if(item==null){
      item=Estado.novoItem(nome,Logica.categoriaSugerida(nome),qtd,
        estado.referencia(nome,marca),marca);
      novo=true;
      try{
        if("falta".equals(contexto)){
          item.put("origem","semanal"); item.put("classe","por-fora");
          item.put("infiltrado",false); }
        else if("livre".equals(contexto)){
          if(!estado.vincularSemanalDaFalta(item)){
            item.put("origem","livre"); item.put("classe","por-fora");
            item.put("infiltrado",false); } }
        else if(estado.acharItemExato(nome)==null)
          item.put("infiltrado",true);
      }catch(Exception e){}
      estado.adicionar(item); }
    try{
      item.put("qtd",qtd); item.put("precoCentavos",preco);
      item.put("precoGondolaCentavos",preco);
      item.put("totalCentavos",JSONObject.NULL);
      item.put("status","peguei");
      if(!marca.isEmpty()){ item.put("marca",marca);
        item.put("marcaPreferida",marca); }
      if(!tamanho.isEmpty())item.put("tamanhoEmbalagem",tamanho);
      if(!sabor.isEmpty())item.put("sabor",sabor);
      if(!fragrancia.isEmpty())item.put("fragrancia",fragrancia);
      if("falta".equals(contexto)){
        item.put("origem","semanal"); item.put("classe","por-fora");
        item.put("infiltrado",false); }
      item.put("atualizadoEm",System.currentTimeMillis());
    }catch(Exception e){}
    if("livre".equals(contexto))estado.vincularSemanalDaFalta(item);
    JSONObject falta=estado.acharFalta(nome
      +(sabor.isEmpty()?"":" "+sabor));
    if(falta!=null)estado.resolverFalta(falta);
    if(!marca.isEmpty())estado.definirMarcaPreferida(nome,marca);
    // foto so entra depois da confirmacao dela, no backend isolado
    if(!foto64.isEmpty())
      estado.guardarFotoEtiqueta(foto64,nome,marca,preco,qtd,tamanho,
        estado.localCompra(),precosReferencia);
    try{ new File(getCacheDir(),"foto-etiqueta.jpg").delete(); }
    catch(Exception e){}
    ultimoItem=item;
    ultimoResumo="🏷️ "+qtd+"× "+Logica.nomeComMarca(nome,marca)
      +" · "+Logica.fmt(preco)+" cada (gôndola)"
      +(novo&&item.optBoolean("infiltrado")?" (infiltrado)":"")
      +"\n🛒 No carrinho "+Logica.fmt(estado.totalCarrinho(contexto));
    if(estado.levandoAMais(item,qtd,"un"))
      ultimoResumo+="\n⚠ Você está levando a mais que o necessário pra meta.";
    vibrar(); mudou(); toast(ultimoResumo); }
  void digitarChave(){
    LinearLayout form=new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL);
    form.setPadding(dp(18),dp(8),dp(18),0);
    form.addView(rotuloCampo("Chave de 44 dígitos"));
    final EditText e=campo("Chave de acesso (44 dígitos)","",InputType.TYPE_CLASS_NUMBER);
    form.addView(e);
    new AlertDialog.Builder(this).setTitle("⌨ Chave do cupom").setView(form)
      .setPositiveButton("Conferir nota",(d,w)->consultarQr(e.getText().toString()))
      .setNegativeButton("Cancelar",null).show();
  }
  @Override protected void onActivityResult(int cod,int resultado,Intent dados){
    super.onActivityResult(cod,resultado,dados);
    if(cod==45&&resultado!=RESULT_OK){
      buscandoDescontoCompleto=false; return; }
    if(resultado!=RESULT_OK)return;
    if(cod==43){ // camera grava no arquivo; Intent pode vir nulo
      new Thread(()->{
        Bitmap bmp=null;
        try{ bmp=BitmapFactory.decodeFile(
          new File(getCacheDir(),"foto-cupom.jpg").getAbsolutePath()); }
        catch(Exception e){}
        final Bitmap foto=bmp;
        handler.post(()->receberParteFotoCupom(foto)); }).start();
      return; }
    if(dados==null)return;
    if(cod==46){ // foto unica do cupom inteiro, OCR ja leu os descontos
      long[] nums=dados.getLongArrayExtra("descontosNum");
      long[] vals=dados.getLongArrayExtra("descontosVal");
      List<long[]> achados=new ArrayList<>();
      if(nums!=null&&vals!=null)
        for(int k=0;k<Math.min(nums.length,vals.length);k++)
          achados.add(new long[]{nums[k],vals[k]});
      if(!achados.isEmpty()&&notaQr!=null){
        conferirDescontosLidos(achados);
      } else if(notaQr==null){
        // sem nota em conferencia pra casar: foto vira parte reserva
        new Thread(()->{
          Bitmap bmp=null;
          try{ bmp=BitmapFactory.decodeFile(
            new File(getCacheDir(),"foto-cupom.jpg").getAbsolutePath()); }
          catch(Exception e){}
          final Bitmap foto=bmp;
          handler.post(()->receberParteFotoCupom(foto)); }).start();
      } else {
        new AlertDialog.Builder(this)
          .setTitle("🏷️ Não li desconto na foto")
          .setMessage("Não achei nenhuma linha \"Desconto no item\" "
            +"legível. Tenta de novo com mais zoom e sem reflexo, "
            +"enquadrando o cupom inteiro — ou envia essa foto pra "
            +"Muse ler, como reserva.")
          .setPositiveButton("📷 Fotografar de novo",
            (d,w)->pedirCameraCupom())
          .setNeutralButton("Enviar pra Muse (reserva)",(d,w)->{
            new Thread(()->{
              Bitmap bmp=null;
              try{ bmp=BitmapFactory.decodeFile(new File(
                getCacheDir(),"foto-cupom.jpg").getAbsolutePath()); }
              catch(Exception e){}
              final Bitmap foto=bmp;
              handler.post(()->{
                if(foto!=null){ partesFotoCupom.clear();
                  partesFotoCupom.add(reduzirFotoCupom(foto));
                  enviarPartesFotoCupom(); }
              }); }).start(); })
          .setNegativeButton("Fechar",(d,w)->{
            try{ new File(getCacheDir(),"foto-cupom.jpg").delete(); }
            catch(Exception e){} })
          .show();
      }
      return; }
    if(cod==45){ String html=ConsultaActivity.resultadoHtml;
      ConsultaActivity.resultadoHtml="";
      if(html!=null&&html.length()>200){
        Logica.NotaQrInfo detalhada=Logica.parseNfceHtml(html);
        aplicarDescontosConsultaCompleta(detalhada==null
          ?new Logica.NotaQrInfo():detalhada);
      } else {
        buscandoDescontoCompleto=false;
        Toast.makeText(this,"A nota completa não voltou da SEFAZ — "
          +"a conferência continua aqui, sem perder nada.",
          Toast.LENGTH_LONG).show(); }
      return; }
    if(cod==49){ confirmarReceitaFoto(
        dados.getStringExtra("receitaTexto")); return; }
    if(cod==50&&dados.getData()!=null){
      final Uri uri=dados.getData();
      toast("Lendo a receita do print…");
      new Thread(()->{ Bitmap foto=carregarBitmap(uri);
        String texto=foto==null?"":OcrChave.lerTextoCupom(this,foto);
        handler.post(()->confirmarReceitaFoto(texto)); }).start();
      return; }
    if(cod==48){
      if(dados.getBooleanExtra("digitarCodigo",false))
        digitarCodigoEtiqueta();
      else if(dados.getStringExtra("codigoBarras")!=null)
        buscarProdutoEtiqueta(dados.getStringExtra("codigoBarras"));
      else confirmarEtiqueta(dados);
      return; }
    if(cod==47){
      if(dados.getBooleanExtra("digitarCodigo",false))digitarCodigoProduto();
      else buscarProduto(dados.getStringExtra("codigoBarras"));
      return; }
    if(cod==41&&dados.getBooleanExtra("galeria",false)){
      Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
      i.setType("image/*"); i.addCategory(Intent.CATEGORY_OPENABLE);
      try{ startActivityForResult(i,42); }
      catch(Exception e){ Toast.makeText(this,"Não achei a galeria neste celular.",Toast.LENGTH_LONG).show(); }
      return; }
    if(cod==41&&dados.getBooleanExtra("digitarChave",false)){
      digitarChave(); return; }
    if(cod==41){ String conteudo=dados.getStringExtra("conteudo");
      if(conteudo!=null&&dados.getBooleanExtra("viaOcr",false))
        confirmarChaveLida(conteudo);
      else if(conteudo!=null)consultarQr(conteudo); }
    else if(cod==42&&dados.getData()!=null) decodificarFoto(dados.getData());
    else if(cod==44&&dados.getData()!=null){
      final Uri uri=dados.getData();
      new Thread(()->{
        final Bitmap foto=carregarBitmap(uri);
        handler.post(()->receberParteFotoCupom(foto)); }).start(); }
  }
  Bitmap carregarBitmap(Uri uri){
    try{
      Bitmap bmp;
      try(InputStream in=getContentResolver().openInputStream(uri)){
        bmp=BitmapFactory.decodeStream(in); }
      if(bmp==null)return null;
      int rotacao=0;
      try(InputStream in2=getContentResolver().openInputStream(uri)){
        ExifInterface exif=new ExifInterface(in2);
        int ori=exif.getAttributeInt(ExifInterface.TAG_ORIENTATION,
          ExifInterface.ORIENTATION_NORMAL);
        if(ori==ExifInterface.ORIENTATION_ROTATE_90)rotacao=90;
        else if(ori==ExifInterface.ORIENTATION_ROTATE_180)rotacao=180;
        else if(ori==ExifInterface.ORIENTATION_ROTATE_270)rotacao=270;
      }catch(Exception e){}
      if(rotacao!=0){ Matrix m=new Matrix(); m.postRotate(rotacao);
        bmp=Bitmap.createBitmap(bmp,0,0,bmp.getWidth(),bmp.getHeight(),m,true); }
      return bmp;
    }catch(Exception e){ return null; }
  }
  void decodificarFoto(final Uri uri){
    Toast.makeText(this,"Lendo o QR da foto…",Toast.LENGTH_SHORT).show();
    new Thread(()->{
      String conteudo=null;
      try{
        Bitmap bmp;
        try(InputStream in=getContentResolver().openInputStream(uri)){
          bmp=BitmapFactory.decodeStream(in); }
        if(bmp!=null){
          int rotacao=0;
          try(InputStream in2=getContentResolver().openInputStream(uri)){
            ExifInterface exif=new ExifInterface(in2);
            int ori=exif.getAttributeInt(ExifInterface.TAG_ORIENTATION,
              ExifInterface.ORIENTATION_NORMAL);
            if(ori==ExifInterface.ORIENTATION_ROTATE_90)rotacao=90;
            else if(ori==ExifInterface.ORIENTATION_ROTATE_180)rotacao=180;
            else if(ori==ExifInterface.ORIENTATION_ROTATE_270)rotacao=270;
          }catch(Exception e){}
          if(rotacao!=0){ Matrix m=new Matrix(); m.postRotate(rotacao);
            bmp=Bitmap.createBitmap(bmp,0,0,bmp.getWidth(),bmp.getHeight(),m,true); }
          conteudo=decodificarBitmap(bmp);
          // QR manda; sem QR, OCR dos 44 digitos impressos
          if((conteudo==null||Logica.extrairChave(conteudo).length()!=44)
              &&bmp!=null){
            String chaveOcr=OcrChave.lerChave(this,bmp);
            if(chaveOcr.length()==44)conteudo="ocr:"+chaveOcr; }
        }
      }catch(Exception e){}
      final String achado=conteudo;
      handler.post(()->{
        if(achado!=null&&achado.startsWith("ocr:"))
          confirmarChaveLida(achado.substring(4));
        else if(achado!=null&&Logica.extrairChave(achado).length()==44)
          consultarQr(achado);
        else new AlertDialog.Builder(this).setTitle("📷 Não achei o QR nem a chave nessa foto")
          .setMessage("Tenta uma foto mais de perto do QR Code ou da chave impressa, "
            +"com o cupom bem enquadrado e sem reflexo. Ou usa a câmera.")
          .setPositiveButton("Tentar de novo",(d,w)->abrirLeitorQr())
          .setNegativeButton("Fechar",null).show(); });
    }).start();
  }
  String decodificarBitmap(Bitmap bmp){
    // QR ou codigo de barras da chave, em varias escalas, recortes
    // (centro/metades), rotacoes e invertido — foto de galeria
    // costuma vir longe, torta ou com reflexo
    java.util.List<Bitmap> variantes=new ArrayList<>();
    variantes.add(bmp);
    int w0=bmp.getWidth(),h0=bmp.getHeight();
    variantes.add(Bitmap.createBitmap(bmp,w0/5,h0/5,w0*3/5,h0*3/5));
    variantes.add(Bitmap.createBitmap(bmp,0,h0/2,w0,h0-h0/2));
    variantes.add(Bitmap.createBitmap(bmp,0,0,w0,h0/2));
    for(Bitmap base:new ArrayList<>(variantes)){
      for(double escala:new double[]{1.0,0.5,1.5}){
        Bitmap b=base;
        if(escala!=1.0)b=Bitmap.createScaledBitmap(base,
          Math.max(1,(int)(base.getWidth()*escala)),
          Math.max(1,(int)(base.getHeight()*escala)),true);
        String r=decodificarPixels(b,false);
        if(r!=null)return r;
        r=decodificarPixels(b,true);
        if(r!=null)return r;
      }
    }
    for(int graus:new int[]{90,270,180}){
      Matrix m=new Matrix(); m.postRotate(graus);
      Bitmap girado=Bitmap.createBitmap(bmp,0,0,w0,h0,m,true);
      String r=decodificarPixels(girado,false);
      if(r!=null)return r;
    }
    return null;
  }
  String decodificarPixels(Bitmap b,boolean inverter){
    int w=b.getWidth(),h=b.getHeight(); int[] px=new int[w*h];
    b.getPixels(px,0,w,0,0,w,h);
    try{
      Map<DecodeHintType,Object> dicas=new EnumMap<>(DecodeHintType.class);
      dicas.put(DecodeHintType.TRY_HARDER,Boolean.TRUE);
      dicas.put(DecodeHintType.POSSIBLE_FORMATS,Arrays.asList(
        BarcodeFormat.QR_CODE,BarcodeFormat.CODE_128));
      LuminanceSource fonte=new RGBLuminanceSource(w,h,px);
      if(inverter)fonte=fonte.invert();
      String texto=new MultiFormatReader().decode(new BinaryBitmap(
        new HybridBinarizer(fonte)),dicas).getText();
      return Logica.extrairChave(texto).length()==44?texto:null;
    }catch(Exception e){ return null; }
  }
  /** Chave lida por OCR: ela confere (editavel) antes de consultar. */
  void confirmarChaveLida(String chave){
    LinearLayout form=new LinearLayout(this);
    form.setOrientation(LinearLayout.VERTICAL);
    form.setPadding(dp(18),dp(8),dp(18),0);
    form.addView(texto("Li a chave impressa no cupom. Confere os "
      +"números — se algum estiver trocado, corrige aqui.",15,CINZA,false));
    final EditText e=campo("Chave de acesso (44 dígitos)",
      Logica.chaveAgrupada(chave),InputType.TYPE_CLASS_NUMBER);
    e.setTextSize(17);
    form.addView(rotuloCampo("Chave lida da foto"));
    form.addView(e);
    new AlertDialog.Builder(this).setTitle("🔢 Chave lida do cupom")
      .setView(form)
      .setPositiveButton("Conferir nota",(d,w)->
        consultarQr(e.getText().toString()))
      .setNegativeButton("Cancelar",null).show();
  }
  /** Resultado de UMA tentativa direta na SEFAZ, com o que o diagnostico
      precisa mostrar (HTTP/tempo/erro) sem expor chave nem CPF. */
  static final class ResultadoBuscaQr{
    String html=null,erro="sem resposta",urlFinal=""; int http=0;
    final Map<String,String> cookies=new LinkedHashMap<>(); }
  void consultarQr(final String conteudo){
    if(!"qr".equals(tela))telaAntesNota=tela;
    final String chave=Logica.extrairChave(conteudo);
    if(chave.length()!=44){
      Toast.makeText(this,"Não achei a chave de 44 dígitos aí. Confere o cupom e tenta de novo.",
        Toast.LENGTH_LONG).show(); return; }
    if(!Logica.chaveValida(chave)){
      Toast.makeText(this,"Essa chave não confere (dígito verificador). Confere os números e tenta de novo.",
        Toast.LENGTH_LONG).show(); return; }
    if(consultandoQr){ Toast.makeText(this,"Já estou conferindo essa nota…",
        Toast.LENGTH_SHORT).show(); return; }
    consultandoQr=true; ultimaChaveQr=chave;
    // Ordem certa (travamento 15/12 v1.19): URL ORIGINAL do QR direto do
    // celular primeiro, variantes depois, Worker NUNCA para nota de SP
    // (datacenter recusado, so queimava o prazo). Prazo total 45s, cada
    // tentativa no maximo 12s, contagem regressiva na tela e Cancelar que
    // fecha o dialogo NA HORA (antes ele so marcava a flag e a Su ficava
    // olhando a tela "travada" ate a thread desistir).
    final Logica.PrazoConsulta prazo=
      new Logica.PrazoConsulta(Logica.PRAZO_CONSULTA_QR_MS);
    final java.util.concurrent.atomic.AtomicBoolean encerrada=
      new java.util.concurrent.atomic.AtomicBoolean(false);
    final String[] etapaAtual={"Conferindo a nota na SEFAZ…"};
    LinearLayout caixa=new LinearLayout(this); caixa.setOrientation(LinearLayout.VERTICAL);
    caixa.setPadding(dp(20),dp(10),dp(20),dp(4));
    final TextView txtEtapa=texto(etapaAtual[0],17,COR_TEXTO,false);
    caixa.addView(txtEtapa);
    ProgressBar girando=new ProgressBar(this);
    LinearLayout.LayoutParams lpG=new LinearLayout.LayoutParams(dp(48),dp(48));
    lpG.gravity=Gravity.CENTER_HORIZONTAL; lpG.topMargin=dp(14); lpG.bottomMargin=dp(6);
    caixa.addView(girando,lpG);
    caixa.addView(texto("Se a SEFAZ não responder, eu paro sozinha e te "
      +"mostro as opções — o cupom lido não se perde.",14,CINZA,false));
    final AlertDialog dlg=new AlertDialog.Builder(this)
      .setTitle("📷 Conferindo o cupom").setView(caixa).setCancelable(false)
      .setNegativeButton("Cancelar",null).create();
    final Runnable[] relogio=new Runnable[1];
    relogio[0]=()->{
      if(encerrada.get()||!dlg.isShowing())return;
      txtEtapa.setText(etapaAtual[0]+"\n⏳ faltam "
        +prazo.restanteSegundos()+"s no máximo");
      handler.postDelayed(relogio[0],250); };
    dlg.setOnShowListener(d->{
      dlg.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v->{
        if(!encerrada.compareAndSet(false,true))return;
        prazo.cancelado=true;
        HttpURLConnection c=conQrAtual; if(c!=null)c.disconnect();
        handler.removeCallbacks(relogio[0]);
        consultandoQr=false; conQrAtual=null;
        if(dlg.isShowing())dlg.dismiss();
        Toast.makeText(this,"Consulta cancelada. O cupom continua aqui: "
          +"é só ler o QR de novo quando quiser.",Toast.LENGTH_LONG).show();
      });
      handler.post(relogio[0]); });
    dlg.show();
    final java.util.function.Consumer<String> etapa=msg->handler.post(()->{
      etapaAtual[0]=msg;
      if(dlg.isShowing()&&!encerrada.get())
        txtEtapa.setText(msg+"\n⏳ faltam "+prazo.restanteSegundos()+"s no máximo"); });
    new Thread(()->{
      JSONObject nota=null; String classificacao="desconhecido";
      boolean houveRespostaHttp=false,soErroDeRede=true;
      final List<Logica.TentativaQr> diagnostico=
        Collections.synchronizedList(new ArrayList<Logica.TentativaQr>());
      try{
        List<String> urls=Logica.urlsConsultaQr(conteudo,chave);
        int totalTentativas=urls.size()
          +(Logica.deveTentarWorker(chave)?1:0);
        int tentativa=0;
        for(String url:urls){
          if(prazo.estourou())break;
          tentativa++;
          etapa.accept("Conferindo a nota na SEFAZ… tentativa "
            +tentativa+" de "+totalTentativas);
          long ini=System.currentTimeMillis();
          ResultadoBuscaQr busca=buscarSefazDireto(url,prazo);
          long ms=System.currentTimeMillis()-ini;
          String rotulo=Logica.rotuloTentativaQr(url,conteudo);
          if(busca.http>0){ houveRespostaHttp=true; soErroDeRede=false; }
          if(busca.html==null){
            diagnostico.add(new Logica.TentativaQr(rotulo,busca.http,ms,
              busca.erro));
            continue; }
          Logica.NotaQrInfo local=Logica.parseNfceHtml(busca.html);
          classificacao=Logica.classificarHtmlSefaz(busca.html,local);
          if(local.itens.isEmpty()||local.totalCentavos==0){
            diagnostico.add(new Logica.TentativaQr(rotulo,busca.http,ms,
              "respondeu sem itens ("+classificacao+")"));
            continue; }
          diagnostico.add(new Logica.TentativaQr(rotulo,busca.http,ms,
            "itens encontrados ✓"));
          // Su: "ele tem que ler o QR code e identificar" o desconto
          // por item. Se a pagina-resumo trouxer link pra consulta
          // detalhada (DANFE completo/abas), segue ele do aparelho dela
          // e casa os descontos discriminados. Sem link, a conferencia
          // oferece a consulta completa com captcha, dentro do app.
          if(local.descontoSemDonoCentavos>0&&!prazo.estourou()){
            String linkDetalhado=Logica.extrairLinkConsultaDetalhada(
              busca.html,busca.urlFinal.isEmpty()?url:busca.urlFinal);
            if(linkDetalhado!=null){
              etapa.accept("Buscando o desconto por item na consulta "
                +"completa da SEFAZ…");
              long iniDet=System.currentTimeMillis();
              ResultadoBuscaQr det=buscarSefazDireto(linkDetalhado,prazo);
              long msDet=System.currentTimeMillis()-iniDet;
              long aplicado=0;
              if(det.html!=null){
                Logica.NotaQrInfo detalhada=
                  Logica.parseNfceHtml(det.html);
                aplicado=Logica.aplicarDescontosDetalhados(local,detalhada); }
              diagnostico.add(new Logica.TentativaQr(
                "Consulta completa da SEFAZ",det.http,msDet,
                aplicado>0?"desconto por item identificado ✓"
                  :"sem desconto discriminado"));
            } }
          // parser local ja achou tudo: nada de voltar ao Worker so pra
          // interpretar (era outra espera de ate 15s sem necessidade)
          ultimaUrlResumoQr=busca.urlFinal.isEmpty()?url:busca.urlFinal;
          ultimoHtmlResumoQr=busca.html;
          synchronized(cookiesResumoQr){
            cookiesResumoQr.clear(); cookiesResumoQr.putAll(busca.cookies); }
          nota=notaLocalJson(local,chave);
          break;
        }
        if((nota==null||!nota.optBoolean("ok"))&&!prazo.estourou()
            &&Logica.deveTentarWorker(chave)){
          tentativa++;
          etapa.accept("Conferindo a nota… tentativa "
            +tentativa+" de "+totalTentativas);
          long ini=System.currentTimeMillis();
          JSONObject viaWorker=pedirNotaAoWorker(chave,conteudo,null,prazo);
          long ms=System.currentTimeMillis()-ini;
          boolean okWorker=viaWorker!=null&&viaWorker.optBoolean("ok");
          diagnostico.add(new Logica.TentativaQr("Servidor da Muse",0,ms,
            okWorker?"itens encontrados ✓":"sem itens"));
          if(okWorker)nota=viaWorker;
        }
      }catch(Exception e){ /* cai no erro honesto abaixo, com diagnostico */ }
      final JSONObject resultado=(nota!=null&&nota.optBoolean("ok")
        &&!prazo.cancelado)?nota:null;
      // Preparo da conferencia AQUI, em background e uma unica vez
      // (reconhecimento, plano, classificacao, casamento): o dialogo
      // so fecha quando a tela estiver pronta pra aparecer. Era fechar
      // o dialogo e recalcular tudo na thread principal que dava o
      // "nao esta respondendo" (ANR 15/12, cupom do Assai).
      Estado.ConferenciaQr preparo=null; Estado estadoPreparo=null;
      if(resultado!=null&&!prazo.cancelado){
        etapa.accept("Preparando a conferência…");
        synchronized(travaEstado){
          estadoPreparo=estado;
          try{ preparo=estado.prepararConferenciaQr(resultado); }
          catch(Exception e){ preparo=null; } }
      }
      final Estado.ConferenciaQr preparoFinal=preparo;
      final Estado estadoPreparoFinal=estadoPreparo;
      if(resultado==null&&prazo.restanteMs()<=0&&!prazo.cancelado)
        classificacao="tempo-esgotado";
      final boolean semInternet=resultado==null&&soErroDeRede
        &&!houveRespostaHttp&&!"tempo-esgotado".equals(classificacao);
      final String msgErro=Logica.mensagemErroQr(classificacao,semInternet);
      final String textoDiagnostico=Logica.formatarDiagnosticoQr(diagnostico);
      handler.post(()->{
        if(!encerrada.compareAndSet(false,true))return; // cancelou: ja fechou
        handler.removeCallbacks(relogio[0]);
        consultandoQr=false; conQrAtual=null;
        if(dlg.isShowing())dlg.dismiss();
        if(resultado!=null&&preparoFinal!=null){
          notaQr=resultado; conferenciaQr=preparoFinal;
          estadoConferencia=estadoPreparoFinal;
          fecharListaQr=true; tela="qr"; desenhar();
        } else if(resultado!=null){
          // preparo falhou (nao deveria): erro honesto, sem travar a tela
          Toast.makeText(this,"A nota veio, mas não consegui preparar a "
            +"conferência. Lê o QR de novo, por favor.",
            Toast.LENGTH_LONG).show();
        } else {
          // erro com saida, sem perder o QR lido e com diagnostico visivel
          LinearLayout opcoes=new LinearLayout(this);
          opcoes.setOrientation(LinearLayout.VERTICAL);
          opcoes.setPadding(dp(18),dp(8),dp(18),dp(4));
          opcoes.addView(texto(msgErro,16,COR_TEXTO,false));
          if(!textoDiagnostico.isEmpty()){
            TextView tvDiag=texto(textoDiagnostico,13,CINZA,false);
            tvDiag.setPadding(0,dp(10),0,0); opcoes.addView(tvDiag); }
          final AlertDialog[] caixaErro=new AlertDialog[1];
          String[][] botoes={{"🔄 Tentar de novo","retry"},
            {"📸 Fotografar o cupom inteiro pra Muse ler","fotoCupom"},
            {"🖼 Foto do QR na galeria","foto"},
            {"⌨ Digitar a chave","chave"},
            {"📤 Enviar diagnóstico pra Muse","enviarDiag"},
            {"← Voltar","voltar"}};
          for(String[] b:botoes){
            Button btn=botaoSuave(b[0]);
            LinearLayout.LayoutParams lpB=new LinearLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,dpAltCard(ALT_BOTAO_LINHA));
            lpB.topMargin=dp(8); btn.setLayoutParams(lpB);
            final String acao=b[1];
            btn.setOnClickListener(v->{
              if("enviarDiag".equals(acao)){
                enviarDiagnosticoPraMuse(textoDiagnostico,
                  "consulta-qr",btn);
                return; }
              caixaErro[0].dismiss();
              if("retry".equals(acao))consultarQr(conteudo);
              else if("fotoCupom".equals(acao))fotografarCupomInteiro();
              else if("foto".equals(acao)){
                Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.setType("image/*"); i.addCategory(Intent.CATEGORY_OPENABLE);
                try{ startActivityForResult(i,42); }
                catch(Exception e){ Toast.makeText(this,
                  "Não achei a galeria neste celular.",Toast.LENGTH_LONG).show(); } }
              else if("chave".equals(acao))digitarChave(); });
            opcoes.addView(btn); }
          ScrollView rolagem=new ScrollView(this); rolagem.addView(opcoes);
          caixaErro[0]=new AlertDialog.Builder(this)
            .setTitle("📷 Não consegui conferir a nota").setView(rolagem).create();
          caixaErro[0].show();
        } });
    }).start();
  }
  /** Foto do cupom com OCR NO APARELHO (Su: "mas sempre vai ser
      assim???" + "poe zoom pra nao precisar enviar varias fotos"):
      camera propria com zoom (pinca e botoes), alta resolucao e
      enquadramento guiado pra caber o cupom inteiro legivel numa
      foto so; o app le as linhas "Desconto no item N" e casa com os
      itens da nota — ela so confere num toque. Partes/galeria e
      enviar pra Muse ler ficam so como reserva. Foto comprimida e
      apagada do aparelho depois de lida/enviada (celular dela cheio). */
  void fotografarCupomInteiro(){ refazendoParteFoto=-1; mostrarTelaFotoCupom(); }
  void mostrarTelaFotoCupom(){
    if(dlgFotoCupom!=null&&dlgFotoCupom.isShowing())dlgFotoCupom.dismiss();
    int n=partesFotoCupom.size();
    LinearLayout caixa=new LinearLayout(this);
    caixa.setOrientation(LinearLayout.VERTICAL);
    caixa.setPadding(dp(18),dp(10),dp(18),dp(6));
    caixa.addView(texto("Enquadra o cupom inteiro na câmera e usa o "
      +"zoom pra deixar as linhas legíveis — uma foto só, eu leio os "
      +"descontos sozinha e você só confere. Se o cupom for muito "
      +"comprido, dá pra fotografar em partes como reserva.",
      15,COR_TEXTO,false));
    TextView status=texto(n==0
      ?"Foto 1 de quantas precisar (até "+MAX_PARTES_FOTO_CUPOM+" partes)."
      :"Você já tem "+n+(n==1?" parte":" partes")
        +". Adiciona a continuação ou envia assim mesmo.",
      15,COR_ESC,true);
    status.setPadding(0,dp(10),0,dp(2)); caixa.addView(status);
    // miniaturas das partes, com refazer/remover por parte
    for(int k=0;k<n;k++){
      final int idx=k;
      LinearLayout linha=new LinearLayout(this);
      linha.setOrientation(LinearLayout.HORIZONTAL);
      linha.setGravity(Gravity.CENTER_VERTICAL);
      linha.setBackground(fundoCard());
      linha.setPadding(dp(10),dp(8),dp(10),dp(8));
      LinearLayout.LayoutParams lpLinha=new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
      lpLinha.topMargin=dp(8); linha.setLayoutParams(lpLinha);
      ImageView mini=new ImageView(this);
      mini.setImageBitmap(partesFotoCupom.get(k));
      mini.setScaleType(ImageView.ScaleType.CENTER_CROP);
      mini.setLayoutParams(new LinearLayout.LayoutParams(dp(64),dp(84)));
      linha.addView(mini);
      TextView rotulo=texto("Parte "+(k+1)+" de "+n,16,COR_TEXTO,true);
      LinearLayout.LayoutParams lpRot=new LinearLayout.LayoutParams(
        0,ViewGroup.LayoutParams.WRAP_CONTENT,1f);
      lpRot.leftMargin=dp(12); rotulo.setLayoutParams(lpRot);
      linha.addView(rotulo);
      Button refazer=botaoLinha(botaoSecundario("Refazer"));
      refazer.setOnClickListener(v->{ refazendoParteFoto=idx;
        escolherFonteFotoCupom(); });
      linha.addView(refazer);
      Button remover=botaoLinha(botaoExcluir("Remover"));
      LinearLayout.LayoutParams lpRem=new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);
      lpRem.leftMargin=dp(6); remover.setLayoutParams(lpRem);
      remover.setOnClickListener(v->{ partesFotoCupom.remove(idx);
        mostrarTelaFotoCupom(); });
      linha.addView(remover);
      caixa.addView(linha);
    }
    if(n<MAX_PARTES_FOTO_CUPOM){
      Button adicionar=botaoPrimario(n==0
        ?"📷 Fotografar a parte 1"
        :"+ Adicionar outra foto (continuação)");
      adicionar.setLayoutParams(alturaBotao(ALT_BOTAO,14));
      adicionar.setOnClickListener(v->{ refazendoParteFoto=-1;
        escolherFonteFotoCupom(); });
      caixa.addView(adicionar);
    } else {
      TextView cheia=texto("Chegou nas "+MAX_PARTES_FOTO_CUPOM
        +" partes — envia essas que a Muse lê na ordem.",15,CINZA,false);
      cheia.setPadding(0,dp(12),0,0); caixa.addView(cheia);
    }
    if(n>0){
      Button ler=botaoPrimario("🏷️ Ler os descontos "
        +(n==1?"da foto":"das fotos"));
      ler.setLayoutParams(alturaBotao(ALT_BOTAO,10));
      ler.setOnClickListener(v->lerDescontosFotosCupom());
      caixa.addView(ler);
      Button enviar=botaoSecundario("Enviar "
        +(n==1?"a foto":"as fotos")+" pra Muse ler (reserva)");
      enviar.setLayoutParams(alturaBotao(ALT_BOTAO,10));
      enviar.setOnClickListener(v->enviarPartesFotoCupom());
      caixa.addView(enviar);
      Button descartar=botaoLinha(botaoExcluir("Descartar as partes"));
      descartar.setLayoutParams(alturaBotao(ALT_BOTAO_LINHA,8));
      descartar.setOnClickListener(v->{ partesFotoCupom.clear();
        if(dlgFotoCupom!=null)dlgFotoCupom.dismiss(); });
      caixa.addView(descartar);
    }
    ScrollView rolagem=new ScrollView(this); rolagem.addView(caixa);
    dlgFotoCupom=new AlertDialog.Builder(this)
      .setTitle("📸 Foto do cupom inteiro").setView(rolagem)
      .setNegativeButton(n>0?"Fechar (guarda as partes)":"Cancelar",null)
      .create();
    dlgFotoCupom.show();
  }
  void escolherFonteFotoCupom(){
    String alvo=refazendoParteFoto>=0
      ?"Refazer a parte "+(refazendoParteFoto+1)
      :"Parte "+(partesFotoCupom.size()+1)+" do cupom";
    new AlertDialog.Builder(this).setTitle("📸 "+alvo)
      .setMessage(refazendoParteFoto>=0||partesFotoCupom.isEmpty()
        ?"Fotografa essa parte com os itens e os descontos legíveis."
        :"Continua de onde a foto anterior parou, repetindo 2 ou 3 "
          +"itens pra não perder nenhuma linha.")
      .setPositiveButton("📷 Câmera com zoom",(d,w)->pedirCameraCupom())
      .setNeutralButton("🖼 Galeria",(d,w)->{
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("image/*"); i.addCategory(Intent.CATEGORY_OPENABLE);
        try{ startActivityForResult(i,44); }
        catch(Exception e){ Toast.makeText(this,
          "Não achei a galeria neste celular.",Toast.LENGTH_LONG).show(); } })
      .setNegativeButton("Cancelar",null).show();
  }
  Bitmap reduzirFotoCupom(Bitmap bmp){
    int maior=Math.max(bmp.getWidth(),bmp.getHeight());
    if(maior<=1800)return bmp;
    double f=1800.0/maior;
    return Bitmap.createScaledBitmap(bmp,
      Math.max(1,(int)(bmp.getWidth()*f)),
      Math.max(1,(int)(bmp.getHeight()*f)),true);
  }
  void receberParteFotoCupom(final Bitmap bmpOriginal){
    if(bmpOriginal==null){ Toast.makeText(this,
      "Não consegui ler essa foto. Tenta de novo.",Toast.LENGTH_LONG).show();
      mostrarTelaFotoCupom(); return; }
    // reduz ja na chegada (fora da UI): guardar varias fotos em resolucao
    // cheia na memoria derrubaria o app no aparelho dela
    new Thread(()->{
      final Bitmap reduzida=reduzirFotoCupom(bmpOriginal);
      handler.post(()->{
        if(refazendoParteFoto>=0&&refazendoParteFoto<partesFotoCupom.size())
          partesFotoCupom.set(refazendoParteFoto,reduzida);
        else if(partesFotoCupom.size()<MAX_PARTES_FOTO_CUPOM)
          partesFotoCupom.add(reduzida);
        refazendoParteFoto=-1;
        mostrarTelaFotoCupom();
      });
    }).start();
  }
  /** OCR no aparelho das fotos do cupom: le "Desconto no item N" de
      cada parte (sobreposicao deduplicada) e mostra pra ela conferir
      num toque. Sem desconto na nota, nem chega aqui (botao so
      aparece com desconto sem dono). Foto nao fica guardada depois
      de lida: limpa partes e cache. */
  void lerDescontosFotosCupom(){
    if(partesFotoCupom.isEmpty())return;
    if(notaQr==null){ enviarPartesFotoCupom(); return; }
    final List<Bitmap> partes=new ArrayList<>(partesFotoCupom);
    Toast.makeText(this,"Lendo os descontos do cupom…",
      Toast.LENGTH_SHORT).show();
    new Thread(()->{
      List<long[]> achados=new ArrayList<>();
      Set<Long> vistos=new HashSet<>();
      for(Bitmap bmp:partes){
        String texto=OcrChave.lerTextoCupom(this,bmp);
        for(long[] d:Logica.extrairDescontosCupomOcr(texto))
          if(vistos.add(d[0]))achados.add(d);
      }
      handler.post(()->conferirDescontosLidos(achados));
    }).start();
  }
  void conferirDescontosLidos(List<long[]> achados){
    if(achados==null||achados.isEmpty()){
      new AlertDialog.Builder(this)
        .setTitle("🏷️ Não li desconto na foto")
        .setMessage("Não achei nenhuma linha \"Desconto no item\" "
          +"legível nessa foto. Tenta mais de perto, com zoom e sem "
          +"reflexo — ou envia a foto pra Muse ler, como reserva.")
        .setPositiveButton("📷 Fotografar de novo",
          (d,w)->mostrarTelaFotoCupom())
        .setNeutralButton("Enviar pra Muse (reserva)",
          (d,w)->enviarPartesFotoCupom())
        .setNegativeButton("Fechar",null).show();
      return; }
    JSONArray itens=notaQr==null?null:notaQr.optJSONArray("itens");
    StringBuilder sb=new StringBuilder();
    long total=0;
    final Logica.NotaQrInfo detalhada=new Logica.NotaQrInfo();
    for(long[] d:achados){
      int idx=(int)d[0]-1;
      JSONObject ni=(itens!=null&&idx>=0&&idx<itens.length())
        ?itens.optJSONObject(idx):null;
      String nome=ni==null?"Item "+d[0]
        :Logica.nomeComMarca(
          conferenciaQr!=null&&idx<conferenciaQr.nomePorNota.length
            &&conferenciaQr.nomePorNota[idx]!=null
            ?conferenciaQr.nomePorNota[idx]:ni.optString("nome"),
          conferenciaQr!=null&&idx<conferenciaQr.marcaPorNota.length
            &&conferenciaQr.marcaPorNota[idx]!=null
            ?conferenciaQr.marcaPorNota[idx]:"");
      sb.append("• ").append(nome).append(" — −")
        .append(Logica.fmt(d[1])).append("\n");
      total+=d[1];
      if(ni!=null){
        Logica.ItemNotaQr it=new Logica.ItemNotaQr();
        it.nome=ni.optString("nome"); it.codigo=ni.optString("codigo");
        it.precoCentavos=ni.optLong("precoCentavos");
        it.descontoCentavos=d[1];
        detalhada.itens.add(it);
        detalhada.descontoDiscriminadoCentavos+=d[1];
      }
    }
    long descontoTotal=notaQr==null?0:notaQr.optLong("descontoCentavos");
    sb.append("\nTotal lido: −").append(Logica.fmt(total));
    if(descontoTotal>0)sb.append(" de −").append(Logica.fmt(descontoTotal))
      .append(" de desconto da nota");
    sb.append(".\nConfere se é isso mesmo?");
    new AlertDialog.Builder(this)
      .setTitle("🏷️ Descontos lidos do cupom")
      .setMessage(sb.toString())
      .setPositiveButton("✓ Aplicar", (d,w)->{
        // foto lida nao fica no aparelho nem no estado (leveza)
        partesFotoCupom.clear();
        try{ new File(getCacheDir(),"foto-cupom.jpg").delete(); }
        catch(Exception e){}
        if(dlgFotoCupom!=null&&dlgFotoCupom.isShowing())
          dlgFotoCupom.dismiss();
        aplicarDescontosConsultaCompleta(detalhada,true);
      })
      .setNegativeButton("Não é isso",null).show();
  }
  void enviarPartesFotoCupom(){
    if(partesFotoCupom.isEmpty())return;
    final List<Bitmap> partes=new ArrayList<>(partesFotoCupom);
    Toast.makeText(this,"Guardando as fotos do cupom…",Toast.LENGTH_SHORT).show();
    new Thread(()->{
      List<String> fotos64=new ArrayList<>();
      try{
        for(Bitmap bmp:partes){
          ByteArrayOutputStream bos=new ByteArrayOutputStream();
          bmp.compress(Bitmap.CompressFormat.JPEG,72,bos);
          fotos64.add(android.util.Base64.encodeToString(
            bos.toByteArray(),android.util.Base64.NO_WRAP)); }
      }catch(Exception e){ fotos64.clear(); }
      final List<String> prontas=fotos64;
      handler.post(()->{
        if(prontas.size()!=partes.size()){ Toast.makeText(this,
          "Não consegui guardar essas fotos. Tenta de novo.",
          Toast.LENGTH_LONG).show(); return; }
        try{
          JSONArray fotos=estado.raiz.optJSONArray("fotosCupom");
          if(fotos==null){ fotos=new JSONArray();
            estado.raiz.put("fotosCupom",fotos); }
          // guarda no maximo os 2 envios (grupos) aguardando mais novos;
          // grupo antigo sai inteiro, nunca parte solta
          Set<String> grupos=new LinkedHashSet<>();
          for(int k=0;k<fotos.length();k++){ JSONObject f=fotos.optJSONObject(k);
            if(f!=null&&"aguardando".equals(f.optString("status")))
              grupos.add(f.optString("grupo",f.optString("id"))); }
          while(grupos.size()>=2){
            String antigo=grupos.iterator().next(); grupos.remove(antigo);
            for(int k=fotos.length()-1;k>=0;k--){ JSONObject f=fotos.optJSONObject(k);
              if(f!=null&&antigo.equals(f.optString("grupo",f.optString("id"))))
                fotos.remove(k); } }
          String grupo=UUID.randomUUID().toString();
          long agora=System.currentTimeMillis();
          for(int k=0;k<prontas.size();k++){
            JSONObject foto=new JSONObject();
            foto.put("id",UUID.randomUUID().toString());
            foto.put("grupo",grupo);
            foto.put("parte",k+1);
            foto.put("totalPartes",prontas.size());
            foto.put("data",agora);
            foto.put("atualizadoEm",agora);
            foto.put("status","aguardando");
            foto.put("jpegBase64",prontas.get(k));
            fotos.put(foto); }
        }catch(Exception e){}
        partesFotoCupom.clear();
        // leveza: foto enviada nao fica no aparelho (cache apagado)
        try{ new File(getCacheDir(),"foto-cupom.jpg").delete(); }
        catch(Exception e){}
        if(dlgFotoCupom!=null&&dlgFotoCupom.isShowing())dlgFotoCupom.dismiss();
        // sem mudou(): foto em base64 nao entra na pilha de desfazer
        estado.tocar(); salvarLocal();
        ultimoJson=estado.paraJson(); sincronizar(true);
        int n=prontas.size();
        new AlertDialog.Builder(this).setTitle("📸 Fotos enviadas pra Muse ler")
          .setMessage((n==1?"A foto do cupom foi guardada"
              :"As "+n+" partes do cupom foram guardadas")
            +" e já estão a caminho da Muse. Não precisa avisar em "
            +"lugar nenhum: eu leio os itens e os descontos na ordem, "
            +"completo a compra e o resultado aparece aqui no "
            +"histórico.")
          .setPositiveButton("Entendi",null).show();
      });
    }).start();
  }
  JSONObject notaLocalJson(Logica.NotaQrInfo local,String chave){
    try{
      JSONObject nota=new JSONObject();
      nota.put("ok",true); nota.put("emitente",local.emitente);
      nota.put("local",local.local); nota.put("data",local.data);
      nota.put("qtdLinhas",local.qtdLinhas);
      nota.put("subtotalCentavos",local.subtotalCentavos);
      nota.put("descontoCentavos",local.descontoCentavos);
      nota.put("descontoDiscriminadoCentavos",
        local.descontoDiscriminadoCentavos);
      nota.put("descontoSemDonoCentavos",local.descontoSemDonoCentavos);
      nota.put("totalCentavos",local.totalCentavos);
      JSONArray itens=new JSONArray();
      for(Logica.ItemNotaQr it:local.itens){
        JSONObject o=new JSONObject();
        o.put("nome",it.nome); o.put("item",it.item); o.put("marca",it.marca);
        o.put("codigo",it.codigo); o.put("unidade",it.unidade);
        o.put("qtd",it.qtd); o.put("porPeso",it.porPeso);
        o.put("pesoGramas",it.pesoGramas);
        o.put("precoCentavos",it.precoCentavos);
        o.put("totalCentavos",it.totalCentavos);
        o.put("descontoCentavos",it.descontoCentavos);
        itens.put(o); }
      nota.put("itens",itens);
      // hash da chave p/ dedupe, sem guardar a chave
      byte[] dig=java.security.MessageDigest.getInstance("SHA-256")
        .digest(chave.getBytes("UTF-8"));
      StringBuilder hex=new StringBuilder();
      for(byte b:dig)hex.append(String.format("%02x",b));
      nota.put("chaveHash",hex.toString());
      return nota;
    }catch(Exception e){ return null; }
  }
  JSONObject pedirNotaAoWorker(String chave,String conteudo,String html,Logica.PrazoConsulta prazo){
    try{
      if(prazo!=null&&prazo.estourou())return null;
      HttpURLConnection con=(HttpURLConnection)new URL(Config.ENDPOINT+"/qr").openConnection();
      conQrAtual=con;
      int t=prazo==null?8000:prazo.timeoutTentativaMs(8000);
      if(t<=0)return null;
      con.setConnectTimeout(Math.min(6000,t)); con.setReadTimeout(t);
      con.setRequestMethod("POST"); con.setDoOutput(true);
      con.setRequestProperty("Authorization","Bearer "+Config.TOKEN);
      con.setRequestProperty("Content-Type","application/json");
      con.setRequestProperty("User-Agent","AnotaAiMuse/1.22 (Android)");
      JSONObject corpo=new JSONObject(); corpo.put("chave",chave);
      if(conteudo!=null)corpo.put("conteudo",conteudo);
      if(html!=null)corpo.put("html",html);
      try(OutputStream os=con.getOutputStream()){ os.write(corpo.toString().getBytes("UTF-8")); }
      int cod=con.getResponseCode();
      InputStream in=cod>=200&&cod<300?con.getInputStream():con.getErrorStream();
      if(in==null)return null;
      return new JSONObject(new String(
        Logica.lerComPrazo(in,prazo,2*1024*1024,t),"UTF-8"));
    }catch(Exception e){ return null; }
  }
  /** Busca a pagina da SEFAZ como um navegador movel: cookies entre
      redirects (inclusive https->http), headers completos e charset da
      resposta (a pagina pode vir em ISO-8859-1: ler como UTF-8 quebrava
      o "Codigo:" acentuado e o parser nao achava item nenhum).
      Cada tentativa tem teto proprio (12s somando redirects): tentativa
      lenta nao come o prazo das outras nem o total de 45s. Devolve HTTP
      e erro pro diagnostico em vez de engolir tudo num null. */
  ResultadoBuscaQr buscarSefazDireto(String urlInicial,Logica.PrazoConsulta prazo){
    ResultadoBuscaQr resultado=new ResultadoBuscaQr();
    long limiteTentativa=System.currentTimeMillis()
      +Logica.TETO_TENTATIVA_QR_MS;
    Map<String,String> cookies=new LinkedHashMap<>();
    String url=urlInicial; java.util.Set<String> visitadas=new java.util.HashSet<>();
    for(int salto=0;salto<6;salto++){
      if(prazo!=null&&prazo.cancelado){ resultado.erro="cancelado"; return resultado; }
      if(prazo!=null&&prazo.restanteMs()<=0){
        resultado.erro="tempo esgotado"; return resultado; }
      long restaTentativa=limiteTentativa-System.currentTimeMillis();
      if(restaTentativa<=0){
        resultado.erro="tempo esgotado na tentativa"; return resultado; }
      if(!visitadas.add(url)){ resultado.erro="redirect em loop"; return resultado; }
      try{
        HttpURLConnection con=(HttpURLConnection)new URL(url).openConnection();
        conQrAtual=con;
        int t=(int)Math.min(restaTentativa,
          prazo==null?Logica.TETO_TENTATIVA_QR_MS
            :prazo.timeoutTentativaMs(Logica.TETO_TENTATIVA_QR_MS));
        if(t<=0){ resultado.erro="tempo esgotado"; return resultado; }
        con.setConnectTimeout(Math.min(6000,t)); con.setReadTimeout(t);
        con.setInstanceFollowRedirects(false);
        con.setRequestProperty("User-Agent",
          "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36");
        con.setRequestProperty("Accept",
          "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
        con.setRequestProperty("Accept-Language","pt-BR,pt;q=0.9");
        con.setRequestProperty("Upgrade-Insecure-Requests","1");
        if(!cookies.isEmpty()){
          StringBuilder ck=new StringBuilder();
          for(Map.Entry<String,String> e:cookies.entrySet()){
            if(ck.length()>0)ck.append("; ");
            ck.append(e.getKey()).append("=").append(e.getValue()); }
          con.setRequestProperty("Cookie",ck.toString()); }
        int cod=con.getResponseCode();
        resultado.http=cod;
        for(Map.Entry<String,List<String>> h:con.getHeaderFields().entrySet()){
          if(h.getKey()==null||!h.getKey().equalsIgnoreCase("Set-Cookie"))continue;
          for(String v:h.getValue()){
            String par=v.split(";")[0]; int eq=par.indexOf('=');
            if(eq>0)cookies.put(par.substring(0,eq).trim(),par.substring(eq+1).trim()); } }
        if(cod>=300&&cod<400){
          String loc=con.getHeaderField("Location");
          if(loc==null||loc.isEmpty()){
            resultado.erro="redirect sem destino"; return resultado; }
          url=new URL(new URL(url),loc).toString();
          continue; }
        if(cod!=200){
          resultado.erro="SEFAZ respondeu HTTP "+cod; return resultado; }
        byte[] bytes;
        long restaLeitura=limiteTentativa-System.currentTimeMillis();
        try(InputStream in=con.getInputStream()){
          bytes=Logica.lerComPrazo(in,prazo,3*1024*1024,
            Math.max(1,restaLeitura)); }
        String charset="UTF-8";
        String tipo=con.getContentType();
        if(tipo!=null){
          java.util.regex.Matcher mc=java.util.regex.Pattern.compile("(?i)charset=([\\w-]+)").matcher(tipo);
          if(mc.find())charset=mc.group(1); }
        String html=new String(bytes,charset);
        if(html.indexOf('\uFFFD')>=0){
          // charset mentiroso/ausente: tenta ISO-8859-1, comum em ASP.NET antigo
          String alt=new String(bytes,"ISO-8859-1");
          if(alt.indexOf('\uFFFD')<0)html=alt; }
        if(html.length()<=200){
          resultado.erro="resposta vazia da SEFAZ"; return resultado; }
        resultado.html=html; resultado.erro=""; resultado.urlFinal=url;
        resultado.cookies.putAll(cookies);
        return resultado;
      }catch(Exception e){
        resultado.erro=Logica.classificarErroRede(e);
        return resultado; }
    }
    resultado.erro="redirects demais";
    return resultado;
  }
  /** Requisicao a SEFAZ com cookies de sessao (formulario + imagem do
      captcha + envio precisam da mesma sessao), do aparelho dela. */
  static final class RespostaSefaz{
    byte[] bytes=null; String html="",urlFinal="",erro="sem resposta";
    int http=0; }
  RespostaSefaz requisicaoSefaz(String urlInicial,String metodo,
      Map<String,String> formulario,Map<String,String> cookies,
      Logica.PrazoConsulta prazo){
    return requisicaoSefaz(urlInicial,metodo,formulario,cookies,prazo,""); }
  RespostaSefaz requisicaoSefaz(String urlInicial,String metodo,
      Map<String,String> formulario,Map<String,String> cookies,
      Logica.PrazoConsulta prazo,String referer){
    RespostaSefaz r=new RespostaSefaz();
    String url=urlInicial; String metodoAtual=metodo;
    Map<String,String> corpo=formulario;
    for(int salto=0;salto<6;salto++){
      if(prazo!=null&&prazo.estourou()){ r.erro="tempo esgotado"; return r; }
      try{
        HttpURLConnection con=(HttpURLConnection)new URL(url).openConnection();
        conQrAtual=con;
        int t=prazo==null?12000:prazo.timeoutTentativaMs(12000);
        if(t<=0){ r.erro="tempo esgotado"; return r; }
        con.setConnectTimeout(Math.min(6000,t)); con.setReadTimeout(t);
        con.setInstanceFollowRedirects(false);
        con.setRequestMethod(metodoAtual);
        con.setRequestProperty("User-Agent",
          "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36");
        con.setRequestProperty("Accept",
          "text/html,application/xhtml+xml,application/xml;q=0.9,image/*,*/*;q=0.8");
        con.setRequestProperty("Accept-Language","pt-BR,pt;q=0.9");
        con.setRequestProperty("Upgrade-Insecure-Requests","1");
        con.setRequestProperty("Cache-Control","no-cache");
        if(referer!=null&&!referer.isEmpty())
          con.setRequestProperty("Referer",referer);
        if(!cookies.isEmpty()){
          StringBuilder ck=new StringBuilder();
          for(Map.Entry<String,String> e:cookies.entrySet()){
            if(ck.length()>0)ck.append("; ");
            ck.append(e.getKey()).append("=").append(e.getValue()); }
          con.setRequestProperty("Cookie",ck.toString()); }
        if("POST".equals(metodoAtual)&&corpo!=null){
          StringBuilder sb=new StringBuilder();
          for(Map.Entry<String,String> e:corpo.entrySet()){
            if(sb.length()>0)sb.append("&");
            sb.append(java.net.URLEncoder.encode(e.getKey(),"UTF-8"))
              .append("=")
              .append(java.net.URLEncoder.encode(e.getValue(),"UTF-8")); }
          byte[] dados=sb.toString().getBytes("UTF-8");
          con.setDoOutput(true);
          con.setRequestProperty("Content-Type",
            "application/x-www-form-urlencoded");
          con.setRequestProperty("Content-Length",
            String.valueOf(dados.length));
          try(OutputStream os=con.getOutputStream()){ os.write(dados); } }
        int cod=con.getResponseCode(); r.http=cod;
        for(Map.Entry<String,List<String>> h:con.getHeaderFields().entrySet()){
          if(h.getKey()==null||!h.getKey().equalsIgnoreCase("Set-Cookie"))continue;
          for(String v:h.getValue()){
            String par=v.split(";")[0]; int eq=par.indexOf('=');
            if(eq>0)cookies.put(par.substring(0,eq).trim(),
              par.substring(eq+1).trim()); } }
        if(cod>=300&&cod<400){
          String loc=con.getHeaderField("Location");
          if(loc==null||loc.isEmpty()){ r.erro="redirect sem destino"; return r; }
          url=new URL(new URL(url),loc).toString();
          metodoAtual="GET"; corpo=null; continue; }
        if(cod!=200){ r.erro="SEFAZ respondeu HTTP "+cod; return r; }
        try(InputStream in=con.getInputStream()){
          r.bytes=Logica.lerComPrazo(in,prazo,3*1024*1024,t); }
        String charset="UTF-8"; String tipo=con.getContentType();
        if(tipo!=null){
          java.util.regex.Matcher mc=java.util.regex.Pattern
            .compile("(?i)charset=([\\w-]+)").matcher(tipo);
          if(mc.find())charset=mc.group(1); }
        r.html=new String(r.bytes,charset);
        if(r.html.indexOf('\uFFFD')>=0){
          String alt=new String(r.bytes,"ISO-8859-1");
          if(alt.indexOf('\uFFFD')<0)r.html=alt; }
        r.urlFinal=url; r.erro="";
        return r;
      }catch(Exception e){
        r.erro=Logica.classificarErroRede(e); return r; }
    }
    r.erro="redirects demais"; return r;
  }
  /** Consulta COMPLETA da SEFAZ-SP dentro do app (Su: "ele tem que ler
      o QR code e identificar" + "tudo pelo app"): a pagina-resumo do QR
      nao discrimina desconto por item; a consulta publica por chave
      mostra o DANFE completo/abas, mas pede o codigo da imagem. O app
      busca o formulario do aparelho dela, mostra a imagem pra ela
      digitar o codigo aqui mesmo e envia. Se a SEFAZ discriminar, os
      descontos entram na conferencia; se nao, foto em partes e a
      reserva. Nunca inventa desconto. */
  /** Envia o diagnostico DIRETO pra Muse pelo backend isolado
      (estado sincronizado), um toque so (Su: "copiar diagnostico
      deveria te enviar direto" + tudo pelo app, sem colar no chat).
      Sem chave/CPF/query: sanitizado na Logica e no Estado. */
  void enviarDiagnosticoPraMuse(String textoDiagnostico,String tipo,
      Button botao){
    if(textoDiagnostico==null||textoDiagnostico.isEmpty())return;
    if(botao!=null){ botao.setEnabled(false);
      botao.setText("📤 Enviando diagnóstico…"); }
    synchronized(travaEstado){
      estado.adicionarDiagnostico(textoDiagnostico,
        versaoAtualNome(),tipo); }
    salvarLocal(); sincronizar(true);
    if(botao!=null)botao.setText("✓ Diagnóstico enviado pra Muse");
    Toast.makeText(this,"✓ Diagnóstico enviado pra Muse",
      Toast.LENGTH_LONG).show(); }
  /** Consulta completa numa WebView DENTRO do app, so quando a
      SEFAZ pede reCAPTCHA/hCaptcha (sem imagem pra digitar) ou nao
      entrega imagem reconhecivel: ela resolve a verificacao na
      pagina oficial, na mesma sessao, e o app le o resultado
      (HTML) e casa os descontos na conferencia. Tudo pelo app. */
  void abrirConsultaCompletaWebView(String urlInicial){
    // TELA CHEIA propria (ConsultaActivity), nao dialogo: o teclado
    // nao abria no campo da pagina dentro do AlertDialog nem com a
    // correcao da v1.31. La o campo dos caracteres e nativo do app.
    Intent i=new Intent(this,ConsultaActivity.class);
    i.putExtra("url",urlInicial);
    i.putExtra("chave",ultimaChaveQr);
    startActivityForResult(i,45);
  }
  /** Aplica os descontos discriminados da consulta completa (form
      com captcha ou WebView) na nota em conferencia. */
  void aplicarDescontosConsultaCompleta(
      final Logica.NotaQrInfo detalhadaFinal){
    aplicarDescontosConsultaCompleta(detalhadaFinal,false); }
  void aplicarDescontosConsultaCompleta(
      final Logica.NotaQrInfo detalhadaFinal,final boolean daFotoCupom){
    buscandoDescontoCompleto=false;
    if(notaQr==null||detalhadaFinal==null)return;
    long aplicado=0, jaDiscriminadoAntes=0;
    JSONArray itensAntes=notaQr.optJSONArray("itens");
    if(itensAntes!=null)for(int k=0;k<itensAntes.length();k++){
      JSONObject ni=itensAntes.optJSONObject(k);
      if(ni!=null)jaDiscriminadoAntes+=ni.optLong("descontoCentavos"); }
    // compra JA arquivada: o discriminado que ela ja tem (ex.: cupom
    // do Assai, Macarrao -2,00 + Molho -1,40 = 3,40) conta no sem-dono
    // — senao a mensagem dizia "ficam -11,98" em vez de -8,58
    if(conferenciaQr!=null&&conferenciaQr.existente!=null){
      long discriminadoArquivado=0;
      JSONArray itsArq=conferenciaQr.existente.optJSONArray("itens");
      if(itsArq!=null)for(int k=0;k<itsArq.length();k++){
        JSONObject ni=itsArq.optJSONObject(k);
        if(ni!=null)discriminadoArquivado+=ni.optLong("descontoCentavos"); }
      jaDiscriminadoAntes=Math.max(jaDiscriminadoAntes,
        discriminadoArquivado); }
    final long jaDiscriminadoFinal=jaDiscriminadoAntes;
    if(detalhadaFinal.descontoDiscriminadoCentavos>0){
      Logica.NotaQrInfo resumo=new Logica.NotaQrInfo();
      resumo.descontoCentavos=notaQr.optLong("descontoCentavos");
      JSONArray itensNota=notaQr.optJSONArray("itens");
      if(itensNota!=null)for(int k=0;k<itensNota.length();k++){
        JSONObject ni=itensNota.optJSONObject(k);
        Logica.ItemNotaQr it=new Logica.ItemNotaQr();
        if(ni!=null){ it.nome=ni.optString("nome");
          it.codigo=ni.optString("codigo");
          it.precoCentavos=ni.optLong("precoCentavos");
          it.descontoCentavos=ni.optLong("descontoCentavos"); }
        resumo.itens.add(it); }
      aplicado=Logica.aplicarDescontosDetalhados(resumo,detalhadaFinal);
      try{
        if(itensNota!=null)for(int k=0;k<itensNota.length()
            &&k<resumo.itens.size();k++){
          JSONObject ni=itensNota.optJSONObject(k);
          if(ni!=null)ni.put("descontoCentavos",
            resumo.itens.get(k).descontoCentavos); }
        notaQr.put("descontoDiscriminadoCentavos",
          resumo.descontoDiscriminadoCentavos);
        notaQr.put("descontoSemDonoCentavos",
          resumo.descontoSemDonoCentavos);
      }catch(Exception e){}
    }
    if(aplicado>jaDiscriminadoAntes){
      final JSONObject notaAtual=notaQr;
      new Thread(()->{
        Estado.ConferenciaQr novoPreparo;
        synchronized(travaEstado){
          novoPreparo=estado.prepararConferenciaQr(notaAtual); }
        handler.post(()->{
          conferenciaQr=novoPreparo; estadoConferencia=estado;
          desenhar();
          long semDono=Math.max(0,notaAtual.optLong("descontoCentavos")
            -Math.max(notaAtual.optLong("descontoDiscriminadoCentavos"),
              jaDiscriminadoFinal));
          new AlertDialog.Builder(this)
            .setTitle(daFotoCupom
              ?(semDono==0?"✓ Descontos lidos do cupom"
                :"✓ Descontos lidos do cupom — em parte")
              :(semDono==0?"✓ Nota completa lida"
                :"✓ Nota completa lida — desconto em parte"))
            .setMessage(semDono==0
              ?(daFotoCupom
                ?"Li as linhas \"Desconto no item\" da foto e fechei "
                  +"o desconto total. Confere na lista e toca em "
                  +"Completar/Arquivar."
                :"Li a nota completa na SEFAZ: ela discriminou o "
                  +"desconto de cada item e fechou o total. Confere na "
                  +"lista e toca em Completar/Arquivar.")
              :(daFotoCupom
                ?"Li parte dos descontos da foto; ainda ficam −"
                  +Logica.fmt(semDono)+" sem item identificado. "
                  +"Fotografa mais de perto, com zoom, a parte que "
                  +"faltou — ou envia as fotos pra Muse ler."
                :"Li a nota completa na SEFAZ e identifiquei parte do "
                  +"desconto; ainda ficam −"+Logica.fmt(semDono)
                  +" sem item identificado. A reserva é fotografar o "
                  +"cupom aqui no app: eu leio as linhas \"Desconto "
                  +"no item\" sozinha."))
            .setPositiveButton("Entendi",null).show();
        });
      }).start();
    } else {
      // honesto: a nota completa foi lida, mas nao discrimina o
      // desconto por item (so o total no rodape) — nada de ratear
      // sem-dono = desconto total - o que JA esta discriminado
      // (nota relida + compra arquivada); nunca o total inteiro
      long semDono=Math.max(0,
        notaQr.optLong("descontoCentavos")-jaDiscriminadoAntes);
      String msg=daFotoCupom
        ?"Li a foto do cupom, mas os descontos dela já estavam "
          +"identificados nessa compra"
          +(semDono>0?" — ainda ficam −"+Logica.fmt(semDono)
            +" sem item identificado":"")+"."
        :detalhadaFinal.itens.isEmpty()
        ?"A página da nota completa abriu, mas eu não reconheci os "
          +"itens nela, então não consegui identificar o desconto "
          +"de cada item."
        :"Li a nota completa na SEFAZ, item a item, mas ela não "
          +"discrimina o desconto de cada item — só mostra o "
          +"desconto total no rodapé"
          +(semDono>0?", e ficam −"+Logica.fmt(semDono)
            +" sem item identificado":"")
          +". Não vou inventar de qual item é.";
      AlertDialog.Builder dlg=new AlertDialog.Builder(this)
        .setTitle(daFotoCupom?"🏷️ Descontos do cupom"
          :"✓ Nota completa lida")
        .setMessage(msg+(daFotoCupom?""
          :" A reserva é fotografar o cupom aqui no app mesmo — "
            +"eu leio as linhas \"Desconto no item\" sozinha, numa "
            +"foto só com zoom."))
        .setNegativeButton("Fechar",null);
      if(!daFotoCupom)dlg.setPositiveButton("📸 Fotografar o cupom",
        (d,w)->fotografarCupomInteiro());
      dlg.show(); } }
  void buscarDescontoConsultaCompleta(){
    if(buscandoDescontoCompleto||notaQr==null)return;
    if(ultimaChaveQr.length()!=44){
      Toast.makeText(this,"Lê o QR do cupom de novo pra eu buscar a "
        +"consulta completa.",Toast.LENGTH_LONG).show(); return; }
    buscandoDescontoCompleto=true;
    final String chave=ultimaChaveQr;
    final String htmlResumo=ultimoHtmlResumoQr;
    final String urlResumo=ultimaUrlResumoQr;
    final Map<String,String> cookiesDoResumo=new LinkedHashMap<>();
    synchronized(cookiesResumoQr){ cookiesDoResumo.putAll(cookiesResumoQr); }
    final Map<String,String> cookiesSessao=new LinkedHashMap<>();
    // Abertura do formulario: varias entradas legitimas, com progresso,
    // prazo e Cancelar (v1.24: GET unico na ConsultaPublica.aspx falhou
    // sem causa, formulario/captcha nunca abriram — video da Su).
    final Logica.PrazoConsulta prazo=
      new Logica.PrazoConsulta(Logica.PRAZO_CONSULTA_QR_MS);
    final java.util.concurrent.atomic.AtomicBoolean encerrada=
      new java.util.concurrent.atomic.AtomicBoolean(false);
    final String[] etapaAtual={"Abrindo a consulta completa da SEFAZ…"};
    LinearLayout caixaProg=new LinearLayout(this);
    caixaProg.setOrientation(LinearLayout.VERTICAL);
    caixaProg.setPadding(dp(20),dp(10),dp(20),dp(4));
    final TextView txtEtapa=texto(etapaAtual[0],17,COR_TEXTO,false);
    caixaProg.addView(txtEtapa);
    ProgressBar girando=new ProgressBar(this);
    LinearLayout.LayoutParams lpG=new LinearLayout.LayoutParams(dp(48),dp(48));
    lpG.gravity=Gravity.CENTER_HORIZONTAL; lpG.topMargin=dp(14);
    lpG.bottomMargin=dp(6); caixaProg.addView(girando,lpG);
    caixaProg.addView(texto("Se a SEFAZ não responder, eu paro sozinha e "
      +"te mostro o motivo de cada tentativa.",14,CINZA,false));
    final AlertDialog dlgProg=new AlertDialog.Builder(this)
      .setTitle("🔎 Consulta completa da SEFAZ").setView(caixaProg)
      .setCancelable(false).setNegativeButton("Cancelar",null).create();
    final Runnable[] relogio=new Runnable[1];
    relogio[0]=()->{
      if(encerrada.get()||!dlgProg.isShowing())return;
      txtEtapa.setText(etapaAtual[0]+"\n⏳ faltam "
        +prazo.restanteSegundos()+"s no máximo");
      handler.postDelayed(relogio[0],250); };
    dlgProg.setOnShowListener(d->{
      dlgProg.getButton(AlertDialog.BUTTON_NEGATIVE)
        .setOnClickListener(v->{
          if(!encerrada.compareAndSet(false,true))return;
          prazo.cancelado=true;
          HttpURLConnection c=conQrAtual; if(c!=null)c.disconnect();
          handler.removeCallbacks(relogio[0]);
          buscandoDescontoCompleto=false; conQrAtual=null;
          if(dlgProg.isShowing())dlgProg.dismiss();
          Toast.makeText(this,"Abertura cancelada. A conferência "
            +"continua aqui.",Toast.LENGTH_LONG).show(); });
      handler.post(relogio[0]); });
    dlgProg.show();
    final java.util.function.Consumer<String> etapa=msg->handler.post(()->{
      etapaAtual[0]=msg;
      if(dlgProg.isShowing()&&!encerrada.get())
        txtEtapa.setText(msg+"\n⏳ faltam "+prazo.restanteSegundos()
          +"s no máximo"); });
    new Thread(()->{
      final List<Logica.TentativaQr> diagnostico=new ArrayList<>();
      Logica.FormularioConsultaPublica form=null;
      Bitmap imagemCaptcha=null;
      String urlWebView="";
      List<String[]> entradas=
        Logica.urlsConsultaCompleta(htmlResumo,urlResumo);
      for(int t=0;t<entradas.size()&&form==null;t++){
        if(prazo.estourou())break;
        String rotulo=entradas.get(t)[0], urlForm=entradas.get(t)[1];
        etapa.accept("Abrindo a consulta completa da SEFAZ… tentativa "
          +(t+1)+" de "+entradas.size());
        // link do resumo entra com a sessao do resumo; entradas
        // oficiais comecam sessao nova (cookie velho pode barrar)
        final Map<String,String> cookies=new LinkedHashMap<>(
          t==0&&urlForm.equals(Logica.extrairLinkConsultaPublica(
            htmlResumo,urlResumo))?cookiesDoResumo
            :new LinkedHashMap<String,String>());
        long ini=System.currentTimeMillis();
        // sessao DESTA entrada (antes todas dividiam cookiesSessao e
        // uma entrada contaminava a outra)
        RespostaSefaz pagina=requisicaoSefaz(urlForm,"GET",null,cookies,
          prazo,t==0?urlResumo:"");
        long ms=System.currentTimeMillis()-ini;
        if(pagina.html.isEmpty()){
          diagnostico.add(new Logica.TentativaQr(rotulo,pagina.http,ms,
            pagina.erro.isEmpty()?"sem resposta":pagina.erro));
          continue; }
        String urlPagina=pagina.urlFinal.isEmpty()?urlForm:pagina.urlFinal;
        Logica.FormularioConsultaPublica candidato=
          Logica.parseFormularioConsultaPublica(pagina.html,urlPagina);
        // captcha dentro de iframe: busca o iframe na mesma sessao
        // e procura a imagem la dentro
        if(!candidato.utilizavel()
            &&!candidato.urlIframeCaptcha.isEmpty()
            &&!prazo.estourou()){
          RespostaSefaz ifr=requisicaoSefaz(candidato.urlIframeCaptcha,
            "GET",null,cookies,prazo,urlPagina);
          if(!ifr.html.isEmpty()){
            Logica.FormularioConsultaPublica dentro=
              Logica.parseFormularioConsultaPublica(ifr.html,
                ifr.urlFinal.isEmpty()?candidato.urlIframeCaptcha
                  :ifr.urlFinal);
            if(dentro.utilizavel()){
              if(dentro.campoChave.isEmpty())
                dentro.campoChave=candidato.campoChave;
              if(dentro.campoCaptcha.isEmpty())
                dentro.campoCaptcha=candidato.campoCaptcha;
              dentro.resumoEstrutura=candidato.resumoEstrutura
                +" | iframe: "+dentro.resumoEstrutura;
              candidato=dentro; } } }
        // reCAPTCHA/hCaptcha OU formulario sem imagem reconhecivel
        // (diagnostico v1.26): WebView na pagina oficial e a saida
        if(urlWebView.isEmpty()
            &&(candidato.ehRecaptchaOuHcaptcha()
              ||!candidato.campoChave.isEmpty()))
          urlWebView=urlPagina;
        if(!candidato.utilizavel()){
          diagnostico.add(new Logica.TentativaQr(rotulo,pagina.http,ms,
            candidato.motivoNaoUtilizavel())
            .comEstrutura(candidato.resumoEstrutura));
          continue; }
        // formulario serve: busca a imagem do codigo na mesma sessao,
        // percorrendo as candidatas ate uma decodificar
        Bitmap bmp=null; String erroImg="a imagem do código não abriu";
        int httpImg=0;
        if(!candidato.imagemCaptchaBase64.isEmpty()){
          try{ byte[] dados=android.util.Base64.decode(
              candidato.imagemCaptchaBase64,android.util.Base64.DEFAULT);
            bmp=BitmapFactory.decodeByteArray(dados,0,dados.length);
          }catch(Exception e){} }
        for(String urlImg:candidato.candidatasImagemCaptcha){
          if(bmp!=null||prazo.estourou())break;
          RespostaSefaz img=requisicaoSefaz(urlImg,"GET",null,cookies,
            prazo,urlPagina);
          httpImg=img.http;
          if(img.bytes!=null)
            bmp=BitmapFactory.decodeByteArray(img.bytes,0,img.bytes.length);
          if(bmp!=null){ candidato.urlImagemCaptcha=urlImg; break; }
          if(!img.erro.isEmpty())erroImg=img.erro; }
        if(bmp==null){
          diagnostico.add(new Logica.TentativaQr(rotulo+" — imagem do código",
            httpImg,System.currentTimeMillis()-ini,erroImg)
            .comEstrutura(candidato.resumoEstrutura));
          if(urlWebView.isEmpty())urlWebView=urlPagina;
          continue; }
        diagnostico.add(new Logica.TentativaQr(rotulo,pagina.http,
          System.currentTimeMillis()-ini,"formulário abriu ✓"));
        form=candidato; imagemCaptcha=bmp;
        synchronized(cookiesSessao){
          cookiesSessao.clear(); cookiesSessao.putAll(cookies); }
      }
      final Logica.FormularioConsultaPublica formFinal=form;
      final Bitmap captchaFinal=imagemCaptcha;
      final String urlWebViewFinal=urlWebView;
      final String textoDiagnostico=
        Logica.formatarDiagnosticoQr(diagnostico);
      handler.post(()->{
        if(!encerrada.compareAndSet(false,true))return; // cancelou
        handler.removeCallbacks(relogio[0]);
        conQrAtual=null;
        if(dlgProg.isShowing())dlgProg.dismiss();
        if(formFinal==null||captchaFinal==null){
          // reCAPTCHA/hCaptcha ou imagem nao reconhecivel: abre a
          // pagina oficial numa WebView dentro do app pra ela
          // resolver na mesma sessao (tudo pelo app)
          if(!urlWebViewFinal.isEmpty()){
            abrirConsultaCompletaWebView(urlWebViewFinal);
            return; }
          buscandoDescontoCompleto=false;
          LinearLayout opcoes=new LinearLayout(this);
          opcoes.setOrientation(LinearLayout.VERTICAL);
          opcoes.setPadding(dp(18),dp(8),dp(18),dp(4));
          opcoes.addView(texto("A SEFAZ não entregou o formulário da "
            +"consulta completa em nenhuma entrada. O motivo de cada "
            +"tentativa está aqui embaixo — toca em Enviar "
            +"diagnóstico pra Muse que ele vai direto pra mim, sem "
            +"copiar nem colar. A reserva é fotografar o cupom em "
            +"partes, aqui no app mesmo.",
            16,COR_TEXTO,false));
          if(!textoDiagnostico.isEmpty()){
            TextView tvDiag=texto(textoDiagnostico,13,CINZA,false);
            tvDiag.setPadding(0,dp(10),0,0); opcoes.addView(tvDiag); }
          final AlertDialog[] caixaErro=new AlertDialog[1];
          String[][] botoes={{"🔄 Tentar de novo","retry"},
            {"📸 Fotografar em partes","foto"},
            {"📤 Enviar diagnóstico pra Muse","enviarDiag"},
            {"← Voltar","voltar"}};
          for(String[] b:botoes){
            Button btn=botaoSuave(b[0]);
            LinearLayout.LayoutParams lpB=new LinearLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,dpAltCard(ALT_BOTAO_LINHA));
            lpB.topMargin=dp(8); btn.setLayoutParams(lpB);
            final String acao=b[1];
            btn.setOnClickListener(v->{
              if("enviarDiag".equals(acao)){
                enviarDiagnosticoPraMuse(textoDiagnostico,
                  "consulta-completa",btn);
                return; }
              caixaErro[0].dismiss();
              if("retry".equals(acao))buscarDescontoConsultaCompleta();
              else if("foto".equals(acao))fotografarCupomInteiro(); });
            opcoes.addView(btn); }
          ScrollView rolagem=new ScrollView(this); rolagem.addView(opcoes);
          caixaErro[0]=new AlertDialog.Builder(this)
            .setTitle("🔎 Consulta completa não abriu")
            .setView(rolagem).create();
          caixaErro[0].show();
          return; }
        LinearLayout caixa=new LinearLayout(this);
        caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(18),dp(10),dp(18),dp(4));
        caixa.addView(texto("A SEFAZ pede o código da imagem pra mostrar "
          +"a consulta completa, com o desconto de cada item. Digita o "
          +"código aqui que eu busco e completo — tudo pelo app.",
          15,COR_TEXTO,false));
        ImageView imgView=new ImageView(this);
        imgView.setImageBitmap(captchaFinal);
        imgView.setAdjustViewBounds(true);
        LinearLayout.LayoutParams lpImg=new LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,dp(90));
        lpImg.topMargin=dp(12); lpImg.bottomMargin=dp(8);
        imgView.setLayoutParams(lpImg); caixa.addView(imgView);
        final EditText campoCodigo=new EditText(this);
        campoCodigo.setHint("Código da imagem");
        campoCodigo.setTextSize(20);
        campoCodigo.setGravity(Gravity.CENTER);
        // codigo nao e palavra: sem previsao/correcao do teclado
        campoCodigo.setInputType(InputType.TYPE_CLASS_TEXT
          |InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
          |InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        caixa.addView(campoCodigo);
        final int[] candidataAtual={0};
        AlertDialog dlgCaptcha=new AlertDialog.Builder(this)
          .setTitle("🔎 Consulta completa da SEFAZ").setView(caixa)
          .setNeutralButton("🔄 Trocar imagem",(d,w)->{})
          .setPositiveButton("Buscar desconto",(d,w)->{
            String codigo=campoCodigo.getText().toString().trim();
            if(codigo.isEmpty()){
              buscandoDescontoCompleto=false;
              Toast.makeText(this,"Digita o código da imagem pra eu "
                +"buscar.",Toast.LENGTH_LONG).show(); return; }
            enviarConsultaCompleta(formFinal,cookiesSessao,chave,codigo);
          })
          .setNegativeButton("Cancelar",(d,w)->
            buscandoDescontoCompleto=false)
          .setOnCancelListener(d->buscandoDescontoCompleto=false)
          .create();
        // "Trocar imagem" nao fecha o dialogo: percorre as candidatas
        // (selos ja excluidos na Logica); acabando as candidatas,
        // recarrega o formulario pra SEFAZ gerar um codigo novo.
        dlgCaptcha.setOnShowListener(d->{
          Button btnTrocar=dlgCaptcha.getButton(
            AlertDialog.BUTTON_NEUTRAL);
          if(btnTrocar==null)return;
          btnTrocar.setOnClickListener(v->{
            List<String> candidatas=formFinal.candidatasImagemCaptcha;
            if(candidataAtual[0]+1<candidatas.size()){
              candidataAtual[0]++;
              final String urlCandidata=
                candidatas.get(candidataAtual[0]);
              formFinal.urlImagemCaptcha=urlCandidata;
              campoCodigo.setText("");
              Toast.makeText(this,"Trocando a imagem do código…",
                Toast.LENGTH_SHORT).show();
              new Thread(()->{
                RespostaSefaz img=requisicaoSefaz(urlCandidata,"GET",
                  null,cookiesSessao,new Logica.PrazoConsulta(
                    Logica.PRAZO_CONSULTA_QR_MS));
                final Bitmap bmp=img.bytes==null?null
                  :BitmapFactory.decodeByteArray(
                    img.bytes,0,img.bytes.length);
                handler.post(()->{
                  if(bmp!=null)imgView.setImageBitmap(bmp);
                  else Toast.makeText(this,"Essa imagem não abriu — "
                    +"toca em Trocar imagem de novo.",
                    Toast.LENGTH_LONG).show(); });
              }).start();
            }else{
              // sem mais candidatas: recarrega codigo novo na SEFAZ
              dlgCaptcha.dismiss();
              buscandoDescontoCompleto=false;
              buscarDescontoConsultaCompleta();
            } });
        });
        dlgCaptcha.show();
      });
    }).start();
  }
  void enviarConsultaCompleta(
      final Logica.FormularioConsultaPublica form,
      final Map<String,String> cookies,final String chave,
      final String codigoCaptcha){
    final Logica.PrazoConsulta prazo=
      new Logica.PrazoConsulta(Logica.PRAZO_CONSULTA_QR_MS);
    Toast.makeText(this,"Buscando o desconto por item na SEFAZ…",
      Toast.LENGTH_SHORT).show();
    new Thread(()->{
      Map<String,String> campos=new LinkedHashMap<>(form.campos);
      campos.put(form.campoChave,chave);
      campos.put(form.campoCaptcha,codigoCaptcha);
      RespostaSefaz resp=requisicaoSefaz(form.acao,"POST",campos,
        cookies,prazo);
      // a resposta pode ser o DANFE completo ou trazer link pras abas
      Logica.NotaQrInfo detalhada=resp.html.isEmpty()?null
        :Logica.parseNfceHtml(resp.html);
      if((detalhada==null||detalhada.descontoDiscriminadoCentavos==0)
          &&!resp.html.isEmpty()&&!prazo.estourou()){
        String link=Logica.extrairLinkConsultaDetalhada(resp.html,
          resp.urlFinal.isEmpty()?form.acao:resp.urlFinal);
        if(link!=null){
          RespostaSefaz abas=requisicaoSefaz(link,"GET",null,cookies,prazo);
          if(!abas.html.isEmpty()){
            Logica.NotaQrInfo viaAbas=Logica.parseNfceHtml(abas.html);
            if(viaAbas.descontoDiscriminadoCentavos>0)detalhada=viaAbas; } } }
      final Logica.NotaQrInfo detalhadaFinal=detalhada;
      final String classificacao=resp.html.isEmpty()?"erro-sefaz"
        :Logica.classificarHtmlSefaz(resp.html,detalhada);
      handler.post(()->{
        if(notaQr==null){ buscandoDescontoCompleto=false; return; }
        boolean semItens=detalhadaFinal==null
          ||detalhadaFinal.itens.isEmpty();
        if(semItens&&"captcha".equals(classificacao)){
          buscandoDescontoCompleto=false;
          new AlertDialog.Builder(this)
            .setTitle("🔎 Código recusado")
            .setMessage("A SEFAZ recusou o código da imagem. Tenta "
              +"de novo — vem uma imagem nova. A reserva é "
              +"fotografar o cupom em partes, aqui no app mesmo.")
            .setPositiveButton("📸 Fotografar em partes",
              (d,w)->fotografarCupomInteiro())
            .setNegativeButton("Fechar",null).show();
          return; }
        // mesmo caminho da tela cheia: aplica o que a nota completa
        // discrimina e avisa "✓ Nota completa lida" (ou honesto)
        aplicarDescontosConsultaCompleta(detalhadaFinal==null
          ?new Logica.NotaQrInfo():detalhadaFinal);
      });
    }).start();
  }
  void desenharConferenciaQr(){
    // SO desenha o preparo pronto (background, uma vez): nada de
    // reconhecer/casar/classificar aqui na thread principal (ANR 15/12)
    final Estado.ConferenciaQr conf=conferenciaQr;
    JSONObject nota=notaQr;
    if(conf==null){ conteudo.addView(texto(
      "Preparando a conferência…",16,COR_TEXTO,false)); return; }
    JSONObject jaArquivada=conf.existente;
    final JSONObject planoCompletar=conf.plano;
    LinearLayout cab=new LinearLayout(this); cab.setOrientation(LinearLayout.VERTICAL);
    aplicarCard(cab);
    String local=nota.optString("local","");
    cab.addView(texto(local.isEmpty()?nota.optString("emitente","Mercado"):"📍 "+local,
      22,COR_TEXTO,true));
    if(!nota.optString("emitente","").isEmpty()&&!local.isEmpty())
      cab.addView(texto(nota.optString("emitente"),14,CINZA,false));
    if(nota.optLong("data")>0){
      SimpleDateFormat df=new SimpleDateFormat("dd/MM/yyyy 'às' HH:mm",new Locale("pt","BR"));
      cab.addView(texto(df.format(new Date(nota.optLong("data"))),16,CINZA,false)); }
    cab.addView(texto(Logica.fmt(nota.optLong("totalCentavos")),30,COR_ESC,true));
    String det="Subtotal "+Logica.fmt(nota.optLong("subtotalCentavos"));
    if(nota.optLong("descontoCentavos")>0)
      det+="  ·  desconto −"+Logica.fmt(nota.optLong("descontoCentavos"));
    cab.addView(texto(det,16,COR_TEXTO,false));
    LinearLayout.LayoutParams lpCab=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
    lpCab.topMargin=dp(10); lpCab.bottomMargin=dp(6); cab.setLayoutParams(lpCab);
    conteudo.addView(cab);
    // Escolha dela: a compra INTEIRA e Mensal ou Extra (16/12: nota
    // antiga de novembro caiu Mista so porque parte nao casou com o
    // modelo atual). Automatico continua valendo se ela nao tocar;
    // item a item continua trocavel embaixo. Ja arquivada: troca so a
    // classificacao, valor/item da nota seguem travados.
    {
      JSONArray itsSel=jaArquivada!=null?jaArquivada.optJSONArray("itens")
        :nota.optJSONArray("itens");
      boolean temM=false,temE=false,temPendente=false;
      if(itsSel!=null)for(int k=0;k<itsSel.length();k++){
        JSONObject itS=itsSel.optJSONObject(k); if(itS==null)continue;
        String classeBruta=itS.optString("classe","");
        if(jaArquivada==null&&classeBruta.isEmpty())temPendente=true;
        else if(Estado.TIPO_POR_FORA.equals(Estado.classeItem(itS))
          &&!itS.optBoolean("infiltrado"))temE=true; else temM=true; }
      String tipoAtual=temPendente?""
        :(temM&&temE?Estado.TIPO_MISTA
        :(temE?Estado.TIPO_POR_FORA:Estado.TIPO_MENSAL));
      java.util.Calendar calNota=java.util.Calendar.getInstance();
      java.util.Calendar calHoje=java.util.Calendar.getInstance();
      if(nota.optLong("data")>0)calNota.setTimeInMillis(nota.optLong("data"));
      boolean notaAntiga=nota.optLong("data")>0
        &&(calNota.get(java.util.Calendar.YEAR)!=calHoje.get(java.util.Calendar.YEAR)
          ||calNota.get(java.util.Calendar.MONTH)!=calHoje.get(java.util.Calendar.MONTH));
      LinearLayout caixaTipo=new LinearLayout(this);
      caixaTipo.setOrientation(LinearLayout.VERTICAL); aplicarCard(caixaTipo);
      boolean classeIncerta=jaArquivada==null
        &&nota.optBoolean("classeIncerta")
        &&!nota.optBoolean("classeEscolhida");
      caixaTipo.addView(texto("Essa compra é:",17,COR_TEXTO,true));
      if(classeIncerta)caixaTipo.addView(texto(
        Estado.TIPO_MENSAL.equals(nota.optString("classeSugerida"))
        ?"Sem lista mensal pra comparar, não vou presumir Extra. "
          +"Sugestão: Mensal, porque é compra grande de mercado. "
          +"Toca numa opção pra liberar o arquivar."
        :"Sem lista mensal pra comparar. Toca em Mensal ou Extra "
          +"pra liberar o arquivar.",15,CINZA,false));
      if(notaAntiga)caixaTipo.addView(texto(
        "Nota de outro mês: me diz se era a compra mensal daquele mês "
        +"ou uma extra — o automático só conhece a lista de hoje.",
        15,CINZA,false));
      LinearLayout fileiraTipo=new LinearLayout(this);
      fileiraTipo.setOrientation(LinearLayout.HORIZONTAL);
      final JSONObject notaSel=nota, arquivadaSel=jaArquivada;
      String[][] opcoes={{Estado.TIPO_MENSAL,"🛒 Mensal inteira"},
        {Estado.TIPO_POR_FORA,"🧺 Extra inteira"}};
      for(String[] op:opcoes){
        final String tipoOp=op[0];
        boolean selecionado=!classeIncerta
          &&!Estado.TIPO_MISTA.equals(tipoAtual)
          &&tipoOp.equals(tipoAtual);
        Button bTipo=botaoLinha(selecionado
          ?botaoPrimario("✓ "+op[1]):botaoSuave(op[1]));
        bTipo.setContentDescription(op[1]
          +(selecionado?", selecionado":", tocar pra selecionar"));
        bTipo.setOnClickListener(v->{
          if(arquivadaSel!=null){
            if(estado.reclassificarCompra(arquivadaSel,tipoOp)){
              toast("Compra agora é "+Estado.flagTipo(tipoOp)
                +" ✓ (só a classificação; valores da nota intactos)");
              mudou(); } }
          else { Estado.definirClasseNota(notaSel,tipoOp); desenhar(); } });
        LinearLayout.LayoutParams lpTipo=new LinearLayout.LayoutParams(
          0,dpAltCard(ALT_BOTAO_LINHA),1);
        lpTipo.topMargin=dp(8);
        if(fileiraTipo.getChildCount()>0)lpTipo.leftMargin=dp(8);
        fileiraTipo.addView(bTipo,lpTipo); }
      caixaTipo.addView(fileiraTipo);
      if(Estado.TIPO_MISTA.equals(tipoAtual)&&!classeIncerta)
        caixaTipo.addView(texto("Agora está automática (Mista). "
          +"Tocando num botão, a compra toda vira aquilo.",14,CINZA,false));
      LinearLayout.LayoutParams lpCaixa=new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
      lpCaixa.bottomMargin=dp(10); caixaTipo.setLayoutParams(lpCaixa);
      conteudo.addView(caixaTipo);
      if(jaArquivada==null){
        final CheckBox fechar=new CheckBox(this);
        fechar.setText("Fechar a lista mensal junto");
        fechar.setTextSize(16); fechar.setChecked(fecharListaQr);
        fechar.setOnCheckedChangeListener((b,m)->fecharListaQr=m);
        LinearLayout.LayoutParams lpFechar=new LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.WRAP_CONTENT);
        lpFechar.bottomMargin=dp(10);
        conteudo.addView(fechar,lpFechar); }
    }
    if(jaArquivada!=null){
      LinearLayout aviso=new LinearLayout(this); aviso.setOrientation(LinearLayout.VERTICAL);
      aplicarCardDestaque(aviso);
      aviso.addView(texto("✓ Essa compra já está no histórico",19,COR_ESC,true));
      JSONArray atualizacoes=planoCompletar==null?null
        :planoCompletar.optJSONArray("atualizacoes");
      boolean temNovidade=planoCompletar!=null
        &&planoCompletar.optBoolean("temNovidade");
      long faltaDesconto=planoCompletar==null?0
        :planoCompletar.optLong("faltaDescontoCentavos");
      if(!temNovidade&&faltaDesconto>0){
        // honesto: nao esta completa, a SEFAZ nao discrimina o desconto
        aviso.addView(texto(planoCompletar.optString("resumo"),
          15,COR_TEXTO,false));
      } else if(!temNovidade){
        aviso.addView(texto("Ela já está completa: esse cupom não traz "
          +"nenhum desconto nem dado novo pra preencher. Não vou arquivar "
          +"de novo pra não duplicar.",15,COR_TEXTO,false));
      } else {
        aviso.addView(texto("Não vou arquivar de novo pra não duplicar — "
          +"mas esse cupom traz informação que faltava nela. Confere o que "
          +"vai ser preenchido (o total da compra não muda):",15,COR_TEXTO,false));
        for(int k=0;k<atualizacoes.length();k++){
          JSONObject at=atualizacoes.optJSONObject(k); if(at==null)continue;
          TextView tvItem=texto(at.optString("rotulo"),16,COR_TEXTO,true);
          tvItem.setPadding(0,dp(10),0,0); aviso.addView(tvItem);
          JSONArray mudancas=at.optJSONArray("mudancas");
          if(mudancas!=null)for(int j=0;j<mudancas.length();j++){
            String m=mudancas.optString(j);
            TextView tvM=texto("    "+m,15,
              m.startsWith("🏷️")?0xFF2E7D32:COR_TEXTO,false);
            tvM.setPadding(0,dp(2),0,0); aviso.addView(tvM); }
        }
        // detalhe tecnico resumido numa linha so (nada de "codigo da
        // nota guardado" repetido em cada item)
        String resumoTecnico=planoCompletar.optString("resumoTecnico","");
        if(!resumoTecnico.isEmpty()){
          TextView tvTec=texto(resumoTecnico,14,CINZA,false);
          tvTec.setPadding(0,dp(10),0,0); aviso.addView(tvTec); }
        TextView tvResumo=texto(planoCompletar.optString("resumo"),
          16,COR_ESC,true);
        tvResumo.setPadding(0,dp(12),0,0); aviso.addView(tvResumo);
      }
      LinearLayout.LayoutParams lpA=new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
      lpA.bottomMargin=dp(10); aviso.setLayoutParams(lpA); conteudo.addView(aviso);
    }
    // classificacao/casamento ja vieram prontos do preparo em background.
    // Compra ja arquivada: classificacao/nome/marca vem da compra que ja
    // esta no historico (base 13/12: cenoura/margarina/requeijao sao os
    // infiltrados; "Ref mid baun/lim" e item da lista)
    JSONArray itens=nota.optJSONArray("itens");
    java.util.Map<Integer,JSONObject> existentePorNota=conf.existentePorNota;
    long infiltradosTotal=0, mensalTotal=0, extraTotal=0, pendenteTotal=0;
    // flag por item so em nota MISTA (Su: "pra que uma cesta em cada nome?")
    boolean temMensalNota=false, temExtraNota=false;
    if(itens!=null) for(int k=0;k<itens.length();k++){
      JSONObject ni0=itens.optJSONObject(k); if(ni0==null)continue;
      JSONObject ex0=existentePorNota.get(k);
      boolean inf0=ex0!=null?ex0.optBoolean("infiltrado"):ni0.optBoolean("infiltrado");
      String classe0=ex0!=null?Estado.classeItem(ex0):Estado.classeItem(ni0);
      if(Estado.TIPO_POR_FORA.equals(classe0)&&!inf0)temExtraNota=true;
      else temMensalNota=true; }
    boolean notaMista=temMensalNota&&temExtraNota;
    // CORACAO DO APP: gondola ditada x pago na nota, item a item.
    // Pagou a mais que a gondola = alerta pra reclamar no mercado.
    if(jaArquivada==null&&itens!=null){
      JSONArray copiaDiv=new JSONArray();
      for(int k=0;k<itens.length();k++){
        JSONObject niD=itens.optJSONObject(k); if(niD==null)continue;
        long gondolaD=k<conf.gondolaPorNota.length?conf.gondolaPorNota[k]:0;
        if(gondolaD<=0)continue;
        try{ JSONObject c=new JSONObject(niD.toString());
          c.put("nome",k<conf.nomePorNota.length?conf.nomePorNota[k]:"");
          c.put("marca",k<conf.marcaPorNota.length?conf.marcaPorNota[k]:"");
          c.put("precoGondolaCentavos",gondolaD); copiaDiv.put(c);
        }catch(Exception e){} }
      java.util.List<String> maisDiv=new ArrayList<>(),
        menosDiv=new ArrayList<>();
      long[] div=Estado.divergenciasGondola(copiaDiv,maisDiv,menosDiv);
      // Compra organizada estilo Mapew, no nosso desenho e com
      // emoji em cada item (Su): esperado no carrinho x diferenca,
      // selo cupom conferido, desconto aplicado (o nosso, item a
      // item discriminado) e apareceu no cupom nao escaneado.
      {
        long esperadoCarrinho=0; int conferidosOk=0, naoEscaneados=0;
        java.util.List<String> linhasNaoEscaneado=new ArrayList<>();
        for(int k=0;k<itens.length();k++){
          JSONObject niC=itens.optJSONObject(k); if(niC==null)continue;
          String nomeC=nomeTxt(k<conf.nomePorNota.length
            ?conf.nomePorNota[k]:"");
          String marcaC=k<conf.marcaPorNota.length
            ?conf.marcaPorNota[k]:"";
          String emojiC=Logica.emojiItem(nomeC,
            niC.optString("categoria","Outros"));
          long gondolaC=k<conf.gondolaPorNota.length
            ?conf.gondolaPorNota[k]:0;
          if(gondolaC>0){
            esperadoCarrinho+=Estado.itemPorPeso(niC)
              ?Estado.subtotalItem(niC)
              :gondolaC*Math.max(1,niC.optInt("qtd",1));
            conferidosOk++;
          } else {
            naoEscaneados++;
            linhasNaoEscaneado.add(emojiC+" "
              +Logica.nomeComMarca(nomeC,marcaC)+" — "
              +Logica.fmt(Estado.pagoItemCentavos(niC))); }
          }
        int pegueiTotal=estado.progresso("lista")[0]
          +estado.progresso("falta")[0];
        int naoVeioCupom=Math.max(0,pegueiTotal-conferidosOk);
        if(esperadoCarrinho>0){
          LinearLayout compra=new LinearLayout(this);
          compra.setOrientation(LinearLayout.VERTICAL);
          aplicarCardDestaque(compra);
          compra.setPadding(dp(16),dp(14),dp(16),dp(14));
          long totalNotaC=nota.optLong("totalCentavos");
          if(esperadoCarrinho>0){
            compra.addView(texto("Esperado no carrinho: "
              +Logica.fmt(esperadoCarrinho),17,COR_ESC,true));
            long difC=Logica.diferencaCupom(esperadoCarrinho,totalNotaC);
            TextView txtDif=texto("Diferença: "
              +Logica.textoDiferencaCupom(esperadoCarrinho,totalNotaC)
              +(difC>0?" a mais no cupom":difC<0
                ?" a menos no cupom (desconto a seu favor)":""),
              17,difC>0&&div[0]>0?VERMELHO:COR_TEXTO,true);
            txtDif.setPadding(0,dp(4),0,0); compra.addView(txtDif);
            boolean bateu=Logica.cupomBateu(esperadoCarrinho,div[0]);
            TextView selo=texto(bateu
              ?"✓ Cupom conferido — tudo bateu"
              :"⚠️ Cupom conferido — pagou a mais que a gôndola",
              17,bateu?0xFF176B3A:VERMELHO,true);
            selo.setBackground(fundo(bateu?0xFFE3F4E8:0xFFFDECEA,14));
            selo.setPadding(dp(12),dp(10),dp(12),dp(10));
            LinearLayout.LayoutParams lpSelo=new LinearLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,
              ViewGroup.LayoutParams.WRAP_CONTENT);
            lpSelo.topMargin=dp(12); compra.addView(selo,lpSelo);
            TextView resumoConf=texto(naoEscaneados
              +" não estava no carrinho · "+naoVeioCupom
              +" não veio no cupom · "+conferidosOk+" ok",
              15,CINZA,false);
            resumoConf.setPadding(0,dp(8),0,0);
            compra.addView(resumoConf);
          }
          // desconto de cada item dito uma vez so, na linha dele
          // (previa aprovada): sem secao repetindo os mesmos valores
          if(!linhasNaoEscaneado.isEmpty()&&esperadoCarrinho>0){
            TextView titNao=texto("🧾 APARECEU NO CUPOM, NÃO FOI "
              +"ESCANEADO · "+linhasNaoEscaneado.size(),
              14,CINZA,true);
            titNao.setPadding(0,dp(14),0,dp(2));
            compra.addView(titNao);
            for(String l:linhasNaoEscaneado){
              TextView tvL=texto(l,15,COR_TEXTO,false);
              tvL.setPadding(0,dp(4),0,0); compra.addView(tvL); } }
          LinearLayout.LayoutParams lpCompra=new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT);
          lpCompra.bottomMargin=dp(10);
          compra.setLayoutParams(lpCompra);
          conteudo.addView(compra);
        }
      }
      if(div[0]>0||div[1]>0){
        LinearLayout alerta=new LinearLayout(this);
        alerta.setOrientation(LinearLayout.VERTICAL);
        aplicarCardDestaque(alerta);
        if(div[0]>0){
          alerta.addView(texto("⚠️ Su, você pagou "+Logica.fmt(div[0])
            +" a mais que a gôndola",19,0xFFB3261E,true));
          for(String l:maisDiv){
            TextView tv=texto(l,16,COR_TEXTO,false);
            tv.setPadding(0,dp(6),0,0); alerta.addView(tv); }
          TextView tvRec=texto("Vale voltar e reclamar no mercado.",
            16,COR_ESC,true);
          tvRec.setPadding(0,dp(8),0,0); alerta.addView(tvRec); }
        if(div[1]>0){
          TextView tvMenos=texto("▼ Pagou "+Logica.fmt(div[1])
            +" a menos que a gôndola (desconto a seu favor)",
            16,0xFF2E7D32,true);
          tvMenos.setPadding(0,dp(div[0]>0?10:0),0,0);
          alerta.addView(tvMenos);
          for(String l:menosDiv){
            TextView tv=texto(l,15,COR_TEXTO,false);
            tv.setPadding(0,dp(4),0,0); alerta.addView(tv); } }
        LinearLayout.LayoutParams lpAl=new LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.WRAP_CONTENT);
        lpAl.bottomMargin=dp(10); alerta.setLayoutParams(lpAl);
        conteudo.addView(alerta); } }
    if(itens!=null) for(int k=0;k<itens.length();k++){
      JSONObject ni=itens.optJSONObject(k); if(ni==null)continue;
      JSONObject existenteItem=existentePorNota.get(k);
      boolean infiltrado=existenteItem!=null
        ?existenteItem.optBoolean("infiltrado")
        :(!ni.optBoolean("classeManual")&&ni.optBoolean("infiltrado"));
      boolean pendenteClasse=jaArquivada==null
        &&ni.optString("classe","").isEmpty();
      boolean extra=!pendenteClasse&&Estado.TIPO_POR_FORA.equals(
        existenteItem!=null?Estado.classeItem(existenteItem)
          :Estado.classeItem(ni));
      if(infiltrado)infiltradosTotal+=ni.optLong("totalCentavos");
      if(pendenteClasse)pendenteTotal+=ni.optLong("totalCentavos");
      else if(extra&&!infiltrado)extraTotal+=ni.optLong("totalCentavos");
      else mensalTotal+=ni.optLong("totalCentavos");
      LinearLayout c=new LinearLayout(this); c.setOrientation(LinearLayout.HORIZONTAL);
      c.setGravity(Gravity.CENTER_VERTICAL); aplicarCard(c);
      
      LinearLayout meio=new LinearLayout(this); meio.setOrientation(LinearLayout.VERTICAL);
      String marcaNota=k<conf.marcaPorNota.length?conf.marcaPorNota[k]:"";
      String nome=nomeTxt(k<conf.nomePorNota.length?conf.nomePorNota[k]:"");
      meio.addView(texto(Logica.nomeComMarca(nome,marcaNota)
        +(infiltrado?"  ·  infiltrado":""),TAM_NOME_ITEM,COR_TEXTO,true));
      boolean aguardandoEscolha=pendenteClasse;
      String classeAtual=aguardandoEscolha
        ?"Aguardando sua escolha"
        :Estado.flagClasse(ni)
          +(extra&&("falta".equals(ni.optString("origem"))
            ||"semanal".equals(ni.optString("origem")))?" · Semanal"
            :"receita".equals(ni.optString("origem"))?" · Receita":"");
      meio.addView(chipFlag(classeAtual,extra));
      long precoKgNota=ni.optLong("precoKgCentavos")>0
        ?ni.optLong("precoKgCentavos"):ni.optLong("precoCentavos");
      String sub=Estado.itemPorPeso(ni)
        ?Logica.fmtPesoKg(Estado.pesoGramasItem(ni))
          +(precoKgNota>0?" · "+Logica.fmt(precoKgNota)+"/kg":"")
          +(Estado.subtotalItem(ni)>0
            ?" = "+Logica.fmt(Estado.subtotalItem(ni)):"")
        :qtdFmt(ni.optInt("qtd",1))+"  ·  "+Logica.fmt(ni.optLong("precoCentavos"))+" cada";

      // gondola ditada x preco da nota, quando divergem (Su: sao
      // coisas diferentes — prateleira x sistema do mercado)
      long gondola=k<conf.gondolaPorNota.length?conf.gondolaPorNota[k]:0;
      long cheioNota=ni.optLong("precoCentavos");
      if(gondola>0&&cheioNota>0&&gondola!=cheioNota)
        sub+="\n🏷️ Gôndola que você ditou: "+Logica.fmt(gondola)
          +" · nota: "+Logica.fmt(cheioNota);
      long refG=k<conf.referenciaGondolaPorNota.length
        ?conf.referenciaGondolaPorNota[k]:0;
      if(gondola>0&&refG>0&&gondola!=refG)
        sub+="\n"+(gondola<refG?"▼ gôndola caiu ":"▲ gôndola subiu ")
          +Logica.fmt(Math.abs(gondola-refG))
          +" vs última vez ("+Logica.fmt(refG)+")";
      // pago (com desconto) x pago na compra anterior, mesmo item+marca
      long ref=k<conf.referenciaPorNota.length?conf.referenciaPorNota[k]:0;
      long pago=Estado.precoPagoUnit(ni);
      if(ref>0&&pago>0&&ref!=pago)
        sub+="\n"+(pago<ref?"▼ pagou ":"▲ pagou ")
          +Logica.fmt(Math.abs(pago-ref))
          +(pago<ref?" a menos":" a mais")
          +" que da última vez ("+Logica.fmt(ref)+")";
      meio.addView(texto(sub,14,infiltrado?LARANJA:CINZA,false));
      // item por peso que esta no armario/falta: a nota traz gramas,
      // ela conta quantas vieram (unidades) pra repor os dois
      if(jaArquivada==null&&Estado.itemPorPeso(ni)
          &&(estado.acharEstoque(nome)!=null||estado.acharFalta(nome)!=null)){
        final JSONObject niUnidades=ni;
        final EditText campoUnidadesQr=campo("Quantas vieram? (unidades)",
          ni.optInt("unidades")>0?String.valueOf(ni.optInt("unidades")):"",
          InputType.TYPE_CLASS_NUMBER);
        campoUnidadesQr.addTextChangedListener(new TextWatcher(){
          public void beforeTextChanged(CharSequence s,int a,int b,int c){}
          public void onTextChanged(CharSequence s,int a,int b,int c){}
          public void afterTextChanged(Editable s){
            try{ niUnidades.put("unidades",
              Math.max(0,parseIntSeguro(s.toString(),0))); }
            catch(Exception e){} } });
        LinearLayout.LayoutParams lpUnid=new LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        lpUnid.topMargin=dp(6);
        meio.addView(campoUnidadesQr,lpUnid); }
      long descontoQrItem=Estado.descontoItem(ni);
      if(descontoQrItem>0){
        TextView tvDescQr=texto("desconto −"
          +Logica.fmt(descontoQrItem)+" já abatido",
          14,0xFF2E7D32,false);
        tvDescQr.setPadding(0,dp(4),0,dp(2));
        meio.addView(tvDescQr); }
      c.addView(meio,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
      LinearLayout direita=new LinearLayout(this);
      direita.setOrientation(LinearLayout.VERTICAL);
      direita.setGravity(Gravity.END);
      direita.addView(texto(Logica.fmt(ni.optLong("totalCentavos")),17,COR_TEXTO,true));
      if(jaArquivada==null){
        final JSONObject niFinal=ni;
        Button trocar=botaoDetalhe(pendenteClasse
          ?"Marcar 🧺 Extra":(extra
          ?"Trocar pra 🛒 Mensal":"Trocar pra 🧺 Extra"));
        trocar.setOnClickListener(v->{ try{
            niFinal.put("classe",extra?Estado.TIPO_MENSAL:Estado.TIPO_POR_FORA);
            niFinal.put("classeManual",true); }catch(Exception e){}
          desenhar(); });
        LinearLayout.LayoutParams lpT=new LinearLayout.LayoutParams(
          ViewGroup.LayoutParams.WRAP_CONTENT,dpAltCard(ALT_BOTAO_LINHA));
        lpT.topMargin=dp(6); direita.addView(trocar,lpT); }
      c.addView(direita);
      LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
      c.setLayoutParams(lp); conteudo.addView(c);
    }
    // split Mensal/Extra uma vez; total/subtotal/desconto ja
    // ditos uma vez no topo (previa aprovada)
    long descontoNota=nota.optLong("descontoCentavos");
    if(pendenteTotal>0)
      conteudo.addView(texto("⏳ Aguardando sua escolha: "
        +Logica.fmt(pendenteTotal)
        +(mensalTotal+extraTotal>0
          ?"  ·  🛒 Mensal: "+Logica.fmt(mensalTotal)
            +"  ·  🧺 Extra: "+Logica.fmt(extraTotal):""),
        17,COR_ESC,true));
    else conteudo.addView(texto("🛒 Mensal"+(descontoNota>0?" (bruto)":"")+": "
      +Logica.fmt(mensalTotal)+"  ·  🧺 Extra"+(descontoNota>0?" (bruto)":"")
      +": "+Logica.fmt(extraTotal),17,COR_ESC,true));
    // compra ja arquivada: infiltrados sao os do historico (R$ 26,22),
    // nunca a soma de uma classificacao nova da nota relida (R$ 31,57)
    if(jaArquivada!=null)
      infiltradosTotal=jaArquivada.optLong("infiltradosCentavos");
    if(infiltradosTotal>0)
      conteudo.addView(texto("🧺 Infiltrados na mensal: "+Logica.fmt(infiltradosTotal),
        16,LARANJA,true));
    if(descontoNota>0){
      // subtotal/desconto/total ja ditos uma vez no topo
      // honesto: quanto do desconto a pagina discriminou por item e
      // quanto ficou sem dono (pagina-resumo da SEFAZ nao discrimina)
      long discriminadoNota=0;
      if(itens!=null)for(int k=0;k<itens.length();k++){
        JSONObject niD=itens.optJSONObject(k);
        if(niD!=null)discriminadoNota+=niD.optLong("descontoCentavos"); }
      long semDonoNota=Math.max(0,descontoNota-discriminadoNota);
      if(jaArquivada==null&&semDonoNota>0)
        conteudo.addView(texto("⚠️ −"+Logica.fmt(semDonoNota)
          +" do desconto sem item identificado (a SEFAZ só mostra o total).",
          15,LARANJA,false));
    }
    // desconto manual: caminho PRINCIPAL, sempre visivel na
    // conferencia (foto do cupom ruim, Su 17/12/2026). Foto/SEFAZ
    // continuam so como opcao secundaria, abaixo.
    {
      final JSONObject alvoDesconto=jaArquivada!=null?jaArquivada:nota;
      Button colocarDesconto=botaoDetalhe(jaArquivada!=null
        ?"🏷️ Completar desconto":"🏷️ Colocar desconto");
      colocarDesconto.setOnClickListener(v->colocarDescontoManual(
        alvoDesconto,jaArquivada!=null,jaArquivada==null,
        jaArquivada!=null?()->mudou():()->desenhar()));
      LinearLayout.LayoutParams lpDesc=new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT,dp(40));
      lpDesc.topMargin=dp(12); conteudo.addView(colocarDesconto,lpDesc);
    }
    // faltando desconto sem dono: a saida e a foto do cupom inteiro
    // (la vem "Desconto no item N"), direto da conferencia
    long faltaDescBotao=0;
    if(jaArquivada!=null&&planoCompletar!=null)
      faltaDescBotao=planoCompletar.optLong("faltaDescontoCentavos");
    else if(jaArquivada==null&&descontoNota>0){
      long discBotao=0;
      if(itens!=null)for(int k=0;k<itens.length();k++){
        JSONObject niB=itens.optJSONObject(k);
        if(niB!=null)discBotao+=niB.optLong("descontoCentavos"); }
      faltaDescBotao=Math.max(0,descontoNota-discBotao); }
    if(faltaDescBotao>0){
      // opcao secundaria: consulta completa da SEFAZ e foto do cupom.
      // O caminho principal e o campo manual acima (foto ruim, Su).
      Button buscaCompleta=botaoDetalhe(
        "🔎 Buscar desconto por item na SEFAZ (opcional)");
      buscaCompleta.setOnClickListener(v->buscarDescontoConsultaCompleta());
      LinearLayout.LayoutParams lpB=new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT,dp(40));
      lpB.topMargin=dp(10); conteudo.addView(buscaCompleta,lpB);
      Button fotoCupom=botaoDetalhe(
        "📸 Fotografar o cupom (reserva)");
      fotoCupom.setOnClickListener(v->fotografarCupomInteiro());
      LinearLayout.LayoutParams lpF=new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.WRAP_CONTENT,dp(40));
      lpF.topMargin=dp(10); conteudo.addView(fotoCupom,lpF);
    }
  }

  /** Arquiva/completa a compra do cupom FORA da thread principal
      (casamento, referencias, serializacao do estado — que pode levar
      foto em base64 — e sincronizacao nao congelam a tela, ANR 15/12).
      Reaproveita o preparo quando o estado nao trocou desde a
      conferencia; se a sincronizacao trocou, recalcula em background. */
  void aplicarQrEmBackground(final boolean completar){
    if(aplicandoQr||notaQr==null)return;
    aplicandoQr=true;
    final JSONObject nota=notaQr;
    final Estado.ConferenciaQr conf=conferenciaQr;
    final Estado estadoConf=estadoConferencia;
    final boolean fechar=fecharListaQr;
    Toast.makeText(this,completar?"Completando a compra…"
      :"Arquivando no histórico…",Toast.LENGTH_SHORT).show();
    new Thread(()->{
      String resumo=null; boolean jaEstava=false;
      synchronized(travaEstado){
        String antes=estado.paraJson();
        JSONObject aplicado=null;
        if(completar){
          aplicado=(conf!=null&&estado==estadoConf&&conf.existente!=null)
            ?estado.completarCompraQr(nota,conf.existente,conf.pares,conf.plano)
            :estado.completarCompraQr(nota);
          jaEstava=aplicado==null;
          resumo=aplicado==null?"Essa compra já estava no histórico ✓"
            :aplicado.optString("resumo");
        } else {
          JSONObject reg=estado.arquivarNota(nota,fechar);
          jaEstava=reg==null;
          String alerta=reg==null?"":Estado.textoAlertaGondola(reg);
          resumo=jaEstava?"Essa compra já estava no histórico ✓"
            :"Compra do cupom arquivada no histórico ✓"
              +(alerta.isEmpty()?"":"\n\n"+alerta);
        }
        estado.tocar();
        final String jsonAntes=antes, jsonDepois=estado.paraJson();
        // persistencia IMEDIATA e sincrona (commit, nao apply) antes
        // de trocar de tela/sincronizar: arquivar -> Estoque ->
        // Historico nunca perde a compra (novembro 17/12/2026)
        prefs.edit().putString("estado",jsonDepois).commit();
        final String resumoFinal=resumo; final boolean jaEstavaFinal=jaEstava;
        handler.post(()->{
          aplicandoQr=false;
          if(ultimoJson!=null&&!jsonAntes.equals(jsonDepois)){
            pilhaDesfazer.push(jsonAntes);
            while(pilhaDesfazer.size()>20)pilhaDesfazer.removeLast(); }
          ultimoJson=jsonDepois;
          notaQr=null; conferenciaQr=null; estadoConferencia=null;
          tela="historico"; desenhar();
          sincronizar(true);
          if(completar&&!jaEstavaFinal){
            boolean faltaDesc=resumoFinal!=null
              &&resumoFinal.contains("sem item identificado");
            AlertDialog.Builder dlgFim=new AlertDialog.Builder(this)
              .setTitle(faltaDesc
                ?"Completada, mas falta desconto ⚠️":"Compra completada ✓")
              .setMessage(resumoFinal
                +"\n\nSem duplicar e sem mudar o total da compra.")
              .setPositiveButton("Ver no histórico",null);
            if(faltaDesc)dlgFim.setNeutralButton(
              "📸 Fotografar o cupom inteiro",
              (d,w)->fotografarCupomInteiro());
            dlgFim.show(); }
          else if(resumoFinal!=null&&resumoFinal.contains("a mais que a gôndola"))
            new AlertDialog.Builder(this)
              .setTitle("⚠️ Pagou a mais que a gôndola")
              .setMessage(resumoFinal)
              .setPositiveButton("Ver no histórico",null).show();
          else Toast.makeText(this,resumoFinal,Toast.LENGTH_LONG).show();
        });
      }
    }).start();
  }

  // ---------- voz ----------
  /** Abre as configurações do app no Android (liberar permissão na mão). */
  void abrirConfiguracoesApp(){
    try{ Intent i=new Intent(
        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:"+getPackageName()));
      startActivity(i);
    }catch(Exception e){ toast("Abre Configurações do celular → Apps → Anota Aí → Permissões."); } }
  /** Abre direto a tela de NOTIFICAÇÕES do app (a da chavinha), não a
      tela genérica de informações: com POST_NOTIFICATIONS declarado no
      manifesto a chavinha vem habilitada. Reserva: detalhes do app. */
  void abrirConfiguracoesNotificacoes(){
    try{ Intent i=new Intent(
        android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);
      i.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName());
      startActivity(i);
    }catch(Exception e){ abrirConfiguracoesApp(); } }
  void dialogoNotificacaoBloqueada(){
    new AlertDialog.Builder(this).setTitle("🔔 Notificação bloqueada")
      .setMessage("Pra eu te avisar todo dia 30 da conferência do armário, "
        +"o app precisa da permissão de notificações. O Android não mostra "
        +"mais o pedido aqui dentro, então libera na tela dele:\n\n"
        +"1. Toca em “Abrir notificações do app”\n"
        +"2. Liga a chavinha “Todas as notificações do app Anota Aí”\n\n"
        +"Depois volta aqui e toca em Ligar aviso dia 30 de novo.")
      .setPositiveButton("Abrir notificações do app",
        (d,w)->abrirConfiguracoesNotificacoes())
      .setNegativeButton("Agora não",null).show(); }
  void dialogoPermissaoBloqueada(String titulo,String oQue,String permissaoNome){
    new AlertDialog.Builder(this).setTitle(titulo)
      .setMessage(oQue+" O Android bloqueou o pedido, então libera na mão:\n\n"
        +"1. Toca em “Abrir configurações do app”\n"
        +"2. Toca em Permissões\n"
        +"3. Toca em "+permissaoNome+" e escolhe Permitir\n\n"
        +"Depois volta aqui e toca de novo. Não vou ficar te perguntando toda hora.")
      .setPositiveButton("Abrir configurações do app",(d,w)->abrirConfiguracoesApp())
      .setNegativeButton("Agora não",null).show(); }
  /** Interruptor do aviso dia 30 (tela do estoque). Escolha gravada pra sempre:
      nada de caixinha na abertura, ligue ou desligue. */
  void alternarAvisoDia30(){
    boolean temPermissao=android.os.Build.VERSION.SDK_INT<33||checkSelfPermission(
      Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED;
    String estadoAviso=Logica.estadoAvisoDia30(
      prefs.getString("avisoDia30Escolha",null),temPermissao,
      android.os.Build.VERSION.SDK_INT);
    if("ligado".equals(estadoAviso)){
      prefs.edit().putString("avisoDia30Escolha","nao").apply();
      ConferenciaReceiver.agendar(this); // cancela o alarme
      toast("Aviso dia 30 desligado 🔕"); desenhar(); return; }
    // canal criado neste toque (momento de ligar), nunca na abertura
    ConferenciaReceiver.criarCanal(this);
    // chave nova: a antiga ("jaPediuNotificacao") ficou gravada quando a
    // permissão nem estava declarada no manifesto e o Android negava na
    // hora — com ela, o app nunca mais pediria e mandaria pras
    // configurações. Declarada a permissão, o pedido volta a valer.
    String acao=Logica.acaoNotificacao(temPermissao,
      prefs.getBoolean("jaPediuNotificacaoDeclarada",false),
      shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS),
      android.os.Build.VERSION.SDK_INT);
    if("ligado".equals(acao)){
      prefs.edit().putString("avisoDia30Escolha","sim").apply();
      ConferenciaReceiver.agendar(this);
      toast("Aviso dia 30 ligado 🔔"); desenhar(); return; }
    if("configuracoes".equals(acao)){
      dialogoNotificacaoBloqueada(); return; }
    prefs.edit().putBoolean("jaPediuNotificacaoDeclarada",true).apply();
    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},9);
  }
  void pedirMicrofone(final boolean maos){
    boolean temPermissao=checkSelfPermission(Manifest.permission.RECORD_AUDIO)
      ==PackageManager.PERMISSION_GRANTED;
    String acao=Logica.acaoMicrofone(temPermissao,
      prefs.getBoolean("jaPediuMicrofone",false),
      shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO));
    if("escutar".equals(acao)){ escutar(); return; }
    if(maos){ maosLivres=false; }
    if("configuracoes".equals(acao)){
      montarTela();
      dialogoPermissaoBloqueada("🎤 Microfone bloqueado",
        "Pra você falar comigo em vez de digitar, o app precisa do microfone — ele só escuta enquanto você segura o botão de voz (ou liga o mãos livres).",
        "Microfone"); return; }
    // pede na hora, neste toque dela — nunca sozinho na abertura
    prefs.edit().putBoolean("jaPediuMicrofone",true)
      .putBoolean("maosAposPermissao",maos).apply();
    requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},7);
  }
  @Override public void onRequestPermissionsResult(int cod,String[] per,int[] res){
    boolean concedida=res.length>0&&res[0]==PackageManager.PERMISSION_GRANTED;
    if(cod==8){ if(concedida)
        startActivityForResult(new Intent(this,QrActivity.class),41);
      else Toast.makeText(this,"Sem câmera, sem problema: usa a foto do cupom ou digita a chave.",Toast.LENGTH_LONG).show();
      return; }
    if(cod==13){ if(concedida)pedirCameraReceita();
      else Toast.makeText(this,"Sem câmera, sem problema: escolhe um print da receita.",Toast.LENGTH_LONG).show();
      return; }
    if(cod==12){ if(concedida)pedirCameraEtiqueta();
      else Toast.makeText(this,"Sem câmera, sem problema: fala ou digita item e preço.",Toast.LENGTH_LONG).show();
      return; }
    if(cod==11){ if(concedida)pedirCameraProduto();
      else Toast.makeText(this,"Sem câmera, sem problema: dá pra digitar o código do produto.",Toast.LENGTH_LONG).show();
      return; }
    if(cod==10){ if(concedida)pedirCameraCupom();
      else Toast.makeText(this,"Sem câmera, sem problema: dá pra escolher a foto do cupom na galeria.",Toast.LENGTH_LONG).show();
      return; }
    if(cod==9){ // notificação dia 30: grava a resposta e não assedia mais
      prefs.edit().putString("avisoDia30Escolha",concedida?"sim":"negado").apply();
      if(concedida){ ConferenciaReceiver.criarCanal(this);
        ConferenciaReceiver.agendar(this);
        toast("Aviso dia 30 ligado 🔔"); desenhar(); return; }
      desenhar();
      // negou de vez: o Android não mostra o pedido de novo, então o
      // caminho é a tela de notificações do app (chavinha habilitada
      // agora que a permissão está declarada no manifesto)
      if(android.os.Build.VERSION.SDK_INT>=33&&!shouldShowRequestPermissionRationale(
          Manifest.permission.POST_NOTIFICATIONS))
        dialogoNotificacaoBloqueada();
      else toast("Aviso desligado. Se mudar de ideia, liga aqui no Estoque do armário.");
      return; }
    if(cod==7){
      if(concedida){
        if(prefs.getBoolean("maosAposPermissao",false)){
          if(!maosLivres){ maosLivres=true; montarTela(); }
          escutar(); }
        else avisoVoz("Microfone liberado. Toca em Falar item, fala e toca Enviar.");
        return; }
      maosLivres=false; montarTela();
      if(!shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO))
        dialogoPermissaoBloqueada("🎤 Microfone bloqueado",
          "Pra você falar comigo em vez de digitar, o app precisa do microfone — ele só escuta enquanto você segura o botão de voz (ou liga o mãos livres).",
          "Microfone");
      else toast("Microfone não liberado. Segura o botão de voz e escolhe Permitir 🎤");
      return; } }
  static final int[] STREAMS_APITO={AudioManager.STREAM_MUSIC,
    AudioManager.STREAM_NOTIFICATION,AudioManager.STREAM_SYSTEM};
  /** Silencia so o apito do reconhecedor por instantes. Guarda o volume
      exato de cada saida e restaura; se ela mexer no volume nesse meio
      tempo, nao sobrescreve a escolha dela. Nunca deixa o celular mudo. */
  void silenciarApitoReconhecedor(long ms){
    try{
      AudioManager am=(AudioManager)getSystemService(AUDIO_SERVICE);
      if(am==null)return;
      if(!audioApitoSilenciado){
        volumesAntesApito=new int[STREAMS_APITO.length];
        for(int i=0;i<STREAMS_APITO.length;i++){
          volumesAntesApito[i]=am.getStreamVolume(STREAMS_APITO[i]);
          if(volumesAntesApito[i]>0)
            am.setStreamVolume(STREAMS_APITO[i],0,0); }
        audioApitoSilenciado=true; }
      final int geracao=++geracaoSilencioApito;
      handler.postDelayed(()->{
        if(geracao==geracaoSilencioApito)restaurarAudioApito(); },ms);
    }catch(Exception e){ restaurarAudioApito(); } }
  void restaurarAudioApito(){
    if(!audioApitoSilenciado)return;
    audioApitoSilenciado=false; geracaoSilencioApito++;
    try{
      AudioManager am=(AudioManager)getSystemService(AUDIO_SERVICE);
      if(am!=null&&volumesAntesApito!=null)
        for(int i=0;i<STREAMS_APITO.length;i++)
          if(volumesAntesApito[i]>0
              &&am.getStreamVolume(STREAMS_APITO[i])==0)
            am.setStreamVolume(STREAMS_APITO[i],volumesAntesApito[i],0);
    }catch(Exception e){}
    volumesAntesApito=null; }
  /** Agenda escuta amarrada a esta sessao: parar/trocar de tela invalida
      qualquer rearme pendente, sem apito atrasado depois. */
  void agendarEscuta(long atrasoMs){
    final int geracao=geracaoEscuta;
    handler.postDelayed(()->{
      if(geracao==geracaoEscuta&&(maosLivres||segurandoMic)
          &&!pttProcessando)escutar(); },atrasoMs); }
  void pararMaosLivresAoTrocarTela(){
    if(!maosLivres&&!ouvindo)return;
    maosLivres=false; pararEscuta(); }
  void pararEscuta(){ ouvindo=false; segurandoMic=false; micTravado=false; pttProcessando=false;
    geracaoEscuta++; falhasSeguidasVoz=0;
    if(linhaEnviarMic!=null)linhaEnviarMic.setVisibility(View.GONE);
    if(reconhecedor!=null){ silenciarApitoReconhecedor(900);
      try{reconhecedor.cancel();}catch(Exception e){} }
    pintarBotaoMic(); }
  boolean pttProcessando=false;
  /** Botao de voz no padrao, ou vermelho "ouvindo" enquanto ela segura. */
  void pintarBotaoMic(){
    if(btnMic==null)return;
    // falar redondo flutuante da previa: icone so, cor diz o estado;
    // o texto do estado mora na dica/Enviar, sem cobrir a lista
    if(micTravado){
      btnMic.setText("🔴");
      btnMic.setBackground(fundoBotao(VERMELHO,30,0));
    } else if(segurandoMic){
      btnMic.setText("🔴");
      btnMic.setBackground(fundoBotao(VERMELHO,30,0));
    } else if(pttProcessando){
      btnMic.setText("⏳");
      btnMic.setBackground(fundoBotao(COR_ESC,30,0));
    } else {
      btnMic.setText("🎤");
      btnMic.setBackground(fundoBotao(COR,30,0));
    }
    btnMic.setTextColor(Color.WHITE);
    if(btnMaosLivres!=null){
      btnMaosLivres.setText(maosLivres
        ?"■ Parar mãos livres":"🙌 Mãos livres");
      btnMaosLivres.setVisibility((modoCompras||maosLivres)
        ?View.VISIBLE:View.GONE); }
    if(dicaMic!=null){
      dicaMic.setText(micTravado
        ?"🔴 Gravando "+Logica.tempoGravacao(
            System.currentTimeMillis()-gravacaoDesde)
          +" — quando terminar, toca em ➤ Enviar"
        :segurandoMic?"🔴 Ouvindo… pode falar, solta quando terminar"
        :pttProcessando?"Anotando o que você falou…"
        :maosLivres?"🙌 Mãos livres ligado, sem apito — toca em Parar mãos livres pra desligar"
        :modoCompras?"🛒 Comprando lista "
          +("falta".equals(listaComprando)?"semanal":"mensal")
          +" · toca em Falar item, fala e toca Enviar"
        :"Toca em Falar item, fala e toca Enviar");
      dicaMic.setTextColor(segurandoMic||micTravado?VERMELHO
        :maosLivres?COR_ESC:CINZA);
      dicaMic.setVisibility((micTravado||segurandoMic||pttProcessando
        ||maosLivres||modoCompras)?View.VISIBLE:View.GONE);
    }
  }
  /** APERTOU e segurou: comeca a ouvir na hora. */
  void apertarMic(){
    if(micTravado){ enviarGravacao(); return; }
    if(segurandoMic||pttProcessando)return;
    boolean temPermissao=checkSelfPermission(Manifest.permission.RECORD_AUDIO)
      ==PackageManager.PERMISSION_GRANTED;
    String acao=Logica.acaoAoApertar(temPermissao,
      prefs.getBoolean("jaPediuMicrofone",false),
      shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO));
    if(!"ouvir".equals(acao)){ pedirMicrofone(false); return; }
    segurandoMic=true; apertouMicEm=System.currentTimeMillis();
    falhasSeguidasVoz=0; falaAcumulada=""; parcialAtual="";
    vibrar(); pintarBotaoMic();
    // se o maos livres estava escutando, o gesto dela manda: cancela o
    // trecho atual e comeca um novo sob o dedo (retoma ao soltar)
    if(ouvindo&&reconhecedor!=null){
      silenciarApitoReconhecedor(900);
      try{ reconhecedor.cancel(); }catch(Exception e){}
      ouvindo=false; geracaoEscuta++; agendarEscuta(250);
    } else escutar();
    if(!ouvindo&&!segurandoMic)pintarBotaoMic(); // sem reconhecedor: desfaz
  }
  void tiqueGravacao(){ handler.postDelayed(()->{
      if(micTravado){ pintarBotaoMic(); tiqueGravacao(); } },500); }
  void enviarGravacao(){ if(!micTravado)return; micTravado=false;
    if(linhaEnviarMic!=null)linhaEnviarMic.setVisibility(View.GONE);
    soltarMic(); }
  void cancelarGravacao(){ micTravado=false; segurandoMic=false;
    falaAcumulada=""; parcialAtual="";
    if(linhaEnviarMic!=null)linhaEnviarMic.setVisibility(View.GONE);
    pararEscuta(); pintarBotaoMic();
    avisoVoz("Gravação descartada ✕");
    if(maosLivres)agendarEscuta(500); }
  /** SOLTOU: para de ouvir e anota o que ela falou. */
  void soltarMic(){
    if(!segurandoMic)return;
    segurandoMic=false;
    if(montarPendente)handler.postDelayed(()->{ if(!segurandoMic)montarTela(); },600);
    long duracao=System.currentTimeMillis()-apertouMicEm;
    boolean ouviuAlgo=!falaAcumulada.trim().isEmpty()||!parcialAtual.trim().isEmpty();
    if("travar".equals(Logica.acaoAoSoltar(duracao,ouviuAlgo))){
      // toque: trava a gravacao igual audio do chat — ela fala com calma
      // e toca em Enviar; segurandoMic segue ligado pro reconhecedor rearmar
      segurandoMic=true; micTravado=true; gravacaoDesde=System.currentTimeMillis();
      if(linhaEnviarMic!=null)linhaEnviarMic.setVisibility(View.VISIBLE);
      pintarBotaoMic(); tiqueGravacao();
      if(!ouvindo)escutar();
      return;
    }
    pttProcessando=true; pintarBotaoMic();
    if(ouvindo&&reconhecedor!=null){
      // stopListening entrega o resultado final do que ela falou
      silenciarApitoReconhecedor(1000);
      try{ reconhecedor.stopListening(); }
      catch(Exception e){ finalizarPushToTalk(Logica.juntarTrechos(falaAcumulada,parcialAtual)); return; }
      // trava de seguranca: nunca ficar preso no "Anotando…"
      handler.postDelayed(()->{ if(pttProcessando)
        finalizarPushToTalk(Logica.juntarTrechos(falaAcumulada,parcialAtual)); },4000);
    } else {
      finalizarPushToTalk(Logica.juntarTrechos(falaAcumulada,parcialAtual));
    }
  }
  void finalizarPushToTalk(String frase){
    if(!pttProcessando&&!segurandoMic&&frase!=null&&frase.trim().isEmpty())return;
    pttProcessando=false; segurandoMic=false; micTravado=false; ouvindo=false;
    if(linhaEnviarMic!=null)linhaEnviarMic.setVisibility(View.GONE);
    falaAcumulada=""; parcialAtual="";
    pintarBotaoMic();
    if(frase==null||frase.trim().isEmpty()){
      avisoVoz("Não ouvi nada. Toca em Falar item, fala e toca Enviar.");
    } else processarFala(frase.trim());
    // maos livres continua sendo o modo de escuta em sequencia: retoma
    if(maosLivres)agendarEscuta(700);
  }
  void escutar(){
    if(ouvindo)return; // um reconhecedor por vez, sem rearme duplicado
    if(!maosLivres&&!segurandoMic)return;
    if(!SpeechRecognizer.isRecognitionAvailable(this)){
      segurandoMic=false; pttProcessando=false; pintarBotaoMic();
      avisoVoz("Este celular não tem reconhecimento de voz. Dá pra digitar tocando no item."); return; }
    if(reconhecedor==null){ reconhecedor=SpeechRecognizer.createSpeechRecognizer(this);
      reconhecedor.setRecognitionListener(new RecognitionListener(){
        public void onResults(Bundle r){ ouvindo=false;
          silenciarApitoReconhecedor(600);
          ArrayList<String> lista=r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
          String trecho=(lista!=null&&!lista.isEmpty())?lista.get(0):"";
          if(!trecho.trim().isEmpty())falhasSeguidasVoz=0;
          if(segurandoMic){
            // o Android cortou numa pausa, mas ela ainda segura: acumula
            // o trecho e continua ouvindo ate ela soltar, com limite
            falaAcumulada=Logica.juntarTrechos(falaAcumulada,trecho);
            parcialAtual="";
            if(trecho.trim().isEmpty()){
              falhasSeguidasVoz++;
              if(!Logica.deveRearmarVoz(false,falhasSeguidasVoz)){
                finalizarPushToTalk(falaAcumulada); return; } }
            agendarEscuta(Logica.atrasoRearmeVoz(false,
              Math.max(1,falhasSeguidasVoz)));
            return; }
          if(pttProcessando){
            finalizarPushToTalk(Logica.juntarTrechos(falaAcumulada,trecho));
            return; }
          if(!trecho.isEmpty())processarFala(trecho);
          if(maosLivres){
            if(trecho.trim().isEmpty())falhasSeguidasVoz++;
            if(Logica.deveRearmarVoz(true,Math.max(1,falhasSeguidasVoz)))
              agendarEscuta(Logica.atrasoRearmeVoz(true,
                Math.max(1,falhasSeguidasVoz)));
            else desligarMaosLivresPorSilencio(); } }
        public void onError(int erro){ ouvindo=false;
          silenciarApitoReconhecedor(600);
          if(segurandoMic||pttProcessando){
            String acao=Logica.acaoErroPushToTalk(erro,segurandoMic,
              !parcialAtual.trim().isEmpty()||!falaAcumulada.trim().isEmpty());
            if("continuar".equals(acao)){
              falhasSeguidasVoz++;
              if(Logica.deveRearmarVoz(false,falhasSeguidasVoz)){
                agendarEscuta(Logica.atrasoRearmeVoz(false,
                  falhasSeguidasVoz)); return; }
              // silencio demais: para sem apitar em loop e aproveita o
              // que ja ouviu; ela toca Falar item de novo se quiser
              finalizarPushToTalk(Logica.juntarTrechos(
                falaAcumulada,parcialAtual)); return; }
            if("processar_parcial".equals(acao)){
              finalizarPushToTalk(Logica.juntarTrechos(falaAcumulada,parcialAtual));
              return; }
            segurandoMic=false; pttProcessando=false; pintarBotaoMic();
            if("permissao".equals(acao)){ maosLivres=false; montarTela();
              pedirMicrofone(false); return; }
            avisoVoz("sem_internet".equals(acao)
                ?"Sem internet pra entender a voz agora. Dá pra digitar tocando no item."
                :"Não ouvi direitinho. Toca em Falar item, fala quantidade, item e preço, e toca Enviar.");
            if(maosLivres)agendarEscuta(900);
            return; }
          if(erro==SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS){
            maosLivres=false; montarTela(); pedirMicrofone(false); return; }
          if(!maosLivres)avisoVoz(
            erro==SpeechRecognizer.ERROR_NETWORK||erro==SpeechRecognizer.ERROR_NETWORK_TIMEOUT
              ?"Sem internet pra entender a voz agora. Dá pra digitar tocando no item."
              :"Não entendi. Toca em Falar item, fala e toca Enviar.");
          if(maosLivres){
            falhasSeguidasVoz++;
            if(Logica.deveRearmarVoz(true,falhasSeguidasVoz))
              agendarEscuta(Logica.atrasoRearmeVoz(true,falhasSeguidasVoz));
            else desligarMaosLivresPorSilencio(); } }
        public void onReadyForSpeech(Bundle p){
          // apito de inicio ja passou: devolve o volume dela rapidinho
          final int geracao=geracaoSilencioApito;
          handler.postDelayed(()->{
            if(geracao==geracaoSilencioApito)restaurarAudioApito(); },350); }
        public void onBeginningOfSpeech(){ falhasSeguidasVoz=0; }
        public void onRmsChanged(float v){} public void onBufferReceived(byte[] b){}
        public void onEndOfSpeech(){ silenciarApitoReconhecedor(900); }
        public void onPartialResults(Bundle p){
          ArrayList<String> lista=p.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
          if(lista!=null&&!lista.isEmpty()){ parcialAtual=lista.get(0);
            if(!parcialAtual.trim().isEmpty())falhasSeguidasVoz=0; } }
        public void onEvent(int t,Bundle p){}
      }); }
    Intent it=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
    it.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
    it.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"pt-BR");
    it.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);
    it.putExtra(RecognizerIntent.EXTRA_PROMPT,"Fala aí, Su: quantidade, item, marca e preço");
    ouvindo=true; silenciarApitoReconhecedor(1400);
    try{ reconhecedor.startListening(it); }
    catch(Exception e){ ouvindo=false; silenciarApitoReconhecedor(600);
      falhasSeguidasVoz++;
      if((segurandoMic||maosLivres)
          &&Logica.deveRearmarVoz(maosLivres&&!segurandoMic,
            falhasSeguidasVoz))
        agendarEscuta(Logica.atrasoRearmeVoz(
          maosLivres&&!segurandoMic,falhasSeguidasVoz));
      else if(maosLivres&&!segurandoMic)desligarMaosLivresPorSilencio();
      else if(segurandoMic)finalizarPushToTalk(
        Logica.juntarTrechos(falaAcumulada,parcialAtual)); }
  }
  void desligarMaosLivresPorSilencio(){
    maosLivres=false; ouvindo=false; geracaoEscuta++; falhasSeguidasVoz=0;
    montarTela(); pintarBotaoMic();
    avisoVoz("Mãos livres desligado por silêncio, sem apito."); }
  void vibrar(){ Vibrator vib=(Vibrator)getSystemService(VIBRATOR_SERVICE);
    if(vib!=null)vib.vibrate(VibrationEffect.createOneShot(80,VibrationEffect.DEFAULT_AMPLITUDE)); }
  /** "Anotado." falado em TODO falar item que registra item/falta
      (Su 18/12/2026: "anotado tem que funcionar sempre em falar
      item" — carrinho livre/semanal/mensal, lista semanal/mensal,
      qualquer aba). Aquecimento de 300ms da v2.50 incluido. */
  void falarAnotado(){
    if(prefs.getBoolean("tts",false)&&tts!=null){
      tts.playSilentUtterance(300,TextToSpeech.QUEUE_FLUSH,"aquecer");
      tts.speak("Anotado.",TextToSpeech.QUEUE_ADD,null,"anotado"); } }
  /** Cancelar nota (Su 18/12/2026): descarta a conferencia sem
      arquivar nada e volta pra tela de onde abriu (Historico),
      nunca cair em Listas. */
  void cancelarNota(){
    notaQr=null; conferenciaQr=null; estadoConferencia=null;
    tela=telaAntesNota==null||telaAntesNota.isEmpty()
      ||"qr".equals(telaAntesNota)?"historico":telaAntesNota;
    desenhar(); }
  @Override public void onBackPressed(){
    if("qr".equals(tela)&&notaQr!=null){ cancelarNota(); return; }
    super.onBackPressed(); }
  void processarFala(String frase){
    String limpa=Logica.semAcento(frase).trim();
    boolean chamouMuse=limpa.startsWith("muse")||limpa.startsWith("muze");
    Logica.Comando c=Logica.interpretarNaTela(frase,tela,modoCompras,listaComprando);
    // maos livres: com "Muse" sempre; sem, so comando forte (preco/falta/estoque/meta)
    if(maosLivres&&!chamouMuse){
      boolean forte=("PEGUEI".equals(c.tipo)
          &&(modoCompras||c.precoUnit>0||c.total!=null||c.compraExplicita))
        ||"FALTA_CASA".equals(c.tipo)||"ESTOQUE".equals(c.tipo)||"META".equals(c.tipo)||"MINIMO".equals(c.tipo)
        ||"BAIXA_ESTOQUE".equals(c.tipo)
        ||"LIMITE".equals(c.tipo)||"MERCADO".equals(c.tipo)||"FALTANTE".equals(c.tipo)
        ||"MODO_COMPRAS".equals(c.tipo)||"FIM_COMPRAS".equals(c.tipo);
      if(!forte)return;
    }
    if(limpa.contains("desfazer")||limpa.contains("desfaz isso")){
      if(estadoAntesVoz!=null){ estado=Estado.deJson(estadoAntesVoz);
        ultimoResumo=null; mudou(); toast("Desfeito ↩"); }
      else desfazerUltima();
      return;
    }
    if(limpa.contains("corrigir")&&ultimoItem!=null){ abrirItem(ultimoItem); return; }
    if("MARCA".equals(c.tipo)){
      if(ultimoItem!=null){ estadoAntesVoz=estado.paraJson();
        try{ ultimoItem.put("marca",c.marca);
          ultimoItem.put("marcaPreferida",c.marca);
          ultimoItem.put("atualizadoEm",System.currentTimeMillis()); }catch(Exception e){}
        estado.definirMarcaPreferida(ultimoItem.optString("nome"),c.marca);
        ultimoResumo="✓ "+rotulo(ultimoItem)+" — marca anotada";
        vibrar(); mudou(); toast(ultimoResumo); }
      else toast("Marca de qual item, Su? Fala o item junto com a marca");
      return; }
    if("MODO_COMPRAS".equals(c.tipo)){ iniciarModoCompras(); return; }
    if("FIM_COMPRAS".equals(c.tipo)){ terminarModoCompras(); return; }
    if(c.nome.isEmpty()){
      ultimoResumo=null;
      new AlertDialog.Builder(this).setTitle("🎤 Não entendi direitinho")
        .setMessage("Ouvi: “"+frase+"”\n\nFala de novo: quantidade, item, marca e preço.")
        .setPositiveButton("🎤 Segura e fala de novo",(d,w)->{ if(maosLivres)pedirMicrofone(true); else toast("Segura o botão de voz enquanto fala 🎤"); })
        .setNegativeButton("Deixa pra lá",null).show();
      return; }
    vibrar();
    estadoAntesVoz=estado.paraJson();
    if("FALTA_CASA".equals(c.tipo)){
      String nomeFalta=c.nome+(c.sabor.isEmpty()?"":" "+c.sabor);
      JSONObject faltaVoz=c.acabouExplicito
        ?estado.registrarAcabou(nomeFalta,c.qtd,c.marca)
        :estado.adicionarFalta(nomeFalta,c.qtd,c.marca);
      try{ if(!c.sabor.isEmpty())faltaVoz.put("sabor",c.sabor);
        if(!c.fragrancia.isEmpty())faltaVoz.put("fragrancia",c.fragrancia);
        if(!c.unidade.isEmpty())faltaVoz.put("unidade",c.unidade);
        if(c.precoUnit>0)faltaVoz.put("precoReferenciaCentavos",c.precoUnit);
        faltaVoz.put("atualizadoEm",System.currentTimeMillis());
      }catch(Exception e){}
      ultimoItem=null; ultimoResumo=c.resumo(); tela="falta"; ultimaLista="falta"; mudou();
      Toast.makeText(this,"Anotado na lista semanal 🏠: "
        +Logica.nomeComMarca(c.nome,c.marca),Toast.LENGTH_LONG).show();
      falarAnotado(); return; }
    if("BAIXA_ESTOQUE".equals(c.tipo)){
      JSONObject r=estado.baixarEstoque(c.nome,c.marca,c.qtd,
        !c.fragrancia.isEmpty()?c.fragrancia:c.sabor);
      ultimoItem=null;
      if(r==null){ ultimoResumo=null;
        toast("Não achei "+Logica.nomeComMarca(c.nome,c.marca)
          +" no armário, Su — nada baixado"); return; }
      String nomeReal=r.optString("nome",c.nome);
      String marcaReal=r.optString("marcaBaixada","");
      if(r.optInt("baixado")==0){
        ultimoResumo="🗄 "+Logica.nomeComMarca(nomeReal,marcaReal)
          +" já estava zerado no armário — nada pra baixar";
      } else {
        boolean zerou=r.optInt("totalDepois")==0;
        // zerou: Estado.baixarEstoque ja jogou pra Falta automatico
        JSONObject depois=estado.acharEstoque(nomeReal);
        boolean rolosBaixa=depois!=null&&Estado.estoqueEmRolos(depois);
        ultimoResumo="🗄 Baixa: −"+r.optInt("baixado")
          +(rolosBaixa?(r.optInt("baixado")==1?" rolo de ":" rolos de "):"× ")
          +Logica.nomeComMarca(nomeReal,marcaReal)
          +" · restam "+r.optInt("totalDepois")+(rolosBaixa?" rolos":"")
          +(depois!=null?" · "+Estado.rotuloEstoque(depois):"")
          +(zerou?" · zerou, joguei pra Falta em casa 🏠":"");
      }
      tela="estoque"; mudou(); toast(ultimoResumo); return;
    }
    if("ESTOQUE".equals(c.tipo)){
      JSONObject est=estado.acharEstoque(c.nome);
      // "tenho 1 pacote de papel higienico" = 12 rolos; "tenho 8 rolos" = 8
      if(Estado.ehPapelHigienico(c.nome)||Estado.ehPapelToalha(c.nome)){
        estado.garantirPapelRolos(); est=estado.acharEstoque(c.nome);
        String fraseMin=frase.toLowerCase(java.util.Locale.ROOT);
        if(fraseMin.contains("pacote")&&!fraseMin.contains("rolo")){
          int pacoteVoz=est!=null?Estado.rolosPorPacote(est):0;
          if(pacoteVoz<=0)pacoteVoz=Estado.ehPapelToalha(c.nome)?2:12;
          c.qtd=c.qtd*pacoteVoz;
          if(c.meta>0&&c.meta<=4)c.meta=c.meta*pacoteVoz; } }
      int metaVoz=c.meta>=0?c.meta:(est!=null?est.optInt("meta")
        :Math.max(c.qtd,1));
      confirmarEstoqueVoz(c,metaVoz); return;
    }
    if("MINIMO".equals(c.tipo)){
      estado.garantirPapelRolos();
      JSONObject depoisMin=estado.definirMinimoEstoque(c.nome,c.qtd);
      ultimoItem=null;
      ultimoResumo="⚠️ Mínimo de "+Logica.nomeComMarca(c.nome,
        Estado.marcaPreferida(depoisMin))+": "+c.qtd
        +" · "+Estado.rotuloEstoque(depoisMin);
      tela="estoque"; mudou(); toast(ultimoResumo); return; }
    if("META".equals(c.tipo)){
      JSONObject est=estado.acharEstoque(c.nome);
      estado.definirEstoque(c.nome,est!=null?-1:0,c.qtd,
        c.marca.isEmpty()?null:c.marca);
      if(!c.marca.isEmpty())estado.definirMarcaPreferida(c.nome,c.marca);
      JSONObject depois=estado.acharEstoque(c.nome);
      ultimoItem=null;
      ultimoResumo="🎯 Meta de "+Logica.nomeComMarca(c.nome,Estado.marcaPreferida(depois))
        +": "+c.qtd+" · tem "+Estado.temTotalEstoque(depois)
        +" · comprar "+Estado.precisaComprar(depois);
      mudou(); toast(ultimoResumo); return;
    }
    if("RECEITA".equals(c.tipo)){ JSONObject rec=estado.adicionarReceita(c.nome,null);
      ultimoItem=null; ultimoResumo=c.resumo(); tela="receitas"; mudou();
      Toast.makeText(this,"Receita anotada 🍳: "+c.nome+" — toca nela pra pôr os ingredientes",Toast.LENGTH_LONG).show(); return; }
    if("MERCADO".equals(c.tipo)){ estado.definirLocal(c.nome);
      prefs.edit().putString("ultimoMercado",c.nome).apply();
      ultimoItem=null; ultimoResumo=c.resumo(); mudou();
      Toast.makeText(this,"📍 Local do mercado: "+c.nome,Toast.LENGTH_LONG).show(); return; }
    if("LIMITE".equals(c.tipo)&&c.total!=null&&c.total>0){
      String contextoLimite=modoCompras||"carrinho".equals(tela)
        ?listaComprando
        :("falta".equals(tela)||"lista".equals(tela)?tela:"lista");
      estado.definirLimite(contextoLimite,c.total);
      ultimoItem=null; ultimoResumo=c.resumo(); mudou();
      long faltam=Logica.faltamLimite(c.total,
        estado.totalCarrinho(contextoLimite));
      Toast.makeText(this,faltam>=0?("Limite agora é "+Logica.fmt(c.total)+" · faltam "+Logica.fmt(faltam))
        :("⚠ Passou "+Logica.fmt(-faltam)+" do novo limite"),Toast.LENGTH_LONG).show(); return; }
    long precoVozNovo=c.precoUnit>0?c.precoUnit
      :(c.total!=null&&c.qtd>0?Math.round((double)c.total/c.qtd):0);
    String contextoVoz=!c.destino.isEmpty()?c.destino
      :modoCompras||"carrinho".equals(tela)?listaComprando
      :("PEGUEI".equals(c.tipo)&&c.compraExplicita
        &&("falta".equals(tela)||"lista".equals(tela))?tela:"lista");
    // "acabou X" com destino na Mensal: zera o armario igual ao
    // da Semanal, mas anota na mensal, sem criar falta
    if(c.acabouExplicito&&"lista".equals(contextoVoz))
      estado.zerarEstoqueAcabou(c.nome
        +(c.sabor.isEmpty()?"":" "+c.sabor));
    JSONObject item=null;
    JSONArray itensVoz=estado.itens();
    for(int k=0;k<itensVoz.length()&&item==null;k++){
      JSONObject cand=itensVoz.optJSONObject(k);
      if(cand==null||cand.optBoolean("excluido"))continue;
      boolean semanalCand=Estado.itemSemanal(cand);
      if("falta".equals(contextoVoz)&&!semanalCand)continue;
      if("lista".equals(contextoVoz)&&semanalCand)continue;
      if(Logica.mesmoProduto(cand.optString("nome",""),
          Estado.marcaDoItem(cand),Estado.tamanhoItem(cand)[3],"",
          c.nome,c.marca,"","")
          &&(c.sabor.isEmpty()||Logica.semAcento(Estado.saborItem(cand))
            .equals(Logica.semAcento(c.sabor)))
          &&!("PEGUEI".equals(c.tipo)&&!c.porPeso
            &&"peguei".equals(cand.optString("status"))
            &&Logica.precosPegueiDiferentes(
              Estado.precoPeguei(cand),precoVozNovo)))item=cand; }
    if(item==null&&"lista".equals(contextoVoz)){
      JSONObject porNome=estado.acharPorNome(c.nome);
      // acharPorNome pode devolver a linha peguei de outro preco:
      // essa nao se toca, nasce linha separada
      if(porNome!=null&&!("PEGUEI".equals(c.tipo)&&!c.porPeso
          &&"peguei".equals(porNome.optString("status"))
          &&Logica.precosPegueiDiferentes(
            Estado.precoPeguei(porNome),precoVozNovo)))item=porNome; }
    if(item!=null&&Estado.itemSemanal(item)&&"lista".equals(contextoVoz)
        &&!"peguei".equals(item.optString("status")))item=null;
    // ja peguei em outro contexto (livre x semanal): soma na linha
    // que existe, nao cria segunda linha do mesmo produto
    if(item==null&&"PEGUEI".equals(c.tipo))
      for(int k=0;k<itensVoz.length()&&item==null;k++){
        JSONObject cand=itensVoz.optJSONObject(k);
        if(cand==null||cand.optBoolean("excluido")
            ||!"peguei".equals(cand.optString("status")))continue;
        if(Logica.mesmoProduto(cand.optString("nome",""),
            Estado.marcaDoItem(cand),Estado.tamanhoItem(cand)[3],"",
            c.nome,c.marca,"","")
            &&(c.sabor.isEmpty()||Logica.semAcento(Estado.saborItem(cand))
              .equals(Logica.semAcento(c.sabor)))
            &&!(!c.porPeso&&Logica.precosPegueiDiferentes(
              Estado.precoPeguei(cand),precoVozNovo)))item=cand; }
    String marcaCompra=!c.marca.isEmpty()?c.marca
      :(item!=null&&"PEGUEI".equals(c.tipo)?Estado.marcaPreferida(item):"");
    long refAnterior=estado.referenciaGondolaAnterior(c.nome,marcaCompra);
    boolean novo=false;
    if(item==null){ long ref=estado.referencia(c.nome,marcaCompra);
      item=Estado.novoItem(c.nome,Logica.categoriaSugerida(c.nome),c.qtd,ref,marcaCompra); novo=true;
      try{ if(!c.sabor.isEmpty())item.put("sabor",c.sabor);
        if(!c.fragrancia.isEmpty())item.put("fragrancia",c.fragrancia);
        if("falta".equals(contextoVoz)){
          item.put("origem","semanal"); item.put("classe",Estado.TIPO_POR_FORA);
          item.put("infiltrado",false); }
        else if("livre".equals(contextoVoz)){
          // mostarda (Su 18/12/2026): item da Semanal falado na
          // livre vincula a Semanal, nao vira livre que some
          if(!estado.vincularSemanalDaFalta(item)){
            item.put("origem","livre"); item.put("classe",Estado.TIPO_POR_FORA);
            item.put("infiltrado",false); } }
        else if("PEGUEI".equals(c.tipo)&&!c.infiltrado
            &&estado.acharItemExato(c.nome)==null){
          item.put("infiltrado",true); c.infiltrado=true; }
      }catch(Exception e){}
      estado.adicionar(item); }
    try{
      if("FALTANTE".equals(c.tipo)){ item.put("status","faltante");
        estado.adicionarFalta(item.optString("nome"),item.optInt("qtd",1)); }
      else { boolean jaPeguei=!novo&&"PEGUEI".equals(c.tipo)
          &&"peguei".equals(item.optString("status"));
        int qtdFinal=jaPeguei?Math.max(1,item.optInt("qtd",1))+Math.max(1,c.qtd):c.qtd;
        if(item.optInt("qtd",1)!=qtdFinal&&c.total==null&&c.precoUnit==0)item.put("totalCentavos",JSONObject.NULL);
        // voz repetida do mesmo produto SOMA (3+3+1=7, Su 18/12/2026);
        // sobrescrever registrava so a ultima frase
        item.put("qtd",qtdFinal); c.qtd=qtdFinal;
        if(!c.unidade.isEmpty())item.put("unidade",c.unidade);
        if(!c.sabor.isEmpty())item.put("sabor",c.sabor);
        if(!c.fragrancia.isEmpty())item.put("fragrancia",c.fragrancia);
        if("falta".equals(contextoVoz)){
          item.put("origem","semanal"); item.put("classe",Estado.TIPO_POR_FORA);
          item.put("infiltrado",false); }
        if("livre".equals(contextoVoz)&&novo
            &&!Estado.itemSemanal(item)){
          item.put("origem","livre"); item.put("classe",Estado.TIPO_POR_FORA);
          item.put("infiltrado",false); }
        // item que ja existia como livre e casa com falta da
        // Semanal: vincula antes de resolver a falta
        if("livre".equals(contextoVoz)&&"PEGUEI".equals(c.tipo))
          estado.vincularSemanalDaFalta(item);
        if(c.porPeso){ item.put("porPeso",true); item.put("pesoGramas",c.pesoGramas); item.put("precoKgCentavos",c.precoKg); }
        if(c.total!=null){ long totalFinal=c.total;
          if(jaPeguei&&!item.isNull("totalCentavos"))
            totalFinal+=item.optLong("totalCentavos");
          item.put("totalCentavos",totalFinal);
          item.put("precoCentavos",Math.round((double)totalFinal/Math.max(1,c.qtd)));
          item.put("precoGondolaCentavos",Math.round((double)totalFinal/Math.max(1,c.qtd))); }
        else if(c.precoUnit>0){ item.put("precoCentavos",c.precoUnit);
          item.put("precoGondolaCentavos",c.precoUnit);
          item.put("totalCentavos",JSONObject.NULL); }
        if(c.infiltrado)item.put("infiltrado",true);
        if(!marcaCompra.isEmpty()){ item.put("marca",marcaCompra);
          if(!c.marca.isEmpty())item.put("marcaPreferida",c.marca); }
        item.put("status","PEGUEI".equals(c.tipo)?"peguei":"pendente");
        if("PEGUEI".equals(c.tipo)){
          item.put("pegueiEm",System.currentTimeMillis());
          item.put("readicionadoEm",System.currentTimeMillis());
          item.put("excluidaManual",false);
          JSONObject falta=estado.acharFalta(
            item.optString("nome")+(item.optString("sabor","").isEmpty()
              ?"":" "+item.optString("sabor","")));
          if(falta!=null)estado.resolverFalta(falta);
          if(!c.marca.isEmpty())
            estado.definirMarcaPreferida(item.optString("nome"),c.marca); } }
      item.put("atualizadoEm",System.currentTimeMillis());
    }catch(Exception e){}
    ultimoItem=item;
    ultimoResumo=c.acabouExplicito&&"lista".equals(contextoVoz)
      ?c.nome+" → lista mensal 🛒"
      :c.resumo()+(novo&&c.infiltrado?" (entrou como infiltrado)":"");
    if(c.acabouExplicito&&"lista".equals(contextoVoz))
      Toast.makeText(this,"Anotado na lista mensal 🛒: "
        +Logica.nomeComMarca(c.nome,c.marca),
        Toast.LENGTH_LONG).show();
    long precoAnotado=c.precoUnit>0?c.precoUnit:(c.total!=null&&c.qtd>0?Math.round((double)c.total/c.qtd):0);
    if("PEGUEI".equals(c.tipo)&&precoAnotado>0){
      String comp=Logica.textoComparacao(Logica.nomeComMarca(c.nome,marcaCompra)+" (gôndola)",
        precoAnotado,refAnterior);
      if(!comp.isEmpty())ultimoResumo+="\n"+comp;
      if(marcaCompra.isEmpty())
        ultimoResumo+="\nQual a marca? Fala a marca ou toca em Corrigir — "
          +"a oscilação é por marca."; }
    if("PEGUEI".equals(c.tipo)
        &&estado.levandoAMais(item,c.qtd,c.unidade))
      ultimoResumo+="\n⚠ Você está levando a mais que o necessário pra meta.";
    if("PEGUEI".equals(c.tipo)&&(modoCompras||c.compraExplicita)){
      String contextoResumo=modoCompras?listaComprando:contextoVoz;
      long totalResumo=estado.totalCarrinho(contextoResumo);
      int[] prog=estado.progresso(contextoResumo);
      ultimoResumo+="\n🛒 No carrinho "+Logica.fmt(totalResumo);
      if(estado.limite(contextoResumo)>0){
        long faltam=Logica.faltamLimite(estado.limite(contextoResumo),totalResumo);
        ultimoResumo+=faltam>=0?" · faltam "+Logica.fmt(faltam)
          +" pro limite":" · ⚠ passou "+Logica.fmt(-faltam)+" do limite"; }
      ultimoResumo+=" · "+prog[0]+" de "+Math.max(prog[1],prog[0])+" riscados"; }
    Vibrator vib=(Vibrator)getSystemService(VIBRATOR_SERVICE);
    if(vib!=null)vib.vibrate(VibrationEffect.createOneShot(80,VibrationEffect.DEFAULT_AMPLITUDE));
    mudou();
    falarAnotado();
  }

  // ---------- atualizacao direta pelo app (UM toque so) ----------
  // Um toque faz tudo: procura, baixa com progresso visivel e abre o
  // instalador do Android. A unica confirmacao e a do proprio Android
  // ("Atualizar/Cancelar" na tela dele) — avisado na tela antes de abrir.
  int versaoAtualCodigo(){ try{ return getPackageManager().getPackageInfo(getPackageName(),0).versionCode; }catch(Exception e){ return 0; } }
  String versaoAtualNome(){ try{ return getPackageManager().getPackageInfo(getPackageName(),0).versionName; }catch(Exception e){ return "?"; } }
  void mostrarProgressoAtualizacao(String msg){
    if(dlgAtualizacao==null||!dlgAtualizacao.isShowing()){
      txtProgressoAtualizacao=texto(msg,17,COR_TEXTO,false);
      txtProgressoAtualizacao.setPadding(dp(24),dp(8),dp(24),dp(8));
      dlgAtualizacao=new AlertDialog.Builder(this)
        .setTitle("⬆ Atualizando o Anota Aí")
        .setView(txtProgressoAtualizacao)
        .setCancelable(false)
        .create();
      dlgAtualizacao.show();
    } else txtProgressoAtualizacao.setText(msg);
  }
  void fecharProgressoAtualizacao(){
    if(dlgAtualizacao!=null&&dlgAtualizacao.isShowing())dlgAtualizacao.dismiss();
    dlgAtualizacao=null; txtProgressoAtualizacao=null;
  }
  void terminarAtualizacao(){
    atualizando=false;
    if(btnAtualizar!=null){ btnAtualizar.setEnabled(true); btnAtualizar.setText("⬆ Atualizar"); }
  }
  void verificarAtualizacao(){
    if(atualizando){ // segundo toque nao dispara outro download por cima
      mostrarProgressoAtualizacao("Já estou atualizando, Su — é um toque só. 😊");
      return;
    }
    if(Config.ENDPOINT.isEmpty()&&(Config.ENDPOINT_DIRETO==null
        ||Config.ENDPOINT_DIRETO.isEmpty())){
      Toast.makeText(this,"Atualização ainda não ativada",Toast.LENGTH_LONG).show(); return; }
    atualizando=true;
    if(btnAtualizar!=null){ btnAtualizar.setEnabled(false); btnAtualizar.setText("⏳ Atualizando…"); }
    mostrarProgressoAtualizacao("Procurando atualização…");
    new Thread(()->{
      // Ponte Pages primeiro: provada entregando /apk inteiro.
      // Direto workers.dev truncou o APK (~4,8 de 10,1 MB) e o
      // botao parecia morto (Su 18/12/2026) — ele e so reserva.
      Exception ultimo=null;
      for(String ep:endpointsOrdem()){
        try{
          HttpURLConnection con=(HttpURLConnection)new URL(ep+"/versao").openConnection();
          con.setConnectTimeout(8000); con.setReadTimeout(8000);
          con.setRequestProperty("Authorization","Bearer "+Config.TOKEN);
          con.setRequestProperty("User-Agent","AnotaAiMuse/1.15 (Android)");
          con.setRequestProperty("Cache-Control","no-cache");
          if(con.getResponseCode()!=200)throw new Exception("codigo "+con.getResponseCode());
          JSONObject v=new JSONObject(ler(con.getInputStream()));
          int nova=v.optInt("versionCode",0); String nome=v.optString("versionName","");
          String sha=v.optString("sha256","");
          if(nova<=0)throw new Exception("versao invalida");
          if(nova<=versaoAtualCodigo()){
            handler.post(()->{ fecharProgressoAtualizacao(); terminarAtualizacao();
              new AlertDialog.Builder(this).setTitle("✓ Já está atualizado")
                .setMessage("Você já está na versão mais nova (v"+versaoAtualNome()+").")
                .setPositiveButton("Beleza",null).show(); });
          } else baixarEInstalar(nome,sha,0);
          return;
        }catch(Exception e){ ultimo=e; }
      }
      handler.post(()->{ fecharProgressoAtualizacao(); terminarAtualizacao();
        Toast.makeText(this,
        "Não consegui verificar agora. Confere a internet e toca em Atualizar de novo.",Toast.LENGTH_LONG).show(); });
    }).start();
  }
  String sha256Arquivo(File f)throws Exception{
    java.security.MessageDigest md=
      java.security.MessageDigest.getInstance("SHA-256");
    try(InputStream in=new FileInputStream(f)){
      byte[] buf=new byte[16384]; int n;
      while((n=in.read(buf))>0)md.update(buf,0,n); }
    StringBuilder sb=new StringBuilder();
    for(byte b:md.digest())sb.append(String.format("%02x",b&0xff));
    return sb.toString(); }
  void baixarEInstalar(String nomeNova,String shaEsperado,int tentativa){
    String[] endpoints=endpointsOrdem();
    if(tentativa>=endpoints.length){
      handler.post(()->{ fecharProgressoAtualizacao(); terminarAtualizacao();
        Toast.makeText(this,
        "O download falhou. Toca em Atualizar pra tentar de novo.",Toast.LENGTH_LONG).show(); });
      return; }
    handler.post(()->mostrarProgressoAtualizacao(tentativa==0
      ?"Baixando a versão "+nomeNova+"… 0%"
      :"Tentando outro caminho pra baixar a versão "+nomeNova+"… 0%"));
    new Thread(()->{ try{
      HttpURLConnection con=(HttpURLConnection)new URL(
        endpoints[tentativa]+"/apk").openConnection();
      con.setConnectTimeout(10000); con.setReadTimeout(20000);
      con.setRequestProperty("Authorization","Bearer "+Config.TOKEN);
      con.setRequestProperty("User-Agent","AnotaAiMuse/1.15 (Android)");
      con.setRequestProperty("Cache-Control","no-cache");
      if(con.getResponseCode()!=200) throw new Exception("codigo "+con.getResponseCode());
      long total=con.getContentLengthLong();
      File destino=new File(getCacheDir(),"atualizacao.apk");
      long baixado=0; int ultimoPct=-1;
      try(InputStream in=con.getInputStream(); OutputStream os=new FileOutputStream(destino)){
        byte[] buf=new byte[16384]; int n;
        while((n=in.read(buf))>0){ os.write(buf,0,n); baixado+=n;
          if(total>0){ int pct=(int)Math.min(100,baixado*100/total);
            if(pct!=ultimoPct){ ultimoPct=pct; final int p=pct;
              handler.post(()->mostrarProgressoAtualizacao(
                "Baixando a versão "+nomeNova+"… "+p+"%")); } } }
      }
      // download cortado nao abre instalador: tenta o outro caminho
      // sozinho, sem pedir outro toque (um toque so, sempre)
      if(baixado<10000||(total>0&&baixado!=total))
        throw new Exception("download incompleto "+baixado+"/"+total);
      if(shaEsperado!=null&&shaEsperado.matches("[0-9a-fA-F]{64}")
          &&!shaEsperado.equalsIgnoreCase(sha256Arquivo(destino)))
        throw new Exception("apk nao confere com o publicado");
      handler.post(()->instalarApk(destino));
    }catch(Exception e){
      baixarEInstalar(nomeNova,shaEsperado,tentativa+1);
    }
    }).start();
  }
  void instalarApk(File apk){
    apkPendenteInstalar=apk;
    if(!getPackageManager().canRequestPackageInstalls()){
      aguardandoPermissaoInstalar=true;
      mostrarProgressoAtualizacao("Falta uma permissão do Android.");
      new AlertDialog.Builder(this).setTitle("🔔 Falta uma permissão")
        .setMessage("Pra instalar a atualização, o Android pede pra você permitir que o Anota Aí instale apps. "
          +"Na próxima tela, liga a chavinha \"Permitir desta fonte\" e volta pra cá: a instalação continua sozinha, sem tocar em Atualizar de novo.")
        .setPositiveButton("Abrir a permissão",(d,w)->{
          fecharProgressoAtualizacao();
          Intent i=new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:"+getPackageName())); startActivity(i); })
        .setNegativeButton("Agora não",(d,w)->{
          aguardandoPermissaoInstalar=false;
          fecharProgressoAtualizacao(); terminarAtualizacao(); }).show();
      return;
    }
    aguardandoPermissaoInstalar=false;
    mostrarProgressoAtualizacao("Download pronto! ✅\n\nAgora o Android vai abrir a telinha dele pedindo confirmação — "
      +"é só tocar em \"Atualizar\" lá. Não é um segundo clique no app, é o Android conferindo com você.");
    // da tempo dela ler o aviso antes de o instalador do Android abrir
    handler.postDelayed(()->{
      fecharProgressoAtualizacao(); terminarAtualizacao();
      Uri uri=Uri.parse("content://com.mercadodasu.app.fileprovider/atualizacao.apk");
      Intent i=new Intent(Intent.ACTION_VIEW);
      i.setDataAndType(uri,"application/vnd.android.package-archive");
      i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_ACTIVITY_NEW_TASK);
      startActivity(i);
    },1800);
  }

  // ---------- sincronização (Worker isolado no Cloudflare) ----------
  // DESEMPENHO AO TOQUE (Su 15/12/2026): cada toque disparava uma
  // thread nova de GET+fusao+PUT do estado inteiro (75KB); toques
  // rapidos no +/- viravam varias sincronizacoes brigando pela CPU
  // do Moto G52 bem na hora de responder ao dedo. Agora: uma por vez
  // e envio juntando toques (2,5s de quietude = um envio so, com o
  // estado mais novo). Nada se perde: tudo ja esta salvo no celular
  // e o envio pendente roda assim que a atual terminar.
  boolean syncRodando=false, syncEnviarPendente=false;
  Runnable syncAgendado=null, syncRetry=null;
  int tentativasSync=0;
  void agendarRetrySync(String motivo){
    // codigo 500 do Worker (video 17/12/2026): nao desiste em
    // silencio — tenta de novo com espera crescente e o aviso
    // e tocavel pra ela forcar agora. Tudo segue salvo no celular.
    tentativasSync++;
    long[] esperas={3000,8000,20000,45000,90000};
    boolean vaiTentar=tentativasSync<=esperas.length;
    mostrarSync(motivo+" — tudo salvo no celular"
      +(vaiTentar?", tentando de novo sozinho… toque pra tentar agora"
        :". Toque aqui pra tentar de novo"),true);
    if(txtSync!=null)txtSync.setOnClickListener(v->{
      tentativasSync=0;
      if(syncRetry!=null)handler.removeCallbacks(syncRetry);
      syncRetry=null; sincronizar(true); });
    if(!vaiTentar)return;
    if(syncRetry!=null)handler.removeCallbacks(syncRetry);
    syncRetry=()->{ syncRetry=null; sincronizar(true); };
    handler.postDelayed(syncRetry,
      esperas[Math.min(tentativasSync-1,esperas.length-1)]); }
  String[] endpointsOrdem(){
    // ponte Pages provada completa (/estado e /apk inteiros);
    // direto workers.dev truncou os dois no teste da maquina
    // (18/12/2026): reserva automatica em tudo, nunca primario
    return Logica.ordemEndpoints(Config.ENDPOINT,Config.ENDPOINT_DIRETO); }
  boolean estadoJsonValido(String corpo){
    try{ JSONObject o=new JSONObject(corpo);
      return o.optJSONArray("itens")!=null
        &&o.optJSONArray("faltas")!=null; }
    catch(Exception e){ return false; } }
  void sincronizar(boolean enviar){
    if(Config.ENDPOINT.isEmpty())return;
    if(enviar){
      syncEnviarPendente=true;
      if(syncAgendado!=null)handler.removeCallbacks(syncAgendado);
      syncAgendado=()->{ syncAgendado=null; executarSyncSeLivre(); };
      handler.postDelayed(syncAgendado,2500);
    } else {
      // ja tem sincronizacao rodando ou envio a caminho (que tambem
      // faz GET+fusao): nao empilha outra por cima
      if(syncRodando||syncEnviarPendente)return;
      executarSync(false);
    } }
  void executarSyncSeLivre(){
    if(syncRodando||!syncEnviarPendente)return;
    syncEnviarPendente=false; executarSync(true); }
  /** Funde o remoto SEM perder edicao feita durante a sincronizacao
      (video Su v2.41: excluiu Biscoito+Bloco, lista zerou, sync em
      andamento fundiu a copia velha e os 2 voltaram). Snapshot do
      local + carimbo: se ela mexeu enquanto fundia (excluir toca o
      carimbo), refunde com o estado ATUAL — a lapide nova vence a
      copia ativa antiga do servidor, nunca o contrario. */
  Estado fundirSemPerderEdicao(Estado remoto){
    for(int tent=0;tent<5;tent++){
      Estado antes; long carimboAntes; String jsonAntes;
      synchronized(travaEstado){ antes=estado;
        carimboAntes=antes.raiz.optLong("atualizadoEm");
        jsonAntes=antes.paraJson(); }
      Estado fundido=Estado.fundir(Estado.deJson(jsonAntes),remoto);
      synchronized(travaEstado){
        if(estado==antes
            &&estado.raiz.optLong("atualizadoEm")==carimboAntes){
          estado=fundido; return fundido; }
        if(tent==4){ estado=Estado.fundir(estado,remoto);
          return estado; } } }
    return estado; }
  void executarSync(final boolean enviar){ executarSync(enviar,0); }
  void executarSync(final boolean enviar,final int tentativaEndpoint){
    String[] endpoints=endpointsOrdem();
    final String endpointSync=endpoints[Math.min(tentativaEndpoint,
      endpoints.length-1)];
    syncRodando=true;
    new Thread(()->{ try{
      // serializa o estado AQUI (thread de fundo): com foto do cupom em
      // base64, paraJson() na UI travava abertura/historico
      // enviar = GET + fusao + PUT do fundido: PUT cego do estado local
      // ressuscitava item limpo pela Muse (estoque zerado 15/12/2026)
      String jsonEnviar=null; boolean jaIgualRemoto=false;
      if(enviar){
        try{ HttpURLConnection conG=(HttpURLConnection)new URL(endpointSync+"/estado").openConnection();
          conG.setConnectTimeout(10000); conG.setReadTimeout(20000);
          conG.setRequestProperty("Authorization","Bearer "+Config.TOKEN);
          conG.setRequestProperty("User-Agent","AnotaAiMuse/1.4 (Android)");
          if(conG.getResponseCode()>=200&&conG.getResponseCode()<300){
            String corpoG=ler(conG.getInputStream());
            if(corpoG!=null&&estadoJsonValido(corpoG)){
              Estado remotoG=Estado.deJson(corpoG);
              Estado fundidoG=fundirSemPerderEdicao(remotoG);
              // economia KV: fusao igual ao remoto = nada a gravar,
              // nem PUT (a trava semAlteracao do Worker e a 2a defesa)
              jaIgualRemoto=Estado.jsonCanonico(fundidoG.raiz)
                .equals(Estado.jsonCanonico(remotoG.raiz));
              prefs.edit().putString("estado",estado.paraJson()).apply(); } }
        }catch(Exception e){}
        jsonEnviar=estado.paraJson(); }
      if(enviar&&jaIgualRemoto){ syncRodando=false;
        handler.post(()->{ tentativasSync=0;
          mostrarSync("Sincronizado com a Muse ✓",false);
          if(syncEnviarPendente)executarSyncSeLivre(); });
        return; }
      HttpURLConnection con=(HttpURLConnection)new URL(endpointSync+"/estado").openConnection();
      // 20s: estado pode levar a foto do cupom inteiro (base64) pra Muse ler
      con.setConnectTimeout(10000); con.setReadTimeout(20000);
      con.setRequestProperty("Authorization","Bearer "+Config.TOKEN);
      con.setRequestProperty("Content-Type","application/json");
      con.setRequestProperty("User-Agent","AnotaAiMuse/1.4 (Android)");
      if(enviar){ con.setRequestMethod("PUT"); con.setDoOutput(true);
        try(OutputStream os=con.getOutputStream()){ os.write(jsonEnviar.getBytes("UTF-8")); } }
      int cod=con.getResponseCode();
      if(cod>=200&&cod<300){ String corpo=ler(con.getInputStream());
        // PUT devolve o estado FUNDIDO pelo Worker ({ok,estado}):
        // adota fundindo com o local (edicao feita durante o envio
        // nao se perde), igual ao GET
        String corpoEstado=null;
        if(corpo!=null&&corpo.trim().startsWith("{")){
          try{ JSONObject respPut=new JSONObject(corpo);
            JSONObject estadoPut=respPut.optJSONObject("estado");
            if(estadoPut!=null&&estadoPut.optJSONArray("itens")!=null)
              corpoEstado=estadoPut.toString();
            else if(!enviar&&estadoJsonValido(corpo))corpoEstado=corpo;
          }catch(Exception e){
            if(!enviar&&estadoJsonValido(corpo))corpoEstado=corpo; } }
        if(corpoEstado!=null){
          Estado remoto=Estado.deJson(corpoEstado);
          final String jsonFundido, canonRemoto, canonAntes, canonFundido;
          String jsonAntesSync;
          synchronized(travaEstado){ jsonAntesSync=estado.paraJson(); }
          Estado fundidoPut=fundirSemPerderEdicao(remoto);
          jsonFundido=fundidoPut.paraJson();
          // canonico (ordenar todas as chaves) so quando o cru
          // difere: abertura/troca de aba nao paga esse custo a toa
          canonAntes=jsonAntesSync.equals(jsonFundido)?"igual"
            :Estado.jsonCanonico(new JSONObject(jsonAntesSync));
          canonFundido=jsonAntesSync.equals(jsonFundido)?"igual"
            :Estado.jsonCanonico(fundidoPut.raiz);
          canonRemoto=jsonFundido.equals(corpoEstado)?canonFundido
            :Estado.jsonCanonico(remoto.raiz);
          prefs.edit().putString("estado",jsonFundido).apply();
          // devolve pro Worker so se a fusao mudou CONTEUDO (ordem de
          // chave do JSON nao conta: era reenvio+redesenho a toa)
          if(!canonFundido.equals(canonRemoto)) sincronizar(true);
          final boolean mudouAlgo=!canonFundido.equals(canonAntes);
          handler.post(()->{ tentativasSync=0; mostrarSync("Sincronizado com a Muse ✓",false);
            // conferencia do cupom aberta: nao redesenha por baixo dela
            // (o preparo e do estado anterior; aplicar recalcula fora da UI)
            if(mudouAlgo&&!"qr".equals(tela)&&!consultandoQr&&!segurandoMic)desenhar(); }); }
        else if(enviar&&corpo!=null&&corpo.contains("\"ok\""))
          handler.post(()->{ tentativasSync=0; mostrarSync("Sincronizado com a Muse ✓",false); });
        else throw new Exception("resposta incompleta");
      } else { String erroServidor="";
        try{ InputStream es=con.getErrorStream();
          if(es!=null)erroServidor=ler(es); }catch(Exception e){}
        String detalheBruto=erroServidor==null?"":erroServidor.trim();
        try{ detalheBruto=new JSONObject(detalheBruto)
          .optString("erro",detalheBruto); }catch(Exception e){}
        final String detalhe=detalheBruto;
        if(tentativaEndpoint+1<endpointsOrdem().length)
          handler.post(()->executarSync(enviar,tentativaEndpoint+1));
        else handler.post(()->agendarRetrySync("Sem sincronizar agora (código "
          +cod+")"+(detalhe.isEmpty()?"":" — "+detalhe))); }
    }catch(Exception e){
      if(tentativaEndpoint+1<endpointsOrdem().length)
        handler.post(()->executarSync(enviar,tentativaEndpoint+1));
      else handler.post(()->agendarRetrySync("Sem internet agora")); }
    finally{ handler.post(()->{ syncRodando=false;
      if(syncEnviarPendente&&syncAgendado==null)executarSyncSeLivre(); }); }
    }).start();
  }
  String ler(InputStream in)throws Exception{ ByteArrayOutputStream bos=new ByteArrayOutputStream();
    byte[] buf=new byte[8192]; int n; while((n=in.read(buf))>0)bos.write(buf,0,n);
    return bos.toString("UTF-8"); }
}

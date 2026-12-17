package com.mercadodasu.app;
import android.app.Activity; import android.content.Intent;
import android.graphics.Color; import android.graphics.Typeface;
import android.os.Bundle; import android.os.Handler;
import android.text.InputType; import android.view.*;
import android.webkit.*; import android.widget.*;

/** Consulta completa da SEFAZ em TELA CHEIA do app (nao dialogo).
    O teclado nao abria no campo da pagina dentro do AlertDialog
    (v1.31 nao bastou no Moto G52 da Su), entao o campo dos
    caracteres e NATIVO do app, embaixo da pagina: tocar nele abre
    o teclado sempre. Ela digita o codigo da imagem, toca em
    Consultar e o app preenche o formulario da pagina (mesma
    sessao) e envia. Quando a nota completa aparece, o HTML volta
    pra MainActivity aplicar os descontos. */
public class ConsultaActivity extends Activity{
  static String resultadoHtml=""; // so em memoria, nunca gravado
  WebView web; EditText campoCodigo; TextView status; Button btnConsultar;
  Handler handler=new Handler(); boolean encerrado=false;
  final Runnable[] vigia=new Runnable[1];

  @Override protected void onCreate(Bundle b){ super.onCreate(b);
    resultadoHtml="";
    String url=getIntent().getStringExtra("url");
    final String chave=getIntent().getStringExtra("chave");
    LinearLayout raiz=new LinearLayout(this);
    raiz.setOrientation(LinearLayout.VERTICAL);
    raiz.setBackgroundColor(0xFFEFF7FB);
    TextView titulo=new TextView(this);
    titulo.setText("🔎 Consulta completa da SEFAZ");
    titulo.setTextSize(20); titulo.setTypeface(Typeface.DEFAULT_BOLD);
    titulo.setTextColor(0xFF0C3542); titulo.setPadding(36,24,36,4);
    raiz.addView(titulo);
    TextView explica=new TextView(this);
    explica.setText("A chave já vai preenchida na página. Digita aqui "
      +"embaixo os caracteres da imagem e toca em Consultar — quando "
      +"a nota completa aparecer, eu leio sozinha e volto pra "
      +"conferência. Você não precisa fazer mais nada.");
    explica.setTextSize(15); explica.setTextColor(0xFF33565F);
    explica.setPadding(36,0,36,10); raiz.addView(explica);
    web=new WebView(this);
    web.getSettings().setJavaScriptEnabled(true);
    web.getSettings().setDomStorageEnabled(true);
    web.getSettings().setUseWideViewPort(true);
    web.getSettings().setLoadWithOverviewMode(true);
    web.getSettings().setSupportZoom(true);
    web.getSettings().setBuiltInZoomControls(true);
    web.getSettings().setDisplayZoomControls(false);
    CookieManager.getInstance().setAcceptCookie(true);
    CookieManager.getInstance().setAcceptThirdPartyCookies(web,true);
    raiz.addView(web,new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,0,1));
    status=new TextView(this);
    status.setText("Abrindo a consulta completa…");
    status.setTextSize(14); status.setTextColor(0xFF5A7A85);
    status.setPadding(36,10,36,4); raiz.addView(status);
    // campo NATIVO + botao: teclado garantido ao tocar
    LinearLayout linha=new LinearLayout(this);
    linha.setOrientation(LinearLayout.HORIZONTAL);
    linha.setGravity(Gravity.CENTER_VERTICAL);
    linha.setPadding(28,6,28,10);
    campoCodigo=new EditText(this);
    campoCodigo.setHint("Caracteres da imagem");
    campoCodigo.setTextSize(20); campoCodigo.setGravity(Gravity.CENTER);
    campoCodigo.setInputType(InputType.TYPE_CLASS_TEXT
      |InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
      |InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
    campoCodigo.setBackgroundColor(Color.WHITE);
    campoCodigo.setPadding(24,28,24,28);
    linha.addView(campoCodigo,new LinearLayout.LayoutParams(
      0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
    Space sp=new Space(this);
    linha.addView(sp,new LinearLayout.LayoutParams(18,1));
    btnConsultar=new Button(this);
    btnConsultar.setText("Consultar");
    btnConsultar.setTextSize(18); btnConsultar.setAllCaps(false);
    btnConsultar.setTextColor(Color.WHITE);
    btnConsultar.setBackgroundColor(0xFF1B7FA8);
    btnConsultar.setPadding(36,28,36,28);
    btnConsultar.setOnClickListener(v->enviarCodigo(chave));
    linha.addView(btnConsultar);
    raiz.addView(linha);
    Button fechar=new Button(this);
    fechar.setText("Fechar e voltar pra conferência");
    fechar.setTextSize(16); fechar.setAllCaps(false);
    LinearLayout.LayoutParams lpF=new LinearLayout.LayoutParams(
      ViewGroup.LayoutParams.MATCH_PARENT,130);
    lpF.setMargins(28,0,28,24); raiz.addView(fechar,lpF);
    fechar.setOnClickListener(v->{ setResult(RESULT_CANCELED); finish(); });
    setContentView(raiz);
    // teclado encolhe a tela (campo fica visivel), sem dialogo
    getWindow().setSoftInputMode(
      WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
      |WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED);

    vigia[0]=()->{
      if(encerrado)return;
      web.evaluateJavascript(
        "(function(){return document.documentElement.outerHTML;})()",
        valor->{
          if(encerrado||valor==null)return;
          try{
            String html=new org.json.JSONArray("["+valor+"]")
              .optString(0,"");
            if(html.length()>200){
              Logica.NotaQrInfo detalhada=Logica.parseNfceHtml(html);
              // nota completa carregada (DANFE) volta SEMPRE, tenha
              // ou nao desconto discriminado — na v1.33 ela carregou
              // e a Su ficou olhando pra pagina sem saber o que fazer
              if(Logica.ehPaginaNotaCompleta(html,detalhada)){
                encerrado=true; resultadoHtml=html;
                status.setText("✓ Nota completa lida — voltando pra "
                  +"conferência…");
                btnConsultar.setEnabled(false);
                campoCodigo.setEnabled(false);
                Toast.makeText(ConsultaActivity.this,
                  "✓ Nota completa lida",Toast.LENGTH_LONG).show();
                setResult(RESULT_OK,new Intent());
                handler.postDelayed(()->finish(),900);
                return; } }
          }catch(Exception e){}
          handler.postDelayed(vigia[0],1500); }); };
    web.setWebViewClient(new WebViewClient(){
      @Override public void onPageFinished(WebView view,String u){
        if(encerrado)return;
        // se a pagina que carregou ja e a nota completa, a vigia
        // reconhece e volta; senao e o formulario do codigo
        status.setText("Digita os caracteres da imagem aqui embaixo "
          +"e toca em Consultar. Quando a nota completa aparecer, "
          +"eu leio e volto sozinha.");
        preencherChave(view,chave);
        handler.removeCallbacks(vigia[0]);
        handler.postDelayed(vigia[0],1200); }
      @Override public void onReceivedError(WebView view,
          WebResourceRequest req,WebResourceError erro){
        if(req!=null&&req.isForMainFrame()&&!encerrado)
          status.setText("A página da SEFAZ não abriu agora. "
            +"Fecha e tenta de novo, ou fotografa o cupom em partes."); }
    });
    if(url!=null)web.loadUrl(url);
  }
  void preencherChave(WebView view,String chave){
    if(chave==null||chave.length()!=44)return;
    String js="(function(){var ins=document.querySelectorAll('input');"
      +"for(var i=0;i<ins.length;i++){var n=(ins[i].name+' '+ins[i].id)"
      +".toLowerCase();if(ins[i].maxLength==44||n.indexOf('chave')>=0){"
      +"if(!ins[i].value)ins[i].value='"+chave+"';"
      +"ins[i].dispatchEvent(new Event('input',{bubbles:true}));"
      +"ins[i].dispatchEvent(new Event('change',{bubbles:true}));"
      +"break;}}})()";
    view.evaluateJavascript(js,null);
  }
  /** Preenche o campo dos caracteres na pagina e envia o formulario
      (botao Consultar da pagina ou submit), mesma sessao. */
  void enviarCodigo(String chave){
    String codigo=campoCodigo.getText().toString().trim();
    if(codigo.isEmpty()){
      Toast.makeText(this,"Digita os caracteres da imagem primeiro 🙂",
        Toast.LENGTH_LONG).show();
      campoCodigo.requestFocus(); return; }
    preencherChave(web,chave);
    status.setText("Consultando na SEFAZ… quando a nota completa "
      +"aparecer aqui, eu leio sozinha e volto pra conferência.");
    String js="(function(){var ins=document.querySelectorAll('input');"
      +"var alvo=null;"
      +"for(var i=0;i<ins.length;i++){var t=(ins[i].type||'').toLowerCase();"
      +"var n=(ins[i].name+' '+ins[i].id).toLowerCase();"
      +"if(t=='text'||t==''){"
      +"if(n.indexOf('captcha')>=0||n.indexOf('codigo')>=0"
      +"||n.indexOf('caracter')>=0||n.indexOf('imagem')>=0){alvo=ins[i];break;}"
      +"if(ins[i].maxLength>0&&ins[i].maxLength<=10&&!alvo)alvo=ins[i];}}"
      +"if(alvo){alvo.value='"+codigo.replace("'","")+"';"
      +"alvo.dispatchEvent(new Event('input',{bubbles:true}));"
      +"alvo.dispatchEvent(new Event('change',{bubbles:true}));}"
      +"var btns=document.querySelectorAll("
      +"'input[type=submit],input[type=button],button');"
      +"for(var j=0;j<btns.length;j++){"
      +"var rot=((btns[j].value||'')+' '+(btns[j].textContent||''))"
      +".toLowerCase();"
      +"if(rot.indexOf('consultar')>=0){btns[j].click();return 'ok';}}"
      +"var f=alvo?alvo.form:document.querySelector('form');"
      +"if(f){f.submit();return 'submit';}return 'sem-form';})()";
    web.evaluateJavascript(js,valor->{
      if(valor!=null&&valor.contains("sem-form"))
        status.setText("Não achei o formulário na página — "
          +"resolve direto nela e toca em Consultar lá."); });
  }
  @Override protected void onDestroy(){
    encerrado=true; handler.removeCallbacks(vigia[0]);
    try{ if(web!=null)web.destroy(); }catch(Exception e){}
    super.onDestroy();
  }
}

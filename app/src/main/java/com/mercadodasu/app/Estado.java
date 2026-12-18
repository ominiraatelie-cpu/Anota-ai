package com.mercadodasu.app;
import org.json.*; import java.util.*;
/** Estado completo (lista atual + histórico) em JSON; sincroniza como documento único. */
public final class Estado {
  /** Ordem de corredor, a mesma na lista mensal, no estoque e na falta. */
  public static final String[] CATEGORIAS={"Hortifruti","Frios","Mercearia","Limpeza e higiene","Outros"};
  public static int ordemCategoria(String cat){
    for(int k=0;k<CATEGORIAS.length;k++) if(CATEGORIAS[k].equals(cat)) return k;
    return CATEGORIAS.length; }
  public JSONObject raiz;
  boolean suprimirFaltaAutomatica=false;
  public Estado(JSONObject r){ raiz=r; }
  public static Estado novo(){ try{ JSONObject r=new JSONObject();
    r.put("versao",1); r.put("atualizadoEm",System.currentTimeMillis()); r.put("limiteCentavos",30000);
    r.put("itens",new JSONArray()); r.put("historico",new JSONArray()); r.put("faltas",new JSONArray()); r.put("referencias",new JSONObject());
    r.put("localCompra",""); r.put("localCompraEm",0L); r.put("locaisUsados",new JSONArray());
    return new Estado(r);}catch(Exception e){throw new RuntimeException(e);} }
  public static Estado deJson(String s){ try{return new Estado(new JSONObject(s));}catch(Exception e){return novo();} }
  public String paraJson(){ return raiz.toString(); }
  /** Reset total pedido pela Su (17/12/2026): lapides de tudo +
      resetEm mais novo vence qualquer copia antiga na fusao, pra
      celular/PC/Worker nao ressuscitarem. So limite padrao fica. */
  public Estado zerarTudo(long resetEm){
    try{
      JSONObject r=new JSONObject();
      r.put("versao",1); r.put("atualizadoEm",resetEm);
      r.put("resetEm",resetEm); r.put("limiteCentavos",30000);
      r.put("organizacaoVersao",5);
      for(String chave:new String[]{"itens","faltas","estoque",
          "receitas","historico"}){
        JSONArray lapides=new JSONArray();
        JSONArray atual=raiz.optJSONArray(chave);
        if(atual!=null)for(int k=0;k<atual.length();k++){
          JSONObject i=atual.optJSONObject(k); if(i==null)continue;
          JSONObject lap=new JSONObject(i.toString());
          lap.put("excluido",true); lap.put("atualizadoEm",resetEm);
          lap.put("resetEm",resetEm);
          if("estoque".equals(chave)){ lap.put("tem",0);
            JSONArray vs=lap.optJSONArray("variantes");
            if(vs!=null)for(int j=0;j<vs.length();j++){
              JSONObject v=vs.optJSONObject(j); if(v==null)continue;
              v.put("tem",0); v.put("pesoGramas",0);
              v.put("excluido",true); v.put("lapideZerada",true);
              v.put("atualizadoEm",resetEm); } }
          lapides.put(lap); }
        r.put(chave,lapides); }
      r.put("referencias",new JSONObject());
      r.put("referenciasTamanho",new JSONObject());
      r.put("referenciasGondola",new JSONObject());
      r.put("referenciasGondolaTamanho",new JSONObject());
      r.put("localCompra",""); r.put("localCompraEm",resetEm);
      r.put("locaisUsados",new JSONArray());
      r.put("apelidosLocais",new JSONObject());
      r.put("decisoesDestino",new JSONObject());
      r.put("atalhosSemanal",new JSONArray());
      r.put("fotosCupom",new JSONArray());
      r.put("fotosEtiqueta",new JSONArray());
      r.put("diagnosticos",new JSONArray());
      return new Estado(r);
    }catch(Exception e){ throw new RuntimeException(e); } }
  /** Organizacao (dedup/auditoria/papel) ja aplicada neste estado:
      abertura pula a sequencia pesada (travamento v2.4). Estado que
      volta de servidor antigo sem o carimbo roda uma vez e recarimba. */
  public boolean organizacaoAtual(){ return raiz.optInt("organizacaoVersao")>=5; }
  public void marcarOrganizacaoAtual(){
    try{ raiz.put("organizacaoVersao",5); }catch(Exception e){} }
  /** JSON com chaves ordenadas: comparar conteudo sem depender da
      ordem das chaves (ordem diferente nao e mudanca; sem isso a
      sincronizacao redesenhava e reenviava a cada abertura). */
  public static String jsonCanonico(Object v){
    StringBuilder b=new StringBuilder(); jsonCanonico(v,b); return b.toString(); }
  static void jsonCanonico(Object v,StringBuilder b){
    if(v==null||v==JSONObject.NULL){ b.append("null"); return; }
    if(v instanceof JSONObject){ JSONObject o=(JSONObject)v;
      List<String> chaves=new ArrayList<>();
      Iterator<String> it=o.keys(); while(it.hasNext())chaves.add(it.next());
      Collections.sort(chaves); b.append('{');
      boolean primeiro=true;
      for(String k:chaves){ if(!primeiro)b.append(','); primeiro=false;
        b.append(JSONObject.quote(k)).append(':');
        jsonCanonico(o.opt(k),b); }
      b.append('}'); return; }
    if(v instanceof JSONArray){ JSONArray a=(JSONArray)v; b.append('[');
      for(int k=0;k<a.length();k++){ if(k>0)b.append(',');
        jsonCanonico(a.opt(k),b); }
      b.append(']'); return; }
    if(v instanceof String){ b.append(JSONObject.quote((String)v)); return; }
    if(v instanceof Number){ double d=((Number)v).doubleValue();
      if(d==Math.rint(d)&&Math.abs(d)<9.007199254740992E15)
        b.append(String.valueOf((long)d));
      else b.append(String.valueOf(d));
      return; }
    b.append(String.valueOf(v)); }
  public JSONArray itens(){ return raiz.optJSONArray("itens"); }
  /** Historico bruto, com lapides: gravar compra nova e fusao. */
  public JSONArray historico(){
    JSONArray h=raiz.optJSONArray("historico");
    if(h==null){ h=new JSONArray();
      try{raiz.put("historico",h);}catch(Exception e){} }
    return h; }
  /** Historico VISIVEL: compra manual excluida vira lapide
      (excluido=true) pra sincronizacao nao ressuscitar, e some de
      toda leitura — tela, totais, comparativo, pre-lista. */
  public JSONArray historicoVisivel(){
    JSONArray bruto=historico();
    JSONArray visivel=new JSONArray();
    for(int k=0;k<bruto.length();k++){ JSONObject r=bruto.optJSONObject(k);
      if(r!=null&&!r.optBoolean("excluido")
          &&!compraManualZerada(r))visivel.put(r); }
    return visivel; }
  /** Carimbo real de arquivamento: registro novo pos-reset nasce
      com arquivadoEm/atualizadoEm; registro da v2.22 nao tinha
      atualizadoEm e a lapide do reset (mesmo id qr-hash) vencia a
      compra recem-arquivada na fusao (novembro sumiu, 17/12/2026).
      Itens arquivados na hora carregam o carimbo do arquivamento. */
  public static long carimboCompra(JSONObject r){
    if(r==null)return 0;
    long c=Math.max(r.optLong("atualizadoEm"),r.optLong("arquivadoEm"));
    JSONArray its=r.optJSONArray("itens");
    if(its!=null)for(int k=0;k<its.length();k++){
      JSONObject it=its.optJSONObject(k);
      if(it!=null)c=Math.max(c,it.optLong("atualizadoEm")); }
    return c; }
  /** Recupera compra QR arquivada DEPOIS do reset que a lapide do
      reset engoliu na fusao: itens com carimbo posterior ao reset
      provam arquivamento novo; lapide antiga (itens pre-reset)
      continua excluida. Roda na abertura e apos fusao, sem ela
      precisar recadastrar a nota. */
  public int recuperarComprasReset(){
    int n=0; JSONArray h=historico();
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k);
      if(r==null||!r.optBoolean("excluido"))continue;
      long reset=r.optLong("resetEm");
      if(reset<=0||!compraTravadaQr(r))continue;
      long carimbo=carimboCompra(r);
      if(carimbo<=reset)continue;
      try{ r.put("excluido",false); r.remove("resetEm");
        r.put("arquivadoEm",carimbo); r.put("atualizadoEm",carimbo);
      }catch(Exception e){}
      n++; }
    if(n>0)tocar();
    return n; }
  /** Compra manual zerada (teste dela 17/12/2026: Terminei com
      carrinho R$0 arquivou Mensal R$0) nunca e compra de verdade:
      some de toda leitura, sem tocar compra real/QR. */
  public static boolean compraManualZerada(JSONObject r){
    return r!=null&&"manual".equals(r.optString("origem"))
      &&r.optLong("totalCentavos")==0&&r.optLong("subtotalCentavos")==0
      &&(r.optJSONArray("itens")==null
        ||r.optJSONArray("itens").length()==0); }
  public JSONArray faltas(){ JSONArray f=raiz.optJSONArray("faltas");
    if(f==null){ f=new JSONArray(); try{raiz.put("faltas",f);}catch(Exception e){} } return f; }
  /** Diagnosticos enviados direto pra Muse pelo backend isolado
      (Su: "copiar diagnostico deveria te enviar direto"): ultimos 10,
      sem chave/CPF/query, status aguardando/lido com lapide na fusao
      (como foto-cupom). */
  public JSONArray diagnosticos(){
    JSONArray d=raiz.optJSONArray("diagnosticos");
    if(d==null){ d=new JSONArray();
      try{raiz.put("diagnosticos",d);}catch(Exception e){} }
    return d; }
  public String adicionarDiagnostico(String texto,String versaoApp,
      String tipo){
    String id=UUID.randomUUID().toString();
    long agora=System.currentTimeMillis();
    try{
      JSONObject d=new JSONObject();
      d.put("id",id); d.put("data",agora); d.put("atualizadoEm",agora);
      d.put("versaoApp",versaoApp==null?"":versaoApp);
      d.put("tipo",tipo==null?"qr":tipo);
      d.put("texto",Logica.sanitizarDiagnostico(texto));
      d.put("status","aguardando");
      JSONArray todos=diagnosticos(); todos.put(d);
      // mantem os 10 mais recentes
      List<JSONObject> lista=new ArrayList<>();
      for(int k=0;k<todos.length();k++){
        JSONObject x=todos.optJSONObject(k); if(x!=null)lista.add(x); }
      Collections.sort(lista,(a,b)->
        Long.compare(a.optLong("data"),b.optLong("data")));
      while(lista.size()>10)lista.remove(0);
      JSONArray nova=new JSONArray();
      for(JSONObject x:lista)nova.put(x);
      raiz.put("diagnosticos",nova);
    }catch(Exception e){}
    tocar(); return id; }
  /** Fotos de etiqueta da gondola (Su autorizou 17/12/2026): vao
      comprimidas pro backend ISOLADO do Anota Ai pra guardar/
      consultar; nunca ficam na galeria nem em arquivo do celular.
      Teto de 60 mais recentes pra estado nao inchar. */
  public JSONArray fotosEtiqueta(){
    JSONArray f=raiz.optJSONArray("fotosEtiqueta");
    if(f==null){ f=new JSONArray();
      try{raiz.put("fotosEtiqueta",f);}catch(Exception e){} }
    return f; }
  public String guardarFotoEtiqueta(String jpegBase64,String nome,
      String marca,long precoCentavos,int qtd,String tamanho,
      String local){ return guardarFotoEtiqueta(jpegBase64,nome,marca,
      precoCentavos,qtd,tamanho,local,""); }
  /** precosReferencia: os outros valores da etiqueta (atacado/
      clube/varejo) so como referencia; o escolhido e a gondola. */
  public String guardarFotoEtiqueta(String jpegBase64,String nome,
      String marca,long precoCentavos,int qtd,String tamanho,
      String local,String precosReferencia){
    if(jpegBase64==null||jpegBase64.isEmpty())return "";
    String id=UUID.randomUUID().toString();
    long agora=System.currentTimeMillis();
    try{
      JSONObject f=new JSONObject();
      f.put("id",id); f.put("data",agora); f.put("atualizadoEm",agora);
      f.put("jpegBase64",jpegBase64);
      f.put("nome",nome==null?"":nome); f.put("marca",marca==null?"":marca);
      f.put("precoGondolaCentavos",precoCentavos);
      f.put("qtd",Math.max(1,qtd)); f.put("tamanho",tamanho==null?"":tamanho);
      f.put("local",local==null?"":local); f.put("status","guardada");
      if(precosReferencia!=null&&!precosReferencia.isEmpty())
        f.put("precosEtiqueta",precosReferencia);
      JSONArray todas=fotosEtiqueta(); todas.put(f);
      List<JSONObject> lista=new ArrayList<>();
      for(int k=0;k<todas.length();k++){
        JSONObject x=todas.optJSONObject(k); if(x!=null)lista.add(x); }
      Collections.sort(lista,(a,b)->
        Long.compare(a.optLong("data"),b.optLong("data")));
      while(lista.size()>60)lista.remove(0);
      JSONArray nova=new JSONArray();
      for(JSONObject x:lista)nova.put(x);
      raiz.put("fotosEtiqueta",nova);
    }catch(Exception e){ return ""; }
    tocar(); return id; }
  /** Falta compativel com o nome pedido: mesmo tipo+sabor e
      tamanho igual OU um dos lados sem tamanho (Leite automatico
      sem tamanho x Leite 1 L do catalogo duplicava na Semanal,
      print Su 17/12/2026). Tamanhos diferentes conhecidos nunca. */
  static boolean compativelFaltaNome(JSONObject i,String nome,String sabor){
    if(i==null||i.optBoolean("excluido")
        ||"receita".equals(i.optString("origem")))return false;
    String tipoI=Logica.chaveTipoProduto(i.optString("nome"),marcaDoItem(i));
    String tipoN=Logica.chaveTipoProduto(nome,"");
    if(tipoI.isEmpty()||!tipoI.equals(tipoN))return false;
    if(!Logica.semAcento(saborItem(i))
        .equals(Logica.semAcento(sabor==null?"":sabor)))return false;
    String[] ti=tamanhoItem(i), tn=Logica.tamanhoEmbalagem(nome);
    boolean ki=Logica.tamanhoConhecido(ti), kn=Logica.tamanhoConhecido(tn);
    return !ki||!kn||Logica.mesmoTamanho(ti,tn); }
  public JSONObject acharFalta(String nome){
    String sabor=Logica.saborProduto(nome,"");
    JSONArray a=faltas(); JSONObject semSabor=null;
    List<JSONObject> compativeis=new ArrayList<>();
    for(int k=0;k<a.length();k++){JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido")
          ||"receita".equals(i.optString("origem")))continue;
      if(Logica.mesmoProduto(i.optString("nome"),marcaDoItem(i),
          tamanhoItem(i)[3],"",nome,"",
          Logica.tamanhoEmbalagem(nome)[3],"")){
        if(Logica.semAcento(saborItem(i)).equals(Logica.semAcento(sabor)))
          return i;
        if(sabor.isEmpty()&&semSabor==null)semSabor=i; }
      else if(compativelFaltaNome(i,nome,sabor))compativeis.add(i); }
    if(semSabor!=null)return semSabor;
    // sem tamanho pedido x linha com tamanho: adota so se o
    // tamanho for unico (Margarina 500 g + 1 kg: ambiguo, nao chuta)
    Set<String> tamanhos=new HashSet<>();
    for(JSONObject i:compativeis){
      String[] t=tamanhoItem(i);
      if(Logica.tamanhoConhecido(t))tamanhos.add(t[3]); }
    if(tamanhos.size()<=1&&!compativeis.isEmpty())
      return compativeis.get(0);
    return null; }
  /** Falta do tipo com ESTE sabor (automatica do estoque: suco em
      po sem sabor nao adota a falta do suco limao). Linha manual
      com tamanho conta como a falta do tipo: a automatica nao
      cria segunda linha sem tamanho do mesmo item. */
  JSONObject acharFalta(String nome,String sabor){
    JSONArray a=faltas(); List<JSONObject> compativeis=new ArrayList<>();
    for(int k=0;k<a.length();k++){JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido")
          ||"receita".equals(i.optString("origem")))continue;
      if(Logica.mesmoProduto(i.optString("nome"),marcaDoItem(i),
            tamanhoItem(i)[3],"",nome,"",
            Logica.tamanhoEmbalagem(nome)[3],"")
        &&Logica.semAcento(saborItem(i))
            .equals(Logica.semAcento(sabor==null?"":sabor)))return i;
      if(compativelFaltaNome(i,nome,sabor))compativeis.add(i); }
    Set<String> tamanhos=new HashSet<>();
    for(JSONObject i:compativeis){
      String[] t=tamanhoItem(i);
      if(Logica.tamanhoConhecido(t))tamanhos.add(t[3]); }
    return tamanhos.size()<=1&&!compativeis.isEmpty()
      ?compativeis.get(0):null; }
  /** Copia compativel pra excluir junto: mesmo tipo+sabor e
      tamanho igual OU um lado sem tamanho — sem tamanho so entra
      se o tamanho conhecido do tipo for UNICO entre as copias
      ativas (Margarina sem tamanho nao morre junto da de 500 g
      se tambem existe a de 1 kg). EAN igual tambem casa. */
  static boolean compativelExclusao(JSONObject x,JSONObject alvo,
      java.util.Set<String> tamanhosConhecidos){
    if(x==null||alvo==null||!mesmaOrigemFalta(x,alvo))return false;
    if(itemSemanal(x)!=itemSemanal(alvo))return false;
    String eanX=eanValidoItem(x), eanA=eanValidoItem(alvo);
    if(!eanX.isEmpty()&&eanX.equals(eanA))return true;
    String tipoX=Logica.chaveTipoProduto(x.optString("nome",""),marcaDoItem(x));
    String tipoA=Logica.chaveTipoProduto(alvo.optString("nome",""),marcaDoItem(alvo));
    if(tipoX.isEmpty()||!tipoX.equals(tipoA))return false;
    if(!Logica.semAcento(saborItem(x))
        .equals(Logica.semAcento(saborItem(alvo))))return false;
    String[] tx=tamanhoItem(x), ta=tamanhoItem(alvo);
    boolean kx=Logica.tamanhoConhecido(tx), ka=Logica.tamanhoConhecido(ta);
    if(kx&&ka)return Logica.mesmoTamanho(tx,ta);
    if(!kx&&!ka)return true;
    return tamanhosConhecidos==null||tamanhosConhecidos.size()<=1; }
  static java.util.Set<String> tamanhosConhecidosCopias(JSONArray a,
      JSONObject alvo){
    java.util.Set<String> tamanhos=new HashSet<>();
    for(int k=0;k<a.length();k++){ JSONObject x=a.optJSONObject(k);
      if(x==null||x.optBoolean("excluido"))continue;
      String tipoX=Logica.chaveTipoProduto(x.optString("nome",""),marcaDoItem(x));
      String tipoA=Logica.chaveTipoProduto(alvo.optString("nome",""),marcaDoItem(alvo));
      if(!tipoX.equals(tipoA)||!mesmaOrigemFalta(x,alvo)
          ||itemSemanal(x)!=itemSemanal(alvo))continue;
      if(!Logica.semAcento(saborItem(x))
          .equals(Logica.semAcento(saborItem(alvo))))continue;
      String[] t=tamanhoItem(x);
      if(Logica.tamanhoConhecido(t))tamanhos.add(t[3]); }
    return tamanhos; }
  /** Anota falta em casa (sem duplicar: se ja esta, mantem/atualiza
      quantidade). Anotar falta NAO zera o estoque: ela pode estar
      planejando a compra com o armario ainda cheio. Quem zera e o
      "acabou" explicito (registrarAcabou). */
  public JSONObject adicionarFalta(String nome,int qtd){ return adicionarFalta(nome,qtd,""); }
  public JSONObject adicionarFalta(String nome,int qtd,String marca){
    JSONObject est=acharEstoque(nome);
    JSONObject f=acharFalta(nome);
    String saborFalta=Logica.saborProduto(nome,marca);
    // ela pediu de novo: exclusao manual anterior nao segura
    JSONArray todasFaltas=faltas(); long maiorLapideManual=0;
    for(int k=0;k<todasFaltas.length();k++){ JSONObject lap=todasFaltas.optJSONObject(k);
      if(lap!=null&&lap.optBoolean("excluido")&&lap.optBoolean("excluidaManual")
          &&!"receita".equals(lap.optString("origem"))
          &&Logica.mesmoProduto(lap.optString("nome"),marcaDoItem(lap),
              tamanhoItem(lap)[3],"",nome,"",Logica.tamanhoEmbalagem(nome)[3],"")
          &&Logica.semAcento(saborItem(lap)).equals(Logica.semAcento(saborFalta))){
        maiorLapideManual=Math.max(maiorLapideManual,
          lap.optLong("atualizadoEm"));
        try{ lap.put("excluidaManual",false); }catch(Exception e){} } }
    try{ if(f!=null){ if(qtd>f.optInt("qtd",1))f.put("qtd",qtd);
        f.put("automatica",false); // ela pediu: nao sai sozinha ao repor
        if(!Logica.marcaPadrao(marca).isEmpty()
            &&marcaPreferida(f).isEmpty())
          f.put("marcaPreferida",Logica.marcaPadrao(marca));
        f.put("readicionadoEm",System.currentTimeMillis());
        f.put("excluidaManual",false);
        f.put("atualizadoEm",System.currentTimeMillis()); }
      else { f=new JSONObject(); f.put("id",UUID.randomUUID().toString());
        f.put("nome",Logica.tipoProduto(nome,marca));
        if(!saborFalta.isEmpty())f.put("sabor",saborFalta);
        f.put("categoria",est!=null?est.optString("categoria",Logica.categoriaSugerida(nome))
          :Logica.categoriaSugerida(nome)); f.put("qtd",Math.max(1,qtd));
        f.put("marcaPreferida",Logica.marcaPadrao(marca));
        f.put("porPeso",nomePorPeso(nome));
        f.put("automatica",false);
        f.put("data",System.currentTimeMillis()); f.put("excluido",false);
        // pedido novo vence lapide manual mesmo no mesmo milissegundo
        f.put("atualizadoEm",Math.max(System.currentTimeMillis(),
          maiorLapideManual+1));
        f.put("readicionadoEm",f.optLong("atualizadoEm"));
        faltas().put(f); } }catch(Exception e){}
    tocar(); return f; }
  /** Catalogo -> Semanal: adiciona TIPO+TAMANHO (Margarina 500 g
      nao soma na linha de 1 kg; linha sem tamanho adota o tamanho
      escolhido). Marca nao entra. Nao zera o estoque: anotar no
      catalogo nao e dizer que acabou. Quantidade soma. */
  public JSONObject adicionarFaltaTamanho(String nome,int qtd,String tamanho){
    String tam=tamanho==null?"":tamanho.trim();
    String nomeTam=tam.isEmpty()?nome:nome+" "+tam;
    JSONObject f=acharFalta(nomeTam);
    if(f==null&&!tam.isEmpty()){
      JSONObject cand=acharFalta(nome);
      if(cand!=null&&tamanhoItem(cand)[3].isEmpty())f=cand; }
    long maiorLapideManual=0;
    JSONArray todasFaltas=faltas();
    for(int k=0;k<todasFaltas.length();k++){ JSONObject lap=todasFaltas.optJSONObject(k);
      if(lap!=null&&lap.optBoolean("excluido")&&lap.optBoolean("excluidaManual")
          &&!"receita".equals(lap.optString("origem"))
          &&Logica.mesmoProduto(lap.optString("nome"),marcaDoItem(lap),
              tamanhoItem(lap)[3],"",nome,"",
              Logica.tamanhoEmbalagem(tam)[3],"")){
        maiorLapideManual=Math.max(maiorLapideManual,lap.optLong("atualizadoEm"));
        try{ lap.put("excluidaManual",false); }catch(Exception e){} } }
    try{
      if(f!=null){
        f.put("qtd",Math.max(1,f.optInt("qtd",1))+Math.max(1,qtd));
        f.put("automatica",false);
        if(!tam.isEmpty())f.put("tamanhoEmbalagem",tam);
        f.put("readicionadoEm",System.currentTimeMillis());
        f.put("excluidaManual",false);
        f.put("atualizadoEm",System.currentTimeMillis());
      } else {
        JSONObject est=acharEstoque(nome);
        f=new JSONObject(); f.put("id",UUID.randomUUID().toString());
        f.put("nome",Logica.tipoProduto(nome,""));
        f.put("categoria",est!=null
          ?est.optString("categoria",Logica.categoriaSugerida(nome))
          :Logica.categoriaSugerida(nome));
        f.put("qtd",Math.max(1,qtd));
        f.put("marcaPreferida","");
        if(!tam.isEmpty())f.put("tamanhoEmbalagem",tam);
        f.put("porPeso",nomePorPeso(nome));
        f.put("automatica",false);
        f.put("data",System.currentTimeMillis()); f.put("excluido",false);
        f.put("atualizadoEm",Math.max(System.currentTimeMillis(),
          maiorLapideManual+1));
        f.put("readicionadoEm",f.optLong("atualizadoEm"));
        faltas().put(f); }
    }catch(Exception e){}
    tocar(); return f; }
  /** "Acabou o cafe" explicito: zera o estoque E anota a falta.
      Caminho proprio, separado de adicionarFalta (anotar falta
      planejando compra nao pode zerar o armario dela). */
  public JSONObject registrarAcabou(String nome,int qtd,String marca){
    zerarEstoqueAcabou(nome);
    return adicionarFalta(nome,qtd,marca); }
  /** "Acabou" com destino na Mensal (regra do destino, Su
      18/12/2026): zera o armario igual ao registrarAcabou, mas
      quem anota e a lista mensal — sem criar falta na Semanal. */
  public void zerarEstoqueAcabou(String nome){
    JSONObject est=acharEstoque(nome);
    if(est!=null&&temTotalEstoque(est)>0){
      suprimirFaltaAutomatica=true;
      try{ definirEstoque(nome,0,-1); }
      finally{ suprimirFaltaAutomatica=false; } } }
  /** Regra da Su (15+16/12/2026): META e pra lista de mercado
      (completar ate a meta); MINIMO e o alerta de acabando — chegou
      no minimo (ou zerou), vai AUTOMATICO pra Falta em casa, sem
      duplicar; voltou acima do minimo, a falta automatica sai
      sozinha (a que ela pediu fica). Abaixo da meta mas acima do
      minimo NAO alerta (papel toalha: meta 2 rolos, usou 1, ainda
      tem 1 = minimo, ai sim alerta; papel higienico 11/12 nao).
      So vale item com meta>0. Retorna mudancas. */
  static String assinaturaFaltaEstoque(JSONObject i){
    return i==null?"":temTotalEstoque(i)+"|"+pesoTotalEstoque(i)+"|"
      +i.optInt("meta")+"|"+minimoEstoque(i); }
  boolean faltaExcluidaManual(JSONObject itemEstoque){
    String nome=itemEstoque.optString("nome");
    String assinatura=assinaturaFaltaEstoque(itemEstoque);
    JSONArray a=faltas();
    for(int k=0;k<a.length();k++){ JSONObject lap=a.optJSONObject(k);
      if(lap!=null&&lap.optBoolean("excluido")
          &&lap.optBoolean("excluidaManual")
          &&!"receita".equals(lap.optString("origem"))
          &&assinatura.equals(lap.optString("assinaturaEstoque",""))
          &&Logica.mesmoProduto(lap.optString("nome"),marcaDoItem(lap),
              tamanhoItem(lap)[3],"",nome,"",tamanhoItem(itemEstoque)[3],"")
          &&Logica.semAcento(saborItem(lap)).equals(
              Logica.semAcento(saborItem(itemEstoque))))return true; }
    return false; }
  int limparSupressaoFaltaManual(JSONObject itemEstoque){
    int n=0; String nome=itemEstoque.optString("nome");
    JSONArray a=faltas();
    for(int k=0;k<a.length();k++){ JSONObject lap=a.optJSONObject(k);
      if(lap!=null&&lap.optBoolean("excluido")
          &&lap.optBoolean("excluidaManual")
          &&!"receita".equals(lap.optString("origem"))
          &&Logica.mesmoProduto(lap.optString("nome"),marcaDoItem(lap),
              tamanhoItem(lap)[3],"",nome,"",tamanhoItem(itemEstoque)[3],"")
          &&Logica.semAcento(saborItem(lap)).equals(
              Logica.semAcento(saborItem(itemEstoque)))){
        try{ lap.put("excluidaManual",false);
          lap.put("atualizadoEm",System.currentTimeMillis()); }catch(Exception e){}
        n++; } }
    return n; }
  public int sincronizarFaltaAutomatica(JSONObject itemEstoque){
    if(suprimirFaltaAutomatica||itemEstoque==null)return 0;
    String nome=itemEstoque.optString("nome");
    JSONObject f=acharFalta(nome,saborItem(itemEstoque));
    // Comprei = carrinho, nao armario: enquanto o item esta riscado
    // no carrinho, a falta automatica nao renasce (estoque so repoe
    // ao fechar compra/QR ou guardar explicitamente).
    JSONArray itensCart=itens();
    for(int k=0;itensCart!=null&&k<itensCart.length();k++){ JSONObject ic=itensCart.optJSONObject(k);
      if(ic!=null&&!ic.optBoolean("excluido")
          &&"peguei".equals(ic.optString("status"))
          &&Logica.mesmoProduto(ic.optString("nome",""),marcaDoItem(ic),
              tamanhoItem(ic)[3],"",nome,"",tamanhoItem(itemEstoque)[3],"")
          &&Logica.semAcento(saborItem(ic)).equals(
              Logica.semAcento(saborItem(itemEstoque)))){
        if(f!=null&&f.optBoolean("automatica")){
          try{ f.put("excluido",true);
            f.put("atualizadoEm",System.currentTimeMillis()); }catch(Exception e){}
          return 1; }
        return 0; } }
    long agora=System.currentTimeMillis();
    try{
      if(!itemEstoque.optBoolean("excluido")
          &&abaixoMinimo(itemEstoque)
          &&itemEstoque.optInt("meta")>0){
        int comprar=comprarParaMeta(itemEstoque);
        // Excluir manual (video v2.33): ela tirou Cafe/Cenoura da
        // Falta, mas estoque zerado recriava a automatica na hora.
        // Suprime enquanto tem/meta/minimo forem os mesmos; repor
        // acima do minimo limpa a supressao pra proxima queda.
        if(f==null&&faltaExcluidaManual(itemEstoque))return 0;
        if(f==null){ f=new JSONObject();
          f.put("id",UUID.randomUUID().toString());
          f.put("nome",Logica.nomePadrao(nome));
          f.put("categoria",itemEstoque.optString("categoria",
            Logica.categoriaSugerida(nome)));
          f.put("qtd",comprar);
          f.put("porPeso",estoquePorPeso(itemEstoque));
          f.put("marcaPreferida",marcaPreferida(itemEstoque));
          // tamanho do estoque na falta automatica: sem ele ela
          // duplicava a linha manual com tamanho (Leite 1 L)
          if(!itemEstoque.optString("tamanhoEmbalagem","").isEmpty())
            f.put("tamanhoEmbalagem",
              itemEstoque.optString("tamanhoEmbalagem",""));
          f.put("automatica",true); f.put("origem","estoque");
          f.put("data",agora); f.put("excluido",false);
          f.put("atualizadoEm",agora); faltas().put(f); return 1; }
        if(f.optBoolean("automatica")&&(f.optInt("qtd",1)!=comprar
            ||f.optBoolean("porPeso")!=estoquePorPeso(itemEstoque))){
          f.put("qtd",comprar);
          f.put("porPeso",estoquePorPeso(itemEstoque));
          f.put("atualizadoEm",agora); return 1; }
        return 0; }
      int limpas=itemEstoque.optBoolean("excluido")?0
        :limparSupressaoFaltaManual(itemEstoque);
      if(f!=null&&f.optBoolean("automatica")){
        f.put("excluido",true); f.put("atualizadoEm",agora); return 1+limpas; }
      return limpas;
    }catch(Exception e){}
    return 0; }
  /** Retroativo/reconciliacao: todo item zerado com meta entra na
      Falta (cenoura e cafe da Su); automatica de item reposto sai. */
  public int reconciliarFaltasEstoque(){
    int mudados=0; JSONArray a=estoque();
    for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
      if(i==null)continue;
      // retroativo (cenoura): nota ja disse que e por peso -> estoque
      // e falta ganham a marca, sem inventar unidade nem grama
      if(!i.optBoolean("excluido")&&!i.optBoolean("porPeso")
          &&nomePorPeso(i.optString("nome"))){
        try{ i.put("porPeso",true); }catch(Exception e){} mudados++; }
      mudados+=sincronizarFaltaAutomatica(i); }
    JSONArray fs=faltas();
    for(int k=0;k<fs.length();k++){ JSONObject f=fs.optJSONObject(k);
      if(f==null||f.optBoolean("excluido")||!f.optBoolean("automatica"))continue;
      if(acharEstoque(f.optString("nome"))==null){
        try{ f.put("excluido",true);
          f.put("atualizadoEm",System.currentTimeMillis()); }catch(Exception e){}
        mudados++; } }
    if(mudados>0)tocar();
    return mudados; }
  public void resolverFalta(JSONObject f){ try{f.put("excluido",true);
    f.put("atualizadoEm",System.currentTimeMillis());}catch(Exception e){} tocar(); }
  /** Item peguei fora do contexto Semanal (ex.: falado na compra
      livre) que casa com falta ativa da Semanal: vincula a Semanal
      (origem semanal), pra excluir do carrinho/cancelar devolver a
      falta desmarcada em vez de sumir como compra livre (caso
      mostarda, Su 18/12/2026). Sem falta correspondente nao mexe:
      livre de verdade continua sumindo ao excluir. */
  public boolean vincularSemanalDaFalta(JSONObject item){
    if(item==null||itemSemanal(item))return false;
    String sabor=saborItem(item);
    JSONObject falta=acharFalta(item.optString("nome","")
      +(sabor.isEmpty()?"":" "+sabor));
    if(falta==null)return false;
    try{ item.put("origem","semanal"); item.put("classe",TIPO_POR_FORA);
      item.put("infiltrado",false); }catch(Exception e){ return false; }
    return true; }
  /** Excluir manual da Falta/Listas/Carrinho (video v2.33): age na
      copia ATUAL do estado (modal pode segurar objeto velho apos
      sincronizar/redesenhar — toast dizia saiu e item ficava),
      lapida todas as copias ativas do mesmo produto e grava
      excluidaManual+assinatura do estoque pra automatica nao
      renascer nem a fusao ressuscitar copia antiga. */
  public int excluirFaltaManual(JSONObject f){
    if(f==null)return 0;
    long agora=System.currentTimeMillis(); int n=0;
    String nome=f.optString("nome"); String sabor=saborItem(f);
    JSONObject est=acharEstoque(nome);
    String assinatura=assinaturaFaltaEstoque(est);
    JSONArray a=faltas(); boolean achou=false;
    java.util.Set<String> tamanhos=tamanhosConhecidosCopias(a,f);
    for(int k=0;k<a.length();k++){ JSONObject x=a.optJSONObject(k);
      if(x==null||x.optBoolean("excluido"))continue;
      // tipo+sabor/tamanho compativel: copia sem tamanho morre
      // junto da com tamanho (e vice-versa) se o tamanho for unico
      if(!compativelExclusao(x,f,tamanhos))continue;
      try{ x.put("excluido",true); x.put("excluidaManual",true);
        x.put("automatica",false); x.put("assinaturaEstoque",assinatura);
        x.put("excluidoEm",agora); x.remove("readicionadoEm");
        x.put("atualizadoEm",agora); }catch(Exception e){}
      achou=true; n++; }
    if(!achou){
      try{ JSONObject lap=new JSONObject(f.toString());
        if(lap.optString("id","").isEmpty())
          lap.put("id",UUID.randomUUID().toString());
        lap.put("excluido",true); lap.put("excluidaManual",true);
        lap.put("automatica",false); lap.put("assinaturaEstoque",assinatura);
        lap.put("excluidoEm",agora); lap.remove("readicionadoEm");
        lap.put("atualizadoEm",agora); a.put(lap); n=1;
      }catch(Exception e){} }
    tocar(); return n; }
  /** Excluir item da lista mensal na copia atual (modal velho nao
      pode dizer saiu e deixar o item). */
  public int excluirItemLista(JSONObject i){
    if(i==null)return 0; long agora=System.currentTimeMillis(); int n=0;
    String id=i.optString("id","");
    JSONArray a=itens();
    java.util.Set<String> tamanhos=tamanhosConhecidosCopias(a,i);
    for(int k=0;k<a.length();k++){ JSONObject x=a.optJSONObject(k);
      if(x==null||x.optBoolean("excluido"))continue;
      // TODAS as copias do mesmo produto (ids diferentes da fusao
      // ressuscitavam o item excluido), tamanho compativel unico,
      // lapide manual pra fusao/dedupe nao trazer de volta
      if((!id.isEmpty()&&id.equals(x.optString("id","")))
          ||compativelExclusao(x,i,tamanhos)){
        try{ x.put("excluido",true); x.put("excluidaManual",true);
          x.put("flagCarrinho",false); x.put("excluidoEm",agora);
          x.remove("readicionadoEm");
          x.put("atualizadoEm",agora); }
        catch(Exception e){} n++; } }
    if(n==0){ try{ JSONObject lap=new JSONObject(i.toString());
        if(lap.optString("id","").isEmpty())
          lap.put("id",UUID.randomUUID().toString());
        lap.put("excluido",true); lap.put("excluidaManual",true);
        lap.put("flagCarrinho",false); lap.put("excluidoEm",agora);
        lap.remove("readicionadoEm");
        lap.put("atualizadoEm",agora);
        a.put(lap); n=1; }catch(Exception e){} }
    tocar(); return n; }
  /** "Comprei" na Falta (regra corrigida pela Su 17/12/2026):
      NAO poe no armario. So risca/move pro carrinho semanal e soma
      o preco de gondola informado. Estoque so repoe ao fechar a
      compra, arquivar QR ou guardar explicitamente no armario. */
  public String comprarFalta(JSONObject f){
    return comprarFalta(f,Math.max(1,f.optInt("qtd",1)),0,
      f.optLong("precoReferenciaCentavos"),f.optString("unidade","un")); }
  public String comprarFalta(JSONObject f,int unidades,int pesoGramas){
    return comprarFalta(f,unidades,pesoGramas,0,f.optString("unidade","un")); }
  public String comprarFalta(JSONObject f,int unidades,int pesoGramas,
      long precoGondolaCentavos,String unidade){
    String nome=f.optString("nome");
    int qtd=Math.max(1,unidades); int peso=Math.max(0,pesoGramas);
    String marca=marcaPreferida(f);
    String sabor=saborItem(f);
    JSONObject item=null;
    JSONArray a=itens();
    for(int k=0;k<a.length()&&item==null;k++){ JSONObject cand=a.optJSONObject(k);
      if(cand!=null&&!cand.optBoolean("excluido")&&itemSemanal(cand)
          &&Logica.mesmoProduto(cand.optString("nome",""),marcaDoItem(cand),
              tamanhoItem(cand)[3],"",nome,marca,tamanhoItem(f)[3],"")
          &&Logica.semAcento(saborItem(cand)).equals(Logica.semAcento(sabor))
          &&!("peguei".equals(cand.optString("status"))
            &&precoGondolaCentavos>0&&peso==0
            &&Logica.precosPegueiDiferentes(
              precoPeguei(cand),precoGondolaCentavos)))
        item=cand; }
    boolean jaPeguei=item!=null
      &&"peguei".equals(item.optString("status"));
    int qtdAntes=jaPeguei?Math.max(1,item.optInt("qtd",1)):0;
    int pesoAntes=jaPeguei?pesoGramasItem(item):0;
    long totalAntes=jaPeguei&&!item.isNull("totalCentavos")
      ?item.optLong("totalCentavos"):0;
    if(item==null){
      item=novoItem(nome,f.optString("categoria",
        Logica.categoriaSugerida(nome)),qtd,
        referencia(nome,marca),marca);
      try{ item.put("origem","semanal"); item.put("classe",TIPO_POR_FORA);
        item.put("infiltrado",false); }catch(Exception e){}
      adicionar(item); }
    try{
      // Comprei de novo soma na quantidade ja riscada no carrinho
      // (sobrescrever apagava a primeira compra); pendente planeja
      // qtd, entao o Comprei define a quantidade real
      item.put("qtd",qtdAntes+qtd);
      item.put("unidade",Logica.unidadeValida(
        unidade==null||unidade.isEmpty()?f.optString("unidade","un"):unidade));
      if(!marca.isEmpty()){ item.put("marca",marca);
        item.put("marcaPreferida",marca); }
      if(!sabor.isEmpty())item.put("sabor",sabor);
      if(!f.optString("fragrancia","").isEmpty())
        item.put("fragrancia",f.optString("fragrancia",""));
      if(!f.optString("tamanhoEmbalagem","").isEmpty())
        item.put("tamanhoEmbalagem",f.optString("tamanhoEmbalagem",""));
      if(Logica.eanValido(f.optString("codigoBarras","")))
        item.put("codigoBarras",f.optString("codigoBarras",""));
      boolean porPeso=peso>0||f.optBoolean("porPeso")||nomePorPeso(nome);
      item.put("porPeso",porPeso);
      if(peso>0)item.put("pesoGramas",pesoAntes+peso);
      if(precoGondolaCentavos>0){
        if(porPeso&&peso>0){
          // no dialogo por peso o preco informado e o total da
          // gondola DESTA compra: soma no total ja riscado
          long totalNovo=totalAntes+precoGondolaCentavos;
          int pesoTotal=pesoAntes+peso;
          item.put("totalCentavos",totalNovo);
          item.put("precoKgCentavos",Math.round(
            totalNovo*1000.0/Math.max(1,pesoTotal)));
          item.put("precoCentavos",Math.round(
            (double)totalNovo/Math.max(1,qtdAntes+qtd)));
          item.put("precoGondolaCentavos",Math.round(
            (double)totalNovo/Math.max(1,qtdAntes+qtd)));
        } else {
          item.put("precoCentavos",precoGondolaCentavos);
          item.put("precoGondolaCentavos",precoGondolaCentavos);
          item.put("totalCentavos",JSONObject.NULL); } }
      item.put("status","peguei");
      item.put("pegueiEm",System.currentTimeMillis());
      item.put("readicionadoEm",System.currentTimeMillis());
      item.put("excluidaManual",false);
      item.put("guardadoArmario",false);
      item.put("atualizadoEm",System.currentTimeMillis());
      f.put("excluido",true);
      f.put("atualizadoEm",System.currentTimeMillis());
      // Ovos duplicado (print Su): receita + falta normal do mesmo
      // produto — comprou, saem todas as copias da falta, uma
      // linha so riscada no carrinho
      JSONArray copias=faltas();
      for(int k=0;k<copias.length();k++){
        JSONObject copia=copias.optJSONObject(k);
        // copia compativel (um lado sem tamanho) tambem sai:
        // compra arquivada nao ressuscita a linha na lista
        if(copia!=null&&!copia.optBoolean("excluido")
            &&Logica.chaveTipoProduto(copia.optString("nome",""),
                marcaDoItem(copia))
              .equals(Logica.chaveTipoProduto(nome,marca))
            &&Logica.semAcento(saborItem(copia))
              .equals(Logica.semAcento(sabor))
            &&(!Logica.tamanhoConhecido(tamanhoItem(copia))
              ||!Logica.tamanhoConhecido(tamanhoItem(f))
              ||Logica.mesmoTamanho(tamanhoItem(copia),tamanhoItem(f)))){
          copia.put("excluido",true);
          copia.put("atualizadoEm",System.currentTimeMillis()); } }
    }catch(Exception e){}
    tocar();
    long subtotal=subtotalItem(item);
    return "✓ Comprei "+qtd+"× "+nome
      +(peso>0?" ("+Logica.fmtPesoGramas(peso)+")":"")
      +" — foi pro carrinho"
      +(subtotal>0?" · "+Logica.fmt(subtotal)+" (gôndola)"
        :" · falta o preço de gôndola")
      +". Não foi pro armário ainda."; }
  /** Confirmacao explicita dela: guardar este item do carrinho no
      armario agora. Marca pra fechar compra/QR nao somar de novo. */
  public String guardarItemArmario(JSONObject item){
    if(item==null)return "Nada pra guardar no armário.";
    String nome=item.optString("nome","");
    if(item.optBoolean("guardadoArmario"))
      return "🗄 "+nome+" já está guardado no armário.";
    JSONObject antes=acharEstoque(nome);
    int temAntes=antes!=null?temTotalEstoque(antes):0;
    int pesoAntesEst=antes!=null?pesoTotalEstoque(antes):0;
    if(itemPorPeso(item))
      somarEstoquePeso(nome,Math.max(1,item.optInt("qtd",1)),
        pesoGramasItem(item),marcaDoItem(item));
    else somarEstoque(nome,Math.max(1,item.optInt("qtd",1)),
      Math.max(1,item.optInt("qtd",1)),marcaDoItem(item),
      item.optString("tamanhoEmbalagem",""),
      item.optString("codigoBarras",""),saborItem(item),
      item.optString("unidade",""));
    JSONObject depois=acharEstoque(nome);
    boolean guardou=depois!=null
      &&(temTotalEstoque(depois)>temAntes
        ||pesoTotalEstoque(depois)>pesoAntesEst);
    if(!guardou)
      // somarEstoque nao inventa item nem soma tamanho diferente:
      // sem guardar de verdade, nao marca nem confirma (marcar
      // faria fechar compra/QR pular a soma e perder a compra)
      return "⚠️ Não guardei "+nome+" no armário: "
        +(antes==null?"ele ainda não está no seu armário"
          :"o tamanho não bate com o do armário")
        +". Continua no carrinho.";
    try{ item.put("guardadoArmario",true);
      item.put("atualizadoEm",System.currentTimeMillis()); }catch(Exception e){}
    tocar();
    JSONObject est=depois;
    return "🗄 Guardado no armário: "+Math.max(1,item.optInt("qtd",1))
      +"× "+nome+(est!=null?" · "+rotuloEstoque(est):""); }
  /** Joga uma falta na lista do mercado sem duplicar; limpa da falta. Retorna aviso. */
  public String jogarFaltaNaLista(JSONObject f){ String nome=f.optString("nome"); int qtd=f.optInt("qtd",1);
    JSONObject item=acharPorNome(nome); String aviso;
    try{ if(item!=null&&!"peguei".equals(item.optString("status"))){
        item.put("qtd",Logica.qtdAoJogar(item.optInt("qtd",1),qtd));
        if(marcaPreferida(item).isEmpty()&&!marcaPreferida(f).isEmpty())
          item.put("marcaPreferida",marcaPreferida(f));
        item.put("status","pendente"); item.put("totalCentavos",JSONObject.NULL);
        item.put("atualizadoEm",System.currentTimeMillis());
        aviso=nome+" já estava na lista: somei a quantidade"; }
      else { long ref=referencia(nome,marcaPreferida(f));
        JSONObject novo=novoItem(nome,f.optString("categoria",Logica.categoriaSugerida(nome)),qtd,ref,marcaPreferida(f));
        try{novo.put("origem","falta");novo.put("classe",TIPO_POR_FORA);}catch(Exception ex){}
        adicionar(novo);
        aviso=nome+" entrou na lista do mercado"; } }catch(Exception e){ aviso=nome+" entrou na lista do mercado"; }
    resolverFalta(f); tocar(); return aviso; }
  public long limite(){ return raiz.optLong("limiteCentavos",30000); }
  /** Limite separado por contexto (Su 18/12/2026): mensal,
      semanal e livre, cada um com seu valor. O limite antigo
      (limiteCentavos) E o da mensal — migracao sem perder nada e
      estado antigo continua valendo. Semanal/livre comecam sem
      limite (0 = sem limite) ate ela definir; nada inventado. */
  public static String campoLimite(String contexto){
    if("falta".equals(contexto))return "limiteSemanalCentavos";
    if("livre".equals(contexto))return "limiteLivreCentavos";
    return "limiteCentavos"; }
  public static String campoLimiteEm(String contexto){
    if("falta".equals(contexto))return "limiteSemanalAtualizadoEm";
    if("livre".equals(contexto))return "limiteLivreAtualizadoEm";
    return "limiteAtualizadoEm"; }
  public long limite(String contexto){
    if("falta".equals(contexto)||"livre".equals(contexto))
      return Math.max(0,raiz.optLong(campoLimite(contexto),0));
    return limite(); }
  /** Limite com carimbo proprio: fusao/Worker nao sobrescrevem
      limite novo com copia antiga (escalar por carimbo). */
  public void definirLimite(long centavos){ definirLimite("lista",centavos); }
  public void definirLimite(String contexto,long centavos){
    try{ raiz.put(campoLimite(contexto),Math.max(0,centavos));
      raiz.put(campoLimiteEm(contexto),System.currentTimeMillis()); }
    catch(Exception e){}
    tocar(); }
  /** Local da compra atual (campo de primeira classe, sincroniza). "" = nao definido. */
  public String localCompra(){ return raiz.optString("localCompra","").trim(); }
  public void definirLocal(String local){ String nome=local==null?"":local.trim();
    try{ raiz.put("localCompra",nome); raiz.put("localCompraEm",System.currentTimeMillis());
      if(!nome.isEmpty()) registrarLocalUsado(nome); }catch(Exception e){} tocar(); }
  void registrarLocalUsado(String nome){ try{
      JSONArray atuais=raiz.optJSONArray("locaisUsados"); JSONArray nova=new JSONArray(); nova.put(nome);
      if(atuais!=null) for(int k=0;k<atuais.length()&&nova.length()<8;k++){ String x=atuais.optString(k);
        if(!x.isEmpty()&&!Logica.semAcento(x).equals(Logica.semAcento(nome)))nova.put(x); }
      raiz.put("locaisUsados",nova); }catch(Exception e){} }
  /** Sugestoes rapidas: locais usados + locais do historico, recentes primeiro, sem duplicar. */
  public List<String> locaisSugeridos(){ List<String> out=new ArrayList<>(); Set<String> vistos=new HashSet<>();
    JSONArray usados=raiz.optJSONArray("locaisUsados");
    if(usados!=null) for(int k=0;k<usados.length();k++){ String x=usados.optString(k).trim();
      if(!x.isEmpty()&&vistos.add(Logica.semAcento(x)))out.add(x); }
    JSONArray h=historicoVisivel();
    for(int k=h.length()-1;k>=0;k--){ JSONObject r=h.optJSONObject(k); if(r==null)continue;
      String x=localDoRegistro(r); if(!x.isEmpty()&&vistos.add(Logica.semAcento(x)))out.add(x); }
    return out; }
  public static String localDoRegistro(JSONObject r){
    String x=r.optString("local","").trim(); if(x.isEmpty())x=r.optString("mercado","").trim(); return x; }
  /** Nome curto do local p/ chip de filtro: apelido que ela definiu ou,
      sem apelido, o primeiro nome ("Ulisses Alves Domingues E Cia" ->
      "Ulisses") — nunca texto cortado no meio (print da Su). */
  public String apelidoLocal(String local){
    String nome=local==null?"":local.trim(); if(nome.isEmpty())return nome;
    JSONObject ap=raiz.optJSONObject("apelidosLocais");
    if(ap!=null){ String a=ap.optString(Logica.semAcento(nome),"").trim();
      if(!a.isEmpty())return a; }
    return nome.split("\\s+")[0]; }
  /** Define/limpa o apelido de um local ("" volta pro primeiro nome). */
  public void definirApelidoLocal(String local,String apelido){
    String nome=local==null?"":local.trim(); if(nome.isEmpty())return;
    try{ JSONObject ap=raiz.optJSONObject("apelidosLocais");
      if(ap==null){ ap=new JSONObject(); raiz.put("apelidosLocais",ap); }
      String a=apelido==null?"":apelido.trim();
      ap.put(Logica.semAcento(nome),a); }catch(Exception e){}
    tocar(); }
  /** Resumo da compra em linhas proprias rotulo x valor (padrao duas
      colunas): nada de frase comprida espremida quebrando valor orfao
      (card do Assai no print: "33 itens · infiltrados ... limite era
      R$ 300,00" + "Gastou R$ 11,39 a mais..."). Valor "" = linha so
      de rotulo. Comparacao so quando ha referencia: pagou mais =
      seta pra cima; economizou = seta pra baixo com a economia. */
  public static List<String[]> linhasResumoCompra(JSONObject r){
    // ORDEM EXATA da Su: limite, desconto, infiltrados, itens, comparacao.
    // Valor LOGO DEPOIS do rotulo, juntinho a esquerda — nada de valor
    // a direita com vao branco no meio ("nao quero assim, lado a lado,
    // porque vai ficar espaco em branco"). [0]=linha completa, [1]=valor.
    List<String[]> linhas=new ArrayList<>();
    if(r.optLong("limiteCentavos")>0&&(!TIPO_POR_FORA.equals(tipoCompra(r))
        ||"falta".equals(r.optString("contextoCompra"))
        ||"livre".equals(r.optString("contextoCompra")))){
      String v=Logica.fmt(r.optLong("limiteCentavos"));
      linhas.add(new String[]{"🎯 Limite era — "+v,v}); }
    if(r.optLong("descontoCentavos")>0){
      String v="−"+Logica.fmt(r.optLong("descontoCentavos"));
      linhas.add(new String[]{"🏷️ Desconto — "+v,v});
      long semDono=descontoSemDonoCentavos(r);
      if(semDono>0){ String vs="−"+Logica.fmt(semDono);
        linhas.add(new String[]{
          "🏷️ Desconto sem item identificado — "+vs,vs}); } }
    if(r.optLong("infiltradosCentavos")>0){
      String v=Logica.fmt(r.optLong("infiltradosCentavos"));
      linhas.add(new String[]{"🧺 Infiltrados — "+v,v}); }
    int n=r.optJSONArray("itens")==null?0:r.optJSONArray("itens").length();
    linhas.add(new String[]{"📦 "+n+(n==1?" item":" itens"),""});
    // Comparativo da Su: preco PAGO (com desconto) contra preco pago na
    // compra anterior do mesmo item+marca. A linha antiga ("a mais que
    // pelos precos anteriores", baseada no ditado/gondola) saiu: registro
    // sem comparativoPagoCentavos nao mostra comparacao nenhuma.
    if(r.optLong("alertaGondolaCentavos")>0){
      String v=Logica.fmt(r.optLong("alertaGondolaCentavos"));
      linhas.add(new String[]{
        "⚠️ Pagou "+v+" a mais que a gôndola",v}); }
    if(r.has("comparativoPagoCentavos")&&r.optInt("comparativoItens")>0){
      long dif=r.optLong("comparativoPagoCentavos");
      if(dif>0){ String v=Logica.fmt(dif);
        linhas.add(new String[]{"📈 Pagou "+v+" a mais que na compra anterior",v}); }
      else if(dif<0){ String v=Logica.fmt(-dif);
        linhas.add(new String[]{"▼ Pagou "+v+" a menos que na compra anterior",v}); }
      else linhas.add(new String[]{"Pagou igual à compra anterior",""}); }
    return linhas; }
  /** Total por local no mes (mes 0-11) ou em tudo (mes<0): local -> {totalCentavos, compras}. */
  public Map<String,long[]> totalPorLocal(int ano,int mes){
    Map<String,long[]> mapa=new LinkedHashMap<>(); JSONArray h=historicoVisivel(); Calendar cal=Calendar.getInstance();
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k); if(r==null)continue;
      if(mes>=0){ cal.setTimeInMillis(r.optLong("data"));
        if(cal.get(Calendar.YEAR)!=ano||cal.get(Calendar.MONTH)!=mes)continue; }
      String local=localDoRegistro(r); if(local.isEmpty())local="Sem local";
      long[] v=mapa.get(local); if(v==null){ v=new long[2]; mapa.put(local,v); }
      v[0]+=r.optLong("totalCentavos"); v[1]++; }
    List<Map.Entry<String,long[]>> lista=new ArrayList<>(mapa.entrySet());
    Collections.sort(lista,(a,b)->Long.compare(b.getValue()[0],a.getValue()[0]));
    Map<String,long[]> ordenado=new LinkedHashMap<>();
    for(Map.Entry<String,long[]> e:lista)ordenado.put(e.getKey(),e.getValue());
    return ordenado; }
  /** Busca por codigo de barras PRIMEIRO nas compras/notas dela:
      mesmo codigo = mesmo produto. Sem achar, devolve null e quem
      chama pergunta pra base publica (Worker /produto). */
  public JSONObject produtoPorCodigo(String codigo){
    String ean=Logica.soDigitos(codigo);
    if(ean.isEmpty())return null;
    JSONArray compras=historico();
    for(int k=compras.length()-1;k>=0;k--){
      JSONObject compra=compras.optJSONObject(k); if(compra==null)continue;
      JSONArray itens=compra.optJSONArray("itens"); if(itens==null)continue;
      for(int j=0;j<itens.length();j++){
        JSONObject it=itens.optJSONObject(j); if(it==null)continue;
        if(ean.equals(Logica.soDigitos(it.optString("codigoBarras","")))
            ||ean.equals(Logica.soDigitos(it.optString("codigoNota","")))){
          JSONObject achado=new JSONObject();
          try{ achado.put("encontrado",true);
            achado.put("nome",nomeExibicao(it));
            achado.put("marca",marcaExibicao(it));
            achado.put("tamanho",rotuloTamanhoItem(it));
            achado.put("sabor",saborItem(it));
            achado.put("fragrancia",fragranciaItem(it));
            achado.put("ean",ean);
            achado.put("fonte","suas compras");
          }catch(Exception e){}
          return achado; } } }
    for(String lista:new String[]{"itens","faltas","estoque"}){
      JSONArray arr=raiz.optJSONArray(lista); if(arr==null)continue;
      for(int k=0;k<arr.length();k++){
        JSONObject it=arr.optJSONObject(k); if(it==null)continue;
        String marcaVar="", saborVar="", fragVar="", tamVar="";
        boolean casaEan=false;
        if("estoque".equals(lista)){
          JSONArray vs=it.optJSONArray("variantes");
          if(vs!=null)for(int j=0;j<vs.length()&&!casaEan;j++){
            JSONObject v=vs.optJSONObject(j);
            if(v!=null&&!v.optBoolean("excluido")&&ean.equals(
                Logica.soDigitos(v.optString("codigoBarras","")))){
              casaEan=true; marcaVar=v.optString("marca","");
              saborVar=v.optString("sabor","");
              fragVar=v.optString("fragrancia","");
              if(fragVar.isEmpty()&&Logica.ehPerfumado(
                  it.optString("nome",""),marcaVar))fragVar=saborVar;
              tamVar=v.optString("tamanhoEmbalagem",""); } } }
        if(!casaEan)casaEan=ean.equals(
          Logica.soDigitos(it.optString("codigoBarras","")));
        if(casaEan){
          JSONObject achado=new JSONObject();
          try{ achado.put("encontrado",true);
            achado.put("nome",nomeExibicao(it));
            achado.put("marca",marcaVar.isEmpty()
              ?marcaExibicao(it):Logica.marcaPadrao(marcaVar));
            achado.put("tamanho",tamVar.isEmpty()
              ?rotuloTamanhoItem(it):tamVar);
            achado.put("sabor",saborVar.isEmpty()?saborItem(it):saborVar);
            achado.put("fragrancia",fragVar.isEmpty()
              ?fragranciaItem(it):fragVar);
            achado.put("ean",ean);
            achado.put("fonte","suas listas");
          }catch(Exception e){}
          return achado; } } }
    return null; }
  public void tocar(){ try{raiz.put("atualizadoEm",System.currentTimeMillis());}catch(Exception e){} }
  /** Marca preferida (modelo) e marca da compra atual, separadas:
      pendente mostra a preferida; peguei/historico guardam a que ela comprou. */
  public static String marcaPreferida(JSONObject i){
    return i==null?"":Logica.marcaPadrao(i.optString("marcaPreferida","")); }
  public static String marcaDoItem(JSONObject i){
    if(i==null)return "";
    String m=Logica.marcaPadrao(i.optString("marca",""));
    return m.isEmpty()?marcaPreferida(i):m; }
  /** Nome limpo de exibicao: item arquivado antes das regras de nota
      (ex.: "Bisc marilan mantei") aparece "Biscoito de manteiga", nunca cru. */
  public static String nomeExibicao(JSONObject i){
    if(i==null)return "";
    String bruto=i.optString("descricaoNota","");
    if(bruto.isEmpty())bruto=i.optString("nome","");
    String[] im=Logica.itemMarcaDaNota(bruto);
    String nome=Logica.nomeCanonico(i.optString("nome",""));
    // regra de nota reconheceu: nome limpo dela vence o cru arquivado
    if(!Logica.semAcento(im[0]).equals(Logica.semAcento(nome))
        &&(marcaDoItem(i).isEmpty()||!im[1].isEmpty()))
      nome=Logica.nomeCanonico(im[0]);
    String sabor=i.optString("sabor","");
    if(sabor.isEmpty())sabor=i.optString("fragrancia","");
    if(sabor.isEmpty())sabor=Logica.saborProduto(bruto,marcaDoItem(i));
    // historico limpo e consistente: Tang/Mid e suco EM PO, com
    // sabor quando conhecido (nunca "Suco Tang" ao lado de
    // "Suco em po guarana" na mesma compra). So exibicao: dado e
    // valor travados do QR nao mudam.
    String marcaSuco=Logica.semAcento(marcaExibicao(i));
    if(Logica.semAcento(nome).equals("suco")
        &&(marcaSuco.equals("tang")||marcaSuco.equals("mid")))
      nome="Suco em pó";
    if(!sabor.isEmpty()&&!Logica.semAcento(nome).contains(Logica.semAcento(sabor)))
      nome=nome+" "+sabor;
    return nome; }
  public static String marcaExibicao(JSONObject i){
    if(i==null)return "";
    String bruto=i.optString("descricaoNota","");
    if(bruto.isEmpty())bruto=i.optString("nome","");
    String[] im=Logica.itemMarcaDaNota(bruto);
    String m=marcaDoItem(i);
    // marca guardada que ja esta no nome limpo (Tang em "Suco Tang
    // guarana", Sazon em "Tempero Sazon nordeste") nao e a marca de
    // exibicao: vale a da regra da nota (Tang / Ajinomoto)
    if(!m.isEmpty()&&!im[1].isEmpty()
        &&Logica.semAcento(im[0]).contains(Logica.semAcento(m)))
      return im[1];
    if(!m.isEmpty())return m;
    return im[1]; }
  public static String rotuloItem(JSONObject i){
    return Logica.nomeComMarca(nomeExibicao(i),marcaExibicao(i)); }
  /** Tamanho da embalagem do item (Su: 500 ml nao compara com 1,2 L):
      campo gravado (correcao dela/QR) > descricao da nota > nome.
      Item por peso (balanca) nao tem tamanho de embalagem. */
  public static String[] tamanhoItem(JSONObject i){
    if(i==null||itemPorPeso(i))return new String[]{"","","",""};
    String[] t=Logica.tamanhoEmbalagem(i.optString("tamanhoEmbalagem",""));
    if(Logica.tamanhoConhecido(t))return t;
    t=Logica.tamanhoEmbalagem(i.optString("descricaoNota",""));
    if(Logica.tamanhoConhecido(t))return t;
    return Logica.tamanhoEmbalagem(i.optString("nome","")); }
  public static String rotuloTamanhoItem(JSONObject i){
    String[] t=tamanhoItem(i);
    return Logica.tamanhoConhecido(t)&&!"emb".equals(t[0])?t[2]:""; }
  // ---------- identidade do produto (regra da Su 17/12/2026) ----
  // Mesmo produto = mesmo EAN valido OU mesmo tipo+tamanho
  // (Logica.mesmoProduto). Marca e variante, nao separa item.
  /** Sabor do item: campo sabor, ou o sabor no nome do suco em po. */
  public static String saborItem(JSONObject i){
    if(i==null)return "";
    String sabor=Logica.saborValido(i.optString("sabor",""));
    if(!sabor.isEmpty())return sabor;
    String frag=Logica.saborValido(i.optString("fragrancia",""));
    if(!frag.isEmpty())return frag;
    return Logica.saborProduto(i.optString("nome",""),marcaDoItem(i)); }
  /** Fragrancia da variante (perfumado): campo fragrancia, ou o
      discriminador guardado em sabor, ou a do nome. "" fora disso. */
  public static String fragranciaItem(JSONObject i){
    if(i==null)return "";
    String frag=Logica.saborValido(i.optString("fragrancia",""));
    if(!frag.isEmpty())return frag;
    if(Logica.ehPerfumado(i.optString("nome",""),marcaDoItem(i))){
      String sabor=Logica.saborValido(i.optString("sabor",""));
      if(!sabor.isEmpty())return sabor;
      return Logica.fragranciaProduto(i.optString("nome",""),
        marcaDoItem(i)); }
    return ""; }
  static String eanValidoItem(JSONObject i){
    String ean=i==null?"":Logica.soDigitos(i.optString("codigoBarras",""));
    return Logica.eanValido(ean)?ean:""; }
  /** Todos os EAN validos do item do estoque (item + variantes). */
  static java.util.Set<String> eansEstoque(JSONObject i){
    java.util.Set<String> out=new java.util.HashSet<>();
    String ean=eanValidoItem(i); if(!ean.isEmpty())out.add(ean);
    JSONArray vs=i==null?null:i.optJSONArray("variantes");
    if(vs!=null)for(int k=0;k<vs.length();k++){
      JSONObject v=vs.optJSONObject(k);
      if(v!=null&&!v.optBoolean("excluido")){
        String ev=eanValidoItem(v); if(!ev.isEmpty())out.add(ev); } }
    return out; }
  /** Tamanho efetivo do item do estoque: campo do item, ou o unico
      tamanho das variantes (oleo sem tamanho no item, variante
      Soya 900 ml = item de 900 ml). Variantes de tamanhos
      diferentes = sem tamanho efetivo (nao inventa). */
  static String tamanhoEfetivoEstoque(JSONObject i){
    if(i==null)return "";
    String[] t=Logica.tamanhoEmbalagem(i.optString("tamanhoEmbalagem",""));
    if(Logica.tamanhoConhecido(t))return t[3];
    t=Logica.tamanhoEmbalagem(i.optString("nome",""));
    if(Logica.tamanhoConhecido(t))return t[3];
    String unico=""; boolean semTamanho=false;
    JSONArray vs=i.optJSONArray("variantes");
    if(vs!=null)for(int k=0;k<vs.length();k++){
      JSONObject v=vs.optJSONObject(k);
      if(v==null||v.optBoolean("excluido"))continue;
      String[] tv=Logica.tamanhoEmbalagem(
        v.optString("tamanhoEmbalagem",""));
      if(!Logica.tamanhoConhecido(tv)){ semTamanho=true; continue; }
      if(unico.isEmpty())unico=tv[3];
      else if(!Logica.mesmoTamanhoChave(unico,tv[3]))return ""; }
    // variante com tamanho + variante sem (suco guarana 18 g da
    // nota, outros sabores sem): recipiente sem tamanho efetivo,
    // senao sabor solto nao junta no recipiente
    return semTamanho?"":unico; }
  /** Dois itens do ESTOQUE sao o mesmo produto? EAN igual em
      qualquer variante, ou mesmo tipo+tamanho estrito (um com
      tamanho e outro sem NAO junta). */
  static boolean mesmoProdutoEstoque(JSONObject a,JSONObject b){
    if(a==null||b==null)return false;
    java.util.Set<String> ea=eansEstoque(a);
    for(String e:eansEstoque(b))if(ea.contains(e))return true;
    if(Logica.mesmoProduto(a.optString("nome",""),marcaPreferida(a),
      tamanhoEfetivoEstoque(a),"",b.optString("nome",""),
      marcaPreferida(b),tamanhoEfetivoEstoque(b),""))return true;
    // recipiente por sabor (suco em po 14 + suco em po 6 no print):
    // mesmo tipo, tamanho compativel (um lado sem tamanho) e
    // variantes com sabor dos dois lados = mesmo recipiente.
    // Junta sem dobrar: variante marca+sabor vale a copia mais nova.
    String tipoA=Logica.semAcento(Logica.tipoProduto(
      a.optString("nome",""),marcaPreferida(a)));
    String tipoB=Logica.semAcento(Logica.tipoProduto(
      b.optString("nome",""),marcaPreferida(b)));
    if(!tipoA.equals(tipoB)||tipoA.isEmpty())return false;
    String tamA=tamanhoEfetivoEstoque(a),tamB=tamanhoEfetivoEstoque(b);
    if(!tamA.isEmpty()&&!tamB.isEmpty()
        &&!Logica.mesmoTamanhoChave(tamA,tamB))return false;
    return temVarianteComSabor(a)&&temVarianteComSabor(b); }
  static boolean temVarianteComSabor(JSONObject i){
    if(!saborItem(i).isEmpty())return true;
    JSONArray vs=i==null?null:i.optJSONArray("variantes");
    if(vs!=null)for(int k=0;k<vs.length();k++){
      JSONObject v=vs.optJSONObject(k);
      if(v!=null&&!v.optBoolean("excluido")
          &&!v.optString("sabor","").isEmpty())return true; }
    return false; }
  /** Dois itens de LISTA/FALTA sao o mesmo produto? Mesmo
      tipo+tamanho+EAN e mesmo sabor (suco limao e linha separada
      do suco uva; marca preferida nao separa). */
  /** Lista da receita e separada da Falta semanal (Su 17/12/2026):
      mesmo ingrediente em receita e fora dela sao linhas distintas;
      receitas diferentes tambem nao misturam. */
  static boolean mesmaOrigemFalta(JSONObject a,JSONObject b){
    boolean ra=a!=null&&"receita".equals(a.optString("origem"));
    boolean rb=b!=null&&"receita".equals(b.optString("origem"));
    if(ra!=rb)return false;
    return !ra||Logica.semAcento(a.optString("receitaNome",""))
      .equals(Logica.semAcento(b.optString("receitaNome",""))); }
  /** Chave da falta pra dedupe: origem (receita separada) + tipo
      + sabor. Tamanho entra na comparacao, nao na chave: linha
      sem tamanho junta na com tamanho se ele for unico. */
  static String chaveFalta(JSONObject f){
    boolean receita="receita".equals(f.optString("origem"));
    return (receita?"receita|"+Logica.semAcento(
        f.optString("receitaNome","")):"semanal")+"|"
      +Logica.chaveTipoProduto(f.optString("nome",""),marcaDoItem(f))
      +"|"+Logica.semAcento(saborItem(f)); }
  static boolean mesmoProdutoLista(JSONObject a,JSONObject b){
    if(a==null||b==null)return false;
    if(!mesmaOrigemFalta(a,b))return false;
    if(!Logica.semAcento(saborItem(a)).equals(Logica.semAcento(saborItem(b))))
      return false;
    return Logica.mesmoProduto(a.optString("nome",""),marcaDoItem(a),
      tamanhoItem(a)[3],eanValidoItem(a),b.optString("nome",""),
      marcaDoItem(b),tamanhoItem(b)[3],eanValidoItem(b)); }
  /** Lapide que MANDA na copia ativa do mesmo produto, mesmo se a
      copia ganhou carimbo novo so por organizacao/sincronizacao
      (Su 18/12/2026, v2.44: item apagado voltou). Exclusao manual
      so perde pra readicao explicita posterior (readicionadoEm);
      lapide de compra arquivada so perde pra peguei novo posterior
      (pegueiEm). Copia antiga sem esses carimbos nao ressuscita. */
  /** Preco de gondola efetivo da linha peguei. */
  public static long precoPeguei(JSONObject i){
    if(i==null)return 0;
    long g=i.optLong("precoGondolaCentavos");
    return g>0?g:i.optLong("precoCentavos"); }
  /** Linhas peguei do mesmo item com precos diferentes sao
      linhas separadas: nao fundem, e a lapide de uma nao mata
      a outra (excluir uma linha nao apaga a de outro preco). */
  public static boolean precosPegueiDiferentes(JSONObject a,JSONObject b){
    return a!=null&&b!=null
      &&"peguei".equals(a.optString("status"))
      &&"peguei".equals(b.optString("status"))
      &&!a.optBoolean("porPeso")&&!b.optBoolean("porPeso")
      &&Logica.precosPegueiDiferentes(precoPeguei(a),precoPeguei(b)); }
  static boolean lapideManda(JSONObject lap,JSONObject i){
    if(lap==null||i==null||!lap.optBoolean("excluido")
        ||i.optBoolean("excluido")||!mesmoProdutoLista(lap,i))return false;
    if(precosPegueiDiferentes(lap,i))return false;
    if(lap.optBoolean("excluidaManual"))
      return i.optLong("readicionadoEm")<=lap.optLong("atualizadoEm");
    if(lap.optBoolean("excluidoPorCompra")
        &&"peguei".equals(i.optString("status")))
      return i.optLong("pegueiEm")<=Math.max(
        lap.optLong("arquivadoCompraEm"),lap.optLong("atualizadoEm"));
    return false; }
  static JSONObject escolherVersaoLista(JSONObject a,JSONObject b){
    if(a==null)return b; if(b==null)return a;
    if(lapideManda(a,b))return a;
    if(lapideManda(b,a))return b;
    if(a.optLong("atualizadoEm")!=b.optLong("atualizadoEm"))
      return a.optLong("atualizadoEm")>b.optLong("atualizadoEm")?a:b;
    return a.optBoolean("excluido")&&!b.optBoolean("excluido")?a:b; }
  /** Nome do tipo resolvido pelo armario dela: "Oleo" com estoque
      "Oleo de soja" unico vira Oleo de soja; "Macarrao" vira
      Macarrao parafuso. Sem estoque que resolva, o tipo generico. */
  String nomeDoTipo(String nome,String marca){
    JSONObject est=acharEstoque(nome);
    if(est!=null)return est.optString("nome","");
    return Logica.tipoProduto(nome,marca); }
  /** Peso do item em gramas, calculando da nota quando so ha total e
      preco/kg (mini salgados: total 11,81, kg 64,90 -> 182 g). */
  public static int pesoGramasItem(JSONObject i){
    if(i==null)return 0;
    int g=i.optInt("pesoGramas"); if(g>0)return g;
    long precoKg=i.optLong("precoKgCentavos")>0?i.optLong("precoKgCentavos")
      :i.optLong("precoCentavos");
    long total=i.isNull("totalCentavos")?0:i.optLong("totalCentavos");
    if(precoKg>0&&total>0&&total!=precoKg*Math.max(1,i.optInt("qtd",1))
        &&(i.optBoolean("porPeso")
          ||Logica.semAcento(i.optString("nome")+" "+i.optString("descricaoNota"))
            .matches(".*\\bkg\\b.*")
          ||"KG".equalsIgnoreCase(i.optString("unidade"))))
      return (int)Math.round(total*1000.0/precoKg);
    return 0; }
  public static boolean itemPorPeso(JSONObject i){
    return i!=null&&(i.optBoolean("porPeso")||pesoGramasItem(i)>0); }
  /** Descricao do item no historico, SEM o valor final: a tela poe o
      valor numa coluna propria a direita, inquebravel (print da Su:
      "= R$" numa linha e "11,98" largado na outra).
      Flag por item SO em compra mista (cobranca da Su: "se ta ali Extra,
      pra que uma cesta em cada nome?"). */
  public static String descricaoItemHistorico(JSONObject it,boolean compraMista){
    StringBuilder sb=new StringBuilder("• ");
    if(itemPorPeso(it)){
      long precoKg=it.optLong("precoKgCentavos")>0?it.optLong("precoKgCentavos")
        :it.optLong("precoCentavos");
      sb.append(rotuloItem(it)).append(" — ")
        .append(Logica.fmtPesoKg(pesoGramasItem(it)));
      if(precoKg>0)sb.append(" · ").append(Logica.fmt(precoKg)).append("/kg");

    } else {
      int qtd=Math.max(1,it.optInt("qtd",1));
      long preco=precoDoItemHistorico(it);
      sb.append(qtd).append("× ").append(rotuloItem(it));
      if(preco>0)sb.append(" — ").append(Logica.fmt(preco)).append(" cada");
    }
    if(compraMista)sb.append("  ·  ").append(flagClasse(it));
    if(it.optBoolean("infiltrado"))sb.append("  ·  infiltrado");
    return sb.toString(); }
  /** Valor final do item, sozinho pra coluna da direita. */
  public static String valorItemHistorico(JSONObject it){
    return Logica.fmt(subtotalItem(it)); }
  /** Linha completa em texto (formato aprovado pela Su no chat), com
      espacos inquebraveis no "= R$ 11,98": o valor nunca fica orfao
      na linha de baixo, em nenhuma lista. */
  public static String linhaItemHistorico(JSONObject it,boolean compraMista){
    String linha=descricaoItemHistorico(it,compraMista)
      +" =\u00A0"+valorItemHistorico(it).replace(' ','\u00A0');
    String desconto=linhaDescontoItem(it);
    return desconto.isEmpty()?linha:linha+"\n    "+desconto; }
  /** Desconto do item: SO o discriminado na nota ("Desconto no item 2 -
      2,00", cupom da Su). Regra da Su: nunca ratear — desconto que a nota
      nao discrimina nao entra no preco de nenhum item. totalCentavos e o
      preco CHEIO; o que ela pagou e total - desconto discriminado. */
  public static long descontoItem(JSONObject it){
    return it==null?0:it.optLong("descontoCentavos"); }
  /** Parte do desconto total da compra que a nota nao discriminou em
      nenhum item: fica sem dono, so no card da compra. */
  public static long descontoSemDonoCentavos(JSONObject r){
    if(r==null)return 0;
    long discriminado=0; JSONArray its=r.optJSONArray("itens");
    if(its!=null)for(int k=0;k<its.length();k++){
      JSONObject it=its.optJSONObject(k);
      if(it!=null)discriminado+=it.optLong("descontoCentavos"); }
    return Math.max(0,r.optLong("descontoCentavos")-discriminado); }
  public static long pagoItemCentavos(JSONObject it){
    return Math.max(0,subtotalItem(it)-descontoItem(it)); }
  /** Desconto colocado NA MAO pela Su (17/12/2026: foto do cupom ruim,
      campo manual e o caminho principal). Total da nota + desconto
      opcional por item. Nunca rateia: so total informado fica sem dono;
      soma dos itens nao passa do total. QR arquivado: so completa o
      desconto discriminado, itens/valores/total da nota nao mudam.
      Retorna "" ok, "⚠️ ..." aplicado com divergencia, "ERRO: ..." nao
      aplicou nada. */
  public static String aplicarDescontoManual(JSONObject compra,
      long descontoTotalCentavos,long[] descontosItens,boolean qrArquivado,
      boolean totalLiquidoNota){
    if(compra==null||compra.optBoolean("excluido"))
      return "ERRO: compra não encontrada";
    if(descontoTotalCentavos<0)return "ERRO: desconto não pode ser negativo";
    JSONArray its=compra.optJSONArray("itens");
    long somaItens=0,somaSubtotal=0;
    if(its!=null)for(int k=0;k<its.length();k++){
      JSONObject it=its.optJSONObject(k); if(it==null)continue;
      long d=descontosItens!=null&&k<descontosItens.length
        ?descontosItens[k]:0;
      if(d<0)return "ERRO: desconto de item não pode ser negativo";
      if(d>subtotalItem(it))
        return "ERRO: desconto maior que o valor de "+rotuloItem(it)
          +(rotuloTamanhoItem(it).isEmpty()?"":" · "+rotuloTamanhoItem(it));
      somaItens+=d; somaSubtotal+=subtotalItem(it); }
    long totalDesc=descontoTotalCentavos>0?descontoTotalCentavos:somaItens;
    if(somaItens>totalDesc)
      return "ERRO: descontos dos itens somam "+Logica.fmt(somaItens)
        +", mais que o desconto da nota "+Logica.fmt(totalDesc);
    // desconto nao passa o total bruto dos itens (reconstruir o
    // subtotal a partir do liquido aceitava desconto maior que a
    // compra inteira)
    // desconto maior que os itens listados E maior que o subtotal
    // da nota: nota parcial (itens nao somam o subtotal) completa
    // normal; desconto alem da compra inteira recusa
    if(somaSubtotal>0&&totalDesc>somaSubtotal
        &&totalDesc>compra.optLong("subtotalCentavos"))
      return "ERRO: desconto "+Logica.fmt(totalDesc)
        +" maior que o total da compra "+Logica.fmt(somaSubtotal);
    long subtotal=compra.optLong("subtotalCentavos")>0
      ?compra.optLong("subtotalCentavos"):somaSubtotal;
    long totalAtual=compra.optLong("totalCentavos");
    long liquido; String aviso="";
    if(qrArquivado){
      // completar nota: total liquido travado. Se a nota ja traz
      // subtotal>total, o desconto total e exatamente essa diferenca.
      long implicito=subtotal>totalAtual&&totalAtual>0
        ?subtotal-totalAtual:0;
      if(implicito>0&&totalDesc!=implicito)
        return "ERRO: não bate com a nota — subtotal "
          +Logica.fmt(subtotal)+" − total "+Logica.fmt(totalAtual)
          +" = desconto "+Logica.fmt(implicito);
      if(implicito==0&&totalDesc>0)subtotal=totalAtual+totalDesc;
      liquido=totalAtual;
    } else if(totalAtual>0&&subtotal<=totalAtual&&totalDesc>0
        &&compra.optLong("descontoCentavos")<=0&&totalLiquidoNota){
      // desconto nao foi lido: total guardado e o liquido da nota,
      // subtotal bruto se reconstroi sem mudar o que ela pagou
      subtotal=totalAtual+totalDesc; liquido=totalAtual;
    } else {
      liquido=subtotal-totalDesc;
      if(totalLiquidoNota&&totalAtual>0&&liquido!=totalAtual)
        aviso="⚠️ Líquido recalculado "+Logica.fmt(liquido)
          +" não bate com o total da nota "+Logica.fmt(totalAtual)
          +" — confere o desconto digitado.";
    }
    if(liquido<0)return "ERRO: desconto maior que o subtotal da nota";
    try{
      if(its!=null)for(int k=0;k<its.length();k++){
        JSONObject it=its.optJSONObject(k); if(it==null)continue;
        it.put("descontoCentavos",descontosItens!=null
          &&k<descontosItens.length?descontosItens[k]:0); }
      compra.put("subtotalCentavos",subtotal);
      compra.put("descontoCentavos",totalDesc);
      compra.put("descontoDiscriminadoCentavos",somaItens);
      compra.put("descontoSemDonoCentavos",totalDesc-somaItens);
      compra.put("totalCentavos",liquido);
      compra.put("atualizadoEm",System.currentTimeMillis());
    }catch(Exception e){ return "ERRO: não consegui guardar o desconto"; }
    return aviso; }
  /** Preco que ela realmente pagou por unidade (ou por kg): e esse que
      alimenta oscilacao, menor preco e comparativo entre marcas. */
  public static long precoPagoUnit(JSONObject it){
    if(descontoItem(it)<=0)return precoDoItemHistorico(it);
    long pago=pagoItemCentavos(it);
    if(itemPorPeso(it)){ int peso=pesoGramasItem(it);
      return peso>0?Math.round(pago*1000.0/peso):precoDoItemHistorico(it); }
    return Math.round((double)pago/Math.max(1,it.optInt("qtd",1))); }
  /** Linha propria embaixo do item, igual ao cupom (pedido da Su):
      "🏷️ Desconto no item − R$ 2,00 · pagou R$ 2,49 cada", com respiro,
      sem espremer na linha do nome/preco. "" quando nao houve desconto. */
  public static String linhaDescontoItem(JSONObject it){
    long desconto=descontoItem(it); if(desconto<=0)return "";
    StringBuilder sb=new StringBuilder("🏷️ Desconto no item − ")
      .append(Logica.fmt(desconto));
    if(itemPorPeso(it))
      sb.append(" · pagou ").append(Logica.fmt(pagoItemCentavos(it)))
        .append(" (").append(Logica.fmt(precoPagoUnit(it))).append("/kg)");
    else if(Math.max(1,it.optInt("qtd",1))>1)
      sb.append(" · pagou ").append(Logica.fmt(precoPagoUnit(it))).append(" cada");
    else sb.append(" · pagou ").append(Logica.fmt(pagoItemCentavos(it)));
    return sb.toString(); }
  /** Migracao: desconto por item nas compras ja arquivadas. Na compra-base
      de 13/12 os dois descontos que o cupom mostra (foto da Su) entram
      discriminados e o preco volta a ser o CHEIO (macarrao 2,99, molho
      1,59 — o guardado era ja o pago). Decisao da Su (15/12/2026):
      "Desfaz o rateio, deixa so o que a nota diz" — o rateio estimado que
      a v1.16 distribuiu e apagado de todos os itens; o restante dos
      -R$ 11,98 volta a ser desconto total sem dono, sem mexer no preco de
      nenhum item. Referencias sao regravadas pelo preco que vale agora
      (pago onde ha desconto discriminado; cheio nos demais). */
  public int garantirDescontos(){
    int mudados=0; JSONArray h=historicoVisivel();
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k);
      if(r==null)continue;
      JSONArray its=r.optJSONArray("itens");
      if("compra-base-2026-12-13".equals(r.optString("id"))&&its!=null)
        for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
          if(it==null||it.optLong("descontoCentavos")>0)continue;
          String nome=Logica.semAcento(it.optString("nome"));
          try{
            if(nome.equals("macarrao")&&it.optLong("precoCentavos")==249){
              it.put("precoCentavos",299); it.put("totalCentavos",1196);
              it.put("descontoCentavos",200); mudados++; }
            else if(nome.equals("molho de tomate")
                &&it.optLong("precoCentavos")==145){
              it.put("precoCentavos",159); it.put("totalCentavos",1590);
              it.put("descontoCentavos",140); mudados++; }
          }catch(Exception e){} }
      if(its!=null)for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
        if(it!=null&&it.has("descontoRateadoCentavos")){
          if(it.optLong("descontoRateadoCentavos")>0)mudados++;
          it.remove("descontoRateadoCentavos"); } } }
    JSONArray lista=itens();
    for(int j=0;j<lista.length();j++){ JSONObject it=lista.optJSONObject(j);
      if(it!=null&&it.has("descontoRateadoCentavos")){
        if(it.optLong("descontoRateadoCentavos")>0)mudados++;
        it.remove("descontoRateadoCentavos"); } }
    if(mudados>0){
      // referencias pelo preco vigente: sem o rateio, item sem desconto
      // discriminado volta a referenciar o preco cheio
      List<JSONObject> ordem=new ArrayList<>();
      for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k);
        if(r!=null)ordem.add(r); }
      Collections.sort(ordem,(a,b)->Long.compare(
        a.optLong("data"),b.optLong("data")));
      for(JSONObject r:ordem){ JSONArray its=r.optJSONArray("itens");
        if(its==null)continue;
        for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
          if(it!=null&&!itemPorPeso(it)&&precoPagoUnit(it)>0)
            gravarReferencia(it.optString("nome"),marcaDoItem(it),
              precoPagoUnit(it),tamanhoItem(it)[3]); } }
      tocar(); }
    return mudados; }
  /** Migracao tamanho da embalagem (Su 16/12/2026): grava no item o
      tamanho que a descricao da nota ja dizia (500ml, 300g, 1,4kg...)
      e regrava as referencias por item+marca+tamanho, pra referencia
      de um tamanho nunca comparar com outro. Idempotente; nao inventa
      tamanho onde a nota nao diz. */
  public int garantirTamanhos(){
    int mudados=0; JSONArray h=historicoVisivel();
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k);
      if(r==null)continue;
      JSONArray its=r.optJSONArray("itens"); if(its==null)continue;
      for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
        if(it==null||!it.optString("tamanhoEmbalagem","").isEmpty())continue;
        String[] t=tamanhoItem(it);
        if(!Logica.tamanhoConhecido(t))continue;
        try{ it.put("tamanhoEmbalagem",t[2]); mudados++; }
        catch(Exception e){} } }
    if(mudados>0){
      List<JSONObject> ordem=new ArrayList<>();
      for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k);
        if(r!=null)ordem.add(r); }
      Collections.sort(ordem,(a,b)->Long.compare(
        a.optLong("data"),b.optLong("data")));
      for(JSONObject r:ordem){ JSONArray its=r.optJSONArray("itens");
        if(its==null)continue;
        for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
          if(it!=null&&!itemPorPeso(it)&&precoPagoUnit(it)>0)
            gravarReferencia(nomeExibicao(it),marcaExibicao(it),
              precoPagoUnit(it),tamanhoItem(it)[3]); } }
      tocar(); }
    return mudados; }

  // EAN do cupom impresso de novembro/2026 (foto da Su), por codigoNota.
  // So digito verificador valido. Espelha EAN_NOVEMBRO da CLI.
  static final String[][] EAN_NOTAS={
    {"1152205","7896292333000"},{"3423","7891107101621"},
    {"1166616","7898669840104"},{"79854","7896894900013"},
    {"1147765","7896089011227"},{"1277131","7891141039454"},
    {"56688","7896569405003"},{"1796","7896051130116"},
    {"6632","7891203010056"},{"1276011","7896003740264"},
    {"1277196","7896098902257"},{"1142809","7896098902226"},
    {"1142343","7896098902219"},{"1178653","7896098904794"},
    {"674","7891022639001"},{"1364903","7891150198807"},
    {"1203651","7908782500004"},{"1274805","7500435259552"},
    {"59693","7894904271511"},{"1172427","7908324403053"},
    {"1029900","7891150037397"},{"5260","7891010560737"},
    {"1026079","7896355755596"},{"34633","7896524726150"},
    {"1217842","7896024210111"},{"82613","7896584300079"}};
  static String eanDaNota(String codigoNota){
    for(String[] par:EAN_NOTAS)if(par[0].equals(codigoNota))return par[1];
    return ""; }
  /** Su 16/12/2026: usar os codigos das notas de novembro/dezembro pra
      pegar nome/marca/tamanho certinhos. Preenche SO vazio: regra da
      descricao, mesmo codigoNota herda marca/tamanho/EAN, EAN do cupom;
      estoque/lista/falta ganham do historico. Nao inventa, nao mexe em
      valor/quantidade/total de compra travada por QR. Espelha a CLI. */
  public int garantirMarcasNotas(){
    int mudados=0; JSONArray h=historicoVisivel();
    java.util.Map<String,String[]> porCodigo=new java.util.HashMap<>();
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k);
      if(r==null||r.optJSONArray("itens")==null)continue;
      JSONArray its=r.optJSONArray("itens");
      for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
        if(it==null)continue;
        String desc=it.optString("descricaoNota","");
        if(desc.isEmpty())desc=it.optString("nome","");
        String[] nm=Logica.itemMarcaDaNota(desc);
        try{
          if(!nm[1].isEmpty()&&marcaDoItem(it).isEmpty()){
            it.put("marca",nm[1]); it.put("marcaPreferida",nm[1]); mudados++; }
          if(!nm[0].isEmpty()
              &&!Logica.semAcento(it.optString("nome",""))
                .equals(Logica.semAcento(nm[0]))
              &&(Logica.semAcento(it.optString("nome",""))
                .equals(Logica.semAcento(it.optString("descricaoNota","")))
                ||Logica.semAcento(it.optString("descricaoNota",""))
                  .startsWith(Logica.semAcento(it.optString("nome","")))
                ||Logica.semAcento(it.optString("nome",""))
                  .startsWith(Logica.semAcento(
                    it.optString("descricaoNota",""))))){
            it.put("nome",nm[0]); mudados++; }
          String cod=it.optString("codigoNota","");
          if(!cod.isEmpty()&&it.optString("codigoBarras","").isEmpty()
              &&!eanDaNota(cod).isEmpty()){
            it.put("codigoBarras",eanDaNota(cod)); mudados++; }
          if(!cod.isEmpty()){
            String[] fonte=porCodigo.get(cod);
            if(fonte==null){ fonte=new String[]{"","",""}; porCodigo.put(cod,fonte); }
            if(fonte[0].isEmpty())fonte[0]=marcaDoItem(it);
            if(fonte[1].isEmpty())fonte[1]=it.optString("tamanhoEmbalagem","");
            if(fonte[2].isEmpty())fonte[2]=it.optString("codigoBarras",""); }
        }catch(Exception e){} } }
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k);
      if(r==null||r.optJSONArray("itens")==null)continue;
      JSONArray its=r.optJSONArray("itens");
      for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
        if(it==null)continue;
        String[] fonte=porCodigo.get(it.optString("codigoNota",""));
        if(fonte==null)continue;
        try{
          if(!fonte[0].isEmpty()&&marcaDoItem(it).isEmpty()){
            it.put("marca",fonte[0]); it.put("marcaPreferida",fonte[0]); mudados++; }
          if(!fonte[1].isEmpty()&&it.optString("tamanhoEmbalagem","").isEmpty()){
            it.put("tamanhoEmbalagem",fonte[1]); mudados++; }
          if(!fonte[2].isEmpty()&&it.optString("codigoBarras","").isEmpty()){
            it.put("codigoBarras",fonte[2]); mudados++; }
        }catch(Exception e){} } }
    java.util.Map<String,String[]> porNome=new java.util.HashMap<>();
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k);
      if(r==null||r.optJSONArray("itens")==null)continue;
      JSONArray its=r.optJSONArray("itens");
      for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
        if(it==null)continue;
        String saborFonte=saborItem(it);
        if(saborFonte.isEmpty())
          saborFonte=Logica.saborProduto(nomeExibicao(it),marcaExibicao(it));
        String chave=Logica.semAcento(
            nomeDoTipo(nomeExibicao(it),marcaExibicao(it)))+"|"
          +Logica.semAcento(marcaExibicao(it))+"|"
          +Logica.semAcento(saborFonte);
        String[] fonte=porNome.get(chave);
        if(fonte==null){ fonte=new String[]{"","","",""}; porNome.put(chave,fonte); }
        if(!it.optString("tamanhoEmbalagem","").isEmpty())
          fonte[0]=it.optString("tamanhoEmbalagem","");
        if(!it.optString("codigoBarras","").isEmpty())
          fonte[1]=it.optString("codigoBarras","");
        if(!it.optString("codigoNota","").isEmpty())
          fonte[2]=it.optString("codigoNota","");
        if(!marcaExibicao(it).isEmpty())fonte[3]=marcaExibicao(it); } }
    for(JSONArray arr:new JSONArray[]{itens(),faltas(),estoque()}){
      for(int k=0;k<arr.length();k++){ JSONObject i=arr.optJSONObject(k);
        if(i==null||i.optBoolean("excluido"))continue;
        String marcaI=marcaPreferida(i);
        if(marcaI.isEmpty())marcaI=marcaDoItem(i);
        String tipoI=Logica.semAcento(nomeDoTipo(i.optString("nome",""),marcaI));
        String saborI=Logica.semAcento(saborItem(i));
        String[] fonte=porNome.get(tipoI+"|"+Logica.semAcento(marcaI)
          +"|"+saborI);
        if(fonte==null)fonte=porNome.get(tipoI+"||"+saborI);
        if(fonte==null)continue;
        try{
          if(!fonte[3].isEmpty()&&marcaI.isEmpty()){
            i.put("marcaPreferida",fonte[3]); mudados++; }
          if(!fonte[0].isEmpty()&&i.optString("tamanhoEmbalagem","").isEmpty()){
            i.put("tamanhoEmbalagem",fonte[0]); mudados++; }
          if(!fonte[1].isEmpty()&&i.optString("codigoBarras","").isEmpty()){
            i.put("codigoBarras",fonte[1]); mudados++; }
          if(!fonte[2].isEmpty()&&i.optString("codigoNota","").isEmpty()){
            i.put("codigoNota",fonte[2]); mudados++; }
        }catch(Exception e){} } }
    if(mudados>0)tocar();
    return mudados; }
  /** Papeis em rolos (Su 16/12/2026): compra pacote fechado
      (higienico 12/16, toalha 2 rolos, 1 pacote/mes), no armario
      conta em ROLOS. tem/meta/minimo em rolos, baixa de 1 rolo,
      comprar em pacotes. Espelha a CLI. */
  public static boolean ehPapelHigienico(String nome){
    return "papel higienico".equals(Logica.semAcento(nome==null?"":nome)); }
  public static boolean ehPapelToalha(String nome){
    return "papel toalha".equals(Logica.semAcento(nome==null?"":nome)); }
  public static int rolosPorPacote(JSONObject i){
    if(i==null)return 0;
    if(i.optInt("unidadesPorPacote")>0)return i.optInt("unidadesPorPacote");
    String[] t=tamanhoItem(i);
    try{ int n=Integer.parseInt(t[1]);
      if(("un".equals(t[0])||"rolo".equals(t[0]))
          &&(n>=4||ehPapelToalha(i.optString("nome",""))))return n;
    }catch(Exception e){}
    return 0; }
  public static boolean estoqueEmRolos(JSONObject i){
    return i!=null&&"rolos".equals(i.optString("unidadeEstoque","")); }
  /** Minimo padrao (alerta): ~1/4 da meta, editavel no modal.
      Meta 1 -> 0 (alerta so no zero); meta 2 -> 1 (papel toalha);
      meta 12 -> 3; meta 15 -> 4. */
  public static int minimoPadrao(int meta){
    if(meta<=1)return 0;
    return Math.max(1,(meta+3)/4); }
  public static int minimoEstoque(JSONObject i){
    if(i==null)return 0;
    if(i.has("minimo"))return Math.max(0,i.optInt("minimo"));
    return minimoPadrao(i.optInt("meta")); }
  /** Ordem da edicao de meta/minimo: edicao explicita carimbada
      (metaAtualizadoEm) vence copia legada sem carimbo (organizar/
      canonizar carimba atualizadoEm e fazia duplicado velho
      parecer edicao nova); entre carimbadas, a mais nova;
      legadas, a de atualizadoEm maior; empate, meta/minimo
      maior (nao encolhe). */
  static int compararEdicaoMeta(JSONObject a,JSONObject b){
    long ca=a.optLong("metaAtualizadoEm"),cb=b.optLong("metaAtualizadoEm");
    if((ca>0)!=(cb>0))return ca>0?1:-1;
    long ta=ca>0?ca:a.optLong("atualizadoEm");
    long tb=cb>0?cb:b.optLong("atualizadoEm");
    if(ta!=tb)return ta>tb?1:-1;
    if(a.optInt("meta")!=b.optInt("meta"))
      return a.optInt("meta")>b.optInt("meta")?1:-1;
    if(a.optInt("minimo")!=b.optInt("minimo"))
      return a.optInt("minimo")>b.optInt("minimo")?1:-1;
    return 0; }
  /** Meta/minimo do grupo do mesmo tipo. Pelo grupo inteiro:
      recipiente do tipo (sem sabor) manda, vale a edicao
      explicita MAIS NOVA dele (baixar a meta vence copia antiga
      maior); sabor/lapide de sabor com o MESMO id do recipiente
      nunca apaga o recipiente (17/12/2026: Suco em po meta6/15
      virava 9/6 somando meta3 dos sabores, porque canonizar
      carimbava o duplicado de sabor como mais novo e o colapso
      por id descartava o recipiente). Lapide nao conta meta
      havendo ativo. So sabores separados = soma dos sabores
      distintos; duplicado do mesmo sabor nao dobra. Retorna
      {meta, minimo (-1=ausente), virouRecipiente 0/1,
      metaAtualizadoEm (0=ausente), metaDerivada 0/1}. */
  static long[] metaMinimoGrupo(List<JSONObject> membros){
    List<JSONObject> base=new ArrayList<>();
    for(JSONObject i:membros)if(!i.optBoolean("excluido"))base.add(i);
    if(base.isEmpty())base.addAll(membros);
    List<JSONObject> tipos=new ArrayList<>();
    Map<String,List<JSONObject>> sabores=new LinkedHashMap<>();
    for(JSONObject i:base){
      String sabor=saborItem(i);
      if(sabor.isEmpty())tipos.add(i);
      else sabores.computeIfAbsent(Logica.semAcento(sabor),
        k->new ArrayList<>()).add(i); }
    boolean recipiente=!tipos.isEmpty()||sabores.size()>1;
    // meta derivada da soma de sabores nao e edicao do recipiente
    List<JSONObject> candidatos=new ArrayList<>();
    for(JSONObject i:tipos)
      if(!i.optBoolean("metaDerivada")
          &&(i.optInt("meta")>0
            ||(i.has("meta")&&i.optLong("metaAtualizadoEm")>0)))
        candidatos.add(i);
    if(!candidatos.isEmpty()){
      candidatos.sort((a,b)->compararEdicaoMeta(b,a));
      JSONObject vencedor=candidatos.get(0);
      int minimo=vencedor.has("minimo")?vencedor.optInt("minimo"):-1;
      if(minimo<0)for(JSONObject i:candidatos)
        if(i.has("minimo")){ minimo=i.optInt("minimo"); break; }
      return new long[]{vencedor.optInt("meta"),minimo,1,
        vencedor.optLong("metaAtualizadoEm"),0}; }
    if(!sabores.isEmpty()){
      int meta=0,minimo=0;
      for(List<JSONObject> grupoSabor:sabores.values()){
        JSONObject vencedor=null;
        for(JSONObject i:grupoSabor)
          if(vencedor==null||compararEdicaoMeta(i,vencedor)>0)
            vencedor=i;
        int metaSabor=vencedor.optInt("meta");
        meta+=metaSabor;
        minimo+=vencedor.has("minimo")?vencedor.optInt("minimo")
          :minimoPadrao(metaSabor);
      }
      // soma de sabores = meta derivada, sem carimbo de edicao
      return new long[]{meta,minimo,recipiente?1:0,0,1}; }
    JSONObject derivada=null;
    for(JSONObject i:tipos)
      if(i.optBoolean("metaDerivada")&&i.optInt("meta")>0
          &&(derivada==null||compararEdicaoMeta(i,derivada)>0))
        derivada=i;
    if(derivada!=null)
      return new long[]{derivada.optInt("meta"),
        derivada.has("minimo")?derivada.optInt("minimo"):-1,
        recipiente?1:0,0,1};
    JSONObject vencedor=null;
    for(JSONObject i:tipos)
      if(i.has("minimo")&&(vencedor==null
          ||compararEdicaoMeta(i,vencedor)>0))vencedor=i;
    if(vencedor!=null)
      return new long[]{0,vencedor.optInt("minimo"),
        recipiente?1:0,vencedor.optLong("metaAtualizadoEm"),0};
    return new long[]{0,-1,recipiente?1:0,0,0}; }
  static void aplicarMetaMinimo(JSONObject alvo,List<JSONObject> membros)
      throws Exception{
    long[] mm=metaMinimoGrupo(membros);
    alvo.put("meta",(int)mm[0]);
    if(mm[1]<0)alvo.remove("minimo");
    else alvo.put("minimo",(int)mm[1]);
    if(mm[3]>0)alvo.put("metaAtualizadoEm",mm[3]);
    else alvo.remove("metaAtualizadoEm");
    if(mm[4]==1)alvo.put("metaDerivada",true);
    else alvo.remove("metaDerivada");
    if(mm[2]==1){
      // recipiente nao guarda sabor: nome de sabor (Suco limao)
      // vira o tipo, senao a proxima fusao par a par classifica
      // o recipiente como sabor e soma a meta dele de novo
      if(!saborItem(alvo).isEmpty()){
        String tipo=Logica.tipoProduto(alvo.optString("nome",""),
          marcaDoItem(alvo));
        if(!tipo.isEmpty())alvo.put("nome",tipo); }
      alvo.remove("sabor"); } }
  /** Chegou no minimo = acabando (alerta/Falta). */
  public static boolean abaixoMinimo(JSONObject i){
    if(i==null||i.optInt("meta")<=0)return false;
    // item por peso sem unidades mas com gramas em casa nao acabou
    if(temTotalEstoque(i)==0&&pesoTotalEstoque(i)>0)return false;
    return temTotalEstoque(i)<=minimoEstoque(i); }
  /** Quanto comprar pra COMPLETAR a meta (lista de mercado);
      em rolos, pacotes fechados. */
  public static int comprarParaMeta(JSONObject i){
    int faltam=precisaComprar(i);
    if(faltam<=0)return 0;
    if(estoqueEmRolos(i)){ int p=rolosPorPacote(i); if(p<=0)p=12;
      return Math.max(1,(faltam+p-1)/p); }
    return faltam; }
  public JSONObject definirMinimoEstoque(String nome,int minimo){
    JSONObject i=garantirItemEstoque(nome);
    try{ long agora=System.currentTimeMillis();
      i.put("minimo",Math.max(0,minimo));
      i.put("atualizadoEm",agora);
      i.put("metaAtualizadoEm",agora);
      i.remove("metaDerivada"); }catch(Exception e){}
    sincronizarFaltaAutomatica(i); tocar(); return i; }
  public int garantirPapelRolos(){
    int mudados=0; JSONArray a=estoque();
    for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido"))continue;
      boolean hig=ehPapelHigienico(i.optString("nome",""));
      boolean toa=ehPapelToalha(i.optString("nome",""));
      if((hig||toa)&&!estoqueEmRolos(i)){
        int pacote=rolosPorPacote(i); if(pacote<=0)pacote=hig?12:2;
        try{ i.put("unidadeEstoque","rolos");
          i.put("unidadesPorPacote",pacote);
          if(hig){ // tem/meta estavam em pacotes: viram rolos
            JSONArray vs=variantesEstoque(i);
            for(int j=0;j<vs.length();j++){ JSONObject v=vs.optJSONObject(j);
              if(v!=null&&!v.optBoolean("excluido")
                  &&v.optInt("tem")>0&&v.optInt("tem")<=4){
                v.put("tem",v.optInt("tem")*pacote);
                v.put("atualizadoEm",System.currentTimeMillis()); } }
            if(i.optInt("meta")>0&&i.optInt("meta")<=4)
              i.put("meta",i.optInt("meta")*pacote);
            if(i.optInt("meta")<=0)i.put("meta",pacote);
          } else { // toalha: tem ja e rolo (2); meta 1 pacote = 2 rolos
            if(i.optInt("meta")<=1)i.put("meta",pacote);
            if(!i.has("minimo"))i.put("minimo",1);
          }
          sincronizarTemEstoque(i);
          i.put("atualizadoEm",System.currentTimeMillis());
        }catch(Exception e){}
        mudados++; }
      // minimo gravado em todo item com meta (padrao editavel)
      if(i.optInt("meta")>0&&!i.has("minimo")){
        try{ i.put("minimo",minimoPadrao(i.optInt("meta")));
          i.put("atualizadoEm",System.currentTimeMillis());
        }catch(Exception e){}
        mudados++; }
      if(i.has("minimo")&&i.optInt("meta")>0
          &&i.optInt("minimo")>i.optInt("meta")){
        try{ i.put("minimo",i.optInt("meta"));
          i.put("atualizadoEm",System.currentTimeMillis());
        }catch(Exception e){}
        mudados++; } }
    // auditoria/organizacao NAO moram aqui: rodam uma vez na
    // abertura/fusao (carimbo organizacaoVersao), nao a cada
    // redesenho/voz — era o travamento da v2.4 na tela inicial.
    if(mudados>0)tocar();
    return mudados; }
  /** Auditoria 16/12/2026 (Su: "revisa os seus erros, o que voce
      tirou, o que ta faltando"): (1) suco em po colapsado pela
      sincronizacao antiga restaura os sabores das lapides UMA vez
      (flag, nao ressuscita depois que ela usar); (2) EAN/tamanho
      que ja existe na lista/historico chega no estoque (macarrao);
      (3) tamanho da lista = compra mais recente (amaciante da
      lista estava 500 ml de novembro, dezembro e 1,2 L);
      (4) nomes da lista mensal = nome do estoque (Oleo -> Oleo de
      soja, Atum ganha a marca, Sazon nordeste -> Tempero Sazon). */
  /** Tamanho compativel p/ herdar EAN: vazio de um lado ok;
      "500" x "500 ml" ok; 500 ml x 1,2 L nao (outro produto). */
  static boolean tamanhoCompativel(String a,String b){
    String x=Logica.semAcento(a==null?"":a).replaceAll("[^0-9]","");
    String y=Logica.semAcento(b==null?"":b).replaceAll("[^0-9]","");
    return x.isEmpty()||y.isEmpty()||x.equals(y); }

  /** Reorganizacao pela regra do mesmo produto (Su 17/12/2026):
      nome vira o TIPO (marca/sabor/tamanho nos campos deles),
      duplicado do mesmo tipo+tamanho (ou mesmo EAN) junta sem
      dobrar — estoque por variante marca+sabor (vale o maior),
      lista/falta por tipo+sabor+tamanho (qtd maior). Um com
      tamanho e outro sem NAO junta. Meta/minimo sao do tipo.
      Nao inventa quantidade. */
  public int garantirOrganizacao(){
    int mudados=0; long agora=System.currentTimeMillis();
    try{
      // categoria errada gravada corrige na organizacao (Biscoito
      // de manteiga em Frios, Su 18/12/2026): corredor conhecido
      // pela regra vence o gravado; Outros nao apaga escolha dela
      for(JSONArray arr:new JSONArray[]{itens(),faltas(),estoque()}){
        if(arr==null)continue;
        for(int k=0;k<arr.length();k++){ JSONObject i=arr.optJSONObject(k);
          if(i==null)continue;
          String sugerida=Logica.categoriaSugerida(i.optString("nome",""));
          if(!"Outros".equals(sugerida)
              &&!sugerida.equals(i.optString("categoria",""))){
            i.put("categoria",sugerida); mudados++; } } }
      // mesmo id duplicado ativo+lapide (acucar 17/12/2026): nao e
      // exclusao nova, e copia da fusao; fica um registro so, o de
      // maior quantidade/ativo/mais novo, variantes sem dobrar.
      JSONArray estDupId=estoque();
      for(int k=estDupId.length()-1;k>=0;k--){
        JSONObject a=estDupId.optJSONObject(k); if(a==null)continue;
        String id=a.optString("id",""); if(id.isEmpty())continue;
        for(int j=k-1;j>=0;j--){
          JSONObject b=estDupId.optJSONObject(j);
          if(b==null||!id.equals(b.optString("id","")))continue;
          boolean lapideNova=(a.optBoolean("excluido")
              &&a.optLong("atualizadoEm")>b.optLong("atualizadoEm"))
            ||(b.optBoolean("excluido")
              &&b.optLong("atualizadoEm")>a.optLong("atualizadoEm"));
          if(lapideNova)continue;
          if(a.optBoolean("excluido")==b.optBoolean("excluido"))continue;
          JSONObject fica, sai;
          int temA=temTotalEstoque(a), temB=temTotalEstoque(b);
          if(temA!=temB){ fica=temA>temB?a:b; sai=fica==a?b:a; }
          else if(a.optBoolean("excluido")!=b.optBoolean("excluido")){
            fica=a.optBoolean("excluido")?b:a; sai=fica==a?b:a; }
          else { fica=a.optLong("atualizadoEm")>=b.optLong("atualizadoEm")?a:b;
            sai=fica==a?b:a; }
          JSONArray vsFica=variantesEstoque(fica);
          JSONArray vsSai=variantesEstoque(sai);
          for(int q=0;q<vsSai.length();q++){ JSONObject v=vsSai.optJSONObject(q);
            if(v==null||v.optBoolean("excluido"))continue;
            JSONObject dest=acharVarianteEstoque(fica,
              v.optString("marca",""),v.optString("sabor",""));
            if(dest==null)vsFica.put(new JSONObject(v.toString()));
            else if(v.optInt("tem")>dest.optInt("tem")){
              dest.put("tem",v.optInt("tem")); dest.remove("lapideZerada"); } }
          fica.put("excluido",fica.optBoolean("excluido")
            &&temTotalEstoque(fica)==0);
          sincronizarTemEstoque(fica);
          fica.put("atualizadoEm",Math.max(fica.optLong("atualizadoEm"),
            sai.optLong("atualizadoEm")));
          estDupId.remove(sai==a?k:j); mudados++; break; } }
      // lapide nao guarda quantidade (ressurreicao inflava o
      // tempero 2 -> 12); lapide de sabor do suco em po e a excecao
      // (a restauracao de sabores le a quantidade dela)
      JSONArray estLap=estoque();
      for(int k=0;k<estLap.length();k++){ JSONObject i=estLap.optJSONObject(k);
        if(i==null||!i.optBoolean("excluido"))continue;
        if(!saborItem(i).isEmpty()
            &&Logica.semAcento(i.optString("nome",""))
              .matches(".*(suco|refresco|tang|mid).*"))continue;
        JSONArray vsLap=variantesEstoque(i);
        for(int j=0;j<vsLap.length();j++){ JSONObject v=vsLap.optJSONObject(j);
          if(v!=null&&v.optInt("tem")!=0){ v.put("tem",0);
            v.put("atualizadoEm",agora); mudados++; } }
        if(i.optInt("tem")!=0){ i.put("tem",0); mudados++; } }
      // compra livre so existe peguei: pendente de origem livre e
      // vazamento do excluir do carrinho (Su 18/12/2026, maionese
      // voltou pra lista vazia) — lapide, sem criar lista/estoque
      JSONArray itensLivre=raiz.optJSONArray("itens");
      if(itensLivre!=null)for(int k=0;k<itensLivre.length();k++){
        JSONObject i=itensLivre.optJSONObject(k);
        if(i!=null&&!i.optBoolean("excluido")
            &&"livre".equals(i.optString("origem",""))
            &&!"peguei".equals(i.optString("status",""))){
          i.put("excluido",true); i.put("excluidaManual",true);
          i.put("flagCarrinho",false); i.put("excluidoEm",agora);
          i.remove("readicionadoEm"); i.put("atualizadoEm",agora);
          mudados++; } }
      // nome -> tipo; sabor e marca que estavam no nome vao pros
      // campos deles; tamanho no nome vai pro campo tamanho
      for(String chave:new String[]{"itens","faltas","estoque"}){
        JSONArray arr=raiz.optJSONArray(chave); if(arr==null)continue;
        for(int k=0;k<arr.length();k++){ JSONObject i=arr.optJSONObject(k);
          if(i==null||i.optBoolean("excluido"))continue;
          String nome=i.optString("nome","");
          String marca=marcaDoItem(i);
          String tipo=Logica.tipoProduto(nome,marca);
          if(tipo.isEmpty())continue;
          boolean mudou=false;
          if(!Logica.semAcento(tipo).equals(Logica.semAcento(nome))){
            i.put("nome",tipo); mudou=true; }
          if(!i.optString("sabor","").isEmpty()
              &&Logica.saborValido(i.optString("sabor","")).isEmpty()){
            i.remove("sabor"); mudou=true; }
          if(!i.optString("fragrancia","").isEmpty()
              &&Logica.saborValido(i.optString("fragrancia","")).isEmpty()){
            i.remove("fragrancia"); mudou=true; }
          String sabor=Logica.saborProduto(nome,marca);
          if(!sabor.isEmpty()&&i.optString("sabor","").isEmpty()){
            i.put("sabor",sabor); mudou=true; }
          if(marcaPreferida(i).isEmpty()){
            String marcaNome=Logica.marcaNoNome(nome);
            if(!marcaNome.isEmpty()){
              i.put("marcaPreferida",marcaNome); mudou=true; } }
          String[] tamNome=Logica.tamanhoEmbalagem(nome);
          if(Logica.tamanhoConhecido(tamNome)
              &&i.optString("tamanhoEmbalagem","").isEmpty()
              &&!estoqueEmRolos(i)){
            i.put("tamanhoEmbalagem",tamNome[2]); mudou=true; }
          // canonizar nome/sabor/marca/tamanho NAO e edicao dela:
          // carimbar agora fazia copia antiga vencer lapide manual
          // e o item apagado voltava (Su 18/12/2026)
          if(mudou)mudados++; } }
      JSONArray est=estoque();
      for(int k=0;k<est.length();k++){ JSONObject i=est.optJSONObject(k);
        if(i==null||i.optBoolean("excluido"))continue;
        String n=Logica.semAcento(i.optString("nome",""));
        if(n.equals("cafe")&&i.optInt("meta")<=0){
          i.put("meta",1); i.put("minimo",0);
          i.put("atualizadoEm",agora); mudados++; }
        if(n.equals("sabonete")&&i.optInt("meta")<6){
          i.put("meta",6); i.put("minimo",Math.max(1,i.optInt("minimo")));
          i.put("atualizadoEm",agora); mudados++; }
        if(n.equals("papel toalha")&&i.optInt("minimo")<1){
          i.put("minimo",1); i.put("atualizadoEm",agora); mudados++; }
        if(n.equals("molho de tomate")
            &&i.optInt("minimo")<minimoPadrao(i.optInt("meta"))){
          i.put("minimo",minimoPadrao(i.optInt("meta")));
          i.put("atualizadoEm",agora); mudados++; }
        JSONArray vs=variantesEstoque(i); boolean temAlgum=false;
        for(int j=0;j<vs.length();j++){ JSONObject v=vs.optJSONObject(j);
          if(v!=null&&!v.optBoolean("excluido")&&v.optInt("tem")>0)temAlgum=true; }
        // variante zerada nao polui; com sabor ou EAN fica (sabor
        // usado continua na lista, EAN da marca nova nao some)
        if(temAlgum)for(int j=0;j<vs.length();j++){ JSONObject v=vs.optJSONObject(j);
          if(v!=null&&!v.optBoolean("excluido")&&v.optInt("tem")<=0
              &&v.optString("sabor","").isEmpty()
              &&v.optString("codigoBarras","").isEmpty()){
            v.put("excluido",true); v.put("atualizadoEm",agora); mudados++; } }
        sincronizarTemEstoque(i); }
      // lapide mais nova nao ressuscita copia ativa antiga do
      // mesmo tipo (lapide de sabor so mata o mesmo sabor; lapide
      // do tipo mata sabor antigo dele; readicionado mais novo fica)
      for(int k=0;k<est.length();k++){ JSONObject i=est.optJSONObject(k);
        if(i==null||i.optBoolean("excluido"))continue;
        for(int j=0;j<est.length();j++){ JSONObject lap=est.optJSONObject(j);
          if(lap==null||!lap.optBoolean("excluido")
              ||lap.optLong("atualizadoEm")<=i.optLong("atualizadoEm")
              ||!mesmoProdutoEstoque(lap,i))continue;
          String saborLap=saborItem(lap);
          if(!saborLap.isEmpty()&&!Logica.semAcento(saborLap)
              .equals(Logica.semAcento(saborItem(i))))continue;
          i.put("excluido",true); i.put("tem",0);
          JSONArray vsLap=variantesEstoque(i);
          for(int q=0;q<vsLap.length();q++){ JSONObject v=vsLap.optJSONObject(q);
            if(v!=null&&v.optInt("tem")!=0){ v.put("tem",0);
              v.put("lapideZerada",true); v.put("atualizadoEm",agora); } }
          mudados++; break; } }
      // duplicado de estoque: mesmo tipo+tamanho ou mesmo EAN junta
      // num item so, variantes marca+sabor sem dobrar (vale o maior)
      List<JSONObject> alvosEst=new ArrayList<>();
      Map<JSONObject,List<JSONObject>> membrosEst=new HashMap<>();
      for(int k=0;k<est.length();k++){ JSONObject i=est.optJSONObject(k);
        if(i==null||i.optBoolean("excluido"))continue;
        JSONObject alvo=null;
        for(JSONObject cand:alvosEst)
          if(mesmoProdutoEstoque(cand,i)){ alvo=cand; break; }
        if(alvo==null){ alvosEst.add(i);
          List<JSONObject> membros=new ArrayList<>();
          membros.add(new JSONObject(i.toString()));
          membrosEst.put(i,membros); continue; }
        membrosEst.get(alvo).add(new JSONObject(i.toString()));
        JSONArray vsAlvo=variantesEstoque(alvo);
        JSONArray vsI=variantesEstoque(i);
        for(int j=0;j<vsI.length();j++){ JSONObject v=vsI.optJSONObject(j);
          if(v==null||v.optBoolean("excluido"))continue;
          String marcaV=Logica.marcaPadrao(v.optString("marca",""));
          if(marcaV.isEmpty())marcaV=marcaPreferida(i);
          String saborV=v.optString("sabor","");
          if(saborV.isEmpty())saborV=saborItem(i);
          JSONObject dest=null;
          for(int q=0;q<vsAlvo.length();q++){ JSONObject w=vsAlvo.optJSONObject(q);
            if(w==null||w.optBoolean("excluido"))continue;
            // variante sem sabor do item de um sabor so e a daquele
            // sabor (duplicado nao dobra criando variante nova)
            String saborW=w.optString("sabor","");
            if(saborW.isEmpty())saborW=saborItem(alvo);
            if(Logica.semAcento(Logica.marcaPadrao(w.optString("marca","")))
                .equals(Logica.semAcento(marcaV))
              &&Logica.semAcento(saborW)
                .equals(Logica.semAcento(saborV)))dest=w; }
          if(dest==null){ dest=new JSONObject(v.toString());
            dest.put("marca",marcaV);
            if(!saborV.isEmpty())dest.put("sabor",saborV);
            vsAlvo.put(dest); }
          else{ // duplicado sem dobrar/inflar: copia mais nova
            // vence (uva usada 2 nao volta a 3), empate vale o maior
            if(v.optBoolean("lapideZerada")&&v.optInt("tem")==0){
              // lapide zerada nao apaga o que tem
            }else if(v.optLong("atualizadoEm")>dest.optLong("atualizadoEm")){
              dest.put("tem",Math.max(0,v.optInt("tem")));
              if(v.optInt("pesoGramas")>0||dest.optInt("tem")==0)
                dest.put("pesoGramas",Math.max(0,v.optInt("pesoGramas")));
            }else if(v.optLong("atualizadoEm")==dest.optLong("atualizadoEm")){
              dest.put("tem",Math.max(dest.optInt("tem"),v.optInt("tem")));
              dest.put("pesoGramas",Math.max(dest.optInt("pesoGramas"),
                v.optInt("pesoGramas"))); }
            if(dest.optString("sabor","").isEmpty()&&!saborV.isEmpty())
              dest.put("sabor",saborV);
            dest.remove("lapideZerada");
            if(dest.optString("codigoBarras","").isEmpty()
              &&!v.optString("codigoBarras","").isEmpty())
              dest.put("codigoBarras",v.optString("codigoBarras",""));
            if(dest.optString("tamanhoEmbalagem","").isEmpty()
              &&!v.optString("tamanhoEmbalagem","").isEmpty())
              dest.put("tamanhoEmbalagem",v.optString("tamanhoEmbalagem",""));
            dest.put("atualizadoEm",agora); }
          v.put("tem",0); v.put("atualizadoEm",agora); }
        aplicarMetaMinimo(alvo,membrosEst.get(alvo));
        if(marcaPreferida(alvo).isEmpty()&&!marcaPreferida(i).isEmpty())
          alvo.put("marcaPreferida",marcaPreferida(i));
        if(alvo.optString("codigoBarras","").isEmpty()
            &&!i.optString("codigoBarras","").isEmpty()
            &&Logica.semAcento(marcaPreferida(alvo))
              .equals(Logica.semAcento(marcaPreferida(i))))
          alvo.put("codigoBarras",i.optString("codigoBarras",""));
        if(alvo.optString("tamanhoEmbalagem","").isEmpty()
            &&!i.optString("tamanhoEmbalagem","").isEmpty())
          alvo.put("tamanhoEmbalagem",i.optString("tamanhoEmbalagem",""));
        if(estoqueEmRolos(i)&&!estoqueEmRolos(alvo)){
          alvo.put("unidadeEstoque","rolos");
          alvo.put("unidadesPorPacote",i.optInt("unidadesPorPacote")); }
        if(i.optBoolean("porPeso"))alvo.put("porPeso",true);
        sincronizarTemEstoque(alvo); alvo.put("atualizadoEm",agora);
        i.put("excluido",true); i.put("tem",0); i.put("atualizadoEm",agora);
        mudados++; }
      // EAN da variante certa chega na lista/falta do mesmo
      // tipo+marca+sabor (guarana nao vaza pro limao)
      java.util.Map<String,String> eanMarca=new java.util.HashMap<>();
      for(int k=0;k<est.length();k++){ JSONObject i=est.optJSONObject(k);
        if(i==null||i.optBoolean("excluido"))continue;
        JSONArray vs=variantesEstoque(i);
        for(int j=0;j<vs.length();j++){ JSONObject v=vs.optJSONObject(j);
          if(v!=null&&!v.optBoolean("excluido")
              &&!v.optString("codigoBarras","").isEmpty())
            eanMarca.put(Logica.semAcento(i.optString("nome",""))+"|"
              +Logica.semAcento(Logica.marcaPadrao(v.optString("marca","")))
              +"|"+Logica.semAcento(v.optString("sabor","")),
              v.optString("codigoBarras","")); } }
      for(String chave:new String[]{"itens","faltas"}){
        JSONArray arr=raiz.optJSONArray(chave); if(arr==null)continue;
        for(int k=0;k<arr.length();k++){ JSONObject i=arr.optJSONObject(k);
          if(i==null||i.optBoolean("excluido"))continue;
          String certo=eanMarca.get(Logica.semAcento(i.optString("nome",""))
            +"|"+Logica.semAcento(marcaPreferida(i))
            +"|"+Logica.semAcento(saborItem(i)));
          if(certo!=null&&!certo.equals(i.optString("codigoBarras",""))){
            i.put("codigoBarras",certo); mudados++; } } }
      // duplicado de lista/falta: mesmo tipo+sabor+tamanho (marca
      // preferida nao separa), qtd maior, sem dobrar; lapide mais
      // nova nao ressuscita copia ativa antiga
      for(String chaveArr:new String[]{"itens","faltas"}){
        JSONArray arr=raiz.optJSONArray(chaveArr); if(arr==null)continue;
        for(int k=0;k<arr.length();k++){ JSONObject i=arr.optJSONObject(k);
          if(i==null||i.optBoolean("excluido"))continue;
          for(int j=0;j<arr.length();j++){
            JSONObject lap=arr.optJSONObject(j);
            if(lap!=null&&lap.optBoolean("excluido")
                &&!precosPegueiDiferentes(lap,i)
                &&(lapideManda(lap,i)
                  ||((lap.optLong("atualizadoEm")>i.optLong("atualizadoEm")
                    ||(lap.optLong("atualizadoEm")==i.optLong("atualizadoEm")
                      &&lap.optBoolean("excluidaManual")))
                    &&mesmoProdutoLista(lap,i)
                    &&(!lap.optBoolean("automatica")
                      ||lap.optBoolean("excluidaManual"))))){
              i.put("excluido",true);
              if(lap.optBoolean("excluidaManual"))
                i.put("excluidaManual",true);
              mudados++; break; } } }
        List<JSONObject> alvos=new ArrayList<>();
        for(int k=0;k<arr.length();k++){ JSONObject i=arr.optJSONObject(k);
          if(i==null||i.optBoolean("excluido"))continue;
          JSONObject alvo=null;
          for(JSONObject cand:alvos)
            if(mesmoProdutoLista(cand,i)
                &&!precosPegueiDiferentes(cand,i)){ alvo=cand; break; }
          if(alvo==null){ alvos.add(i); continue; }
          // vencedor = copia mais nova; lapide em vencedor-1
          JSONObject fica=i.optLong("atualizadoEm")
              >=alvo.optLong("atualizadoEm")?i:alvo;
          JSONObject sai=fica==i?alvo:i;
          if(fica==i)alvos.set(alvos.indexOf(alvo),i);
          boolean copiaExata=fica.optInt("qtd",1)==sai.optInt("qtd",1)
            &&Math.abs(fica.optLong("atualizadoEm")
              -sai.optLong("atualizadoEm"))<=1000;
          boolean somaPeguei="itens".equals(chaveArr)
            &&"peguei".equals(fica.optString("status"))
            &&"peguei".equals(sai.optString("status"))
            &&itemSemanal(fica)==itemSemanal(sai);
          // voz repetida soma (3+3+1=7); copia exata de fusao nao dobra
          fica.put("qtd",!copiaExata&&("faltas".equals(chaveArr)||somaPeguei)
            ?fica.optInt("qtd",1)+sai.optInt("qtd",1)
            :Math.max(fica.optInt("qtd",1),sai.optInt("qtd",1)));
          fica.put("pegueiEm",Math.max(fica.optLong("pegueiEm"),
            sai.optLong("pegueiEm")));
          fica.put("readicionadoEm",Math.max(
            fica.optLong("readicionadoEm"),sai.optLong("readicionadoEm")));
          if(fica.optString("codigoBarras","").isEmpty()
            &&!sai.optString("codigoBarras","").isEmpty())
            fica.put("codigoBarras",sai.optString("codigoBarras",""));
          if(fica.optString("tamanhoEmbalagem","").isEmpty()
            &&!sai.optString("tamanhoEmbalagem","").isEmpty())
            fica.put("tamanhoEmbalagem",sai.optString("tamanhoEmbalagem",""));
          if(marcaPreferida(fica).isEmpty()&&!marcaPreferida(sai).isEmpty())
            fica.put("marcaPreferida",marcaPreferida(sai));
          if(sai.optBoolean("flagCarrinho"))
            fica.put("flagCarrinho",true);
          if(!sai.optBoolean("automatica")
              ||!fica.optBoolean("automatica"))
            fica.put("automatica",false);
          if("peguei".equals(sai.optString("status"))
              &&!"peguei".equals(fica.optString("status"))){
            fica.put("status","peguei");
            fica.put("precoCentavos",sai.optLong("precoCentavos"));
            if(!sai.isNull("totalCentavos"))
              fica.put("totalCentavos",sai.optLong("totalCentavos"));
            if(!marcaDoItem(sai).isEmpty())
              fica.put("marca",marcaDoItem(sai)); }
          if(fica.optBoolean("infiltrado")&&!sai.optBoolean("infiltrado"))
            fica.put("infiltrado",false);
          fica.put("atualizadoEm",agora);
          sai.put("excluido",true);
          sai.put("atualizadoEm",Math.max(0,agora-1)); mudados++; } }
      // compacta lapides automaticas repetidas (Cafe tinha dezenas
      // recriadas): fica a mais nova por produto; manual fica
      JSONArray fsCompact=faltas(); List<JSONObject> manter=new ArrayList<>();
      for(int k=0;k<fsCompact.length();k++){ JSONObject x=fsCompact.optJSONObject(k);
        if(x==null)continue;
        if(!x.optBoolean("excluido")||!x.optBoolean("automatica")
            ||x.optBoolean("excluidaManual")){ manter.add(x); continue; }
        JSONObject igual=null;
        for(JSONObject y:manter)if(y.optBoolean("excluido")
            &&y.optBoolean("automatica")&&!y.optBoolean("excluidaManual")
            &&mesmoProdutoLista(y,x)){ igual=y; break; }
        if(igual==null)manter.add(x);
        else if(x.optLong("atualizadoEm")>igual.optLong("atualizadoEm")){
          manter.set(manter.indexOf(igual),x); mudados++; }
        else mudados++; }
      if(manter.size()!=fsCompact.length()){
        JSONArray novaFaltas=new JSONArray();
        for(JSONObject x:manter)novaFaltas.put(x);
        raiz.put("faltas",novaFaltas); }
      JSONArray hist=raiz.optJSONArray("historico");
      if(hist!=null)for(int k=0;k<hist.length();k++){
        JSONObject r=hist.optJSONObject(k); if(r==null)continue;
        for(String campo:new String[]{"mercado","local"})
          if(Logica.semAcento(r.optString(campo,""))
              .equals("ulisses alves domingues e cia")
              &&!r.optString(campo,"").equals("Ulisses Alves Domingues E Cia")){
            r.put(campo,"Ulisses Alves Domingues E Cia"); mudados++; } }
    }catch(Exception e){}
    if(mudados>0)tocar();
    return mudados; }
  /** Fonte EAN/tamanho da nota por tipo+marca+sabor; reserva:
      tipo da nota e comeco do tipo do armario (ou o contrario),
      mesma marca e sabor. */
  String[] fonteDaNota(java.util.Map<String,String[]> fonte,String nome,
      String marca,String sabor){
    String tipo=Logica.semAcento(nomeDoTipo(nome,marca));
    String chave=tipo+"|"+Logica.semAcento(Logica.marcaPadrao(marca))
      +"|"+Logica.semAcento(sabor==null?"":sabor);
    String[] f=fonte.get(chave);
    if(f!=null)return f;
    for(java.util.Map.Entry<String,String[]> en:fonte.entrySet()){
      String[] partes=en.getKey().split("\\|",-1);
      if(partes.length==3
          &&partes[1].equals(Logica.semAcento(Logica.marcaPadrao(marca)))
          &&partes[2].equals(Logica.semAcento(sabor==null?"":sabor))
          &&(tipo.startsWith(partes[0]+" ")
            ||partes[0].startsWith(tipo+" ")))return en.getValue(); }
    return null; }
  public int garantirAuditoriaEstoque(){
    int mudados=0;
    try{
      // marca editada ficou no item e a variante unica sem marca
      // (papel toalha Kitchen, Su 16/12/2026): marca+EAN vao pra ela
      JSONArray estK=estoque();
      for(int k=0;k<estK.length();k++){ JSONObject i=estK.optJSONObject(k);
        if(i==null||i.optBoolean("excluido")
            ||marcaPreferida(i).isEmpty())continue;
        JSONArray vsK=variantesEstoque(i); JSONObject unica=null; int ativas=0;
        for(int j=0;j<vsK.length();j++){ JSONObject v=vsK.optJSONObject(j);
          if(v!=null&&!v.optBoolean("excluido")){ unica=v; ativas++; } }
        // variante sem marca + variante da marca preferida = mesmo
        // estoque identificado depois: junta sem dobrar (max)
        JSONObject semMarca=null,comMarca=null;
        for(int j=0;j<vsK.length();j++){ JSONObject v=vsK.optJSONObject(j);
          if(v==null||v.optBoolean("excluido"))continue;
          if(Logica.marcaPadrao(v.optString("marca","")).isEmpty())semMarca=v;
          else if(Logica.semAcento(Logica.marcaPadrao(v.optString("marca","")))
              .equals(Logica.semAcento(marcaPreferida(i))))comMarca=v; }
        if(semMarca!=null&&comMarca!=null
            &&Logica.semAcento(semMarca.optString("sabor",""))
              .equals(Logica.semAcento(comMarca.optString("sabor","")))){
          comMarca.put("tem",Math.max(comMarca.optInt("tem"),semMarca.optInt("tem")));
          semMarca.put("excluido",true); semMarca.put("tem",0);
          semMarca.put("atualizadoEm",System.currentTimeMillis());
          if(comMarca.optString("codigoBarras","").isEmpty()
              &&!i.optString("codigoBarras","").isEmpty())
            comMarca.put("codigoBarras",i.optString("codigoBarras",""));
          comMarca.put("atualizadoEm",System.currentTimeMillis());
          sincronizarTemEstoque(i);
          i.put("atualizadoEm",System.currentTimeMillis()); mudados++;
          continue; }
        if(ativas==1&&Logica.marcaPadrao(unica.optString("marca","")).isEmpty()){
          unica.put("marca",marcaPreferida(i));
          if(unica.optString("codigoBarras","").isEmpty()
              &&!i.optString("codigoBarras","").isEmpty())
            unica.put("codigoBarras",i.optString("codigoBarras",""));
          unica.put("atualizadoEm",System.currentTimeMillis());
          i.put("atualizadoEm",System.currentTimeMillis()); mudados++; } }
      // Item que entrou com nome cru (codigo de barras, outro nome
      // do mesmo tipo) junta no tipo pela organizacao generica:
      // mesmo tipo+tamanho ou mesmo EAN, sem dobrar.
      mudados+=garantirOrganizacao();
      JSONObject suco=acharEstoque("Suco em pó");
      // Sem depender da flag: sabor que SUMIU da lista de variantes
      // e colapso de sincronizacao (usado ate zerar continua na
      // lista com tem 0; excluido de proposito tambem continua).
      // Restaura da lapide sempre que faltar (Su 16/12/2026).
      if(suco!=null){
        String[][] sabores={{"Suco baunilha e limão","Mid","baunilha e limão"},
          {"Suco de maracujá","Mid","maracujá"},
          {"Suco Tang limão","Tang","limão"},
          {"Suco Tang guaraná","Tang","guaraná"},
          {"Suco Tang uva","Tang","uva"}};
        JSONArray vs=variantesEstoque(suco);
        for(String[] sb:sabores){
          boolean temSabor=false;
          for(int j=0;j<vs.length();j++){ JSONObject v=vs.optJSONObject(j);
            if(v!=null
                &&Logica.semAcento(v.optString("sabor",""))
                  .equals(Logica.semAcento(sb[2])))temSabor=true; }
          if(temSabor)continue;
          int qtd=0; JSONArray a=estoque();
          for(int j=0;j<a.length();j++){ JSONObject x=a.optJSONObject(j);
            if(x!=null&&x.optBoolean("excluido")
                &&Logica.semAcento(x.optString("nome",""))
                  .equals(Logica.semAcento(sb[0])))
              qtd=Math.max(qtd,temTotalEstoque(x)); }
          if(qtd>0){ JSONObject v=new JSONObject();
            v.put("marca",sb[1]); v.put("sabor",sb[2]); v.put("tem",qtd);
            v.put("excluido",false);
            v.put("atualizadoEm",System.currentTimeMillis());
            vs.put(v); mudados++; } }
        // variante sem sabor da mesma marca era o colapso: sai se o
        // sabor dela ja voltou (nao conta duas vezes)
        for(int j=0;j<vs.length();j++){ JSONObject v=vs.optJSONObject(j);
          if(v!=null&&!v.optBoolean("excluido")
              &&v.optString("sabor","").isEmpty()&&vs.length()>2){
            v.put("excluido",true); v.put("tem",0);
            v.put("atualizadoEm",System.currentTimeMillis()); mudados++; } }
        suco.put("saboresRestaurados",true);
        sincronizarTemEstoque(suco);
        suco.put("atualizadoEm",System.currentTimeMillis()); }
      // EAN/tamanho: historico mais recente + lista -> estoque
      java.util.Map<String,String[]> fonte=new java.util.HashMap<>();
      JSONArray h=historicoVisivel();
      java.util.List<JSONObject> comprasOrd=new java.util.ArrayList<>();
      for(int k=0;k<h.length();k++){ JSONObject r0=h.optJSONObject(k);
        if(r0!=null)comprasOrd.add(r0); }
      comprasOrd.sort((x,y)->Long.compare(x.optLong("data"),y.optLong("data")));
      for(JSONObject r:comprasOrd){
        if(r==null||r.optJSONArray("itens")==null)continue;
        JSONArray its=r.optJSONArray("itens");
        for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
          if(it==null)continue;
          // nome da nota -> tipo (resolvido pelo armario dela:
          // Macarrao -> Macarrao parafuso, Oleo -> Oleo de soja)
          String nomeFonte=Logica.semAcento(
            nomeDoTipo(it.optString("nome",""),marcaDoItem(it)));
          String chave=nomeFonte+"|"
            +Logica.semAcento(marcaDoItem(it))+"|"
            +Logica.semAcento(saborItem(it));
          String[] f=fonte.get(chave);
          if(f==null){ f=new String[]{"","",""}; fonte.put(chave,f); }
          if(!it.optString("codigoBarras","").isEmpty()){
            f[0]=it.optString("codigoBarras","");
            // tamanho DAQUELE ean (amaciante 500 ml != 1,2 L)
            f[1]=it.optString("tamanhoEmbalagem",""); }
          if(!it.optString("tamanhoEmbalagem","").isEmpty())
            f[2]=it.optString("tamanhoEmbalagem",""); } }
      JSONArray its2=itens();
      for(int k=0;k<its2.length();k++){ JSONObject it=its2.optJSONObject(k);
        if(it==null||it.optBoolean("excluido"))continue;
        // nome da lista = nome do tipo no armario (Oleo -> Oleo de
        // soja quando e o unico oleo dela; marca preferida idem)
        JSONObject estLista=acharEstoque(it.optString("nome",""));
        if(estLista!=null){
          if(!Logica.semAcento(estLista.optString("nome",""))
              .equals(Logica.semAcento(it.optString("nome","")))){
            it.put("nome",estLista.optString("nome",""));
            it.put("atualizadoEm",System.currentTimeMillis()); mudados++; }
          if(marcaPreferida(it).isEmpty()
              &&!marcaPreferida(estLista).isEmpty()){
            it.put("marcaPreferida",marcaPreferida(estLista));
            it.put("atualizadoEm",System.currentTimeMillis()); mudados++; } }
        String[] f=fonteDaNota(fonte,it.optString("nome",""),
          marcaPreferida(it),saborItem(it));
        if(f!=null&&!f[2].isEmpty()
            &&!f[2].equals(it.optString("tamanhoEmbalagem",""))){
          it.put("tamanhoEmbalagem",f[2]);
          it.put("atualizadoEm",System.currentTimeMillis()); mudados++; }
        if(f!=null&&!f[0].isEmpty()
            &&f[0].equals(it.optString("codigoBarras",""))
            &&!tamanhoCompativel(it.optString("tamanhoEmbalagem",""),f[1])){
          it.put("codigoBarras","");
          it.put("atualizadoEm",System.currentTimeMillis()); mudados++; }
        if(f!=null&&!f[0].isEmpty()
            &&it.optString("codigoBarras","").isEmpty()
            &&tamanhoCompativel(it.optString("tamanhoEmbalagem",""),f[1])){
          it.put("codigoBarras",f[0]);
          it.put("atualizadoEm",System.currentTimeMillis()); mudados++; } }
      JSONArray a2=estoque();
      for(int k=0;k<a2.length();k++){ JSONObject i=a2.optJSONObject(k);
        if(i==null||i.optBoolean("excluido"))continue;
        String[] f=fonteDaNota(fonte,i.optString("nome",""),
          marcaPreferida(i),saborItem(i));
        if(f!=null&&!f[0].isEmpty()
            &&i.optString("codigoBarras","").isEmpty()
            &&tamanhoCompativel(i.optString("tamanhoEmbalagem",""),f[1])){
          i.put("codigoBarras",f[0]);
          i.put("atualizadoEm",System.currentTimeMillis()); mudados++; }
        if(f!=null&&!f[2].isEmpty()
            &&i.optString("tamanhoEmbalagem","").isEmpty()
            &&!estoqueEmRolos(i)){
          i.put("tamanhoEmbalagem",f[2]);
          i.put("atualizadoEm",System.currentTimeMillis()); mudados++; }
        // EAN embaixo da SUA marca (Su, print do molho): cada
        // variante ganha o ean/tamanho da nota dela; o ean do item
        // vai pra variante da marca preferida. Tamanho diferente
        // nao herda (500 ml nao e 1,2 L).
        JSONArray vsE=variantesEstoque(i);
        for(int j=0;j<vsE.length();j++){ JSONObject v=vsE.optJSONObject(j);
          if(v==null||v.optBoolean("excluido"))continue;
          String[] fv=fonteDaNota(fonte,i.optString("nome",""),
            v.optString("marca",""),v.optString("sabor",""));
          String tamV=v.optString("tamanhoEmbalagem","");
          if(tamV.isEmpty())tamV=i.optString("tamanhoEmbalagem","");
          if(fv!=null&&!fv[0].isEmpty()
              &&v.optString("codigoBarras","").isEmpty()
              &&tamanhoCompativel(tamV,fv[1])){
            v.put("codigoBarras",fv[0]);
            if(v.optString("tamanhoEmbalagem","").isEmpty()
                &&!fv[1].isEmpty())v.put("tamanhoEmbalagem",fv[1]);
            v.put("atualizadoEm",System.currentTimeMillis()); mudados++; }
          else if(v.optString("codigoBarras","").isEmpty()
              &&!i.optString("codigoBarras","").isEmpty()
              &&Logica.semAcento(Logica.marcaPadrao(
                  v.optString("marca","")))
                .equals(Logica.semAcento(marcaPreferida(i)))
              &&tamanhoCompativel(tamV,
                  f==null?"":f[1])){
            v.put("codigoBarras",i.optString("codigoBarras",""));
            v.put("atualizadoEm",System.currentTimeMillis()); mudados++; } }
        // ean do item com tamanho que nao bate com o da nota dele
        // esta errado (amaciante 1,2 L com ean do 500 ml): sai
        if(f!=null&&!f[0].isEmpty()
            &&f[0].equals(i.optString("codigoBarras",""))
            &&!tamanhoCompativel(i.optString("tamanhoEmbalagem",""),f[1])){
          i.put("codigoBarras","");
          i.put("atualizadoEm",System.currentTimeMillis()); mudados++; } }
      // EAN sincroniza estoque -> lista/falta do mesmo item+marca
      // (papel toalha Kitchen tinha EAN no armario e nenhum na
      // lista/falta, Su 16/12/2026)
      java.util.Map<String,String> eanPorItemMarca=new java.util.HashMap<>();
      java.util.Map<String,String> eanUnicoItem=new java.util.HashMap<>();
      JSONArray a3=estoque();
      for(int k=0;k<a3.length();k++){ JSONObject i=a3.optJSONObject(k);
        if(i==null||i.optBoolean("excluido"))continue;
        JSONArray vs3=variantesEstoque(i); int comEan=0; String unico="";
        for(int j=0;j<vs3.length();j++){ JSONObject v=vs3.optJSONObject(j);
          if(v==null||v.optBoolean("excluido"))continue;
          String eanV=Logica.soDigitos(v.optString("codigoBarras",""));
          if(eanV.isEmpty())continue;
          comEan++; unico=eanV;
          eanPorItemMarca.put(Logica.semAcento(i.optString("nome",""))
            +"|"+Logica.semAcento(Logica.marcaPadrao(
              v.optString("marca","")))
            +"|"+Logica.semAcento(v.optString("sabor","")),eanV); }
        if(comEan==1)eanUnicoItem.put(
          Logica.semAcento(i.optString("nome","")),unico); }
      for(JSONArray lista:new JSONArray[]{itens(),faltas()}){
        for(int k=0;k<lista.length();k++){ JSONObject it=lista.optJSONObject(k);
          if(it==null||it.optBoolean("excluido")
              ||!it.optString("codigoBarras","").isEmpty())continue;
          String nomeIt=Logica.semAcento(it.optString("nome",""));
          String eanNovo=eanPorItemMarca.get(nomeIt+"|"
            +Logica.semAcento(marcaPreferida(it))+"|"
            +Logica.semAcento(saborItem(it)));
          if(eanNovo==null&&marcaPreferida(it).isEmpty())
            eanNovo=eanUnicoItem.get(nomeIt);
          if(eanNovo!=null&&!eanNovo.isEmpty()){
            it.put("codigoBarras",eanNovo);
            it.put("atualizadoEm",System.currentTimeMillis()); mudados++; } } }
    }catch(Exception e){}
    return mudados; }
  /** "2 rolos · meta 2 rolos (1 pacote de 2) ✓" / acabando:
      "1 rolo · mínimo 1 · comprar 1 pacote" / abaixo da meta sem
      alerta: "11 rolos · meta 12 · faltam 1 pra meta". */
  public static String rotuloEstoque(JSONObject i){
    int tem=temTotalEstoque(i), meta=i.optInt("meta");
    int minimo=minimoEstoque(i), faltam=precisaComprar(i);
    boolean rolos=estoqueEmRolos(i);
    int pacote=rolosPorPacote(i); if(pacote<=0)pacote=12;
    String base=rolos?tem+(tem==1?" rolo":" rolos"):"tem "+tem;
    if(meta<=0)return base;
    if(faltam<=0)return base+" · meta "+meta+(rolos?(meta==1?" rolo":" rolos"):"")+" ✓";
    if(abaixoMinimo(i)){
      int comprar=comprarParaMeta(i);
      return base+" · ⚠️ mínimo "+minimo+" · comprar "+comprar
        +(rolos?(comprar==1?" pacote":" pacotes"):"")
        +" (meta "+meta+(rolos?(meta==1?" rolo":" rolos"):"")+")"; }
    return base+" · meta "+meta+(rolos?(meta==1?" rolo":" rolos"):"")
      +" · faltam "+faltam+(rolos?(faltam==1?" rolo":" rolos"):"")
      +" pra meta"; }
  public static JSONObject novoItem(String nome,String categoria,int qtd,long refUnit){
    return novoItem(nome,categoria,qtd,refUnit,""); }
  public static JSONObject novoItem(String nome,String categoria,int qtd,long refUnit,String marca){
    JSONObject i=new JSONObject(); try{
      String marcaFinal=Logica.marcaPadrao(marca);
      if(marcaFinal.isEmpty())marcaFinal=Logica.marcaNoNome(nome);
      i.put("id",UUID.randomUUID().toString());
      i.put("nome",Logica.tipoProduto(nome,marcaFinal));
      String sabor=Logica.saborProduto(nome,marcaFinal);
      if(!sabor.isEmpty())i.put("sabor",sabor);
      i.put("categoria",categoria);
      i.put("marca",marcaFinal); i.put("marcaPreferida",marcaFinal);
      i.put("qtd",qtd); i.put("unidade",""); i.put("precoRefCentavos",refUnit); i.put("precoCentavos",0);
      i.put("totalCentavos",JSONObject.NULL); i.put("porPeso",false); i.put("pesoGramas",0); i.put("precoKgCentavos",0);
      i.put("status","pendente"); i.put("infiltrado",false); i.put("excluido",false);
      i.put("origem","mensal"); i.put("classe",TIPO_MENSAL);
      i.put("atualizadoEm",System.currentTimeMillis()); }catch(Exception e){}
    return i; }
  public static long subtotalItem(JSONObject i){
    Long total=i.isNull("totalCentavos")?null:i.optLong("totalCentavos");
    long preco=i.optLong("precoCentavos");
    if(preco==0&&total==null&&!i.optBoolean("porPeso")
        &&!"peguei".equals(i.optString("status")))
      preco=i.optLong("precoRefCentavos");
    return Logica.subtotal(i.optInt("qtd",1),preco,total,itemPorPeso(i),pesoGramasItem(i),i.optLong("precoKgCentavos")); }
  public static boolean itemSemanal(JSONObject i){
    return i!=null&&("semanal".equals(i.optString("origem",""))
      ||"falta".equals(i.optString("origem",""))); }
  /** Flag da lista (previa aprovada Su 17/12/2026): ela marca so
      o que vai subir pro carrinho; sem flag fica fora, anotado. */
  public static boolean flagCarrinho(JSONObject i){
    return i!=null&&i.optBoolean("flagCarrinho"); }
  public boolean alternarFlagCarrinho(JSONObject i){
    if(i==null)return false;
    boolean novo=!flagCarrinho(i);
    try{ i.put("flagCarrinho",novo);
      i.put("atualizadoEm",System.currentTimeMillis()); }
    catch(Exception e){}
    tocar(); return novo; }
  /** {selecionados com flag, total pendente} da lista do Cheguei.
      Semanal inclui lista da receita (separada, mas sobe junto
      quando marcada). Peguei nao conta: ja esta no carrinho. */
  public int[] selecaoCarrinho(String contexto){
    int sel=0,total=0;
    if("falta".equals(contexto)){
      JSONArray fs=faltas();
      for(int k=0;k<fs.length();k++){ JSONObject f=fs.optJSONObject(k);
        if(f==null||f.optBoolean("excluido"))continue;
        total++; if(flagCarrinho(f))sel++; }
    } else {
      JSONArray a=itens();
      for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
        if(i==null||i.optBoolean("excluido")||itemSemanal(i)
            ||"peguei".equals(i.optString("status"))
            ||"faltante".equals(i.optString("status")))continue;
        total++; if(flagCarrinho(i))sel++; } }
    return new int[]{sel,total}; }
  /** Progresso do carrinho: peguei + pendente COM flag. Sem flag
      nao entra na conta da lista completa (fica fora, anotado). */
  public int[] progressoCarrinho(String contexto){
    int pegos=0,total=0; JSONArray a=itens();
    for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido")
          ||"faltante".equals(i.optString("status")))continue;
      boolean semanal=itemSemanal(i);
      if("falta".equals(contexto)&&!semanal)continue;
      if("lista".equals(contexto)&&semanal)continue;
      if("peguei".equals(i.optString("status"))){ pegos++; total++; }
      else if(flagCarrinho(i))total++; }
    if("falta".equals(contexto)){
      JSONArray fs=faltas();
      for(int k=0;k<fs.length();k++){ JSONObject f=fs.optJSONObject(k);
        if(f!=null&&!f.optBoolean("excluido")&&flagCarrinho(f))total++; } }
    return new int[]{pegos,total}; }
  public long totalCarrinho(String contexto){
    long t=0; JSONArray a=itens();
    for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido")
          ||!"peguei".equals(i.optString("status")))continue;
      boolean semanal=itemSemanal(i);
      if("falta".equals(contexto)&&!semanal)continue;
      if("lista".equals(contexto)&&semanal)continue;
      t+=subtotalItem(i); }
    return t; }
  public int[] progresso(String contexto){
    int pegos=0,total=0; JSONArray a=itens();
    for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido")
          ||"faltante".equals(i.optString("status")))continue;
      boolean semanal=itemSemanal(i);
      if("falta".equals(contexto)&&!semanal)continue;
      if("lista".equals(contexto)&&semanal)continue;
      total++; if("peguei".equals(i.optString("status")))pegos++; }
    if("falta".equals(contexto)){
      JSONArray fs=faltas();
      for(int k=0;k<fs.length();k++){ JSONObject f=fs.optJSONObject(k);
        if(f!=null&&!f.optBoolean("excluido"))total++; } }
    return new int[]{pegos,total}; }
  public int quantidadeComprarItem(JSONObject i){
    if(i==null)return 1;
    JSONObject est=acharEstoque(i.optString("nome",""));
    if(est!=null&&est.optInt("meta")>0)return comprarParaMeta(est);
    return Math.max(1,i.optInt("qtd",1)); }
  /** Sugestao da lista (Su 18/12/2026): comprar = meta do estoque
      menos o que tem; sem meta, a quantidade anotada. Papel
      higienico ja vem em pacotes via comprarParaMeta. */
  public int sugestaoCompraLista(JSONObject i){
    return quantidadeComprarItem(i); }
  /** Meta completa: tem o bastante, lista mostra apagadinho sem
      quadradinho marcavel. Sem meta nunca e "completa". */
  public boolean metaCompletaLista(JSONObject i){
    if(i==null)return false;
    JSONObject est=acharEstoque(i.optString("nome",""));
    return est!=null&&est.optInt("meta")>0&&comprarParaMeta(est)<=0; }
  /** Unidade da sugestao: rolos viram pacotes na lista. */
  public String unidadeSugestaoLista(JSONObject i){
    JSONObject est=i==null?null:acharEstoque(i.optString("nome",""));
    if(est!=null&&est.optInt("meta")>0&&estoqueEmRolos(est))
      return sugestaoCompraLista(i)==1?"pacote":"pacotes";
    return i==null?"un":i.optString("unidade","un"); }
  public int necessarioMetaUnidades(JSONObject i){
    if(i==null)return -1;
    JSONObject est=acharEstoque(i.optString("nome",""));
    if(est==null||est.optInt("meta")<=0)return -1;
    return precisaComprar(est); }
  public boolean levandoAMais(JSONObject i,int qtdRegistrada,String unidade){
    int necessario=necessarioMetaUnidades(i);
    if(necessario<0)return false;
    JSONObject est=acharEstoque(i.optString("nome",""));
    int unidades=qtdRegistrada;
    if(est!=null&&estoqueEmRolos(est)
        &&Logica.semAcento(unidade==null?"":unidade).startsWith("pacote")){
      int pacote=rolosPorPacote(est); if(pacote<=0)pacote=12;
      unidades=qtdRegistrada*pacote; }
    return unidades>necessario; }
  public long totalCarrinho(){ long t=0; JSONArray a=itens();
    for(int k=0;k<a.length();k++){JSONObject i=a.optJSONObject(k);
      if(i!=null&&!i.optBoolean("excluido")&&"peguei".equals(i.optString("status")))t+=subtotalItem(i);} return t; }
  public long totalPrevisto(){ long t=0; JSONArray a=itens();
    for(int k=0;k<a.length();k++){JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido")||itemSemanal(i)
          ||"faltante".equals(i.optString("status")))continue;
      if("peguei".equals(i.optString("status")))t+=subtotalItem(i);
      else {
        int comprar=quantidadeComprarItem(i);
        if(comprar<=0)continue; // ja tem o bastante: previsto 0
        long preco=i.optLong("precoCentavos");
        if(preco<=0)preco=i.optLong("precoRefCentavos");
        if(preco>0){ t+=(long)comprar*preco; continue; }
        Long total=i.isNull("totalCentavos")?null:i.optLong("totalCentavos");
        if(total!=null&&total>0){
          int qtdHab=Math.max(1,i.optInt("qtd",1));
          t+=Math.round(total*(double)comprar/qtdHab); }
        else t+=Logica.subtotal(comprar,preco,null,i.optBoolean("porPeso"),
          i.optInt("pesoGramas"),i.optLong("precoKgCentavos")); } }
    return t; }
  /** Estimativa da lista (ideia Mapew, regra nossa): mensal usa o
      previsto (meta x preco conhecido); semanal soma carrinho +
      faltas pela ultima referencia. Sem preco conhecido conta em
      semPreco, nunca inventa valor. Retorna {valor,itens,semPreco}. */
  public long[] estimativaLista(String contexto){
    // estimativa = o que SOBE pro carrinho: peguei + pendente COM
    // flag. Sem flag fica fora da estimativa e do contador (o
    // previsto geral da lista mensal continua em totalPrevisto)
    if("falta".equals(contexto)){
      long valor=totalCarrinho("falta"); int semPreco=0;
      JSONArray fs=faltas();
      for(int k=0;k<fs.length();k++){ JSONObject f=fs.optJSONObject(k);
        if(f==null||f.optBoolean("excluido")||!flagCarrinho(f))continue;
        long ref=referencia(f.optString("nome"),
          f.optString("marcaPreferida",""));
        if(ref>0)valor+=(long)Math.max(1,f.optInt("qtd",1))*ref;
        else semPreco++; }
      return new long[]{valor,progressoCarrinho("falta")[1],semPreco}; }
    int semPreco=0; long valor=totalCarrinho("lista");
    JSONArray a=itens();
    for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido")||itemSemanal(i)
          ||"faltante".equals(i.optString("status"))
          ||"peguei".equals(i.optString("status"))
          ||!flagCarrinho(i))continue;
      int comprar=quantidadeComprarItem(i);
      if(comprar<=0)continue;
      long preco=i.optLong("precoCentavos");
      if(preco<=0)preco=i.optLong("precoRefCentavos");
      if(preco>0){ valor+=(long)comprar*preco; continue; }
      Long total=i.isNull("totalCentavos")?null:i.optLong("totalCentavos");
      if(total!=null&&total>0)
        valor+=Math.round(total*(double)comprar
          /Math.max(1,i.optInt("qtd",1)));
      else semPreco++; }
    return new long[]{valor,progressoCarrinho("lista")[1],semPreco}; }
  public int[] progresso(){ int pegos=0,total=0; JSONArray a=itens();
    for(int k=0;k<a.length();k++){JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido")||"faltante".equals(i.optString("status")))continue;
      total++; if("peguei".equals(i.optString("status")))pegos++; }
    return new int[]{pegos,total}; }
  /** Repete a ultima compra fechada na lista atual, sem duplicar. Retorna quantos entraram. */
  public int repetirUltimaCompra(){ JSONArray h=historicoVisivel(); if(h.length()==0)return 0;
    JSONObject ultima=h.optJSONObject(h.length()-1); JSONArray comprados=ultima.optJSONArray("itens");
    if(comprados==null)return 0; int n=0;
    for(int k=0;k<comprados.length();k++){ JSONObject c=comprados.optJSONObject(k);
      if(c==null||c.optBoolean("infiltrado")
        ||TIPO_POR_FORA.equals(classeItem(c)))continue;
      JSONObject existente=acharPorNome(c.optString("nome"));
      try{ if(existente!=null&&!"peguei".equals(existente.optString("status"))){
          existente.put("qtd",c.optInt("qtd",1)); existente.put("status","pendente");
          existente.put("totalCentavos",JSONObject.NULL);
          existente.put("atualizadoEm",System.currentTimeMillis()); }
        else if(existente==null){ long ref=c.optLong("precoCentavos")>0?c.optLong("precoCentavos")
            :c.optLong("precoRefCentavos");
          adicionar(novoItem(c.optString("nome"),c.optString("categoria",Logica.categoriaSugerida(c.optString("nome"))),
            c.optInt("qtd",1),ref,marcaDoItem(c))); }
        n++; }catch(Exception e){} }
    tocar(); return n; }
  /** Preco de referencia do item+marca; sem marca especifica, cai no nome. */
  String chaveTipoReferencia(String nome,String marca){
    return Logica.semAcento(nomeDoTipo(nome,marca)); }
  /** Le referencia por chaves em ordem de preferencia, respeitando
      tamanho: chave|tamanho exata primeiro; generica so se foi
      gravada sem tamanho ou do mesmo tamanho (500 ml nunca vira
      referencia do 1,2 L). */
  long lerReferencia(JSONObject refs,JSONObject tams,String[] chaves,
      String tamanhoChave){
    if(refs==null)return 0;
    if(tamanhoChave!=null&&!tamanhoChave.isEmpty()){
      for(String chave:chaves){
        long exata=refs.optLong(chave+"|"+tamanhoChave,0);
        if(exata>0)return exata;
        // emb:500 gravado casa com massa:500/volume:500 pedido
        String numero=tamanhoChave.split(":").length==2
          ?tamanhoChave.split(":")[1]:"";
        if(!numero.isEmpty()){
          long emb=refs.optLong(chave+"|emb:"+numero,0);
          if(emb>0&&Logica.mesmoTamanhoChave("emb:"+numero,tamanhoChave))
            return emb; } }
      for(String chave:chaves){
        String tamGenerica=tams==null?"":tams.optString(chave,"");
        if(!tamGenerica.isEmpty()
            &&!Logica.mesmoTamanhoChave(tamGenerica,tamanhoChave))
          continue;
        long generica=refs.optLong(chave,0);
        if(generica>0)return generica; }
      return 0; }
    for(String chave:chaves){
      long v=refs.optLong(chave,0);
      if(v>0)return v; }
    return 0; }
  String[] chavesReferencia(String nome,String marca){
    String tipo=chaveTipoReferencia(nome,marca);
    String comMarca=Logica.chaveReferencia(nomeDoTipo(nome,marca),marca);
    String legado=Logica.semAcento(Logica.nomePadrao(nome));
    String legadoMarca=legado+(Logica.marcaPadrao(marca).isEmpty()?""
      :"|"+Logica.semAcento(Logica.marcaPadrao(marca)));
    return new String[]{comMarca,tipo,legadoMarca,legado}; }
  String[] chavesReferencia(String nome,String marca,String sabor){
    String[] base=chavesReferencia(nome,marca);
    if(sabor==null||sabor.isEmpty())return base;
    String suf="|sabor:"+Logica.semAcento(sabor);
    String[] out=new String[base.length*2];
    for(int k=0;k<base.length;k++){ out[k]=base[k]+suf;
      out[base.length+k]=base[k]; }
    return out; }
  String[] chavesReferenciaEstrita(String nome,String marca,String sabor){
    String[] base=chavesReferenciaEstrita(nome,marca);
    if(sabor==null||sabor.isEmpty())return base;
    String suf="|sabor:"+Logica.semAcento(sabor);
    String[] out=new String[base.length*2];
    for(int k=0;k<base.length;k++){ out[k]=base[k]+suf;
      out[base.length+k]=base[k]; }
    return out; }
  String[] chavesReferenciaEstrita(String nome,String marca){
    String comMarca=Logica.chaveReferencia(nomeDoTipo(nome,marca),marca);
    String legado=Logica.semAcento(Logica.nomePadrao(nome));
    String legadoMarca=legado+(Logica.marcaPadrao(marca).isEmpty()?""
      :"|"+Logica.semAcento(Logica.marcaPadrao(marca)));
    return new String[]{comMarca,legadoMarca}; }
  public long referencia(String nome,String marca){
    return lerReferencia(raiz.optJSONObject("referencias"),null,
      chavesReferencia(nome,marca),""); }
  /** Preco PAGO na compra anterior do MESMO produto: mesmo EAN, ou
      mesma marca e mesmo tamanho (cafe Caboclo 500 g nao e
      referencia do cafe Pilao 500 g; 500 ml nunca do 1,2 L, nada
      de preco por litro). Base do comparativo pago x pago. */
  public long referenciaPagoAnterior(String nome,String marca){
    return referenciaPagoAnterior(nome,marca,"",""); }
  public long referenciaPagoAnterior(String nome,String marca,
      String tamanhoChave){
    return referenciaPagoAnterior(nome,marca,tamanhoChave,""); }
  public long referenciaPagoAnterior(String nome,String marca,
      String tamanhoChave,String ean){
    JSONObject refs=raiz.optJSONObject("referencias"); if(refs==null)return 0;
    String codigo=Logica.soDigitos(ean);
    if(Logica.eanValido(codigo)){
      long porEan=refs.optLong("ean:"+codigo,0);
      if(porEan>0)return porEan; }
    return lerReferencia(refs,raiz.optJSONObject("referenciasTamanho"),
      chavesReferenciaEstrita(nome,marca,
        Logica.saborProduto(nome,marca)),tamanhoChave); }
  static boolean mesmoTamanhoChave(String a,String b){
    return Logica.mesmoTamanhoChave(a,b); }
  /** Preco de GONDOLA ditado por ela no mercado, guardado SEPARADO do
      preco da nota (sistema do mercado): gondola compara com gondola
      anterior da mesma marca e tamanho; pago compara
      com pago, sem misturar (Su 15/12). */
  public long referenciaGondolaAnterior(String nome,String marca){
    return referenciaGondolaAnterior(nome,marca,""); }
  public long referenciaGondolaAnterior(String nome,String marca,
      String tamanhoChave){
    return lerReferencia(raiz.optJSONObject("referenciasGondola"),
      raiz.optJSONObject("referenciasGondolaTamanho"),
      chavesReferenciaEstrita(nome,marca,
        Logica.saborProduto(nome,marca)),tamanhoChave); }
  /** Referencia da conferencia vem de COMPRA ATIVA ANTERIOR de
      verdade, nunca do mapa solto: apos o reset o mapa antigo
      ressuscitou e novembro comparou com dezembro (video
      17/12/2026, leite "pagou 0,30 a mais"). Mesma nota/hash e
      compra da mesma data ou futura nunca sao referencia. */
  public long referenciaAnteriorNaNota(JSONObject nota,String nome,
      String marca,String tamanhoChave,String ean,String codigoNota,
      boolean gondola){
    if(nota==null)return 0;
    long dataNota=nota.optLong("data");
    String hashNota=nota.optString("chaveHash","");
    String idNota=nota.optString("id","");
    JSONArray h=historicoVisivel();
    List<JSONObject> ordem=new ArrayList<>();
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k);
      if(r!=null)ordem.add(r); }
    Collections.sort(ordem,(a,b)->Long.compare(
      b.optLong("data"),a.optLong("data")));
    String tipoAlvo=Logica.semAcento(Logica.tipoProduto(nome,marca));
    String marcaAlvo=Logica.semAcento(Logica.marcaPadrao(marca));
    String saborAlvo=Logica.semAcento(Logica.saborProduto(nome,marca));
    String eanAlvo=Logica.soDigitos(ean);
    for(JSONObject r:ordem){
      if(dataNota>0&&r.optLong("data")>=dataNota)continue;
      if(!hashNota.isEmpty()&&hashNota.equals(r.optString("chaveHash","")))
        continue;
      if(!idNota.isEmpty()&&idNota.equals(r.optString("id","")))
        continue;
      JSONArray its=r.optJSONArray("itens"); if(its==null)continue;
      for(int k=0;k<its.length();k++){ JSONObject it=its.optJSONObject(k);
        if(it==null||itemPorPeso(it))continue;
        long preco=gondola?it.optLong("precoGondolaCentavos")
          :precoPagoUnit(it);
        if(preco<=0)continue;
        String eanItem=Logica.soDigitos(it.optString("codigoBarras",""));
        boolean mesmoEan=Logica.eanValido(eanAlvo)
          &&eanAlvo.equals(eanItem);
        boolean mesmoCodigo=codigoNota!=null&&!codigoNota.isEmpty()
          &&codigoNota.equals(it.optString("codigoNota",""));
        if(!mesmoEan&&!mesmoCodigo){
          String nomeItem=nomeExibicao(it);
          String marcaItem=marcaExibicao(it);
          if(!tipoAlvo.equals(Logica.semAcento(
              Logica.tipoProduto(nomeItem,marcaItem))))continue;
          if(!marcaAlvo.equals(Logica.semAcento(
              Logica.marcaPadrao(marcaItem))))continue;
          String saborItem=saborItem(it);
          if(saborItem.isEmpty())
            saborItem=Logica.saborProduto(nomeItem,marcaItem);
          if(!saborAlvo.equals(Logica.semAcento(saborItem)))continue;
          String tamItem=tamanhoItem(it)[3];
          if(tamanhoChave!=null&&!tamanhoChave.isEmpty()
              &&tamItem!=null&&!tamItem.isEmpty()
              &&!Logica.mesmoTamanhoChave(tamanhoChave,tamItem))
            continue;
        }
        return preco; } }
    return 0; }
  /** Sem compra ativa, referencia solta e lixo pre-reset: limpa. */
  public int limparReferenciasOrfas(){
    if(historicoVisivel().length()>0)return 0;
    int mudados=0;
    try{ for(String chave:new String[]{"referencias",
        "referenciasTamanho","referenciasGondola",
        "referenciasGondolaTamanho"}){
      JSONObject refs=raiz.optJSONObject(chave);
      if(refs!=null&&refs.keys().hasNext())mudados++;
      raiz.put(chave,new JSONObject()); } }
    catch(Exception e){}
    return mudados; }
  void gravarReferenciaGondola(String nome,String marca,long preco){
    gravarReferenciaGondola(nome,marca,preco,""); }
  void gravarReferenciaGondola(String nome,String marca,long preco,
      String tamanhoChave){
    if(preco<=0)return;
    try{ JSONObject refs=raiz.optJSONObject("referenciasGondola");
      if(refs==null){ refs=new JSONObject();
        raiz.put("referenciasGondola",refs); }
      String saborRef=Logica.saborProduto(nome,marca);
      String[] chavesRef=chavesReferencia(nome,marca,saborRef);
      int limiteRef=saborRef.isEmpty()?chavesRef.length:chavesRef.length/2;
      for(int ci=0;ci<limiteRef;ci++){ String chave=chavesRef[ci];
        refs.put(chave,preco);
        if(tamanhoChave!=null&&!tamanhoChave.isEmpty()){
          refs.put(chave+"|"+tamanhoChave,preco);
          JSONObject tams=raiz.optJSONObject("referenciasGondolaTamanho");
          if(tams==null){ tams=new JSONObject();
            raiz.put("referenciasGondolaTamanho",tams); }
          tams.put(chave,tamanhoChave); } }
    }catch(Exception e){} }
  /** Comparativo pago x pago anterior dos itens comprados, calculado
      ANTES de gravar as referencias novas: {diferencaCentavos, itens}.
      Diferenca positiva = pagou a mais que na compra anterior. */
  public long[] comparativoPago(JSONArray comprados){
    long dif=0; int itens=0;
    if(comprados!=null)for(int k=0;k<comprados.length();k++){
      JSONObject it=comprados.optJSONObject(k);
      if(it==null||itemPorPeso(it))continue;
      long pago=precoPagoUnit(it); if(pago<=0)continue;
      long ref=referenciaPagoAnterior(nomeExibicao(it),marcaDoItem(it),
        tamanhoItem(it)[3],it.optString("codigoBarras",""));
      if(ref<=0)continue;
      dif+=(pago-ref)*Math.max(1,it.optInt("qtd",1)); itens++; }
    return new long[]{dif,itens}; }
  /** Coracao do app (Su): conferir gondola ditada x valor PAGO na nota.
      Pagou a mais que a gondola = alerta pra voltar e reclamar no
      mercado; a menos = desconto a favor. Tolerancia de 1 centavo por
      unidade (arredondamento); item por peso fica fora (balanca varia).
      Retorna {totalAMaisCentavos,totalAMenosCentavos} e preenche as
      linhas de divergencia quando a lista nao e nula. */
  public static long[] divergenciasGondola(JSONArray comprados,
      List<String> linhasAMais,List<String> linhasAMenos){
    long aMais=0,aMenos=0;
    if(comprados!=null)for(int k=0;k<comprados.length();k++){
      JSONObject it=comprados.optJSONObject(k);
      if(it==null||itemPorPeso(it))continue;
      long gondola=it.optLong("precoGondolaCentavos");
      long pago=precoPagoUnit(it);
      if(gondola<=0||pago<=0)continue;
      int qtd=Math.max(1,it.optInt("qtd",1));
      long difUnit=pago-gondola;
      if(Math.abs(difUnit)<=1)continue;
      String linha=rotuloItem(it)+": gôndola "+Logica.fmt(gondola)
        +" · nota "+Logica.fmt(pago)
        +(qtd>1?" · "+qtd+"x":"");
      if(difUnit>0){ aMais+=difUnit*qtd;
        if(linhasAMais!=null)linhasAMais.add("⚠️ Você pagou "
          +Logica.fmt(difUnit*qtd)+" a mais no "+linha); }
      else { aMenos+=-difUnit*qtd;
        if(linhasAMenos!=null)linhasAMenos.add("▼ Pagou "
          +Logica.fmt(-difUnit*qtd)+" a menos no "+linha); } }
    return new long[]{aMais,aMenos}; }
  /** Texto do alerta gondola x nota de uma compra arquivada ("" sem). */
  public static String textoAlertaGondola(JSONObject reg){
    if(reg==null)return "";
    List<String> mais=new ArrayList<>(),menos=new ArrayList<>();
    long[] d=divergenciasGondola(reg.optJSONArray("itens"),mais,menos);
    if(d[0]<=0&&d[1]<=0)return "";
    StringBuilder sb=new StringBuilder();
    if(d[0]>0){ sb.append("Su, você pagou ").append(Logica.fmt(d[0]))
        .append(" a mais que a gôndola:\n");
      for(String l:mais)sb.append(l).append("\n");
      sb.append("Vale voltar e reclamar no mercado.\n"); }
    if(d[1]>0){ if(sb.length()>0)sb.append("\n");
      sb.append("A menos que a gôndola (desconto a seu favor): ")
        .append(Logica.fmt(d[1])).append("\n");
      for(String l:menos)sb.append(l).append("\n"); }
    return sb.toString().trim(); }
  void gravarReferencia(String nome,String marca,long preco){
    gravarReferencia(nome,marca,preco,"",""); }
  public void gravarReferencia(String nome,String marca,long preco,
      String tamanhoChave){
    gravarReferencia(nome,marca,preco,tamanhoChave,""); }
  /** Grava a referencia do tipo (qualquer marca le), da marca, do
      tamanho e do EAN; chaves legadas pelo nome continuam lendo. */
  public void gravarReferencia(String nome,String marca,long preco,
      String tamanhoChave,String ean){
    JSONObject refs=raiz.optJSONObject("referencias");
    if(refs==null||preco<=0)return;
    try{ String saborRef=Logica.saborProduto(nome,marca);
      String[] chavesRef=chavesReferencia(nome,marca,saborRef);
      int limiteRef=saborRef.isEmpty()?chavesRef.length:chavesRef.length/2;
      for(int ci=0;ci<limiteRef;ci++){ String chave=chavesRef[ci];
        refs.put(chave,preco);
        if(tamanhoChave!=null&&!tamanhoChave.isEmpty()){
          refs.put(chave+"|"+tamanhoChave,preco);
          JSONObject tams=raiz.optJSONObject("referenciasTamanho");
          if(tams==null){ tams=new JSONObject();
            raiz.put("referenciasTamanho",tams); }
          tams.put(chave,tamanhoChave); } }
      String codigo=Logica.soDigitos(ean);
      if(Logica.eanValido(codigo))refs.put("ean:"+codigo,preco);
    }catch(Exception e){} }
  /** Valor pra confirmar antes de salvar estoque: falado manda; sem
      fala, so historico/referencia da MESMA marca; marca vazia nao
      herda preco de outra marca (Su 17/12/2026: perguntar marca e
      valor antes de salvar, sem inventar). */
  public long valorEstoqueParaConfirmar(String nome,String marca,
      long valorFalado){
    if(valorFalado>0)return valorFalado;
    String m=Logica.marcaPadrao(marca);
    if(m.isEmpty())return 0;
    return Math.max(0,referenciaPagoAnterior(nome,m)); }
  /** Cadastra valor pago/cada informado na confirmacao do estoque.
      Valor vazio/zero nao apaga referencia antiga nem inventa preco. */
  public void registrarValorEstoque(String nome,String marca,long valor,
      String tamanho){
    if(valor<=0)return;
    String m=Logica.marcaPadrao(marca);
    String[] tam=Logica.tamanhoEmbalagem(tamanho==null?"":tamanho);
    gravarReferencia(nome,m,valor,Logica.tamanhoConhecido(tam)?tam[3]:"");
    JSONObject i=acharEstoque(nome);
    if(i==null)return;
    try{
      JSONObject v=acharVarianteEstoque(i,m,Logica.saborProduto(nome,m));
      if(v==null)v=acharVarianteEstoque(i,m,null);
      if(v!=null){ v.put("precoReferenciaCentavos",valor);
        if(Logica.tamanhoConhecido(tam)
            &&v.optString("tamanhoEmbalagem","").isEmpty())
          v.put("tamanhoEmbalagem",tam[2]);
        v.put("atualizadoEm",System.currentTimeMillis()); }
      if(m.isEmpty()||Logica.semAcento(m).equals(
          Logica.semAcento(marcaPreferida(i))))
        i.put("precoReferenciaCentavos",valor);
      i.put("atualizadoEm",System.currentTimeMillis());
    }catch(Exception e){}
    tocar(); }
  /** Marcas ja compradas deste item (historico) + preferida da lista/estoque. */
  public List<String> marcasDoItem(String nome){
    Map<String,String> marcas=new LinkedHashMap<>();
    JSONObject daLista=acharItemExato(nome);
    if(daLista!=null&&!marcaPreferida(daLista).isEmpty())
      marcas.put(Logica.semAcento(marcaPreferida(daLista)),marcaPreferida(daLista));
    JSONObject est=acharEstoque(nome);
    if(est!=null&&!marcaPreferida(est).isEmpty())
      marcas.putIfAbsent(Logica.semAcento(marcaPreferida(est)),marcaPreferida(est));
    if(est!=null){ JSONArray vs=variantesEstoque(est);
      for(int k=0;k<vs.length();k++){ JSONObject v=vs.optJSONObject(k);
        if(v==null||v.optBoolean("excluido"))continue;
        String mv=Logica.marcaPadrao(v.optString("marca",""));
        if(!mv.isEmpty())marcas.putIfAbsent(Logica.semAcento(mv),mv); } }
    JSONArray h=historicoVisivel();
    for(int k=h.length()-1;k>=0;k--){ JSONObject r=h.optJSONObject(k);
      if(r==null||r.optJSONArray("itens")==null)continue;
      JSONArray its=r.optJSONArray("itens");
      for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
        if(it==null)continue;
        String tipoIt=Logica.semAcento(
          nomeDoTipo(nomeExibicao(it),marcaExibicao(it)));
        if(!tipoIt.equals(Logica.semAcento(nomeDoTipo(nome,""))))continue;
        String m=marcaDoItem(it);
        if(m.isEmpty())m=Logica.itemMarcaDaNota(it.optString("nome"))[1];
        if(!m.isEmpty())marcas.putIfAbsent(Logica.semAcento(m),m); } }
    return new ArrayList<>(marcas.values()); }
  /** Autocomplete ao digitar o nome (Su 17/12/2026: "quando eu
      comecar a preencher o nome ja aparece o item??"): sugere do
      estoque, das listas e do historico das notas, com marca e
      tamanho quando houver. So sugere — tocar preenche o formulario,
      nada salva sozinho. Mesmo tipo+marca+tamanho nao duplica. */
  /** Catalogo proprio da Su (print 17/12/2026): UMA linha por
      TIPO+TAMANHO, tamanho discriminado (Margarina 500 g e
      Margarina 1 kg sao duas linhas), marca NAO repete nem
      separa (Leite Assai Chef 1 L + Leite Lider 1 L = Leite 1 L
      uma vez so). Sabor/fragrancia tambem nao separam aqui.
      Sem tamanho conhecido funde na linha com tamanho do mesmo
      tipo; tipo sem nenhum tamanho fica uma linha sem tamanho.
      Fontes: estoque (variantes pelo tamanho), listas e
      historico dela. Sem catalogo de fora. */
  public List<JSONObject> catalogoItens(){
    List<JSONObject> candidatos=new ArrayList<>();
    // fonte: 0 estoque, 1 listas, 2 historico (prioridade no empate)
    // segundo parametro: {fonte, tamanhoTexto ou null}
    java.util.function.BiConsumer<JSONObject,String[]> juntarCat=(i,extra)->{
      if(i==null||i.optBoolean("excluido"))return;
      String nome=Logica.tipoProduto(nomeExibicao(i),marcaExibicao(i));
      if(nome.isEmpty())nome=Logica.nomeCanonico(nomeExibicao(i));
      if(nome.isEmpty())return;
      String[] tam=extra[1]==null?new String[]{"","","",""}
        :Logica.tamanhoEmbalagem(extra[1]);
      if(!Logica.tamanhoConhecido(tam))tam=tamanhoItem(i);
      JSONObject cand=new JSONObject();
      try{
        cand.put("nome",nome);
        cand.put("marca",""); cand.put("sabor","");
        cand.put("tamanho",Logica.tamanhoConhecido(tam)?tam[2]:"");
        cand.put("_tamChave",Logica.tamanhoConhecido(tam)?tam[3]:"");
        cand.put("_tamDim",Logica.tamanhoConhecido(tam)?tam[0]:"");
        cand.put("_tamBase",Logica.tamanhoConhecido(tam)?tam[1]:"");
        String cat=i.optString("categoria","");
        String sugeridaCat=Logica.categoriaSugerida(nome);
        cand.put("categoria",!"Outros".equals(sugeridaCat)
          ?sugeridaCat:(cat.isEmpty()?sugeridaCat:cat));
        cand.put("unidade",Logica.unidadeValida(i.optString("unidade","")));
        cand.put("_fonteCat",Integer.parseInt(extra[0]));
      }catch(Exception e){}
      candidatos.add(cand); };
    JSONArray est=estoque();
    for(int k=0;k<est.length();k++){ JSONObject i=est.optJSONObject(k);
      if(i==null||i.optBoolean("excluido"))continue;
      JSONArray vs=i.optJSONArray("variantes");
      boolean alguma=false;
      if(vs!=null)for(int j=0;j<vs.length();j++){
        JSONObject v=vs.optJSONObject(j);
        if(v==null||v.optBoolean("excluido"))continue;
        alguma=true;
        juntarCat.accept(i,new String[]{"0",
          v.optString("tamanhoEmbalagem","")}); }
      if(!alguma)juntarCat.accept(i,new String[]{"0",null}); }
    for(JSONArray arr:new JSONArray[]{itens(),faltas()})
      for(int k=0;k<arr.length();k++)
        juntarCat.accept(arr.optJSONObject(k),new String[]{"1",null});
    JSONArray h=historicoVisivel();
    for(int k=h.length()-1;k>=0;k--){ JSONObject r=h.optJSONObject(k);
      if(r==null||r.optJSONArray("itens")==null)continue;
      JSONArray its=r.optJSONArray("itens");
      for(int j=0;j<its.length();j++)
        juntarCat.accept(its.optJSONObject(j),new String[]{"2",null}); }
    // com tamanho primeiro (rotulo completo vence o "emb" solto),
    // sem tamanho por ultimo: ele funde na linha com tamanho
    candidatos.sort((a,b)->{
      int ct=Integer.compare(
        a.optString("_tamChave","").isEmpty()?1:0,
        b.optString("_tamChave","").isEmpty()?1:0);
      if(ct!=0)return ct;
      int ce=Integer.compare(
        "emb".equals(a.optString("_tamDim",""))?1:0,
        "emb".equals(b.optString("_tamDim",""))?1:0);
      if(ce!=0)return ce;
      int cf=Integer.compare(a.optInt("_fonteCat",9),
        b.optInt("_fonteCat",9));
      if(cf!=0)return cf;
      int cc=Integer.compare(
        "Outros".equals(a.optString("categoria","Outros"))?1:0,
        "Outros".equals(b.optString("categoria","Outros"))?1:0);
      if(cc!=0)return cc;
      int cu=Integer.compare(
        "un".equals(a.optString("unidade","un"))?1:0,
        "un".equals(b.optString("unidade","un"))?1:0);
      if(cu!=0)return cu;
      return Integer.compare(a.optString("nome","").length(),
        b.optString("nome","").length()); });
    List<JSONObject> out=new ArrayList<>();
    for(JSONObject cand:candidatos){
      String chave=tipoCatalogo(cand);
      if(chave.isEmpty())continue;
      String tamCand=cand.optString("_tamChave","");
      JSONObject igual=null,mesmoTipo=null;
      for(JSONObject atual:out){
        if(!chave.equals(tipoCatalogo(atual)))continue;
        if(mesmoTipo==null)mesmoTipo=atual;
        String tamAtual=atual.optString("_tamChave","");
        if(tamCand.isEmpty()&&tamAtual.isEmpty()){ igual=atual; break; }
        if(Logica.mesmoTamanhoChave(tamAtual,tamCand)){ igual=atual; break; } }
      if(igual!=null)completarCatalogo(igual,cand);
      else if(tamCand.isEmpty()&&mesmoTipo!=null)
        completarCatalogo(mesmoTipo,cand); // sem tamanho nao duplica
      else out.add(cand); }
    for(JSONObject cand:out){
      cand.remove("_fonteCat"); cand.remove("_tamChave");
      cand.remove("_tamDim"); cand.remove("_tamBase"); }
    out.sort((a,b)->{
      int ca=ordemCategoria(a.optString("categoria","Outros"));
      int cb=ordemCategoria(b.optString("categoria","Outros"));
      if(ca!=cb)return Integer.compare(ca,cb);
      int cn=Logica.semAcento(a.optString("nome"))
        .compareTo(Logica.semAcento(b.optString("nome")));
      if(cn!=0)return cn;
      String[] ta=Logica.tamanhoEmbalagem(a.optString("tamanho",""));
      String[] tb=Logica.tamanhoEmbalagem(b.optString("tamanho",""));
      long ba=Logica.tamanhoConhecido(ta)?Long.parseLong(ta[1]):-1;
      long bb=Logica.tamanhoConhecido(tb)?Long.parseLong(tb[1]):-1;
      if(ba!=bb)return Long.compare(ba,bb);
      return a.optString("tamanho","").compareTo(b.optString("tamanho","")); });
    return out; }
  static String tipoCatalogo(JSONObject c){
    return Logica.chaveTipoProduto(c.optString("nome",""),""); }
  static void completarCatalogo(JSONObject atual,JSONObject cand){
    try{
      if("Outros".equals(atual.optString("categoria","Outros"))
          &&!"Outros".equals(cand.optString("categoria","Outros")))
        atual.put("categoria",cand.optString("categoria",""));
      if("un".equals(atual.optString("unidade","un"))
          &&!"un".equals(cand.optString("unidade","un")))
        atual.put("unidade",cand.optString("unidade","un"));
      // rotulo completo vence o numero solto ("500 g", nao "500")
      if("emb".equals(atual.optString("_tamDim",""))
          &&!"emb".equals(cand.optString("_tamDim",""))
          &&!cand.optString("tamanho","").isEmpty()){
        atual.put("tamanho",cand.optString("tamanho",""));
        atual.put("_tamChave",cand.optString("_tamChave",""));
        atual.put("_tamDim",cand.optString("_tamDim",""));
        atual.put("_tamBase",cand.optString("_tamBase","")); }
      // nome mais curto vence (Leite, nao Leite integral; Acucar,
      // nao Acucar refinado) quando a chave do tipo e a mesma
      String nomeAtual=atual.optString("nome","");
      String nomeCand=cand.optString("nome","");
      if(!nomeCand.isEmpty()&&(nomeAtual.isEmpty()
          ||nomeCand.split(" ").length<nomeAtual.split(" ").length))
        atual.put("nome",nomeCand);
    }catch(Exception e){} }
  public List<JSONObject> sugestoesAutocomplete(String consulta){
    String q=Logica.semAcento(Logica.interpretarAdicaoRapida(
      consulta==null?"":consulta)[0]).trim();
    List<JSONObject> out=new ArrayList<>();
    if(q.length()<2)return out;
    Map<String,JSONObject> porChave=new LinkedHashMap<>();
    Map<String,Integer> pontos=new HashMap<>();
    // fonte: 0 estoque, 1 listas, 2 historico, 3 receitas
    java.util.function.BiConsumer<JSONObject,Integer> juntar=(cand,fonte)->{
      String nome=cand.optString("nome","");
      if(nome.isEmpty())return;
      String nomeNorm=Logica.semAcento(nome);
      String marcaNorm=Logica.semAcento(cand.optString("marca",""));
      int ponto;
      if(nomeNorm.startsWith(q))ponto=0;
      else if((" "+nomeNorm).contains(" "+q))ponto=1;
      else if(nomeNorm.contains(q))ponto=2;
      else if(marcaNorm.startsWith(q)||marcaNorm.contains(q))ponto=3;
      else return;
      ponto=ponto*10+fonte;
      String chave=nomeNorm+"|"+marcaNorm+"|"
        +Logica.semAcento(cand.optString("tamanho",""))+"|"
        +Logica.semAcento(cand.optString("sabor",""))+"|"
        +Logica.semAcento(cand.optString("fragrancia",""));
      JSONObject atual=porChave.get(chave);
      if(atual==null){ porChave.put(chave,cand); pontos.put(chave,ponto); }
      else {
        // completa o que faltar (tamanho/valor/categoria) sem trocar
        // a fonte melhor; historico recente traz valor/tamanho
        try{
          for(String campo:new String[]{"tamanho","categoria","sabor",
              "fragrancia","codigoBarras"})
            if(atual.optString(campo,"").isEmpty()
                &&!cand.optString(campo,"").isEmpty())
              atual.put(campo,cand.optString(campo,""));
          if(atual.optLong("valorCentavos")<=0
              &&cand.optLong("valorCentavos")>0)
            atual.put("valorCentavos",cand.optLong("valorCentavos"));
        }catch(Exception e){}
        if(ponto<pontos.get(chave))pontos.put(chave,ponto);
      } };
    java.util.function.Function<JSONObject,JSONObject> base=(i)->{
      JSONObject cand=new JSONObject();
      try{
        String nome=Logica.nomeCanonico(nomeExibicao(i));
        String sabor=saborItem(i), frag=fragranciaItem(i);
        // nomeExibicao cola o sabor no fim; no formulario o sabor
        // vai no campo dele, sem duplicar no nome
        if(!sabor.isEmpty()&&Logica.semAcento(nome).endsWith(
            " "+Logica.semAcento(sabor)))
          nome=nome.substring(0,nome.length()-sabor.length()).trim();
        cand.put("nome",nome);
        cand.put("marca",marcaExibicao(i));
        cand.put("tamanho",rotuloTamanhoItem(i));
        String cat=i.optString("categoria","");
        String sugeridaCat=Logica.categoriaSugerida(nome);
        cand.put("categoria",!"Outros".equals(sugeridaCat)
          ?sugeridaCat:(cat.isEmpty()?sugeridaCat:cat));
        cand.put("sabor",frag.isEmpty()?sabor:"");
        cand.put("fragrancia",frag);
        cand.put("codigoBarras",eanValidoItem(i));
        cand.put("valorCentavos",itemPorPeso(i)?0:precoPagoUnit(i));
      }catch(Exception e){}
      return cand; };
    JSONArray est=estoque();
    for(int k=0;k<est.length();k++){ JSONObject i=est.optJSONObject(k);
      if(i==null||i.optBoolean("excluido"))continue;
      JSONArray vs=i.optJSONArray("variantes");
      boolean alguma=false;
      if(vs!=null)for(int j=0;j<vs.length();j++){
        JSONObject v=vs.optJSONObject(j);
        if(v==null||v.optBoolean("excluido"))continue;
        alguma=true;
        JSONObject cand=base.apply(i);
        try{
          String mv=Logica.marcaPadrao(v.optString("marca",""));
          if(!mv.isEmpty())cand.put("marca",mv);
          String tv=v.optString("tamanhoEmbalagem","");
          if(!tv.isEmpty())cand.put("tamanho",tv);
          String sv=v.optString("sabor","");
          if(sv.isEmpty())sv=v.optString("fragrancia","");
          if(!sv.isEmpty()){
            if(Logica.ehPerfumado(cand.optString("nome"),
                cand.optString("marca"))){
              cand.put("fragrancia",sv); cand.put("sabor",""); }
            else cand.put("sabor",sv); }
          String ev=eanValidoItem(v);
          if(!ev.isEmpty())cand.put("codigoBarras",ev);
          long vv=v.optLong("precoReferenciaCentavos");
          if(vv>0)cand.put("valorCentavos",vv);
        }catch(Exception e){}
        juntar.accept(cand,0); }
      if(!alguma)juntar.accept(base.apply(i),0); }
    for(JSONArray arr:new JSONArray[]{itens(),faltas()})
      for(int k=0;k<arr.length();k++){ JSONObject i=arr.optJSONObject(k);
        if(i!=null&&!i.optBoolean("excluido"))juntar.accept(base.apply(i),1); }
    JSONArray h=historicoVisivel();
    for(int k=h.length()-1;k>=0;k--){ JSONObject r=h.optJSONObject(k);
      if(r==null||r.optJSONArray("itens")==null)continue;
      JSONArray its=r.optJSONArray("itens");
      for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
        if(it!=null&&!it.optBoolean("excluido"))
          juntar.accept(base.apply(it),2); } }
    JSONArray recs=receitas();
    for(int k=0;k<recs.length();k++){ JSONObject rec=recs.optJSONObject(k);
      if(rec==null||rec.optBoolean("excluido")
          ||rec.optJSONArray("ingredientes")==null)continue;
      JSONArray ings=rec.optJSONArray("ingredientes");
      for(int j=0;j<ings.length();j++){ JSONObject ing=ings.optJSONObject(j);
        if(ing!=null)juntar.accept(base.apply(ing),3); } }
    // sugestao generica (receita/lista sem marca ou sem tamanho)
    // nao duplica o tipo quando ja existe a mesma com marca/tamanho
    List<String> genericas=new ArrayList<>();
    for(Map.Entry<String,JSONObject> en:porChave.entrySet()){
      JSONObject cand=en.getValue();
      boolean semMarca=cand.optString("marca","").isEmpty();
      boolean semTamanho=cand.optString("tamanho","").isEmpty();
      if(!semMarca&&!semTamanho)continue;
      for(Map.Entry<String,JSONObject> outra:porChave.entrySet()){
        if(outra.getKey().equals(en.getKey()))continue;
        JSONObject o=outra.getValue();
        if(!Logica.semAcento(o.optString("nome","")).equals(
            Logica.semAcento(cand.optString("nome",""))))continue;
        if(!Logica.semAcento(o.optString("sabor","")).equals(
            Logica.semAcento(cand.optString("sabor",""))))continue;
        if(!Logica.semAcento(o.optString("fragrancia","")).equals(
            Logica.semAcento(cand.optString("fragrancia",""))))continue;
        boolean marcaOk=semMarca
          ?!o.optString("marca","").isEmpty()
          :Logica.semAcento(o.optString("marca","")).equals(
            Logica.semAcento(cand.optString("marca","")));
        boolean tamanhoOk=semTamanho
          ?!o.optString("tamanho","").isEmpty()
          :Logica.semAcento(o.optString("tamanho","")).equals(
            Logica.semAcento(cand.optString("tamanho","")));
        if(marcaOk&&tamanhoOk){ genericas.add(en.getKey()); break; } } }
    for(String chave:genericas){ porChave.remove(chave); pontos.remove(chave); }
    List<Map.Entry<String,JSONObject>> ordenado=
      new ArrayList<>(porChave.entrySet());
    ordenado.sort((a,b)->{
      int c=Integer.compare(pontos.get(a.getKey()),pontos.get(b.getKey()));
      if(c!=0)return c;
      return Logica.semAcento(a.getValue().optString("nome"))
        .compareTo(Logica.semAcento(b.getValue().optString("nome"))); });
    for(Map.Entry<String,JSONObject> en:ordenado){
      if(out.size()>=6)break;
      JSONObject cand=en.getValue();
      try{
        StringBuilder rot=new StringBuilder();
        rot.append(Logica.emojiItem(cand.optString("nome"),
          cand.optString("categoria","Outros"))).append("  ")
          .append(cand.optString("nome"));
        if(!cand.optString("marca","").isEmpty())
          rot.append(" · ").append(cand.optString("marca"));
        String variante=!cand.optString("fragrancia","").isEmpty()
          ?cand.optString("fragrancia"):cand.optString("sabor","");
        if(!variante.isEmpty())rot.append(" · ").append(variante);
        if(!cand.optString("tamanho","").isEmpty())
          rot.append(" · ").append(cand.optString("tamanho"));
        cand.put("rotulo",rot.toString());
      }catch(Exception e){}
      out.add(cand); }
    return out; }
  static long precoDoItemHistorico(JSONObject it){
    long preco=it.optLong("precoCentavos");
    if(preco<=0&&it.optInt("qtd",1)>0&&!it.isNull("totalCentavos"))
      preco=Math.round((double)it.optLong("totalCentavos")/it.optInt("qtd",1));
    return preco; }
  /** Serie mes a mes do item NESTA marca ("" = sem marca registrada):
      [{mes,precoCentavos,data,local,marca}] ordenada. */
  public List<JSONObject> seriePrecos(String nome,String marca){
    return seriePrecosTipo(nome,marca,false); }
  /** Serie da GONDOLA (preco da prateleira ditado/etiquetado),
      separada da serie paga: gondola compara com gondola, pago
      com pago, nunca mistura (regra central do app). */
  public List<JSONObject> seriePrecosGondola(String nome,String marca){
    return seriePrecosTipo(nome,marca,true); }
  List<JSONObject> seriePrecosTipo(String nome,String marca,
      boolean gondola){
    TreeMap<String,JSONObject> porMes=new TreeMap<>();
    String alvo=Logica.semAcento(nomeDoTipo(nome,marca));
    String saborAlvo=Logica.saborProduto(nome,marca);
    String marcaAlvo=Logica.semAcento(Logica.marcaPadrao(marca));
    JSONArray h=historicoVisivel(); Calendar cal=Calendar.getInstance();
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k);
      if(r==null||r.optJSONArray("itens")==null)continue;
      JSONArray its=r.optJSONArray("itens");
      for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
        if(it==null)continue;
        String tipoIt=Logica.semAcento(
          nomeDoTipo(nomeExibicao(it),marcaExibicao(it)));
        if(!tipoIt.equals(alvo))continue;
        String saborIt=saborItem(it);
        if(saborIt.isEmpty())
          saborIt=Logica.saborProduto(nomeExibicao(it),marcaExibicao(it));
        // suco em po: serie e do sabor; sem sabor no pedido, so
        // pontos sem sabor (nao mistura limao com uva)
        if(!Logica.semAcento(saborIt).equals(Logica.semAcento(saborAlvo))
            &&(alvo.equals("suco em po")||!saborAlvo.isEmpty()))continue;
        if(!Logica.semAcento(marcaExibicao(it)).equals(marcaAlvo))continue;
        long preco=gondola?it.optLong("precoGondolaCentavos")
          :precoPagoUnit(it); if(preco<=0)continue;
        cal.setTimeInMillis(r.optLong("data"));
        String mes=String.format(Locale.ROOT,"%04d-%02d",
          cal.get(Calendar.YEAR),cal.get(Calendar.MONTH)+1);
        String chave=mes+"|"+tamanhoItem(it)[3];
        JSONObject atual=porMes.get(chave);
        if(atual==null||r.optLong("data")>=atual.optLong("data")){
          JSONObject ponto=new JSONObject();
          try{ ponto.put("mes",mes); ponto.put("precoCentavos",preco);
            ponto.put("data",r.optLong("data"));
            ponto.put("local",localDoRegistro(r));
            ponto.put("marca",marcaDoItem(it));
            ponto.put("tipo",tipoCompra(r));
            ponto.put("classe",classeItem(it));
            ponto.put("infiltrado",it.optBoolean("infiltrado"));
            ponto.put("origem",it.optString("origem",""));
            ponto.put("precoCheioCentavos",precoDoItemHistorico(it));
            ponto.put("precoGondolaCentavos",it.optLong("precoGondolaCentavos"));
            ponto.put("descontoCentavos",gondola?0:descontoItem(it));
            String[] tam=tamanhoItem(it);
            ponto.put("tamanho",Logica.tamanhoConhecido(tam)
              &&!"emb".equals(tam[0])?tam[2]:"");
            ponto.put("tamanhoChave",tam[3]);
            ponto.put("sabor",saborIt);
            ponto.put("fragrancia",fragranciaItem(it));
            ponto.put("codigoNota",it.optString("codigoNota",""));
            ponto.put("codigoBarras",it.optString("codigoBarras",""));
            ponto.put("porPeso",itemPorPeso(it));
          }catch(Exception e){}
          porMes.put(chave,ponto); } } }
    // tamanho conhecido de um lado herda pro outro (Su 16/12/2026:
    // Cafe Caboclo nov "pouch 500" x dez sem tamanho, mesmo codigo da
    // nota = mesmo produto; menor preco e UM so, nao duplicado)
    List<JSONObject> pontos=new ArrayList<>(porMes.values());
    Set<String> conhecidos=new LinkedHashSet<>();
    for(JSONObject ponto:pontos){
      String chaveTam=ponto.optString("tamanhoChave","");
      if(!chaveTam.isEmpty())conhecidos.add(chaveTam); }
    Map<String,String> canonica=new HashMap<>();
    for(String chaveTam:conhecidos){
      if(chaveTam.startsWith("emb:")){
        Set<String> cand=new LinkedHashSet<>();
        for(String k:conhecidos)
          if(!k.equals(chaveTam)&&!k.startsWith("emb:")
              &&Logica.mesmoTamanhoChave(k,chaveTam))cand.add(k);
        canonica.put(chaveTam,cand.size()==1
          ?cand.iterator().next():chaveTam); }
      else canonica.put(chaveTam,chaveTam); }
    Map<String,Set<String>> porCodigo=new HashMap<>();
    Map<String,String> rotulos=new HashMap<>();
    for(JSONObject ponto:pontos){
      String chaveTam=ponto.optString("tamanhoChave","");
      if(chaveTam.isEmpty())continue;
      String codigo=ponto.optString("codigoNota","");
      if(codigo.isEmpty()&&Logica.eanValido(ponto.optString("codigoBarras","")))
        codigo="ean:"+Logica.soDigitos(ponto.optString("codigoBarras",""));
      if(!codigo.isEmpty()){
        Set<String> conj=porCodigo.get(codigo);
        if(conj==null){ conj=new LinkedHashSet<>();
          porCodigo.put(codigo,conj); }
        conj.add(canonica.get(chaveTam)); }
      String rotulo=ponto.optString("tamanho","");
      if(!rotulo.isEmpty()&&!rotulos.containsKey(canonica.get(chaveTam)))
        rotulos.put(canonica.get(chaveTam),rotulo); }
    TreeMap<String,JSONObject> normalizado=new TreeMap<>();
    for(JSONObject ponto:pontos){
      String chaveTam=ponto.optString("tamanhoChave","");
      String tamChave=chaveTam.isEmpty()?"":canonica.get(chaveTam);
      if(tamChave.isEmpty()){
        String codPonto=ponto.optString("codigoNota","");
        if(codPonto.isEmpty()
            &&Logica.eanValido(ponto.optString("codigoBarras","")))
          codPonto="ean:"+Logica.soDigitos(ponto.optString("codigoBarras",""));
        Set<String> conj=porCodigo.get(codPonto);
        // sem o mesmo codigo da nota, tamanho desconhecido nao inventa
        if(conj!=null&&conj.size()==1)tamChave=conj.iterator().next(); }
      try{ ponto.put("tamanhoChave",tamChave);
        if(ponto.optString("tamanho","").isEmpty()
            &&rotulos.containsKey(tamChave))
          ponto.put("tamanho",rotulos.get(tamChave));
      }catch(Exception e){}
      String chave=ponto.optString("mes")+"|"+tamChave;
      JSONObject atual=normalizado.get(chave);
      if(atual==null||ponto.optLong("data")>=atual.optLong("data"))
        normalizado.put(chave,ponto); }
    return new ArrayList<>(normalizado.values()); }
  /** Comparativo entre marcas NO MESMO TAMANHO (Su 16/12/2026:
      "comparar 500 por 500" — nada de preco por litro; tamanho
      diferente e linha separada, sem delta entre eles).
      [{marca,tamanho,tamanhoChave,ultimoCentavos,...,menorCentavos,...}]
      ordenado por tamanho e ultimo preco. */
  public List<JSONObject> comparativoMarcas(String nome){
    List<JSONObject> out=new ArrayList<>();
    List<String> marcas=marcasDoItem(nome);
    if(!seriePrecos(nome,"").isEmpty())marcas.add("");
    for(String marca:marcas){
      Map<String,List<JSONObject>> porTamanho=new LinkedHashMap<>();
      for(JSONObject p:seriePrecos(nome,marca)){
        String chave=p.optString("tamanhoChave","")+"|"
          +Logica.semAcento(p.optString("sabor",""));
        List<JSONObject> lista=porTamanho.get(chave);
        if(lista==null){ lista=new ArrayList<>(); porTamanho.put(chave,lista); }
        lista.add(p); }
      for(Map.Entry<String,List<JSONObject>> en:porTamanho.entrySet()){
        JSONObject ultimo=en.getValue().get(0), menor=ultimo;
        for(JSONObject p:en.getValue()){
          if(p.optLong("data")>=ultimo.optLong("data"))ultimo=p;
          if(p.optLong("precoCentavos")>0
              &&p.optLong("precoCentavos")<menor.optLong("precoCentavos"))
            menor=p; }
        JSONObject linha=new JSONObject();
        try{ linha.put("marca",marca);
          linha.put("sabor",ultimo.optString("sabor",""));
          linha.put("fragrancia",ultimo.optString("fragrancia",""));
          linha.put("tamanho",ultimo.optString("tamanho",""));
          linha.put("tamanhoChave",ultimo.optString("tamanhoChave",""));
          linha.put("ultimoCentavos",ultimo.optLong("precoCentavos"));
          linha.put("ultimoMes",ultimo.optString("mes"));
          linha.put("ultimoLocal",ultimo.optString("local"));
          linha.put("ultimoTamanho",ultimo.optString("tamanho",""));
          linha.put("menorCentavos",menor.optLong("precoCentavos"));
          linha.put("menorMes",menor.optString("mes"));
          linha.put("menorLocal",menor.optString("local"));
          linha.put("menorTamanho",menor.optString("tamanho",""));
          linha.put("ultimoTipo",ultimo.optString("tipo",TIPO_MENSAL));
          linha.put("menorTipo",menor.optString("tipo",TIPO_MENSAL));
        }catch(Exception e){}
        out.add(linha); } }
    Collections.sort(out,(a,b)->{
      int c=a.optString("tamanhoChave").compareTo(b.optString("tamanhoChave"));
      return c!=0?c:Long.compare(a.optLong("ultimoCentavos"),
        b.optLong("ultimoCentavos")); });
    return out; }

  /** Aba Comparativo (Su 16+17/12/2026, previa aprovada "QUE
      LINDOOOOO"): as DUAS ultimas compras mensais, TIPO+TAMANHO que
      repetiu, mesma marca e tamanho (cafe Caboclo 500 g nao compara
      com cafe Pilao 500 g), preco PAGO cada (desconto entra;
      sem dono nao mexe em item nenhum). So compara MESMO tamanho
      ("vc nao pode fazer comparativo por litro, tem que comparar
      500 por 500"); tamanho diferente ou de um lado so separa, sem
      delta (tamanhosDiferentes), salvo mesmo EAN ou mesmo codigo
      da nota ja existente, que casa e herda o tamanho conhecido.
      Sabor do suco em po separa a linha. Compra mista: so mensal. */
  /** Comparativo por item (previa aprovada 18/12/2026): grupo
      item+marca+tamanho+sabor, linhas mercado/data/preco, gôndola
      e pago em grupos separados (nunca mistura), sem preco por
      litro/kg. So grupo com 2+ linhas comparaveis aparece. */
  public JSONArray comparativoPorItem(){
    Map<String,JSONObject> grupos=new LinkedHashMap<>();
    Map<String,Map<String,JSONObject>> linhasPorGrupo=new LinkedHashMap<>();
    JSONArray h=historicoVisivel();
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k);
      if(r==null||r.optJSONArray("itens")==null)continue;
      String mercado=localDoRegistro(r);
      JSONArray its=r.optJSONArray("itens");
      for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
        if(it==null||it.optBoolean("excluido"))continue;
        String tipo=Logica.tipoProduto(nomeExibicao(it),marcaExibicao(it));
        String marca=marcaExibicao(it);
        String tamanho=tamanhoItem(it)[3];
        String sabor=saborItem(it);
        if(sabor.isEmpty())sabor=Logica.saborProduto(
          nomeExibicao(it),marcaExibicao(it));
        long pago=precoPagoUnit(it);
        long gondola=it.optLong("precoGondolaCentavos");
        String[][] precos={{"pago",String.valueOf(pago)},
          {"gôndola",String.valueOf(gondola)}};
        for(String[] par:precos){
          long preco=Long.parseLong(par[1]);
          if(preco<=0)continue;
          String chave=Logica.semAcento(tipo)+"|"+Logica.semAcento(marca)
            +"|"+Logica.semAcento(tamanho)+"|"+Logica.semAcento(sabor)
            +"|"+par[0];
          JSONObject grupo=grupos.get(chave);
          if(grupo==null){ grupo=new JSONObject();
            try{ grupo.put("nome",tipo); grupo.put("marca",marca);
              grupo.put("tamanho",tamanho); grupo.put("sabor",sabor);
              grupo.put("tipoPreco",par[0]); }catch(Exception e){}
            grupos.put(chave,grupo);
            linhasPorGrupo.put(chave,new LinkedHashMap<>()); }
          String chaveLinha=Logica.semAcento(mercado)+"|"+r.optLong("data");
          JSONObject linha=new JSONObject();
          try{ linha.put("mercado",mercado);
            linha.put("data",r.optLong("data"));
            linha.put("precoCentavos",preco); }catch(Exception e){}
          linhasPorGrupo.get(chave).put(chaveLinha,linha); } } }
    JSONArray out=new JSONArray();
    List<JSONObject> lista=new ArrayList<>();
    for(Map.Entry<String,JSONObject> e:grupos.entrySet()){
      List<JSONObject> linhas=new ArrayList<>(
        linhasPorGrupo.get(e.getKey()).values());
      if(linhas.size()<2)continue;
      linhas.sort((a,b)->{ int c=Long.compare(
          a.optLong("precoCentavos"),b.optLong("precoCentavos"));
        return c!=0?c:Long.compare(b.optLong("data"),a.optLong("data")); });
      JSONArray arr=new JSONArray();
      for(JSONObject l:linhas)arr.put(l);
      try{ e.getValue().put("linhas",arr); }catch(Exception ex){}
      lista.add(e.getValue()); }
    lista.sort((a,b)->Logica.semAcento(a.optString("nome"))
      .compareTo(Logica.semAcento(b.optString("nome"))));
    for(JSONObject g:lista)out.put(g);
    return out; }
  public JSONObject comparativoUltimasMensais(){
    JSONObject out=new JSONObject(); JSONArray linhas=new JSONArray();
    JSONArray separados=new JSONArray();
    try{ out.put("itens",linhas); out.put("tamanhosDiferentes",separados);
      out.put("compras",0); }catch(Exception e){}
    java.util.List<JSONObject> mensais=new ArrayList<>();
    JSONArray h=historicoVisivel();
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k);
      if(r!=null&&r.optJSONArray("itens")!=null
          &&!TIPO_POR_FORA.equals(tipoCompra(r)))mensais.add(r); }
    Collections.sort(mensais,(a,b)->Long.compare(
      a.optLong("data"),b.optLong("data")));
    try{ out.put("compras",mensais.size()); }catch(Exception e){}
    if(mensais.size()<2)return out;
    JSONObject anterior=mensais.get(mensais.size()-2);
    JSONObject atual=mensais.get(mensais.size()-1);
    Calendar cal=Calendar.getInstance();
    try{
      cal.setTimeInMillis(anterior.optLong("data"));
      out.put("mesAnterior",String.format(Locale.ROOT,"%04d-%02d",
        cal.get(Calendar.YEAR),cal.get(Calendar.MONTH)+1));
      cal.setTimeInMillis(atual.optLong("data"));
      out.put("mesAtual",String.format(Locale.ROOT,"%04d-%02d",
        cal.get(Calendar.YEAR),cal.get(Calendar.MONTH)+1));
      out.put("localAnterior",localDoRegistro(anterior));
      out.put("localAtual",localDoRegistro(atual));
      out.put("dataAnterior",anterior.optLong("data"));
      out.put("dataAtual",atual.optLong("data"));
    }catch(Exception e){}
    Map<String,List<JSONObject>> antes=mapaPrecosMensal(anterior);
    Map<String,List<JSONObject>> agora=mapaPrecosMensal(atual);
    // Casar PRIMEIRO pelo EAN/codigo da nota (mesmo codigo = mesmo
    // produto, mesmo que nome/marca/tamanho venham escritos
    // diferente); sem codigo igual, mesmo tipo+sabor+tamanho.
    List<JSONObject> listaAntes=new ArrayList<>(),listaAgora=new ArrayList<>();
    for(Map.Entry<String,List<JSONObject>> en:antes.entrySet())
      for(JSONObject v:en.getValue()){
        try{ v.put("_chave",en.getKey()); }catch(Exception e){}
        listaAntes.add(v); }
    for(Map.Entry<String,List<JSONObject>> en:agora.entrySet())
      for(JSONObject v:en.getValue()){
        try{ v.put("_chave",en.getKey()); }catch(Exception e){}
        listaAgora.add(v); }
    java.util.Set<JSONObject> usados=new java.util.HashSet<>();
    java.util.Set<JSONObject> casadosB=new java.util.HashSet<>();
    List<JSONObject[]> pares=new ArrayList<>();
    List<Integer> notas=new ArrayList<>();
    for(JSONObject b:listaAgora){
      if(b.optString("codigoNota","").isEmpty()
          &&!Logica.eanValido(b.optString("codigoBarras","")))continue;
      for(JSONObject a:listaAntes){
        if(usados.contains(a)
            ||a.optBoolean("porPeso")!=b.optBoolean("porPeso"))continue;
        String marcaA=Logica.semAcento(Logica.marcaPadrao(a.optString("marca","")));
        String marcaB=Logica.semAcento(Logica.marcaPadrao(b.optString("marca","")));
        boolean marcasCompativeis=marcaA.isEmpty()||marcaB.isEmpty()
          ||marcaA.equals(marcaB);
        if(marcasCompativeis&&(mesmoCodigoNota(a,b)
            ||(Logica.eanValido(a.optString("codigoBarras",""))
              &&Logica.soDigitos(a.optString("codigoBarras",""))
                .equals(Logica.soDigitos(b.optString("codigoBarras","")))))){
          usados.add(a); casadosB.add(b);
          pares.add(new JSONObject[]{a,b}); notas.add(5); break; } } }
    for(JSONObject b:listaAgora){
      if(casadosB.contains(b))continue;
      JSONObject a=null; int melhorNota=-1;
      for(JSONObject cand:listaAntes){
        if(usados.contains(cand)
            ||!cand.optString("_chave").equals(b.optString("_chave"))
            ||cand.optBoolean("porPeso")!=b.optBoolean("porPeso"))continue;
        String[] ta=tamanhoDoPonto(cand),tb=tamanhoDoPonto(b);
        boolean ka=Logica.tamanhoConhecido(ta),kb=Logica.tamanhoConhecido(tb);
        String marcaCand=Logica.semAcento(Logica.marcaPadrao(
          cand.optString("marca","")));
        String marcaAtual=Logica.semAcento(Logica.marcaPadrao(
          b.optString("marca","")));
        int nota;
        if(!marcaCand.equals(marcaAtual)) continue;
        if(Logica.mesmoProduto(cand.optString("nome",""),
            cand.optString("marca",""),ta[3],"",b.optString("nome",""),
            b.optString("marca",""),tb[3],""))
          nota=ka&&kb?4:1;
        else nota=0;
        if(nota>melhorNota){ melhorNota=nota; a=cand; } }
      if(a==null)continue;
      usados.add(a); pares.add(new JSONObject[]{a,b}); notas.add(melhorNota); }
    java.util.Set<JSONObject> casadosB2=new java.util.HashSet<>(casadosB);
    for(JSONObject[] par:pares)casadosB2.add(par[1]);
    for(JSONObject b:listaAgora){
      if(casadosB2.contains(b))continue;
      String saborB=b.optString("sabor","");
      if(!Logica.ehPerfumado(b.optString("nome",""),b.optString("marca","")))
        continue;
      JSONObject a=null;
      for(JSONObject cand:listaAntes){
        if(usados.contains(cand)||cand.optBoolean("porPeso")!=b.optBoolean("porPeso"))
          continue;
        String saborA=cand.optString("sabor","");
        if(!saborA.isEmpty()&&!saborB.isEmpty())continue;
        if(saborA.isEmpty()&&saborB.isEmpty())continue;
        String tipoA=Logica.semAcento(Logica.tipoProduto(
          cand.optString("nome",""),cand.optString("marca","")));
        String tipoB=Logica.semAcento(Logica.tipoProduto(
          b.optString("nome",""),b.optString("marca","")));
        if(!tipoA.equals(tipoB))continue;
        if(!Logica.semAcento(Logica.marcaPadrao(cand.optString("marca","")))
            .equals(Logica.semAcento(Logica.marcaPadrao(b.optString("marca","")))))
          continue;
        String[] ta=tamanhoDoPonto(cand),tb=tamanhoDoPonto(b);
        if(!Logica.mesmoProduto(cand.optString("nome",""),
            cand.optString("marca",""),ta[3],"",b.optString("nome",""),
            b.optString("marca",""),tb[3],""))continue;
        a=cand; break; }
      if(a!=null){ usados.add(a); pares.add(new JSONObject[]{a,b});
        notas.add(3); } }
    for(int pi=0;pi<pares.size();pi++){
      JSONObject a=pares.get(pi)[0],b=pares.get(pi)[1];
      int melhorNota=notas.get(pi);
      if(melhorNota==0){
        JSONObject sep=new JSONObject();
        try{ sep.put("nome",b.optString("nome"));
          sep.put("marca",b.optString("marca"));
          sep.put("categoria",b.optString("categoria","Outros"));
          sep.put("tamanhoAnterior",rotuloTamanhoPonto(a));
          sep.put("tamanhoAtual",rotuloTamanhoPonto(b));
          sep.put("precoAnteriorCentavos",a.optLong("precoCentavos"));
          sep.put("precoAtualCentavos",b.optLong("precoCentavos"));
        }catch(Exception e){}
        separados.put(sep); continue; }
      long precoAntes=a.optLong("precoCentavos");
      long precoAgora=b.optLong("precoCentavos");
      JSONObject linha=new JSONObject();
      try{ linha.put("nome",melhorNota==3
          ?Logica.tipoProduto(b.optString("nome",""),b.optString("marca",""))
          :b.optString("nome"));
        linha.put("sabor",melhorNota==3?"":b.optString("sabor",""));
        linha.put("fragrancia",melhorNota==3?"":b.optString("fragrancia",""));
        linha.put("marca",b.optString("marca"));
        linha.put("marcaAnterior",a.optString("marca"));
        linha.put("categoria",b.optString("categoria","Outros"));
        linha.put("precoAnteriorCentavos",precoAntes);
        linha.put("precoAtualCentavos",precoAgora);
        linha.put("precoEmbalagemAnteriorCentavos",a.optLong("precoCentavos"));
        linha.put("precoEmbalagemAtualCentavos",b.optLong("precoCentavos"));
        linha.put("diferencaCentavos",precoAgora-precoAntes);
        linha.put("porPeso",b.optBoolean("porPeso"));
        linha.put("codigoNota",melhorNota==5?b.optString("codigoNota",""):"");
        linha.put("casouPorCodigo",melhorNota==5);
        linha.put("tamanhoAnterior",rotuloTamanhoPonto(a));
        linha.put("tamanhoAtual",rotuloTamanhoPonto(b));
        if(linha.optString("tamanhoAnterior").isEmpty())
          linha.put("tamanhoAnterior",linha.optString("tamanhoAtual"));
        if(linha.optString("tamanhoAtual").isEmpty())
          linha.put("tamanhoAtual",linha.optString("tamanhoAnterior"));
      }catch(Exception e){}
      linhas.put(linha); }
    return out; }
  static String[] tamanhoDoPonto(JSONObject ponto){
    return Logica.tamanhoEmbalagem(ponto.optString("tamanhoBruto","")); }
  static String rotuloTamanhoPonto(JSONObject ponto){
    String[] t=tamanhoDoPonto(ponto);
    return Logica.tamanhoConhecido(t)?t[2]:""; }
  static boolean mesmoCodigoNota(JSONObject a,JSONObject b){
    String ca=a.optString("codigoNota",""),cb=b.optString("codigoNota","");
    return !ca.isEmpty()&&ca.equals(cb); }
  /** Precos pagos dos itens MENSAIS de uma compra, por TIPO+sabor
      (marca nao separa; lista: mesmo tipo em tamanhos diferentes
      nao se sobrescreve; nome/marca de exibicao: "Milho pip yoki"
      nao vira fuba). */
  Map<String,List<JSONObject>> mapaPrecosMensal(JSONObject reg){
    Map<String,List<JSONObject>> mapa=new LinkedHashMap<>();
    JSONArray its=reg.optJSONArray("itens"); if(its==null)return mapa;
    for(int k=0;k<its.length();k++){ JSONObject it=its.optJSONObject(k);
      if(it==null||it.optBoolean("excluido")
          ||!TIPO_MENSAL.equals(classeItem(it)))continue;
      long preco=precoPagoUnit(it); if(preco<=0)continue;
      String nome=nomeExibicao(it), marca=marcaExibicao(it);
      if(nome.isEmpty())continue;
      String tipo=nomeDoTipo(nome,marca);
      String sabor=saborItem(it);
      if(sabor.isEmpty())sabor=Logica.saborProduto(nome,marca);
      String nomePonto=tipo;
      if(!sabor.isEmpty()
          &&!Logica.semAcento(nomePonto).contains(Logica.semAcento(sabor)))
        nomePonto=nomePonto+" "+sabor;
      String[] tam=tamanhoItem(it);
      JSONObject ponto=new JSONObject();
      try{ ponto.put("nome",nomePonto); ponto.put("marca",marca);
        ponto.put("sabor",sabor);
        ponto.put("fragrancia",fragranciaItem(it));
        ponto.put("categoria",it.optString("categoria","Outros"));
        ponto.put("precoCentavos",preco);
        ponto.put("porPeso",itemPorPeso(it));
        ponto.put("tamanhoBruto",Logica.tamanhoConhecido(tam)?tam[2]:"");
        ponto.put("codigoNota",it.optString("codigoNota",""));
        ponto.put("codigoBarras",it.optString("codigoBarras",""));
      }catch(Exception e){}
      String chave=Logica.semAcento(tipo)+"|"+Logica.semAcento(sabor);
      List<JSONObject> lista=mapa.get(chave);
      if(lista==null){ lista=new ArrayList<>(); mapa.put(chave,lista); }
      lista.add(ponto); }
    return mapa; }
  /** Item da lista pelo mesmo produto: tipo+sabor (Tang limao acha
      a linha Suco em po limao, nao a do guarana); tamanho no nome
      falado separa; tipo unico por comeco resolve ("oleo" -> Oleo
      de soja se for o unico). */
  public JSONObject acharPorNome(String nome){
    JSONArray a=itens();
    String tipoBusca=Logica.semAcento(Logica.tipoProduto(nome,""));
    String saborBusca=Logica.saborProduto(nome,"");
    String tamBusca=Logica.tamanhoEmbalagem(nome)[3];
    JSONObject tolerante=null;
    List<JSONObject> prefixo=new ArrayList<>();
    for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido"))continue;
      String tipoItem=Logica.semAcento(
        Logica.tipoProduto(i.optString("nome",""),marcaDoItem(i)));
      if(tipoItem.equals(tipoBusca)){
        if(!saborBusca.isEmpty()
            &&!Logica.semAcento(saborItem(i))
              .equals(Logica.semAcento(saborBusca)))continue;
        String tamItem=tamanhoItem(i)[3];
        if(Logica.mesmoProduto(nome,"",tamBusca,"",
            i.optString("nome",""),marcaDoItem(i),tamItem,
            i.optString("codigoBarras","")))return i;
        if(tamBusca.isEmpty()!=tamItem.isEmpty()&&tolerante==null)
          tolerante=i;
      } else if(tipoItem.startsWith(tipoBusca+" ")
          ||tipoBusca.startsWith(tipoItem+" "))
        prefixo.add(i); }
    if(tolerante!=null)return tolerante;
    return prefixo.size()==1?prefixo.get(0):null; }
  /** Adiciona na lista; mesmo EAN valido ja na lista soma na linha
      que existe (duplicado que ela pos de proposito, sem EAN, nao
      se toca — quem junta nome escrito diferente e a organizacao). */
  public void adicionar(JSONObject item){
    if(item!=null&&!item.optBoolean("infiltrado")
        &&!"peguei".equals(item.optString("status"))
        &&Logica.eanValido(item.optString("codigoBarras",""))){
      JSONArray a=itens();
      for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
        if(i!=null&&!i.optBoolean("excluido")
            &&!i.optBoolean("infiltrado")
            &&!"peguei".equals(i.optString("status"))
            &&mesmoProdutoLista(i,item)){
          try{ i.put("qtd",Math.max(1,i.optInt("qtd",1))
              +Math.max(1,item.optInt("qtd",1)));
            if(marcaPreferida(i).isEmpty()
                &&!marcaPreferida(item).isEmpty())
              i.put("marcaPreferida",marcaPreferida(item));
            if(i.optString("codigoBarras","").isEmpty()
                &&!item.optString("codigoBarras","").isEmpty())
              i.put("codigoBarras",item.optString("codigoBarras",""));
            if(i.optString("tamanhoEmbalagem","").isEmpty()
                &&!item.optString("tamanhoEmbalagem","").isEmpty())
              i.put("tamanhoEmbalagem",item.optString("tamanhoEmbalagem",""));
            i.put("atualizadoEm",System.currentTimeMillis());
          }catch(Exception e){}
          tocar(); return; } } }
    itens().put(item); tocar(); }
  /** Item da lista do mesmo TIPO (nome cru acha o tipo: "Atum
      solido" acha Atum) sem confundir "Creme de leite" com "Leite". */
  public JSONObject acharItemExato(String nome){ JSONArray a=itens();
    for(int k=0;k<a.length();k++){JSONObject i=a.optJSONObject(k);
      if(i!=null&&!i.optBoolean("excluido")
        &&Logica.semAcento(i.optString("nome")).equals(Logica.semAcento(nome)))return i;}
    String saborBusca=Logica.saborProduto(nome,"");
    for(int k=0;k<a.length();k++){JSONObject i=a.optJSONObject(k);
      if(i!=null&&!i.optBoolean("excluido")
        &&Logica.semAcento(Logica.tipoProduto(i.optString("nome",""),
            marcaDoItem(i)))
          .equals(Logica.semAcento(Logica.tipoProduto(nome,"")))
        &&(saborBusca.isEmpty()||Logica.semAcento(saborItem(i))
            .equals(Logica.semAcento(saborBusca))))return i;}
    return null; }
  /** Fecha compra: arquiva peguei, faltantes viram próxima lista, referências atualizam. Retorna registro. */
  public JSONObject fecharCompra(long descontoCentavos){ return fecharCompra(descontoCentavos,""); }
  public JSONObject fecharCompra(long descontoCentavos,String mercado){
    return fecharCompra(descontoCentavos,mercado,""); }
  public JSONObject fecharCompra(long descontoCentavos,String mercado,
      String contexto){
    String localFinal=(mercado!=null&&!mercado.trim().isEmpty())?mercado.trim():localCompra();
    JSONArray a=itens();
    long totalPrevio=0; int riscadosPrevios=0;
    for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido"))continue;
      boolean semanalPrevio=itemSemanal(i);
      boolean noContextoPrevio=contexto==null||contexto.isEmpty()
        ||("falta".equals(contexto)&&semanalPrevio)
        ||("lista".equals(contexto)&&!semanalPrevio)
        ||"livre".equals(contexto);
      if("peguei".equals(i.optString("status"))&&noContextoPrevio){
        riscadosPrevios++; totalPrevio+=subtotalItem(i); } }
    if(riscadosPrevios==0)return null; // sem riscado, sem historico
    if(descontoCentavos<0||descontoCentavos>totalPrevio)return null;
    JSONArray comprados=new JSONArray(); JSONArray proxima=new JSONArray();
    long total=0,infiltrados=0,referenciaTotal=0; JSONObject refs=raiz.optJSONObject("referencias");
    for(int k=0;k<a.length();k++){JSONObject i=a.optJSONObject(k); if(i==null)continue;
      if(i.optBoolean("excluido")){ proxima.put(i); continue; }
      String st=i.optString("status");
      boolean semanal=itemSemanal(i);
      boolean noContexto=contexto==null||contexto.isEmpty()
        ||("falta".equals(contexto)&&semanal)
        ||("lista".equals(contexto)&&!semanal)
        ||"livre".equals(contexto);
      if("peguei".equals(st)&&noContexto){ comprados.put(i); long sub=subtotalItem(i); total+=sub;
        // lapide do comprado na lista (copia: o item do historico
        // nao pode nascer excluido); sumir do array ressuscitava
        // o peguei na fusao com copia antiga
        try{ JSONObject lap=new JSONObject(i.toString());
          long agoraLap=System.currentTimeMillis();
          lap.put("excluido",true);
          lap.put("excluidoPorCompra",true);
          lap.put("arquivadoCompraEm",agoraLap);
          lap.put("atualizadoEm",agoraLap);
          proxima.put(lap); }catch(Exception e){}
        try{ if(!i.has("origem"))i.put("origem",
              i.optBoolean("infiltrado")?"desconhecido":"mensal");
          if(!i.has("classe"))i.put("classe",
              "mensal".equals(i.optString("origem"))?TIPO_MENSAL:TIPO_POR_FORA);
        }catch(Exception e){}
        if(i.optBoolean("infiltrado"))infiltrados+=sub;
        try{ if(marcaDoItem(i).isEmpty()==false)i.put("marca",marcaDoItem(i)); }catch(Exception e){}
        if(i.optBoolean("guardadoArmario")){
          // ja guardado por confirmacao explicita: nao soma de novo
        } else if(itemPorPeso(i)) // qtd ditada = unidades; peso se ela informou
          somarEstoquePeso(i.optString("nome"),Math.max(1,i.optInt("qtd",1)),
            pesoGramasItem(i),marcaDoItem(i));
        else somarEstoque(i.optString("nome"),Math.max(1,i.optInt("qtd",1)),
          Math.max(1,i.optInt("qtd",1)),marcaDoItem(i),
          i.optString("tamanhoEmbalagem",""),i.optString("codigoBarras",""),
          saborItem(i),i.optString("unidade",""));
      } else if("peguei".equals(st)&&!noContexto){
        proxima.put(i); // carrinho da outra lista fica intacto
      } else if("falta".equals(contexto)&&semanal){
        // pendente semanal nao comprado continua na Falta; nao migra
        // pra mensal nem some ao fechar a compra da semana
      } else if("lista".equals(contexto)&&semanal){
        proxima.put(i);
      } else if("livre".equals(contexto)){
        proxima.put(i); // compra livre nao mexe nas listas
      } else { // pendente ou faltante: migra para a próxima lista, limpo
        try{ JSONObject n=new JSONObject(i.toString()); n.put("status","pendente"); n.put("infiltrado",false);
          n.put("precoCentavos",0); n.put("totalCentavos",JSONObject.NULL); n.put("atualizadoEm",System.currentTimeMillis());
          n.put("marca",""); // proxima compra: volta pra marca preferida
          long refMarca=referencia(n.optString("nome"),marcaPreferida(n));
          if(refMarca>0)n.put("precoRefCentavos",refMarca);
          proxima.put(n); }catch(Exception e){} } }
    long[] compPago=comparativoPago(comprados);
    for(int k=0;k<comprados.length();k++){ JSONObject i=comprados.optJSONObject(k);
      if(i!=null&&!i.optBoolean("porPeso")&&precoPagoUnit(i)>0){
        gravarReferencia(i.optString("nome"),marcaDoItem(i),precoPagoUnit(i),tamanhoItem(i)[3],i.optString("codigoBarras",""));
        // fechamento manual: preco ditado na gondola e o preco da compra
        long gondola=i.optLong("precoGondolaCentavos")>0
          ?i.optLong("precoGondolaCentavos"):i.optLong("precoCentavos");
        gravarReferenciaGondola(i.optString("nome"),marcaDoItem(i),gondola,tamanhoItem(i)[3]); } }
    JSONObject reg=new JSONObject(); try{
      reg.put("id",UUID.randomUUID().toString()); reg.put("data",System.currentTimeMillis());
      reg.put("arquivadoEm",System.currentTimeMillis());
      reg.put("atualizadoEm",System.currentTimeMillis());
      reg.put("itens",comprados); reg.put("subtotalCentavos",total); reg.put("infiltradosCentavos",infiltrados);
      reg.put("descontoCentavos",descontoCentavos);
      reg.put("limiteCentavos",limite(contexto));
      if(contexto!=null&&!contexto.isEmpty())
        reg.put("contextoCompra",contexto);
      reg.put("mercado",localFinal); reg.put("local",localFinal); reg.put("origem","manual");
      reg.put("comparativoPagoCentavos",compPago[0]);
      reg.put("comparativoItens",(int)compPago[1]);
      reg.put("totalCentavos",total-descontoCentavos);
      aplicarTipoCompra(reg);
      historico().put(reg); raiz.put("itens",proxima);
      if(!localFinal.isEmpty())registrarLocalUsado(localFinal);
      raiz.put("localCompra",""); raiz.put("localCompraEm",System.currentTimeMillis());
      }catch(Exception e){}
    tocar(); return reg; }

  // ---------- QR do cupom (NFC-e) ----------
  static boolean mesmoDia(long a,long b){ Calendar ca=Calendar.getInstance(),cb=Calendar.getInstance();
    ca.setTimeInMillis(a); cb.setTimeInMillis(b);
    return ca.get(Calendar.YEAR)==cb.get(Calendar.YEAR)
      && ca.get(Calendar.DAY_OF_YEAR)==cb.get(Calendar.DAY_OF_YEAR); }
  /** Compra ja arquivada para esta nota? Casa pelo hash da chave; sem hash
      (ex.: compra-base de 13/12 inserida pela CLI antes do QR), reconhece
      por data+local+totais: liquido (total, ou bruto-desconto dos dois
      lados), bruto e desconto iguais, mesmo dia, local parecido e itens
      que casam. A Su escaneou o cupom do Assai e caiu como compra nova:
      total+dia sozinho nao bastou (data/total da pagina podem vir
      diferentes do arquivado), entao o reconhecimento e por conjunto de
      sinais fortes, nunca por um numero so. Hash diferente = outra nota. */
  public JSONObject compraJaArquivada(JSONObject nota){
    String hash=nota.optString("chaveHash","");
    JSONArray h=historicoVisivel();
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k); if(r==null)continue;
      if(!hash.isEmpty()&&hash.equals(r.optString("chaveHash",""))) return r; }
    long notaLiquido=nota.optLong("totalCentavos");
    long notaBruto=nota.optLong("subtotalCentavos");
    long notaDesconto=nota.optLong("descontoCentavos");
    if(notaBruto>0&&notaDesconto>0)notaLiquido=Math.min(
      notaLiquido>0?notaLiquido:Long.MAX_VALUE,notaBruto-notaDesconto);
    if(notaBruto<=0&&notaLiquido>0)notaBruto=notaLiquido+notaDesconto;
    JSONObject melhor=null; int melhorPontos=0;
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k); if(r==null)continue;
      if(!r.optString("chaveHash","").isEmpty())continue; // outra nota com hash
      long regLiquido=r.optLong("totalCentavos");
      long regBruto=r.optLong("subtotalCentavos");
      long regDesconto=r.optLong("descontoCentavos");
      if(regBruto<=0&&regLiquido>0)regBruto=regLiquido+regDesconto;
      boolean liquidoIgual=notaLiquido>0&&regLiquido==notaLiquido;
      boolean brutoIgual=notaBruto>0&&regBruto==notaBruto;
      boolean descontoIgual=notaDesconto>0&&regDesconto==notaDesconto;
      boolean mesmoDiaNota=nota.optLong("data")>0&&r.optLong("data")>0
        &&mesmoDia(r.optLong("data"),nota.optLong("data"));
      String localReg=Logica.semAcento(localDoRegistro(r)).trim();
      String localNota=Logica.semAcento(nota.optString("local","")).trim();
      String emitenteNota=Logica.semAcento(nota.optString("emitente","")).trim();
      boolean localIgual=!localReg.isEmpty()&&(
        (!localNota.isEmpty()&&(localReg.contains(localNota)
          ||localNota.contains(localReg)
          ||localReg.split(" ")[0].equals(localNota.split(" ")[0])))
        ||(!emitenteNota.isEmpty()&&emitenteNota.contains(localReg.split(" ")[0])));
      int itensNota=nota.optJSONArray("itens")==null?0:nota.optJSONArray("itens").length();
      int itensReg=r.optJSONArray("itens")==null?0:r.optJSONArray("itens").length();
      int casados=(itensNota>0&&itensReg>0)?casarItensQr(r,nota).size():0;
      boolean itensBatem=casados>=3
        ||(itensNota>0&&casados*2>=itensNota);
      int pontos=(liquidoIgual?40:0)+(brutoIgual?30:0)+(descontoIgual?20:0)
        +(mesmoDiaNota?20:0)+(localIgual?15:0)
        +(itensNota>0&&itensNota==itensReg?10:0)
        +Math.min(30,casados*2);
      boolean reconhece=(liquidoIgual&&(mesmoDiaNota||brutoIgual||itensBatem))
        ||(brutoIgual&&descontoIgual&&(mesmoDiaNota||localIgual||itensBatem))
        ||(mesmoDiaNota&&localIgual&&itensBatem);
      // com itens dos dois lados, exige casamento de verdade (nao so total)
      if(reconhece&&itensNota>=3&&itensReg>=3&&!itensBatem)reconhece=false;
      if(reconhece&&pontos>melhorPontos){ melhor=r; melhorPontos=pontos; }
    }
    return melhor;
  }
  /** Regra da Su: compra feita e confirmada por QR Code nao pode ser editada. */
  public static boolean compraTravadaQr(JSONObject r){
    return r!=null&&(r.optBoolean("qrConfirmado")
      ||!r.optString("chaveHash","").isEmpty()
      ||"qr".equals(r.optString("origem"))
      ||r.optString("id","").startsWith("qr-")); }
  /** Edita compra MANUAL (local/desconto/data). QR confirmado: recusa. */
  public boolean editarCompraManual(JSONObject r,String local,long descontoCentavos,long data){
    if(r==null||compraTravadaQr(r)||r.optBoolean("excluido")) return false;
    if(descontoCentavos>=0){
      long subtotalValida=r.has("subtotalCentavos")
        ?r.optLong("subtotalCentavos")
        :r.optLong("totalCentavos")+r.optLong("descontoCentavos");
      // desconto nao passa o total: total negativo nao existe
      if(descontoCentavos>subtotalValida)return false; }
    try{ if(local!=null){ r.put("local",local.trim()); r.put("mercado",local.trim()); }
      if(descontoCentavos>=0){
        long subtotal=r.has("subtotalCentavos")?r.optLong("subtotalCentavos")
          :r.optLong("totalCentavos")+r.optLong("descontoCentavos");
        r.put("subtotalCentavos",subtotal);
        r.put("descontoCentavos",descontoCentavos);
        r.put("totalCentavos",subtotal-descontoCentavos);
      }
      if(data>0) r.put("data",data);
      r.put("atualizadoEm",System.currentTimeMillis());
    }catch(Exception e){ return false; }
    tocar(); return true; }
  /** Exclui compra MANUAL do historico (Su 15/12/2026: "Em historico
      exclui compra faltou"). Vira lapide com atualizadoEm novo: some
      da tela/totais/comparativo e a fusao nao ressuscita de copia
      antiga. QR confirmado continua travado: recusa, regra dela. */
  public boolean excluirCompraManual(JSONObject r){
    if(r==null||compraTravadaQr(r)||r.optBoolean("excluido")) return false;
    try{ r.put("excluido",true);
      r.put("atualizadoEm",System.currentTimeMillis());
    }catch(Exception e){ return false; }
    tocar(); return true; }
  /** Remove item de compra MANUAL recalculando totais. QR: recusa. */
  public boolean removerItemCompraManual(JSONObject r,int indice){
    if(r==null||compraTravadaQr(r)||r.optBoolean("excluido")) return false;
    JSONArray its=r.optJSONArray("itens");
    if(its==null||indice<0||indice>=its.length()) return false;
    its.remove(indice);
    long subtotal=0,infiltrados=0;
    for(int k=0;k<its.length();k++){ JSONObject it=its.optJSONObject(k); if(it==null)continue;
      long sub=subtotalItem(it); subtotal+=sub;
      if(it.optBoolean("infiltrado"))infiltrados+=sub; }
    try{ r.put("subtotalCentavos",subtotal); r.put("infiltradosCentavos",infiltrados);
      long descontoCapado=Math.min(r.optLong("descontoCentavos"),subtotal);
      r.put("descontoCentavos",Math.max(0,descontoCapado));
      r.put("totalCentavos",subtotal-Math.max(0,descontoCapado));
      r.put("atualizadoEm",System.currentTimeMillis());
    }catch(Exception e){ return false; }
    tocar(); return true; }
  /** Item da lista atual que casa com um item da nota (ou null = infiltrado). */
  public JSONObject casarComLista(String nomeNota){
    String[] im=Logica.itemMarcaDaNota(nomeNota);
    String itemNota=im[0];
    String tipoNota=Logica.semAcento(Logica.tipoProduto(itemNota,im[1]));
    String saborNota=Logica.saborProduto(itemNota,im[1]);
    JSONArray a=itens();
    for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido"))continue;
      if(!Logica.semAcento(Logica.tipoProduto(i.optString("nome",""),
            marcaDoItem(i))).equals(tipoNota))continue;
      if(!saborNota.isEmpty()&&!Logica.semAcento(saborItem(i))
          .equals(Logica.semAcento(saborNota)))continue;
      return i; }
    for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido"))continue;
      String saborItem=saborItem(i);
      if(!saborNota.isEmpty()&&!saborItem.isEmpty()
          &&!Logica.semAcento(saborItem)
            .equals(Logica.semAcento(saborNota)))continue;
      if(Logica.casaComLista(nomeNota,i.optString("nome"))
           ||Logica.semAcento(i.optString("nome")).equals(Logica.semAcento(itemNota))) return i; }
    return null;
  }
  /** Pontuacao de casamento entre item ja arquivado e item da nota lida
      de novo pelo QR. Codigo/descricao da nota vencem; nome limpo+marca,
      quantidade e valores confirmam. Abaixo de 50 nao casa (nao inventa). */
  static int pontuarCasamentoQr(JSONObject existente,JSONObject ni){
    if(existente==null||ni==null)return 0;
    int pontos=0;
    String codExistente=existente.optString("codigoNota","").trim();
    String codNota=ni.optString("codigo","").trim();
    if(!codExistente.isEmpty()&&codExistente.equals(codNota))pontos+=100;
    String descExistente=Logica.semAcento(existente.optString("descricaoNota","")).trim();
    String descNota=Logica.semAcento(ni.optString("nome","")).trim();
    if(!descExistente.isEmpty()&&descExistente.equals(descNota))pontos+=80;
    String[] itemMarca=Logica.itemMarcaDaNota(ni.optString("nome"));
    String marcaNota=Logica.marcaPadrao(ni.optString("marca",""));
    if(marcaNota.isEmpty())marcaNota=itemMarca[1];
    String nomeExistente=nomeExibicao(existente);
    if(Logica.semAcento(Logica.tipoProduto(nomeExistente,marcaExibicao(existente)))
        .equals(Logica.semAcento(Logica.tipoProduto(itemMarca[0],marcaNota))))
      pontos+=50;
    else if(Logica.casaComLista(ni.optString("nome"),nomeExistente))pontos+=35;
    else if(Logica.mesmoItem(nomeExistente,itemMarca[0]))pontos+=20;
    String saborExistente=saborItem(existente);
    if(saborExistente.isEmpty())
      saborExistente=Logica.saborProduto(nomeExistente,marcaExibicao(existente));
    String saborNota=Logica.saborProduto(itemMarca[0],marcaNota);
    if(!saborExistente.isEmpty()&&!saborNota.isEmpty()
        &&!Logica.semAcento(saborExistente)
          .equals(Logica.semAcento(saborNota)))pontos-=60;
    String marcaExistente=marcaExibicao(existente);
    if(!marcaNota.isEmpty()&&!marcaExistente.isEmpty()){
      if(Logica.semAcento(marcaNota).equals(Logica.semAcento(marcaExistente)))
        pontos+=15;
      else if(pontos<100)pontos-=30;
    }
    if(Math.max(1,existente.optInt("qtd",1))==Math.max(1,ni.optInt("qtd",1)))
      pontos+=10;
    long totalExistente=subtotalItem(existente), totalNota=ni.optLong("totalCentavos");
    if(totalNota>0&&totalExistente==totalNota)pontos+=15;
    else if(totalNota>0&&pagoItemCentavos(existente)
        ==Math.max(0,totalNota-ni.optLong("descontoCentavos")))pontos+=15;
    if(ni.optLong("precoCentavos")>0
        &&precoDoItemHistorico(existente)==ni.optLong("precoCentavos"))pontos+=10;
    int pesoNota=pesoGramasItem(ni), pesoExistente=pesoGramasItem(existente);
    if(pesoNota>0&&pesoNota==pesoExistente)pontos+=10;
    return pontos;
  }
  /** Casa itens arquivados x itens da nota (guloso pela maior pontuacao,
      cada item usado uma vez so). Retorna pares {indiceExistente,indiceNota}. */
  static List<int[]> casarItensQr(JSONObject existente,JSONObject nota){
    List<int[]> pares=new ArrayList<>();
    JSONArray itsExistentes=existente==null?null:existente.optJSONArray("itens");
    JSONArray itsNota=nota==null?null:nota.optJSONArray("itens");
    if(itsExistentes==null||itsNota==null)return pares;
    List<int[]> candidatos=new ArrayList<>(); // {pontos,indiceExistente,indiceNota}
    for(int j=0;j<itsNota.length();j++){
      JSONObject ni=itsNota.optJSONObject(j); if(ni==null)continue;
      for(int k=0;k<itsExistentes.length();k++){
        JSONObject it=itsExistentes.optJSONObject(k); if(it==null)continue;
        int pontos=pontuarCasamentoQr(it,ni);
        if(pontos>=50)candidatos.add(new int[]{pontos,k,j});
      }
    }
    Collections.sort(candidatos,(a,b)->Integer.compare(b[0],a[0]));
    Set<Integer> usadosExistentes=new HashSet<>(), usadosNota=new HashSet<>();
    for(int[] c:candidatos){
      if(usadosExistentes.contains(c[1])||usadosNota.contains(c[2]))continue;
      usadosExistentes.add(c[1]); usadosNota.add(c[2]);
      pares.add(new int[]{c[1],c[2]});
    }
    Collections.sort(pares,(a,b)->Integer.compare(a[1],b[1]));
    return pares;
  }
  /** Plano (sem aplicar nada) do que o QR de uma compra JA arquivada
      completa nela: descontos discriminados que faltavam, marca/nome
      limpo, peso, codigo e descricao da nota. E a conferencia que a Su
      ve antes de confirmar. Nunca muda o total da compra nem inventa
      desconto: so entra o que a nota discrimina. */
  public JSONObject planoCompletarCompraQr(JSONObject nota){
    JSONObject existente=compraJaArquivada(nota);
    if(existente==null)return null;
    return planoCompletarCompraQr(nota,existente,casarItensQr(existente,nota)); }
  /** Plano com reconhecimento/casamento ja calculados (preparo em
      background, uma unica vez — nada de recalcular na tela, ANR 15/12). */
  public JSONObject planoCompletarCompraQr(JSONObject nota,JSONObject existente,
      List<int[]> pares){
    if(existente==null)return null;
    JSONObject plano=new JSONObject();
    JSONArray atualizacoes=new JSONArray();
    int descontosNovos=0, descontosAlterados=0, codigosNovos=0, descricoesNovas=0;
    long valorDescontosNovos=0;
    long semDonoAntes=descontoSemDonoCentavos(existente);
    long descontoTotal=existente.optLong("descontoCentavos")>0
      ?existente.optLong("descontoCentavos"):nota.optLong("descontoCentavos");
    long discriminadoDepois=0;
    JSONArray itsExistentes=existente.optJSONArray("itens");
    if(itsExistentes!=null)for(int k=0;k<itsExistentes.length();k++){
      JSONObject it=itsExistentes.optJSONObject(k);
      if(it!=null)discriminadoDepois+=descontoItem(it);
    }
    JSONArray itsNota=nota.optJSONArray("itens");
    for(int[] par:pares){
      JSONObject it=itsExistentes.optJSONObject(par[0]);
      JSONObject ni=itsNota.optJSONObject(par[1]);
      if(it==null||ni==null)continue;
      String[] itemMarca=Logica.itemMarcaDaNota(ni.optString("nome"));
      String marcaNota=Logica.marcaPadrao(ni.optString("marca",""));
      if(marcaNota.isEmpty())marcaNota=itemMarca[1];
      List<String> mudancas=new ArrayList<>();
      long descontoAntes=descontoItem(it);
      long descontoDepois=descontoAntes;
      if(ni.optLong("descontoCentavos")>0
          &&ni.optLong("descontoCentavos")!=descontoAntes){
        descontoDepois=ni.optLong("descontoCentavos");
        discriminadoDepois+=descontoDepois-descontoAntes;
        if(descontoAntes==0){ descontosNovos++;
          valorDescontosNovos+=descontoDepois; }
        else descontosAlterados++;
        JSONObject copiaDesconto=new JSONObject();
        try{ copiaDesconto.put("qtd",Math.max(1,ni.optInt("qtd",1)));
          copiaDesconto.put("precoCentavos",ni.optLong("precoCentavos"));
          copiaDesconto.put("totalCentavos",ni.optLong("totalCentavos"));
          copiaDesconto.put("descontoCentavos",descontoDepois);
          copiaDesconto.put("porPeso",itemPorPeso(ni));
          copiaDesconto.put("pesoGramas",pesoGramasItem(ni));
          copiaDesconto.put("precoKgCentavos",ni.optLong("precoCentavos"));
        }catch(Exception e){}
        mudancas.add(linhaDescontoItem(copiaDesconto));
      }
      // preco cheio volta quando o guardado era o ja pago (total da
      // compra nao muda: o desconto total ja estava no card)
      boolean restauraCheio=ni.optLong("totalCentavos")>0
        &&subtotalItem(it)!=ni.optLong("totalCentavos")
        &&pagoItemCentavos(it)==Math.max(0,ni.optLong("totalCentavos")
          -ni.optLong("descontoCentavos"));
      if(restauraCheio)mudancas.add("preço cheio "+Logica.fmt(ni.optLong("precoCentavos"))
        +" cada (o guardado era o já pago)");
      else if(precoDoItemHistorico(it)<=0&&ni.optLong("precoCentavos")>0)
        mudancas.add("preço "+Logica.fmt(ni.optLong("precoCentavos"))+" cada");
      if(marcaDoItem(it).isEmpty()&&!marcaNota.isEmpty())
        mudancas.add("marca "+marcaNota);
      String nomeLimpo=itemMarca[0];
      if(!nomeLimpo.isEmpty()
          &&!Logica.semAcento(nomeLimpo).equals(Logica.semAcento(it.optString("nome","")))
          &&(it.optString("nome","").trim().isEmpty()
            ||Logica.semAcento(it.optString("nome","")).equals(
              Logica.semAcento(it.optString("descricaoNota","")))))
        mudancas.add("nome limpo: "+nomeLimpo);
      int pesoNota=pesoGramasItem(ni);
      if(pesoNota>0&&pesoGramasItem(it)!=pesoNota)
        mudancas.add("peso "+Logica.fmtPesoKg(pesoNota));
      // codigo/descricao da nota: detalhe tecnico, NAO entra na lista
      // item a item (Su: lista poluida) — conta e resume numa linha so
      if(it.optString("descricaoNota","").isEmpty()
          &&!ni.optString("nome","").isEmpty())descricoesNovas++;
      if(it.optString("codigoNota","").isEmpty()
          &&!ni.optString("codigo","").isEmpty())codigosNovos++;
      if(mudancas.isEmpty())continue;
      JSONObject atualizacao=new JSONObject();
      try{ atualizacao.put("indiceExistente",par[0]);
        atualizacao.put("indiceNota",par[1]);
        atualizacao.put("rotulo",Logica.nomeComMarca(
          nomeExibicao(it).isEmpty()?nomeLimpo:nomeExibicao(it),
          marcaExibicao(it).isEmpty()?marcaNota:marcaExibicao(it)));
        atualizacao.put("descontoAntesCentavos",descontoAntes);
        atualizacao.put("descontoDepoisCentavos",descontoDepois);
        JSONArray listaMudancas=new JSONArray();
        for(String m:mudancas)listaMudancas.put(m);
        atualizacao.put("mudancas",listaMudancas);
      }catch(Exception e){}
      atualizacoes.put(atualizacao);
    }
    long semDonoDepois=Math.max(0,descontoTotal-discriminadoDepois);
    boolean fecha=descontoTotal>0&&semDonoDepois==0&&semDonoAntes>0;
    boolean temNovidade=atualizacoes.length()>0||codigosNovos>0
      ||descricoesNovas>0;
    String resumoTecnico=codigosNovos>0
      ?"códigos da nota guardados nos "+codigosNovos
        +(codigosNovos==1?" item":" itens"):"";
    // RESUMO HONESTO (15/12/2026, cupom do Assai): a pagina-resumo da
    // SEFAZ-SP nao discrimina desconto por item — completar guardou so
    // codigos e os 8,58 ficaram sem dono sem ninguem avisar. Nunca
    // "completa/completada" silenciosa faltando desconto: dizer quantos
    // descontos foram identificados, quanto ainda falta e a saida
    // (foto do cupom inteiro, onde vem "Desconto no item N").
    long discriminadoNota=0;
    if(itsNota!=null)for(int k=0;k<itsNota.length();k++){
      JSONObject ni=itsNota.optJSONObject(k);
      if(ni!=null)discriminadoNota+=ni.optLong("descontoCentavos"); }
    String faltaDesconto=semDonoDepois>0
      ?"⚠️ Ainda ficam −"+Logica.fmt(semDonoDepois)
        +" de desconto sem item identificado (de −"
        +Logica.fmt(descontoTotal)+"): a página da SEFAZ só mostra o "
        +"desconto total, não diz de quais itens é. Toca em Buscar "
        +"desconto por item na SEFAZ aqui no app; se a consulta "
        +"completa não discriminar, a reserva é fotografar o cupom "
        +"em partes pra Muse ler as linhas \"Desconto no item\"."
      :"";
    String resumo;
    if(atualizacoes.length()==0&&temNovidade)
      resumo="Só faltam os dados da nota pra guardar — nenhum desconto "
        +"novo, e o total da compra não muda."
        +(faltaDesconto.isEmpty()?"":"\n"+faltaDesconto);
    else if(atualizacoes.length()==0&&semDonoDepois>0)
      resumo="Esse cupom não traz desconto novo pra preencher.\n"
        +faltaDesconto;
    else if(atualizacoes.length()==0)
      resumo="Essa compra já está completa: o cupom não traz nenhum "
        +"desconto nem dado novo pra preencher.";
    else if(descontosNovos>0)
      resumo="🏷️ "+descontosNovos+(descontosNovos==1?" desconto identificado":" descontos identificados")
        +" (−"+Logica.fmt(valorDescontosNovos)+")"
        +(fecha?", agora fecha os −"+Logica.fmt(descontoTotal)+" de desconto da nota."
          :semDonoDepois>0?".\n"+faltaDesconto:".");
    else
      resumo="Compra completada com os dados do cupom ("
        +atualizacoes.length()+(atualizacoes.length()==1?" item atualizado":" itens atualizados")
        +"), sem mudar o total."
        +(faltaDesconto.isEmpty()?"":"\n"+faltaDesconto);
    try{ plano.put("existe",true);
      plano.put("compraId",existente.optString("id",""));
      plano.put("atualizacoes",atualizacoes);
      plano.put("descontosNovos",descontosNovos);
      plano.put("descontosAlterados",descontosAlterados);
      plano.put("valorDescontosNovosCentavos",valorDescontosNovos);
      plano.put("descontoTotalCentavos",descontoTotal);
      plano.put("descontoSemDonoAntesCentavos",semDonoAntes);
      plano.put("descontoSemDonoDepoisCentavos",semDonoDepois);
      plano.put("descontoDiscriminadoNotaCentavos",discriminadoNota);
      plano.put("faltaDescontoCentavos",semDonoDepois);
      plano.put("fechaDesconto",fecha);
      plano.put("codigosGuardados",codigosNovos);
      plano.put("descricoesGuardadas",descricoesNovas);
      plano.put("resumoTecnico",resumoTecnico);
      plano.put("temNovidade",temNovidade);
      plano.put("totalCentavos",existente.optLong("totalCentavos"));
      plano.put("resumo",resumo);
    }catch(Exception e){}
    return plano;
  }
  /** Aplica o plano de completar a compra ja arquivada com o QR lido de
      novo (conferencia confirmada pela Su). Preenche desconto
      discriminado/marca/nome/peso/codigo/descricao, associa o hash e
      trava como QR — sem duplicar, sem mudar o total da compra e sem
      destravar valor nenhum alem do desconto que a nota discrimina.
      Retorna o plano aplicado (com o resumo), ou null se a compra nao
      estava arquivada. */
  public JSONObject completarCompraQr(JSONObject nota){
    JSONObject existente=compraJaArquivada(nota);
    if(existente==null)return null;
    List<int[]> pares=casarItensQr(existente,nota);
    return completarCompraQr(nota,existente,pares,
      planoCompletarCompraQr(nota,existente,pares)); }
  /** Aplica reaproveitando o preparo calculado em background (sem
      reconhecer/casar de novo). Chamado fora da thread principal. */
  public JSONObject completarCompraQr(JSONObject nota,JSONObject existente,
      List<int[]> pares,JSONObject plano){
    if(existente==null)return null;
    JSONArray itsExistentes=existente.optJSONArray("itens");
    JSONArray itsNota=nota.optJSONArray("itens");
    long deltaInfiltrados=0;
    if(itsExistentes!=null&&itsNota!=null)
      for(int[] par:pares){
        JSONObject it=itsExistentes.optJSONObject(par[0]);
        JSONObject ni=itsNota.optJSONObject(par[1]);
        if(it==null||ni==null)continue;
        String[] itemMarca=Logica.itemMarcaDaNota(ni.optString("nome"));
        String marcaNota=Logica.marcaPadrao(ni.optString("marca",""));
        if(marcaNota.isEmpty())marcaNota=itemMarca[1];
        long subtotalAntes=subtotalItem(it);
        long pagoAntes=pagoItemCentavos(it);
        try{
          if(ni.optLong("descontoCentavos")>0)
            it.put("descontoCentavos",ni.optLong("descontoCentavos"));
          boolean restauraCheio=ni.optLong("totalCentavos")>0
            &&subtotalAntes!=ni.optLong("totalCentavos")
            &&pagoAntes==Math.max(0,ni.optLong("totalCentavos")
              -ni.optLong("descontoCentavos"));
          if(restauraCheio||precoDoItemHistorico(it)<=0){
            if(ni.optLong("precoCentavos")>0)
              it.put("precoCentavos",ni.optLong("precoCentavos"));
            if(ni.optLong("totalCentavos")>0)
              it.put("totalCentavos",ni.optLong("totalCentavos"));
          }
          if(marcaDoItem(it).isEmpty()&&!marcaNota.isEmpty()){
            it.put("marca",marcaNota); it.put("marcaPreferida",marcaNota); }
          String nomeLimpo=itemMarca[0];
          if(!nomeLimpo.isEmpty()
              &&!Logica.semAcento(nomeLimpo).equals(
                Logica.semAcento(it.optString("nome","")))
              &&(it.optString("nome","").trim().isEmpty()
                ||Logica.semAcento(it.optString("nome","")).equals(
                  Logica.semAcento(it.optString("descricaoNota","")))))
            it.put("nome",nomeLimpo);
          int pesoNota=pesoGramasItem(ni);
          if(pesoNota>0){
            it.put("porPeso",true); it.put("pesoGramas",pesoNota);
            if(ni.optLong("precoCentavos")>0)
              it.put("precoKgCentavos",ni.optLong("precoCentavos"));
          }
          if(it.optString("descricaoNota","").isEmpty()
              &&!ni.optString("nome","").isEmpty())
            it.put("descricaoNota",ni.optString("nome",""));
          // tamanho da embalagem da nota real vence descricao generica
          // da base ditada ("amaciante" sem tamanho, Su 16/12/2026)
          String[] tamNota=Logica.tamanhoEmbalagem(ni.optString("nome",""));
          if(Logica.tamanhoConhecido(tamNota)
              &&!Logica.tamanhoConhecido(tamanhoItem(it))){
            it.put("tamanhoEmbalagem",tamNota[2]);
            if(!ni.optString("nome","").isEmpty())
              it.put("descricaoNota",ni.optString("nome","")); }
          if(it.optString("codigoNota","").isEmpty()
              &&!ni.optString("codigo","").isEmpty())
            it.put("codigoNota",ni.optString("codigo",""));
          if(it.optString("unidade","").isEmpty()
              &&!ni.optString("unidade","").isEmpty())
            it.put("unidade",ni.optString("unidade",""));
          if(it.optInt("qtd",0)<=0)it.put("qtd",Math.max(1,ni.optInt("qtd",1)));
          it.put("atualizadoEm",System.currentTimeMillis());
        }catch(Exception e){}
        if(it.optBoolean("infiltrado"))
          deltaInfiltrados+=subtotalItem(it)-subtotalAntes;
        if(!itemPorPeso(it)&&precoPagoUnit(it)>0)
          gravarReferencia(it.optString("nome"),marcaDoItem(it),precoPagoUnit(it),tamanhoItem(it)[3],it.optString("codigoBarras",""));
      }
    try{
      if(existente.optString("chaveHash","").isEmpty())
        existente.put("chaveHash",nota.optString("chaveHash",""));
      existente.put("origem","qr"); existente.put("qrConfirmado",true);
      if(existente.optString("emitente","").isEmpty()
          &&!nota.optString("emitente","").isEmpty())
        existente.put("emitente",nota.optString("emitente",""));
      if(localDoRegistro(existente).isEmpty()
          &&!nota.optString("local","").isEmpty()){
        existente.put("local",nota.optString("local",""));
        existente.put("mercado",nota.optString("local","")); }
      if(existente.optLong("data")<=0&&nota.optLong("data")>0)
        existente.put("data",nota.optLong("data"));
      // desconto/subtotal so preenchem se faltavam e fecham com o total
      // que ja estava arquivado (total nunca muda)
      if(existente.optLong("descontoCentavos")<=0
          &&nota.optLong("descontoCentavos")>0
          &&nota.optLong("totalCentavos")==existente.optLong("totalCentavos")){
        existente.put("descontoCentavos",nota.optLong("descontoCentavos"));
        existente.put("subtotalCentavos",nota.optLong("subtotalCentavos")); }
      if(deltaInfiltrados!=0)
        existente.put("infiltradosCentavos",Math.max(0,
          existente.optLong("infiltradosCentavos")+deltaInfiltrados));
      existente.put("atualizadoEm",System.currentTimeMillis());
    }catch(Exception e){}
    tocar();
    return plano;
  }
  /** Conferencia do cupom PREPARADA de uma vez so, em background:
      reconhecimento da compra arquivada, plano de completar,
      classificacao e casamento (nota x arquivados, nota x lista)
      calculados UMA vez. A tela so desenha o resultado pronto — era
      recalcular tudo isso na thread principal, repetido, que congelava
      o app ("nao esta respondendo", ANR 15/12 no cupom do Assai). */
  public static final class ConferenciaQr{
    public JSONObject nota,existente,plano;
    public List<int[]> pares=new ArrayList<>();
    public final Map<Integer,JSONObject> existentePorNota=new HashMap<>();
    public final Map<Integer,JSONObject> daListaPorNota=new HashMap<>();
    public String[] nomePorNota=new String[0],marcaPorNota=new String[0];
    public long[] referenciaPorNota=new long[0];
    public long[] gondolaPorNota=new long[0];
    public long[] referenciaGondolaPorNota=new long[0];
  }
  public ConferenciaQr prepararConferenciaQr(JSONObject nota){
    limparReferenciasOrfas();
    ConferenciaQr c=new ConferenciaQr(); c.nota=nota;
    JSONArray its=nota==null?null:nota.optJSONArray("itens");
    int n=its==null?0:its.length();
    c.nomePorNota=new String[n]; c.marcaPorNota=new String[n];
    c.referenciaPorNota=new long[n];
    c.gondolaPorNota=new long[n]; c.referenciaGondolaPorNota=new long[n];
    // casamento nota x lista (uma vez; classificacao reaproveita)
    for(int k=0;k<n;k++){ JSONObject ni=its.optJSONObject(k); if(ni==null)continue;
      JSONObject daLista=casarComLista(ni.optString("nome"));
      if(daLista==null)
        daLista=acharItemExato(Logica.itemMarcaDaNota(ni.optString("nome"))[0]);
      if(daLista!=null)c.daListaPorNota.put(k,daLista); }
    classificarNota(nota,c.daListaPorNota);
    // reconhecimento + casamento nota x arquivados + plano (uma vez)
    c.existente=compraJaArquivada(nota);
    if(c.existente!=null){
      c.pares=casarItensQr(c.existente,nota);
      JSONArray itsEx=c.existente.optJSONArray("itens");
      if(itsEx!=null)for(int[] par:c.pares)
        c.existentePorNota.put(par[1],itsEx.optJSONObject(par[0]));
      c.plano=planoCompletarCompraQr(nota,c.existente,c.pares);
      // Compra JA arquivada: a classificacao e a do historico, nunca
      // uma classificacao nova da nota relida (video v1.24: conferencia
      // mostrava infiltrados R$ 31,57 contra R$ 26,22 do historico —
      // item da lista virava infiltrado na nota relida). Item sem par
      // arquivado nao vira infiltrado por chute.
      for(int k=0;k<n;k++){ JSONObject ni=its.optJSONObject(k);
        if(ni==null)continue;
        JSONObject ex=c.existentePorNota.get(k);
        try{
          if(ex!=null){
            ni.put("infiltrado",ex.optBoolean("infiltrado"));
            ni.put("classe",classeItem(ex));
            if(!ex.optString("origem","").isEmpty())
              ni.put("origem",ex.optString("origem"));
          } else {
            ni.put("infiltrado",false);
            ni.put("classe",TIPO_MENSAL);
          }
        }catch(Exception e){} }
    }
    // nome/marca/referencia de exibicao por item (a tela nao recalcula)
    for(int k=0;k<n;k++){ JSONObject ni=its.optJSONObject(k);
      c.nomePorNota[k]=""; c.marcaPorNota[k]="";
      if(ni==null)continue;
      String[] itemMarca=Logica.itemMarcaDaNota(ni.optString("nome"));
      String marca=Logica.marcaPadrao(ni.optString("marca",""));
      if(marca.isEmpty())marca=itemMarca[1];
      JSONObject existenteItem=c.existentePorNota.get(k);
      JSONObject daLista=c.daListaPorNota.get(k);
      if(existenteItem!=null&&marca.isEmpty())
        marca=marcaExibicao(existenteItem);
      String nome=existenteItem!=null?nomeExibicao(existenteItem)
        :daLista!=null?daLista.optString("nome"):itemMarca[0];
      c.nomePorNota[k]=nome; c.marcaPorNota[k]=marca;
      // Compra JA arquivada nao compara consigo mesma: a referencia
      // vigente veio dela (Macarrao pago 2,49 com desconto x nota
      // bruta 2,99 virava "subiu 0,50 vs ultima vez" no print da Su).
      // "Vs ultima vez" so em nota nova, contra compra anterior.
      // pago x pago anterior do mesmo item+marca, sem cair no ditado
      long ref=existenteItem!=null?0:referenciaAnteriorNaNota(nota,
        nome,marca,Logica.tamanhoEmbalagem(ni.optString("nome",""))[3],
        ni.optString("codigoBarras",""),ni.optString("codigo",""),false);
      c.referenciaPorNota[k]=ref;
      // gondola ditada por ela (item peguei com preco da prateleira),
      // separada do preco da nota; gondola x gondola anterior
      long gondola=0;
      if(daLista!=null&&"peguei".equals(daLista.optString("status")))
        gondola=daLista.optLong("precoGondolaCentavos")>0
          ?daLista.optLong("precoGondolaCentavos")
          :daLista.optLong("precoCentavos");
      c.gondolaPorNota[k]=gondola;
      c.referenciaGondolaPorNota[k]=existenteItem!=null?0
        :referenciaAnteriorNaNota(nota,nome,marca,
          Logica.tamanhoEmbalagem(ni.optString("nome",""))[3],
          ni.optString("codigoBarras",""),ni.optString("codigo",""),true); }
    return c; }
  /** Unidade da nota pro papel em rolos: PT/pacote = pacote
      fechado (multiplica); UN/unidade/rolo = ja em unidades (nao
      multiplica); sem unidade = pacote (nota antiga/manual). */
  static String unidadeNotaPapel(String unidade){
    String u=Logica.semAcento(unidade==null?"":unidade.trim());
    if(u.isEmpty())return "pacote";
    if(u.equals("pt")||u.startsWith("pacote")||u.equals("pct"))
      return "pacote";
    return "unidade"; }
  /** Arquiva a nota conferida no historico. Retorna o registro, ou null se
      ja estava arquivada (nesse caso associa o hash ao registro existente). */
  public JSONObject arquivarNota(JSONObject nota,boolean fecharLista){
    JSONObject existente=compraJaArquivada(nota);
    if(existente!=null){
      // ja arquivada: completa com o que a nota traz (descontos
      // discriminados etc.), sem duplicar e sem mudar o total
      completarCompraQr(nota);
      return null;
    }
    classificarNota(nota);
    if(nota.optBoolean("classeIncerta")
        &&!nota.optBoolean("classeEscolhida"))return null;
    JSONArray comprados=new JSONArray(); long infiltrados=0,referenciaTotal=0;
    JSONObject refs=raiz.optJSONObject("referencias");
    Set<String> casados=new HashSet<>();
    JSONArray notaItens=nota.optJSONArray("itens");
    if(notaItens!=null) for(int k=0;k<notaItens.length();k++){
      JSONObject ni=notaItens.optJSONObject(k); if(ni==null)continue;
      String[] itemMarca=Logica.itemMarcaDaNota(ni.optString("nome"));
      String marcaNota=Logica.marcaPadrao(ni.optString("marca",""));
      if(marcaNota.isEmpty())marcaNota=itemMarca[1];
      JSONObject daLista=casarComLista(ni.optString("nome"));
      if(daLista==null)daLista=acharItemExato(itemMarca[0]);
      boolean infiltrado=ni.optBoolean("infiltrado");
      String nome=Logica.nomePadrao(daLista!=null?daLista.optString("nome"):itemMarca[0]);
      if(daLista!=null)casados.add(daLista.optString("id"));
      if(marcaNota.isEmpty()&&daLista!=null)marcaNota=marcaPreferida(daLista);
      long ref=referenciaPagoAnterior(nome,marcaNota,
        Logica.tamanhoEmbalagem(ni.optString("nome",""))[3]);
      JSONObject item=novoItem(nome,daLista!=null?daLista.optString("categoria")
        :Logica.categoriaSugerida(nome),Math.max(1,ni.optInt("qtd",1)),ref,marcaNota);
      try{
        item.put("id","qr-"+nota.optString("chaveHash","").substring(0,Math.min(8,nota.optString("chaveHash","").length()))+"-"+k);
        item.put("status","peguei"); item.put("infiltrado",infiltrado);
        boolean porPesoNota=ni.optBoolean("porPeso")
          ||pesoGramasItem(ni)>0;
        item.put("porPeso",porPesoNota);
        item.put("pesoGramas",pesoGramasItem(ni));
        // quantas unidades vieram (ela responde na conferencia);
        // 0 = nao respondeu, nao inventa
        item.put("unidades",Math.max(0,ni.optInt("unidades")));
        item.put("precoKgCentavos",porPesoNota?ni.optLong("precoCentavos"):0);
        // gondola ditada preservada, separada do preco da nota
        long gondolaNota=0;
        if(daLista!=null&&"peguei".equals(daLista.optString("status")))
          gondolaNota=daLista.optLong("precoGondolaCentavos")>0
            ?daLista.optLong("precoGondolaCentavos")
            :daLista.optLong("precoCentavos");
        if(gondolaNota>0)item.put("precoGondolaCentavos",gondolaNota);
        item.put("descricaoNota",ni.optString("nome",""));
        String saborNota=daLista!=null?saborItem(daLista)
          :Logica.saborProduto(itemMarca[0],marcaNota);
        if(!saborNota.isEmpty())item.put("sabor",saborNota);
        String[] tamNota=Logica.tamanhoEmbalagem(ni.optString("nome",""));
        if(Logica.tamanhoConhecido(tamNota))
          item.put("tamanhoEmbalagem",tamNota[2]);
        item.put("unidade",ni.optString("unidade",""));
        item.put("precoCentavos",ni.optLong("precoCentavos"));
        item.put("totalCentavos",ni.optLong("totalCentavos"));
        item.put("descontoCentavos",ni.optLong("descontoCentavos"));
        item.put("codigoNota",ni.optString("codigo",""));
        item.put("origem",ni.optString("origem","desconhecido"));
        item.put("classe",classeItem(ni));
        if(ni.optBoolean("classeManual"))item.put("classeManual",true);
      }catch(Exception e){}
      comprados.put(item);
      if(infiltrado) infiltrados+=ni.optLong("totalCentavos");
      // referencia gravada pelo valor pago (so desconto discriminado)
      JSONObject falta=acharFalta(nome); if(falta!=null)resolverFalta(falta);
      if(daLista!=null&&daLista.optBoolean("guardadoArmario")){
        // ja guardado por confirmacao explicita: QR nao soma de novo
      } else if(itemPorPeso(ni)) // nota em gramas + unidades que ela contou
        somarEstoquePeso(nome,Math.max(0,ni.optInt("unidades")),
          pesoGramasItem(ni),marcaNota);
      else somarEstoque(nome,Math.max(1,ni.optInt("qtd",1)),
        daLista!=null?Math.max(1,daLista.optInt("qtd",1)):Math.max(1,ni.optInt("qtd",1)),
        marcaNota,Logica.tamanhoEmbalagem(ni.optString("nome",""))[2],
        ni.optString("codigoBarras",""),
        daLista!=null?saborItem(daLista)
          :Logica.saborProduto(itemMarca[0],marcaNota),
        // papel: unidade da nota manda — UN/unidade/rolo ja e a
        // quantidade em rolos, nao multiplica pelo pacote; PT/
        // pacote multiplica; sem unidade, pacote fechado (legado)
        unidadeNotaPapel(ni.optString("unidade","")));
    }
    long subtotal=nota.optLong("subtotalCentavos"), desconto=nota.optLong("descontoCentavos");
    long[] compPagoNota=comparativoPago(comprados);
    for(int k=0;k<comprados.length();k++){ JSONObject it=comprados.optJSONObject(k);
      if(it!=null&&precoPagoUnit(it)>0){
        gravarReferencia(it.optString("nome"),marcaDoItem(it),precoPagoUnit(it),tamanhoItem(it)[3],it.optString("codigoBarras",""));
        // gondola so quando ela ditou; nota sozinha nao inventa gondola
        gravarReferenciaGondola(it.optString("nome"),marcaDoItem(it),
          it.optLong("precoGondolaCentavos"),tamanhoItem(it)[3]); } }
    String local=nota.optString("local","");
    JSONObject reg=new JSONObject(); try{
      reg.put("id","qr-"+nota.optString("chaveHash",UUID.randomUUID().toString()));
      reg.put("chaveHash",nota.optString("chaveHash",""));
      reg.put("origem","qr"); reg.put("qrConfirmado",true);
      reg.put("data",nota.optLong("data")>0?nota.optLong("data"):System.currentTimeMillis());
      reg.put("arquivadoEm",System.currentTimeMillis());
      reg.put("atualizadoEm",System.currentTimeMillis());
      reg.put("itens",comprados); reg.put("subtotalCentavos",subtotal);
      reg.put("infiltradosCentavos",infiltrados); reg.put("descontoCentavos",desconto);
      reg.put("limiteCentavos",limite());
      reg.put("mercado",local); reg.put("local",local);
      reg.put("emitente",nota.optString("emitente",""));
      reg.put("comparativoPagoCentavos",compPagoNota[0]);
      reg.put("comparativoItens",(int)compPagoNota[1]);
      long[] divGondola=divergenciasGondola(comprados,null,null);
      reg.put("alertaGondolaCentavos",divGondola[0]);
      reg.put("economiaGondolaCentavos",divGondola[1]);
      reg.put("totalCentavos",nota.optLong("totalCentavos"));
      aplicarTipoCompra(reg);
      historico().put(reg);
      if(!local.isEmpty())registrarLocalUsado(local);
      if(fecharLista){
        JSONArray proxima=new JSONArray(); JSONArray a=itens();
        for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
          if(i==null)continue;
          if(i.optBoolean("excluido")){ proxima.put(i); continue; }
          if(casados.contains(i.optString("id"))){
            // comprado pela nota: vira lapide (sumir do array
            // ressuscitava na fusao com copia antiga)
            try{ i.put("excluido",true);
              i.put("atualizadoEm",System.currentTimeMillis()); }
            catch(Exception e){}
            proxima.put(i); continue; }
          if("peguei".equals(i.optString("status"))){
            // carrinho de OUTRO contexto (semanal x mensal) ou item
            // riscado que nao veio nesta nota: intacto, nao reseta
            // status/preco/flag ao arquivar o QR
            proxima.put(i); continue; }
          try{ JSONObject n=new JSONObject(i.toString());
            n.put("status","pendente"); n.put("infiltrado",false);
            n.put("precoCentavos",0); n.put("totalCentavos",JSONObject.NULL);
            n.put("atualizadoEm",System.currentTimeMillis());
            n.put("marca","");
            long refMarca=referencia(n.optString("nome"),marcaPreferida(n));
            if(refMarca>0)n.put("precoRefCentavos",refMarca);
            proxima.put(n); }catch(Exception e){} }
        raiz.put("itens",proxima);
        raiz.put("localCompra",""); raiz.put("localCompraEm",System.currentTimeMillis());
      }
    }catch(Exception e){}
    tocar(); return reg;
  }


  // ---------- mensal x compra por fora (flag da Su) ----------
  /** Flag visivel: 🛒 Mensal x 🧺 Extra. Cada compra tem tipo
      (mensal/por-fora/mista) e cada item sabe origem e classe.
      Infiltrado = extra desconhecido DENTRO da compra mensal. */
  public static final String TIPO_MENSAL="mensal", TIPO_POR_FORA="por-fora", TIPO_MISTA="mista";
  public static String flagTipo(String tipo){
    return TIPO_POR_FORA.equals(tipo)?"🧺 Extra"
      :(TIPO_MISTA.equals(tipo)?"🛒🧺 Mista":"🛒 Mensal"); }
  public static String flagClasse(JSONObject item){
    return TIPO_POR_FORA.equals(classeItem(item))?"🧺 Extra":"🛒 Mensal"; }
  public static String classeItem(JSONObject item){
    if(item==null)return TIPO_MENSAL;
    String c=item.optString("classe","");
    if(TIPO_MENSAL.equals(c)||TIPO_POR_FORA.equals(c))return c;
    return item.optBoolean("infiltrado")?TIPO_POR_FORA:TIPO_MENSAL; }
  public JSONObject decisoesDestino(){
    JSONObject d=raiz.optJSONObject("decisoesDestino");
    if(d==null){ d=new JSONObject(); try{raiz.put("decisoesDestino",d);}catch(Exception e){} }
    return d; }
  public JSONArray atalhosSemanal(){
    JSONArray a=raiz.optJSONArray("atalhosSemanal");
    if(a==null){ a=new JSONArray(); try{raiz.put("atalhosSemanal",a);}catch(Exception e){} }
    return a; }
  /** De onde o item veio: mensal (modelo), falta, receita ou desconhecido. */
  public String origemItem(String nome){
    String chave=Logica.semAcento(Logica.tipoProduto(nome,""));
    JSONObject decisao=decisoesDestino().optJSONObject(chave);
    if(decisao==null)decisao=decisoesDestino().optJSONObject(
      Logica.semAcento(Logica.nomePadrao(nome)));
    if(decisao!=null){
      if("mensal".equals(decisao.optString("destino")))return "mensal";
      if("semanal".equals(decisao.optString("destino")))return "falta"; }
    JSONObject naLista=acharItemExato(nome);
    if(naLista!=null&&!naLista.optBoolean("infiltrado"))
      return itemSemanal(naLista)?"semanal":"mensal";
    if(acharFalta(nome)!=null)return "falta";
    JSONArray at=atalhosSemanal();
    for(int k=0;k<at.length();k++)
      if(Logica.semAcento(Logica.tipoProduto(at.optString(k),""))
          .equals(chave))return "falta";
    JSONArray recs=raiz.optJSONArray("receitas");
    if(recs!=null) for(int k=0;k<recs.length();k++){ JSONObject r=recs.optJSONObject(k);
      if(r==null||r.optBoolean("excluido")||r.optJSONArray("ingredientes")==null)continue;
      JSONArray ings=r.optJSONArray("ingredientes");
      for(int j=0;j<ings.length();j++){ JSONObject ing=ings.optJSONObject(j);
        if(ing!=null&&Logica.semAcento(
            Logica.tipoProduto(ing.optString("nome"),"")).equals(chave))
          return "receita"; } }
    return "desconhecido"; }
  /** Classifica os itens de uma nota (mutando a nota): origem, classe e
      infiltrado. Troca manual dela (classeManual) sempre vence. */
  public void classificarNota(JSONObject nota){
    classificarNota(nota,null); }
  /** Classifica reaproveitando o casamento com a lista ja calculado no
      preparo (daListaPorNota pode ser null: calcula aqui). */
  public boolean temModeloMensal(){
    JSONArray a=itens(); if(a==null)return false;
    for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
      if(i!=null&&!i.optBoolean("excluido")&&!itemSemanal(i)
          &&!i.optBoolean("infiltrado"))return true; }
    return false; }
  public void classificarNota(JSONObject nota,
      Map<Integer,JSONObject> daListaPorNota){
    JSONArray its=nota.optJSONArray("itens"); if(its==null)return;
    // Apos reset/sem modelo mensal, desconhecido NAO vira Extra por
    // presuncao (nota Assai dez/2026 da Su): fica incerto, com sugestao
    // Mensal em compra grande, e arquivar exige toque explicito dela.
    boolean incerta=!temModeloMensal()&&!nota.optBoolean("classeEscolhida");
    long totalNota=nota.optLong("totalCentavos");
    boolean compraGrande=its.length()>=8||totalNota>=10000;
    try{ nota.put("classeIncerta",incerta);
      nota.put("classeSugerida",incerta&&compraGrande?TIPO_MENSAL:"");
    }catch(Exception e){}
    long mensalBruto=0, foraBruto=0;
    for(int k=0;k<its.length();k++){ JSONObject ni=its.optJSONObject(k); if(ni==null)continue;
      String[] itemMarca=Logica.itemMarcaDaNota(ni.optString("nome"));
      JSONObject daLista=daListaPorNota!=null?daListaPorNota.get(k)
        :casarComLista(ni.optString("nome"));
      if(daLista==null&&daListaPorNota==null)
        daLista=acharItemExato(itemMarca[0]);
      String nome=daLista!=null?daLista.optString("nome"):itemMarca[0];
      String origemGravada=daLista==null?"":daLista.optString("origem","");
      String origem=daLista!=null&&!daLista.optBoolean("infiltrado")
        ?("semanal".equals(origemGravada)||"falta".equals(origemGravada)
          ?"semanal":"mensal"):origemItem(nome);
      // incerta = PENDENTE de verdade: classe vazia, item nao nasce
      // "Agora: Mensal" sem toque dela (video 17/12/2026)
      String classe=ni.optBoolean("classeManual")
        ?classeItem(ni):(incerta?""
          :("mensal".equals(origem)?TIPO_MENSAL:TIPO_POR_FORA));
      try{ ni.put("origem",origem); ni.put("classe",classe); }catch(Exception e){}
      if(TIPO_MENSAL.equals(classe))mensalBruto+=ni.optLong("totalCentavos");
      else if(TIPO_POR_FORA.equals(classe))
        foraBruto+=ni.optLong("totalCentavos"); }
    boolean contextoMensal=mensalBruto>0&&mensalBruto>=foraBruto;
    for(int k=0;k<its.length();k++){ JSONObject ni=its.optJSONObject(k); if(ni==null)continue;
      boolean infiltrado=!incerta&&contextoMensal&&!ni.optBoolean("classeManual")
        &&"desconhecido".equals(ni.optString("origem"));
      try{ ni.put("infiltrado",infiltrado); }catch(Exception e){} } }
  /** Recalcula tipo + splits (mensal/por fora) de um registro a partir dos
      itens, rateando o desconto. Infiltrado conta dentro da mensal. */
  public static void aplicarTipoCompra(JSONObject reg){
    JSONArray its=reg.optJSONArray("itens");
    long mensalBruto=0, foraBruto=0, infiltrados=0;
    if(its!=null) for(int k=0;k<its.length();k++){ JSONObject it=its.optJSONObject(k);
      if(it==null)continue;
      long sub=subtotalItem(it);
      if(it.optBoolean("infiltrado")){ infiltrados+=sub; mensalBruto+=sub; }
      else if(TIPO_POR_FORA.equals(classeItem(it)))foraBruto+=sub;
      else mensalBruto+=sub; }
    long subtotal=reg.has("subtotalCentavos")?reg.optLong("subtotalCentavos")
      :mensalBruto+foraBruto;
    long desconto=reg.optLong("descontoCentavos");
    long total=reg.has("totalCentavos")?reg.optLong("totalCentavos"):subtotal-desconto;
    long bruto=mensalBruto+foraBruto;
    long mensal, fora;
    if(bruto<=0){ mensal=total; fora=0; }
    else if(foraBruto==0){ mensal=total; fora=0; }
    else if(mensalBruto==0){ mensal=0; fora=total; }
    else { mensal=Math.round((double)total*mensalBruto/bruto); fora=total-mensal; }
    try{ reg.put("infiltradosCentavos",infiltrados);
      reg.put("mensalCentavos",mensal); reg.put("porForaCentavos",fora);
      reg.put("tipo",fora==0?TIPO_MENSAL:(mensal==0?TIPO_POR_FORA:TIPO_MISTA));
    }catch(Exception e){} }
  public static String tipoCompra(JSONObject reg){
    String t=reg==null?"":reg.optString("tipo","");
    if(TIPO_MENSAL.equals(t)||TIPO_POR_FORA.equals(t)||TIPO_MISTA.equals(t))return t;
    if(reg!=null&&reg.has("mensalCentavos")&&reg.has("porForaCentavos")){
      long m=reg.optLong("mensalCentavos"), f=reg.optLong("porForaCentavos");
      return f==0?TIPO_MENSAL:(m==0?TIPO_POR_FORA:TIPO_MISTA); }
    return TIPO_MENSAL; }
  public static long mensalDaCompra(JSONObject reg){
    if(reg.has("mensalCentavos"))return reg.optLong("mensalCentavos");
    return TIPO_POR_FORA.equals(tipoCompra(reg))?0:reg.optLong("totalCentavos"); }
  public static long porForaDaCompra(JSONObject reg){
    if(reg.has("porForaCentavos"))return reg.optLong("porForaCentavos");
    return TIPO_POR_FORA.equals(tipoCompra(reg))?reg.optLong("totalCentavos"):0; }
  /** Migra compras antigas sem tipo (ex.: a de hoje, toda "infiltrada",
      vira por fora; a base de 13/12 continua mensal com infiltrados).
      Nao toca em valor/item da nota — so classificacao. Idempotente. */
  public int garantirTipos(){
    int mudados=0; JSONArray h=historicoVisivel();
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k);
      if(r==null)continue;
      // nome limpo + marca + peso mesmo em compra ja classificada
      // (arquivada antes das regras: "Bisc marilan mantei" nao aparece cru;
      // descricao original fica guardada, valor da nota nao se toca)
      JSONArray itsN=r.optJSONArray("itens");
      if(itsN!=null) for(int j=0;j<itsN.length();j++){
        JSONObject it=itsN.optJSONObject(j); if(it==null)continue;
        try{
          String bruto=it.optString("descricaoNota","");
          if(bruto.isEmpty())bruto=it.optString("nome","");
          String limpo=nomeExibicao(it), marcaLimpa=marcaExibicao(it);
          boolean mudou=false;
          if(!limpo.equals(it.optString("nome"))){
            if(it.optString("descricaoNota","").isEmpty())
              it.put("descricaoNota",bruto);
            it.put("nome",limpo); mudou=true; }
          if(marcaDoItem(it).isEmpty()&&!marcaLimpa.isEmpty()){
            it.put("marca",marcaLimpa); it.put("marcaPreferida",marcaLimpa);
            mudou=true; }
          int peso=pesoGramasItem(it);
          if(peso>0&&(!it.optBoolean("porPeso")||it.optInt("pesoGramas")!=peso)){
            it.put("porPeso",true); it.put("pesoGramas",peso);
            if(it.optLong("precoKgCentavos")==0)
              it.put("precoKgCentavos",it.optLong("precoCentavos"));
            mudou=true; }
          if(mudou)mudados++;
        }catch(Exception e){} }
      if(r.has("tipo"))continue;
      JSONArray its=r.optJSONArray("itens"); if(its==null)continue;
      boolean temMensal=false;
      for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
        if(it!=null&&!it.optBoolean("infiltrado"))temMensal=true; }
      for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
        if(it==null)continue;
        try{
          if(!it.has("origem"))
            it.put("origem",it.optBoolean("infiltrado")
              ?origemItem(it.optString("nome")):"mensal");
          if(!temMensal&&it.optBoolean("infiltrado")){
            it.put("infiltrado",false); it.put("classe",TIPO_POR_FORA); }
          else if(!it.has("classe"))
            it.put("classe",it.optBoolean("infiltrado")
              ||!"mensal".equals(it.optString("origem"))
              ?TIPO_POR_FORA:TIPO_MENSAL);
        }catch(Exception e){} }
      aplicarTipoCompra(r); mudados++; }
    if(mudados>0)tocar();
    return mudados; }
  /** Escolha da Su na conferencia: a nota INTEIRA e Mensal ou Extra
      (16/12: nota antiga de novembro caiu Mista porque so parte casou
      com o modelo atual; ela confirma o que a compra era). Marca
      classeManual em todos: a classificacao automatica nao desfaz. */
  public static void definirClasseNota(JSONObject nota,String tipo){
    if(nota==null||(!TIPO_MENSAL.equals(tipo)&&!TIPO_POR_FORA.equals(tipo)))return;
    JSONArray its=nota.optJSONArray("itens"); if(its==null)return;
    try{ nota.put("classeEscolhida",true);
      nota.put("classeIncerta",false); }catch(Exception e){}
    for(int k=0;k<its.length();k++){ JSONObject it=its.optJSONObject(k);
      if(it==null)continue;
      try{ it.put("classe",tipo); it.put("classeManual",true);
        it.put("infiltrado",false); }catch(Exception e){} } }
  /** Reclassifica a compra inteira (mensal ou por fora). SO a
      classificacao: item/valor/local/data de compra QR continuam
      travados (regra dela) — mas Mensal x Extra e decisao dela,
      principalmente em nota antiga (16/11 era a mensal de novembro). */
  public boolean reclassificarCompra(JSONObject r,String tipo){
    if(r==null)return false;
    if(!TIPO_MENSAL.equals(tipo)&&!TIPO_POR_FORA.equals(tipo))return false;
    JSONArray its=r.optJSONArray("itens");
    if(its!=null) for(int k=0;k<its.length();k++){ JSONObject it=its.optJSONObject(k);
      if(it==null)continue;
      try{ it.put("classe",tipo); it.put("classeManual",true);
        it.put("infiltrado",false); }catch(Exception e){} }
    aplicarTipoCompra(r);
    try{ r.put("atualizadoEm",System.currentTimeMillis()); }catch(Exception e){}
    tocar(); return true; }
  /** {mensal, porFora, total} do mes — limite mensal so conta a mensal. */
  public long[] totaisDoMes(int ano,int mes){
    long mensal=0, fora=0; JSONArray h=historicoVisivel(); Calendar cal=Calendar.getInstance();
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k); if(r==null)continue;
      cal.setTimeInMillis(r.optLong("data"));
      if(cal.get(Calendar.YEAR)!=ano||cal.get(Calendar.MONTH)!=mes)continue;
      mensal+=mensalDaCompra(r); fora+=porForaDaCompra(r); }
    return new long[]{mensal,fora,mensal+fora}; }
  /** Itens por fora repetidos (>=2 compras) esperando a pergunta de promocao. */
  public List<JSONObject> candidatosPromocao(){
    Map<String,JSONObject> porItem=new LinkedHashMap<>();
    Map<String,Set<String>> comprasPorItem=new LinkedHashMap<>();
    JSONArray h=historicoVisivel();
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k);
      if(r==null||r.optJSONArray("itens")==null)continue;
      JSONArray its=r.optJSONArray("itens");
      for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
        if(it==null||it.optBoolean("infiltrado")
          ||!TIPO_POR_FORA.equals(classeItem(it)))continue;
        String tipo=Logica.tipoProduto(nomeExibicao(it),marcaExibicao(it));
        String sabor=saborItem(it);
        if(sabor.isEmpty())
          sabor=Logica.saborProduto(nomeExibicao(it),marcaExibicao(it));
        String chave=Logica.semAcento(tipo)+"|"+Logica.semAcento(sabor);
        comprasPorItem.computeIfAbsent(chave,x->new HashSet<>())
          .add(r.optString("id"));
        JSONObject cand=porItem.get(chave);
        if(cand==null){ cand=new JSONObject();
          try{ cand.put("nome",tipo);
            if(!sabor.isEmpty())cand.put("sabor",sabor);
            cand.put("categoria",it.optString("categoria","Outros"));
            cand.put("marcaPreferida",marcaDoItem(it)); }catch(Exception e){}
          porItem.put(chave,cand); }
        else if(cand.optString("marcaPreferida","").isEmpty()
          &&!marcaDoItem(it).isEmpty())
          try{ cand.put("marcaPreferida",marcaDoItem(it)); }catch(Exception e){} } }
    List<JSONObject> out=new ArrayList<>();
    for(Map.Entry<String,JSONObject> e:porItem.entrySet()){
      int vezes=comprasPorItem.get(e.getKey()).size();
      if(vezes<2)continue;
      if(acharItemExato(e.getValue().optString("nome"))!=null)continue;
      // definirDestinoItem grava a decisao so pela chave do tipo;
      // sem a busca alternativa o "Agora nao" nunca era achado e
      // o card voltava sempre (Su 18/12/2026)
      JSONObject decisao=decisoesDestino().optJSONObject(e.getKey());
      if(decisao==null){
        String chaveTipo=e.getKey();
        int barra=chaveTipo.indexOf('|');
        if(barra>0)chaveTipo=chaveTipo.substring(0,barra);
        decisao=decisoesDestino().optJSONObject(chaveTipo); }
      if(decisao!=null){
        String destino=decisao.optString("destino");
        if("mensal".equals(destino)||"semanal".equals(destino))continue;
        if("nao".equals(destino)&&vezes<decisao.optInt("vezesQuandoRecusou")+3)
          continue; }
      try{ e.getValue().put("vezes",vezes); }catch(Exception ex){}
      out.add(e.getValue()); }
    return out; }
  /** Destino decidido por ela: mensal entra no modelo, semanal vira
      atalho da Falta, nao silencia a pergunta por um bom tempo. */
  public void definirDestinoItem(String nome,String destino){
    String chave=Logica.semAcento(Logica.tipoProduto(nome,""));
    int vezes=0; Set<String> compras=new HashSet<>();
    List<Integer> qtds=new ArrayList<>(); String marca="", categoria="Outros";
    JSONArray h=historicoVisivel();
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k);
      if(r==null||r.optJSONArray("itens")==null)continue;
      JSONArray its=r.optJSONArray("itens");
      for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
        if(it==null||!Logica.semAcento(Logica.tipoProduto(
            nomeExibicao(it),marcaExibicao(it))).equals(chave))continue;
        if(TIPO_POR_FORA.equals(classeItem(it))&&!it.optBoolean("infiltrado")
            &&compras.add(r.optString("id")))vezes++;
        qtds.add(Math.max(1,it.optInt("qtd",1)));
        if(marca.isEmpty())marca=marcaDoItem(it);
        categoria=it.optString("categoria",categoria); } }
    try{ JSONObject d=new JSONObject();
      d.put("nome",Logica.tipoProduto(nome,"")); d.put("destino",destino);
      d.put("vezesQuandoRecusou",vezes);
      d.put("atualizadoEm",System.currentTimeMillis());
      decisoesDestino().put(chave,d);
      if("mensal".equals(destino)&&acharItemExato(nome)==null){
        int qtdHabitual=mediana(qtds);
        adicionar(novoItem(nome,categoria,qtdHabitual,
          referencia(nome,marca),marca));
        definirEstoque(nome,-1,qtdHabitual,marca); }
      if("semanal".equals(destino)){
        boolean ja=false; JSONArray at=atalhosSemanal();
        for(int k=0;k<at.length();k++)
          if(Logica.semAcento(Logica.tipoProduto(at.optString(k),""))
              .equals(chave))ja=true;
        if(!ja)at.put(Logica.tipoProduto(nome,"")); }
    }catch(Exception e){}
    tocar(); }

  // ---------- receitas ----------
  public JSONArray receitas(){
    JSONArray r=raiz.optJSONArray("receitas");
    if(r==null){ r=new JSONArray();
      try{ JSONObject exemplo=new JSONObject();
        exemplo.put("id","receita-exemplo-parmegiana");
        exemplo.put("nome","Bife à parmegiana");
        exemplo.put("exemplo",true);
        JSONArray ings=new JSONArray();
        for(String nomeIng:new String[]{"Bife","Queijo mussarela","Molho de tomate",
            "Farinha de rosca","Ovo","Óleo"}){
          JSONObject ing=new JSONObject(); ing.put("nome",nomeIng);
          ing.put("qtd",1); ing.put("tem",false); ings.put(ing); }
        exemplo.put("ingredientes",ings);
        exemplo.put("data",System.currentTimeMillis());
        exemplo.put("atualizadoEm",System.currentTimeMillis());
        exemplo.put("excluido",false);
        r.put(exemplo); raiz.put("receitas",r);
      }catch(Exception e){}
    }
    return r;
  }
  public JSONObject adicionarReceita(String nome,List<String> ingredientes){
    JSONObject rec=new JSONObject();
    try{ rec.put("id",UUID.randomUUID().toString()); rec.put("nome",Logica.nomePadrao(nome));
      JSONArray ings=new JSONArray();
      if(ingredientes!=null) for(String nomeIng:ingredientes){
        if(nomeIng==null||nomeIng.trim().isEmpty())continue;
        JSONObject ing=new JSONObject(); ing.put("nome",Logica.nomePadrao(nomeIng));
        ing.put("qtd",1); ing.put("tem",false); ings.put(ing); }
      rec.put("ingredientes",ings); rec.put("data",System.currentTimeMillis());
      rec.put("atualizadoEm",System.currentTimeMillis()); rec.put("excluido",false);
      receitas().put(rec);
    }catch(Exception e){}
    tocar(); return rec;
  }
  /** Exclui a receita (lapide, pra fusao propagar e nao ressuscitar). */
  public void excluirReceita(JSONObject rec){
    if(rec==null)return;
    try{ rec.put("excluido",true);
      rec.put("atualizadoEm",System.currentTimeMillis()); }catch(Exception e){}
    tocar(); }
  /** Tem no armario? Cruzamento EXATO receita x estoque (Su
      17/12/2026: leite condensado constava tem so porque tinha
      leite). Mesmo tipo inteiro, plural simples (ovo/ovos); leite
      NAO cobre leite condensado, acucar cobre acucar refinado so
      se o tipo canonico for o mesmo. Sem prefixo, sem chute. */
  static String chaveIngrediente(String nome){
    String t=Logica.semAcento(Logica.tipoProduto(
      nome==null?"":nome,"")).trim();
    String[] partes=t.split("\\s+");
    for(int k=0;k<partes.length;k++)
      if(partes[k].length()>3&&partes[k].endsWith("s"))
        partes[k]=partes[k].substring(0,partes[k].length()-1);
    String chave=String.join(" ",partes);
    // qualificadores que nao mudam o ingrediente (mas leite
    // condensado continua outro produto, nao entra aqui)
    if(chave.equals("acucar refinado")||chave.equals("acucar cristal"))
      return "acucar";
    if(chave.equals("leite integral")||chave.equals("leite desnatado")
        ||chave.equals("leite semidesnatado"))return "leite";
    if(chave.equals("oleo de soja"))return "oleo";
    return chave; }
  public boolean temNoEstoque(String nomeIngrediente){
    String chave=chaveIngrediente(nomeIngrediente);
    if(chave.isEmpty())return false;
    JSONArray a=estoque();
    for(int k=0;k<a.length();k++){ JSONObject e=a.optJSONObject(k);
      if(e==null||e.optBoolean("excluido"))continue;
      if(!chaveIngrediente(e.optString("nome","")).equals(chave))
        continue;
      if(e.optInt("tem")>0||e.optInt("pesoGramas")>0
          ||temTotalEstoque(e)>0)return true;
      JSONArray vs=e.optJSONArray("variantes");
      if(vs!=null)for(int j=0;j<vs.length();j++){
        JSONObject v=vs.optJSONObject(j);
        if(v!=null&&!v.optBoolean("excluido")
          &&(v.optInt("tem")>0||v.optInt("pesoGramas")>0))
          return true; } }
    return false; }
  /** Ingrediente da lista da receita: linha propria, separada da
      Falta semanal; so junta com a mesma receita. Nao zera estoque
      (nao e "acabou") nem adota falta normal/automatica. */
  public JSONObject adicionarFaltaReceita(String nome,int qtd,
      String unidade,String receitaNome){
    long agora=System.currentTimeMillis();
    JSONArray a=faltas(); JSONObject f=null;
    for(int k=0;k<a.length();k++){ JSONObject x=a.optJSONObject(k);
      if(x!=null&&!x.optBoolean("excluido")
          &&"receita".equals(x.optString("origem"))
          &&Logica.semAcento(x.optString("receitaNome",""))
            .equals(Logica.semAcento(receitaNome==null?"":receitaNome))
          &&Logica.mesmoProduto(x.optString("nome"),marcaDoItem(x),
              tamanhoItem(x)[3],"",nome,"",
              Logica.tamanhoEmbalagem(nome)[3],"")
          &&Logica.semAcento(saborItem(x)).equals(
              Logica.semAcento(Logica.saborProduto(nome,"")))){ f=x; break; } }
    try{ if(f==null){ f=new JSONObject();
        f.put("id",UUID.randomUUID().toString());
        f.put("nome",Logica.tipoProduto(nome,""));
        String sabor=Logica.saborProduto(nome,"");
        if(!sabor.isEmpty())f.put("sabor",sabor);
        f.put("categoria",Logica.categoriaSugerida(nome));
        f.put("data",agora); f.put("excluido",false); a.put(f); }
      f.put("qtd",Math.max(1,qtd));
      f.put("unidade",unidade==null||unidade.isEmpty()?"un":unidade);
      f.put("automatica",false); f.put("origem","receita");
      f.put("receitaNome",receitaNome==null?"":receitaNome);
      f.put("atualizadoEm",agora);
    }catch(Exception e){}
    tocar(); return f; }
  /** Cozinhar (Su 17/12/2026, troca Aceitar por Cozinhar): cruza
      tem/falta ja feito na tela, salva em Minhas receitas com
      preparo+fonte e cria a lista da receita na Semanal so com o
      que falta, com quantidade. Devolve quantos faltantes subiram. */
  public int cozinharReceita(String nome,JSONArray ingredientes,
      String preparo,String fonte,String url){
    return salvarReceitaCompleta(nome,ingredientes,preparo,fonte,url,true); }
  /** Salva em Minhas receitas; criarLista=true e o Cozinhar (lista
      da receita separada so com faltantes), false so guarda. */
  public int salvarReceitaCompleta(String nome,JSONArray ingredientes,
      String preparo,String fonte,String url,boolean criarLista){
    JSONObject rec=null;
    JSONArray recs=receitas();
    for(int k=0;k<recs.length();k++){ JSONObject r=recs.optJSONObject(k);
      if(r!=null
        &&Logica.semAcento(r.optString("nome"))
          .equals(Logica.semAcento(nome))){ rec=r; break; } }
    if(rec==null){ rec=new JSONObject(); recs.put(rec); }
    int faltantes=0;
    try{ if(rec.optString("id").isEmpty())
        rec.put("id",UUID.randomUUID().toString());
      rec.put("nome",Logica.nomePadrao(nome));
      rec.put("pasta","Minhas receitas");
      rec.put("exemplo",false); rec.put("excluido",false);
      if(preparo!=null&&!preparo.isEmpty())rec.put("preparo",preparo);
      if(fonte!=null&&!fonte.isEmpty())rec.put("fonte",fonte);
      if(url!=null&&!url.isEmpty())rec.put("url",url);
      rec.put("ingredientes",ingredientes);
      rec.put("atualizadoEm",System.currentTimeMillis());
    }catch(Exception e){}
    if(criarLista&&ingredientes!=null)
      for(int k=0;k<ingredientes.length();k++){
      JSONObject ing=ingredientes.optJSONObject(k);
      if(ing==null||ing.optBoolean("tem"))continue;
      adicionarFaltaReceita(ing.optString("nome"),
        Math.max(1,ing.optInt("qtd",1)),
        ing.optString("unidade","un"),nome);
      faltantes++; }
    tocar(); return faltantes; }
  /** Compatibilidade: nome antigo do Cozinhar. */
  public int aceitarReceita(String nome,JSONArray ingredientes,
      String preparo,String fonte,String url){
    return cozinharReceita(nome,ingredientes,preparo,fonte,url); }
  /** Excluir DO CARRINHO sem fazer a compra: item que veio de
      lista SELECIONADA (Semanal/Mensal) volta pra lista com o
      quadradinho DESMARCADO. Compra LIVRE nao veio de lista
      nenhuma: some do carrinho sem criar lista (Su 18/12/2026).
      Nunca vai pro estoque. */
  public String excluirDoCarrinho(JSONObject i0){
    if(i0==null)return "";
    long agora=System.currentTimeMillis();
    // item ainda falta pegar na Semanal: ja esta na lista,
    // excluir do carrinho so desmarca o quadradinho
    String id0=i0.optString("id","");
    JSONArray fs=faltas();
    for(int k=0;k<fs.length();k++){ JSONObject f=fs.optJSONObject(k);
      if(f==null||f.optBoolean("excluido"))continue;
      if(f==i0||(!id0.isEmpty()&&id0.equals(f.optString("id","")))){
        try{ f.put("flagCarrinho",false);
          f.put("atualizadoEm",agora); }catch(Exception e){}
        tocar();
        return f.optString("nome")
          +" voltou pra lista de compras, quadradinho desmarcado ↩"; } }
    JSONObject i=i0;
    JSONArray atuais=itens(); boolean noEstado=false;
    for(int k=0;k<atuais.length();k++){ JSONObject x=atuais.optJSONObject(k);
      if(x==null)continue;
      if(x==i0){ noEstado=true; break; }
      if(!id0.isEmpty()&&id0.equals(x.optString("id",""))){ i=x; noEstado=true; break; } }
    if(!noEstado)for(int k=0;k<atuais.length();k++){
      JSONObject x=atuais.optJSONObject(k);
      if(x!=null&&!x.optBoolean("excluido")
          &&"peguei".equals(x.optString("status"))
          &&mesmoProdutoLista(x,i0)){ i=x; noEstado=true; break; } }
    String nome=i.optString("nome");
    try{
      if("livre".equals(i.optString("origem",""))){
        i.put("excluido",true); i.put("excluidaManual",true);
        i.put("flagCarrinho",false); i.put("excluidoEm",agora);
        i.remove("readicionadoEm"); i.put("atualizadoEm",agora);
        tocar();
        return nome+" saiu do carrinho 🗑"; }
      if(!"peguei".equals(i.optString("status"))){
        // Mensal ainda falta pegar: desmarca, continua na lista
        i.put("status","pendente");
        i.put("flagCarrinho",false);
        i.put("atualizadoEm",agora);
      } else if(itemSemanal(i)){
        // Semanal peguei: volta como falta na lista, desmarcada,
        // sem duplicar se ja houver falta ativa do mesmo produto
        JSONObject existente=null;
        for(int k=0;k<fs.length();k++){ JSONObject f=fs.optJSONObject(k);
          if(f!=null&&!f.optBoolean("excluido")
              &&Logica.mesmoProduto(f.optString("nome"),marcaDoItem(f),
                  tamanhoItem(f)[3],"",nome,marcaDoItem(i),
                  tamanhoItem(i)[3],"")
              &&Logica.semAcento(saborItem(f))
                  .equals(Logica.semAcento(saborItem(i))))
            { existente=f; break; } }
        if(existente!=null){
          existente.put("qtd",Math.max(
            Math.max(1,existente.optInt("qtd",1)),
            Math.max(1,i.optInt("qtd",1))));
          existente.put("flagCarrinho",false);
          existente.put("automatica",false);
          existente.put("excluidaManual",false);
          existente.put("readicionadoEm",agora);
          existente.put("atualizadoEm",agora);
        } else {
          JSONObject f=new JSONObject();
          f.put("id",UUID.randomUUID().toString());
          f.put("nome",nome);
          if(!saborItem(i).isEmpty())f.put("sabor",saborItem(i));
          if(!i.optString("fragrancia","").isEmpty())
            f.put("fragrancia",i.optString("fragrancia",""));
          if(!i.optString("receitaNome","").isEmpty()){
            f.put("origem","receita");
            f.put("receitaNome",i.optString("receitaNome","")); }
          f.put("categoria",i.optString("categoria",
            Logica.categoriaSugerida(nome)));
          f.put("qtd",Math.max(1,i.optInt("qtd",1)));
          f.put("unidade",i.optString("unidade","un"));
          if(!marcaDoItem(i).isEmpty())
            f.put("marcaPreferida",marcaDoItem(i));
          if(!i.optString("tamanhoEmbalagem","").isEmpty())
            f.put("tamanhoEmbalagem",i.optString("tamanhoEmbalagem",""));
          if(Logica.eanValido(i.optString("codigoBarras","")))
            f.put("codigoBarras",i.optString("codigoBarras",""));
          f.put("porPeso",i.optBoolean("porPeso"));
          f.put("flagCarrinho",false);
          f.put("automatica",false); f.put("excluido",false);
          f.put("readicionadoEm",agora);
          f.put("data",agora); f.put("atualizadoEm",agora);
          fs.put(f); }
        i.put("excluido",true);
        i.put("flagCarrinho",false);
        i.put("atualizadoEm",agora);
      } else {
        // Mensal peguei: volta pendente na lista, desmarcado;
        // preco de gondola da tentativa nao fica como compra
        i.put("status","pendente");
        i.put("flagCarrinho",false);
        i.put("precoGondolaCentavos",0);
        i.put("totalCentavos",JSONObject.NULL);
        i.put("atualizadoEm",agora);
      }
    }catch(Exception e){}
    tocar();
    return nome+" voltou pra lista de compras, quadradinho desmarcado ↩"; }
  /** Desfazer item comprado (check verde): volta pra falta
      pegar COM flag, ainda no carrinho, sem mexer no estoque.
      Excluir do carrinho e outra acao: volta pra lista de
      compras com o quadradinho desmarcado. */
  public String desfazerComprado(JSONObject i){
    if(i==null)return "";
    String nome=i.optString("nome","");
    long agora=System.currentTimeMillis();
    try{
      if(itemSemanal(i)){
        JSONObject f=new JSONObject();
        f.put("id",UUID.randomUUID().toString());
        f.put("nome",nome);
        if(!saborItem(i).isEmpty())f.put("sabor",saborItem(i));
        f.put("categoria",i.optString("categoria",
          Logica.categoriaSugerida(nome)));
        f.put("qtd",Math.max(1,i.optInt("qtd",1)));
        f.put("unidade",i.optString("unidade","un"));
        if(!marcaDoItem(i).isEmpty())
          f.put("marcaPreferida",marcaDoItem(i));
        f.put("flagCarrinho",true);
        f.put("automatica",false); f.put("excluido",false);
        f.put("readicionadoEm",agora);
        f.put("data",agora); f.put("atualizadoEm",agora);
        faltas().put(f);
        i.put("excluido",true);
      } else {
        i.put("status","pendente");
        i.put("flagCarrinho",true);
      }
      i.put("guardadoArmario",false);
      i.put("atualizadoEm",agora);
    }catch(Exception e){}
    tocar();
    return nome+" voltou pra lista ↩"; }
  /** Compatibilidade: nome antigo do Excluir do carrinho. */
  public String tirarDoCarrinho(JSONObject i){
    return excluirDoCarrinho(i); }
  /** Sair sem arquivar (Su 18/12/2026): carrinho zerado, NAO
      repoe estoque, NAO cria/volta lista da compra livre e nao
      grava historico. Item de lista selecionada riscado volta
      desmarcado (excluirDoCarrinho); livre some de vez. */
  public String sairSemArquivar(String contexto){
    long agora=System.currentTimeMillis(); int n=0;
    JSONArray a=itens();
    java.util.List<JSONObject> alvos=new ArrayList<>();
    for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido"))continue;
      boolean livre="livre".equals(i.optString("origem",""));
      boolean peguei="peguei".equals(i.optString("status",""));
      boolean noContexto=contexto==null||contexto.isEmpty()
        ||"livre".equals(contexto)
        ||("falta".equals(contexto)&&itemSemanal(i))
        ||("lista".equals(contexto)&&!itemSemanal(i));
      if(livre)alvos.add(i);
      else if(peguei&&noContexto)alvos.add(i); }
    for(JSONObject i:alvos){
      if("livre".equals(i.optString("origem",""))){
        try{ i.put("excluido",true); i.put("excluidaManual",true);
          i.put("flagCarrinho",false); i.put("excluidoEm",agora);
          i.remove("readicionadoEm"); i.put("atualizadoEm",agora);
        }catch(Exception e){}
        n++; }
      else { excluirDoCarrinho(i); n++; } }
    tocar();
    return "Saiu sem arquivar: carrinho zerado, estoque e lista "
      +"sem mexer ✓"; }
  /** Manda so os ingredientes marcados como falta pra Falta em casa. */
  public int jogarFaltasReceita(JSONObject rec){
    int n=0; JSONArray ings=rec.optJSONArray("ingredientes");
    if(ings!=null) for(int k=0;k<ings.length();k++){ JSONObject ing=ings.optJSONObject(k);
      if(ing==null)continue;
      // tem/falta pelo estoque REAL agora, nao pelo flag velho
      // gravado na receita (auditoria: flag tem velha no dado)
      boolean temAgora=acharEstoque(ing.optString("nome"))!=null
        ?temNoEstoque(ing.optString("nome"))
        :ing.optBoolean("tem");
      try{ ing.put("tem",temAgora); }catch(Exception e){}
      if(temAgora)continue;
      adicionarFaltaReceita(ing.optString("nome"),
        Math.max(1,ing.optInt("qtd",1)),ing.optString("unidade","un"),
        rec.optString("nome","")); n++; }
    tocar(); return n;
  }


  // ---------- estoque do armario + meta ----------
  public JSONArray estoque(){
    JSONArray e=raiz.optJSONArray("estoque");
    if(e==null){ e=new JSONArray(); try{raiz.put("estoque",e);}catch(Exception ex){} }
    return e;
  }
  public JSONObject acharEstoque(String nome){
    return acharEstoque(nome,"",""); }
  /** Acha o item do armario pelo mesmo produto: EAN igual em
      qualquer variante vence; depois mesmo tipo+tamanho estrito;
      depois tipo igual com tamanho desconhecido de um lado (busca
      por nome falado nao sabe o tamanho); por ultimo tipo unico
      que comeca com o nome falado ("oleo" -> Oleo de soja, se for
      o unico oleo; com Oleo composto junto, "oleo" nao escolhe).
      Tamanho conhecido diferente nunca casa (500 ml != 1,2 L). */
  public JSONObject acharEstoque(String nome,String tamanho,String ean){
    JSONArray a=estoque();
    String eanBusca=Logica.soDigitos(ean);
    if(Logica.eanValido(eanBusca))
      for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
        if(i!=null&&!i.optBoolean("excluido")
            &&eansEstoque(i).contains(eanBusca))return i; }
    String tipoBusca=Logica.semAcento(Logica.tipoProduto(nome,""));
    if(tipoBusca.isEmpty())return null;
    String tamBusca=tamanho==null||tamanho.isEmpty()
      ?Logica.tamanhoEmbalagem(nome)[3]
      :Logica.tamanhoEmbalagem(tamanho)[3];
    JSONObject tolerante=null;
    List<JSONObject> prefixo=new ArrayList<>();
    for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido"))continue;
      String tipoItem=Logica.semAcento(
        Logica.tipoProduto(i.optString("nome",""),marcaPreferida(i)));
      if(tipoItem.equals(tipoBusca)){
        String tamItem=tamanhoEfetivoEstoque(i);
        if(Logica.mesmoProduto(nome,"",tamBusca,"",
            i.optString("nome",""),marcaPreferida(i),tamItem,""))
          return i;
        boolean buscaConhecida=!tamBusca.isEmpty();
        boolean itemConhecido=!tamItem.isEmpty();
        if(buscaConhecida!=itemConhecido&&tolerante==null)
          tolerante=i;
        // ambos conhecidos e diferentes: outro produto, nao casa
      } else if(tipoItem.startsWith(tipoBusca+" ")
          ||tipoBusca.startsWith(tipoItem+" "))
        prefixo.add(i); }
    if(tolerante!=null)return tolerante;
    return prefixo.size()==1?prefixo.get(0):null;
  }
  /** Variantes por marca do item agrupado (desenho da Su 15/12/2026:
      "tenho 3 creme de leite Itambe, 2 Batavo" -> Creme de leite total 5,
      detalhe 3 Itambe / 2 Batavo). Item antigo sem variantes ganha a
      variante da marca preferida com o tem guardado (migracao na leitura). */
  public static JSONArray variantesEstoque(JSONObject i){
    if(i==null)return new JSONArray();
    JSONArray vs=i.optJSONArray("variantes");
    if(vs==null){ vs=new JSONArray();
      try{ i.put("variantes",vs);
        if(i.optInt("tem")>0||!marcaPreferida(i).isEmpty()){
          JSONObject v=new JSONObject();
          v.put("marca",marcaPreferida(i)); v.put("tem",Math.max(0,i.optInt("tem")));
          v.put("excluido",false);
          v.put("atualizadoEm",i.optLong("atualizadoEm"));
          vs.put(v); }
      }catch(Exception e){} }
    return vs; }
  public static int temTotalEstoque(JSONObject i){
    if(i==null)return 0;
    JSONArray vs=i.optJSONArray("variantes");
    if(vs==null)return Math.max(0,i.optInt("tem"));
    int total=0;
    for(int k=0;k<vs.length();k++){ JSONObject v=vs.optJSONObject(k);
      if(v!=null&&!v.optBoolean("excluido"))total+=Math.max(0,v.optInt("tem")); }
    return total; }
  static void sincronizarTemEstoque(JSONObject i){
    try{ i.put("tem",temTotalEstoque(i)); }catch(Exception e){} }
  /** Peso total em casa (gramas), soma das variantes. Item por peso
      guarda unidades (tem/meta) E gramas: a nota vem em gramas, em
      casa ela conta quantas tem (cenoura: 3 un · 390 g). */
  public static int pesoTotalEstoque(JSONObject i){
    if(i==null)return 0;
    JSONArray vs=i.optJSONArray("variantes");
    if(vs==null)return Math.max(0,i.optInt("pesoGramas"));
    int total=0;
    for(int k=0;k<vs.length();k++){ JSONObject v=vs.optJSONObject(k);
      if(v!=null&&!v.optBoolean("excluido"))
        total+=Math.max(0,v.optInt("pesoGramas")); }
    return total; }
  public static boolean estoquePorPeso(JSONObject i){
    return i!=null&&(i.optBoolean("porPeso")||pesoTotalEstoque(i)>0); }
  /** Este nome e item por peso? Estoque/falta marcados ou alguma nota
      do historico trouxe em gramas/kg. */
  public boolean nomePorPeso(String nome){
    JSONObject est=acharEstoque(nome);
    if(estoquePorPeso(est))return true;
    JSONObject f=acharFalta(nome);
    if(f!=null&&f.optBoolean("porPeso"))return true;
    String alvo=Logica.semAcento(Logica.tipoProduto(nome,""));
    JSONArray h=historicoVisivel();
    if(h!=null)for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k);
      if(r==null||r.optJSONArray("itens")==null)continue;
      JSONArray its=r.optJSONArray("itens");
      for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
        if(it==null||!itemPorPeso(it))continue;
        String nomeItem=Logica.semAcento(
          Logica.tipoProduto(it.optString("nome"),marcaDoItem(it)));
        String nomeNota=Logica.semAcento(Logica.tipoProduto(
          Logica.itemMarcaDaNota(it.optString("nome"))[0],
          Logica.itemMarcaDaNota(it.optString("nome"))[1]));
        if(nomeItem.equals(alvo)||nomeNota.equals(alvo))return true; } }
    return false; }
  public static JSONObject acharVarianteEstoque(JSONObject i,String marca){
    return acharVarianteEstoque(i,marca,null); }
  /** Variante marca+sabor (suco Tang limao != Tang uva).
      sabor null = qualquer sabor da marca. */
  public static JSONObject acharVarianteEstoque(JSONObject i,String marca,
      String sabor){
    if(i==null)return null;
    String alvo=Logica.semAcento(Logica.marcaPadrao(marca));
    JSONArray vs=variantesEstoque(i);
    for(int k=0;k<vs.length();k++){ JSONObject v=vs.optJSONObject(k);
      if(v!=null&&!v.optBoolean("excluido")
        &&Logica.semAcento(Logica.marcaPadrao(v.optString("marca",""))).equals(alvo)
        &&(sabor==null||Logica.semAcento(v.optString("sabor",""))
            .equals(Logica.semAcento(sabor))))
        return v; }
    return null; }
  public static int precisaComprar(JSONObject itemEstoque){
    if(itemEstoque==null)return 0;
    return Math.max(0,itemEstoque.optInt("meta")-temTotalEstoque(itemEstoque));
  }
  /** Cria/revive o item agrupado (sem mexer em quantidade/meta). */
  JSONObject garantirItemEstoque(String nome){
    return garantirItemEstoque(nome,"",""); }
  /** Cria/revive o item do TIPO (sem mexer em quantidade/meta).
      Nome cru ("Atum solido", "Molho ... sache 300g") cai no item
      do tipo que ja existe; tamanho conhecido diferente cria item
      separado do mesmo tipo (amaciante 500 ml != 1,2 L). */
  JSONObject garantirItemEstoque(String nome,String tamanho,String ean){
    JSONObject i=acharEstoque(nome,tamanho,ean);
    String tipo=Logica.tipoProduto(nome,"");
    String tamBusca=tamanho==null||tamanho.isEmpty()
      ?Logica.tamanhoEmbalagem(nome)[3]
      :Logica.tamanhoEmbalagem(tamanho)[3];
    if(i==null){ // revive lapide do mesmo produto que ela readiciona
      JSONArray a=estoque();
      for(int k=0;k<a.length();k++){ JSONObject x=a.optJSONObject(k);
        if(x!=null&&x.optBoolean("excluido")
            &&(Logica.mesmoProduto(nome,"",tamBusca,ean,
                x.optString("nome",""),marcaPreferida(x),
                tamanhoEfetivoEstoque(x),"")
              ||(!eanValidoItem(x).isEmpty()
                &&eanValidoItem(x).equals(Logica.soDigitos(ean))))){
          i=x; try{ i.put("excluido",false); i.put("nome",tipo);
            JSONArray vs=i.optJSONArray("variantes");
            if(vs!=null)for(int j=0;j<vs.length();j++){
              JSONObject v=vs.optJSONObject(j);
              if(v!=null){ v.put("excluido",true); v.put("tem",0); } }
            i.put("tem",0);
          }catch(Exception e){} break; } } }
    if(i==null){ try{ i=new JSONObject();
        i.put("id","estoque-"+Logica.semAcento(tipo).replace(" ","-")
          +(tamBusca.isEmpty()?"":"-"+tamBusca.replace(":","-")));
        i.put("nome",tipo);
        JSONObject daLista=acharItemExato(nome);
        i.put("categoria",daLista!=null?daLista.optString("categoria","Outros")
          :Logica.categoriaSugerida(tipo));
        i.put("tem",0); i.put("meta",0); i.put("variantes",new JSONArray());
        i.put("porPeso",nomePorPeso(nome));
        i.put("marcaPreferida",daLista!=null?marcaPreferida(daLista):"");
        String[] tam=Logica.tamanhoEmbalagem(
          tamanho==null||tamanho.isEmpty()?nome:tamanho);
        if(Logica.tamanhoConhecido(tam))
          i.put("tamanhoEmbalagem",tam[2]);
        i.put("excluido",false); estoque().put(i);
      }catch(Exception e){} }
    variantesEstoque(i);
    return i; }
  /** Define quanto TEM de uma MARCA (variante) e/ou a META do total.
      "tenho 3 creme de leite da marca Itambe" -> variante Itambe = 3. */
  public JSONObject definirVarianteEstoque(String nome,String marca,int tem,int meta){
    return definirVarianteEstoque(nome,marca,tem,meta,-1); }
  /** pesoGramas>=0 define o peso em casa desta variante (item por
      peso); -1 mantem o que ja estava. */
  public JSONObject definirVarianteEstoque(String nome,String marca,int tem,
      int meta,int pesoGramas){
    return definirVarianteEstoque(nome,marca,tem,meta,pesoGramas,
      Logica.saborProduto(nome,marca)); }
  JSONObject definirVarianteEstoque(String nome,String marca,int tem,
      int meta,int pesoGramas,String sabor){
    JSONObject i=garantirItemEstoque(nome);
    String m=Logica.marcaPadrao(marca);
    if(sabor==null)sabor="";
    try{
      JSONObject v=acharVarianteEstoque(i,m,sabor);
      if(v==null){ // revive variante excluida da mesma marca+sabor
        JSONArray vs=variantesEstoque(i);
        for(int k=0;k<vs.length();k++){ JSONObject x=vs.optJSONObject(k);
          if(x!=null&&Logica.semAcento(Logica.marcaPadrao(x.optString("marca","")))
              .equals(Logica.semAcento(m))
              &&Logica.semAcento(x.optString("sabor",""))
                .equals(Logica.semAcento(sabor))){
            v=x; v.put("excluido",false); break; } }
        if(v==null){ v=new JSONObject(); v.put("marca",m); v.put("tem",0);
          if(!sabor.isEmpty())v.put("sabor",sabor);
          v.put("excluido",false); vs.put(v); } }
      if(!sabor.isEmpty()){ v.put("sabor",sabor);
        if(Logica.ehPerfumado(nome,m))v.put("fragrancia",sabor); }
      if(tem>=0)v.put("tem",tem);
      if(pesoGramas>=0){ v.put("pesoGramas",pesoGramas);
        if(pesoGramas>0)i.put("porPeso",true); }
      if(tem==0&&pesoGramas<0)v.put("pesoGramas",0);
      v.put("atualizadoEm",System.currentTimeMillis());
      if(meta>=0){ i.put("meta",meta);
        i.put("metaAtualizadoEm",System.currentTimeMillis());
        i.remove("metaDerivada"); }
      if(!m.isEmpty())i.put("marcaPreferida",m);
      sincronizarTemEstoque(i);
      i.put("atualizadoEm",System.currentTimeMillis());
    }catch(Exception e){}
    sincronizarFaltaAutomatica(i);
    tocar(); return i; }
  /** Adiciona/salva produto pelo codigo de barras (ou nome cru da
      base): EAN novo de marca nova entra como VARIANTE do tipo que
      ja existe, sem item novo (oleo Liza 900 ml entra no Oleo de
      soja das outras marcas); tamanho diferente do tipo existente
      e item separado (amaciante 500 ml != 1,2 L). EAN fica na
      variante da marca; o EAN do item so muda se a marca e a
      preferida. tem>=0 define o tem DESTA variante; meta>=0 e a
      meta do tipo. */
  public JSONObject registrarProdutoEstoque(String nome,String marca,
      int tem,int meta,String ean,String tamanho){
    return registrarProdutoEstoque(nome,marca,tem,meta,ean,tamanho,""); }
  /** fragrancia informada (formulario perguntou quando a base do
      EAN so trouxe item/marca): guarda EAN->fragrancia na variante,
      proxima leitura reconhece sozinha, sem item novo. */
  public JSONObject registrarProdutoEstoque(String nome,String marca,
      int tem,int meta,String ean,String tamanho,String fragrancia){
    String m=Logica.marcaPadrao(marca);
    if(m.isEmpty())m=Logica.marcaNoNome(nome);
    String codigo=Logica.eanValido(ean)?Logica.soDigitos(ean):"";
    JSONObject i=garantirItemEstoque(nome,tamanho,codigo);
    String sabor=fragrancia!=null&&!fragrancia.trim().isEmpty()
      ?Logica.fragranciaProduto(nome+" fragrancia "+fragrancia,m)
      :Logica.saborProduto(nome,m);
    if(sabor.isEmpty()&&fragrancia!=null)
      sabor=fragrancia.trim();
    try{
      JSONObject v=acharVarianteEstoque(i,m,sabor);
      if(v==null){ JSONArray vs=variantesEstoque(i);
        for(int k=0;k<vs.length()&&v==null;k++){ JSONObject x=vs.optJSONObject(k);
          if(x!=null&&Logica.semAcento(Logica.marcaPadrao(x.optString("marca","")))
              .equals(Logica.semAcento(m))
              &&Logica.semAcento(x.optString("sabor",""))
                .equals(Logica.semAcento(sabor))){
            v=x; v.put("excluido",false); } }
        if(v==null){ v=new JSONObject(); v.put("marca",m); v.put("tem",0);
          if(!sabor.isEmpty())v.put("sabor",sabor);
          v.put("excluido",false); vs.put(v); } }
      if(!sabor.isEmpty()){ v.put("sabor",sabor);
        if(Logica.ehPerfumado(nome,m))v.put("fragrancia",sabor); }
      if(tem>=0)v.put("tem",tem);
      if(!codigo.isEmpty())v.put("codigoBarras",codigo);
      String[] tam=Logica.tamanhoEmbalagem(
        tamanho==null||tamanho.isEmpty()?nome:tamanho);
      if(Logica.tamanhoConhecido(tam)){
        v.put("tamanhoEmbalagem",tam[2]);
        if(i.optString("tamanhoEmbalagem","").isEmpty())
          i.put("tamanhoEmbalagem",tam[2]); }
      v.put("atualizadoEm",System.currentTimeMillis());
      if(meta>=0){ i.put("meta",meta);
        i.put("metaAtualizadoEm",System.currentTimeMillis());
        i.remove("metaDerivada"); }
      if(marcaPreferida(i).isEmpty()&&!m.isEmpty())
        i.put("marcaPreferida",m);
      if(!codigo.isEmpty()
          &&Logica.semAcento(m).equals(Logica.semAcento(marcaPreferida(i))))
        i.put("codigoBarras",codigo);
      sincronizarTemEstoque(i);
      i.put("atualizadoEm",System.currentTimeMillis());
    }catch(Exception e){}
    sincronizarFaltaAutomatica(i);
    tocar(); return i; }
  /** Baixa do armario ("usei tal coisa"): marca falada baixa daquela
      variante; sem marca, da variante com mais quantidade (espalha pras
      outras se pedir mais que ela tem). Nunca abaixo de zero. Retorna
      {baixado,totalAntes,totalDepois} e poe a marca baixada em
      marcaPreferida p/ o card; null = item nao esta no armario. */
  public JSONObject baixarEstoque(String nome,String marca,int qtd){
    return baixarEstoque(nome,marca,qtd,""); }
  /** Sabor/fragrancia ditos filtram a variante junto com a marca:
      "usei sabonete Ype fragrancia X" nao baixa de outra. */
  public JSONObject baixarEstoque(String nome,String marca,int qtd,
      String saborDito){
    JSONObject i=acharEstoque(nome);
    if(i==null)return null;
    int totalAntes=temTotalEstoque(i);
    int falta=Math.max(1,qtd), baixado=0; String marcaBaixada="";
    try{
      String alvoMarca=Logica.semAcento(Logica.marcaPadrao(marca));
      String alvoSabor=Logica.semAcento(
        saborDito!=null&&!saborDito.trim().isEmpty()?saborDito.trim()
          :Logica.saborProduto(nome,marca)); // sabor ou fragrancia
      java.util.List<JSONObject> vs=new java.util.ArrayList<>();
      JSONArray arr=variantesEstoque(i);
      for(int k=0;k<arr.length();k++){ JSONObject v=arr.optJSONObject(k);
        if(v==null||v.optBoolean("excluido")||v.optInt("tem")<=0)continue;
        // marca/sabor/fragrancia ditos FILTRA: so baixa daquela
        // variante, nunca espalha pras outras nem completa delas
        if(!alvoMarca.isEmpty()&&!Logica.semAcento(
            Logica.marcaPadrao(v.optString("marca",""))).equals(alvoMarca))
          continue;
        String saborVar=!v.optString("sabor","").isEmpty()
          ?v.optString("sabor",""):v.optString("fragrancia","");
        if(!alvoSabor.isEmpty()
            &&!Logica.semAcento(saborVar).equals(alvoSabor))continue;
        vs.add(v); }
      vs.sort((x,y)->y.optInt("tem")-x.optInt("tem"));
      for(JSONObject v:vs){ if(falta<=0)break;
        int temAntes=v.optInt("tem");
        int tira=Math.min(falta,temAntes);
        int temDepois=temAntes-tira;
        v.put("tem",temDepois);
        // peso acompanha as unidades (proporcional); zerou, peso zera
        if(v.optInt("pesoGramas")>0)
          v.put("pesoGramas",temDepois==0?0
            :(int)Math.round(v.optInt("pesoGramas")*(double)temDepois/temAntes));
        v.put("atualizadoEm",System.currentTimeMillis());
        if(marcaBaixada.isEmpty())marcaBaixada=v.optString("marca","");
        falta-=tira; baixado+=tira; }
      sincronizarTemEstoque(i);
      i.put("atualizadoEm",System.currentTimeMillis());
      sincronizarFaltaAutomatica(i);
      JSONObject r=new JSONObject();
      r.put("baixado",baixado); r.put("totalAntes",totalAntes);
      r.put("totalDepois",temTotalEstoque(i));
      r.put("marcaBaixada",marcaBaixada); r.put("nome",i.optString("nome"));
      tocar(); return r;
    }catch(Exception e){ return null; } }
  /** Excluir item inteiro do armario (Su 17/12/2026: precisou do
      botao excluir e nao tinha). Lapide no item e nas variantes —
      sincronizacao nao ressuscita; falta automatica dele sai junto,
      falta manual que ela pediu fica. */
  public boolean excluirItemEstoque(String nome){
    JSONObject i=acharEstoque(nome); if(i==null)return false;
    try{ long agora=System.currentTimeMillis();
      JSONArray vs=variantesEstoque(i);
      for(int k=0;k<vs.length();k++){ JSONObject v=vs.optJSONObject(k);
        if(v!=null){ v.put("excluido",true); v.put("tem",0);
          v.put("pesoGramas",0); v.put("atualizadoEm",agora); } }
      i.put("tem",0); i.put("excluido",true);
      i.put("atualizadoEm",agora);
      JSONObject f=acharFalta(i.optString("nome"),saborItem(i));
      if(f!=null&&f.optBoolean("automatica")){
        f.put("excluido",true); f.put("atualizadoEm",agora); }
    }catch(Exception e){ return false; }
    tocar(); return true; }
  public void excluirVarianteEstoque(String nome,String marca){
    excluirVarianteEstoque(nome,marca,null); }
  /** Marca+sabor: Mid maracuja e Mid baunilha sao variantes distintas,
      excluir uma nao pode tirar a outra. sabor null = qualquer. */
  public void excluirVarianteEstoque(String nome,String marca,String sabor){
    JSONObject i=acharEstoque(nome); if(i==null)return;
    JSONObject v=null; JSONArray vs=variantesEstoque(i);
    for(int k=0;k<vs.length()&&v==null;k++){ JSONObject x=vs.optJSONObject(k);
      if(x!=null&&!x.optBoolean("excluido")
        &&Logica.semAcento(Logica.marcaPadrao(x.optString("marca","")))
          .equals(Logica.semAcento(Logica.marcaPadrao(marca)))
        &&(sabor==null||Logica.semAcento(x.optString("sabor",""))
          .equals(Logica.semAcento(sabor))))v=x; }
    if(v==null)return;
    try{ v.put("excluido",true); v.put("tem",0); v.put("pesoGramas",0);
      v.put("atualizadoEm",System.currentTimeMillis());
      sincronizarTemEstoque(i);
      i.put("atualizadoEm",System.currentTimeMillis());
    }catch(Exception e){}
    sincronizarFaltaAutomatica(i);
    tocar(); }
  /** Ultimo preco PAGO desta marca no historico (comparativo item+marca);
      0 = sem preco -> a tela deixa em branco, nunca inventa. */
  public long ultimoPrecoMarca(String nome,String marca){
    String m=Logica.marcaPadrao(marca);
    if(m.isEmpty())return referencia(nome,"");
    List<JSONObject> serie=seriePrecos(nome,m);
    if(!serie.isEmpty())return serie.get(serie.size()-1).optLong("precoCentavos");
    // nome do armario mais curto que o da compra ("Suco" x "Suco Tang uva"):
    // mesma marca e um nome contem o outro, compra mais recente vence
    String alvo=Logica.semAcento(Logica.tipoProduto(nome,m));
    long melhorData=-1, preco=0;
    JSONArray h=historicoVisivel();
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k);
      if(r==null||r.optJSONArray("itens")==null)continue;
      JSONArray its=r.optJSONArray("itens");
      for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
        if(it==null)continue;
        String marcaItem=marcaDoItem(it);
        if(marcaItem.isEmpty())marcaItem=Logica.itemMarcaDaNota(it.optString("nome"))[1];
        if(!Logica.semAcento(marcaItem).equals(Logica.semAcento(m)))continue;
        String nomeItem=Logica.semAcento(
          Logica.tipoProduto(nomeExibicao(it),marcaExibicao(it)));
        if(!(nomeItem.equals(alvo)||nomeItem.startsWith(alvo+" ")
            ||alvo.startsWith(nomeItem+" ")))continue;
        long p=precoPagoUnit(it);
        if(p>0&&r.optLong("data")>=melhorData){ melhorData=r.optLong("data"); preco=p; } } }
    if(preco>0)return preco;
    return referencia(nome,m); }
  /** Preco que ela PAGOU na compra mais recente deste item+marca, pro
      card do estoque: {precoCentavos, porPeso?1:0}. Item por peso
      mostra o total pago daquela compra (cenoura: cheio R$ 2,53,
      desconto discriminado -R$ 0,59, pagou R$ 1,94 — nunca o cheio).
      Sem marca tambem le o historico (referencia antiga era o cheio).
      0 = sem preco, tela deixa em branco. */
  public long[] ultimoPrecoEstoque(String nome,String marca){
    String alvo=Logica.semAcento(Logica.tipoProduto(nome,marca));
    String marcaAlvo=Logica.semAcento(Logica.marcaPadrao(marca));
    long melhorData=-1; long[] melhor=null;
    JSONArray h=historicoVisivel();
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k);
      if(r==null||r.optJSONArray("itens")==null)continue;
      JSONArray its=r.optJSONArray("itens");
      for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
        if(it==null)continue;
        String nomeItem=Logica.semAcento(
          Logica.tipoProduto(nomeExibicao(it),marcaExibicao(it)));
        String nomeNota=Logica.semAcento(Logica.tipoProduto(
          Logica.itemMarcaDaNota(it.optString("nome"))[0],
          Logica.itemMarcaDaNota(it.optString("nome"))[1]));
        if(!nomeItem.equals(alvo)&&!nomeNota.equals(alvo))continue;
        String marcaItem=marcaDoItem(it);
        if(marcaItem.isEmpty())marcaItem=Logica.itemMarcaDaNota(it.optString("nome"))[1];
        if(!Logica.semAcento(marcaItem).equals(marcaAlvo))continue;
        boolean peso=itemPorPeso(it);
        long preco=peso?pagoItemCentavos(it):precoPagoUnit(it);
        if(preco>0&&r.optLong("data")>=melhorData){
          melhorData=r.optLong("data");
          melhor=new long[]{preco,peso?1:0}; } } }
    if(melhor!=null)return melhor;
    long ref=ultimoPrecoMarca(nome,marca);
    return new long[]{marcaAlvo.isEmpty()?0:ref,0}; }
  /** Chave do mapa de precos do estoque: tipo+marca normalizados. */
  public static String chavePrecoEstoque(String nome,String marca){
    return Logica.semAcento(Logica.tipoProduto(nome,marca))+"|"
      +Logica.semAcento(Logica.marcaPadrao(marca)); }
  /** TODOS os ultimos precos pagos do estoque numa passada so pelo
      historico (desempenho ao toque, Su 15/12/2026): desenhar o
      armario chamava ultimoPrecoEstoque por variante, e cada chamada
      varria o historico inteiro — 27ms so de preco por redesenho no
      bench, varias vezes isso no Moto G52. Mapa chavePrecoEstoque ->
      {precoCentavos, porPeso?1:0}, mesmo resultado da consulta um a
      um (item registrado pelo nome limpo E pelo nome da nota).
      Sem entrada no mapa = cai na referencia, igual ao um a um. */
  public Map<String,long[]> mapaUltimosPrecosEstoque(){
    Map<String,long[]> mapa=new HashMap<>();
    Map<String,Long> datas=new HashMap<>();
    JSONArray h=historicoVisivel();
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k);
      if(r==null||r.optJSONArray("itens")==null)continue;
      JSONArray its=r.optJSONArray("itens");
      long data=r.optLong("data");
      for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
        if(it==null)continue;
        boolean peso=itemPorPeso(it);
        long preco=peso?pagoItemCentavos(it):precoPagoUnit(it);
        if(preco<=0)continue;
        String marcaItem=marcaDoItem(it);
        if(marcaItem.isEmpty())marcaItem=Logica.itemMarcaDaNota(it.optString("nome"))[1];
        String nomeItem=Logica.semAcento(
          Logica.tipoProduto(nomeExibicao(it),marcaExibicao(it)));
        String nomeNota=Logica.semAcento(Logica.tipoProduto(
          Logica.itemMarcaDaNota(it.optString("nome"))[0],
          Logica.itemMarcaDaNota(it.optString("nome"))[1]));
        String marcaChave=Logica.semAcento(Logica.marcaPadrao(marcaItem));
        for(String nomeChave:new String[]{nomeItem,nomeNota}){
          String chave=nomeChave+"|"+marcaChave;
          Long atual=datas.get(chave);
          if(atual==null||data>=atual){ datas.put(chave,data);
            mapa.put(chave,new long[]{preco,peso?1:0}); } } } }
    return mapa; }
  /** Consulta no mapa com a mesma reserva do um a um. */
  public long[] precoEstoqueDoMapa(Map<String,long[]> mapa,
      String nome,String marca){
    long[] achado=mapa!=null?mapa.get(chavePrecoEstoque(nome,marca)):null;
    if(achado!=null)return achado;
    String marcaAlvo=Logica.semAcento(Logica.marcaPadrao(marca));
    long ref=ultimoPrecoMarca(nome,marca);
    return new long[]{marcaAlvo.isEmpty()?0:ref,0}; }
  /** Define quanto TEM (total) e/ou a META (meta<0 mantem). Cria se nao existir.
      Com marcaPreferida nao-vazia e tem>=0, o tem e o da variante da marca. */
  public JSONObject definirEstoque(String nome,int tem,int meta){
    return definirEstoque(nome,tem,meta,null); }
  /** marcaPreferida null = mantem; "" = limpa. */
  public JSONObject definirEstoque(String nome,int tem,int meta,String marcaPreferida){
    if(tem>=0&&marcaPreferida!=null&&!Logica.marcaPadrao(marcaPreferida).isEmpty())
      return definirVarianteEstoque(nome,marcaPreferida,tem,meta);
    JSONObject i=garantirItemEstoque(nome);
    try{
      if(tem>=0){ // total: zera tudo, ou ajusta sem inventar marca
        JSONArray vs=variantesEstoque(i);
        if(tem==0){ for(int k=0;k<vs.length();k++){ JSONObject v=vs.optJSONObject(k);
            if(v!=null&&!v.optBoolean("excluido")){ v.put("tem",0);
              v.put("pesoGramas",0);
              v.put("atualizadoEm",System.currentTimeMillis()); } } }
        else if(vs.length()==0){
          JSONObject v=new JSONObject();
          v.put("marca",marcaPreferida!=null?Logica.marcaPadrao(marcaPreferida)
            :marcaPreferida(i));
          v.put("tem",tem); v.put("excluido",false);
          v.put("atualizadoEm",System.currentTimeMillis()); vs.put(v); }
        else { int dif=tem-temTotalEstoque(i);
          JSONObject alvo=acharVarianteEstoque(i,"");
          if(alvo==null){ // ajusta a maior variante (nunca abaixo de 0)
            for(int k=0;k<vs.length();k++){ JSONObject v=vs.optJSONObject(k);
              if(v!=null&&!v.optBoolean("excluido")
                &&(alvo==null||v.optInt("tem")>alvo.optInt("tem")))alvo=v; } }
          if(alvo!=null){ alvo.put("tem",Math.max(0,alvo.optInt("tem")+dif));
            alvo.put("atualizadoEm",System.currentTimeMillis()); }
          // sobra de reducao maior que a variante: tira das outras
          int resto=temTotalEstoque(i)-tem;
          for(int k=0;k<vs.length()&&resto>0;k++){ JSONObject v=vs.optJSONObject(k);
            if(v==null||v.optBoolean("excluido"))continue;
            int tira=Math.min(resto,v.optInt("tem"));
            v.put("tem",v.optInt("tem")-tira); resto-=tira;
            v.put("atualizadoEm",System.currentTimeMillis()); } }
        sincronizarTemEstoque(i); }
      if(meta>=0){ i.put("meta",meta);
        i.put("metaAtualizadoEm",System.currentTimeMillis());
        i.remove("metaDerivada"); }
      if(marcaPreferida!=null)i.put("marcaPreferida",Logica.marcaPadrao(marcaPreferida));
      i.put("atualizadoEm",System.currentTimeMillis());
    }catch(Exception e){}
    sincronizarFaltaAutomatica(i);
    tocar(); return i;
  }
  /** Estoque nasce VAZIO (decisao da Su 15/12/2026): ela adiciona no
      levantamento do armario, item a item. Nada de semear da lista mensal
      nem das compras. Metodo mantido como no-op p/ chamadas antigas. */
  public int garantirEstoqueDaLista(){ return 0; }
  /** Categoria em tudo: estoque e falta ganham a categoria da lista mensal
      (ou a sugerida pelo nome) quando estao sem/fora do padrao. */
  public int garantirCategorias(){
    int mudados=0;
    for(JSONArray arr:new JSONArray[]{estoque(),faltas()}){
      for(int k=0;k<arr.length();k++){ JSONObject i=arr.optJSONObject(k);
        if(i==null||i.optBoolean("excluido"))continue;
        JSONObject daLista=acharItemExato(i.optString("nome"));
        String certa=daLista!=null?daLista.optString("categoria","Outros")
          :Logica.categoriaSugerida(i.optString("nome"));
        if(!certa.equals(i.optString("categoria",""))){
          try{ i.put("categoria",certa); }catch(Exception e){} mudados++; } } }
    if(mudados>0)tocar();
    return mudados; }
  /** Compra fechada/QR so soma se o item JA existe no armario dela;
      se nao existe, nao inventa item de estoque (decisao da Su). */
  void somarEstoque(String nome,int qtdComprada,int metaSugerida){
    somarEstoque(nome,qtdComprada,metaSugerida,"","",""); }
  void somarEstoque(String nome,int qtdComprada,int metaSugerida,String marca){
    somarEstoque(nome,qtdComprada,metaSugerida,marca,"",""); }
  /** Soma na variante da marca comprada (cria a variante se o item ja
      existe no armario dela; item novo continua nao sendo inventado).
      Tamanho conhecido diferente do item do armario nao soma nele
      (amaciante 500 ml comprado nao entra no de 1,2 L), salvo mesmo
      EAN numa variante. */
  void somarEstoque(String nome,int qtdComprada,int metaSugerida,String marca,
      String tamanho,String ean){
    somarEstoque(nome,qtdComprada,metaSugerida,marca,tamanho,ean,
      Logica.saborProduto(nome,marca)); }
  void somarEstoque(String nome,int qtdComprada,int metaSugerida,String marca,
      String tamanho,String ean,String sabor){
    somarEstoque(nome,qtdComprada,metaSugerida,marca,tamanho,ean,sabor,
      "pacote"); }
  public void somarEstoque(String nome,int qtdComprada,int metaSugerida,String marca,
      String tamanho,String ean,String sabor,String unidade){
    JSONObject i=acharEstoque(nome,tamanho,ean);
    if(i==null)return;
    String tamCompra=tamanho==null||tamanho.isEmpty()
      ?Logica.tamanhoEmbalagem(nome)[3]
      :Logica.tamanhoEmbalagem(tamanho)[3];
    String tamItem=tamanhoEfetivoEstoque(i);
    boolean mesmoEan=!eanValidoItem(i).isEmpty()
      &&eansEstoque(i).contains(Logica.soDigitos(ean));
    if(!tamCompra.isEmpty()&&!tamItem.isEmpty()
        &&!Logica.mesmoTamanhoChave(tamCompra,tamItem)&&!mesmoEan)
      return;
    if(estoqueEmRolos(i)
        &&Logica.semAcento(unidade==null?"":unidade).startsWith("pacote")){
      // comprou pacote fechado: soma os rolos; unidade/rolo soma 1 a 1
      int pacote=rolosPorPacote(i); if(pacote<=0)pacote=12;
      qtdComprada=qtdComprada*pacote; }
    if(sabor==null)sabor="";
    JSONObject v=acharVarianteEstoque(i,marca,sabor);
    int atual=v!=null?v.optInt("tem"):0;
    definirVarianteEstoque(i.optString("nome",""),marca,
      atual+qtdComprada,-1,-1,sabor);
    if(!tamCompra.isEmpty()
        &&i.optString("tamanhoEmbalagem","").isEmpty()){
      String[] tam=Logica.tamanhoEmbalagem(
        tamanho==null||tamanho.isEmpty()?nome:tamanho);
      if(Logica.tamanhoConhecido(tam))
        try{ i.put("tamanhoEmbalagem",tam[2]); }catch(Exception e){} }
  }
  /** Compra de item por peso: repoe unidades ("quantas vieram?") E o
      peso em gramas da nota. Unidades 0 = ela nao respondeu: entra so
      o peso, sem inventar quantidade. Item fora do armario nao e
      inventado (mesma regra do somarEstoque). */
  void somarEstoquePeso(String nome,int unidades,int pesoGramas,String marca){
    JSONObject i=acharEstoque(nome);
    if(i==null)return;
    JSONObject v=acharVarianteEstoque(i,marca);
    if(v==null&&marcaPreferida(i).isEmpty()){
      JSONArray vs=variantesEstoque(i);
      for(int k=0;k<vs.length()&&v==null;k++){ JSONObject x=vs.optJSONObject(k);
        if(x!=null&&!x.optBoolean("excluido"))v=x; }
      if(v!=null)marca=v.optString("marca",""); }
    int temAtual=v!=null?v.optInt("tem"):0;
    int pesoAtual=v!=null?v.optInt("pesoGramas"):0;
    definirVarianteEstoque(i.optString("nome",""),marca,
      temAtual+Math.max(0,unidades),-1,
      pesoAtual+Math.max(0,pesoGramas));
    try{ i.put("porPeso",true); }catch(Exception e){}
    sincronizarFaltaAutomatica(i);
  }
  /** Define o peso total em casa (gramas) e se o item e por peso —
      modal do estoque. Peso vai pra variante da marca preferida (ou
      a maior); as outras zeram o peso pra soma bater. */
  public JSONObject definirPesoEstoque(String nome,int pesoGramas,
      boolean porPeso){
    JSONObject i=garantirItemEstoque(nome);
    try{
      i.put("porPeso",porPeso);
      JSONArray vs=variantesEstoque(i);
      JSONObject alvo=acharVarianteEstoque(i,marcaPreferida(i));
      if(alvo==null)for(int k=0;k<vs.length();k++){ JSONObject v=vs.optJSONObject(k);
        if(v!=null&&!v.optBoolean("excluido")
          &&(alvo==null||v.optInt("tem")>alvo.optInt("tem")))alvo=v; }
      if(alvo==null&&pesoGramas>0){ alvo=new JSONObject();
        alvo.put("marca",marcaPreferida(i)); alvo.put("tem",0);
        alvo.put("excluido",false); vs.put(alvo); }
      for(int k=0;k<vs.length();k++){ JSONObject v=vs.optJSONObject(k);
        if(v==null||v.optBoolean("excluido"))continue;
        v.put("pesoGramas",v==alvo?Math.max(0,pesoGramas):0);
        v.put("atualizadoEm",System.currentTimeMillis()); }
      i.put("atualizadoEm",System.currentTimeMillis());
    }catch(Exception e){}
    sincronizarFaltaAutomatica(i);
    tocar(); return i; }
  /** Marca preferida do item em tudo (lista mensal, estoque, falta). */
  public void definirMarcaPreferida(String nome,String marca){
    String m=Logica.marcaPadrao(marca);
    JSONObject item=acharItemExato(nome);
    if(item!=null)try{ item.put("marcaPreferida",m);
      item.put("atualizadoEm",System.currentTimeMillis()); }catch(Exception e){}
    JSONObject est=acharEstoque(nome);
    if(est!=null)definirEstoque(nome,-1,-1,m);
    JSONObject falta=acharFalta(nome);
    if(falta!=null)try{ falta.put("marcaPreferida",m);
      falta.put("atualizadoEm",System.currentTimeMillis()); }catch(Exception e){}
    tocar(); }
  // ---------- pre-lista do mes seguinte (padrao aprendido) ----------
  static int mediana(List<Integer> valores){
    if(valores.isEmpty())return 1;
    List<Integer> v=new ArrayList<>(valores); Collections.sort(v);
    return Math.max(1,v.get(v.size()/2));
  }
  /** Pre-lista = SO a lista mensal habitual dela (modelo atual), com a
      quantidade de sempre / comprar pra meta do armario. Historico, Extra
      e infiltrado NAO entram nem como sugestao: item que so apareceu numa
      nota antiga nao vira mensal por chute (print 17/12/2026). */
  public JSONObject gerarPreLista(){
    JSONArray itensPre=new JSONArray(), cheios=new JSONArray();
    Set<String> vistos=new HashSet<>();
    JSONArray a=itens();
    for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido")||i.optBoolean("infiltrado"))continue;
      String nome=Logica.tipoProduto(i.optString("nome"),marcaDoItem(i));
      String sabor=saborItem(i);
      if(nome.isEmpty()||!vistos.add(Logica.semAcento(nome)+"|"
          +Logica.semAcento(sabor)))continue;
      int qtdHabitual=Math.max(1,i.optInt("qtd",1));
      JSONObject est=acharEstoque(nome);
      int tem=est!=null?temTotalEstoque(est):0;
      int meta=est!=null&&est.optInt("meta")>0?est.optInt("meta"):qtdHabitual;
      int comprar=est!=null?comprarParaMeta(est):qtdHabitual;
      JSONObject item=new JSONObject();
      try{ item.put("nome",nome);
        if(!sabor.isEmpty())item.put("sabor",sabor);
        item.put("categoria",i.optString("categoria","Outros"));
        item.put("qtd",comprar); item.put("tem",tem); item.put("meta",meta);
        item.put("minimo",est!=null?minimoEstoque(est):0);
        // marca preferida da propria lista mensal, so pra aplicar manter;
        // a tela da pre-lista nao mostra marca
        item.put("marcaPreferida",marcaPreferida(i));
      }catch(Exception e){}
      if(est!=null&&comprar==0) cheios.put(item);
      else itensPre.put(item);
    }
    Calendar cal=Calendar.getInstance(); cal.add(Calendar.MONTH,1);
    String mesAlvo=String.format(Locale.ROOT,"%04d-%02d",
      cal.get(Calendar.YEAR),cal.get(Calendar.MONTH)+1);
    JSONObject pre=new JSONObject();
    try{ pre.put("mes",mesAlvo); pre.put("itens",itensPre);
      pre.put("sugestoes",new JSONArray()); pre.put("cheios",cheios);
      pre.put("fonte","mensal"); pre.put("geradaEm",System.currentTimeMillis());
      pre.put("status","pendente");
      raiz.put("preLista",pre);
    }catch(Exception e){}
    tocar(); return pre;
  }
  public JSONObject preLista(){ return raiz.optJSONObject("preLista"); }
  /** A pre-lista revisada vira a lista mensal (sem valores, qtd habitual). */
  public int aplicarPreLista(){
    JSONObject pre=preLista(); if(pre==null)return 0;
    JSONArray novos=new JSONArray(); JSONArray itensPre=pre.optJSONArray("itens");
    JSONObject refs=raiz.optJSONObject("referencias"); int n=0;
    if(itensPre!=null) for(int k=0;k<itensPre.length();k++){
      JSONObject pi=itensPre.optJSONObject(k); if(pi==null)continue;
      long ref=referencia(pi.optString("nome"),pi.optString("marcaPreferida",""));
      String nomePre=pi.optString("nome")
        +(pi.optString("sabor","").isEmpty()?"":" "+pi.optString("sabor",""));
      JSONObject item=novoItem(nomePre,
        pi.optString("categoria",Logica.categoriaSugerida(pi.optString("nome"))),
        Math.max(1,pi.optInt("qtd",1)),ref,pi.optString("marcaPreferida",""));
      try{ item.put("id","mensal-"+Logica.semAcento(nomePre).replace(" ","-")); }
      catch(Exception e){}
      novos.put(item); n++; }
    try{ raiz.put("itens",novos); pre.put("status","aplicada");
      raiz.put("localCompra",""); raiz.put("localCompraEm",System.currentTimeMillis());
    }catch(Exception e){}
    tocar(); return n;
  }
  public long totalDoMes(int ano,int mes){ long t=0; JSONArray h=historicoVisivel(); Calendar cal=Calendar.getInstance();
    for(int k=0;k<h.length();k++){JSONObject r=h.optJSONObject(k); if(r==null)continue;
      cal.setTimeInMillis(r.optLong("data"));
      if(cal.get(Calendar.YEAR)==ano&&cal.get(Calendar.MONTH)==mes)t+=r.optLong("totalCentavos");} return t; }
  /** Assinatura exata de um item da lista-base (tipo+sabor+
      categoria+qtd+referência+total): "Suco Tang limao" da semente
      e "Suco em po" sabor limao sao a mesma assinatura. */
  static String assinaturaBase(String nome,String sabor,String categoria,
      int qtd,long refUnit,long total){
    return Logica.semAcento(Logica.tipoProduto(nome,""))+"|"
      +Logica.semAcento(sabor==null||sabor.isEmpty()
        ?Logica.saborProduto(nome,""):sabor)
      +"|"+categoria+"|"+qtd+"|"+refUnit+"|"+total; }
  static boolean intocado(JSONObject i){ return "pendente".equals(i.optString("status"))
    && i.optLong("precoCentavos")==0 && !i.optBoolean("infiltrado") && !i.optBoolean("porPeso"); }
  /** Remove cópias duplicadas da semente da lista-base (bug v1.1: semente local +
      semente remota com ids diferentes fundiram e dobraram a lista).
      Só mexe em itens com assinatura EXATA da lista-base: cópias intocadas além
      da primeira viram excluídas (lápide, pra fusão propagar); item que ela
      alterou/pegou nunca é apagado — se existe um alterado, as cópias intocadas
      restantes são a duplicação e saem. Retorna quantos saíram. */
  public int deduplicar(){
    Set<String> base=new HashSet<>();
    for(Object[] d:BASE){ int qtd=(Integer)d[2]; long total=(Integer)d[3];
      base.add(assinaturaBase((String)d[0],"",(String)d[1],qtd,Math.round((double)total/qtd),total)); }
    Map<String,List<JSONObject>> grupos=new LinkedHashMap<>();
    JSONArray a=itens(); if(a==null)return 0;
    int removidos=0; long agora=System.currentTimeMillis();
    // item SEM NOME (16/12/2026: Su incluiu pelo PC e entrou "1x "
    // na Falta, categoria Outros): nome vazio/so espacos nunca e item
    // legitimo em lista nenhuma — lapide sempre, mesmo se copia antiga
    // ativa vencer na fusao. Espelha cli.deduplicar()/PC.
    JSONArray[] listasSemNome={itens(),faltas(),estoque(),receitas()};
    for(JSONArray lista:listasSemNome){ if(lista==null)continue;
      for(int k=0;k<lista.length();k++){ JSONObject i=lista.optJSONObject(k);
        if(i==null||i.optBoolean("excluido"))continue;
        if(i.optString("nome").trim().isEmpty()){
          try{ i.put("excluido",true); i.put("atualizadoEm",agora); }
          catch(Exception e){}
          removidos++; } } }
    // fantasma de fonetica (15/12/2026): "Olhos de soja" ouvido errado
    // voltou pra lista duplicando o Oleo Vitaliv. A voz ja corrige pra
    // "oleo", entao esse nome nunca e item legitimo: lapide sempre,
    // mesmo se uma copia antiga ativa vencer na fusao por id.
    for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido"))continue;
      String nomeFantasma=Logica.semAcento(i.optString("nome")).trim();
      if(nomeFantasma.matches("olhos? de (soja|girassol|milho|canola)")
          ||nomeFantasma.equals("olhos composto")){
        try{ i.put("excluido",true); i.put("atualizadoEm",agora); }catch(Exception e){}
        removidos++; } }
    for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido")||i.isNull("totalCentavos"))continue;
      String sig=assinaturaBase(i.optString("nome"),saborItem(i),i.optString("categoria"),i.optInt("qtd",1),
        i.optLong("precoRefCentavos"),i.optLong("totalCentavos"));
      if(base.contains(sig)) grupos.computeIfAbsent(sig,x->new ArrayList<>()).add(i); }
    for(List<JSONObject> g:grupos.values()){ if(g.size()<2)continue;
      List<JSONObject> intocados=new ArrayList<>();
      JSONObject alterado=null;
      for(JSONObject i:g){
        if(intocado(i))intocados.add(i);
        // vencedor = o MAIS NOVO (alterado mais novo manda; sem
        // alterado, o intocado mais novo fica)
        else if(alterado==null
            ||i.optLong("atualizadoEm")>=alterado.optLong("atualizadoEm"))
          alterado=i; }
      Collections.sort(intocados,(x,y)->Long.compare(
        y.optLong("atualizadoEm"),x.optLong("atualizadoEm")));
      int manter=alterado!=null?0:1;
      JSONObject vencedor=alterado!=null?alterado
        :(intocados.isEmpty()?null:intocados.get(0));
      for(int k=manter;k<intocados.size();k++){ try{
        intocados.get(k).put("excluido",true);
        // lapide de dedupe 1ms ATRAS do vencedor: empate faz a
        // lapide vencer a fusao e matar o vencedor
        if(vencedor!=null)intocados.get(k).put("atualizadoEm",
          Math.max(0,vencedor.optLong("atualizadoEm")-1));
        }catch(Exception e){} removidos++; } }
    // item da base que ela alterou (ex.: pegou 3 cafés por voz, qtd/preço mudaram)
    // + cópia intocada exata da semente com o mesmo nome = duplicação restante
    Set<String> nomesBase=new HashSet<>();
    Map<String,Long> nomesAlterados=new HashMap<>();
    for(Object[] d:BASE) nomesBase.add(
      Logica.semAcento(Logica.tipoProduto((String)d[0],""))+"|"
      +Logica.semAcento(Logica.saborProduto((String)d[0],"")));
    for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
      if(i!=null&&!i.optBoolean("excluido")&&!intocado(i)){
        String nomeAlt=Logica.semAcento(
          Logica.tipoProduto(i.optString("nome"),marcaDoItem(i)))+"|"
          +Logica.semAcento(saborItem(i));
        nomesAlterados.put(nomeAlt,Math.max(
          nomesAlterados.getOrDefault(nomeAlt,0L),
          i.optLong("atualizadoEm"))); } }
    for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido")||!intocado(i)||i.isNull("totalCentavos"))continue;
      String sig=assinaturaBase(i.optString("nome"),saborItem(i),i.optString("categoria"),i.optInt("qtd",1),
        i.optLong("precoRefCentavos"),i.optLong("totalCentavos"));
      String nome=Logica.semAcento(
          Logica.tipoProduto(i.optString("nome"),marcaDoItem(i)))+"|"
        +Logica.semAcento(saborItem(i));
      if(base.contains(sig)&&nomesBase.contains(nome)&&nomesAlterados.containsKey(nome)){
        try{ i.put("excluido",true);
          i.put("atualizadoEm",
            Math.max(0,nomesAlterados.get(nome)-1));
          }catch(Exception e){} removidos++; } }
    // faltas duplicadas do mesmo produto: mesmo tipo+sabor+origem
    // e tamanho igual OU um lado sem tamanho (Leite automatico
    // qtd 2 sem tamanho + Leite 1 L qtd 1 do catalogo = uma linha
    // qtd 3, print Su 17/12/2026). Sem tamanho so junta se o
    // tamanho do tipo for unico (Margarina 500 g + 1 kg nao funde
    // a linha sem tamanho em nenhum dos dois). Quantidade soma,
    // menos copia exata (mesma qtd, mesmo tamanho, mesma origem
    // automatica/manual = copia de fusao, nao dobra).
    JSONArray fs=faltas();
    Map<String,Set<String>> tamanhosPorTipo=new HashMap<>();
    for(int k=0;k<fs.length();k++){ JSONObject f=fs.optJSONObject(k);
      if(f==null||f.optBoolean("excluido"))continue;
      String[] t=tamanhoItem(f);
      if(Logica.tamanhoConhecido(t))
        tamanhosPorTipo.computeIfAbsent(chaveFalta(f),
          x->new HashSet<>()).add(t[3]); }
    List<JSONObject> faltasVistas=new ArrayList<>();
    for(int k=0;k<fs.length();k++){ JSONObject f=fs.optJSONObject(k);
      if(f==null||f.optBoolean("excluido"))continue;
      JSONObject atual=null;
      for(JSONObject cand:faltasVistas){
        if(!chaveFalta(cand).equals(chaveFalta(f)))continue;
        String[] tc=tamanhoItem(cand), tf=tamanhoItem(f);
        boolean kc=Logica.tamanhoConhecido(tc),
          kf=Logica.tamanhoConhecido(tf);
        if(kc&&kf&&!Logica.mesmoTamanho(tc,tf))continue;
        if(kc!=kf&&tamanhosPorTipo.getOrDefault(chaveFalta(f),
            Collections.emptySet()).size()>1)continue;
        atual=cand; break; }
      if(atual==null) faltasVistas.add(f);
      else {
        // vencedor = a copia MAIS NOVA (o tamanho da outra vai
        // pra ela nos campos preservados abaixo)
        boolean atualTam=Logica.tamanhoConhecido(tamanhoItem(atual));
        boolean fTam=Logica.tamanhoConhecido(tamanhoItem(f));
        JSONObject fica=f.optLong("atualizadoEm")
            >=atual.optLong("atualizadoEm")?f:atual;
        JSONObject sai=fica==atual?f:atual;
        if(sai==atual)faltasVistas.set(faltasVistas.indexOf(atual),f);
        boolean copiaExata=fica.optInt("qtd",1)==sai.optInt("qtd",1)
          &&atualTam==fTam
          &&fica.optBoolean("automatica")==sai.optBoolean("automatica");
        try{ fica.put("qtd",copiaExata?fica.optInt("qtd",1)
            :fica.optInt("qtd",1)+sai.optInt("qtd",1));
          if(sai.optBoolean("flagCarrinho"))
            fica.put("flagCarrinho",true);
          // manual + automatica: fica manual (repor nao apaga a
          // linha dela; a automatica nao recria, acharFalta acha)
          if(!sai.optBoolean("automatica")||!fica.optBoolean("automatica"))
            fica.put("automatica",false);
          for(String campo:new String[]{"tamanhoEmbalagem",
              "codigoBarras","marcaPreferida","categoria","unidade"})
            if(fica.optString(campo,"").isEmpty()
                &&!sai.optString(campo,"").isEmpty())
              fica.put(campo,sai.optString(campo,""));
          sai.put("excluido",true);
          // lapide de dedupe 1ms atras do vencedor: empate faz a
          // lapide vencer a fusao seguinte e matar o vencedor
          // (video Su v2.39: contador 10 vira 7)
          fica.put("atualizadoEm",Math.max(agora,
            fica.optLong("atualizadoEm")));
          sai.put("atualizadoEm",Math.max(0,
            fica.optLong("atualizadoEm")-1));
        }catch(Exception e){} removidos++; } }
    // mesmo produto com nome escrito diferente ("atum" x "Atum",
    // "Atum solido" x Atum, ids diferentes da fusao): fica um so —
    // pendente, sem infiltrado, mesma categoria, mesmo sabor/tamanho
    Map<String,List<JSONObject>> porNomeExato=new LinkedHashMap<>();
    for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido")||i.optBoolean("infiltrado")
        ||!"pendente".equals(i.optString("status")))continue;
      String chave=Logica.semAcento(
          Logica.tipoProduto(i.optString("nome"),marcaDoItem(i)))+"|"
        +Logica.semAcento(saborItem(i))+"|"+tamanhoItem(i)[3]+"|"
        +i.optString("categoria");
      porNomeExato.computeIfAbsent(chave,x->new ArrayList<>()).add(i); }
    for(List<JSONObject> g:porNomeExato.values()){
      if(g.size()<2)continue;
      // so dedupe quando o nome escrito difere; duplicado identico
      // que ela pos de proposito nao se toca
      Set<String> caixas=new HashSet<>();
      for(JSONObject i:g)caixas.add(i.optString("nome"));
      if(caixas.size()<2)continue;
      JSONObject fica=null;
      for(JSONObject i:g)
        if(i.optString("nome").equals(Logica.nomePadrao(i.optString("nome"))))
          if(fica==null||i.optLong("atualizadoEm")>=fica.optLong("atualizadoEm"))fica=i;
      if(fica==null){ // sem nome padrao: o mais novo vence
        for(JSONObject i:g)
          if(fica==null||i.optLong("atualizadoEm")
              >=fica.optLong("atualizadoEm"))fica=i; }
      try{ fica.put("atualizadoEm",Math.max(agora,
        fica.optLong("atualizadoEm"))); }catch(Exception e){}
      for(JSONObject i:g){ if(i==fica)continue;
        try{ i.put("excluido",true);
          i.put("atualizadoEm",Math.max(0,
            fica.optLong("atualizadoEm")-1)); }catch(Exception e){}
        removidos++; } }
    removidos+=reconciliarFaltasEstoque();
    if(removidos>0)tocar();
    return removidos; }
  /** Funde duas versoes da MESMA compra (local x servidor) sem nunca
      desfazer o completar do QR: a versao mais nova manda, mas desconto
      discriminado, codigo/descricao da nota, marca, chaveHash e a trava
      de QR sao UNIAO — o que uma versao ja completou, a outra nao apaga.
      (Defeito 15/12/2026: compra travada, a versao do servidor vencia
      sempre na fusao e o completar local era descartado.) */
  static JSONObject fundirCompra(JSONObject a,JSONObject b){
    if(a==null)return b; if(b==null)return a;
    JSONObject nova=a.optLong("atualizadoEm")>b.optLong("atualizadoEm")?a:b;
    JSONObject velha=nova==a?b:a;
    try{
      JSONObject r=new JSONObject(nova.toString());
      // lapide de compra manual excluida: a versao excluida mais nova
      // vence e nao ressuscita de copia antiga; QR nunca e excluido
      boolean lapide=(a.optBoolean("excluido")
          &&a.optLong("atualizadoEm")>=b.optLong("atualizadoEm"))
        ||(b.optBoolean("excluido")
          &&b.optLong("atualizadoEm")>=a.optLong("atualizadoEm"));
      // compra arquivada depois do reset vence a lapide do reset:
      // mesmo id qr-hash, carimbo de arquivamento (ou dos itens,
      // v2.22 sem atualizadoEm no registro) posterior ao resetEm
      boolean arquivadaPosReset=
        (!a.optBoolean("excluido")&&b.optBoolean("excluido")
          &&b.optLong("resetEm")>0&&carimboCompra(a)>b.optLong("resetEm"))
        ||(!b.optBoolean("excluido")&&a.optBoolean("excluido")
          &&a.optLong("resetEm")>0&&carimboCompra(b)>a.optLong("resetEm"));
      boolean lapideReset=!arquivadaPosReset&&(
        (a.optBoolean("excluido")&&a.optLong("resetEm")>0
            &&a.optLong("resetEm")>=carimboCompra(b))
          ||(b.optBoolean("excluido")&&b.optLong("resetEm")>0
            &&b.optLong("resetEm")>=carimboCompra(a)));
      r.put("excluido",lapideReset||(lapide&&!arquivadaPosReset
          &&!compraTravadaQr(a)&&!compraTravadaQr(b)));
      if(arquivadaPosReset){ r.remove("resetEm");
        long carimbo=Math.max(carimboCompra(a),carimboCompra(b));
        r.put("arquivadoEm",carimbo); }
      if(compraTravadaQr(a)||compraTravadaQr(b)){
        r.put("origem","qr"); r.put("qrConfirmado",true); }
      if(r.optString("chaveHash","").isEmpty()
          &&!velha.optString("chaveHash","").isEmpty())
        r.put("chaveHash",velha.optString("chaveHash",""));
      if(!r.has("tipo")&&velha.has("tipo")){
        r.put("tipo",velha.optString("tipo"));
        r.put("mensalCentavos",velha.optLong("mensalCentavos"));
        r.put("porForaCentavos",velha.optLong("porForaCentavos")); }
      if(r.optLong("descontoCentavos")<=0
          &&velha.optLong("descontoCentavos")>0
          &&velha.optLong("totalCentavos")==r.optLong("totalCentavos")){
        r.put("descontoCentavos",velha.optLong("descontoCentavos"));
        r.put("subtotalCentavos",velha.optLong("subtotalCentavos")); }
      JSONArray itsR=r.optJSONArray("itens");
      JSONArray itsV=velha.optJSONArray("itens");
      if(itsR!=null&&itsV!=null)
        for(int j=0;j<itsV.length();j++){
          JSONObject iv=itsV.optJSONObject(j); if(iv==null)continue;
          JSONObject ir=null;
          for(int k=0;k<itsR.length()&&ir==null;k++){
            JSONObject cand=itsR.optJSONObject(k); if(cand==null)continue;
            boolean mesmoCodigo=!iv.optString("codigoNota","").isEmpty()
              &&iv.optString("codigoNota","")
                .equals(cand.optString("codigoNota",""));
            boolean mesmoNome=Logica.semAcento(cand.optString("nome",""))
                .equals(Logica.semAcento(iv.optString("nome","")))
              &&cand.optInt("qtd",1)==iv.optInt("qtd",1);
            boolean mesmoItem=mesmoNome
              &&cand.optLong("totalCentavos")==iv.optLong("totalCentavos");
            // reserva: total muda quando o desconto discriminado entra;
            // nome+qtd+marca ainda e o mesmo item (desconto nao some)
            boolean mesmoSemTotal=mesmoNome
              &&Logica.semAcento(marcaDoItem(cand))
                .equals(Logica.semAcento(marcaDoItem(iv)));
            if(mesmoCodigo||mesmoItem||mesmoSemTotal)ir=cand; }
          if(ir==null)continue;
          // desconto discriminado nunca some: vale o da versao mais nova
          // do item; se a nova nao tem e a velha tem, fica o da velha
          long descR=descontoItem(ir), descV=descontoItem(iv);
          if(descV>0&&(descR==0
              ||iv.optLong("atualizadoEm")>ir.optLong("atualizadoEm")))
            ir.put("descontoCentavos",descV);
          for(String campo:new String[]{"codigoNota","codigoBarras","descricaoNota",
              "marca","marcaPreferida","unidade","tamanhoEmbalagem"})
            if(ir.optString(campo,"").isEmpty()
                &&!iv.optString(campo,"").isEmpty())
              ir.put(campo,iv.optString(campo,""));
          if(pesoGramasItem(ir)<=0&&pesoGramasItem(iv)>0){
            ir.put("porPeso",true);
            ir.put("pesoGramas",pesoGramasItem(iv)); }
          if(ir.optInt("unidades")<=0&&iv.optInt("unidades")>0)
            ir.put("unidades",iv.optInt("unidades"));
          ir.put("atualizadoEm",Math.max(ir.optLong("atualizadoEm"),
            iv.optLong("atualizadoEm"))); }
      r.put("atualizadoEm",Math.max(carimboCompra(a),carimboCompra(b)));
      return r;
    }catch(Exception e){ return nova; } }
  /** Fusão simples item a item pelo atualizadoEm; histórico união por id. */
  /** Fusao de um item do estoque: base = versao mais nova; variantes por
      marca+sabor em uniao (a mais nova de cada uma vence; sabor diferente
      da mesma marca e variante diferente — suco em po Tang limao/guarana/
      uva nao pode virar um so). Lapide mais nova
      vence inteira (limpeza nao ressuscita variante). */
  static JSONObject fundirItemEstoque(JSONObject a,JSONObject b){
    // empate de carimbo: a lapide vence, nao a ordem dos lados
    JSONObject novo=a.optLong("atualizadoEm")>b.optLong("atualizadoEm")?a
      :b.optLong("atualizadoEm")>a.optLong("atualizadoEm")?b
      :a.optBoolean("excluido")?a:b;
    JSONObject velho=novo==a?b:a;
    try{
      JSONObject out=new JSONObject(novo.toString());
      if(novo.optBoolean("excluido")!=velho.optBoolean("excluido")){
        JSONObject lapide=novo.optBoolean("excluido")?novo:velho;
        JSONObject ativo=novo.optBoolean("excluido")?velho:novo;
        String saborLap=saborItem(lapide);
        // excluir um sabor nao exclui o tipo nem outro sabor
        if(!saborLap.isEmpty()&&!Logica.semAcento(saborLap)
            .equals(Logica.semAcento(saborItem(ativo))))
          return new JSONObject(ativo.toString());
        return out; }
      if(novo.optBoolean("excluido"))return out;
      Map<String,JSONObject> vars=new LinkedHashMap<>();
      for(JSONObject fonte:new JSONObject[]{velho,novo}){
        JSONArray vs=variantesEstoque(new JSONObject(fonte.toString()));
        for(int k=0;k<vs.length();k++){ JSONObject v=vs.optJSONObject(k);
          if(v==null)continue;
          String saborVar=v.optString("sabor","");
          if(saborVar.isEmpty())saborVar=saborItem(fonte);
          String chave=Logica.semAcento(Logica.marcaPadrao(v.optString("marca","")))
            +"|"+Logica.semAcento(saborVar);
          JSONObject atual=vars.get(chave);
          if(atual==null||v.optLong("atualizadoEm")>atual.optLong("atualizadoEm")
              ||(v.optLong("atualizadoEm")==atual.optLong("atualizadoEm")
                &&v.optBoolean("excluido")&&!atual.optBoolean("excluido"))){
            JSONObject vencedora=new JSONObject(v.toString());
            // sabor da fonte vai no campo: variante sem sabor no
            // recipiente vira variante extra na proxima fusao
            if(vencedora.optString("sabor","").isEmpty()
                &&!saborVar.isEmpty())vencedora.put("sabor",saborVar);
            // EAN/tamanho em uniao: copia nova sem codigo (PC/edicao
            // de quantidade) nao apaga o EAN que a outra ja tinha
            if(atual!=null)for(String campo:new String[]{
                "codigoBarras","tamanhoEmbalagem"})
              if(vencedora.optString(campo,"").isEmpty()
                  &&!atual.optString(campo,"").isEmpty())
                vencedora.put(campo,atual.optString(campo,""));
            vars.put(chave,vencedora); }
          else{ if(atual.optString("sabor","").isEmpty()
                &&!saborVar.isEmpty())atual.put("sabor",saborVar);
            for(String campo:new String[]{
              "codigoBarras","tamanhoEmbalagem"})
            if(atual.optString(campo,"").isEmpty()
                &&!v.optString(campo,"").isEmpty())
              atual.put(campo,v.optString(campo,"")); } } }
      JSONArray vs=new JSONArray();
      for(JSONObject v:vars.values())vs.put(v);
      out.put("variantes",vs);
      out.put("porPeso",a.optBoolean("porPeso")||b.optBoolean("porPeso")
        ||pesoTotalEstoque(out)>0);
      aplicarMetaMinimo(out,java.util.Arrays.asList(a,b));
      if(!out.has("unidadeEstoque")&&velho.has("unidadeEstoque"))
        out.put("unidadeEstoque",velho.optString("unidadeEstoque",""));
      if(!out.has("unidadesPorPacote")&&velho.has("unidadesPorPacote"))
        out.put("unidadesPorPacote",velho.optInt("unidadesPorPacote"));
      if(!out.has("saboresRestaurados")&&velho.has("saboresRestaurados"))
        out.put("saboresRestaurados",velho.optBoolean("saboresRestaurados"));
      for(String campo:new String[]{"codigoBarras","tamanhoEmbalagem",
          "marcaPreferida","codigoNota"})
        if(out.optString(campo,"").isEmpty()
            &&!velho.optString(campo,"").isEmpty())
          out.put(campo,velho.optString(campo,""));
      sincronizarTemEstoque(out);
      return out;
    }catch(Exception e){ return novo; } }

  public static Estado fundir(Estado local,Estado remoto){
    if(remoto==null)return local; if(local==null)return remoto;
    long resetLocal=local.raiz.optLong("resetEm");
    long resetRemoto=remoto.raiz.optLong("resetEm");
    if(resetLocal!=resetRemoto){
      Estado vencedor=resetLocal>resetRemoto?local:remoto;
      try{ return new Estado(new JSONObject(vencedor.raiz.toString())); }
      catch(Exception e){ return vencedor; } }
    try{ Map<String,JSONObject> mapa=new LinkedHashMap<>();
      for(Estado e:new Estado[]{remoto,local}){ JSONArray a=e.itens(); if(a==null)continue;
        for(int k=0;k<a.length();k++){JSONObject i=a.optJSONObject(k); if(i==null)continue; String id=i.optString("id");
          JSONObject atual=mapa.get(id);
          if(atual==null||escolherVersaoLista(atual,i)==i){
            JSONObject vencedora=new JSONObject(i.toString());
            if(atual!=null)for(String campo:new String[]{
                "codigoBarras","tamanhoEmbalagem"})
              if(vencedora.optString(campo,"").isEmpty()
                  &&!atual.optString(campo,"").isEmpty())
                vencedora.put(campo,atual.optString(campo,""));
            mapa.put(id,vencedora); }
          else for(String campo:new String[]{
              "codigoBarras","tamanhoEmbalagem"})
            if(atual.optString(campo,"").isEmpty()
                &&!i.optString(campo,"").isEmpty())
              atual.put(campo,i.optString(campo,"")); } }
      Map<String,JSONObject> hist=new LinkedHashMap<>();
      for(Estado e:new Estado[]{remoto,local}){ JSONArray h=e.historico(); if(h==null)continue;
        for(int k=0;k<h.length();k++){JSONObject r=h.optJSONObject(k); if(r==null)continue;
          JSONObject atualHist=hist.get(r.optString("id"));
          if(atualHist==null)hist.put(r.optString("id"),r);
          else hist.put(r.optString("id"),fundirCompra(atualHist,r)); } }
      Estado base=local.raiz.optLong("atualizadoEm")>=remoto.raiz.optLong("atualizadoEm")?local:remoto;
      JSONObject r=new JSONObject(base.raiz.toString());
      // escalares por carimbo proprio, nao pela base inteira:
      // limite novo nao volta pro antigo de copia velha
      long carimboLimiteLocal=local.raiz.optLong("limiteAtualizadoEm")>0
        ?local.raiz.optLong("limiteAtualizadoEm")
        :local.raiz.optLong("atualizadoEm");
      long carimboLimiteRemoto=remoto.raiz.optLong("limiteAtualizadoEm")>0
        ?remoto.raiz.optLong("limiteAtualizadoEm")
        :remoto.raiz.optLong("atualizadoEm");
      Estado donoLimite=carimboLimiteLocal>=carimboLimiteRemoto
        ?local:remoto;
      r.put("limiteCentavos",donoLimite.limite());
      r.put("limiteAtualizadoEm",Math.max(carimboLimiteLocal,
        carimboLimiteRemoto));
      // limite separado semanal/livre: cada um pelo seu carimbo;
      // estado antigo sem o campo vale 0 com carimbo 0 e nunca
      // apaga limite novo do outro lado
      for(String ctxLim:new String[]{"falta","livre"}){
        String campo=campoLimite(ctxLim), campoEm=campoLimiteEm(ctxLim);
        long emLocal=local.raiz.optLong(campoEm);
        long emRemoto=remoto.raiz.optLong(campoEm);
        Estado dono=emLocal>=emRemoto?local:remoto;
        r.put(campo,dono.limite(ctxLim));
        r.put(campoEm,Math.max(emLocal,emRemoto)); }
      r.put("atualizadoEm",Math.max(local.raiz.optLong("atualizadoEm"),
        remoto.raiz.optLong("atualizadoEm")));
      r.put("organizacaoVersao",Math.max(
        local.raiz.optInt("organizacaoVersao"),
        remoto.raiz.optInt("organizacaoVersao")));
      JSONArray itens=new JSONArray(); for(JSONObject i:mapa.values())itens.put(i); r.put("itens",itens);
      JSONArray hs=new JSONArray(); for(JSONObject x:hist.values())hs.put(x); r.put("historico",hs);
      Map<String,JSONObject> faltasMap=new LinkedHashMap<>();
      for(Estado e:new Estado[]{remoto,local}){ JSONArray a=e.faltas(); if(a==null)continue;
        for(int k=0;k<a.length();k++){JSONObject i=a.optJSONObject(k); if(i==null)continue; String id=i.optString("id");
          JSONObject atual=faltasMap.get(id);
          if(atual==null||escolherVersaoLista(atual,i)==i){
            JSONObject vencedora=new JSONObject(i.toString());
            if(atual!=null)for(String campo:new String[]{
                "codigoBarras","tamanhoEmbalagem"})
              if(vencedora.optString(campo,"").isEmpty()
                  &&!atual.optString(campo,"").isEmpty())
                vencedora.put(campo,atual.optString(campo,""));
            faltasMap.put(id,vencedora); }
          else for(String campo:new String[]{
              "codigoBarras","tamanhoEmbalagem"})
            if(atual.optString(campo,"").isEmpty()
                &&!i.optString(campo,"").isEmpty())
              atual.put(campo,i.optString(campo,"")); } }
      JSONArray fs=new JSONArray(); for(JSONObject x:faltasMap.values())fs.put(x); r.put("faltas",fs);
      Map<String,JSONObject> receitasMap=new LinkedHashMap<>();
      for(Estado e:new Estado[]{remoto,local}){ JSONArray a=e.raiz.optJSONArray("receitas");
        if(a==null)continue;
        for(int k=0;k<a.length();k++){JSONObject i=a.optJSONObject(k); if(i==null)continue;
          String id=i.optString("id"); JSONObject atual=receitasMap.get(id);
          if(atual==null||i.optLong("atualizadoEm")>atual.optLong("atualizadoEm")
              ||(i.optLong("atualizadoEm")==atual.optLong("atualizadoEm")
                &&i.optBoolean("excluido")&&!atual.optBoolean("excluido")))
            receitasMap.put(id,i);} }
      if(!receitasMap.isEmpty()){ JSONArray rs=new JSONArray();
        for(JSONObject x:receitasMap.values())rs.put(x); r.put("receitas",rs); }
      // referências: união, local vence em empate
      JSONObject refs=new JSONObject(); JSONObject rr=remoto.raiz.optJSONObject("referencias"),rl=local.raiz.optJSONObject("referencias");
      if(rr!=null){Iterator<String> it=rr.keys();while(it.hasNext()){String k=it.next();refs.put(k,rr.optLong(k));}}
      if(rl!=null){Iterator<String> it=rl.keys();while(it.hasNext()){String k=it.next();refs.put(k,rl.optLong(k));}}
      r.put("referencias",refs);
      // local da compra: o definido mais recentemente vence (localCompraEm)
      Estado donoLocal=local.raiz.optLong("localCompraEm")>=remoto.raiz.optLong("localCompraEm")?local:remoto;
      r.put("localCompra",donoLocal.localCompra());
      r.put("localCompraEm",Math.max(local.raiz.optLong("localCompraEm"),remoto.raiz.optLong("localCompraEm")));
      JSONArray locais=new JSONArray(); Set<String> vistosLocal=new HashSet<>();
      for(Estado e:new Estado[]{donoLocal,local,remoto}){ JSONArray lu=e.raiz.optJSONArray("locaisUsados");
        if(lu!=null) for(int k=0;k<lu.length()&&locais.length()<8;k++){ String x=lu.optString(k).trim();
          if(!x.isEmpty()&&vistosLocal.add(Logica.semAcento(x)))locais.put(x); } }
      r.put("locaisUsados",locais);
      JSONObject apelidos=new JSONObject(); boolean temApelido=false;
      for(Estado e:new Estado[]{remoto,local}){ JSONObject ap=e.raiz.optJSONObject("apelidosLocais");
        if(ap!=null){ Iterator<String> it=ap.keys();
          while(it.hasNext()){ String k=it.next(); apelidos.put(k,ap.optString(k)); temApelido=true; } } }
      if(temApelido)r.put("apelidosLocais",apelidos);
      // estoque casa pelo MESMO PRODUTO (tipo+tamanho ou EAN), nao
      // pelo nome escrito: "Atum solido" de um aparelho funde com
      // Atum do outro; amaciante 500 ml nao funde com 1,2 L.
      // Ativo prefere o recipiente ativo do tipo (so sem ele revive
      // a lapide do mesmo id); lapide so funde com lapide de mesmo
      // nome+sabor/id — lapide de sabor nao mata o tipo inteiro, e
      // quem decide lapide x ativo antigo e a organizacao abaixo.
      List<JSONObject> estoqueFundido=new ArrayList<>();
      for(Estado e:new Estado[]{remoto,local}){ JSONArray a=e.raiz.optJSONArray("estoque");
        if(a==null)continue;
        for(int k=0;k<a.length();k++){JSONObject i=a.optJSONObject(k); if(i==null)continue;
          JSONObject atual=null;
          if(i.optBoolean("excluido")){
            for(JSONObject cand:estoqueFundido){
              boolean mesmoId=!i.optString("id","").isEmpty()
                &&i.optString("id","").equals(cand.optString("id",""));
              if(cand.optBoolean("excluido")
                  &&mesmoProdutoEstoque(cand,i)
                  &&(mesmoId
                     ||(Logica.semAcento(cand.optString("nome",""))
                          .equals(Logica.semAcento(i.optString("nome","")))
                        &&Logica.semAcento(saborItem(cand))
                          .equals(Logica.semAcento(saborItem(i)))))){
                atual=cand; break; } }
            // lapide empatada/mais nova funde com o ativo do mesmo
            // id/nome+sabor: empate, a lapide vence (nao ressuscita)
            if(atual==null)for(JSONObject cand:estoqueFundido){
              boolean mesmoId=!i.optString("id","").isEmpty()
                &&i.optString("id","").equals(cand.optString("id",""));
              if(!cand.optBoolean("excluido")
                  &&i.optLong("atualizadoEm")>=cand.optLong("atualizadoEm")
                  &&(mesmoId
                     ||(Logica.semAcento(cand.optString("nome",""))
                          .equals(Logica.semAcento(i.optString("nome","")))
                        &&Logica.semAcento(saborItem(cand))
                          .equals(Logica.semAcento(saborItem(i)))))){
                atual=cand; break; } }
          }else{
            for(JSONObject cand:estoqueFundido)
              if(!cand.optBoolean("excluido")
                  &&mesmoProdutoEstoque(cand,i)){ atual=cand; break; }
            if(atual==null)for(JSONObject cand:estoqueFundido)
              if(!i.optString("id","").isEmpty()
                  &&i.optString("id","").equals(cand.optString("id",""))){
                atual=cand; break; } }
          if(atual==null)estoqueFundido.add(new JSONObject(i.toString()));
          else estoqueFundido.set(estoqueFundido.indexOf(atual),
            fundirItemEstoque(atual,i)); } }
      if(!estoqueFundido.isEmpty()){ JSONArray es=new JSONArray();
        for(JSONObject x:estoqueFundido)es.put(x); r.put("estoque",es); }
      JSONObject preLocal=local.preLista(), preRemota=remoto.preLista();
      JSONObject preNova=preLocal==null?preRemota:(preRemota==null?preLocal
        :(preLocal.optLong("geradaEm")>=preRemota.optLong("geradaEm")?preLocal:preRemota));
      if(preNova!=null)r.put("preLista",new JSONObject(preNova.toString()));
      JSONObject decisoes=new JSONObject();
      for(Estado e:new Estado[]{remoto,local}){ JSONObject dd=e.raiz.optJSONObject("decisoesDestino");
        if(dd==null)continue; Iterator<String> it=dd.keys();
        while(it.hasNext()){ String k=it.next(); JSONObject nova=dd.optJSONObject(k);
          JSONObject atual=decisoes.optJSONObject(k);
          if(atual==null||nova.optLong("atualizadoEm")>=atual.optLong("atualizadoEm"))
            decisoes.put(k,new JSONObject(nova.toString())); } }
      if(decisoes.keys().hasNext())r.put("decisoesDestino",decisoes);
      JSONArray atalhos=new JSONArray(); Set<String> vistosAtalho=new HashSet<>();
      for(Estado e:new Estado[]{local,remoto}){ JSONArray at=e.raiz.optJSONArray("atalhosSemanal");
        if(at!=null)for(int k=0;k<at.length();k++){ String x=at.optString(k).trim();
          if(!x.isEmpty()&&vistosAtalho.add(Logica.semAcento(x)))atalhos.put(x); } }
      if(atalhos.length()>0)r.put("atalhosSemanal",atalhos);
      // fotos do cupom inteiro em partes (alternativa sem SEFAZ):
      // uniao por id (cada parte e um registro), a
      // versao mais nova vence - foto ja lida pela Muse (sem base64,
      // status processada) nao ressuscita na fusao
      Map<String,JSONObject> fotosMap=new LinkedHashMap<>();
      for(Estado e:new Estado[]{remoto,local}){ JSONArray a=e.raiz.optJSONArray("fotosCupom");
        if(a==null)continue;
        for(int k=0;k<a.length();k++){JSONObject i=a.optJSONObject(k); if(i==null)continue;
          String idFoto=i.optString("id"); if(idFoto.isEmpty())continue;
          JSONObject atualFoto=fotosMap.get(idFoto);
          if(atualFoto==null||i.optLong("atualizadoEm")>=atualFoto.optLong("atualizadoEm"))
            fotosMap.put(idFoto,i);} }
      if(!fotosMap.isEmpty()){ JSONArray fs2=new JSONArray();
        // partes do mesmo envio juntas e na ordem (grupo, parte)
        List<JSONObject> ordenadas=new ArrayList<>(fotosMap.values());
        Collections.sort(ordenadas,(a,b)->{
          int c=Long.compare(a.optLong("data"),b.optLong("data"));
          if(c!=0)return c;
          c=a.optString("grupo",a.optString("id"))
            .compareTo(b.optString("grupo",b.optString("id")));
          if(c!=0)return c;
          return Integer.compare(a.optInt("parte",1),b.optInt("parte",1)); });
        for(JSONObject x:ordenadas)fs2.put(x); r.put("fotosCupom",fs2); }
      // fotos de etiqueta guardadas no backend isolado: uniao por
      // id, mais nova vence, teto 60 — copia antiga sem a foto nao
      // apaga a guardada, reset ja limpou dos dois lados
      Map<String,JSONObject> fotosEtMap=new LinkedHashMap<>();
      for(Estado e:new Estado[]{remoto,local}){
        JSONArray a=e.raiz.optJSONArray("fotosEtiqueta");
        if(a==null)continue;
        for(int k=0;k<a.length();k++){
          JSONObject i=a.optJSONObject(k); if(i==null)continue;
          String idFoto=i.optString("id"); if(idFoto.isEmpty())continue;
          JSONObject atualFoto=fotosEtMap.get(idFoto);
          if(atualFoto==null
              ||i.optLong("atualizadoEm")>=atualFoto.optLong("atualizadoEm"))
            fotosEtMap.put(idFoto,i); } }
      if(!fotosEtMap.isEmpty()){
        List<JSONObject> fotosEt=new ArrayList<>(fotosEtMap.values());
        Collections.sort(fotosEt,(a,b)->
          Long.compare(a.optLong("data"),b.optLong("data")));
        while(fotosEt.size()>60)fotosEt.remove(0);
        JSONArray fe=new JSONArray();
        for(JSONObject x:fotosEt)fe.put(x);
        r.put("fotosEtiqueta",fe); }
      // diagnosticos pra Muse: uniao por id, mais novo vence (lido
      // nao volta a aguardando), ultimos 10
      Map<String,JSONObject> diagMap=new LinkedHashMap<>();
      for(Estado e:new Estado[]{remoto,local}){
        JSONArray a=e.raiz.optJSONArray("diagnosticos");
        if(a==null)continue;
        for(int k=0;k<a.length();k++){
          JSONObject i=a.optJSONObject(k); if(i==null)continue;
          String idDiag=i.optString("id"); if(idDiag.isEmpty())continue;
          JSONObject atualDiag=diagMap.get(idDiag);
          if(atualDiag==null
              ||i.optLong("atualizadoEm")>=atualDiag.optLong("atualizadoEm"))
            diagMap.put(idDiag,i); } }
      if(!diagMap.isEmpty()){
        List<JSONObject> diags=new ArrayList<>(diagMap.values());
        Collections.sort(diags,(a,b)->
          Long.compare(a.optLong("data"),b.optLong("data")));
        while(diags.size()>10)diags.remove(0);
        JSONArray ds=new JSONArray();
        for(JSONObject x:diags)ds.put(x);
        r.put("diagnosticos",ds); }
      Estado fundido=new Estado(r); fundido.recuperarComprasReset();
      fundido.deduplicar();
      fundido.limparReferenciasOrfas();
      fundido.garantirTipos(); fundido.garantirOrganizacao();
      fundido.limparReferenciasOrfas();
      fundido.marcarOrganizacaoAtual();
      return fundido;
    }catch(Exception e){ e.printStackTrace(); return local; } }
  /** Marcas da compra-base de 13/12/2026, da tabela da nota (SEFAZ):
      so onde a descricao diz a marca com seguranca. */
  static final String[][] MARCAS_BASE={
    {"Feijão","Saboroso"},{"Arroz","Assaí Chef"},{"Suco","Assaí"},
    {"Suco Tang limão","Tang"},{"Suco Tang guaraná","Tang"},
    {"Tang limão","Tang"},{"Suco de guaraná","Tang"},
    {"Suco baunilha e limão","Mid"},{"Suco de maracujá","Mid"},
    {"Suco Tang uva","Tang"},{"Suco de uva","Tang"},{"Batata palha","Assaí"},{"Maionese","Heinz"},
    {"Óleo","Vitaliv"},{"Óleo composto","Dom Pedro"},{"Tempero Sazón nordeste","Ajinomoto"},{"Sazón nordeste","Ajinomoto"},
    {"Açúcar","Assaí Chef"},{"Queijo ralado","Ipanema"},{"Macarrão","Camil"},
    {"Molho de tomate","Predilecta"},{"Fubá","Yoki"},{"Café","Caboclo"},
    {"Leite","Assaí Chef"},{"Pão de forma","Panco"},{"Detergente","Limpol"},
    {"Papel higiênico","Hyris"},{"Amaciante","Downy"},
    {"Bloco sanitário","Lipex"},{"Sabonete","Albany"},
    {"Pasta de dente","Oral-B"},{"Margarina","Supreme"},{"Requeijão","Vigor"}};
  /** Preenche marca (so onde esta vazia) na compra-base e como marca
      preferida na lista/estoque. Nao muda preco/total nenhum. Idempotente. */
  public int garantirMarcasBase(){
    Map<String,String> mapa=new HashMap<>();
    for(String[] par:MARCAS_BASE)mapa.put(
      Logica.semAcento(Logica.tipoProduto(par[0],par[1]))+"|"
      +Logica.semAcento(Logica.saborProduto(par[0],par[1])),par[1]);
    int mudados=0;
    JSONArray h=historicoVisivel();
    for(int k=0;k<h.length();k++){ JSONObject r=h.optJSONObject(k);
      if(r==null||!"compra-base-2026-12-13".equals(r.optString("id")))continue;
      JSONArray its=r.optJSONArray("itens"); if(its==null)continue;
      for(int j=0;j<its.length();j++){ JSONObject it=its.optJSONObject(j);
        if(it==null||!marcaDoItem(it).isEmpty())continue;
        String marca=mapa.get(Logica.semAcento(
          Logica.tipoProduto(it.optString("nome"),""))+"|"
          +Logica.semAcento(saborItem(it)));
        if(marca==null)continue;
        try{ it.put("marca",marca); it.put("marcaPreferida",marca); }catch(Exception e){}
        gravarReferencia(it.optString("nome"),marca,precoDoItemHistorico(it));
        mudados++; } }
    JSONArray a=itens();
    for(int k=0;k<a.length();k++){ JSONObject i=a.optJSONObject(k);
      if(i==null||i.optBoolean("excluido")||!marcaPreferida(i).isEmpty())continue;
      String marca=mapa.get(Logica.semAcento(
        Logica.tipoProduto(i.optString("nome"),""))+"|"
        +Logica.semAcento(saborItem(i)));
      if(marca==null)continue;
      try{ i.put("marcaPreferida",marca);
        long ref=referencia(i.optString("nome"),marca);
        if(ref>0)i.put("precoRefCentavos",ref);
        i.put("atualizadoEm",System.currentTimeMillis()); }catch(Exception e){}
      mudados++; }
    for(String[] par:MARCAS_BASE){
      JSONObject est=acharEstoque(par[0]);
      if(est!=null&&marcaPreferida(est).isEmpty()){
        definirEstoque(par[0],-1,-1,par[1]); mudados++; } }
    if(mudados>0)tocar();
    return mudados; }
  /** Lista-base da compra de 13/12/2026 (total ditado R$ 299,02). */
  static final Object[][] BASE={
      {"Feijão","Mercearia",3,2247},{"Arroz","Mercearia",1,2129},{"Suco","Mercearia",2,618},
      {"Suco Tang limão","Mercearia",3,282},{"Suco Tang guaraná","Mercearia",3,282},{"Suco baunilha e limão","Mercearia",3,267},
      {"Suco de maracujá","Mercearia",3,267},{"Suco Tang uva","Mercearia",3,282},{"Batata palha","Mercearia",1,1199},
      {"Maionese","Mercearia",1,699},{"Atum","Mercearia",1,1149},{"Óleo","Mercearia",2,1510},
      {"Óleo composto","Mercearia",1,899},{"Tempero Sazón nordeste","Mercearia",1,625},{"Açúcar","Mercearia",3,1065},
      {"Queijo ralado","Mercearia",3,1197},{"Macarrão","Mercearia",4,996},{"Molho de tomate","Mercearia",10,1450},
      {"Fubá","Mercearia",1,649},{"Café","Mercearia",1,1889},{"Leite","Mercearia",2,898},{"Pão de forma","Mercearia",1,869},
      {"Papel toalha","Limpeza e higiene",1,549},{"Detergente","Limpeza e higiene",3,597},
      {"Papel higiênico","Limpeza e higiene",1,1159},{"Sabão em pó","Limpeza e higiene",1,2099},
      {"Amaciante","Limpeza e higiene",1,1790},{"Bloco sanitário","Limpeza e higiene",1,629},
      {"Sabonete","Limpeza e higiene",6,714},{"Pasta de dente","Limpeza e higiene",3,897}};
  public static Estado listaBase(){ Estado e=novo();
    for(Object[] d:BASE){ int qtd=(Integer)d[2]; long total=(Integer)d[3];
      JSONObject i=novoItem((String)d[0],(String)d[1],qtd,Math.round((double)total/qtd));
      // id determinístico: semente local e remota são o MESMO item na fusão
      try{i.put("id","base-"+Logica.semAcento((String)d[0]).replace(" ","-"));
          i.put("totalCentavos",total);}catch(Exception ex){}
      e.itens().put(i);
      try{e.raiz.optJSONObject("referencias").put(
        Logica.semAcento(Logica.tipoProduto((String)d[0],"")),
        Math.round((double)total/qtd));}catch(Exception ex){} }
    e.tocar(); return e; }
}

package com.mercadodasu.app;
import java.io.*; import java.text.Normalizer; import java.util.*; import java.util.regex.*;
/** Regras puras (sem Android): dinheiro em centavos, parser de voz pt-BR. */
public final class Logica {
  private Logica(){}
  /** Ordem dos caminhos de rede: ponte Pages primeiro (provada
      entregando /estado e /apk inteiros), direto workers.dev so
      reserva — direto truncou APK de 10 MB em ~4,8 MB e o botao
      Atualizar parecia morto (Su 18/12/2026). */
  /** Destino do botao Listas: so Semanal/Mensal/Receitas sao
      telas de lista. Compra livre ("livre") e contexto do
      Carrinho, nunca ultima lista — guardar "livre" fazia o
      toque em Listas cair numa tela sem as pilulas, com titulo
      errado (Su 18/12/2026: "clicar em Listas nao abre"). */
  public static String destinoListas(String ultimaLista){
    if("falta".equals(ultimaLista)||"lista".equals(ultimaLista)
        ||"receitas".equals(ultimaLista))return ultimaLista;
    return "falta"; }
  /** Mesmo item peguei com precos de gondola diferentes fica em
      linhas separadas, cada preco com sua quantidade (Su
      18/12/2026). Preco zero/ausente nao separa: sem inventar. */
  public static boolean precosPegueiDiferentes(long a,long b){
    return a>0&&b>0&&a!=b; }
  public static String[] ordemEndpoints(String endpoint,String direto){
    java.util.List<String> out=new java.util.ArrayList<>();
    if(endpoint!=null&&!endpoint.trim().isEmpty())out.add(endpoint.trim());
    if(direto!=null&&!direto.trim().isEmpty()
        &&!out.contains(direto.trim()))out.add(direto.trim());
    return out.toArray(new String[0]); }
  /** Dinheiro brasileiro: virgula decimal sempre (R$ 44,04),
      ponto so no milhar (R$ 1.234,56) — nunca ponto decimal. */
  public static String fmt(long cent){ long a=Math.abs(cent);
    String inteiro=String.valueOf(a/100); StringBuilder sb=new StringBuilder();
    for(int k=0;k<inteiro.length();k++){
      if(k>0&&(inteiro.length()-k)%3==0)sb.append('.');
      sb.append(inteiro.charAt(k)); }
    return (cent<0?"-":"")+"R$ "+sb+","+String.format("%02d",a%100); }
  /** Mascara de centavos ao digitar (Su: digitou 1500 e foi
      direto sem virgula): so digitos contam, ultimos dois sao
      centavos — 1500 -> "15,00", 150000 -> "1.500,00". */
  public static String mascaraCentavos(String texto){
    String d=soDigitos(texto==null?"":texto)
      .replaceFirst("^0+(?!$)","");
    if(d.isEmpty())return "";
    long cent; try{ cent=Long.parseLong(d); }
    catch(Exception e){ return ""; }
    return fmt(cent).replace("R$ ",""); }
  /** Dinheiro digitado em centavos, sem double: o teclado decimal da
      Su nao tem virgula, entao ponto E virgula valem como decimal
      ("1.60" = "1,60" = 160). Milhar continua: "1.234,56" e
      "1,234.56" = 123456; "1.234" = 123400. */
  public static long parsePrecoDigitado(String s){
    if(s==null)return 0;
    s=s.trim().replace("R$","").replace(" ","").replace("\u00A0","");
    if(s.isEmpty())return 0;
    boolean negativo=s.startsWith("-");
    if(negativo||s.startsWith("+"))s=s.substring(1);
    if(s.isEmpty()||!s.matches("[0-9.,]+"))return 0;
    int virgula=s.lastIndexOf(','),ponto=s.lastIndexOf('.');
    String inteiro,decimal="";
    if(virgula>=0&&ponto>=0){
      int corte=Math.max(virgula,ponto);
      inteiro=s.substring(0,corte).replace(".","").replace(",","");
      decimal=s.substring(corte+1);
    }else if(virgula>=0||ponto>=0){
      int corte=Math.max(virgula,ponto);
      String antes=s.substring(0,corte),depois=s.substring(corte+1);
      boolean milhar=depois.length()==3&&antes.length()>=1
        &&antes.length()<=3&&!antes.equals("0")
        &&(s.indexOf(s.charAt(corte))==corte||depois.matches("[0-9]{3}"));
      // repetido com grupos de 3 = milhar; um so com 1-2 casas = decimal
      if(s.indexOf(s.charAt(corte))<corte){
        String[] grupos=s.split(virgula>=0?",":"\\.");
        milhar=true;
        for(int i=1;i<grupos.length;i++)
          if(grupos[i].length()!=3)milhar=false;
        if(milhar){ inteiro=s.replace(".","").replace(",",""); }
        else { inteiro=antes.replace(".","").replace(",",""); decimal=depois; }
      }else if(milhar&&depois.length()==3){
        inteiro=antes+depois;
      }else{
        inteiro=antes; decimal=depois;
      }
    }else inteiro=s;
    if(inteiro.isEmpty())inteiro="0";
    if(!inteiro.matches("[0-9]+")||!decimal.matches("[0-9]*"))return 0;
    try{
      long centavos=Math.multiplyExact(Long.parseLong(inteiro),100L);
      if(!decimal.isEmpty()){
        String d=(decimal+"00").substring(0,2);
        centavos+=Long.parseLong(d);
        if(decimal.length()>2&&decimal.charAt(2)>='5')centavos++;
      }
      return negativo?-centavos:centavos;
    }catch(Exception e){ return 0; } }
  /** Adicionar escrevendo junto, ideia do concorrente vista por
      dentro: "2 leite 4,50" = qtd 2, nome leite, preco 450.
      Seguro: preco so com centavos (4,50/4.50/R$ 4,50) no fim,
      tamanho sem centavos ("molho 300g", "leite 1l") nao vira preco.
      Devolve {nome, qtd, precoCentavos}. */
  public static String[] interpretarAdicaoRapida(String texto){
    String t=texto==null?"":texto.trim().replaceAll("\\s+"," ");
    if(t.isEmpty())return new String[]{"","1","0"};
    java.util.regex.Matcher m=java.util.regex.Pattern.compile(
      "^(?:(\\d{1,3})\\s+)?(.+?)(?:\\s+(?:por\\s+)?(?:R\\$\\s*)?(\\d{1,4}[,.]\\d{2}))?$",
      java.util.regex.Pattern.CASE_INSENSITIVE).matcher(t);
    if(!m.matches())return new String[]{t,"1","0"};
    String nome=m.group(2).trim();
    if(!nome.matches(".*[A-Za-zÀ-ÿ].*"))return new String[]{t,"1","0"};
    int qtd=1;
    if(m.group(1)!=null)qtd=Math.max(1,Integer.parseInt(m.group(1)));
    long preco=m.group(3)==null?0:parsePrecoDigitado(m.group(3));
    return new String[]{nome,String.valueOf(qtd),String.valueOf(preco)}; }
  /** Ingrediente de receita online -> {nome p/ estoque, qtd, unidade,
      rotulo original}. "1 lata de leite condensado" -> Leite
      condensado, 1, lata. Sem quantidade clara: 1 un, sem inventar. */
  public static String[] ingredienteReceita(String texto){
    String t=texto==null?"":texto.trim().replaceAll("\\s+"," ");
    if(t.isEmpty())return new String[]{"","1","un",""};
    java.util.regex.Matcher m=java.util.regex.Pattern.compile(
      "^(\\d+(?:[.,]\\d+)?(?:\\s*/\\s*\\d+)?)\\s*"
      +"(litros?|latas?|caixas?|pacotes?|x[ií]caras?|copos?|vidros?|potes?|garrafas?|sacos?|envelopes?|colheres?(?:\\s+de\\s+(?:sopa|ch[aá]))?|unidades?|dentes?|fatias?|kg|ml|g|l)?(?=\\s|\\(|$)\\s*(?:\\([^)]*\\)\\s*)?(?:de\\s+)?(.+)$",
      java.util.regex.Pattern.CASE_INSENSITIVE).matcher(t);
    if(!m.matches())return new String[]{nomePadrao(t),"1","un",t};
    double q=1; try{ String qs=m.group(1).replace(",",".");
      if(qs.contains("/")){ String[] f=qs.split("/");
        q=Double.parseDouble(f[0].trim())/Double.parseDouble(f[1].trim()); }
      else q=Double.parseDouble(qs); }catch(Exception e){}
    String un=m.group(2)==null?"un":semAcento(m.group(2).toLowerCase());
    if(un.startsWith("xicara"))un="xícara";
    else if(un.startsWith("colher"))un="colher";
    else if(un.startsWith("litro"))un="l";
    else if(un.endsWith("s")&&un.length()>2)un=un.substring(0,un.length()-1);
    String nome=m.group(3).trim()
      .replaceAll("(?i)\\s*,?\\s+ou\\s+.*$","")
      .replaceAll("(?i)\\s*\\([^)]*\\)\\s*$","").trim();
    int qtd=(int)Math.max(1,Math.round(q));
    return new String[]{nomePadrao(nome),String.valueOf(qtd),un,t}; }
  /** Receita de foto/print (OCR no aparelho): separa titulo,
      ingredientes e modo de preparo do texto lido. Ela confere e
      edita antes de salvar — OCR sugere, nunca inventa o que nao
      leu. Retorna {nome, ingredientes um por linha, preparo}. */
  public static String[] receitaDeTextoOcr(String texto){
    String nome=""; java.util.List<String> ings=new java.util.ArrayList<>();
    StringBuilder preparo=new StringBuilder(); int secao=0;
    if(texto!=null)for(String bruta:texto.split("\\r?\\n")){
      String linha=bruta.trim().replaceAll("\\s+"," ")
        .replaceAll("^[•·\\-–—*]+\\s*","");
      if(linha.isEmpty())continue;
      String sem=semAcento(linha).toLowerCase(java.util.Locale.ROOT)
        .replaceAll("[:.]$","");
      if(sem.equals("ingredientes")||sem.startsWith("ingredientes ")){
        secao=1; continue; }
      if(sem.equals("modo de preparo")||sem.equals("preparo")
          ||sem.equals("como fazer")
          ||sem.startsWith("modo de preparo ")){
        secao=2; continue; }
      if(secao==1){ ings.add(linha); continue; }
      if(secao==2){ if(preparo.length()>0)preparo.append("\n");
        preparo.append(linha); continue; }
      if(nome.isEmpty()&&linha.length()>=3
          &&!linha.matches("^\\d.*")){ nome=linha; continue; }
      // sem cabecalho: linha com quantidade/unidade e ingrediente;
      // frase longa e preparo
      if(linha.matches("^\\d.*")||linha.length()<=45)ings.add(linha);
      else { if(preparo.length()>0)preparo.append("\n");
        preparo.append(linha); } }
    return new String[]{nomePadrao(nome),
      String.join("\n",ings),preparo.toString()}; }
  /** Busca receita igual Google (Su 17/12/2026): "bolo de fuba
      Panelinha" -> {prato, dominio, nome do site}. Sem site
      conhecido, dominio vazio e prato inteiro. */
  public static String[] siteReceita(String busca){
    String t=busca==null?"":busca.trim().replaceAll("\\s+"," ");
    String[][] sites={
      {"panelinha","panelinha.com.br","Panelinha"},
      {"tudo gostoso","tudogostoso.com.br","TudoGostoso"},
      {"tudogostoso","tudogostoso.com.br","TudoGostoso"},
      {"mais gostoso","maisgostoso.com.br","Mais Gostoso"},
      {"maisgostoso","maisgostoso.com.br","Mais Gostoso"},
      {"receiteria","receiteria.com.br","Receiteria"},
      {"cybercook","cybercook.com.br","CyberCook"},
      {"guia da cozinha","guiadacozinha.com.br","Guia da Cozinha"},
      {"receitas nestle","receitasnestle.com.br","Receitas Nestlé"},
      {"nestle","receitasnestle.com.br","Receitas Nestlé"},
      {"gshow","receitas.globo.com","Receitas Globo"},
      {"receitas globo","receitas.globo.com","Receitas Globo"}};
    String sem=semAcento(t);
    for(String[] site:sites){
      int pos=sem.lastIndexOf(site[0]);
      if(pos>0&&(pos+site[0].length()==sem.length()
          ||sem.charAt(pos+site[0].length())==' ')){
        String prato=t.substring(0,pos).trim()
          .replaceAll("(?i)\\s+(do|da|de|no|na)$","").trim();
        if(!prato.isEmpty())return new String[]{prato,site[1],site[2]}; }
      if(pos==0&&sem.length()>site[0].length()){
        String prato=t.substring(site[0].length()).trim();
        if(!prato.isEmpty())return new String[]{prato,site[1],site[2]}; } }
    return new String[]{t,"",""}; }
  /** Site pedido e exigencia: link so vale se o host for o dominio
      pedido ou subdominio dele (Panelinha nao vira TudoGostoso). */
  public static boolean linkDoDominio(String url,String dominio){
    if(dominio==null||dominio.isEmpty())return true;
    try{ String host=new java.net.URI(url==null?"":url).getHost();
      if(host==null)return false;
      host=host.toLowerCase(java.util.Locale.ROOT);
      String d=dominio.toLowerCase(java.util.Locale.ROOT);
      return host.equals(d)||host.endsWith("."+d);
    }catch(Exception e){ return false; } }
  public static long subtotal(int qtd,long precoUnit,Long total,boolean porPeso,int pesoGramas,long precoKg){
    if(porPeso){
      // item da nota: precoCentavos E o preco/kg e totalCentavos e o
      // cheio da linha (cenoura 0,390kg: cheio 2,53). Sem precoKg
      // separado, o subtotal zerava e o valor sumia da tela (Su).
      if(total!=null&&total>0) return total;
      long kg=precoKg>0?precoKg:precoUnit;
      return Math.round(kg*(pesoGramas/1000.0)); }
    if(total!=null) return total; return qtd*precoUnit; }
  /** Codigo de barras do produto (EAN-8/UPC/EAN-13) com digito
      verificador: so aceita codigo de verdade, nunca inventa produto. */
  public static String soDigitos(String s){
    return s==null?"":P_NAO_DIGITO.matcher(s).replaceAll(""); }
  public static boolean eanValido(String codigo){
    String c=soDigitos(codigo);
    if(c.length()!=8&&c.length()!=12&&c.length()!=13)return false;
    int soma=0;
    for(int i=0;i<c.length()-1;i++)
      soma+=(c.charAt(i)-'0')*((c.length()-i)%2==0?3:1);
    return (10-(soma%10))%10==c.charAt(c.length()-1)-'0'; }
  public static long faltamLimite(long limite,long carrinho){ return limite-carrinho; }

  // ---- letra do app: MEDIA e o padrao de abertura (Su 17/12/2026) ----
  public static final float LETRA_MENOR=0.92f;
  public static final float LETRA_MEDIA=1.08f;
  public static final float LETRA_MAIOR=1.24f;
  /** Sem escolha consciente, abre na media. Valor antigo gravado
      (0,88/1,00/1,18 do ciclo anterior) migra pro nivel mais perto,
      sem apagar uma escolha dela. */
  public static float escalaLetraPadrao(Float gravada,boolean escolhida){
    if(!escolhida||gravada==null)return LETRA_MEDIA;
    float g=gravada;
    if(g<=0.96f)return LETRA_MENOR;
    if(g>=1.16f)return LETRA_MAIOR;
    return LETRA_MEDIA; }
  public static float proximaEscalaLetra(float atual){
    if(atual<1.0f)return LETRA_MEDIA;
    if(atual<1.16f)return LETRA_MAIOR;
    return LETRA_MENOR; }
  public static String rotuloLetra(float escala){
    if(escala<1.0f)return "Menor";
    if(escala>=1.16f)return "Maior";
    return "Média"; }
  /** Menu Opcoes da lista enxuto (previa aprovada pela Su em
      18/12/2026, "pode fazer todas as telas"): 4 linhas, uma casa
      por acao. QR mora no Historico, Etiqueta/Maos livres no
      Carrinho e Limite no painel do Carrinho — nada duplicado. */
  public static String[] acoesMenuLista(){
    return new String[]{"Compartilhar lista","Copiar lista em texto",
      "Catálogo de itens","Local do mercado"}; }
  /** Compartilhar com a familia (uso eventual, ex. evento): texto
      pronto pra WhatsApp/compartilhamento do Android. Nao promete
      tempo real. Divisao so entra com total e pessoas validos;
      centavos por pessoa arredondados pra cima no ultimo? Nao:
      valor igual arredondado, honesto e simples. */
  public static long divisaoPorPessoa(long totalCentavos,int pessoas){
    if(totalCentavos<=0||pessoas<=0)return 0;
    return Math.round((double)totalCentavos/pessoas); }
  public static String textoCompartilharFamilia(String titulo,
      java.util.List<String> linhas,long totalCentavos,int pessoas){
    StringBuilder b=new StringBuilder();
    b.append("🛒 ").append(titulo==null||titulo.trim().isEmpty()
      ?"Lista de compras":titulo.trim()).append("\n");
    if(linhas!=null)for(String l:linhas)
      if(l!=null&&!l.trim().isEmpty())b.append("• ").append(l.trim()).append("\n");
    if(totalCentavos>0){
      b.append("\nTotal: ").append(fmt(totalCentavos));
      if(pessoas>1)b.append("\nDividido por ").append(pessoas)
        .append(" pessoas: ").append(fmt(divisaoPorPessoa(totalCentavos,pessoas)))
        .append(" pra cada um"); }
    b.append("\n\n— Anota Aí");
    return b.toString(); }

  // ---- ideias do Mapew no desenho da Su (17/12/2026): carrinho
  // gigante, lista completa, esperado x diferenca, estimativa.
  // Sem copiar marca/visual escuro/desconto errado deles. ----
  public static boolean listaCompleta(int pegos,int total){
    return total>0&&pegos>=total; }
  public static String textoListaCompleta(int pegos,int total){
    return "✅ Lista completa — "+pegos+" de "+total
      +" no carrinho, nada esquecido"; }
  public static long diferencaCupom(long esperadoCentavos,
      long totalNotaCentavos){ return totalNotaCentavos-esperadoCentavos; }
  public static String textoDiferencaCupom(long esperadoCentavos,
      long totalNotaCentavos){
    long d=diferencaCupom(esperadoCentavos,totalNotaCentavos);
    if(d==0)return "bateu certinho";
    return (d>0?"+":"−")+fmt(Math.abs(d)); }
  /** Cupom conferido: bateu quando nenhum item pagou mais que a
      gondola ditada (desconto a favor nao e divergencia). */
  public static boolean cupomBateu(long esperadoCentavos,long pagouAMais){
    return esperadoCentavos>0&&pagouAMais<=0; }
  public static String textoEstimativa(long estimativaCentavos,int itens,
      int semPreco){ return textoEstimativa(estimativaCentavos,itens,
      semPreco,0); }
  /** Estimativa sempre com virgula (fmt brasileiro) e contador
      incluindo os ocultos na categoria recolhida, rotulados —
      resumo, estimativa e Cheguei contam o mesmo total
      (video Su v2.39: 10 vira 7 com categoria oculta). */
  public static String textoEstimativa(long estimativaCentavos,int itens,
      int semPreco,int ocultos){
    String t="ESTIMATIVA  ~"+fmt(estimativaCentavos)+"  ·  "
      +itens+(itens==1?" item":" itens");
    if(ocultos>0)t+="  ·  "+ocultos
      +(ocultos==1?" oculto na categoria":" ocultos nas categorias");
    if(semPreco>0)t+="  ·  "+semPreco+" sem preço ainda";
    return t; }
  public static String textoFaltamLimite(long limite,long carrinho){
    long faltam=faltamLimite(limite,carrinho);
    return faltam>=0?"Faltam "+fmt(faltam)+" pro limite de "+fmt(limite)
      :"⚠ Passou "+fmt(-faltam)+" do limite de "+fmt(limite); }

  // ---- permissões: nunca assediar na abertura (reclamação da Su, v1.4) ----
  /** Caixinha de permissão na abertura do app: NUNCA, em nenhuma tela.
      A escolha do aviso dia 30 mora na tela Estoque do armário. */
  public static boolean mostrarPermissaoNaAbertura(String escolhaGravada,
      boolean temPermissao,int sdk){ return false; }
  /** Estado do aviso dia 30 p/ a tela do estoque:
      "ligado" | "desligado" (ela escolheu não) | "ligar" (falta permissão/escolha). */
  public static String estadoAvisoDia30(String escolhaGravada,
      boolean temPermissao,int sdk){
    if("nao".equals(escolhaGravada)) return "desligado";
    if(sdk<33||temPermissao) return "ligado";
    return "ligar"; }
  /** Ao tocar Falar/Mãos livres sem microfone:
      "escutar" | "pedir" (Android ainda mostra o pedido) |
      "configuracoes" (negado de vez: só libera nas configurações do app). */
  public static String acaoMicrofone(boolean temPermissao,boolean jaPediu,
      boolean androidMostraPedido){
    if(temPermissao) return "escutar";
    if(jaPediu&&!androidMostraPedido) return "configuracoes";
    return "pedir"; }
  // ---- push-to-talk: segurar = ouvir, soltar = anotar (pedido da Su) ----
  /** Abaixo disso foi toque rapido, nao fala: mostra a dica, nao processa. */
  public static final long TOQUE_CURTO_MS=500;
  /** Ao APERTAR e segurar o botao de voz:
      "ouvir" (comeca na hora) | "pedir" (pede o microfone neste gesto) |
      "configuracoes" (negado de vez). Maos livres nao muda o gesto:
      segurar manda, e o maos livres retoma depois de soltar. */
  public static String acaoAoApertar(boolean temPermissao,boolean jaPediu,
      boolean androidMostraPedido){
    String a=acaoMicrofone(temPermissao,jaPediu,androidMostraPedido);
    return "escutar".equals(a)?"ouvir":a; }
  /** Ao SOLTAR: "processar" o que ela falou | "dica" (soltou rapido demais
      e nada foi ouvido: ensina o gesto, sem travar nem escutar infinito). */
  /** Toque no botao segurar-e-falar (codigos MotionEvent: 0=DOWN,1=UP,
      2=MOVE,3=CANCEL): so UP de verdade solta. CANCEL espurio (rolagem,
      redesenho, pai interceptando) e MOVE nunca soltam enquanto ela segura. */
  public static String acaoToqueMic(int acao){
    if(acao==0)return "apertar"; if(acao==1)return "soltar"; return "segurar"; }
  /** Botao fixo "+ Adicionar" digitando (Su: "e onde vou incluir item,
      caso eu queira digitar??"): visivel e obvio em cada tela de
      inclusao, fora da rolagem — nunca escondido no fim da lista.
      Historico/QR nao tem inclusao digitada: rotulo vazio esconde. */
  public static String rotuloAdicionar(String tela){
    if("falta".equals(tela))return "+ Adicionar falta";
    if("lista".equals(tela))return "+ Adicionar item";
    if("estoque".equals(tela))return "+ Adicionar item do armário";
    if("receitas".equals(tela))return "+ Nova receita";
    return ""; }
  /** Seletor de ordenacao (Su: "sabe o que faltou?? SELETOR kkkk"):
      opcoes {chave, rotulo} por tela, rotulo simples e legivel tambem
      pra mae dela. Estoque tem o conjunto completo; lista/falta
      corredor ou nome; historico data/valor/local. */
  public static String[][] opcoesOrdenacao(String tela){
    if("estoque".equals(tela))return new String[][]{
      {"categoria","🛒 Corredor"},{"nome","🔤 Nome A–Z"},
      {"quantidade","🔢 Quantidade: mais primeiro"},
      {"preco","💰 Preço: maior primeiro"},
      {"abaixo","⚠️ Acabando primeiro (mínimo)"}};
    if("historico".equals(tela))return new String[][]{
      {"data","📅 Data: mais recente primeiro"},
      {"valor","💰 Valor: maior primeiro"},
      {"local","📍 Local A–Z"}};
    if("lista".equals(tela)||"falta".equals(tela))return new String[][]{
      {"categoria","🛒 Corredor"},{"nome","🔤 Nome A–Z"}};
    if("comparativo".equals(tela))return new String[][]{
      {"variacao","📈 Maior mudança primeiro"},{"nome","🔤 Nome A–Z"}};
    return new String[0][]; }
  /** Escolha gravada valida pra tela; invalida/ausente volta ao padrao
      (corredor nas listas, data no historico). */
  public static String ordenacaoValida(String tela,String gravada){
    String[][] ops=opcoesOrdenacao(tela);
    if(ops.length==0)return "";
    if(gravada!=null)for(String[] op:ops)if(op[0].equals(gravada))return gravada;
    return ops[0][0]; }
  public static String rotuloOrdenacao(String tela,String chave){
    for(String[] op:opcoesOrdenacao(tela))if(op[0].equals(chave))return op[1];
    return ""; }
  /** Rotulo curto pra pilula do seletor a direita do titulo. */
  public static String rotuloOrdenacaoCurto(String chave){
    if("categoria".equals(chave))return "Corredor";
    if("nome".equals(chave))return "Nome";
    if("quantidade".equals(chave))return "Qtd";
    if("preco".equals(chave))return "Preço";
    if("abaixo".equals(chave))return "Mínimo";
    if("data".equals(chave))return "Data";
    if("valor".equals(chave))return "Valor";
    if("local".equals(chave))return "Local";
    if("variacao".equals(chave))return "Ordenar";
    return ""; }
  /** O seletor tambem diminui/aumenta o CARD (Su: "o seletor e pra
      diminuir o card tbem"): compacto = card baixinho, mais itens na
      tela; grande = letra maior, pensando na mae dela. Escolha unica
      gravada, vale pra todas as listas. */
  public static String[][] opcoesTamanhoCard(){
    return new String[][]{
      {"compacto","▦ Compacto: mais itens na tela"},
      {"normal","▦ Normal"},
      {"grande","▦ Grande: letra maior"}}; }
  public static String tamanhoCardValido(String gravado){
    if(gravado!=null)for(String[] op:opcoesTamanhoCard())
      if(op[0].equals(gravado))return gravado;
    return "normal"; }
  public static String rotuloTamanhoCard(String chave){
    for(String[] op:opcoesTamanhoCard())if(op[0].equals(chave))
      return op[1].replace("▦ ","").split(":")[0];
    return "Normal"; }
  /** Fator da letra dentro do card. */
  public static float escalaFonteCard(String chave){
    if("compacto".equals(chave))return 0.86f;
    if("grande".equals(chave))return 1.2f;
    return 1f; }
  /** Fator do respiro do card (padding/margem): compacto aperta mais
      que a letra, pra caber item de verdade na tela. */
  public static float escalaRespiroCard(String chave){
    if("compacto".equals(chave))return 0.6f;
    if("grande".equals(chave))return 1.3f;
    return 1f; }
  /** Unidade escolhida no formulario de adicionar (Su: "to sentindo
      falta de escolher a unidade/peso/quantidade e etc"): quantidade
      + unidade gravadas e mostradas na linha ("2 pacotes", "500 g"). */
  public static final String[] UNIDADES={"un","pacote","kg","g","litro",
    "ml","caixa","dúzia","lata","garrafa","saco","pote"};
  public static String unidadeValida(String u){
    if(u==null)return "un";
    String x=semAcento(u.trim().toLowerCase(java.util.Locale.ROOT));
    if(x.isEmpty()||x.equals("un")||x.equals("unidade")
        ||x.equals("unidades"))return "un";
    for(String op:UNIDADES)if(semAcento(op).equals(x)
        ||(semAcento(op)+"s").equals(x))return op;
    return "un"; }
  /** "2 pacotes", "500 g", "1 dúzia"; unidade simples mostra so o numero. */
  public static String rotuloQuantidade(int qtd,String unidade){
    String u=unidadeValida(unidade);
    if("un".equals(u))return ""+qtd;
    if("kg".equals(u)||"g".equals(u)||"ml".equals(u))return qtd+" "+u;
    return qtd+" "+u+(qtd==1?"":"s"); }
  /** Segurou falando = "processar"; toque rapido = "travar" (igual audio
      do chat: toca, trava, fala com calma, toca em Enviar; Cancelar descarta). */
  public static String acaoAoSoltar(long duracaoMs,boolean ouviuAlgo){
    if(duracaoMs<TOQUE_CURTO_MS&&!ouviuAlgo) return "travar";
    return "processar"; }
  public static String tempoGravacao(long ms){ long seg=Math.max(0,ms/1000);
    return (seg/60)+":"+String.format("%02d",seg%60); }
  /** Erro do reconhecedor durante o push-to-talk (codigos do Android:
      1/2 rede, 6 silencio, 7 nao casou, 8 ocupado, 9 permissao):
      segurando + silencio/ocupado = "continuar" (rearma, ela ainda fala);
      soltou + tem parcial = "processar_parcial" (aproveita o que ouviu);
      permissao = "permissao"; rede = "sem_internet"; resto = "nao_entendi". */
  public static String acaoErroPushToTalk(int erro,boolean segurando,
      boolean temParcial){
    if(erro==9) return "permissao";
    if(segurando&&(erro==6||erro==7||erro==8)) return "continuar";
    if(temParcial) return "processar_parcial";
    if(erro==1||erro==2) return "sem_internet";
    return "nao_entendi"; }
  /** Rearme do reconhecedor sem barulho em sequencia (Su 17/12/2026:
      "ele fica fazendo um barulho"). Silencio/erro nao pode virar loop
      infinito apitando: push-to-talk tolera algumas pausas enquanto ela
      segura/trava; maos livres tolera menos e desliga sozinho. Fala de
      verdade zera a contagem no app. */
  public static boolean deveRearmarVoz(boolean maosLivres,
      int falhasSeguidas){
    int limite=maosLivres?4:6;
    return falhasSeguidas>0&&falhasSeguidas<limite; }
  /** Espera crescente entre tentativas: nada de rearmar a cada 200ms
      fazendo barulho; quanto mais silencio/erro, mais devagar. */
  public static long atrasoRearmeVoz(boolean maosLivres,
      int falhasSeguidas){
    if(falhasSeguidas<=1)return maosLivres?900:450;
    if(falhasSeguidas==2)return maosLivres?1800:800;
    if(falhasSeguidas==3)return maosLivres?3200:1400;
    return maosLivres?5000:2200; }
  /** Junta os trechos ouvidos enquanto ela segura (o Android corta em
      pausas): um comando so, sem repetir trecho igual ao anterior. */
  public static String juntarTrechos(String acumulado,String trecho){
    String a=acumulado==null?"":acumulado.trim();
    String t=trecho==null?"":trecho.trim();
    if(t.isEmpty()) return a;
    if(a.isEmpty()) return t;
    if(semAcento(a).endsWith(semAcento(t))) return a;
    return a+" "+t; }
  /** Mesmo raciocínio p/ notificação, ao tocar "Ligar aviso dia 30" no estoque. */
  public static String acaoNotificacao(boolean temPermissao,boolean jaPediu,
      boolean androidMostraPedido,int sdk){
    if(sdk<33||temPermissao) return "ligado";
    if(jaPediu&&!androidMostraPedido) return "configuracoes";
    return "pedir"; }

  public static final class Comando{
    public String tipo="ADICIONAR"; public String nome=""; public String marca=""; public int qtd=1; public String unidade="";
    public long precoUnit=0; public Long total=null; public boolean porPeso=false;
    public int pesoGramas=0; public long precoKg=0; public boolean infiltrado=false;
    public int meta=-1; // estoque: "tenho 3 creme de leite, meta 6"
    public String destino=""; public boolean compraExplicita=false; public boolean qtdInformada=false; public String sabor=""; public String fragrancia="";
    public boolean acabouExplicito=false; // "acabou/estamos sem" zera estoque; "falta" so anota
    public long subtotal(){ return Logica.subtotal(qtd,precoUnit,total,porPeso,pesoGramas,precoKg); }
    public String resumo(){ if("FALTANTE".equals(tipo)) return nome+" → próxima lista";
      if("FALTA_CASA".equals(tipo)) return nome+" → falta em casa 🏠";
      if("LIMITE".equals(tipo)) return "Limite agora é "+fmt(total==null?0:total);
      if("MERCADO".equals(tipo)) return "Local da compra: "+nome;
      if("ESTOQUE".equals(tipo)) return "No armário: "+qtd+"× "+nomeComMarca(nome,marca)+" \uD83D\uDDC4";
      if("BAIXA_ESTOQUE".equals(tipo)) return "Baixa no armário: −"+qtd+"× "+nomeComMarca(nome,marca)+" \uD83D\uDDC4";
      if("META".equals(tipo)) return "Meta de "+nome+": "+qtd;
      if("MINIMO".equals(tipo)) return "Mínimo de "+nome+": "+qtd;
      if("RECEITA".equals(tipo)) return "Receita: "+nome+" \uD83C\uDF73";
      if("MODO_COMPRAS".equals(tipo)) return "Modo compras ligado \uD83D\uDED2";
      if("FIM_COMPRAS".equals(tipo)) return "Compras terminadas \u2713";
      if("MARCA".equals(tipo)) return "Marca: "+marca;
      String variante=!fragrancia.isEmpty()?fragrancia:sabor;
      String rotulo=nomeComMarca(nome,marca)
        +(variante.isEmpty()||semAcento(nome).contains(semAcento(variante))
          ?"":" · "+variante);
      if(porPeso) return rotulo+" "+pesoGramas+" g × "+fmt(precoKg)+"/kg = "+fmt(subtotal());
      if(total!=null) return qtd+"× "+rotulo+" = "+fmt(total)+" (total)";
      if(precoUnit>0) return qtd+"× "+rotulo+" — "+fmt(precoUnit)+" cada = "+fmt(subtotal());
      return qtd+"× "+rotulo; }
  }
  // ---- desempenho ao toque (Su 15/12/2026: "demorando pra responder
  // ao toque"): Normalizer+regex por chamada era o maior custo de cada
  // redesenho (milhares de semAcento/nomePadrao por tela). Cache com
  // teto: nome repetido sai do mapa, sem mudar nenhum resultado.
  static final Pattern MARCAS_ACENTO=Pattern.compile("\\p{M}");
  static final Pattern ESPACOS=Pattern.compile("\\s+");
  static final java.util.concurrent.ConcurrentHashMap<String,String>
    CACHE_SEM_ACENTO=new java.util.concurrent.ConcurrentHashMap<>(),
    CACHE_NOME=new java.util.concurrent.ConcurrentHashMap<>(),
    CACHE_MARCA=new java.util.concurrent.ConcurrentHashMap<>();
  static final java.util.concurrent.ConcurrentHashMap<String,String[]>
    CACHE_ITEM_NOTA=new java.util.concurrent.ConcurrentHashMap<>(),
    CACHE_TAMANHO=new java.util.concurrent.ConcurrentHashMap<>();
  // TRAVAMENTO v2.4 (Su 17/12/2026 "app travando, nem consegui ver"):
  // tipoProduto/tamanho/emoji eram recalculados milhares de vezes na
  // abertura/redesenho, com regex compilada a cada chamada. Cache por
  // entrada (mesmo resultado, teto no doCache) + Pattern precompilado.
  static final java.util.concurrent.ConcurrentHashMap<String,String>
    CACHE_TIPO=new java.util.concurrent.ConcurrentHashMap<>(),
    CACHE_CHAVE_TIPO=new java.util.concurrent.ConcurrentHashMap<>(),
    CACHE_EMOJI=new java.util.concurrent.ConcurrentHashMap<>(),
    CACHE_CATEGORIA=new java.util.concurrent.ConcurrentHashMap<>();
  static final Pattern P_NAO_DIGITO=Pattern.compile("\\D"),
    P_TOKEN_TAM=Pattern.compile("\\d+(?:[.,]\\d+)?(?:kg|g|gr|mg|ml|l|lt|un|und|m|cm|mm|r)?"),
    P_TOKEN_C=Pattern.compile("c/\\d+"),
    P_TOKEN_LV=Pattern.compile("lv\\d+pg\\d+"),
    P_TOKENS_LIMPAR=Pattern.compile("[^a-z0-9/ ]"),
    P_TAM_CHAVE=Pattern.compile("(volume|massa|emb|un|rolo|m):\\d+"),
    P_TAM_LIMPAR=Pattern.compile("[^a-z0-9/., ]"),
    P_TAM_UNIDADE=Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*(kg|ml|litros?|lt|l|gr|g)\\b"),
    P_TAM_CBARRA=Pattern.compile("\\bc/(\\d+)\\b"),
    P_TAM_LV=Pattern.compile("\\blv(\\d+)pg\\d+\\b"),
    P_TAM_ROLO=Pattern.compile("\\b(\\d+)\\s*r\\b"),
    P_TAM_METRO=Pattern.compile("\\b(\\d+(?:[.,]\\d+)?)\\s*m\\b"),
    P_TAM_UN=Pattern.compile("\\b(\\d+)\\s*(?:un|unidades?)\\b"),
    P_TAM_CNUM=Pattern.compile("\\bc(\\d{2,})\\b"),
    P_NUM_SOLTO=Pattern.compile("\\d{2,4}"),
    P_CAT_LIMPEZA=Pattern.compile(".*\\b(detergente|sabao|amaciante|papel|sabonete|pasta de dente|desinfetante|alvejante|esponja|shampoo|condicionador|bloco sanitario)\\b.*"),
    P_CAT_FRIOS=Pattern.compile(".*\\b(queijo|mussarela|presunto|manteiga|margarina|requeijao|iogurte|creme de leite|leite condensado|leite|ovo|ovos|frango|carne|peixe|linguica|salsicha|bacon)\\b.*"),
    P_CAT_MERCEARIA=Pattern.compile(".*\\b(arroz|feijao|macarrao|cafe|acucar|oleo|farinha|fuba|molho|suco|tang|atum|maionese|sazon|tempero|sal|vinagre|bolacha|biscoito|pao|batata palha|pipoca)\\b.*"),
    P_CAT_HORTI=Pattern.compile(".*\\b(banana|maca|laranja|limao|tomate|cebola|alho|cheiro verde|batata|cenoura|alface|couve|fruta|verdura|mamao|abacaxi|melancia)\\b.*");
  static <V> V doCache(java.util.concurrent.ConcurrentHashMap<String,V> cache,
      String chave,java.util.function.Supplier<V> calcula){
    V v=cache.get(chave); if(v!=null)return v;
    v=calcula.get();
    if(cache.size()>4000)cache.clear(); // teto: nunca cresce sem fim
    cache.put(chave,v); return v; }
  static String semAcento(String s){ return doCache(CACHE_SEM_ACENTO,s,
    ()->MARCAS_ACENTO.matcher(Normalizer.normalize(
      s.toLowerCase(Locale.ROOT),Normalizer.Form.NFD)).replaceAll("")); }
  static final Map<String,Integer> NUM=new HashMap<>();
  static{ String[] w={"zero","um","dois","tres","quatro","cinco","seis","sete","oito","nove","dez","onze","doze","treze","quatorze","catorze","quinze","dezesseis","dezessete","dezoito","dezenove","vinte","trinta","quarenta","cinquenta","sessenta","setenta","oitenta","noventa","cem"};
    int[] v={0,1,2,3,4,5,6,7,8,9,10,11,12,13,14,14,15,16,17,18,19,20,30,40,50,60,70,80,90,100};
    for(int i=0;i<w.length;i++)NUM.put(w[i],v[i]); NUM.put("uma",1); NUM.put("duas",2); }
  /** Lê número por extenso no início dos tokens; retorna {valor, tokensConsumidos} ou null. */
  static int[] numeroExtenso(String[] t,int i){ if(i>=t.length||!NUM.containsKey(t[i]))return null;
    int val=NUM.get(t[i]); int n=1;
    if(val>=20&&val<100&&i+2<t.length&&t[i+1].equals("e")&&NUM.containsKey(t[i+2])&&NUM.get(t[i+2])<10){val+=NUM.get(t[i+2]);n=3;}
    return new int[]{val,n}; }

  static int numeroPalavra(String p){
    switch(p){ case "um": case "uma": return 1; case "dois": case "duas": return 2;
      case "tres": return 3; case "quatro": return 4; case "cinco": return 5;
      case "seis": return 6; case "sete": return 7; case "oito": return 8;
      case "nove": return 9; case "dez": return 10; case "onze": return 11;
      case "doze": return 12; default: return 1; } }
  static final Set<String> RESIDUO_VOZ=new HashSet<>(Arrays.asList(
    "a","o","as","os","um","uma","de","da","do","das","dos","e","r"));
  /** Residuo de reconhecimento no fim do nome ("Maionese as",
      "Maionese uma", "Maionese das" ouvidos de Heinz/quantidade)
      nao e produto novo: sai pra casar com a linha que ja existe. */
  static String limparResiduoVozNome(String nome){
    List<String> toks=new ArrayList<>(Arrays.asList(
      semAcento(nome==null?"":nome).trim().split("\\s+")));
    while(toks.size()>1&&RESIDUO_VOZ.contains(toks.get(toks.size()-1)))
      toks.remove(toks.size()-1);
    return String.join(" ",toks); }
  /** Sabor/fragrancia so de artigo/letra solta ("A r" do amaciante)
      e residuo, nao variante: nao pode separar a copia do tipo. */
  public static String saborValido(String sabor){
    String x=semAcento(sabor==null?"":sabor).trim();
    if(x.isEmpty())return "";
    for(String t:x.split("\\s+"))
      if(!RESIDUO_VOZ.contains(t)&&t.length()>1)return sabor.trim();
    return ""; }
  /** Nome falado -> nome + marca no comando ("cafe caboclo" -> Cafe/Caboclo). */
  static void aplicarMarca(Comando c,String nomeBruto){
    String[] em=extrairMarca(limparResiduoVozNome(nomeBruto));
    c.nome=nomePadrao(limparResiduoVozNome(em[0])); c.marca=em[1];
    String frag=fragranciaProduto(nomeBruto,c.marca);
    if(!frag.isEmpty()){ c.fragrancia=frag; c.sabor=frag; } }
  public static Comando interpretar(String fraseOriginal){
    Comando c=new Comando(); if(fraseOriginal==null) return c;
    String s=" "+semAcento(fraseOriginal).replaceAll("[.!?;]"," ").replaceAll("\\s+"," ").trim()+" ";
    s=s.replaceFirst("^\\s*(muse|muze|musi)[,\\s]+",""); s=s.trim();
    s=s.replaceFirst("^anota ai[:,\\s]+",""); s=s.replaceFirst("^(muse|muze|musi)[,\\s]+","");
    // fonetica de mercado: "olhos de soja" ouvido = oleo de soja (nunca olhos)
    s=s.replaceAll("\\bolhos? de (soja|girassol|milho|canola)\\b","oleo de $1")
       .replaceAll("\\bolhos? composto\\b","oleo composto");
    // fonetica contextual (Su 18/12/2026): no contexto maionese,
    // "heineken"/"raiz" ouvidos sao Heinz; fora dele nao mexe
    // (cerveja Heineken e raiz continuam legitimos)
    s=s.replaceAll("\\b(maionese|maione)\\s+(heineken|raiz)\\b",
      "maionese heinz");
    if(s.startsWith("infiltrado")){c.infiltrado=true;c.tipo="PEGUEI";s=s.replaceFirst("^infiltrado[:,\\s]*","");}
    Matcher mdestino=Pattern.compile("^(?:anota|anotar|coloca|colocar|adiciona|adicionar|poe|por|bota|botar)?\\s*(?:na|no|pra|para a|para o)?\\s*lista\\s+(semanal|mensal)\\b\\s*(?:que\\s+(?:eu\\s+)?preciso\\s+comprar\\s*)?(.+)$").matcher(s);
    if(!mdestino.matches()) mdestino=Pattern.compile("^(?:na|no)\\s+(semanal|mensal)\\b\\s*(?:que\\s+(?:eu\\s+)?preciso\\s+comprar\\s*)?(.+)$").matcher(s);
    if(mdestino.matches()){
      String destino="semanal".equals(mdestino.group(1))?"falta":"lista";
      String restoDestino=mdestino.group(2).trim();
      Comando item=interpretar(restoDestino);
      item.destino=destino;
      item.tipo="falta".equals(destino)?"FALTA_CASA":"ADICIONAR";
      item.compraExplicita=false;
      return item;
    }
    // resposta a "qual a marca?": "marca caboclo" / "e caboclo" nao; so explicito
    Matcher mmarca=Pattern.compile("^(?:a\\s+)?marca\\s+(?:e\\s+|eh\\s+)?(.+)$").matcher(s);
    if(mmarca.matches()){ c.tipo="MARCA"; c.marca=marcaPadrao(mmarca.group(1));
      c.nome="Marca"; return c; }
    // modo compras: "cheguei no mercado, vamos fazer compras" / "terminei as compras"
    if(s.matches(".*\\b(cheguei|chegamos|estou|to|tou)\\b.*\\b(?:ao|no|na)\\s+mercado\\b.*")
        ||s.matches(".*\\b(cheguei|chegamos|estou|to|tou)\\b.*\\bmercado\\b.*")
        ||s.contains("vamos fazer compras")||s.contains("modo compras")
        ||s.contains("comecar as compras")||s.contains("comecar a comprar")){
      c.tipo="MODO_COMPRAS"; c.nome="Modo compras"; return c; }
    if(s.matches("^(terminei|acabei|finalizei|encerrei)(\\s+(as\\s+compras|a\\s+compra|no\\s+mercado|por\\s+hoje))?$")
        ||s.matches(".*\\b(terminei|acabei|finalizei|encerrei)\\b.*\\b(compras|compra|mercado)\\b.*")
        ||s.contains("fim das compras")){
      c.tipo="FIM_COMPRAS"; c.nome="Fim das compras"; return c; }


    // estoque com meta na mesma frase: "tenho 3 creme de leite, meta 6"
    int metaVoz=-1;
    Matcher mmetaVoz=Pattern.compile("^(.*?)\\s*,?\\s*meta\\s+(?:de\\s+)?(\\d+|um|uma|dois|duas|tres|quatro|cinco|seis|sete|oito|nove|dez|onze|doze)\\s*$").matcher(s);
    if(mmetaVoz.matches()&&(mmetaVoz.group(1).startsWith("tenho")||mmetaVoz.group(1).startsWith("temos")
        ||mmetaVoz.group(1).startsWith("sobrou")||mmetaVoz.group(1).startsWith("sobraram"))){
      String mv=mmetaVoz.group(2);
      metaVoz=mv.matches("\\d+")?Integer.parseInt(mv):numeroPalavra(mv);
      s=mmetaVoz.group(1).trim(); }
    // estoque do armario: "tenho 3 creme de leite" / "meta do molho e 10"
    Matcher mmeta=Pattern.compile("^meta\\s+(?:do|da|de|dos|das)?\\s*(.+?)\\s+(?:e|eh|de)?\\s*(\\d+)\\s*$").matcher(s);
    if(s.startsWith("meta")&&mmeta.matches()){ c.tipo="META";
      aplicarMarca(c,mmeta.group(1)); c.qtd=Integer.parseInt(mmeta.group(2)); return c; }
    // minimo = alerta de acabando (Su 16/12/2026): "minimo do papel toalha e 1"
    Matcher mmin=Pattern.compile("^(?:estoque\\s+)?minimo\\s+(?:do|da|de|dos|das)?\\s*(.+?)\\s+(?:e|eh|de)?\\s*(\\d+)\\s*$").matcher(s);
    if(s.contains("minimo")&&mmin.matches()){ c.tipo="MINIMO";
      aplicarMarca(c,mmin.group(1)); c.qtd=Integer.parseInt(mmin.group(2)); return c; }
    // "tenho oito molho" -> numero por extenso vira digito
    Matcher mext=Pattern.compile("^(tenho|temos|sobrou|sobraram)\\s+(um|uma|dois|duas|tres|quatro|cinco|seis|sete|oito|nove|dez|onze|doze)\\s+(.+)$").matcher(s);
    if(mext.matches()){ c.tipo="ESTOQUE"; c.qtdInformada=true;
      c.qtd=numeroPalavra(mext.group(2)); c.meta=metaVoz;
      aplicarMarcaPrecoEstoque(c,mext.group(3)); return c; }
    Matcher mest=Pattern.compile("^(?:tenho|temos|sobrou|sobraram)\\s+(\\d+)\\s+(?:pacotes?|caixas?|unidades?|latas?|garrafas?|sacos?)?\\s*(?:de\\s+)?(.+)$").matcher(s);
    if(mest.matches()){ c.tipo="ESTOQUE"; c.qtdInformada=true;
      c.qtd=Integer.parseInt(mest.group(1)); c.meta=metaVoz;
      aplicarMarcaPrecoEstoque(c,mest.group(2)); return c; }
    Matcher mest2=Pattern.compile("^(?:tenho|temos)\\s+(?:um|uma)\\s+(.+)$").matcher(s);
    if(mest2.matches()){ c.tipo="ESTOQUE"; c.qtd=1; c.qtdInformada=true; c.meta=metaVoz;
      aplicarMarcaPrecoEstoque(c,mest2.group(1)); return c; }
    // baixa do estoque (fluxo da Su: "sempre que eu usar alguma coisa
    // do estoque eu vou te falar Muse usei tal coisa, voce vai la no
    // estoque e da baixa"): "usei 1 molho de tomate",
    // "usei o ultimo cafe", "usei dois pacotes de cafe caboclo"
    Matcher muso=Pattern.compile("^(?:usei|usamos|gastei|gastamos|abri|abrimos)\\s+(.+)$").matcher(s);
    if(muso.matches()){ c.tipo="BAIXA_ESTOQUE"; String resto=muso.group(1).trim();
      resto=resto.replaceFirst("^(?:o |a )?(?:ultimo|ultima)\\s+","");
      resto=resto.replaceFirst("^(?:o |a )","");
      Matcher mq=Pattern.compile("^(\\d+|um|uma|dois|duas|tres|quatro|cinco|seis|sete|oito|nove|dez)\\s+(?:pacotes?|caixas?|unidades?|latas?|garrafas?|sacos?|potes?)?\\s*(?:de\\s+)?(.+)$").matcher(resto);
      if(mq.matches()){ String q=mq.group(1);
        c.qtd=q.matches("\\d+")?Integer.parseInt(q):numeroPalavra(q);
        resto=mq.group(2); }
      aplicarMarca(c,resto); return c; }
    // receita por voz: "quero fazer bife a parmegiana"
    Matcher mr=Pattern.compile("^(?:quero fazer|vou fazer|receita de|receita do|receita da|fazer)\\s+(.+)$").matcher(s);
    if(mr.matches()){ c.tipo="RECEITA"; c.nome=capitalizar(mr.group(1).trim()); return c; }
    // local da compra por voz (nao anota item): "compra no Assai",
    // "local da compra: Atacadao", "estou no Assai", "mercado Assai"
    Matcher mm=Pattern.compile("^(?:local da compra|local|mercado|no mercado|fechei no|fechei na|compra no|compra na|comprando no|comprando na|estou no|estou na|to no|to na|tou no|tou na|fui no|fui na|vou no|vou na)\\s*(?:e\\s+|eh\\s+)?(?:o\\s+|a\\s+)?(.+)$").matcher(s);
    if(mm.matches()&&!mm.group(1).trim().isEmpty()){ c.tipo="MERCADO";
      c.nome=capitalizarLocal(mm.group(1)); return c; }
    // limite por voz: "meu limite agora e 400 reais" / "aumenta meu limite pra 350"
    Matcher ml=Pattern.compile(".*\\blimite\\b.*?(\\d+)(?:[,.](\\d{2}))?\\s*(?:reais|real)?\\s*$").matcher(s);
    if(s.contains("limite")&&ml.matches()){ c.tipo="LIMITE";
      c.total=Long.parseLong(ml.group(1))*100+(ml.group(2)==null?0:Long.parseLong(ml.group(2)));
      c.nome="Limite"; return c; }
    // falta em casa: "acabou o cafe" / "falta detergente em casa" / "ta faltando acucar"
    Matcher mfc=Pattern.compile("^(acabou|terminou|terminei|falta|faltando|ta faltando|esta faltando|estamos sem|to sem|ficamos sem)\\s+(?:o |a |os |as )?(.+?)(?:\\s+em casa)?$").matcher(s);
    if(mfc.matches()){ c.tipo="FALTA_CASA";
      c.acabouExplicito=!mfc.group(1).contains("falta");
      String resto=mfc.group(2).trim();
      Matcher mq=Pattern.compile("^(\\d+|um|uma|dois|duas|tres|quatro|cinco|seis|sete|oito|nove|dez|onze|doze)\\s+(pacotes?|caixas?|unidades?|latas?|garrafas?|sacos?)?\\s*(?:de\\s+)?(.+)$").matcher(resto);
      if(mq.matches()){ String q=mq.group(1);
        c.qtd=q.matches("\\d+")?Integer.parseInt(q):numeroPalavra(q);
        if(mq.group(2)!=null)c.unidade=mq.group(2).replaceAll("s$","");
        resto=mq.group(3); }
      aplicarMarca(c,resto); return c; }
    // faltante
    Matcher mf=Pattern.compile("^(?:muse\\s+)?nao tem\\s+(?:o |a |os |as )?(.+)$").matcher(s);
    Matcher md=Pattern.compile("^deixa\\s+(?:o |a )?(.+?)\\s+(?:pra|para) (?:a )?proxima.*$").matcher(s);
    if(mf.matches()){c.tipo="FALTANTE";aplicarMarca(c,mf.group(1));return c;}
    if(md.matches()){c.tipo="FALTANTE";aplicarMarca(c,md.group(1));return c;}
    boolean peguei=s.matches(".*\\b(peguei|comprei|pegando)\\b.*");
    c.compraExplicita=peguei||c.infiltrado;
    s=s.replaceAll("\\b(peguei|comprei|adiciona|adicionar|coloca|anota|anotar|poe)\\b"," ").replaceAll("\\s+"," ").trim();
    // peso
    Matcher mp=Pattern.compile("^(meio quilo|meia|\\d+\\s*gramas?|\\d+(?:,\\d+)?\\s*quilos?|um quilo)\\s+de\\s+(.+)$").matcher(s);
    if(mp.matches()){ c.porPeso=true;c.tipo="PEGUEI"; String p=mp.group(1); String resto=mp.group(2);
      if(p.startsWith("meio")||p.startsWith("meia"))c.pesoGramas=500;
      else if(p.contains("grama"))c.pesoGramas=Integer.parseInt(p.replaceAll("\\D",""));
      else if(p.startsWith("um"))c.pesoGramas=1000;
      else c.pesoGramas=(int)Math.round(Double.parseDouble(p.replaceAll("[^0-9,]","").replace(",","."))*1000);
      long[] pr=extrairPreco(resto); if(pr!=null){c.precoKg=pr[0]; resto=resto.substring(0,(int)pr[1]);}
      aplicarMarca(c,resto); return c; }
    // preço (cláusula final)
    long[] pr=extrairPreco(s); String resto=s; String cauda="";
    if(pr!=null){ resto=s.substring(0,(int)pr[1]).trim();
      cauda=s.substring((int)pr[1]);
      if(cauda.contains("total")) c.total=pr[0]; else c.precoUnit=pr[0];
      c.tipo="PEGUEI"; }
    else if(peguei) c.tipo="PEGUEI";
    // Quantidade em ordem livre (Su 18/12/2026): "maionese Heinz por
    // 6,99 peguei 3 unidades" e "maionese Heinz uma unidade por 6,99"
    // valem igual a "3 unidades de maionese Heinz por 6,99 cada".
    // Numero+unidade em qualquer posicao (antes ou depois do preco)
    // e a quantidade; sai do nome pra marca ser reconhecida.
    String numQtd="(\\d{1,2}|um|uma|dois|duas|tres|quatro|cinco|seis|sete|oito|nove|dez|onze|doze)";
    Pattern pqtd=Pattern.compile("\\b"+numQtd+"\\s+(pacotes?|caixas?|unidades?|latas?|garrafas?|sacos?|potes?|vidros?|bandejas?|duzias?)\\b(?:\\s+de)?");
    Matcher mqtd=pqtd.matcher(resto);
    if(mqtd.find()&&mqtd.start()>0||mqtd.reset().find()&&resto.substring(mqtd.end()).trim().length()>0){
      String q=mqtd.group(1);
      c.qtd=q.matches("\\d+")?Integer.parseInt(q):numeroPalavra(q);
      c.qtdInformada=true; c.unidade=mqtd.group(2).replaceAll("s$","");
      resto=(resto.substring(0,mqtd.start())+" "+resto.substring(mqtd.end()))
        .replaceAll("\\s+"," ").trim(); }
    else { Matcher mqtdCauda=pqtd.matcher(cauda);
      if(mqtdCauda.find()){ String q=mqtdCauda.group(1);
        c.qtd=q.matches("\\d+")?Integer.parseInt(q):numeroPalavra(q);
        c.qtdInformada=true; c.unidade=mqtdCauda.group(2).replaceAll("s$",""); }
      else if(pr!=null){ // "maionese Heinz 3 por 6,99" / "...por 6,99 peguei 3"
        Matcher mtrail=Pattern.compile("^(.+\\S)\\s+"+numQtd+"$").matcher(resto);
        // numero solto depois do preco so vale apos preco completo
        // ("por 6,99 3"), nunca os centavos ("20,99" / "21 e 29")
        Matcher mcauda=Pattern.compile("(?:\\d[,.]\\d{2}|cada|total|reais)\\s+"+numQtd+"\\s*$").matcher(cauda.trim());
        if(mtrail.matches()&&!mtrail.group(1).matches(".*\\d$")){
          String q=mtrail.group(2);
          c.qtd=q.matches("\\d+")?Integer.parseInt(q):numeroPalavra(q);
          c.qtdInformada=true; resto=mtrail.group(1).trim(); }
        else if(mcauda.find()&&cauda.matches(".*\\d.*")){
          String q=mcauda.group(1);
          c.qtd=q.matches("\\d+")?Integer.parseInt(q):numeroPalavra(q);
          c.qtdInformada=true; } } }
    // quantidade + unidade + nome
    String[] t=resto.split("\\s+"); int i=0;
    if(!c.qtdInformada&&t.length>0&&t[0].matches("\\d+")){c.qtd=Integer.parseInt(t[0]);c.qtdInformada=true;i=1;}
    else if(!c.qtdInformada){ int[] n=numeroExtenso(t,0); if(n!=null&&t.length>n[1]){c.qtd=n[0];c.qtdInformada=true;i=n[1];} }
    Set<String> unidades=new HashSet<>(Arrays.asList("pacote","pacotes","caixa","caixas","unidade","unidades","lata","latas","garrafa","garrafas","saco","sacos","pote","potes","vidro","vidros","bandeja","bandejas","duzia","duzias"));
    if(c.unidade.isEmpty()&&i<t.length&&unidades.contains(t[i])){c.unidade=t[i].replaceAll("s$","");i++; if(i<t.length&&t[i].equals("de"))i++;}
    StringBuilder nome=new StringBuilder(); for(;i<t.length;i++){if(nome.length()>0)nome.append(' ');nome.append(t[i]);}
    String nomeFalado=nome.toString();
    Matcher msabor=Pattern.compile("^(.*?)\\s+sabor\\s+([a-z]+(?:\\s+e\\s+[a-z]+)?)$").matcher(nomeFalado);
    if(msabor.matches()){ c.sabor=msabor.group(2).trim();
      nomeFalado=msabor.group(1).trim(); }
    Matcher mfrag=Pattern.compile("^(.*?)\\s+fragrancia\\s+(.+)$").matcher(nomeFalado);
    if(mfrag.matches()){ c.fragrancia=fragranciaExibicao(mfrag.group(2).trim());
      c.sabor=c.fragrancia; nomeFalado=mfrag.group(1).trim(); }
    String fragGuardada=c.fragrancia, saborGuardado=c.sabor;
    aplicarMarca(c,nomeFalado);
    if(!fragGuardada.isEmpty()){ c.fragrancia=fragGuardada; c.sabor=fragGuardada; }
    else if(!saborGuardado.isEmpty()&&c.fragrancia.isEmpty()){
      c.sabor=saborProduto(c.nome+" "+saborGuardado,c.marca);
      if(c.sabor.isEmpty())c.sabor=saborGuardado; }
    return c;
  }
  static void aplicarMarcaPrecoEstoque(Comando c,String resto){
    long[] pr=extrairPreco(resto);
    if(pr!=null){ c.precoUnit=pr[0]; resto=resto.substring(0,(int)pr[1]).trim(); }
    aplicarMarca(c,resto); }
  /** Voz com contexto da tela aberta. Regra do destino (Su
      18/12/2026, "perfeito"): a lista selecionada manda o destino
      do item falado — Mensal aberta + "acabou..." entra na Mensal,
      Semanal aberta entra na Semanal. Destino explicito falado
      ("anotar na lista semanal/mensal") vence a tela. Carrinho
      segue a aba do carrinho (livre/semanal/mensal). No Estoque,
      item falado sem "tenho" e sem preco e levantamento do
      armario; "acabou" fora das listas continua falta em casa. */
  public static Comando interpretarNaTela(String frase,String tela){
    return interpretarNaTela(frase,tela,false,tela); }
  public static Comando interpretarNaTela(String frase,String tela,
      boolean modoCompras,String listaComprando){
    Comando c=interpretar(frase);
    if(!c.destino.isEmpty()) return c; // destino explicito vence a tela
    String abaCarrinho=listaComprando==null||listaComprando.isEmpty()
      ?"livre":listaComprando;
    if(modoCompras&&("PEGUEI".equals(c.tipo)||"ADICIONAR".equals(c.tipo))
        &&!c.nome.isEmpty()){
      c.tipo="PEGUEI"; c.destino=abaCarrinho; return c; }
    if("FALTA_CASA".equals(c.tipo)&&!c.nome.isEmpty()){
      // "acabou/falta X": entra na lista que esta aberta
      if("lista".equals(tela)
          ||("carrinho".equals(tela)&&"lista".equals(abaCarrinho))){
        c.tipo="ADICIONAR"; c.destino="lista"; return c; }
      c.destino="falta"; return c; }
    if(!modoCompras&&"falta".equals(tela)&&"PEGUEI".equals(c.tipo)
        &&!c.compraExplicita&&!c.nome.isEmpty()){
      c.tipo="FALTA_CASA"; c.destino="falta"; return c; }
    if("ADICIONAR".equals(c.tipo)&&!c.nome.isEmpty()){
      if("estoque".equals(tela)) c.tipo="ESTOQUE";
      else if("falta".equals(tela)){ c.tipo="FALTA_CASA"; c.destino="falta"; }
      else if("lista".equals(tela)) c.destino="lista";
      else if("carrinho".equals(tela)){
        if("falta".equals(abaCarrinho)){
          c.tipo="FALTA_CASA"; c.destino="falta"; }
        else if("lista".equals(abaCarrinho)) c.destino="lista";
        else { c.tipo="PEGUEI"; c.destino="livre"; } } }
    return c; }
  static String limparNome(String n){ return n.replaceAll("\\b(por|a|cada|no total|o quilo|reais|real|centavos)\\b.*$","")
      .replaceAll("[,]+$","").replaceAll("\\s+"," ").trim()
      .replaceFirst("^(o|a|os|as)\\s+",""); }
  static final Map<String,String> ACENTOS=new HashMap<>();
  static{ ACENTOS.put("cafe","café");ACENTOS.put("feijao","feijão");ACENTOS.put("sabao","sabão");ACENTOS.put("acucar","açúcar");
    ACENTOS.put("oleo","óleo");ACENTOS.put("pao","pão");ACENTOS.put("limao","limão");ACENTOS.put("mamao","mamão");
    ACENTOS.put("maca","maçã");ACENTOS.put("po","pó");ACENTOS.put("maracuja","maracujá");ACENTOS.put("guarana","guaraná"); ACENTOS.put("assai","Assaí"); ACENTOS.put("atacadao","Atacadão");
    ACENTOS.put("mercadinho","mercadinho"); ACENTOS.put("macarrao","macarrão");
    ACENTOS.put("sazon","sazón"); ACENTOS.put("fuba","fubá"); ACENTOS.put("solido","sólido");
    ACENTOS.put("requeijao","requeijão"); ACENTOS.put("higienico","higiênico");
    ACENTOS.put("sanitario","sanitário"); ACENTOS.put("sanitaria","sanitária");
    ACENTOS.put("agua","água"); ACENTOS.put("algodao","algodão");
    ACENTOS.put("plastica","plástica"); ACENTOS.put("pessego","pêssego");
    ACENTOS.put("linguica","linguiça"); ACENTOS.put("pes","pés");
    ACENTOS.put("guarana","guaraná"); ACENTOS.put("fresia","frésia");
    ACENTOS.put("gardenia","gardênia"); ACENTOS.put("avela","avelã");
    ACENTOS.put("fragrancia","fragrância"); }
  static String capitalizarLocal(String n){ n=limparNome(n).replaceAll("^[:\\s]+","").trim();
    String[] t=n.split(" ");
    for(int i=0;i<t.length;i++){ if(ACENTOS.containsKey(t[i]))t[i]=ACENTOS.get(t[i]);
      if(i==0&&!t[i].isEmpty()) t[i]=Character.toUpperCase(t[i].charAt(0))+t[i].substring(1); }
    return String.join(" ",t); }
  /** PADRAO DE NOME (cobranca da Su: "uma coisa com letra maiuscula, outra
      minusculas"): primeira letra maiuscula, resto como ela escreveu —
      sem gritar tudo em maiuscula e sem quebrar marca/nome proprio com
      maiuscula no meio ("Tang limao", "Suco de guarana"). Vale na exibicao
      de TODAS as telas e ao arquivar item novo ditado/digitado. */
  public static String nomePadrao(String n){
    if(n==null)return "";
    return doCache(CACHE_NOME,n,()->{
      String s=ESPACOS.matcher(n).replaceAll(" ").trim(); if(s.isEmpty())return s;
      String[] t=s.split(" ");
      for(int i=0;i<t.length;i++){ String chave=semAcento(t[i]);
        // palavra conhecida sem acento ganha o acento ("oleo" -> "oleo" c/ acento)
        if(ACENTOS.containsKey(chave)
            &&(t[i].equals(t[i].toLowerCase(Locale.ROOT))
               ||t[i].equals(t[i].toUpperCase(Locale.ROOT))))
          t[i]=ACENTOS.get(chave); }
      s=String.join(" ",t);
      return Character.toUpperCase(s.charAt(0))+s.substring(1); }); }
  static String capitalizar(String n){ return nomePadrao(n); }
  /** Nome de exibicao canonico: o TIPO do produto (tipoProduto),
      com o sabor junto quando e suco em po ("Suco Tang limao" ->
      "Suco em po limao"), pra exibicao nao perder o sabor. Quem
      grava nome+sabor separados e a organizacao. */
  public static String nomeCanonico(String n){
    String tipo=tipoProduto(n==null?"":n,"");
    if(tipo.isEmpty())return nomePadrao(n==null?"":n);
    String sabor=saborProduto(n==null?"":n,"");
    return sabor.isEmpty()||!"suco em po".equals(semAcento(tipo))
      ?tipo:tipo+" "+sabor; }

  // ---------- MARCA (ponto da Su: oscilacao so faz sentido por item+marca) ----------
  /** Marcas conhecidas: chave sem acento (como ela fala / como vem na nota)
      -> marca no padrao de exibicao. Cafe Caboclo != cafe Pilao. */
  static final Map<String,String> MARCAS=new LinkedHashMap<>();
  static{ String[][] pares={
    {"assai chef","Assaí Chef"},{"dom pedro","Dom Pedro"},{"d pedro","Dom Pedro"},
    {"oral b","Oral-B"},{"oral-b","Oral-B"},{"3 coracoes","3 Corações"},
    {"tres coracoes","3 Corações"},{"hellmanns","Hellmann's"},{"hellmann's","Hellmann's"},
    {"gomes da costa","Gomes da Costa"},{"robinson crusoe","Robinson Crusoe"},{"tio joao","Tio João"},{"prato fino","Prato Fino"},
    {"broto legal","Broto Legal"},{"dona benta","Dona Benta"},{"close up","Close-Up"},
    {"bom jesus","Bom Jesus"},{"uniao","União"},{"lasante","LaSantè"},{"caboclo","Caboclo"},{"caboc","Caboclo"},{"pilao","Pilão"},{"melitta","Melitta"},
    {"camil","Camil"},{"predilecta","Predilecta"},{"predilect","Predilecta"},
    {"predileta","Predilecta"},{"heinz","Heinz"},{"downy","Downy"},{"vigor","Vigor"},
    {"yoki","Yoki"},{"panco","Panco"},{"albany","Albany"},{"limpol","Limpol"},
    {"vitaliv","Vitaliv"},{"ipanema","Ipanema"},{"saboroso","Saboroso"},{"hyris","Hyris"},
    {"lipex","Lipex"},{"mid","Mid"},{"tang","Tang"},{"sazon","Sazón"},{"qualy","Qualy"},
    {"supreme","Supreme"},{"nestle","Nestlé"},{"italac","Italac"},
    {"piracanjuba","Piracanjuba"},{"elege","Elegê"},{"sadia","Sadia"},
    {"perdigao","Perdigão"},{"seara","Seara"},{"aurora","Aurora"},{"friboi","Friboi"},
    {"swift","Swift"},{"knorr","Knorr"},{"maggi","Maggi"},{"ajinomoto","Ajinomoto"},
    {"renata","Renata"},{"adria","Adria"},{"urbano","Urbano"},{"kicaldo","Kicaldo"},
    {"ype","Ypê"},{"omo","Omo"},{"ariel","Ariel"},{"brilhante","Brilhante"},
    {"tixan","Tixan"},{"comfort","Comfort"},{"fofo","Fofo"},{"neve","Neve"},
    {"personal","Personal"},{"palmolive","Palmolive"},{"dove","Dove"},{"nivea","Nivea"},
    {"colgate","Colgate"},{"sorriso","Sorriso"},{"liza","Liza"},{"soya","Soya"},
    {"concordia","Concórdia"},{"coqueiro","Coqueiro"},{"fugini","Fugini"},
    {"elefante","Elefante"},{"hemmer","Hemmer"},{"oderich","Oderich"},
    {"assai","Assaí"},{"atacadao","Atacadão"},{"carrefour","Carrefour"},
    {"sol","Sol"},{"galo","Galo"},{"quero","Quero"},{"scott","Scott"},
    {"itambe","Itambé"},{"batavo","Batavo"},{"frimesa","Frimesa"},
    {"marilan","Marilan"},{"lider","Líder"},{"caravelas","Caravelas"},
    {"delicia","Delícia"},{"seda","Seda"},{"johnson","Johnson"},
    {"parmalat","Parmalat"},{"danone","Danone"},{"tirol","Tirol"},
    {"familiar","Familiar"},{"assim","Assim"},{"suprema","Suprema"},
    {"alvejapro","AlvejaPro"},{"itam","Itambé"},{"aur","Aurora"},
    {"stella doro","Stella Doro"}};
    for(String[] p:pares)MARCAS.put(p[0],p[1]); }
  /** Marca no padrao de exibicao (conhecida ganha acento/caixa certa). */
  public static String marcaPadrao(String marca){
    if(marca==null)return "";
    return doCache(CACHE_MARCA,marca,()->{
      String m=ESPACOS.matcher(marca).replaceAll(" ").trim(); if(m.isEmpty())return "";
      String conhecida=MARCAS.get(semAcento(m));
      return conhecida!=null?conhecida:nomePadrao(m); }); }
  /** "Café · Caboclo" (sem marca, so o nome). */
  public static String nomeComMarca(String nome,String marca){
    String n=nomePadrao(nome), m=marcaPadrao(marca);
    if(m.isEmpty())return n;
    if(semAcento(n).contains(semAcento(m)))return n; // "Tang limao" ja traz a marca
    return n+" · "+m; }
  /** Chave de referencia tipo+marca ("cafe|caboclo"); sem marca =
      so o tipo. Nome cru ("Atum solido") cai na chave do tipo. */
  public static String chaveReferencia(String nome,String marca){
    String m=semAcento(marcaPadrao(marca));
    return semAcento(tipoProduto(nome,marca))+(m.isEmpty()?"":"|"+m); }
  public static String chaveReferencia(String nome,String marca,String tamanhoChave){
    String base=chaveReferencia(nome,marca);
    return tamanhoChave==null||tamanhoChave.isEmpty()?base
      :base+"|"+tamanhoChave; }

  // ---------- MESMO PRODUTO (regra da Su 17/12/2026) ----------
  // Mesmo produto = mesmo EAN valido OU mesmo TIPO + mesmo TAMANHO.
  // Marca NAO separa: fica em variante dentro do tipo. Ambos sem
  // tamanho = mesmo; um com e outro sem = NAO e o mesmo (salvo EAN
  // igual, ou codigo da nota igual no comparativo). Nada de
  // tabelinha de alias por produto: o tipo sai generico do nome,
  // tirando marca conhecida/parametro, tamanho e descritor generico
  // de embalagem/consistencia (solido, cremoso, tradicional, sache,
  // pacote, ultra, folhas...). "Oleo composto" continua diferente
  // de "Oleo de soja": composto/de soja sao do tipo, nao descritor.
  static final Set<String> DESCRITORES_GENERICOS=new HashSet<>(Arrays.asList(
    "solido","solida","cremoso","cremosa","tradicional","sache","pacote",
    "pct","ultra","folha","folhas","dupla","tripla","simples","embalagem",
    "pouch","caixa","lata","garrafa","pote","vidro","frasco","saco",
    "bisnaga","tubo","refil","economico","economica","torrado","torrada","moido","moida"));
  static final Set<String> UNIDADES_TIPO=new HashSet<>(Arrays.asList(
    "kg","g","gr","mg","ml","l","lt","litro","litros","un","und","unidade",
    "unidades","rolo","rolos","m","cm","mm"));
  // subtipo padrao dela: sai da CHAVE do tipo (Acucar = refinado,
  // Fuba = mimoso, Macarrao = parafuso, Leite = integral, Feijao =
  // carioca), mas fica no nome de exibicao. Espelha CLI/PC/Worker.
  static final Set<String> SUBTIPOS_PADRAO=new HashSet<>(Arrays.asList(
    "refinado","refinada","mimoso","mimosa","parafuso","integral",
    "int","carioca","nordeste","argentino","argentina","multiuso"));
  /** Chave de identidade do tipo: tipoProduto sem subtipo padrao
      e Oleo de soja = Oleo (composto continua outro). */
  static String chaveTipoProduto(String nome,String marca){
    return doCache(CACHE_CHAVE_TIPO,(nome==null?"":nome)+"\u0001"+(marca==null?"":marca),
      ()->chaveTipoProdutoSemCache(nome,marca)); }
  static String chaveTipoProdutoSemCache(String nome,String marca){
    String tipo=semAcento(tipoProduto(nome,marca));
    List<String> toks=new ArrayList<>();
    for(String t:tipo.split(" "))
      if(!t.isEmpty()&&!SUBTIPOS_PADRAO.contains(t))toks.add(t);
    if(toks.equals(Arrays.asList("oleo","de","soja")))
      return "oleo";
    return String.join(" ",toks); }
  static List<String> tokensTipo(String nome){
    String n=ESPACOS.matcher(P_TOKENS_LIMPAR.matcher(
      semAcento(nome==null?"":nome).replace("'","")).replaceAll(" "))
      .replaceAll(" ").trim();
    List<String> out=new ArrayList<>();
    if(!n.isEmpty())for(String t:n.split(" "))if(!t.isEmpty())out.add(t);
    return out; }
  static boolean tokenTamanho(String t){
    return UNIDADES_TIPO.contains(t)
      ||P_TOKEN_TAM.matcher(t).matches()
      ||P_TOKEN_C.matcher(t).matches()
      ||P_TOKEN_LV.matcher(t).matches(); }
  /** Sabor do suco em po nos tokens ("guanana" e erro da base p/
      guarana). "" sem sabor conhecido. */
  static String saborNosTokens(List<String> toks){
    String n=" "+String.join(" ",toks)+" ";
    if(n.contains(" baunilha ")||n.contains(" baun "))return "baunilha e limão";
    if(n.contains(" maracuja "))return "maracujá";
    if(n.contains(" guarana ")||n.contains(" guanana "))return "guaraná";
    if(n.contains(" limao "))return "limão";
    if(n.contains(" uva "))return "uva";
    return ""; }
  static boolean ehSucoEmPo(List<String> toks,String marca){
    boolean suco=toks.contains("suco")||toks.contains("refresco");
    boolean po=toks.contains("po");
    String m=semAcento(marcaPadrao(marca==null?"":marca));
    boolean marcaPo=toks.contains("tang")||toks.contains("mid")
      ||m.equals("tang")||m.equals("mid");
    if(suco&&po)return true;
    if(marcaPo&&(suco||toks.contains("tang")||toks.contains("mid"))
        &&(!saborNosTokens(toks).isEmpty()||po))return true;
    return toks.contains("refresco")&&!saborNosTokens(toks).isEmpty(); }
  /** Marca conhecida escrita no nome, em qualquer posicao
      ("Tempero Sazon" -> Sazon; "Atum Robinson Crusoe" -> Robinson
      Crusoe). "" se nenhuma. */
  public static String marcaNoNome(String nome){
    List<String> toks=tokensTipo(nome);
    if((toks.contains("maionese")||toks.contains("maione"))
        &&(toks.contains("heineken")||toks.contains("raiz")))
      return "Heinz";
    for(int i=0;i<toks.size();i++)
      for(int tam=Math.min(3,toks.size()-i);tam>=1;tam--){
        String cand=String.join(" ",toks.subList(i,i+tam));
        String marca=MARCAS.get(cand);
        if(marca!=null&&toks.size()>tam)return marca; }
    return ""; }
  /** TIPO do produto, sem marca/tamanho/descritor generico:
      "Atum solido Robinson Crusoe 170g" -> Atum; "Tempero Sazon" ->
      Tempero; "Requeijao cremoso Vigor" -> Requeijao; "Molho de
      tomate tradicional Stella Doro sache 300g" -> Molho de tomate;
      "Suco Tang limao" -> Suco em po (sabor separado, saborProduto);
      "Oleo de soja Liza 900ml" -> Oleo de soja; "Oleo composto Dom
      Pedro" -> Oleo composto (diferente do de soja). */
  public static String tipoProduto(String nome){ return tipoProduto(nome,""); }
  public static String tipoProduto(String nome,String marca){
    return doCache(CACHE_TIPO,(nome==null?"":nome)+"\u0001"+(marca==null?"":marca),
      ()->tipoProdutoSemCache(nome,marca)); }
  static String tipoProdutoSemCache(String nome,String marca){
    List<String> toks=tokensTipo(nome);
    if(toks.isEmpty())return "";
    if(toks.contains("maionese")||toks.contains("maione")){
      toks.removeIf(t->t.equals("heineken")||t.equals("raiz"));
      if(toks.contains("maione")&&!toks.contains("maionese"))
        toks.set(toks.indexOf("maione"),"maionese"); }
    if(ehSucoEmPo(toks,marca))return "Suco em pó";
    if(ehPerfumado(nome,marca)){
      String juntoPerf=" "+String.join(" ",toks)+" ";
      if(juntoPerf.contains(" bloco sanitario "))return "Bloco sanitário";
      if(toks.contains("sabonetes"))return "Sabonete";
      for(String cabeca:CABECAS_PERFUMADAS)
        if(toks.contains(cabeca))return nomePadrao(cabeca);
      if(juntoPerf.contains(" flor de ype "))return "Sabonete"; }
    // Sazon sozinho e o tempero dela ("Sazon nordeste" -> Tempero
    // nordeste, a marca sai e o tipo entra)
    if(toks.contains("sazon")&&!toks.contains("tempero"))
      toks.add(0,"tempero");
    // marca parametro sai onde estiver no nome
    List<String> marcaToks=tokensTipo(marcaPadrao(marca==null?"":marca));
    List<String> semMarca=new ArrayList<>();
    for(int i=0;i<toks.size();i++){
      if(!marcaToks.isEmpty()&&i+marcaToks.size()<=toks.size()
          &&toks.subList(i,i+marcaToks.size()).equals(marcaToks)
          &&toks.size()>marcaToks.size()){
        i+=marcaToks.size()-1; continue; }
      semMarca.add(toks.get(i)); }
    toks=semMarca;
    // marca conhecida sai em qualquer posicao (nunca esvazia o nome)
    List<String> limpos=new ArrayList<>();
    for(int i=0;i<toks.size();i++){
      String marcaAchada=null; int tamMarca=0;
      for(int tam=Math.min(3,toks.size()-i);tam>=1;tam--){
        String cand=String.join(" ",toks.subList(i,i+tam));
        if(MARCAS.containsKey(cand)){ marcaAchada=cand; tamMarca=tam; break; } }
      if(marcaAchada!=null){
        int restantes=0;
        for(int k=0;k<toks.size();k++)
          if(k<i||k>=i+tamMarca){
            String t=toks.get(k);
            if(!tokenTamanho(t)&&!DESCRITORES_GENERICOS.contains(t))
              restantes++; }
        if(restantes>0){ i+=tamMarca-1; continue; } }
      limpos.add(toks.get(i)); }
    List<String> tipo=new ArrayList<>();
    for(String t:limpos)
      if(!tokenTamanho(t)&&!DESCRITORES_GENERICOS.contains(t))tipo.add(t);
    // conector orfao de descritor removido ("cafe torrado e moido"
    // -> cafe, nao "cafe e")
    while(tipo.size()>1&&(tipo.get(tipo.size()-1).equals("e")
        ||tipo.get(tipo.size()-1).equals("de")
        ||tipo.get(tipo.size()-1).equals("com")
        ||RESIDUO_VOZ.contains(tipo.get(tipo.size()-1))))
      tipo.remove(tipo.size()-1);
    while(tipo.size()>1&&(tipo.get(0).equals("e")
        ||tipo.get(0).equals("de")))tipo.remove(0);
    if(tipo.isEmpty())return nomePadrao(nome==null?"":nome);
    String junto=String.join(" ",tipo);
    // atalho falado dela: molho/pasta/papel sozinhos sao o item dela
    if(junto.equals("molho"))return "Molho de tomate";
    if(junto.equals("pasta"))return "Pasta de dente";
    if(junto.equals("papel"))return "Papel higiênico";
    return nomePadrao(junto); }
  // Fragrancia = variante do produto perfumado, igual sabor do suco
  // (Su 17/12/2026: 3 sabonetes Flor de Ype 85g, fragrancias
  // diferentes; estoque total do Sabonete, fragrancia dentro).
  static final String[][] FRAGRANCIAS_CONHECIDAS={
    {"rosas brancas e avela","Rosas Brancas e Avelã"},
    {"fresia e pessego","Frésia e Pêssego"},
    {"gardenia e argan","Gardênia e Argan"},
    {"brisa de verao","Brisa de Verão"},
    {"flores do campo","Flores do Campo"},
    {"lavanda","Lavanda"},{"baunilha","Baunilha"},
    {"morango","Morango"},{"limao","Limão"},{"uva","Uva"}};
  static final Set<String> CABECAS_PERFUMADAS=new LinkedHashSet<>(Arrays.asList(
    "sabonete","shampoo","condicionador","amaciante","desinfetante",
    "perfume","colonia","hidratante","detergente"));
  public static boolean ehPerfumado(String nome,String marca){
    List<String> toks=tokensTipo(nome);
    if(toks.contains("sabonete")||toks.contains("sabonetes")||toks.contains("shampoo")
        ||toks.contains("condicionador")||toks.contains("amaciante")
        ||toks.contains("desinfetante")||toks.contains("perfume")
        ||toks.contains("colonia")||toks.contains("hidratante"))
      return true;
    String junto=" "+String.join(" ",toks)+" ";
    return junto.contains(" flor de ype ")
      ||junto.contains(" bloco sanitario "); }
  static String fragranciaExibicao(String frag){
    String f=semAcento(frag==null?"":frag).trim();
    for(String[] par:FRAGRANCIAS_CONHECIDAS)
      if(par[0].equals(f))return par[1];
    return nomePadrao(frag==null?"":frag); }
  /** Fragrancia no nome cru/falado ("Sabonete Flor de Ype Rosas
      Brancas e Avela 85g" -> Rosas Brancas e Avela). "" se nao e
      perfumado ou a base so trouxe item/marca (ai o formulario
      pergunta uma vez e guarda EAN->fragrancia). */
  public static String fragranciaProduto(String nome,String marca){
    if(nome==null||!ehPerfumado(nome,marca))return "";
    String n=" "+semAcento(nome).replaceAll("[^a-z0-9 ]"," ")
      .replaceAll("\\s+"," ").trim()+" ";
    Matcher mf=Pattern.compile("\\bfragrancia\\s+(.+?)\\s*$").matcher(n.trim());
    if(mf.matches()){
      String f=mf.group(1).replaceAll("\\b\\d+(?:[.,]\\d+)?\\s*(g|gr|ml|l|kg)\\b","")
        .trim();
      if(!saborValido(f).isEmpty())return fragranciaExibicao(f); }
    for(String[] par:FRAGRANCIAS_CONHECIDAS)
      if(n.contains(" "+par[0]+" "))return par[1];
    List<String> toks=tokensTipo(nome);
    // resto depois da cabeca/marca/tamanho/descritor generico
    Set<String> fora=new HashSet<>(Arrays.asList("flor","de","barra",
      "perfume","perfumado","perfumada","glicerina","oleos","essenciais",
      "com","e","bloco","sanitario"));
    String marcaNorm=semAcento(marcaPadrao(marca==null?"":marca));
    List<String> resto=new ArrayList<>(); boolean cabeca=false;
    for(String t:toks){
      if(CABECAS_PERFUMADAS.contains(t)){ cabeca=true; continue; }
      if(!cabeca&&!n.contains(" flor de ype "))continue;
      if(tokenTamanho(t)||DESCRITORES_GENERICOS.contains(t)
          ||fora.contains(t)&&resto.isEmpty())continue;
      if(MARCAS.containsKey(t))continue;
      if(!marcaNorm.isEmpty()&&marcaNorm.equals(t))continue;
      resto.add(t); }
    // "e" no meio fica (Rosas Brancas e Avela); pontas limpas
    while(!resto.isEmpty()&&(resto.get(0).equals("e")
        ||resto.get(0).equals("de")))resto.remove(0);
    while(!resto.isEmpty()&&(resto.get(resto.size()-1).equals("e")
        ||resto.get(resto.size()-1).equals("de")))
      resto.remove(resto.size()-1);
    if(resto.isEmpty()||saborValido(String.join(" ",resto)).isEmpty())
      return "";
    return fragranciaExibicao(String.join(" ",resto)); }
  /** Sabor separado do tipo (suco em po: limao/guarana/uva... vai
      pra variante/linha, nao pro nome do tipo). "" fora do suco. */
  public static String saborProduto(String nome,String marca){
    List<String> toks=tokensTipo(nome);
    // sabor conhecido de suco/refresco (mesmo escrito sem "em po",
    // ex. lapide "Suco de maracuja"): o sabor se guarda; quem decide
    // se o TIPO e Suco em po e o tipoProduto
    if(toks.contains("suco")||toks.contains("refresco")
        ||toks.contains("tang")||toks.contains("mid"))
      return saborNosTokens(toks);
    // perfumado: fragrancia e o discriminador da variante
    return fragranciaProduto(nome,marca); }
  static String[] tamanhoDeTextoOuChave(String tamanho,String nome){
    if(tamanho!=null&&P_TAM_CHAVE.matcher(tamanho).matches()){
      String[] p=tamanho.split(":");
      return new String[]{p[0],p[1],"",tamanho}; }
    String[] t=tamanhoEmbalagem(tamanho==null?"":tamanho);
    if(tamanhoConhecido(t))return t;
    return tamanhoEmbalagem(nome==null?"":nome); }
  /** FUNCAO UNICA de identidade: mesmo EAN valido, ou mesmo tipo +
      mesmo tamanho (ambos sem tamanho = mesmo; um com e outro sem
      = nao). Marca nunca separa. Papel higienico/toalha: tamanho e
      pacote de rolos (conta em rolos), nao separa o tipo. */
  public static boolean mesmoProduto(String nomeA,String marcaA,
      String tamanhoA,String eanA,String nomeB,String marcaB,
      String tamanhoB,String eanB){
    String ea=soDigitos(eanA), eb=soDigitos(eanB);
    if(eanValido(ea)&&ea.equals(eb))return true;
    String tipoA=chaveTipoProduto(nomeA,marcaA);
    String tipoB=chaveTipoProduto(nomeB,marcaB);
    if(tipoA.isEmpty()||!tipoA.equals(tipoB))return false;
    if(tipoA.equals("papel higienico")||tipoA.equals("papel toalha"))
      return true;
    String[] ta=tamanhoDeTextoOuChave(tamanhoA,nomeA);
    String[] tb=tamanhoDeTextoOuChave(tamanhoB,nomeB);
    boolean ka=tamanhoConhecido(ta), kb=tamanhoConhecido(tb);
    if(ka&&kb)return mesmoTamanho(ta,tb);
    return !ka&&!kb; }
  public static boolean mesmoProduto(String nomeA,String nomeB){
    return mesmoProduto(nomeA,"","","",nomeB,"","",""); }
  public static boolean mesmoProduto(String nomeA,String marcaA,
      String nomeB,String marcaB){
    return mesmoProduto(nomeA,marcaA,"","",nomeB,marcaB,"",""); }

  // ---------- TAMANHO DA EMBALAGEM (Su 16/12/2026: "o de 10 e pouco
  // e de 500 ml e o de 17 e de 1,2 l" + "vc nao pode fazer
  // comparativo por litro, tem que comparar 500 por 500" — tamanho
  // entra na chave; tamanho diferente e item separado, SEM delta) ---
  /** Tamanho da embalagem na descricao da nota/nome:
      {dimensao, base, rotulo, chave} ou {"","","",""} sem tamanho.
      dimensao volume (base ml) | massa (base g) | un | rolo | m |
      emb (numero solto da nota: "pouch 500", "d pedro 500"). */
  public static String[] tamanhoEmbalagem(String texto){
    if(texto==null)return new String[]{"","","",""};
    // clone: chamador nunca muta o array guardado no cache
    return doCache(CACHE_TAMANHO,texto,
      ()->tamanhoEmbalagemSemCache(texto)).clone(); }
  static String[] tamanhoEmbalagemSemCache(String texto){
    String[] vazio={"","","",""};
    String d=" "+ESPACOS.matcher(P_TAM_LIMPAR.matcher(semAcento(texto))
      .replaceAll(" ")).replaceAll(" ").trim()+" ";
    // com unidade explicita: 500ml, 1,2l, 1,4kg, 300g, 5l, 1l
    Matcher m=P_TAM_UNIDADE.matcher(d);
    if(m.find()){
      double valor=Double.parseDouble(m.group(1).replace(",","."));
      String un=m.group(2);
      if(un.equals("kg"))return tamanhoMassa(Math.round(valor*1000));
      if(un.equals("g")||un.equals("gr"))return tamanhoMassa(Math.round(valor));
      if(un.equals("ml"))return tamanhoVolume(Math.round(valor));
      return tamanhoVolume(Math.round(valor*1000)); }
    // contagem: c/12, lv4pg3 (leve 4), c75 (hastes), 2r (rolos), 30m
    m=P_TAM_CBARRA.matcher(d);
    if(m.find())return tamanhoContagem("un",Long.parseLong(m.group(1)),"un");
    m=P_TAM_LV.matcher(d);
    if(m.find())return tamanhoContagem("un",Long.parseLong(m.group(1)),"un");
    m=P_TAM_ROLO.matcher(d);
    if(m.find())return tamanhoContagem("rolo",Long.parseLong(m.group(1)),"rolos");
    m=P_TAM_METRO.matcher(d);
    if(m.find()){
      double valor=Double.parseDouble(m.group(1).replace(",","."));
      String rotulo=fmtQuantidade(valor)+" m";
      return new String[]{"m",String.valueOf(Math.round(valor*100)),
        rotulo,"m:"+Math.round(valor*100)}; }
    m=P_TAM_UN.matcher(d);
    if(m.find())return tamanhoContagem("un",Long.parseLong(m.group(1)),"un");
    m=P_TAM_CNUM.matcher(d);
    if(m.find())return tamanhoContagem("un",Long.parseLong(m.group(1)),"un");
    // numero solto de embalagem (50..5000): "cafe caboc pouch 500",
    // "ol misto d pedro 500", "l po itam sc 400 int"
    for(String tok:d.trim().split(" ")){
      if(P_NUM_SOLTO.matcher(tok).matches()){
        long valor=Long.parseLong(tok);
        if(valor>=50&&valor<=5000)
          return new String[]{"emb",String.valueOf(valor),
            String.valueOf(valor),"emb:"+valor}; } }
    return vazio; }
  static String fmtQuantidade(double valor){
    if(valor==Math.round(valor))return String.valueOf(Math.round(valor));
    return String.format(Locale.ROOT,"%.1f",valor).replace(".",",")
      .replaceAll(",0$",""); }
  static String[] tamanhoVolume(long ml){
    String rotulo=ml>=1000?fmtQuantidade(ml/1000.0)+" L":ml+" ml";
    return new String[]{"volume",String.valueOf(ml),rotulo,"volume:"+ml}; }
  static String[] tamanhoMassa(long g){
    String rotulo=g>=1000?fmtQuantidade(g/1000.0)+" kg":g+" g";
    return new String[]{"massa",String.valueOf(g),rotulo,"massa:"+g}; }
  static String[] tamanhoContagem(String dim,long qtd,String rotuloUn){
    String rotulo=qtd+" "+(qtd==1&&rotuloUn.equals("rolos")?"rolo":rotuloUn);
    return new String[]{dim,String.valueOf(qtd),rotulo,dim+":"+qtd}; }
  public static boolean tamanhoConhecido(String[] t){
    return t!=null&&t.length==4&&!t[0].isEmpty(); }
  /** Dimensoes comparaveis entre si (emb solto casa com massa/volume
      de mesmo numero: "pouch 500" = 500 g). */
  public static boolean tamanhosCompativeis(String[] a,String[] b){
    if(!tamanhoConhecido(a)||!tamanhoConhecido(b))return false;
    if(a[0].equals(b[0]))return true;
    return (a[0].equals("emb")&&(b[0].equals("massa")||b[0].equals("volume")))
      ||(b[0].equals("emb")&&(a[0].equals("massa")||a[0].equals("volume"))); }
  public static boolean mesmoTamanho(String[] a,String[] b){
    return tamanhosCompativeis(a,b)&&a[1].equals(b[1]); }
  /** Chaves de tamanho iguais ("volume:500" x "volume:500";
      "emb:500" casa com "massa:500"/"volume:500"). */
  public static boolean mesmoTamanhoChave(String a,String b){
    if(a==null||b==null||a.isEmpty()||b.isEmpty())return false;
    String[] pa=a.split(":"),pb=b.split(":");
    return pa.length==2&&pb.length==2&&pa[1].equals(pb[1])
      &&(pa[0].equals(pb[0])||pa[0].equals("emb")||pb[0].equals("emb")); }
  /** Extrai marca conhecida do FIM do nome falado ("cafe caboclo" ->
      {"Café","Caboclo"}; "molho predilecta" -> {"Molho","Predilecta"}).
      Marca no comeco nao sai ("Tang limao", "Sazon nordeste" ficam).
      Sem marca conhecida: {nomePadrao, ""}. */
  public static String[] extrairMarca(String nomeFalado){
    String n=limparNome(semAcento(nomeFalado==null?"":nomeFalado));
    if(n.isEmpty())return new String[]{"",""};
    // "cafe marca pilao" / "cafe da marca pilao": marca explicita, qualquer uma
    Matcher mm=Pattern.compile("^(.+?)\\s+(?:da\\s+)?marca\\s+(.+)$").matcher(n);
    if(mm.matches()){
      if((mm.group(1).equals("maionese")||mm.group(1).equals("maione"))
          &&(mm.group(2).equals("heineken")||mm.group(2).equals("raiz")))
        return new String[]{"Maionese","Heinz"};
      return new String[]{aliasItem(mm.group(1)),marcaPadrao(mm.group(2))}; }
    if(n.matches("(maionese|maione) (heineken|raiz)"))
      return new String[]{"Maionese","Heinz"};
    String[] t=n.split(" ");
    // marca de 2-3 palavras no fim primeiro ("oleo composto dom pedro")
    for(int tam=Math.min(3,t.length-1);tam>=1;tam--){
      StringBuilder cand=new StringBuilder();
      for(int k=t.length-tam;k<t.length;k++){ if(cand.length()>0)cand.append(' '); cand.append(t[k]); }
      String marca=MARCAS.get(cand.toString());
      if(marca!=null){
        StringBuilder resto=new StringBuilder();
        for(int k=0;k<t.length-tam;k++){ if(resto.length()>0)resto.append(' '); resto.append(t[k]); }
        String item=aliasItem(resto.toString());
        if(!item.isEmpty())return new String[]{item,marca};
      } }
    return new String[]{aliasItem(n),""};
  }
  /** Nome limpo vindo da base de codigo de barras: a base devolve a
      descricao crua da embalagem ("Molho de tomate tradicional stella
      doro sache 300g", marca STELLA DORO) e isso entrava como item
      NOVO duplicado no estoque (Su 16/12/2026). E o TIPO do produto:
      marca/tamanho/embalagem moram nos campos deles. */
  public static String nomeProdutoLimpo(String nome,String marca){
    return tipoProduto(nome,marca); }
  /** Sabor do suco em po no nome cru da base ("guanana" e erro da
      base p/ guaraná). "" se nao e suco em po / sem sabor conhecido. */
  public static String saborSucoEmPo(String nome){
    String n=" "+semAcento(nome==null?"":nome)+" ";
    if(!n.contains("refresco em po")&&!n.contains("suco em po")
        &&!n.contains("suco tang")&&!n.contains("ref tang")
        &&!n.contains("refresco mid")&&!n.contains("suco mid")
        &&!n.contains("tang ")&&!n.contains("suco de ")
        &&!n.contains("suco baunilha"))return "";
    if(n.contains("baunilha")||n.contains("baun"))return "baunilha e limão";
    if(n.contains("maracuja"))return "maracujá";
    if(n.contains("guarana")||n.contains("guanana"))return "guaraná";
    if(n.contains("limao"))return "limão";
    if(n.contains(" uva"))return "uva";
    return ""; }
  /** Apelido falado -> item da lista dela ("molho" -> "Molho de tomate"). */
  /** Apelido falado -> tipo do item dela ("molho" -> "Molho de
      tomate", "atum solido" -> Atum). Suco em po mantem o nome
      falado ("Tang limao"): o sabor mora no nome ate a organizacao
      separar; a identidade (mesmoProduto) ja junta no tipo. */
  static String aliasItem(String n){
    String tipo=tipoProduto(n,"");
    if("Suco em pó".equals(tipo))return nomePadrao(n);
    return tipo.isEmpty()?nomePadrao(n):tipo; }
  /** Descricao da nota NFC-e -> {item, marca}. So marca que a descricao
      diz com seguranca; truncamento incerto (TIX, ROBS, KITCHEN) fica sem
      marca em vez de inventar. */
  public static String[] itemMarcaDaNota(String descricao){
    // cache: redesenho consulta a mesma descricao dezenas de vezes;
    // devolve copia pra ninguem alterar o guardado
    return doCache(CACHE_ITEM_NOTA,descricao==null?"":descricao,
      ()->itemMarcaDaNotaSemCache(descricao)).clone(); }
  static String[] itemMarcaDaNotaSemCache(String descricao){
    String d=" "+ESPACOS.matcher(semAcento(descricao==null?"":descricao)
      .replaceAll("[^a-z0-9/ ]"," ")).replaceAll(" ").trim()+" ";
    String[][] regras={ // trecho na nota -> item, marca
      {" suc aur int","Suco de uva integral","Aurora"},
      {" l po itam","Leite em pó","Itambé"},
      {" esp m uso ype","Esponja multiuso","Ypê"},
      {" p h fam","Papel higiênico","Familiar"},
      {" t man assim","Tira-manchas","Assim"},
      {" hast cot johnson","Hastes de algodão","Johnson"},
      {" alvejapro","Alvejante percarbonato","AlvejaPro"},
      {" feirinha plast","Feirinha plástica",""},
      {" agua sanit suprem","Água sanitária","Suprema"},
      {" cafe caboc","Café","Caboclo"},{" mac camil","Macarrão","Camil"},
      {" m tom predilect","Molho de tomate","Predilecta"},
      {" amac downy","Amaciante","Downy"},{" amac dow","Amaciante","Downy"},
      {" amaciante downy","Amaciante","Downy"},
      {" lte int lider","Leite integral","Líder"},{" leite lider","Leite","Líder"},
      {" bisc mante mari","Biscoito de manteiga","Marilan"},
      {" sbt flo ype","Sabonete","Ypê"},{" sabonete ype","Sabonete","Ypê"},
      {" ol sj soya","Óleo de soja","Soya"},
      {" ac ref caravelas","Açúcar refinado","Caravelas"},
      {" marg delicia","Margarina","Delícia"},
      {" sh seda","Shampoo","Seda"},{" l r omo","Sabão em pó","Omo"},
      {" maione heinz","Maionese","Heinz"},
      {" req vigor","Requeijão","Vigor"},
      {" arroz assai","Arroz","Assaí Chef"},{" ac ref assai","Açúcar","Assaí Chef"},
      {" lt int assai","Leite","Assaí Chef"},{" suco assai","Suco","Assaí"},
      {" bat palha assai","Batata palha","Assaí"},
      {" feij","Feijão",""},{" saboroso","Feijão","Saboroso"},
      {" p hig hyris","Papel higiênico","Hyris"},
      {" cr oral b","Pasta de dente","Oral-B"},
      {" blo lipex","Bloco sanitário","Lipex"},
      {" sbt albany","Sabonete","Albany"},
      {" lv ro po","Sabão em pó",""},
      {" det limpol","Detergente","Limpol"},
      {" ol sj vitaliv","Óleo","Vitaliv"},
      {" ol misto d pedro","Óleo composto","Dom Pedro"},
      {" ref mid maracuja","Suco de maracujá","Mid"},
      {" mid maracuja","Suco de maracujá","Mid"},
      {" ref mid baun","Suco baunilha e limão","Mid"},
      {" mid baun","Suco baunilha e limão","Mid"},
      {" ref tang limao","Suco Tang limão","Tang"},
      {" tang limao","Suco Tang limão","Tang"},
      {" ref tang guarana","Suco Tang guaraná","Tang"},
      {" tang guarana","Suco Tang guaraná","Tang"},
      {" ref tang uva","Suco Tang uva","Tang"},
      {" tang uva","Suco Tang uva","Tang"},
      {" ref tang ","Suco Tang","Tang"},
      {" parm ipanema","Queijo ralado","Ipanema"},
      {" sazon nordeste","Tempero Sazón nordeste","Ajinomoto"},
      {" sazon","Tempero Sazón","Ajinomoto"},
      {" milho pip yoki","Milho de pipoca","Yoki"},{" fuba","Fubá",""},{" fuba mim yoki","Fubá","Yoki"},{" fuba yoki","Fubá","Yoki"},
      {" pao forma panco","Pão de forma","Panco"},
      {" toalha kitchen","Papel toalha",""},
      {" at sol","Atum",""},{" cenoura","Cenoura",""},
      {" marg supreme","Margarina","Supreme"},
      {" bisc marilan mantei","Biscoito de manteiga","Marilan"},
      {" bisc marilan","Biscoito","Marilan"},{" bisc","Biscoito",""},
      {" neston vit mor/pe/b","Neston vitaminas morango/pêssego/banana","Nestlé"},
      {" neston","Neston","Nestlé"},
      {" milho pipoca argent","Milho de pipoca argentino",""},
      {" milho pipoca","Milho de pipoca",""},
      {" mini salgados mix kg pad","Mini salgados mix de padaria",""},
      {" mini salgados","Mini salgados",""}};
    String item=null,marca="";
    for(String[] r:regras) if(d.contains(r[0])){
      if(item==null)item=r[1];
      if(!r[2].isEmpty()&&marca.isEmpty())marca=r[2];
      if(item!=null&&!marca.isEmpty())break; }
    if(item!=null)return new String[]{item,marcaPadrao(marca)};
    // generico: expande abreviacao comum de nota e tira unidade/peso do nome
    String limpa=expandirAbreviacoesNota(d);
    String[] em=extrairMarca(limpa);
    return new String[]{em[0],em[1]};
  }
  /** Retorna {centavos, indiceInicioDaClausulaDePreco} ou null. */
  static long[] extrairPreco(String s){
    Matcher m;
    // 20,99 / 20.99 (com ou sem por/a/virgula antes)
    m=Pattern.compile("(?:\\bpor\\b|\\ba\\b|,)?\\s*r?\\$?\\s*(\\d+)[,.](\\d{2})\\b").matcher(s);
    long[] achado=null; while(m.find()) achado=new long[]{Long.parseLong(m.group(1))*100+Long.parseLong(m.group(2)),m.start()};
    if(achado!=null) return achado;
    // por 21 e 29
    m=Pattern.compile("\\b(?:por|a)\\s+(\\d+)\\s+e\\s+(\\d{1,2})\\b").matcher(s);
    if(m.find()) return new long[]{Long.parseLong(m.group(1))*100+Long.parseLong(m.group(2)),m.start()};
    // 15 reais (e 50 centavos) / 45 no total
    m=Pattern.compile("\\b(?:por|a)?\\s*(\\d+)\\s*(?:reais|real)?\\s*(?:e\\s+(\\d{1,2})\\s*centavos?)?\\s*(?:cada|no total|o quilo)?\\s*$").matcher(s);
    if(m.find()&&s.substring(m.start()).matches(".*(reais|real|cada|total|quilo|por|\\ba\\b).*"))
      return new long[]{Long.parseLong(m.group(1))*100+(m.group(2)==null?0:Long.parseLong(m.group(2))),m.start()};
    // por extenso: vinte e um reais e vinte e nove centavos;
    // so centavos tambem vale ("a noventa e nove centavos cada")
    String[] t=s.split("\\s+");
    for(int i=0;i<t.length;i++){ int[] n=numeroExtenso(t,i); if(n==null)continue; int j=i+n[1];
      if(j<t.length&&t[j].startsWith("centavo")){
        int idx=0; for(int k=0;k<i;k++)idx=s.indexOf(t[k],idx)+t[k].length();
        idx=s.indexOf(t[i],idx);
        int por=s.lastIndexOf("por",idx); int a=s.lastIndexOf(" a ",idx);
        return new long[]{n[0], Math.max(0,Math.max(por,a>=0?a+1:-1))}; }
      if(j<t.length&&(t[j].equals("reais")||t[j].equals("real"))){ long cent=n[0]*100L; j++;
        if(j<t.length&&t[j].equals("e")){ int[] n2=numeroExtenso(t,j+1);
          if(n2!=null&&j+1+n2[1]<t.length&&t[j+1+n2[1]].startsWith("centavo")) cent+=n2[0]; }
        int idx=0; for(int k=0;k<i;k++)idx=s.indexOf(t[k],idx)+t[k].length();
        idx=s.indexOf(t[i],idx);
        int por=s.lastIndexOf("por",idx); int a=s.lastIndexOf(" a ",idx);
        return new long[]{cent, Math.max(0,Math.max(por,a>=0?a+1:-1))}; } }
    return null;
  }
  /** Casamento de item da lista pelo nome (sem acento, contem). */
  /** Ao jogar falta na lista: se ja esta la, soma a quantidade (sem duplicar). */
  public static int qtdAoJogar(int qtdNaLista,int qtdFalta){ return Math.max(1,qtdNaLista)+Math.max(1,qtdFalta); }
  /** Variacao de preco em centavos (atual - referencia). */
  public static long variacaoCentavos(long atual,long referencia){ return atual-referencia; }
  /** Variacao percentual com 1 casa (ex.: -20.6). Referencia 0 -> 0. */
  public static double variacaoPercentual(long atual,long referencia){
    if(referencia<=0) return 0; return Math.round((atual-referencia)*1000.0/referencia)/10.0; }
  public static String textoComparacao(String nome,long atual,long referencia){
    if(referencia<=0||atual<=0) return "";
    long dif=variacaoCentavos(atual,referencia);
    if(dif==0) return nome+" "+fmt(atual)+" — mesmo preço da última vez";
    String pct=String.format(java.util.Locale.ROOT,"%.1f",Math.abs(variacaoPercentual(atual,referencia))).replace(".",",");
    return dif<0 ? nome+" "+fmt(atual)+" — última vez "+fmt(referencia)+", caiu "+fmt(-dif)+" ("+pct+"%) \uD83C\uDF89"
                 : nome+" "+fmt(atual)+" — última vez "+fmt(referencia)+", subiu "+fmt(dif)+" ("+pct+"%) \u26A0"; }
  /** Mesmo item falado/casamento frouxo: mesmoProduto, ou um tipo
      e comeco do outro ("sabao" x "Sabao em po", "oleo" x "Oleo de
      soja"). Identidade estrita (dedup/comparativo) e mesmoProduto. */
  public static boolean mesmoItem(String a,String b){
    if(mesmoProduto(a,b))return true;
    String x=semAcento(tipoProduto(a==null?"":a,""));
    String y=semAcento(tipoProduto(b==null?"":b,""));
    return !x.isEmpty()&&!y.isEmpty()
      &&(x.startsWith(y+" ")||y.startsWith(x+" ")); }
  public static String categoriaSugerida(String nome){
    return doCache(CACHE_CATEGORIA,nome==null?"":nome,
      ()->categoriaSugeridaSemCache(nome)); }
  static String categoriaSugeridaSemCache(String nome){ String n=semAcento(nome==null?"":nome);
    if(P_CAT_LIMPEZA.matcher(n).matches())return "Limpeza e higiene";
    // biscoito/bolacha DE manteiga e mercearia, nao frios (Su 18/12/2026)
    if(n.matches(".*\\b(biscoito|bolacha)\\b.*"))return "Mercearia";
    if(P_CAT_FRIOS.matcher(n).matches())return "Frios";
    // mercearia antes do hortifruti: suco de limao e molho de tomate sao
    // corredor da mercearia, nao fruta/verdura (organizacao 15/12/2026)
    if(P_CAT_MERCEARIA.matcher(n).matches())return "Mercearia";
    if(P_CAT_HORTI.matcher(n).matches())return "Hortifruti";
    return "Outros"; }
  /** Emoji do item pro card visual (desenho da Su 15/12/2026: "Atum
      Solido emoji / Acucar refinado emoji", lista escaneavel). Mapa por
      item, reserva por categoria — nunca fica sem emoji. */
  public static String emojiItem(String nome,String categoria){
    return doCache(CACHE_EMOJI,(nome==null?"":nome)+"\u0001"+(categoria==null?"":categoria),
      ()->emojiItemSemCache(nome,categoria)); }
  static final String[][] MAPA_EMOJI={
      {"papel higienico","🧻"},{"papel toalha","🧻"},{"pasta de dente","🪥"},
      {"bloco sanitario","🚽"},{"sabao em po","🫧"},{"sabonete","🧼"},
      {"detergente","🧴"},{"amaciante","🧴"},{"desinfetante","🧴"},
      {"shampoo","🧴"},{"condicionador","🧴"},{"esponja","🧽"},
      {"atum","🐟"},{"peixe","🐟"},{"sardinha","🐟"},
      {"arroz","🍚"},{"feijao","🫘"},{"macarrao","🍝"},{"molho de tomate","🍅"},
      {"cafe","☕"},{"acucar","🥄"},{"bala","🍬"},{"oleo composto","🫒"},{"azeite","🫒"},{"oleo","🌻"},
      {"fuba","🌽"},{"farinha","🌾"},{"milho","🌽"},{"pipoca","🍿"},
      {"leite condensado","🥫"},{"creme de leite","🥛"},{"leite","🥛"},
      {"pao","🍞"},{"queijo","🧀"},{"requeijao","🧀"},{"margarina","🧈"},
      {"manteiga","🧈"},{"maionese","🫙"},{"sazon","🧂"},{"tempero","🧂"},
      {"sal","🧂"},{"vinagre","🍶"},{"suco","🧃"},{"tang","🧃"},
      {"batata palha","🍟"},{"cenoura","🥕"},{"batata","🥔"},
      {"cebola","🧅"},{"alho","🧄"},{"tomate","🍅"},{"banana","🍌"},
      {"maca","🍎"},{"laranja","🍊"},{"limao","🍋"},{"mamao","🍈"},
      {"abacaxi","🍍"},{"melancia","🍉"},{"cheiro verde","🌿"},{"alface","🥬"},{"couve","🥬"},
      {"bolacha","🍪"},{"biscoito","🍪"},{"chocolate","🍫"},
      {"ovo","🥚"},{"frango","🍗"},{"carne","🥩"},{"presunto","🍖"},
      {"bacon","🥓"},{"linguica","🍖"},{"salsicha","🍖"},{"iogurte","🥛"}};
  static String emojiItemSemCache(String nome,String categoria){
    String n=" "+semAcento(nome==null?"":nome)+" ";
    for(String[] par:MAPA_EMOJI)
      if(n.contains(" "+par[0]+" "))return par[1];
    String cat=categoria==null?"":categoria;
    if("Hortifruti".equals(cat))return "🥬";
    if("Frios".equals(cat))return "🧀";
    if("Limpeza e higiene".equals(cat))return "🧼";
    if("Mercearia".equals(cat))return "🛒";
    return "📦"; }
  public static String nomeComEmoji(String nome,String categoria){
    return emojiItem(nome,categoria)+" "+nome; }

  // ---------- QR do cupom (NFC-e) ----------
  /** Largura ideal da camera so pro QR (Su: QR cabia na tela mas
      demorava reconhecer no Moto G52). 1920 + TRY_HARDER em todo
      quadro era peso demais; ~1280 le QR de cupom com folga e o
      ZXing responde muito mais rapido. Cupom/etiqueta seguem em
      alta resolucao fora daqui. */
  public static int escolherLarguraCameraQr(int[] larguras){
    int melhor=1280,melhorNota=Integer.MAX_VALUE;
    if(larguras!=null)for(int w:larguras){
      if(w<640||w>1920)continue;
      int nota=Math.abs(w-1280)+(w>1600?900:0)+(w<1024?500:0);
      if(nota<melhorNota){ melhorNota=nota; melhor=w; } }
    return melhor; }
  /** Ordem enxuta das tentativas do QR: rapida (quadro inteiro,
      so QR, sem TRY_HARDER) manda; centro so as vezes; codigo de
      barras da chave e invertido sao raros; caprichada com
      TRY_HARDER so de vez em quando pra QR dificil. */
  public static String estrategiaLeituraQr(int tentativa){
    int m=((tentativa%9)+9)%9;
    if(m==1||m==5)return "centro";
    if(m==3)return "barras";
    if(m==6)return "invertido";
    if(m==8)return "caprichada";
    return "rapida"; }
  /** Mesma ordem, mas se ja passaram ~2s sem ler (mao balancando,
      QR dificil), a caprichada com TRY_HARDER entra 3x por ciclo
      em vez de 1 — ocupando parte das vagas da rapida, sem tirar
      centro/barras/invertido do ciclo. Antes dos 2s, identico. */
  public static String estrategiaLeituraQr(int tentativa,
      long decorridoMs){
    String base=estrategiaLeituraQr(tentativa);
    if(decorridoMs<2000||!"rapida".equals(base))return base;
    int m=((tentativa%9)+9)%9;
    return (m==0||m==4)?"caprichada":base; }
  /** Nitidez do centro do quadro Y (plano de luminancia): energia
      media do gradiente numa grade amostral barata da metade
      central, onde o QR fica no quadrado. Quadro borrado pelo
      balanco da mao tem gradiente fraco; nitido, forte. So compara
      quadros da mesma cena/camera — nao e medida absoluta. */
  public static double nitidezCentro(byte[] y,int largura,int altura,
      int stride){
    if(y==null||largura<16||altura<16||stride<largura)return 0;
    int x0=largura/4,x1=largura-x0,y0=altura/4,y1=altura-y0;
    int passo=Math.max(2,Math.min(largura,altura)/160);
    double soma=0; long n=0;
    for(int yy=y0;yy+passo<y1;yy+=passo){
      int linha=yy*stride,linhaBaixo=(yy+passo)*stride;
      if(linhaBaixo+x1>=y.length)break;
      for(int xx=x0;xx+passo<x1;xx+=passo){
        int v=y[linha+xx]&0xFF;
        int dx=v-(y[linha+xx+passo]&0xFF);
        int dy=v-(y[linhaBaixo+xx]&0xFF);
        soma+=dx*dx+dy*dy; n++; } }
    return n==0?0:soma/n; }
  /** Segurar a decodificacao esperando quadro menos borrado? So
      se este quadro esta muito abaixo da melhor nitidez recente
      (balanco) e ainda dentro do teto de espera — mao firme tem
      nitidez estavel e decodifica na hora, como sempre. */
  public static boolean segurarQuadroBorrado(double nitidez,
      double melhorRecente,long esperandoMs){
    return melhorRecente>0&&nitidez<0.45*melhorRecente
      &&esperandoMs<350; }
  /** Extrai a chave de 44 digitos de um conteudo de QR ou texto digitado. */
  public static String extrairChave(String texto){
    if(texto==null) return "";
    Matcher m=Pattern.compile("\\d{44}").matcher(texto.replaceAll("[^0-9]"," "));
    // primeiro tenta no texto cru (URL do QR), depois so digitos (chave digitada com espacos)
    Matcher cru=Pattern.compile("\\d{44}").matcher(texto);
    if(cru.find()) return cru.group();
    String digitos=texto.replaceAll("\\D","");
    return digitos.length()>=44?digitos.substring(0,44):"";
  }
  public static boolean chaveValida(String chave){
    if(chave==null||!chave.matches("\\d{44}")) return false;
    int soma=0,peso=2;
    for(int i=42;i>=0;i--){ soma+=(chave.charAt(i)-'0')*peso; peso=peso==9?2:peso+1; }
    int resto=soma%11; int dv=(resto==0||resto==1)?0:11-resto;
    return dv==(chave.charAt(43)-'0');
  }
  /** OCR da chave impressa (Su: "a camera podia identificar o QR
      code ou a chave"): acha a sequencia de 44 digitos no texto lido
      da foto, corrigindo confusoes classicas do OCR (O->0, l/I->1,
      S->5, B->8, Z->2, G->6) e so aceita se o digito verificador
      conferir. Se o DV nao fecha, tenta trocar UM digito por um
      vizinho confundivel (0/8/9/6, 1/7, 3/8/9, 5/6/8...) e so aceita
      se sobrar UMA candidata valida — nunca chuta chave. A chave nao
      e guardada: volta pra ela conferir e confirmar. */
  public static String extrairChaveOcr(String textoOcr){
    if(textoOcr==null)return "";
    String norm=textoOcr.toUpperCase(Locale.ROOT)
      .replace('O','0').replace('Q','0').replace('D','0')
      .replace('I','1').replace('L','1').replace('|','1')
      .replace('Z','2').replace('S','5').replace('G','6')
      .replace('B','8').replace('A','4');
    // candidatos: janelas de 44 digitos dentro de sequencias longas
    // (a chave impressa vem em grupos de 4, as vezes em 2 linhas)
    List<String> candidatos=new ArrayList<>();
    Matcher seq=Pattern.compile("[0-9][0-9 .\\-]{38,}[0-9]").matcher(norm);
    while(seq.find()){
      String digitos=seq.group().replaceAll("\\D","");
      for(int i=0;i+44<=digitos.length();i++)
        candidatos.add(digitos.substring(i,i+44));
    }
    String digitosTudo=norm.replaceAll("\\D","");
    if(digitosTudo.length()>=44&&candidatos.isEmpty())
      for(int i=0;i+44<=digitosTudo.length();i++)
        candidatos.add(digitosTudo.substring(i,i+44));
    for(String c:candidatos) if(chaveValida(c))return c;
    // DV nao fechou: uma troca confundivel, candidata unica
    String[][] vizinhos={{"0","8","9","6"},{"1","7"},{"2","7"},
      {"3","8","9","5"},{"4","9"},{"5","6","8","3"},{"6","5","8","0"},
      {"7","1"},{"8","3","9","6","0","5"},{"9","8","3","4","0"}};
    Set<String> validas=new LinkedHashSet<>();
    for(String c:candidatos){
      for(int i=0;i<44;i++){
        for(String v:vizinhos[c.charAt(i)-'0']){
          String t=c.substring(0,i)+v+c.substring(i+1);
          if(chaveValida(t))validas.add(t);
        }
      }
      if(validas.size()>1)return "";
    }
    return validas.size()==1?validas.iterator().next():"";
  }
  /** OCR do cupom impresso (Su: "mas sempre vai ser assim???" — nao:
      o app le sozinho as linhas "Desconto no item N - valor" da foto,
      sem depender de leitura manual da Muse). Devolve pares
      {numeroDoItem, centavos}, numero = posicao do item no cupom
      (1-based, mesma ordem dos itens da nota). Partes com sobreposicao
      repetem linhas: mesmo numero entra uma vez so. Linha de desconto
      TOTAL (sem "item N") nunca entra — nada de ratear. */
  public static List<long[]> extrairDescontosCupomOcr(String textoOcr){
    List<long[]> out=new ArrayList<>();
    if(textoOcr==null)return out;
    String t=semAcento(textoOcr).toLowerCase(Locale.ROOT);
    Matcher m=Pattern.compile(
      "desconto\\s*(?:no|do|na|n[oa])?\\s*item\\s*0*(\\d{1,3})\\b[^0-9]{0,14}?(\\d{1,4}[.,]\\d{2})")
      .matcher(t);
    Set<Long> vistos=new HashSet<>();
    while(m.find()){
      long numero=Long.parseLong(m.group(1));
      long centavos=centavosTexto(m.group(2));
      if(numero<=0||centavos<=0||!vistos.add(numero))continue;
      out.add(new long[]{numero,centavos});
    }
    return out;
  }
  /** Etiqueta da gondola lida por OCR (ideia do Mapew, jeito da Su).
      Etiqueta de atacadista (Assai) traz 2-3 valores: atacado,
      clube/cartao e varejo, e o que vale depende da QUANTIDADE
      (Su, 17/12/2026). Regras: captura cada preco com rotulo e
      quantidade minima quando a etiqueta diz; selecao automatica
      SO com regra de quantidade lida com seguranca (atacado a
      partir de N + varejo); clube/cartao nunca entra sozinho;
      sem regra segura, preco volta 0 e ela toca o valor que vai
      pagar na confirmacao — nunca assumir menor nem maior.
      Preco por kg/un e "de" (preco riscado) sao so referencia. */
  public static final class PrecoEtiqueta{
    public String rotulo=""; public long centavos=0; public int qtdMinima=0;
    PrecoEtiqueta(String r,long c,int q){rotulo=r;centavos=c;qtdMinima=q;}
    public String texto(){ return rotulo+" "+fmt(centavos)
      +(qtdMinima>1?" (a partir de "+qtdMinima+" un)":""); }
  }
  public static final class Etiqueta{
    public String nome="",marca="",unidade="un",tamanho="",sabor="",
      fragrancia="",aviso="",alternativas="",texto="";
    public long precoCentavos=0; public int qtd=1;
    public List<PrecoEtiqueta> precos=new ArrayList<>();
    /** Preco que vale pra esta quantidade, ou 0 se nao da pra
        decidir sem ela: so decide com regra de quantidade lida
        (atacado a partir de N + varejo). Clube continua como
        botao pra ela tocar, mas nao bloqueia a regra: 1 un vale
        varejo, N un vale atacado (print Su 17/12/2026). */
    public long precoParaQuantidade(int quantidade){
      if(precos.size()==1)return precos.get(0).centavos;
      PrecoEtiqueta atacado=null,varejo=null;
      for(PrecoEtiqueta pr:precos){
        if(pr.rotulo.equals("atacado")&&pr.qtdMinima>1)atacado=pr;
        else if(pr.rotulo.equals("varejo"))varejo=pr; }
      if(atacado==null||varejo==null)return 0;
      return quantidade>=atacado.qtdMinima
        ?atacado.centavos:varejo.centavos; }
    /** Serializa p/ confirmacao/foto: rotulo|centavos|qtdMinima;... */
    public String precosSerializados(){
      List<String> partes=new ArrayList<>();
      for(PrecoEtiqueta pr:precos)
        partes.add(pr.rotulo+"|"+pr.centavos+"|"+pr.qtdMinima);
      return String.join(";",partes); }
  }
  public static List<PrecoEtiqueta> precosEtiquetaDe(String serial){
    List<PrecoEtiqueta> out=new ArrayList<>();
    if(serial==null)return out;
    for(String parte:serial.split(";")){
      String[] c=parte.split("\\|");
      if(c.length<2)continue;
      try{ long cent=Long.parseLong(c[1].trim());
        int q=c.length>2?Integer.parseInt(c[2].trim()):0;
        if(cent>0)out.add(new PrecoEtiqueta(c[0].trim(),cent,q));
      }catch(Exception e){} }
    return out; }
  static int qtdMinimaEtiqueta(String linha){
    Matcher m=Pattern.compile(
      "(?:a partir de|comprando|minimo de|qtd\\.?\\s*min\\.?|leve)"
      +"\\s*(\\d{1,2})\\s*(?:un|und|unidades?|ou mais)?\\b").matcher(linha);
    if(m.find()&&(linha.contains("a partir")||linha.contains("comprando")
        ||linha.contains("min")||linha.contains("ou mais")))
      return Math.max(2,Integer.parseInt(m.group(1)));
    m=Pattern.compile("\\b(\\d{1,2})\\s*(?:un|und|unidades?)\\s+ou mais\\b")
      .matcher(linha);
    if(m.find())return Math.max(2,Integer.parseInt(m.group(1)));
    return 0; }
  static List<String> rotulosEtiqueta(String linha){
    // rotulos na ordem em que aparecem na linha (etiqueta Assai:
    // cabecalho "ATACADO VAREJO" e os valores embaixo, na ordem)
    List<String[]> achados=new ArrayList<>();
    String[][] mapa={{"atacado","atacado"},{"atacao","atacado"},
      {"varejo","varejo"},{"vareio","varejo"},
      {"cartao","cartão/clube"},{"clube","cartão/clube"},
      {"ciube","cartão/clube"},{"fidelidade","cartão/clube"}};
    for(String[] par:mapa){
      int i=linha.indexOf(par[0]);
      if(i>=0)achados.add(new String[]{String.valueOf(i),par[1]}); }
    Collections.sort(achados,(a,b)->
      Integer.compare(Integer.parseInt(a[0]),Integer.parseInt(b[0])));
    List<String> out=new ArrayList<>();
    for(String[] a:achados)if(!out.contains(a[1]))out.add(a[1]);
    return out; }
  static String limparLinhaEtiqueta(String linhaBruta){
    return linhaBruta.replaceAll("(?i)r\\$\\s*\\d{1,4}\\s*[.,]\\s*\\d{2}"," ")
      .replaceAll("\\d{1,4}\\s*[.,]\\s*\\d{2}"," ")
      .replaceAll("\\b\\d{6,}\\b"," ")
      .replaceAll("[^\\p{L}\\p{N} /,.-]"," ")
      .replaceAll("\\s+"," ").trim(); }
  static String normalizarOcrEtiqueta(String texto){
    if(texto==null)return "";
    return texto.replaceAll("\\bMOI+DO\\b","MOIDO")
      .replaceAll("\\bMoi+do\\b","Moido")
      .replaceAll("\\bmoi+do\\b","moido")
      .replaceAll("\\bMOI+DA\\b","MOIDA")
      .replaceAll("\\bMoi+da\\b","Moida")
      .replaceAll("\\bmoi+da\\b","moida")
      .replaceAll("\\bTORADO\\b","TORRADO")
      .replaceAll("\\bTorado\\b","Torrado")
      .replaceAll("\\btorado\\b","torrado")
      .replaceAll("\\bTORADA\\b","TORRADA")
      .replaceAll("\\bTorada\\b","Torrada")
      .replaceAll("\\btorada\\b","torrada"); }
  static int ordemRotuloEtiqueta(String rotulo){
    if("atacado".equals(rotulo))return 0;
    if(rotulo!=null&&(rotulo.contains("clube")
        ||rotulo.contains("cartão")))return 1;
    if("varejo".equals(rotulo))return 2;
    return 3; }
  /** Tres valores de atacadista com rotulo faltando no OCR: se a
      ordem de valor bate com atacado <= clube <= varejo e ha
      ancora (rotulo conhecido ou regra a partir de N), completa
      os rotulos que o OCR perdeu. Sem ancora nao inventa. */
  static void completarRotulosEtiqueta(Etiqueta e,
      boolean temAncora){
    if(e==null||e.precos.size()!=3)return;
    List<PrecoEtiqueta> porValor=new ArrayList<>(e.precos);
    Collections.sort(porValor,(a,b)->
      Long.compare(a.centavos,b.centavos));
    String[] ordem={"atacado","cartão/clube","varejo"};
    boolean ancora=temAncora;
    for(int i=0;i<3;i++){
      String r=porValor.get(i).rotulo;
      if(ordemRotuloEtiqueta(r)<3){
        ancora=true;
        if(ordemRotuloEtiqueta(r)!=i)return; } }
    if(!ancora)return;
    int qtdMin=0;
    for(PrecoEtiqueta pr:e.precos)qtdMin=Math.max(qtdMin,pr.qtdMinima);
    for(int i=0;i<3;i++){
      porValor.get(i).rotulo=ordem[i];
      porValor.get(i).qtdMinima=i==0?qtdMin:0; }
    Collections.sort(e.precos,(a,b)->Integer.compare(
      ordemRotuloEtiqueta(a.rotulo),ordemRotuloEtiqueta(b.rotulo))); }
  /** OCR da borda da coluna vira "1" na frente do preco
      ("|13,78" -> R$ 113,78, print Su 17/12/2026) e os rotulos
      podem casar trocados (clube 13,98 / varejo 113,78).
      Saneia: preco absurdo perto de vizinhos parecidos perde o
      "1" da borda; com os 3 rotulos de atacadista, o trio que
      respeita atacado <= clube <= varejo vence. */
  static void sanearPrecosEtiqueta(Etiqueta e){
    if(e==null||e.precos.size()<2)return;
    for(PrecoEtiqueta pr:e.precos){
      List<Long> outros=new ArrayList<>();
      for(PrecoEtiqueta o:e.precos)if(o!=pr)outros.add(o.centavos);
      Collections.sort(outros);
      long mediana=outros.get(outros.size()/2);
      long semBorda=pr.centavos%10000;
      if(mediana>0&&pr.centavos>mediana*3&&semBorda>0
          &&semBorda>=mediana/2&&semBorda<=mediana*3/2)
        pr.centavos=semBorda; }
    // duplicado exato rotulo+valor sai
    List<PrecoEtiqueta> limpos=new ArrayList<>();
    for(PrecoEtiqueta pr:e.precos){
      boolean dup=false;
      for(PrecoEtiqueta ja:limpos)
        if(ja.rotulo.equals(pr.rotulo)&&ja.centavos==pr.centavos){
          ja.qtdMinima=Math.max(ja.qtdMinima,pr.qtdMinima); dup=true; }
      if(!dup)limpos.add(pr); }
    e.precos=limpos;
    List<PrecoEtiqueta> atacados=new ArrayList<>(),
      clubes=new ArrayList<>(),varejos=new ArrayList<>();
    for(PrecoEtiqueta pr:e.precos){
      if(pr.rotulo.equals("atacado"))atacados.add(pr);
      else if(pr.rotulo.contains("clube")
          ||pr.rotulo.contains("cartão"))clubes.add(pr);
      else if(pr.rotulo.equals("varejo"))varejos.add(pr); }
    if(atacados.isEmpty()||clubes.isEmpty()||varejos.isEmpty())return;
    PrecoEtiqueta[] melhor=null; long melhorNota=Long.MAX_VALUE;
    for(PrecoEtiqueta a:atacados)for(PrecoEtiqueta c:clubes)
      for(PrecoEtiqueta v:varejos){
        if(a.centavos==c.centavos||c.centavos==v.centavos
            ||a.centavos==v.centavos)continue;
        long nota=Math.abs(c.centavos-a.centavos)
          +Math.abs(v.centavos-c.centavos);
        if(!(a.centavos<=c.centavos&&c.centavos<=v.centavos))
          nota+=1000000;
        if(v.centavos>a.centavos*3)nota+=1000000;
        if(a.qtdMinima>1)nota-=50;
        if(nota<melhorNota){ melhorNota=nota;
          melhor=new PrecoEtiqueta[]{a,c,v}; } }
    if(melhor==null)return;
    int qtdMin=0;
    for(PrecoEtiqueta pr:e.precos)
      qtdMin=Math.max(qtdMin,pr.qtdMinima);
    // valores certos com rotulo trocado: reordena pelos valores
    long[] vals={melhor[0].centavos,melhor[1].centavos,
      melhor[2].centavos};
    Arrays.sort(vals);
    e.precos=new ArrayList<>(Arrays.asList(
      new PrecoEtiqueta("atacado",vals[0],qtdMin),
      new PrecoEtiqueta("cartão/clube",vals[1],0),
      new PrecoEtiqueta("varejo",vals[2],0))); }
  static void fecharEtiqueta(Etiqueta e){
    if(e==null)return;
    Collections.sort(e.precos,(a,b)->Integer.compare(
      ordemRotuloEtiqueta(a.rotulo),ordemRotuloEtiqueta(b.rotulo)));
    e.precoCentavos=e.precoParaQuantidade(e.qtd);
    if(e.precos.size()>1&&e.precoCentavos==0)
      e.aviso="A etiqueta tem mais de um preço — toca no valor que "
        +"você vai pagar (depende da quantidade).";
    else if(e.precos.size()>1)e.aviso="";
    else if(e.precos.isEmpty()&&e.aviso.isEmpty())
      e.aviso="Não li o preço — digita o preço da gôndola."; }
  /** Nome da etiqueta que e so marca+descritor+tamanho
      ("BOM JESUS TRADICIONAL 500g"): nao e tipo de produto,
      nao pode virar o item (print Su v2.26). */
  static boolean nomeEtiquetaSoMarca(String nome,String marca){
    List<String> toks=tokensTipo(nome);
    if(toks.isEmpty())return false;
    List<String> marcaToks=tokensTipo(marcaPadrao(marca==null?"":marca));
    List<String> resto=new ArrayList<>();
    for(int i=0;i<toks.size();i++){
      if(!marcaToks.isEmpty()&&i+marcaToks.size()<=toks.size()
          &&toks.subList(i,i+marcaToks.size()).equals(marcaToks)){
        i+=marcaToks.size()-1; continue; }
      String t=toks.get(i);
      if(tokenTamanho(t)||DESCRITORES_GENERICOS.contains(t)
          ||t.equals("e")||t.equals("de")||t.equals("com"))continue;
      if(MARCAS.containsKey(t))continue;
      resto.add(t); }
    return resto.isEmpty(); }
  /** Tipo filtrado da etiqueta: descritor de cafe (cafe/torrado/
      moido) vira Cafe; marca de cafe conhecida + tradicional/
      torrado/moido tambem ("BOM JESUS TRADICIONAL 500g" ->
      Cafe, marca Bom Jesus, tamanho 500 g separados). Nome so
      marca sem descritor volta vazio pra tentar outra passada
      do OCR / ela digitar, nunca a marca como item. */
  static String nomeEtiquetaFiltrado(String candidato,String marca,
      String textoTodo){
    List<String> toks=tokensTipo(candidato);
    String tudo=" "+semAcento((candidato==null?"":candidato)+" "
      +(textoTodo==null?"":textoTodo)).replaceAll("[^a-z0-9 ]"," ")
      .replaceAll("\\s+"," ")+" ";
    boolean descritorCafe=toks.contains("cafe")||toks.contains("torrado")
      ||toks.contains("torrada")||toks.contains("moido")
      ||toks.contains("moida");
    if(descritorCafe)return "Café";
    if(nomeEtiquetaSoMarca(candidato,marca)){
      String m=semAcento(marcaPadrao(marca==null?"":marca));
      boolean marcaCafe=m.equals("bom jesus")||m.equals("caboclo")
        ||m.equals("melitta")||m.equals("pilao")
        ||m.equals("3 coracoes");
      boolean tradicional=tudo.contains(" tradicional ")
        ||tudo.contains(" torrado ")||tudo.contains(" moido ");
      if(tudo.contains(" cafe ")||(marcaCafe&&tradicional))
        return "Café";
      return ""; }
    return tipoProduto(candidato,marca); }
  /** Leitura completa o bastante pra nao gastar mais OCR:
      nome+marca e os 3 precos rotulados com regra de quantidade. */
  public static boolean etiquetaCompleta(Etiqueta e){
    if(e==null||e.nome.isEmpty()||e.marca.isEmpty()
        ||nomeEtiquetaSoMarca(e.nome,e.marca)
        ||e.precos.size()<3)return false;
    boolean atacado=false,clube=false,varejo=false;
    for(PrecoEtiqueta pr:e.precos){
      if(pr.rotulo.equals("atacado")&&pr.qtdMinima>1)atacado=true;
      if(pr.rotulo.contains("clube")||pr.rotulo.contains("cartão"))
        clube=true;
      if(pr.rotulo.equals("varejo"))varejo=true; }
    return atacado&&clube&&varejo; }
  /** Camera da etiqueta le sozinha (Su 17/12/2026: nao le se nao
      tocar em Ler etiqueta): candidata a abrir a confirmacao
      quando nome limpo + pelo menos um preco vieram do OCR.
      A estabilidade entre quadros e conferida pela assinatura. */
  public static boolean etiquetaProntaAutomatica(Etiqueta e){
    if(e==null||e.nome.isEmpty()||nomeEtiquetaSoMarca(e.nome,e.marca)
        ||e.precos.isEmpty())return false;
    for(PrecoEtiqueta pr:e.precos)if(pr.centavos<=0)return false;
    return true; }
  /** Assinatura estavel da leitura automatica: mesmo nome, marca,
      tamanho e mesmos precos rotulados em dois quadros seguidos
      = etiqueta parada na frente da camera, pode confirmar. */
  public static String assinaturaEtiqueta(Etiqueta e){
    if(!etiquetaProntaAutomatica(e))return "";
    List<PrecoEtiqueta> precos=new ArrayList<>(e.precos);
    Collections.sort(precos,(a,b)->Integer.compare(
      ordemRotuloEtiqueta(a.rotulo),ordemRotuloEtiqueta(b.rotulo)));
    StringBuilder s=new StringBuilder();
    s.append(semAcento(e.nome)).append('|')
      .append(semAcento(e.marca)).append('|')
      .append(semAcento(e.tamanho)).append('|')
      .append(semAcento(e.sabor)).append('|')
      .append(semAcento(e.fragrancia));
    for(PrecoEtiqueta pr:precos)s.append('|')
      .append(semAcento(pr.rotulo)).append(':').append(pr.centavos)
      .append(':').append(pr.qtdMinima);
    return s.toString(); }
  /** Confirmacao automatica sem gastar 33s (video Su v2.28):
      leitura completa (3 precos rotulados) confirma na hora;
      preco unico sem rotulo de atacadista confirma com 2
      leituras iguais; rotulo visto mas preco faltando espera
      as proximas passadas (etapasEsgotadas libera o melhor). */
  public static boolean etiquetaConfirmarAutomatica(Etiqueta e,
      int repeticoes,boolean etapasEsgotadas){
    if(!etiquetaProntaAutomatica(e))return false;
    if(etiquetaCompleta(e))return true;
    boolean rotulado=false;
    for(PrecoEtiqueta pr:e.precos)
      if(ordemRotuloEtiqueta(pr.rotulo)<3)rotulado=true;
    if(!rotulado)return repeticoes>=2;
    return etapasEsgotadas; }
  /** Aviso vermelho da confirmacao: "toca no valor" so aparece
      enquanto nenhum preco esta escolhido. Print Su v2.27: qtd 4
      com atacado ja selecionado e o aviso velho fragmentado no
      topo do modal, cortado. Preco escolhido = aviso some. */
  public static boolean avisoEtiquetaVisivel(String aviso,
      List<PrecoEtiqueta> precos,long precoEscolhido){
    if(aviso==null||aviso.trim().isEmpty())return false;
    if(precoEscolhido>0&&precos!=null&&precos.size()>1
        &&semAcento(aviso).contains("toca no valor"))return false;
    return true; }
  /** Junta passadas de OCR da MESMA etiqueta (faixa, quadro,
      colunas): a faixa pode ler so o varejo e as colunas leem
      atacado/clube. Nome/marca da melhor leitura; precos unidos
      por rotulo, sem duplicar valor. */
  public static Etiqueta mesclarEtiquetas(List<Etiqueta> leituras){
    Etiqueta out=new Etiqueta();
    if(leituras==null||leituras.isEmpty())return out;
    Etiqueta melhor=null;
    for(Etiqueta e:leituras)if(e!=null&&(melhor==null
        ||pontuacaoEtiqueta(e)>pontuacaoEtiqueta(melhor)))melhor=e;
    if(melhor==null)return out;
    out.nome=melhor.nome; out.marca=melhor.marca;
    out.tamanho=melhor.tamanho; out.sabor=melhor.sabor;
    out.fragrancia=melhor.fragrancia; out.qtd=melhor.qtd;
    out.alternativas=melhor.alternativas; out.texto=melhor.texto;
    String textos="";
    for(Etiqueta e:leituras){
      if(e==null)continue;
      textos+=" "+e.texto;
      if(!e.nome.isEmpty()&&(out.nome.isEmpty()
          ||nomeEtiquetaSoMarca(out.nome,out.marca))
          &&!nomeEtiquetaSoMarca(e.nome,e.marca)){
        out.nome=e.nome;
        if(out.marca.isEmpty())out.marca=e.marca;
        if(out.tamanho.isEmpty())out.tamanho=e.tamanho; }
      if(out.nome.isEmpty())out.nome=e.nome;
      if(out.marca.isEmpty())out.marca=e.marca;
      if(out.tamanho.isEmpty())out.tamanho=e.tamanho;
      if(out.sabor.isEmpty())out.sabor=e.sabor;
      if(out.fragrancia.isEmpty())out.fragrancia=e.fragrancia;
      if(out.alternativas.isEmpty())out.alternativas=e.alternativas;
      for(PrecoEtiqueta pr:e.precos){
        PrecoEtiqueta mesmoValor=null,mesmoRotulo=null;
        for(PrecoEtiqueta ja:out.precos){
          if(ja.centavos==pr.centavos)mesmoValor=ja;
          if(ja.rotulo.equals(pr.rotulo)
              &&ordemRotuloEtiqueta(pr.rotulo)<3)mesmoRotulo=ja; }
        if(mesmoValor!=null){
          if(ordemRotuloEtiqueta(pr.rotulo)
              <ordemRotuloEtiqueta(mesmoValor.rotulo))
            mesmoValor.rotulo=pr.rotulo;
          mesmoValor.qtdMinima=Math.max(
            mesmoValor.qtdMinima,pr.qtdMinima);
        }else if(mesmoRotulo==null
            ||ordemRotuloEtiqueta(pr.rotulo)<3){
          // mesmo rotulo com valor diferente entre passadas:
          // guarda os dois, sanearPrecosEtiqueta escolhe o trio
          // coerente (clube 13,98 x 13,78 — print Su 17/12/2026)
          out.precos.add(new PrecoEtiqueta(
            pr.rotulo,pr.centavos,pr.qtdMinima));
        }else{
          mesmoRotulo.qtdMinima=Math.max(
            mesmoRotulo.qtdMinima,pr.qtdMinima); } } }
    boolean ancora=false;
    for(PrecoEtiqueta pr:out.precos)
      if(ordemRotuloEtiqueta(pr.rotulo)<3||pr.qtdMinima>1)ancora=true;
    sanearPrecosEtiqueta(out);
    completarRotulosEtiqueta(out,ancora);
    fecharEtiqueta(out);
    out.nome=nomeEtiquetaFiltrado(out.nome,out.marca,textos);
    if(out.nome.isEmpty())out.aviso=(out.aviso.isEmpty()?""
      :out.aviso+" ")+"Não li o nome — digita o item.";
    return out; }
  /** Qual leitura da etiqueta presta mais (faixa da moldura x
      quadro inteiro): precos e nome/marca/tamanho contam. */
  public static int pontuacaoEtiqueta(Etiqueta e){
    if(e==null)return -1;
    int rotulados=0;
    for(PrecoEtiqueta pr:e.precos)
      if(ordemRotuloEtiqueta(pr.rotulo)<3)rotulados++;
    return e.precos.size()*10+rotulados*4
      +(e.nome.isEmpty()||nomeEtiquetaSoMarca(e.nome,e.marca)?0:8)
      +(e.marca.isEmpty()?0:5)+(e.tamanho.isEmpty()?0:3)
      +(e.precoCentavos>0?2:0); }
  public static Etiqueta interpretarEtiquetaOcr(String textoOcr){
    Etiqueta e=new Etiqueta();
    e.texto=normalizarOcrEtiqueta(textoOcr==null?"":textoOcr.trim());
    if(e.texto.isEmpty()){ e.aviso="Não li a etiqueta — digita item e preço."; return e; }
    String[] linhas=e.texto.split("\\r?\\n");
    List<String> alternativas=new ArrayList<>();
    List<String> rotulosPendentes=new ArrayList<>();
    List<String> rotulosVistos=new ArrayList<>();
    int qtdMinimaPendente=0,qtdMinimaVista=0;
    Pattern preco=Pattern.compile(
      "(?:r\\$\\s*)?(\\d{1,4})\\s*[.,]\\s*(\\d{2})\\b");
    Pattern precoSeparado=Pattern.compile(
      "r\\$\\s*(\\d{1,4})\\s+(\\d{2})\\b");
    int primeiraLinhaPreco=-1,ultimaLinhaPreco=-1;
    for(int li=0;li<linhas.length;li++){
      String linhaBruta=linhas[li];
      String linha=semAcento(linhaBruta).toLowerCase(Locale.ROOT)
        .replace('|','1').replaceAll("\\s+"," ").trim();
      if(linha.isEmpty())continue;
      boolean porUnidade=linha.contains("/kg")||linha.contains("por kg")
        ||linha.contains("/un")||linha.contains("preco unit")
        ||linha.contains("valor unit")||linha.contains("preco por");
      boolean riscado=linha.startsWith("de ")||linha.contains(" de r$");
      List<String> rotulos=rotulosEtiqueta(linha);
      for(String r:rotulos)if(!rotulosVistos.contains(r))
        rotulosVistos.add(r);
      int qtdMin=qtdMinimaEtiqueta(linha);
      if(qtdMin>0)qtdMinimaVista=Math.max(qtdMinimaVista,qtdMin);
      List<Long> valores=new ArrayList<>();
      Matcher m=preco.matcher(linha);
      while(m.find()){
        long cent=Long.parseLong(m.group(1))*100+Long.parseLong(m.group(2));
        if(cent>0&&cent<=200000)valores.add(cent); }
      if(valores.isEmpty()){
        // preco grande da etiqueta: OCR troca a virgula por espaco
        // ("13 48 13 78 13 98"), com ou sem R$
        Matcher ms=Pattern.compile(
          "\\b(\\d{1,3})\\s+(\\d{2})\\b").matcher(linha);
        while(ms.find()){
          long cent=Long.parseLong(ms.group(1))*100
            +Long.parseLong(ms.group(2));
          if(cent>0&&cent<=200000)valores.add(cent); } }
      if(!valores.isEmpty()||!rotulos.isEmpty()){
        if(primeiraLinhaPreco<0)primeiraLinhaPreco=li;
        ultimaLinhaPreco=li; }
      if(valores.isEmpty()){
        // cabecalho de rotulos/regra: vale pra linha de valores abaixo
        for(String r:rotulos)if(!rotulosPendentes.contains(r))
          rotulosPendentes.add(r);
        if(qtdMin>0)qtdMinimaPendente=qtdMin;
        continue; }
      if(porUnidade||riscado){
        for(Long v:valores)alternativas.add(fmt(v)
          +(porUnidade?" por unidade/kg":" (preço riscado)"));
        continue; }
      List<String> usar=rotulos.isEmpty()?rotulosPendentes:rotulos;
      int qtdUsar=qtdMin>0?qtdMin:qtdMinimaPendente;
      for(int i=0;i<valores.size();i++){
        long cent=valores.get(i);
        String rotulo;
        if(usar.size()==valores.size())rotulo=usar.get(i);
        else if(usar.size()==1)rotulo=usar.get(0);
        else if(linha.contains("por:")||linha.startsWith("por "))
          rotulo="varejo";
        else rotulo="valor lido";
        int qm=rotulo.equals("atacado")?qtdUsar:0;
        boolean existe=false;
        for(PrecoEtiqueta pr:e.precos)
          if(pr.rotulo.equals(rotulo)&&pr.centavos==cent){
            existe=true; if(qm>pr.qtdMinima)pr.qtdMinima=qm; }
        if(!existe)e.precos.add(new PrecoEtiqueta(rotulo,cent,qm)); }
      rotulosPendentes=new ArrayList<>(); qtdMinimaPendente=0;
    }
    // quantidade so quando a etiqueta diz ("leve 3", "qtd 2")
    String tudo=semAcento(e.texto).toLowerCase(Locale.ROOT);
    Matcher mq=Pattern.compile(
      "\\b(?:leve|qtd|quantidade)\\s*(\\d{1,2})\\b").matcher(tudo);
    if(mq.find())e.qtd=Math.max(1,Math.min(99,Integer.parseInt(mq.group(1))));
    sanearPrecosEtiqueta(e);
    completarRotulosEtiqueta(e,rotulosVistos.size()>=2
      ||qtdMinimaVista>0||tudo.contains("a partir de"));
    if(qtdMinimaVista>0)for(PrecoEtiqueta pr:e.precos)
      if(pr.rotulo.equals("atacado")&&pr.qtdMinima==0)
        pr.qtdMinima=qtdMinimaVista;
    fecharEtiqueta(e);
    if(e.precos.isEmpty()&&!alternativas.isEmpty())
      e.aviso="Só li preço por kg ou riscado — digita o preço da gôndola.";
    e.alternativas=String.join(" · ",new LinkedHashSet<>(alternativas));
    // nome: perto do bloco de precos (etiqueta pequena no monitor
    // pegou aba do navegador como item — Su, video 17/12/2026).
    // Janela de 5 linhas acima do 1o preco ate o ultimo preco;
    // fora dela so se nao houver preco. Par de linhas vizinhas
    // junta ("CAFE TORRADO E MOIDO" + "BOM JESUS ... 500g").
    int deLinha=primeiraLinhaPreco<0?0
      :Math.max(0,primeiraLinhaPreco-5);
    int ateLinha=ultimaLinhaPreco<0?linhas.length-1:ultimaLinhaPreco;
    List<String> candidatas=new ArrayList<>();
    for(int li=deLinha;li<=ateLinha&&li<linhas.length;li++){
      String limpa=limparLinhaEtiqueta(linhas[li]);
      if(!limpa.isEmpty())candidatas.add(limpa);
      if(li+1<=ateLinha&&li+1<linhas.length){
        String junta=(limpa+" "+limparLinhaEtiqueta(linhas[li+1])).trim();
        if(junta.length()>limpa.length())candidatas.add(junta); } }
    String melhor=""; int melhorNota=Integer.MIN_VALUE;
    for(String limpa:candidatas){
      String chave=semAcento(limpa).toLowerCase(Locale.ROOT);
      if(chave.length()<3||!chave.matches(".*[a-z].*"))continue;
      if(chave.contains("atacado")||chave.contains("varejo")
          ||chave.contains("cartao")||chave.contains("clube")
          ||chave.contains("preco")||chave.contains("oferta")
          ||chave.contains("promocao")||chave.contains("validade")
          ||chave.contains("por kg")||chave.contains("economize")
          ||chave.contains("a partir")||chave.contains("etiqueta")
          ||chave.contains("unidade"))
        continue;
      int nota=Math.min(30,limpa.length())
        +(marcaNoNome(limpa).isEmpty()?0:30)
        +(tamanhoConhecido(tamanhoEmbalagem(limpa))?20:0);
      if(chave.contains("cafe")||chave.contains("torrado")
          ||chave.contains("moido"))nota+=25;
      if(nomeEtiquetaSoMarca(limpa,marcaNoNome(limpa)))nota-=45;
      // etiqueta escreve nome em caixa alta; aba do navegador nao
      int letras=0,maiusculas=0;
      for(char c:limpa.toCharArray())if(Character.isLetter(c)){
        letras++; if(Character.isUpperCase(c))maiusculas++; }
      if(letras>0&&maiusculas*10>=letras*7)nota+=15;
      // lixo de tela: barra, dominio, cpu, fragmentos curtos
      if(limpa.contains("/"))nota-=40;
      if(chave.contains("cpu")||chave.contains("http")
          ||chave.contains(".com")||chave.contains("www"))nota-=60;
      String[] palavras=chave.split("\\s+");
      int curtas=0; for(String w:palavras)if(w.length()<=3)curtas++;
      if(palavras.length>=4&&curtas*2>=palavras.length)nota-=20;
      if(nota>melhorNota){ melhorNota=nota; melhor=limpa; }
    }
    if(!melhor.isEmpty()&&melhorNota>0){
      e.marca=marcaNoNome(melhor);
      e.nome=nomeEtiquetaFiltrado(melhor,e.marca,e.texto);
      e.sabor=saborProduto(melhor,e.marca);
      if(ehPerfumado(melhor,e.marca))e.fragrancia=fragranciaProduto(melhor,e.marca);
      String[] tam=tamanhoEmbalagem(melhor);
      if(tamanhoConhecido(tam))e.tamanho=tam[2];
    }
    if(e.nome.isEmpty()&&e.aviso.isEmpty())
      e.aviso="Não li o nome — digita o item.";
    else if(e.nome.isEmpty())
      e.aviso+=" Digita o item também.";
    return e;
  }
  /** Chave em grupos de 4 pra ela conferir na tela. */
  public static String chaveAgrupada(String chave){
    if(chave==null)return "";
    return chave.replaceAll("(.{4})(?=.)","$1 ").trim();
  }
  static final Set<String> PARADAS=new HashSet<>(Arrays.asList(
    "de","da","do","das","dos","com","sem","kg","g","gr","ml","l","un","und","pct","pacote",
    "caixa","lata","garrafa","saco","pote","vidro","tipo","sabor"));
  static Set<String> tokensNome(String nome){
    Set<String> out=new HashSet<>();
    for(String t:semAcento(nome).replaceAll("[^a-z0-9 ]"," ").split("\\s+")){
      if(t.length()<3||PARADAS.contains(t)||t.matches("\\d+.*")) continue;
      out.add(t);
    }
    return out;
  }
  /** Item da nota casa com item da lista? (ex.: "FEIJAO CARIOCA 1KG" x "Feijao") */
  public static boolean casaComLista(String nomeNota,String nomeLista){
    Set<String> nota=tokensNome(nomeNota), lista=tokensNome(nomeLista);
    if(nota.isEmpty()||lista.isEmpty()) return false;
    if(nota.containsAll(lista)||lista.containsAll(nota)) return true;
    // primeiro token da lista presente na nota e pelo menos metade dos tokens
    int comuns=0; for(String t:lista) if(nota.contains(t)) comuns++;
    return comuns>=1 && comuns*2>=lista.size();
  }
  /** Nome da nota em caixa alta -> nome legivel ("FEIJAO CARIOCA 1KG" -> "Feijao carioca 1kg"). */
  public static String nomeBonitoNota(String nome){
    // nota vem em CAIXA ALTA: baixa tudo e aplica o padrao de nome
    return nomePadrao(nome.trim().toLowerCase(Locale.ROOT));
  }
  /** Abreviacao de nota -> palavra inteira, sem inventar o que nao diz:
      bisc->biscoito, mantei->manteiga, argent->argentino, pad->padaria,
      vit->vitaminas, mor/pe/b->morango/pesego/banana, kg/g/ml de embalagem sai. */
  public static String expandirAbreviacoesNota(String descricao){
    String d=" "+semAcento(descricao==null?"":descricao)
      .replaceAll("[^a-z0-9/ ]"," ").replaceAll("\\s+"," ").trim()+" ";
    String[][] abrev={{" bisc "," biscoito "},{" bolacha "," bolacha "},
      {" mantei "," manteiga "},{" manteig "," manteiga "},
      {" argent "," argentino "},{" pad "," padaria "},
      {" vit "," vitaminas "},{" mor/pe/b "," morango/pêssego/banana "},
      {" morango/pe/b "," morango/pêssego/banana "},
      {" choc "," chocolate "},{" refri "," refrigerante "},
      {" deterg "," detergente "},{" amac "," amaciante "},
      {" marg "," margarina "},{" req "," requeijão "},{" feij "," feijão "},
      {" mac "," macarrão "},{" tom "," tomate "},{" hig "," higiênico "},
      {" sbt "," sabonete "},{" det "," detergente "},{" ol "," óleo "},
      {" ac "," açúcar "},{" lt "," leite "},{" cr "," creme "},
      {" blo "," bloco "},{" parm "," parmesão "},{" pao "," pão "}};
    for(String[] a:abrev) d=d.replace(a[0],a[1]);
    d=d.replaceAll("\\b\\d+(kg|g|ml|l|un)?\\b"," ")
       .replaceAll("\\b(kg|kgs|gr|un|pc|pct)\\b"," ")
       .replaceAll("\\s+"," ").trim();
    return d; }
  /** Nome limpo de exibicao a partir da descricao crua da nota. */
  public static String nomeLimpoNota(String descricao){
    String[] im=itemMarcaDaNota(descricao);
    return nomeComMarca(im[0],im[1]); }
  /** Peso legivel: 182 -> "0,182 kg", 439 -> "0,439 kg", 1500 -> "1,500 kg". */
  public static String fmtPesoKg(int gramas){
    return String.format(Locale.ROOT,"%.3f",gramas/1000.0).replace(".",",")+" kg"; }
  /** Peso em casa do jeito que ela fala: 390 -> "390 g", 1500 -> "1,500 kg". */
  public static String fmtPesoGramas(int gramas){
    return gramas<1000?gramas+" g":fmtPesoKg(gramas); }

  // ---------- QR do cupom: consulta SEFAZ robusta (defeito 15/12) ----------
  /** Ordem das tentativas (travamento 15/12 v1.19: Worker primeiro so
      queimava tempo - a SEFAZ-SP recusa datacenter - e a Su via
      "tentativas" sem sair do lugar): 1) a URL ORIGINAL do QR, do jeito
      que veio impressa, direto do celular (foi o que funcionou na v1.17
      e na compra do Ulisses); 2) variantes com os parametros originais
      (versao 2 traz hash do CSC: descartar e reconstruir |3|1 pode fazer
      a SEFAZ recusar), pipe codificado (%7C) como navegador; 3) variantes
      so com a chave. Worker NAO entra na fila para nota de SP. */
  public static List<String> urlsConsultaQr(String conteudo,String chave){
    String base="https://www.nfce.fazenda.sp.gov.br";
    List<String> urls=new ArrayList<>();
    if(conteudo!=null){
      String original=conteudo.trim();
      if(original.toLowerCase(Locale.ROOT).startsWith("http")
          &&original.contains(chave))urls.add(original); }
    String pOriginal="";
    if(conteudo!=null){
      Matcher m=Pattern.compile("[?&]p=([^&\\s]+)").matcher(conteudo);
      if(m.find()){ pOriginal=m.group(1);
        try{ pOriginal=java.net.URLDecoder.decode(pOriginal,"UTF-8"); }
        catch(Exception e){} } }
    java.util.function.Consumer<String> add=u->{ if(u!=null&&!urls.contains(u))urls.add(u); };
    java.util.function.Function<String,String> cod=p->{
      try{ return java.net.URLEncoder.encode(p,"UTF-8"); }catch(Exception e){ return p; } };
    if(!pOriginal.isEmpty()&&pOriginal.contains(chave)){
      add.accept(base+"/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p="+cod.apply(pOriginal));
      add.accept(base+"/qrcode?p="+cod.apply(pOriginal)); }
    add.accept(base+"/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p="+cod.apply(chave+"|3|1"));
    add.accept(base+"/qrcode?p="+cod.apply(chave+"|3|1"));
    add.accept("https://nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p="+cod.apply(chave+"|3|1"));
    return urls;
  }
  static String decodificarEntidadesHtml(String s){
    if(s==null)return "";
    String[][] ent={{"&aacute;","á"},{"&agrave;","à"},{"&acirc;","â"},{"&atilde;","ã"},
      {"&eacute;","é"},{"&ecirc;","ê"},{"&iacute;","í"},{"&oacute;","ó"},{"&ocirc;","ô"},
      {"&otilde;","õ"},{"&uacute;","ú"},{"&ccedil;","ç"},{"&Aacute;","Á"},{"&Acirc;","Â"},
      {"&Atilde;","Ã"},{"&Eacute;","É"},{"&Ecirc;","Ê"},{"&Iacute;","Í"},{"&Oacute;","Ó"},
      {"&Ocirc;","Ô"},{"&Otilde;","Õ"},{"&Uacute;","Ú"},{"&Ccedil;","Ç"},
      {"&nbsp;"," "},{"&amp;","&"},{"&lt;","<"},{"&gt;",">"},{"&quot;","\""},{"&#39;","'"},{"&apos;","'"}};
    for(String[] e:ent)s=s.replace(e[0],e[1]);
    Matcher m=Pattern.compile("&#(\\d+);").matcher(s); StringBuffer sb=new StringBuffer();
    while(m.find())m.appendReplacement(sb,
      Matcher.quoteReplacement(String.valueOf((char)Integer.parseInt(m.group(1)))));
    m.appendTail(sb);
    m=Pattern.compile("&#[xX]([0-9a-fA-F]+);").matcher(sb.toString()); sb=new StringBuffer();
    while(m.find())m.appendReplacement(sb,
      Matcher.quoteReplacement(String.valueOf((char)Integer.parseInt(m.group(1),16))));
    m.appendTail(sb);
    return sb.toString();
  }
  static String textoDeHtml(String html){
    if(html==null)return "";
    return decodificarEntidadesHtml(html
      .replaceAll("(?is)<script.*?</script>"," ")
      .replaceAll("(?is)<style.*?</style>"," ")
      .replaceAll("(?i)</(tr|div|p|li|h\\d|table)>","\n")
      .replaceAll("(?i)<br\\s*/?>","\n")
      .replaceAll("<[^>]+>"," "));
  }
  public static final class ItemNotaQr{
    public String nome="",item="",marca="",codigo="",unidade="UN";
    public int qtd=1,pesoGramas=0; public boolean porPeso=false;
    public long precoCentavos=0,totalCentavos=0;
    /** Desconto discriminado na nota ("Desconto no item 2 - 2,00", foto do
        cupom da Su). Regra da Su: NUNCA ratear desconto — o que a nota nao
        discrimina fica sem dono, no total da compra, sem mexer no preco de
        nenhum item. totalCentavos = preco CHEIO; pago = total - desconto. */
    public long descontoCentavos=0;
  }
  public static final class NotaQrInfo{
    public String emitente="",local=""; public long data=0;
    public List<ItemNotaQr> itens=new ArrayList<>(); public int qtdLinhas=0;
    public long subtotalCentavos=0,descontoCentavos=0,totalCentavos=0;
    /** Soma dos descontos que a pagina discrimina por item e a parte do
        desconto total que ficou SEM dono. A pagina-resumo da SEFAZ-SP
        (ConsultaQRCode) mostra Vl. Total BRUTO por item e o desconto so
        no rodape ("Descontos R$: 11,98") — sem discriminar de qual item
        e (conferido 15/12/2026 no cupom do Assai: completar so guardou
        codigos e os 8,58 ficaram sem dono, sem aviso). Quem discrimina
        e o cupom impresso ("Desconto no item N - X"). Nunca ratear. */
    public long descontoDiscriminadoCentavos=0,descontoSemDonoCentavos=0;
  }
  static long centavosTexto(String s){
    if(s==null)return 0;
    try{ return Math.round(Double.parseDouble(
      s.trim().replace(".","").replace(",","."))*100); }
    catch(Exception e){ return 0; } }
  static double numeroTexto(String s){
    try{ return Double.parseDouble(s.trim().replace(".","").replace(",",".")); }
    catch(Exception e){ return 0; } }
  static String localSugeridoEmitente(String emitente){
    String e=semAcento(emitente==null?"":emitente).toUpperCase(Locale.ROOT);
    if(e.contains("SENDAS")||e.contains("ASSAI"))return "Assaí";
    if(e.contains("ATACADAO"))return "Atacadão";
    if(e.contains("CARREFOUR"))return "Carrefour";
    if(e.contains("TENDA"))return "Tenda Atacado";
    if(e.contains("PAO DE ACUCAR"))return "Pão de Açúcar";
    if(e.contains("EXTRA"))return "Extra";
    String nome=(emitente==null?"":emitente)
      .replaceAll("(?i)\\b(LTDA|S/A|S\\.A\\.|EIRELI|ME|EPP)\\b\\.?","")
      .replaceAll("\\s+"," ").trim();
    return nomePadrao(nome.toLowerCase(Locale.ROOT));
  }
  /** Parser local da pagina da NFC-e (reserva se o Worker recusar/falhar).
      Tolerante: entidades, codigo opcional, R$ opcional, Qtde/Qtd. */
  public static NotaQrInfo parseNfceHtml(String html){
    NotaQrInfo nota=new NotaQrInfo();
    if(html==null)return nota;
    String texto=textoDeHtml(html);
    List<String> linhas=new ArrayList<>();
    for(String l:texto.split("\n")){ String t=l.replaceAll("\\s+"," ").trim();
      if(!t.isEmpty())linhas.add(t); }
    String tudo=String.join("\n",linhas);
    Matcher mU=Pattern.compile("(?is)id=[\"']u20[\"'][^>]*>(.*?)</div>").matcher(html);
    if(mU.find())nota.emitente=textoDeHtml(mU.group(1)).replaceAll("\\s+"," ").trim();
    if(nota.emitente.isEmpty()){
      int idx=-1;
      for(int k=0;k<linhas.size();k++)if(linhas.get(k).toUpperCase(Locale.ROOT).contains("CNPJ:")){idx=k;break;}
      for(int k=idx-1;k>=0&&idx>=0;k--){ String l=linhas.get(k);
        if(l.matches("(?i).*(DANFE|DOCUMENTO AUXILIAR|Consulta|NFC-e).*"))continue;
        nota.emitente=l; break; } }
    Matcher mD=Pattern.compile("(?i)Emiss[aã]o:\\s*(\\d{2})/(\\d{2})/(\\d{4})\\s+(\\d{2}):(\\d{2}):(\\d{2})")
      .matcher(tudo);
    if(mD.find()){
      java.util.Calendar cal=java.util.Calendar.getInstance(
        java.util.TimeZone.getTimeZone("America/Sao_Paulo"));
      cal.set(Integer.parseInt(mD.group(3)),Integer.parseInt(mD.group(2))-1,
        Integer.parseInt(mD.group(1)),Integer.parseInt(mD.group(4)),
        Integer.parseInt(mD.group(5)),Integer.parseInt(mD.group(6)));
      cal.set(java.util.Calendar.MILLISECOND,0);
      nota.data=cal.getTimeInMillis(); }
    // dinheiro da pagina: "21,29", "10,9", "6.599" (sem centavos) e
    // unitario com ate 4 casas ("2,9900") — todos aparecem na SEFAZ-SP
    String dinheiro="([0-9]{1,3}(?:\\.[0-9]{3})+(?:,[0-9]{1,4})?|[0-9]+(?:,[0-9]{1,4})?)";
    Pattern reItem=Pattern.compile(
      "^(.+?)\\s*(?:\\(C[oó]digo:\\s*([^)]*?)\\))?\\s*Qtd?e?\\.:\\s*([0-9.,]+)\\s*(?:UN:\\s*(\\S+))?\\s*Vl\\.\\s*Unit\\.:\\s*(?:R\\$\\s*)?"
      +dinheiro+"\\s*(?:(?:Vl\\.|Valor do)\\s*Desconto\\s*:?\\s*(?:R\\$\\s*)?"
      +dinheiro+"\\s*)?(?:\\|\\s*)?Vl\\.\\s*Total\\s*:?\\s*(?:R\\$\\s*)?"+dinheiro,
      Pattern.CASE_INSENSITIVE);
    // registro bruto de item: {nome,codigo,qtd,unidade,unitario,total}
    List<String[]> brutos=new ArrayList<>();
    List<Long> descontosBrutos=new ArrayList<>();
    // desconto DISCRIMINADO por item, nos formatos que existem:
    // cupom impresso "Desconto no item 2 - 2,00"; detalhe "Vl. Desconto",
    // "Valor do desconto", "Desconto do item", "vDesc". NUNCA o total do
    // rodape "Descontos R$: 11,98" (plural) — esse nao tem dono.
    Pattern reDescontoItem=Pattern.compile(
      "Desconto\\s+(?:no\\s+|do\\s+)?item\\s*\\d*\\s*[-:]?\\s*(?:R\\$\\s*)?"+dinheiro
      +"|(?:Vl\\.|Valor do)\\s*Desconto\\s*:?\\s*(?:R\\$\\s*)?"+dinheiro
      +"|vDesc\\s*:?\\s*(?:R\\$\\s*)?"+dinheiro
      +"|Desconto(?!s)\\s*[-:]\\s*(?:R\\$\\s*)?"+dinheiro,
      Pattern.CASE_INSENSITIVE);
    java.util.function.BiConsumer<String[],Long> adicionarBruto=(reg,desc)->{
      brutos.add(reg); descontosBrutos.add(desc==null?0L:desc); };
    java.util.function.Function<String,Long> descontoNoTexto=t->{
      Matcher md=reDescontoItem.matcher(t);
      if(md.find())for(int g=1;g<=4;g++)
        if(md.group(g)!=null)return centavosTexto(md.group(g));
      return 0L; };
    // DANFE da consulta COMPLETA (ConsultaPublica, print da Su v1.33):
    // item em DUAS linhas, um por unidade — 1a linha nome+codigo e o
    // rotulo "Vl. Total" na coluna da direita, 2a linha Qtde/UN/Vl.
    // Unit. e o valor total na direita. E diferente da pagina-resumo
    // do QR (uma linha por item, Vl. Total no fim): o parser so
    // conhecia o resumo, achava ZERO itens na DANFE e a consulta
    // completa nunca voltava pra conferencia. Desconto por item,
    // quando a pagina traz, vem rotulado na linha da quantidade ou
    // numa linha logo depois do item ("Desconto no item - X",
    // "Vl. Desconto: X"); sem rotulo, nao inventa (nunca ratear).
    String descontoRotulado="(?:(?:Vl\\.|Valor do)\\s+Desconto"
      +"|Desconto(?:\\s+(?:no|do)\\s+item)?)\\s*[-:]?\\s*(?:R\\$\\s*)?";
    Pattern reDanfeNome=Pattern.compile(
      "^(.+?)\\s*\\(C[oó]digo:\\s*([^)]*?)\\)\\s*Vl\\.\\s*Total\\s*:?\\s*"
      +"(?:R\\$\\s*)?(?:"+dinheiro+")?\\s*$",
      Pattern.CASE_INSENSITIVE);
    Pattern reDanfeQtde=Pattern.compile(
      "^Qtd?e?\\.:\\s*([0-9.,]+)\\s*(?:UN:\\s*(\\S+))?\\s*Vl\\.\\s*Unit\\.:\\s*"
      +"(?:R\\$\\s*)?"+dinheiro
      +"(?:\\s+"+descontoRotulado+dinheiro+")?"
      +"(?:\\s+(?:R\\$\\s*)?"+dinheiro+")?"
      +"(?:\\s+"+descontoRotulado+dinheiro+")?\\s*$",
      Pattern.CASE_INSENSITIVE);
    Pattern reDanfeLinha=Pattern.compile(
      "([^\\n()]{2,90}?)\\s*\\(C[oó]digo:\\s*([^)]*?)\\)\\s*Vl\\.\\s*Total\\s*:?\\s*"
      +"(?:R\\$\\s*)?(?:"+dinheiro+")?\\s+Qtd?e?\\.:\\s*([0-9.,]+)\\s*"
      +"(?:UN:\\s*(\\S+))?\\s*Vl\\.\\s*Unit\\.:\\s*(?:R\\$\\s*)?"+dinheiro
      +"(?:\\s+"+descontoRotulado+dinheiro+")?"
      +"(?:\\s+(?:R\\$\\s*)?"+dinheiro+")?"
      +"(?:\\s+"+descontoRotulado+dinheiro+")?",
      Pattern.CASE_INSENSITIVE);
    List<String> linhasTr=new ArrayList<>();
    for(String trechoBruto:html.split("(?i)<tr[\\s>]")){
      int gt=trechoBruto.indexOf('>');
      String trecho=gt>=0?trechoBruto.substring(gt+1):trechoBruto;
      linhasTr.add(textoDeHtml(trecho.split("(?i)</tr>")[0])
        .replaceAll("\\s+"," ").trim()); }
    for(int ti=0;ti<linhasTr.size();ti++){
      String t=linhasTr.get(ti);
      Matcher m=reItem.matcher(t);
      if(m.find()){
        adicionarBruto.accept(new String[]{m.group(1),m.group(2),
          m.group(3),m.group(4),m.group(5),m.group(7)},
          descontoNoTexto.apply(t));
        continue; }
      Matcher mNome=reDanfeNome.matcher(t);
      if(mNome.find()&&ti+1<linhasTr.size()){
        Matcher mQ=reDanfeQtde.matcher(linhasTr.get(ti+1));
        if(mQ.find()){
          // grupos: 1 qtd 2 un 3 unit 4 desconto 5 total 6 desconto
          String total=mQ.group(5)!=null?mQ.group(5):mNome.group(3);
          long desc=mQ.group(4)!=null?centavosTexto(mQ.group(4))
            :mQ.group(6)!=null?centavosTexto(mQ.group(6)):0;
          if(total!=null){
            adicionarBruto.accept(new String[]{mNome.group(1),
              mNome.group(2),mQ.group(1),mQ.group(2),mQ.group(3),total},
              desc);
            ti++; // consumiu a linha da quantidade
            continue; } } }
      Matcher mDanfe=reDanfeLinha.matcher(t);
      if(mDanfe.find()){
        // grupos: 1 nome 2 codigo 3 total-nome 4 qtd 5 un 6 unit
        // 7 desconto 8 total 9 desconto
        String total=mDanfe.group(8)!=null?mDanfe.group(8)
          :mDanfe.group(3);
        long desc=mDanfe.group(7)!=null?centavosTexto(mDanfe.group(7))
          :mDanfe.group(9)!=null?centavosTexto(mDanfe.group(9)):0;
        if(total!=null){
          adicionarBruto.accept(new String[]{mDanfe.group(1),
            mDanfe.group(2),mDanfe.group(4),mDanfe.group(5),
            mDanfe.group(6),total},desc);
          continue; } }
      if(!brutos.isEmpty()){
        // linha de desconto em <tr> separada, logo depois do item
        // (DANFE em HTML): gruda no item anterior, se ele ainda nao tem
        long desc=descontoNoTexto.apply(t);
        if(desc>0&&descontosBrutos.get(descontosBrutos.size()-1)==0)
          descontosBrutos.set(descontosBrutos.size()-1,desc); } }
    if(brutos.isEmpty()){
      // DANFE sem <tr> (divs): nome no comeco da linha, "Vl. Total"
      // antes da quantidade, valor total depois do unitario
      Matcher m=reDanfeLinha.matcher(tudo);
      while(m.find()){
        String total=m.group(8)!=null?m.group(8):m.group(3);
        if(total==null)continue;
        long desc=m.group(7)!=null?centavosTexto(m.group(7))
          :m.group(9)!=null?centavosTexto(m.group(9)):0;
        adicionarBruto.accept(new String[]{m.group(1),m.group(2),
          m.group(4),m.group(5),m.group(6),total},desc); } }
    if(brutos.isEmpty()){
      Pattern reGlobal=Pattern.compile(
        "([^\\n|()]{2,90}?)\\s*(?:\\(C[oó]digo:\\s*([^)]*?)\\))?\\s*Qtd?e?\\.:\\s*([0-9.,]+)\\s*(?:UN:\\s*(\\S+))?\\s*Vl\\.\\s*Unit\\.:\\s*(?:R\\$\\s*)?"
        +dinheiro+"\\s*(?:(?:Vl\\.|Valor do)\\s*Desconto\\s*:?\\s*(?:R\\$\\s*)?"
      +dinheiro+"\\s*)?(?:\\|\\s*)?Vl\\.\\s*Total\\s*:?\\s*(?:R\\$\\s*)?"+dinheiro,
        Pattern.CASE_INSENSITIVE);
      Matcher m=reGlobal.matcher(tudo.replace("\n"," "));
      while(m.find())adicionarBruto.accept(new String[]{m.group(1),
        m.group(2),m.group(3),m.group(4),m.group(5),m.group(7)},0L); }
    // "Desconto no item N - X" fora da linha do item (padrao do cupom
    // impresso): casa pelo numero do item na nota, sem duplicar o da linha
    Matcher mdNum=Pattern.compile(
      "Desconto\\s+no\\s+item\\s*(\\d+)\\s*[-:]?\\s*(?:R\\$\\s*)?"+dinheiro,
      Pattern.CASE_INSENSITIVE).matcher(tudo);
    while(mdNum.find()){ int idx=Integer.parseInt(mdNum.group(1))-1;
      if(idx>=0&&idx<descontosBrutos.size()&&descontosBrutos.get(idx)==0)
        descontosBrutos.set(idx,centavosTexto(mdNum.group(2))); }
    nota.qtdLinhas=brutos.size();
    java.util.function.Function<String,Long> buscarTot=padrao->{
      Matcher m=Pattern.compile(padrao,Pattern.CASE_INSENSITIVE).matcher(tudo);
      return m.find()?centavosTexto(m.group(1)):0L; };
    // desconto TOTAL e o do rodape ("Descontos R$: 11,98"), nunca o
    // desconto rotulado de um item ("Vl. Desconto: 0,50" na DANFE)
    long descontoNotaBruto=buscarTot.apply(
      "Descontos\\s*(?:R\\$)?\\s*:?\\s*"+dinheiro);
    if(descontoNotaBruto==0)descontoNotaBruto=buscarTot.apply(
      "(?<!Vl\\. )(?<!Valor do )Desconto\\s+R\\$\\s*:?\\s*"+dinheiro);
    long embutidoAcumulado=0;
    Map<String,ItemNotaQr> mapa=new LinkedHashMap<>();
    Map<String,Double> qtdBruta=new HashMap<>();
    for(int bi=0;bi<brutos.size();bi++){ String[] m=brutos.get(bi);
      long descontoBruto=bi<descontosBrutos.size()?descontosBrutos.get(bi):0;
      String nome=m[0].replaceAll("\\s+"," ").trim().replaceAll("^\\d+\\s+","");
      String codigo=m[1]==null?"":m[1].trim();
      double qtd=numeroTexto(m[2]);
      String unidade=(m[3]==null?"UN":m[3]).trim().toUpperCase(Locale.ROOT);
      long unit=centavosTexto(m[4]), total=centavosTexto(m[5]);
      String chaveGrupo=codigo+"|"+nome.toUpperCase(Locale.ROOT)+"|"+unidade+"|"+unit;
      // total menor que qtd x unitario = desconto embutido no total da
      // linha (a pagina trouxe o total ja pago): o cheio volta a ser
      // qtd x unitario e a diferenca e o desconto discriminado. Vale
      // tambem por peso (qtd em kg). Tolerancia pro arredondamento do
      // unitario exibido e teto no desconto total da nota: diferenca
      // que nao cabe no desconto da nota nao vira desconto inventado.
      boolean unidadePesoBruta=unidade.matches("KG|KGS|GR|G");
      long esperado=unidadePesoBruta?Math.round(qtd*unit)
        :Math.round(qtd)*unit;
      long tolerancia=Math.max(2,Math.round(qtd));
      // qtd 1 em item KG e placeholder (peso sai de total/preco-kg):
      // nao e desconto embutido, e o peso que a nota nao trouxe
      boolean pesoPlaceholder=unidadePesoBruta&&qtd%1==0;
      if(descontoBruto==0&&!pesoPlaceholder&&unit>0&&total>0
          &&esperado-total>tolerancia
          &&(descontoNotaBruto==0
            ||embutidoAcumulado+(esperado-total)<=descontoNotaBruto+1)){
        descontoBruto=esperado-total;
        embutidoAcumulado+=descontoBruto;
        total=esperado; }
      ItemNotaQr atual=mapa.get(chaveGrupo);
      if(atual!=null){ atual.totalCentavos+=total;
        atual.descontoCentavos+=descontoBruto;
        qtdBruta.put(chaveGrupo,qtdBruta.get(chaveGrupo)+qtd); }
      else{
        ItemNotaQr it=new ItemNotaQr();
        String[] im=itemMarcaDaNota(nome);
        it.nome=nomeBonitoNota(nome); it.item=im[0]; it.marca=im[1];
        it.codigo=codigo; it.unidade=unidade;
        it.precoCentavos=unit; it.totalCentavos=total;
        it.descontoCentavos=descontoBruto;
        mapa.put(chaveGrupo,it); qtdBruta.put(chaveGrupo,qtd); } }
    for(Map.Entry<String,ItemNotaQr> e:mapa.entrySet()){
      ItemNotaQr it=e.getValue(); double qtd=qtdBruta.get(e.getKey());
      boolean unidadePeso=it.unidade.matches("KG|KGS|GR|G");
      boolean nomePeso=semAcento(it.nome).matches(".*\\bkg\\b.*");
      it.porPeso=(unidadePeso&&qtd>0)
        ||(nomePeso&&it.precoCentavos>0&&it.totalCentavos>0
           &&it.totalCentavos!=Math.round(qtd)*it.precoCentavos);
      it.qtd=it.porPeso?1:Math.max(1,(int)Math.round(qtd));
      if(it.porPeso&&unidadePeso&&qtd%1!=0)
        it.pesoGramas=(int)Math.round(qtd*(it.unidade.startsWith("G")?1:1000));
      else if(it.porPeso&&it.precoCentavos>0&&it.totalCentavos>0)
        // nota so traz total e preco/kg: peso = total / preco-kg
        it.pesoGramas=(int)Math.round(it.totalCentavos*1000.0/it.precoCentavos);
      else if(it.porPeso) it.pesoGramas=(int)Math.round(qtd*1000);
      nota.itens.add(it); }
    java.util.function.Function<String,Long> buscar=padrao->{
      Matcher m=Pattern.compile(padrao,Pattern.CASE_INSENSITIVE).matcher(tudo);
      return m.find()?centavosTexto(m.group(1)):0L; };
    nota.subtotalCentavos=buscar.apply("Valor total(?:\\s+da nota)?\\s*(?:R\\$)?\\s*:?\\s*"+dinheiro);
    nota.descontoCentavos=descontoNotaBruto;
    nota.totalCentavos=buscar.apply("Valor a pagar\\s*(?:R\\$)?\\s*:?\\s*"+dinheiro);
    long soma=0; for(ItemNotaQr it:nota.itens)soma+=it.totalCentavos;
    if(nota.subtotalCentavos==0)nota.subtotalCentavos=soma;
    if(nota.totalCentavos==0)nota.totalCentavos=nota.subtotalCentavos-nota.descontoCentavos;
    if(nota.descontoCentavos==0&&nota.subtotalCentavos>nota.totalCentavos)
      nota.descontoCentavos=nota.subtotalCentavos-nota.totalCentavos;
    // desconto total sem discriminacao NAO rateia (regra da Su): a parte
    // sem dono fica so no descontoCentavos da nota, sem tocar item nenhum
    long discriminado=0;
    for(ItemNotaQr it:nota.itens)discriminado+=it.descontoCentavos;
    nota.descontoDiscriminadoCentavos=discriminado;
    nota.descontoSemDonoCentavos=
      Math.max(0,nota.descontoCentavos-discriminado);
    nota.local=localSugeridoEmitente(nota.emitente);
    return nota;
  }
  /** O que a pagina devolvida realmente e (erro honesto, sem chute). */
  public static String classificarHtmlSefaz(String html,NotaQrInfo nota){
    if(nota!=null&&!nota.itens.isEmpty())return "itens";
    String t=semAcento(textoDeHtml(html==null?"":html));
    if(t.matches("(?s).*(captcha|nao sou um robo|recaptcha|hcaptcha|verificacao de seguranca).*"))return "captcha";
    if(t.matches("(?s).*(formato de qr-code nao suportado|qr code invalido|parametros invalidos).*"))return "erro-formato";
    if(t.matches("(?s).*(nao encontrada|nao localizado|inexistente|sem registro).*"))return "nao-encontrada";
    if(t.matches("(?s).*(acesso negado|bloqueado|forbidden|cloudflare|attention required).*"))return "bloqueio";
    if(t.matches("(?s).*(erro|indisponivel|fora do ar|tente novamente).*"))return "erro-sefaz";
    return "desconhecido";
  }
  /** A pagina e a NOTA COMPLETA ja carregada (DANFE da
      ConsultaPublica ou aba de produtos), e nao o formulario do
      codigo da imagem? Na v1.33 a DANFE carregou na tela da Su e o
      app nao reconheceu: a vigia so voltava se houvesse desconto
      discriminado, e ela ficou sem saber o que fazer. Nota completa
      reconhecida volta pra conferencia SEMPRE — com desconto
      discriminado aplicado, ou dizendo honestamente que a pagina
      nao discrimina. Formulario (pede caracteres da imagem) nunca
      conta como nota. */
  public static boolean ehPaginaNotaCompleta(String html,NotaQrInfo nota){
    if(html==null||html.isEmpty())return false;
    String t=semAcento(textoDeHtml(html));
    boolean formulario=t.contains("digite os caracteres da imagem")
      ||t.contains("caracteres da imagem ao lado");
    boolean danfe=t.contains(
      "documento auxiliar da nota fiscal de consumidor eletronica");
    boolean rodape=t.contains("valor a pagar")
      ||t.contains("qtd. total de itens")
      ||t.contains("quantidade total de itens");
    boolean itens=nota!=null&&!nota.itens.isEmpty();
    if(formulario&&!danfe)return false;
    if(danfe&&rodape)return true;
    return itens&&rodape&&!formulario;
  }
  /** Mensagem simples e honesta por classificacao (nunca "nota antiga"). */

  // ---- consulta QR: ordem, prazo total + cancelamento (15/12 v1.18/v1.19) ----
  /** Prazo TOTAL honesto da consulta inteira: 45s. Na v1.19 eram 75s com
      o Worker primeiro (datacenter recusado pela SEFAZ-SP): a Su so via
      "tentativas" e achou que travou de novo. */
  public static final int PRAZO_CONSULTA_QR_MS=45000;
  /** Teto de CADA tentativa direta: curta, pra proxima entrar logo. */
  public static final int TETO_TENTATIVA_QR_MS=12000;
  /** Nota de SP (UF 35): Worker nunca consulta a SEFAZ por ela - o
      datacenter e recusado e so queima o prazo. Direto do celular, sempre.
      Fora de SP o Worker continua como ultimo recurso. */
  public static boolean deveTentarWorker(String chave){
    return chave==null||!chave.startsWith("35"); }
  /** Rotulo da tentativa pro diagnostico, SEM chave/CPF/parametros. */
  public static String rotuloTentativaQr(String url,String conteudoOriginal){
    if(url==null)return "tentativa";
    if(conteudoOriginal!=null&&url.equals(conteudoOriginal.trim()))
      return "URL original do QR";
    String u=url.toLowerCase(Locale.ROOT);
    boolean originais=u.contains("%7c2%7c")||u.contains("%7c1%7c");
    String caminho=u.contains("/qrcode")?"/qrcode":"ConsultaQRCode";
    String host=u.contains("://www.")?"www.nfce":"nfce";
    return caminho+" ("+host+(originais?", parâmetros originais":", só a chave")+")"; }
  /** Erro de rede em palavras simples pro diagnostico (sem chute). */
  public static String classificarErroRede(Exception e){
    if(e==null)return "sem resposta";
    String nome=e.getClass().getSimpleName();
    if(e instanceof ConsultaInterrompida)return e.getMessage();
    if(nome.contains("SocketTimeout"))return "tempo esgotado na tentativa";
    if(nome.contains("UnknownHost"))return "sem internet (DNS não respondeu)";
    if(nome.contains("Connect"))return "conexão recusada/sem sinal";
    if(nome.contains("SSL"))return "erro de segurança (SSL)";
    if(nome.contains("Malformed"))return "endereço da consulta inválido";
    if(nome.contains("Protocol"))return "a SEFAZ recusou a conexão";
    if(e instanceof IOException)return "falha de rede ao falar com a SEFAZ";
    return nome; }
  /** Uma tentativa da consulta, pro diagnostico que a Su pode printar. */
  public static final class TentativaQr{
    public final String rotulo,resultado; public final int http;
    public final long ms;
    /** Resumo seguro da estrutura do formulario (nomes de campos e
        imagens candidatas, sem chave/CPF/valores), quando houver. */
    public String estrutura="";
    public TentativaQr(String rotulo,int http,long ms,String resultado){
      this.rotulo=rotulo; this.http=http; this.ms=ms; this.resultado=resultado; }
    public TentativaQr comEstrutura(String estrutura){
      this.estrutura=estrutura==null?"":estrutura; return this; }
    public String linha(int numero){
      return numero+". "+rotulo+" — "
        +(http>0?"HTTP "+http+" · ":"")
        +String.format(Locale.ROOT,"%.1f",ms/1000.0).replace(".",",")+"s · "
        +resultado
        +(estrutura.isEmpty()?"":"\n   estrutura: "+estrutura); }
  }
  /** Diagnostico nunca carrega chave (44 digitos), CPF nem query
      string: o que vai pra Muse e tentativa/HTTP/tempo/motivo e a
      estrutura do formulario, nada da nota dela. */
  public static String sanitizarDiagnostico(String texto){
    if(texto==null)return "";
    String t=texto;
    t=t.replaceAll("\\b\\d{44}\\b","[chave oculta]");
    t=t.replaceAll("\\b\\d{3}\\.\\d{3}\\.\\d{3}-\\d{2}\\b","[cpf oculto]");
    t=t.replaceAll("\\b\\d{11}\\b","[cpf oculto]");
    t=t.replaceAll("(https?://[^\\s?]+)\\?[^\\s]*","$1");
    if(t.length()>6000)t=t.substring(0,6000)+"…";
    return t; }
  /** Diagnostico completo, sem chave/CPF: tentativa, HTTP e tempo. */
  public static String formatarDiagnosticoQr(List<TentativaQr> tentativas){
    if(tentativas==null||tentativas.isEmpty())return "";
    StringBuilder sb=new StringBuilder("Diagnóstico:");
    for(int k=0;k<tentativas.size();k++)
      sb.append("\n").append(tentativas.get(k).linha(k+1));
    return sanitizarDiagnostico(sb.toString()); }
  /** Prazo de UMA consulta inteira: sem ele, cada tentativa somava
      dezenas de segundos e a Su ficava olhando um toast que sumia, sem
      progresso nem como cancelar. */
  public static final class PrazoConsulta{
    public final long inicioMs,fimMs; public volatile boolean cancelado=false;
    public PrazoConsulta(long duracaoMs){
      inicioMs=System.currentTimeMillis(); fimMs=inicioMs+duracaoMs; }
    public long restanteMs(){ return fimMs-System.currentTimeMillis(); }
    public long decorridoMs(){ return System.currentTimeMillis()-inicioMs; }
    /** Segundos restantes pra contagem na tela (nunca negativo). */
    public int restanteSegundos(){
      long r=restanteMs(); return r<=0?0:(int)Math.ceil(r/1000.0); }
    public boolean estourou(){ return cancelado||restanteMs()<=0; }
    /** Timeout de uma tentativa: teto por tentativa, nunca alem do prazo. */
    public int timeoutTentativaMs(int tetoMs){
      long r=restanteMs(); if(r<=0)return 0;
      return (int)Math.max(1000,Math.min(tetoMs,r)); }
  }
  public static final class ConsultaInterrompida extends IOException{
    public ConsultaInterrompida(String m){ super(m); } }
  /** Le o stream com prazo e teto de bytes: servidor que pinga byte a byte
      (readTimeout nunca dispara) ou manda pagina infinita nao trava mais. */
  public static byte[] lerComPrazo(InputStream in,PrazoConsulta prazo,int maxBytes)
      throws IOException{
    return lerComPrazo(in,prazo,maxBytes,0); }
  /** Idem, com teto proprio da tentativa (tetoMs a partir de agora): uma
      tentativa lenta nao come o prazo das outras. */
  public static byte[] lerComPrazo(InputStream in,PrazoConsulta prazo,
      int maxBytes,long tetoMs) throws IOException{
    long limiteTentativa=tetoMs>0?System.currentTimeMillis()+tetoMs:0;
    ByteArrayOutputStream bos=new ByteArrayOutputStream();
    byte[] buf=new byte[8192]; int n;
    while(true){
      if(prazo!=null&&prazo.cancelado)
        throw new ConsultaInterrompida("cancelado");
      if(prazo!=null&&prazo.restanteMs()<=0)
        throw new ConsultaInterrompida("tempo esgotado");
      if(limiteTentativa>0&&System.currentTimeMillis()>limiteTentativa)
        throw new ConsultaInterrompida("tempo esgotado na tentativa");
      n=in.read(buf);
      if(n<=0)break;
      bos.write(buf,0,n);
      if(bos.size()>maxBytes)
        throw new ConsultaInterrompida("resposta grande demais"); }
    return bos.toByteArray(); }
  public static String mensagemErroQr(String classificacao,boolean semInternet){
    if("tempo-esgotado".equals(classificacao))return "A SEFAZ demorou demais "
      +"pra responder e eu parei a consulta pra não travar o app. O cupom "
      +"lido continua guardado aqui — tenta de novo, que costuma responder "
      +"na segunda vez.";
    if(semInternet)return "Sem internet agora. O cupom continua valendo — "
      +"tenta de novo quando tiver sinal, ou digita a chave de 44 dígitos.";
    if("captcha".equals(classificacao))return "A SEFAZ pediu uma verificação de "
      +"segurança e não devolveu os itens. Tenta de novo daqui a pouco, "
      +"ou digita a chave de 44 dígitos do cupom.";
    if("nao-encontrada".equals(classificacao))return "A SEFAZ respondeu que não "
      +"achou essa nota ainda. Se a compra foi agora há pouco, ela pode levar "
      +"uns minutos pra aparecer — tenta de novo daqui a pouco.";
    if("erro-formato".equals(classificacao))return "A SEFAZ não aceitou o formato "
      +"desse QR. Confere se é o QR Code do cupom fiscal e tenta de novo, "
      +"ou digita a chave de 44 dígitos.";
    if("bloqueio".equals(classificacao))return "A SEFAZ bloqueou a consulta agora. "
      +"Tenta de novo daqui a pouco, ou digita a chave de 44 dígitos do cupom.";
    return "A SEFAZ não devolveu os itens dessa nota agora (o site deles pode "
      +"estar fora do ar). Tenta de novo daqui a pouco, ou digita a chave "
      +"de 44 dígitos do cupom.";
  }

  // ---- consulta COMPLETA da SEFAZ: desconto por item pelo QR (Su:
  // "ele tem que ler o QR code e identificar") ----
  /** A pagina-resumo do QR pode trazer link pra visualizacao detalhada
      (manual DANFE NFC-e: resultado do QR = DANFE completo, com opcao de
      abas). Se a SEFAZ-SP entregar esse link na pagina, o app segue ele
      do aparelho dela e le o desconto por item de la. So mesmo host da
      SEFAZ, nunca link de fora. Sem link, devolve null (sem inventar). */
  public static String extrairLinkConsultaDetalhada(String html,String urlPagina){
    if(html==null||urlPagina==null)return null;
    String hostPagina="";
    try{ hostPagina=new java.net.URL(urlPagina).getHost(); }catch(Exception e){}
    if(!hostPagina.endsWith("nfce.fazenda.sp.gov.br"))return null;
    List<String> candidatos=new ArrayList<>();
    Matcher mj=Pattern.compile(
      "(?i)consultaPorAbas\\s*\\(\\s*['\"]([^'\"]+)['\"]").matcher(html);
    while(mj.find())candidatos.add(mj.group(1));
    Matcher ma=Pattern.compile(
      "(?is)<a\\b[^>]*href\\s*=\\s*['\"]([^'\"]+)['\"][^>]*>(.*?)</a>").matcher(html);
    while(ma.find()){
      String href=ma.group(1), texto=semAcento(textoDeHtml(ma.group(2)));
      String h=href.toLowerCase(Locale.ROOT);
      if(h.contains("consultacompleta")||h.contains("consulta-completa")
          ||h.contains("porabas")||texto.contains("visualizacao por abas")
          ||texto.contains("consulta completa")
          ||texto.contains("detalhamento"))
        candidatos.add(href); }
    for(String cand:candidatos){
      try{
        String limpo=decodificarEntidadesHtml(cand.trim())
          .replace("\\/","/");
        if(limpo.toLowerCase(Locale.ROOT).startsWith("javascript:"))continue;
        java.net.URL absoluta=new java.net.URL(new java.net.URL(urlPagina),limpo);
        if(!"https".equalsIgnoreCase(absoluta.getProtocol()))continue;
        if(!absoluta.getHost().endsWith("nfce.fazenda.sp.gov.br"))continue;
        if(absoluta.toString().equals(urlPagina))continue;
        return absoluta.toString();
      }catch(Exception e){} }
    return null;
  }
  /** Link da consulta PUBLICA por chave dentro da pagina-resumo do QR
      (mesma sessao/cookies do resumo: entrada legitima que a propria
      SEFAZ oferece). So mesmo host, nunca o ConsultaQRCode de novo. */
  public static String extrairLinkConsultaPublica(String html,String urlPagina){
    if(html==null||urlPagina==null)return null;
    String hostPagina="";
    try{ hostPagina=new java.net.URL(urlPagina).getHost(); }catch(Exception e){}
    if(!hostPagina.endsWith("nfce.fazenda.sp.gov.br"))return null;
    Matcher ma=Pattern.compile(
      "(?is)<a\\b[^>]*href\\s*=\\s*['\"]([^'\"]+)['\"][^>]*>(.*?)</a>").matcher(html);
    while(ma.find()){
      String href=decodificarEntidadesHtml(ma.group(1).trim());
      String texto=semAcento(textoDeHtml(ma.group(2)));
      String h=href.toLowerCase(Locale.ROOT);
      boolean pista=h.contains("consultapublica")||h.endsWith("/consulta")
        ||h.contains("/consulta?")||texto.contains("consulta publica")
        ||texto.contains("consultar pela chave")
        ||texto.contains("consulta pela chave");
      if(!pista||h.contains("consulta"+"qrcode"))continue;
      try{
        if(h.startsWith("javascript:"))continue;
        java.net.URL absoluta=new java.net.URL(new java.net.URL(urlPagina),href);
        if(!"https".equalsIgnoreCase(absoluta.getProtocol()))continue;
        if(!absoluta.getHost().endsWith("nfce.fazenda.sp.gov.br"))continue;
        if(absoluta.getPath().toLowerCase(Locale.ROOT)
            .contains("consulta"+"qrcode"))continue;
        return absoluta.toString();
      }catch(Exception e){} }
    return null;
  }
  /** Entradas legitimas da consulta completa (formulario com captcha),
      em ordem: 1) link que a pagina-resumo do QR oferece (mesma sessao);
      2) enderecos oficiais da SEFAZ-SP (portal NFC-e: Consulta Publica
      em /NFCeConsultaPublica e /consulta); 3) a pagina .aspx direta;
      4) host sem www. A v1.24 tentava SO a .aspx, uma vez, e o erro era
      generico sem causa (video da Su: formulario nunca abriu). Cada
      entrada devolve {rotulo pro diagnostico, url} — rotulo sem
      chave/CPF/parametros. */
  public static List<String[]> urlsConsultaCompleta(
      String htmlResumo,String urlResumo){
    List<String[]> urls=new ArrayList<>();
    java.util.function.BiConsumer<String,String> add=(rotulo,url)->{
      for(String[] u:urls)if(u[1].equals(url))return;
      urls.add(new String[]{rotulo,url}); };
    String link=extrairLinkConsultaPublica(htmlResumo,urlResumo);
    if(link!=null)add.accept("Link da consulta pública na página do QR",link);
    String www="https://www.nfce.fazenda.sp.gov.br";
    add.accept("Consulta pública oficial (/NFCeConsultaPublica)",
      www+"/NFCeConsultaPublica");
    add.accept("Consulta pública oficial (/consulta)",www+"/consulta");
    add.accept("Página do formulário (ConsultaPublica.aspx)",
      www+"/NFCeConsultaPublica/Paginas/ConsultaPublica.aspx");
    add.accept("Consulta pública sem www",
      "https://nfce.fazenda.sp.gov.br/NFCeConsultaPublica");
    return urls;
  }
  /** Casa os descontos discriminados da consulta detalhada nos itens da
      pagina-resumo (codigo, depois nome+preco, depois posicao). So
      desconto que a SEFAZ discrimina; teto no desconto total da nota.
      Devolve quanto ficou discriminado no total. Nunca rateia. */
  public static long aplicarDescontosDetalhados(NotaQrInfo resumo,
      NotaQrInfo detalhada){
    if(resumo==null||detalhada==null)return 0;
    boolean[] usados=new boolean[resumo.itens.size()];
    for(int d=0;d<detalhada.itens.size();d++){
      ItemNotaQr det=detalhada.itens.get(d);
      if(det.descontoCentavos<=0)continue;
      int alvo=-1;
      for(int k=0;k<resumo.itens.size()&&alvo<0;k++){
        ItemNotaQr it=resumo.itens.get(k);
        if(usados[k]||it.descontoCentavos>0)continue;
        if(!det.codigo.isEmpty()&&det.codigo.equals(it.codigo)
            &&det.precoCentavos==it.precoCentavos)alvo=k; }
      for(int k=0;k<resumo.itens.size()&&alvo<0;k++){
        ItemNotaQr it=resumo.itens.get(k);
        if(usados[k]||it.descontoCentavos>0)continue;
        if(semAcento(det.nome).equals(semAcento(it.nome))
            &&det.precoCentavos==it.precoCentavos)alvo=k; }
      if(alvo<0&&d<resumo.itens.size()&&!usados[d]
          &&resumo.itens.get(d).descontoCentavos==0)alvo=d;
      if(alvo<0)continue;
      long jaDiscriminado=0;
      for(ItemNotaQr it:resumo.itens)jaDiscriminado+=it.descontoCentavos;
      long cabe=resumo.descontoCentavos>0
        ?resumo.descontoCentavos-jaDiscriminado:det.descontoCentavos;
      if(cabe<=0)break;
      resumo.itens.get(alvo).descontoCentavos=
        Math.min(det.descontoCentavos,cabe);
      usados[alvo]=true; }
    long discriminado=0;
    for(ItemNotaQr it:resumo.itens)discriminado+=it.descontoCentavos;
    resumo.descontoDiscriminadoCentavos=discriminado;
    resumo.descontoSemDonoCentavos=
      Math.max(0,resumo.descontoCentavos-discriminado);
    return discriminado;
  }
  /** Formulario da consulta publica por chave (ConsultaPublica.aspx):
      a SEFAZ pede a chave + codigo da imagem (captcha). O app busca o
      formulario do aparelho dela, mostra a imagem pra ELA digitar o
      codigo (tudo pelo app, sem chat) e envia. Leitura generica dos
      campos (ASP.NET muda nome de campo): hidden vao como vieram,
      campo da chave = maxlength 44 ou nome com "chave", captcha =
      nome com captcha/imagem/codigo, imagem = img perto do captcha. */
  public static final class FormularioConsultaPublica{
    public String acao=""; public final Map<String,String> campos=
      new LinkedHashMap<>();
    public String campoChave="",campoCaptcha="",urlImagemCaptcha="";
    /** Candidatas a imagem do captcha, da mais provavel pra menos
        (selos/logos excluidos). A primeira e urlImagemCaptcha; o app
        oferece "trocar imagem" percorrendo esta lista. */
    public final List<String> candidatasImagemCaptcha=new ArrayList<>();
    public int qtdCampos=0,qtdImagens=0;
    /** "imagem" (codigo digitado), "recaptcha", "hcaptcha" ou "".
        Diagnostico real v1.26: HTTP 200 rapido nas entradas oficiais,
        mas "sem a imagem do codigo" — o captcha pode vir via iframe,
        script (reCAPTCHA/hCaptcha), base64 ou fora do <form>. */
    public String tipoCaptcha="";
    /** Iframe do captcha (src absoluto), quando a imagem mora nele. */
    public String urlIframeCaptcha="";
    /** Captcha embutido data:image/...;base64 (sem o prefixo). */
    public String imagemCaptchaBase64="";
    /** Resumo seguro da estrutura: campos (nome/tipo/maxlength),
        imagens candidatas (host+caminho, sem query), iframes e
        scripts de captcha. Sem chave/CPF/valores de campo. */
    public String resumoEstrutura="";
    public boolean ehRecaptchaOuHcaptcha(){
      return "recaptcha".equals(tipoCaptcha)
        ||"hcaptcha".equals(tipoCaptcha); }
    public boolean utilizavel(){
      return !campoChave.isEmpty()&&!campoCaptcha.isEmpty()
        &&(!urlImagemCaptcha.isEmpty()
          ||!imagemCaptchaBase64.isEmpty()); }
    /** Por que o formulario nao serve, em palavras simples pro
        diagnostico (nunca erro generico sem causa). */
    public String motivoNaoUtilizavel(){
      if(utilizavel())return "";
      if(qtdCampos==0)return "a página veio sem formulário "
        +"(a SEFAZ pode ter barrado a abertura)";
      if(campoChave.isEmpty())return "o formulário veio sem o campo "
        +"da chave de 44 dígitos";
      if(ehRecaptchaOuHcaptcha())return "a SEFAZ pediu "
        +("recaptcha".equals(tipoCaptcha)?"reCAPTCHA":"hCaptcha")
        +" (verificação do Google/hCaptcha, sem imagem pra digitar)";
      if(campoCaptcha.isEmpty())return "o formulário veio sem o campo "
        +"do código da imagem";
      return "o formulário veio sem a imagem do código"; }
  }
  static int inteiroSeguro(String s){
    if(s==null)return 0;
    Matcher m=Pattern.compile("\\d+").matcher(s);
    if(!m.find())return 0;
    try{ return Integer.parseInt(m.group()); }catch(Exception e){ return 0; } }
  static String atributoHtml(String tag,String nome){
    Matcher m=Pattern.compile("(?i)\\b"+nome+"\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))")
      .matcher(tag);
    if(!m.find())return "";
    for(int g=1;g<=3;g++)if(m.group(g)!=null)
      return decodificarEntidadesHtml(m.group(g));
    return ""; }
  /** Host+caminho de uma URL, sem query (query pode carregar chave/
      guid de sessao: nao vai pro diagnostico). */
  static String caminhoSeguroUrl(String url,String urlPagina){
    if(url==null||url.isEmpty())return "";
    if(url.startsWith("data:")){
      int pv=url.indexOf(';');
      return (pv>0?url.substring(0,pv):"data:image")
        +" ("+(url.length()/1024)+" KB)"; }
    try{
      java.net.URL u=new java.net.URL(new java.net.URL(urlPagina),url);
      return u.getHost()+u.getPath();
    }catch(Exception e){
      String limpa=url.split("\\?")[0];
      return limpa.length()>90?limpa.substring(0,90):limpa; } }
  /** Resumo SEGURO da estrutura do formulario pro diagnostico que a
      Su envia direto pra Muse: nomes/tipos de campos, imagens
      candidatas (host+caminho), iframes e scripts de captcha.
      Nunca valores de campo, chave, CPF ou query string. */
  public static String resumoEstruturaFormulario(String html,String urlPagina){
    if(html==null||html.isEmpty())return "página vazia";
    String baixo=semAcento(html);
    StringBuilder sb=new StringBuilder();
    sb.append("html ").append(html.length()/1024).append(" KB");
    sb.append("; recaptcha=").append(baixo.contains("recaptcha")
      ||baixo.contains("g-recaptcha")?"sim":"não");
    sb.append("; hcaptcha=").append(baixo.contains("hcaptcha")
      ||baixo.contains("h-captcha")?"sim":"não");
    List<String> campos=new ArrayList<>();
    Matcher mi=Pattern.compile("(?is)<input\\b[^>]*>").matcher(html);
    while(mi.find()&&campos.size()<14){
      String tag=mi.group(0);
      String nome=atributoHtml(tag,"name");
      if(nome.isEmpty())nome=atributoHtml(tag,"id");
      if(nome.isEmpty())continue;
      String tipo=atributoHtml(tag,"type");
      String max=atributoHtml(tag,"maxlength");
      campos.add(nome+"("+(tipo.isEmpty()?"text":tipo)
        +(max.isEmpty()?"":",max"+max)+")"); }
    sb.append("; campos: ")
      .append(campos.isEmpty()?"nenhum":String.join(", ",campos));
    List<String> imagens=new ArrayList<>();
    Matcher mimg=Pattern.compile(
      "(?is)<(?:img|input)\\b[^>]*>").matcher(html);
    while(mimg.find()&&imagens.size()<10){
      String tag=mimg.group(0);
      String src=atributoHtml(tag,"src");
      if(src.isEmpty())src=atributoHtml(tag,"data-src");
      if(src.isEmpty())continue;
      String id=atributoHtml(tag,"id");
      imagens.add((id.isEmpty()?"":id+"=")
        +caminhoSeguroUrl(src,urlPagina)); }
    sb.append("; imagens: ")
      .append(imagens.isEmpty()?"nenhuma":String.join(", ",imagens));
    List<String> iframes=new ArrayList<>();
    Matcher mif=Pattern.compile("(?is)<iframe\\b[^>]*>").matcher(html);
    while(mif.find()&&iframes.size()<5){
      String src=atributoHtml(mif.group(0),"src");
      if(!src.isEmpty())iframes.add(caminhoSeguroUrl(src,urlPagina)); }
    if(!iframes.isEmpty())
      sb.append("; iframes: ").append(String.join(", ",iframes));
    List<String> scripts=new ArrayList<>();
    Matcher msc=Pattern.compile("(?is)<script\\b[^>]*>").matcher(html);
    while(msc.find()&&scripts.size()<6){
      String src=atributoHtml(msc.group(0),"src");
      String b=semAcento(src);
      if(b.contains("captcha")||b.contains("recaptcha")
          ||b.contains("hcaptcha"))
        scripts.add(caminhoSeguroUrl(src,urlPagina)); }
    if(!scripts.isEmpty())
      sb.append("; scripts captcha: ").append(String.join(", ",scripts));
    return sanitizarDiagnostico(sb.toString()); }
  public static FormularioConsultaPublica parseFormularioConsultaPublica(
      String html,String urlPagina){
    FormularioConsultaPublica form=new FormularioConsultaPublica();
    if(html==null)return form;
    form.resumoEstrutura=resumoEstruturaFormulario(html,urlPagina);
    String baixoHtml=semAcento(html);
    // reCAPTCHA/hCaptcha: nao ha imagem pra digitar — o app abre a
    // pagina numa WebView pra ela resolver na mesma sessao
    if(baixoHtml.contains("g-recaptcha")||baixoHtml.contains("recaptcha/api")
        ||baixoHtml.contains("google.com/recaptcha"))
      form.tipoCaptcha="recaptcha";
    else if(baixoHtml.contains("h-captcha")||baixoHtml.contains("hcaptcha.com"))
      form.tipoCaptcha="hcaptcha";
    String trecho=html;
    Matcher mf=Pattern.compile("(?is)<form\\b[^>]*>(.*?)</form>").matcher(html);
    String melhor=null; int melhorPontos=-1;
    while(mf.find()){
      String corpo=mf.group(0);
      String baixo=semAcento(corpo);
      int pontos=(baixo.contains("chave")?2:0)
        +(baixo.contains("captcha")||baixo.contains("imagem")?2:0)
        +(corpo.contains("__VIEWSTATE")?1:0);
      if(pontos>melhorPontos){ melhorPontos=pontos; melhor=corpo; } }
    if(melhor!=null){
      trecho=melhor;
      Matcher mTag=Pattern.compile("(?is)<form\\b[^>]*>").matcher(melhor);
      if(mTag.find()){
        String action=atributoHtml(mTag.group(0),"action");
        try{ form.acao=action.isEmpty()?urlPagina
          :new java.net.URL(new java.net.URL(urlPagina),action).toString(); }
        catch(Exception e){ form.acao=urlPagina; } } }
    if(form.acao.isEmpty())form.acao=urlPagina;
    // campos: primeiro no form escolhido; se chave/captcha nao
    // aparecerem nele, procura na pagina inteira (v1.26: HTTP 200
    // mas imagem nao reconhecida — estrutura pode fugir do form)
    int posCaptcha=-1;
    for(String escopo:new String[]{trecho,html}){
      Matcher mi=Pattern.compile("(?is)<input\\b[^>]*>").matcher(escopo);
      while(mi.find()){
        String tag=mi.group(0);
        if(escopo==trecho)form.qtdCampos++;
        String nome=atributoHtml(tag,"name");
        if(nome.isEmpty())nome=atributoHtml(tag,"id");
        if(nome.isEmpty())continue;
        String tipo=atributoHtml(tag,"type").toLowerCase(Locale.ROOT);
        String valor=atributoHtml(tag,"value");
        String nomeBaixo=semAcento(nome);
        if("hidden".equals(tipo)){
          if(escopo==trecho)form.campos.put(nome,valor); continue; }
        if("submit".equals(tipo)||"button".equals(tipo)
            ||"image".equals(tipo)){
          if(escopo==trecho&&!valor.isEmpty()
              &&!form.campos.containsKey(nome))
            form.campos.put(nome,valor);
          continue; }
        String maxlength=atributoHtml(tag,"maxlength");
        if(form.campoChave.isEmpty()
            &&(nomeBaixo.contains("chave")||"44".equals(maxlength))){
          form.campoChave=nome; continue; }
        if(form.campoCaptcha.isEmpty()
            &&(nomeBaixo.contains("captcha")||nomeBaixo.contains("imagem")
              ||nomeBaixo.contains("codigo")
              ||nomeBaixo.contains("validacao"))){
          form.campoCaptcha=nome;
          if(escopo==html)posCaptcha=mi.start();
          continue; }
        if(escopo==trecho&&!valor.isEmpty())form.campos.put(nome,valor); }
      if(!form.campoChave.isEmpty()&&!form.campoCaptcha.isEmpty())break; }
    if(posCaptcha<0&&!form.campoCaptcha.isEmpty()){
      int idx=html.indexOf(form.campoCaptcha);
      if(idx>=0)posCaptcha=idx; }
    // iframe do captcha: a imagem pode morar dentro dele; o app
    // busca o iframe na mesma sessao e procura a imagem la dentro
    Matcher mif=Pattern.compile("(?is)<iframe\\b[^>]*>").matcher(html);
    while(mif.find()){
      String tag=mif.group(0);
      String src=atributoHtml(tag,"src");
      if(src.isEmpty())continue;
      String pista=semAcento(tag);
      if(pista.contains("captcha")||pista.contains("recaptcha")
          ||pista.contains("hcaptcha")||pista.contains("codigo")
          ||pista.contains("imagem")){
        try{ form.urlIframeCaptcha=new java.net.URL(
          new java.net.URL(urlPagina),src).toString(); }
        catch(Exception e){}
        break; } }
    // Imagem do captcha por PONTUACAO na PAGINA INTEIRA (nao so no
    // form): img src/data-src/data-original/srcset, input type=image
    // e background-image de style. Selos/logos excluidos (print v1.23
    // AAA); base64 embutido entra como imagem pronta.
    List<String[]> candidatas=new ArrayList<>(); // [pontos, src]
    List<String[]> candidatasBase64=new ArrayList<>();
    Matcher mimg=Pattern.compile(
      "(?is)<(?:img|input|div|span)\\b[^>]*>").matcher(html);
    while(mimg.find()){
      String tag=mimg.group(0);
      String tagBaixo=tag.toLowerCase(Locale.ROOT);
      boolean ehImg=tagBaixo.startsWith("<img");
      boolean ehInputImagem=tagBaixo.startsWith("<input")
        &&"image".equalsIgnoreCase(atributoHtml(tag,"type"));
      String src="";
      if(ehImg||ehInputImagem){
        src=atributoHtml(tag,"src");
        if(src.isEmpty())src=atributoHtml(tag,"data-src");
        if(src.isEmpty())src=atributoHtml(tag,"data-original");
        if(src.isEmpty()){
          String srcset=atributoHtml(tag,"srcset");
          if(!srcset.isEmpty())src=srcset.split(",")[0].trim()
            .split("\\s+")[0]; }
      }else{
        // background-image:url(...) em div/span do captcha
        Matcher mbg=Pattern.compile(
          "(?is)background(?:-image)?\\s*:\\s*url\\(\\s*['\"]?([^'\")]+)")
          .matcher(tag);
        if(mbg.find())src=mbg.group(1).trim(); }
      if(src.isEmpty())continue;
      if(ehImg)form.qtdImagens++;
      String pista=semAcento(tag);
      boolean pistaCaptcha=pista.contains("captcha");
      if(!pistaCaptcha&&(pista.contains("acessibilidade")
          ||pista.contains("aprovado")||pista.contains("selo")
          ||pista.contains("brasao")||pista.contains("logo")
          ||pista.contains("rodape")||pista.contains("footer")
          ||pista.contains("banner")||pista.contains("header")
          ||pista.contains("aaa")))continue;
      int pontos=0;
      if(pistaCaptcha)pontos+=100;
      if(pista.contains("codigo")||pista.contains("seguranca")
          ||pista.contains("validacao"))pontos+=60;
      if(pista.contains("imagem"))pontos+=10;
      if(ehInputImagem)pontos+=30;
      String srcBaixo=semAcento(src);
      if(srcBaixo.contains(".aspx")||srcBaixo.contains(".ashx")
          ||srcBaixo.contains("guid")||srcBaixo.contains("?"))
        pontos+=20;
      else if(srcBaixo.matches(".*\\.(png|jpe?g|gif|svg)(\\?.*)?$"))
        pontos-=10;
      int larg=inteiroSeguro(atributoHtml(tag,"width"));
      int alt=inteiroSeguro(atributoHtml(tag,"height"));
      if(larg>=80&&larg<=320&&alt>=25&&alt<=100)pontos+=20;
      if(larg>0&&alt>0&&(larg<60||alt<20))pontos-=20;
      if(posCaptcha>=0){
        int dist=Math.abs(mimg.start()-posCaptcha);
        if(dist<600)pontos+=50;
        else if(dist<2500)pontos+=30;
        else if(dist<6000)pontos+=15; }
      if(src.startsWith("data:image")){
        int virgula=src.indexOf(',');
        if(virgula>0&&src.substring(0,virgula).contains("base64"))
          candidatasBase64.add(new String[]{String.valueOf(pontos),
            src.substring(virgula+1)});
        continue; }
      candidatas.add(new String[]{String.valueOf(pontos),src}); }
    candidatas.sort((a,b)->Integer.parseInt(b[0])-Integer.parseInt(a[0]));
    for(String[] c:candidatas){
      if(Integer.parseInt(c[0])<25
          &&!form.candidatasImagemCaptcha.isEmpty())continue;
      if(form.candidatasImagemCaptcha.size()>=4)break;
      try{
        String absoluta=new java.net.URL(
          new java.net.URL(urlPagina),c[1]).toString();
        if(!form.candidatasImagemCaptcha.contains(absoluta))
          form.candidatasImagemCaptcha.add(absoluta);
      }catch(Exception e){} }
    if(!form.candidatasImagemCaptcha.isEmpty())
      form.urlImagemCaptcha=form.candidatasImagemCaptcha.get(0);
    if(!candidatasBase64.isEmpty()){
      candidatasBase64.sort(
        (a,b)->Integer.parseInt(b[0])-Integer.parseInt(a[0]));
      // base64 so vence se tiver pista/proximidade de verdade ou se
      // nao houver imagem por URL
      if(form.urlImagemCaptcha.isEmpty()
          ||Integer.parseInt(candidatasBase64.get(0)[0])>=60)
        form.imagemCaptchaBase64=candidatasBase64.get(0)[1]; }
    if(form.tipoCaptcha.isEmpty()
        &&(!form.urlImagemCaptcha.isEmpty()
          ||!form.imagemCaptchaBase64.isEmpty()))
      form.tipoCaptcha="imagem";
    return form;
  }
}

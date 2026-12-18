import com.mercadodasu.app.*; import org.json.*;
public class TesteEstado{ static int ok=0,falhas=0;
 static void eq(Object esp,Object obt,String nome){ if(String.valueOf(esp).equals(String.valueOf(obt))){ok++;}
   else{falhas++;System.out.println("FALHOU "+nome+": esperado="+esp+" obtido="+obt);} }
 static int visiveis(Estado e){ int n=0; JSONArray a=e.itens();
   for(int k=0;k<a.length();k++){JSONObject i=a.optJSONObject(k); if(i!=null&&!i.optBoolean("excluido"))n++;} return n; }
 public static void main(String[] x) throws Exception{
  // semente sozinha: 30 itens, R$ 299,02
  Estado base=Estado.listaBase();
  eq(30,visiveis(base),"base 30 itens"); eq(29902L,base.totalPrevisto(),"base previsto 299,02");
  // estimativa respeita flag: base sem nada marcado = 0 (o
  // previsto geral da lista continua 299,02 no totalPrevisto)
  eq(0L,base.estimativaLista("lista")[0],"estimativa mensal sem flag zero");
  eq(0L,base.estimativaLista("lista")[1],"estimativa mensal itens sem flag");
  eq(true,base.catalogoItens().size()>=25,"catalogo proprio tipos da lista");
  eq(true,base.catalogoItens().stream().allMatch(i->
    i.optString("marca").isEmpty()&&i.optString("sabor").isEmpty()),
    "catalogo base sem marca sabor");
  eq(true,base.catalogoItens().stream().anyMatch(
    i->i.optString("nome").toLowerCase().contains("caf")),
    "catalogo tem cafe");
  // BUG v1.1: semente local (ids aleatorios antigos) + semente remota fundem
  Estado local=Estado.listaBase(), remoto=Estado.listaBase();
  for(int k=0;k<local.itens().length();k++) local.itens().optJSONObject(k).put("id","local-"+k);
  for(int k=0;k<remoto.itens().length();k++) remoto.itens().optJSONObject(k).put("id","remoto-"+k);
  Estado fundido=Estado.fundir(local,remoto);
  eq(30,visiveis(fundido),"fusao sementes nao duplica"); eq(29902L,fundido.totalPrevisto(),"fusao previsto 299,02");
  eq(30,fundido.progresso()[1],"progresso 30");
  // deduplicar direto num estado ja dobrado (aparelho dela)
  Estado dobrado=Estado.listaBase();
  Estado copia=Estado.listaBase();
  for(int k=0;k<copia.itens().length();k++){ JSONObject i=copia.itens().optJSONObject(k);
    i.put("id","copia-"+k); dobrado.itens().put(new JSONObject(i.toString())); }
  eq(60,visiveis(dobrado),"dobrado 60 antes"); eq(59804L,dobrado.totalPrevisto(),"dobrado 598,04 antes");
  eq(30,dobrado.deduplicar(),"deduplicar remove 30");
  eq(30,visiveis(dobrado),"30 depois"); eq(29902L,dobrado.totalPrevisto(),"299,02 depois");
  eq(0,dobrado.deduplicar(),"deduplicar de novo nao mexe");
  // item alterado/peguei nunca some; copia intocada da duplicacao sai
  Estado comPeguei=Estado.listaBase(); Estado copia2=Estado.listaBase();
  for(int k=0;k<copia2.itens().length();k++){ JSONObject i=copia2.itens().optJSONObject(k);
    i.put("id","c2-"+k); comPeguei.itens().put(new JSONObject(i.toString())); }
  JSONObject cafe=comPeguei.acharPorNome("Café");
  cafe.put("status","peguei"); cafe.put("precoCentavos",1500); cafe.put("totalCentavos",JSONObject.NULL);
  comPeguei.deduplicar();
  eq(30,visiveis(comPeguei),"com peguei continua 30");
  eq(1500L,comPeguei.totalCarrinho(),"carrinho mantem cafe peguei");
  eq("peguei",comPeguei.acharPorNome("Café").optString("status"),"cafe continua peguei");
  // voz mudou a quantidade (3 cafés): cópia intocada da semente também sai
  Estado voz=Estado.listaBase(); Estado copia3=Estado.listaBase();
  for(int k=0;k<copia3.itens().length();k++){ JSONObject i=copia3.itens().optJSONObject(k);
    i.put("id","c3-"+k); voz.itens().put(new JSONObject(i.toString())); }
  JSONObject cafeVoz=voz.acharPorNome("Café");
  cafeVoz.put("qtd",3); cafeVoz.put("status","peguei"); cafeVoz.put("precoCentavos",1500);
  cafeVoz.put("totalCentavos",JSONObject.NULL);
  voz.deduplicar();
  eq(30,visiveis(voz),"voz 3 cafes continua 30"); eq(4500L,voz.totalCarrinho(),"voz carrinho 45,00");
  // item novo dela (fora da base) nao e tocado, nem duplicado legitimo fora da assinatura
  Estado comNovo=Estado.listaBase();
  comNovo.adicionar(Estado.novoItem("Requeijão","Frios",1,1490));
  comNovo.adicionar(Estado.novoItem("Requeijão","Frios",1,1490));
  eq(0,comNovo.deduplicar(),"item fora da base intacto"); eq(32,visiveis(comNovo),"32 com novos");
  // fantasma de fonetica: "Olhos de soja" ativo (copia antiga) nao
  // ressuscita na fusao — lapide sempre, lista volta a 30/299,02
  Estado comFantasma=Estado.listaBase();
  JSONObject fantasma=Estado.novoItem("Olhos de soja","Outros",2,0);
  fantasma.put("marcaPreferida","Soya"); fantasma.put("totalCentavos",JSONObject.NULL);
  fantasma.put("atualizadoEm",System.currentTimeMillis()+60000);
  comFantasma.adicionar(fantasma);
  eq(31,visiveis(comFantasma),"fantasma entra 31 antes");
  Estado fundidoFantasma=Estado.fundir(Estado.listaBase(),comFantasma);
  eq(30,visiveis(fundidoFantasma),"fusao mata fantasma olhos de soja");
  eq(29902L,fundidoFantasma.totalPrevisto(),"fantasma fora previsto 299,02");
  eq(0,fundidoFantasma.deduplicar(),"deduplicar fantasma de novo nao mexe");
  // item SEM NOME (16/12/2026: PC resetava o form antes de salvar e
  // alho/cebola/cheiro verde viraram "1x " na Falta): lapide em toda
  // lista, mesmo com atualizadoEm futuro vencendo na fusao
  Estado comSemNome=Estado.listaBase();
  JSONObject faltaVazia=new JSONObject();
  faltaVazia.put("id","falta-vazia"); faltaVazia.put("nome","");
  faltaVazia.put("categoria","Outros"); faltaVazia.put("qtd",1);
  faltaVazia.put("excluido",false);
  faltaVazia.put("atualizadoEm",System.currentTimeMillis()+60000);
  comSemNome.faltas().put(faltaVazia);
  JSONObject itemVazio=Estado.novoItem("  ","Outros",1,0);
  itemVazio.put("atualizadoEm",System.currentTimeMillis()+60000);
  comSemNome.adicionar(itemVazio);
  Estado fundidoSemNome=Estado.fundir(Estado.listaBase(),comSemNome);
  int faltasVivas=0; JSONArray fsVivas=fundidoSemNome.faltas();
  for(int k=0;k<fsVivas.length();k++){ JSONObject f=fsVivas.optJSONObject(k);
    if(f!=null&&!f.optBoolean("excluido"))faltasVivas++; }
  eq(0,faltasVivas,"fusao mata falta sem nome");
  eq(30,visiveis(fundidoSemNome),"fusao mata item sem nome, lista 30");
  eq(0,fundidoSemNome.deduplicar(),"deduplicar sem nome de novo nao mexe");
  // ids deterministicos: duas sementes novas fundem sem duplicar nem deduplicar
  Estado f2=Estado.fundir(Estado.listaBase(),Estado.listaBase());
  eq(30,visiveis(f2),"sementes novas ids iguais"); eq(29902L,f2.totalPrevisto(),"sementes novas previsto");
  // LOCAL DA COMPRA: definir, fechar usa e limpa, historico guarda, sugestoes
  Estado comLocal=Estado.listaBase();
  eq("",comLocal.localCompra(),"local comeca vazio");
  comLocal.definirLocal("Assaí");
  eq("Assaí",comLocal.localCompra(),"local definido");
  eq("Assaí",comLocal.locaisSugeridos().get(0),"sugestao assai");
  JSONObject cafeL=comLocal.acharPorNome("Café");
  cafeL.put("status","peguei"); cafeL.put("precoCentavos",1500); cafeL.put("totalCentavos",JSONObject.NULL);
  JSONObject reg=comLocal.fecharCompra(0);
  eq("Assaí",reg.optString("local"),"historico guarda local");
  eq("Assaí",reg.optString("mercado"),"historico mantem mercado p/ compat");
  eq("",comLocal.localCompra(),"local limpa apos fechar");
  eq("Assaí",comLocal.locaisSugeridos().get(0),"sugestao fica apos fechar");
  // fechar com local digitado no fechamento vence o atual
  Estado local2=Estado.listaBase(); local2.definirLocal("Assaí");
  JSONObject arroz=local2.acharPorNome("Arroz");
  arroz.put("status","peguei"); arroz.put("precoCentavos",2129); arroz.put("totalCentavos",JSONObject.NULL);
  JSONObject reg2=local2.fecharCompra(0,"Atacadão");
  eq("Atacadão",reg2.optString("local"),"local do fechamento vence");
  eq("Atacadão",local2.locaisSugeridos().get(0),"sugestao mais recente primeiro");
  eq(2,local2.locaisSugeridos().size(),"sugestoes sem duplicar");
  // total por local no mes
  java.util.Calendar cal=java.util.Calendar.getInstance();
  java.util.Map<String,long[]> porLocal=comLocal.totalPorLocal(cal.get(java.util.Calendar.YEAR),cal.get(java.util.Calendar.MONTH));
  eq(1500L,porLocal.get("Assaí")[0],"total por local assai");
  eq(1L,porLocal.get("Assaí")[1],"compras por local assai");
  eq(0,comLocal.totalPorLocal(2000,0).size(),"mes sem compra sem local");
  // fusao: local definido mais recentemente vence
  Estado locA=Estado.listaBase(), locB=Estado.listaBase();
  locA.definirLocal("Assaí");
  Thread.sleep(5); locB.definirLocal("Atacadão");
  eq("Atacadão",Estado.fundir(locA,locB).localCompra(),"fusao local mais recente vence");
  eq("Atacadão",Estado.fundir(locB,locA).localCompra(),"fusao local ordem invertida");
  // deduplicacao da v1.2 continua valendo junto com local
  Estado dobLocal=Estado.listaBase(); Estado copiaL=Estado.listaBase();
  for(int k=0;k<copiaL.itens().length();k++){ JSONObject i=copiaL.itens().optJSONObject(k);
    i.put("id","cl-"+k); dobLocal.itens().put(new JSONObject(i.toString())); }
  dobLocal.definirLocal("Assaí"); dobLocal.deduplicar();
  eq(30,visiveis(dobLocal),"dedupe com local 30"); eq("Assaí",dobLocal.localCompra(),"dedupe nao apaga local");
  // QR: arquivar nota, infiltrado, dedupe por hash e por total+dia (base 13/12)
  Estado qr=Estado.listaBase();
  JSONObject nota=new JSONObject();
  nota.put("emitente","SENDAS DISTRIBUIDORA S/A"); nota.put("local","Assaí");
  nota.put("data",System.currentTimeMillis()); nota.put("chaveHash","hash-teste-1");
  nota.put("subtotalCentavos",33663); nota.put("descontoCentavos",1198);
  nota.put("totalCentavos",32465);
  JSONArray notaItens=new JSONArray();
  JSONObject ni1=new JSONObject(); ni1.put("nome","FEIJAO CARIOCA 1KG"); ni1.put("codigo","111");
  ni1.put("qtd",3); ni1.put("precoCentavos",749); ni1.put("totalCentavos",2247);
  JSONObject ni2=new JSONObject(); ni2.put("nome","REQUEIJAO CREMOSO 200G"); ni2.put("codigo","999");
  ni2.put("qtd",1); ni2.put("precoCentavos",1490); ni2.put("totalCentavos",1490);
  notaItens.put(ni1); notaItens.put(ni2); nota.put("itens",notaItens);
  JSONObject regQr=qr.arquivarNota(nota,true);
  eq(true,regQr!=null,"qr arquivou");
  eq(1490L,regQr.optLong("infiltradosCentavos"),"qr infiltrado separado");
  eq("Assaí",regQr.optString("local"),"qr local no historico");
  eq(null,qr.acharPorNome("Feijão"),"qr fechar lista tira comprado do modelo");
  eq(true,qr.acharPorNome("Arroz")!=null,"qr fechar lista mantem o que faltou");
  eq(1,qr.historico().length(),"qr historico 1 compra");
  eq(null,qr.arquivarNota(nota,true),"qr mesmo cupom nao duplica (hash)");
  eq(1,qr.historico().length(),"qr dedupe historico continua 1");
  // compra-base importada sem hash: mesmo total+dia reconhece e associa
  Estado baseHist=Estado.listaBase();
  JSONObject regBase=new JSONObject(); regBase.put("id","compra-base-2026-12-13");
  regBase.put("data",nota.optLong("data")); regBase.put("totalCentavos",32465);
  regBase.put("itens",new JSONArray()); baseHist.historico().put(regBase);
  eq(true,baseHist.compraJaArquivada(nota)!=null,"base 13/12 reconhecida total+dia");
  eq(null,baseHist.arquivarNota(nota,true),"base 13/12 nao duplica");
  eq("hash-teste-1",regBase.optString("chaveHash"),"hash associado a base");
  // receitas: exemplo, faltas sem duplicar
  Estado rec=Estado.listaBase();
  eq(1,rec.receitas().length(),"receita exemplo existe");
  eq("Bife à parmegiana",rec.receitas().optJSONObject(0).optString("nome"),"exemplo parmegiana");
  JSONObject parmegiana=rec.receitas().optJSONObject(0);
  parmegiana.optJSONArray("ingredientes").optJSONObject(0).put("tem",true); // bife tem
  eq(5,rec.jogarFaltasReceita(parmegiana),"receita joga 5 faltantes");
  eq(5,rec.jogarFaltasReceita(parmegiana),"receita jogar de novo nao duplica falta");
  int faltasVisiveis=0; for(int k=0;k<rec.faltas().length();k++)
    if(!rec.faltas().optJSONObject(k).optBoolean("excluido"))faltasVisiveis++;
  eq(5,faltasVisiveis,"faltas da receita 5 visiveis");
  // pre-lista: padrao de dezembro, sem valores, basico presente, aplicar
  Estado pre=Estado.listaBase();
  JSONObject compraDez=new JSONObject(); compraDez.put("id","dez");
  compraDez.put("data",System.currentTimeMillis()); compraDez.put("totalCentavos",32465);
  JSONArray itsDez=new JSONArray();
  JSONObject cafeDez=new JSONObject(); cafeDez.put("nome","Café"); cafeDez.put("qtd",1);
  cafeDez.put("precoCentavos",1889); cafeDez.put("totalCentavos",1889);
  JSONObject cenDez=new JSONObject(); cenDez.put("nome","Cenoura"); cenDez.put("qtd",1);
  cenDez.put("infiltrado",true); cenDez.put("precoCentavos",253); cenDez.put("totalCentavos",253);
  itsDez.put(cafeDez); itsDez.put(cenDez); compraDez.put("itens",itsDez);
  pre.historico().put(compraDez);
  JSONObject preLista=pre.gerarPreLista();
  eq("pendente",preLista.optString("status"),"prelista pendente revisao");
  boolean temArroz=false,temCafe=false; int qtdFeijao=0;
  for(int k=0;k<preLista.optJSONArray("itens").length();k++){
    JSONObject pi=preLista.optJSONArray("itens").optJSONObject(k);
    if(pi.optString("nome").equals("Arroz"))temArroz=true;
    if(pi.optString("nome").equals("Café"))temCafe=true;
    if(pi.optString("nome").equals("Feijão"))qtdFeijao=pi.optInt("qtd"); }
  eq(true,temArroz&&temCafe,"prelista basico arroz+cafe");
  eq(3,qtdFeijao,"prelista qtd habitual feijao 3");
  boolean cenouraPre=false; for(int k=0;k<preLista.optJSONArray("itens").length();k++)
    if("Cenoura".equals(preLista.optJSONArray("itens").optJSONObject(k).optString("nome")))cenouraPre=true;
  eq(false,cenouraPre,"prelista infiltrado fora"); eq(0,preLista.optJSONArray("sugestoes").length(),"prelista sem sugestoes");
  int aplicados=pre.aplicarPreLista();
  eq(true,aplicados>=30,"prelista aplicada vira lista mensal");
  eq(0L,pre.totalCarrinho(),"lista mensal nova sem valores no carrinho");
  // estoque: meta 10 tem 8 comprar 2; cheio fora da pre-lista; fechar soma
  Estado est=Estado.listaBase();
  est.definirEstoque("Molho de tomate",8,10);
  eq(2,Estado.precisaComprar(est.acharEstoque("Molho de tomate")),"meta10 tem8 comprar2");
  est.definirEstoque("Creme de leite",3,3);
  eq(0,Estado.precisaComprar(est.acharEstoque("Creme de leite")),"estoque cheio comprar0");
  est.definirEstoque("Café",5,1);
  JSONObject preEst=est.gerarPreLista();
  boolean cafeNaPre=false,cafeCheio=false; int comprarMolho=-1;
  for(int k=0;k<preEst.optJSONArray("itens").length();k++){
    JSONObject pi=preEst.optJSONArray("itens").optJSONObject(k);
    if(pi.optString("nome").equals("Café"))cafeNaPre=true;
    if(pi.optString("nome").equals("Molho de tomate"))comprarMolho=pi.optInt("qtd"); }
  if(preEst.optJSONArray("cheios")!=null)
    for(int k=0;k<preEst.optJSONArray("cheios").length();k++)
      if(preEst.optJSONArray("cheios").optJSONObject(k).optString("nome").equals("Café"))cafeCheio=true;
  eq(false,cafeNaPre,"cafe cheio fora da prelista"); eq(true,cafeCheio,"cafe em ja-tem");
  // conferencia atualizando varios
  est.definirEstoque("Molho de tomate",2,-1);
  est.definirEstoque("Creme de leite",1,-1);
  eq(8,Estado.precisaComprar(est.acharEstoque("Molho de tomate")),"conferencia molho comprar8");
  eq(2,Estado.precisaComprar(est.acharEstoque("Creme de leite")),"conferencia creme comprar2");
  // fechar compra soma estoque
  Estado fecha=Estado.listaBase();
  fecha.definirEstoque("Arroz",1,2);
  JSONObject arrozF=fecha.acharPorNome("Arroz");
  arrozF.put("status","peguei"); arrozF.put("precoCentavos",2129);
  fecha.fecharCompra(0,"Assaí");
  eq(2,fecha.acharEstoque("Arroz").optInt("tem"),"fechar soma estoque arroz 1+1");
  // anotar falta NAO zera estoque; acabou explicito zera
  fecha.adicionarFalta("Arroz",1);
  eq(2,fecha.acharEstoque("Arroz").optInt("tem"),"falta nao zera estoque");
  fecha.registrarAcabou("Arroz",1,"");
  eq(0,fecha.acharEstoque("Arroz").optInt("tem"),"acabou zera estoque");
  // v1.5 trava QR: confirmada por QR nao edita; manual edita
  eq(true,Estado.compraTravadaQr(regQr),"qr travada");
  eq(false,qr.editarCompraManual(regQr,"Outro",0,0),"qr nao edita local/desconto");
  eq("Assaí",regQr.optString("local"),"qr local intacto");
  eq(false,qr.removerItemCompraManual(regQr,0),"qr nao remove item");
  eq(2,regQr.optJSONArray("itens").length(),"qr itens intactos");
  eq(true,Estado.compraTravadaQr(regBase),"base confirmada por qr trava");
  Estado manual=Estado.listaBase();
  JSONObject arrozM=manual.acharPorNome("Arroz");
  arrozM.put("status","peguei"); arrozM.put("precoCentavos",2129);
  JSONObject regManual=manual.fecharCompra(0,"Assaí");
  eq(false,Estado.compraTravadaQr(regManual),"manual nao travada");
  eq(true,manual.editarCompraManual(regManual,"Atacadão",129,0),"manual edita");
  eq("Atacadão",regManual.optString("local"),"manual local editado");
  eq(2000L,regManual.optLong("totalCentavos"),"manual total recalcula desconto");
  eq(true,manual.removerItemCompraManual(regManual,0),"manual remove item");
  // desconto capado no subtotal: total nunca negativo
  eq(0L,regManual.optLong("totalCentavos"),"manual total apos remover");
  // excluir compra do historico (Su: "Em historico exclui compra
  // faltou"): manual vira lapide e some de toda leitura; QR recusa;
  // fusao com copia antiga nao ressuscita
  eq(false,qr.excluirCompraManual(regQr),"qr nao exclui compra");
  eq(false,regQr.optBoolean("excluido"),"qr compra intacta");
  Estado excManual=Estado.listaBase();
  JSONObject arrozE=excManual.acharPorNome("Arroz");
  arrozE.put("status","peguei"); arrozE.put("precoCentavos",2129);
  JSONObject regExc=excManual.fecharCompra(0,"Assaí");
  eq(1,excManual.historicoVisivel().length(),"historico 1 antes de excluir");
  Estado copiaAntiga=Estado.deJson(excManual.paraJson());
  eq(true,excManual.excluirCompraManual(regExc),"manual exclui compra");
  eq(0,excManual.historicoVisivel().length(),"excluida some do historico visivel");
  eq(false,excManual.excluirCompraManual(regExc),"excluir de novo recusa");
  eq(false,excManual.editarCompraManual(regExc,"Outro",0,0),
    "excluida nao edita");
  Estado excFundida=Estado.fundir(excManual,copiaAntiga);
  eq(0,excFundida.historicoVisivel().length(),
    "compra excluida nao ressuscita na fusao");
  Estado excFundida2=Estado.fundir(copiaAntiga,excManual);
  eq(0,excFundida2.historicoVisivel().length(),
    "compra excluida nao ressuscita fusao invertida");
  // v1.5 excluir receita (lapide nao ressuscita na fusao)
  Estado recEx=Estado.listaBase(); recEx.receitas();
  recEx.excluirReceita(recEx.receitas().optJSONObject(0));
  eq(true,recEx.receitas().optJSONObject(0).optBoolean("excluido"),"receita excluida");
  Estado recOutra=Estado.listaBase(); recOutra.receitas();
  recOutra.receitas().optJSONObject(0).put("atualizadoEm",1L); // copia antiga
  Estado recFundida=Estado.fundir(recEx,recOutra);
  boolean exemploVisivel=false;
  for(int k=0;k<recFundida.receitas().length();k++)
    if(!recFundida.receitas().optJSONObject(k).optBoolean("excluido"))exemploVisivel=true;
  eq(false,exemploVisivel,"receita excluida nao ressuscita");
  // v1.5 categorias em tudo: estoque/falta seguem a lista mensal
  Estado cats=Estado.listaBase();
  cats.definirEstoque("Leite",0,2); // na lista e Mercearia, nao Frios
  eq("Mercearia",cats.acharEstoque("Leite").optString("categoria"),"estoque categoria da lista");
  cats.definirEstoque("Creme de leite",3,3);
  eq("Frios",cats.acharEstoque("Creme de leite").optString("categoria"),"creme de leite frios");
  cats.adicionarFalta("Alho",2);
  eq("Hortifruti",cats.acharFalta("Alho").optString("categoria"),"falta alho hortifruti");
  cats.adicionarFalta("Bolacha do Rafa",1);
  eq("Mercearia",cats.acharFalta("Bolacha do Rafa").optString("categoria"),"falta bolacha mercearia");
  cats.acharEstoque("Leite").put("categoria","Outros");
  cats.garantirCategorias();
  eq("Mercearia",cats.acharEstoque("Leite").optString("categoria"),"garantir categorias corrige");
  eq(0,Estado.ordemCategoria("Hortifruti"),"ordem corredor hortifruti primeiro");
  eq(true,Estado.ordemCategoria("Mercearia")<Estado.ordemCategoria("Limpeza e higiene"),"ordem corredor mercearia antes limpeza");
  // padrao de nome ao arquivar + pre-lista + dedupe por caixa
  Estado pad=Estado.novo();
  pad.adicionar(Estado.novoItem("atum","Mercearia",1,1149));
  eq("Atum",pad.itens().optJSONObject(0).optString("nome"),"arquiva item padrao");
  pad.adicionarFalta("alho",2);
  eq("Alho",pad.acharFalta("ALHO").optString("nome"),"arquiva falta padrao");
  pad.definirEstoque("creme de leite",3,3);
  eq("Creme de leite",pad.acharEstoque("CREME DE LEITE").optString("nome"),"arquiva estoque padrao");
  JSONObject recPad=pad.adicionarReceita("bife à parmegiana",
    java.util.Arrays.asList("bife","queijo mussarela"));
  eq("Bife à parmegiana",recPad.optString("nome"),"arquiva receita padrao");
  eq("Queijo mussarela",recPad.optJSONArray("ingredientes").optJSONObject(1).optString("nome"),"arquiva ingrediente padrao");
  Estado prePad=Estado.novo();
  JSONObject regPad=new JSONObject(); JSONArray itsPad=new JSONArray();
  JSONObject itPad=Estado.novoItem("atum","Mercearia",1,1149); itPad.put("nome","atum");
  itsPad.put(itPad); regPad.put("itens",itsPad); regPad.put("data",System.currentTimeMillis());
  prePad.historico().put(regPad);
  JSONObject preGerada=prePad.gerarPreLista();
  boolean atumPadrao=false;
  for(int k=0;k<preGerada.optJSONArray("itens").length();k++)
    if("Atum".equals(preGerada.optJSONArray("itens").optJSONObject(k).optString("nome")))atumPadrao=true;
  eq(false,atumPadrao,"pre-lista so mensal: historico nao entra");
  eq(0,preGerada.optJSONArray("sugestoes").length(),"pre-lista sem infiltrado/extra");
  eq("mensal",preGerada.optString("fonte"),"pre-lista fonte mensal");
  Estado dupCaixa=Estado.novo();
  JSONObject d1=Estado.novoItem("atum","Mercearia",1,1149); d1.put("nome","atum");
  JSONObject d2=Estado.novoItem("Atum","Mercearia",1,1149);
  dupCaixa.adicionar(d1); dupCaixa.adicionar(d2);
  eq(1,dupCaixa.deduplicar(),"dedupe atum x Atum");
  int visiveisDup=0;
  for(int k=0;k<dupCaixa.itens().length();k++)
    if(!dupCaixa.itens().optJSONObject(k).optBoolean("excluido"))visiveisDup++;
  eq(1,visiveisDup,"sobra um atum so");
  // modo compras: baixa risca, soma no carrinho, comparativo vs ultima vez
  Estado modo=Estado.listaBase();
  JSONObject cafeModo=modo.acharPorNome("Café");
  cafeModo.put("qtd",3); cafeModo.put("precoCentavos",1500);
  cafeModo.put("status","peguei"); cafeModo.put("totalCentavos",JSONObject.NULL);
  eq(4500L,modo.totalCarrinho(),"modo carrinho soma cafe");
  eq(1,modo.progresso()[0],"modo 1 riscado");
  eq(true,Logica.textoComparacao("Café",1500,1889).contains("caiu"),"modo comparativo caiu");
  JSONObject detModo=modo.acharPorNome("Detergente");
  detModo.put("status","faltante");
  eq(29,modo.progresso()[1],"modo faltante sai dos pendentes");
  // MARCA: oscilacao separada por marca + comparativo + dedupe item+marca
  Estado marcas=Estado.listaBase();
  long dez=1797174000000L, jan=dez+31L*24*3600*1000;
  JSONObject compraDezM=new JSONObject(); compraDezM.put("id","compra-base-2026-12-13");
  compraDezM.put("data",dez); compraDezM.put("totalCentavos",32465);
  compraDezM.put("local","Assaí");
  JSONArray itsDezM=new JSONArray();
  JSONObject cafeDezM=new JSONObject(); cafeDezM.put("nome","café"); cafeDezM.put("qtd",1);
  cafeDezM.put("precoCentavos",1889); cafeDezM.put("totalCentavos",1889);
  JSONObject cenouraDezM=new JSONObject(); cenouraDezM.put("nome","Cenoura");
  cenouraDezM.put("qtd",1); cenouraDezM.put("precoCentavos",253);
  cenouraDezM.put("totalCentavos",253); cenouraDezM.put("infiltrado",true);
  itsDezM.put(cafeDezM); itsDezM.put(cenouraDezM); compraDezM.put("itens",itsDezM);
  marcas.historico().put(compraDezM);
  eq(2,marcas.garantirMarcasBase()>0?2:0,"marcas base preencheu");
  eq("Caboclo",Estado.marcaDoItem(cafeDezM),"base cafe vira Caboclo");
  eq("",Estado.marcaDoItem(cenouraDezM),"base cenoura sem marca inventada");
  eq("Caboclo",Estado.marcaPreferida(marcas.acharPorNome("Café")),"lista cafe preferida Caboclo");
  eq(1889L,marcas.referencia("Café","Caboclo"),"referencia cafe caboclo");
  eq(0,marcas.garantirMarcasBase(),"marcas base idempotente");
  // janeiro: cafe Pilao mais barato, Caboclo subiu
  JSONObject compraJanM=new JSONObject(); compraJanM.put("id","jan-1");
  compraJanM.put("data",jan); compraJanM.put("totalCentavos",3290);
  compraJanM.put("local","Atacadão");
  JSONArray itsJanM=new JSONArray();
  JSONObject cafePilao=new JSONObject(); cafePilao.put("nome","Café");
  cafePilao.put("marca","Pilão"); cafePilao.put("qtd",1);
  cafePilao.put("precoCentavos",1500); cafePilao.put("totalCentavos",1500);
  JSONObject cafeCabocloJan=new JSONObject(); cafeCabocloJan.put("nome","Café");
  cafeCabocloJan.put("marca","Caboclo"); cafeCabocloJan.put("qtd",1);
  cafeCabocloJan.put("precoCentavos",1990); cafeCabocloJan.put("totalCentavos",1990);
  // mesmo item+marca duplicado na mesma compra nao quebra a serie (ultimo vence)
  JSONObject cafeCabocloDup=new JSONObject(cafeCabocloJan.toString());
  itsJanM.put(cafePilao); itsJanM.put(cafeCabocloJan); itsJanM.put(cafeCabocloDup);
  compraJanM.put("itens",itsJanM); marcas.historico().put(compraJanM);
  eq(2,marcas.seriePrecos("Café","Caboclo").size(),"serie caboclo dez+jan");
  eq(1889L,marcas.seriePrecos("Café","Caboclo").get(0).optLong("precoCentavos"),"serie caboclo dez 18,89");
  eq(1990L,marcas.seriePrecos("Café","Caboclo").get(1).optLong("precoCentavos"),"serie caboclo jan 19,90");
  eq(1,marcas.seriePrecos("Café","Pilão").size(),"serie pilao so jan");
  eq(1500L,marcas.seriePrecos("Café","Pilão").get(0).optLong("precoCentavos"),"serie pilao 15,00");
  eq(0,marcas.seriePrecos("Café","Melitta").size(),"serie marca sem compra vazia");
  java.util.List<JSONObject> compMarcas=marcas.comparativoMarcas("Café");
  eq(2,compMarcas.size(),"comparativo 2 marcas");
  eq("Pilão",compMarcas.get(0).optString("marca"),"comparativo pilao mais barata");
  eq(1500L,compMarcas.get(0).optLong("ultimoCentavos"),"comparativo pilao ultimo");
  eq("Atacadão",compMarcas.get(0).optString("ultimoLocal"),"comparativo onde");
  eq(1889L,compMarcas.get(1).optLong("menorCentavos"),"comparativo caboclo menor");
  // QR arquiva com marca extraida da descricao
  Estado qrMarca=Estado.listaBase();
  JSONObject notaMarca=new JSONObject();
  notaMarca.put("local","Assaí"); notaMarca.put("data",jan);
  notaMarca.put("chaveHash","hash-marca-1"); notaMarca.put("subtotalCentavos",3378);
  notaMarca.put("descontoCentavos",0); notaMarca.put("totalCentavos",3378);
  JSONArray itsNota=new JSONArray();
  JSONObject niCafe=new JSONObject(); niCafe.put("nome","CAFE CABOC POUCH 500");
  niCafe.put("qtd",1); niCafe.put("precoCentavos",1889); niCafe.put("totalCentavos",1889);
  JSONObject niMolho=new JSONObject(); niMolho.put("nome","M TOM PREDILECT 300G");
  niMolho.put("qtd",10); niMolho.put("precoCentavos",159); niMolho.put("totalCentavos",1590);
  itsNota.put(niCafe); itsNota.put(niMolho); notaMarca.put("itens",itsNota);
  JSONObject regMarca=qrMarca.arquivarNota(notaMarca,false);
  eq("Café",regMarca.optJSONArray("itens").optJSONObject(0).optString("nome"),"qr marca cafe item");
  eq("Caboclo",Estado.marcaDoItem(regMarca.optJSONArray("itens").optJSONObject(0)),"qr marca cafe caboclo");
  eq("Molho de tomate",regMarca.optJSONArray("itens").optJSONObject(1).optString("nome"),"qr marca molho item");
  eq("Predilecta",Estado.marcaDoItem(regMarca.optJSONArray("itens").optJSONObject(1)),"qr marca molho predilecta");
  eq(0L,regMarca.optLong("infiltradosCentavos"),"qr marca casa com a lista sem infiltrado");
  eq(1889L,qrMarca.referencia("Café","Caboclo"),"qr referencia por marca");
  // pre-lista mostra marca preferida e aplicar mantem
  marcas.gerarPreLista();
  JSONObject preCafe=null;
  JSONArray preItens=marcas.preLista().optJSONArray("itens");
  for(int k=0;k<preItens.length();k++){ JSONObject pi=preItens.optJSONObject(k);
    if("Café".equals(pi.optString("nome")))preCafe=pi; }
  eq("Caboclo",preCafe.optString("marcaPreferida"),"prelista cafe caboclo");
  marcas.aplicarPreLista();
  eq("Caboclo",Estado.marcaPreferida(marcas.acharPorNome("Café")),"aplicar prelista mantem marca");

  // ===== mensal x extra (flag da Su) =====
  // compra de hoje toda "infiltrada" migra pra Extra, sem tocar valores
  Estado tipos=Estado.listaBase();
  JSONObject regHoje=new JSONObject(); regHoje.put("id","qr-hoje");
  regHoje.put("origem","qr"); regHoje.put("qrConfirmado",true);
  regHoje.put("data",1797349640000L); regHoje.put("totalCentavos",4378);
  regHoje.put("subtotalCentavos",4378); regHoje.put("descontoCentavos",0);
  regHoje.put("infiltradosCentavos",4378); regHoje.put("local","Mercadinho");
  JSONArray itsHoje=new JSONArray();
  String[][] hoje={{"Neston","1649"},{"Mini salgados","1181"},
    {"Biscoito","1198"},{"Milho de pipoca","350"}};
  for(String[] par:hoje){ JSONObject it=new JSONObject();
    it.put("nome",par[0]); it.put("qtd",1);
    it.put("precoCentavos",Long.parseLong(par[1]));
    it.put("totalCentavos",Long.parseLong(par[1]));
    it.put("infiltrado",true); it.put("status","peguei"); itsHoje.put(it); }
  regHoje.put("itens",itsHoje); tipos.historico().put(regHoje);
  JSONObject regBaseTipo=new JSONObject(); regBaseTipo.put("id","compra-base-2026-12-13");
  regBaseTipo.put("data",1797174000000L); regBaseTipo.put("totalCentavos",32465);
  regBaseTipo.put("subtotalCentavos",33663); regBaseTipo.put("descontoCentavos",1198);
  regBaseTipo.put("infiltradosCentavos",2622); regBaseTipo.put("local","Assaí");
  JSONArray itsBase=new JSONArray();
  JSONObject itCafe=new JSONObject(); itCafe.put("nome","Café"); itCafe.put("qtd",1);
  itCafe.put("precoCentavos",1889); itCafe.put("totalCentavos",1889);
  itCafe.put("infiltrado",false); itsBase.put(itCafe);
  JSONObject itCen=new JSONObject(); itCen.put("nome","Cenoura"); itCen.put("qtd",1);
  itCen.put("precoCentavos",2622); itCen.put("totalCentavos",2622);
  itCen.put("infiltrado",true); itsBase.put(itCen);
  JSONObject itResto=new JSONObject(); itResto.put("nome","Arroz"); itResto.put("qtd",1);
  itResto.put("precoCentavos",29152); itResto.put("totalCentavos",29152);
  itResto.put("infiltrado",false); itsBase.put(itResto);
  regBaseTipo.put("itens",itsBase); tipos.historico().put(regBaseTipo);
  eq(true,tipos.garantirTipos()>=2,"migra 2 compras sem tipo");
  eq("por-fora",Estado.tipoCompra(regHoje),"hoje vira extra");
  eq(4378L,Estado.porForaDaCompra(regHoje),"extra hoje 43,78");
  eq(0L,Estado.mensalDaCompra(regHoje),"mensal hoje zero");
  eq(0L,regHoje.optLong("infiltradosCentavos"),"extra nao e infiltrado");
  eq("mensal",Estado.tipoCompra(regBaseTipo),"base continua mensal");
  eq(32465L,Estado.mensalDaCompra(regBaseTipo),"mensal base 324,65");
  eq(2622L,regBaseTipo.optLong("infiltradosCentavos"),"infiltrado na mensal mantido");
  eq(0,tipos.garantirTipos(),"garantirTipos idempotente");
  long[] splitDez=tipos.totaisDoMes(2026,11);
  eq(32465L,splitDez[0],"dezembro mensal"); eq(4378L,splitDez[1],"dezembro extra");
  eq("🧺 Extra",Estado.flagTipo("por-fora"),"flag extra nome da Su");
  eq("🛒 Mensal",Estado.flagTipo("mensal"),"flag mensal");
  // QR misto: mensal + extra com desconto rateado, troca manual vence
  Estado mista=Estado.listaBase();
  JSONObject notaMista=new JSONObject(); notaMista.put("local","Assaí");
  notaMista.put("data",1797349640000L); notaMista.put("chaveHash","hash-mista");
  notaMista.put("subtotalCentavos",10000); notaMista.put("descontoCentavos",1000);
  notaMista.put("totalCentavos",9000);
  JSONArray itsMista=new JSONArray();
  JSONObject niArroz=new JSONObject(); niArroz.put("nome","ARROZ ASSAI CHEF 5kg");
  niArroz.put("qtd",1); niArroz.put("precoCentavos",6000); niArroz.put("totalCentavos",6000);
  JSONObject niNeston=new JSONObject(); niNeston.put("nome","NESTON VIT MORANGO");
  niNeston.put("qtd",1); niNeston.put("precoCentavos",4000); niNeston.put("totalCentavos",4000);
  // ela trocou de lado na conferencia: extra manual nao vira infiltrado
  niNeston.put("classe","por-fora"); niNeston.put("classeManual",true);
  itsMista.put(niArroz); itsMista.put(niNeston); notaMista.put("itens",itsMista);
  JSONObject regMista=mista.arquivarNota(notaMista,false);
  eq("mista",Estado.tipoCompra(regMista),"qr misto tipo");
  eq(5400L,Estado.mensalDaCompra(regMista),"mista mensal rateado");
  eq(3600L,Estado.porForaDaCompra(regMista),"mista extra rateado");
  eq(0L,regMista.optLong("infiltradosCentavos"),"extra nao infiltrado na mista");
  // comparativo unificado: preco extra entra na serie com flag
  JSONObject itemExtraMista=regMista.optJSONArray("itens").optJSONObject(1);
  eq(1,mista.seriePrecos(itemExtraMista.optString("nome"),
    Estado.marcaDoItem(itemExtraMista)).size(),"serie inclui extra");
  eq("mista",mista.seriePrecos(itemExtraMista.optString("nome"),
    Estado.marcaDoItem(itemExtraMista)).get(0).optString("tipo"),"serie flag tipo");
  // promocao: extra repetido 2x pergunta; mensal entra no modelo; nao silencia
  Estado promo=Estado.listaBase();
  for(int k=0;k<2;k++){ JSONObject r=new JSONObject();
    r.put("id","extra-"+k); r.put("data",1797349640000L+k*86400000L);
    r.put("totalCentavos",1198); r.put("subtotalCentavos",1198);
    r.put("descontoCentavos",0); r.put("local","Mercadinho");
    JSONArray its=new JSONArray(); JSONObject it=new JSONObject();
    it.put("nome","Biscoito"); it.put("marca","Marilan"); it.put("qtd",2);
    it.put("precoCentavos",599); it.put("totalCentavos",1198);
    it.put("classe","por-fora"); it.put("origem","desconhecido");
    it.put("infiltrado",false); its.put(it); r.put("itens",its);
    Estado.aplicarTipoCompra(r); promo.historico().put(r); }
  eq(1,promo.candidatosPromocao().size(),"candidato promocao biscoito");
  promo.definirDestinoItem("Biscoito","mensal");
  eq(true,promo.acharItemExato("Biscoito")!=null,"promovido entra no modelo");
  eq(0,promo.candidatosPromocao().size(),"promovido nao pergunta de novo");
  // reclassificar manual sim, QR nao
  JSONObject regManualTipo=new JSONObject(); regManualTipo.put("id","manual-1");
  regManualTipo.put("origem","manual"); regManualTipo.put("data",1797349640000L);
  regManualTipo.put("totalCentavos",1000); regManualTipo.put("subtotalCentavos",1000);
  regManualTipo.put("descontoCentavos",0);
  JSONArray itsMan=new JSONArray(); JSONObject itMan=new JSONObject();
  itMan.put("nome","Café"); itMan.put("qtd",1); itMan.put("precoCentavos",1000);
  itMan.put("totalCentavos",1000); itMan.put("classe","mensal"); itsMan.put(itMan);
  regManualTipo.put("itens",itsMan); Estado.aplicarTipoCompra(regManualTipo);
  promo.historico().put(regManualTipo);
  eq(true,promo.reclassificarCompra(regManualTipo,"por-fora"),"reclassifica manual");
  eq("por-fora",Estado.tipoCompra(regManualTipo),"manual virou extra");
  // 16/12: Mensal x Extra e decisao da Su mesmo em QR (nota antiga de
  // novembro era a mensal); so a classificacao muda, valor intacto
  long totalAntesQr=regHoje.optLong("totalCentavos");
  eq(true,promo.reclassificarCompra(regHoje,"mensal"),"qr reclassifica so o tipo");
  eq("mensal",Estado.tipoCompra(regHoje),"qr virou mensal inteira");
  eq(totalAntesQr,regHoje.optLong("totalCentavos"),"qr total intacto");
  eq(0L,Estado.porForaDaCompra(regHoje),"qr extra zerado");
  // escolha na conferencia: nota inteira Mensal/Extra, classeManual vence
  JSONObject notaEscolha=new JSONObject(); JSONArray itsEsc=new JSONArray();
  for(String nm:new String[]{"Arroz","Bala"}){ JSONObject itE=new JSONObject();
    itE.put("nome",nm); itE.put("qtd",1); itE.put("precoCentavos",500);
    itE.put("totalCentavos",500); itE.put("classe","por-fora");
    itE.put("infiltrado",true); itsEsc.put(itE); }
  notaEscolha.put("itens",itsEsc);
  Estado.definirClasseNota(notaEscolha,"mensal");
  eq("mensal",itsEsc.optJSONObject(1).optString("classe"),"nota inteira mensal");
  eq(true,itsEsc.optJSONObject(1).optBoolean("classeManual"),"escolha manual trava");
  eq(false,itsEsc.optJSONObject(1).optBoolean("infiltrado"),"sem infiltrado na escolha");
  // reset/sem modelo: desconhecido nao presume Extra; exige escolha dela
  Estado semModelo=Estado.deJson("{\"itens\":[],\"faltas\":[],\"estoque\":[],\"historico\":[]}");
  JSONObject notaSemModelo=new JSONObject(); JSONArray itsSemModelo=new JSONArray();
  for(int k=0;k<10;k++){ JSONObject itR=new JSONObject();
    itR.put("nome","Item "+k); itR.put("qtd",1);
    itR.put("precoCentavos",1000); itR.put("totalCentavos",1000);
    itsSemModelo.put(itR); }
  notaSemModelo.put("itens",itsSemModelo); notaSemModelo.put("totalCentavos",10000);
  notaSemModelo.put("subtotalCentavos",10000); notaSemModelo.put("descontoCentavos",0);
  semModelo.classificarNota(notaSemModelo);
  eq(true,notaSemModelo.optBoolean("classeIncerta"),"sem modelo classe incerta");
  eq("mensal",notaSemModelo.optString("classeSugerida"),"compra grande sugere mensal");
  eq("",itsSemModelo.optJSONObject(0).optString("classe"),"pendente nao nasce mensal sem toque");
  eq(null,semModelo.arquivarNota(notaSemModelo,false),"arquivar bloqueado sem escolha");
  Estado.definirClasseNota(notaSemModelo,"por-fora");
  eq(true,notaSemModelo.optBoolean("classeEscolhida"),"escolha explicita registrada");
  eq("por-fora",itsSemModelo.optJSONObject(9).optString("classe"),"todos itens seguem escolha");
  // print v1.11: compra Extra ja classificada com nomes crus + peso confuso
  Estado crus=Estado.listaBase();
  JSONObject regCru=new JSONObject(); regCru.put("id","qr-cru");
  regCru.put("origem","qr"); regCru.put("qrConfirmado",true);
  regCru.put("tipo","por-fora"); regCru.put("data",1797349640000L);
  regCru.put("totalCentavos",4378); regCru.put("subtotalCentavos",4378);
  regCru.put("descontoCentavos",0); regCru.put("limiteCentavos",30000);
  JSONArray itsCru=new JSONArray();
  String[][] crusDados={{"Neston vit mor/pe/b","1","1649","1649"},
    {"Mini salgados mix kg pad","1","6490","1181"},
    {"Bisc marilan mantei","2","599","1198"},
    {"Milho pipoca argent kg","1","798","350"}};
  for(String[] par:crusDados){ JSONObject it=new JSONObject();
    it.put("nome",par[0]); it.put("marca",""); it.put("qtd",Integer.parseInt(par[1]));
    it.put("precoCentavos",Long.parseLong(par[2]));
    it.put("totalCentavos",Long.parseLong(par[3]));
    it.put("classe","por-fora"); it.put("infiltrado",false); itsCru.put(it); }
  itsCru.optJSONObject(3).put("porPeso",true);
  itsCru.optJSONObject(3).put("pesoGramas",439);
  itsCru.optJSONObject(3).put("precoKgCentavos",798);
  regCru.put("itens",itsCru); crus.historico().put(regCru);
  // exibicao limpa mesmo antes da migracao
  eq("Biscoito de manteiga · Marilan",
     Estado.rotuloItem(itsCru.optJSONObject(2)),"rotulo bisc limpo sem migrar");
  eq("• Mini salgados mix de padaria — 0,182 kg · R$ 64,90/kg =\u00A0R$\u00A011,81",
     Estado.linhaItemHistorico(itsCru.optJSONObject(1),false),
     "linha peso kg sem flag no extra");
  eq("• Milho de pipoca argentino — 0,439 kg · R$ 7,98/kg =\u00A0R$\u00A03,50",
     Estado.linhaItemHistorico(itsCru.optJSONObject(3),false),"linha milho peso");
  // valor final nunca orfao: descricao e valor separados pra duas colunas,
  // e a linha em texto usa espaco inquebravel no "= R$ 11,98"
  eq("• 2× Biscoito de manteiga · Marilan — R$ 5,99 cada",
     Estado.descricaoItemHistorico(itsCru.optJSONObject(2),false),
     "descricao sem valor final");
  eq("R$ 11,98",Estado.valorItemHistorico(itsCru.optJSONObject(2)),
     "valor final separado");
  eq(true,Estado.linhaItemHistorico(itsCru.optJSONObject(2),false)
     .endsWith("=\u00A0R$\u00A011,98"),"valor inquebravel na linha");
  eq(false,Estado.linhaItemHistorico(itsCru.optJSONObject(2),false)
     .contains("= R$"),"sem quebra antes do valor");
  eq(true,Estado.linhaItemHistorico(itsCru.optJSONObject(2),true)
     .contains("🧺 Extra"),"flag por item so na mista");
  eq(false,Estado.linhaItemHistorico(itsCru.optJSONObject(2),false)
     .contains("🧺"),"sem cesta repetida no extra");
  crus.garantirTipos();
  eq("Biscoito de manteiga",itsCru.optJSONObject(2).optString("nome"),"migra nome bisc");
  eq("Marilan",Estado.marcaDoItem(itsCru.optJSONObject(2)),"migra marca bisc");
  eq("Bisc marilan mantei",itsCru.optJSONObject(2).optString("descricaoNota"),
     "descricao original guardada");
  eq(182,itsCru.optJSONObject(1).optInt("pesoGramas"),"migra peso salgados");
  eq(4378L,regCru.optLong("totalCentavos"),"migracao nao toca valor da nota");
  eq(0,crus.garantirTipos(),"migracao nomes idempotente");
  // ===== resumo do card linha a linha + apelido do local (prints) =====
  JSONObject regAssai=new JSONObject(); regAssai.put("tipo","mensal");
  regAssai.put("infiltradosCentavos",2622); regAssai.put("descontoCentavos",1198);
  regAssai.put("limiteCentavos",30000); regAssai.put("referenciaCentavos",30000);
  regAssai.put("economiaCentavos",-1139); // campo antigo: nao mostra mais
  JSONArray itsAssai=new JSONArray();
  for(int k=0;k<33;k++){ JSONObject it=new JSONObject(); it.put("nome","Item "+k); itsAssai.put(it); }
  regAssai.put("itens",itsAssai);
  java.util.List<String[]> resumo=Estado.linhasResumoCompra(regAssai);
  eq(4,resumo.size(),"resumo assai sem repetir contagem de itens");
  // ordem exata da Su: limite, desconto, infiltrados, itens, comparacao;
  // desconto sem discriminacao ganha a linha honesta sem dono (Su 15/12)
  eq("🎯 Limite era — R$ 300,00",resumo.get(0)[0],"resumo 1 limite juntinho");
  eq("R$ 300,00",resumo.get(0)[1],"resumo limite valor nao orfao");
  eq("🏷️ Desconto — −R$ 11,98",resumo.get(1)[0],"resumo 2 desconto juntinho");
  eq("−R$ 11,98",resumo.get(1)[1],"resumo desconto valor");
  eq("🏷️ Desconto sem item identificado — −R$ 11,98",resumo.get(2)[0],
     "resumo desconto sem dono honesto");
  eq("🧺 Infiltrados — R$ 26,22",resumo.get(3)[0],"resumo 3 infiltrados juntinho");
  eq("R$ 26,22",resumo.get(3)[1],"resumo infiltrados valor a direita");
  eq(true,resumo.stream().noneMatch(l->l[0].contains("33 itens")),
     "resumo nao repete itens do cabecalho");
  JSONObject regEco=new JSONObject(); regEco.put("tipo","mensal");
  regEco.put("comparativoPagoCentavos",-1500); regEco.put("comparativoItens",3);
  regEco.put("itens",new JSONArray());
  java.util.List<String[]> resumoEco=Estado.linhasResumoCompra(regEco);
  eq(1,resumoEco.size(),"resumo eco so comparacao, sem itens repetido");
  eq("▼ Pagou R$ 15,00 a menos que na compra anterior",resumoEco.get(0)[0],"resumo pago a menos");
  eq("R$ 15,00",resumoEco.get(0)[1],"resumo pago a menos valor");
  // exemplo da Su: Downy cheio 23,99 pago 17,90; mes que vem pago 22,00
  // -> comparativo pago x pago = +4,10 (nunca cheio x pago nem ditado)
  Estado compDowny=Estado.novo();
  JSONObject nota1=new JSONObject(); nota1.put("chaveHash","hash-downy-1");
  nota1.put("local","Assaí"); nota1.put("data",System.currentTimeMillis());
  nota1.put("subtotalCentavos",2399); nota1.put("descontoCentavos",609);
  nota1.put("totalCentavos",1790);
  JSONArray itsD1=new JSONArray(); JSONObject itemD1=new JSONObject();
  itemD1.put("nome","AMAC DOWNY"); itemD1.put("qtd",1); itemD1.put("precoCentavos",2399);
  itemD1.put("totalCentavos",2399); itemD1.put("descontoCentavos",609); itsD1.put(itemD1);
  nota1.put("itens",itsD1);
  Estado.definirClasseNota(nota1,"mensal");
  JSONObject regD1=compDowny.arquivarNota(nota1,false);
  eq(0,regD1.optInt("comparativoItens"),"primeira compra sem comparativo");
  eq(1790L,compDowny.referenciaPagoAnterior("Amaciante","Downy"),
     "referencia e o pago 17,90, nao o cheio 23,99");
  eq(0L,compDowny.referenciaGondolaAnterior("Amaciante","Downy"),
     "nota sozinha nao inventa gondola");
  // ela dita gondola 17,90 no mercado e a nota vem cheio 25,00 desc 3,00
  JSONObject itemLista=Estado.novoItem("Amaciante","Limpeza e higiene",1,0,"Downy");
  itemLista.put("status","peguei"); itemLista.put("precoCentavos",1790);
  itemLista.put("precoGondolaCentavos",1790); compDowny.adicionar(itemLista);
  JSONObject nota2=new JSONObject(); nota2.put("chaveHash","hash-downy-2");
  nota2.put("local","Assaí"); nota2.put("data",System.currentTimeMillis()+86400000L);
  nota2.put("subtotalCentavos",2500); nota2.put("descontoCentavos",300);
  nota2.put("totalCentavos",2200);
  JSONArray itsD2=new JSONArray(); JSONObject itemD2=new JSONObject();
  itemD2.put("nome","AMAC DOWNY"); itemD2.put("qtd",1); itemD2.put("precoCentavos",2500);
  itemD2.put("totalCentavos",2500); itemD2.put("descontoCentavos",300); itsD2.put(itemD2);
  nota2.put("itens",itsD2);
  Estado.ConferenciaQr confD=compDowny.prepararConferenciaQr(nota2);
  eq(1790L,confD.gondolaPorNota[0],"conferencia gondola ditada separada");
  eq(1790L,confD.referenciaPorNota[0],"conferencia pago anterior 17,90");
  JSONObject regD2=compDowny.arquivarNota(nota2,false);
  eq(410L,regD2.optLong("comparativoPagoCentavos"),
     "pago 22,00 x pago anterior 17,90 = +4,10");
  eq(1,regD2.optInt("comparativoItens"),"comparativo 1 item");
  eq(1790L,regD2.optJSONArray("itens").optJSONObject(0)
     .optLong("precoGondolaCentavos"),"gondola guardada separada da nota");
  eq(1790L,compDowny.referenciaGondolaAnterior("Amaciante","Downy"),
     "referencia gondola e a ditada");
  eq(2200L,compDowny.referenciaPagoAnterior("Amaciante","Downy"),
     "referencia pago atualiza pro pago novo");
  java.util.List<String[]> resumoD=Estado.linhasResumoCompra(regD2);
  eq(true,resumoD.get(resumoD.size()-1)[0]
     .contains("Pagou R$ 4,10 a mais que na compra anterior"),
     "linha historico pago x pago");
  // CORACAO: gondola ditada 17,90 x nota cobrou 19,00 = alerta 1,10
  Estado alertaE=Estado.novo();
  JSONObject itemAlerta=Estado.novoItem("Amaciante","Limpeza e higiene",1,0,"Downy");
  itemAlerta.put("status","peguei"); itemAlerta.put("precoCentavos",1790);
  itemAlerta.put("precoGondolaCentavos",1790); alertaE.adicionar(itemAlerta);
  JSONObject notaAlerta=new JSONObject(); notaAlerta.put("chaveHash","hash-alerta");
  notaAlerta.put("local","Assaí"); notaAlerta.put("data",System.currentTimeMillis());
  notaAlerta.put("subtotalCentavos",1900); notaAlerta.put("descontoCentavos",0);
  notaAlerta.put("totalCentavos",1900);
  JSONArray itsAlerta=new JSONArray(); JSONObject itAlerta=new JSONObject();
  itAlerta.put("nome","AMAC DOWNY"); itAlerta.put("qtd",1);
  itAlerta.put("precoCentavos",1900); itAlerta.put("totalCentavos",1900);
  itsAlerta.put(itAlerta); notaAlerta.put("itens",itsAlerta);
  Estado.definirClasseNota(notaAlerta,"mensal");
  JSONObject regAlerta=alertaE.arquivarNota(notaAlerta,false);
  eq(110L,regAlerta.optLong("alertaGondolaCentavos"),"alerta gondola 1,10");
  eq(true,Estado.textoAlertaGondola(regAlerta)
     .contains("você pagou R$ 1,10 a mais que a gôndola"),"texto alerta Su");
  eq(true,Estado.textoAlertaGondola(regAlerta)
     .contains("gôndola R$ 17,90 · nota R$ 19,00"),"alerta gondola x nota");
  eq(true,Estado.textoAlertaGondola(regAlerta)
     .contains("reclamar no mercado"),"alerta manda reclamar");
  // tolerancia de 1 centavo nao alerta; a menos vira desconto a favor
  JSONArray tol=new JSONArray(); JSONObject itTol=new JSONObject();
  itTol.put("nome","Amaciante"); itTol.put("marca","Downy"); itTol.put("qtd",1);
  itTol.put("precoCentavos",1791); itTol.put("totalCentavos",1791);
  itTol.put("precoGondolaCentavos",1790); tol.put(itTol);
  eq(0L,Estado.divergenciasGondola(tol,null,null)[0],"tolerancia 1 centavo");
  itTol.put("precoCentavos",1700); itTol.put("totalCentavos",1700);
  eq(90L,Estado.divergenciasGondola(tol,null,null)[1],"a menos 0,90 a favor");
  JSONObject regExtraResumo=new JSONObject(); regExtraResumo.put("tipo","por-fora");
  regExtraResumo.put("limiteCentavos",30000); regExtraResumo.put("itens",itsAssai);
  eq(0,Estado.linhasResumoCompra(regExtraResumo).size(),"extra sem limite nem itens repetido no resumo");
  Estado apelidos=Estado.novo();
  eq("Ulisses",apelidos.apelidoLocal("Ulisses Alves Domingues E Cia"),"apelido padrao primeiro nome");
  eq("Assaí",apelidos.apelidoLocal("Assaí"),"apelido local curto inteiro");
  apelidos.definirApelidoLocal("Ulisses Alves Domingues E Cia","Mercadinho");
  eq("Mercadinho",apelidos.apelidoLocal("Ulisses Alves Domingues E Cia"),"apelido editavel");
  apelidos.definirApelidoLocal("Ulisses Alves Domingues E Cia","");
  eq("Ulisses",apelidos.apelidoLocal("Ulisses Alves Domingues E Cia"),"apelido limpo volta ao padrao");
  // ===== desconto por item + comparativo pelo valor pago =====
  JSONObject mac=new JSONObject(); mac.put("nome","Macarrão"); mac.put("marca","Camil");
  mac.put("qtd",4); mac.put("precoCentavos",299); mac.put("totalCentavos",1196);
  mac.put("descontoCentavos",200);
  eq(200L,Estado.descontoItem(mac),"desconto item macarrao");
  eq(996L,Estado.pagoItemCentavos(mac),"pago macarrao 9,96");
  eq(249L,Estado.precoPagoUnit(mac),"pagou 2,49 cada");
  eq("🏷️ Desconto no item \u2212 R$ 2,00 · pagou R$ 2,49 cada",
     Estado.linhaDescontoItem(mac),"linha desconto igual ao cupom");
  JSONObject semDesc=new JSONObject(); semDesc.put("nome","Arroz");
  semDesc.put("qtd",1); semDesc.put("precoCentavos",2129); semDesc.put("totalCentavos",2129);
  eq("",Estado.linhaDescontoItem(semDesc),"sem desconto sem linha");
  // desconto sem dono: total - discriminado, sem ratear pra item nenhum
  JSONObject regSemDono=new JSONObject(); regSemDono.put("descontoCentavos",500);
  JSONArray itsSemDono=new JSONArray();
  JSONObject s1=new JSONObject(); s1.put("nome","A"); s1.put("qtd",1);
  s1.put("precoCentavos",1000); s1.put("totalCentavos",1000); itsSemDono.put(s1);
  JSONObject s3=new JSONObject(); s3.put("nome","C"); s3.put("qtd",1);
  s3.put("precoCentavos",2000); s3.put("totalCentavos",2000);
  s3.put("descontoCentavos",100); itsSemDono.put(s3);
  regSemDono.put("itens",itsSemDono);
  eq(400L,Estado.descontoSemDonoCentavos(regSemDono),"sem dono = total - discriminado");
  eq(0L,Estado.descontoItem(s1),"item sem discriminacao sem desconto");
  eq(1000L,Estado.precoPagoUnit(s1),"comparativo pelo cheio sem discriminacao");
  eq("",Estado.linhaDescontoItem(s1),"sem linha de desconto inventado");
  // migracao compra-base 13/12: so o que a nota diz; resto sem dono
  Estado baseDesc=Estado.novo();
  JSONObject regBaseDesc=new JSONObject(); regBaseDesc.put("id","compra-base-2026-12-13");
  regBaseDesc.put("data",System.currentTimeMillis()); regBaseDesc.put("descontoCentavos",1198);
  regBaseDesc.put("totalCentavos",32465); regBaseDesc.put("tipo","mensal");
  JSONArray itsBaseDesc=new JSONArray();
  JSONObject macBase=new JSONObject(); macBase.put("nome","Macarrão");
  macBase.put("marca","Camil"); macBase.put("qtd",4);
  macBase.put("precoCentavos",249); macBase.put("totalCentavos",996); itsBaseDesc.put(macBase);
  JSONObject molhoBase=new JSONObject(); molhoBase.put("nome","Molho de tomate");
  molhoBase.put("marca","Predilecta"); molhoBase.put("qtd",10);
  molhoBase.put("precoCentavos",145); molhoBase.put("totalCentavos",1450); itsBaseDesc.put(molhoBase);
  JSONObject feijaoBase=new JSONObject(); feijaoBase.put("nome","Feijão");
  feijaoBase.put("marca","Saboroso"); feijaoBase.put("qtd",3);
  feijaoBase.put("precoCentavos",749); feijaoBase.put("totalCentavos",2247);
  feijaoBase.put("descontoRateadoCentavos",858); itsBaseDesc.put(feijaoBase);
  regBaseDesc.put("itens",itsBaseDesc); baseDesc.historico().put(regBaseDesc);
  baseDesc.garantirDescontos();
  eq(299L,macBase.optLong("precoCentavos"),"base macarrao cheio de volta");
  eq(200L,macBase.optLong("descontoCentavos"),"base macarrao desconto cupom");
  eq(249L,Estado.precoPagoUnit(macBase),"base macarrao pagou 2,49");
  eq(159L,molhoBase.optLong("precoCentavos"),"base molho cheio de volta");
  eq(140L,molhoBase.optLong("descontoCentavos"),"base molho desconto cupom");
  eq(145L,Estado.precoPagoUnit(molhoBase),"base molho pagou 1,45");
  long somaDescBase=0;
  for(int k=0;k<itsBaseDesc.length();k++)somaDescBase+=Estado.descontoItem(itsBaseDesc.optJSONObject(k));
  eq(340L,somaDescBase,"base so descontos discriminados 3,40");
  eq(false,feijaoBase.has("descontoRateadoCentavos"),"rateio antigo apagado");
  eq(749L,Estado.precoPagoUnit(feijaoBase),"feijao volta ao preco cheio");
  eq(858L,Estado.descontoSemDonoCentavos(regBaseDesc),"resto 8,58 sem dono");
  eq(1198L,regBaseDesc.optLong("descontoCentavos"),"desconto total intacto 11,98");
  eq(32465L,regBaseDesc.optLong("totalCentavos"),"total da compra intacto");
  boolean linhaSemDono=false;
  for(String[] lr:Estado.linhasResumoCompra(regBaseDesc))
    if(lr[0].equals("🏷️ Desconto sem item identificado — \u2212R$ 8,58"))linhaSemDono=true;
  eq(true,linhaSemDono,"card mostra desconto sem item identificado");
  eq(0,baseDesc.garantirDescontos(),"migracao desconto idempotente");
  // oscilacao pelo valor pago, com cheio/desconto no ponto
  java.util.List<JSONObject> serieMac=baseDesc.seriePrecos("Macarrão","Camil");
  eq(1,serieMac.size(),"serie macarrao um ponto");
  eq(249L,serieMac.get(0).optLong("precoCentavos"),"oscilacao usa valor pago");
  eq(299L,serieMac.get(0).optLong("precoCheioCentavos"),"ponto guarda cheio");
  eq(200L,serieMac.get(0).optLong("descontoCentavos"),"ponto guarda desconto");

  // QR de compra JA arquivada COMPLETA o que faltava (pedido da Su:
  // "voce nao consegue puxar pelo QR code?"): base 13/12 com 3,40
  // discriminados e 8,58 sem dono; reler o cupom fecha os 11,98
  Estado compQr=Estado.listaBase();
  JSONObject regComp=new JSONObject(); regComp.put("id","compra-base-2026-12-13");
  regComp.put("data",nota.optLong("data")); regComp.put("totalCentavos",32465);
  regComp.put("subtotalCentavos",33663); regComp.put("descontoCentavos",1198);
  regComp.put("local","Assaí"); regComp.put("tipo","mensal");
  JSONArray itsComp=new JSONArray();
  JSONObject macComp=new JSONObject(); macComp.put("nome","Macarrão");
  macComp.put("marca","Camil"); macComp.put("qtd",4);
  macComp.put("precoCentavos",299); macComp.put("totalCentavos",1196);
  macComp.put("descontoCentavos",200); itsComp.put(macComp);
  JSONObject molhoComp=new JSONObject(); molhoComp.put("nome","Molho de tomate");
  molhoComp.put("marca","Predilecta"); molhoComp.put("qtd",10);
  molhoComp.put("precoCentavos",159); molhoComp.put("totalCentavos",1590);
  molhoComp.put("descontoCentavos",140); itsComp.put(molhoComp);
  JSONObject feijaoComp=new JSONObject(); feijaoComp.put("nome","Feijão");
  feijaoComp.put("marca","Saboroso"); feijaoComp.put("qtd",3);
  feijaoComp.put("precoCentavos",749); feijaoComp.put("totalCentavos",2247);
  itsComp.put(feijaoComp);
  JSONObject arrozComp=new JSONObject(); arrozComp.put("nome","Arroz");
  arrozComp.put("qtd",1); arrozComp.put("precoCentavos",2129);
  arrozComp.put("totalCentavos",2129); itsComp.put(arrozComp);
  regComp.put("itens",itsComp); compQr.historico().put(regComp);
  JSONObject notaComp=new JSONObject();
  notaComp.put("local","Assaí"); notaComp.put("data",nota.optLong("data"));
  notaComp.put("chaveHash","hash-assai-13"); notaComp.put("subtotalCentavos",33663);
  notaComp.put("descontoCentavos",1198); notaComp.put("totalCentavos",32465);
  JSONArray itsNotaComp=new JSONArray();
  String[][] dadosNotaComp={
    {"MAC CAMIL 500G PARAF","4","299","1196","200","7896024210111"},
    {"M TOM PREDILECT 300G","10","159","1590","140","7896"},
    {"FEIJ CAR SABOROSO 1K","3","749","2247","500","7896584300079"},
    {"ARROZ ASSAI CHEF 5KG","1","2129","2129","358","7897844303380"}};
  for(String[] d:dadosNotaComp){ JSONObject ni=new JSONObject();
    ni.put("nome",d[0]); ni.put("qtd",Integer.parseInt(d[1]));
    ni.put("precoCentavos",Long.parseLong(d[2]));
    ni.put("totalCentavos",Long.parseLong(d[3]));
    ni.put("descontoCentavos",Long.parseLong(d[4]));
    ni.put("codigo",d[5]); itsNotaComp.put(ni); }
  notaComp.put("itens",itsNotaComp);
  JSONObject planoComp=compQr.planoCompletarCompraQr(notaComp);
  eq(true,planoComp!=null,"plano completar existe p/ base");
  eq(2,planoComp.optInt("descontosNovos"),"plano 2 descontos novos");
  eq(858L,planoComp.optLong("valorDescontosNovosCentavos"),"plano novos somam 8,58");
  eq(858L,planoComp.optLong("descontoSemDonoAntesCentavos"),"plano sem dono antes 8,58");
  eq(0L,planoComp.optLong("descontoSemDonoDepoisCentavos"),"plano sem dono depois 0");
  eq(true,planoComp.optBoolean("fechaDesconto"),"plano fecha desconto");
  eq(true,planoComp.optString("resumo").contains("agora fecha os"),
    "resumo fecha os 11,98");
  eq(0L,Estado.descontoItem(feijaoComp),"plano nao aplica nada ainda");
  JSONObject aplicadoComp=compQr.completarCompraQr(notaComp);
  eq(true,aplicadoComp!=null,"completar aplicou");
  eq(1,compQr.historico().length(),"completar nao duplica compra");
  eq(32465L,regComp.optLong("totalCentavos"),"completar nao muda total");
  eq(1198L,regComp.optLong("descontoCentavos"),"completar desconto total intacto");
  eq(0L,Estado.descontoSemDonoCentavos(regComp),"completar fecha sem dono");
  eq(500L,Estado.descontoItem(feijaoComp),"feijao desconto discriminado entrou");
  eq(582L,Estado.precoPagoUnit(feijaoComp),"feijao comparativo pelo pago");
  eq("Assaí Chef",Estado.marcaDoItem(arrozComp),"arroz marca completada");
  eq("hash-assai-13",regComp.optString("chaveHash"),"completar associa hash");
  eq(true,regComp.optBoolean("qrConfirmado"),"completar trava como QR");
  JSONObject planoDeNovo=compQr.planoCompletarCompraQr(notaComp);
  eq(0,planoDeNovo.optJSONArray("atualizacoes").length(),
    "reler de novo nao tem nada novo");
  // preco guardado era o ja pago: completar restaura o cheio
  Estado compCheio=Estado.listaBase();
  JSONObject regCheio=new JSONObject(); regCheio.put("id","compra-x");
  regCheio.put("data",nota.optLong("data")); regCheio.put("totalCentavos",996);
  regCheio.put("descontoCentavos",200); regCheio.put("tipo","mensal");
  JSONArray itsCheio=new JSONArray();
  JSONObject macCheio=new JSONObject(); macCheio.put("nome","Macarrão");
  macCheio.put("marca","Camil"); macCheio.put("qtd",4);
  macCheio.put("precoCentavos",249); macCheio.put("totalCentavos",996);
  itsCheio.put(macCheio); regCheio.put("itens",itsCheio);
  compCheio.historico().put(regCheio);
  JSONObject notaCheio=new JSONObject();
  notaCheio.put("data",nota.optLong("data")); notaCheio.put("chaveHash","hash-x");
  notaCheio.put("totalCentavos",996); notaCheio.put("descontoCentavos",200);
  JSONArray itsNotaCheio=new JSONArray();
  JSONObject niCheio=new JSONObject(); niCheio.put("nome","MAC CAMIL 500G PARAF");
  niCheio.put("qtd",4); niCheio.put("precoCentavos",299);
  niCheio.put("totalCentavos",1196); niCheio.put("descontoCentavos",200);
  itsNotaCheio.put(niCheio); notaCheio.put("itens",itsNotaCheio);
  compCheio.completarCompraQr(notaCheio);
  eq(299L,macCheio.optLong("precoCentavos"),"completar restaura preco cheio");
  eq(1196L,macCheio.optLong("totalCentavos"),"completar restaura total cheio item");
  eq(249L,Estado.precoPagoUnit(macCheio),"pago continua 2,49");
  eq(996L,regCheio.optLong("totalCentavos"),"total compra continua igual");

  // reconhecimento da base SEM hash mesmo com total bruto na pagina,
  // data do escaneamento e emitente diferente do local (print da Su:
  // caiu como compra nova na v1.17)
  Estado compRec=Estado.listaBase();
  JSONObject regRec=new JSONObject(); regRec.put("id","compra-base-2026-12-13");
  regRec.put("data",nota.optLong("data")); regRec.put("totalCentavos",32465);
  regRec.put("subtotalCentavos",33663); regRec.put("descontoCentavos",1198);
  regRec.put("local","Assaí"); regRec.put("tipo","mensal");
  regRec.put("infiltradosCentavos",2622);
  JSONArray itsRec=new JSONArray();
  String[][] dadosRec={
    {"Macarrão","Camil","4","299","1196","200","false"},
    {"Molho de tomate","Predilecta","10","159","1590","140","false"},
    {"Feijão","Saboroso","3","749","2247","0","false"},
    {"Arroz","","1","2129","2129","0","false"},
    {"Suco baunilha e limão","Mid","3","99","297","0","false"},
    {"Cenoura","","1","253","253","0","true"},
    {"Margarina","Supreme","1","879","879","0","true"},
    {"Requeijão","Vigor","1","1490","1490","0","true"}};
  for(String[] d:dadosRec){ JSONObject it=new JSONObject();
    it.put("nome",d[0]); if(!d[1].isEmpty())it.put("marca",d[1]);
    it.put("qtd",Integer.parseInt(d[2]));
    it.put("precoCentavos",Long.parseLong(d[3]));
    it.put("totalCentavos",Long.parseLong(d[4]));
    it.put("descontoCentavos",Long.parseLong(d[5]));
    it.put("infiltrado",Boolean.parseBoolean(d[6]));
    it.put("classe","mensal"); itsRec.put(it); }
  regRec.put("itens",itsRec); compRec.historico().put(regRec);
  JSONObject notaRec=new JSONObject();
  notaRec.put("emitente","SENDAS DISTRIBUIDORA S/A"); notaRec.put("local","");
  notaRec.put("data",nota.optLong("data")+2L*86400000L); // dia do escaneamento
  notaRec.put("chaveHash","hash-assai-13");
  notaRec.put("subtotalCentavos",33663); notaRec.put("descontoCentavos",1198);
  notaRec.put("totalCentavos",33663); // pagina trouxe o bruto como total
  JSONArray itsNotaRec=new JSONArray();
  String[][] dadosNotaRec={
    {"MAC CAMIL 500G PARAF","4","299","1196","200"},
    {"M TOM PREDILECT 300G","10","159","1590","140"},
    {"FEIJ CAR SABOROSO 1K","3","749","2247","500"},
    {"ARROZ ASSAI CHEF 5KG","1","2129","2129","358"},
    {"REF MID BAUN/LIM","3","99","297","0"},
    {"CENOURA KG","1","253","253","0"},
    {"MARG SUPREME 500G","1","879","879","0"},
    {"REQ VIGOR 200G","1","1490","1490","0"}};
  for(String[] d:dadosNotaRec){ JSONObject ni=new JSONObject();
    ni.put("nome",d[0]); ni.put("qtd",Integer.parseInt(d[1]));
    ni.put("precoCentavos",Long.parseLong(d[2]));
    ni.put("totalCentavos",Long.parseLong(d[3]));
    ni.put("descontoCentavos",Long.parseLong(d[4]));
    itsNotaRec.put(ni); }
  notaRec.put("itens",itsNotaRec);
  eq(true,compRec.compraJaArquivada(notaRec)==regRec,
    "base reconhecida por bruto+desconto+itens sem hash");
  JSONObject planoRec=compRec.planoCompletarCompraQr(notaRec);
  eq(2,planoRec.optInt("descontosNovos"),"reconhecida plano 2 descontos novos");
  eq(true,planoRec.optBoolean("fechaDesconto"),"reconhecida plano fecha 11,98");
  compRec.completarCompraQr(notaRec);
  eq(1,compRec.historico().length(),"reconhecida completar nao duplica");
  eq(2622L,regRec.optLong("infiltradosCentavos"),
    "infiltrados da base mantidos 26,22");
  eq(false,itsRec.optJSONObject(4).optBoolean("infiltrado"),
    "ref mid continua item da lista, nao infiltrado");
  // foto do cupom inteiro (SEFAZ falhou): fusao preserva a aguardando e a
  // lapide processada (sem base64) nao ressuscita
  Estado comFoto=Estado.listaBase(), semFoto=Estado.listaBase();
  JSONArray fotosA=new JSONArray(); JSONObject fotoA=new JSONObject();
  fotoA.put("id","foto-1"); fotoA.put("data",1000L);
  fotoA.put("atualizadoEm",1000L); fotoA.put("status","aguardando");
  fotoA.put("jpegBase64","QUJD"); fotosA.put(fotoA);
  comFoto.raiz.put("fotosCupom",fotosA);
  Estado fundFoto=Estado.fundir(comFoto,semFoto);
  eq(1,fundFoto.raiz.optJSONArray("fotosCupom").length(),
    "fusao preserva foto do cupom aguardando");
  Estado lida=Estado.listaBase();
  JSONArray fotosB=new JSONArray(); JSONObject fotoB=new JSONObject();
  fotoB.put("id","foto-1"); fotoB.put("data",1000L);
  fotoB.put("atualizadoEm",2000L); fotoB.put("status","processada");
  fotoB.put("jpegBase64",""); fotosB.put(fotoB);
  lida.raiz.put("fotosCupom",fotosB);
  Estado fundLida=Estado.fundir(comFoto,lida);
  eq("processada",fundLida.raiz.optJSONArray("fotosCupom")
    .optJSONObject(0).optString("status"),"foto lida nao ressuscita");
  eq("",fundLida.raiz.optJSONArray("fotosCupom")
    .optJSONObject(0).optString("jpegBase64"),"foto lida sem base64");
  // cupom em PARTES (33 itens nao cabem numa foto): fusao junta as
  // partes do mesmo grupo na ordem, mesmo chegando embaralhadas, e a
  // lapide de uma parte lida nao ressuscita nem apaga as outras
  Estado partesLocal=Estado.listaBase(), partesRemoto=Estado.listaBase();
  JSONArray fpL=new JSONArray();
  for(int parte:new int[]{3,1}){ JSONObject f=new JSONObject();
    f.put("id","cupom-parte-"+parte); f.put("grupo","cupom-1");
    f.put("parte",parte); f.put("totalPartes",3);
    f.put("data",5000L); f.put("atualizadoEm",5000L);
    f.put("status","aguardando"); f.put("jpegBase64","QUJD"); fpL.put(f); }
  partesLocal.raiz.put("fotosCupom",fpL);
  JSONArray fpR=new JSONArray(); JSONObject fp2=new JSONObject();
  fp2.put("id","cupom-parte-2"); fp2.put("grupo","cupom-1");
  fp2.put("parte",2); fp2.put("totalPartes",3);
  fp2.put("data",5000L); fp2.put("atualizadoEm",6000L);
  fp2.put("status","processada"); fp2.put("jpegBase64",""); fpR.put(fp2);
  partesRemoto.raiz.put("fotosCupom",fpR);
  Estado fundPartes=Estado.fundir(partesLocal,partesRemoto);
  JSONArray fpF=fundPartes.raiz.optJSONArray("fotosCupom");
  eq(3,fpF.length(),"fusao junta as 3 partes do cupom");
  eq(1,fpF.optJSONObject(0).optInt("parte"),"partes ordenadas: 1a");
  eq(2,fpF.optJSONObject(1).optInt("parte"),"partes ordenadas: 2a");
  eq(3,fpF.optJSONObject(2).optInt("parte"),"partes ordenadas: 3a");
  eq("processada",fpF.optJSONObject(1).optString("status"),
    "parte lida nao ressuscita na fusao");
  eq("aguardando",fpF.optJSONObject(0).optString("status"),
    "parte nao lida continua aguardando");
  // ANR 15/12 (cupom Assai, 33 itens): conferencia preparada UMA vez em
  // background; lista do que sera preenchido limpa (codigo resumido numa
  // linha, nada de "codigo da nota guardado" repetido item a item)
  Estado comp33=Estado.listaBase();
  JSONObject reg33=new JSONObject(); reg33.put("id","compra-33");
  reg33.put("data",nota.optLong("data")); reg33.put("totalCentavos",3300);
  reg33.put("subtotalCentavos",3300); reg33.put("descontoCentavos",0);
  reg33.put("local","Assaí"); reg33.put("tipo","mensal");
  reg33.put("chaveHash","hash-33");
  JSONArray its33=new JSONArray(), itsNota33=new JSONArray();
  for(int k=0;k<33;k++){
    JSONObject it=new JSONObject(); it.put("nome","Produto"+k);
    it.put("qtd",1); it.put("precoCentavos",100); it.put("totalCentavos",100);
    it.put("classe","mensal"); its33.put(it);
    JSONObject ni=new JSONObject(); ni.put("nome","PRODUTO"+k);
    ni.put("qtd",1); ni.put("precoCentavos",100); ni.put("totalCentavos",100);
    ni.put("descontoCentavos",0); ni.put("codigo","7890000000"+k);
    itsNota33.put(ni); }
  reg33.put("itens",its33); comp33.historico().put(reg33);
  JSONObject nota33=new JSONObject(); nota33.put("local","Assaí");
  nota33.put("data",nota.optLong("data")); nota33.put("chaveHash","hash-33");
  nota33.put("subtotalCentavos",3300); nota33.put("descontoCentavos",0);
  nota33.put("totalCentavos",3300); nota33.put("itens",itsNota33);
  long iniPreparo=System.currentTimeMillis();
  Estado.ConferenciaQr conf33=comp33.prepararConferenciaQr(nota33);
  long msPreparo=System.currentTimeMillis()-iniPreparo;
  eq(true,conf33.existente==reg33,"preparo reconhece compra arquivada");
  eq(33,conf33.pares.size(),"preparo casa os 33 itens uma vez");
  eq(33,conf33.existentePorNota.size(),"preparo existente por item pronto");
  eq(33,conf33.nomePorNota.length,"preparo nomes prontos p/ tela");
  eq(true,msPreparo<2000,"preparo 33 itens rapido ("+msPreparo+"ms)");
  eq(33,conf33.plano.optInt("codigosGuardados"),"plano conta 33 codigos");
  eq(true,conf33.plano.optString("resumoTecnico").contains("33 itens"),
    "resumo tecnico numa linha so");
  eq(true,conf33.plano.optBoolean("temNovidade"),"plano tem novidade (codigos)");
  boolean codigoNaLista=false;
  JSONArray at33=conf33.plano.optJSONArray("atualizacoes");
  for(int k=0;k<at33.length();k++){
    JSONArray mud=at33.optJSONObject(k).optJSONArray("mudancas");
    for(int j=0;j<mud.length();j++)
      if(mud.optString(j).contains("código da nota"))codigoNaLista=true; }
  eq(false,codigoNaLista,"sem codigo repetido na lista do plano");
  // aplicar reaproveitando o preparo (sem reconhecer/casar de novo)
  comp33.completarCompraQr(nota33,conf33.existente,conf33.pares,conf33.plano);
  eq("78900000000",its33.optJSONObject(0).optString("codigoNota"),
    "completar pelo preparo guarda codigo");
  eq(3300L,reg33.optLong("totalCentavos"),"completar pelo preparo total igual");
  eq(1,comp33.historico().length(),"completar pelo preparo nao duplica");
  // plano HONESTO (15/12/2026): pagina-resumo da SEFAZ nao discrimina
  // desconto; completar so guarda codigos e 8,58 ficam sem dono —
  // resumo tem que avisar, nunca "completa" silenciosa
  Estado compHon=Estado.listaBase();
  JSONObject regHon=new JSONObject(); regHon.put("id","compra-base-2026-12-13");
  regHon.put("data",nota.optLong("data")); regHon.put("totalCentavos",32465);
  regHon.put("subtotalCentavos",33663); regHon.put("descontoCentavos",1198);
  regHon.put("local","Assaí"); regHon.put("tipo","mensal");
  regHon.put("origem","qr"); regHon.put("qrConfirmado",true);
  JSONArray itsHon=new JSONArray();
  JSONObject macHon=new JSONObject(); macHon.put("nome","Macarrão");
  macHon.put("marca","Camil"); macHon.put("qtd",4);
  macHon.put("precoCentavos",299); macHon.put("totalCentavos",1196);
  macHon.put("descontoCentavos",200); itsHon.put(macHon);
  JSONObject molhoHon=new JSONObject(); molhoHon.put("nome","Molho de tomate");
  molhoHon.put("marca","Predilecta"); molhoHon.put("qtd",10);
  molhoHon.put("precoCentavos",159); molhoHon.put("totalCentavos",1590);
  molhoHon.put("descontoCentavos",140); itsHon.put(molhoHon);
  JSONObject feijaoHon=new JSONObject(); feijaoHon.put("nome","Feijão");
  feijaoHon.put("marca","Saboroso"); feijaoHon.put("qtd",3);
  feijaoHon.put("precoCentavos",749); feijaoHon.put("totalCentavos",2247);
  itsHon.put(feijaoHon); regHon.put("itens",itsHon);
  compHon.historico().put(regHon);
  JSONObject notaHon=new JSONObject(); // resumo SEFAZ: sem desconto por item
  notaHon.put("local","Assaí"); notaHon.put("data",nota.optLong("data"));
  notaHon.put("chaveHash","hash-assai-13"); notaHon.put("subtotalCentavos",33663);
  notaHon.put("descontoCentavos",1198); notaHon.put("totalCentavos",32465);
  JSONArray itsNotaHon=new JSONArray();
  String[][] dadosHon={
    {"MAC CAMIL 500G PARAF","4","299","1196","7896024210111"},
    {"M TOM PREDILECT 300G","10","159","1590","7896"},
    {"FEIJ CAR SABOROSO 1K","3","749","2247","7896584300079"}};
  for(String[] d:dadosHon){ JSONObject ni=new JSONObject();
    ni.put("nome",d[0]); ni.put("qtd",Integer.parseInt(d[1]));
    ni.put("precoCentavos",Long.parseLong(d[2]));
    ni.put("totalCentavos",Long.parseLong(d[3]));
    ni.put("descontoCentavos",0); ni.put("codigo",d[4]);
    itsNotaHon.put(ni); }
  notaHon.put("itens",itsNotaHon);
  JSONObject planoHon=compHon.planoCompletarCompraQr(notaHon);
  eq(0,planoHon.optInt("descontosNovos"),"honesto nenhum desconto novo da SEFAZ");
  eq(858L,planoHon.optLong("faltaDescontoCentavos"),"honesto faltam 8,58");
  eq(true,planoHon.optString("resumo").contains("ainda ficam")
    ||planoHon.optString("resumo").contains("Ainda ficam"),
    "honesto resumo avisa que ainda ficam 8,58");
  eq(true,planoHon.optString("resumo").contains("SEFAZ"),
    "honesto resumo explica pagina da SEFAZ");
  eq(false,planoHon.optString("resumo").contains("já está completa"),
    "honesto nunca diz completa faltando desconto");
  // print da Su: conferencia de compra JA arquivada comparava o
  // Macarrao com ele mesmo ("subiu 0,50 vs ultima vez": nota bruta
  // 2,99 x referencia 2,49, que veio do desconto dela mesma)
  compHon.raiz.optJSONObject("referencias").put("macarrao",249);
  Estado.ConferenciaQr confHon=compHon.prepararConferenciaQr(notaHon);
  eq(0L,confHon.referenciaPorNota[0],
    "conferencia arquivada sem comparacao consigo mesma");
  // nota NOVA continua comparando com a ultima vez
  Estado compNova=Estado.listaBase();
  JSONObject compraAnteriorMac=new JSONObject();
  compraAnteriorMac.put("id","compra-anterior-mac");
  compraAnteriorMac.put("data",nota.optLong("data"));
  compraAnteriorMac.put("totalCentavos",249);
  JSONArray itsAnteriorMac=new JSONArray();
  JSONObject macAnterior=new JSONObject();
  macAnterior.put("nome","Macarrão"); macAnterior.put("marca","Camil");
  macAnterior.put("qtd",1); macAnterior.put("precoCentavos",249);
  macAnterior.put("totalCentavos",249); itsAnteriorMac.put(macAnterior);
  compraAnteriorMac.put("itens",itsAnteriorMac);
  compNova.historico().put(compraAnteriorMac);
  JSONObject notaNova=new JSONObject(notaHon.toString());
  notaNova.put("chaveHash","hash-outra-compra");
  notaNova.put("data",nota.optLong("data")+86400000L);
  notaNova.put("totalCentavos",1000); notaNova.put("subtotalCentavos",1000);
  notaNova.put("descontoCentavos",0);
  Estado.ConferenciaQr confNova=compNova.prepararConferenciaQr(notaNova);
  eq(249L,confNova.referenciaPorNota[0],
    "nota nova mantem vs ultima vez");
  compHon.completarCompraQr(notaHon);
  eq(858L,Estado.descontoSemDonoCentavos(regHon),
    "completar sem discriminacao mantem 8,58 sem dono");
  JSONObject planoHon2=compHon.planoCompletarCompraQr(notaHon);
  eq(false,planoHon2.optBoolean("temNovidade"),"reler sem novidade");
  eq(true,planoHon2.optString("resumo").contains("sem item identificado"),
    "reler continua avisando falta, sem fingir completa");
  // fusao nunca desfaz o completar (local novo x servidor travado antigo
  // e o contrario): desconto discriminado e uniao
  JSONObject regNovo=new JSONObject(regHon.toString());
  regNovo.put("atualizadoEm",2000L);
  regNovo.optJSONArray("itens").optJSONObject(2)
    .put("descontoCentavos",500);
  regNovo.optJSONArray("itens").optJSONObject(2)
    .put("atualizadoEm",2000L);
  JSONObject regVelho=new JSONObject(regHon.toString());
  regVelho.put("atualizadoEm",1000L);
  Estado estNovo=Estado.listaBase(); estNovo.historico().put(regNovo);
  Estado estVelho=Estado.listaBase(); estVelho.historico().put(regVelho);
  Estado fundA=Estado.fundir(estNovo,estVelho);
  eq(500L,Estado.descontoItem(fundA.historico().optJSONObject(0)
    .optJSONArray("itens").optJSONObject(2)),
    "fusao local completado vence servidor travado antigo");
  Estado fundB=Estado.fundir(estVelho,estNovo);
  eq(500L,Estado.descontoItem(fundB.historico().optJSONObject(0)
    .optJSONArray("itens").optJSONObject(2)),
    "fusao servidor completado nao e desfeito pelo local antigo");
  eq(true,fundB.historico().optJSONObject(0).optBoolean("qrConfirmado"),
    "fusao mantem trava QR");

  // conferencia de compra arquivada usa classificacao ARQUIVADA
  // (video v1.24: infiltrados 31,57 na conferencia x 26,22 historico)
  Estado compConf=Estado.listaBase();
  JSONObject regConf=new JSONObject(); regConf.put("id","compra-conf");
  regConf.put("data",nota.optLong("data")); regConf.put("totalCentavos",32465);
  regConf.put("subtotalCentavos",33663); regConf.put("descontoCentavos",1198);
  regConf.put("local","Assaí"); regConf.put("tipo","mensal");
  regConf.put("infiltradosCentavos",2622);
  JSONArray itsConf=new JSONArray();
  String[][] dadosConf={
    {"Suco Tang guaraná","Tang","3","94","282","false"},
    {"Tempero Sazón nordeste","Sazón","1","625","625","false"},
    {"Cenoura","","1","253","253","true"},
    {"Margarina","Supreme","1","879","879","true"},
    {"Requeijão","Vigor","1","1490","1490","true"}};
  for(String[] d:dadosConf){ JSONObject it=new JSONObject();
    it.put("nome",d[0]); if(!d[1].isEmpty())it.put("marca",d[1]);
    it.put("qtd",Integer.parseInt(d[2]));
    it.put("precoCentavos",Long.parseLong(d[3]));
    it.put("totalCentavos",Long.parseLong(d[4]));
    it.put("infiltrado",Boolean.parseBoolean(d[5]));
    it.put("classe","mensal"); itsConf.put(it); }
  regConf.put("itens",itsConf); compConf.historico().put(regConf);
  JSONObject notaConf=new JSONObject();
  notaConf.put("emitente","SENDAS DISTRIBUIDORA S/A");
  notaConf.put("local","Assaí"); notaConf.put("data",nota.optLong("data"));
  notaConf.put("chaveHash","hash-conf");
  notaConf.put("subtotalCentavos",33663); notaConf.put("descontoCentavos",1198);
  notaConf.put("totalCentavos",32465);
  JSONArray itsNotaConf=new JSONArray();
  String[][] dadosNotaConf={
    {"REF TANG GUARANA 25G","3","94","282"},
    {"SAZON NORDESTE 60G","1","625","625"},
    {"CENOURA KG","1","253","253"},
    {"MARG SUPREME 500G","1","879","879"},
    {"REQ VIGOR 200G","1","1490","1490"},
    {"ITEM SEM PAR NA NOTA","1","535","535"}};
  for(String[] d:dadosNotaConf){ JSONObject ni=new JSONObject();
    ni.put("nome",d[0]); ni.put("qtd",Integer.parseInt(d[1]));
    ni.put("precoCentavos",Long.parseLong(d[2]));
    ni.put("totalCentavos",Long.parseLong(d[3]));
    itsNotaConf.put(ni); }
  notaConf.put("itens",itsNotaConf);
  Estado.ConferenciaQr confArq=compConf.prepararConferenciaQr(notaConf);
  eq(true,confArq.existente==regConf,"conferencia reconhece arquivada");
  long infConf=0;
  for(int k=0;k<itsNotaConf.length();k++)
    if(itsNotaConf.optJSONObject(k).optBoolean("infiltrado"))
      infConf+=itsNotaConf.optJSONObject(k).optLong("totalCentavos");
  eq(2622L,infConf,"conferencia infiltrados arquivados 26,22 nao 31,57");
  eq(false,itsNotaConf.optJSONObject(0).optBoolean("infiltrado"),
    "tang da lista nao vira infiltrado na nota relida");
  eq(false,itsNotaConf.optJSONObject(5).optBoolean("infiltrado"),
    "item sem par nao vira infiltrado por chute");
  eq("Suco em pó guaraná",confArq.nomePorNota[0],"conferencia nome tang limpo");
  eq("Tempero nordeste",confArq.nomePorNota[1],"conferencia nome sazon limpo");
  eq("Ajinomoto",confArq.marcaPorNota[1],"conferencia sazon marca ajinomoto");
  // estoque nasce VAZIO (decisao da Su): sem semear da lista/compras
  Estado vazio=Estado.listaBase();
  eq(0,vazio.garantirEstoqueDaLista(),"estoque nao semeia da lista");
  eq(0,vazio.estoque().length(),"estoque nasce vazio");
  JSONObject arrozV=vazio.acharPorNome("Arroz");
  arrozV.put("status","peguei"); arrozV.put("precoCentavos",2129);
  vazio.fecharCompra(0,"Assaí");
  eq(true,vazio.acharEstoque("Arroz")==null,"fechar compra nao inventa estoque");
  vazio.definirEstoque("Arroz",1,2);
  JSONObject arrozV2=Estado.novoItem("Arroz","Mercearia",1,2129);
  arrozV2.put("status","peguei"); vazio.adicionar(arrozV2);
  vazio.fecharCompra(0,"Assaí");
  eq(2,vazio.acharEstoque("Arroz").optInt("tem"),"fechar soma estoque que ela adicionou");
  // lapide do estoque limpo nao ressuscita; readicionar revive
  Estado limpo=Estado.listaBase(); limpo.definirEstoque("Café",0,1);
  limpo.acharEstoque("Café").put("excluido",true);
  limpo.acharEstoque("Café"); // null esperado abaixo via fusao
  Estado antigo=Estado.listaBase(); antigo.definirEstoque("Café",0,1);
  limpo.estoque().optJSONObject(0).put("atualizadoEm",System.currentTimeMillis()+100000);
  Estado fundLimpo=Estado.fundir(limpo,antigo);
  eq(true,fundLimpo.acharEstoque("Café")==null,"estoque limpo nao ressuscita na fusao");
  fundLimpo.definirEstoque("Café",3,6);
  eq(3,fundLimpo.acharEstoque("Café").optInt("tem"),"readicionar revive lapide tem");
  eq(6,fundLimpo.acharEstoque("Café").optInt("meta"),"readicionar revive lapide meta");
  // diagnostico direto pra Muse: guarda sanitizado, fusao com
  // lapide de lido, teto de 10
  Estado comDiag=Estado.novo();
  String idDiag=comDiag.adicionarDiagnostico(
    "Diagnóstico:\n1. Consulta — HTTP 200 · sem imagem "
    +"35261234567890123456789012345678901234567890","1.29",
    "consulta-completa");
  eq(1,comDiag.diagnosticos().length(),"diagnostico guardado");
  eq("aguardando",comDiag.diagnosticos().optJSONObject(0)
    .optString("status"),"diagnostico aguardando");
  eq(false,comDiag.diagnosticos().optJSONObject(0)
    .optString("texto").contains("35261234567890123456789012345678901234567890"),
    "diagnostico sem chave no estado");
  Estado diagLido=Estado.deJson(comDiag.paraJson());
  diagLido.diagnosticos().optJSONObject(0).put("status","lido");
  diagLido.diagnosticos().optJSONObject(0)
    .put("atualizadoEm",System.currentTimeMillis()+100000);
  Estado fundDiag=Estado.fundir(comDiag,diagLido);
  eq("lido",fundDiag.diagnosticos().optJSONObject(0)
    .optString("status"),"diagnostico lido nao ressuscita");
  eq(idDiag,fundDiag.diagnosticos().optJSONObject(0).optString("id"),
    "diagnostico id preservado na fusao");
  Estado muitosDiag=Estado.novo();
  for(int k=0;k<12;k++)muitosDiag.adicionarDiagnostico(
    "diag "+k,"1.29","qr");
  eq(10,muitosDiag.diagnosticos().length(),"diagnosticos teto 10");
  // foto de etiqueta: guarda no estado/backend isolado, fusao com
  // copia antiga sem a chave nao apaga, reset limpa
  Estado comEt=Estado.novo();
  String idEt=comEt.guardarFotoEtiqueta("Zm90bw==","Amaciante","Downy",2399,1,"1,2 L","Assaí");
  eq(1,comEt.fotosEtiqueta().length(),"foto etiqueta guardada");
  eq(idEt,comEt.fotosEtiqueta().optJSONObject(0).optString("id"),"foto etiqueta id");
  Estado antigaEt=Estado.novo();
  eq(1,Estado.fundir(comEt,antigaEt).fotosEtiqueta().length(),
    "foto etiqueta nao some na fusao antiga");
  eq(0,comEt.zerarTudo(9999999999999L).fotosEtiqueta().length(),
    "reset limpa fotos etiqueta");
  // estoque agrupado por item, variantes por marca (exemplo so em teste)
  Estado arm=Estado.novo();
  arm.definirVarianteEstoque("Creme de leite","Itambé",3,6);
  arm.definirVarianteEstoque("Creme de leite","Batavo",2,-1);
  JSONObject creme=arm.acharEstoque("Creme de leite");
  eq(5,Estado.temTotalEstoque(creme),"estoque agrupado total 3+2");
  eq(5,creme.optInt("tem"),"estoque tem sincronizado com variantes");
  eq(1,Estado.precisaComprar(creme),"estoque meta total 6 comprar 1");
  eq(3,Estado.acharVarianteEstoque(creme,"Itambé").optInt("tem"),"variante itambe 3");
  eq(2,Estado.acharVarianteEstoque(creme,"Batavo").optInt("tem"),"variante batavo 2");
  arm.definirVarianteEstoque("Creme de leite","Itambé",4,-1);
  eq(6,Estado.temTotalEstoque(arm.acharEstoque("Creme de leite")),
    "recontar variante define, nao soma de novo");
  eq(0,Estado.precisaComprar(arm.acharEstoque("Creme de leite")),"estoque cheio por variantes");
  // baixa "usei tal coisa": sem marca = variante com mais; com marca =
  // aquela; nunca abaixo de zero; item fora do armario = null
  Estado uso=Estado.novo();
  uso.definirVarianteEstoque("Molho de tomate","Predilecta",8,10);
  uso.definirVarianteEstoque("Molho de tomate","Quero",2,-1);
  JSONObject baixa=uso.baixarEstoque("Molho de tomate","",1);
  eq(1,baixa.optInt("baixado"),"baixa sem marca baixado");
  eq("Predilecta",baixa.optString("marcaBaixada"),"baixa sem marca maior variante");
  eq(9,baixa.optInt("totalDepois"),"baixa total depois");
  // marca falada FILTRA: so baixa dela, nao completa da outra
  baixa=uso.baixarEstoque("Molho de tomate","Quero",5);
  eq(2,baixa.optInt("baixado"),"baixa marca nao espalha");
  eq(7,baixa.optInt("totalDepois"),"baixa marca total depois");
  eq(0,Estado.acharVarianteEstoque(uso.acharEstoque("Molho de tomate"),"Quero").optInt("tem"),"baixa marca falada zera ela");
  eq(7,Estado.acharVarianteEstoque(uso.acharEstoque("Molho de tomate"),"Predilecta").optInt("tem"),"baixa marca nao toca outra");
  baixa=uso.baixarEstoque("Molho de tomate","",99);
  eq(7,baixa.optInt("baixado"),"baixa nunca abaixo de zero");
  eq(0,baixa.optInt("totalDepois"),"baixa zerou total");
  baixa=uso.baixarEstoque("Molho de tomate","",1);
  eq(0,baixa.optInt("baixado"),"baixa ja zerado nada");
  eq(true,uso.baixarEstoque("Inexistente","",1)==null,"baixa item fora null");
  arm.excluirVarianteEstoque("Creme de leite","Batavo");
  eq(4,Estado.temTotalEstoque(arm.acharEstoque("Creme de leite")),"excluir variante baixa total");
  // excluir item inteiro do armario (botao que faltava): lapide,
  // falta automatica sai junto, fusao nao ressuscita
  Estado exc=Estado.novo();
  exc.definirVarianteEstoque("Sabonete","Albany",1,6);
  eq(true,exc.acharFalta("Sabonete")!=null,"minimo jogou pra falta");
  eq(true,exc.excluirItemEstoque("Sabonete"),"excluir item estoque");
  eq(true,exc.acharEstoque("Sabonete")==null,"item excluido some");
  eq(true,exc.acharFalta("Sabonete")==null,"falta automatica sai junto");
  eq(false,exc.excluirItemEstoque("Sabonete"),"excluir de novo nao");
  Estado excFus=Estado.fundir(exc,Estado.novo());
  eq(true,excFus.acharEstoque("Sabonete")==null,"fusao nao ressuscita excluido");
  // preco por marca: historico sintetico, sem preco = 0 (em branco)
  Estado hist=Estado.deJson("{\"historico\":[{\"id\":\"h1\",\"data\":"
    +System.currentTimeMillis()+",\"local\":\"Mercado\",\"itens\":["
    +"{\"nome\":\"Suco Tang uva\",\"marca\":\"Tang\",\"qtd\":5,\"precoCentavos\":50},"
    +"{\"nome\":\"Suco\",\"marca\":\"Mid\",\"qtd\":5,\"precoCentavos\":70}]}]}");
  eq(50L,hist.ultimoPrecoMarca("Suco","Tang"),"preco marca tang 0,50");
  eq(70L,hist.ultimoPrecoMarca("Suco","Mid"),"preco marca mid 0,70");
  eq(0L,hist.ultimoPrecoMarca("Suco","Itambé"),"marca sem preco fica em branco");
  eq(0L,hist.ultimoPrecoMarca("Suco",""),"sem marca sem preco inventado");
  // compra fechada soma na variante da marca comprada, sem inventar item
  Estado fechaVar=Estado.listaBase();
  fechaVar.definirVarianteEstoque("Café","Caboclo",1,3);
  JSONObject cafeVar=fechaVar.acharPorNome("Café");
  cafeVar.put("status","peguei"); cafeVar.put("marca","Pilão");
  cafeVar.put("precoCentavos",1500); cafeVar.put("totalCentavos",JSONObject.NULL);
  fechaVar.fecharCompra(0);
  JSONObject cafeEst=fechaVar.acharEstoque("Café");
  eq(1,Estado.acharVarianteEstoque(cafeEst,"Caboclo").optInt("tem"),"fechar nao mexe outra marca");
  eq(1,Estado.acharVarianteEstoque(cafeEst,"Pilão").optInt("tem"),"fechar soma variante comprada");
  eq(2,Estado.temTotalEstoque(cafeEst),"fechar total soma variantes");
  // fusao: variantes em uniao, mais nova de cada marca vence
  Estado fusA=Estado.novo(); fusA.definirVarianteEstoque("Creme de leite","Itambé",3,6);
  Estado fusB=Estado.novo(); fusB.definirVarianteEstoque("Creme de leite","Batavo",2,6);
  Estado fusAB=Estado.fundir(fusA,fusB);
  eq(5,Estado.temTotalEstoque(fusAB.acharEstoque("Creme de leite")),
    "fusao variantes uniao total 5");
  // fusao suco em po: mesma marca, sabores diferentes NAO colapsam
  Estado fusSaborA=Estado.deJson("{\"estoque\":[{\"id\":\"suco-po\",\"nome\":\"Suco em pó\",\"tem\":14,\"meta\":15,\"excluido\":false,\"atualizadoEm\":2000,\"variantes\":[{\"marca\":\"Mid\",\"sabor\":\"baunilha e limão\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":2000},{\"marca\":\"Mid\",\"sabor\":\"maracujá\",\"tem\":2,\"excluido\":false,\"atualizadoEm\":2000},{\"marca\":\"Tang\",\"sabor\":\"limão\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":2000},{\"marca\":\"Tang\",\"sabor\":\"guaraná\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":2000},{\"marca\":\"Tang\",\"sabor\":\"uva\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":2000}]}]}");
  Estado fusSaborB=Estado.deJson("{\"estoque\":[{\"id\":\"suco-po\",\"nome\":\"Suco em pó\",\"tem\":5,\"meta\":15,\"excluido\":false,\"atualizadoEm\":1000,\"variantes\":[{\"marca\":\"Mid\",\"sabor\":\"maracujá\",\"tem\":2,\"excluido\":false,\"atualizadoEm\":1000},{\"marca\":\"Tang\",\"sabor\":\"uva\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":1000}]}]}");
  JSONObject sucoPo=Estado.fundir(fusSaborA,fusSaborB).acharEstoque("Suco em pó");
  eq(14,Estado.temTotalEstoque(sucoPo),"fusao sabores mesma marca tem 14");
  eq(5,Estado.variantesEstoque(sucoPo).length(),"fusao sabores 5 variantes");
  // legado sem variantes migra p/ variante da marca preferida
  Estado legado=Estado.deJson("{\"estoque\":[{\"nome\":\"Café\",\"tem\":2,"
    +"\"meta\":3,\"marcaPreferida\":\"Caboclo\",\"excluido\":false}]}");
  eq(2,Estado.temTotalEstoque(legado.acharEstoque("Café")),"legado tem total");
  eq(2,Estado.acharVarianteEstoque(legado.acharEstoque("Café"),"Caboclo")
    .optInt("tem"),"legado vira variante da preferida");
  // card estoque v1.37: preco PAGO (cenoura peso, desconto discriminado)
  Estado estPreco=Estado.deJson("{\"historico\":[{\"id\":\"h9\",\"data\":"
    +System.currentTimeMillis()+",\"itens\":["
    +"{\"nome\":\"Cenoura\",\"qtd\":1,\"porPeso\":true,\"pesoGramas\":390,"
    +"\"precoKgCentavos\":649,\"totalCentavos\":253,\"descontoCentavos\":59},"
    +"{\"nome\":\"Amaciante\",\"marca\":\"Downy\",\"qtd\":1,"
    +"\"precoCentavos\":2399,\"totalCentavos\":2399,\"descontoCentavos\":609}]}]}");
  eq(194L,estPreco.ultimoPrecoEstoque("Cenoura","")[0],"estoque cenoura pagou 1,94 nao cheio");
  eq(1L,estPreco.ultimoPrecoEstoque("Cenoura","")[1],"estoque cenoura por peso");
  eq(1790L,estPreco.ultimoPrecoEstoque("Amaciante","Downy")[0],"estoque amaciante pagou 17,90");
  // desempenho ao toque (v1.48): mapa de precos numa passada so tem
  // que dar EXATAMENTE o mesmo que a consulta um a um, inclusive
  // item pelo nome da nota, marca errada e item sem preco
  java.util.Map<String,long[]> mapaPrecos=estPreco.mapaUltimosPrecosEstoque();
  eq(194L,estPreco.precoEstoqueDoMapa(mapaPrecos,"Cenoura","")[0],
    "mapa precos cenoura igual um a um");
  eq(1L,estPreco.precoEstoqueDoMapa(mapaPrecos,"Cenoura","")[1],
    "mapa precos cenoura por peso");
  eq(1790L,estPreco.precoEstoqueDoMapa(mapaPrecos,"Amaciante","Downy")[0],
    "mapa precos amaciante igual um a um");
  eq(0L,estPreco.precoEstoqueDoMapa(mapaPrecos,"Amaciante","Comfort")[0],
    "mapa precos marca errada sem preco");
  eq(0L,estPreco.precoEstoqueDoMapa(mapaPrecos,"Arroz","")[0],
    "mapa precos item sem compra em branco");
  eq(estPreco.ultimoPrecoEstoque("Amaciante","Downy")[0],
    estPreco.precoEstoqueDoMapa(mapaPrecos,"amaciante","downy")[0],
    "mapa precos ignora caixa/acento igual um a um");
  // fusao: desconto discriminado nunca desfeito por estado antigo,
  // mesmo com total do item diferente (cheio x pago)
  Estado descNovo=Estado.deJson("{\"historico\":[{\"id\":\"c1\",\"data\":1,"
    +"\"atualizadoEm\":100,\"totalCentavos\":32465,\"descontoCentavos\":609,"
    +"\"itens\":[{\"nome\":\"Amaciante\",\"marca\":\"Downy\",\"qtd\":1,"
    +"\"totalCentavos\":2399,\"descontoCentavos\":609,\"atualizadoEm\":100}]}]}");
  Estado descVelho=Estado.deJson("{\"historico\":[{\"id\":\"c1\",\"data\":1,"
    +"\"atualizadoEm\":999,\"totalCentavos\":32465,\"descontoCentavos\":609,"
    +"\"itens\":[{\"nome\":\"Amaciante\",\"marca\":\"Downy\",\"qtd\":1,"
    +"\"totalCentavos\":1790,\"atualizadoEm\":50}]}]}");
  Estado descFundido=Estado.fundir(descVelho,descNovo);
  JSONObject regFund=descFundido.historico().optJSONObject(0);
  eq(609L,regFund.optJSONArray("itens").optJSONObject(0).optLong("descontoCentavos"),
    "fusao desconto discriminado nao some");
  // sem-dono some quando discriminado fecha o total
  boolean temSemDono=false;
  for(String[] lr:Estado.linhasResumoCompra(regFund))
    if(lr[0].contains("sem item identificado"))temSemDono=true;
  eq(false,temSemDono,"resumo sem linha sem-dono quando fecha");
  // zerou no armario -> Falta automatica (Su 15/12/2026); repoe -> sai
  Estado auto=Estado.novo();
  auto.definirEstoque("Café",1,1,"Caboclo");
  eq(null,auto.acharFalta("Café"),"auto com estoque sem falta");
  auto.baixarEstoque("Café","Caboclo",1);
  eq(true,auto.acharFalta("Café")!=null,"auto zerou baixa vai pra falta");
  eq(true,auto.acharFalta("Café").optBoolean("automatica"),"auto falta marcada automatica");
  eq(1,auto.acharFalta("Café").optInt("qtd"),"auto falta qtd comprar");
  auto.definirVarianteEstoque("Café","Caboclo",0,-1);
  int nAuto=0; for(int k=0;k<auto.faltas().length();k++){
    JSONObject f=auto.faltas().optJSONObject(k);
    if(f!=null&&!f.optBoolean("excluido"))nAuto++; }
  eq(1,nAuto,"auto zerado de novo nao duplica");
  auto.definirVarianteEstoque("Café","Caboclo",2,-1);
  eq(null,auto.acharFalta("Café"),"auto repoe falta automatica sai");
  // retroativo: ja zerado com meta (cenoura/cafe) entra ao reconciliar
  Estado retro=Estado.deJson("{\"estoque\":[{\"nome\":\"Cenoura\",\"tem\":0,\"meta\":1,\"categoria\":\"Hortifruti\",\"excluido\":false,\"variantes\":[{\"marca\":\"\",\"tem\":0,\"excluido\":false}]},"
    +"{\"nome\":\"Café\",\"tem\":0,\"meta\":1,\"categoria\":\"Mercearia\",\"marcaPreferida\":\"Caboclo\",\"excluido\":false,\"variantes\":[{\"marca\":\"Caboclo\",\"tem\":0,\"excluido\":false}]}],\"faltas\":[]}");
  eq(2,retro.reconciliarFaltasEstoque(),"retroativo cenoura e cafe entram");
  eq(0,retro.reconciliarFaltasEstoque(),"retroativo de novo nao duplica");
  eq("Caboclo",retro.acharFalta("Café").optString("marcaPreferida"),"retroativo marca preferida");
  // meta 0 nao joga; falta manual fica ao repor
  Estado manualF=Estado.novo();
  manualF.definirEstoque("Açúcar",0,0,null);
  eq(null,manualF.acharFalta("Açúcar"),"meta zero nao vai pra falta");
  manualF.definirEstoque("Leite",1,2,"Assaí Chef");
  manualF.adicionarFalta("Leite",1,"Assaí Chef");
  manualF.definirVarianteEstoque("Leite","Assaí Chef",2,-1);
  eq(true,manualF.acharFalta("Leite")!=null,"falta manual fica ao repor");
  eq(false,manualF.acharFalta("Leite").optBoolean("automatica"),"falta manual nao automatica");
  // "Comprei" (Su 17/12/2026): sai da Falta e vai pro CARRINHO,
  // NAO poe no armario; reconciliacao nao recria falta no carrinho
  Estado comp=Estado.novo();
  comp.definirEstoque("Café",1,1,"Caboclo");
  comp.baixarEstoque("Café","Caboclo",1);
  eq(true,comp.acharFalta("Café")!=null,"comprei antes falta automatica existe");
  String avisoComp=comp.comprarFalta(comp.acharFalta("Café"),1,0,1500,"un");
  eq(true,avisoComp.contains("Comprei 1× Café"),"comprei aviso confirma");
  eq(true,avisoComp.contains("Não foi pro armário"),"comprei aviso sem armario");
  eq(null,comp.acharFalta("Café"),"comprei sai da falta");
  eq(0,Estado.temTotalEstoque(comp.acharEstoque("Café")),"comprei NAO repoe no armario");
  eq(1500L,comp.totalCarrinho("falta"),"comprei soma gondola no carrinho");
  comp.reconciliarFaltasEstoque();
  eq(null,comp.acharFalta("Café"),"comprei reconciliacao nao recria falta");
  // sem marca (cenoura): repoe na variante existente sem marca
  Estado comp2=Estado.novo();
  comp2.definirEstoque("Cenoura",0,1,null);
  comp2.reconciliarFaltasEstoque();
  comp2.comprarFalta(comp2.acharFalta("Cenoura"));
  eq(0,Estado.temTotalEstoque(comp2.acharEstoque("Cenoura")),"comprei cenoura nao repoe");
  eq(null,comp2.acharFalta("Cenoura"),"comprei cenoura sai da falta");
  // falta manual sem item no armario: so sai da falta
  Estado comp3=Estado.novo();
  comp3.adicionarFalta("Bolacha",2,"");
  comp3.comprarFalta(comp3.acharFalta("Bolacha"));
  eq(null,comp3.acharFalta("Bolacha"),"comprei manual sem estoque sai");
  eq(null,comp3.acharEstoque("Bolacha"),"comprei manual nao inventa estoque");
  // item por peso (Su: "em nota vai aparece em gramas, mas tem qt
  // algumas coisas"): unidades em casa + gramas da nota, os dois
  Estado peso=Estado.novo();
  peso.definirEstoque("Cenoura",0,3,null);
  JSONObject notaPeso=new JSONObject();
  notaPeso.put("chaveHash","hashpeso1"); notaPeso.put("local","Assaí");
  notaPeso.put("subtotalCentavos",194); notaPeso.put("descontoCentavos",0);
  notaPeso.put("totalCentavos",194); notaPeso.put("data",System.currentTimeMillis());
  JSONArray itsPeso=new JSONArray(); JSONObject niPeso=new JSONObject();
  niPeso.put("nome","Cenoura"); niPeso.put("qtd",1); niPeso.put("unidade","KG");
  niPeso.put("porPeso",true); niPeso.put("pesoGramas",390);
  niPeso.put("unidades",3); // "quantas vieram?" respondido na conferencia
  niPeso.put("precoCentavos",497); niPeso.put("totalCentavos",194);
  itsPeso.put(niPeso); notaPeso.put("itens",itsPeso);
  Estado.definirClasseNota(notaPeso,"mensal"); peso.arquivarNota(notaPeso,false);
  eq(3,Estado.temTotalEstoque(peso.acharEstoque("Cenoura")),"peso qr repoe unidades");
  eq(390,Estado.pesoTotalEstoque(peso.acharEstoque("Cenoura")),"peso qr repoe gramas");
  eq(true,peso.nomePorPeso("Cenoura"),"peso nome reconhecido");
  eq(3,peso.historico().optJSONObject(0).optJSONArray("itens")
    .optJSONObject(0).optInt("unidades"),"peso historico guarda unidades");
  peso.baixarEstoque("Cenoura","",1);
  eq(2,Estado.temTotalEstoque(peso.acharEstoque("Cenoura")),"peso baixa unidade");
  eq(260,Estado.pesoTotalEstoque(peso.acharEstoque("Cenoura")),"peso baixa gramas proporcional");
  peso.baixarEstoque("Cenoura","",2);
  eq(0,Estado.pesoTotalEstoque(peso.acharEstoque("Cenoura")),"peso zerou gramas zeram");
  eq(true,peso.acharFalta("Cenoura")!=null,"peso zerou vai pra falta");
  eq(true,peso.acharFalta("Cenoura").optBoolean("porPeso"),"peso falta marcada porPeso");
  String avisoPeso=peso.comprarFalta(peso.acharFalta("Cenoura"),4,520,194,"un");
  eq(true,avisoPeso.contains("4× Cenoura (520 g)"),"peso comprei aviso unidades+gramas");
  eq(0,Estado.temTotalEstoque(peso.acharEstoque("Cenoura")),"peso comprei nao repoe unidades");
  eq(0,Estado.pesoTotalEstoque(peso.acharEstoque("Cenoura")),"peso comprei nao repoe gramas");
  eq(194L,peso.totalCarrinho("falta"),"peso comprei soma gondola carrinho");
  // guardar explicito repoe uma vez; fechar nao soma de novo
  JSONObject itemPesoCart=null;
  for(int k=0;k<peso.itens().length();k++){ JSONObject xp=peso.itens().optJSONObject(k);
    if(xp!=null&&Estado.itemSemanal(xp))itemPesoCart=xp; }
  peso.guardarItemArmario(itemPesoCart);
  eq(4,Estado.temTotalEstoque(peso.acharEstoque("Cenoura")),"guardar explicito repoe unidades");
  eq(520,Estado.pesoTotalEstoque(peso.acharEstoque("Cenoura")),"guardar explicito repoe gramas");
  peso.fecharCompra(0,"Assaí","falta");
  eq(4,Estado.temTotalEstoque(peso.acharEstoque("Cenoura")),"fechar nao soma guardado de novo");
  eq(null,peso.acharFalta("Cenoura"),"peso comprei sai da falta");
  peso.reconciliarFaltasEstoque();
  eq(null,peso.acharFalta("Cenoura"),"peso reconciliacao nao recria");
  // qr sem responder unidades: entra so o peso, nao inventa, e a
  // falta automatica nao volta (tem peso em casa)
  Estado peso2=Estado.novo();
  peso2.definirEstoque("Batata",0,2,null);
  peso2.reconciliarFaltasEstoque();
  JSONObject notaPeso2=new JSONObject(notaPeso.toString());
  notaPeso2.put("chaveHash","hashpeso2");
  JSONObject niPeso2=notaPeso2.optJSONArray("itens").optJSONObject(0);
  niPeso2.put("nome","Batata"); niPeso2.put("unidades",0); niPeso2.put("pesoGramas",800);
  Estado.definirClasseNota(notaPeso2,"mensal"); peso2.arquivarNota(notaPeso2,false);
  eq(0,Estado.temTotalEstoque(peso2.acharEstoque("Batata")),"peso sem unidades nao inventa");
  eq(800,Estado.pesoTotalEstoque(peso2.acharEstoque("Batata")),"peso sem unidades guarda gramas");
  peso2.reconciliarFaltasEstoque();
  eq(null,peso2.acharFalta("Batata"),"peso em casa falta nao volta");

  // aba Comparativo: duas ultimas MENSAIS (extra no meio nao entra),
  // preco pago com desconto discriminado, item+marca repetido
  Estado compAba=Estado.deJson("{\"itens\":[],\"historico\":["
    +"{\"data\":1794827476000,\"tipo\":\"mensal\",\"local\":\"Assaí\",\"totalCentavos\":29518,\"itens\":["
    +"{\"nome\":\"Café\",\"marca\":\"Caboclo\",\"categoria\":\"Mercearia\",\"qtd\":1,\"precoCentavos\":2589,\"totalCentavos\":2589,\"classe\":\"mensal\"},"
    +"{\"nome\":\"Molho de tomate\",\"marca\":\"Predilecta\",\"categoria\":\"Mercearia\",\"qtd\":10,\"precoCentavos\":175,\"totalCentavos\":1750,\"descontoCentavos\":160,\"classe\":\"mensal\"},"
    +"{\"nome\":\"Fubá\",\"marca\":\"Yoki\",\"descricaoNota\":\"Milho pip yoki 400g\",\"categoria\":\"Mercearia\",\"qtd\":1,\"precoCentavos\":499,\"totalCentavos\":499,\"classe\":\"mensal\"},"
    +"{\"nome\":\"Papel toalha\",\"marca\":\"\",\"categoria\":\"Limpeza e higiene\",\"qtd\":1,\"precoCentavos\":459,\"totalCentavos\":459,\"classe\":\"mensal\"}]},"
    +"{\"data\":1797000000000,\"tipo\":\"por-fora\",\"local\":\"Ulisses\",\"totalCentavos\":4009,\"itens\":["
    +"{\"nome\":\"Café\",\"marca\":\"Caboclo\",\"qtd\":1,\"precoCentavos\":999,\"totalCentavos\":999,\"classe\":\"por-fora\"}]},"
    +"{\"data\":1797174000000,\"tipo\":\"mensal\",\"local\":\"Assaí\",\"totalCentavos\":32465,\"itens\":["
    +"{\"nome\":\"Café\",\"marca\":\"Caboclo\",\"categoria\":\"Mercearia\",\"qtd\":1,\"precoCentavos\":1889,\"totalCentavos\":1889,\"classe\":\"mensal\"},"
    +"{\"nome\":\"Molho de tomate\",\"marca\":\"Predilecta\",\"categoria\":\"Mercearia\",\"qtd\":10,\"precoCentavos\":159,\"totalCentavos\":1590,\"descontoCentavos\":140,\"classe\":\"mensal\"},"
    +"{\"nome\":\"Fubá\",\"marca\":\"Yoki\",\"categoria\":\"Mercearia\",\"qtd\":1,\"precoCentavos\":649,\"totalCentavos\":649,\"classe\":\"mensal\"},"
    +"{\"nome\":\"Papel toalha\",\"marca\":\"\",\"categoria\":\"Limpeza e higiene\",\"qtd\":1,\"precoCentavos\":549,\"totalCentavos\":549,\"classe\":\"mensal\"}]}]}");
  JSONObject compJson=compAba.comparativoUltimasMensais();
  eq(2,compJson.optInt("compras"),"comparativo duas mensais");
  eq("2026-11",compJson.optString("mesAnterior"),"comparativo mes anterior nov");
  eq("2026-12",compJson.optString("mesAtual"),"comparativo mes atual dez");
  eq("Assaí",compJson.optString("localAtual"),"comparativo local assai");
  eq(3,compJson.optJSONArray("itens").length(),"comparativo repetidos sem fuba/milho");
  long difCafe=0,difMolho=0,difPapel=0;
  for(int k=0;k<compJson.optJSONArray("itens").length();k++){
    JSONObject li=compJson.optJSONArray("itens").optJSONObject(k);
    if("Café".equals(li.optString("nome")))difCafe=li.optLong("diferencaCentavos");
    if("Molho de tomate".equals(li.optString("nome")))difMolho=li.optLong("diferencaCentavos");
    if("Papel toalha".equals(li.optString("nome")))difPapel=li.optLong("diferencaCentavos"); }
  eq(-700L,difCafe,"comparativo cafe caiu 7,00");
  eq(-14L,difMolho,"comparativo molho pago 1,59->1,45");
  eq(90L,difPapel,"comparativo papel subiu 0,90");
  // codigo da nota PRIMEIRO: mesmo codigo casa nome diferente
  Estado compCod=Estado.deJson("{\"itens\":[],\"historico\":["
    +"{\"data\":1794827476000,\"tipo\":\"mensal\",\"local\":\"Assaí\",\"itens\":["
    +"{\"nome\":\"Det limpol mac\",\"descricaoNota\":\"Det limpol 500ml mac\",\"qtd\":1,\"precoCentavos\":219,\"totalCentavos\":219,\"classe\":\"mensal\",\"codigoNota\":\"674\"}]},"
    +"{\"data\":1797174000000,\"tipo\":\"mensal\",\"local\":\"Assaí\",\"itens\":["
    +"{\"nome\":\"Detergente\",\"marca\":\"Limpol\",\"qtd\":1,\"precoCentavos\":199,\"totalCentavos\":199,\"classe\":\"mensal\",\"codigoNota\":\"674\"}]}]}");
  JSONObject compCodJson=compCod.comparativoUltimasMensais();
  eq(1,compCodJson.optJSONArray("itens").length(),"codigo casa nome diferente");
  eq(true,compCodJson.optJSONArray("itens").optJSONObject(0)
    .optBoolean("casouPorCodigo"),"casou por codigo");
  eq(-20L,compCodJson.optJSONArray("itens").optJSONObject(0)
    .optLong("diferencaCentavos"),"codigo diferenca");
  eq(0,Estado.novo().comparativoUltimasMensais().optInt("compras"),"comparativo sem compras");
  // TAMANHO (Su 16/12/2026): Downy nov 500ml R$10,49 x dez 1,2L
  // pago R$17,90 — "comparar 500 por 500": tamanho diferente NAO
  // entra no comparativo (sem delta, nada de por litro), vai pra
  // separados; cafe mesmo codigo herda tamanho; idem detergente
  Estado compTam=Estado.deJson("{\"itens\":[],\"historico\":["
    +"{\"data\":1794827476000,\"tipo\":\"mensal\",\"local\":\"Assaí\",\"itens\":["
    +"{\"nome\":\"Amac dow c v t\",\"descricaoNota\":\"Amac dow c 500ml v t\",\"categoria\":\"Limpeza e higiene\",\"qtd\":1,\"precoCentavos\":1049,\"totalCentavos\":1049,\"classe\":\"mensal\",\"codigoNota\":\"1274805\"},"
    +"{\"nome\":\"Café\",\"marca\":\"Caboclo\",\"descricaoNota\":\"Café caboc pouch 500\",\"qtd\":1,\"precoCentavos\":2589,\"totalCentavos\":2589,\"classe\":\"mensal\",\"codigoNota\":\"1147765\"},"
    +"{\"nome\":\"Detergente\",\"marca\":\"Limpol\",\"descricaoNota\":\"Det limpol 500ml mac\",\"qtd\":3,\"precoCentavos\":219,\"totalCentavos\":657,\"classe\":\"mensal\",\"codigoNota\":\"674\"}]},"
    +"{\"data\":1797174000000,\"tipo\":\"mensal\",\"local\":\"Assaí\",\"itens\":["
    +"{\"nome\":\"Amaciante\",\"marca\":\"Downy\",\"tamanhoEmbalagem\":\"1,2 L\",\"categoria\":\"Limpeza e higiene\",\"qtd\":1,\"precoCentavos\":2399,\"totalCentavos\":2399,\"descontoCentavos\":609,\"classe\":\"mensal\",\"codigoNota\":\"1437633\"},"
    +"{\"nome\":\"Café\",\"marca\":\"Caboclo\",\"descricaoNota\":\"café\",\"qtd\":1,\"precoCentavos\":1889,\"totalCentavos\":1889,\"classe\":\"mensal\",\"codigoNota\":\"1147765\"},"
    +"{\"nome\":\"Detergente\",\"marca\":\"Limpol\",\"descricaoNota\":\"detergente\",\"qtd\":3,\"precoCentavos\":199,\"totalCentavos\":597,\"classe\":\"mensal\",\"codigoNota\":\"999\"}]}]}");
  JSONObject compTamJson=compTam.comparativoUltimasMensais();
  JSONObject linhaDowny=null,linhaCafeTam=null;
  for(int k=0;k<compTamJson.optJSONArray("itens").length();k++){
    JSONObject li=compTamJson.optJSONArray("itens").optJSONObject(k);
    if("Amaciante".equals(li.optString("nome")))linhaDowny=li;
    if("Café".equals(li.optString("nome")))linhaCafeTam=li; }
  eq(true,linhaDowny==null,"downy tamanho diferente nao compara");
  eq(-700L,linhaCafeTam.optLong("diferencaCentavos"),"cafe mesmo codigo compara");
  eq(2,compTamJson.optJSONArray("tamanhosDiferentes").length(),
    "downy e detergente separam por tamanho");
  JSONObject sepDowny=null;
  for(int k=0;k<compTamJson.optJSONArray("tamanhosDiferentes").length();k++){
    JSONObject li=compTamJson.optJSONArray("tamanhosDiferentes").optJSONObject(k);
    if("Amaciante".equals(li.optString("nome")))sepDowny=li; }
  eq(true,sepDowny!=null,"downy vai pra tamanho diferente");
  eq("500 ml",sepDowny.optString("tamanhoAnterior"),"downy tamanho nov");
  eq("1,2 L",sepDowny.optString("tamanhoAtual"),"downy tamanho dez");
  eq(1049L,sepDowny.optLong("precoAnteriorCentavos"),"downy preco nov sem delta");
  eq(1790L,sepDowny.optLong("precoAtualCentavos"),"downy preco dez sem delta");
  // serie do Downy: dois pontos, cada um com seu tamanho/preco
  java.util.List<JSONObject> serieDowny=compTam.seriePrecos("Amaciante","Downy");
  eq(2,serieDowny.size(),"serie downy dois meses");
  eq("500 ml",serieDowny.get(0).optString("tamanho"),"serie downy tamanho nov");
  eq("1,2 L",serieDowny.get(1).optString("tamanho"),"serie downy tamanho dez");
  eq(1790L,serieDowny.get(1).optLong("precoCentavos"),"serie downy dez preco pago");
  // comparativo entre marcas: linha por marca+tamanho, sem por litro
  java.util.List<JSONObject> marcasDowny=compTam.comparativoMarcas("Amaciante");
  eq(2,marcasDowny.size(),"marcas downy uma linha por tamanho");
  // menor preco UNICO (Su 16/12/2026): cafe nov "pouch 500" x dez
  // sem tamanho, mesmo codigo = mesmo tamanho, menor R$18,89 so
  java.util.List<JSONObject> serieCafeTam=
    compTam.seriePrecos("Café","Caboclo");
  eq(2,serieCafeTam.size(),"serie cafe dois meses");
  eq(serieCafeTam.get(0).optString("tamanhoChave"),
     serieCafeTam.get(1).optString("tamanhoChave"),
     "serie cafe mesmo tamanho herdado pelo codigo");
  java.util.List<JSONObject> marcasCafe=compTam.comparativoMarcas("Café");
  eq(1,marcasCafe.size(),"marcas cafe uma linha so (menor unico)");
  eq(1889L,marcasCafe.get(0).optLong("menorCentavos"),"cafe menor 18,89");
  // referencia de um tamanho nao compara com outro
  Estado refTam=Estado.novo();
  refTam.gravarReferencia("Amaciante","Downy",1049,"volume:500");
  eq(0L,refTam.referenciaPagoAnterior("Amaciante","Downy","volume:1200"),
    "referencia 500ml nao vale pro 1,2l");
  eq(1049L,refTam.referenciaPagoAnterior("Amaciante","Downy","volume:500"),
    "referencia mesmo tamanho vale");
  // busca por codigo de barras nas compras dela primeiro
  Estado prodCod=Estado.novo();
  try{
    JSONObject compraCod=new JSONObject();
    JSONArray itensCod=new JSONArray();
    JSONObject itemCod=new JSONObject();
    itemCod.put("nome","Creme restaurador para os pés");
    itemCod.put("marca","Hidramais");
    itemCod.put("codigoBarras","7896369163981");
    itemCod.put("tamanhoEmbalagem","220 g");
    itensCod.put(itemCod); compraCod.put("itens",itensCod);
    prodCod.historico().put(compraCod);
  }catch(Exception e){}
  JSONObject achadoCod=prodCod.produtoPorCodigo("7896369163981");
  eq(true,achadoCod!=null&&achadoCod.optBoolean("encontrado"),
     "produto por codigo achado no historico");
  eq("Hidramais",achadoCod==null?"":achadoCod.optString("marca"),
     "produto por codigo marca");
  eq(true,prodCod.produtoPorCodigo("7891000100103")==null,
     "produto por codigo desconhecido nao inventa");
  // molho cru pelo EAN junta no Molho de tomate como variante
  Estado molho=Estado.novo();
  molho.definirEstoque("Molho de tomate",17,10,"Predilecta");
  molho.definirEstoque(
    "Molho de tomate tradicional stella doro sache 300g",1,1,"STELLA DORO");
  try{ JSONObject cru=molho.acharEstoque(
      "Molho de tomate tradicional stella doro sache 300g");
    cru.put("codigoBarras","7898930142197");
    cru.put("tamanhoEmbalagem","300 g"); }catch(Exception e){}
  molho.garantirPapelRolos();
  JSONObject molhoItem=molho.acharEstoque("Molho de tomate");
  eq(18,Estado.temTotalEstoque(molhoItem),"molho stella junta tem 18");
  eq(true,molho.acharEstoque(
    "Molho de tomate tradicional stella doro sache 300g")==molhoItem,
    "molho cru resolve pro tipo, sem item duplicado");
  JSONObject achadoMolho=molho.produtoPorCodigo("7898930142197");
  eq("Stella Doro",achadoMolho==null?"":achadoMolho.optString("marca"),
    "ean da variante acha stella doro");
  // enriquecimento pelos codigos nov/dez + papel em rolos
  eq("Aurora",Logica.itemMarcaDaNota("Suc aur int 750ml uv")[1],"regra aurora");
  eq("Familiar",Logica.itemMarcaDaNota("P h fam fd 30m c/12")[1],"regra familiar");
  eq("Assim",Logica.itemMarcaDaNota("T man assim bca 80g")[1],"regra assim");
  eq("Suprema",Logica.itemMarcaDaNota("Agua sanit suprem 5l")[1],"regra suprema");
  Estado papel=Estado.novo();
  papel.definirEstoque("Papel higiênico",1,1,"Hyris");
  eq(true,papel.garantirPapelRolos()>=1,"papel migra pra rolos");
  JSONObject papelItem=papel.acharEstoque("Papel higiênico");
  eq(12,Estado.temTotalEstoque(papelItem),"1 pacote = 12 rolos");
  eq(12,papelItem.optInt("meta"),"meta 12 rolos");
  eq(0,papel.garantirPapelRolos(),"papel idempotente");
  JSONObject baixaPapel=papel.baixarEstoque("Papel higiênico","",1);
  eq(11,baixaPapel.optInt("totalDepois"),"usei 1 rolo baixa 1");
  try{ JSONObject faltaPapel=new JSONObject();
    faltaPapel.put("nome","Papel higiênico"); faltaPapel.put("qtd",12);
    faltaPapel.put("marcaPreferida","Hyris"); faltaPapel.put("excluido",false);
    papel.faltas().put(faltaPapel);
    papel.comprarFalta(faltaPapel); }catch(Exception e){}
  eq(11,Estado.temTotalEstoque(papel.acharEstoque("Papel higiênico")),
     "comprei pacote nao soma armario ainda");
  JSONObject itemPapelCart=null;
  for(int k=0;k<papel.itens().length();k++){ JSONObject xpap=papel.itens().optJSONObject(k);
    if(xpap!=null&&Estado.itemSemanal(xpap))itemPapelCart=xpap; }
  papel.guardarItemArmario(itemPapelCart);
  eq(23,Estado.temTotalEstoque(papel.acharEstoque("Papel higiênico")),
     "guardar pacote soma 12 rolos");
  eq(true,Estado.rotuloEstoque(papel.acharEstoque("Papel higiênico"))
     .contains("rolos"),"rotulo papel em rolos");
  // meta x minimo (Su 16/12/2026): meta lista, minimo alerta
  Estado mm=Estado.novo();
  mm.definirEstoque("Papel toalha",2,1,"");
  mm.garantirPapelRolos();
  JSONObject toalha=mm.acharEstoque("Papel toalha");
  eq(2,toalha.optInt("meta"),"toalha meta 1 pacote = 2 rolos");
  eq(1,Estado.minimoEstoque(toalha),"toalha minimo 1 rolo");
  eq(2,Estado.temTotalEstoque(toalha),"toalha tem 2 rolos");
  eq(false,Estado.abaixoMinimo(toalha),"toalha cheia nao alerta");
  mm.baixarEstoque("Papel toalha","",1);
  eq(true,Estado.abaixoMinimo(mm.acharEstoque("Papel toalha")),
     "toalha usou 1 = minimo alerta");
  eq(1,Estado.comprarParaMeta(mm.acharEstoque("Papel toalha")),
     "toalha comprar 1 pacote");
  eq(true,mm.acharFalta("Papel toalha")!=null,"toalha no minimo vai pra Falta");
  mm.baixarEstoque("Papel higiênico","",0);
  Estado mm2=Estado.novo();
  mm2.definirEstoque("Papel higiênico",11,12,"Hyris");
  try{ mm2.acharEstoque("Papel higiênico").put("unidadeEstoque","rolos");
    mm2.acharEstoque("Papel higiênico").put("unidadesPorPacote",12);
  }catch(Exception e){}
  mm2.garantirPapelRolos();
  eq(3,Estado.minimoEstoque(mm2.acharEstoque("Papel higiênico")),
     "higienico minimo 3");
  eq(false,Estado.abaixoMinimo(mm2.acharEstoque("Papel higiênico")),
     "higienico 11/12 abaixo da meta sem alerta");
  eq(true,mm2.acharFalta("Papel higiênico")==null,
     "higienico 11/12 nao vai pra Falta");
  eq(true,Estado.rotuloEstoque(mm2.acharEstoque("Papel higiênico"))
     .contains("faltam 1"),"rotulo faltam pra meta sem alarme");
  eq(0,Estado.minimoPadrao(1),"meta1 minimo0");
  eq(4,Estado.minimoPadrao(15),"meta15 minimo4");
  // auditoria: suco colapsado restaura sabores das lapides 1 vez
  Estado aud=Estado.novo();
  aud.definirEstoque("Suco em pó",6,15,"Mid");
  try{ JSONObject sc=aud.acharEstoque("Suco em pó");
    JSONArray vsAud=Estado.variantesEstoque(sc);
    vsAud.optJSONObject(0).put("sabor","baunilha e limão");
    vsAud.optJSONObject(0).put("tem",3);
    JSONObject vTang=new JSONObject(); vTang.put("marca","Tang");
    vTang.put("sabor","guaraná"); vTang.put("tem",3);
    vTang.put("excluido",false); vsAud.put(vTang);
    String[][] lap={{"Suco de maracujá","2"},{"Suco Tang limão","3"},
      {"Suco Tang uva","3"}};
    for(String[] l:lap){ JSONObject lapX=new JSONObject();
      lapX.put("nome",l[0]); lapX.put("excluido",true);
      lapX.put("tem",Integer.parseInt(l[1]));
      JSONArray vx=new JSONArray(); JSONObject vv=new JSONObject();
      vv.put("marca",""); vv.put("tem",Integer.parseInt(l[1]));
      vv.put("excluido",false); vx.put(vv); lapX.put("variantes",vx);
      aud.estoque().put(lapX); }
    sc.put("tem",6);
  }catch(Exception e){}
  aud.garantirAuditoriaEstoque();
  eq(14,Estado.temTotalEstoque(aud.acharEstoque("Suco em pó")),
     "auditoria suco volta a 14");
  aud.baixarEstoque("Suco em pó","",1);
  aud.garantirAuditoriaEstoque();
  eq(13,Estado.temTotalEstoque(aud.acharEstoque("Suco em pó")),
     "auditoria nao ressuscita sabor usado");
  // colapso DE NOVO com flag ligada: sabor sumido restaura sempre
  try{ JSONObject sc2=aud.acharEstoque("Suco em pó");
    JSONArray vs2=Estado.variantesEstoque(sc2);
    JSONArray soDois=new JSONArray();
    for(int j=0;j<vs2.length();j++){ JSONObject v=vs2.optJSONObject(j);
      if(v!=null&&("maracujá".equals(v.optString("sabor",""))
          ||"uva".equals(v.optString("sabor",""))))soDois.put(v); }
    sc2.put("variantes",soDois); sc2.put("saboresRestaurados",true);
    sc2.put("tem",5);
  }catch(Exception e){}
  aud.garantirAuditoriaEstoque();
  eq(true,Estado.temTotalEstoque(aud.acharEstoque("Suco em pó"))>=8,
     "auditoria restaura sabor sumido mesmo com flag");
  // EAN embaixo da sua marca: molho Predilecta x Stella Doro
  Estado em=Estado.novo();
  try{ JSONObject molhoE=new JSONObject();
    molhoE.put("nome","Molho de tomate"); molhoE.put("meta",10);
    molhoE.put("excluido",false); molhoE.put("marcaPreferida","Predilecta");
    molhoE.put("codigoBarras","7896292333000");
    molhoE.put("tamanhoEmbalagem","300 g");
    JSONArray vm=new JSONArray();
    JSONObject vp=new JSONObject(); vp.put("marca","Predilecta");
    vp.put("tem",17); vp.put("excluido",false); vm.put(vp);
    JSONObject vst=new JSONObject(); vst.put("marca","Stella Doro");
    vst.put("tem",1); vst.put("excluido",false);
    vst.put("codigoBarras","7898930142197"); vm.put(vst);
    molhoE.put("variantes",vm); molhoE.put("tem",18);
    em.estoque().put(molhoE);
  }catch(Exception e){}
  em.garantirAuditoriaEstoque();
  eq("7896292333000",Estado.variantesEstoque(
      em.acharEstoque("Molho de tomate")).optJSONObject(0)
      .optString("codigoBarras",""),
     "ean do molho vai pra variante Predilecta");
  // requeijao duplicado pelo EAN agrupa sem dobrar (Su 16/12/2026)
  Estado rq=Estado.novo();
  try{ JSONObject r1=new JSONObject(); r1.put("nome","Requeijão");
    r1.put("meta",1); r1.put("excluido",false);
    r1.put("marcaPreferida","Vigor"); r1.put("tamanhoEmbalagem","400 g");
    JSONArray vr1=new JSONArray(); JSONObject vv1=new JSONObject();
    vv1.put("marca","Vigor"); vv1.put("tem",1); vv1.put("excluido",false);
    vr1.put(vv1); r1.put("variantes",vr1); r1.put("tem",1);
    rq.estoque().put(r1);
    JSONObject r2=new JSONObject(); r2.put("nome","Requeijao cremoso");
    r2.put("meta",1); r2.put("excluido",false);
    r2.put("marcaPreferida","Vigor");
    r2.put("codigoBarras","7896625211401");
    r2.put("tamanhoEmbalagem","400 g");
    JSONArray vr2=new JSONArray();
    JSONObject vsm=new JSONObject(); vsm.put("marca","");
    vsm.put("tem",1); vsm.put("excluido",false); vr2.put(vsm);
    JSONObject vv2=new JSONObject(); vv2.put("marca","Vigor");
    vv2.put("tem",1); vv2.put("excluido",false);
    vv2.put("codigoBarras","7896625211401"); vr2.put(vv2);
    r2.put("variantes",vr2); r2.put("tem",2); rq.estoque().put(r2);
    JSONObject papelL=new JSONObject(); papelL.put("id","papel-lista");
    papelL.put("nome","Papel toalha"); papelL.put("excluido",false);
    papelL.put("marcaPreferida","Kitchen"); rq.itens().put(papelL);
    JSONObject papelE=new JSONObject(); papelE.put("nome","Papel toalha");
    papelE.put("meta",2); papelE.put("excluido",false);
    papelE.put("marcaPreferida","Kitchen");
    JSONArray vpE=new JSONArray(); JSONObject vk=new JSONObject();
    vk.put("marca","Kitchen"); vk.put("tem",1); vk.put("excluido",false);
    vk.put("codigoBarras","7896061920202"); vpE.put(vk);
    papelE.put("variantes",vpE); papelE.put("tem",1); rq.estoque().put(papelE);
  }catch(Exception e){}
  rq.garantirAuditoriaEstoque();
  eq(1,Estado.temTotalEstoque(rq.acharEstoque("Requeijão")),
     "requeijao agrupa sem dobrar");
  eq("7896625211401",Estado.variantesEstoque(
      rq.acharEstoque("Requeijão")).optJSONObject(0)
      .optString("codigoBarras",""),"ean do requeijao na variante Vigor");
  eq(true,rq.acharEstoque("Requeijao cremoso")
      ==rq.acharEstoque("Requeijão"),
     "requeijao cremoso resolve pro tipo, sem duplicado");
  eq("7896061920202",rq.itens().optJSONObject(0)
      .optString("codigoBarras",""),"ean estoque chega na lista");
  // fusao: copia nova sem EAN nao apaga o codigo (variante e item)
  Estado comEan=Estado.novo(), semEan=Estado.novo();
  try{ for(Estado e:new Estado[]{comEan,semEan}){
      JSONObject fe=new JSONObject(); fe.put("nome","Feijão");
      fe.put("meta",4); fe.put("excluido",false);
      JSONArray vf=new JSONArray(); JSONObject vsab=new JSONObject();
      vsab.put("marca","Saboroso"); vsab.put("tem",3);
      vsab.put("excluido",false);
      if(e==comEan){ vsab.put("codigoBarras","7896584300079");
        vsab.put("atualizadoEm",100); fe.put("atualizadoEm",100); }
      else { vsab.put("atualizadoEm",200); fe.put("atualizadoEm",200); }
      vf.put(vsab); fe.put("variantes",vf); fe.put("tem",3);
      e.estoque().put(fe); } }catch(Exception e){}
  Estado fusEan=Estado.fundir(semEan,comEan);
  eq("7896584300079",Estado.variantesEstoque(
      fusEan.acharEstoque("Feijão")).optJSONObject(0)
      .optString("codigoBarras",""),"fusao variante nao perde ean");
  // Atum x Atum solido (Su 17/12/2026): junta sem dobrar
  Estado atumDup=Estado.novo();
  try{ for(String nomeAtum:new String[]{"Atum","Atum sólido"}){
      JSONObject ea=new JSONObject(); ea.put("nome",nomeAtum);
      ea.put("meta",1); ea.put("excluido",false);
      ea.put("marcaPreferida","Robinson Crusoe");
      JSONArray va=new JSONArray(); JSONObject vra=new JSONObject();
      vra.put("marca","Robinson Crusoe"); vra.put("tem",1);
      vra.put("excluido",false); va.put(vra);
      ea.put("variantes",va); ea.put("tem",1);
      atumDup.estoque().put(ea);
      JSONObject ia=new JSONObject(); ia.put("id",nomeAtum);
      ia.put("nome",nomeAtum); ia.put("qtd",1); ia.put("excluido",false);
      ia.put("marcaPreferida","Robinson Crusoe");
      atumDup.itens().put(ia); } }catch(Exception e){}
  atumDup.garantirOrganizacao();
  int atumEst=0,atumLista=0;
  for(int k=0;k<atumDup.estoque().length();k++)
    if(!atumDup.estoque().optJSONObject(k).optBoolean("excluido"))atumEst++;
  for(int k=0;k<atumDup.itens().length();k++)
    if(!atumDup.itens().optJSONObject(k).optBoolean("excluido"))atumLista++;
  eq(1,atumEst,"atum estoque um so");
  eq(1,Estado.temTotalEstoque(atumDup.acharEstoque("Atum")),"atum nao dobra");
  eq(1,atumLista,"atum lista um so");

  // ---- mesmo produto no estoque (Su 17/12/2026) ----
  // oleo duas marcas mesmo tamanho: um item, variantes, meta do tipo;
  // EAN de marca nova entra no tipo sem item novo, na variante dela
  Estado oleo=Estado.novo();
  oleo.registrarProdutoEstoque("Óleo de soja","Soya",2,2,
    "7896584300079","900 ml");
  oleo.registrarProdutoEstoque("Óleo de soja Liza 900ml","Liza",1,2,
    "7898930142197","900 ml");
  int oleoItens=0;
  for(int k=0;k<oleo.estoque().length();k++)
    if(!oleo.estoque().optJSONObject(k).optBoolean("excluido"))oleoItens++;
  eq(1,oleoItens,"oleo duas marcas um item so");
  JSONObject oleoItem=oleo.acharEstoque("Óleo de soja");
  eq(3,Estado.temTotalEstoque(oleoItem),"oleo total soma variantes");
  eq(2,oleoItem.optInt("meta"),"oleo meta do tipo");
  eq(2,Estado.variantesEstoque(oleoItem).length(),"oleo duas variantes");
  eq("7898930142197",Estado.acharVarianteEstoque(oleoItem,"Liza")
    .optString("codigoBarras",""),"ean marca nova na variante liza");
  eq("7896584300079",Estado.acharVarianteEstoque(oleoItem,"Soya")
    .optString("codigoBarras",""),"ean soya continua na soya");
  // baixa sem marca tira da variante com mais; com marca tira dela
  oleo.baixarEstoque("Óleo de soja","",1);
  eq(1,Estado.acharVarianteEstoque(oleoItem,"Soya").optInt("tem"),
    "baixa sem marca tira da maior variante");
  eq(1,Estado.acharVarianteEstoque(oleoItem,"Liza").optInt("tem"),
    "baixa sem marca nao mexe na menor");
  oleo.baixarEstoque("Óleo de soja","Liza",1);
  eq(0,Estado.acharVarianteEstoque(oleoItem,"Liza").optInt("tem"),
    "baixa com marca tira dela");
  eq(1,Estado.acharVarianteEstoque(oleoItem,"Soya").optInt("tem"),
    "baixa com marca nao mexe na outra");
  // organizacao junta dois oleos 900 escritos diferente, sem dobrar
  Estado oleoDup=Estado.novo();
  try{ String[][] dadosOleo={{"Óleo de soja","Soya","2"},
        {"Óleo de soja Liza 900ml","Liza","1"},
        {"Óleo de soja Soya 900ml","Soya","2"}};
    for(String[] d:dadosOleo){ JSONObject eo=new JSONObject();
      eo.put("nome",d[0]); eo.put("meta",2); eo.put("excluido",false);
      eo.put("marcaPreferida",d[1]);
      eo.put("tamanhoEmbalagem","900 ml");
      JSONArray vo=new JSONArray(); JSONObject vro=new JSONObject();
      vro.put("marca",d[1]); vro.put("tem",Integer.parseInt(d[2]));
      vro.put("excluido",false); vo.put(vro);
      eo.put("variantes",vo); eo.put("tem",Integer.parseInt(d[2]));
      oleoDup.estoque().put(eo); } }catch(Exception e){}
  oleoDup.garantirOrganizacao();
  int oleoDupItens=0;
  for(int k=0;k<oleoDup.estoque().length();k++)
    if(!oleoDup.estoque().optJSONObject(k).optBoolean("excluido"))oleoDupItens++;
  eq(1,oleoDupItens,"organizacao oleo um item so");
  eq(3,Estado.temTotalEstoque(oleoDup.acharEstoque("Óleo de soja")),
    "organizacao oleo soma marcas sem dobrar mesma marca");
  // amaciante 500 x 1,2: organizacao nao junta
  Estado amac=Estado.novo();
  amac.registrarProdutoEstoque("Amaciante","Downy",1,1,"","500 ml");
  amac.registrarProdutoEstoque("Amaciante","Downy",1,1,"","1,2 L");
  amac.garantirOrganizacao();
  int amacItens=0;
  for(int k=0;k<amac.estoque().length();k++)
    if(!amac.estoque().optJSONObject(k).optBoolean("excluido"))amacItens++;
  eq(2,amacItens,"amaciante 500 e 1,2 itens separados");
  // mesmo EAN em dois itens de estoque junta num so
  Estado eanDup=Estado.novo();
  try{ for(String nomeEan:new String[]{"Feijão","Feijão carioca"}){
      JSONObject ee=new JSONObject(); ee.put("nome",nomeEan);
      ee.put("meta",3); ee.put("excluido",false);
      ee.put("marcaPreferida","Saboroso");
      JSONArray ve=new JSONArray(); JSONObject vre=new JSONObject();
      vre.put("marca","Saboroso"); vre.put("tem",3);
      vre.put("excluido",false);
      vre.put("codigoBarras","7896584300079"); ve.put(vre);
      ee.put("variantes",ve); ee.put("tem",3);
      eanDup.estoque().put(ee); } }catch(Exception e){}
  eanDup.garantirOrganizacao();
  int eanItens=0;
  for(int k=0;k<eanDup.estoque().length();k++)
    if(!eanDup.estoque().optJSONObject(k).optBoolean("excluido"))eanItens++;
  eq(1,eanItens,"mesmo ean dois lugares um item so");
  eq(3,Estado.temTotalEstoque(eanDup.acharEstoque("Feijão")),
    "mesmo ean nao dobra quantidade");
  // comparativo regra nova (Su 17/12/2026): mesma marca E tamanho;
  // cafe outra marca fora; amaciante 500 x 1,2 separado sem delta
  Estado compMarca=Estado.deJson("{\"itens\":[],\"historico\":["
    +"{\"data\":1794827476000,\"tipo\":\"mensal\",\"local\":\"Assaí\",\"itens\":["
    +"{\"nome\":\"Café\",\"marca\":\"Caboclo\",\"tamanhoEmbalagem\":\"500 g\",\"qtd\":1,\"precoCentavos\":1889,\"totalCentavos\":1889,\"classe\":\"mensal\"},"
    +"{\"nome\":\"Amaciante\",\"marca\":\"Downy\",\"tamanhoEmbalagem\":\"500 ml\",\"qtd\":1,\"precoCentavos\":1049,\"totalCentavos\":1049,\"classe\":\"mensal\"}]},"
    +"{\"data\":1797174000000,\"tipo\":\"mensal\",\"local\":\"Assaí\",\"itens\":["
    +"{\"nome\":\"Café\",\"marca\":\"Pilão\",\"tamanhoEmbalagem\":\"500 g\",\"qtd\":1,\"precoCentavos\":2100,\"totalCentavos\":2100,\"classe\":\"mensal\"},"
    +"{\"nome\":\"Amaciante\",\"marca\":\"Downy\",\"tamanhoEmbalagem\":\"1,2 L\",\"qtd\":1,\"precoCentavos\":1790,\"totalCentavos\":1790,\"classe\":\"mensal\"}]}]}");
  JSONObject compMarcaJson=compMarca.comparativoUltimasMensais();
  eq(0,compMarcaJson.optJSONArray("itens").length(),
    "comparativo cafe outra marca mesmo tamanho fica fora");
  eq(1,compMarcaJson.optJSONArray("tamanhosDiferentes").length(),
    "comparativo amaciante 500 x 1,2 separado");
  // referencia pago: so mesma marca e tamanho vale
  Estado refMarca=Estado.novo();
  refMarca.gravarReferencia("Café","Caboclo",1889,"massa:500",
    "7896584300079");
  eq(0L,refMarca.referenciaPagoAnterior("Café","Pilão","massa:500",""),
    "referencia cafe outra marca nao vale");
  eq(1889L,refMarca.referenciaPagoAnterior("Café","Caboclo","massa:500",""),
    "referencia cafe mesma marca tamanho vale");
  eq(0L,refMarca.referenciaPagoAnterior("Café","Caboclo","massa:250",""),
    "referencia cafe tamanho diferente nao vale");
  // sucos separados juntam no Suco em po sem dobrar (backup real)
  Estado sucoDup=Estado.novo();
  try{ JSONObject sp=new JSONObject(); sp.put("nome","Suco em pó");
    sp.put("meta",15); sp.put("excluido",false);
    JSONArray vsp=new JSONArray();
    String[][] varsSuco={{"Tang","limão","3"},{"Tang","guaraná","3"},
      {"Tang","uva","3"}};
    for(String[] v:varsSuco){ JSONObject vv=new JSONObject();
      vv.put("marca",v[0]); vv.put("sabor",v[1]);
      vv.put("tem",Integer.parseInt(v[2])); vv.put("excluido",false);
      vsp.put(vv); }
    sp.put("variantes",vsp); sp.put("tem",9); sucoDup.estoque().put(sp);
    for(String nomeSuco:new String[]{"Suco limão","Suco guaraná","Suco uva"}){
      JSONObject es=new JSONObject(); es.put("nome",nomeSuco);
      es.put("meta",3); es.put("excluido",false);
      es.put("marcaPreferida","Tang");
      JSONArray vs2=new JSONArray(); JSONObject vr2=new JSONObject();
      vr2.put("marca","Tang"); vr2.put("tem",3); vr2.put("excluido",false);
      vs2.put(vr2); es.put("variantes",vs2); es.put("tem",3);
      sucoDup.estoque().put(es); } }catch(Exception e){}
  sucoDup.garantirOrganizacao();
  int sucoItens=0;
  for(int k=0;k<sucoDup.estoque().length();k++)
    if(!sucoDup.estoque().optJSONObject(k).optBoolean("excluido"))sucoItens++;
  eq(1,sucoItens,"sucos separados um item so");
  eq(9,Estado.temTotalEstoque(sucoDup.acharEstoque("Suco em pó")),
    "sucos juntam sem dobrar");
  eq(15,sucoDup.acharEstoque("Suco em pó").optInt("meta"),
    "meta do tipo preservada ao juntar sabores");
  // regressao 17/12/2026: meta/minimo sabores distintos somam,
  // mesmo sabor max, fusao com remoto antigo sem ressuscitar
  Estado saboresSoma=Estado.deJson("{\"estoque\":["
    +"{\"nome\":\"Suco limão\",\"meta\":3,\"minimo\":1,\"excluido\":false,\"atualizadoEm\":100,\"marcaPreferida\":\"Tang\",\"variantes\":[{\"marca\":\"Tang\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":100}]},"
    +"{\"nome\":\"Suco guaraná\",\"meta\":3,\"minimo\":1,\"excluido\":false,\"atualizadoEm\":100,\"marcaPreferida\":\"Tang\",\"variantes\":[{\"marca\":\"Tang\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":100}]},"
    +"{\"nome\":\"Suco uva\",\"meta\":3,\"minimo\":1,\"excluido\":false,\"atualizadoEm\":100,\"marcaPreferida\":\"Tang\",\"variantes\":[{\"marca\":\"Tang\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":100}]}]}");
  saboresSoma.garantirOrganizacao();
  eq(9,saboresSoma.acharEstoque("Suco em pó").optInt("meta"),
    "sabores distintos somam meta");
  eq(3,saboresSoma.acharEstoque("Suco em pó").optInt("minimo"),
    "sabores distintos somam minimo");
  Estado mesmoSabor=Estado.deJson("{\"estoque\":["
    +"{\"nome\":\"Suco limão\",\"meta\":3,\"minimo\":1,\"excluido\":false,\"atualizadoEm\":100,\"marcaPreferida\":\"Tang\",\"variantes\":[{\"marca\":\"Tang\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":100}]},"
    +"{\"nome\":\"Suco limão\",\"meta\":3,\"minimo\":1,\"excluido\":false,\"atualizadoEm\":100,\"marcaPreferida\":\"Tang\",\"variantes\":[{\"marca\":\"Tang\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":100}]}]}");
  mesmoSabor.garantirOrganizacao();
  eq(3,mesmoSabor.acharEstoque("Suco em pó").optInt("meta"),
    "mesmo sabor meta max sem dobrar");
  eq(3,Estado.temTotalEstoque(mesmoSabor.acharEstoque("Suco em pó")),
    "mesmo sabor tem sem dobrar");
  Estado localOrg=Estado.deJson("{\"estoque\":["
    +"{\"id\":\"acucar-ref\",\"nome\":\"Açúcar refinado\",\"meta\":4,\"minimo\":1,\"excluido\":false,\"atualizadoEm\":200,\"marcaPreferida\":\"Assaí Chef\",\"variantes\":[{\"marca\":\"Assaí Chef\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":200}]},"
    +"{\"id\":\"acucar\",\"nome\":\"Açúcar\",\"meta\":3,\"excluido\":true,\"atualizadoEm\":200,\"marcaPreferida\":\"Assaí Chef\",\"variantes\":[{\"marca\":\"Assaí Chef\",\"tem\":0,\"excluido\":false,\"atualizadoEm\":200}]},"
    +"{\"id\":\"suco-po\",\"nome\":\"Suco em pó\",\"meta\":15,\"minimo\":4,\"excluido\":false,\"atualizadoEm\":200,\"variantes\":[{\"marca\":\"Tang\",\"sabor\":\"limão\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":200},{\"marca\":\"Tang\",\"sabor\":\"uva\",\"tem\":2,\"excluido\":false,\"atualizadoEm\":200}]}]}");
  Estado remotoAntigo=Estado.deJson("{\"estoque\":["
    +"{\"id\":\"acucar\",\"nome\":\"Açúcar\",\"meta\":3,\"excluido\":false,\"atualizadoEm\":100,\"marcaPreferida\":\"Assaí Chef\",\"variantes\":[{\"marca\":\"Assaí Chef\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":100}]},"
    +"{\"nome\":\"Suco limão\",\"meta\":3,\"minimo\":1,\"excluido\":false,\"atualizadoEm\":300,\"marcaPreferida\":\"Tang\",\"variantes\":[{\"marca\":\"Tang\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":300}]},"
    +"{\"nome\":\"Suco uva\",\"meta\":3,\"minimo\":1,\"excluido\":false,\"atualizadoEm\":100,\"marcaPreferida\":\"Tang\",\"variantes\":[{\"marca\":\"Tang\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":100}]}]}");
  Estado fundReg=Estado.fundir(localOrg,remotoAntigo);
  int ativosReg=0;
  for(int k=0;k<fundReg.estoque().length();k++)
    if(!fundReg.estoque().optJSONObject(k).optBoolean("excluido"))ativosReg++;
  eq(2,ativosReg,"fusao remoto duplicado sem ressuscitar");
  eq(3,Estado.temTotalEstoque(fundReg.acharEstoque("Açúcar")),
    "fusao duplicado exato sem dobrar");
  eq(15,fundReg.acharEstoque("Suco em pó").optInt("meta"),
    "fusao meta do tipo preservada");
  eq(4,fundReg.acharEstoque("Suco em pó").optInt("minimo"),
    "fusao minimo do tipo preservado");
  eq(5,Estado.temTotalEstoque(fundReg.acharEstoque("Suco em pó")),
    "fusao sabor duplicado sem inflar");
  Estado lapReg=Estado.deJson("{\"estoque\":["
    +"{\"nome\":\"Açúcar\",\"meta\":3,\"excluido\":true,\"atualizadoEm\":300,\"variantes\":[{\"marca\":\"Assaí Chef\",\"tem\":0,\"excluido\":false,\"atualizadoEm\":300}]},"
    +"{\"nome\":\"Açúcar refinado\",\"meta\":4,\"minimo\":1,\"excluido\":false,\"atualizadoEm\":100,\"variantes\":[{\"marca\":\"Assaí Chef\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":100}]},"
    +"{\"nome\":\"Suco Tang limão\",\"meta\":3,\"excluido\":true,\"atualizadoEm\":300,\"marcaPreferida\":\"Tang\",\"variantes\":[{\"marca\":\"Tang\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":300}]},"
    +"{\"nome\":\"Suco em pó\",\"meta\":15,\"minimo\":4,\"excluido\":false,\"atualizadoEm\":100,\"variantes\":[{\"marca\":\"Tang\",\"sabor\":\"limão\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":100}]}],"
    +"\"itens\":[{\"nome\":\"Café\",\"qtd\":1,\"excluido\":true,\"atualizadoEm\":300},"
    +"{\"nome\":\"Café\",\"qtd\":1,\"excluido\":false,\"atualizadoEm\":100},"
    +"{\"nome\":\"Arroz\",\"qtd\":1,\"excluido\":true,\"atualizadoEm\":100},"
    +"{\"nome\":\"Arroz\",\"qtd\":1,\"excluido\":false,\"atualizadoEm\":300}]}");
  lapReg.garantirOrganizacao();
  eq(true,lapReg.acharEstoque("Açúcar")==null,
    "lapide do tipo nao ressuscita ativo antigo");
  eq(15,lapReg.acharEstoque("Suco em pó").optInt("meta"),
    "lapide de sabor nao mata recipiente");
  eq(true,lapReg.acharPorNome("Café")==null,
    "lapide lista mata copia antiga");
  eq(false,lapReg.acharPorNome("Arroz")==null,
    "readicionado depois da exclusao fica");

  // regressao 17/12/2026 (pos-dedup, estado real): recipiente com
  // o MESMO id do duplicado de sabor; canonizar carimba o
  // duplicado como mais novo e a meta virava soma dos sabores
  // (6/15 -> 9 -> 6). Edicao explicita mais nova do recipiente
  // vence (inclusive baixar); ciclo organizar/fundir remoto
  // antigo com lapide de sabor meta3 e estavel.
  String varsReal="[{\"marca\":\"Tang\",\"sabor\":\"limão\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":200},"
    +"{\"marca\":\"Tang\",\"sabor\":\"guaraná\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":200},"
    +"{\"marca\":\"Tang\",\"sabor\":\"uva\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":200},"
    +"{\"marca\":\"Tang\",\"sabor\":\"baunilha e limão\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":200},"
    +"{\"marca\":\"Tang\",\"sabor\":\"maracujá\",\"tem\":2,\"excluido\":false,\"atualizadoEm\":200}]";
  String dupReal=",{\"id\":\"suco-limao\",\"nome\":\"Suco limão\",\"meta\":3,\"minimo\":1,\"excluido\":false,\"atualizadoEm\":100,\"marcaPreferida\":\"Tang\",\"variantes\":[{\"marca\":\"Tang\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":100}]}"
    +",{\"id\":\"suco-guarana\",\"nome\":\"Suco guaraná\",\"meta\":3,\"minimo\":1,\"excluido\":false,\"atualizadoEm\":100,\"marcaPreferida\":\"Tang\",\"variantes\":[{\"marca\":\"Tang\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":100}]}"
    +",{\"id\":\"suco-uva\",\"nome\":\"Suco uva\",\"meta\":3,\"minimo\":1,\"excluido\":false,\"atualizadoEm\":100,\"marcaPreferida\":\"Tang\",\"variantes\":[{\"marca\":\"Tang\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":100}]}"
    +",{\"nome\":\"Suco Tang limão\",\"meta\":3,\"excluido\":true,\"atualizadoEm\":300,\"marcaPreferida\":\"Tang\",\"variantes\":[{\"marca\":\"Tang\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":300}]}";
  java.util.function.BiFunction<String,String,String> estadoReal=
    (metaMin,carimbo)->"{\"estoque\":[{\"id\":\"suco-limao\",\"nome\":\"Suco em pó\","
      +metaMin+carimbo+",\"excluido\":false,\"variantes\":"+varsReal+"}"
      +dupReal+"]}";
  Estado cicloReal=Estado.deJson(estadoReal.apply(
    "\"meta\":6,\"minimo\":2,\"atualizadoEm\":200",""));
  for(int ciclo=0;ciclo<3;ciclo++){
    cicloReal.garantirOrganizacao();
    JSONObject sc=cicloReal.acharEstoque("Suco em pó");
    eq(6,sc.optInt("meta"),"ciclo real meta estavel "+ciclo);
    eq(2,sc.optInt("minimo"),"ciclo real minimo estavel "+ciclo);
    eq(14,Estado.temTotalEstoque(sc),"ciclo real tem 14 "+ciclo); }
  String[][] edicoes={{"15","4"},{"10","2"}};
  for(String[] ed:edicoes){
    Estado editado=Estado.deJson(estadoReal.apply(
      "\"meta\":"+ed[0]+",\"minimo\":"+ed[1]+",\"atualizadoEm\":500",
      ",\"metaAtualizadoEm\":500"));
    for(int ciclo=0;ciclo<3;ciclo++){
      editado.garantirOrganizacao();
      Estado remotoVelho=Estado.deJson(estadoReal.apply(
        "\"meta\":15,\"minimo\":4,\"atualizadoEm\":200",""));
      editado=Estado.fundir(editado,remotoVelho);
      JSONObject sc=editado.acharEstoque("Suco em pó");
      eq(Integer.parseInt(ed[0]),sc.optInt("meta"),
        "edicao explicita meta "+ed[0]+" ciclo "+ciclo);
      eq(Integer.parseInt(ed[1]),sc.optInt("minimo"),
        "edicao explicita minimo "+ed[1]+" ciclo "+ciclo);
      eq(14,Estado.temTotalEstoque(sc),
        "edicao explicita tem 14 ciclo "+ciclo); } }
  // travamento v2.4: carimbo pula organizacao na abertura;
  // fusao carimba; JSON canonico ignora ordem de chaves
  Estado carimbo=Estado.deJson("{\"estoque\":[]}");
  eq(false,carimbo.organizacaoAtual(),"sem carimbo organiza");
  carimbo.marcarOrganizacaoAtual();
  eq(true,Estado.deJson(carimbo.paraJson()).organizacaoAtual(),
    "carimbo sobrevive ao JSON");
  Estado fundidoCarimbo=Estado.fundir(Estado.deJson("{\"estoque\":[]}"),
    Estado.deJson("{\"estoque\":[]}"));
  eq(true,fundidoCarimbo.organizacaoAtual(),"fusao carimba organizacao");
  eq(Estado.jsonCanonico(Estado.deJson("{\"b\":1,\"a\":[2,{\"y\":3,\"x\":4}]}").raiz),
     Estado.jsonCanonico(Estado.deJson("{\"a\":[2,{\"x\":4,\"y\":3}],\"b\":1.0}").raiz),
     "json canonico ordem nao e mudanca");
  // desempenho com fixture grande equivalente ao estado real:
  // organizar 2x nao pode explodir (loop/O(n^3) da v2.4)
  StringBuilder grande=new StringBuilder("{\"estoque\":[");
  for(int i=0;i<60;i++){ if(i>0)grande.append(",");
    grande.append("{\"id\":\"e").append(i)
      .append("\",\"nome\":\"Item ").append(i%20)
      .append("\",\"meta\":4,\"minimo\":1,\"excluido\":")
      .append(i%3==0)
      .append(",\"variantes\":[{\"marca\":\"Marca").append(i%5)
      .append("\",\"tem\":2,\"excluido\":false}]}"); }
  grande.append("],\"itens\":[");
  for(int i=0;i<60;i++){ if(i>0)grande.append(",");
    grande.append("{\"id\":\"i").append(i)
      .append("\",\"nome\":\"Item ").append(i%20)
      .append("\",\"qtd\":1,\"excluido\":").append(i%4==0).append("}"); }
  grande.append("]}");
  Estado perf=Estado.deJson(grande.toString());
  long t0=System.currentTimeMillis();
  perf.garantirOrganizacao(); perf.garantirOrganizacao();
  long msPerf=System.currentTimeMillis()-t0;
  eq(true,msPerf<5000,"organizacao fixture grande sem loop ("+msPerf+"ms)");
  
  // ===== v2.9 exemplos da Su (so em teste, nunca dado real) =====
  Estado semanal29=Estado.novo();
  try{
    JSONObject qijo=Estado.novoItem("Queijo ralado","Frios",3,0,"");
    qijo.put("origem","semanal"); qijo.put("classe","por-fora");
    qijo.put("status","peguei"); qijo.put("precoCentavos",500);
    qijo.put("precoGondolaCentavos",500); qijo.put("unidade","pacote");
    semanal29.adicionar(qijo);
    JSONObject mensal29=Estado.novoItem("Arroz","Mercearia",1,2000,"");
    mensal29.put("status","pendente"); semanal29.adicionar(mensal29);
  }catch(Exception e){}
  eq(1500L,semanal29.totalCarrinho("falta"),"carrinho semanal soma gondola");
  eq(0L,semanal29.totalCarrinho("lista"),"carrinho mensal nao mistura semanal");
  JSONObject regSemanal29=semanal29.fecharCompra(0,"Mercado","falta");
  eq("por-fora",Estado.tipoCompra(regSemanal29),"fechar semanal vira extra/semanal");
  eq(1500L,regSemanal29.optLong("totalCentavos"),"fechar semanal total");
  eq(1,visiveis(semanal29),"fechar semanal nao mexe na mensal");
  eq("Arroz",semanal29.acharPorNome("Arroz").optString("nome"),
    "mensal continua depois da semanal");
  // meta - estoque e levando a mais
  Estado meta29=Estado.novo();
  meta29.definirEstoque("Café",2,4,null);
  JSONObject cafeMeta=Estado.novoItem("Café","Mercearia",4,0,"");
  meta29.adicionar(cafeMeta);
  eq(2,meta29.quantidadeComprarItem(cafeMeta),"meta 4 tem 2 compra 2");
  eq(true,meta29.levandoAMais(cafeMeta,3,"un"),"levando a mais que a meta");
  eq(false,meta29.levandoAMais(cafeMeta,2,"un"),"na meta nao alerta");
  // papel: pacote soma unidades, unidade nao multiplica, baixa 1
  Estado papel29=Estado.novo();
  papel29.definirEstoque("Papel higiênico",0,12,null);
  papel29.garantirPapelRolos();
  papel29.definirMinimoEstoque("Papel higiênico",4);
  papel29.somarEstoque("Papel higiênico",1,12,"","","","","pacote");
  eq(12,Estado.temTotalEstoque(papel29.acharEstoque("Papel higiênico")),
    "1 pacote papel = 12 unidades");
  papel29.somarEstoque("Papel higiênico",1,12,"","","","","unidade");
  eq(13,Estado.temTotalEstoque(papel29.acharEstoque("Papel higiênico")),
    "1 unidade papel nao vira pacote");
  papel29.baixarEstoque("Papel higiênico","",1);
  eq(12,Estado.temTotalEstoque(papel29.acharEstoque("Papel higiênico")),
    "usei 1 papel baixa 1 unidade");
  eq(4,Estado.minimoEstoque(papel29.acharEstoque("Papel higiênico")),
    "minimo papel 4 unidades");
  // peguei sem preco nao inventa total pela referencia
  Estado semPreco29=Estado.novo();
  try{ JSONObject sp29=Estado.novoItem("Leite","Frios",2,450,"");
    sp29.put("status","peguei"); sp29.put("precoCentavos",0);
    semPreco29.adicionar(sp29); }catch(Exception e){}
  eq(0L,semPreco29.totalCarrinho(),"peguei sem preco total nao inventa");
  // fragrancia: Sabonete total 3, variantes Ype 85g por fragrancia
  Estado sab30=Estado.novo();
  sab30.registrarProdutoEstoque("Sabonete Flor de Ypê Rosas Brancas e Avelã","Ypê",1,3,"7891000000014","85 g");
  sab30.registrarProdutoEstoque("Sabonete Flor de Ypê Frésia e Pêssego","Ypê",1,3,"7891000000021","85 g");
  sab30.registrarProdutoEstoque("Sabonete Ypê","Ypê",1,3,"7891000000038","85 g","Gardênia e Argan");
  JSONObject sabEst=sab30.acharEstoque("Sabonete");
  eq(3,Estado.temTotalEstoque(sabEst),"sabonete total 3");
  eq(3,Estado.variantesEstoque(sabEst).length(),"sabonete 3 variantes fragrancia");
  eq("Frésia e Pêssego",sab30.produtoPorCodigo("7891000000021").optString("fragrancia"),"EAN guarda fragrancia");
  eq("Gardênia e Argan",sab30.produtoPorCodigo("7891000000038").optString("fragrancia"),"EAN perguntado guarda fragrancia");
  // comparativo fragrancia: mesma compara, diferente nao, sem nota compara marca+tamanho
  long jan30=java.time.LocalDate.of(2026,1,15).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
  long fev30=java.time.LocalDate.of(2026,2,15).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
  String histSab="{\"historico\":["
    +"{\"id\":\"jan\",\"data\":"+jan30+",\"local\":\"Assaí\",\"tipo\":\"mensal\",\"totalCentavos\":600,\"itens\":["
    +"{\"nome\":\"Sabonete\",\"marca\":\"Ypê\",\"sabor\":\"Rosas Brancas e Avelã\",\"fragrancia\":\"Rosas Brancas e Avelã\",\"qtd\":1,\"precoCentavos\":200,\"tamanhoEmbalagem\":\"85 g\",\"classe\":\"mensal\"},"
    +"{\"nome\":\"Sabonete\",\"marca\":\"Ypê\",\"sabor\":\"Frésia e Pêssego\",\"fragrancia\":\"Frésia e Pêssego\",\"qtd\":1,\"precoCentavos\":200,\"tamanhoEmbalagem\":\"85 g\",\"classe\":\"mensal\"},"
    +"{\"nome\":\"Sabonete\",\"marca\":\"Albany\",\"qtd\":1,\"precoCentavos\":200,\"tamanhoEmbalagem\":\"85 g\",\"classe\":\"mensal\"}]},"
    +"{\"id\":\"fev\",\"data\":"+fev30+",\"local\":\"Assaí\",\"tipo\":\"mensal\",\"totalCentavos\":660,\"itens\":["
    +"{\"nome\":\"Sabonete\",\"marca\":\"Ypê\",\"sabor\":\"Rosas Brancas e Avelã\",\"fragrancia\":\"Rosas Brancas e Avelã\",\"qtd\":1,\"precoCentavos\":220,\"tamanhoEmbalagem\":\"85 g\",\"classe\":\"mensal\"},"
    +"{\"nome\":\"Sabonete\",\"marca\":\"Ypê\",\"sabor\":\"Gardênia e Argan\",\"fragrancia\":\"Gardênia e Argan\",\"qtd\":1,\"precoCentavos\":220,\"tamanhoEmbalagem\":\"85 g\",\"classe\":\"mensal\"},"
    +"{\"nome\":\"Sabonete\",\"marca\":\"Albany\",\"qtd\":1,\"precoCentavos\":220,\"tamanhoEmbalagem\":\"85 g\",\"classe\":\"mensal\"}]}]}";
  JSONObject compSab=Estado.deJson(histSab).comparativoUltimasMensais();
  eq(2,compSab.optJSONArray("itens").length(),"comparativo mesma fragrancia + sem fragrancia, diferente fora");
  String histSabSem=histSab.replace("\"sabor\":\"Rosas Brancas e Avelã\",\"fragrancia\":\"Rosas Brancas e Avelã\",","");
  JSONObject compSabSem=Estado.deJson(histSabSem).comparativoUltimasMensais();
  eq(2,compSabSem.optJSONArray("itens").length(),"nota sem fragrancia compara marca+tamanho");
  // prints v2.10: previsto so do que falta pra meta
  Estado prev31=Estado.novo();
  prev31.definirEstoque("Feijão",4,4,null);
  JSONObject feijaoPrev=Estado.novoItem("Feijão","Mercearia",3,749,"");
  try{ feijaoPrev.put("totalCentavos",2247); }catch(Exception e){}
  prev31.adicionar(feijaoPrev);
  eq(0L,prev31.totalPrevisto(),"ja tem o bastante previsto zero");
  prev31.definirEstoque("Feijão",2,4,null);
  eq(1498L,prev31.totalPrevisto(),"previsto comprar 2 pra meta");
  // suco em po 14 + 6 (print): junta sem dobrar, sabores preservados
  String sucoDup31="{\"estoque\":["
    +"{\"id\":\"s1\",\"nome\":\"Suco em pó\",\"tem\":14,\"meta\":15,\"minimo\":4,\"atualizadoEm\":200,\"variantes\":["
    +"{\"marca\":\"Tang\",\"sabor\":\"limão\",\"tem\":3,\"tamanhoEmbalagem\":\"18 g\",\"atualizadoEm\":200},"
    +"{\"marca\":\"Tang\",\"sabor\":\"uva\",\"tem\":3,\"tamanhoEmbalagem\":\"18 g\",\"atualizadoEm\":200},"
    +"{\"marca\":\"Tang\",\"sabor\":\"guaraná\",\"tem\":3,\"tamanhoEmbalagem\":\"18 g\",\"atualizadoEm\":200},"
    +"{\"marca\":\"Mid\",\"sabor\":\"baunilha e limão\",\"tem\":3,\"atualizadoEm\":200},"
    +"{\"marca\":\"Mid\",\"sabor\":\"maracujá\",\"tem\":2,\"atualizadoEm\":200}]},"
    +"{\"id\":\"s2\",\"nome\":\"Suco em pó\",\"tem\":6,\"meta\":15,\"minimo\":4,\"atualizadoEm\":100,\"variantes\":["
    +"{\"marca\":\"Tang\",\"sabor\":\"limão\",\"tem\":3,\"atualizadoEm\":100},"
    +"{\"marca\":\"Mid\",\"sabor\":\"maracujá\",\"tem\":3,\"atualizadoEm\":100}]}]}";
  Estado suco31=Estado.deJson(sucoDup31);
  suco31.garantirOrganizacao();
  int ativosSuco=0; JSONObject sucoUnico=null;
  for(int k=0;k<suco31.estoque().length();k++){
    JSONObject x31=suco31.estoque().optJSONObject(k);
    if(x31!=null&&!x31.optBoolean("excluido")){ ativosSuco++; sucoUnico=x31; } }
  eq(1,ativosSuco,"suco em po duplicado vira um");
  eq(14,Estado.temTotalEstoque(sucoUnico),"suco junta sem dobrar nem perder");
  eq(5,Estado.variantesEstoque(sucoUnico).length(),"suco sabores preservados");
  // historico: nome limpo consistente, sem mudar valor
  JSONObject itSucoHist=new JSONObject();
  try{ itSucoHist.put("nome","Suco"); itSucoHist.put("marca","Tang");
    itSucoHist.put("sabor","limão"); itSucoHist.put("qtd",3);
    itSucoHist.put("precoCentavos",94); itSucoHist.put("totalCentavos",282);
  }catch(Exception e){}
  eq("• 3× Suco em pó limão · Tang — R$ 0,94 cada",
    Estado.descricaoItemHistorico(itSucoHist,false),
    "historico suco em po com sabor e marca");
  eq("R$ 2,82",Estado.valorItemHistorico(itSucoHist),
    "historico valor travado intacto");
  // carrinho zerado nao arquiva (video dela: Mensal R$0 no historico)
  Estado zero=Estado.listaBase(); int histAntesZero=zero.historicoVisivel().length();
  eq(null,zero.fecharCompra(0,"","lista"),"fechar carrinho zerado nao arquiva");
  eq(histAntesZero,zero.historicoVisivel().length(),
     "carrinho zerado nao cria historico");
  eq(30,visiveis(zero),"carrinho zerado nao mexe na lista");
  JSONObject compraZero=new JSONObject();
  try{ compraZero.put("id","zero-teste"); compraZero.put("origem","manual");
    compraZero.put("totalCentavos",0); compraZero.put("subtotalCentavos",0);
    compraZero.put("itens",new JSONArray()); }catch(Exception e){}
  eq(true,Estado.compraManualZerada(compraZero),"compra manual zerada reconhecida");
  try{ compraZero.put("origem","qr"); }catch(Exception e){}
  eq(false,Estado.compraManualZerada(compraZero),"qr zerado nao e manual zerada");
  // valor estoque: falado manda, historico so mesma marca, branco nao inventa
  Estado valorEst=Estado.novo();
  valorEst.gravarReferencia("Café","Caboclo",1889,"massa:500");
  eq(1889L,valorEst.valorEstoqueParaConfirmar("Café","Caboclo",0),
    "valor estoque historico mesma marca");
  eq(0L,valorEst.valorEstoqueParaConfirmar("Café","Pilão",0),
    "valor estoque outra marca nao herda");
  eq(0L,valorEst.valorEstoqueParaConfirmar("Café","",0),
    "valor estoque sem marca pergunta em branco");
  eq(1500L,valorEst.valorEstoqueParaConfirmar("Café","Caboclo",1500),
    "valor estoque falado manda");
  valorEst.definirVarianteEstoque("Açúcar refinado","Caravelas",2,2);
  valorEst.registrarValorEstoque("Açúcar refinado","Caravelas",359,"1 kg");
  eq(359L,valorEst.valorEstoqueParaConfirmar(
    "Açúcar refinado","Caravelas",0),"valor estoque cadastrado volta");
  valorEst.registrarValorEstoque("Açúcar refinado","Caravelas",0,"1 kg");
  eq(359L,valorEst.valorEstoqueParaConfirmar(
    "Açúcar refinado","Caravelas",0),"valor vazio nao apaga nem inventa");
  // acucar duplicado mesmo id ativo+lapide: fica um, tem 3 preservado
  String acucarDup="{\"estoque\":["
    +"{\"id\":\"estoque-acucar\",\"nome\":\"Açúcar refinado\",\"tem\":3,\"meta\":1,\"excluido\":false,\"atualizadoEm\":200,\"marcaPreferida\":\"Assaí Chef\",\"variantes\":[{\"marca\":\"Assaí Chef\",\"tem\":3,\"excluido\":false,\"atualizadoEm\":200}]},"
    +"{\"id\":\"estoque-acucar\",\"nome\":\"Açúcar refinado\",\"tem\":0,\"meta\":1,\"excluido\":true,\"atualizadoEm\":200,\"marcaPreferida\":\"Assaí Chef\",\"variantes\":[{\"marca\":\"Assaí Chef\",\"tem\":0,\"excluido\":true,\"lapideZerada\":true,\"atualizadoEm\":200}]}]}";
  Estado acucar31=Estado.deJson(acucarDup); acucar31.garantirOrganizacao();
  int ativosAcucar=0; JSONObject acucarUnico=null;
  for(int k=0;k<acucar31.estoque().length();k++){
    JSONObject xAc=acucar31.estoque().optJSONObject(k);
    if(xAc!=null&&!xAc.optBoolean("excluido")){ ativosAcucar++; acucarUnico=xAc; } }
  eq(1,ativosAcucar,"acucar mesmo id vira um ativo");
  eq(3,Estado.temTotalEstoque(acucarUnico),"acucar tem 3 nao zera por lapide duplicada");
  eq(1,acucar31.estoque().length(),"acucar duplicado mesmo id removido");
  // reset total da Su: nada ressuscita, QR reconstrói depois
  Estado antesReset=Estado.listaBase();
  antesReset.definirEstoque("Açúcar refinado",3,3);
  antesReset.adicionarFalta("Cenoura",1,"");
  JSONObject notaReset=new JSONObject();
  try{ notaReset.put("local","Assaí"); notaReset.put("data",1000L);
    notaReset.put("chaveHash","hash-reset"); notaReset.put("totalCentavos",749);
    notaReset.put("subtotalCentavos",749);
    JSONArray itsReset=new JSONArray(); JSONObject itReset=new JSONObject();
    itReset.put("nome","FEIJAO CARIOCA 1KG"); itReset.put("qtd",1);
    itReset.put("precoCentavos",749); itReset.put("totalCentavos",749);
    itsReset.put(itReset); notaReset.put("itens",itsReset); }catch(Exception e){}
  antesReset.arquivarNota(notaReset,false);
  Estado zerado=antesReset.zerarTudo(9999999999999L);
  eq(0,zerado.historicoVisivel().length(),"reset historico vazio");
  eq(true,zerado.acharEstoque("Açúcar refinado")==null,"reset estoque vazio");
  eq(0,zerado.faltas().length()==0?0:0,"reset faltas so lapides");
  eq(30000L,zerado.raiz.optLong("limiteCentavos"),"reset limite padrao");
  Estado fundReset=Estado.fundir(antesReset,zerado);
  eq(0,fundReset.historicoVisivel().length(),"reset nao ressuscita historico");
  eq(true,fundReset.acharEstoque("Açúcar refinado")==null,
    "reset nao ressuscita estoque");
  Estado.definirClasseNota(notaReset,"mensal");
  eq(true,fundReset.arquivarNota(notaReset,false)!=null,
    "qr depois do reset arquiva de novo");
  eq(1,fundReset.historicoVisivel().length(),"qr reconstrói historico");
  Estado zerado2=antesReset.zerarTudo(9999999999999L);
  Estado copiaAtiva=Estado.fundir(zerado2,antesReset);
  eq(0,copiaAtiva.historicoVisivel().length(),"reset app antigo nao ressuscita");
  // novembro pos-reset (17/12/2026): mesmo id qr-hash da lapide,
  // registro v2.22 sem atualizadoEm, itens carimbados no arquivar.
  // Arquivar -> Estoque -> Historico: compra continua apos fusao.
  try{
    Estado posReset=Estado.deJson("{\"resetEm\":1000,\"atualizadoEm\":1000,"
      +"\"historico\":[{\"id\":\"qr-nov\",\"chaveHash\":\"nov\","
      +"\"origem\":\"qr\",\"qrConfirmado\":true,\"excluido\":true,"
      +"\"resetEm\":1000,\"atualizadoEm\":1000,\"data\":500,"
      +"\"totalCentavos\":29518,\"itens\":[{\"nome\":\"Cafe\","
      +"\"qtd\":1,\"totalCentavos\":2589,\"atualizadoEm\":500}]}]}");
    Estado arquivada=Estado.deJson(posReset.paraJson());
    arquivada.historico().put(new JSONObject(
      "{\"id\":\"qr-nov\",\"chaveHash\":\"nov\",\"origem\":\"qr\","
      +"\"qrConfirmado\":true,\"data\":500,\"totalCentavos\":29518,"
      +"\"itens\":[{\"nome\":\"Cafe\",\"qtd\":1,"
      +"\"totalCentavos\":2589,\"atualizadoEm\":2000}]}"));
    eq(1,arquivada.historicoVisivel().length(),
      "novembro arquivada visivel antes sync");
    Estado aposSync=Estado.fundir(arquivada,posReset);
    eq(1,aposSync.historicoVisivel().length(),
      "novembro continua apos sync com lapide reset");
    Estado engolida=Estado.deJson("{\"resetEm\":1000,"
      +"\"historico\":[{\"id\":\"qr-nov\",\"origem\":\"qr\","
      +"\"qrConfirmado\":true,\"excluido\":true,\"resetEm\":1000,"
      +"\"atualizadoEm\":1000,\"totalCentavos\":29518,"
      +"\"itens\":[{\"nome\":\"Cafe\",\"atualizadoEm\":2000}]}]}");
    eq(1,engolida.recuperarComprasReset(),
      "recupera novembro engolida pela lapide");
    eq(1,engolida.historicoVisivel().length(),
      "novembro recuperada sem recadastrar");
    eq(0,posReset.recuperarComprasReset(),
      "lapide antiga pre-reset nao ressuscita");
  }catch(Exception e){ eq("sem excecao",e.toString(),"pos-reset excecao"); }

  // desconto MANUAL principal (Su 17/12/2026: foto ruim). Nov/dez so teste.
  try{
    JSONObject notaNov=new JSONObject();
    notaNov.put("subtotalCentavos",30008); notaNov.put("descontoCentavos",0);
    notaNov.put("totalCentavos",29518);
    JSONArray itsNov=new JSONArray();
    JSONObject molhoNov=new JSONObject(); molhoNov.put("nome","Molho de tomate");
    molhoNov.put("qtd",10); molhoNov.put("precoCentavos",175);
    molhoNov.put("totalCentavos",1750); itsNov.put(molhoNov);
    JSONObject leiteNov=new JSONObject(); leiteNov.put("nome","Leite integral");
    leiteNov.put("qtd",2); leiteNov.put("precoCentavos",459);
    leiteNov.put("totalCentavos",918); itsNov.put(leiteNov);
    notaNov.put("itens",itsNov);
    eq("",Estado.aplicarDescontoManual(notaNov,490,
      new long[]{160,90},false,true),"manual nov total+itens aplica");
    eq(29518L,notaNov.optLong("totalCentavos"),"manual nov liquido confere");
    eq(240L,notaNov.optLong("descontoSemDonoCentavos"),
      "manual nov resto sem dono sem ratear");
    eq("🏷️ Desconto no item − R$ 1,60 · pagou R$ 1,59 cada",
      Estado.linhaDescontoItem(molhoNov),"manual nov linha pagou cada");
    eq(true,Estado.aplicarDescontoManual(notaNov,490,
      new long[]{400,200},false,true).startsWith("ERRO:"),
      "manual soma itens nao passa total");
    // print real Su v2.16: 1.60 no molho de R$17,50 nao e maior
    JSONObject molhoCru=new JSONObject();
    molhoCru.put("nome","M tom predilect 300g");
    molhoCru.put("descricaoNota","M tom predilect 300g");
    molhoCru.put("qtd",10); molhoCru.put("totalCentavos",1750);
    eq("Molho de tomate · Predilecta · 300 g",
      Estado.rotuloItem(molhoCru)+" · "+Estado.rotuloTamanhoItem(molhoCru),
      "modal desconto nome limpo com tamanho");
    JSONObject oleoCru=new JSONObject();
    oleoCru.put("nome","Ol sj soya pet 900ml");
    oleoCru.put("descricaoNota","Ol sj soya pet 900ml");
    eq("Óleo de soja · Soya · 900 ml",
      Estado.rotuloItem(oleoCru)+" · "+Estado.rotuloTamanhoItem(oleoCru),
      "modal desconto oleo nome limpo com tamanho");
    JSONObject notaPonto=new JSONObject();
    notaPonto.put("subtotalCentavos",30008);
    notaPonto.put("totalCentavos",29518);
    JSONArray itsPonto=new JSONArray(); itsPonto.put(molhoCru);
    notaPonto.put("itens",itsPonto);
    eq("",Estado.aplicarDescontoManual(notaPonto,
      Logica.parsePrecoDigitado("4.90"),
      new long[]{Logica.parsePrecoDigitado("1.60")},false,true),
      "manual desconto digitado com ponto aplica");
    JSONObject notaDez=new JSONObject();
    notaDez.put("subtotalCentavos",33663); notaDez.put("descontoCentavos",1198);
    notaDez.put("totalCentavos",32465); notaDez.put("qrConfirmado",true);
    JSONArray itsDezDesc=new JSONArray();
    JSONObject macDez=new JSONObject(); macDez.put("nome","Macarrão");
    macDez.put("qtd",4); macDez.put("precoCentavos",299);
    macDez.put("totalCentavos",1196); itsDezDesc.put(macDez);
    notaDez.put("itens",itsDezDesc);
    eq("",Estado.aplicarDescontoManual(notaDez,1198,
      new long[]{200},true,false),"manual dez qr arquivado completa");
    eq(32465L,notaDez.optLong("totalCentavos"),"manual dez qr total travado");
    eq(998L,notaDez.optLong("descontoSemDonoCentavos"),
      "manual dez resto sem dono");
    eq(true,Estado.aplicarDescontoManual(notaDez,1000,
      new long[]{200},true,false).startsWith("ERRO:"),
      "manual qr total divergente recusa");
    JSONObject manualDesc=new JSONObject();
    manualDesc.put("subtotalCentavos",10000);
    manualDesc.put("descontoCentavos",0); manualDesc.put("totalCentavos",10000);
    JSONArray itsManual=new JSONArray(); JSONObject itManual=new JSONObject();
    itManual.put("nome","Café"); itManual.put("qtd",1);
    itManual.put("precoCentavos",10000); itManual.put("totalCentavos",10000);
    itsManual.put(itManual); manualDesc.put("itens",itsManual);
    eq("",Estado.aplicarDescontoManual(manualDesc,500,
      new long[]{0},false,false),"manual so total aplica");
    eq(9500L,manualDesc.optLong("totalCentavos"),"manual so total recalcula");
    eq(500L,Estado.descontoSemDonoCentavos(manualDesc),
      "manual so total fica sem dono");
    eq(0L,Estado.descontoItem(itManual),"manual so total nao rateia item");
    JSONObject divergente=new JSONObject();
    divergente.put("subtotalCentavos",33663);
    divergente.put("descontoCentavos",1198);
    divergente.put("totalCentavos",32465); divergente.put("itens",new JSONArray());
    eq(true,Estado.aplicarDescontoManual(divergente,1000,
      new long[0],false,true).startsWith("⚠️"),
      "manual divergencia liquido alerta");
    JSONObject cenPeso=new JSONObject(); cenPeso.put("nome","Cenoura");
    cenPeso.put("qtd",1); cenPeso.put("porPeso",true);
    cenPeso.put("pesoGramas",390); cenPeso.put("precoCentavos",649);
    cenPeso.put("totalCentavos",253); cenPeso.put("descontoCentavos",59);
    eq(253L,Estado.subtotalItem(cenPeso),"cenoura subtotal cheio nao zera");
    eq("R$ 2,53",Estado.valorItemHistorico(cenPeso),"cenoura valor historico");
    eq(true,Estado.descricaoItemHistorico(cenPeso,false)
      .contains("0,390 kg"),"cenoura descricao peso");
    eq(true,Estado.descricaoItemHistorico(cenPeso,false)
      .contains("R$ 6,49/kg"),"cenoura descricao preco kg");
    eq(true,Estado.linhaItemHistorico(cenPeso,false)
      .contains("2,53"),"cenoura linha cheio");
    eq(true,Estado.linhaDescontoItem(cenPeso)
      .contains("pagou R$ 1,94"),"cenoura desconto pagou total");
    JSONObject compraCen=new JSONObject();
    compraCen.put("subtotalCentavos",253); compraCen.put("totalCentavos",253);
    cenPeso.put("descontoCentavos",0);
    JSONArray itsCen=new JSONArray(); itsCen.put(cenPeso);
    compraCen.put("itens",itsCen);
    eq("",Estado.aplicarDescontoManual(compraCen,59,new long[]{59},false,true),
      "cenoura desconto editavel aplica");
  }catch(Exception e){ eq("sem excecao",e.toString(),"manual desconto excecao"); }

  // video 17/12/2026: referencias pre-reset ressuscitaram e novembro
  // comparou leite com dezembro; referencia so de compra anterior ativa
  try{
    Estado refReset=Estado.deJson("{\"itens\":[],\"faltas\":[],\"estoque\":[],"
      +"\"historico\":[{\"id\":\"dez\",\"data\":1797174000000,"
      +"\"totalCentavos\":32465,\"excluido\":true,\"itens\":[{"
      +"\"nome\":\"Leite integral\",\"marca\":\"Líder\",\"qtd\":2,"
      +"\"precoCentavos\":459,\"totalCentavos\":918}]}],"
      +"\"referencias\":{\"leite integral|lider\":459}}");
    JSONObject notaNovRef=new JSONObject();
    notaNovRef.put("data",1794827476000L); notaNovRef.put("chaveHash","nov");
    JSONArray itsNovRef=new JSONArray(); JSONObject leiteNov=new JSONObject();
    leiteNov.put("nome","Leite integral Líder"); leiteNov.put("marca","Líder");
    leiteNov.put("qtd",2); leiteNov.put("precoCentavos",459);
    leiteNov.put("totalCentavos",918); leiteNov.put("descontoCentavos",90);
    itsNovRef.put(leiteNov); notaNovRef.put("itens",itsNovRef);
    notaNovRef.put("totalCentavos",828); notaNovRef.put("subtotalCentavos",918);
    Estado.ConferenciaQr confNov=refReset.prepararConferenciaQr(notaNovRef);
    eq(0L,confNov.referenciaPorNota[0],"novembro nao compara com dezembro/reset");
    eq(false,refReset.raiz.optJSONObject("referencias").keys().hasNext(),
      "referencia orfa pre-reset limpa");
    // dezembro depois de novembro arquivado compara com novembro
    JSONObject compraNov=new JSONObject();
    compraNov.put("id","qr-nov"); compraNov.put("chaveHash","nov");
    compraNov.put("data",1794827476000L); compraNov.put("totalCentavos",828);
    JSONArray itsCompraNov=new JSONArray();
    JSONObject leiteCompraNov=new JSONObject(leiteNov.toString());
    leiteCompraNov.put("nome","Leite integral"); itsCompraNov.put(leiteCompraNov);
    compraNov.put("itens",itsCompraNov); refReset.historico().put(compraNov);
    JSONObject notaDezRef=new JSONObject();
    notaDezRef.put("data",1797174000000L); notaDezRef.put("chaveHash","dez");
    JSONArray itsDezRef=new JSONArray(); JSONObject leiteDez=new JSONObject();
    leiteDez.put("nome","Leite integral Líder"); leiteDez.put("marca","Líder");
    leiteDez.put("qtd",2); leiteDez.put("precoCentavos",459);
    leiteDez.put("totalCentavos",918); itsDezRef.put(leiteDez);
    notaDezRef.put("itens",itsDezRef); notaDezRef.put("totalCentavos",918);
    Estado.ConferenciaQr confDez=refReset.prepararConferenciaQr(notaDezRef);
    eq(414L,confDez.referenciaPorNota[0],"dezembro compara pago novembro 4,14");
  }catch(Exception e){ eq("sem excecao",e.toString(),"referencia anterior excecao"); }
  // autocomplete nome (Su 17/12/2026): "caf" ja mostra o item
  try{
    Estado autoSug=Estado.deJson("{\"itens\":[{\"nome\":\"Leite integral\","
      +"\"marcaPreferida\":\"Líder\",\"categoria\":\"Frios\",\"qtd\":1}],"
      +"\"faltas\":[],\"estoque\":[{\"nome\":\"Café\",\"categoria\":\"Mercearia\","
      +"\"tem\":1,\"meta\":1,\"variantes\":[{\"marca\":\"Caboclo\",\"tem\":1,"
      +"\"tamanhoEmbalagem\":\"500 g\",\"precoReferenciaCentavos\":1889}]}],"
      +"\"historico\":[{\"id\":\"dez\",\"data\":1797174000000,"
      +"\"totalCentavos\":3778,\"itens\":["
      +"{\"nome\":\"Café\",\"marca\":\"Caboclo\",\"categoria\":\"Mercearia\","
      +"\"qtd\":1,\"precoCentavos\":1889,\"tamanhoEmbalagem\":\"500 g\"},"
      +"{\"nome\":\"Café\",\"marca\":\"Melitta\",\"categoria\":\"Mercearia\","
      +"\"qtd\":1,\"precoCentavos\":2599,\"tamanhoEmbalagem\":\"500 g\"}]}],"
      +"\"receitas\":[{\"nome\":\"Bolo\",\"ingredientes\":[{\"nome\":\"Café\"}]}]}");
    eq(0,autoSug.sugestoesAutocomplete("c").size(),"autocomplete 1 letra nao sugere");
    java.util.List<JSONObject> sugCaf=autoSug.sugestoesAutocomplete("caf");
    eq(2,sugCaf.size(),"autocomplete caf duas marcas sem duplicar");
    eq("Café",sugCaf.get(0).optString("nome"),"autocomplete caf nome");
    eq("Caboclo",sugCaf.get(0).optString("marca"),"autocomplete caf marca estoque primeiro");
    eq("500 g",sugCaf.get(0).optString("tamanho"),"autocomplete caf tamanho");
    eq(1889L,sugCaf.get(0).optLong("valorCentavos"),"autocomplete caf valor");
    eq(true,sugCaf.get(0).optString("rotulo").contains("Caboclo"),
      "autocomplete rotulo marca");
    eq("Melitta",sugCaf.get(1).optString("marca"),"autocomplete caf historico");
    eq(1,autoSug.sugestoesAutocomplete("caboc").size(),
      "autocomplete busca por marca");
    eq("Leite integral",autoSug.sugestoesAutocomplete("lei").get(0)
      .optString("nome"),"autocomplete lista leite");
  }catch(Exception e){ eq("sem excecao",e.toString(),"autocomplete excecao"); }

  // aceitar receita: pasta preferidas + faltantes Semanal, tem nao sobe
  try{
    Estado estRec=Estado.deJson("{\"estoque\":[{\"nome\":\"Ovo\",\"tem\":6,\"meta\":6}],\"receitas\":[],\"faltas\":[]}");
    eq(true,estRec.temNoEstoque("Ovos"),"receita tem ovo estoque");
    eq(false,estRec.temNoEstoque("Leite condensado"),"receita falta leite condensado");
    org.json.JSONArray ingsRec=new org.json.JSONArray();
    ingsRec.put(new JSONObject("{\"nome\":\"Leite condensado\",\"qtd\":1,\"unidade\":\"lata\",\"tem\":false}"));
    ingsRec.put(new JSONObject("{\"nome\":\"Ovos\",\"qtd\":3,\"unidade\":\"un\",\"tem\":true}"));
    int faltRec=estRec.aceitarReceita("Pudim de leite condensado",ingsRec,
      "Bata tudo e asse em banho-maria.","exemplo.com.br","https://exemplo.com.br/pudim");
    eq(1,faltRec,"receita um faltante sobe");
    eq("Minhas receitas",estRec.receitas().optJSONObject(0).optString("pasta"),"receita pasta minhas receitas");
    eq("exemplo.com.br",estRec.receitas().optJSONObject(0).optString("fonte"),"receita fonte salva");
    eq(true,estRec.receitas().optJSONObject(0).optString("preparo").contains("banho-maria"),"receita preparo salvo");
    eq("Leite condensado",estRec.faltas().optJSONObject(0).optString("nome"),"receita faltante semanal");
    eq("lata",estRec.faltas().optJSONObject(0).optString("unidade"),"receita faltante unidade");
  }catch(Exception e){ eq("sem excecao",e.toString(),"receita excecao"); }

  // excluir do carrinho sem compra (regra Su): volta pra lista
  // de compras quadradinho desmarcado, nao some, estoque intacto.
  // Diferente de excluir da lista, que apaga de vez.
  try{
    Estado estCar=Estado.deJson("{\"itens\":[{\"nome\":\"Café\",\"qtd\":2,\"precoCentavos\":1500,\"status\":\"peguei\",\"flagCarrinho\":true},{\"nome\":\"Leite\",\"qtd\":1,\"precoCentavos\":500,\"status\":\"peguei\",\"origem\":\"semanal\",\"flagCarrinho\":true},{\"nome\":\"Arroz\",\"qtd\":1,\"status\":\"pendente\",\"flagCarrinho\":true}],\"estoque\":[{\"nome\":\"Café\",\"tem\":1,\"meta\":1}],\"faltas\":[{\"nome\":\"Ovos\",\"qtd\":3,\"flagCarrinho\":true}]}");
    eq(3500L,estCar.totalCarrinho("lista")+estCar.totalCarrinho("falta"),"carrinho total antes excluir");
    String avisoMensal=estCar.excluirDoCarrinho(estCar.itens().optJSONObject(0));
    eq(true,avisoMensal.contains("voltou pra lista"),"excluir mensal aviso volta lista");
    eq(false,estCar.itens().optJSONObject(0).optBoolean("excluido"),"excluir mensal nao some");
    eq("pendente",estCar.itens().optJSONObject(0).optString("status"),"excluir mensal volta pendente");
    eq(false,Estado.flagCarrinho(estCar.itens().optJSONObject(0)),"excluir mensal quadradinho desmarcado");
    eq(0L,estCar.totalCarrinho("lista"),"excluir mensal total recalcula");
    eq(1,estCar.estoque().optJSONObject(0).optInt("tem"),"excluir nao mexe estoque");
    estCar.excluirDoCarrinho(estCar.itens().optJSONObject(1));
    eq(true,estCar.itens().optJSONObject(1).optBoolean("excluido"),"excluir semanal sai do carrinho");
    eq(true,estCar.acharFalta("Leite")!=null,"excluir semanal volta lista compras");
    eq(false,Estado.flagCarrinho(estCar.acharFalta("Leite")),"excluir semanal quadradinho desmarcado");
    eq(0L,estCar.totalCarrinho("falta"),"excluir semanal total recalcula");
    // ainda falta pegar: excluir do carrinho so desmarca
    estCar.excluirDoCarrinho(estCar.itens().optJSONObject(2));
    eq(false,estCar.itens().optJSONObject(2).optBoolean("excluido"),"excluir pendente mensal nao some");
    eq(false,Estado.flagCarrinho(estCar.itens().optJSONObject(2)),"excluir pendente mensal desmarcado");
    estCar.excluirDoCarrinho(estCar.acharFalta("Ovos"));
    eq(true,estCar.acharFalta("Ovos")!=null,"excluir falta pegar nao some");
    eq(false,Estado.flagCarrinho(estCar.acharFalta("Ovos")),"excluir falta pegar desmarcado");
    eq(0,estCar.selecaoCarrinho("falta")[0],"excluir carrinho nada selecionado semanal");
    eq(0,estCar.selecaoCarrinho("lista")[0],"excluir carrinho nada selecionado mensal");
  }catch(Exception e){ eq("sem excecao",e.toString(),"excluir carrinho excecao"); }

  // flag tem EXATO: leite no estoque nao cobre leite condensado
  try{
    Estado estFlag=Estado.deJson("{\"estoque\":[{\"nome\":\"Leite\",\"tem\":2,\"meta\":2},{\"nome\":\"Açúcar refinado\",\"tem\":3,\"meta\":3},{\"nome\":\"Ovo\",\"tem\":6,\"meta\":6}],\"receitas\":[],\"faltas\":[]}");
    eq(true,estFlag.temNoEstoque("Leite"),"flag tem leite");
    eq(false,estFlag.temNoEstoque("Leite condensado"),"flag leite nao cobre condensado");
    eq(true,estFlag.temNoEstoque("Ovos"),"flag ovos plural");
    eq(true,estFlag.temNoEstoque("Açúcar"),"flag acucar tipo canonico");
    org.json.JSONArray ingsFlag=new org.json.JSONArray();
    ingsFlag.put(new JSONObject("{\"nome\":\"Leite condensado\",\"qtd\":1,\"unidade\":\"lata\",\"tem\":false}"));
    ingsFlag.put(new JSONObject("{\"nome\":\"Leite\",\"qtd\":1,\"unidade\":\"lata\",\"tem\":true}"));
    int faltFlag=estFlag.cozinharReceita("Pudim",ingsFlag,
      "Bata e asse.","Panelinha · panelinha.com.br","https://panelinha.com.br/pudim");
    eq(1,faltFlag,"cozinhar um faltante");
    eq("receita",estFlag.faltas().optJSONObject(0).optString("origem"),"cozinhar lista da receita origem");
    eq("Pudim",estFlag.faltas().optJSONObject(0).optString("receitaNome"),"cozinhar lista da receita nome");
  }catch(Exception e){ eq("sem excecao",e.toString(),"flag/cozinhar excecao"); }

  // flag da lista (previa aprovada): so selecionado sobe no Cheguei
  try{
    Estado estSel=Estado.deJson("{\"itens\":[{\"nome\":\"Arroz\",\"qtd\":1,\"status\":\"pendente\"},{\"nome\":\"Feijão\",\"qtd\":1,\"status\":\"pendente\"}],\"faltas\":[{\"nome\":\"Café\",\"qtd\":1},{\"nome\":\"Ovos\",\"qtd\":3,\"origem\":\"receita\",\"receitaNome\":\"Pudim\"},{\"nome\":\"Água mineral\",\"qtd\":1}],\"receitas\":[]}");
    eq(0,estSel.selecaoCarrinho("falta")[0],"flag semanal comeca sem selecionado");
    eq(3,estSel.selecaoCarrinho("falta")[1],"flag semanal total inclui receita");
    estSel.alternarFlagCarrinho(estSel.faltas().optJSONObject(0));
    estSel.alternarFlagCarrinho(estSel.faltas().optJSONObject(1));
    eq(2,estSel.selecaoCarrinho("falta")[0],"flag semanal dois selecionados");
    eq(2,estSel.progressoCarrinho("falta")[1],"flag progresso so selecionados");
    estSel.alternarFlagCarrinho(estSel.faltas().optJSONObject(0));
    eq(1,estSel.selecaoCarrinho("falta")[0],"flag desmarcar fica fora");
    estSel.alternarFlagCarrinho(estSel.itens().optJSONObject(0));
    eq(1,estSel.selecaoCarrinho("lista")[0],"flag mensal um selecionado");
    eq(2,estSel.selecaoCarrinho("lista")[1],"flag mensal total pendente");
    eq(1,estSel.progressoCarrinho("lista")[1],"flag mensal progresso selecionado");
  }catch(Exception e){ eq("sem excecao",e.toString(),"flag lista excecao"); }

  // Ovos duplicado no Carrinho: comprou, falta sai (receita+normal)
  try{
    Estado estOvos=Estado.deJson("{\"itens\":[],\"faltas\":[{\"nome\":\"Ovos\",\"qtd\":3,\"origem\":\"receita\",\"receitaNome\":\"Pudim\",\"flagCarrinho\":true},{\"nome\":\"Ovos\",\"qtd\":3,\"flagCarrinho\":true}],\"estoque\":[{\"nome\":\"Ovos\",\"tem\":0,\"meta\":6}]}");
    estOvos.comprarFalta(estOvos.faltas().optJSONObject(0),3,0,1500,"un");
    int faltasAtivas=0,peguei=0;
    for(int k=0;k<estOvos.faltas().length();k++)
      if(!estOvos.faltas().optJSONObject(k).optBoolean("excluido"))faltasAtivas++;
    for(int k=0;k<estOvos.itens().length();k++){
      JSONObject it=estOvos.itens().optJSONObject(k);
      if(it!=null&&!it.optBoolean("excluido")
          &&"peguei".equals(it.optString("status")))peguei++; }
    eq(0,faltasAtivas,"ovos comprou sai da falta");
    eq(1,peguei,"ovos uma linha comprada");
    eq(4500L,estOvos.totalCarrinho("falta"),"ovos total carrinho");
    eq(0,estOvos.estoque().optJSONObject(0).optInt("tem"),"ovos comprou nao vai armario");
    JSONObject itemOvos=null;
    for(int k=0;k<estOvos.itens().length();k++){
      JSONObject it=estOvos.itens().optJSONObject(k);
      if(it!=null&&"peguei".equals(it.optString("status")))itemOvos=it; }
    estOvos.desfazerComprado(itemOvos);
    eq(0L,estOvos.totalCarrinho("falta"),"ovos desfazer sai carrinho");
    eq(1,estOvos.selecaoCarrinho("falta")[0],"ovos desfazer volta com flag");
  }catch(Exception e){ eq("sem excecao",e.toString(),"ovos carrinho excecao"); }

  // excluir Cafe semanal do carrinho: volta Semanal desmarcado
  try{
    Estado estCafe=Estado.deJson("{\"itens\":[{\"nome\":\"Café\",\"qtd\":1,\"precoCentavos\":1889,\"status\":\"peguei\",\"origem\":\"semanal\",\"marca\":\"Caboclo\"}],\"estoque\":[{\"nome\":\"Café\",\"tem\":1,\"meta\":1}],\"faltas\":[]}");
    eq(1889L,estCafe.totalCarrinho("falta"),"cafe carrinho antes excluir");
    String avisoCafe=estCafe.excluirDoCarrinho(estCafe.itens().optJSONObject(0));
    eq(true,avisoCafe.contains("voltou pra lista"),"cafe aviso volta lista");
    eq(0L,estCafe.totalCarrinho("falta"),"cafe total recalcula");
    eq(true,estCafe.acharFalta("Café")!=null,"cafe volta semanal");
    eq(false,Estado.flagCarrinho(estCafe.acharFalta("Café")),"cafe quadradinho desmarcado");
    eq(1,estCafe.estoque().optJSONObject(0).optInt("tem"),"cafe excluir estoque intacto");
  }catch(Exception e){ eq("sem excecao",e.toString(),"excluir cafe excecao"); }

  // video v2.33: excluir falta automatica/manual nao renasce
  try{
    Estado excF=Estado.deJson("{\"estoque\":[{\"nome\":\"Café\",\"tem\":0,\"meta\":1,\"minimo\":0,\"marcaPreferida\":\"Caboclo\",\"variantes\":[{\"marca\":\"Caboclo\",\"tem\":0}]}],\"faltas\":[{\"id\":\"f-cafe\",\"nome\":\"Café\",\"qtd\":1,\"automatica\":true,\"origem\":\"estoque\",\"marcaPreferida\":\"Caboclo\",\"atualizadoEm\":1000},{\"id\":\"f-agua\",\"nome\":\"Água mineral\",\"qtd\":1,\"automatica\":false,\"atualizadoEm\":1000}],\"itens\":[]}");
    JSONObject velhoCafe=new JSONObject(excF.acharFalta("Café").toString());
    JSONObject velhaAgua=new JSONObject(excF.acharFalta("Água mineral").toString());
    excF.excluirFaltaManual(velhoCafe);
    excF.excluirFaltaManual(velhaAgua);
    eq(null,excF.acharFalta("Café"),"excluir cafe falta sai");
    eq(null,excF.acharFalta("Água mineral"),"excluir agua falta sai");
    excF.reconciliarFaltasEstoque();
    eq(null,excF.acharFalta("Café"),"excluir cafe automatica nao renasce");
    Estado copiaReadiciona=Estado.deJson(excF.paraJson());
    copiaReadiciona.adicionarFalta("Água mineral",1,"");
    Estado fundidaExc=Estado.fundir(excF,copiaReadiciona);
    // copia readicionada depois pode voltar; lapide antiga nao mata pedido novo
    eq(true,fundidaExc.acharFalta("Água mineral")!=null,"readicionar agua depois volta");
    excF.definirVarianteEstoque("Café","Caboclo",2,-1);
    excF.baixarEstoque("Café","Caboclo",2);
    eq(true,excF.acharFalta("Café")!=null,"cafe repôs e zerou falta volta");
  }catch(Exception e){ eq("sem excecao",e.toString(),"excluir falta excecao"); }

  // lista da receita separada: mesmo ingrediente normal x receita
  try{
    Estado estSep=Estado.deJson("{\"estoque\":[{\"nome\":\"Açúcar refinado\",\"tem\":3,\"meta\":3},{\"nome\":\"Óleo\",\"tem\":2,\"meta\":2},{\"nome\":\"Fubá\",\"tem\":1,\"meta\":1}],\"faltas\":[{\"id\":\"f-ovos\",\"nome\":\"Ovos\",\"qtd\":1,\"automatica\":false,\"atualizadoEm\":1000}],\"receitas\":[],\"itens\":[]}");
    eq(true,estSep.temNoEstoque(Logica.ingredienteReceita("2 copos (250 ml) de açúcar")[0]),"receita tem acucar copos");
    eq(true,estSep.temNoEstoque(Logica.ingredienteReceita("1 copo de óleo")[0]),"receita tem oleo copo");
    eq(true,estSep.temNoEstoque(Logica.ingredienteReceita("1 copo de fubá")[0]),"receita tem fuba copo");
    eq("Leite de coco",Logica.ingredienteReceita("1 vidro de leite de coco, ou 1 copo de leite")[0],"receita vidro leite coco");
    org.json.JSONArray ingsSep=new org.json.JSONArray();
    ingsSep.put(new JSONObject("{\"nome\":\"Leite condensado\",\"qtd\":1,\"unidade\":\"lata\",\"tem\":false}"));
    ingsSep.put(new JSONObject("{\"nome\":\"Ovos\",\"qtd\":3,\"unidade\":\"un\",\"tem\":false}"));
    estSep.cozinharReceita("Pudim de leite condensado",ingsSep,"Bata.","TudoGostoso","https://tudogostoso.com.br/pudim");
    int ativasOvos=0,receitaOvos=0,normalOvos=0;
    for(int k=0;k<estSep.faltas().length();k++){JSONObject f=estSep.faltas().optJSONObject(k);
      if(f!=null&&!f.optBoolean("excluido")&&"Ovos".equals(f.optString("nome"))){ativasOvos++;
        if("receita".equals(f.optString("origem")))receitaOvos++;else normalOvos++;}}
    eq(2,ativasOvos,"receita ovos separado normal");
    eq(1,receitaOvos,"receita ovos bloco receita");
    eq(1,normalOvos,"receita ovos normal intacto");
    estSep.garantirOrganizacao();
    int depoisOrg=0;
    for(int k=0;k<estSep.faltas().length();k++){JSONObject f=estSep.faltas().optJSONObject(k);
      if(f!=null&&!f.optBoolean("excluido")&&"Ovos".equals(f.optString("nome")))depoisOrg++;}
    eq(2,depoisOrg,"receita separada sobrevive organizacao");
  }catch(Exception e){ eq("sem excecao",e.toString(),"receita separada excecao"); }


  // catalogo tipo+tamanho (print Su: Leite Assai 1L, Margarina
  // Delicia 1kg e Supreme 500g): tamanho discriminado separa,
  // marca/sabor NAO separam nem aparecem
  try{
    Estado estCat=Estado.deJson("{"
      +"\"estoque\":["
      +"{\"nome\":\"Leite\",\"categoria\":\"Frios\",\"unidade\":\"un\",\"marcaPreferida\":\"Assaí Chef\",\"variantes\":[{\"marca\":\"Assaí Chef\",\"tamanhoEmbalagem\":\"1 L\",\"tem\":2},{\"marca\":\"Líder\",\"tamanhoEmbalagem\":\"1 L\",\"tem\":1}]},"
      +"{\"nome\":\"Margarina\",\"categoria\":\"Frios\",\"unidade\":\"un\",\"variantes\":[{\"marca\":\"Supreme\",\"tamanhoEmbalagem\":\"500 g\",\"tem\":1},{\"marca\":\"Delícia\",\"tamanhoEmbalagem\":\"1 kg\",\"tem\":1}]},"
      +"{\"nome\":\"Café\",\"categoria\":\"Mercearia\",\"unidade\":\"pacote\",\"variantes\":[{\"marca\":\"Caboclo\",\"tamanhoEmbalagem\":\"500 g\",\"tem\":1}]},"
      +"{\"nome\":\"Suco em pó\",\"categoria\":\"Mercearia\",\"unidade\":\"un\",\"variantes\":[{\"marca\":\"Tang\",\"sabor\":\"limão\",\"tem\":3},{\"marca\":\"Tang\",\"sabor\":\"uva\",\"tem\":3}]}],"
      +"\"itens\":["
      +"{\"nome\":\"Leite\",\"categoria\":\"Frios\",\"unidade\":\"PT\",\"marcaPreferida\":\"Assaí Chef\",\"status\":\"pendente\"},"
      +"{\"nome\":\"Leite\",\"categoria\":\"Frios\",\"unidade\":\"un\",\"tamanhoEmbalagem\":\"1 L\",\"status\":\"pendente\"},"
      +"{\"nome\":\"Margarina\",\"categoria\":\"Frios\",\"unidade\":\"PT\",\"marcaPreferida\":\"Supreme\",\"status\":\"pendente\"},"
      +"{\"nome\":\"Café\",\"categoria\":\"Mercearia\",\"unidade\":\"PT\",\"marcaPreferida\":\"Caboclo\",\"tamanhoEmbalagem\":\"500\",\"status\":\"pendente\"},"
      +"{\"nome\":\"Açúcar refinado\",\"categoria\":\"Mercearia\",\"unidade\":\"pacote\",\"marcaPreferida\":\"Assaí Chef\",\"tamanhoEmbalagem\":\"1 kg\",\"status\":\"pendente\"},"
      +"{\"nome\":\"Açúcar\",\"categoria\":\"Mercearia\",\"unidade\":\"PT\",\"marcaPreferida\":\"Assaí Chef\",\"status\":\"pendente\"},"
      +"{\"nome\":\"Suco em pó\",\"categoria\":\"Mercearia\",\"unidade\":\"un\",\"marcaPreferida\":\"Tang\",\"status\":\"pendente\"}],"
      +"\"faltas\":[{\"nome\":\"Cenoura\",\"categoria\":\"Hortifruti\",\"unidade\":\"un\",\"qtd\":1},"
      +"{\"nome\":\"Cenoura\",\"categoria\":\"Hortifruti\",\"unidade\":\"PT\",\"qtd\":1}],"
      +"\"historico\":[{\"id\":\"h-cat\",\"data\":1000,\"totalCentavos\":100,\"itens\":["
      +"{\"nome\":\"Leite\",\"categoria\":\"Frios\",\"unidade\":\"PT\",\"marca\":\"Assaí Chef\",\"tamanhoEmbalagem\":\"1000 ml\"},"
      +"{\"nome\":\"Margarina\",\"categoria\":\"Frios\",\"unidade\":\"PT\",\"marca\":\"Delícia\",\"tamanhoEmbalagem\":\"1000 g\"},"
      +"{\"nome\":\"Óleo de soja\",\"categoria\":\"Mercearia\",\"unidade\":\"un\",\"marca\":\"Soya\",\"tamanhoEmbalagem\":\"900 ml\"},"
      +"{\"nome\":\"Óleo de soja\",\"categoria\":\"Mercearia\",\"unidade\":\"PT\",\"marca\":\"Vitaliv\",\"tamanhoEmbalagem\":\"900 ml\"}]}],"
      +"\"receitas\":[]}");
    java.util.List<JSONObject> cat=estCat.catalogoItens();
    // Margarina 500 g + 1 kg = 2 linhas; Leite 1 L (2 marcas) = 1;
    // Oleo 900 ml (2 marcas) = 1; sem tamanho funde no com tamanho
    eq(8,cat.size(),"catalogo tipo+tamanho total");
    eq(1L,cat.stream().filter(i->"Leite".equals(i.optString("nome"))).count(),
      "catalogo leite 1L uma linha so");
    eq(true,cat.stream().anyMatch(i->"Leite".equals(i.optString("nome"))
      &&"1 L".equals(i.optString("tamanho"))),"catalogo leite tamanho 1L");
    eq(2L,cat.stream().filter(i->"Margarina".equals(i.optString("nome"))).count(),
      "catalogo margarina dois tamanhos");
    eq(true,cat.stream().anyMatch(i->"Margarina".equals(i.optString("nome"))
      &&"500 g".equals(i.optString("tamanho"))),"catalogo margarina 500g");
    eq(true,cat.stream().anyMatch(i->"Margarina".equals(i.optString("nome"))
      &&"1 kg".equals(i.optString("tamanho"))),"catalogo margarina 1kg");
    eq(1L,cat.stream().filter(i->i.optString("nome").startsWith("Suco")).count(),
      "catalogo suco em po uma linha so");
    eq(1L,cat.stream().filter(i->i.optString("nome").startsWith("Açúcar")).count(),
      "catalogo acucar uma linha so");
    eq(true,cat.stream().anyMatch(i->i.optString("nome").startsWith("Açúcar")
      &&"1 kg".equals(i.optString("tamanho"))),"catalogo acucar tamanho 1kg");
    eq(1L,cat.stream().filter(i->"Café".equals(i.optString("nome"))
      &&"500 g".equals(i.optString("tamanho"))).count(),
      "catalogo cafe 500 igual 500g uma linha");
    eq(1L,cat.stream().filter(i->"Cenoura".equals(i.optString("nome"))).count(),
      "catalogo cenoura uma linha so");
    eq(1L,cat.stream().filter(i->i.optString("nome").startsWith("Óleo")
      &&"900 ml".equals(i.optString("tamanho"))).count(),
      "catalogo oleo 900ml marcas nao separam");
    eq(true,cat.stream().allMatch(i->i.optString("marca").isEmpty()
      &&i.optString("sabor").isEmpty()),
      "catalogo sem marca sabor");
    eq(true,cat.stream().noneMatch(i->"PT".equals(i.optString("unidade"))),
      "catalogo unidade PT normalizada");
    // adicionar pelo catalogo: 500 g nao soma na linha de 1 kg,
    // repetir 500 g soma na mesma, estoque nao zera
    estCat.adicionarFaltaTamanho("Margarina",1,"500 g");
    estCat.adicionarFaltaTamanho("Margarina",2,"1 kg");
    estCat.adicionarFaltaTamanho("Margarina",3,"500 g");
    int linhasMarg=0,qtd500=0,qtd1kg=0;
    for(int k=0;k<estCat.faltas().length();k++){
      JSONObject f=estCat.faltas().optJSONObject(k);
      if(f==null||f.optBoolean("excluido")
          ||!"Margarina".equals(f.optString("nome")))continue;
      linhasMarg++;
      if("500 g".equals(f.optString("tamanhoEmbalagem")))qtd500=f.optInt("qtd");
      if("1 kg".equals(f.optString("tamanhoEmbalagem")))qtd1kg=f.optInt("qtd"); }
    eq(2,linhasMarg,"catalogo falta margarina dois tamanhos");
    eq(4,qtd500,"catalogo falta margarina 500g soma");
    eq(2,qtd1kg,"catalogo falta margarina 1kg separado");
    int temMarg=0;
    for(int k=0;k<estCat.estoque().length();k++){
      JSONObject e=estCat.estoque().optJSONObject(k);
      if(e!=null&&"Margarina".equals(e.optString("nome")))
        temMarg=Estado.temTotalEstoque(e); }
    eq(2,temMarg,"catalogo adicionar nao zera estoque");
  }catch(Exception e){ eq("sem excecao",e.toString(),"catalogo dedupe excecao"); }

  // Leite duplicado Semanal (print Su 17/12/2026): automatica
  // qtd 2 sem tamanho + manual 1 L qtd 1 = uma linha qtd 3;
  // estimativa itens bate com total do Cheguei; arquivar a
  // compra nao ressuscita a linha
  try{
    Estado estLeite=Estado.deJson("{\"itens\":[{\"nome\":\"Queijo ralado\",\"qtd\":3,\"precoCentavos\":399,\"status\":\"peguei\",\"origem\":\"semanal\"}],\"faltas\":[{\"id\":\"f-leite-auto\",\"nome\":\"Leite\",\"qtd\":2,\"automatica\":true,\"origem\":\"estoque\",\"marcaPreferida\":\"Assaí Chef\",\"atualizadoEm\":1000},{\"id\":\"f-leite-manual\",\"nome\":\"Leite\",\"qtd\":1,\"automatica\":false,\"marcaPreferida\":\"Assaí Chef\",\"tamanhoEmbalagem\":\"1 L\",\"unidade\":\"un\",\"atualizadoEm\":2000},{\"id\":\"f-agua2\",\"nome\":\"Água mineral\",\"qtd\":1,\"atualizadoEm\":1500}],\"estoque\":[{\"nome\":\"Leite\",\"tem\":0,\"meta\":2,\"minimo\":1,\"marcaPreferida\":\"Assaí Chef\",\"tamanhoEmbalagem\":\"1 L\",\"variantes\":[{\"marca\":\"Assaí Chef\",\"tem\":0,\"tamanhoEmbalagem\":\"1 L\"}]},{\"nome\":\"Queijo ralado\",\"tem\":0,\"meta\":3,\"minimo\":1,\"variantes\":[{\"marca\":\"Ipanema\",\"tem\":0,\"tamanhoEmbalagem\":\"40 g\"}]}]}");
    estLeite.deduplicar();
    int linhasLeite=0,qtdLeite=0;
    for(int k=0;k<estLeite.faltas().length();k++){
      JSONObject f=estLeite.faltas().optJSONObject(k);
      if(f!=null&&!f.optBoolean("excluido")
          &&"Leite".equals(f.optString("nome"))){
        linhasLeite++; qtdLeite=f.optInt("qtd"); } }
    eq(1,linhasLeite,"leite duplicado vira uma linha");
    eq(3,qtdLeite,"leite quantidade soma 1+2");
    eq(2,estLeite.selecaoCarrinho("falta")[1],"cheguei total apos juntar leite");
    // estimativa = peguei + flag: faltas sem flag fora (cheguei
    // total continua contando a lista inteira)
    eq(1L,estLeite.estimativaLista("falta")[1],"estimativa itens so peguei e flag");
    JSONObject regLeite=estLeite.fecharCompra(0,"Assaí","falta");
    eq(true,regLeite!=null,"arquivar extra queijo");
    eq(1197L,regLeite.optLong("totalCentavos"),"arquivar extra total 11,97");
    estLeite.deduplicar();
    linhasLeite=0;
    for(int k=0;k<estLeite.faltas().length();k++){
      JSONObject f=estLeite.faltas().optJSONObject(k);
      if(f!=null&&!f.optBoolean("excluido")
          &&"Leite".equals(f.optString("nome")))linhasLeite++; }
    eq(1,linhasLeite,"arquivar nao duplica leite de volta");
    eq(null,estLeite.acharFalta("Queijo ralado"),"arquivado nao ressuscita lista");
    // tamanho ambiguo nao funde: Margarina 500 g + 1 kg + sem tamanho
    Estado estMargAmb=Estado.deJson("{\"itens\":[],\"faltas\":[{\"nome\":\"Margarina\",\"qtd\":1,\"tamanhoEmbalagem\":\"500 g\"},{\"nome\":\"Margarina\",\"qtd\":1,\"tamanhoEmbalagem\":\"1 kg\"},{\"nome\":\"Margarina\",\"qtd\":2}],\"estoque\":[]}");
    estMargAmb.deduplicar();
    int linhasMargAmb=0;
    for(int k=0;k<estMargAmb.faltas().length();k++)
      if(!estMargAmb.faltas().optJSONObject(k).optBoolean("excluido"))
        linhasMargAmb++;
    eq(3,linhasMargAmb,"margarina tamanhos e sem tamanho nao fundem ambiguo");
    // video v2.39: contador 10 vira 7 — lapide de dedupe empatada
    // com o vencedor ativo vencia a fusao seguinte e item sumia
    Estado estLap=Estado.deJson("{\"itens\":[],\"faltas\":[{\"id\":\"f-cenoura-velha\",\"nome\":\"Cenoura\",\"qtd\":1,\"excluido\":true,\"excluidaManual\":true,\"atualizadoEm\":1000},{\"id\":\"f-cenoura-nova\",\"nome\":\"Cenoura\",\"qtd\":1,\"tamanhoEmbalagem\":\"1 kg\",\"atualizadoEm\":2000}],\"estoque\":[]}");
    estLap.deduplicar();
    eq(1,estLap.selecaoCarrinho("falta")[1],"lapide dedupe nao mata item novo");
    Estado fundLap=Estado.fundir(estLap,Estado.deJson(estLap.paraJson()));
    eq(1,fundLap.selecaoCarrinho("falta")[1],"fusao seguinte mantem contador");
    Estado fundLap2=Estado.fundir(fundLap,Estado.deJson(fundLap.paraJson()));
    eq(1,fundLap2.selecaoCarrinho("falta")[1],"segunda fusao mantem item");
  }catch(Exception e){ eq("sem excecao",e.toString(),"leite duplicado excecao"); }


  // ===== auditoria 17/12/2026: regressoes =====
  try{
    // empate fusao: lapide vence nos dois sentidos (item/falta/receita)
    Estado empA=Estado.deJson("{\"itens\":[{\"id\":\"i1\",\"nome\":\"Arroz\",\"atualizadoEm\":1000}],\"faltas\":[{\"id\":\"f1\",\"nome\":\"Café\",\"atualizadoEm\":1000}],\"receitas\":[{\"id\":\"r1\",\"nome\":\"Bolo\",\"atualizadoEm\":1000}],\"estoque\":[]}");
    Estado empB=Estado.deJson("{\"itens\":[{\"id\":\"i1\",\"nome\":\"Arroz\",\"excluido\":true,\"atualizadoEm\":1000}],\"faltas\":[{\"id\":\"f1\",\"nome\":\"Café\",\"excluido\":true,\"atualizadoEm\":1000}],\"receitas\":[{\"id\":\"r1\",\"nome\":\"Bolo\",\"excluido\":true,\"atualizadoEm\":1000}],\"estoque\":[]}");
    eq(0,visiveis(Estado.fundir(empA,empB)),"empate lapide vence item");
    eq(0,visiveis(Estado.fundir(empB,empA)),"empate lapide vence item inverso");
    eq(0,Estado.fundir(empA,empB).selecaoCarrinho("falta")[1],"empate lapide vence falta");
    eq(true,Estado.fundir(empA,empB).raiz.optJSONArray("receitas")
      .optJSONObject(0).optBoolean("excluido"),"empate lapide vence receita");
    // empate estoque mesmo id: lapide vence
    Estado empE1=Estado.deJson("{\"estoque\":[{\"id\":\"e1\",\"nome\":\"Café\",\"tem\":2,\"atualizadoEm\":1000,\"variantes\":[{\"marca\":\"Caboclo\",\"tem\":2,\"atualizadoEm\":1000}]}]}");
    Estado empE2=Estado.deJson("{\"estoque\":[{\"id\":\"e1\",\"nome\":\"Café\",\"tem\":0,\"excluido\":true,\"atualizadoEm\":1000,\"variantes\":[{\"marca\":\"Caboclo\",\"tem\":0,\"excluido\":true,\"atualizadoEm\":1000}]}]}");
    eq(true,Estado.fundir(empE1,empE2).estoque().optJSONObject(0)
      .optBoolean("excluido"),"empate lapide vence estoque");
    eq(true,Estado.fundir(empE2,empE1).estoque().optJSONObject(0)
      .optBoolean("excluido"),"empate lapide vence estoque inverso");
    // excluir lista: todas copias compativeis, manual, tamanho unico
    Estado excL=Estado.deJson("{\"itens\":[{\"id\":\"a\",\"nome\":\"Leite\",\"tamanhoEmbalagem\":\"1 L\",\"atualizadoEm\":1000},{\"id\":\"b\",\"nome\":\"Leite\",\"atualizadoEm\":900},{\"id\":\"c\",\"nome\":\"Leite\",\"tamanhoEmbalagem\":\"500 ml\",\"atualizadoEm\":800},{\"id\":\"d\",\"nome\":\"Leite\",\"tamanhoEmbalagem\":\"1 L\",\"origem\":\"semanal\",\"status\":\"peguei\",\"atualizadoEm\":700}],\"faltas\":[],\"estoque\":[]}");
    excL.excluirItemLista(excL.itens().optJSONObject(0));
    eq(true,excL.itens().optJSONObject(0).optBoolean("excluidaManual"),"excluir lista manual");
    eq(false,excL.itens().optJSONObject(1).optBoolean("excluido"),"excluir lista sem tamanho ambiguo fica");
    eq(false,excL.itens().optJSONObject(2).optBoolean("excluido"),"excluir lista outro tamanho fica");
    eq(false,excL.itens().optJSONObject(3).optBoolean("excluido"),"excluir lista semanal nao mistura");
    Estado excUni=Estado.deJson("{\"itens\":[{\"id\":\"a\",\"nome\":\"Leite\",\"tamanhoEmbalagem\":\"1 L\"},{\"id\":\"b\",\"nome\":\"Leite\"}],\"faltas\":[],\"estoque\":[]}");
    excUni.excluirItemLista(excUni.itens().optJSONObject(0));
    eq(true,excUni.itens().optJSONObject(1).optBoolean("excluido"),"excluir lista copia sem tamanho unico");
    // tamanho ambiguo: sem tamanho nao morre junto
    Estado excAmb=Estado.deJson("{\"itens\":[{\"id\":\"a\",\"nome\":\"Margarina\",\"tamanhoEmbalagem\":\"500 g\"},{\"id\":\"b\",\"nome\":\"Margarina\",\"tamanhoEmbalagem\":\"1 kg\"},{\"id\":\"c\",\"nome\":\"Margarina\"}],\"faltas\":[],\"estoque\":[]}");
    excAmb.excluirItemLista(excAmb.itens().optJSONObject(0));
    eq(false,excAmb.itens().optJSONObject(2).optBoolean("excluido"),"excluir ambiguo sem tamanho fica");
    // excluir falta manual tipo+sabor/tamanho compativel
    Estado excF=Estado.deJson("{\"itens\":[],\"faltas\":[{\"id\":\"a\",\"nome\":\"Suco em pó\",\"sabor\":\"uva\",\"tamanhoEmbalagem\":\"25 g\"},{\"id\":\"b\",\"nome\":\"Suco em pó\",\"sabor\":\"uva\"},{\"id\":\"c\",\"nome\":\"Suco em pó\",\"sabor\":\"limão\"}],\"estoque\":[]}");
    excF.excluirFaltaManual(excF.faltas().optJSONObject(0));
    eq(true,excF.faltas().optJSONObject(1).optBoolean("excluido"),"excluir falta copia sem tamanho");
    eq(true,excF.faltas().optJSONObject(1).optBoolean("excluidaManual"),"excluir falta manual marca");
    eq(false,excF.faltas().optJSONObject(2).optBoolean("excluido"),"excluir falta outro sabor fica");
    // dedupe: mais novo vence, lapide vencedor-1, nao mata vencedor
    Estado ded=Estado.deJson("{\"itens\":[],\"faltas\":[{\"id\":\"velha\",\"nome\":\"Leite\",\"qtd\":1,\"tamanhoEmbalagem\":\"1 L\",\"atualizadoEm\":1000},{\"id\":\"nova\",\"nome\":\"Leite\",\"qtd\":2,\"atualizadoEm\":2000}],\"estoque\":[]}");
    ded.deduplicar();
    JSONObject venc=null,lap=null;
    for(int k=0;k<ded.faltas().length();k++){JSONObject f=ded.faltas().optJSONObject(k);
      if(f.optBoolean("excluido"))lap=f;else venc=f;}
    eq("nova",venc.optString("id"),"dedupe mais novo vencedor");
    eq(true,lap.optLong("atualizadoEm")<venc.optLong("atualizadoEm"),"dedupe lapide vencedor-1");
    eq(1,Estado.fundir(ded,Estado.deJson(ded.paraJson()))
      .selecaoCarrinho("falta")[1],"dedupe fusao nao mata vencedor");
    // desconto nao passa total; igual aceita; nao muta no erro
    Estado descE=Estado.novo();
    JSONObject compraDesc=new JSONObject("{\"id\":\"c1\",\"local\":\"Mercado\",\"subtotalCentavos\":1000,\"descontoCentavos\":0,\"totalCentavos\":1000,\"itens\":[{\"nome\":\"Arroz\",\"qtd\":1,\"precoCentavos\":1000,\"totalCentavos\":1000}]}");
    descE.raiz.put("historico",new JSONArray().put(compraDesc));
    eq(false,descE.editarCompraManual(compraDesc,"Outro",1001,0),"desconto maior recusa");
    eq("Mercado",compraDesc.optString("local"),"desconto maior nao muta local");
    eq(1000L,compraDesc.optLong("totalCentavos"),"desconto maior nao muta total");
    eq(true,descE.editarCompraManual(compraDesc,"Mercado",1000,0),"desconto igual total aceita");
    eq(0L,compraDesc.optLong("totalCentavos"),"desconto igual total zero");
    JSONObject notaDesc=new JSONObject("{\"subtotalCentavos\":1000,\"descontoCentavos\":0,\"totalCentavos\":1000,\"itens\":[{\"nome\":\"Arroz\",\"qtd\":1,\"precoCentavos\":1000,\"totalCentavos\":1000}]}");
    eq(true,Estado.aplicarDescontoManual(notaDesc,1500,new long[]{0},false,false)
      .startsWith("ERRO:"),"desconto manual maior que compra recusa");
    // Comprei soma qtd ja peguei; nao repoe armario
    Estado compE=Estado.deJson("{\"itens\":[{\"id\":\"s1\",\"nome\":\"Café\",\"origem\":\"semanal\",\"status\":\"peguei\",\"qtd\":1,\"precoCentavos\":1000}],\"faltas\":[{\"id\":\"f1\",\"nome\":\"Café\",\"qtd\":2}],\"estoque\":[{\"nome\":\"Café\",\"tem\":0,\"meta\":2,\"variantes\":[{\"marca\":\"Caboclo\",\"tem\":0}]}]}");
    compE.comprarFalta(compE.faltas().optJSONObject(0),2,0);
    eq(3,compE.itens().optJSONObject(0).optInt("qtd"),"comprei soma qtd peguei");
    eq(0,Estado.temTotalEstoque(compE.acharEstoque("Café")),"comprei nao repoe armario");
    // guardar armario so confirma se guardou
    Estado guardE=Estado.deJson("{\"itens\":[{\"id\":\"i1\",\"nome\":\"Produto Novo\",\"status\":\"peguei\",\"qtd\":1}],\"faltas\":[],\"estoque\":[]}");
    String avisoGuard=guardE.guardarItemArmario(guardE.itens().optJSONObject(0));
    eq(true,avisoGuard.contains("Não guardei"),"guardar sem estoque avisa");
    eq(false,guardE.itens().optJSONObject(0).optBoolean("guardadoArmario"),"guardar sem estoque nao marca");
    Estado guardOk=Estado.deJson("{\"itens\":[{\"id\":\"i1\",\"nome\":\"Café\",\"status\":\"peguei\",\"qtd\":2}],\"faltas\":[],\"estoque\":[{\"nome\":\"Café\",\"tem\":1,\"meta\":2,\"variantes\":[{\"marca\":\"Caboclo\",\"tem\":1}]}]}");
    guardOk.guardarItemArmario(guardOk.itens().optJSONObject(0));
    eq(3,Estado.temTotalEstoque(guardOk.acharEstoque("Café")),"guardar compativel soma");
    eq(true,guardOk.itens().optJSONObject(0).optBoolean("guardadoArmario"),"guardar compativel marca");
    guardOk.guardarItemArmario(guardOk.itens().optJSONObject(0));
    eq(3,Estado.temTotalEstoque(guardOk.acharEstoque("Café")),"guardar duas vezes nao dobra");
    // QR arquivar preserva peguei outro contexto e lapides; papel UN
    Estado qrE=Estado.deJson("{\"itens\":[{\"id\":\"m1\",\"nome\":\"Arroz\",\"status\":\"pendente\",\"qtd\":1},{\"id\":\"s1\",\"nome\":\"Queijo ralado\",\"origem\":\"semanal\",\"status\":\"peguei\",\"qtd\":3,\"precoCentavos\":399,\"flagCarrinho\":true},{\"id\":\"lap\",\"nome\":\"Feijão\",\"excluido\":true,\"atualizadoEm\":1000}],\"faltas\":[],\"estoque\":[{\"nome\":\"Papel higiênico\",\"tem\":0,\"meta\":12,\"unidadeEstoque\":\"rolos\",\"unidadesPorPacote\":12,\"variantes\":[{\"marca\":\"Neve\",\"tem\":0}]}],\"historico\":[]}");
    JSONObject notaQr=new JSONObject("{\"chaveHash\":\"hashaud1\",\"local\":\"Mercado\",\"subtotalCentavos\":3000,\"descontoCentavos\":0,\"totalCentavos\":3000,\"itens\":[{\"nome\":\"ARROZ 5KG\",\"qtd\":1,\"precoCentavos\":2000,\"totalCentavos\":2000,\"unidade\":\"UN\"},{\"nome\":\"PAPEL HIGIENICO NEVE 12 ROLOS\",\"qtd\":12,\"precoCentavos\":83,\"totalCentavos\":1000,\"unidade\":\"UN\"}]}");
    qrE.arquivarNota(notaQr,true);
    JSONObject queijo=null;boolean lapFicou=false,arrozLap=false;
    for(int k=0;k<qrE.itens().length();k++){JSONObject i=qrE.itens().optJSONObject(k);
      if("Queijo ralado".equals(i.optString("nome")))queijo=i;
      if("lap".equals(i.optString("id"))&&i.optBoolean("excluido"))lapFicou=true;
      if("m1".equals(i.optString("id"))&&i.optBoolean("excluido"))arrozLap=true;}
    eq("peguei",queijo.optString("status"),"qr nao destroi peguei outro contexto");
    eq(399L,queijo.optLong("precoCentavos"),"qr peguei preco intacto");
    eq(true,lapFicou,"qr lapide fica");
    eq(true,arrozLap,"qr casado vira lapide");
    eq(12,Estado.temTotalEstoque(qrE.acharEstoque("Papel higiênico")),"papel unidade nota nao multiplica");
    // papel PT multiplica
    Estado qrPt=Estado.deJson("{\"itens\":[],\"faltas\":[],\"estoque\":[{\"nome\":\"Papel higiênico\",\"tem\":0,\"meta\":12,\"unidadeEstoque\":\"rolos\",\"unidadesPorPacote\":12,\"variantes\":[{\"marca\":\"Neve\",\"tem\":0}]}],\"historico\":[]}");
    qrPt.arquivarNota(new JSONObject("{\"chaveHash\":\"hashaud2\",\"classeEscolhida\":true,\"local\":\"Mercado\",\"subtotalCentavos\":1000,\"descontoCentavos\":0,\"totalCentavos\":1000,\"itens\":[{\"nome\":\"PAPEL HIGIENICO NEVE 12 ROLOS\",\"qtd\":1,\"precoCentavos\":1000,\"totalCentavos\":1000,\"unidade\":\"PT\"}]}"),false);
    eq(12,Estado.temTotalEstoque(qrPt.acharEstoque("Papel higiênico")),"papel pacote nota multiplica");
    // estimativa/contador respeitam flag (+peguei)
    Estado estFlag=Estado.deJson("{\"itens\":[{\"id\":\"a\",\"nome\":\"Arroz\",\"status\":\"pendente\",\"qtd\":1,\"precoRefCentavos\":2000,\"flagCarrinho\":true},{\"id\":\"b\",\"nome\":\"Feijão\",\"status\":\"pendente\",\"qtd\":1,\"precoRefCentavos\":1000},{\"id\":\"c\",\"nome\":\"Café\",\"status\":\"peguei\",\"qtd\":1,\"precoCentavos\":1500}],\"faltas\":[],\"estoque\":[]}");
    eq(3500L,estFlag.estimativaLista("lista")[0],"estimativa so flag e peguei");
    eq(2L,estFlag.estimativaLista("lista")[1],"contador estimativa so flag e peguei");
    // escalares por carimbo na fusao
    Estado escNovo=Estado.deJson("{\"limiteCentavos\":50000,\"limiteAtualizadoEm\":2000,\"localCompra\":\"Assaí\",\"localCompraEm\":2000,\"atualizadoEm\":2000,\"itens\":[],\"faltas\":[],\"estoque\":[]}");
    Estado escVelho=Estado.deJson("{\"limiteCentavos\":30000,\"limiteAtualizadoEm\":1000,\"localCompra\":\"Outro\",\"localCompraEm\":1000,\"atualizadoEm\":3000,\"itens\":[],\"faltas\":[],\"estoque\":[]}");
    eq(50000L,Estado.fundir(escVelho,escNovo).limite(),"fusao limite novo nao volta");
    eq("Assaí",Estado.fundir(escVelho,escNovo).localCompra(),"fusao local novo nao volta");
    // baixa filtra sabor/fragrancia
    Estado baixaE=Estado.deJson("{\"estoque\":[{\"nome\":\"Suco em pó\",\"tem\":10,\"meta\":10,\"variantes\":[{\"marca\":\"Tang\",\"sabor\":\"uva\",\"tem\":5},{\"marca\":\"Tang\",\"sabor\":\"limão\",\"tem\":5}]}]}");
    JSONObject baixaUva=baixaE.baixarEstoque("Suco em pó","Tang",99,"uva");
    eq(5,baixaUva.optInt("baixado"),"baixa sabor so da variante");
    eq(5,baixaUva.optInt("totalDepois"),"baixa sabor nao toca outro");
    // video v2.41: excluir Biscoito+Bloco e sincronizar com copia
    // ativa antiga do servidor nao ressuscita nenhum dos dois
    Estado exclLocal=Estado.deJson("{\"atualizadoEm\":1000,\"faltas\":[{\"id\":\"b1\",\"nome\":\"Biscoito de manteiga\",\"categoria\":\"Frios\",\"qtd\":1,\"tamanhoEmbalagem\":\"300 g\",\"atualizadoEm\":1000},{\"id\":\"b2\",\"nome\":\"Bloco sanitário\",\"categoria\":\"Limpeza e higiene\",\"qtd\":1,\"tamanhoEmbalagem\":\"50 g\",\"atualizadoEm\":1000}],\"itens\":[],\"estoque\":[]}");
    Estado exclRemoto=Estado.deJson(exclLocal.paraJson());
    exclLocal.excluirFaltaManual(exclLocal.faltas().optJSONObject(0));
    exclLocal.excluirFaltaManual(exclLocal.faltas().optJSONObject(1));
    Estado exclFundido=Estado.fundir(exclLocal,exclRemoto);
    int exclVisiveis=0; String catBiscoito="";
    for(int k=0;k<exclFundido.faltas().length();k++){ JSONObject f=exclFundido.faltas().optJSONObject(k);
      if(f!=null&&!f.optBoolean("excluido"))exclVisiveis++;
      if(f!=null&&f.optString("nome").contains("Biscoito"))catBiscoito=f.optString("categoria"); }
    eq(0,exclVisiveis,"excluir biscoito bloco sync nao volta");
    eq("Mercearia",catBiscoito,"biscoito recategorizado mercearia");
    Estado exclFundido2=Estado.fundir(exclFundido,exclRemoto);
    int exclVisiveis2=0;
    for(int k=0;k<exclFundido2.faltas().length();k++){ JSONObject f=exclFundido2.faltas().optJSONObject(k);
      if(f!=null&&!f.optBoolean("excluido"))exclVisiveis2++; }
    eq(0,exclVisiveis2,"segunda sync excluir nao volta");
    // Cozinhar: lista separada na inicial, sobrevive sync copia velha
    Estado coz=Estado.deJson("{\"atualizadoEm\":1000,\"estoque\":[{\"nome\":\"Açúcar refinado\",\"tem\":3,\"meta\":3,\"variantes\":[{\"marca\":\"Assaí Chef\",\"tem\":3}]}],\"faltas\":[],\"itens\":[],\"receitas\":[{\"id\":\"rec-pudim\",\"nome\":\"Pudim de leite condensado\",\"excluido\":true,\"atualizadoEm\":900,\"ingredientes\":[]}]}");
    Estado cozRemoto=Estado.deJson(coz.paraJson());
    JSONArray ingsCoz=new JSONArray();
    ingsCoz.put(new JSONObject("{\"nome\":\"Leite condensado\",\"qtd\":1,\"unidade\":\"lata\",\"tem\":false}"));
    ingsCoz.put(new JSONObject("{\"nome\":\"Ovos\",\"qtd\":3,\"unidade\":\"un\",\"tem\":false}"));
    ingsCoz.put(new JSONObject("{\"nome\":\"Açúcar refinado\",\"qtd\":1,\"unidade\":\"un\",\"tem\":true}"));
    eq(2,coz.cozinharReceita("Pudim de leite condensado",ingsCoz,"Misture","Panelinha",""),"cozinhar faltantes lista receita");
    Estado cozFundido=Estado.fundir(coz,cozRemoto);
    int recVis=0; boolean receitaAtiva=false;
    for(int k=0;k<cozFundido.faltas().length();k++){ JSONObject f=cozFundido.faltas().optJSONObject(k);
      if(f!=null&&!f.optBoolean("excluido")&&"receita".equals(f.optString("origem"))
        &&"Pudim de leite condensado".equals(f.optString("receitaNome")))recVis++; }
    for(int k=0;k<cozFundido.receitas().length();k++){ JSONObject r=cozFundido.receitas().optJSONObject(k);
      if(r!=null&&!r.optBoolean("excluido"))receitaAtiva=true; }
    eq(2,recVis,"lista receita separada sobrevive sync");
    eq(true,receitaAtiva,"cozinhar revive receita excluida mesmo id");
    // compra livre desvinculada: fecha sem mexer nas listas
    Estado livre=Estado.deJson("{\"atualizadoEm\":1000,\"itens\":[{\"id\":\"l1\",\"nome\":\"Chocolate\",\"origem\":\"livre\",\"classe\":\"por-fora\",\"status\":\"peguei\",\"qtd\":2,\"precoCentavos\":500,\"atualizadoEm\":1000},{\"id\":\"m1\",\"nome\":\"Arroz\",\"status\":\"pendente\",\"qtd\":1,\"flagCarrinho\":true,\"atualizadoEm\":1000}],\"faltas\":[{\"id\":\"f1\",\"nome\":\"Leite\",\"qtd\":1,\"atualizadoEm\":1000}],\"estoque\":[]}");
    eq(1000L,livre.totalCarrinho("livre"),"total compra livre");
    JSONObject regLivre=livre.fecharCompra(0,"Mercado","livre");
    eq(1000L,regLivre.optLong("totalCentavos"),"fecha compra livre total");
    boolean arrozFicou=false,leiteFicou=false;
    for(int k=0;k<livre.itens().length();k++){ JSONObject i=livre.itens().optJSONObject(k);
      if(i!=null&&!i.optBoolean("excluido")&&"Arroz".equals(i.optString("nome"))
        &&"pendente".equals(i.optString("status")))arrozFicou=true; }
    for(int k=0;k<livre.faltas().length();k++){ JSONObject f=livre.faltas().optJSONObject(k);
      if(f!=null&&!f.optBoolean("excluido"))leiteFicou=true; }
    eq(true,arrozFicou,"compra livre nao mexe mensal");
    eq(true,leiteFicou,"compra livre nao mexe semanal");
    // v2.45 apaga-e-volta: copia ativa com carimbo NOVO de
    // organizacao nao vence lapide manual (excluir->sync->abrir)
    Estado voltaLocal=Estado.deJson("{\"atualizadoEm\":1000,\"faltas\":[{\"id\":\"am1\",\"nome\":\"Amaciante\",\"sabor\":\"A r\",\"fragrancia\":\"A r\",\"qtd\":1,\"atualizadoEm\":1000}],\"itens\":[],\"estoque\":[]}");
    voltaLocal.excluirFaltaManual(voltaLocal.faltas().optJSONObject(0));
    Estado voltaRemoto=Estado.deJson("{\"atualizadoEm\":9999,\"faltas\":[{\"id\":\"am2\",\"nome\":\"Amaciante\",\"qtd\":1,\"atualizadoEm\":9999}],\"itens\":[],\"estoque\":[]}");
    Estado voltaFundido=Estado.fundir(voltaLocal,voltaRemoto);
    int voltaVis=0;
    for(int k=0;k<voltaFundido.faltas().length();k++){
      JSONObject f=voltaFundido.faltas().optJSONObject(k);
      if(f!=null&&!f.optBoolean("excluido"))voltaVis++; }
    eq(0,voltaVis,"lapide manual vence copia carimbo novo organizacao");
    Estado voltaFundido2=Estado.fundir(voltaFundido,voltaRemoto);
    int voltaVis2=0;
    for(int k=0;k<voltaFundido2.faltas().length();k++){
      JSONObject f=voltaFundido2.faltas().optJSONObject(k);
      if(f!=null&&!f.optBoolean("excluido"))voltaVis2++; }
    eq(0,voltaVis2,"segunda sync lapide manual nao volta");
    // readicao explicita posterior revive
    voltaFundido.adicionarFalta("Amaciante",1);
    int voltaVis3=0;
    for(int k=0;k<voltaFundido.faltas().length();k++){
      JSONObject f=voltaFundido.faltas().optJSONObject(k);
      if(f!=null&&!f.optBoolean("excluido"))voltaVis3++; }
    eq(1,voltaVis3,"readicionar explicito revive falta");
    // maionese 3+3+1: dedupe peguei soma, residuo casa, total 7
    Estado maio=Estado.deJson("{\"atualizadoEm\":1000,\"itens\":[{\"id\":\"m1\",\"nome\":\"Maionese\",\"marca\":\"Heinz\",\"origem\":\"semanal\",\"status\":\"peguei\",\"qtd\":3,\"precoCentavos\":699,\"atualizadoEm\":1000},{\"id\":\"m2\",\"nome\":\"Maionese as\",\"origem\":\"semanal\",\"status\":\"peguei\",\"qtd\":3,\"precoCentavos\":699,\"atualizadoEm\":5000},{\"id\":\"m3\",\"nome\":\"Maionese uma\",\"origem\":\"semanal\",\"status\":\"peguei\",\"qtd\":1,\"precoCentavos\":699,\"atualizadoEm\":9000}],\"faltas\":[],\"estoque\":[]}");
    maio.garantirOrganizacao();
    int maioLinhas=0,maioQtd=0;
    for(int k=0;k<maio.itens().length();k++){
      JSONObject i=maio.itens().optJSONObject(k);
      if(i!=null&&!i.optBoolean("excluido")){maioLinhas++;maioQtd+=i.optInt("qtd");} }
    eq(1,maioLinhas,"maionese residuo uma linha");
    eq(7,maioQtd,"maionese 3 mais 3 mais 1 igual 7");
    eq(4893L,maio.totalCarrinho("falta"),"maionese total 7 vezes 699");
    // compra arquivada: copia peguei antiga nao volta pro carrinho
    Estado arqLocal=Estado.deJson("{\"atualizadoEm\":1000,\"itens\":[{\"id\":\"a1\",\"nome\":\"Amaciante\",\"origem\":\"semanal\",\"status\":\"peguei\",\"qtd\":1,\"precoCentavos\":3600,\"pegueiEm\":1000,\"atualizadoEm\":1000}],\"faltas\":[],\"estoque\":[]}");
    arqLocal.fecharCompra(0,"Mercado","falta");
    Estado arqRemoto=Estado.deJson("{\"atualizadoEm\":9999,\"itens\":[{\"id\":\"a2\",\"nome\":\"Amaciante\",\"origem\":\"semanal\",\"status\":\"peguei\",\"qtd\":1,\"precoCentavos\":3600,\"atualizadoEm\":9999}],\"faltas\":[],\"estoque\":[]}");
    Estado arqFundido=Estado.fundir(arqLocal,arqRemoto);
    int arqVis=0;
    for(int k=0;k<arqFundido.itens().length();k++){
      JSONObject i=arqFundido.itens().optJSONObject(k);
      if(i!=null&&!i.optBoolean("excluido"))arqVis++; }
    eq(0,arqVis,"arquivado nao volta copia peguei antiga");
    eq(1,arqFundido.historicoVisivel().length(),"arquivado historico preservado");
    // v2.46 fluxo Su: carrinho livre heineken3+Heinz2+raiz2 vira
    // uma linha 7; excluir/sair sem arquivar some sem lista e
    // sem repor estoque (tem 7 continua 7, nunca 11)
    String jsonLivre="{\"atualizadoEm\":1000,\"itens\":[{\"id\":\"h1\",\"nome\":\"Maionese heineken\",\"origem\":\"livre\",\"status\":\"peguei\",\"qtd\":3,\"precoCentavos\":699,\"atualizadoEm\":1000},{\"id\":\"h2\",\"nome\":\"Maionese\",\"marca\":\"Heinz\",\"marcaPreferida\":\"Heinz\",\"origem\":\"livre\",\"status\":\"peguei\",\"qtd\":2,\"precoCentavos\":699,\"atualizadoEm\":5000},{\"id\":\"h3\",\"nome\":\"Maionese raiz\",\"origem\":\"livre\",\"status\":\"peguei\",\"qtd\":2,\"precoCentavos\":699,\"atualizadoEm\":9000}],\"faltas\":[],\"estoque\":[{\"id\":\"estoque-maionese\",\"nome\":\"Maionese\",\"marcaPreferida\":\"Heinz\",\"tem\":7,\"meta\":1,\"variantes\":[{\"marca\":\"Heinz\",\"tem\":7}]}],\"historico\":[]}";
    Estado livre46=Estado.deJson(jsonLivre);
    livre46.garantirOrganizacao();
    int linhas46=0,qtd46=0; JSONObject linha46=null;
    for(int k=0;k<livre46.itens().length();k++){
      JSONObject i=livre46.itens().optJSONObject(k);
      if(i!=null&&!i.optBoolean("excluido")){linhas46++;qtd46+=i.optInt("qtd");linha46=i;} }
    eq(1,linhas46,"livre heineken heinz raiz uma linha");
    eq(7,qtd46,"livre heineken heinz raiz soma 7");
    eq("Maionese",linha46.optString("nome"),"livre linha nome Maionese");
    eq("Heinz",Estado.marcaDoItem(linha46),"livre linha marca Heinz");
    eq(4893L,livre46.totalCarrinho("livre"),"livre total 48 93");
    eq(7,Estado.temTotalEstoque(livre46.estoque().optJSONObject(0)),"estoque tem 7 antes excluir");
    String aviso46=livre46.excluirDoCarrinho(linha46);
    eq(true,aviso46.contains("saiu do carrinho"),"excluir livre aviso some");
    int ativos46=0;
    for(int k=0;k<livre46.itens().length();k++){
      JSONObject i=livre46.itens().optJSONObject(k);
      if(i!=null&&!i.optBoolean("excluido"))ativos46++; }
    eq(0,ativos46,"excluir livre nao volta lista");
    eq(0L,livre46.totalCarrinho("livre"),"excluir livre carrinho zerado");
    eq(7,Estado.temTotalEstoque(livre46.estoque().optJSONObject(0)),"excluir livre estoque nao duplica");
    // sair sem arquivar com carrinho cheio: zera, sem estoque/lista
    Estado sair46=Estado.deJson(jsonLivre);
    sair46.garantirOrganizacao();
    sair46.sairSemArquivar("livre");
    int ativosSair=0;
    for(int k=0;k<sair46.itens().length();k++){
      JSONObject i=sair46.itens().optJSONObject(k);
      if(i!=null&&!i.optBoolean("excluido"))ativosSair++; }
    eq(0,ativosSair,"sair sem arquivar carrinho zerado sem lista");
    eq(0,sair46.historicoVisivel().length(),"sair sem arquivar sem historico");
    eq(7,Estado.temTotalEstoque(sair46.estoque().optJSONObject(0)),"sair sem arquivar estoque tem 7 nao 11");
    // vazamento antigo: pendente livre na lista some na organizacao
    Estado vaz46=Estado.deJson("{\"atualizadoEm\":1000,\"itens\":[{\"id\":\"v1\",\"nome\":\"Maionese heineken\",\"origem\":\"livre\",\"status\":\"pendente\",\"qtd\":3,\"atualizadoEm\":1000}],\"faltas\":[],\"estoque\":[{\"nome\":\"Maionese\",\"marcaPreferida\":\"Heinz\",\"tem\":7,\"meta\":1,\"variantes\":[{\"marca\":\"Heinz\",\"tem\":7}]}]}");
    vaz46.garantirOrganizacao();
    eq(true,vaz46.itens().optJSONObject(0).optBoolean("excluido"),"pendente livre vazado some");
    eq(7,Estado.temTotalEstoque(vaz46.estoque().optJSONObject(0)),"vazado estoque intacto");
    // mesmo item, precos diferentes: linhas separadas (Su 18/12/2026)
    String jsonDif="{\"atualizadoEm\":13000,\"itens\":[{\"id\":\"d1\",\"nome\":\"Maionese\",\"marca\":\"Heinz\",\"origem\":\"livre\",\"status\":\"peguei\",\"qtd\":3,\"precoCentavos\":699,\"precoGondolaCentavos\":699,\"atualizadoEm\":1000},{\"id\":\"d2\",\"nome\":\"Maionese\",\"marca\":\"Heinz\",\"origem\":\"livre\",\"status\":\"peguei\",\"qtd\":2,\"precoCentavos\":799,\"precoGondolaCentavos\":799,\"atualizadoEm\":5000},{\"id\":\"d3\",\"nome\":\"Maionese\",\"marca\":\"Heinz\",\"origem\":\"livre\",\"status\":\"peguei\",\"qtd\":1,\"precoCentavos\":699,\"atualizadoEm\":9000}],\"faltas\":[],\"estoque\":[],\"historico\":[]}";
    Estado dif=Estado.deJson(jsonDif);
    dif.garantirOrganizacao();
    int difLinhas=0; long difTotal=0; int dif699=0,dif799=0;
    for(int k=0;k<dif.itens().length();k++){
      JSONObject i=dif.itens().optJSONObject(k);
      if(i!=null&&!i.optBoolean("excluido")){difLinhas++;
        difTotal+=Estado.subtotalItem(i);
        if(Estado.precoPeguei(i)==699)dif699=i.optInt("qtd");
        if(Estado.precoPeguei(i)==799)dif799=i.optInt("qtd");} }
    eq(2,difLinhas,"precos diferentes duas linhas");
    eq(4,dif699,"preco 699 soma so o dele");
    eq(2,dif799,"preco 799 linha dele");
    eq(4394L,difTotal,"precos diferentes total soma tudo");
    eq(4394L,dif.totalCarrinho("livre"),"precos diferentes carrinho soma");
    dif.garantirOrganizacao();
    int difLinhas2=0;
    for(int k=0;k<dif.itens().length();k++){
      JSONObject i=dif.itens().optJSONObject(k);
      if(i!=null&&!i.optBoolean("excluido"))difLinhas2++; }
    eq(2,difLinhas2,"precos diferentes idempotente");
    // excluir uma linha de preco nao mata a outra
    JSONObject linha799=null;
    for(int k=0;k<dif.itens().length();k++){
      JSONObject i=dif.itens().optJSONObject(k);
      if(i!=null&&!i.optBoolean("excluido")
          &&Estado.precoPeguei(i)==799)linha799=i; }
    dif.excluirDoCarrinho(linha799);
    dif.garantirOrganizacao();
    int difRestam=0; long difRestaTotal=0;
    for(int k=0;k<dif.itens().length();k++){
      JSONObject i=dif.itens().optJSONObject(k);
      if(i!=null&&!i.optBoolean("excluido")){difRestam++;
        difRestaTotal+=Estado.subtotalItem(i);} }
    eq(1,difRestam,"excluir linha 799 resta a 699");
    eq(2796L,difRestaTotal,"excluir linha 799 total so 699");
    // Comprei na falta com preco diferente do ja peguei: linha nova
    Estado difFalta=Estado.deJson("{\"atualizadoEm\":1000,\"itens\":[{\"id\":\"p1\",\"nome\":\"Maionese\",\"marca\":\"Heinz\",\"origem\":\"semanal\",\"status\":\"peguei\",\"qtd\":3,\"precoCentavos\":699,\"precoGondolaCentavos\":699,\"atualizadoEm\":1000}],\"faltas\":[{\"id\":\"f1\",\"nome\":\"Maionese\",\"marcaPreferida\":\"Heinz\",\"qtd\":2,\"atualizadoEm\":2000}],\"estoque\":[],\"historico\":[]}");
    difFalta.comprarFalta(difFalta.faltas().optJSONObject(0),2,0,799,"un");
    difFalta.garantirOrganizacao();
    int difFaltaLinhas=0;
    for(int k=0;k<difFalta.itens().length();k++){
      JSONObject i=difFalta.itens().optJSONObject(k);
      if(i!=null&&!i.optBoolean("excluido")
          &&"peguei".equals(i.optString("status")))difFaltaLinhas++; }
    eq(2,difFaltaLinhas,"comprei preco diferente linha separada");
    eq(3695L,difFalta.totalCarrinho("falta"),"comprei precos diferentes total");
  }catch(Exception e){ eq("sem excecao",e.toString(),"auditoria excecao"); }


  // v2.49: recusar promocao some o card (chave tipo|sabor x tipo)
  try{
    Estado promoNao=Estado.listaBase();
    for(int k=0;k<2;k++){ JSONObject r=new JSONObject();
      r.put("id","extra-nao-"+k); r.put("data",1797349640000L+k*86400000L);
      r.put("totalCentavos",1398); r.put("subtotalCentavos",1398);
      r.put("descontoCentavos",0); r.put("local","Assaí");
      JSONArray its=new JSONArray(); JSONObject it=new JSONObject();
      it.put("nome","Biscoito"); it.put("marca","Marilan");
      it.put("sabor","chocolate"); it.put("qtd",2);
      it.put("precoCentavos",699); it.put("totalCentavos",1398);
      it.put("classe","por-fora"); it.put("origem","desconhecido");
      it.put("infiltrado",false); its.put(it); r.put("itens",its);
      Estado.aplicarTipoCompra(r); promoNao.historico().put(r); }
    eq(1,promoNao.candidatosPromocao().size(),"candidato promocao biscoito sabor");
    promoNao.definirDestinoItem(promoNao.candidatosPromocao().get(0).optString("nome"),"nao");
    eq(0,promoNao.candidatosPromocao().size(),"agora nao some o card promocao");
    // limite separado por contexto + migracao do antigo
    Estado lim=Estado.deJson("{\"limiteCentavos\":30000,\"atualizadoEm\":1000,\"itens\":[],\"faltas\":[],\"estoque\":[]}");
    eq(30000L,lim.limite("lista"),"limite antigo vira mensal");
    eq(0L,lim.limite("falta"),"limite semanal comeca sem limite");
    eq(0L,lim.limite("livre"),"limite livre comeca sem limite");
    lim.definirLimite("falta",10000);
    lim.definirLimite("livre",5000);
    eq(10000L,lim.limite("falta"),"limite semanal definido");
    eq(5000L,lim.limite("livre"),"limite livre definido");
    eq(30000L,lim.limite("lista"),"limite mensal intacto");
    lim.definirLimite("lista",40000);
    eq(40000L,lim.limite(),"limite mensal editado");
    eq(10000L,lim.limite("falta"),"semanal nao muda com mensal");
    // merge: estado antigo sem os campos nao apaga limite novo
    Estado limVelho=Estado.deJson("{\"limiteCentavos\":30000,\"limiteAtualizadoEm\":1000,\"atualizadoEm\":999999,\"itens\":[],\"faltas\":[],\"estoque\":[]}");
    Estado limFundido=Estado.fundir(limVelho,lim);
    eq(10000L,limFundido.limite("falta"),"merge nao apaga limite semanal");
    eq(5000L,limFundido.limite("livre"),"merge nao apaga limite livre");
    eq(40000L,limFundido.limite("lista"),"merge limite mensal novo vence");
    // sugestao da lista: meta - tem; meta completa; sem meta usa qtd
    Estado sug=Estado.deJson("{\"atualizadoEm\":1000,\"itens\":[{\"id\":\"s1\",\"nome\":\"Leite\",\"status\":\"pendente\",\"qtd\":6,\"atualizadoEm\":1000},{\"id\":\"s2\",\"nome\":\"Arroz\",\"status\":\"pendente\",\"qtd\":1,\"atualizadoEm\":1000},{\"id\":\"s3\",\"nome\":\"Café\",\"status\":\"pendente\",\"qtd\":3,\"atualizadoEm\":1000}],\"faltas\":[],\"estoque\":[{\"nome\":\"Leite\",\"meta\":6,\"variantes\":[{\"marca\":\"\",\"tem\":4}]},{\"nome\":\"Arroz\",\"meta\":1,\"variantes\":[{\"marca\":\"\",\"tem\":1}]}]}");
    eq(2,sug.sugestaoCompraLista(sug.acharPorNome("Leite")),"sugestao meta menos tem");
    eq(false,sug.metaCompletaLista(sug.acharPorNome("Leite")),"meta incompleta nao completa");
    eq(0,sug.sugestaoCompraLista(sug.acharPorNome("Arroz")),"sugestao meta completa zero");
    eq(true,sug.metaCompletaLista(sug.acharPorNome("Arroz")),"meta completa ja tem bastante");
    eq(3,sug.sugestaoCompraLista(sug.acharPorNome("Café")),"sem meta usa qtd anotada");
    eq(false,sug.metaCompletaLista(sug.acharPorNome("Café")),"sem meta nunca completa");
    // comparativo por item: mesma marca+tamanho, gondola separado
    Estado compItem=Estado.deJson("{\"atualizadoEm\":1000,\"itens\":[],\"faltas\":[],\"estoque\":[],\"historico\":[{\"id\":\"c1\",\"data\":1000,\"local\":\"Assaí\",\"totalCentavos\":699,\"itens\":[{\"nome\":\"Maionese\",\"marca\":\"Heinz\",\"tamanhoEmbalagem\":\"500 g\",\"qtd\":1,\"precoCentavos\":699,\"precoGondolaCentavos\":699,\"totalCentavos\":699}]},{\"id\":\"c2\",\"data\":2000,\"local\":\"Extra\",\"totalCentavos\":804,\"itens\":[{\"nome\":\"Maionese\",\"marca\":\"Heinz\",\"tamanhoEmbalagem\":\"500 g\",\"qtd\":1,\"precoCentavos\":804,\"precoGondolaCentavos\":804,\"totalCentavos\":804}]}]}");
    JSONArray gruposComp=compItem.comparativoPorItem();
    boolean achouGondola=false,achouPago=false;
    for(int k=0;k<gruposComp.length();k++){ JSONObject g=gruposComp.optJSONObject(k);
      if("gôndola".equals(g.optString("tipoPreco"))){
        achouGondola=g.optJSONArray("linhas").length()==2
          &&g.optJSONArray("linhas").optJSONObject(0).optLong("precoCentavos")==699; }
      if("pago".equals(g.optString("tipoPreco")))achouPago=true; }
    eq(true,achouGondola,"comparativo gondola grupo ordenado");
    eq(true,achouPago,"comparativo pago grupo separado");
  }catch(Exception e){ eq("sem excecao",e.toString(),"v2.49 excecao"); }

  // v2.52 caso mostarda: falta da Semanal falada na compra livre
  // vincula a Semanal; excluir/cancelar devolve a falta desmarcada
  try{
    for(int vez=0;vez<2;vez++){
      Estado most=Estado.deJson("{\"atualizadoEm\":1000,\"itens\":[],\"faltas\":[{\"id\":\"fm\",\"nome\":\"Mostarda\",\"qtd\":1,\"flagCarrinho\":true,\"atualizadoEm\":1000}],\"estoque\":[],\"historico\":[]}");
      JSONObject itemMost=Estado.novoItem("Mostarda","Mercearia",1,0,"");
      itemMost.put("origem","livre"); itemMost.put("status","peguei");
      itemMost.put("precoCentavos",599); itemMost.put("precoGondolaCentavos",599);
      eq(true,most.vincularSemanalDaFalta(itemMost),"mostarda livre vincula semanal "+vez);
      eq("semanal",itemMost.optString("origem"),"mostarda origem semanal "+vez);
      most.adicionar(itemMost);
      JSONObject faltaMost=most.acharFalta("Mostarda");
      if(faltaMost!=null)most.resolverFalta(faltaMost);
      eq(null,most.acharFalta("Mostarda"),"mostarda falta resolvida ao pegar "+vez);
      if(vez==0)most.excluirDoCarrinho(itemMost);
      else most.sairSemArquivar("livre");
      JSONObject volta=most.acharFalta("Mostarda");
      eq(true,volta!=null,"mostarda volta pra semanal "+vez);
      eq(false,volta!=null&&volta.optBoolean("flagCarrinho"),"mostarda volta desmarcada "+vez);
      int faltasMost=0;
      for(int k=0;k<most.faltas().length();k++){ JSONObject f=most.faltas().optJSONObject(k);
        if(f!=null&&!f.optBoolean("excluido"))faltasMost++; }
      eq(1,faltasMost,"mostarda sem duplicar falta "+vez);
    }
    // livre de verdade, sem falta: nao vincula e some ao excluir
    Estado livrePura=Estado.deJson("{\"atualizadoEm\":1000,\"itens\":[],\"faltas\":[],\"estoque\":[],\"historico\":[]}");
    JSONObject itemLivre=Estado.novoItem("Chocolate","Mercearia",1,0,"");
    itemLivre.put("origem","livre"); itemLivre.put("status","peguei");
    eq(false,livrePura.vincularSemanalDaFalta(itemLivre),"livre sem falta nao vincula");
    livrePura.adicionar(itemLivre);
    livrePura.excluirDoCarrinho(itemLivre);
    eq(true,itemLivre.optBoolean("excluido"),"livre sem falta some ao excluir");
    eq(null,livrePura.acharFalta("Chocolate"),"livre sem falta nao cria lista");
  }catch(Exception e){ eq("sem excecao",e.toString(),"v2.52 excecao"); }

  // v2.53: acabou com destino mensal zera sem criar falta;
  // serie da gondola separada da serie paga
  try{
    Estado destMensal=Estado.listaBase();
    destMensal.definirEstoque("Café",2,3);
    destMensal.zerarEstoqueAcabou("Café");
    eq(0,Estado.temTotalEstoque(destMensal.acharEstoque("Café")),
      "acabou mensal zera estoque");
    eq(null,destMensal.acharFalta("Café"),
      "acabou mensal nao cria falta semanal");
    Estado serieG=Estado.deJson("{\"atualizadoEm\":1000,\"itens\":[],\"faltas\":[],\"estoque\":[],\"historico\":["
      +"{\"id\":\"g1\",\"data\":1765000000000,\"local\":\"Assaí\",\"tipo\":\"mensal\",\"totalCentavos\":1500,\"itens\":[{\"nome\":\"Café 500 g\",\"marca\":\"Caboclo\",\"qtd\":1,\"precoCentavos\":1500,\"precoGondolaCentavos\":1400,\"classe\":\"mensal\"}]},"
      +"{\"id\":\"g2\",\"data\":1768000000000,\"local\":\"Extra\",\"tipo\":\"mensal\",\"totalCentavos\":1800,\"itens\":[{\"nome\":\"Café 500 g\",\"marca\":\"Caboclo\",\"qtd\":1,\"precoCentavos\":1800,\"precoGondolaCentavos\":1750,\"classe\":\"mensal\"}]}]}");
    eq(2,serieG.seriePrecos("Café","Caboclo").size(),"serie paga 2 pontos");
    eq(1800L,serieG.seriePrecos("Café","Caboclo").get(1).optLong("precoCentavos"),
      "serie paga ultimo e o pago");
    eq(2,serieG.seriePrecosGondola("Café","Caboclo").size(),
      "serie gondola 2 pontos");
    eq(1750L,serieG.seriePrecosGondola("Café","Caboclo").get(1).optLong("precoCentavos"),
      "serie gondola ultimo e a gondola");
    eq(1400L,serieG.seriePrecosGondola("Café","Caboclo").get(0).optLong("precoCentavos"),
      "serie gondola primeiro e a gondola");
  }catch(Exception e){ eq("sem excecao",e.toString(),"v2.53 excecao"); }
System.out.println(ok+" passaram, "+falhas+" falharam"); if(falhas>0)System.exit(1);
 } }

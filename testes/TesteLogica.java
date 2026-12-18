import com.mercadodasu.app.Logica; import com.mercadodasu.app.Logica.Comando;
public class TesteLogica{ static int ok=0,falhas=0;
 static void eq(Object esp,Object obt,String nome){ if(String.valueOf(esp).equals(String.valueOf(obt))){ok++;}else{falhas++;System.out.println("FALHOU "+nome+": esperado="+esp+" obtido="+obt);} }
 public static void main(String[] a){
  Comando c;
  c=Logica.interpretar("Muse, 3 pacotes de café por 15 reais cada");
  eq("PEGUEI",c.tipo,"exemplo tipo"); eq("Café",c.nome,"exemplo nome"); eq(3,c.qtd,"exemplo qtd");
  eq(1500L,c.precoUnit,"exemplo unit"); eq(4500L,c.subtotal(),"exemplo subtotal"); eq("pacote",c.unidade,"exemplo unidade");
  // ordem livre (teste de voz da Su 18/12/2026): quantidade depois do
  // preco e "uma unidade" depois da marca valem igual a ordem classica
  c=Logica.interpretar("maionese heinz por 6,99 peguei 3 unidades");
  eq("PEGUEI",c.tipo,"voz ordem1 tipo"); eq("Maionese",c.nome,"voz ordem1 nome");
  eq("Heinz",c.marca,"voz ordem1 marca"); eq(3,c.qtd,"voz ordem1 qtd");
  eq(699L,c.precoUnit,"voz ordem1 preco"); eq(2097L,c.subtotal(),"voz ordem1 subtotal");
  c=Logica.interpretar("3 unidades de maionese heinz por 6,99 cada");
  eq("Maionese",c.nome,"voz ordem2 nome"); eq("Heinz",c.marca,"voz ordem2 marca");
  eq(3,c.qtd,"voz ordem2 qtd"); eq(699L,c.precoUnit,"voz ordem2 preco");
  c=Logica.interpretar("maionese heinz uma unidade por 6,99");
  eq("Maionese",c.nome,"voz ordem3 nome"); eq("Heinz",c.marca,"voz ordem3 marca");
  eq(1,c.qtd,"voz ordem3 qtd"); eq(699L,c.precoUnit,"voz ordem3 preco");
  c=Logica.interpretar("maionese heinz tres unidades por 6,99 cada");
  eq(3,c.qtd,"voz ordem4 qtd extenso"); eq("Heinz",c.marca,"voz ordem4 marca");
  c=Logica.interpretar("peguei maionese heinz por 6,99, 3 unidades");
  eq(3,c.qtd,"voz ordem5 qtd cauda"); eq("Heinz",c.marca,"voz ordem5 marca");
  c=Logica.interpretar("Muse, peguei 2 arroz por 21 e 29");
  eq("Arroz",c.nome,"arroz nome"); eq(2,c.qtd,"arroz qtd"); eq(2129L,c.precoUnit,"arroz unit"); eq(4258L,c.subtotal(),"arroz subtotal");
  c=Logica.interpretar("Muse, um sabão em pó, 20,99");
  eq("Sabão em pó",c.nome,"sabao nome"); eq(1,c.qtd,"sabao qtd"); eq(2099L,c.precoUnit,"sabao preco");
  c=Logica.interpretar("Muse, 3 feijão a 7,49 cada");
  eq("Feijão",c.nome,"feijao nome"); eq(749L,c.precoUnit,"feijao unit"); eq(2247L,c.subtotal(),"feijao subtotal");
  c=Logica.interpretar("Muse, 3 café por 45 no total");
  eq(4500L,c.total,"total"); eq(4500L,c.subtotal(),"total subtotal");
  c=Logica.interpretar("Muse, meio quilo de mussarela, 49,90 o quilo");
  eq(true,c.porPeso,"mussarela peso flag"); eq(500,c.pesoGramas,"mussarela gramas"); eq(4990L,c.precoKg,"mussarela kg"); eq(2495L,c.subtotal(),"mussarela subtotal"); eq("Mussarela",c.nome,"mussarela nome");
  c=Logica.interpretar("Muse, 800 gramas de carne a 39,90 o quilo");
  eq(800,c.pesoGramas,"carne gramas"); eq(3192L,c.subtotal(),"carne subtotal"); eq("Carne",c.nome,"carne nome");
  c=Logica.interpretar("Muse, infiltrado: um requeijão por 14,90");
  eq(true,c.infiltrado,"infiltrado flag"); eq("Requeijão",c.nome,"infiltrado nome"); eq(1490L,c.precoUnit,"infiltrado preco");
  c=Logica.interpretar("Muse, não tem café"); eq("FALTANTE",c.tipo,"faltante tipo"); eq("Café",c.nome,"faltante nome");
  c=Logica.interpretar("deixa o café pra próxima"); eq("FALTANTE",c.tipo,"deixa tipo"); eq("Café",c.nome,"deixa nome");
  c=Logica.interpretar("dois arroz"); eq("ADICIONAR",c.tipo,"dois arroz tipo"); eq(2,c.qtd,"dois arroz qtd"); eq("Arroz",c.nome,"dois arroz nome");
  c=Logica.interpretar("três feijão"); eq(3,c.qtd,"tres qtd");
  c=Logica.interpretar("Muse, arroz por vinte e um reais e vinte e nove centavos");
  eq(2129L,c.precoUnit,"extenso preco"); eq("Arroz",c.nome,"extenso nome");
  // dinheiro
  eq("R$ 45,00",Logica.fmt(4500),"fmt"); eq("R$ 44,04",Logica.fmt(4404),"fmt virgula carrinho"); eq("15,00",Logica.mascaraCentavos("1500"),"mascara 1500 vira 15,00"); eq("1.500,00",Logica.mascaraCentavos("150000"),"mascara 150000 vira 1.500,00"); eq("0,05",Logica.mascaraCentavos("5"),"mascara 5 centavos"); eq("",Logica.mascaraCentavos(""),"mascara vazia"); eq("R$ 1.234,56",Logica.fmt(123456),"fmt milhar ponto decimal virgula"); eq("R$ 0,05",Logica.fmt(5),"fmt5");
  eq(2099L,Logica.parsePrecoDigitado("20,99"),"parse digitado"); eq(1500L,Logica.parsePrecoDigitado("15"),"parse 15");
  // teclado decimal da Su nao tem virgula: ponto vale decimal
  eq(160L,Logica.parsePrecoDigitado("1.60"),"parse 1.60 ponto decimal");
  eq(160L,Logica.parsePrecoDigitado("1,60"),"parse 1,60 virgula decimal");
  eq(160L,Logica.parsePrecoDigitado("1.6"),"parse 1.6");
  eq(490L,Logica.parsePrecoDigitado("4.90"),"parse desconto nov 4.90");
  eq(1198L,Logica.parsePrecoDigitado("11.98"),"parse desconto dez 11.98");
  eq(123456L,Logica.parsePrecoDigitado("1.234,56"),"parse milhar br");
  eq(123456L,Logica.parsePrecoDigitado("1,234.56"),"parse milhar ponto decimal");
  eq(123400L,Logica.parsePrecoDigitado("1.234"),"parse milhar sem centavos");
  eq(160L,Logica.parsePrecoDigitado("R$ 1.60"),"parse com R$ e ponto");
  eq("Molho de tomate · Predilecta",Logica.nomeLimpoNota("M tom predilect 300g"),"nota molho nome limpo");
  eq("Óleo de soja · Soya",Logica.nomeLimpoNota("Ol sj soya pet 900ml"),"nota oleo nome limpo");
  eq(25624L,Logica.faltamLimite(30000,4376),"limite faltam"); eq(-1000L,Logica.faltamLimite(30000,31000),"limite passou");
  eq(true,Logica.mesmoItem("Café","cafe"),"mesmo item"); eq(true,Logica.mesmoItem("Sabão em pó","sabao"),"mesmo item 2");
  eq("Limpeza e higiene",Logica.categoriaSugerida("detergente"),"categoria limpeza");
  eq("Frios",Logica.categoriaSugerida("mussarela"),"categoria frios");
  // fronteira de palavra: "maca" dentro de "macarrao" nao e hortifruti
  eq("Mercearia",Logica.categoriaSugerida("macarrão parafuso"),"categoria macarrao mercearia");
  eq("Hortifruti",Logica.categoriaSugerida("maçã"),"categoria maca hortifruti");
  eq("Robinson Crusoe",Logica.extrairMarca("atum sólido robinson crusoe")[1],"marca robinson crusoe");
  eq("Atum",Logica.extrairMarca("atum sólido robinson crusoe")[0],"atum canonico sem marca no nome");

  // falta em casa por voz
  c=Logica.interpretar("Muse, acabou o café"); eq("FALTA_CASA",c.tipo,"acabou tipo"); eq("Café",c.nome,"acabou nome");
  c=Logica.interpretar("Muse, falta detergente em casa"); eq("FALTA_CASA",c.tipo,"falta tipo"); eq("Detergente",c.nome,"falta nome");
  c=Logica.interpretar("anota aí: acabou o açúcar"); eq("FALTA_CASA",c.tipo,"anota ai tipo"); eq("Açúcar",c.nome,"anota ai nome");
  c=Logica.interpretar("tá faltando sabão em pó"); eq("FALTA_CASA",c.tipo,"faltando tipo"); eq("Sabão em pó",c.nome,"faltando nome");
  c=Logica.interpretar("Muse, falta 2 pacotes de café"); eq("FALTA_CASA",c.tipo,"falta qtd tipo"); eq(2,c.qtd,"falta qtd"); eq("Café",c.nome,"falta qtd nome");
  eq(5,Logica.qtdAoJogar(3,2),"jogar falta soma sem duplicar");
  // limite por voz + recalculo
  c=Logica.interpretar("Muse, meu limite agora é 400 reais"); eq("LIMITE",c.tipo,"limite tipo"); eq(40000L,c.total,"limite 400");
  c=Logica.interpretar("aumenta meu limite pra 350"); eq("LIMITE",c.tipo,"limite2 tipo"); eq(35000L,c.total,"limite 350");
  eq(35624L,Logica.faltamLimite(40000,4376),"limite 400 carrinho 43,76 faltam 356,24");
  eq(-376L,Logica.faltamLimite(4000,4376),"limite abaixo do carrinho passou");

  // comparacao de valores
  eq(-389L,Logica.variacaoCentavos(1500,1889),"variacao caiu centavos");
  eq(389L,Logica.variacaoCentavos(2278,1889),"variacao subiu centavos");
  eq("-20.6",String.valueOf(Logica.variacaoPercentual(1500,1889)),"variacao percentual");
  eq(true,Logica.textoComparacao("Café",1500,1889).contains("caiu R$ 3,89"),"texto caiu");
  eq(true,Logica.textoComparacao("Café",2278,1889).contains("subiu R$ 3,89"),"texto subiu");
  eq("",Logica.textoComparacao("Café",1500,0),"sem referencia sem comparacao");
  c=Logica.interpretar("mercado Assaí"); eq("MERCADO",c.tipo,"mercado tipo"); eq("Assaí",c.nome,"mercado nome");
  // local da compra por voz (nao anota item)
  c=Logica.interpretar("Muse, compra no Assaí"); eq("MERCADO",c.tipo,"local compra no tipo"); eq("Assaí",c.nome,"local compra no nome");
  c=Logica.interpretar("Muse, local da compra: Atacadão"); eq("MERCADO",c.tipo,"local da compra tipo"); eq("Atacadão",c.nome,"local da compra nome");
  c=Logica.interpretar("local da compra é o assai"); eq("Assaí",c.nome,"local assai acento");
  c=Logica.interpretar("Muse, estou no atacadao"); eq("MERCADO",c.tipo,"estou no tipo"); eq("Atacadão",c.nome,"estou no nome");
  c=Logica.interpretar("compra na feira"); eq("Feira",c.nome,"compra na feira");
  c=Logica.interpretar("Muse, compra no mercadinho do bairro"); eq("Mercadinho do bairro",c.nome,"mercadinho do bairro");
  eq("Local da compra: Assaí",c.resumo().replace("Mercadinho do bairro","Assaí"),"resumo local");
  // frase de item nao vira local
  c=Logica.interpretar("Muse, 3 pacotes de café por 15 reais cada"); eq("PEGUEI",c.tipo,"item nao vira local");
  // historico por mes (somas puras)
  eq(35624L,Logica.faltamLimite(40000,4376),"mes/limite reconfere");
  // QR do cupom: chave, casamento nota x lista, receita por voz
  String chaveTeste="352612"+"0".repeat(37);
  int somaDv=0,pesoDv=2;
  for(int i=42;i>=0;i--){somaDv+=(chaveTeste.charAt(i)-'0')*pesoDv;pesoDv=pesoDv==9?2:pesoDv+1;}
  int restoDv=somaDv%11; chaveTeste+=String.valueOf(restoDv==0||restoDv==1?0:11-restoDv);
  eq(chaveTeste,Logica.extrairChave("https://www.nfce.fazenda.sp.gov.br/x?p="+chaveTeste+"|3|1"),"extrair chave da URL do QR");
  eq(chaveTeste,Logica.extrairChave(chaveTeste.replaceAll("(.{4})","$1 ")),"extrair chave digitada com espacos");
  eq(true,Logica.chaveValida(chaveTeste),"chave valida");
  eq(false,Logica.chaveValida(chaveTeste.substring(0,43)+"0"),"chave dv errado");
  // OCR da chave impressa: grupos de 4, confusoes, DV manda
  eq(chaveTeste,Logica.extrairChaveOcr("CHAVE DE ACESSO\n"
    +chaveTeste.replaceAll("(.{4})","$1 ")),"ocr chave agrupada");
  eq(chaveTeste,Logica.extrairChaveOcr(
    chaveTeste.replace('0','O').replaceAll("(.{4})","$1 ")),
    "ocr O vira 0");
  eq("",Logica.extrairChaveOcr("total 123,45 itens 33"),
    "ocr sem chave nao inventa");
  eq("",Logica.extrairChaveOcr(""),"ocr vazio");
  eq(true,Logica.chaveAgrupada(chaveTeste).startsWith("3526 1200"),
    "chave agrupada p/ conferir");
  // OCR do cupom: "Desconto no item N" lido no aparelho, sem Muse
  java.util.List<long[]> descOcr=Logica.extrairDescontosCupomOcr(
    "002 MAC CAMIL 500G 11,96\nDesconto no item 2 - 2,00\n"
    +"007 M TOM PREDILECTA 15,90\nDesconto no item 7 - 1,40\n"
    +"Desconto no item 2 - 2,00\nDescontos R$: 11,98\nTotal 324,65");
  eq(2,descOcr.size(),"ocr descontos dedupe sobreposicao");
  eq(2L,descOcr.get(0)[0],"ocr desconto item 2 numero");
  eq(200L,descOcr.get(0)[1],"ocr desconto item 2 valor");
  eq(7L,descOcr.get(1)[0],"ocr desconto item 7 numero");
  eq(140L,descOcr.get(1)[1],"ocr desconto item 7 valor");
  eq(0,Logica.extrairDescontosCupomOcr(
    "Descontos R$: 11,98\nTotal 324,65").size(),
    "ocr desconto total sem item nao rateia");
  eq(0,Logica.extrairDescontosCupomOcr("").size(),"ocr cupom vazio");
  eq(true,Logica.casaComLista("FEIJAO CARIOCA 1KG","Feijão"),"nota feijao casa lista");
  eq(true,Logica.casaComLista("CAFE TORRADO 500G","Café"),"nota cafe casa lista");
  eq(true,Logica.casaComLista("SUCO GUARANA 1L","Suco de guaraná"),"nota suco casa lista");
  eq(false,Logica.casaComLista("REQUEIJAO CREMOSO 200G","Café"),"requeijao nao casa cafe");
  eq(false,Logica.casaComLista("CENOURA KG","Arroz"),"cenoura infiltrada nao casa arroz");
  c=Logica.interpretar("Muse, quero fazer bife à parmegiana");
  eq("RECEITA",c.tipo,"receita tipo"); eq(true,c.nome.toLowerCase().contains("parmegiana"),"receita nome");
  c=Logica.interpretar("Muse, tenho 3 creme de leite");
  eq("ESTOQUE",c.tipo,"estoque tipo"); eq(3,c.qtd,"estoque qtd");
  eq(true,c.nome.toLowerCase().contains("creme"),"estoque nome");
  c=Logica.interpretar("tenho oito molho de tomate");
  eq("ESTOQUE",c.tipo,"estoque extenso tipo"); eq(8,c.qtd,"estoque extenso qtd");
  c=Logica.interpretar("Muse, meta do molho é 10");
  eq("META",c.tipo,"meta tipo"); eq(10,c.qtd,"meta qtd");
  c=Logica.interpretar("meta de creme de leite 6"); eq("META",c.tipo,"meta de tipo"); eq(6,c.qtd,"meta de qtd");
  c=Logica.interpretar("acabou o leite do Rafa"); eq("FALTA_CASA",c.tipo,"falta leite rafa");
  c=Logica.interpretar("meu limite agora é 400"); eq("LIMITE",c.tipo,"limite 400 tipo"); eq(40000L,c.total,"limite 400 valor");
  c=Logica.interpretar("nao tem detergente"); eq("FALTANTE",c.tipo,"nao tem detergente");
  c=Logica.interpretar("3 pacotes de cafe por 15 cada");
  eq("PEGUEI",c.tipo,"sem acento tipo"); eq(1500L,c.precoUnit,"por 15 cada");
  c=Logica.interpretar("tres pacotes de cafe por quinze reais cada");
  eq(3,c.qtd,"extenso qtd cafe"); eq(1500L,c.precoUnit,"extenso preco cafe");
  // permissões: nada de caixinha na abertura, escolha gravada não re-pergunta
  eq(false,Logica.mostrarPermissaoNaAbertura(null,false,34),"abertura sem escolha nao pergunta");
  eq(false,Logica.mostrarPermissaoNaAbertura("nao",false,34),"abertura escolha nao gravada");
  eq(false,Logica.mostrarPermissaoNaAbertura("sim",false,34),"abertura escolha sim gravada");
  eq(false,Logica.mostrarPermissaoNaAbertura(null,true,34),"abertura com permissao nao mostra");
  eq("ligado",Logica.estadoAvisoDia30(null,true,34),"aviso com permissao ligado");
  eq("ligado",Logica.estadoAvisoDia30("sim",true,34),"aviso sim+permissao ligado");
  eq("desligado",Logica.estadoAvisoDia30("nao",true,34),"aviso nao gravado desligado");
  eq("desligado",Logica.estadoAvisoDia30("nao",false,34),"aviso nao sem permissao desligado");
  eq("ligar",Logica.estadoAvisoDia30(null,false,34),"aviso sem escolha falta ligar no estoque");
  eq("ligar",Logica.estadoAvisoDia30("negado",false,34),"aviso negado falta ligar no estoque");
  eq("ligado",Logica.estadoAvisoDia30(null,false,32),"aviso android antigo nao precisa permissao");
  eq("escutar",Logica.acaoMicrofone(true,false,false),"mic com permissao escuta");
  eq("pedir",Logica.acaoMicrofone(false,false,false),"mic primeira vez pede");
  eq("pedir",Logica.acaoMicrofone(false,true,true),"mic negado uma vez pede de novo no toque");
  eq("configuracoes",Logica.acaoMicrofone(false,true,false),"mic negado de vez vai pras configuracoes");
  eq("pedir",Logica.acaoNotificacao(false,false,false,34),"notificacao primeira vez pede no estoque");
  eq("configuracoes",Logica.acaoNotificacao(false,true,false,34),"notificacao negada de vez configuracoes");
  eq("ligado",Logica.acaoNotificacao(true,true,false,34),"notificacao com permissao ligado");
  // padrao de nome: 1a maiuscula, resto como ela escreveu
  eq("Atum",Logica.nomePadrao("atum"),"padrao atum");
  eq("Óleo composto",Logica.nomePadrao("óleo composto"),"padrao oleo composto");
  eq("Óleo",Logica.nomePadrao("oleo"),"padrao oleo ganha acento");
  eq("Açúcar",Logica.nomePadrao("açúcar"),"padrao acucar");
  eq("Sazón nordeste",Logica.nomePadrao("Sazón nordeste"),"padrao sazon mantem");
  eq("Tang limão",Logica.nomePadrao("tang limão"),"padrao marca tang");
  eq("Suco de guaraná",Logica.nomePadrao("suco de guaraná"),"padrao suco guarana");
  eq("Bolacha do Rafa",Logica.nomePadrao("bolacha do Rafa"),"padrao nome proprio meio");
  eq("Café",Logica.nomePadrao("  café  "),"padrao espacos");
  eq("",Logica.nomePadrao(""),"padrao vazio");
  // desempenho ao toque (v1.48): cache de nome/marca/nota nao pode
  // mudar resultado nem vazar alteracao de quem recebeu o array
  eq("Óleo",Logica.nomePadrao("oleo"),"cache nome segunda vez igual");
  eq("Assaí Chef",Logica.marcaPadrao("assai chef"),"cache marca igual");
  eq("Assaí Chef",Logica.marcaPadrao("assai chef"),"cache marca segunda vez");
  String[] nota1=Logica.itemMarcaDaNota("CAFE CABOC 500G");
  eq("Café",nota1[0],"cache nota item"); eq("Caboclo",nota1[1],"cache nota marca");
  nota1[0]="ESTAGUEI";
  eq("Café",Logica.itemMarcaDaNota("CAFE CABOC 500G")[0],
    "cache nota devolve copia, alteracao nao vaza");
  eq("Feijão carioca 1kg",Logica.nomeBonitoNota("FEIJAO CARIOCA 1KG"),"nota caixa alta padrao");
  eq(true,Logica.mesmoItem("atum","Atum"),"atum = Atum mesmo item");
  // modo compras: frases dela no mercado
  c=Logica.interpretar("cheguei no mercado, vamos fazer compras");
  eq("MODO_COMPRAS",c.tipo,"cheguei no mercado");
  c=Logica.interpretar("Muse, cheguei no mercado");
  eq("MODO_COMPRAS",c.tipo,"muse cheguei no mercado");
  c=Logica.interpretar("terminei as compras");
  eq("FIM_COMPRAS",c.tipo,"terminei as compras");
  c=Logica.interpretar("comprei 3 café por 15 cada");
  eq("PEGUEI",c.tipo,"comprei cafe tipo"); eq(3,c.qtd,"comprei cafe qtd");
  eq(1500L,c.precoUnit,"comprei cafe preco"); eq(4500L,c.subtotal(),"comprei cafe soma");
  c=Logica.interpretar("comprei o arroz por 21,29");
  eq("PEGUEI",c.tipo,"comprei arroz tipo"); eq("Arroz",c.nome,"comprei arroz nome");
  eq(2129L,c.precoUnit,"comprei arroz preco");
  c=Logica.interpretar("peguei 2 leite, 4,49 cada");
  eq(2,c.qtd,"peguei leite qtd"); eq(449L,c.precoUnit,"peguei leite preco");
  eq(898L,c.subtotal(),"peguei leite soma 2x4,49");
  c=Logica.interpretar("comprei 2 leite por 8,98 no total");
  eq(898L,c.total,"total falado leite"); eq(898L,c.subtotal(),"total falado soma");
  c=Logica.interpretar("não tem detergente");
  eq("FALTANTE",c.tipo,"modo nao tem detergente");
  // MARCA: voz com/sem marca (oscilacao por item+marca)
  c=Logica.interpretar("comprei 3 café Caboclo por 15 cada");
  eq("PEGUEI",c.tipo,"marca cafe tipo"); eq("Café",c.nome,"marca cafe nome");
  eq("Caboclo",c.marca,"marca cafe caboclo"); eq(1500L,c.precoUnit,"marca cafe preco");
  eq("3× Café · Caboclo — R$ 15,00 cada = R$ 45,00",c.resumo(),"marca resumo");
  c=Logica.interpretar("Muse, peguei o molho Predilecta por 1,59");
  eq("Molho de tomate",c.nome,"marca molho nome"); eq("Predilecta",c.marca,"marca molho predilecta");
  eq(159L,c.precoUnit,"marca molho preco");
  c=Logica.interpretar("comprei 3 café por 15 cada");
  eq("Café",c.nome,"sem marca nome"); eq("",c.marca,"sem marca vazia");
  c=Logica.interpretar("comprei café Pilão por 17,90");
  eq("Pilão",c.marca,"marca pilao acento");
  c=Logica.interpretar("comprei óleo composto Dom Pedro por 8,99");
  eq("Óleo composto",c.nome,"marca dom pedro nome"); eq("Dom Pedro",c.marca,"marca dom pedro");
  c=Logica.interpretar("comprei café marca Melitta por 16,50");
  eq("Café",c.nome,"marca explicita nome"); eq("Melitta",c.marca,"marca explicita melitta");
  c=Logica.interpretar("marca Caboclo");
  eq("MARCA",c.tipo,"resposta marca tipo"); eq("Caboclo",c.marca,"resposta marca valor");
  c=Logica.interpretar("Muse, acabou o café Caboclo");
  eq("FALTA_CASA",c.tipo,"falta com marca tipo"); eq("Caboclo",c.marca,"falta com marca");
  c=Logica.interpretar("tenho 3 café Caboclo");
  eq("ESTOQUE",c.tipo,"estoque com marca tipo"); eq("Café",c.nome,"estoque marca nome");
  eq("Caboclo",c.marca,"estoque marca valor");
  c=Logica.interpretar("comprei 3 Tang limão por 0,94 cada");
  eq("Tang limão",c.nome,"tang nao vira marca no comeco"); eq("",c.marca,"tang marca vazia");
  eq("Café · Caboclo",Logica.nomeComMarca("cafe","caboclo"),"nome com marca");
  eq("Tang limão",Logica.nomeComMarca("Tang limão","Tang"),"sem duplicar marca no nome");
  eq("cafe|caboclo",Logica.chaveReferencia("Café","Caboclo"),"chave referencia marca");
  eq("cafe",Logica.chaveReferencia("Café",""),"chave referencia sem marca");
  // QR: item+marca da descricao da nota
  eq("Café",Logica.itemMarcaDaNota("CAFE CABOC POUCH 500")[0],"nota cafe item");
  eq("Caboclo",Logica.itemMarcaDaNota("CAFE CABOC POUCH 500")[1],"nota cafe marca");
  eq("Macarrão",Logica.itemMarcaDaNota("MAC CAMIL 500G PARAF")[0],"nota macarrao item");
  eq("Camil",Logica.itemMarcaDaNota("MAC CAMIL 500G PARAF")[1],"nota macarrao marca");
  eq("Predilecta",Logica.itemMarcaDaNota("M TOM PREDILECT 300G")[1],"nota molho marca");
  eq("Downy",Logica.itemMarcaDaNota("AMAC DOWNY 1,2L BAUN")[1],"nota amaciante marca");
  eq("Heinz",Logica.itemMarcaDaNota("MAIONE HEINZ SC 190G")[1],"nota maionese marca");
  eq("Vigor",Logica.itemMarcaDaNota("REQ VIGOR 400G TRAD")[1],"nota requeijao marca");
  eq("Assaí Chef",Logica.itemMarcaDaNota("ARROZ ASSAI CHEF 5kg")[1],"nota arroz marca");
  eq("Yoki",Logica.itemMarcaDaNota("FUBA MIM YOKI 1kg")[1],"nota fuba marca");
  eq("Dom Pedro",Logica.itemMarcaDaNota("OL MISTO D PEDRO 500")[1],"nota oleo composto marca");
  eq("",Logica.itemMarcaDaNota("CENOURA kg")[1],"nota cenoura sem marca inventada");
  eq("",Logica.itemMarcaDaNota("LV RO PO TIX 1,6kg P")[1],"nota sabao truncado sem inventar");
  eq("Sabão em pó",Logica.itemMarcaDaNota("LV RO PO TIX 1,6kg P")[0],"nota sabao item");
  // push-to-talk: segurar ouve, soltar anota, toque curto ensina o gesto
  eq("ouvir",Logica.acaoAoApertar(true,false,false),"ptt apertar com permissao ouve");
  eq("pedir",Logica.acaoAoApertar(false,false,false),"ptt apertar sem permissao pede");
  eq("configuracoes",Logica.acaoAoApertar(false,true,false),"ptt negado de vez vai p/ configuracoes");
  eq("travar",Logica.acaoAoSoltar(200,false),"toque curto trava gravacao");
  eq("0:07",Logica.tempoGravacao(7000),"tempo gravacao"); eq("1:05",Logica.tempoGravacao(65000),"tempo gravacao min");
  eq("processar",Logica.acaoAoSoltar(200,true),"ptt curto mas ouviu algo processa");
  eq("processar",Logica.acaoAoSoltar(2500,false),"ptt segurou falando processa");
  eq("continuar",Logica.acaoErroPushToTalk(7,true,false),"ptt silencio segurando continua");
  eq("continuar",Logica.acaoErroPushToTalk(6,true,false),"ptt timeout segurando continua");
  eq("continuar",Logica.acaoErroPushToTalk(8,true,true),"ptt ocupado segurando continua");
  eq("processar_parcial",Logica.acaoErroPushToTalk(7,false,true),"ptt soltou com parcial aproveita");
  eq("nao_entendi",Logica.acaoErroPushToTalk(7,false,false),"ptt soltou sem nada nao entendeu");
  eq("permissao",Logica.acaoErroPushToTalk(9,true,false),"ptt erro permissao");
  eq("sem_internet",Logica.acaoErroPushToTalk(2,false,false),"ptt erro rede");
  eq("comprei 3 café Caboclo por 15 cada",
     Logica.juntarTrechos("comprei 3 café Caboclo","por 15 cada"),"ptt junta trechos");
  eq("comprei 3 café",Logica.juntarTrechos("comprei 3 café","3 café"),"ptt nao repete trecho");
  eq("acabou o leite",Logica.juntarTrechos("","acabou o leite"),"ptt primeiro trecho");
  eq("acabou o leite",Logica.juntarTrechos("acabou o leite",""),"ptt trecho vazio mantem");
  // microfone sem barulho: silencio/erro nao rearma em loop apitando
  eq(true,Logica.deveRearmarVoz(false,1),"voz ptt primeira pausa rearma");
  eq(true,Logica.deveRearmarVoz(false,5),"voz ptt pausas toleradas");
  eq(false,Logica.deveRearmarVoz(false,6),"voz ptt silencio demais para");
  eq(true,Logica.deveRearmarVoz(true,3),"voz maos livres tolera pouco");
  eq(false,Logica.deveRearmarVoz(true,4),"voz maos livres silencio desliga");
  eq(false,Logica.deveRearmarVoz(true,0),"voz sem falha nao rearma sozinho");
  eq(true,Logica.atrasoRearmeVoz(true,3)>Logica.atrasoRearmeVoz(true,1),
     "voz rearme espera cada vez mais");
  eq(true,Logica.atrasoRearmeVoz(false,1)>=450,
     "voz ptt nao rearma instantaneo apitando");
  
  // --- defeito QR 15/12: variantes + parser local + erro honesto ---
  String chaveQ="352612"+"0".repeat(37);
  // DV valido p/ teste
  { int soma=0,peso=2; for(int i=42;i>=0;i--){soma+=(chaveQ.charAt(i)-'0')*peso; peso=peso==9?2:peso+1;}
    int r=soma%11; chaveQ=chaveQ+(r==0||r==1?0:11-r); }
  String conteudoQ="https://www.nfce.fazenda.sp.gov.br/qrcode?p="+chaveQ+"|2|1|1|HASHXYZ";
  java.util.List<String> urlsQ=Logica.urlsConsultaQr(conteudoQ,chaveQ);
  // v1.20: URL ORIGINAL do QR primeiro, do jeito que veio impressa
  eq(conteudoQ,urlsQ.get(0),"java url original do QR e a primeira tentativa");
  eq(true,urlsQ.get(1).contains("%7C2%7C1%7C1%7CHASHXYZ"),
     "java urls preservam hash do QR");
  eq(true,urlsQ.stream().skip(1).noneMatch(u->u.contains("|")),
     "java variantes sem pipe cru");
  eq(urlsQ.size(),new java.util.HashSet<>(urlsQ).size(),"java urls sem duplicata");
  // chave digitada (sem URL): variantes com a chave, sem original
  java.util.List<String> urlsChave=Logica.urlsConsultaQr(chaveQ,chaveQ);
  eq(true,urlsChave.get(0).contains("ConsultaQRCode"),"java chave digitada variante");
  // Worker nunca para nota de SP (datacenter recusado, so queimava prazo)
  eq(false,Logica.deveTentarWorker(chaveQ),"java worker nao tenta nota SP");
  eq(true,Logica.deveTentarWorker("312612"+"0".repeat(38)),"java worker fora de SP");
  eq(45000,Logica.PRAZO_CONSULTA_QR_MS,"java prazo total qr 45s");
  eq(12000,Logica.TETO_TENTATIVA_QR_MS,"java teto tentativa qr 12s");
  // rotulo do diagnostico nunca expoe chave/parametros
  eq("URL original do QR",Logica.rotuloTentativaQr(conteudoQ,conteudoQ),
     "java rotulo original");
  eq(false,Logica.rotuloTentativaQr(urlsQ.get(1),conteudoQ).contains(chaveQ),
     "java rotulo sem chave");
  eq(false,Logica.rotuloTentativaQr(urlsQ.get(1),conteudoQ).contains("HASHXYZ"),
     "java rotulo sem hash");
  String diagQ=Logica.formatarDiagnosticoQr(java.util.Arrays.asList(
    new Logica.TentativaQr("URL original do QR",0,12000,"tempo esgotado na tentativa"),
    new Logica.TentativaQr("ConsultaQRCode (www.nfce, parâmetros originais)",
      403,800,"SEFAZ respondeu HTTP 403")));
  eq(true,diagQ.contains("1. URL original do QR — 12,0s"),"java diagnostico linha 1");
  eq(true,diagQ.contains("HTTP 403"),"java diagnostico http");
  eq(false,diagQ.contains(chaveQ),"java diagnostico sem chave");
  // prazo: contagem regressiva e teto por tentativa
  Logica.PrazoConsulta prazoQ=new Logica.PrazoConsulta(45000);
  eq(true,prazoQ.restanteSegundos()>=44&&prazoQ.restanteSegundos()<=45,
     "java prazo restante segundos");
  eq(12000,prazoQ.timeoutTentativaMs(12000),"java timeout tentativa teto");
  // leitura lenta (pinga sem parar) corta no teto da tentativa
  try{
    java.io.InputStream pinga=new java.io.InputStream(){
      public int read(){ try{Thread.sleep(50);}catch(Exception e){} return 'x'; }
      public int read(byte[] b,int o,int l){
        try{Thread.sleep(50);}catch(Exception e){} b[o]='x'; return 1; } };
    Logica.lerComPrazo(pinga,new Logica.PrazoConsulta(60000),3*1024*1024,300);
    eq("cortou","nao cortou","java leitura lenta corta no teto");
  }catch(java.io.IOException e){
    eq("tempo esgotado na tentativa",e.getMessage(),
       "java leitura lenta corta no teto"); }
  // cancelamento no meio da leitura interrompe na hora
  try{
    Logica.PrazoConsulta prazoCancela=new Logica.PrazoConsulta(60000);
    java.io.InputStream pinga2=new java.io.InputStream(){
      public int read(){ return 'x'; }
      public int read(byte[] b,int o,int l){
        prazoCancela.cancelado=true; b[o]='x'; return 1; } };
    Logica.lerComPrazo(pinga2,prazoCancela,3*1024*1024,60000);
    eq("cancelou","nao cancelou","java leitura cancelada interrompe");
  }catch(java.io.IOException e){
    eq("cancelado",e.getMessage(),"java leitura cancelada interrompe"); }
  eq("tempo esgotado na tentativa",
     Logica.classificarErroRede(new java.net.SocketTimeoutException()),
     "java erro rede timeout");
  eq("sem internet (DNS não respondeu)",
     Logica.classificarErroRede(new java.net.UnknownHostException()),
     "java erro rede dns");
  String htmlQ="<html><body><div id=\"u20\">MERCADO EXEMPLO LTDA</div>"
    +"<div>CNPJ: 00.000.000/0001-00</div><div>Emiss&atilde;o: 15/12/2026 10:00:00</div>"
    +"<table><tr><td>CAFE CABOC POUCH 500 Qtd.: 2 UN: UN Vl. Unit.: R$ 15,00</td>"
    +"<td>Vl. Total R$ 30,00</td></tr></table>"
    +"<div>Valor total da nota R$ 30,00</div><div>Valor a pagar R$ 30,00</div></body></html>";
  Logica.NotaQrInfo notaQ=Logica.parseNfceHtml(htmlQ);
  eq(1,notaQ.itens.size(),"java parser local acha item");
  eq(3000L,notaQ.totalCentavos,"java parser local total");
  eq("Caboclo",notaQ.itens.get(0).marca,"java parser local marca");
  eq("captcha",Logica.classificarHtmlSefaz("<html>captcha robo</html>",null),"java classifica captcha");
  eq(true,Logica.mensagemErroQr("desconhecido",false).contains("digita a chave"),
     "java erro honesto oferece chave");
  eq(false,Logica.mensagemErroQr("desconhecido",false).contains("antiga"),
     "java erro nao culpa nota antiga");
  // nomes crus da nota da Su (print v1.11) viram nome limpo + marca
  eq("Biscoito de manteiga · Marilan",Logica.nomeLimpoNota("Bisc marilan mantei"),"nota bisc limpo");
  eq("Neston vitaminas morango/pêssego/banana · Nestlé",Logica.nomeLimpoNota("Neston vit mor/pe/b"),"nota neston limpo");
  eq("Mini salgados mix de padaria",Logica.nomeLimpoNota("Mini salgados mix kg pad"),"nota salgados limpo");
  eq("Milho de pipoca argentino",Logica.nomeLimpoNota("Milho pipoca argent kg"),"nota milho limpo");
  eq("0,182 kg",Logica.fmtPesoKg(182),"peso 182g em kg");
  eq("0,439 kg",Logica.fmtPesoKg(439),"peso 439g em kg");
  // parser: mini salgados por peso mesmo com qtd 1 na nota
  String htmlPeso="<html><body><div id=\"u20\">MERCADO EXEMPLO LTDA</div>"
    +"<div>CNPJ: 00.000.000/0001-00</div><div>Emiss&atilde;o: 15/12/2026 10:00:00</div>"
    +"<table><tr><td>MINI SALGADOS MIX KG PAD Qtd.: 0,182 UN: KG Vl. Unit.: R$ 64,90</td>"
    +"<td>Vl. Total R$ 11,81</td></tr>"
    +"<tr><td>MILHO PIPOCA ARGENT KG Qtd.: 1 UN: KG Vl. Unit.: R$ 7,98</td>"
    +"<td>Vl. Total R$ 3,50</td></tr></table>"
    +"<div>Valor total da nota R$ 15,31</div><div>Valor a pagar R$ 15,31</div></body></html>";
  Logica.NotaQrInfo notaPeso=Logica.parseNfceHtml(htmlPeso);
  eq(2,notaPeso.itens.size(),"parser peso itens");
  eq(true,notaPeso.itens.get(0).porPeso,"salgados por peso");
  eq(182,notaPeso.itens.get(0).pesoGramas,"salgados 182g");
  eq(true,notaPeso.itens.get(1).porPeso,"milho por peso qtd 1");
  eq(439,notaPeso.itens.get(1).pesoGramas,"milho peso calculado total/kg");
  // desconto por item (cupom da Su: "Desconto no item 2 - 2,00")
  String htmlDesc="<html><body><div id=\"u20\">SENDAS DISTRIBUIDORA S/A</div>"
    +"<div>CNPJ: 00.000.000/0001-00</div><div>Emiss&atilde;o: 13/12/2026 10:44:46</div>"
    +"<table><tr><td>ARROZ ASSAI CHEF 5kg Qtd.: 1 UN: UN Vl. Unit.: 21,29</td>"
    +"<td>Vl. Total 21,29</td></tr>"
    +"<tr><td>MAC CAMIL 500G PARAF Qtd.: 4 UN: PC Vl. Unit.: 2,99</td>"
    +"<td>Vl. Total 11,96</td><td>Desconto no item 2 - 2,00</td></tr>"
    +"<tr><td>M TOM PREDILECT 300G Qtd.: 10 UN: UN Vl. Unit.: 1,59</td>"
    +"<td>Vl. Total 15,90</td></tr></table>"
    +"<div>Desconto no item 3 - 1,40</div>"
    +"<div>Valor total R$: 49,15</div><div>Descontos R$: 3,40</div>"
    +"<div>Valor a pagar R$: 45,75</div></body></html>";
  Logica.NotaQrInfo notaDesc=Logica.parseNfceHtml(htmlDesc);
  eq(3,notaDesc.itens.size(),"parser desconto itens");
  eq(200L,notaDesc.itens.get(1).descontoCentavos,"macarrao desconto discriminado 2,00");
  eq(1196L,notaDesc.itens.get(1).totalCentavos,"macarrao total cheio");
  eq(140L,notaDesc.itens.get(2).descontoCentavos,"molho desconto pelo numero do item");
  eq(0L,notaDesc.itens.get(0).descontoCentavos,"arroz sem desconto discriminado");
  // desconto total sem discriminar NAO rateia (decisao da Su): nenhum item
  // ganha desconto; os 3,40 ficam sem dono, so no total da nota
  String htmlSemDono=htmlDesc.replace("Desconto no item 2 - 2,00","")
    .replace("Desconto no item 3 - 1,40","");
  Logica.NotaQrInfo notaSemDono=Logica.parseNfceHtml(htmlSemDono);
  long somaDescSemDono=0;
  for(Logica.ItemNotaQr it:notaSemDono.itens)somaDescSemDono+=it.descontoCentavos;
  eq(0L,somaDescSemDono,"sem discriminacao nenhum item ganha desconto");
  eq(340L,notaSemDono.descontoCentavos,"desconto sem dono fica no total da nota");
  eq(2129L,notaSemDono.itens.get(0).totalCentavos,"preco do item intacto sem rateio");
  // desconto embutido no total da linha (total = pago)
  String htmlEmbutido="<html><body><div id=\"u20\">MERCADO LTDA</div>"
    +"<div>CNPJ: 00.000.000/0001-00</div><div>Emiss&atilde;o: 13/12/2026 10:44:46</div>"
    +"<table><tr><td>MAC CAMIL 500G Qtd.: 4 UN: PC Vl. Unit.: 2,99</td>"
    +"<td>Vl. Total 9,96</td></tr></table>"
    +"<div>Valor total R$: 11,96</div><div>Descontos R$: 2,00</div>"
    +"<div>Valor a pagar R$: 9,96</div></body></html>";
  Logica.NotaQrInfo notaEmb=Logica.parseNfceHtml(htmlEmbutido);
  eq(200L,notaEmb.itens.get(0).descontoCentavos,"desconto embutido inferido");
  eq(1196L,notaEmb.itens.get(0).totalCentavos,"embutido total volta ao cheio");
  // pagina-RESUMO real da SEFAZ-SP (ConsultaQRCode, 15/12/2026 cupom
  // do Assai): Vl. Total BRUTO por item, desconto SO no rodape, sem
  // discriminar de qual item e. Parser nao inventa: discriminado 0,
  // sem dono = desconto total. Unitario "6.599"/"10,9" tambem entra.
  String htmlResumo="<html><body><div id=\"u20\">SENDAS DISTRIBUIDORA S/A</div>"
    +"<div>CNPJ: 00.000.000/0001-00</div><div>Emiss&atilde;o: 13/12/2026 10:44:46</div>"
    +"<table id=\"tabResult\">"
    +"<tr id=\"Item + 1\"><td><span class=\"txtTit\">MAC CAMIL 500G PARAF</span>"
    +"<span class=\"RCod\">(Código: 7896024210111 )</span>"
    +"<span class=\"Rqtd\"><strong>Qtde.:</strong>4</span>"
    +"<span class=\"RUN\"><strong>UN:</strong> PC</span>"
    +"<span class=\"RvlUnit\"><strong>Vl. Unit.:</strong> 2,99</span></td>"
    +"<td class=\"txtRight noWrap\">Vl. Total 11,96</td></tr>"
    +"<tr id=\"Item + 2\"><td><span class=\"txtTit\">TV EXEMPLO 50</span>"
    +"<span class=\"RCod\">(Código: 111 )</span>"
    +"<span class=\"Rqtd\"><strong>Qtde.:</strong>1</span>"
    +"<span class=\"RUN\"><strong>UN:</strong> PC</span>"
    +"<span class=\"RvlUnit\"><strong>Vl. Unit.:</strong> 6.599</span></td>"
    +"<td class=\"txtRight noWrap\">Vl. Total 6.599,00</td></tr>"
    +"<tr id=\"Item + 3\"><td><span class=\"txtTit\">CHIP EXEMPLO</span>"
    +"<span class=\"RCod\">(Código: 222 )</span>"
    +"<span class=\"Rqtd\"><strong>Qtde.:</strong>1</span>"
    +"<span class=\"RUN\"><strong>UN:</strong> PC</span>"
    +"<span class=\"RvlUnit\"><strong>Vl. Unit.:</strong> 10,9</span></td>"
    +"<td class=\"txtRight noWrap\">Vl. Total 10,90</td></tr></table>"
    +"<div>Qtd. total de itens: 3</div>"
    +"<div>Valor total R$: 6.621,86</div><div>Descontos R$: 11,98</div>"
    +"<div>Valor a pagar R$: 6.609,88</div></body></html>";
  Logica.NotaQrInfo notaResumo=Logica.parseNfceHtml(htmlResumo);
  eq(3,notaResumo.itens.size(),"resumo SEFAZ itens (unitario 6.599 e 10,9)");
  eq(659900L,notaResumo.itens.get(1).precoCentavos,"resumo unitario sem centavos");
  eq(1090L,notaResumo.itens.get(2).precoCentavos,"resumo unitario 10,9");
  eq(1198L,notaResumo.descontoCentavos,"resumo desconto total rodape");
  eq(0L,notaResumo.descontoDiscriminadoCentavos,"resumo nao discrimina desconto");
  eq(1198L,notaResumo.descontoSemDonoCentavos,"resumo desconto todo sem dono");
  eq(0L,notaResumo.itens.get(0).descontoCentavos,"resumo macarrao sem desconto inventado");
  // linha de desconto em <tr> separada + formato detalhe "Valor do desconto"
  String htmlSep="<html><body><div id=\"u20\">MERCADO LTDA</div>"
    +"<div>CNPJ: 00.000.000/0001-00</div><div>Emiss&atilde;o: 13/12/2026 10:44:46</div>"
    +"<table><tr><td>MAC CAMIL 500G Qtd.: 4 UN: PC Vl. Unit.: 2,99</td>"
    +"<td>Vl. Total 11,96</td></tr>"
    +"<tr><td>Desconto no item - 2,00</td></tr>"
    +"<tr><td>M TOM PREDILECT 300G Qtd.: 10 UN: UN Vl. Unit.: 1,59</td>"
    +"<td>Vl. Total 15,90</td><td>Valor do desconto: 1,40</td></tr></table>"
    +"<div>Valor total R$: 27,86</div><div>Descontos R$: 3,40</div>"
    +"<div>Valor a pagar R$: 24,46</div></body></html>";
  Logica.NotaQrInfo notaSep=Logica.parseNfceHtml(htmlSep);
  eq(200L,notaSep.itens.get(0).descontoCentavos,"desconto tr separada gruda no item");
  eq(140L,notaSep.itens.get(1).descontoCentavos,"valor do desconto detalhe");
  eq(340L,notaSep.descontoDiscriminadoCentavos,"discriminado soma 3,40");
  eq(0L,notaSep.descontoSemDonoCentavos,"discriminado fecha sem dono");
  // embutido por peso + arredondamento nao vira desconto
  String htmlPesoDesc="<html><body><div id=\"u20\">MERCADO LTDA</div>"
    +"<div>CNPJ: 00.000.000/0001-00</div><div>Emiss&atilde;o: 13/12/2026 10:44:46</div>"
    +"<table><tr><td>CENOURA KG Qtd.: 0,500 UN: KG Vl. Unit.: 6,49</td>"
    +"<td>Vl. Total 2,53</td></tr>"
    +"<tr><td>MILHO PIPOCA KG Qtd.: 0,439 UN: KG Vl. Unit.: 7,98</td>"
    +"<td>Vl. Total 3,50</td></tr></table>"
    +"<div>Valor total R$: 6,75</div><div>Descontos R$: 0,72</div>"
    +"<div>Valor a pagar R$: 6,03</div></body></html>";
  Logica.NotaQrInfo notaPesoDesc=Logica.parseNfceHtml(htmlPesoDesc);
  eq(72L,notaPesoDesc.itens.get(0).descontoCentavos,"embutido por peso capturado");
  eq(0L,notaPesoDesc.itens.get(1).descontoCentavos,"arredondamento peso sem desconto falso");
  eq("Suco baunilha e limão",Logica.itemMarcaDaNota("REF MID BAUN/LIM")[0],"nota ref mid baun item");
  eq("Mid",Logica.itemMarcaDaNota("REF MID BAUN/LIM")[1],"nota ref mid baun marca");
  eq("Suco baunilha e limão",Logica.itemMarcaDaNota("REFRESCO MID BAUN/LIM 25G")[0],"nota refresco mid baun item");
  // consulta COMPLETA pelo QR (Su: "ele tem que ler o QR code e
  // identificar"): link de visualizacao detalhada na pagina-resumo e
  // seguido so no mesmo host da SEFAZ; link de fora nunca
  String urlResumo="https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p=3526%7C3%7C1";
  String htmlComAbas="<html><body><p><a href=\"javascript:consultaPorAbas('"
    +"//www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaPublica.aspx?chaveAcesso=3526&captcha=abc')\">"
    +"Visualização por Abas</a> | <a href=\"javascript:window.print()\">Imprimir</a></p></body></html>";
  eq("https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaPublica.aspx?chaveAcesso=3526&captcha=abc",
    Logica.extrairLinkConsultaDetalhada(htmlComAbas,urlResumo),
    "link consulta detalhada extraido");
  eq(null,Logica.extrairLinkConsultaDetalhada(
    "<a href=\"https://exemplo.com/consultaCompleta\">Consulta completa</a>",urlResumo),
    "link detalhado de fora da SEFAZ recusado");
  eq(null,Logica.extrairLinkConsultaDetalhada(htmlResumo,urlResumo),
    "resumo sem link detalhado devolve null");
  // descontos da consulta detalhada casam nos itens do resumo, com teto
  Logica.NotaQrInfo resumoDesc=Logica.parseNfceHtml(htmlResumo);
  String htmlDetalhado="<html><body><table>"
    +"<tr><td>MAC CAMIL 500G PARAF (Código: 7896024210111) Qtde.: 4 UN: PC Vl. Unit.: 2,99 Vl. Desconto: 2,00</td>"
    +"<td>Vl. Total 11,96</td></tr>"
    +"<tr><td>CHIP EXEMPLO (Código: 222) Qtde.: 1 UN: PC Vl. Unit.: 10,9 Valor do Desconto: 99,99</td>"
    +"<td>Vl. Total 10,90</td></tr></table>"
    +"<div>Valor total R$: 6.621,86</div><div>Descontos R$: 11,98</div>"
    +"<div>Valor a pagar R$: 6.609,88</div></body></html>";
  Logica.NotaQrInfo detalhadaDesc=Logica.parseNfceHtml(htmlDetalhado);
  long aplicadoDesc=Logica.aplicarDescontosDetalhados(resumoDesc,detalhadaDesc);
  eq(200L,resumoDesc.itens.get(0).descontoCentavos,"detalhada desconto macarrao casado");
  eq(998L,resumoDesc.itens.get(2).descontoCentavos,"detalhada desconto com teto no total");
  eq(1198L,aplicadoDesc,"detalhada fecha os 11,98");
  eq(0L,resumoDesc.descontoSemDonoCentavos,"detalhada sem dono zerado");
  // DANFE da consulta COMPLETA (print da Su v1.33): item em DUAS
  // linhas, um por unidade, "Vl. Total" antes da quantidade. O
  // parser so conhecia o resumo e achava ZERO itens; a vigia so
  // voltava com desconto discriminado e ela ficou presa na pagina.
  String htmlDanfe="<html><body>"
    +"<div>DOCUMENTO AUXILIAR DA NOTA FISCAL DE CONSUMIDOR ELETRÔNICA</div>"
    +"<div>SENDAS DISTRIBUIDORA S/A</div><div>CNPJ: 00.000.000/0001-00</div>"
    +"<table>"
    +"<tr><td>ARROZ ASSAI CHEF 5kg (Código: 1321777 )</td><td>Vl. Total</td></tr>"
    +"<tr><td>Qtde.:1 UN: Un Vl. Unit.: 21,29</td><td>21,29</td></tr>"
    +"<tr><td>MAC CAMIL 500G PARAF (Código: 1217842 )</td><td>Vl. Total</td></tr>"
    +"<tr><td>Qtde.:1 UN: PC Vl. Unit.: 2,99</td><td>2,99</td></tr>"
    +"<tr><td>MAC CAMIL 500G PARAF (Código: 1217842 )</td><td>Vl. Total</td></tr>"
    +"<tr><td>Qtde.:1 UN: PC Vl. Unit.: 2,99</td><td>2,99</td></tr>"
    +"<tr><td>MAC CAMIL 500G PARAF (Código: 1217842 )</td><td>Vl. Total</td></tr>"
    +"<tr><td>Qtde.:1 UN: PC Vl. Unit.: 2,99</td><td>2,99</td></tr>"
    +"<tr><td>MAC CAMIL 500G PARAF (Código: 1217842 )</td><td>Vl. Total</td></tr>"
    +"<tr><td>Qtde.:1 UN: PC Vl. Unit.: 2,99</td><td>2,99</td></tr>"
    +"<tr><td>M TOM PREDILECT 300G (Código: 555 )</td><td>Vl. Total</td></tr>"
    +"<tr><td>Qtde.:1 UN: Un Vl. Unit.: 1,59 Vl. Desconto: 0,70</td><td>1,59</td></tr>"
    +"<tr><td>M TOM PREDILECT 300G (Código: 555 )</td><td>Vl. Total</td></tr>"
    +"<tr><td>Qtde.:1 UN: Un Vl. Unit.: 1,59 Vl. Desconto: 0,70</td><td>1,59</td></tr>"
    +"</table><div>Qtd. total de itens: 7</div>"
    +"<div>Valor total R$: 36,43</div><div>Descontos R$: 3,40</div>"
    +"<div>Valor a pagar R$: 33,03</div>"
    +"<div>Número: 1 Série: 1 Emissão: 13/12/2026 10:44:46</div></body></html>";
  Logica.NotaQrInfo notaDanfe=Logica.parseNfceHtml(htmlDanfe);
  eq(3,notaDanfe.itens.size(),"danfe itens agrupados por unidade");
  eq(7,notaDanfe.qtdLinhas,"danfe linhas por unidade");
  eq(2129L,notaDanfe.itens.get(0).totalCentavos,"danfe arroz total");
  eq(4,notaDanfe.itens.get(1).qtd,"danfe macarrao 4 unidades agrupadas");
  eq(1196L,notaDanfe.itens.get(1).totalCentavos,"danfe macarrao total cheio");
  eq("1217842",notaDanfe.itens.get(1).codigo,"danfe macarrao codigo");
  eq(140L,notaDanfe.itens.get(2).descontoCentavos,"danfe desconto rotulado por unidade soma");
  eq(340L,notaDanfe.descontoCentavos,"danfe desconto total e o do rodape");
  eq(140L,notaDanfe.descontoDiscriminadoCentavos,"danfe discriminado parcial");
  eq(200L,notaDanfe.descontoSemDonoCentavos,"danfe restante sem dono, sem rateio");
  eq(true,Logica.ehPaginaNotaCompleta(htmlDanfe,notaDanfe),
     "danfe reconhecida como nota completa");
  // DANFE sem desconto discriminado: reconhece e volta do mesmo
  // jeito (honesto), nunca fica presa na pagina
  String htmlDanfeSem=htmlDanfe.replace(" Vl. Desconto: 0,70","");
  Logica.NotaQrInfo notaDanfeSem=Logica.parseNfceHtml(htmlDanfeSem);
  eq(0L,notaDanfeSem.descontoDiscriminadoCentavos,"danfe sem discriminar zero");
  eq(340L,notaDanfeSem.descontoSemDonoCentavos,"danfe sem discriminar tudo sem dono");
  eq(true,Logica.ehPaginaNotaCompleta(htmlDanfeSem,notaDanfeSem),
     "danfe sem desconto tambem volta pra conferencia");
  // formulario do codigo nunca conta como nota completa
  eq(false,Logica.ehPaginaNotaCompleta(
     "<html><body>Chave de Acesso: Digite os caracteres da imagem "
     +"ao lado: Consultar</body></html>",null),
     "formulario captcha nao e nota completa");
  // DANFE em divs (sem tr): nome, Vl. Total, quantidade
  String htmlDanfeDiv="<html><body>"
    +"<div>DOCUMENTO AUXILIAR DA NOTA FISCAL DE CONSUMIDOR ELETRÔNICA</div>"
    +"<div>MERCADO EXEMPLO LTDA</div><div>CNPJ: 00.000.000/0001-00</div>"
    +"<div>CAFE CABOC POUCH 500 (Código: 444 ) Vl. Total</div>"
    +"<div>Qtde.:2 UN: UN Vl. Unit.: 15,00 30,00</div>"
    +"<div>Qtd. total de itens: 1</div><div>Valor total R$: 30,00</div>"
    +"<div>Valor a pagar R$: 30,00</div></body></html>";
  Logica.NotaQrInfo notaDanfeDiv=Logica.parseNfceHtml(htmlDanfeDiv);
  eq(1,notaDanfeDiv.itens.size(),"danfe div item");
  eq(3000L,notaDanfeDiv.itens.get(0).totalCentavos,"danfe div total");
  eq(true,Logica.ehPaginaNotaCompleta(htmlDanfeDiv,notaDanfeDiv),
     "danfe div nota completa");
  // formulario da consulta publica por chave (captcha dentro do app)
  String htmlForm="<html><body><form method=\"post\" action=\"ConsultaPublica.aspx\" id=\"form1\">"
    +"<input type=\"hidden\" name=\"__VIEWSTATE\" value=\"abc123\" />"
    +"<input type=\"hidden\" name=\"__EVENTVALIDATION\" value=\"xyz\" />"
    +"<label>Chave de Acesso:</label>"
    +"<input name=\"ctl00$ContentPlaceHolder1$txtChaveAcesso\" type=\"text\" maxlength=\"44\" />"
    +"<img id=\"imgCaptcha\" src=\"../Captcha.aspx?guid=1\" alt=\"Código de segurança\" />"
    +"<input name=\"ctl00$ContentPlaceHolder1$txtCaptcha\" type=\"text\" />"
    +"<input type=\"submit\" name=\"ctl00$ContentPlaceHolder1$btnConsultar\" value=\"Consultar\" />"
    +"</form></body></html>";
  Logica.FormularioConsultaPublica formCp=Logica.parseFormularioConsultaPublica(
    htmlForm,"https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaPublica.aspx");
  eq(true,formCp.utilizavel(),"formulario consulta publica utilizavel");
  eq("ctl00$ContentPlaceHolder1$txtChaveAcesso",formCp.campoChave,"formulario campo chave");
  eq("ctl00$ContentPlaceHolder1$txtCaptcha",formCp.campoCaptcha,"formulario campo captcha");
  eq("abc123",formCp.campos.get("__VIEWSTATE"),"formulario viewstate guardado");
  eq("https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Captcha.aspx?guid=1",
    formCp.urlImagemCaptcha,"formulario imagem captcha absoluta");
  // print da Su v1.23: o app mostrou o selo "AAA APROVADO
  // ACESSIBILIDADE BRASIL" como codigo da imagem. O <form> ASP.NET
  // envolve a pagina inteira (cabecalho + rodape com selos): a
  // selecao tem que excluir selo/logo e escolher a img do captcha,
  // associada ao campo do codigo.
  String htmlSelo="<html><body><form method=\"post\" id=\"form1\" action=\"ConsultaPublica.aspx\">"
    +"<div id=\"cabecalho\"><img src=\"../Imagens/logo-fazenda.png\" alt=\"Secretaria da Fazenda\" /></div>"
    +"<input type=\"hidden\" name=\"__VIEWSTATE\" value=\"abc\" />"
    +"<label>Chave de Acesso:</label>"
    +"<input name=\"ctl00$ContentPlaceHolder1$txtChaveAcesso\" type=\"text\" maxlength=\"44\" />"
    +"<label>Digite o codigo da imagem:</label>"
    +"<img id=\"ctl00_ContentPlaceHolder1_imgCaptcha\" src=\"CaptchaImagem.aspx?guid=9f2\" width=\"180\" height=\"50\" alt=\"Imagem com o codigo de seguranca\" />"
    +"<input name=\"ctl00$ContentPlaceHolder1$txtCodigoImagem\" type=\"text\" />"
    +"<input type=\"submit\" name=\"btnConsultar\" value=\"Consultar\" />"
    +"<div id=\"rodape\">"
    +"<img src=\"../Imagens/selo-acessibilidade-aaa.png\" alt=\"AAA Aprovado Acessibilidade Brasil\" width=\"120\" height=\"60\" />"
    +"<img src=\"../Imagens/brasao-sp.png\" alt=\"Brasao do Estado\" />"
    +"</div></form></body></html>";
  Logica.FormularioConsultaPublica formSelo=Logica.parseFormularioConsultaPublica(
    htmlSelo,"https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaPublica.aspx");
  eq(true,formSelo.utilizavel(),"selo aaa: formulario utilizavel");
  eq("https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/CaptchaImagem.aspx?guid=9f2",
    formSelo.urlImagemCaptcha,"selo aaa: escolhe o captcha, nao o selo");
  eq(1,formSelo.candidatasImagemCaptcha.size(),
    "selo aaa: selo/logo/brasao fora das candidatas");
  // captcha sem pista no nome, mas colado no campo do codigo, vence
  // selo com "imagem" no alt (a armadilha do print)
  String htmlSemPista="<html><body><form method=\"post\" action=\"ConsultaPublica.aspx\">"
    +"<img src=\"../Imagens/acessibilidade.png\" alt=\"Imagem de acessibilidade AAA aprovado\" />"
    +"<input name=\"txtChave\" type=\"text\" maxlength=\"44\" />"
    +"<img src=\"GerarImagem.aspx?t=123\" width=\"160\" height=\"45\" />"
    +"<input name=\"txtCaptcha\" type=\"text\" />"
    +"</form></body></html>";
  Logica.FormularioConsultaPublica formSemPista=Logica.parseFormularioConsultaPublica(
    htmlSemPista,"https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaPublica.aspx");
  eq("https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/GerarImagem.aspx?t=123",
    formSemPista.urlImagemCaptcha,"captcha sem pista vence selo com imagem no alt");

  // nomes crus do video v1.24: Tang/Sazon normalizados com marca segura
  eq("Suco Tang guaraná",Logica.itemMarcaDaNota("REF TANG GUARANA 25G")[0],"nota ref tang guarana item");
  eq("Tang",Logica.itemMarcaDaNota("REF TANG GUARANA 25G")[1],"nota ref tang guarana marca");
  eq("Suco Tang uva",Logica.nomeLimpoNota("REF TANG UVA 25G"),"nota ref tang uva nome limpo");
  eq("Tempero Sazón nordeste",Logica.itemMarcaDaNota("SAZON NORDESTE 60G")[0],"nota sazon item");
  eq("Ajinomoto",Logica.itemMarcaDaNota("SAZON NORDESTE 60G")[1],"nota sazon marca ajinomoto");
  eq("Tempero Sazón nordeste · Ajinomoto",
    Logica.nomeLimpoNota("SAZON NORDESTE 60G"),"nota sazon nome com marca");
  // abertura da consulta completa: entradas oficiais em ordem, link do
  // resumo primeiro (v1.24: GET unico falhou sem causa)
  String htmlResumoLink="<html><body><a href=\"/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p=x\">QR</a>"
    +"<a href=\"ConsultaPublica.aspx\">Consulta pública pela chave</a></body></html>";
  java.util.List<String[]> entradas=Logica.urlsConsultaCompleta(htmlResumoLink,
    "https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p=x");
  eq("https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaPublica.aspx",
    entradas.get(0)[1],"consulta completa: link do resumo primeiro");
  eq("https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica",
    entradas.get(1)[1],"consulta completa: oficial /NFCeConsultaPublica");
  eq("https://www.nfce.fazenda.sp.gov.br/consulta",
    entradas.get(2)[1],"consulta completa: oficial /consulta");
  eq(true,entradas.size()>=4,"consulta completa: varias entradas");
  java.util.List<String[]> semResumo=Logica.urlsConsultaCompleta("","");
  eq("https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica",
    semResumo.get(0)[1],"consulta completa sem resumo comeca oficial");
  // formulario barrado/sem captcha: motivo diagnostico, nunca generico
  Logica.FormularioConsultaPublica formBarrado=
    Logica.parseFormularioConsultaPublica(
      "<html><body>Acesso negado</body></html>",
      "https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica");
  eq(false,formBarrado.utilizavel(),"formulario barrado nao utilizavel");
  eq(true,formBarrado.motivoNaoUtilizavel().contains("sem formulário"),
    "formulario barrado motivo diagnostico");
  Logica.FormularioConsultaPublica formSemImg=
    Logica.parseFormularioConsultaPublica(
      "<form><input name=\"txtChave\" maxlength=\"44\" />"
      +"<input name=\"txtCaptcha\" /></form>",
      "https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica");
  eq(true,formSemImg.motivoNaoUtilizavel().contains("sem a imagem"),
    "formulario sem imagem motivo diagnostico");
  // captcha com pouca pista nao pode derrubar a abertura (corte v1.24)
  Logica.FormularioConsultaPublica formPoucaPista=
    Logica.parseFormularioConsultaPublica(
      "<form><input name=\"txtChave\" maxlength=\"44\" />"
      +"<img src=\"../Imagens/selo-acessibilidade-aaa.png\" alt=\"AAA\" />"
      +"<img src=\"foto.png\" />"
      +"<input name=\"txtCaptcha\" /></form>",
      "https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaPublica.aspx");
  eq(true,formPoucaPista.utilizavel(),
    "captcha pouca pista ainda abre formulario");
  eq(true,formPoucaPista.urlImagemCaptcha.endsWith("foto.png"),
    "captcha pouca pista nao escolhe selo");
  // v1.29: diagnostico v1.26 HTTP 200 sem imagem do codigo —
  // extracao ampliada (iframe, base64, data-src, background,
  // input image, fora do form) + reCAPTCHA + estrutura segura
  String urlCp="https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaPublica.aspx";
  Logica.FormularioConsultaPublica formIframe=
    Logica.parseFormularioConsultaPublica(
      "<form><input name=\"txtChave\" maxlength=\"44\" />"
      +"<input name=\"txtCaptcha\" />"
      +"<iframe src=\"CaptchaFrame.aspx?guid=segredo\"></iframe></form>",
      urlCp);
  eq("https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/CaptchaFrame.aspx?guid=segredo",
    formIframe.urlIframeCaptcha,"captcha iframe detectado");
  eq(true,formIframe.resumoEstrutura.contains("iframes:"),
    "estrutura lista iframe");
  eq(false,formIframe.resumoEstrutura.contains("segredo"),
    "estrutura sem query/guid");
  Logica.FormularioConsultaPublica formB64=
    Logica.parseFormularioConsultaPublica(
      "<form><input name=\"txtChave\" maxlength=\"44\" />"
      +"<img id=\"imgCaptcha\" src=\"data:image/png;base64,iVBORw0KGgo=\" />"
      +"<input name=\"txtCaptcha\" /></form>",urlCp);
  eq(true,formB64.utilizavel(),"captcha base64 utilizavel");
  eq("iVBORw0KGgo=",formB64.imagemCaptchaBase64,"captcha base64 guardado");
  Logica.FormularioConsultaPublica formDataSrc=
    Logica.parseFormularioConsultaPublica(
      "<form><input name=\"txtChave\" maxlength=\"44\" />"
      +"<img data-src=\"GerarCaptcha.aspx?t=1\" alt=\"codigo\" />"
      +"<input name=\"txtCodigo\" /></form>",urlCp);
  eq(true,formDataSrc.urlImagemCaptcha.contains("GerarCaptcha.aspx"),
    "captcha data-src");
  Logica.FormularioConsultaPublica formBg=
    Logica.parseFormularioConsultaPublica(
      "<form><input name=\"txtChave\" maxlength=\"44\" />"
      +"<div id=\"captchaBox\" style=\"background-image:url('CaptchaBg.aspx?x=1')\"></div>"
      +"<input name=\"txtCaptcha\" /></form>",urlCp);
  eq(true,formBg.urlImagemCaptcha.contains("CaptchaBg.aspx"),
    "captcha background-image");
  Logica.FormularioConsultaPublica formFora=
    Logica.parseFormularioConsultaPublica(
      "<form><input name=\"txtChave\" maxlength=\"44\" />"
      +"<input name=\"txtCaptcha\" /></form>"
      +"<img id=\"imgCaptcha\" src=\"ForaDoForm.aspx\" />",urlCp);
  eq(true,formFora.urlImagemCaptcha.contains("ForaDoForm.aspx"),
    "captcha imagem fora do form");
  Logica.FormularioConsultaPublica formRecap=
    Logica.parseFormularioConsultaPublica(
      "<form><input name=\"txtChave\" maxlength=\"44\" />"
      +"<div class=\"g-recaptcha\" data-sitekey=\"abc\"></div>"
      +"<script src=\"https://www.google.com/recaptcha/api.js\"></script>"
      +"</form>",urlCp);
  eq("recaptcha",formRecap.tipoCaptcha,"recaptcha detectado");
  eq(true,formRecap.ehRecaptchaOuHcaptcha(),"recaptcha webview");
  eq(true,formRecap.motivoNaoUtilizavel().contains("reCAPTCHA"),
    "recaptcha motivo honesto");
  eq(true,formRecap.resumoEstrutura.contains("recaptcha=sim"),
    "estrutura recaptcha sim");
  eq(true,formRecap.resumoEstrutura.contains("txtChave(text,max44)"),
    "estrutura campo chave");
  String diagSujo=Logica.sanitizarDiagnostico(
    "chave 35261234567890123456789012345678901234567890 cpf 123.456.789-09 "
    +"https://www.nfce.fazenda.sp.gov.br/x?p=3526|3|1");
  eq(false,diagSujo.contains("35261234567890123456789012345678901234567890"),
    "diagnostico sem chave 44");
  eq(false,diagSujo.contains("123.456.789-09"),"diagnostico sem cpf");
  eq(false,diagSujo.contains("p=3526"),"diagnostico sem query");
  c=Logica.interpretar("Muse, tenho 3 creme de leite, meta 6");
  eq("ESTOQUE",c.tipo,"estoque meta voz tipo"); eq(3,c.qtd,"estoque meta voz tem");
  eq(6,c.meta,"estoque meta voz meta"); eq("Creme de leite",c.nome,"estoque meta voz nome");
  c=Logica.interpretar("tenho oito molho de tomate meta dez");
  eq(8,c.qtd,"estoque meta extenso tem"); eq(10,c.meta,"estoque meta extenso meta");
  // estoque por marca (exemplo so em teste, nunca semeado no estado dela)
  c=Logica.interpretar("tenho tres creme de leite da marca Itambe");
  eq("ESTOQUE",c.tipo,"estoque marca explicita tipo"); eq(3,c.qtd,"estoque marca explicita qtd");
  eq("Creme de leite",c.nome,"estoque marca explicita nome"); eq("Itambé",c.marca,"estoque marca explicita marca");
  c=Logica.interpretar("tenho dois creme de leite Batavo, meta 6");
  eq(2,c.qtd,"estoque marca fim qtd"); eq("Batavo",c.marca,"estoque marca fim marca");
  eq(6,c.meta,"estoque marca fim meta total");

  // estoque: item falado na tela do armario sem "tenho" vai pro estoque
  c=Logica.interpretarNaTela("2 olhos de soja Soya","estoque");
  eq("ESTOQUE",c.tipo,"estoque contexto tipo"); eq(2,c.qtd,"estoque contexto qtd");
  eq("Óleo de soja",c.nome,"olhos vira oleo"); eq("Soya",c.marca,"oleo marca");
  c=Logica.interpretar("tenho 2 olhos de girassol");
  eq("Óleo de girassol",c.nome,"olhos girassol vira oleo");
  c=Logica.interpretarNaTela("2 arroz","lista"); eq("ADICIONAR",c.tipo,"lista continua lista");
  c=Logica.interpretarNaTela("3 cafe por 15 cada","estoque"); eq("PEGUEI",c.tipo,"preco continua peguei");
  c=Logica.interpretarNaTela("2 arroz","falta"); eq("FALTA_CASA",c.tipo,"falta contexto");
  c=Logica.interpretarNaTela("acabou o cafe","estoque"); eq("FALTA_CASA",c.tipo,"acabou explicito manda");

  // push-to-talk: so UP solta; CANCEL/MOVE nunca soltam sozinhos
  eq("apertar",Logica.acaoToqueMic(0),"toque down aperta");
  eq("soltar",Logica.acaoToqueMic(1),"toque up solta");
  eq("segurar",Logica.acaoToqueMic(3),"cancel nao solta");
  eq("segurar",Logica.acaoToqueMic(2),"move nao solta");
  // emoji do item no card (desenho da Su) + categoria certa por corredor
  eq("🐟",Logica.emojiItem("Atum sólido","Mercearia"),"emoji atum");
  eq("🥄",Logica.emojiItem("Açúcar refinado","Mercearia"),"emoji acucar");
  eq("🧃",Logica.emojiItem("Suco Tang limão","Mercearia"),"emoji suco");
  eq("🥕",Logica.emojiItem("Cenoura","Hortifruti"),"emoji cenoura");
  eq("🍬",Logica.emojiItem("Bala de goma","Mercearia"),"emoji bala so bala");
  eq("🌿",Logica.emojiItem("Cheiro verde","Hortifruti"),"emoji cheiro verde");
  eq("🥔",Logica.emojiItem("Batata","Hortifruti"),"emoji batata crua");
  eq("🧻",Logica.emojiItem("Papel higiênico","Limpeza e higiene"),"emoji papel");
  eq("📦",Logica.emojiItem("Coisa nova","Outros"),"emoji reserva");
  eq("Mercearia",Logica.categoriaSugerida("suco tang limão"),"categoria suco limao mercearia");
  eq("Mercearia",Logica.categoriaSugerida("molho de tomate"),"categoria molho mercearia");
  eq("Hortifruti",Logica.categoriaSugerida("cenoura"),"categoria cenoura hortifruti");
  // baixa do estoque por voz: "usei tal coisa" (fluxo da Su)
  c=Logica.interpretar("Muse, usei 1 molho de tomate");
  eq("BAIXA_ESTOQUE",c.tipo,"usei tipo"); eq(1,c.qtd,"usei qtd");
  eq("Molho de tomate",c.nome,"usei nome");
  c=Logica.interpretar("usei o ultimo cafe");
  eq("BAIXA_ESTOQUE",c.tipo,"usei ultimo tipo"); eq(1,c.qtd,"usei ultimo qtd");
  eq("Café",c.nome,"usei ultimo nome");
  c=Logica.interpretar("usei dois pacotes de cafe caboclo");
  eq("BAIXA_ESTOQUE",c.tipo,"usei marca tipo"); eq(2,c.qtd,"usei marca qtd");
  eq("Café",c.nome,"usei marca nome"); eq("Caboclo",c.marca,"usei marca marca");
  c=Logica.interpretar("usei molho de tomate predilecta");
  eq("BAIXA_ESTOQUE",c.tipo,"usei sem qtd tipo"); eq(1,c.qtd,"usei sem qtd qtd");
  eq("Predilecta",c.marca,"usei sem qtd marca");
  // botao de mais no topo: incluir digitando visivel em cada tela
  eq("+ Adicionar falta",Logica.rotuloAdicionar("falta"),"topo falta");
  eq("+ Adicionar item",Logica.rotuloAdicionar("lista"),"topo lista");
  eq("+ Adicionar item do armário",Logica.rotuloAdicionar("estoque"),"topo estoque");
  eq("+ Nova receita",Logica.rotuloAdicionar("receitas"),"topo receitas");
  eq("",Logica.rotuloAdicionar("historico"),"topo historico sem adicionar");
  eq("",Logica.rotuloAdicionar("qr"),"topo qr sem adicionar");
  // seletor de ordenacao (Su: "sabe o que faltou?? SELETOR kkkk")
  eq(5,Logica.opcoesOrdenacao("estoque").length,"seletor estoque opcoes");
  eq(2,Logica.opcoesOrdenacao("lista").length,"seletor lista opcoes");
  eq(2,Logica.opcoesOrdenacao("falta").length,"seletor falta opcoes");
  eq(3,Logica.opcoesOrdenacao("historico").length,"seletor historico opcoes");
  eq(0,Logica.opcoesOrdenacao("receitas").length,"seletor receitas sem");
  eq("categoria",Logica.ordenacaoValida("estoque",null),"seletor padrao estoque");
  eq("data",Logica.ordenacaoValida("historico","lixo"),"seletor padrao historico");
  eq("abaixo",Logica.ordenacaoValida("estoque","abaixo"),"seletor gravado estoque");
  eq("categoria",Logica.ordenacaoValida("lista","preco"),"seletor invalido lista");
  eq("valor",Logica.ordenacaoValida("historico","valor"),"seletor gravado historico");
  eq("⚠️ Acabando primeiro (mínimo)",Logica.rotuloOrdenacao("estoque","abaixo"),"seletor rotulo abaixo");
  // seletor tambem diminui o card (Su): compacto/normal/grande
  eq(3,Logica.opcoesTamanhoCard().length,"card opcoes");
  eq("normal",Logica.tamanhoCardValido(null),"card padrao normal");
  eq("normal",Logica.tamanhoCardValido("lixo"),"card invalido normal");
  eq("compacto",Logica.tamanhoCardValido("compacto"),"card gravado compacto");
  eq("grande",Logica.tamanhoCardValido("grande"),"card gravado grande");
  eq("Compacto",Logica.rotuloTamanhoCard("compacto"),"card rotulo compacto");
  eq("Normal",Logica.rotuloTamanhoCard("normal"),"card rotulo normal");
  eq("Grande",Logica.rotuloTamanhoCard("grande"),"card rotulo grande");
  eq(true,Logica.escalaFonteCard("compacto")<1f,"card compacto letra menor");
  eq(true,Logica.escalaFonteCard("grande")>1f,"card grande letra maior");
  eq(true,Logica.escalaRespiroCard("compacto")<Logica.escalaFonteCard("compacto"),"card compacto respiro aperta mais");
  eq(true,Logica.escalaRespiroCard("grande")>1f,"card grande respiro maior");
  eq("Corredor",Logica.rotuloOrdenacaoCurto("categoria"),"seletor curto corredor");
  eq("Mínimo",Logica.rotuloOrdenacaoCurto("abaixo"),"seletor curto minimo");
  eq("",Logica.rotuloOrdenacaoCurto("lixo"),"seletor curto invalido");
  // seletor de unidade no adicionar (Su): qtd + unidade na linha
  eq("un",Logica.unidadeValida(null),"unidade padrao un");
  eq("pacote",Logica.unidadeValida("Pacotes"),"unidade pacote plural");
  eq("dúzia",Logica.unidadeValida("duzia"),"unidade duzia sem acento");
  eq("un",Logica.unidadeValida("lixo"),"unidade invalida un");
  eq("2",Logica.rotuloQuantidade(2,"un"),"qtd un so numero");
  eq("2 pacotes",Logica.rotuloQuantidade(2,"pacote"),"qtd pacotes");
  eq("1 dúzia",Logica.rotuloQuantidade(1,"dúzia"),"qtd duzia singular");
  eq("500 g",Logica.rotuloQuantidade(500,"g"),"qtd gramas");
  eq("2 kg",Logica.rotuloQuantidade(2,"kg"),"qtd kg");
  // aba Comparativo (Su 16/12/2026): seletor + emoji da previa
  eq(2,Logica.opcoesOrdenacao("comparativo").length,"seletor comparativo opcoes");
  eq("variacao",Logica.ordenacaoValida("comparativo",null),"seletor comparativo padrao");
  eq("nome",Logica.ordenacaoValida("comparativo","nome"),"seletor comparativo nome");
  eq("Ordenar",Logica.rotuloOrdenacaoCurto("variacao"),"seletor comparativo rotulo previa");
  eq("🫒",Logica.emojiItem("Óleo composto","Mercearia"),"emoji oleo composto previa");
  eq("Milho de pipoca",Logica.itemMarcaDaNota("Milho pip yoki 400g")[0],"milho pip yoki nao e fuba");
  eq("Yoki",Logica.itemMarcaDaNota("Milho pip yoki 400g")[1],"milho pip yoki marca");
  eq("Fubá",Logica.itemMarcaDaNota("FUBA MIM YOKI 1kg")[0],"fuba mim yoki segue fuba");
  // TAMANHO da embalagem (Su 16/12/2026: Downy 500ml x 1,2L)
  eq("500 ml",Logica.tamanhoEmbalagem("Amac dow c 500ml v t")[2],"tamanho 500ml");
  eq("1,2 L",Logica.tamanhoEmbalagem("Amaciante Downy 1,2l")[2],"tamanho 1,2l");
  eq("volume:1200",Logica.tamanhoEmbalagem("1.2L")[3],"tamanho 1.2L chave");
  eq("300 g",Logica.tamanhoEmbalagem("M tom predilect 300g")[2],"tamanho 300g");
  eq("1,4 kg",Logica.tamanhoEmbalagem("L r omo 1,4kg lav pe")[2],"tamanho 1,4kg");
  eq("5 L",Logica.tamanhoEmbalagem("Agua sanit suprem 5l")[2],"tamanho 5l");
  eq("1 L",Logica.tamanhoEmbalagem("Lte int lider 1l")[2],"tamanho 1l");
  eq("2 rolos",Logica.tamanhoEmbalagem("Toalha kitchen 2r")[2],"tamanho 2 rolos");
  eq("12 un",Logica.tamanhoEmbalagem("P h fam fd 30m c/12")[2],"tamanho c/12");
  eq("4 un",Logica.tamanhoEmbalagem("Esp m uso ype lv4pg3")[2],"tamanho lv4pg3");
  eq("75 un",Logica.tamanhoEmbalagem("Hast cot johnson c75")[2],"tamanho c75");
  eq("emb:500",Logica.tamanhoEmbalagem("Café caboc pouch 500")[3],"tamanho solto 500");
  eq("",Logica.tamanhoEmbalagem("amaciante")[0],"sem tamanho na descricao generica");
  eq(true,Logica.mesmoTamanho(Logica.tamanhoEmbalagem("pouch 500"),
    Logica.tamanhoEmbalagem("cafe 500g")),"solto 500 = 500g");
  eq(false,Logica.mesmoTamanho(Logica.tamanhoEmbalagem("500ml"),
    Logica.tamanhoEmbalagem("1,2l")),"500ml != 1,2l");
  // Su 16/12/2026: nada de comparativo por litro — 500 por 500
  eq(true,Logica.mesmoTamanhoChave("volume:500","volume:500"),"500 = 500");
  eq(false,Logica.mesmoTamanhoChave("volume:500","volume:1200"),"500 != 1,2l chave");
  eq(true,Logica.mesmoTamanhoChave("emb:500","massa:500"),"emb 500 = 500g chave");
  eq("Amaciante",Logica.itemMarcaDaNota("Amac dow c 500ml v t")[0],"amac dow item");
  eq("Downy",Logica.itemMarcaDaNota("Amac dow c 500ml v t")[1],"amac dow marca");
  eq("Leite integral",Logica.itemMarcaDaNota("Lte int lider 1l")[0],"lte lider item");
  eq("Sabonete",Logica.itemMarcaDaNota("Sbt flo ype 85g fres")[0],"sbt ype item");
  eq("Ypê",Logica.itemMarcaDaNota("Sbt flo ype 85g fres")[1],"sbt ype marca");
  // codigo de barras do produto (Su 16/12/2026)
  eq(true,Logica.eanValido("7896369163981"),"ean13 hidramais valido");
  eq(false,Logica.eanValido("7896369163982"),"ean13 dv errado recusa");
  eq(false,Logica.eanValido("123"),"ean curto recusa");
  eq("7896369163981",Logica.soDigitos("789 6369 163981"),"so digitos");
  eq("Molho de tomate",Logica.nomeProdutoLimpo(
    "Molho de tomate tradicional stella doro sache 300g","STELLA DORO"),
    "nome cru da base limpa molho");
  eq("Stella Doro",Logica.marcaPadrao("STELLA DORO"),"marca stella doro");
  eq("Creme restaurador para os pés",Logica.nomeProdutoLimpo(
    "Creme restaurador para os pés Hidramais 220g","Hidramais"),
    "nome limpo tira marca e tamanho");
  eq("Suco em pó",Logica.nomeProdutoLimpo(
    "Refresco em pó guanana","Tang"),"base refresco guanana vira suco em po");
  eq("Requeijão",Logica.nomeProdutoLimpo(
    "Requeijao cremoso","Vigor"),"requeijao cremoso e o requeijao dela");
  eq("guaraná",Logica.saborSucoEmPo("Refresco em pó guanana"),
    "sabor guanana e guarana");
  eq("MINIMO",Logica.interpretar("mínimo do papel toalha é 1").tipo,"voz minimo");
  eq(1,Logica.interpretar("mínimo do papel toalha é 1").qtd,"voz minimo qtd");

  // ---- mesmo produto (Su 17/12/2026): tipo+tamanho ou EAN ----
  eq("Atum",Logica.tipoProduto("Atum sólido","Robinson Crusoe"),"tipo atum solido");
  eq("Atum",Logica.tipoProduto("Atum Robinson Crusoe 170g"),"tipo atum marca no nome");
  eq("Tempero",Logica.tipoProduto("Tempero Sazón"),"tipo tempero sazon");
  eq("Tempero nordeste",Logica.tipoProduto("Sazón nordeste"),"tipo sazon nordeste");
  eq("Requeijão",Logica.tipoProduto("Requeijão cremoso Vigor 200g"),"tipo requeijao cremoso");
  eq("Molho de tomate",Logica.tipoProduto(
    "Molho tradicional Stella Doro sachê 300g","Stella Doro"),"tipo molho tradicional");
  eq("Suco em pó",Logica.tipoProduto("Suco Tang limão"),"tipo suco tang");
  eq("limão",Logica.saborProduto("Suco Tang limão","Tang"),"sabor suco tang limao");
  eq("guaraná",Logica.saborProduto("Refresco em pó guaraná",""),"sabor refresco guarana");
  eq(true,Logica.mesmoProduto("Atum sólido","Robinson Crusoe","","",
    "Atum","Outra marca","",""),"mesmo atum nomes diferentes");
  eq(true,Logica.mesmoProduto("Óleo de soja Liza 900ml","","","",
    "Óleo de soja Soya 900ml","","",""),"mesmo oleo duas marcas 900");
  eq(false,Logica.mesmoProduto("Óleo composto Dom Pedro 500ml","","","",
    "Óleo de soja Soya 900ml","","",""),"oleo composto nao e de soja");
  eq(false,Logica.mesmoProduto("Amaciante Downy 500ml","","","",
    "Amaciante Downy 1,2L","","",""),"amaciante 500 x 1,2 nao mesmo");
  eq(false,Logica.mesmoProduto("Amaciante","Downy","500 ml","",
    "Amaciante","Downy","",""),"um com tamanho outro sem nao mesmo");
  eq(true,Logica.mesmoProduto("Amaciante","Downy","","",
    "Amaciante","Ypê","",""),"ambos sem tamanho mesmo");
  eq(true,Logica.mesmoProduto("Café","Caboclo","500 g","",
    "Café","Pilão","500 g",""),"cafe marcas diferentes 500 mesmo");
  eq(false,Logica.mesmoProduto("Café","Caboclo","250 g","",
    "Café","Pilão","500 g",""),"cafe 250 x 500 nao mesmo");
  eq(true,Logica.mesmoProduto("Feijão","","","7896584300079",
    "Feijão carioca","","","7896584300079"),"mesmo ean dois lugares");
  eq(false,Logica.mesmoProduto("Feijão","","","123",
    "Arroz","","","123"),"ean invalido nao forca");
  eq(true,Logica.mesmoProduto("Papel higiênico","","12 rolos","",
    "Papel higiênico","","16 rolos",""),"papel rolos mesmo tipo");
  // emojis de volta nas linhas (Su 17/12/2026 "tava fofo")
  eq("☕",Logica.emojiItem("Café","Mercearia"),"emoji cafe linha");
  eq("🌻",Logica.emojiItem("Óleo de soja","Mercearia"),"emoji oleo soja linha");
  eq("🫧",Logica.emojiItem("Sabão em pó","Limpeza e higiene"),"emoji sabao em po linha");
  eq("🥄",Logica.emojiItem("Açúcar","Mercearia"),"emoji acucar nunca bala");
  eq("🧼",Logica.emojiItem("Sabonete","Limpeza e higiene"),"emoji sabonete linha");
  // desempenho: cache nao muda resultado (travamento v2.4)
  boolean cacheEstavel=true;
  for(int i=0;i<200;i++){
    cacheEstavel&="Atum".equals(Logica.tipoProduto("Atum sólido Robinson Crusoe 170g"));
    cacheEstavel&="volume:500".equals(
      Logica.tamanhoEmbalagem("Amaciante Downy 500ml")[3]); }
  eq(true,cacheEstavel,"cache tipo/tamanho estavel 200x");
  // tela inicial v2.7: letra media padrao + menu agrupado
  eq("1.08",String.valueOf(Logica.escalaLetraPadrao(null,false)),"letra padrao media sem escolha");
  eq("1.08",String.valueOf(Logica.escalaLetraPadrao(1f,true)),"letra antiga normal migra media");
  eq("0.92",String.valueOf(Logica.escalaLetraPadrao(0.88f,true)),"letra menor escolhida preservada");
  eq("1.24",String.valueOf(Logica.escalaLetraPadrao(1.18f,true)),"letra maior escolhida preservada");
  eq("Média",Logica.rotuloLetra(Logica.LETRA_MEDIA),"rotulo letra media");
  eq("1.24",String.valueOf(Logica.proximaEscalaLetra(Logica.LETRA_MEDIA)),"letra media alterna maior");
  eq("Compartilhar lista|Copiar lista em texto|Catálogo de itens|Local do mercado",
    String.join("|",Logica.acoesMenuLista()),"menu opcoes da lista 4 linhas");
  // previa aprovada v2.8: seletor so da tela + compartilhar familia
  eq("3000",String.valueOf(Logica.divisaoPorPessoa(9000,3)),"divisao evento 90 por 3");
  eq("3333",String.valueOf(Logica.divisaoPorPessoa(10000,3)),"divisao arredonda centavo");
  eq("0",String.valueOf(Logica.divisaoPorPessoa(9000,0)),"divisao sem pessoas zero");
  String compFam=Logica.textoCompartilharFamilia("Churrasco",
    java.util.Arrays.asList("🥕 Cenoura — 1","🥛 Leite — 2"),9000,3);
  eq(true,compFam.contains("🛒 Churrasco"),"compartilhar titulo evento");
  eq(true,compFam.contains("• 🥕 Cenoura — 1"),"compartilhar item");
  eq(true,compFam.contains("Total: R$ 90,00"),"compartilhar total");
  eq(true,compFam.contains("Dividido por 3 pessoas: R$ 30,00 pra cada um"),"compartilhar divisao");
  String compSem=Logica.textoCompartilharFamilia("",java.util.Arrays.asList("Café — 1"),0,0);
  eq(true,compSem.contains("Lista de compras")&&!compSem.contains("Total:"),"compartilhar sem total nao inventa");
  // ideias Mapew no desenho da Su
  eq(true,Logica.listaCompleta(3,3),"lista completa 3 de 3");
  eq(false,Logica.listaCompleta(2,3),"lista incompleta nao completa");
  eq(false,Logica.listaCompleta(0,0),"lista vazia nao completa");
  eq(true,Logica.textoListaCompleta(3,3).contains("nada esquecido"),"lista completa texto");
  eq(598L,Logica.diferencaCupom(28920,29518),"diferenca cupom novembro mapew");
  eq("+R$ 5,98",Logica.textoDiferencaCupom(28920,29518),"diferenca cupom texto mais");
  eq("−R$ 4,90",Logica.textoDiferencaCupom(30008,29518),"diferenca cupom desconto a favor");
  eq("bateu certinho",Logica.textoDiferencaCupom(29518,29518),"diferenca cupom zero");
  eq(true,Logica.cupomBateu(28920,0),"cupom bateu sem pagou a mais");
  eq(false,Logica.cupomBateu(28920,150),"cupom nao bateu pagou a mais gondola");
  eq(false,Logica.cupomBateu(0,0),"cupom sem esperado nao inventa bateu");
  eq(true,Logica.textoEstimativa(0,3,3).contains("3 sem preço ainda"),"estimativa sem preco honesta");
  eq(true,Logica.textoEstimativa(9707,10,0,1).contains("R$ 97,07"),"estimativa virgula 97,07 nunca ponto");
  eq(false,Logica.textoEstimativa(9707,10,0,1).contains("97.07"),"estimativa sem ponto decimal");
  eq(true,Logica.textoEstimativa(9707,10,0,1).contains("10 itens"),"estimativa contador inclui oculto");
  eq(true,Logica.textoEstimativa(9707,10,0,1).contains("1 oculto na categoria"),"estimativa rotula oculto");
  eq(true,Logica.textoFaltamLimite(30000,0).contains("Faltam R$ 300,00"),"faltam limite inteiro");
  eq(true,Logica.textoFaltamLimite(30000,31000).contains("Passou R$ 10,00"),"passou limite");
  // adicionar escrevendo junto: 2 leite 4,50
  eq("leite|2|450",String.join("|",Logica.interpretarAdicaoRapida("2 leite 4,50")),"rapido qtd nome preco");
  eq("leite|1|450",String.join("|",Logica.interpretarAdicaoRapida("leite 4,50")),"rapido nome preco");
  eq("leite|2|0",String.join("|",Logica.interpretarAdicaoRapida("2 leite")),"rapido qtd nome");
  eq("molho 300g|1|0",String.join("|",Logica.interpretarAdicaoRapida("molho 300g")),"tamanho nao vira preco");
  eq("leite 1l|1|0",String.join("|",Logica.interpretarAdicaoRapida("leite 1l")),"litro nao vira preco");
  eq("cafe|3|1890",String.join("|",Logica.interpretarAdicaoRapida("3 cafe por R$ 18,90")),"rapido por rs");
  
  // ===== v2.9 frases da Su =====
  c=Logica.interpretar("anotar na lista semanal que eu preciso comprar três pacotes de queijo ralado");
  eq("FALTA_CASA",c.tipo,"semanal explicita tipo");
  eq("falta",c.destino,"semanal explicita destino");
  eq(3,c.qtd,"semanal queijo qtd"); eq("pacote",c.unidade,"semanal queijo unidade");
  eq("Queijo ralado",c.nome,"semanal queijo nome");
  c=Logica.interpretar("cheguei ao mercado");
  eq("MODO_COMPRAS",c.tipo,"cheguei ao mercado");
  c=Logica.interpretar("terminei");
  eq("FIM_COMPRAS",c.tipo,"terminei sozinho");
  c=Logica.interpretar("terminei o café");
  eq("FALTA_CASA",c.tipo,"terminei o cafe e acabou");
  c=Logica.interpretarNaTela("cenoura","falta",false,"falta");
  eq("FALTA_CASA",c.tipo,"fora do mercado semanal anota sem riscar");
  c=Logica.interpretarNaTela("cenoura 3,50","falta",false,"falta");
  eq("FALTA_CASA",c.tipo,"semanal com preco fora nao risca");
  c=Logica.interpretarNaTela("cenoura 3,50","falta",true,"falta");
  eq("PEGUEI",c.tipo,"comprando semanal registra");
  eq("falta",c.destino,"comprando semanal destino");
  c=Logica.interpretar("comprei cenoura por 3,50");
  eq("PEGUEI",c.tipo,"comprei e compra"); eq(true,c.compraExplicita,"comprei explicito");
  c=Logica.interpretar("falta três pacotes de queijo ralado");
  eq("FALTA_CASA",c.tipo,"falta anota"); eq(3,c.qtd,"falta qtd extenso");
  c=Logica.interpretar("quatro pacotes de suco em pó da marca Tang sabor uva a noventa e nove centavos cada");
  eq("PEGUEI",c.tipo,"suco tang tipo"); eq(4,c.qtd,"suco tang qtd");
  eq("pacote",c.unidade,"suco tang unidade"); eq("Tang",c.marca,"suco tang marca");
  eq("uva",c.sabor,"suco tang sabor"); eq(99L,c.precoUnit,"suco tang 99 centavos");
  eq(396L,c.subtotal(),"suco tang subtotal 3,96");
  eq(true,Logica.mesmoProduto("Refresco em pó guaraná","Tang","","",
    "Suco em pó","Tang","",""),"refresco em po = suco em po");
  eq(false,Logica.mesmoProduto("Feijão carioca","","","",
    "Feijão preto","","",""),"feijao carioca nao e preto");
  // fragrancia = variante do perfumado (3 sabonetes da Su, so teste)
  eq("Sabonete",Logica.tipoProduto("Sabonete Flor de Ypê Rosas Brancas e Avelã 85g","Ypê"),"sabonete tipo sem fragrancia");
  eq("Rosas Brancas e Avelã",Logica.fragranciaProduto("Sabonete Flor de Ypê Rosas Brancas e Avelã 85g","Ypê"),"fragrancia rosas");
  eq("Frésia e Pêssego",Logica.fragranciaProduto("Flor de Ypê Frésia e Pêssego 85g","Ypê"),"fragrancia fresia");
  eq("Gardênia e Argan",Logica.fragranciaProduto("Sabonete barra perfumado Flor de Ypê Gardênia e Argan 85g","Ypê"),"fragrancia gardenia");
  eq("",Logica.fragranciaProduto("Sabonete Ypê 85g","Ypê"),"base so marca sem fragrancia");
  eq(true,Logica.ehPerfumado("Sabonete Ypê","Ypê"),"sabonete perfumado");
  c=Logica.interpretar("três sabonetes Ypê fragrância Rosas Brancas e Avelã por 2,50 cada");
  eq("Sabonete",c.nome,"voz sabonete nome"); eq("Ypê",c.marca,"voz sabonete marca");
  eq("Rosas Brancas e Avelã",c.fragrancia,"voz fragrancia explicita");
  eq(3,c.qtd,"voz sabonete qtd"); eq(250L,c.precoUnit,"voz sabonete preco");
  c=Logica.interpretar("tenho um sabonete Flor de Ypê Frésia e Pêssego");
  eq("ESTOQUE",c.tipo,"estoque sabonete tipo");
  eq("Frésia e Pêssego",c.fragrancia,"estoque fragrancia no nome");
  // confirmar estoque: voz com/sem marca e valor (Su 17/12/2026)
  c=Logica.interpretar("tenho 2 açúcar refinado");
  eq("ESTOQUE",c.tipo,"estoque sem marca tipo"); eq(2,c.qtd,"estoque sem marca qtd");
  eq("",c.marca,"estoque sem marca fica vazio pra perguntar");
  eq(0L,c.precoUnit,"estoque sem valor fica vazio pra perguntar");
  c=Logica.interpretar("tenho 1 café Caboclo por 18,89 cada");
  eq("ESTOQUE",c.tipo,"estoque marca valor tipo");
  eq("Caboclo",c.marca,"estoque marca falada preenche");
  eq(1889L,c.precoUnit,"estoque valor falado preenche");
  eq(true,c.qtdInformada,"estoque quantidade falada marcada");
  c=Logica.interpretarNaTela("açúcar refinado","estoque");
  eq("ESTOQUE",c.tipo,"estoque sem quantidade tipo");
  eq(false,c.qtdInformada,"estoque sem quantidade nao zera nem vira 1");
  // etiqueta da gondola por foto (Mapew/Assai): 2-3 valores, vale
  // o da quantidade; sem regra segura ela toca, nunca chuta
  Logica.Etiqueta et=Logica.interpretarEtiquetaOcr(
    "AMACIANTE DOWNY 1,2L\nVAREJO R$ 23,99\nATACADO R$ 21,49\nR$ 19,99/kg");
  eq("Amaciante",et.nome,"etiqueta nome tipo"); eq("Downy",et.marca,"etiqueta marca");
  eq(0L,et.precoCentavos,"etiqueta varejo x atacado sem regra ela escolhe");
  eq(2,et.precos.size(),"etiqueta dois precos rotulados");
  eq("atacado",et.precos.get(0).rotulo,"etiqueta rotulo atacado primeiro");
  eq("varejo",et.precos.get(1).rotulo,"etiqueta rotulo varejo");
  eq("1,2 L",et.tamanho,"etiqueta tamanho");
  eq(true,et.alternativas.contains("por unidade/kg"),"etiqueta kg so referencia");
  et=Logica.interpretarEtiquetaOcr("CAFE CABOCLO 500G\nR$ 18,89");
  eq("Café",et.nome,"etiqueta cafe nome"); eq("Caboclo",et.marca,"etiqueta cafe marca");
  eq(1889L,et.precoCentavos,"etiqueta preco unico"); eq("500 g",et.tamanho,"etiqueta cafe tamanho");
  et=Logica.interpretarEtiquetaOcr("MOLHO DE TOMATE PREDILECTA 300G\nATACADO 1,45\nCARTAO CLUBE 1,39");
  eq(0L,et.precoCentavos,"etiqueta so atacado nao inventa varejo");
  eq(true,et.aviso.contains("toca no valor"),"etiqueta aviso escolher preco");
  eq(2,et.precos.size(),"etiqueta atacado e clube rotulados");
  et=Logica.interpretarEtiquetaOcr("LEITE INTEGRAL LIDER 1L\nDE 6,99\nPOR 5,49");
  eq(549L,et.precoCentavos,"etiqueta por rotulado vence de");
  et=Logica.interpretarEtiquetaOcr("ARROZ ASSAI CHEF 5KG\n32,90\n29,90");
  eq(0L,et.precoCentavos,"etiqueta dois precos sem rotulo ambiguo");
  eq(2,et.precos.size(),"etiqueta dois valores lidos pra escolher");
  // foto da Su (Assai): cabecalho ATACADO VAREJO, valores embaixo
  et=Logica.interpretarEtiquetaOcr(
    "CAFE UNIAO TRADICIONAL 500G\nATACADO VAREJO\n12,48 13,48");
  eq(2,et.precos.size(),"assai dois valores da foto");
  eq("atacado",et.precos.get(0).rotulo,"assai 12,48 atacado");
  eq(1248L,et.precos.get(0).centavos,"assai atacado valor");
  eq("varejo",et.precos.get(1).rotulo,"assai 13,48 varejo");
  eq(1348L,et.precos.get(1).centavos,"assai varejo valor");
  eq(0L,et.precoCentavos,"assai sem regra quantidade nao assume");
  eq(0L,et.precoParaQuantidade(5),"assai sem qtd minima nao decide");
  et=Logica.interpretarEtiquetaOcr(
    "CAFE BOM JESUS 500G\nATACADO A PARTIR DE 3 UN 13,48\nVAREJO 13,98");
  eq(3,et.precos.get(0).qtdMinima,"assai qtd minima atacado");
  eq(1398L,et.precoCentavos,"assai 1 un vale varejo");
  eq(1398L,et.precoParaQuantidade(2),"assai 2 un varejo");
  eq(1348L,et.precoParaQuantidade(3),"assai 3 un atacado");
  eq(1348L,et.precoParaQuantidade(6),"assai 6 un atacado");
  et=Logica.interpretarEtiquetaOcr(
    "CAFE UNIAO 500G\nATACADO A PARTIR DE 3 UNIDADES\n12,48\nVAREJO\n13,48");
  eq(1248L,et.precoParaQuantidade(3),"assai regra linha acima atacado");
  eq(1348L,et.precoParaQuantidade(1),"assai regra linha acima varejo");
  et=Logica.interpretarEtiquetaOcr(
    "CAFE UNIAO 500G\nATACADO A PARTIR DE 3 UN 12,48\n"
    +"CARTAO CLUBE 12,98\nVAREJO 13,48");
  eq(3,et.precos.size(),"assai tres valores com clube");
  eq(1348L,et.precoCentavos,"assai clube 1 un varejo selecionado");
  eq(1248L,et.precoParaQuantidade(3),"assai clube 3 un atacado");
  eq(1348L,et.precoParaQuantidade(1),"assai clube botao manual continua");
  et=Logica.interpretarEtiquetaOcr("CAFE UNIAO 500G\n12,48 13,48");
  eq(2,et.precos.size(),"assai valores sem rotulo lidos");
  eq(0L,et.precoCentavos,"assai valores sem rotulo nao assume menor");
  eq(2,Logica.precosEtiquetaDe(et.precosSerializados()).size(),
    "etiqueta precos serializam pra confirmacao");
  // video da Su: etiqueta pequena no monitor, abas do navegador
  // em volta — nome tem que vir da etiqueta, perto dos precos
  et=Logica.interpretarEtiquetaOcr(
    "ominiraatelie cpu/anota-ai contexto ano\n"
    +"Niniraatelie cpu/anot cad contexto ano\n"
    +"ASSAI ETIQUETA DE TESTE\nCAFE TORRADO E MOIDO\n"
    +"BOM JESUS TRADICIONAL 500g\n"
    +"ATACADO a partir de 3 un R$ 13,48\n"
    +"CLUBE no cartao R$ 13,78\nVAREJO 1 unidade R$ 13,98");
  eq("Café",et.nome,"video etiqueta nome cafe nao aba");
  eq("Bom Jesus",et.marca,"video etiqueta marca");
  eq("500 g",et.tamanho,"video etiqueta tamanho");
  eq(3,et.precos.size(),"video etiqueta tres precos");
  eq(1398L,et.precos.get(2).centavos,"video etiqueta varejo 13,98");
  eq(1398L,et.precoCentavos,"video etiqueta 1 un varejo");
  eq(1348L,et.precoParaQuantidade(3),"video etiqueta 3 un atacado");
  // imagem etiqueta-teste-assai.png (texto dela)
  et=Logica.interpretarEtiquetaOcr(
    "ASSAI - ETIQUETA DE TESTE\nCAFE TORRADO E MOIDO\n"
    +"BOM JESUS TRADICIONAL 500g\nATACADO\na partir de 3 un\n"
    +"R$ 13,48\nCLUBE\nno cartao\nR$ 13,78\nVAREJO\n"
    +"1 unidade\nR$ 13,98");
  eq("Café",et.nome,"imagem teste nome"); eq("Bom Jesus",et.marca,"imagem teste marca");
  eq(3,et.precos.size(),"imagem teste tres precos");
  eq(3,et.precos.get(0).qtdMinima,"imagem teste atacado qtd minima");
  eq(true,Logica.pontuacaoEtiqueta(et)>30,"etiqueta pontuacao leitura boa");
  eq(1398L,et.precoCentavos,"imagem teste 1 un varejo selecionado");
  eq(1348L,et.precoParaQuantidade(3),"imagem teste 3 un atacado");
  eq(true,Logica.etiquetaCompleta(et),"imagem teste completa 3 precos");
  // print real Su v2.25: faixa leu "Cafe e moiido" e so varejo;
  // colunas leem atacado/clube e a juncao mostra os 3 botoes
  Logica.Etiqueta faixa=Logica.interpretarEtiquetaOcr(
    "CAFE E MOIIDO\nBOM JESUS TRADICIONAL 500g\nVAREJO 13,98");
  eq("Café",faixa.nome,"print etiqueta cafe nao cafe e moiido");
  eq("Bom Jesus",faixa.marca,"print etiqueta marca");
  eq(1,faixa.precos.size(),"print etiqueta faixa so varejo");
  java.util.List<Logica.Etiqueta> passadas=new java.util.ArrayList<>();
  passadas.add(faixa);
  passadas.add(Logica.interpretarEtiquetaOcr(
    "ATACADO\na partir de 3 un\nR$ 13,48"));
  passadas.add(Logica.interpretarEtiquetaOcr(
    "CLUBE\nno cartao\nR$ 13,78"));
  et=Logica.mesclarEtiquetas(passadas);
  eq("Café",et.nome,"print etiqueta juncao nome");
  eq(3,et.precos.size(),"print etiqueta juncao tres precos");
  eq("atacado",et.precos.get(0).rotulo,"print etiqueta atacado rotulo");
  eq(1348L,et.precos.get(0).centavos,"print etiqueta atacado 13,48");
  eq(3,et.precos.get(0).qtdMinima,"print etiqueta atacado a partir 3");
  eq(1378L,et.precos.get(1).centavos,"print etiqueta clube 13,78");
  eq(1398L,et.precos.get(2).centavos,"print etiqueta varejo 13,98");
  eq(1398L,et.precoCentavos,"print etiqueta qtd1 varejo");
  eq(1348L,et.precoParaQuantidade(3),"print etiqueta qtd3 atacado");
  // OCR em colunas: rotulos em linhas separadas e virgula virando
  // espaco nos precos grandes
  et=Logica.interpretarEtiquetaOcr(
    "CAFE TORRADO E MOIIDO\nBOM JESUS TRADICIONAL 500g\n"
    +"ATACADO\nCLUBE\nVAREJO\na partir de 3 un\n"
    +"13 48 13 78 13 98");
  eq("Café",et.nome,"etiqueta colunas nome cafe");
  eq(3,et.precos.size(),"etiqueta colunas tres precos espacados");
  eq(1348L,et.precos.get(0).centavos,"etiqueta colunas atacado");
  eq(1378L,et.precos.get(1).centavos,"etiqueta colunas clube");
  eq(1398L,et.precoCentavos,"etiqueta colunas qtd1 varejo");
  eq(1348L,et.precoParaQuantidade(3),"etiqueta colunas qtd3 atacado");
  // print real Su v2.26: 3 precos certos, mas item veio
  // "BOM JESUS TRADICIONAL 500g" em vez de Cafe
  et=Logica.interpretarEtiquetaOcr(
    "BOM JESUS TRADICIONAL 500g\nATACADO a partir de 3 un R$ 13,48\n"
    +"CLUBE no cartao R$ 13,78\nVAREJO 1 unidade R$ 13,98");
  eq("Café",et.nome,"print v2.26 item cafe nao marca");
  eq("Bom Jesus",et.marca,"print v2.26 marca separada");
  eq("500 g",et.tamanho,"print v2.26 tamanho separado");
  eq(3,et.precos.size(),"print v2.26 tres precos");
  eq(1398L,et.precoCentavos,"print v2.26 qtd1 varejo");
  eq(1348L,et.precoParaQuantidade(3),"print v2.26 qtd3 atacado");
  eq(true,Logica.etiquetaCompleta(et),"print v2.26 completa nome limpo");
  // juncao: passada so-marca com 3 precos nao vence nome Cafe
  passadas=new java.util.ArrayList<>();
  passadas.add(Logica.interpretarEtiquetaOcr(
    "BOM JESUS TRADICIONAL 500g\nATACADO a partir de 3 un 13,48\n"
    +"CLUBE 13,78\nVAREJO 13,98"));
  passadas.add(Logica.interpretarEtiquetaOcr(
    "CAFE TORRADO E MOIDO\nVAREJO 13,98"));
  et=Logica.mesclarEtiquetas(passadas);
  eq("Café",et.nome,"print v2.26 juncao nome cafe");
  eq("Bom Jesus",et.marca,"print v2.26 juncao marca");
  // marca+tradicional sem descritor de cafe nao inventa item
  et=Logica.interpretarEtiquetaOcr(
    "UNIAO TRADICIONAL 500g\nATACADO a partir de 3 un 13,48\n"
    +"CLUBE 13,78\nVAREJO 13,98");
  eq("",et.nome,"etiqueta so marca nao vira item");
  eq(false,Logica.etiquetaCompleta(et),"etiqueta so marca incompleta");
  et=Logica.interpretarEtiquetaOcr("SUCO EM PO TANG UVA 25G\nLEVE 4\nR$ 0,99");
  eq("Suco em pó",et.nome,"etiqueta suco tipo"); eq("uva",et.sabor,"etiqueta suco sabor");
  eq(4,et.qtd,"etiqueta leve quantidade"); eq(99L,et.precoCentavos,"etiqueta suco preco");
  et=Logica.interpretarEtiquetaOcr("");
  eq(0L,et.precoCentavos,"etiqueta vazia sem preco"); eq("",et.nome,"etiqueta vazia sem nome");
  // camera automatica: nome+preco estaveis em 2 quadros abrem a
  // confirmacao sem tocar em Ler etiqueta (Su 17/12/2026)
  Logica.Etiqueta quadro1=Logica.interpretarEtiquetaOcr(
    "CAFE TORRADO E MOIDO\nBOM JESUS TRADICIONAL 500g\n"
    +"ATACADO a partir de 3 un 13,48\nCLUBE 13,78\nVAREJO 13,98");
  Logica.Etiqueta quadro2=Logica.interpretarEtiquetaOcr(
    "CAFE E MOIIDO\nBOM JESUS TRADICIONAL 500g\n"
    +"ATACADO a partir de 3 un 13,48\nCLUBE 13,78\nVAREJO 13,98");
  eq(true,Logica.etiquetaProntaAutomatica(quadro1),
    "etiqueta automatica pronta nome e precos");
  eq(Logica.assinaturaEtiqueta(quadro1),
    Logica.assinaturaEtiqueta(quadro2),
    "etiqueta automatica assinatura estavel dois quadros");
  eq(false,Logica.etiquetaProntaAutomatica(et),
    "etiqueta automatica vazia nao abre");
  eq("",Logica.assinaturaEtiqueta(et),
    "etiqueta automatica vazia sem assinatura");
  Logica.Etiqueta quadroPrecoMudou=Logica.interpretarEtiquetaOcr(
    "CAFE TORRADO E MOIDO\nBOM JESUS TRADICIONAL 500g\n"
    +"ATACADO a partir de 3 un 13,48\nCLUBE 13,78\nVAREJO 14,98");
  eq(false,Logica.assinaturaEtiqueta(quadro1).equals(
    Logica.assinaturaEtiqueta(quadroPrecoMudou)),
    "etiqueta automatica preco mudou nao confirma");
  // print v2.27: qtd4 atacado selecionado, aviso vermelho velho
  // fragmentado no topo — com preco escolhido ele some
  String avisoToca="A etiqueta tem mais de um preço — toca no valor "
    +"que você vai pagar (depende da quantidade).";
  eq(false,Logica.avisoEtiquetaVisivel(avisoToca,quadro1.precos,1348L),
    "aviso etiqueta some com atacado escolhido qtd4");
  eq(true,Logica.avisoEtiquetaVisivel(avisoToca,quadro1.precos,0L),
    "aviso etiqueta aparece sem preco escolhido");
  eq(true,Logica.avisoEtiquetaVisivel(
    "Não li o nome — digita o item.",quadro1.precos,1348L),
    "aviso etiqueta outro continua visivel");
  // print Su 17/12/2026: clube virou 13,98 e varejo R$ 113,78
  // (borda "|" da coluna lida como "1") — saneia e remapeia
  et=Logica.interpretarEtiquetaOcr(
    "CAFE TORRADO E MOIDO\nBOM JESUS TRADICIONAL 500g\n"
    +"ATACADO a partir de 3 un R$ 13,48\n"
    +"CLUBE no cartao R$ 13,98\nVAREJO 1 unidade R$ 113,78");
  eq(3,et.precos.size(),"print 113 tres precos");
  eq(1348L,et.precos.get(0).centavos,"print 113 atacado 13,48");
  eq(1378L,et.precos.get(1).centavos,"print 113 clube 13,78 nao 13,98");
  eq(1398L,et.precos.get(2).centavos,"print 113 varejo 13,98 nao 113,78");
  eq(1398L,et.precoCentavos,"print 113 qtd1 varejo");
  eq(1348L,et.precoParaQuantidade(4),"print 113 qtd4 atacado");
  eq(true,Logica.etiquetaCompleta(et),"print 113 completa saneada");
  // juncao de passadas com clube conflitante escolhe trio coerente
  passadas=new java.util.ArrayList<>();
  passadas.add(Logica.interpretarEtiquetaOcr(
    "CAFE TORRADO E MOIDO\nBOM JESUS 500g\nVAREJO 13,98"));
  passadas.add(Logica.interpretarEtiquetaOcr(
    "ATACADO a partir de 3 un 13,48\nCLUBE 13,98\nVAREJO 113,78"));
  et=Logica.mesclarEtiquetas(passadas);
  eq(3,et.precos.size(),"juncao 113 tres precos");
  eq(1378L,et.precos.get(1).centavos,"juncao 113 clube 13,78");
  eq(1398L,et.precos.get(2).centavos,"juncao 113 varejo 13,98");
  // automatica rapida: completa confirma na hora, so varejo
  // rotulado espera passadas, preco unico confirma em 2 iguais
  eq(true,Logica.etiquetaConfirmarAutomatica(et,1,false),
    "automatica completa confirma sem repetir ciclo");
  Logica.Etiqueta soVarejo=Logica.interpretarEtiquetaOcr(
    "CAFE BOM JESUS 500g\nVAREJO 13,98");
  eq(false,Logica.etiquetaConfirmarAutomatica(soVarejo,2,false),
    "automatica so varejo espera atacado clube");
  eq(true,Logica.etiquetaConfirmarAutomatica(soVarejo,1,true),
    "automatica so varejo abre apos passadas");
  Logica.Etiqueta unico=Logica.interpretarEtiquetaOcr(
    "CAFE CABOCLO 500G\nR$ 18,89");
  eq(false,Logica.etiquetaConfirmarAutomatica(unico,1,false),
    "automatica preco unico uma leitura nao abre");
  eq(true,Logica.etiquetaConfirmarAutomatica(unico,2,false),
    "automatica preco unico duas iguais abre");
  // leitura QR rapida (Su: cabia na tela mas demorava reconhecer)
  eq(1280,Logica.escolherLarguraCameraQr(new int[]{640,1280,1920}),"qr camera prefere 1280");
  eq(1440,Logica.escolherLarguraCameraQr(new int[]{1440,1920}),"qr camera evita 1920 pesado");
  eq(1280,Logica.escolherLarguraCameraQr(null),"qr camera padrao 1280");
  eq("rapida",Logica.estrategiaLeituraQr(0),"qr tentativa rapida manda");
  eq("centro",Logica.estrategiaLeituraQr(1),"qr centro as vezes");
  eq("barras",Logica.estrategiaLeituraQr(3),"qr codigo barras da chave raro");
  eq("invertido",Logica.estrategiaLeituraQr(6),"qr invertido raro");
  eq("caprichada",Logica.estrategiaLeituraQr(8),"qr try harder so de vez em quando");
  eq("rapida",Logica.estrategiaLeituraQr(9),"qr ciclo volta pra rapida");
  // mao balancando (Su 18/12/2026): apos ~2s sem ler, caprichada
  // entra mais; antes disso o ciclo e identico ao de sempre
  eq("rapida",Logica.estrategiaLeituraQr(0,500),
    "qr antes de 2s ciclo igual");
  eq("caprichada",Logica.estrategiaLeituraQr(0,2500),
    "qr apos 2s caprichada entra mais cedo");
  eq("caprichada",Logica.estrategiaLeituraQr(4,2500),
    "qr apos 2s caprichada 3x por ciclo");
  eq("rapida",Logica.estrategiaLeituraQr(2,2500),
    "qr apos 2s rapida nao some de vez");
  eq("centro",Logica.estrategiaLeituraQr(1,2500),
    "qr apos 2s centro continua");
  eq("barras",Logica.estrategiaLeituraQr(3,2500),
    "qr apos 2s barras continua");
  eq("invertido",Logica.estrategiaLeituraQr(6,2500),
    "qr apos 2s invertido continua");
  // nitidez do centro: xadrez nitido >> borrado (gradiente suave)
  byte[] xadrez=new byte[200*200],borrado=new byte[200*200];
  for(int yy=0;yy<200;yy++)for(int xx=0;xx<200;xx++){
    xadrez[yy*200+xx]=(byte)(((xx/4+yy/4)%2==0)?30:225);
    borrado[yy*200+xx]=(byte)(110+xx/8+yy/8); }
  double nitXadrez=Logica.nitidezCentro(xadrez,200,200,200);
  double nitBorrado=Logica.nitidezCentro(borrado,200,200,200);
  eq(true,nitXadrez>nitBorrado*10,"nitidez quadro nitido >> borrado");
  eq(0.0,Logica.nitidezCentro(null,200,200,200),"nitidez sem quadro e 0");
  eq(0.0,Logica.nitidezCentro(new byte[10],4,4,4),
    "nitidez quadro pequeno demais e 0");
  // segurar borrado: so muito abaixo da melhor recente e com teto
  eq(true,Logica.segurarQuadroBorrado(10,100,0),
    "segura quadro muito borrado");
  eq(false,Logica.segurarQuadroBorrado(90,100,0),
    "mao firme nao segura, decodifica na hora");
  eq(false,Logica.segurarQuadroBorrado(10,100,400),
    "teto de espera: decodifica o melhor que tiver");
  eq(false,Logica.segurarQuadroBorrado(10,0,0),
    "sem referencia recente nao segura");
  // cenoura da nota dez: 0,390kg, preco/kg 6,49, cheio 2,53 (Su:
  // nao veio valor) — total da nota manda, sem total calcula do kg
  eq(253L,Logica.subtotal(1,649,253L,true,390,0),"cenoura cheio da nota");
  eq(253L,Logica.subtotal(1,649,null,true,390,0),"cenoura sem total calcula kg");
  eq(0L,Logica.subtotal(1,0,null,true,390,0),"peso sem preco nao inventa");
  // ingrediente de receita online (pudim): nome/qtd/unidade
  eq("Leite condensado",Logica.ingredienteReceita("1 lata de leite condensado")[0],"receita leite condensado nome");
  eq("lata",Logica.ingredienteReceita("1 lata de leite condensado")[2],"receita lata unidade");
  eq("3",Logica.ingredienteReceita("3 ovos")[1],"receita ovos qtd");
  eq("Ovos",Logica.ingredienteReceita("3 ovos")[0],"receita ovos nome");
  eq("500",Logica.ingredienteReceita("500 g de carne moída")[1],"receita carne qtd");
  eq("g",Logica.ingredienteReceita("500 g de carne moída")[2],"receita carne unidade");
  eq("Açúcar",Logica.ingredienteReceita("1 xícara de açúcar")[0],"receita acucar nome");
  eq("bolo de fubá",Logica.siteReceita("bolo de fubá Panelinha")[0],"busca receita prato panelinha");
  eq("panelinha.com.br",Logica.siteReceita("bolo de fubá Panelinha")[1],"busca receita dominio panelinha");
  eq("Panelinha",Logica.siteReceita("bolo de fubá Panelinha")[2],"busca receita fonte panelinha");
  eq("tudogostoso.com.br",Logica.siteReceita("pudim tudo gostoso")[1],"busca receita tudogostoso");
  eq("maisgostoso.com.br",Logica.siteReceita("bolo de cenoura Mais Gostoso")[1],"busca receita mais gostoso");
  eq("",Logica.siteReceita("pudim de leite condensado")[1],"busca receita sem site");
  eq("Açúcar",Logica.ingredienteReceita("2 copos (250 ml) de açúcar")[0],"receita copos acucar nome");
  eq("copo",Logica.ingredienteReceita("2 copos (250 ml) de açúcar")[2],"receita copos unidade");
  eq("Óleo",Logica.ingredienteReceita("1 copo de óleo")[0],"receita copo oleo nome");
  eq("Fubá",Logica.ingredienteReceita("1 copo de fubá")[0],"receita copo fuba nome");
  eq(true,Logica.linkDoDominio("https://panelinha.com.br/receita/bolo","panelinha.com.br"),"panelinha link certo");
  eq(true,Logica.linkDoDominio("https://www.panelinha.com.br/receita/bolo","panelinha.com.br"),"panelinha subdominio");
  eq(false,Logica.linkDoDominio("https://www.tudogostoso.com.br/receita/bolo","panelinha.com.br"),"panelinha nao vira tudogostoso");
  eq(false,Logica.linkDoDominio("https://panelinha.com.br.evil.com/bolo","panelinha.com.br"),"panelinha dominio falso nao");
  String[] recFoto=Logica.receitaDeTextoOcr(
    "Pudim de leite condensado\nIngredientes\n1 lata de leite condensado\n3 ovos\nModo de preparo\nBata tudo no liquidificador.\nAsse em banho-maria por 45 minutos.");
  eq("Pudim de leite condensado",recFoto[0],"receita foto nome");
  eq(true,recFoto[1].contains("1 lata de leite condensado"),"receita foto ingredientes");
  eq(true,recFoto[1].contains("3 ovos"),"receita foto ovos");
  eq(true,recFoto[2].contains("banho-maria"),"receita foto preparo");
  String[] recPrint=Logica.receitaDeTextoOcr(
    "Bolo de fuba\n2 copos de acucar\n1 copo de oleo\nMisture os secos e depois os liquidos mexendo bem ate ficar homogeneo.");
  eq("Bolo de fubá",recPrint[0],"receita print nome");
  eq(true,recPrint[1].contains("2 copos"),"receita print ingrediente sem cabecalho");
  eq(true,recPrint[2].contains("Misture"),"receita print preparo sem cabecalho");

  // auditoria: acabou explicito zera, falta so anota
  c=Logica.interpretar("acabou o café");
  eq("FALTA_CASA",c.tipo,"acabou tipo falta casa");
  eq(true,c.acabouExplicito,"acabou explicito marca");
  c=Logica.interpretar("estamos sem café");
  eq(true,c.acabouExplicito,"estamos sem explicito");
  c=Logica.interpretar("falta café");
  eq("FALTA_CASA",c.tipo,"falta tipo falta casa");
  eq(false,c.acabouExplicito,"falta nao zera estoque");
  c=Logica.interpretar("ta faltando café");
  eq(false,c.acabouExplicito,"faltando nao zera estoque");
  eq("Mercearia",Logica.categoriaSugerida("Biscoito de manteiga"),"biscoito manteiga mercearia nao frios");
  eq("Mercearia",Logica.categoriaSugerida("Bolacha de leite"),"bolacha mercearia");
  eq("Frios",Logica.categoriaSugerida("Manteiga"),"manteiga sozinha frios");
  // v2.45: residuo ASR nao vira produto novo; fragrancia espuria sai
  eq("Maionese",Logica.tipoProduto("Maionese as"),"tipo maionese as residuo");
  eq("Maionese",Logica.tipoProduto("Maionese uma"),"tipo maionese uma residuo");
  eq("Maionese",Logica.tipoProduto("Maionese das"),"tipo maionese das residuo");
  eq("",Logica.saborValido("A r"),"sabor a r espurio");
  eq("Lavanda",Logica.saborValido("Lavanda"),"sabor lavanda valido");
  c=Logica.interpretar("maionese heinz por 6,99 peguei 3 unidades");
  eq(3,c.qtd,"voz maionese 3 qtd"); eq("Maionese",c.nome,"voz maionese nome");
  eq("Heinz",c.marca,"voz maionese marca"); eq(699L,c.precoUnit,"voz maionese preco");
  c=Logica.interpretar("3 unidades de maionese heinz por 6,99 cada");
  eq(3,c.qtd,"voz maionese ordem classica qtd");
  c=Logica.interpretar("maionese heinz uma unidade por 6,99");
  eq(1,c.qtd,"voz maionese uma qtd"); eq("Maionese",c.nome,"voz maionese uma nome");
  // v2.46 fonetica contextual: maionese heineken/raiz = Heinz
  c=Logica.interpretar("maionese heineken por 6,99 peguei 3 unidades");
  eq("Maionese",c.nome,"voz maionese heineken nome");
  eq("Heinz",c.marca,"voz maionese heineken marca Heinz");
  eq(3,c.qtd,"voz maionese heineken qtd");
  c=Logica.interpretar("2 unidades de maionese raiz por 6,99 cada");
  eq("Maionese",c.nome,"voz maionese raiz nome");
  eq("Heinz",c.marca,"voz maionese raiz marca Heinz");
  eq("Maionese",Logica.tipoProduto("Maionese heineken"),"tipo maionese heineken");
  eq("Maionese",Logica.tipoProduto("Maionese raiz"),"tipo maionese raiz");
  eq("Heinz",Logica.marcaNoNome("Maionese heineken"),"marca nome heineken contextual");
  eq("Heinz",Logica.extrairMarca("maionese raiz")[1],"extrair marca raiz contextual");
  eq("",Logica.marcaNoNome("Cerveja heineken"),"cerveja heineken nao vira Heinz");
  eq("Raiz",Logica.tipoProduto("Raiz"),"raiz sozinha nao vira Heinz");
  // v2.47 atualizar um toque: ponte provada primeiro, direto reserva
  eq("ponte,direto",String.join(",",
    Logica.ordemEndpoints("ponte","direto")),"atualizar ponte primeiro");
  eq("ponte",String.join(",",
    Logica.ordemEndpoints("ponte","ponte")),"atualizar sem duplicar caminho");
  eq("direto",String.join(",",
    Logica.ordemEndpoints("","direto")),"atualizar so direto se sem ponte");
  // Listas nao abre (Su 18/12/2026): compra livre nao e tela de lista
  eq("falta",Logica.destinoListas("livre"),"listas livre volta semanal");
  eq("falta",Logica.destinoListas("carrinho"),"listas carrinho volta semanal");
  eq("falta",Logica.destinoListas(null),"listas nulo volta semanal");
  eq("falta",Logica.destinoListas("falta"),"listas semanal fica");
  eq("lista",Logica.destinoListas("lista"),"listas mensal fica");
  eq("receitas",Logica.destinoListas("receitas"),"listas receitas fica");
  eq(true,Logica.precosPegueiDiferentes(699,799),"precos diferentes separa");
  eq(false,Logica.precosPegueiDiferentes(699,699),"preco igual soma");
  eq(false,Logica.precosPegueiDiferentes(0,799),"sem preco nao separa");
  // v2.53 regra do destino (Su: "perfeito"): lista aberta manda
  c=Logica.interpretarNaTela("acabou o papel higiênico","lista",false,"lista");
  eq("ADICIONAR",c.tipo,"destino mensal aberta acabou tipo");
  eq("lista",c.destino,"destino mensal aberta acabou entra mensal");
  eq(true,c.acabouExplicito,"destino mensal acabou continua explicito");
  c=Logica.interpretarNaTela("acabou o papel higiênico","falta",false,"falta");
  eq("FALTA_CASA",c.tipo,"destino semanal aberta acabou tipo");
  eq("falta",c.destino,"destino semanal aberta acabou entra semanal");
  c=Logica.interpretarNaTela("anotar na lista semanal acabou o café","lista",false,"lista");
  eq("FALTA_CASA",c.tipo,"destino explicito semanal vence mensal tipo");
  eq("falta",c.destino,"destino explicito semanal vence mensal");
  c=Logica.interpretarNaTela("anotar na lista mensal acabou o café","falta",false,"falta");
  eq("ADICIONAR",c.tipo,"destino explicito mensal vence semanal tipo");
  eq("lista",c.destino,"destino explicito mensal vence semanal");
  c=Logica.interpretarNaTela("2 arroz","lista",false,"lista");
  eq("lista",c.destino,"item falado na mensal entra mensal");
  c=Logica.interpretarNaTela("acabou o café","carrinho",false,"lista");
  eq("lista",c.destino,"carrinho aba mensal acabou entra mensal");
  c=Logica.interpretarNaTela("acabou o café","carrinho",false,"falta");
  eq("falta",c.destino,"carrinho aba semanal acabou entra semanal");
  c=Logica.interpretarNaTela("café","carrinho",false,"livre");
  eq("PEGUEI",c.tipo,"carrinho livre item falado e peguei");
  eq("livre",c.destino,"carrinho livre destino livre");
  c=Logica.interpretarNaTela("acabou o café","estoque",false,"falta");
  eq("FALTA_CASA",c.tipo,"acabou no estoque continua falta casa");
System.out.println(ok+" passaram, "+falhas+" falharam"); if(falhas>0)System.exit(1);
 } }

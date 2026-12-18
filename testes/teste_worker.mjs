// Testes do parser NFC-e do Worker (fixture sanitizada, sem dados pessoais).
import { readFileSync } from "node:fs";
import worker, { parseNfce, chaveValida, itemMarcaDaNota, urlsConsulta, classificarHtml, eanValido, produtoDaBase, produtoDaLoja, produtoDoMercadoLivre, tamanhoDoNome, fundirEstadoServidor, tipoProduto, mesmoProduto, receitaDoJsonLd, siteReceita, linkDoDominio } from "../backend/worker.js";

let ok = 0, falhas = 0;
const eq = (esp, obt, nome) => {
  if (JSON.stringify(esp) === JSON.stringify(obt)) ok++;
  else { falhas++; console.log(`FALHOU ${nome}: esperado=${esp} obtido=${obt}`); }
};

const html = readFileSync(new URL("./fixture-nfce.html", import.meta.url), "utf8");
const nota = parseNfce(html);
eq("SENDAS DISTRIBUIDORA S/A", nota.emitente, "emitente");
eq("Assaí", nota.local, "local sugerido Sendas->Assai");
eq(7, nota.qtdLinhas, "linhas brutas");
eq(4, nota.itens.length, "itens agrupados (macarrao 4 linhas -> 1)");
const macarrao = nota.itens.find((i) => i.nome.toLowerCase().includes("macarrao"));
eq(4, macarrao.qtd, "macarrao qtd agrupada 4");
eq(996, macarrao.totalCentavos, "macarrao total 9,96");
const feijao = nota.itens.find((i) => i.nome.toLowerCase().includes("feijao"));
eq(3, feijao.qtd, "feijao qtd"); eq(749, feijao.precoCentavos, "feijao unit");
const cenoura = nota.itens.find((i) => i.nome.toLowerCase().includes("cenoura"));
eq(true, cenoura.porPeso, "cenoura por peso"); eq(500, cenoura.pesoGramas, "cenoura 500g");
eq(33663, nota.subtotalCentavos, "subtotal 336,63");
eq(1198, nota.descontoCentavos, "desconto 11,98");
eq(32465, nota.totalCentavos, "total 324,65");
eq(32465, nota.subtotalCentavos - nota.descontoCentavos, "336,63-11,98=324,65");
eq(33663, nota.itens.reduce((s, i) => s + i.totalCentavos, 0), "soma itens = subtotal");
const d = new Date(nota.data);
eq("2026-12-13", d.toISOString().slice(0, 10), "data emissao");

// chave: DV mod11 (chave de exemplo valida gerada p/ teste, nao e de ninguem)
function chaveComDv(base43) {
  let soma = 0, peso = 2;
  for (let i = 42; i >= 0; i--) { soma += +base43[i] * peso; peso = peso === 9 ? 2 : peso + 1; }
  const r = soma % 11; return base43 + String(r === 0 || r === 1 ? 0 : 11 - r);
}
const valida = chaveComDv("352612" + "0".repeat(37));
eq(true, chaveValida(valida), "chave valida aceita");
eq(false, chaveValida(valida.slice(0, 43) + String((+valida[43] + 1) % 10)), "chave DV errado recusa");
eq(false, chaveValida("123"), "chave curta recusa");

eq(true, nota.itens.every((i) => i.nome === i.nome.toLowerCase().replace(/^\S/, (c) => c.toUpperCase())),
   "worker nome padrao 1a maiuscula");
// MARCA: item+marca da descricao da nota
eq("Café", itemMarcaDaNota("CAFE CABOC POUCH 500").item, "worker nota cafe item");
eq("Caboclo", itemMarcaDaNota("CAFE CABOC POUCH 500").marca, "worker nota cafe marca");
eq("Camil", itemMarcaDaNota("MAC CAMIL 500G PARAF").marca, "worker nota macarrao marca");
eq("Predilecta", itemMarcaDaNota("M TOM PREDILECT 300G").marca, "worker nota molho marca");
eq("Downy", itemMarcaDaNota("AMAC DOWNY 1,2L BAUN").marca, "worker nota amaciante marca");
eq("Heinz", itemMarcaDaNota("MAIONE HEINZ SC 190G").marca, "worker nota maionese marca");
eq("Vigor", itemMarcaDaNota("REQ VIGOR 400G TRAD").marca, "worker nota requeijao marca");
eq("", itemMarcaDaNota("CENOURA kg").marca, "worker nota cenoura sem marca inventada");
eq("", itemMarcaDaNota("LV RO PO TIX 1,6kg P").marca, "worker nota sabao truncado sem inventar");

// --- defeito 15/12: consulta falhava no aparelho dela ---
// variantes preservam parametros originais do QR (hash da versao 2)
const chaveTeste = valida;
const urlsV2 = urlsConsulta(
  "https://www.nfce.fazenda.sp.gov.br/qrcode?p=" + chaveTeste + "|2|1|1|ABC123HASH", chaveTeste);
eq(true, urlsV2[0].includes(encodeURIComponent(chaveTeste + "|2|1|1|ABC123HASH")),
   "urls preservam p original com hash");
eq(true, urlsV2.some((u) => u.includes(encodeURIComponent(chaveTeste + "|3|1"))),
   "urls incluem variante |3|1");
eq(true, urlsV2.every((u) => !u.includes("|")), "urls sem pipe cru (codificado)");
// parser tolerante: entidades, R$ nos totais, sem codigo, Qtd.
const htmlVariante = `<html><body><div id="u20">MERCADO EXEMPLO LTDA</div>
<div>CNPJ: 00.000.000/0001-00</div><div>Emiss&atilde;o: 15/12/2026 10:00:00</div>
<table><tr><td><span>CAFE CABOC POUCH 500</span><span>Qtd.: 2</span><span>UN: UN</span>
<span>Vl. Unit.: R$ 15,00</span></td><td>Vl. Total R$ 30,00</td></tr>
<tr><td><span>FEIJAO CARIOCA 1KG</span><span>(C&oacute;digo: 111 )</span><span>Qtde.: 1</span>
<span>UN: PC</span><span>Vl. Unit.: 7,49</span></td><td>Vl. Total 7,49</td></tr></table>
<div>Valor total da nota R$ 37,49</div><div>Desconto R$ 0,00</div>
<div>Valor a pagar R$ 37,49</div></body></html>`;
const notaV = parseNfce(htmlVariante);
eq(2, notaV.itens.length, "parser variante acha itens (entidades/R$/sem codigo)");
eq(3749, notaV.totalCentavos, "parser variante total");
eq("Caboclo", notaV.itens[0].marca, "parser variante marca");
// classificacao honesta
eq("captcha", classificarHtml("<html>Confirme que nao sou um robo captcha</html>", null), "classifica captcha");
eq("nao-encontrada", classificarHtml("<html>NFC-e nao encontrada</html>", null), "classifica nao encontrada");
eq("erro-formato", classificarHtml("<html>Formato de QR-Code nao suportado</html>", null), "classifica formato");
eq("itens", classificarHtml(html, nota), "classifica itens");

// nomes crus da nota + peso calculado (print v1.11)
const htmlPeso = `<html><body><div id="u20">MERCADO EXEMPLO LTDA</div>
<div>CNPJ: 00.000.000/0001-00</div><div>Emiss&atilde;o: 15/12/2026 10:00:00</div>
<table><tr><td>MINI SALGADOS MIX KG PAD Qtd.: 0,182 UN: KG Vl. Unit.: R$ 64,90</td>
<td>Vl. Total R$ 11,81</td></tr>
<tr><td>BISC MARILAN MANTEI Qtd.: 2 UN: UN Vl. Unit.: R$ 5,99</td>
<td>Vl. Total R$ 11,98</td></tr></table>
<div>Valor total da nota R$ 23,79</div><div>Valor a pagar R$ 23,79</div></body></html>`;
const notaPeso = parseNfce(htmlPeso);
eq(true, notaPeso.itens[0].porPeso, "worker salgados por peso");
eq(182, notaPeso.itens[0].pesoGramas, "worker salgados 182g");
eq("Mini salgados mix de padaria", notaPeso.itens[0].item, "worker salgados nome limpo");
eq("Biscoito de manteiga", notaPeso.itens[1].item, "worker bisc nome limpo");
eq("Marilan", notaPeso.itens[1].marca, "worker bisc marca");
// desconto por item (cupom da Su); sem discriminacao nao rateia (Su)
const htmlDesc = `<html><body><div id="u20">SENDAS DISTRIBUIDORA S/A</div>
<div>CNPJ: 00.000.000/0001-00</div><div>Emiss&atilde;o: 13/12/2026 10:44:46</div>
<table><tr><td>ARROZ ASSAI CHEF 5kg Qtd.: 1 UN: UN Vl. Unit.: 21,29</td>
<td>Vl. Total 21,29</td></tr>
<tr><td>MAC CAMIL 500G PARAF Qtd.: 4 UN: PC Vl. Unit.: 2,99</td>
<td>Vl. Total 11,96</td><td>Desconto no item 2 - 2,00</td></tr>
<tr><td>M TOM PREDILECT 300G Qtd.: 10 UN: UN Vl. Unit.: 1,59</td>
<td>Vl. Total 15,90</td></tr></table>
<div>Desconto no item 3 - 1,40</div>
<div>Valor total R$: 49,15</div><div>Descontos R$: 3,40</div>
<div>Valor a pagar R$: 45,75</div></body></html>`;
const notaDesc = parseNfce(htmlDesc);
eq(200, notaDesc.itens[1].descontoCentavos, "worker macarrao desconto 2,00");
eq(1196, notaDesc.itens[1].totalCentavos, "worker macarrao cheio");
eq(140, notaDesc.itens[2].descontoCentavos, "worker molho desconto numero item");
eq(0, notaDesc.itens[0].descontoCentavos, "worker arroz sem desconto discriminado");
const notaSemDono = parseNfce(htmlDesc
  .replace("Desconto no item 2 - 2,00", "").replace("Desconto no item 3 - 1,40", ""));
eq(0, notaSemDono.itens.reduce((s, i) => s + i.descontoCentavos, 0),
   "worker sem discriminacao nenhum item ganha desconto");
eq(340, notaSemDono.descontoCentavos, "worker desconto sem dono no total da nota");
const notaEmb = parseNfce(htmlDesc.replace("Vl. Total 11,96", "Vl. Total 9,96")
  .replace("Desconto no item 2 - 2,00", ""));
eq(200, notaEmb.itens[1].descontoCentavos, "worker desconto embutido");
eq(1196, notaEmb.itens[1].totalCentavos, "worker embutido cheio");
// pagina-RESUMO real da SEFAZ-SP: desconto so no rodape, sem dono;
// unitario "6.599"/"10,9"; linha de desconto separada; detalhe
const htmlResumo = `<html><body><div id="u20">SENDAS DISTRIBUIDORA S/A</div>
<div>CNPJ: 00.000.000/0001-00</div><div>Emiss&atilde;o: 13/12/2026 10:44:46</div>
<table id="tabResult">
<tr id="Item + 1"><td><span class="txtTit">MAC CAMIL 500G PARAF</span><span class="RCod">(Código: 7896024210111 )</span><span class="Rqtd"><strong>Qtde.:</strong>4</span><span class="RUN"><strong>UN:</strong> PC</span><span class="RvlUnit"><strong>Vl. Unit.:</strong> 2,99</span></td><td class="txtRight noWrap">Vl. Total 11,96</td></tr>
<tr id="Item + 2"><td><span class="txtTit">TV EXEMPLO 50</span><span class="RCod">(Código: 111 )</span><span class="Rqtd"><strong>Qtde.:</strong>1</span><span class="RUN"><strong>UN:</strong> PC</span><span class="RvlUnit"><strong>Vl. Unit.:</strong> 6.599</span></td><td class="txtRight noWrap">Vl. Total 6.599,00</td></tr>
<tr id="Item + 3"><td><span class="txtTit">CHIP EXEMPLO</span><span class="RCod">(Código: 222 )</span><span class="Rqtd"><strong>Qtde.:</strong>1</span><span class="RUN"><strong>UN:</strong> PC</span><span class="RvlUnit"><strong>Vl. Unit.:</strong> 10,9</span></td><td class="txtRight noWrap">Vl. Total 10,90</td></tr></table>
<div>Valor total R$: 6.621,86</div><div>Descontos R$: 11,98</div>
<div>Valor a pagar R$: 6.609,88</div></body></html>`;
const notaResumo = parseNfce(htmlResumo);
eq(3, notaResumo.itens.length, "worker resumo itens unitario 6.599/10,9");
eq(1198, notaResumo.descontoCentavos, "worker resumo desconto rodape");
eq(0, notaResumo.descontoDiscriminadoCentavos, "worker resumo nao discrimina");
eq(1198, notaResumo.descontoSemDonoCentavos, "worker resumo sem dono total");
const htmlSep = htmlDesc.replace("<td>Desconto no item 2 - 2,00</td>", "")
  .replace("</tr>\n<tr><td>M TOM", "</tr><tr><td>Desconto no item - 2,00</td></tr><tr><td>M TOM");
eq(200, parseNfce(htmlSep).itens[1].descontoCentavos,
   "worker desconto tr separada gruda no item");
eq("Suco Tang uva", itemMarcaDaNota("REF TANG UVA 25G").item, "worker ref tang uva limpo");
eq("Ajinomoto", itemMarcaDaNota("SAZON NORDESTE 60G").marca, "worker sazon ajinomoto");
// DANFE da consulta completa: item em duas linhas, um por unidade
const htmlDanfe = `<html><body>
<div>DOCUMENTO AUXILIAR DA NOTA FISCAL DE CONSUMIDOR ELETRÔNICA</div>
<div>SENDAS DISTRIBUIDORA S/A</div><div>CNPJ: 00.000.000/0001-00</div>
<table>
<tr><td>ARROZ ASSAI CHEF 5kg (Código: 1321777 )</td><td>Vl. Total</td></tr>
<tr><td>Qtde.:1 UN: Un Vl. Unit.: 21,29</td><td>21,29</td></tr>
<tr><td>MAC CAMIL 500G PARAF (Código: 1217842 )</td><td>Vl. Total</td></tr>
<tr><td>Qtde.:1 UN: PC Vl. Unit.: 2,99</td><td>2,99</td></tr>
<tr><td>MAC CAMIL 500G PARAF (Código: 1217842 )</td><td>Vl. Total</td></tr>
<tr><td>Qtde.:1 UN: PC Vl. Unit.: 2,99 Vl. Desconto: 0,50</td><td>2,99</td></tr>
</table><div>Qtd. total de itens: 3</div>
<div>Valor total R$: 27,27</div><div>Descontos R$: 1,00</div>
<div>Valor a pagar R$: 26,27</div></body></html>`;
const notaDanfe = parseNfce(htmlDanfe);
eq(2, notaDanfe.itens.length, "worker danfe itens agrupados");
eq(3, notaDanfe.qtdLinhas, "worker danfe linhas por unidade");
eq(598, notaDanfe.itens[1].totalCentavos, "worker danfe macarrao total");
eq(50, notaDanfe.itens[1].descontoCentavos, "worker danfe desconto rotulado");
eq(100, notaDanfe.descontoCentavos, "worker danfe desconto rodape");
eq(50, notaDanfe.descontoSemDonoCentavos, "worker danfe restante sem dono");
// PC hospedado removido (18/12/2026): rotas nao existem mais
{
  const env = { TOKEN: "tok-teste", MERCADO_KV: {
    get: async () => null, put: async () => {} } };
  const H = { Authorization: "Bearer tok-teste" };
  for (const rota of ["/pc", "/pc-versao", "/pc/" + "0".repeat(40)])
    for (const metodo of ["GET", "PUT"])
      eq(true, [401, 404].includes((await worker.fetch(new Request(
        "https://x" + rota, { method: metodo, headers: H,
          body: metodo === "PUT" ? "{}" : undefined }), env)).status),
        "worker " + metodo + " " + rota + " removido");
}
// codigo de barras do produto: valida EAN e le a base publica
eq(true, eanValido("7896369163981"), "worker ean13 valido");
eq(false, eanValido("7896369163982"), "worker ean dv errado recusa");
eq({ encontrado: true, nome: "Creme restaurador para os pés",
     marca: "Hidramais", tamanho: "220 g", fragrancia: "", fonte: "Open Beauty Facts" },
   produtoDaBase({ status: 1, product: {
     product_name_pt: "Creme restaurador para os pés",
     brands: "Hidramais, Outra", quantity: "220 g" } },
     "Open Beauty Facts"),
   "worker produto da base nome/marca/tamanho");
eq({ encontrado: true, nome: "Molho de tomate",
     marca: "Stella Doro", tamanho: "300 g", fragrancia: "", fonte: "Open Food Facts" },
   produtoDaBase({ status: 1, product: {
     product_name_pt: "Molho de tomate tradicional stella doro sache 300g",
     brands: "STELLA DORO", quantity: "300 g" } }, "Open Food Facts"),
   "worker nome cru da base limpa e nao duplica molho");
eq(null, produtoDaBase({ status: 0 }, "Open Food Facts"),
   "worker produto nao achado nao inventa");
// 2a onda internet: loja VTEX so aceita SKU com o mesmo EAN
eq({ encontrado: true, nome: "Creme Restaurador para Pés",
     marca: "Hidramais", tamanho: "220 g", fragrancia: "", fonte: "Drogasil" },
   produtoDaLoja([{ productName: "Creme Restaurador para Pés Hidramais 220g",
     brand: "Hidramais", items: [{ ean: "7896369163981" }] }],
     "7896369163981", "Drogasil"),
   "worker loja VTEX acha pelo EAN e limpa nome");
eq(null, produtoDaLoja([{ productName: "Outro", brand: "X",
     items: [{ ean: "7890000000000" }] }], "7896369163981", "Drogasil"),
   "worker loja VTEX EAN diferente nao inventa");
eq({ encontrado: true, nome: "Molho de tomate", marca: "Stella Doro",
     tamanho: "300 g", fragrancia: "", fonte: "Mercado Livre" },
   produtoDoMercadoLivre({ results: [{ name:
     "Molho De Tomate Tradicional Stella Doro Sache 300g",
     attributes: [{ id: "BRAND", value_name: "Stella Doro" },
       { id: "GTIN", value_name: "7898930142197" }] }] },
     "7898930142197"),
   "worker mercado livre acha pelo GTIN e limpa nome");
eq(null, produtoDoMercadoLivre({ results: [{ name: "Outro",
     attributes: [{ id: "GTIN", value_name: "7890000000000" }] }] },
     "7898930142197"),
   "worker mercado livre GTIN diferente nao inventa");
eq("1,2 L", tamanhoDoNome("Amaciante 1,2L"), "worker tamanho do nome");
// trava: cliente colapsado nao apaga sabor guardado no servidor
{
  const guardado = { estoque: [{ nome: "Suco em pó", tem: 14, atualizadoEm: 100,
    variantes: [
      { marca: "Mid", sabor: "baunilha e limão", tem: 3, atualizadoEm: 100 },
      { marca: "Mid", sabor: "maracujá", tem: 2, atualizadoEm: 100 },
      { marca: "Tang", sabor: "uva", tem: 3, atualizadoEm: 100 }] }] };
  const colapsado = { estoque: [{ nome: "Suco em pó", tem: 5, atualizadoEm: 200,
    variantes: [
      { marca: "Mid", sabor: "maracujá", tem: 2, atualizadoEm: 200 },
      { marca: "Tang", sabor: "uva", tem: 3, atualizadoEm: 200 }] }] };
  const fundido = fundirEstadoServidor(guardado, colapsado);
  eq(3, fundido.estoque[0].variantes.length,
     "worker PUT nao apaga sabor baunilha e limao");
  eq(8, fundido.estoque[0].tem, "worker tem soma variantes fundidas");
}
// fusao servidor: copia nova sem EAN nao apaga o codigo
{
  const guardado = { itens: [{ id: "a", nome: "Papel toalha",
      atualizadoEm: 100, codigoBarras: "7896061920202" }],
    estoque: [{ nome: "Feijão", tem: 3, atualizadoEm: 100,
      variantes: [{ marca: "Saboroso", tem: 3, atualizadoEm: 100,
        codigoBarras: "7896584300079" }] }] };
  const novo = { itens: [{ id: "a", nome: "Papel toalha",
      atualizadoEm: 200 }],
    estoque: [{ nome: "Feijão", tem: 3, atualizadoEm: 200,
      variantes: [{ marca: "Saboroso", tem: 3, atualizadoEm: 200 }] }] };
  const fundido = fundirEstadoServidor(guardado, novo);
  eq("7896061920202", fundido.itens[0].codigoBarras,
     "worker fusao lista nao perde ean");
  eq("7896584300079", fundido.estoque[0].variantes[0].codigoBarras,
     "worker fusao variante nao perde ean");
}

// fusao servidor: Atum solido x Atum e o mesmo item
{
  const f=fundirEstadoServidor(
    {estoque:[{nome:"Atum sólido",tem:1,atualizadoEm:100,variantes:[{marca:"Robinson Crusoe",tem:1,atualizadoEm:100}]}]},
    {estoque:[{nome:"Atum",tem:1,atualizadoEm:200,variantes:[{marca:"Robinson Crusoe",tem:1,atualizadoEm:200}]}]});
  eq(1,f.estoque.length,"worker atum canonico um so");
}
// ---------- regra unica do produto (Su, 17/12/2026) ----------
// mesmos casos espelhados no teste do CLI
eq("atum", tipoProduto("Atum sólido", "Robinson Crusoe").tipo,
   "worker regra atum solido tipo atum");
eq(true, mesmoProduto(
    {nome:"Atum sólido", marca:"Robinson Crusoe"},
    {nome:"Atum", marca:"Gomes da Costa"}),
   "worker regra atum marcas diferentes mesmo produto");
eq("requeijao", tipoProduto("Requeijão cremoso", "Vigor").tipo,
   "worker regra requeijao cremoso");
eq("tempero", tipoProduto("Tempero Sazón nordeste", "Ajinomoto").tipo,
   "worker regra tempero sazon");
eq("molho de tomate", tipoProduto("Molho tradicional", "Quero").tipo,
   "worker regra molho tradicional");
eq(["suco em po", "guaraná"],
   [tipoProduto("Refresco em pó guanana", "Tang").tipo,
    tipoProduto("Refresco em pó guanana", "Tang").sabor],
   "worker regra suco em po sabor separado");
eq(false, mesmoProduto(
    {nome:"Suco em pó", sabor:"limão", marca:"Tang"},
    {nome:"Suco em pó", sabor:"guaraná", marca:"Tang"}),
   "worker regra sabores diferentes nao sao o mesmo");
eq(true, mesmoProduto(
    {nome:"Óleo", marca:"Vitaliv"},
    {nome:"Óleo de soja", marca:"Soya"}),
   "worker regra oleo duas marcas mesmo tipo");
eq(false, mesmoProduto(
    {nome:"Óleo composto", marca:"Dom Pedro"},
    {nome:"Óleo de soja", marca:"Soya"}),
   "worker regra oleo composto nao funde com oleo de soja");
eq(false, mesmoProduto(
    {nome:"Amaciante", marca:"Downy", tamanhoEmbalagem:"500 ml"},
    {nome:"Amaciante", marca:"Comfort", tamanhoEmbalagem:"1,2 L"}),
   "worker regra amaciante 500ml x 1,2L nao compara");
eq(true, mesmoProduto(
    {nome:"Amaciante", marca:"Downy", tamanhoEmbalagem:"500 ml"},
    {nome:"Amaciante", marca:"Comfort", tamanhoEmbalagem:"500 ml"}),
   "worker regra estoque amaciante outra marca mesmo recipiente");
eq(false, mesmoProduto(
    {nome:"Amaciante", marca:"Downy", tamanhoEmbalagem:"500 ml"},
    {nome:"Amaciante", marca:"Comfort", tamanhoEmbalagem:"500 ml"},
    {comparativo:true}),
   "worker regra comparativo marca diferente nao compara");
eq(false, mesmoProduto(
    {nome:"Amaciante", marca:"Downy", tamanhoEmbalagem:"500 ml"},
    {nome:"Amaciante", marca:"Downy", tamanhoEmbalagem:"1,2 L"},
    {comparativo:true}),
   "worker regra comparativo downy tamanho diferente fora");
eq(true, mesmoProduto(
    {nome:"Café", marca:"Caboclo", tamanhoEmbalagem:"500 g"},
    {nome:"Café", marca:"Caboclo", tamanhoEmbalagem:"500 g"},
    {comparativo:true}),
   "worker regra comparativo mesma marca e tamanho compara");
eq(true, mesmoProduto(
    {nome:"Refresco em pó", sabor:"uva", marca:"Tang"},
    {nome:"Suco em pó", sabor:"uva", marca:"Tang"}),
   "worker regra refresco em po e suco em po");
eq(false, mesmoProduto(
    {nome:"Feijão carioca", marca:"Saboroso"},
    {nome:"Feijão preto", marca:"Saboroso"}),
   "worker regra feijao carioca nao e feijao preto");
eq(false, mesmoProduto(
    {nome:"Amaciante", marca:"Downy", tamanhoEmbalagem:"500 ml"},
    {nome:"Amaciante", marca:"Downy"}),
   "worker regra um com tamanho outro sem nao e o mesmo");
eq(true, mesmoProduto(
    {nome:"Amaciante", marca:"Downy", tamanhoEmbalagem:"500 ml",
     codigoNota:"1274805"},
    {nome:"Amaciante", marca:"Downy", codigoNota:"1274805"},
    {comparativo:true}),
   "worker regra comparativo codigo nota ja existente casa");
eq(true, mesmoProduto(
    {nome:"Papel higiênico", tamanhoEmbalagem:"12 un"},
    {nome:"Papel higiênico ultra folhas", tamanhoEmbalagem:"12 rolos"}),
   "worker regra papel 12 un = 12 rolos");
// fusao: oleo duas marcas um recipiente, composto separado
{
  const f = fundirEstadoServidor(
    {estoque:[
      {nome:"Óleo", meta:2, minimo:1, atualizadoEm:100,
       marcaPreferida:"Vitaliv",
       variantes:[{marca:"Vitaliv", tem:2, atualizadoEm:100}]},
      {nome:"Óleo composto", meta:1, atualizadoEm:100,
       marcaPreferida:"Dom Pedro",
       variantes:[{marca:"Dom Pedro", tem:2, atualizadoEm:100}]}]},
    {estoque:[
      {nome:"Óleo de soja", meta:2, atualizadoEm:200,
       marcaPreferida:"Soya",
       variantes:[{marca:"Soya", tem:2, atualizadoEm:200,
                   tamanhoEmbalagem:"900 ml"}]}]});
  eq(2, f.estoque.filter((i) => !i.excluido).length,
     "worker regra oleo um recipiente + composto separado");
  const oleo = f.estoque.find((i) => i.nome.startsWith("Óleo de")
    || i.nome === "Óleo");
  eq(4, oleo.tem, "worker regra oleo total das duas marcas");
  eq(2, oleo.variantes.filter((v) => !v.excluido).length,
     "worker regra oleo variantes por marca");
}
// fusao: EAN marca nova entra no tipo existente, sem item novo
{
  const f = fundirEstadoServidor(
    {estoque:[{nome:"Molho de tomate", meta:10, minimo:3, atualizadoEm:100,
       marcaPreferida:"Predilecta",
       variantes:[{marca:"Predilecta", tem:16, atualizadoEm:100,
                   tamanhoEmbalagem:"300 g"}]}]},
    {estoque:[{nome:"Molho de tomate tradicional stella doro sache 300g",
       atualizadoEm:200, marcaPreferida:"Stella Doro",
       variantes:[{marca:"Stella Doro", tem:1, atualizadoEm:200,
                   tamanhoEmbalagem:"300 g",
                   codigoBarras:"7898930142197"}]}]});
  eq(1, f.estoque.filter((i) => !i.excluido).length,
     "worker regra ean marca nova sem item novo");
  eq(17, f.estoque[0].tem, "worker regra ean marca nova total preservado");
  const stella = f.estoque[0].variantes.find((v) => v.marca === "Stella Doro");
  eq("7898930142197", stella.codigoBarras,
     "worker regra ean na variante certa");
  const pred = f.estoque[0].variantes.find((v) => v.marca === "Predilecta");
  eq(undefined, pred.codigoBarras, "worker regra ean nao vaza pra outra marca");
}
// mesmo EAN em dois lugares (lista ids diferentes) nao duplica
{
  const f = fundirEstadoServidor(
    {itens:[{id:"a", nome:"Molho tradicional", qtd:1, atualizadoEm:100,
             marcaPreferida:"Stella Doro",
             codigoBarras:"7898930142197"}]},
    {itens:[{id:"b", nome:"Molho de tomate", qtd:1, atualizadoEm:200,
             marcaPreferida:"Stella Doro", tamanhoEmbalagem:"300 g",
             codigoBarras:"7898930142197"}]});
  eq(1, f.itens.filter((i) => !i.excluido).length,
     "worker regra mesmo ean dois lugares um item so");
}
// amaciante 500 e 1,2: variantes no mesmo recipiente, produto estrito nao
{
  const f = fundirEstadoServidor(
    {estoque:[{nome:"Amaciante", meta:1, atualizadoEm:100,
       marcaPreferida:"Downy",
       variantes:[{marca:"Downy", tem:1, atualizadoEm:100,
                   tamanhoEmbalagem:"500 ml"}]}]},
    {estoque:[{nome:"Amaciante", meta:1, atualizadoEm:200,
       marcaPreferida:"Comfort",
       variantes:[{marca:"Comfort", tem:1, atualizadoEm:200,
                   tamanhoEmbalagem:"1,2 L"}]}]});
  eq(1, f.estoque.filter((i) => !i.excluido).length,
     "worker regra amaciante um recipiente");
  eq(2, f.estoque[0].variantes.filter((v) => !v.excluido).length,
     "worker regra amaciante variantes por tamanho");
  eq(2, f.estoque[0].tem, "worker regra amaciante total preservado");
}
// suco duplicado por sabor nao infla nem apaga sabor
{
  const f = fundirEstadoServidor(
    {estoque:[{nome:"Suco em pó", meta:15, atualizadoEm:200,
       variantes:[
         {marca:"Tang", sabor:"uva", tem:2, atualizadoEm:200},
         {marca:"Tang", sabor:"limão", tem:3, atualizadoEm:200}]}]},
    {estoque:[
      {nome:"Suco uva", meta:3, atualizadoEm:100, marcaPreferida:"Tang",
       variantes:[{marca:"Tang", tem:3, atualizadoEm:100}]},
      {nome:"Suco limão", meta:3, atualizadoEm:100, marcaPreferida:"Tang",
       variantes:[{marca:"Tang", tem:3, atualizadoEm:100}]}]});
  eq(1, f.estoque.filter((i) => !i.excluido).length,
     "worker regra suco sabores um recipiente");
  eq(5, f.estoque[0].tem, "worker regra suco duplicado nao infla");
}
// regressao 17/12/2026: remoto antigo nao ressuscita duplicado
// nem derruba meta do tipo; sabores distintos somam meta
{
  const mkSabor = (nome, ts = 100) => ({nome, meta: 3, minimo: 1,
    atualizadoEm: ts, marcaPreferida: "Tang",
    variantes: [{marca: "Tang", tem: 3, atualizadoEm: ts}]});
  const f = fundirEstadoServidor(
    {estoque: [
      {id: "acucar-ref", nome: "Açúcar refinado", meta: 4, minimo: 1,
       atualizadoEm: 200, marcaPreferida: "Assaí Chef",
       variantes: [{marca: "Assaí Chef", tem: 3, atualizadoEm: 200}]},
      {id: "acucar", nome: "Açúcar", meta: 3, excluido: true,
       atualizadoEm: 200, marcaPreferida: "Assaí Chef",
       variantes: [{marca: "Assaí Chef", tem: 0, atualizadoEm: 200}]},
      {id: "suco-po", nome: "Suco em pó", meta: 15, minimo: 4,
       atualizadoEm: 200,
       variantes: [{marca: "Tang", sabor: "limão", tem: 3,
                    atualizadoEm: 200},
                   {marca: "Tang", sabor: "uva", tem: 2,
                    atualizadoEm: 200}]}]},
    {estoque: [
      {id: "acucar", nome: "Açúcar", meta: 3, atualizadoEm: 100,
       marcaPreferida: "Assaí Chef",
       variantes: [{marca: "Assaí Chef", tem: 3, atualizadoEm: 100}]},
      mkSabor("Suco limão", 300), mkSabor("Suco uva", 100)]});
  const ativos = f.estoque.filter((i) => !i.excluido);
  eq(2, ativos.length, "worker fusao remoto duplicado sem ressuscitar");
  eq(3, ativos.find((i) => i.nome.includes("Açúcar")).tem,
     "worker fusao duplicado exato sem dobrar");
  const suco = ativos.find((i) => i.nome === "Suco em pó");
  eq(15, suco.meta, "worker meta do tipo preservada");
  eq(4, suco.minimo, "worker minimo do tipo preservado");
  eq(5, suco.tem, "worker sabor duplicado sem inflar");
  const soma = fundirEstadoServidor(
    {estoque: [mkSabor("Suco limão"), mkSabor("Suco guaraná")]},
    {estoque: [mkSabor("Suco uva")]});
  eq(9, soma.estoque[0].meta, "worker sabores distintos somam meta");
  eq(3, soma.estoque[0].minimo, "worker sabores distintos somam minimo");
  const mesmo = fundirEstadoServidor(
    {estoque: [mkSabor("Suco limão")]}, {estoque: [mkSabor("Suco limão")]});
  eq(3, mesmo.estoque[0].meta, "worker mesmo sabor meta max sem dobrar");
  const lap = fundirEstadoServidor(
    {estoque: [{nome: "Açúcar", meta: 3, excluido: true,
                atualizadoEm: 300,
                variantes: [{marca: "Assaí Chef", tem: 0,
                             atualizadoEm: 300}]},
               {nome: "Suco Tang limão", meta: 3, excluido: true,
                atualizadoEm: 300, marcaPreferida: "Tang",
                variantes: [{marca: "Tang", tem: 3,
                             atualizadoEm: 300}]}]},
    {estoque: [{nome: "Açúcar refinado", meta: 4, minimo: 1,
                atualizadoEm: 100,
                variantes: [{marca: "Assaí Chef", tem: 3,
                             atualizadoEm: 100}]},
               {nome: "Suco em pó", meta: 15, minimo: 4,
                atualizadoEm: 100,
                variantes: [{marca: "Tang", sabor: "limão", tem: 3,
                             atualizadoEm: 100}]}]});
  eq(["Suco em pó"],
     lap.estoque.filter((i) => !i.excluido).map((i) => i.nome),
     "worker lapide tipo mata antigo, lapide sabor nao mata recipiente");
}

// regressao 17/12/2026 (pos-dedup, estado real): recipiente com o
// MESMO id do duplicado de sabor e lapides de sabor meta3; meta
// virava soma dos sabores (6/15 -> 9 -> 6). Edicao explicita mais
// nova do recipiente vence (inclusive baixar), ciclo estavel.
{
  const mkSaborId = (nome, id, ts = 100) => ({id, nome, meta: 3,
    minimo: 1, atualizadoEm: ts, marcaPreferida: "Tang",
    variantes: [{marca: "Tang", tem: 3, atualizadoEm: ts}]});
  const estadoReal = (meta = 6, minimo = 2, ts = 200, carimbo) => {
    const cont = {id: "suco-limao", nome: "Suco em pó", meta, minimo,
      atualizadoEm: ts,
      variantes: [["limão", 3], ["guaraná", 3], ["uva", 3],
        ["baunilha e limão", 3], ["maracujá", 2]].map(([sabor, tem]) =>
        ({marca: "Tang", sabor, tem, atualizadoEm: ts}))};
    if (carimbo) cont.metaAtualizadoEm = carimbo;
    return {estoque: [cont,
      mkSaborId("Suco limão", "suco-limao"),
      mkSaborId("Suco guaraná", "suco-guarana"),
      mkSaborId("Suco uva", "suco-uva"),
      {nome: "Suco Tang limão", meta: 3, excluido: true,
       atualizadoEm: 300, marcaPreferida: "Tang",
       variantes: [{marca: "Tang", tem: 3, atualizadoEm: 300}]}]};
  };
  const sucoAtivo = (e) => e.estoque.filter((i) => !i.excluido);
  let servidor = estadoReal();
  for (let ciclo = 0; ciclo < 3; ciclo++) {
    servidor = fundirEstadoServidor(servidor, estadoReal());
    const ativos = sucoAtivo(servidor);
    eq(1, ativos.length, `worker ciclo real um recipiente ${ciclo}`);
    eq([6, 2, 14], [ativos[0].meta, ativos[0].minimo, ativos[0].tem],
       `worker ciclo real meta estavel ${ciclo}`);
  }
  for (const [meta, minimo] of [[15, 4], [10, 2]]) {
    let srv = estadoReal(15, 4, 200);
    for (let ciclo = 0; ciclo < 3; ciclo++) {
      srv = fundirEstadoServidor(srv,
        estadoReal(meta, minimo, 500, 500));
      const ativos = sucoAtivo(srv);
      eq([meta, minimo, 14],
         [ativos[0].meta, ativos[0].minimo, ativos[0].tem],
         `worker edicao explicita ${meta}/${minimo} ciclo ${ciclo}`);
      // remoto antigo volta (duplicados/lapides meta3)
      srv = fundirEstadoServidor(estadoReal(15, 4, 200), srv);
      const depois = sucoAtivo(srv);
      eq([meta, minimo], [depois[0].meta, depois[0].minimo],
         `worker remoto antigo nao derruba ${meta}/${minimo} ${ciclo}`);
    }
  }
}

// fragrancia no /produto
eq("Rosas Brancas e Avelã", tipoProduto("Sabonete Flor de Ypê Rosas Brancas e Avelã 85g","Ypê").fragrancia, "worker fragrancia rosas");
eq("Sabonete", tipoProduto("Flor de Ypê Frésia e Pêssego 85g","Ypê").nome, "worker sabonete nome");
eq("Gardênia e Argan", produtoDaBase({status:1,product:{product_name_pt:"Sabonete Flor de Ypê Gardênia e Argan 85g",brands:"Ypê",quantity:"85 g"}},"base").fragrancia, "worker produto base fragrancia");
eq("", tipoProduto("Sabonete Ypê 85g","Ypê").fragrancia, "worker base so marca sem fragrancia");
eq(true, mesmoProduto({nome:"Sabonete",marca:"Ypê",tamanhoEmbalagem:"85 g"},{nome:"Sabonete",marca:"Ypê",sabor:"Rosas Brancas e Avelã",tamanhoEmbalagem:"85 g"},{comparativo:true}), "worker comparativo sem fragrancia casa");
eq(false, mesmoProduto({nome:"Sabonete",marca:"Ypê",sabor:"Frésia e Pêssego",tamanhoEmbalagem:"85 g"},{nome:"Sabonete",marca:"Ypê",sabor:"Gardênia e Argan",tamanhoEmbalagem:"85 g"},{comparativo:true}), "worker fragrancia diferente nao casa");
{
  const antigo={itens:[{id:"i1",nome:"Arroz",atualizadoEm:1}],
    historico:[{id:"h1",atualizadoEm:1}],referencias:{cafe:1889}};
  const zerado={resetEm:9999999999999,limiteCentavos:30000,
    itens:[{id:"i1",nome:"Arroz",excluido:true,atualizadoEm:9999999999999}],
    historico:[{id:"h1",excluido:true,atualizadoEm:9999999999999}],
    referencias:{}};
  eq(true,fundirEstadoServidor(antigo,zerado).itens[0].excluido,
    "worker reset nao ressuscita item");
  eq({},fundirEstadoServidor(zerado,antigo).referencias,
    "worker reset referencias vazias");
}
{
  const tomb={resetEm:999,historico:[{id:"h1",excluido:true,resetEm:999,atualizadoEm:999,qrConfirmado:true}]};
  const ativo={resetEm:999,historico:[{id:"h1",excluido:false,atualizadoEm:999,qrConfirmado:true}]};
  eq(true,fundirEstadoServidor(tomb,ativo).historico[0].excluido,
    "worker reset empate lapide QR vence");
}
{
  const comFoto={fotosEtiqueta:[{id:"e1",data:10,atualizadoEm:10,jpegBase64:"Zm90bw==",nome:"Amaciante"}]};
  const antiga={fotosEtiqueta:[]};
  eq(1,fundirEstadoServidor(comFoto,antiga).fotosEtiqueta.length,
    "worker foto etiqueta nao some cliente antigo");
  eq(1,fundirEstadoServidor(antiga,comFoto).fotosEtiqueta.length,
    "worker foto etiqueta entra do cliente novo");
}
{
  const guardado={resetEm:999,historico:[{id:"h1",excluido:true,atualizadoEm:999}],
    referencias:{leite:459},referenciasTamanho:{leite:"volume:1000"}};
  const novo={resetEm:999,historico:[{id:"h1",excluido:true,atualizadoEm:999}],
    referencias:{leite:459}};
  eq({},fundirEstadoServidor(guardado,novo).referencias,
    "worker referencia orfa pre-reset limpa");
}
{
  const tomb={resetEm:1000,historico:[{id:"qr-nov",excluido:true,resetEm:1000,atualizadoEm:1000,qrConfirmado:true,totalCentavos:29518,itens:[{nome:"Cafe",atualizadoEm:500}]}]};
  const ativa={resetEm:1000,historico:[{id:"qr-nov",excluido:false,qrConfirmado:true,totalCentavos:29518,itens:[{nome:"Cafe",atualizadoEm:2000}]}]};
  eq(false,fundirEstadoServidor(tomb,ativa).historico[0].excluido,
    "worker novembro pos-reset vence lapide");
  eq(false,fundirEstadoServidor(ativa,tomb).historico[0].excluido,
    "worker novembro pos-reset ordem inversa");
  const engolida={resetEm:1000,historico:[{id:"qr-nov",excluido:true,resetEm:1000,atualizadoEm:1000,qrConfirmado:true,itens:[{nome:"Cafe",atualizadoEm:2000}]}]};
  eq(false,fundirEstadoServidor(engolida,engolida).historico[0].excluido,
    "worker recupera novembro engolida");
  eq(true,fundirEstadoServidor(tomb,tomb).historico[0].excluido,
    "worker lapide antiga nao ressuscita");
}
{
  const htmlRec='<script type="application/ld+json">{"@type":"Recipe","name":"Pudim de leite condensado","recipeIngredient":["1 lata de leite condensado","3 ovos"],"recipeInstructions":[{"@type":"HowToStep","text":"Bata tudo."},{"@type":"HowToStep","text":"Asse em banho-maria."}]}</script>';
  const rec=receitaDoJsonLd(htmlRec,"https://www.exemplo.com.br/pudim");
  eq("Pudim de leite condensado",rec.nome,"worker receita nome");
  eq(2,rec.ingredientes.length,"worker receita ingredientes");
  eq(true,rec.preparo.includes("banho-maria"),"worker receita preparo");
  eq("exemplo.com.br",rec.fonte,"worker receita fonte");
  eq(null,receitaDoJsonLd("<html>sem receita</html>","https://x.com"),"worker sem jsonld nao inventa");
  eq("bolo de fubá",siteReceita("bolo de fubá Panelinha").prato,"worker busca prato panelinha");
  eq("panelinha.com.br",siteReceita("bolo de fubá Panelinha").dominio,"worker busca dominio panelinha");
  eq("maisgostoso.com.br",siteReceita("bolo Mais Gostoso").dominio,"worker busca mais gostoso");
  eq("",siteReceita("pudim de leite condensado").dominio,"worker busca sem site");
  eq(true,linkDoDominio("https://panelinha.com.br/bolo","panelinha.com.br"),"worker panelinha link certo");
  eq(false,linkDoDominio("https://www.tudogostoso.com.br/bolo","panelinha.com.br"),"worker panelinha nao troca fonte");
}
{
  const guardado={faltas:[{id:"f1",nome:"Água mineral",qtd:1,excluido:false,atualizadoEm:1000}]};
  const novo={faltas:[{id:"f1",nome:"Água mineral",qtd:1,excluido:true,automatica:false,excluidaManual:true,assinaturaEstoque:"",atualizadoEm:2000}]};
  eq(true,fundirEstadoServidor(guardado,novo).faltas[0].excluido,
    "worker lapide manual agua vence copia antiga");
  const muitas={faltas:Array.from({length:5},(_,k)=>({id:"c"+k,nome:"Café",qtd:1,excluido:true,automatica:true,atualizadoEm:1000+k}))};
  eq(1,fundirEstadoServidor(muitas,muitas).faltas.length,
    "worker compacta lapides automaticas cafe");
  const sep={faltas:[
    {id:"o1",nome:"Ovos",qtd:1,excluido:false,atualizadoEm:1000},
    {id:"o2",nome:"Ovos",qtd:3,excluido:false,origem:"receita",receitaNome:"Pudim",atualizadoEm:2000}]};
  eq(2,fundirEstadoServidor(sep,sep).faltas.filter(f=>!f.excluido).length,
    "worker receita separada da falta normal");
}
{
  const leite={faltas:[
    {id:"a",nome:"Leite",qtd:2,automatica:true,origem:"estoque",atualizadoEm:1000},
    {id:"b",nome:"Leite",qtd:1,automatica:false,tamanhoEmbalagem:"1 L",atualizadoEm:2000}]};
  const ativas=fundirEstadoServidor(leite,leite).faltas.filter(f=>!f.excluido);
  eq(1,ativas.length,"worker leite duplicado uma linha");
  eq(3,ativas[0].qtd,"worker leite soma 1+2");
}
{
  // video v2.39: lapide de dedupe empatada matava item novo do
  // catalogo na fusao seguinte (contador 10 vira 7)
  const cen={faltas:[
    {id:"velha",nome:"Cenoura",qtd:1,excluido:true,excluidaManual:true,atualizadoEm:1000},
    {id:"nova",nome:"Cenoura",qtd:1,tamanhoEmbalagem:"1 kg",atualizadoEm:2000}]};
  const f1=fundirEstadoServidor(cen,cen);
  eq(1,f1.faltas.filter(f=>!f.excluido).length,"worker lapide dedupe nao mata item novo");
  const f2=fundirEstadoServidor(f1,f1);
  eq(1,f2.faltas.filter(f=>!f.excluido).length,"worker fusao seguinte mantem contador");
}

// ===== auditoria 17/12/2026 =====
{
  // escalares por carimbo: copia antiga nao sobrescreve novo
  const guardado={limiteCentavos:50000,limiteAtualizadoEm:2000,
    localCompra:"Assaí",localCompraEm:2000,atualizadoEm:2000,
    organizacaoVersao:4,itens:[],faltas:[],estoque:[],historico:[]};
  const antigo={limiteCentavos:30000,limiteAtualizadoEm:1000,
    localCompra:"Outro",localCompraEm:1000,atualizadoEm:3000,
    organizacaoVersao:3,itens:[],faltas:[],estoque:[],historico:[]};
  const f=fundirEstadoServidor(guardado,antigo);
  eq(50000,f.limiteCentavos,"worker limite novo nao volta");
  eq("Assaí",f.localCompra,"worker local novo nao volta");
  eq(3000,f.atualizadoEm,"worker atualizadoEm maximo");
  eq(4,f.organizacaoVersao,"worker organizacaoVersao maxima");
  const f2=fundirEstadoServidor(antigo,guardado);
  eq(50000,f2.limiteCentavos,"worker limite mais novo vence");
}
{
  // empate fusao: lapide vence lista/falta/estoque mesmo id
  const ativo={itens:[{id:"i1",nome:"Arroz",atualizadoEm:1000}],
    faltas:[{id:"f1",nome:"Café",atualizadoEm:1000}],
    estoque:[{id:"e1",nome:"Café",tem:2,atualizadoEm:1000,
      variantes:[{marca:"Caboclo",tem:2,atualizadoEm:1000}]}],
    historico:[]};
  const lapide={itens:[{id:"i1",nome:"Arroz",excluido:true,
      atualizadoEm:1000}],
    faltas:[{id:"f1",nome:"Café",excluido:true,atualizadoEm:1000}],
    estoque:[{id:"e1",nome:"Café",tem:0,excluido:true,
      atualizadoEm:1000,
      variantes:[{marca:"Caboclo",tem:0,excluido:true,
        atualizadoEm:1000}]}],
    historico:[]};
  eq(0,fundirEstadoServidor(ativo,lapide).itens
    .filter(i=>!i.excluido).length,"worker empate lapide vence item");
  eq(0,fundirEstadoServidor(lapide,ativo).itens
    .filter(i=>!i.excluido).length,"worker empate lapide vence item inverso");
  eq(0,fundirEstadoServidor(ativo,lapide).faltas
    .filter(i=>!i.excluido).length,"worker empate lapide vence falta");
  eq(0,fundirEstadoServidor(ativo,lapide).estoque
    .filter(i=>!i.excluido).length,"worker empate lapide vence estoque");
  eq(0,fundirEstadoServidor(lapide,ativo).estoque
    .filter(i=>!i.excluido).length,
    "worker empate lapide vence estoque inverso");
}
{
  // exclusao manual tamanho compativel unico nao ressuscita copia
  const st={itens:[
    {id:"a",nome:"Leite",tamanhoEmbalagem:"1 L",excluido:true,
     excluidaManual:true,atualizadoEm:2000},
    {id:"b",nome:"Leite",atualizadoEm:1000}],faltas:[],estoque:[],
    historico:[]};
  eq(0,fundirEstadoServidor(st,st).itens.filter(i=>!i.excluido).length,
     "worker exclusao manual mata copia sem tamanho unico");
  const amb={faltas:[
    {id:"a",nome:"Margarina",tamanhoEmbalagem:"500 g",excluido:true,
     excluidaManual:true,atualizadoEm:2000},
    {id:"b",nome:"Margarina",atualizadoEm:1000},
    {id:"c",nome:"Margarina",tamanhoEmbalagem:"1 kg",
     atualizadoEm:1000}],itens:[],estoque:[],historico:[]};
  eq(2,fundirEstadoServidor(amb,amb).faltas
    .filter(i=>!i.excluido).length,
    "worker exclusao ambigua sem tamanho fica");
}
{
  // dedupe vencedor mais novo, lapide vencedor-1 nao mata vencedor
  const st={faltas:[
    {id:"velha",nome:"Leite",qtd:1,tamanhoEmbalagem:"1 L",
     atualizadoEm:1000},
    {id:"nova",nome:"Leite",qtd:2,atualizadoEm:2000}],
    itens:[],estoque:[],historico:[]};
  const f1=fundirEstadoServidor(st,st);
  const venc=f1.faltas.find(x=>!x.excluido);
  const lap=f1.faltas.find(x=>x.excluido);
  eq("nova",venc.id,"worker dedupe mais novo vencedor");
  eq(true,lap.atualizadoEm<venc.atualizadoEm,
     "worker dedupe lapide vencedor-1");
  eq(1,fundirEstadoServidor(f1,f1).faltas
    .filter(x=>!x.excluido).length,"worker dedupe nao mata vencedor");
}
{
  // PUT /estado devolve estado fundido; sem alteracao nao grava
  const kv=new Map();let puts=0;
  const env={TOKEN:"token-teste",MERCADO_KV:{
    get:async(k)=>kv.get(k)||null,
    put:async(k,v)=>{puts++;kv.set(k,v);}}};
  const guardado={limiteCentavos:50000,limiteAtualizadoEm:2000,
    atualizadoEm:2000,itens:[],faltas:[],estoque:[],historico:[]};
  kv.set("estado",JSON.stringify(guardado));
  const antigo={limiteCentavos:30000,limiteAtualizadoEm:1000,
    atualizadoEm:3000,itens:[],faltas:[],estoque:[],historico:[]};
  const req=new Request("https://exemplo.test/estado",{method:"PUT",
    headers:{Authorization:"Bearer token-teste",
      "Content-Type":"application/json"},
    body:JSON.stringify(antigo)});
  const resp=await worker.fetch(req,env);
  const corpo=await resp.json();
  eq(true,corpo.ok,"worker put ok");
  eq(50000,corpo.estado.limiteCentavos,
     "worker put devolve fundido sem voltar limite");
  const putsAntes=puts;
  const req2=new Request("https://exemplo.test/estado",{method:"PUT",
    headers:{Authorization:"Bearer token-teste",
      "Content-Type":"application/json"},
    body:kv.get("estado")});
  const resp2=await worker.fetch(req2,env);
  const corpo2=await resp2.json();
  eq(true,!!corpo2.semAlteracao,"worker put sem alteracao marca");
  eq(true,!!corpo2.estado,"worker put sem alteracao devolve estado");
  eq(putsAntes,puts,"worker put sem alteracao nao grava");
}

// ---- endurecimento (revisao 18/12/2026) ----
{
  const kv=new Map();
  const env={TOKEN:"token-teste",MERCADO_KV:{
    get:async(k)=>kv.get(k)??null, put:async(k,v)=>{kv.set(k,v);}}};
  const H={Authorization:"Bearer token-teste","Content-Type":"application/json"};
  const put=(corpo,hdr=H)=>worker.fetch(new Request("https://x/estado",
    {method:"PUT",headers:hdr,body:corpo}),env);
  eq(401,(await put("{}",{Authorization:"Bearer errado"})).status,"token errado 401");
  eq(401,(await put("{}",{Authorization:"Bearer token-test"})).status,"token curto 401");
  eq(400,(await put("nao e json")).status,"json invalido 400 (nao 500)");
  eq(400,(await put("[1,2]")).status,"array rejeitado");
  eq(400,(await put("null")).status,"null rejeitado");
  eq(400,(await put(JSON.stringify({resetEm:Date.now()+3*86400000}))).status,
    "resetEm no futuro rejeitado");
  eq(413,(await put(JSON.stringify({x:"a".repeat(3*1024*1024+10)}))).status,
    "corpo gigante 413");
  eq(200,(await put(JSON.stringify({resetEm:Date.now()-1000,itens:[]}))).status,
    "estado normal aceito");
  eq(404,(await worker.fetch(new Request("https://x/qr?chave=1",
    {headers:H}),env)).status,"GET /qr nao existe mais");
}

{
  // v2.45: lapide manual vence copia ativa carimbo novo; maionese soma 7
  const local={atualizadoEm:1000,itens:[],estoque:[],historico:[],faltas:[
    {id:"am1",nome:"Amaciante",sabor:"A r",fragrancia:"A r",qtd:1,
     excluido:true,excluidaManual:true,atualizadoEm:1000}]};
  const remoto={atualizadoEm:9999,itens:[],estoque:[],historico:[],faltas:[
    {id:"am2",nome:"Amaciante",qtd:1,atualizadoEm:9999}]};
  eq(0,fundirEstadoServidor(local,remoto).faltas
    .filter(i=>!i.excluido).length,"worker lapide manual nao volta");
  eq(0,fundirEstadoServidor(remoto,local).faltas
    .filter(i=>!i.excluido).length,"worker lapide manual ordem inversa");
  const maio={atualizadoEm:9000,faltas:[],estoque:[],historico:[],itens:[
    {id:"m1",nome:"Maionese",marca:"Heinz",origem:"semanal",
     status:"peguei",qtd:3,precoCentavos:699,atualizadoEm:1000},
    {id:"m2",nome:"Maionese as",origem:"semanal",status:"peguei",
     qtd:3,precoCentavos:699,atualizadoEm:5000},
    {id:"m3",nome:"Maionese uma",origem:"semanal",status:"peguei",
     qtd:1,precoCentavos:699,atualizadoEm:9000}]};
  const maioF=fundirEstadoServidor(maio,maio).itens.filter(i=>!i.excluido);
  eq(1,maioF.length,"worker maionese uma linha");
  eq(7,maioF[0].qtd,"worker maionese 3 mais 3 mais 1 igual 7");
  eq("Maionese",tipoProduto("Maionese as").nome,"worker tipo residuo");
  // v2.46 fonetica contextual + pendente livre vazado some
  eq("Maionese",tipoProduto("Maionese heineken").nome,"worker tipo heineken contextual");
  eq("Heinz",tipoProduto("Maionese raiz").marca,"worker marca raiz contextual");
  eq("",tipoProduto("Cerveja heineken").marca,"worker cerveja heineken nao Heinz");
  const livre46={atualizadoEm:9000,faltas:[],historico:[],
    estoque:[{nome:"Maionese",marcaPreferida:"Heinz",tem:7,meta:1,
      variantes:[{marca:"Heinz",tem:7}]}],
    itens:[
      {id:"h1",nome:"Maionese heineken",origem:"livre",status:"peguei",
       qtd:3,precoCentavos:699,atualizadoEm:1000},
      {id:"h2",nome:"Maionese",marca:"Heinz",origem:"livre",
       status:"peguei",qtd:2,precoCentavos:699,atualizadoEm:5000},
      {id:"h3",nome:"Maionese raiz",origem:"livre",status:"peguei",
       qtd:2,precoCentavos:699,atualizadoEm:9000}]};
  const livre46F=fundirEstadoServidor(livre46,livre46);
  const ativas46=livre46F.itens.filter(i=>!i.excluido);
  eq(1,ativas46.length,"worker livre heineken heinz raiz uma linha");
  eq(7,ativas46[0].qtd,"worker livre soma 7");
  const vaz46={atualizadoEm:1000,faltas:[],historico:[],estoque:[],
    itens:[{id:"v1",nome:"Maionese heineken",origem:"livre",
      status:"pendente",qtd:3,atualizadoEm:1000}]};
  eq(0,fundirEstadoServidor(vaz46,vaz46).itens
    .filter(i=>!i.excluido).length,"worker pendente livre vazado some");
  // mesmo item, precos diferentes: linhas separadas, total soma
  const dif={atualizadoEm:13000,faltas:[],estoque:[],historico:[],itens:[
    {id:"d1",nome:"Maionese",marca:"Heinz",origem:"livre",status:"peguei",
     qtd:3,precoCentavos:699,precoGondolaCentavos:699,atualizadoEm:1000},
    {id:"d2",nome:"Maionese",marca:"Heinz",origem:"livre",status:"peguei",
     qtd:2,precoCentavos:799,precoGondolaCentavos:799,atualizadoEm:5000},
    {id:"d3",nome:"Maionese",marca:"Heinz",origem:"livre",status:"peguei",
     qtd:1,precoCentavos:699,atualizadoEm:9000}]};
  const difF=fundirEstadoServidor(dif,dif);
  const difAtivas=difF.itens.filter(i=>!i.excluido);
  eq(2,difAtivas.length,"worker precos diferentes duas linhas");
  eq(4,difAtivas.find(i=>(i.precoGondolaCentavos||i.precoCentavos)===699)?.qtd,
    "worker preco 699 soma so o dele");
  eq(2,difAtivas.find(i=>(i.precoGondolaCentavos||i.precoCentavos)===799)?.qtd,
    "worker preco 799 linha dele");
  eq(4*699+2*799,difAtivas.reduce((t,i)=>t+i.qtd*
    (i.precoGondolaCentavos||i.precoCentavos),0),
    "worker precos diferentes total soma tudo");
  const dif2=fundirEstadoServidor(difF,difF).itens.filter(i=>!i.excluido);
  eq(2,dif2.length,"worker precos diferentes idempotente linhas");
  eq(6,dif2.reduce((t,i)=>t+i.qtd,0),"worker precos diferentes idempotente qtd");
}
{
  // v2.47 atualizar: /apk e /versao com tamanho declarado e sem cache
  const kv=new Map([["apk",new Uint8Array(12345).buffer],
    ["versao",JSON.stringify({versionCode:124,versionName:"2.47"})]]);
  const env={TOKEN:"token-teste",MERCADO_KV:{
    get:async(k)=>kv.get(k)??null, put:async(k,v)=>{kv.set(k,v);}}};
  const H={Authorization:"Bearer "+"token-"+"teste"};
  const rapk=await worker.fetch(new Request("https://x/apk",{headers:H}),env);
  eq(200,rapk.status,"worker apk 200");
  eq("12345",rapk.headers.get("content-length"),"worker apk content-length");
  eq("no-store",rapk.headers.get("cache-control"),"worker apk sem cache");
  eq(12345,(await rapk.arrayBuffer()).byteLength,"worker apk inteiro");
  const rver=await worker.fetch(new Request("https://x/versao",{headers:H}),env);
  eq(String(JSON.stringify({versionCode:124,versionName:"2.47"}).length),
     rver.headers.get("content-length"),"worker versao content-length");
}

{
  // v2.49 limite separado: estado antigo nao apaga semanal/livre
  const comLimites={atualizadoEm:2000,limiteCentavos:40000,
    limiteAtualizadoEm:2000,limiteSemanalCentavos:10000,
    limiteSemanalAtualizadoEm:2000,limiteLivreCentavos:5000,
    limiteLivreAtualizadoEm:2000,itens:[],faltas:[],estoque:[],
    historico:[]};
  const antigo={atualizadoEm:999999,limiteCentavos:30000,
    limiteAtualizadoEm:1000,itens:[],faltas:[],estoque:[],
    historico:[]};
  const f=fundirEstadoServidor(comLimites,antigo);
  eq(10000,f.limiteSemanalCentavos,"worker merge nao apaga limite semanal");
  eq(5000,f.limiteLivreCentavos,"worker merge nao apaga limite livre");
  eq(40000,f.limiteCentavos,"worker merge limite mensal novo vence");
}
console.log(`${ok} passaram, ${falhas} falharam`);
process.exit(falhas ? 1 : 0);

// Testes do parser NFC-e do Worker (fixture sanitizada, sem dados pessoais).
import { readFileSync } from "node:fs";
import worker, { parseNfce, chaveValida, itemMarcaDaNota, urlsConsulta, classificarHtml, eanValido, produtoDaBase, produtoDaLoja, produtoDoMercadoLivre, tamanhoDoNome, fundirEstadoServidor } from "../backend/worker.js";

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
// botao Atualizar do PC: /pc (modelo) + /pc-versao (manifesto), com token
{
  const kv = new Map();
  const env = { TOKEN: "tok-teste", MERCADO_KV: {
    get: async (k) => kv.has(k) ? kv.get(k) : null,
    put: async (k, v) => { kv.set(k, v); } } };
  const req = (rota, metodo, corpo, token = "tok-teste", extra = {}) =>
    worker.fetch(new Request("https://x" + rota, { method: metodo,
      headers: { Authorization: "Bearer " + token, ...extra },
      body: corpo }), env);
  const modelo = "<html>" + "x".repeat(1200)
    + "__ENDPOINT__ __TOKEN__ __PC_VERSION_CODE__ __PC_VERSION_NAME__</html>";
  eq(401, (await req("/pc", "GET", undefined, "errado")).status,
     "worker /pc sem token 401");
  eq(404, (await req("/pc", "GET")).status, "worker /pc vazio 404");
  eq(400, (await req("/pc", "PUT", "<html>sem placeholder</html>")).status,
     "worker /pc recusa arquivo sem placeholder (acesso embutido)");
  eq(200, (await req("/pc", "PUT", modelo)).status, "worker /pc PUT modelo");
  eq(modelo, await (await req("/pc", "GET", undefined, "tok-teste",
     { "X-PC-Updater": "novo" })).text(), "worker /pc GET modelo (novo)");
  eq(200, (await req("/pc-versao", "PUT",
     JSON.stringify({ versionCode: 4, versionName: "1.3" }))).status,
     "worker /pc-versao PUT");
  eq(4, (await (await req("/pc-versao", "GET")).json()).versionCode,
     "worker /pc-versao GET code");
  // resgate v1.1: sem cabecalho novo, vem arquivo de transicao que
  // sobrevive a troca quebrada dela (2->code, 1.1->nome) e abre o final
  const transicao = await (await req("/pc", "GET")).text();
  eq(true, transicao.includes("tok-teste"),
     "worker /pc resgate passa no includes do acesso da v1.1");
  const baixado = transicao.replaceAll("https://x", "https://x")
    .replaceAll("tok-teste", "tok-teste")
    .replaceAll("2", "4").replaceAll("1.1", "1.3");
  const dados = baixado.match(/var dados="([a-p]+)"/)[1];
  const alfabeto = "abcdefghijklmnop", bytes = [];
  for (let i = 0; i < dados.length; i += 2)
    bytes.push(alfabeto.indexOf(dados[i]) * 16
      + alfabeto.indexOf(dados[i + 1]));
  eq(modelo.replace("__ENDPOINT__", "https://x")
      .replace("__TOKEN__", "tok-teste")
      .replace("__PC_VERSION_CODE__", "4")
      .replace("__PC_VERSION_NAME__", "1.3"),
    new TextDecoder().decode(new Uint8Array(bytes)),
    "worker /pc resgate abre o arquivo final integro");
  // PC hospedado: link secreto derivado do TOKEN, pagina sempre nova
  const { createHash } = await import("node:crypto");
  const chavePc = createHash("sha256").update("tok-teste:anota-ai-pc")
    .digest("hex").slice(0, 40);
  const hospedado = await worker.fetch(
    new Request("https://x/pc/" + chavePc), env);
  eq(200, hospedado.status, "worker /pc/<chave> hospedado 200 sem header");
  eq("no-store", hospedado.headers.get("Cache-Control"),
     "worker /pc/<chave> no-store (atualizar pagina = versao nova)");
  eq(modelo.replace("__ENDPOINT__", "https://x")
      .replace("__TOKEN__", "tok-teste")
      .replace("__PC_VERSION_CODE__", "4")
      .replace("__PC_VERSION_NAME__", "1.3"),
    await hospedado.text(), "worker /pc/<chave> serve final com versao");
  eq(404, (await worker.fetch(
    new Request("https://x/pc/" + "0".repeat(40)), env)).status,
    "worker /pc/<chave errada> 404");
  eq(404, (await worker.fetch(new Request("https://x/pc/"), env)).status,
    "worker /pc/ sem chave 404");
}
// codigo de barras do produto: valida EAN e le a base publica
eq(true, eanValido("7896369163981"), "worker ean13 valido");
eq(false, eanValido("7896369163982"), "worker ean dv errado recusa");
eq({ encontrado: true, nome: "Creme restaurador para os pés",
     marca: "Hidramais", tamanho: "220 g", fonte: "Open Beauty Facts" },
   produtoDaBase({ status: 1, product: {
     product_name_pt: "Creme restaurador para os pés",
     brands: "Hidramais, Outra", quantity: "220 g" } },
     "Open Beauty Facts"),
   "worker produto da base nome/marca/tamanho");
eq({ encontrado: true, nome: "Molho de tomate",
     marca: "Stella Doro", tamanho: "300 g", fonte: "Open Food Facts" },
   produtoDaBase({ status: 1, product: {
     product_name_pt: "Molho de tomate tradicional stella doro sache 300g",
     brands: "STELLA DORO", quantity: "300 g" } }, "Open Food Facts"),
   "worker nome cru da base limpa e nao duplica molho");
eq(null, produtoDaBase({ status: 0 }, "Open Food Facts"),
   "worker produto nao achado nao inventa");
// 2a onda internet: loja VTEX so aceita SKU com o mesmo EAN
eq({ encontrado: true, nome: "Creme Restaurador para Pés",
     marca: "Hidramais", tamanho: "220 g", fonte: "Drogasil" },
   produtoDaLoja([{ productName: "Creme Restaurador para Pés Hidramais 220g",
     brand: "Hidramais", items: [{ ean: "7896369163981" }] }],
     "7896369163981", "Drogasil"),
   "worker loja VTEX acha pelo EAN e limpa nome");
eq(null, produtoDaLoja([{ productName: "Outro", brand: "X",
     items: [{ ean: "7890000000000" }] }], "7896369163981", "Drogasil"),
   "worker loja VTEX EAN diferente nao inventa");
eq({ encontrado: true, nome: "Molho de tomate", marca: "Stella Doro",
     tamanho: "300 g", fonte: "Mercado Livre" },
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
console.log(`${ok} passaram, ${falhas} falharam`);
process.exit(falhas ? 1 : 0);

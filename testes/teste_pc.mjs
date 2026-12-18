// Testes da logica do PC (pc/pc.html): extrai o script com stubs
// de DOM e roda organizacao/dedup/meta/lapide sem rede.
import {readFileSync} from "node:fs";

let ok = 0, falhas = 0;
const eq = (esp, obt, nome) => {
  if (JSON.stringify(esp) === JSON.stringify(obt)) ok++;
  else { falhas++; console.log(`FALHOU ${nome}: esperado=${esp} obtido=${obt}`); }
};

const html = readFileSync(new URL("../pc/pc.html", import.meta.url), "utf8");
// botao Receitas "Jogar faltas" numa linha so, sem cortar
eq(true, /\.mini\{[^}]*white-space:nowrap/.test(html),
   "pc botao mini uma linha nowrap");
// layout PC igual app v2.11: folha branca, nome centrado, nav nomeada
for (const [trecho, nome] of [
  ['class="folha"', "pc folha branca unica"],
  ['data-tela="listas"', "pc nav Listas"], ['data-tela="estoque"', "pc nav Estoque"],
  ['data-tela="historico"', "pc nav Historico"], ['data-tela="comparativo"', "pc nav Comparativo"],
  ["Editar limite", "pc limite editavel"],
  ["Mais detalhes", "pc detalhes recolhidos"], ["grade-hist", "pc historico grade 2 por linha"],
  ["Semanal/Extra", "pc historico semanal rotulado"]])
  eq(true, html.includes(trecho), nome);
eq(false, /grid-template-columns:1fr 1fr;gap:18px/.test(html), "pc sem grade de blocos antigos");
// PC e planejar em casa, mercado e celular (Su 17/12/2026):
// sem Cheguei, sem barra No carrinho, sem botao Peguei
for (const [trecho, nome] of [
  ["Cheguei no mercado", "pc sem cheguei no mercado"],
  ["barra-carrinho", "pc sem barra carrinho"],
  ["No carrinho", "pc sem no carrinho"],
  ["data-peguei", "pc sem botao peguei"],
  ["comprando-", "pc sem modo comprando"]])
  eq(false, html.includes(trecho), nome);
eq(true, html.includes("Comprando no celular"),
   "pc compra do celular so leitura");

let script = html.split("<script>")[1].split("</script>")[0];
script = script.split('$("atualizar-pc").onclick')[0];
const el = () => ({style: {}, dataset: {},
  classList: {add() {}, remove() {}, toggle() {}},
  addEventListener() {}, setAttribute() {},
  querySelectorAll: () => [], textContent: "", innerHTML: "", value: ""});
globalThis.document = {getElementById: () => el(), addEventListener() {},
  querySelectorAll: () => [], createElement: () => el(),
  body: el(), hidden: false};
globalThis.localStorage = {getItem: () => null, setItem() {}};
globalThis.location = {protocol: "file:"};
globalThis.fetch = async () => { throw new Error("sem rede no teste"); };
eval(script + `
;globalThis.__pc = {sincronizarEan, temEstoque, mesmoProduto, comparativoUltimasMensais, seriePrecosPc, tipoProduto, fragranciaProduto, setEstado:(e)=>{estado=e;},parseDigitarPc,aplicarDescontoManualPc,parseValorPc,rotuloDescontoPc,subtotalItemPc,precoKgPc,lapidarInvalidos,reconciliarFaltasEstoque,excluirItemListaPc,excluirFaltaManualPc,previstoListaPc,adotarRespostaPutPc,fundirVariantePc};`);
const {sincronizarEan, temEstoque, mesmoProduto, comparativoUltimasMensais, seriePrecosPc, tipoProduto, fragranciaProduto, setEstado, parseDigitarPc, aplicarDescontoManualPc, parseValorPc, rotuloDescontoPc, subtotalItemPc, precoKgPc, lapidarInvalidos, reconciliarFaltasEstoque, excluirItemListaPc, excluirFaltaManualPc, previstoListaPc, adotarRespostaPutPc, fundirVariantePc} = globalThis.__pc;

const mkSabor = (nome, ts = 100) => ({nome, meta: 3, minimo: 1,
  atualizadoEm: ts, marcaPreferida: "Tang",
  variantes: [{marca: "Tang", tem: 3, excluido: false, atualizadoEm: ts}]});
const ativos = (e) => e.estoque.filter((i) => !i.excluido);

// regressao 17/12/2026: duplicado junta sem ressuscitar/dobrar e
// meta do tipo nao cai pra meta de um sabor
{
  const e = {estoque: [
    {id: "acucar-ref", nome: "Açúcar refinado", meta: 4, minimo: 1,
     atualizadoEm: 200, marcaPreferida: "Assaí Chef",
     variantes: [{marca: "Assaí Chef", tem: 3, excluido: false,
                  atualizadoEm: 200}]},
    {id: "acucar", nome: "Açúcar", meta: 3, excluido: false,
     atualizadoEm: 100, marcaPreferida: "Assaí Chef",
     variantes: [{marca: "Assaí Chef", tem: 3, excluido: false,
                  atualizadoEm: 100}]},
    {id: "suco-po", nome: "Suco em pó", meta: 15, minimo: 4,
     atualizadoEm: 200,
     variantes: [{marca: "Tang", sabor: "limão", tem: 3,
                  excluido: false, atualizadoEm: 200},
                 {marca: "Tang", sabor: "uva", tem: 2,
                  excluido: false, atualizadoEm: 200}]},
    mkSabor("Suco limão", 300), mkSabor("Suco uva", 100)],
    itens: [], faltas: []};
  sincronizarEan(e);
  eq(2, ativos(e).length, "pc duplicado sem ressuscitar");
  eq(3, temEstoque(ativos(e).find((i) => i.nome.includes("Açúcar"))),
     "pc duplicado exato sem dobrar");
  const suco = ativos(e).find((i) => i.nome === "Suco em pó");
  eq(15, suco.meta, "pc meta do tipo preservada");
  eq(4, suco.minimo, "pc minimo do tipo preservado");
  eq(5, temEstoque(suco), "pc sabor duplicado sem inflar");
}
for (const [rot, est, meta, minimo] of [
    ["sabores distintos somam",
     [mkSabor("Suco limão"), mkSabor("Suco guaraná"), mkSabor("Suco uva")],
     9, 3],
    ["mesmo sabor max", [mkSabor("Suco limão"), mkSabor("Suco limão")],
     3, 1],
    ["sabores antes do tipo preserva",
     [mkSabor("Suco limão"), mkSabor("Suco guaraná"),
      {nome: "Suco em pó", meta: 15, minimo: 4, atualizadoEm: 50,
       variantes: [{marca: "Tang", sabor: "limão", tem: 3,
                    excluido: false, atualizadoEm: 200}]}],
     15, 4]]) {
  const e = {estoque: JSON.parse(JSON.stringify(est)),
             itens: [], faltas: []};
  sincronizarEan(e);
  const suco = ativos(e).find((i) => i.nome === "Suco em pó");
  eq(meta, suco.meta, `pc meta ${rot}`);
  eq(minimo, suco.minimo, `pc minimo ${rot}`);
}
{
  const e = {estoque: [
    {nome: "Açúcar", meta: 3, excluido: true, atualizadoEm: 300,
     variantes: [{marca: "Assaí Chef", tem: 0, excluido: false,
                  atualizadoEm: 300}]},
    {nome: "Açúcar refinado", meta: 4, minimo: 1, atualizadoEm: 100,
     variantes: [{marca: "Assaí Chef", tem: 3, excluido: false,
                  atualizadoEm: 100}]},
    {nome: "Suco Tang limão", meta: 3, excluido: true,
     atualizadoEm: 300, marcaPreferida: "Tang",
     variantes: [{marca: "Tang", tem: 3, excluido: false,
                  atualizadoEm: 300}]},
    {nome: "Suco em pó", meta: 15, minimo: 4, atualizadoEm: 100,
     variantes: [{marca: "Tang", sabor: "limão", tem: 3,
                  excluido: false, atualizadoEm: 100}]}],
    itens: [
      {nome: "Café", qtd: 1, excluido: true, atualizadoEm: 300},
      {nome: "Café", qtd: 1, excluido: false, atualizadoEm: 100},
      {nome: "Arroz", qtd: 1, excluido: true, atualizadoEm: 100},
      {nome: "Arroz", qtd: 1, excluido: false, atualizadoEm: 300}],
    faltas: []};
  sincronizarEan(e);
  eq(["Suco em pó"], ativos(e).map((i) => i.nome),
     "pc lapide tipo mata antigo, lapide sabor nao mata recipiente");
  eq(["Arroz"], e.itens.filter((i) => !i.excluido).map((i) => i.nome),
     "pc lapide lista mata copia antiga e readicionado fica");
}

// regressao 17/12/2026 (pos-dedup, estado real): recipiente com o
// MESMO id do duplicado de sabor; canonizar carimba o duplicado
// como mais novo e a meta virava soma dos sabores (6/15 -> 9 -> 6).
// Edicao explicita mais nova vence (inclusive baixar), ciclo
// ler/organizar com duplicado/lapide meta3 voltando e estavel.
{
  const estadoReal = (meta = 6, minimo = 2, ts = 200, carimbo) => {
    const cont = {id: "suco-limao", nome: "Suco em pó", meta, minimo,
      atualizadoEm: ts,
      variantes: [["limão", 3], ["guaraná", 3], ["uva", 3],
        ["baunilha e limão", 3], ["maracujá", 2]].map(([sabor, tem]) =>
        ({marca: "Tang", sabor, tem, excluido: false,
          atualizadoEm: ts}))};
    if (carimbo) cont.metaAtualizadoEm = carimbo;
    const dup = (nome, id) => ({id, nome, meta: 3, minimo: 1,
      atualizadoEm: 100, marcaPreferida: "Tang",
      variantes: [{marca: "Tang", tem: 3, excluido: false,
                   atualizadoEm: 100}]});
    return {estoque: [cont, dup("Suco limão", "suco-limao"),
      dup("Suco guaraná", "suco-guarana"), dup("Suco uva", "suco-uva"),
      {nome: "Suco Tang limão", meta: 3, excluido: true,
       atualizadoEm: 300, marcaPreferida: "Tang",
       variantes: [{marca: "Tang", tem: 3, excluido: false,
                    atualizadoEm: 300}]}],
      itens: [], faltas: []};
  };
  for (const [meta, minimo, ts, carimbo] of
       [[6, 2, 200, undefined], [15, 4, 500, 500], [10, 2, 500, 500]]) {
    const e = estadoReal(meta, minimo, ts, carimbo);
    for (let ciclo = 0; ciclo < 3; ciclo++) {
      sincronizarEan(e);
      const suco = ativos(e).find((i) => i.nome === "Suco em pó");
      eq(1, ativos(e).length, `pc ciclo ${meta} um recipiente ${ciclo}`);
      eq([meta, minimo, 14], [suco.meta, suco.minimo, temEstoque(suco)],
         `pc ciclo meta estavel ${meta}/${minimo} ${ciclo}`);
      // remoto antigo devolve duplicados/lapide de sabor meta3
      e.estoque.push(...estadoReal(15, 4, 200).estoque.slice(1));
    }
  }
}
{
  eq(false, mesmoProduto(
    {nome:"Amaciante", marca:"Downy", tamanhoEmbalagem:"500 ml"},
    {nome:"Amaciante", marca:"Comfort", tamanhoEmbalagem:"500 ml"},
    {comparativo:true}), "pc comparativo marca diferente fora");
  eq(false, mesmoProduto(
    {nome:"Amaciante", marca:"Downy", tamanhoEmbalagem:"500 ml"},
    {nome:"Amaciante", marca:"Downy", tamanhoEmbalagem:"1,2 L"},
    {comparativo:true}), "pc comparativo downy tamanho diferente fora");
  eq(true, mesmoProduto(
    {nome:"Café", marca:"Caboclo", tamanhoEmbalagem:"500 g"},
    {nome:"Café", marca:"Caboclo", tamanhoEmbalagem:"500 g"},
    {comparativo:true}), "pc comparativo mesma marca e tamanho dentro");
  eq(true, mesmoProduto(
    {nome:"Refresco em pó", sabor:"uva", marca:"Tang"},
    {nome:"Suco em pó", sabor:"uva", marca:"Tang"}),
    "pc refresco em po e suco em po");
  eq(false, mesmoProduto(
    {nome:"Feijão carioca", marca:"Saboroso"},
    {nome:"Feijão preto", marca:"Saboroso"}),
    "pc feijao carioca nao e feijao preto");
  setEstado({historico:[
    {data:1794827476000, tipo:"mensal", local:"Assaí", itens:[
      {nome:"Café", marca:"Caboclo", qtd:1, precoCentavos:2589,
       totalCentavos:2589, classe:"mensal", tamanhoEmbalagem:"500 g"},
      {nome:"Molho de tomate", marca:"Predilecta", qtd:1,
       precoCentavos:145, totalCentavos:145, classe:"mensal",
       tamanhoEmbalagem:"300 g"},
      {nome:"Amaciante", marca:"Downy", qtd:1, precoCentavos:1049,
       totalCentavos:1049, classe:"mensal", tamanhoEmbalagem:"500 ml"}]},
    {data:1797174000000, tipo:"mensal", local:"Assaí", itens:[
      {nome:"Café", marca:"Caboclo", qtd:1, precoCentavos:1889,
       totalCentavos:1889, classe:"mensal", tamanhoEmbalagem:"500 g"},
      {nome:"Molho de tomate", marca:"Stella Doro", qtd:1,
       precoCentavos:199, totalCentavos:199, classe:"mensal",
       tamanhoEmbalagem:"300 g"},
      {nome:"Amaciante", marca:"Downy", qtd:1, precoCentavos:1790,
       totalCentavos:1790, classe:"mensal", tamanhoEmbalagem:"1,2 L"},
      {nome:"Café", marca:"Pilão", qtd:1, precoCentavos:999,
       totalCentavos:999, classe:"mensal", tamanhoEmbalagem:"500 g"}]}]});
  const comp = comparativoUltimasMensais();
  eq(["Café"], comp.itens.map((i)=>i.nome),
     "pc comparativo so mesma marca e tamanho");
  eq(-700, comp.itens[0].diferencaCentavos, "pc comparativo cafe delta");
  eq(1, comp.tamanhosDiferentes.length,
     "pc comparativo downy tamanho diferente separado");
  eq([1889, 2589], seriePrecosPc("Café", "Caboclo")
     .map((p)=>p.preco).sort((a,b)=>a-b),
     "pc serie so da marca pedida");
}

// fragrancia + categoria ocultar/mostrar escrito
eq("Sabonete", tipoProduto("Sabonete Flor de Ypê Rosas Brancas e Avelã 85g","Ypê").nome, "pc sabonete nome");
eq("Rosas Brancas e Avelã", fragranciaProduto("Sabonete Flor de Ypê Rosas Brancas e Avelã 85g","Ypê"), "pc fragrancia rosas");
eq("Frésia e Pêssego", fragranciaProduto("Flor de Ypê Frésia e Pêssego 85g","Ypê"), "pc fragrancia fresia");
eq("", fragranciaProduto("Sabonete Ypê 85g","Ypê"), "pc base so marca sem fragrancia");
eq(true, html.includes('class="cat-ocultar"') && html.includes('"▸":"▾"'), "pc categoria so setinha ocultar/mostrar");
eq(true, html.includes("},180000);"), "pc polling economico 180s");
eq(true, html.includes('rec?" · "+qtd+" oculto"'), "pc categoria oculta mostra quantos");
{
  setEstado({historico:[
    {data:1768435200000,tipo:"mensal",local:"Assaí",itens:[
      {nome:"Sabonete",marca:"Ypê",sabor:"Rosas Brancas e Avelã",fragrancia:"Rosas Brancas e Avelã",qtd:1,precoCentavos:200,totalCentavos:200,classe:"mensal",tamanhoEmbalagem:"85 g"},
      {nome:"Sabonete",marca:"Ypê",sabor:"Frésia e Pêssego",fragrancia:"Frésia e Pêssego",qtd:1,precoCentavos:200,totalCentavos:200,classe:"mensal",tamanhoEmbalagem:"85 g"}]},
    {data:1771113600000,tipo:"mensal",local:"Assaí",itens:[
      {nome:"Sabonete",marca:"Ypê",qtd:1,precoCentavos:220,totalCentavos:220,classe:"mensal",tamanhoEmbalagem:"85 g"},
      {nome:"Sabonete",marca:"Ypê",sabor:"Gardênia e Argan",fragrancia:"Gardênia e Argan",qtd:1,precoCentavos:220,totalCentavos:220,classe:"mensal",tamanhoEmbalagem:"85 g"}]}]});
  const compSab = comparativoUltimasMensais();
  eq(1, compSab.itens.length, "pc nota sem fragrancia compara marca+tamanho sem misturar outra");
  eq("", compSab.itens[0].fragrancia, "pc sem fragrancia inventada");
}
// digitar item entendendo quantidade/preco
eq({nome:"leite",qtd:2,precoCentavos:450}, parseDigitarPc("2 leite 4,50"), "pc digitar 2 leite 4,50");
eq({nome:"queijo ralado",qtd:3,precoCentavos:0}, parseDigitarPc("3 pacotes de queijo ralado"), "pc digitar pacotes");
eq(0, parseDigitarPc("molho 300g").precoCentavos, "pc 300g nao vira preco");

// desconto manual PC: total + item, sem ratear, QR so completa
{
  const nov={subtotalCentavos:30008,descontoCentavos:0,totalCentavos:29518,
    itens:[{nome:"Molho de tomate",qtd:10,precoCentavos:175,totalCentavos:1750},
           {nome:"Leite integral",qtd:2,precoCentavos:459,totalCentavos:918}]};
  eq("",aplicarDescontoManualPc(nov,490,[160,90],false,true),"pc manual nov aplica");
  eq(29518,nov.totalCentavos,"pc manual nov liquido");
  eq(240,nov.descontoSemDonoCentavos,"pc manual nov sem dono");
  eq(true,aplicarDescontoManualPc(nov,490,[400,200],false,true).startsWith("ERRO:"),
     "pc manual soma nao passa total");
  const dez={subtotalCentavos:33663,descontoCentavos:1198,totalCentavos:32465,
    qrConfirmado:true,itens:[{nome:"Macarrão",qtd:4,precoCentavos:299,totalCentavos:1196}]};
  eq("",aplicarDescontoManualPc(dez,1198,[200],true,false),"pc manual dez qr completa");
  eq(32465,dez.totalCentavos,"pc manual dez total travado");
  eq(true,html.includes("Desconto da nota (R$)"),"pc campo desconto da nota");
  eq(true,html.includes("Desconto neste item (R$)"),"pc campo desconto neste item");
  eq(true,html.includes("Colocar desconto"),"pc botao colocar desconto");
  eq(160,parseValorPc("1.60"),"pc parse 1.60 ponto decimal");
  eq(160,parseValorPc("1,60"),"pc parse 1,60 virgula decimal");
  eq(123456,parseValorPc("1.234,56"),"pc parse milhar br");
  eq("Molho de tomate · Predilecta · 300 g",
     rotuloDescontoPc({nome:"M tom predilect 300g",descricaoNota:"M tom predilect 300g"}),
     "pc modal desconto nome limpo com tamanho");
  eq("Óleo de soja · Soya · 900 ml",
     rotuloDescontoPc({nome:"Ol sj soya pet 900ml",descricaoNota:"Ol sj soya pet 900ml"}),
     "pc modal desconto oleo nome limpo");
  eq(450,parseDigitarPc("2 leite 4.50").precoCentavos,"pc digitar preco com ponto");
}
{
  const cen={nome:"Cenoura",qtd:1,porPeso:true,pesoGramas:390,
    precoCentavos:649,totalCentavos:253,descontoCentavos:59};
  eq(253,subtotalItemPc(cen),"pc cenoura cheio nao zera");
  eq(253,subtotalItemPc({...cen,totalCentavos:null}),"pc cenoura calcula kg");
  eq(true,html.includes('"/kg"'),"pc historico peso preco kg");
}
{
  const engolida={historico:[{id:"qr-nov",origem:"qr",qrConfirmado:true,
    excluido:true,resetEm:1000,atualizadoEm:1000,
    itens:[{nome:"Cafe",atualizadoEm:2000}]}]};
  lapidarInvalidos(engolida);
  eq(false,engolida.historico[0].excluido,"pc recupera novembro engolida");
  const antiga={historico:[{id:"qr-nov",origem:"qr",qrConfirmado:true,
    excluido:true,resetEm:1000,atualizadoEm:1000,
    itens:[{nome:"Cafe",atualizadoEm:500}]}]};
  lapidarInvalidos(antiga);
  eq(true,antiga.historico[0].excluido,"pc lapide antiga nao ressuscita");
}
{
  const st={estoque:[{nome:"Café",tem:0,meta:1,minimo:0,variantes:[{marca:"Caboclo",tem:0}]}],
    faltas:[{id:"lap",nome:"Café",excluido:true,automatica:false,excluidaManual:true,assinaturaEstoque:"0|0|1|0",atualizadoEm:2000}]};
  reconciliarFaltasEstoque(st);
  eq(0,st.faltas.filter(f=>!f.excluido).length,"pc excluir cafe nao renasce");
}

{
  const st={estoque:[],itens:[],faltas:[
    {id:"a",nome:"Leite",qtd:2,automatica:true,origem:"estoque",atualizadoEm:1000},
    {id:"b",nome:"Leite",qtd:1,automatica:false,tamanhoEmbalagem:"1 L",atualizadoEm:2000}]};
  sincronizarEan(st);
  const ativas=st.faltas.filter(f=>!f.excluido);
  eq(1,ativas.length,"pc leite duplicado uma linha");
  eq(3,ativas[0].qtd,"pc leite soma 1+2");
}
eq(false,html.includes("🚩"),"pc quadradinho sem bandeira");
eq(true,html.includes(".quadradinho.marcado"),"pc quadradinho azul marcado");
eq(true,html.includes("Quadradinho de"),"pc quadradinho rotulo");

// ===== auditoria 17/12/2026 =====
{
  // excluir lista: todas copias compativeis, manual, tamanho unico
  const st={itens:[
    {id:"a",nome:"Leite",tamanhoEmbalagem:"1 L"},
    {id:"b",nome:"Leite"},
    {id:"c",nome:"Leite",tamanhoEmbalagem:"500 ml"},
    {id:"d",nome:"Leite",tamanhoEmbalagem:"1 L",origem:"semanal",
     status:"peguei"}],faltas:[],estoque:[]};
  excluirItemListaPc(st,"a");
  eq(true,!!st.itens[0].excluidaManual,"pc excluir lista manual");
  eq(false,!!st.itens[1].excluido,"pc excluir sem tamanho ambiguo fica");
  eq(false,!!st.itens[2].excluido,"pc excluir outro tamanho fica");
  eq(false,!!st.itens[3].excluido,"pc excluir semanal nao mistura");
  const uni={itens:[{id:"a",nome:"Leite",tamanhoEmbalagem:"1 L"},
    {id:"b",nome:"Leite"}],faltas:[],estoque:[]};
  excluirItemListaPc(uni,"a");
  eq(true,!!uni.itens[1].excluido,"pc excluir copia sem tamanho unico");
  const fal={itens:[],estoque:[],faltas:[
    {id:"a",nome:"Suco em pó",sabor:"uva",tamanhoEmbalagem:"25 g"},
    {id:"b",nome:"Suco em pó",sabor:"uva"},
    {id:"c",nome:"Suco em pó",sabor:"limão"}]};
  excluirFaltaManualPc(fal,"a");
  eq(true,!!fal.faltas[1].excluido,"pc excluir falta copia sem tamanho");
  eq(false,!!fal.faltas[2].excluido,"pc excluir falta outro sabor fica");
}
{
  // falta automatica nao renasce com peguei; sem peguei cria
  const st={itens:[{id:"s1",nome:"Café",origem:"semanal",
      status:"peguei",qtd:1}],
    faltas:[],estoque:[{nome:"Café",tem:0,meta:2,minimo:0,
      variantes:[{marca:"Caboclo",tem:0}]}]};
  reconciliarFaltasEstoque(st);
  eq(0,st.faltas.filter(f=>!f.excluido).length,
     "pc falta automatica nao renasce com peguei");
  st.itens[0].status="pendente";
  reconciliarFaltasEstoque(st);
  eq(1,st.faltas.filter(f=>!f.excluido&&f.automatica).length,
     "pc falta automatica volta sem peguei");
}
{
  // desconto nao passa total
  const compra={id:"c1",subtotalCentavos:1000,descontoCentavos:0,
    totalCentavos:1000,itens:[{nome:"Arroz",qtd:1,precoCentavos:1000,
      totalCentavos:1000}]};
  eq(true,aplicarDescontoManualPc(compra,1500,[0],false,0)
    .startsWith("ERRO:"),"pc desconto maior que compra recusa");
  eq(1000,compra.totalCentavos,"pc desconto maior nao muta");
  eq("",aplicarDescontoManualPc(compra,1000,[0],false,0),
     "pc desconto igual total aceita");
  eq(0,compra.totalCentavos,"pc desconto igual total zero");
}
{
  // previsto/contador respeitam flag (+peguei)
  const st={estoque:[],faltas:[],itens:[
    {id:"a",nome:"Arroz",status:"pendente",qtd:1,
     precoRefCentavos:2000,flagCarrinho:true},
    {id:"b",nome:"Feijão",status:"pendente",qtd:1,
     precoRefCentavos:1000},
    {id:"c",nome:"Café",status:"peguei",qtd:1,precoCentavos:1500}]};
  const p=previstoListaPc(st);
  eq(3500,p.total,"pc previsto so flag e peguei");
  eq(2,p.selecionados,"pc contador so flag e peguei");
}
{
  // PUT devolve fundido: adota; resposta antiga mantem atual
  const atual={itens:[{id:"velho"}]};
  const fundido={itens:[{id:"novo"}],estoque:[]};
  eq(fundido,adotarRespostaPutPc({ok:true,estado:fundido},atual),
     "pc adota estado fundido do put");
  eq(atual,adotarRespostaPutPc({ok:true},atual),
     "pc put antigo sem estado mantem atual");
}
{
  // variante lapide empatada nao ressuscita
  const dest={marca:"Tang",sabor:"uva",tem:3,excluido:false,
    atualizadoEm:1000};
  fundirVariantePc(dest,{marca:"Tang",sabor:"uva",tem:0,excluido:true,
    atualizadoEm:1000},{nome:"Suco em pó"});
  eq(true,!!dest.excluido,"pc variante lapide empate vence");
  const dest2={marca:"Tang",sabor:"uva",tem:0,excluido:true,
    atualizadoEm:1000};
  fundirVariantePc(dest2,{marca:"Tang",sabor:"uva",tem:2,
    atualizadoEm:2000},{nome:"Suco em pó"});
  eq(false,!!dest2.excluido,"pc variante ativa mais nova revive");
}

console.log(ok + " passaram, " + falhas + " falharam");
if (falhas) process.exit(1);

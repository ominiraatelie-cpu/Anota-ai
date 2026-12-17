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
;globalThis.__pc = {sincronizarEan, temEstoque, mesmoProduto, comparativoUltimasMensais, seriePrecosPc, tipoProduto, fragranciaProduto, setEstado:(e)=>{estado=e;}};`);
const {sincronizarEan, temEstoque, mesmoProduto, comparativoUltimasMensais, seriePrecosPc, tipoProduto, fragranciaProduto, setEstado} = globalThis.__pc;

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
eq(true, html.includes('class="cat-ocultar"') && html.includes('"Mostrar":"Ocultar"'), "pc categoria botao escrito ocultar/mostrar");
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
console.log(`${ok} passaram, ${falhas} falharam`);
process.exit(falhas ? 1 : 0);

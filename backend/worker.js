// Worker ISOLADO do Anota Ai, Muse (Cloudflare). Nao compartilha nada com
// outros sistemas da Su.
// Rotas (Authorization: Bearer <TOKEN do app>):
//   GET/PUT /estado  -> estado JSON (lista, falta em casa, historico, limite)
//   GET/PUT /versao  -> manifesto {versionCode, versionName} da release atual
//   GET/PUT /apk     -> APK da release atual (atualizacao direta pelo app)
//   GET/PUT /pc-versao -> manifesto da versao de PC
//   GET/PUT /pc      -> modelo HTML do PC (com __ENDPOINT__/__TOKEN__;
//                       o arquivo da Su injeta o acesso dele ao baixar)
//   GET /produto?ean= -> nome/marca/tamanho por codigo de barras
//                       (Open Food/Beauty/Products Facts, cache KV)
//   GET /pc/<chave>  -> PC hospedado (Su, 16/12/2026: "era isso que eu
//                       queria"): link secreto derivado do TOKEN, pagina
//                       sempre nova (no-store) — atualizar a pagina =
//                       versao nova, sem baixar arquivo. Link = chave
//                       dela, nao compartilhar.
//   POST    /qr      -> {chave} consulta NFC-e na SEFAZ-SP e devolve JSON
//                       limpo (emitente, data, itens agrupados, totais).
//                       NAO guarda chave nem CPF: devolve so o hash da chave
//                       (para o app nao arquivar o mesmo cupom duas vezes).
// Armazenamento: KV dedicado (binding MERCADO_KV).

const ENTIDADES = { aacute:"á",agrave:"à",acirc:"â",atilde:"ã",eacute:"é",egrave:"è",
  ecirc:"ê",iacute:"í",oacute:"ó",ograve:"ò",ocirc:"ô",otilde:"õ",uacute:"ú",
  ccedil:"ç",Aacute:"Á",Agrave:"À",Acirc:"Â",Atilde:"Ã",Eacute:"É",Ecirc:"Ê",
  Iacute:"Í",Oacute:"Ó",Ocirc:"Ô",Otilde:"Õ",Uacute:"Ú",Ccedil:"Ç" };
function decodificarEntidades(s) {
  return s
    .replace(/&([A-Za-z]+);/g, (m, n) => ENTIDADES[n] || m)
    .replace(/&nbsp;/gi, " ").replace(/&amp;/gi, "&").replace(/&lt;/gi, "<")
    .replace(/&gt;/gi, ">").replace(/&quot;/gi, '"').replace(/&#39;|&apos;/gi, "'")
    .replace(/&#(\d+);/g, (_, n) => String.fromCharCode(parseInt(n, 10)))
    .replace(/&#x([0-9a-fA-F]+);/g, (_, n) => String.fromCharCode(parseInt(n, 16)));
}
function textoDe(html) {
  return decodificarEntidades(
    html.replace(/<script[\s\S]*?<\/script>/gi, " ")
        .replace(/<style[\s\S]*?<\/style>/gi, " ")
        .replace(/<\/(tr|div|p|li|h\d|table)>/gi, "\n")
        .replace(/<br\s*\/?>/gi, "\n")
        .replace(/<[^>]+>/g, " "));
}
function centavos(s) {
  if (!s) return 0;
  s = String(s).trim().replace(/\./g, "").replace(",", ".");
  const v = parseFloat(s);
  return isNaN(v) ? 0 : Math.round(v * 100);
}
function numero(s) {
  const v = parseFloat(String(s).trim().replace(/\./g, "").replace(",", "."));
  return isNaN(v) ? 0 : v;
}
// dinheiro da pagina: "21,29", "10,9", "6.599" (sem centavos) e
// unitario com ate 4 casas ("2,9900") — todos aparecem na SEFAZ-SP
const DINHEIRO = "([0-9]{1,3}(?:\\.[0-9]{3})+(?:,[0-9]{1,4})?|[0-9]+(?:,[0-9]{1,4})?)";

function localSugerido(emitente) {
  const e = (emitente || "").toUpperCase();
  if (e.includes("SENDAS") || e.includes("ASSAI") || e.includes("ASSAÍ")) return "Assaí";
  if (e.includes("ATACADAO") || e.includes("ATACADÃO")) return "Atacadão";
  if (e.includes("CARREFOUR")) return "Carrefour";
  if (e.includes("TENDA")) return "Tenda Atacado";
  if (e.includes("WMS") || e.includes("WALMART")) return "Walmart";
  if (e.includes("PAO DE ACUCAR") || e.includes("PÃO DE AÇÚCAR")) return "Pão de Açúcar";
  if (e.includes("EXTRA")) return "Extra";
  let nome = (emitente || "").replace(/\b(LTDA|S\/A|S\.A\.|EIRELI|ME|EPP)\b\.?/gi, "")
    .replace(/\s+/g, " ").trim();
  return nome.toLowerCase().replace(/(^|\s)\S/g, (c) => c.toUpperCase());
}

// ---------- MARCA (oscilacao so faz sentido por item+marca) ----------
function semAcento(s) {
  return (s || "").toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "");
}
const MARCAS = {
  "assai chef": "Assaí Chef", "dom pedro": "Dom Pedro", "d pedro": "Dom Pedro",
  "oral b": "Oral-B", "3 coracoes": "3 Corações", "hellmanns": "Hellmann's",
  "caboclo": "Caboclo", "caboc": "Caboclo", "pilao": "Pilão", "melitta": "Melitta",
  "camil": "Camil", "predilecta": "Predilecta", "predilect": "Predilecta",
  "heinz": "Heinz", "downy": "Downy", "vigor": "Vigor", "yoki": "Yoki",
  "panco": "Panco", "albany": "Albany", "limpol": "Limpol", "vitaliv": "Vitaliv",
  "ipanema": "Ipanema", "saboroso": "Saboroso", "hyris": "Hyris", "lipex": "Lipex",
  "mid": "Mid", "tang": "Tang", "sazon": "Sazón", "qualy": "Qualy",
  "supreme": "Supreme", "nestle": "Nestlé", "italac": "Italac",
  "piracanjuba": "Piracanjuba", "sadia": "Sadia", "perdigao": "Perdigão",
  "seara": "Seara", "knorr": "Knorr", "maggi": "Maggi", "renata": "Renata",
  "adria": "Adria", "ype": "Ypê", "omo": "Omo", "ariel": "Ariel",
  "tixan": "Tixan", "comfort": "Comfort", "colgate": "Colgate",
  "sorriso": "Sorriso", "liza": "Liza", "soya": "Soya", "coqueiro": "Coqueiro",
  "fugini": "Fugini", "elefante": "Elefante", "assai": "Assaí",
  "atacadao": "Atacadão", "carrefour": "Carrefour", "familiar": "Familiar",
  "assim": "Assim", "suprema": "Suprema", "alvejapro": "AlvejaPro",
};
const REGRAS_NOTA = [
  [" suc aur int", "Suco de uva integral", "Aurora"],
  [" l po itam", "Leite em pó", "Itambé"],
  [" esp m uso ype", "Esponja multiuso", "Ypê"],
  [" p h fam", "Papel higiênico", "Familiar"],
  [" t man assim", "Tira-manchas", "Assim"],
  [" hast cot johnson", "Hastes de algodão", "Johnson"],
  [" alvejapro", "Alvejante percarbonato", "AlvejaPro"],
  [" feirinha plast", "Feirinha plástica", ""],
  [" agua sanit suprem", "Água sanitária", "Suprema"],
  [" cafe caboc", "Café", "Caboclo"], [" mac camil", "Macarrão", "Camil"],
  [" m tom predilect", "Molho de tomate", "Predilecta"],
  [" amac downy", "Amaciante", "Downy"], [" maione heinz", "Maionese", "Heinz"],
  [" req vigor", "Requeijão", "Vigor"],
  [" arroz assai", "Arroz", "Assaí Chef"], [" ac ref assai", "Açúcar", "Assaí Chef"],
  [" lt int assai", "Leite", "Assaí Chef"], [" suco assai", "Suco", "Assaí"],
  [" bat palha assai", "Batata palha", "Assaí"],
  [" feij", "Feijão", ""], [" saboroso", "Feijão", "Saboroso"],
  [" p hig hyris", "Papel higiênico", "Hyris"],
  [" cr oral b", "Pasta de dente", "Oral-B"],
  [" blo lipex", "Bloco sanitário", "Lipex"],
  [" sbt albany", "Sabonete", "Albany"], [" lv ro po", "Sabão em pó", ""],
  [" det limpol", "Detergente", "Limpol"], [" ol sj vitaliv", "Óleo", "Vitaliv"],
  [" ol misto d pedro", "Óleo composto", "Dom Pedro"],
  [" ref mid maracuja", "Suco de maracujá", "Mid"],
  [" mid maracuja", "Suco de maracujá", "Mid"],
  [" ref mid baun", "Suco baunilha e limão", "Mid"],
  [" mid baun", "Suco baunilha e limão", "Mid"],
  [" ref tang limao", "Suco Tang limão", "Tang"],
  [" tang limao", "Suco Tang limão", "Tang"],
  [" ref tang guarana", "Suco Tang guaraná", "Tang"],
  [" tang guarana", "Suco Tang guaraná", "Tang"],
  [" ref tang uva", "Suco Tang uva", "Tang"],
  [" tang uva", "Suco Tang uva", "Tang"],
  [" parm ipanema", "Queijo ralado", "Ipanema"],
  [" sazon nordeste", "Tempero Sazón nordeste", "Ajinomoto"],
  [" sazon", "Tempero Sazón", "Ajinomoto"],
  [" fuba", "Fubá", ""], [" yoki", "Fubá", "Yoki"],
  [" pao forma panco", "Pão de forma", "Panco"],
  [" toalha kitchen", "Papel toalha", ""], [" at sol", "Atum", ""],
  [" cenoura", "Cenoura", ""], [" marg supreme", "Margarina", "Supreme"],
  [" bisc marilan mantei", "Biscoito de manteiga", "Marilan"],
  [" bisc marilan", "Biscoito", "Marilan"], [" bisc", "Biscoito", ""],
  [" neston vit mor/pe/b", "Neston vitaminas morango/pêssego/banana", "Nestlé"],
  [" neston", "Neston", "Nestlé"],
  [" milho pipoca argent", "Milho de pipoca argentino", ""],
  [" milho pipoca", "Milho de pipoca", ""],
  [" mini salgados mix kg pad", "Mini salgados mix de padaria", ""],
  [" mini salgados", "Mini salgados", ""],
];
/** Descricao da nota -> {item, marca}; so marca que a descricao diz. */
export function itemMarcaDaNota(descricao) {
  const d = " " + semAcento(descricao).replace(/[^a-z0-9/ ]/g, " ")
    .replace(/\s+/g, " ").trim() + " ";
  let item = null, marca = "";
  for (const [trecho, nomeItem, nomeMarca] of REGRAS_NOTA) {
    if (!d.includes(trecho)) continue;
    if (item === null) item = nomeItem;
    if (nomeMarca && !marca) marca = nomeMarca;
    if (item && marca) break;
  }
  if (item) return { item, marca };
  const limpa = d.replace(/\b\d+(kg|g|ml|l|un)?\b/g, " ").replace(/\s+/g, " ").trim();
  const toks = limpa.split(" ");
  for (let tam = Math.min(3, toks.length - 1); tam >= 1; tam--) {
    const cand = toks.slice(-tam).join(" ");
    if (MARCAS[cand]) {
      const resto = toks.slice(0, -tam).join(" ");
      return { item: resto.replace(/^\S/, (c) => c.toUpperCase()), marca: MARCAS[cand] };
    }
  }
  return { item: limpa.replace(/^\S/, (c) => c.toUpperCase()), marca: "" };
}

/** Interpreta a pagina publica da NFC-e (SEFAZ-SP). Puro/testavel. */
export function parseNfce(html) {
  const texto = textoDe(html);
  const linhas = texto.split("\n").map((l) => l.replace(/\s+/g, " ").trim()).filter(Boolean);
  const tudo = linhas.join("\n");

  let emitente = "";
  const mU20 = html.match(/id=["']u20["'][^>]*>([\s\S]*?)<\/div>/i);
  if (mU20) emitente = textoDe(mU20[1]).replace(/\s+/g, " ").trim();
  if (!emitente) {
    const idx = linhas.findIndex((l) => /CNPJ:/i.test(l));
    for (let k = idx - 1; k >= 0 && idx >= 0; k--) {
      const l = linhas[k];
      if (/DANFE|DOCUMENTO AUXILIAR|Consulta|NFC-e/i.test(l)) continue;
      emitente = l; break;
    }
  }

  let data = 0;
  const mData = tudo.match(/Emiss[aã]o:\s*(\d{2})\/(\d{2})\/(\d{4})\s+(\d{2}):(\d{2}):(\d{2})/i);
  if (mData) data = Date.UTC(+mData[3], +mData[2] - 1, +mData[1], +mData[4] + 3, +mData[5], +mData[6]);

  const brutos = [];
  const descontosBrutos = [];
  // desconto DISCRIMINADO por item (cupom "Desconto no item 2 - 2,00",
  // detalhe "Vl./Valor do Desconto", "vDesc"); NUNCA o total do rodape
  // "Descontos R$: 11,98" (plural) — a pagina-resumo da SEFAZ-SP nao
  // discrimina de qual item e o desconto (15/12/2026, cupom do Assai)
  const reDescontoItem = new RegExp(
    "Desconto\\s+(?:no\\s+|do\\s+)?item\\s*\\d*\\s*[-:]?\\s*(?:R\\$\\s*)?" + DINHEIRO +
    "|(?:Vl\\.|Valor do)\\s*Desconto\\s*:?\\s*(?:R\\$\\s*)?" + DINHEIRO +
    "|vDesc\\s*:?\\s*(?:R\\$\\s*)?" + DINHEIRO +
    "|Desconto(?!s)\\s*[-:]\\s*(?:R\\$\\s*)?" + DINHEIRO, "i");
  const reItem = new RegExp(
    "^(.+?)\\s*(?:\\(C[oó]digo:\\s*([^)]*?)\\))?\\s*Qtd?e?\\.:\\s*([0-9.,]+)\\s*(?:UN:\\s*(\\S+))?\\s*Vl\\.\\s*Unit\\.:\\s*(?:R\\$\\s*)?" +
    DINHEIRO + "\\s*(?:(?:Vl\\.|Valor do)\\s*Desconto\\s*:?\\s*(?:R\\$\\s*)?" +
    DINHEIRO + "\\s*)?(?:\\|\\s*)?Vl\\.\\s*Total\\s*:?\\s*(?:R\\$\\s*)?" + DINHEIRO, "i");
  // DANFE da consulta completa (ConsultaPublica): item em duas
  // linhas, um por unidade — nome+codigo+"Vl. Total" na 1a,
  // Qtde/UN/Vl. Unit.+valor total na 2a. Diferente do resumo do QR.
  const descontoRotulado = "(?:(?:Vl\\.|Valor do)\\s+Desconto" +
    "|Desconto(?:\\s+(?:no|do)\\s+item)?)\\s*[-:]?\\s*(?:R\\$\\s*)?";
  const reDanfeNome = new RegExp(
    "^(.+?)\\s*\\(C[oó]digo:\\s*([^)]*?)\\)\\s*Vl\\.\\s*Total\\s*:?\\s*" +
    "(?:R\\$\\s*)?(?:" + DINHEIRO + ")?\\s*$", "i");
  const reDanfeQtde = new RegExp(
    "^Qtd?e?\\.:\\s*([0-9.,]+)\\s*(?:UN:\\s*(\\S+))?\\s*Vl\\.\\s*Unit\\.:\\s*" +
    "(?:R\\$\\s*)?" + DINHEIRO +
    "(?:\\s+" + descontoRotulado + DINHEIRO + ")?" +
    "(?:\\s+(?:R\\$\\s*)?" + DINHEIRO + ")?" +
    "(?:\\s+" + descontoRotulado + DINHEIRO + ")?\\s*$", "i");
  const reDanfeLinha = new RegExp(
    "([^\\n()]{2,90}?)\\s*\\(C[oó]digo:\\s*([^)]*?)\\)\\s*Vl\\.\\s*Total\\s*:?\\s*" +
    "(?:R\\$\\s*)?(?:" + DINHEIRO + ")?\\s+Qtd?e?\\.:\\s*([0-9.,]+)\\s*" +
    "(?:UN:\\s*(\\S+))?\\s*Vl\\.\\s*Unit\\.:\\s*(?:R\\$\\s*)?" + DINHEIRO +
    "(?:\\s+" + descontoRotulado + DINHEIRO + ")?" +
    "(?:\\s+(?:R\\$\\s*)?" + DINHEIRO + ")?" +
    "(?:\\s+" + descontoRotulado + DINHEIRO + ")?", "i");
  const descontoNoTexto = (t) => {
    const md = t.match(reDescontoItem);
    if (md) for (let g = 1; g <= 4; g++) if (md[g]) return centavos(md[g]);
    return 0; };
  const linhasTr = html.split(/<tr[\s>]/i).map((trechoBruto) => {
    const trecho = trechoBruto.slice(trechoBruto.indexOf(">") + 1);
    return textoDe(trecho.split(/<\/tr>/i)[0]).replace(/\s+/g, " ").trim(); });
  for (let ti = 0; ti < linhasTr.length; ti++) {
    const t = linhasTr[ti];
    const m = t.match(reItem);
    if (m) { brutos.push(m); descontosBrutos.push(descontoNoTexto(t)); continue; }
    const mNome = t.match(reDanfeNome);
    if (mNome && ti + 1 < linhasTr.length) {
      const mQ = linhasTr[ti + 1].match(reDanfeQtde);
      if (mQ) {
        const total = mQ[5] || mNome[3];
        if (total) {
          brutos.push([null, mNome[1], mNome[2], mQ[1], mQ[2], mQ[3], null, total]);
          descontosBrutos.push(mQ[4] ? centavos(mQ[4])
            : mQ[6] ? centavos(mQ[6]) : 0);
          ti++; continue; } } }
    const mDanfe = t.match(reDanfeLinha);
    if (mDanfe) {
      const total = mDanfe[8] || mDanfe[3];
      if (total) {
        brutos.push([null, mDanfe[1], mDanfe[2], mDanfe[4], mDanfe[5],
          mDanfe[6], null, total]);
        descontosBrutos.push(mDanfe[7] ? centavos(mDanfe[7])
          : mDanfe[9] ? centavos(mDanfe[9]) : 0);
        continue; } }
    if (brutos.length) {
      // linha de desconto em <tr> separada, logo depois do item
      const desc = descontoNoTexto(t);
      if (desc && !descontosBrutos[descontosBrutos.length - 1])
        descontosBrutos[descontosBrutos.length - 1] = desc; }
  }
  if (!brutos.length) {
    const reDanfeGlobal = new RegExp(reDanfeLinha.source, "gi");
    let m;
    while ((m = reDanfeGlobal.exec(tudo)) !== null) {
      const total = m[8] || m[3];
      if (!total) continue;
      brutos.push([null, m[1], m[2], m[4], m[5], m[6], null, total]);
      descontosBrutos.push(m[7] ? centavos(m[7])
        : m[9] ? centavos(m[9]) : 0); }
  }
  if (!brutos.length) {
    const reGlobal = new RegExp(
      "([^\\n|()]{2,90}?)\\s*(?:\\(C[oó]digo:\\s*([^)]*?)\\))?\\s*Qtd?e?\\.:\\s*([0-9.,]+)\\s*(?:UN:\\s*(\\S+))?\\s*Vl\\.\\s*Unit\\.:\\s*(?:R\\$\\s*)?" +
      DINHEIRO + "\\s*(?:(?:Vl\\.|Valor do)\\s*Desconto\\s*:?\\s*(?:R\\$\\s*)?" +
    DINHEIRO + "\\s*)?(?:\\|\\s*)?Vl\\.\\s*Total\\s*:?\\s*(?:R\\$\\s*)?" + DINHEIRO, "gi");
    let m;
    while ((m = reGlobal.exec(tudo.replace(/\n/g, " "))) !== null) {
      brutos.push(m); descontosBrutos.push(0); }
  }
  // "Desconto no item N - X" fora da linha (padrao do cupom impresso),
  // casando pelo numero do item, sem duplicar o ja capturado na linha
  {
    const reDescNum = new RegExp(
      "Desconto\\s+no\\s+item\\s*(\\d+)\\s*[-:]?\\s*(?:R\\$\\s*)?" + DINHEIRO, "gi");
    let md;
    while ((md = reDescNum.exec(tudo)) !== null) {
      const idx = parseInt(md[1], 10) - 1;
      if (idx >= 0 && idx < descontosBrutos.length && !descontosBrutos[idx])
        descontosBrutos[idx] = centavos(md[2]); }
  }

  // desconto total e o do rodape ("Descontos R$:"), nunca o rotulado
  // de um item ("Vl. Desconto: 0,50" na DANFE)
  const descontoNotaBruto = (() => {
    let m = tudo.match(new RegExp("Descontos\\s*(?:R\\$)?\\s*:?\\s*" + DINHEIRO, "i"));
    if (!m) m = tudo.match(new RegExp(
      "(?<!Vl\\. )(?<!Valor do )Desconto\\s+R\\$\\s*:?\\s*" + DINHEIRO, "i"));
    return m ? centavos(m[1]) : 0; })();
  let embutidoAcumulado = 0;
  const mapa = new Map();
  for (let bi = 0; bi < brutos.length; bi++) { const m = brutos[bi];
    let descontoBruto = descontosBrutos[bi] || 0;
    const nome = m[1].replace(/\s+/g, " ").trim().replace(/^\d+\s+/, "");
    const codigo = (m[2] || "").trim();
    const qtd = numero(m[3]);
    const unidade = (m[4] || "UN").trim().toUpperCase();
    const unit = centavos(m[5]);
    let total = centavos(m[7]);
    // total menor que qtd x unitario = desconto embutido no total da
    // linha (total ja pago), inclusive por peso; tolerancia pro
    // arredondamento do unitario e teto no desconto total da nota
    const esperado = /^(KG|KGS|GR|G)$/.test(unidade)
      ? Math.round(qtd * unit) : Math.round(qtd) * unit;
    // qtd 1 em item KG e placeholder de peso, nao desconto embutido
    const pesoPlaceholder = /^(KG|KGS|GR|G)$/.test(unidade) && qtd % 1 === 0;
    if (!descontoBruto && !pesoPlaceholder && unit > 0 && total > 0
        && esperado - total > Math.max(2, Math.round(qtd))
        && (!descontoNotaBruto
          || embutidoAcumulado + (esperado - total) <= descontoNotaBruto + 1)) {
      descontoBruto = esperado - total;
      embutidoAcumulado += descontoBruto;
      total = esperado; }
    const chaveGrupo = [codigo, nome.toUpperCase(), unidade, unit].join("|");
    const atual = mapa.get(chaveGrupo);
    if (atual) { atual.qtd += qtd; atual.totalCentavos += total;
      atual.descontoCentavos += descontoBruto; }
    else mapa.set(chaveGrupo, { nome, codigo, qtd, unidade,
      precoUnitCentavos: unit, totalCentavos: total,
      descontoCentavos: descontoBruto });
  }
  const itens = [...mapa.values()].map((i) => {
    const unidadePeso = /^(KG|KGS|GR|G)$/.test(i.unidade);
    const nomePeso = /\bkg\b/.test(semAcento(i.nome));
    const porPeso = (unidadePeso && i.qtd > 0)
      || (nomePeso && i.precoUnitCentavos > 0 && i.totalCentavos > 0
          && i.totalCentavos !== Math.round(i.qtd) * i.precoUnitCentavos);
    const pesoGramas = !porPeso ? 0
      : (unidadePeso && i.qtd % 1 !== 0)
        ? Math.round(i.qtd * (/^G/.test(i.unidade) ? 1 : 1000))
        : (i.precoUnitCentavos > 0 && i.totalCentavos > 0
          ? Math.round(i.totalCentavos * 1000 / i.precoUnitCentavos)
          : Math.round(i.qtd * 1000));
    const { item, marca } = itemMarcaDaNota(i.nome);
    return {
      // item + marca extraidos da descricao ("CAFE CABOC" -> Cafe/Caboclo);
      // nome continua sendo a descricao no padrao, pra conferencia
      nome: i.nome.toLowerCase().replace(/^\S/, (c) => c.toUpperCase()),
      item, marca,
      codigo: i.codigo, unidade: i.unidade,
      qtd: porPeso ? 1 : Math.max(1, Math.round(i.qtd)),
      porPeso,
      pesoGramas,
      precoCentavos: i.precoUnitCentavos,
      totalCentavos: i.totalCentavos,
      descontoCentavos: i.descontoCentavos || 0,
    };
  });

  const buscar = (re) => { const m = tudo.match(re); return m ? centavos(m[1]) : 0; };
  let subtotal = buscar(new RegExp("Valor total(?:\\s+da nota)?\\s*(?:R\\$)?\\s*:?\\s*" + DINHEIRO, "i"));
  let desconto = descontoNotaBruto;
  let total = buscar(new RegExp("Valor a pagar\\s*(?:R\\$)?\\s*:?\\s*" + DINHEIRO, "i"));
  const somaItens = itens.reduce((s, i) => s + i.totalCentavos, 0);
  if (!subtotal) subtotal = somaItens;
  if (!total) total = subtotal - desconto;
  if (!desconto && subtotal > total) desconto = subtotal - total;

  // desconto total sem discriminacao NAO rateia (regra da Su): a parte
  // sem dono fica so no descontoCentavos da nota, sem tocar item nenhum
  const discriminado = itens.reduce((soma, i) => soma + (i.descontoCentavos || 0), 0);

  return {
    emitente, local: localSugerido(emitente), data,
    itens, qtdLinhas: brutos.length,
    subtotalCentavos: subtotal, descontoCentavos: desconto, totalCentavos: total,
    descontoDiscriminadoCentavos: discriminado,
    descontoSemDonoCentavos: Math.max(0, desconto - discriminado),
  };
}

export function chaveValida(chave) {
  if (!/^\d{44}$/.test(chave)) return false;
  let soma = 0, peso = 2;
  for (let i = 42; i >= 0; i--) { soma += parseInt(chave[i], 10) * peso; peso = peso === 9 ? 2 : peso + 1; }
  const resto = soma % 11;
  const dv = resto === 0 || resto === 1 ? 0 : 11 - resto;
  return dv === parseInt(chave[43], 10);
}

async function sha256Hex(texto) {
  const buf = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(texto));
  return [...new Uint8Array(buf)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

/** Variantes legitimas da consulta, preservando os parametros originais do
    QR (ex.: versao 2 com hash do CSC — descartar o hash e reconstruir
    |3|1 pode fazer a SEFAZ recusar a nota). Pipe sempre codificado. */
export function urlsConsulta(conteudo, chave) {
  const base = "https://www.nfce.fazenda.sp.gov.br";
  const urls = [];
  const add = (u) => { if (u && !urls.includes(u)) urls.push(u); };
  let pOriginal = "";
  const m = String(conteudo || "").match(/[?&]p=([^&\s]+)/i);
  if (m) { try { pOriginal = decodeURIComponent(m[1]); } catch (e) { pOriginal = m[1]; } }
  const cod = (p) => encodeURIComponent(p);
  if (pOriginal && pOriginal.includes(chave)) {
    add(base + "/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p=" + cod(pOriginal));
    add(base + "/qrcode?p=" + cod(pOriginal));
  }
  add(base + "/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p=" + cod(chave + "|3|1"));
  add(base + "/qrcode?p=" + cod(chave + "|3|1"));
  add("https://nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p=" + cod(chave + "|3|1"));
  return urls;
}

/** O que a pagina devolvida realmente e (pra erro honesto, sem chute). */
export function classificarHtml(html, nota) {
  if (nota && nota.itens && nota.itens.length) return "itens";
  const t = semAcento(textoDe(html || ""));
  if (/captcha|nao sou um robo|recaptcha|hcaptcha|verificacao de seguranca/.test(t)) return "captcha";
  if (/formato de qr-code nao suportado|qr code invalido|parametros invalidos/.test(t)) return "erro-formato";
  if (/nao encontrada|nao localizado|inexistente|sem registro/.test(t)) return "nao-encontrada";
  if (/acesso negado|bloqueado|forbidden|cloudflare|attention required/.test(t)) return "bloqueio";
  if (/erro|indisponivel|fora do ar|tente novamente/.test(t)) return "erro-sefaz";
  return "desconhecido";
}

async function consultarQr(req) {
  let chave = "", htmlEnviado = "", conteudo = "";
  const url = new URL(req.url);
  if (req.method === "POST") {
    try { const corpo = await req.json();
      chave = String(corpo.chave || corpo.conteudo || "");
      conteudo = String(corpo.conteudo || corpo.chave || "");
      htmlEnviado = String(corpo.html || ""); }
    catch (e) { /* corpo vazio */ }
  } else { chave = url.searchParams.get("chave") || ""; conteudo = chave; }
  const achou = chave.replace(/\D/g, "").match(/\d{44}/);
  chave = achou ? achou[0] : "";
  const erro = (msg, status, extra) => new Response(
    JSON.stringify(Object.assign({ ok: false, erro: msg }, extra || {})),
    { status, headers: { "Content-Type": "application/json" } });
  if (!chave) return erro("Não achei a chave de 44 dígitos nesse QR. Tenta de novo, com o cupom bem enquadrado.", 400);
  if (!chaveValida(chave)) return erro("Essa chave não confere (dígito verificador). Confere os números do cupom e tenta de novo.", 400);
  if (!chave.startsWith("35"))
    return erro("Esse cupom não é de São Paulo (SP). Por enquanto eu leio cupom da SEFAZ-SP.", 400);

  const consultas = urlsConsulta(conteudo, chave);
  // HTML que o app buscou direto do celular: interpreta; se nao tiver itens,
  // devolve a classificacao pro app tentar a proxima variante / parser local.
  if (htmlEnviado) {
    const nota = parseNfce(htmlEnviado);
    if (nota.itens.length && nota.totalCentavos) {
      nota.ok = true; nota.chaveHash = await sha256Hex(chave);
      return new Response(JSON.stringify(nota), { headers: { "Content-Type": "application/json" } });
    }
    return erro("A página que a SEFAZ devolveu não tinha os itens da nota.",
      502, { erroCodigo: "html-sem-itens", classificacao: classificarHtml(htmlEnviado, nota), consultas });
  }
  // Sem HTML: tenta daqui cada variante; pagina sem itens NAO encerra —
  // pede pro app buscar direto do celular (a SEFAZ recusa datacenter).
  let ultimoErro = "";
  for (const consulta of consultas) {
    try {
      const ctl = new AbortController();
      const timer = setTimeout(() => ctl.abort(), 12000);
      const resp = await fetch(consulta, {
        signal: ctl.signal, redirect: "follow",
        headers: {
          "User-Agent": "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36",
          "Accept": "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
          "Accept-Language": "pt-BR,pt;q=0.9",
        },
      });
      clearTimeout(timer);
      if (resp.ok) {
        const html = await resp.text();
        const nota = parseNfce(html);
        if (nota.itens.length && nota.totalCentavos) {
          nota.ok = true; nota.chaveHash = await sha256Hex(chave);
          return new Response(JSON.stringify(nota), { headers: { "Content-Type": "application/json" } });
        }
        ultimoErro = classificarHtml(html, nota);
      } else ultimoErro = "erro " + resp.status;
    } catch (e) { ultimoErro = "sem conexao"; }
  }
  return new Response(JSON.stringify({ ok: false, precisaHtml: true,
    consultaUrl: consultas[0], consultas,
    erro: "A SEFAZ nao respondeu pro servidor (" + ultimoErro + "). Vou tentar direto do seu celular." }),
    { status: 502, headers: { "Content-Type": "application/json" } });
}

// ---- codigo de barras do produto (Su, 16/12/2026) ----
// 1a onda: bases publicas abertas (sem chave). 2a onda (Su cobrou
// 16/12 a noite: "nao era pra procurar na Internet?"): catalogos
// publicos de lojas brasileiras (VTEX) e do Mercado Livre, sempre
// conferindo que o EAN devolvido e o mesmo procurado. So devolve o
// que a fonte diz; nao achou = encontrado:false, nunca inventa.
// Resultado fica em cache no KV isolado.
export function eanValido(codigo) {
  const c = String(codigo || "").replace(/\D/g, "");
  if (![8, 12, 13].includes(c.length)) return false;
  let soma = 0;
  for (let i = 0; i < c.length - 1; i++)
    soma += (+c[i]) * ((c.length - i) % 2 === 0 ? 3 : 1);
  return (10 - (soma % 10)) % 10 === +c[c.length - 1];
}
export function nomeProdutoLimpo(nome, marca) {
  const semAcento = (s) => String(s || "").toLowerCase()
    .normalize("NFD").replace(/[\u0300-\u036f]/g, "");
  const toks = String(nome || "").replace(/\s+/g, " ").trim().split(" ");
  const marcaToks = semAcento(marca).trim().split(" ");
  const fora = [];
  for (let i = 0; i < toks.length; i++) {
    const chave = semAcento(toks[i]).replace(/[^a-z0-9/]/g, "");
    if (marcaToks[0] && i + marcaToks.length <= toks.length &&
        marcaToks.every((m, j) =>
          semAcento(toks[i+j]).replace(/[^a-z0-9/]/g, "") === m)) {
      i += marcaToks.length - 1; continue; }
    if (/^\d+(?:[.,]\d+)?(kg|g|gr|ml|l|un|rolos?|folhas?)?$/.test(chave) &&
        (/[a-z]/.test(chave) || i === toks.length - 1)) continue;
    if (/^(kg|g|gr|ml|l|un|sache|pacote|pct|embalagem|tradicional)$/.test(chave))
      continue;
    if (toks[i]) fora.push(toks[i]);
  }
  const limpo = fora.join(" ");
  if (semAcento(limpo) === "molho" ||
      semAcento(limpo).startsWith("molho de tomate"))
    return "Molho de tomate";
  if (semAcento(limpo).startsWith("refresco em po") ||
      semAcento(limpo).startsWith("suco em po"))
    return "Suco em pó";
  if (semAcento(limpo).startsWith("requeijao")) return "Requeijão";
  return limpo ? limpo[0].toUpperCase() + limpo.slice(1) : limpo;
}

export function produtoDaBase(json, fonte) {
  if (!json || json.status !== 1 || !json.product) return null;
  const pr = json.product;
  const nome = String(pr.product_name_pt || pr.product_name || "").trim();
  if (!nome) return null;
  const marcaBruta = String(pr.brands || "").split(",")[0].trim();
  const marca = marcaBruta.toLowerCase() === "stella doro"
    ? "Stella Doro" : marcaBruta;
  const tamanho = String(pr.quantity || "").trim();
  return { encontrado: true, nome: nomeProdutoLimpo(nome, marca),
    marca, tamanho, fonte };
}
export function tamanhoDoNome(nome) {
  const m = String(nome || "").match(
    /(\d+(?:[.,]\d+)?)\s*(kg|g|gr|ml|l|litros?|rolos?|unidades?|un)\b/i);
  if (!m) return "";
  const un = m[2].toLowerCase().replace("litros", "L").replace("litro", "L")
    .replace("gr", "g").replace("unidades", "un").replace("unidade", "un");
  return m[1] + " " + (un === "l" ? "L" : un);
}
// Loja VTEX: array de produtos, items[] = SKUs com ean proprio.
// So aceita se algum SKU tiver EXATAMENTE o EAN procurado.
export function produtoDaLoja(json, ean, fonte) {
  if (!Array.isArray(json)) return null;
  for (const p of json) {
    const item = (p.items || []).find(
      (i) => String(i.ean || "").replace(/\D/g, "") === ean);
    if (!item) continue;
    const nomeBruto = String(p.productName || item.nameComplete || "").trim();
    if (!nomeBruto) return null;
    const marca = String(p.brand || "").trim();
    return { encontrado: true, nome: nomeProdutoLimpo(nomeBruto, marca),
      marca, tamanho: tamanhoDoNome(nomeBruto), fonte };
  }
  return null;
}
// Mercado Livre (catalogo): results[] com attributes; valida GTIN
// quando o atributo vem, senao confia na busca por product_identifier.
export function produtoDoMercadoLivre(json, ean) {
  const r = json && Array.isArray(json.results) && json.results[0];
  if (!r || !r.name) return null;
  const attrs = {};
  for (const a of r.attributes || [])
    if (a.id) attrs[a.id] = a.value_name || "";
  const gtin = String(attrs.GTIN || "").replace(/\D/g, "");
  if (gtin && gtin !== ean) return null;
  const marca = String(attrs.BRAND || "").trim();
  const tamanho = String(attrs.NET_WEIGHT || attrs.WEIGHT || "").trim()
    || tamanhoDoNome(r.name);
  return { encontrado: true, nome: nomeProdutoLimpo(r.name, marca),
    marca, tamanho, fonte: "Mercado Livre" };
}
const LOJAS_PRODUTO = [
  ["www.carrefour.com.br", "Carrefour"],
  ["www.paodeacucar.com", "Pão de Açúcar"],
  ["www.drogasil.com.br", "Drogasil"],
  ["www.drogaraia.com.br", "Droga Raia"],
  ["www.panvel.com", "Panvel"],
  ["www.extrafarma.com.br", "Extrafarma"],
  ["www.americanas.com.br", "Americanas"],
  ["www.petz.com.br", "Petz"],
  ["www.cobasi.com.br", "Cobasi"],
  ["www.kalunga.com.br", "Kalunga"],
  ["www.leroymerlin.com.br", "Leroy Merlin"],
];
const BASES_PRODUTO = [
  ["https://world.openfoodfacts.org", "Open Food Facts"],
  ["https://world.openbeautyfacts.org", "Open Beauty Facts"],
  ["https://world.openproductsfacts.org", "Open Products Facts"],
];
async function consultarProduto(url, env) {
  const ean = (url.searchParams.get("ean") || "").replace(/\D/g, "");
  const json = (obj, status = 200) => new Response(JSON.stringify(obj),
    { status, headers: { "Content-Type": "application/json" } });
  if (!eanValido(ean))
    return json({ encontrado: false, erro: "codigo invalido" }, 400);
  const cache = await env.MERCADO_KV.get("produto:" + ean);
  if (cache) { const c = JSON.parse(cache);
    if (c.nome) c.nome = nomeProdutoLimpo(c.nome, c.marca);
    return json(c); }
  const cab = { "User-Agent": "AnotaAiMuse/1.72 (app pessoal da Su)",
    "Accept": "application/json" };
  const buscar = async (u, ms) => {
    const r = await fetch(u, { headers: cab,
      signal: AbortSignal.timeout(ms) });
    return r.ok ? r.json() : null;
  };
  const campos = "product_name,product_name_pt,brands,quantity";
  // 1a onda: bases abertas + UPCitemdb (nomes mais limpos)
  const onda1 = BASES_PRODUTO.map(async ([base, fonte]) =>
    produtoDaBase(await buscar(base + "/api/v2/product/" + ean
      + ".json?fields=" + campos, 6000), fonte));
  onda1.push((async () => {
    const j = await buscar(
      "https://api.upcitemdb.com/prod/trial/lookup?upc=" + ean, 6000);
    const item = j && j.items && j.items[0];
    if (!item || !item.title) return null;
    return { encontrado: true,
      nome: nomeProdutoLimpo(String(item.title).trim(),
        String(item.brand || "").trim()),
      marca: String(item.brand || "").trim(),
      tamanho: String(item.size || "").trim(), fonte: "UPCitemdb" };
  })());
  // 2a onda: internet de verdade — catalogos publicos de lojas
  // brasileiras (VTEX, busca pelo EAN do SKU) e Mercado Livre.
  const onda2 = LOJAS_PRODUTO.map(async ([dominio, fonte]) =>
    produtoDaLoja(await buscar("https://" + dominio
      + "/api/catalog_system/pub/products/search"
      + "?fq=alternateIds_Ean:" + ean + "&_from=0&_to=4", 8000),
      ean, fonte));
  onda2.push((async () => produtoDoMercadoLivre(await buscar(
    "https://api.mercadolibre.com/products/search"
    + "?status=active&site_id=MLB&product_identifier=" + ean, 8000),
    ean))());
  for (const onda of [onda1, onda2]) {
    const resultados = await Promise.allSettled(onda);
    for (const r of resultados) {
      if (r.status === "fulfilled" && r.value && r.value.nome) {
        const achado = { ...r.value, ean };
        await env.MERCADO_KV.put("produto:" + ean, JSON.stringify(achado));
        return json(achado);
      }
    }
  }
  return json({ encontrado: false, ean });
}

const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "Authorization, Content-Type, X-PC-Updater",
  "Access-Control-Allow-Methods": "GET, PUT, POST, OPTIONS",
};
function comCors(resp) {
  const r = new Response(resp.body, resp);
  for (const [k, v] of Object.entries(CORS)) r.headers.set(k, v);
  return r;
}

export default {
  async fetch(req, env) {
    // versao de PC (arquivo local da Su) sincroniza direto daqui;
    // o acesso continua exigindo o token do app em todas as rotas
    if (req.method === "OPTIONS") return comCors(new Response(null, { status: 204 }));
    return comCors(await tratar(req, env));
  }
};

async function chavePcHospedado(env) {
  const dados = new TextEncoder().encode(env.TOKEN + ":anota-ai-pc");
  const hash = await crypto.subtle.digest("SHA-256", dados);
  return [...new Uint8Array(hash)]
    .map((b) => b.toString(16).padStart(2, "0")).join("").slice(0, 40);
}
async function pcFinal(env, url) {
  const pc = await env.MERCADO_KV.get("pc");
  if (!pc) return null;
  const manifesto = JSON.parse(
    (await env.MERCADO_KV.get("pc-versao")) || "{}");
  return pc
    .replace("__ENDPOINT__", url.origin)
    .replace("__TOKEN__", env.TOKEN)
    .replace("__PC_VERSION_CODE__", String(manifesto.versionCode || 0))
    .replace("__PC_VERSION_NAME__", String(manifesto.versionName || ""));
}

// Trava definitiva (Su 16/12/2026, suco em po colapsou 3x): PUT
// /estado NUNCA sobrescreve cru. Cliente antigo com copia colapsada
// nao apaga variante/sabor que ja esta no servidor: estoque funde
// por nome, variantes em uniao por marca+sabor, a versao mais nova
// de cada variante vence (lapide mais nova tambem vence, exclusao
// legitima continua valendo). Outras listas: uniao por id, mais
// novo vence — nada some porque uma copia velha nao tinha.
export function fundirEstadoServidor(guardado, novo) {
  if (!guardado || typeof guardado !== "object") return novo;
  if (!novo || typeof novo !== "object") return guardado;
  const out = { ...guardado, ...novo };
  for (const chave of ["itens", "faltas", "receitas", "historico"]) {
    const mapa = new Map();
    for (const fonte of [guardado[chave] || [], novo[chave] || []])
      for (const i of fonte) {
        if (!i || !i.id) continue;
        const atual = mapa.get(i.id);
        if (!atual || (i.atualizadoEm || 0) >= (atual.atualizadoEm || 0)) {
          const vencedora = { ...i };
          const canonNome = ({"atum solido":"Atum","tempero sazon":"Tempero","requeijao cremoso":"Requeijão"})[semAcento(vencedora.nome || "")];
          if (canonNome) vencedora.nome = canonNome;
          // EAN/tamanho em uniao: copia nova sem codigo nao apaga
          if (atual) for (const campo of ["codigoBarras",
              "tamanhoEmbalagem", "sabor"])
            if (!vencedora[campo] && atual[campo])
              vencedora[campo] = atual[campo];
          mapa.set(i.id, vencedora);
        } else for (const campo of ["codigoBarras", "tamanhoEmbalagem", "sabor"])
          if (!atual[campo] && i[campo]) atual[campo] = i[campo];
      }
    if (mapa.size) out[chave] = [...mapa.values()];
  }
  const mapaEst = new Map();
  for (const fonte of [guardado.estoque || [], novo.estoque || []])
    for (const i of fonte) {
      if (!i || !i.nome) continue;
      const chave = ({"atum solido":"atum","tempero sazon":"tempero","requeijao cremoso":"requeijao"})[semAcento(i.nome)] || semAcento(i.nome);
      const atual = mapaEst.get(chave);
      if (!atual) { mapaEst.set(chave, JSON.parse(JSON.stringify(i))); continue; }
      const maisNovo = (i.atualizadoEm || 0) >= (atual.atualizadoEm || 0) ? i : atual;
      const maisVelho = maisNovo === i ? atual : i;
      const fundido = JSON.parse(JSON.stringify(maisNovo));
      fundido.nome = ({"atum":"Atum","tempero":"Tempero","requeijao":"Requeijão"})[chave] || fundido.nome;
      if (!maisNovo.excluido && !maisVelho.excluido) {
        const vars = new Map();
        for (const f of [maisVelho, maisNovo])
          for (const v of f.variantes || []) {
            if (!v) continue;
            const cv = semAcento(v.marca || "") + "|" + semAcento(v.sabor || "");
            const av = vars.get(cv);
            if (!av || (v.atualizadoEm || 0) >= (av.atualizadoEm || 0)) {
              const vencedora = JSON.parse(JSON.stringify(v));
              if (av) for (const campo of ["codigoBarras",
                  "tamanhoEmbalagem"])
                if (!vencedora[campo] && av[campo])
                  vencedora[campo] = av[campo];
              vars.set(cv, vencedora);
            } else for (const campo of ["codigoBarras",
                "tamanhoEmbalagem"])
              if (!av[campo] && v[campo]) av[campo] = v[campo];
          }
        for (const campo of ["codigoBarras", "tamanhoEmbalagem",
            "marcaPreferida", "codigoNota"])
          if (!fundido[campo] && maisVelho[campo])
            fundido[campo] = maisVelho[campo];
        fundido.variantes = [...vars.values()];
        fundido.tem = fundido.variantes.filter(v => !v.excluido)
          .reduce((t, v) => t + Math.max(0, v.tem || 0), 0);
      }
      mapaEst.set(chave, fundido);
    }
  if (mapaEst.size) out.estoque = [...mapaEst.values()];
  return out;
}

async function tratar(req, env) {
    const url = new URL(req.url);
    // PC hospedado: o link secreto e a chave dela (derivado do TOKEN,
    // nunca o TOKEN cru na URL). Pagina sempre nova: no-store.
    if (req.method === "GET" && url.pathname.startsWith("/pc/")
        && env.TOKEN) {
      const chave = url.pathname.slice(4);
      if (chave && chave === await chavePcHospedado(env)) {
        const final = await pcFinal(env, url);
        if (!final) return new Response("sem pc publicado", { status: 404 });
        return new Response(final, { headers: {
          "Content-Type": "text/html; charset=utf-8",
          "Cache-Control": "no-store",
          "X-Robots-Tag": "noindex, nofollow" } });
      }
      return new Response("nao encontrado", { status: 404 });
    }
    const auth = req.headers.get("Authorization") || "";
    if (!env.TOKEN || auth !== "Bearer " + env.TOKEN)
      return new Response("nao autorizado", { status: 401 });
    if (url.pathname === "/produto" && req.method === "GET")
      return consultarProduto(url, env);
    if (url.pathname === "/qr" && (req.method === "POST" || req.method === "GET"))
      return consultarQr(req);
    if (url.pathname === "/estado" || url.pathname === "/versao"
        || url.pathname === "/pc-versao") {
      const chave = url.pathname.slice(1);
      if (req.method === "GET") {
        const dados = await env.MERCADO_KV.get(chave);
        return new Response(dados || "{}", { headers: { "Content-Type": "application/json" } });
      }
      if (req.method === "PUT") {
        let corpo = await req.text();
        const parsed = JSON.parse(corpo);
        if (chave === "estado") {
          const guardado = await env.MERCADO_KV.get(chave);
          if (guardado) corpo = JSON.stringify(
            fundirEstadoServidor(JSON.parse(guardado), parsed));
        }
        await env.MERCADO_KV.put(chave, corpo);
        return new Response('{"ok":true}', { headers: { "Content-Type": "application/json" } });
      }
    }
    if (url.pathname === "/apk") {
      if (req.method === "GET") {
        const apk = await env.MERCADO_KV.get("apk", "arrayBuffer");
        if (!apk) return new Response("sem apk publicado", { status: 404 });
        return new Response(apk, { headers: {
          "Content-Type": "application/vnd.android.package-archive",
          "Content-Disposition": "attachment; filename=anota-ai-claude.apk" } });
      }
      if (req.method === "PUT") {
        const corpo = await req.arrayBuffer();
        if (corpo.byteLength < 10000) return new Response("apk pequeno demais", { status: 400 });
        await env.MERCADO_KV.put("apk", corpo);
        return new Response('{"ok":true,"bytes":' + corpo.byteLength + "}",
          { headers: { "Content-Type": "application/json" } });
      }
    }
    if (url.pathname === "/pc") {
      if (req.method === "GET") {
        const pc = await env.MERCADO_KV.get("pc");
        if (!pc) return new Response("sem pc publicado", { status: 404 });
        // Atualizador novo pede o modelo cru e injeta o acesso.
        if (req.headers.get("X-PC-Updater") === "novo")
          return new Response(pc, { headers: {
            "Content-Type": "text/html; charset=utf-8" } });
        // Resgate do arquivo v1.1 da Su: na geracao dele, os textos
        // dos placeholders dentro do atualizador foram trocados pelos
        // valores, entao ele procura o acesso no modelo e quebra.
        // Sem o cabecalho novo, devolvemos um arquivo de transicao
        // (dados so em letras, sem digito que a troca dele corrompa)
        // que abre a versao nova ja com acesso; o proximo Atualizar
        // ja usa o caminho novo. KV continua so com o modelo.
        const manifesto = JSON.parse(
          (await env.MERCADO_KV.get("pc-versao")) || "{}");
        if (!manifesto.versionCode) return new Response(pc, { headers: {
          "Content-Type": "text/html; charset=utf-8" } });
        const final = pc
          .replace("__ENDPOINT__", url.origin)
          .replace("__TOKEN__", env.TOKEN)
          .replace("__PC_VERSION_CODE__", String(manifesto.versionCode))
          .replace("__PC_VERSION_NAME__", String(manifesto.versionName));
        const alfabeto = "abcdefghijklmnop";
        let dados = "";
        for (const b of new TextEncoder().encode(final))
          dados += alfabeto[b >> 4] + alfabeto[b & 15];
        const transicao = "<!doctype html><html><head>"
          + "<title>Anota Aí, Muse — PC</title></head><body><script>"
          + "var acesso=" + JSON.stringify(env.TOKEN) + ";"
          + "var endereco=" + JSON.stringify(url.origin) + ";"
          + "var dados=" + JSON.stringify(dados) + ";"
          + "var alfabeto=\"abcdefghijklmnop\";var bytes=[];"
          + "for(var i=0;i<dados.length;i++){"
          + "var alto=alfabeto.indexOf(dados[i]);i++;"
          + "var baixo=alfabeto.indexOf(dados[i]);"
          + "bytes.push(alto*alfabeto.length+baixo);}"
          + "var texto=new TextDecoder().decode(new Uint8Array(bytes));"
          + "document.open();document.write(texto);document.close();"
          + "<\/script></body></html>";
        return new Response(transicao, { headers: {
          "Content-Type": "text/html; charset=utf-8" } });
      }
      if (req.method === "PUT") {
        const corpo = await req.text();
        // so o MODELO sobe: arquivo com acesso embutido nunca vai pro KV
        if (corpo.length < 1000 || !corpo.includes("__ENDPOINT__")
            || !corpo.includes("__TOKEN__"))
          return new Response("modelo do pc invalido", { status: 400 });
        await env.MERCADO_KV.put("pc", corpo);
        return new Response('{"ok":true,"bytes":' + corpo.length + "}",
          { headers: { "Content-Type": "application/json" } });
      }
    }
    return new Response("nao encontrado", { status: 404 });
  }

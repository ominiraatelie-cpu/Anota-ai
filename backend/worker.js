// Worker ISOLADO do Anota Aí (Cloudflare). Nao compartilha nada com
// outros sistemas da Su.
// Rotas (Authorization: Bearer <TOKEN do app>):
//   GET/PUT /estado  -> estado JSON (lista, falta em casa, historico, limite)
//   GET/PUT /versao  -> manifesto {versionCode, versionName} da release atual
//   GET/PUT /apk     -> APK da release atual (atualizacao direta pelo app)
//   GET /produto?ean= -> nome/marca/tamanho por codigo de barras
//   GET /receita?q=   -> receita online (schema.org) c/ fonte do site
//                       (Open Food/Beauty/Products Facts, cache KV)
//   POST    /qr      -> {chave} consulta NFC-e na SEFAZ-SP e devolve JSON
//                       limpo (emitente, data, itens agrupados, totais).
//                       NAO guarda chave nem CPF: devolve so o hash da chave
//                       (para o app nao arquivar o mesmo cupom duas vezes).
// (O PC hospedado foi removido em 18/12/2026: so o app Android grava.)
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
const cacheSemAcento = new Map();
function semAcento(s) {
  const chave = String(s || "");
  let v = cacheSemAcento.get(chave);
  if (v === undefined) {
    v = chave.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "");
    if (cacheSemAcento.size > 4000) cacheSemAcento.clear();
    cacheSemAcento.set(chave, v);
  }
  return v;
}
const MARCAS = {
  "assai chef": "Assaí Chef",
  "dom pedro": "Dom Pedro",
  "d pedro": "Dom Pedro",
  "oral b": "Oral-B",
  "3 coracoes": "3 Corações",
  "tres coracoes": "3 Corações",
  "hellmanns": "Hellmann's",
  "gomes da costa": "Gomes da Costa",
  "robinson crusoe": "Robinson Crusoe",
  "tio joao": "Tio João",
  "prato fino": "Prato Fino",
  "broto legal": "Broto Legal",
  "dona benta": "Dona Benta",
  "close up": "Close-Up",
  "caboclo": "Caboclo",
  "caboc": "Caboclo",
  "pilao": "Pilão",
  "melitta": "Melitta",
  "camil": "Camil",
  "predilecta": "Predilecta",
  "predilect": "Predilecta",
  "predileta": "Predilecta",
  "heinz": "Heinz",
  "downy": "Downy",
  "vigor": "Vigor",
  "yoki": "Yoki",
  "panco": "Panco",
  "albany": "Albany",
  "limpol": "Limpol",
  "vitaliv": "Vitaliv",
  "ipanema": "Ipanema",
  "saboroso": "Saboroso",
  "hyris": "Hyris",
  "lipex": "Lipex",
  "mid": "Mid",
  "tang": "Tang",
  "sazon": "Sazón",
  "qualy": "Qualy",
  "supreme": "Supreme",
  "nestle": "Nestlé",
  "italac": "Italac",
  "piracanjuba": "Piracanjuba",
  "elege": "Elegê",
  "sadia": "Sadia",
  "perdigao": "Perdigão",
  "seara": "Seara",
  "aurora": "Aurora",
  "friboi": "Friboi",
  "swift": "Swift",
  "knorr": "Knorr",
  "maggi": "Maggi",
  "ajinomoto": "Ajinomoto",
  "renata": "Renata",
  "adria": "Adria",
  "urbano": "Urbano",
  "kicaldo": "Kicaldo",
  "ype": "Ypê",
  "omo": "Omo",
  "ariel": "Ariel",
  "brilhante": "Brilhante",
  "tixan": "Tixan",
  "comfort": "Comfort",
  "fofo": "Fofo",
  "neve": "Neve",
  "personal": "Personal",
  "palmolive": "Palmolive",
  "dove": "Dove",
  "nivea": "Nivea",
  "colgate": "Colgate",
  "sorriso": "Sorriso",
  "liza": "Liza",
  "soya": "Soya",
  "concordia": "Concórdia",
  "coqueiro": "Coqueiro",
  "fugini": "Fugini",
  "elefante": "Elefante",
  "hemmer": "Hemmer",
  "oderich": "Oderich",
  "assai": "Assaí",
  "atacadao": "Atacadão",
  "carrefour": "Carrefour",
  "familiar": "Familiar",
  "assim": "Assim",
  "suprema": "Suprema",
  "alvejapro": "AlvejaPro",
  "itam": "Itambé",
  "aur": "Aurora",
  "stella doro": "Stella Doro",
  "sol": "Sol",
  "galo": "Galo",
  "quero": "Quero",
  "scott": "Scott",
  "itambe": "Itambé",
  "batavo": "Batavo",
  "frimesa": "Frimesa",
  "marilan": "Marilan",
  "lider": "Líder",
  "caravelas": "Caravelas",
  "delicia": "Delícia",
  "seda": "Seda",
  "johnson": "Johnson",
  "parmalat": "Parmalat",
  "danone": "Danone",
  "tirol": "Tirol",
  "kitchen": "Kitchen",
  "vitale": "Vitale",
  "hidramais": "Hidramais"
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
// ---------- REGRA UNICA DO PRODUTO (Su, 17/12/2026) ----------
// Mesmo produto = mesmo EAN valido OU mesmo tipo+tamanho (os dois
// sem tamanho = mesmo; um com e outro sem = nao, salvo EAN/codigo
// da nota ja existente no comparativo). Marca nao separa: e variante
// dentro do tipo (estoque agrupa pelo tipo, meta/minimo do tipo;
// sabor e tamanho ficam na variante). Comparativo e tipo x tipo no
// mesmo tamanho, qualquer marca, sem preco por litro/kg.
// Fonte unica inviavel: CLI (Python), Worker (JS), PC (HTML/JS) e
// Java sao runtimes distintos; a regra e ESPELHADA exata nos tres
// arquivos daqui (tipo_produto/mesmo_produto, tipoProduto/
// mesmoProduto) com os mesmos casos nos testes CLI/Worker.
const ACENTOS = {cafe:"café",feijao:"feijão",sabao:"sabão",acucar:"açúcar",
  oleo:"óleo",pao:"pão",limao:"limão",mamao:"mamão",maca:"maçã",po:"pó",
  maracuja:"maracujá",guarana:"guaraná",assai:"Assaí",atacadao:"Atacadão",
  macarrao:"macarrão",sazon:"sazón",fuba:"fubá",solido:"sólido",
  requeijao:"requeijão",higienico:"higiênico",sanitario:"sanitário",
  algodao:"algodão",pes:"pés",agua:"água",linguica:"linguiça"};
function nomePadrao(n) {
  n = String(n || "").replace(/\s+/g, " ").trim();
  if (!n) return n;
  const toks = n.split(" ").map((t) => {
    const chave = semAcento(t);
    return ACENTOS[chave] && (t === t.toLowerCase() || t === t.toUpperCase())
      ? ACENTOS[chave] : t;
  });
  n = toks.join(" ");
  return n[0].toUpperCase() + n.slice(1);
}
function marcaPadrao(m) {
  m = String(m || "").replace(/\s+/g, " ").trim();
  if (!m) return "";
  return MARCAS[semAcento(m)] || nomePadrao(m);
}
function fmtQtdTam(v) {
  return Number.isInteger(v) ? String(v)
    : v.toFixed(1).replace(".", ",").replace(/0$/, "").replace(/,$/, "");
}
// {dim, base, rotulo, chave}: volume base ml, massa base g,
// un/rolo/folha/m contagem, emb numero solto. Espelho do CLI.
function tamanhoEmbalagem(texto) {
  const vazio = {dim:"", base:0, rotulo:"", chave:""};
  if (!texto) return vazio;
  const d = " " + semAcento(texto).replace(/[^a-z0-9/., ]/g, " ")
    .replace(/\s+/g, " ").trim() + " ";
  let m = d.match(/(\d+(?:[.,]\d+)?)\s*(kg|ml|litros?|lt|l|gr|g)\b/);
  if (m) {
    const valor = parseFloat(m[1].replace(",", ".")), un = m[2];
    if (["kg","g","gr"].includes(un)) {
      const g = un === "kg" ? Math.round(valor * 1000) : Math.round(valor);
      return {dim:"massa", base:g,
        rotulo: g >= 1000 ? fmtQtdTam(g/1000) + " kg" : g + " g",
        chave:"massa:" + g};
    }
    const ml = un === "ml" ? Math.round(valor) : Math.round(valor * 1000);
    return {dim:"volume", base:ml,
      rotulo: ml >= 1000 ? fmtQtdTam(ml/1000) + " L" : ml + " ml",
      chave:"volume:" + ml};
  }
  const contagem = (dim, qtd, un) => ({dim, base:qtd,
    rotulo: qtd + " " + (qtd === 1 && un === "rolos" ? "rolo" : un),
    chave: dim + ":" + qtd});
  if ((m = d.match(/\bc\/(\d+)\b/))) return contagem("un", +m[1], "un");
  if ((m = d.match(/\blv(\d+)pg\d+\b/))) return contagem("un", +m[1], "un");
  if ((m = d.match(/\b(\d+)\s*(?:rolos?|r)\b/)))
    return contagem("rolo", +m[1], "rolos");
  if ((m = d.match(/\b(\d+)\s*folhas?\b/)))
    return contagem("folha", +m[1], "folhas");
  if ((m = d.match(/\b(\d+(?:[.,]\d+)?)\s*m\b/))) {
    const valor = parseFloat(m[1].replace(",", "."));
    return {dim:"m", base:Math.round(valor * 100),
      rotulo: fmtQtdTam(valor) + " m", chave:"m:" + Math.round(valor * 100)};
  }
  if ((m = d.match(/\b(\d+)\s*(?:un|unidades?)\b/)))
    return contagem("un", +m[1], "un");
  if ((m = d.match(/\bc(\d{2,})\b/))) return contagem("un", +m[1], "un");
  for (const tok of d.trim().split(" "))
    if (/^\d{2,4}$/.test(tok) && +tok >= 50 && +tok <= 5000)
      return {dim:"emb", base:+tok, rotulo:tok, chave:"emb:" + tok};
  return vazio;
}
function tamanhosCompativeis(a, b) {
  return !!(a.dim && b.dim && (a.dim === b.dim
    || [a.dim, b.dim].sort().join("|") === "rolo|un"
    || (a.dim === "emb" && ["massa","volume"].includes(b.dim))
    || (b.dim === "emb" && ["massa","volume"].includes(a.dim))));
}
function mesmoTamanho(a, b) {
  return tamanhosCompativeis(a, b) && a.base === b.base;
}
const DESCRITORES_GENERICOS = new Set(["solido","solida","cremoso","cremosa",
  "tradicional","sache","pacote","pct","embalagem","ultra","folha","folhas",
  "dupla","duplo","simples","pouch","refil","lata","garrafa","caixa","vidro",
  "pote","granel"]);
// Subtipo padrao dela: sai da chave do tipo (Oleo = Oleo de soja,
// Macarrao = parafuso, Acucar = refinado, Fuba = mimoso, Leite =
// integral, Feijao = carioca, Tempero Sazon = nordeste), mas fica
// no nome de exibicao. "composto" NAO entra: Oleo composto e outro.
const SUBTIPOS_PADRAO = new Set(["refinado","refinada","mimoso","mimosa",
  "parafuso","integral","int","carioca","nordeste","argentino","argentina",
  "multiuso"]);
const UNIDADES_TAMANHO = new Set(["kg","g","gr","ml","l","lt","litro",
  "litros","un","unidade","unidades","rolo","rolos","folha","folhas","m","r"]);
const RESIDUO_VOZ = new Set(["a","o","as","os","um","uma","de","da","do","das","dos","e","r"]);
function saborValido(sabor) {
  const x = semAcento(sabor || "").trim();
  if (!x) return "";
  return x.split(/\s+/).some((t) => !RESIDUO_VOZ.has(t) && t.length > 1)
    ? String(sabor).trim() : "";
}
function saborExibicao(sabor) {
  let s = semAcento(saborValido(sabor)).trim();
  s = ({guanana:"guarana", baun:"baunilha e limao",
        baunilha:"baunilha e limao",
        "baunilha limao":"baunilha e limao"})[s] || s;
  return s ? s.split(" ").map((t) => ACENTOS[t] || t).join(" ") : "";
}

const FRAGRANCIAS_CONHECIDAS = [
  ["rosas brancas e avela","Rosas Brancas e Avelã"],
  ["fresia e pessego","Frésia e Pêssego"],
  ["gardenia e argan","Gardênia e Argan"],
  ["brisa de verao","Brisa de Verão"],
  ["flores do campo","Flores do Campo"],
  ["lavanda","Lavanda"],["baunilha","Baunilha"],
  ["morango","Morango"],["limao","Limão"],["uva","Uva"]];
const CABECAS_PERFUMADAS = ["sabonete","shampoo","condicionador",
  "amaciante","desinfetante","perfume","colonia","hidratante","detergente"];
function ehPerfumado(nome, marca) {
  const toks = semAcento(nome || "").match(/[a-z]+/g) || [];
  const junto = " " + toks.join(" ") + " ";
  return CABECAS_PERFUMADAS.concat(["sabonetes"]).some((t) => toks.includes(t))
    || junto.includes(" flor de ype ") || junto.includes(" bloco sanitario ");
}
function fragranciaExibicao(frag) {
  const f = semAcento(frag || "").trim();
  const par = FRAGRANCIAS_CONHECIDAS.find((p) => p[0] === f);
  return par ? par[1] : nomePadrao(frag || "");
}
function fragranciaProduto(nome, marca) {
  if (!nome || !ehPerfumado(nome, marca)) return "";
  const n = " " + semAcento(nome).replace(/[^a-z0-9 ]/g, " ")
    .replace(/\s+/g, " ").trim() + " ";
  const mf = n.trim().match(/\bfragrancia\s+(.+?)\s*$/);
  if (mf) {
    const f = mf[1].replace(/\b\d+(?:[.,]\d+)?\s*(g|gr|ml|l|kg)\b/g, "").trim();
    if (saborValido(f)) return fragranciaExibicao(f);
  }
  for (const [chave, rotulo] of FRAGRANCIAS_CONHECIDAS)
    if (n.includes(" " + chave + " ")) return rotulo;
  const toks = semAcento(nome).replace(/'/g, "")
    .match(/[a-z]+|[0-9]+(?:[.,][0-9]+)?[a-z]*/g) || [];
  const fora = new Set(["flor","de","barra","perfume","perfumado",
    "perfumada","glicerina","oleos","essenciais","com","bloco","sanitario"]);
  const marcaNorm = semAcento(marcaPadrao(marca || ""));
  const resto = []; let cabeca = false;
  for (const t of toks) {
    if (CABECAS_PERFUMADAS.includes(t) || t === "sabonetes") { cabeca = true; continue; }
    if (!cabeca && !n.includes(" flor de ype ")) continue;
    if (/^[0-9]+(?:[.,][0-9]+)?(kg|g|gr|ml|l|lt|un|rolos?|folhas?|m|r)?$/.test(t)) continue;
    if (DESCRITORES_GENERICOS.has(t) || MARCAS[t] || t === marcaNorm) continue;
    if (fora.has(t) && !resto.length) continue;
    resto.push(t);
  }
  while (resto.length && ["e","de"].includes(resto[0])) resto.shift();
  while (resto.length && ["e","de"].includes(resto[resto.length-1])) resto.pop();
  return resto.length && saborValido(resto.join(" "))
    ? fragranciaExibicao(resto.join(" ")) : "";
}
const cacheTipoProduto = new Map();
export function tipoProduto(nome, marca, sabor, tamanho) {
  const chaveCache = [nome || "", marca || "", sabor || "",
    tamanho || ""].join("\u0001");
  let achado = cacheTipoProduto.get(chaveCache);
  if (!achado) {
    achado = tipoProdutoSemCache(nome, marca, sabor, tamanho);
    if (cacheTipoProduto.size > 2000) cacheTipoProduto.clear();
    cacheTipoProduto.set(chaveCache, achado);
  }
  return achado;
}
function tipoProdutoSemCache(nome, marca, sabor, tamanho) {
  marca = marca || ""; sabor = saborValido(sabor); tamanho = tamanho || "";
  const bruto = String(nome || "").replace(/\s+/g, " ").trim();
  const display = bruto ? bruto.split(" ") : [];
  const fluxo = []; // [token normalizado, indice no display]
  display.forEach((tok, idx) => {
    const limpo = semAcento(tok).replace(/'/g, "");
    for (const parte of limpo.match(/[a-z]+|[0-9]+(?:[.,][0-9]+)?[a-z]*/g) || [])
      fluxo.push([parte, idx]);
  });
  const norms = fluxo.map((f) => f[0]);
  const fora = new Set(), foraTipo = new Set();
  let i = 0;
  while (i < norms.length) {
    const tok = norms[i];
    if (tok === "lv" && i + 2 < norms.length
        && /^[0-9]+pg$/.test(norms[i+1]) && /^\d+$/.test(norms[i+2])) {
      fora.add(i); fora.add(i+1); fora.add(i+2); i += 3; continue;
    }
    if (tok === "c" && i + 1 < norms.length && /^\d+$/.test(norms[i+1])) {
      fora.add(i); fora.add(i+1); i += 2; continue;
    }
    if (/^[0-9]+(?:[.,][0-9]+)?(kg|g|gr|ml|l|lt|un|rolos?|folhas?|m|r)$/.test(tok)) {
      fora.add(i); i += 1; continue;
    }
    if (/^[0-9]+(?:[.,][0-9]+)?$/.test(tok)) {
      fora.add(i);
      if (i + 1 < norms.length && UNIDADES_TAMANHO.has(norms[i+1])) {
        fora.add(i+1); i += 1;
      }
      i += 1; continue;
    }
    if (UNIDADES_TAMANHO.has(tok) && tok !== "folha" && tok !== "folhas")
      fora.add(i);
    i += 1;
  }
  // marca conhecida ou a do parametro, em qualquer posicao
  const marcas = Object.keys(MARCAS).map((k) => k.split(" "))
    .sort((a, b) => b.length - a.length);
  const marcaParam = semAcento(marcaPadrao(marca)).trim();
  if (marcaParam) marcas.unshift(marcaParam.split(" "));
  let marcaDetectada = "";
  // fonetica contextual: maionese + heineken/raiz = Heinz
  // (Su 18/12/2026); fora de maionese nao mexe
  if (norms.includes("maionese") || norms.includes("maione"))
    norms.forEach((tok, j) => {
      if (tok === "heineken" || tok === "raiz") {
        fora.add(j); marcaDetectada = "Heinz"; } });
  i = 0;
  while (i < norms.length) {
    const achou = marcas.find((seq) => seq.length
      && seq.every((t, j) => norms[i+j] === t));
    if (achou) {
      if (!marcaDetectada)
        marcaDetectada = MARCAS[achou.join(" ")] || marcaPadrao(marca);
      for (let j = i; j < i + achou.length; j++) fora.add(j);
      i += achou.length;
    } else i += 1;
  }
  norms.forEach((tok, j) => {
    if (DESCRITORES_GENERICOS.has(tok)) fora.add(j);
    if (SUBTIPOS_PADRAO.has(tok)) foraTipo.add(j);
    if (tok === "a" && norms[j+1] === "granel") fora.add(j);
  });
  for (let j = 0; j + 2 < norms.length; j++)
    if (norms[j] === "oleo" && norms[j+1] === "de" && norms[j+2] === "soja") {
      foraTipo.add(j+1); foraTipo.add(j+2);
    }
  // suco/refresco em po + sabor (sabor separado, variante)
  const junto = norms.join(" ");
  let emPo = junto.includes("suco em po") || junto.includes("refresco em po")
    || junto.includes("ref em po");
  const legado = norms.length && !norms.includes("integral") && (
    ["refresco","ref"].includes(norms[0]) ||
    (["suco","tang","mid"].includes(norms[0]) &&
     (norms.includes("tang") || norms.includes("mid")
      || ["tang","mid"].includes(marcaParam))));
  emPo = emPo || legado;
  let saborFinal = saborExibicao(sabor);
  if (emPo) {
    const resto = [];
    norms.forEach((tok, j) => {
      if (fora.has(j) || ["suco","refresco","ref","em","po","de","tang","mid"]
          .includes(tok)) {
        if (!["suco","em","po"].includes(tok)) fora.add(j);
        return;
      }
      resto.push(tok); fora.add(j);
    });
    if (!saborFinal && resto.length) saborFinal = saborExibicao(resto.join(" "));
  }
  let fragranciaFinal = "", cabecaPerfumada = "";
  if (!emPo && ehPerfumado(bruto, marca)) {
    fragranciaFinal = sabor ? fragranciaExibicao(sabor)
      : fragranciaProduto(bruto, marca);
    saborFinal = fragranciaFinal;
    let cabeca = CABECAS_PERFUMADAS.find((c) => norms.includes(c)) || "";
    if (norms.includes("sabonetes")) cabeca = "sabonete";
    if (norms.includes("bloco") && norms.includes("sanitario"))
      cabeca = "bloco sanitario";
    if (!cabeca && norms.includes("flor")) cabeca = "sabonete";
    cabecaPerfumada = cabeca;
    const manter = new Set(cabeca.split(" "));
    norms.forEach((tok, j) => { if (!manter.has(tok)) fora.add(j); });
  }
  let tipoToks = norms.filter((tok, j) => !fora.has(j) && !foraTipo.has(j));
  while (tipoToks.length && ["de","da","do","a","com","e"].includes(tipoToks[0]))
    tipoToks.shift();
  while (tipoToks.length > 1
      && (["de","da","do","a","com","e"].includes(tipoToks[tipoToks.length-1])
        || RESIDUO_VOZ.has(tipoToks[tipoToks.length-1])))
    tipoToks.pop();
  if (emPo) tipoToks = ["suco","em","po"];
  else if (tipoToks.join(" ") === "molho") tipoToks = ["molho","de","tomate"];
  else if (tipoToks.join(" ") === "pasta") tipoToks = ["pasta","de","dente"];
  else if (tipoToks.join(" ") === "papel") tipoToks = ["papel","higienico"];
  if (!tipoToks.length)
    tipoToks = norms.filter((t) => !UNIDADES_TAMANHO.has(t));
  if (!tipoToks.length) tipoToks = norms;
  const tipo = tipoToks.join(" ");
  const idxFora = new Set([...fora].map((j) => fluxo[j][1]));
  let nomeToks = [];
  display.forEach((tok, idx) => {
    if (idxFora.has(idx)) return;
    let limpo = tok.replace(/^[,.;:()[\]]+|[,.;:()[\]]+$/g, "");
    if (!limpo) return;
    if (limpo === limpo.toUpperCase() && /[A-Za-zÀ-ÿ]/.test(limpo))
      limpo = limpo.toLowerCase();
    const chave = semAcento(limpo);
    if (ACENTOS[chave] && limpo.toLowerCase() === chave) {
      limpo = ACENTOS[chave];
      if (tok[0] === tok[0].toUpperCase())
        limpo = limpo[0].toUpperCase() + limpo.slice(1);
    }
    nomeToks.push(limpo);
  });
  while (nomeToks.length && ["de","da","do","a"].includes(semAcento(nomeToks[0])))
    nomeToks.shift();
  while (nomeToks.length > 1
      && (["de","da","do","a","e"].includes(semAcento(nomeToks[nomeToks.length-1]))
        || RESIDUO_VOZ.has(semAcento(nomeToks[nomeToks.length-1]))))
    nomeToks.pop();
  let nomeLimpo;
  if (emPo) nomeLimpo = "Suco em pó";
  else if (["molho","molho de tomate"]
      .includes(nomeToks.map(semAcento).join(" ")))
    nomeLimpo = "Molho de tomate";
  else if (["pasta","pasta de dente"]
      .includes(nomeToks.map(semAcento).join(" ")))
    nomeLimpo = "Pasta de dente";
  else if (["papel","papel higienico"]
      .includes(nomeToks.map(semAcento).join(" ")))
    nomeLimpo = "Papel higiênico";
  else if (nomeToks.length) {
    nomeLimpo = nomeToks.join(" ");
    nomeLimpo = nomeLimpo[0].toUpperCase() + nomeLimpo.slice(1);
  } else nomeLimpo = nomePadrao(tipo);
  if (cabecaPerfumada) nomeLimpo = nomePadrao(cabecaPerfumada);
  let tam = tamanho ? tamanhoEmbalagem(tamanho)
    : {dim:"", base:0, rotulo:"", chave:""};
  if (!tam.dim) tam = tamanhoEmbalagem(bruto);
  return {tipo, sabor:saborFinal, fragrancia:fragranciaFinal, nome:nomeLimpo, marca:marcaDetectada,
    tamanho:tam, tamanhoChave:tam.chave, tamanhoRotulo:tam.rotulo};
}
function registroProduto(x) {
  let nome = "", marca = "", sabor = "", tamanho = "", codigo = "";
  let eans = [], porPeso = false;
  if (x && typeof x === "object") {
    nome = x.nome || x.item || "";
    marca = x.marca || x.marcaPreferida || "";
    sabor = x.sabor || x.fragrancia || "";
    tamanho = x.tamanhoEmbalagem || x.tamanho || "";
    if (x.descricaoNota && typeof itemMarcaDaNota === "function") {
      const daNota = itemMarcaDaNota(x.descricaoNota);
      if (daNota.item) nome = daNota.item;
      marca = marca || daNota.marca;
      tamanho = tamanho || x.descricaoNota;
    }
    codigo = String(x.codigoNota || x.codigo || "");
    eans = [x.codigoBarras];
    for (const v of x.variantes || [])
      if (v && !v.excluido) eans.push(v.codigoBarras);
    porPeso = !!(x.porPeso || x.pesoGramas);
  } else if (x != null) nome = String(x);
  let tam = null, tamanhoTxt = "";
  if (tamanho && typeof tamanho === "object" && tamanho.dim) tam = tamanho;
  else tamanhoTxt = String(tamanho || "");
  const t = tipoProduto(nome, marca, sabor, tamanhoTxt);
  if (!tam) {
    tam = tamanhoTxt ? tamanhoEmbalagem(tamanhoTxt) : t.tamanho;
    if (!tam.dim) tam = t.tamanho;
  }
  return {tipo:t.tipo, sabor:t.sabor, fragrancia:t.fragrancia || "", nome:t.nome, marca:marcaPadrao(marca),
    tamanho:tam,
    eans:new Set(eans.filter((e) => e && eanValido(e))
      .map((e) => String(e).replace(/\D/g, ""))),
    codigo:codigo.trim(), porPeso};
}
export function mesmoProduto(a, b, opcoes) {
  const comparativo = !!(opcoes && opcoes.comparativo);
  const estoque = !!(opcoes && opcoes.estoque);
  const ra = registroProduto(a), rb = registroProduto(b);
  if (comparativo && ra.porPeso !== rb.porPeso) return false;
  // sabor diferente separa a variante mesmo se um EAN errado
  // estiver repetido nos dois (suco limao x guarana, 17/12/2026)
  if (!estoque && ra.sabor && rb.sabor
      && semAcento(ra.sabor) !== semAcento(rb.sabor)) return false;
  if (comparativo && ra.marca && rb.marca
      && semAcento(ra.marca) !== semAcento(rb.marca)) return false;
  if ([...ra.eans].some((e) => rb.eans.has(e)) && ra.tipo === rb.tipo)
    return true;
  if (comparativo && ra.codigo && ra.codigo === rb.codigo) return true;
  if (!ra.tipo || ra.tipo !== rb.tipo) return false;
  if (estoque) return true;
  if (semAcento(ra.sabor) !== semAcento(rb.sabor)
      && !(comparativo && ehPerfumado(ra.nome) && (!ra.sabor || !rb.sabor)))
    return false;
  const ta = ra.tamanho, tb = rb.tamanho;
  if (!ta.dim && !tb.dim) return true;
  if (ta.dim && tb.dim) return mesmoTamanho(ta, tb);
  return false;
}
function mesmoTipoSabor(a, b) {
  const ra = registroProduto(a), rb = registroProduto(b);
  return !!ra.tipo && ra.tipo === rb.tipo
    && semAcento(ra.sabor) === semAcento(rb.sabor);
}
export function nomeProdutoLimpo(nome, marca) {
  return tipoProduto(nome, marca).nome;
}

export function produtoDaBase(json, fonte) {
  if (!json || json.status !== 1 || !json.product) return null;
  const pr = json.product;
  const nome = String(pr.product_name_pt || pr.product_name || "").trim();
  if (!nome) return null;
  const marca = marcaPadrao(String(pr.brands || "").split(",")[0].trim());
  const tamanho = String(pr.quantity || "").trim() || tamanhoDoNome(nome);
  return { encontrado: true, nome: nomeProdutoLimpo(nome, marca),
    marca, tamanho, fragrancia: fragranciaProduto(nome, marca), fonte };
}
export function tamanhoDoNome(nome) {
  return tamanhoEmbalagem(nome).rotulo;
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
    const marca = marcaPadrao(String(p.brand || "").trim());
    return { encontrado: true, nome: nomeProdutoLimpo(nomeBruto, marca),
      marca, tamanho: tamanhoDoNome(nomeBruto),
      fragrancia: fragranciaProduto(nomeBruto, marca), fonte };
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
  const marca = marcaPadrao(String(attrs.BRAND || "").trim());
  const tamanho = String(attrs.NET_WEIGHT || attrs.WEIGHT || "").trim()
    || tamanhoDoNome(r.name);
  return { encontrado: true, nome: nomeProdutoLimpo(r.name, marca),
    marca, tamanho, fragrancia: fragranciaProduto(r.name, marca),
    fonte: "Mercado Livre" };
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
    if (c.nome) { if (!c.fragrancia)
        c.fragrancia = fragranciaProduto(c.nome, c.marca);
      c.nome = nomeProdutoLimpo(c.nome, c.marca); }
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
    const marcaUpc = marcaPadrao(String(item.brand || "").trim());
    return { encontrado: true,
      nome: nomeProdutoLimpo(String(item.title).trim(), marcaUpc),
      fragrancia: fragranciaProduto(String(item.title).trim(), marcaUpc),
      marca: marcaUpc,
      tamanho: String(item.size || "").trim()
        || tamanhoDoNome(String(item.title).trim()), fonte: "UPCitemdb" };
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
  "Access-Control-Allow-Headers": "Authorization, Content-Type",
  "Access-Control-Allow-Methods": "GET, PUT, POST, OPTIONS",
};
function comCors(resp) {
  const r = new Response(resp.body, resp);
  for (const [k, v] of Object.entries(CORS)) r.headers.set(k, v);
  return r;
}


// ---------- receita online (Su 17/12/2026) ----------
// Busca o prato, le o schema.org/Recipe (JSON-LD) da pagina da fonte
// e devolve ingredientes + preparo COM o site de origem. Nada e
// inventado: sem JSON-LD de receita, responde nao achei. Sem cache
// no KV (economia de escrita); so memoria do isolate.
const cacheReceita = new Map();
function textoLimpoReceita(s) {
  return decodificarEntidades(String(s || "")
    .replace(/<[^>]+>/g, " ")).replace(/\s+/g, " ").trim();
}
export function receitaDoJsonLd(html, urlFonte) {
  const blocos = [...String(html || "").matchAll(
    /<script[^>]+type=["']application\/ld\+json["'][^>]*>([\s\S]*?)<\/script>/gi)];
  for (const b of blocos) {
    let dados; try { dados = JSON.parse(b[1].trim()); } catch (e) { continue; }
    const fila = Array.isArray(dados) ? [...dados] : [dados];
    while (fila.length) {
      const d = fila.shift();
      if (!d || typeof d !== "object") continue;
      if (Array.isArray(d["@graph"])) fila.push(...d["@graph"]);
      const tipos = [].concat(d["@type"] || []);
      if (!tipos.some((t) => /recipe/i.test(String(t)))) continue;
      const ings = [].concat(d.recipeIngredient || d.ingredients || [])
        .map(textoLimpoReceita).filter(Boolean);
      if (!ings.length) continue;
      const passos = [];
      const andar = (x) => {
        if (!x) return;
        if (typeof x === "string") { const t = textoLimpoReceita(x); if (t) passos.push(t); }
        else if (Array.isArray(x)) x.forEach(andar);
        else if (typeof x === "object") {
          if (x.text) andar(x.text);
          if (x.itemListElement) andar(x.itemListElement);
        }
      };
      andar(d.recipeInstructions);
      let fonte = "";
      try { fonte = new URL(urlFonte).hostname.replace(/^www\./, ""); } catch (e) {}
      return { nome: textoLimpoReceita(d.name), ingredientes: ings,
        preparo: passos.join("\n"), fonte, url: urlFonte };
    }
  }
  return null;
}
// Busca igual Google (Su 17/12/2026): "bolo de fuba Panelinha"
// -> {prato, dominio, nome}. Sem site conhecido, dominio vazio.
export function siteReceita(busca) {
  const t = String(busca || "").trim().replace(/\s+/g, " ");
  const sem = t.toLowerCase().normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "");
  const sites = [
    ["panelinha", "panelinha.com.br", "Panelinha"],
    ["tudo gostoso", "tudogostoso.com.br", "TudoGostoso"],
    ["tudogostoso", "tudogostoso.com.br", "TudoGostoso"],
    ["mais gostoso", "maisgostoso.com.br", "Mais Gostoso"],
    ["maisgostoso", "maisgostoso.com.br", "Mais Gostoso"],
    ["receiteria", "receiteria.com.br", "Receiteria"],
    ["cybercook", "cybercook.com.br", "CyberCook"],
    ["guia da cozinha", "guiadacozinha.com.br", "Guia da Cozinha"],
    ["receitas nestle", "receitasnestle.com.br", "Receitas Nestlé"],
    ["nestle", "receitasnestle.com.br", "Receitas Nestlé"],
    ["gshow", "receitas.globo.com", "Receitas Globo"],
    ["receitas globo", "receitas.globo.com", "Receitas Globo"]];
  for (const [chave, dominio, nome] of sites) {
    const pos = sem.lastIndexOf(chave);
    if (pos > 0) {
      const prato = t.slice(0, pos).trim()
        .replace(/\s+(do|da|de|no|na)$/i, "").trim();
      if (prato) return { prato, dominio, nome };
    }
    if (pos === 0 && sem.length > chave.length) {
      const prato = t.slice(chave.length).trim();
      if (prato) return { prato, dominio, nome };
    }
  }
  return { prato: t, dominio: "", nome: "" };
}
export function linkDoDominio(url, dominio) {
  if (!dominio) return true;
  try { const host = new URL(url).hostname.toLowerCase();
    const d = String(dominio).toLowerCase();
    return host === d || host.endsWith("." + d);
  } catch (e) { return false; }
}
async function consultarReceita(url) {
  const q = (url.searchParams.get("q") || "").trim().slice(0, 80);
  if (!q) return new Response(JSON.stringify({ erro: "me diz o prato" }),
    { status: 400, headers: { "Content-Type": "application/json" } });
  const site = siteReceita(q);
  const chave = q.toLowerCase();
  if (cacheReceita.has(chave))
    return new Response(JSON.stringify(cacheReceita.get(chave)),
      { headers: { "Content-Type": "application/json" } });
  const cab = { "User-Agent": "Mozilla/5.0 (Linux; Android 14) AnotaAi",
    "Accept-Language": "pt-BR,pt;q=0.9" };
  let links = [];
  const limpar = (u) => /^https:\/\//.test(u)
    && !/duckduckgo\.|bing\.|microsoft\.|youtube\.|instagram\.|facebook\.|pinterest\.|google\./.test(u);
  // site pedido e exigencia: Panelinha so panelinha.com.br, sem
  // cair no TudoGostoso (print da Su: receita errada que ela conhece)
  const motores = (!site.dominio || site.dominio === "tudogostoso.com.br")
    ? ["https://www.tudogostoso.com.br/busca?q=",
       "https://html.duckduckgo.com/html/?q=",
       "https://www.bing.com/search?q="]
    : ["https://html.duckduckgo.com/html/?q=",
       "https://www.bing.com/search?q="];
  for (const motor of motores) {
    if (links.length >= 5) break;
    try {
      const busca = await fetch(motor
        + encodeURIComponent(motor.includes("tudogostoso")
          ? site.prato
          : (site.dominio ? "site:" + site.dominio + " " : "")
            + "receita " + site.prato + " ingredientes"),
        { headers: cab, signal: AbortSignal.timeout(8000) });
      const htmlBusca = await busca.text();
      const achados = [
        ...[...htmlBusca.matchAll(/uddg=([^&"']+)/g)]
          .map((m) => { try { return decodeURIComponent(m[1]); }
            catch (e) { return ""; } }),
        ...[...htmlBusca.matchAll(/href="(https:\/\/[^"]+)"/g)]
          .map((m) => m[1].replace(/&amp;/g, "&")),
      ].filter(limpar);
      links = [...new Set([...links, ...achados])]
        .filter((l) => linkDoDominio(l, site.dominio));
      links = links.slice(0, 6);
    } catch (e) {}
  }
  for (const link of links) {
    try {
      const r = await fetch(link, { headers: cab,
        signal: AbortSignal.timeout(8000) });
      if (!r.ok) continue;
      const rec = receitaDoJsonLd(await r.text(), link);
      if (rec && rec.ingredientes.length >= 2) {
        if (site.nome && linkDoDominio(link, site.dominio))
          rec.fonte = site.nome + " · " + site.dominio;
        if (cacheReceita.size > 40) cacheReceita.clear();
        cacheReceita.set(chave, rec);
        return new Response(JSON.stringify(rec),
          { headers: { "Content-Type": "application/json" } });
      }
    } catch (e) {}
  }
  return new Response(JSON.stringify(
    { erro: site.nome
        ? "Não achei essa receita na " + site.nome
          + " — não vou trocar a fonte"
        : "não achei receita com ingredientes desse prato — confere o nome ou anota na mão" }),
    { status: 404, headers: { "Content-Type": "application/json" } });
}

export default {
  async fetch(req, env) {
    // versao de PC (arquivo local da Su) sincroniza direto daqui;
    // o acesso continua exigindo o token do app em todas as rotas
    if (req.method === "OPTIONS") return comCors(new Response(null, { status: 204 }));
    try { return comCors(await tratar(req, env)); }
    catch (e) {
      // nunca 500 seco: app mostra o motivo e tenta de novo
      return comCors(new Response(JSON.stringify(
        { erro: "servidor tropecou: " + String(e && e.message || e).slice(0, 160) }),
        { status: 500, headers: { "Content-Type": "application/json" } }));
    }
  }
};

// Trava definitiva (Su 16/12/2026, suco em po colapsou 3x): PUT
// /estado NUNCA sobrescreve cru. Cliente antigo com copia colapsada
// nao apaga variante/sabor que ja esta no servidor. Regra unica
// (17/12/2026): lista/falta deduplica por mesmoProduto (tipo+sabor+
// tamanho/EAN, qualquer marca); estoque agrupa pelo tipo, marca/
// sabor/tamanho sao variantes dentro dele, meta/minimo do tipo.
// Variante duplicada nao dobra: a copia mais nova vence (empate =
// maior), lapide zerada nao apaga quantidade. Outras listas: uniao
// por id, mais novo vence — nada some porque uma copia velha nao tinha.
function canonizarItemServidor(i) {
  if (!i || !i.nome) return i;
  // compra livre so existe peguei: pendente livre e vazamento do
  // excluir do carrinho, some sem criar lista (Su 18/12/2026)
  if (i.origem === "livre" && i.status !== "peguei" && !i.excluido) {
    i.excluido = true; i.excluidaManual = true;
    i.flagCarrinho = false; delete i.readicionadoEm;
  }
  if (i.sabor && !saborValido(i.sabor)) delete i.sabor;
  if (i.fragrancia && !saborValido(i.fragrancia)) delete i.fragrancia;
  const marca = i.marca || i.marcaPreferida || "";
  const t = tipoProduto(i.nome, marca, i.sabor || i.fragrancia || "",
    i.tamanhoEmbalagem || "");
  if (t.nome) i.nome = t.nome;
  if (t.sabor) i.sabor = t.sabor;
  if (!i.marcaPreferida && t.marca) i.marcaPreferida = t.marca;
  if (!i.tamanhoEmbalagem && t.tamanhoRotulo)
    i.tamanhoEmbalagem = t.tamanhoRotulo;
  return i;
}
function nomeDisplayPreferido(a, b) {
  const na = tipoProduto((a && a.nome) || a || "",
    (a && (a.marca || a.marcaPreferida)) || "", (a && a.sabor) || "").nome;
  const nb = tipoProduto((b && b.nome) || b || "",
    (b && (b.marca || b.marcaPreferida)) || "", (b && b.sabor) || "").nome;
  if (!na) return nb;
  if (!nb) return na;
  // subtipo dela (Oleo de soja) vence o nome base (Oleo)
  return nb.split(" ").length > na.split(" ").length ? nb : na;
}
function variantesCompativeis(x, fonteX, v, fonteV) {
  const marcaX = marcaPadrao(x.marca || "") || (fonteX.marcaPreferida || "");
  const marcaV = marcaPadrao(v.marca || "") || (fonteV.marcaPreferida || "");
  if (marcaX && marcaV && semAcento(marcaX) !== semAcento(marcaV))
    return false;
  const saborX = x.sabor || fonteX.sabor || "";
  const saborV = v.sabor || v.fragrancia || fonteV.sabor || fonteV.fragrancia || "";
  if (semAcento(saborX) !== semAcento(saborV)) return false;
  const eanX = String(x.codigoBarras || "").replace(/\D/g, "");
  const eanV = String(v.codigoBarras || "").replace(/\D/g, "");
  if (eanX && eanV && eanX !== eanV) return false;
  const tamX = tipoProduto(fonteX.nome || "", marcaX, saborX,
    x.tamanhoEmbalagem || "").tamanhoChave;
  const tamV = tipoProduto(fonteV.nome || "", marcaV, saborV,
    v.tamanhoEmbalagem || "").tamanhoChave;
  return !(tamX && tamV && tamX !== tamV);
}
function fundirVarianteServidor(dest, v, fonteV) {
  if (v.excluido && (v.atualizadoEm || 0) >= (dest.atualizadoEm || 0)) {
    dest.excluido = true; dest.tem = 0; dest.pesoGramas = 0;
    dest.atualizadoEm = v.atualizadoEm || 0;
    return dest;
  }
  if (dest.excluido && (v.atualizadoEm || 0) < (dest.atualizadoEm || 0))
    return dest;
  if (v.lapideZerada && !(v.tem || 0)) {
    // lapide zerada pela organizacao nunca apaga o que tem
  } else if ((v.atualizadoEm || 0) > (dest.atualizadoEm || 0)) {
    dest.tem = Math.max(0, v.tem || 0);
    if (v.pesoGramas || !dest.tem)
      dest.pesoGramas = Math.max(0, v.pesoGramas || 0);
  } else if ((v.atualizadoEm || 0) === (dest.atualizadoEm || 0)) {
    dest.tem = Math.max(dest.tem || 0, v.tem || 0);
    dest.pesoGramas = Math.max(dest.pesoGramas || 0, v.pesoGramas || 0);
  }
  const marcaV = marcaPadrao(v.marca || "") || (fonteV.marcaPreferida || "");
  if (marcaV && !marcaPadrao(dest.marca || "")) dest.marca = marcaV;
  const saborV = v.sabor || v.fragrancia || fonteV.sabor || fonteV.fragrancia || "";
  if (saborV && !dest.sabor) dest.sabor = saborV;
  if (saborV && ehPerfumado(dest.nome || fonteV.nome || ""))
    dest.fragrancia = saborV;
  if (v.codigoBarras && !dest.codigoBarras)
    dest.codigoBarras = v.codigoBarras;
  if (v.tamanhoEmbalagem && !dest.tamanhoEmbalagem)
    dest.tamanhoEmbalagem = v.tamanhoEmbalagem;
  delete dest.lapideZerada;
  dest.excluido = false;
  dest.atualizadoEm = Math.max(dest.atualizadoEm || 0, v.atualizadoEm || 0);
  return dest;
}
function saborItemServidor(i) {
  return tipoProduto(i.nome || "", i.marca || i.marcaPreferida || "",
    i.sabor || i.fragrancia || "").sabor;
}
const minimoPadraoServidor = (meta) =>
  meta <= 1 ? 0 : Math.max(1, Math.ceil(meta / 4));
// Meta/minimo do grupo do mesmo tipo. Pelo grupo inteiro:
// recipiente do tipo (sem sabor) manda, vale a edicao explicita
// MAIS NOVA dele (metaAtualizadoEm; baixar a meta vence copia
// antiga maior; copia legada sem carimbo usa atualizadoEm e
// nunca vence edicao carimbada). Sabor/lapide de sabor com o
// MESMO id do recipiente nunca apaga o recipiente (17/12/2026:
// Suco em po meta6/15 virava 9/6 somando meta3 dos sabores,
// porque canonizar carimbava o duplicado de sabor como mais
// novo e o colapso por id descartava o recipiente). Lapide nao
// conta meta havendo ativo. So sabores separados = soma dos
// sabores distintos; duplicado do mesmo sabor nao dobra.
function chaveEdicaoMetaServidor(i) {
  const carimbo = i.metaAtualizadoEm || 0;
  return [carimbo ? 1 : 0, carimbo || i.atualizadoEm || 0,
    i.meta || 0, i.minimo || 0];
}
function compararEdicaoMetaServidor(a, b) {
  const ka = chaveEdicaoMetaServidor(a), kb = chaveEdicaoMetaServidor(b);
  for (let k = 0; k < ka.length; k++)
    if (ka[k] !== kb[k]) return ka[k] - kb[k];
  return 0;
}
function metaMinimoGrupoServidor(membros) {
  const ativos = membros.filter((i) => !i.excluido);
  const base = ativos.length ? ativos : membros;
  const tipos = base.filter((i) => !saborItemServidor(i));
  const sabores = new Map();
  for (const i of base) {
    const sabor = saborItemServidor(i);
    if (sabor) {
      const chave = semAcento(sabor);
      if (!sabores.has(chave)) sabores.set(chave, []);
      sabores.get(chave).push(i);
    }
  }
  const recipiente = tipos.length > 0 || sabores.size > 1;
  // meta derivada da soma de sabores nao e edicao do recipiente
  const candidatos = tipos.filter((i) => !i.metaDerivada
    && ((i.meta || 0) > 0 || ("meta" in i && i.metaAtualizadoEm)));
  if (candidatos.length) {
    const ordenados = [...candidatos]
      .sort((a, b) => compararEdicaoMetaServidor(b, a));
    const vencedor = ordenados[0];
    let minimo = "minimo" in vencedor ? vencedor.minimo : undefined;
    if (minimo === undefined) {
      const comMinimo = ordenados.find((i) => "minimo" in i);
      minimo = comMinimo ? comMinimo.minimo : undefined;
    }
    return {meta: vencedor.meta || 0, minimo, recipiente: true,
      metaAtualizadoEm: vencedor.metaAtualizadoEm || undefined,
      metaDerivada: false};
  }
  if (sabores.size) {
    let meta = 0, minimo = 0;
    for (const grupoSabor of sabores.values()) {
      const vencedor = grupoSabor.reduce((a, b) =>
        compararEdicaoMetaServidor(b, a) > 0 ? b : a);
      const metaSabor = vencedor.meta || 0;
      meta += metaSabor;
      minimo += "minimo" in vencedor ? vencedor.minimo
        : minimoPadraoServidor(metaSabor);
    }
    // soma de sabores = meta derivada, sem carimbo de edicao
    return {meta, minimo, recipiente, metaAtualizadoEm: undefined,
      metaDerivada: true};
  }
  const derivadas = tipos.filter((i) => i.metaDerivada
    && (i.meta || 0) > 0);
  if (derivadas.length) {
    const vencedor = derivadas.reduce((a, b) =>
      compararEdicaoMetaServidor(b, a) > 0 ? b : a);
    return {meta: vencedor.meta,
      minimo: "minimo" in vencedor ? vencedor.minimo : undefined,
      recipiente, metaAtualizadoEm: undefined, metaDerivada: true};
  }
  const comMinimo = tipos.filter((i) => "minimo" in i);
  if (comMinimo.length) {
    const vencedor = comMinimo.reduce((a, b) =>
      compararEdicaoMetaServidor(b, a) > 0 ? b : a);
    return {meta: 0, minimo: vencedor.minimo, recipiente,
      metaAtualizadoEm: vencedor.metaAtualizadoEm || undefined,
      metaDerivada: false};
  }
  return {meta: 0, minimo: undefined, recipiente,
    metaAtualizadoEm: undefined, metaDerivada: false};
}
export function carimboCompraServidor(r) {
  if (!r) return 0;
  let c = Math.max(r.atualizadoEm || 0, r.arquivadoEm || 0);
  for (const it of r.itens || []) c = Math.max(c, it?.atualizadoEm || 0);
  return c;
}
// Mesmo item peguei com precos de gondola diferentes: linhas
// separadas, cada preco com sua quantidade (Su 18/12/2026).
// Nao fundem, e a lapide de uma nao mata a outra.
const precoPegueiServidor = (i) =>
  (i && (i.precoGondolaCentavos || i.precoCentavos)) || 0;
const precosPegueiDiferentesServidor = (a, b) =>
  !!a && !!b && a.status === "peguei" && b.status === "peguei"
  && !a.porPeso && !b.porPeso
  && precoPegueiServidor(a) > 0 && precoPegueiServidor(b) > 0
  && precoPegueiServidor(a) !== precoPegueiServidor(b);
function lapideMandaServidor(lap, i) {
  if (!lap || !i || !lap.excluido || i.excluido || !mesmoProduto(lap, i))
    return false;
  if (precosPegueiDiferentesServidor(lap, i)) return false;
  if (lap.excluidaManual)
    return (i.readicionadoEm || 0) <= (lap.atualizadoEm || 0);
  if (lap.excluidoPorCompra && i.status === "peguei")
    return (i.pegueiEm || 0) <= Math.max(lap.arquivadoCompraEm || 0,
      lap.atualizadoEm || 0);
  return false;
}
export function fundirEstadoServidor(guardado, novo) {
  if (!guardado || typeof guardado !== "object") return novo;
  if (!novo || typeof novo !== "object") return guardado;
  const resetGuardado = guardado.resetEm || 0;
  const resetNovo = novo.resetEm || 0;
  if (resetGuardado !== resetNovo)
    return JSON.parse(JSON.stringify(
      resetNovo > resetGuardado ? novo : guardado));
  // escalares por carimbo proprio: copia antiga nao sobrescreve
  // limite/local novos; desconhecido vale o estado mais novo
  const baseEscalar = (novo.atualizadoEm || 0)
      >= (guardado.atualizadoEm || 0) ? novo : guardado;
  const outraEscalar = baseEscalar === novo ? guardado : novo;
  const out = { ...outraEscalar, ...baseEscalar };
  const carimboEscalar = (d, campo) =>
    d[campo] || d.atualizadoEm || 0;
  const donoLimite = carimboEscalar(novo, "limiteAtualizadoEm")
      >= carimboEscalar(guardado, "limiteAtualizadoEm")
    ? novo : guardado;
  if (donoLimite.limiteCentavos !== undefined)
    out.limiteCentavos = donoLimite.limiteCentavos;
  out.limiteAtualizadoEm = Math.max(
    carimboEscalar(novo, "limiteAtualizadoEm"),
    carimboEscalar(guardado, "limiteAtualizadoEm"));
  // limite separado semanal/livre (Su 18/12/2026): cada um pelo
  // seu carimbo; estado antigo sem o campo nao apaga o novo
  for (const [campo, campoEm] of [
      ["limiteSemanalCentavos", "limiteSemanalAtualizadoEm"],
      ["limiteLivreCentavos", "limiteLivreAtualizadoEm"]]) {
    const dono = (novo[campoEm] || 0) >= (guardado[campoEm] || 0)
      ? novo : guardado;
    if (dono[campo] !== undefined) out[campo] = dono[campo];
    else delete out[campo];
    out[campoEm] = Math.max(novo[campoEm] || 0, guardado[campoEm] || 0);
  }
  const donoLocal = carimboEscalar(novo, "localCompraEm")
      >= carimboEscalar(guardado, "localCompraEm") ? novo : guardado;
  if (donoLocal.localCompra !== undefined)
    out.localCompra = donoLocal.localCompra;
  out.localCompraEm = Math.max(carimboEscalar(novo, "localCompraEm"),
    carimboEscalar(guardado, "localCompraEm"));
  out.atualizadoEm = Math.max(novo.atualizadoEm || 0,
    guardado.atualizadoEm || 0);
  out.organizacaoVersao = Math.max(novo.organizacaoVersao || 0,
    guardado.organizacaoVersao || 0);
  out.versao = Math.max(novo.versao || 0, guardado.versao || 0);
  const copia = (x) => JSON.parse(JSON.stringify(x));
  for (const chave of ["itens", "faltas", "receitas", "historico"]) {
    const mapa = new Map();
    for (const fonte of [guardado[chave] || [], novo[chave] || []])
      for (const i of fonte) {
        if (!i || !i.id) continue;
        const atual = mapa.get(i.id);
        // compra arquivada depois do reset vence a lapide do reset
        // (mesmo id qr-hash; v2.22 sem atualizadoEm no registro,
        // carimbo vem dos itens) — novembro 17/12/2026
        const posReset = chave === "historico" && atual && (
          (!i.excluido && atual.excluido && atual.resetEm
            && carimboCompraServidor(i) > atual.resetEm)
          || (!atual.excluido && i.excluido && i.resetEm
            && carimboCompraServidor(atual) > i.resetEm));
        if (posReset) {
          const ativa = copia(i.excluido ? atual : i);
          ativa.excluido = false; delete ativa.resetEm;
          ativa.arquivadoEm = carimboCompraServidor(ativa);
          ativa.atualizadoEm = ativa.arquivadoEm;
          mapa.set(i.id, ativa);
        } else if (!atual || lapideMandaServidor(i, atual)
            || (!lapideMandaServidor(atual, i)
              && ((i.atualizadoEm || 0) > (atual.atualizadoEm || 0)
                || ((i.atualizadoEm || 0) === (atual.atualizadoEm || 0)
                    && i.excluido && !atual.excluido)))) {
          const vencedora = copia(i);
          if (chave !== "receitas") canonizarItemServidor(vencedora);
          if (atual) for (const campo of ["codigoBarras",
              "tamanhoEmbalagem", "sabor", "marcaPreferida", "categoria"])
            if (!vencedora[campo] && atual[campo])
              vencedora[campo] = atual[campo];
          mapa.set(i.id, vencedora);
        } else for (const campo of ["codigoBarras", "tamanhoEmbalagem",
            "sabor", "marcaPreferida", "categoria"])
          if (!atual[campo] && i[campo]) atual[campo] = i[campo];
      }
    let lista = [...mapa.values()];
    if (chave === "itens" || chave === "faltas") {
      // ids diferentes, mesmo produto: o mais novo vence, o outro
      // vira lapide com o carimbo do vencedor (nao ressuscita nem
      // dobra). Sabor diferente nao funde (suco limao x guarana).
      const vencedores = [];
      // Leite duplicado: falta sem tamanho + com tamanho junta
      // somando qtd se o tamanho do tipo for unico (Su 17/12/2026)
      const chaveFaltaSrv = (x) => {
        const r = registroProduto(x);
        return (x.origem === "receita"
          ? "receita|" + semAcento(x.receitaNome || "") : "semanal")
          + "|" + r.tipo + "|" + semAcento(r.sabor); };
      const tamanhosPorTipo = new Map();
      for (const x of lista) {
        if (x.excluido && !x.excluidaManual) continue;
        const t = registroProduto(x).tamanho;
        if (t.dim) {
          if (!tamanhosPorTipo.has(chaveFaltaSrv(x)))
            tamanhosPorTipo.set(chaveFaltaSrv(x), new Set());
          tamanhosPorTipo.get(chaveFaltaSrv(x)).add(t.chave); } }
      const compativelFalta = (w, i) => {
        // falta ativa+ativa (Leite) e lapide manual x copia ativa
        // (lista/falta): tipo+sabor/tamanho compativel, tamanho
        // unico pra copia sem tamanho nao ressuscitar
        const lapideManual = (w.excluido && w.excluidaManual && !i.excluido)
          || (i.excluido && i.excluidaManual && !w.excluido);
        if (!lapideManual && (chave !== "faltas" || w.excluido || i.excluido))
          return false;
        if ((w.origem === "semanal") !== (i.origem === "semanal"))
          return false;
        if (chaveFaltaSrv(w) !== chaveFaltaSrv(i)) return false;
        const tw = registroProduto(w).tamanho;
        const ti = registroProduto(i).tamanho;
        if (tw.dim && ti.dim) return mesmoTamanho(tw, ti);
        return (tamanhosPorTipo.get(chaveFaltaSrv(i)) || new Set()).size <= 1; };
      for (const i of lista) {
        const mesmaOrigem = (w) => {
          const rw = w.origem === "receita", ri = i.origem === "receita";
          return rw === ri && (!rw
            || String(w.receitaNome || "").toLowerCase()
               === String(i.receitaNome || "").toLowerCase()); };
        const tamanhoAmbiguo = (w) => {
          const tw = registroProduto(w).tamanho;
          const ti = registroProduto(i).tamanho;
          return chaveFaltaSrv(w) === chaveFaltaSrv(i)
            && (!!tw.dim !== !!ti.dim)
            && (tamanhosPorTipo.get(chaveFaltaSrv(i)) || new Set()).size > 1; };
        const idx = vencedores.findIndex((w) => (mesmoProduto(w, i)
            || compativelFalta(w, i))
          && !precosPegueiDiferentesServidor(w, i)
          && !tamanhoAmbiguo(w)
          && mesmaOrigem(w)
          && !(w.excluido && w.automatica && !w.excluidaManual)
          && !(i.excluido && i.automatica && !i.excluidaManual));
        if (idx < 0) { vencedores.push(i); continue; }
        const w = vencedores[idx];
        const empate = (i.atualizadoEm || 0) === (w.atualizadoEm || 0);
        const vencedor = lapideMandaServidor(i, w) ? i
          : lapideMandaServidor(w, i) ? w
          : empate && i.excluido && !w.excluido ? i
          : empate && w.excluido && !i.excluido ? w
          : (i.atualizadoEm || 0) > (w.atualizadoEm || 0) ? i : w;
        const perdedor = vencedor === i ? w : i;
        for (const campo of ["codigoBarras", "tamanhoEmbalagem", "sabor",
            "marcaPreferida", "categoria"])
          if (!vencedor[campo] && perdedor[campo])
            vencedor[campo] = perdedor[campo];
        if (chave === "faltas" && !vencedor.excluido && !perdedor.excluido) {
          const copiaExata = (vencedor.qtd || 1) === (perdedor.qtd || 1)
            && !!registroProduto(vencedor).tamanho.dim
               === !!registroProduto(perdedor).tamanho.dim
            && !!vencedor.automatica === !!perdedor.automatica;
          if (!copiaExata)
            vencedor.qtd = (vencedor.qtd || 1) + (perdedor.qtd || 1);
          if (perdedor.flagCarrinho) vencedor.flagCarrinho = true;
          if (!perdedor.automatica || !vencedor.automatica)
            vencedor.automatica = false;
        } else if (!vencedor.excluido && !perdedor.excluido) {
          const copiaExata = (vencedor.qtd || 1) === (perdedor.qtd || 1)
            && Math.abs((vencedor.atualizadoEm || 0)
              - (perdedor.atualizadoEm || 0)) <= 1000;
          const somaPeguei = chave === "itens"
            && vencedor.status === "peguei" && perdedor.status === "peguei"
            && (vencedor.origem === "semanal") === (perdedor.origem === "semanal");
          vencedor.qtd = !copiaExata && somaPeguei
            ? (vencedor.qtd || 1) + (perdedor.qtd || 1)
            : Math.max(vencedor.qtd || 1, perdedor.qtd || 1);
          vencedor.pegueiEm = Math.max(vencedor.pegueiEm || 0,
            perdedor.pegueiEm || 0);
          vencedor.readicionadoEm = Math.max(vencedor.readicionadoEm || 0,
            perdedor.readicionadoEm || 0);
        }
        perdedor.excluido = true;
        // lapide de dedupe 1ms atras do vencedor: empate fazia a
        // lapide vencer a fusao seguinte e o item ativo sumia da
        // lista (video Su v2.39: contador 10 vira 7)
        perdedor.atualizadoEm = vencedor.excluido
          ? Math.max(perdedor.atualizadoEm || 0,
              vencedor.atualizadoEm || 0)
          : Math.min(perdedor.atualizadoEm || 0,
              Math.max(0, (vencedor.atualizadoEm || 0) - 1));
        vencedores[idx] = vencedor;
        vencedores.push(perdedor);
      }
      lista = vencedores;
      if (chave === "faltas") {
        const manter = [];
        for (const x of lista) {
          if (!x.excluido || !x.automatica || x.excluidaManual) {
            manter.push(x); continue; }
          const idx = manter.findIndex((y) => y.excluido && y.automatica
            && !y.excluidaManual && mesmoProduto(y, x));
          if (idx < 0) manter.push(x);
          else if ((x.atualizadoEm || 0) > (manter[idx].atualizadoEm || 0))
            manter[idx] = x;
        }
        lista = manter;
      }
    }
    if (lista.length) out[chave] = lista;
  }
  const grupos = [];
  for (const fonte of [guardado.estoque || [], novo.estoque || []])
    for (const i of fonte) {
      if (!i || !i.nome) continue;
      const item = canonizarItemServidor(copia(i));
      // lapide nao agrupa com ativo do mesmo tipo (so mesmo id):
      // lapide de sabor nao mata o recipiente, lapide antiga nao
      // ressuscita nem infla variante fundindo no ativo, e lapides
      // de sabores distintos ficam separadas (17/12/2026). Quem
      // decide lapide x ativo antigo e a passada final abaixo.
      const exato = (g) =>
        semAcento(g.item.nome || "") === semAcento(item.nome || "")
        && semAcento(saborItemServidor(g.item))
           === semAcento(saborItemServidor(item));
      const grupo = item.excluido
        ? grupos.find((g) => g.item.excluido
            && mesmoProduto(g.item, item, {estoque:true})
            && ((item.id && g.item.id === item.id) || exato(g)))
        // ativo prefere o recipiente ativo do tipo; so sem ele
        // revive a lapide do mesmo id
        : grupos.find((g) => !g.item.excluido
            && mesmoProduto(g.item, item, {estoque:true}))
          || grupos.find((g) => item.id && g.item.id === item.id);
      if (!grupo) { grupos.push({item, fontes:[item]}); continue; }
      grupo.fontes.push(item);
      const atual = grupo.item;
      const maisNovo = (item.atualizadoEm || 0) === (atual.atualizadoEm || 0)
          && !!item.excluido !== !!atual.excluido
        ? (item.excluido ? item : atual)
        : (item.atualizadoEm || 0) >= (atual.atualizadoEm || 0)
          ? item : atual;
      const maisVelho = maisNovo === item ? atual : item;
      const fundido = copia(maisNovo);
      // com lapide envolvida vale o nome do ativo (id reaproveitado
      // "Acucar refinado acai" lapide x "Acucar refinado" ativo)
      fundido.nome = atual.excluido || item.excluido
        ? (atual.excluido && !item.excluido ? item.nome
           : !atual.excluido && item.excluido ? atual.nome
           : maisNovo.nome)
        : nomeDisplayPreferido(atual, item);
      if (!maisNovo.excluido && !maisVelho.excluido) {
        const vars = [], fontesVars = [];
        for (const f of [maisVelho, maisNovo])
          for (const v of f.variantes || []) {
            if (!v) continue;
            const idx = vars.findIndex((x, k) =>
              variantesCompativeis(x, fontesVars[k], v, f));
            if (idx < 0) { const nv = copia(v);
              if (!nv.sabor && saborItemServidor(f))
                nv.sabor = saborItemServidor(f);
              vars.push(nv); fontesVars.push(f); }
            else fundirVarianteServidor(vars[idx], v, f);
          }
        // variante que so existe na copia guardada (cliente colapsado
        // nao apaga sabor/marca do servidor)
        for (const f of grupo.fontes) {
          if (f.excluido) continue; // variante de lapide nao volta
          for (const v of f.variantes || []) {
            if (!v) continue;
            const idx = vars.findIndex((x, k) =>
              variantesCompativeis(x, fontesVars[k], v, f));
            if (idx < 0) { const nv = copia(v);
              if (!nv.sabor && saborItemServidor(f))
                nv.sabor = saborItemServidor(f);
              vars.push(nv); fontesVars.push(f); }
          }
        }
        for (const campo of ["codigoBarras", "tamanhoEmbalagem",
            "marcaPreferida", "codigoNota",
            "unidadeEstoque", "unidadesPorPacote", "categoria"])
          if (!fundido[campo] && maisVelho[campo])
            fundido[campo] = maisVelho[campo];
        // meta/minimo pelo grupo inteiro, nao pelo mais novo
        const mm = metaMinimoGrupoServidor(grupo.fontes);
        fundido.meta = mm.meta;
        if (mm.minimo === undefined) delete fundido.minimo;
        else fundido.minimo = mm.minimo;
        if (mm.metaAtualizadoEm)
          fundido.metaAtualizadoEm = mm.metaAtualizadoEm;
        else delete fundido.metaAtualizadoEm;
        if (mm.metaDerivada) fundido.metaDerivada = true;
        else delete fundido.metaDerivada;
        if (mm.recipiente) delete fundido.sabor;
        fundido.variantes = vars;
        fundido.tem = vars.filter((v) => !v.excluido)
          .reduce((t, v) => t + Math.max(0, v.tem || 0), 0);
      }
      grupo.item = fundido;
    }
  if (grupos.length) {
    // organizar antes de gravar: lapide mais nova nao ressuscita
    // copia ativa antiga do mesmo tipo (lapide de sabor so mata o
    // mesmo sabor; lapide do tipo mata sabor antigo dele)
    const itensEst = grupos.map((g) => g.item);
    const lapides = itensEst.filter((i) => i.excluido);
    for (const i of itensEst) {
      if (i.excluido) continue;
      const tipoI = tipoProduto(i.nome || "",
        i.marca || i.marcaPreferida || "", i.sabor || i.fragrancia || "").tipo;
      const saborI = semAcento(saborItemServidor(i));
      if (lapides.some((lap) =>
          ((lap.atualizadoEm || 0) > (i.atualizadoEm || 0)
            // empate: lapide vence so o MESMO item (id/nome+sabor),
            // nao o recipiente do tipo inteiro
            || ((lap.atualizadoEm || 0) === (i.atualizadoEm || 0)
                && ((lap.id && lap.id === i.id)
                    || (semAcento(lap.nome || "")
                          === semAcento(i.nome || "")
                        && semAcento(saborItemServidor(lap)) === saborI))))
          && tipoProduto(lap.nome || "",
               lap.marca || lap.marcaPreferida || "",
               lap.sabor || "").tipo === tipoI
          && (!saborItemServidor(lap)
              || semAcento(saborItemServidor(lap)) === saborI))) {
        i.excluido = true; i.tem = 0;
        for (const v of i.variantes || []) { v.tem = 0; v.lapideZerada = true; }
      }
    }
    out.estoque = itensEst;
  }
  // fotos de etiqueta: uniao por id no backend isolado, teto 60;
  // cliente antigo sem a chave (ou com lista vazia) nao apaga guardada
  {
    const mapaFotos = new Map();
    for (const fonte of [guardado.fotosEtiqueta || [],
        novo.fotosEtiqueta || []])
      for (const f of fonte) {
        if (!f || !f.id) continue;
        const atual = mapaFotos.get(f.id);
        if (!atual || (f.atualizadoEm || 0) >= (atual.atualizadoEm || 0))
          mapaFotos.set(f.id, copia(f));
      }
    if (mapaFotos.size)
      out.fotosEtiqueta = [...mapaFotos.values()]
        .sort((a, b) => (a.data || 0) - (b.data || 0)).slice(-60);
  }
  // recupera compra QR pos-reset engolida pela lapide (itens com
  // carimbo posterior ao reset provam arquivamento novo)
  for (const r of out.historico || []) {
    if (r?.excluido && r.resetEm && (r.qrConfirmado || r.origem === "qr")
        && carimboCompraServidor(r) > r.resetEm) {
      r.excluido = false; delete r.resetEm;
      r.arquivadoEm = carimboCompraServidor(r);
      r.atualizadoEm = r.arquivadoEm;
    }
  }
  // sem compra ativa, referencia solta e lixo pre-reset
  if (!(out.historico || []).some((r) => r && !r.excluido)) {
    out.referencias = {}; out.referenciasTamanho = {};
    out.referenciasGondola = {}; out.referenciasGondolaTamanho = {};
  }
  return out;
}


// JSON canonico (chaves ordenadas) pra comparar conteudo sem
// depender da ordem em que cada cliente serializou.
function jsonCanonicoKv(v) {
  if (Array.isArray(v)) return "[" + v.map(jsonCanonicoKv).join(",") + "]";
  if (v && typeof v === "object")
    return "{" + Object.keys(v).sort().map((k) =>
      JSON.stringify(k) + ":" + jsonCanonicoKv(v[k])).join(",") + "}";
  return JSON.stringify(v);
}

// comparacao em tempo constante (nao vaza por timing quantos
// caracteres do token estao certos)
function igualConstante(a, b) {
  const x = new TextEncoder().encode(String(a));
  const y = new TextEncoder().encode(String(b));
  let dif = x.length ^ y.length;
  const n = Math.max(x.length, y.length);
  for (let i = 0; i < n; i++) dif |= (x[i] || 0) ^ (y[i] || 0);
  return dif === 0;
}
const LIMITE_PUT_BYTES = 3 * 1024 * 1024;     // estado hoje ~75 KB
const FOLGA_RESET_MS = 24 * 60 * 60 * 1000;   // reset no futuro = relogio errado

async function tratar(req, env) {
    const url = new URL(req.url);
    const auth = req.headers.get("Authorization") || "";
    if (!env.TOKEN || !igualConstante(auth, "Bearer " + env.TOKEN))
      return new Response("nao autorizado", { status: 401 });
    if (url.pathname === "/produto" && req.method === "GET")
      return consultarProduto(url, env);
    if (url.pathname === "/receita" && req.method === "GET")
      return consultarReceita(url);
    if (url.pathname === "/qr" && req.method === "POST")
      return consultarQr(req);
    if (url.pathname === "/estado" || url.pathname === "/versao") {
      const chave = url.pathname.slice(1);
      if (req.method === "GET") {
        const dados = await env.MERCADO_KV.get(chave);
        const corpo = dados || "{}";
        return new Response(corpo, { headers: {
          "Content-Type": "application/json",
          "Content-Length": String(new TextEncoder().encode(corpo).length),
          "Cache-Control": "no-store" } });
      }
      if (req.method === "PUT") {
        let corpo = await req.text();
        const erro400 = (m) => new Response(JSON.stringify({ erro: m }),
          { status: 400, headers: { "Content-Type": "application/json" } });
        if (corpo.length > LIMITE_PUT_BYTES)
          return new Response(JSON.stringify({ erro: "corpo grande demais" }),
            { status: 413, headers: { "Content-Type": "application/json" } });
        let parsed;
        try { parsed = JSON.parse(corpo); }
        catch (e) { return erro400("json invalido"); }
        if (!parsed || typeof parsed !== "object" || Array.isArray(parsed))
          return erro400("esperava um objeto json");
        // resetEm manda no estado inteiro: um valor no futuro (relogio
        // do aparelho errado) venceria todo reset legitimo depois
        if (chave === "estado" && Number(parsed.resetEm || 0)
            > Date.now() + FOLGA_RESET_MS)
          return erro400("resetEm no futuro (confere o relogio do aparelho)");
        const guardado = await env.MERCADO_KV.get(chave);
        if (chave === "estado" && guardado) corpo = JSON.stringify(
          fundirEstadoServidor(JSON.parse(guardado), parsed));
        // KV gratis: escrita e o limite apertado (1.000/dia; leitura
        // sao 100.000). Sincronizacao repetida sem mudanca (PC
        // conferindo a cada minuto, app reenviando o mesmo estado)
        // nao gasta escrita: so grava se o conteudo mudou de verdade
        // (comparacao canonica, ordem de chave nao conta).
        const respostaPut = (extra) => new Response(JSON.stringify(
          chave === "estado"
            ? { ok: true, ...extra, estado: JSON.parse(corpo) }
            : { ok: true, ...extra }),
          { headers: { "Content-Type": "application/json" } });
        if (guardado && jsonCanonicoKv(JSON.parse(guardado))
            === jsonCanonicoKv(JSON.parse(corpo)))
          return respostaPut({ semAlteracao: true });
        await env.MERCADO_KV.put(chave, corpo);
        return respostaPut({});
      }
    }
    if (url.pathname === "/apk") {
      if (req.method === "GET") {
        const apk = await env.MERCADO_KV.get("apk", "arrayBuffer");
        if (!apk) return new Response("sem apk publicado", { status: 404 });
        return new Response(apk, { headers: {
          "Content-Type": "application/vnd.android.package-archive",
          "Content-Length": String(apk.byteLength),
          "Cache-Control": "no-store",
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
    return new Response("nao encontrado", { status: 404 });
  }

#!/usr/bin/env python3
"""CLI da Muse para o Mercado da Su (backend isolado no Cloudflare).

Uso:
  cli.py listar                      lista atual + previsto/carrinho/limite
  cli.py adicionar "2 arroz" [...]   adiciona itens ditados (texto ou audio transcrito)
  cli.py remover "cafe" [...]        remove itens da lista atual
  cli.py falta                       lista "falta em casa"
  cli.py falta-adicionar "cafe" [...]  anota falta (ex.: ela diz "acabou o cafe")
  cli.py falta-jogar [nome...]       joga faltas na lista do mercado (todas, se sem nome)
  cli.py falta-comprei "cafe" [...]  comprou: sai da falta e repoe no armario
                                     por peso: falta-comprei "cenoura=3un,390g"
  cli.py limite [valor]              mostra ou altera o limite (ex.: limite 400)
  cli.py local [nome|limpar]         mostra ou define o local da compra atual (ex.: local "Assaí")
  cli.py apelido "local" "nome curto"  apelido do local no chip de filtro (vazio = primeiro nome)
  cli.py gasto-local [local] [AAAA-MM|tudo]  gasto por local (padrao: mes atual)
                                     ex.: gasto-local "Assaí"  -> quanto gastou no Assai esse mes
  cli.py publicar <apk> <code> <nome>  publica APK+versao p/ atualizacao pelo app
  cli.py publicar-pc <code> <nome>   publica PC+versao p/ botao Atualizar do PC
                                     e gera o arquivo final da Su em your_files
  cli.py pc-link                     link secreto do PC hospedado (so dela:
                                     atualizar a pagina = versao nova)
  cli.py historico [AAAA-MM] [mensal|extra]  compras fechadas c/ flag 🛒/🧺
  cli.py historico-meses             mensal x extra por mes + comparacao
  cli.py compra-tipo <id> mensal|extra  reclassifica SO Mensal x Extra
                                     (QR: valores/itens seguem travados)
  cli.py destino "item" mensal|semanal|nao  destino de item extra repetido
  cli.py promocoes                   itens extra repetidos p/ decidir destino
  cli.py preco "cafe"                oscilacao mes a mes POR MARCA + comparativo
  cli.py produto <ean>               produto por codigo de barras (compras dela, bases e lojas na internet)
  cli.py comparativo                 aba Comparativo: duas ultimas mensais, caiu/subiu
  cli.py marca "cafe" "Caboclo"      define a marca preferida do item
  cli.py tamanho "amaciante downy" "1,2l" [AAAA-MM]
                                     corrige o tamanho da embalagem de
                                     item ja arquivado (comparativo por
                                     litro/kg; mes opcional)
  cli.py peguei "3 cafe Caboclo por 15 cada"  anota compra com marca na lista
  cli.py qr <chave|foto>             confere cupom NFC-e (QR) sem arquivar
  cli.py qr-arquivar <chave|foto> [unidades=cenoura:3]  arquiva (dedupe);
                                     item por peso: quantas unidades vieram
  cli.py compra-editar <id> [local=X] [desconto=1,98] [data=13/12/2026]
                                     edita compra MANUAL (QR confirmado e travado)
  cli.py compra-excluir <id>         exclui compra MANUAL (QR confirmado e travado)
  cli.py receitas                    lista receitas e ingredientes
  cli.py receita-adicionar "Bife a parmegiana" "bife" "queijo mussarela" ...
  cli.py receita-faltas ["nome"]     joga o que falta da receita pra Falta em casa
  cli.py receita-excluir "nome"      exclui a receita
  cli.py pre-lista [gerar|ver|aplicar]  pre-lista do mes seguinte pelo padrao dela                evolucao de preco do item (subiu ou caiu?)
  cli.py total-mes [AAAA-MM]         total do mes
  cli.py estado                      JSON bruto do estado
  cli.py foto-cupom [salvar <arq>|lida]  fotos do cupom em partes enviadas pelo app (SEFAZ falhou); salvar baixa parte-1, parte-2...
  cli.py diagnostico [lido]          diagnosticos enviados direto pelo app (sem copiar/colar no chat)
Sem backend/.config.json (endpoint+token), opera no arquivo local
backend/estado-local.json (arquivo da Muse ate a sincronizacao ativar).
"""
import base64, hashlib, json, os, re, statistics, subprocess, sys, time, unicodedata, urllib.error, urllib.request, uuid
AQUI = os.path.dirname(os.path.abspath(__file__))
CONFIG = os.path.join(AQUI, ".config.json"); LOCAL = os.path.join(AQUI, "estado-local.json")

def sem_acento(s): return "".join(c for c in unicodedata.normalize("NFD", s.lower()) if not unicodedata.combining(c))
def fmt(cent): return f"R$ {cent//100},{abs(cent)%100:02d}"
def historico_visivel(e):
    """Compra manual excluida vira lapide (excluido=True) pra nao
    ressuscitar na sincronizacao; toda leitura usa so as visiveis."""
    return [r for r in e.get("historico", []) if not r.get("excluido")]
ACENTOS = {"cafe":"café","feijao":"feijão","sabao":"sabão","acucar":"açúcar",
  "oleo":"óleo","pao":"pão","limao":"limão","mamao":"mamão","maca":"maçã","po":"pó",
  "maracuja":"maracujá","guarana":"guaraná","assai":"Assaí","atacadao":"Atacadão",
  "macarrao":"macarrão","sazon":"sazón","fuba":"fubá","solido":"sólido"}
def nome_padrao(n):
    """Padrao de nome (mesmo do app): primeira letra maiuscula, resto como
    ela escreveu — sem gritar tudo, sem quebrar marca no meio."""
    n = re.sub(r"\s+", " ", (n or "")).strip()
    if not n: return n
    toks = []
    for t in n.split(" "):
        chave = sem_acento(t)
        if chave in ACENTOS and (t == t.lower() or t == t.upper()):
            t = ACENTOS[chave]
        toks.append(t)
    n = " ".join(toks)
    return n[:1].upper() + n[1:]
# ---------- MARCA (oscilacao so faz sentido por item+marca) ----------
MARCAS = {}
for _pares in [
  ("assai chef","Assaí Chef"),("dom pedro","Dom Pedro"),("d pedro","Dom Pedro"),
  ("oral b","Oral-B"),("3 coracoes","3 Corações"),("tres coracoes","3 Corações"),
  ("hellmanns","Hellmann's"),("gomes da costa","Gomes da Costa"),("robinson crusoe","Robinson Crusoe"),
  ("tio joao","Tio João"),("prato fino","Prato Fino"),("broto legal","Broto Legal"),
  ("dona benta","Dona Benta"),("close up","Close-Up"),
  ("caboclo","Caboclo"),("caboc","Caboclo"),("pilao","Pilão"),("melitta","Melitta"),
  ("camil","Camil"),("predilecta","Predilecta"),("predilect","Predilecta"),
  ("predileta","Predilecta"),("heinz","Heinz"),("downy","Downy"),("vigor","Vigor"),
  ("yoki","Yoki"),("panco","Panco"),("albany","Albany"),("limpol","Limpol"),
  ("vitaliv","Vitaliv"),("ipanema","Ipanema"),("saboroso","Saboroso"),
  ("hyris","Hyris"),("lipex","Lipex"),("mid","Mid"),("tang","Tang"),
  ("sazon","Sazón"),("qualy","Qualy"),("supreme","Supreme"),("nestle","Nestlé"),
  ("italac","Italac"),("piracanjuba","Piracanjuba"),("elege","Elegê"),
  ("sadia","Sadia"),("perdigao","Perdigão"),("seara","Seara"),("aurora","Aurora"),
  ("friboi","Friboi"),("swift","Swift"),("knorr","Knorr"),("maggi","Maggi"),
  ("ajinomoto","Ajinomoto"),("renata","Renata"),("adria","Adria"),
  ("urbano","Urbano"),("kicaldo","Kicaldo"),("ype","Ypê"),("omo","Omo"),
  ("ariel","Ariel"),("brilhante","Brilhante"),("tixan","Tixan"),
  ("comfort","Comfort"),("fofo","Fofo"),("neve","Neve"),("personal","Personal"),
  ("palmolive","Palmolive"),("dove","Dove"),("nivea","Nivea"),
  ("colgate","Colgate"),("sorriso","Sorriso"),("liza","Liza"),("soya","Soya"),
  ("concordia","Concórdia"),("coqueiro","Coqueiro"),("fugini","Fugini"),
  ("elefante","Elefante"),("hemmer","Hemmer"),("oderich","Oderich"),
  ("assai","Assaí"),("atacadao","Atacadão"),("carrefour","Carrefour"),
  ("familiar","Familiar"),("assim","Assim"),("suprema","Suprema"),
  ("alvejapro","AlvejaPro"),("itam","Itambé"),("aur","Aurora"),("stella doro","Stella Doro"),
  ("sol","Sol"),("galo","Galo"),("quero","Quero"),("scott","Scott"),
  ("itambe","Itambé"),("batavo","Batavo"),("frimesa","Frimesa"),
  ("marilan","Marilan"),("lider","Líder"),("caravelas","Caravelas"),
  ("delicia","Delícia"),("seda","Seda"),("johnson","Johnson"),
  ("parmalat","Parmalat"),("danone","Danone"),("tirol","Tirol")]:
    MARCAS[_pares[0]] = _pares[1]
def marca_padrao(m):
    m = re.sub(r"\s+", " ", (m or "")).strip()
    if not m: return ""
    return MARCAS.get(sem_acento(m), nome_padrao(m))
def nome_produto_limpo(nome, marca=""):
    """Descricao crua da base de EAN -> nome limpo (Su 16/12/2026).
    Espelha Logica.nomeProdutoLimpo, preservando acento."""
    toks = re.sub(r"\s+", " ", nome or "").strip().split(" ")
    marca_toks = sem_acento(marca_padrao(marca)).strip().split(" ")
    fora, i = [], 0
    while i < len(toks):
        chave = re.sub(r"[^a-z0-9/]", "", sem_acento(toks[i]))
        if marca_toks and marca_toks[0] and i + len(marca_toks) <= len(toks) and all(
                re.sub(r"[^a-z0-9/]", "", sem_acento(toks[i+j])) == marca_toks[j]
                for j in range(len(marca_toks))):
            i += len(marca_toks); continue
        if re.fullmatch(r"\d+(?:[.,]\d+)?(kg|g|gr|ml|l|un|rolos?|folhas?)?", chave) and \
                (re.search(r"[a-z]", chave) or i == len(toks)-1):
            i += 1; continue
        if chave in ("kg","g","gr","ml","l","un","sache","pacote","pct",
                     "embalagem","tradicional"):
            i += 1; continue
        if toks[i]: fora.append(toks[i])
        i += 1
    for tam in range(min(3, len(fora)-1), 0, -1):
        if " ".join(sem_acento(x) for x in fora[-tam:]) in MARCAS:
            fora = fora[:-tam]; break
    limpo = " ".join(fora)
    if sem_acento(limpo) == "molho" or sem_acento(limpo).startswith("molho de tomate"):
        return "Molho de tomate"
    if sem_acento(limpo).startswith(("refresco em po", "suco em po")):
        return "Suco em pó"
    if sem_acento(limpo).startswith("requeijao"):
        return "Requeijão"
    return nome_padrao(limpo)
def sabor_suco_em_po(nome):
    n = " " + sem_acento(nome or "") + " "
    if not any(x in n for x in ("refresco em po", "suco em po", "suco tang",
                                "ref tang", "refresco mid", "suco mid",
                                "tang ", "suco de ", "suco baunilha")):
        return ""
    for trecho, sabor in (("baunilha", "baunilha e limão"), ("baun", "baunilha e limão"),
                          ("maracuja", "maracujá"), ("guarana", "guaraná"),
                          ("guanana", "guaraná"), ("limao", "limão"),
                          (" uva", "uva")):
        if trecho in n: return sabor
    return ""
def nome_com_marca(nome, marca):
    n, m = nome_padrao(nome), marca_padrao(marca)
    if not m or sem_acento(m) in sem_acento(n): return n
    return f"{n} · {m}"
def marca_do_item(i):
    return marca_padrao(i.get("marca") or i.get("marcaPreferida") or "") if i else ""
def nome_exibicao(i):
    if not i: return ""
    bruto = i.get("descricaoNota") or i.get("nome", "")
    item_nota, marca_nota = item_marca_da_nota(bruto)
    nome = {"atum solido":"Atum","tempero sazon":"Tempero",
            "requeijao cremoso":"Requeijão"}.get(
                sem_acento(i.get("nome","")), nome_padrao(i.get("nome", "")))
    if sem_acento(item_nota) != sem_acento(nome) and (not marca_do_item(i) or marca_nota):
        nome = {"atum solido":"Atum","tempero sazon":"Tempero",
                "requeijao cremoso":"Requeijão"}.get(sem_acento(item_nota), item_nota)
    sabor = i.get("sabor", "")
    if sabor and sem_acento(sabor) not in sem_acento(nome):
        nome = f"{nome} {sabor}"
    return nome
def marca_exibicao(i):
    if not i: return ""
    return marca_do_item(i) or item_marca_da_nota(
        i.get("descricaoNota") or i.get("nome", ""))[1]
def rotulo_item(i):
    return nome_com_marca(nome_exibicao(i), marca_exibicao(i))
def peso_gramas_item(i):
    if not i: return 0
    if i.get("pesoGramas"): return i["pesoGramas"]
    preco_kg = i.get("precoKgCentavos") or i.get("precoCentavos", 0)
    total = i.get("totalCentavos") or 0
    if preco_kg and total and total != preco_kg * max(1, i.get("qtd", 1)) and (
            i.get("porPeso") or re.search(r"\bkg\b", sem_acento(i.get("nome", "") + " " + i.get("descricaoNota", "")))
            or (i.get("unidade") or "").upper() == "KG"):
        return round(total * 1000 / preco_kg)
    return 0
def item_por_peso(i):
    return bool(i and (i.get("porPeso") or peso_gramas_item(i)))
def fmt_peso_gramas(gramas):
    return f"{gramas} g" if gramas < 1000 else fmt_peso_kg(gramas)
def fmt_peso_kg(gramas):
    return f"{gramas/1000:.3f}".replace(".", ",") + " kg"
def marca_preferida(i):
    return marca_padrao(i.get("marcaPreferida") or "") if i else ""
def chave_referencia(nome, marca):
    m = sem_acento(marca_padrao(marca))
    return sem_acento(nome_padrao(nome)) + (f"|{m}" if m else "")
# ---------- TAMANHO DA EMBALAGEM (Su 16/12/2026: Downy 500ml x 1,2L
# nao e "subiu R$7,41" + "comparar 500 por 500", nada de por litro;
# tamanho na chave, tamanho diferente = item separado, sem delta) --
def _fmt_qtd_tam(v):
    return str(int(v)) if float(v).is_integer() else \
        f"{v:.1f}".replace(".", ",").rstrip("0").rstrip(",")
def tamanho_embalagem(texto):
    """(dimensao, base, rotulo, chave) ou ("",0,"","") sem tamanho.
    volume base ml, massa base g, un/rolo/m contagem, emb numero solto."""
    if not texto: return ("", 0, "", "")
    d = " " + re.sub(r"\s+", " ", re.sub(r"[^a-z0-9/., ]", " ",
                     sem_acento(texto))).strip() + " "
    m = re.search(r"(\d+(?:[.,]\d+)?)\s*(kg|ml|litros?|lt|l|gr|g)\b", d)
    if m:
        valor = float(m.group(1).replace(",", ".")); un = m.group(2)
        if un in ("kg", "g", "gr"):
            g = round(valor * 1000) if un == "kg" else round(valor)
            return ("massa", g, f"{_fmt_qtd_tam(g/1000)} kg" if g >= 1000
                    else f"{g} g", f"massa:{g}")
        ml = round(valor) if un == "ml" else round(valor * 1000)
        return ("volume", ml, f"{_fmt_qtd_tam(ml/1000)} L" if ml >= 1000
                else f"{ml} ml", f"volume:{ml}")
    def contagem(dim, qtd, un):
        rotulo = f"{qtd} " + ("rolo" if qtd == 1 and un == "rolos" else un)
        return (dim, qtd, rotulo, f"{dim}:{qtd}")
    m = re.search(r"\bc/(\d+)\b", d)
    if m: return contagem("un", int(m.group(1)), "un")
    m = re.search(r"\blv(\d+)pg\d+\b", d)
    if m: return contagem("un", int(m.group(1)), "un")
    m = re.search(r"\b(\d+)\s*r\b", d)
    if m: return contagem("rolo", int(m.group(1)), "rolos")
    m = re.search(r"\b(\d+(?:[.,]\d+)?)\s*m\b", d)
    if m:
        valor = float(m.group(1).replace(",", "."))
        return ("m", round(valor * 100), f"{_fmt_qtd_tam(valor)} m",
                f"m:{round(valor * 100)}")
    m = re.search(r"\b(\d+)\s*(?:un|unidades?)\b", d)
    if m: return contagem("un", int(m.group(1)), "un")
    m = re.search(r"\bc(\d{2,})\b", d)
    if m: return contagem("un", int(m.group(1)), "un")
    for tok in d.strip().split(" "):
        if re.fullmatch(r"\d{2,4}", tok) and 50 <= int(tok) <= 5000:
            return ("emb", int(tok), tok, f"emb:{tok}")
    return ("", 0, "", "")
def tamanho_item(i):
    if not i or item_por_peso(i): return ("", 0, "", "")
    for fonte in (i.get("tamanhoEmbalagem"), i.get("descricaoNota"),
                  i.get("nome")):
        t = tamanho_embalagem(fonte or "")
        if t[0]: return t
    return ("", 0, "", "")
def rotulo_tamanho(t):
    return t[2] if t and t[0] and t[0] != "emb" else ""
def tamanhos_compativeis(a, b):
    return bool(a[0] and b[0] and (a[0] == b[0]
        or (a[0] == "emb" and b[0] in ("massa", "volume"))
        or (b[0] == "emb" and a[0] in ("massa", "volume"))))
def mesmo_tamanho(a, b):
    return tamanhos_compativeis(a, b) and a[1] == b[1]
def _mesmo_tamanho_chave(a, b):
    pa, pb = a.split(":"), b.split(":")
    return len(pa) == len(pb) == 2 and pa[1] == pb[1] and \
        (pa[0] == pb[0] or "emb" in (pa[0], pb[0]))
def referencia(e, nome, marca=""):
    refs = e.get("referencias", {})
    return refs.get(chave_referencia(nome, marca)) or refs.get(sem_acento(nome_padrao(nome)), 0)
def referencia_pago_anterior(e, nome, marca="", tamanho_chave=""):
    """Pago na compra anterior do MESMO item+marca+tamanho (500ml nao
    vira referencia do 1,2L); sem tamanho, ultima generica."""
    refs = e.get("referencias", {})
    chave = chave_referencia(nome, marca)
    if tamanho_chave:
        exata = refs.get(f"{chave}|{tamanho_chave}", 0)
        if exata: return exata
        tam_generica = e.get("referenciasTamanho", {}).get(chave, "")
        if tam_generica and tam_generica != tamanho_chave and \
                not _mesmo_tamanho_chave(tam_generica, tamanho_chave):
            return 0
        return refs.get(chave, 0)
    if marca_padrao(marca):
        return refs.get(chave, 0)
    return refs.get(sem_acento(nome_padrao(nome)), 0)
def referencia_gondola_anterior(e, nome, marca=""):
    """Gondola ditada anterior, separada do preco da nota."""
    refs = e.get("referenciasGondola", {})
    if marca_padrao(marca):
        return refs.get(chave_referencia(nome, marca), 0)
    return refs.get(sem_acento(nome_padrao(nome)), 0)
def gravar_referencia_gondola(e, nome, marca, preco):
    if not preco: return
    refs = e.setdefault("referenciasGondola", {})
    refs[sem_acento(nome_padrao(nome))] = preco
    if marca_padrao(marca):
        refs[chave_referencia(nome, marca)] = preco
def comparativo_pago(e, comprados):
    """(diferenca, itens): pago x pago anterior, antes de gravar refs."""
    dif = itens = 0
    for it in comprados:
        if item_por_peso(it): continue
        pago = preco_pago_unit(it)
        ref = referencia_pago_anterior(e, it["nome"], marca_do_item(it),
                                       tamanho_item(it)[3])
        if pago and ref:
            dif += (pago - ref) * max(1, it.get("qtd", 1)); itens += 1
    return dif, itens
def divergencias_gondola(comprados):
    """(a_mais, a_menos, linhas): gondola ditada x pago na nota."""
    a_mais = a_menos = 0; linhas = []
    for it in comprados:
        if item_por_peso(it): continue
        gondola = it.get("precoGondolaCentavos", 0); pago = preco_pago_unit(it)
        if not gondola or not pago: continue
        qtd = max(1, it.get("qtd", 1)); dif = pago - gondola
        if abs(dif) <= 1: continue
        rotulo = nome_com_marca(it["nome"], marca_do_item(it))
        if dif > 0:
            a_mais += dif * qtd
            linhas.append(f"⚠️ Você pagou {fmt(dif*qtd)} a mais no {rotulo}: "
                          f"gôndola {fmt(gondola)} · nota {fmt(pago)}")
        else:
            a_menos += -dif * qtd
            linhas.append(f"▼ Pagou {fmt(-dif*qtd)} a menos no {rotulo}: "
                          f"gôndola {fmt(gondola)} · nota {fmt(pago)}")
    return a_mais, a_menos, linhas
def gravar_referencia(e, nome, marca, preco, tamanho_chave=""):
    if not preco: return
    refs = e.setdefault("referencias", {})
    refs[sem_acento(nome_padrao(nome))] = preco
    chave = chave_referencia(nome, marca)
    if marca_padrao(marca):
        refs[chave] = preco
    if tamanho_chave:
        refs[f"{chave}|{tamanho_chave}"] = preco
        e.setdefault("referenciasTamanho", {})[chave] = tamanho_chave
def _alias_item(n):
    return {"molho": "Molho de tomate", "pasta": "Pasta de dente",
            "papel": "Papel higiênico"}.get(n, nome_padrao(n))
def extrair_marca(nome_falado):
    """'cafe caboclo' -> ('Café','Caboclo'); marca no comeco nao sai."""
    n = re.sub(r"\s+", " ", sem_acento(nome_falado or "")).strip(" ,.;")
    n = re.sub(r"^(o|a|os|as)\s+", "", n)
    if not n: return "", ""
    m = re.match(r"^(.+?)\s+(?:da\s+)?marca\s+(.+)$", n)
    if m: return _alias_item(m.group(1)), marca_padrao(m.group(2))
    toks = n.split(" ")
    for tam in range(min(3, len(toks) - 1), 0, -1):
        cand = " ".join(toks[-tam:])
        if cand in MARCAS:
            return _alias_item(" ".join(toks[:-tam])), MARCAS[cand]
    return _alias_item(n), ""
REGRAS_NOTA = [
  (" suc aur int","Suco de uva integral","Aurora"),
  (" l po itam","Leite em pó","Itambé"),
  (" esp m uso ype","Esponja multiuso","Ypê"),
  (" p h fam","Papel higiênico","Familiar"),
  (" t man assim","Tira-manchas","Assim"),
  (" hast cot johnson","Hastes de algodão","Johnson"),
  (" alvejapro","Alvejante percarbonato","AlvejaPro"),
  (" feirinha plast","Feirinha plástica",""),
  (" agua sanit suprem","Água sanitária","Suprema"),
  (" cafe caboc","Café","Caboclo"),(" mac camil","Macarrão","Camil"),
  (" m tom predilect","Molho de tomate","Predilecta"),
  (" amac downy","Amaciante","Downy"),(" amac dow","Amaciante","Downy"),
  (" amaciante downy","Amaciante","Downy"),
  (" lte int lider","Leite integral","Líder"),(" leite lider","Leite","Líder"),
  (" bisc mante mari","Biscoito de manteiga","Marilan"),
  (" sbt flo ype","Sabonete","Ypê"),(" sabonete ype","Sabonete","Ypê"),
  (" ol sj soya","Óleo de soja","Soya"),
  (" ac ref caravelas","Açúcar refinado","Caravelas"),
  (" marg delicia","Margarina","Delícia"),
  (" sh seda","Shampoo","Seda"),(" l r omo","Sabão em pó","Omo"),
  (" maione heinz","Maionese","Heinz"),
  (" req vigor","Requeijão","Vigor"),
  (" arroz assai","Arroz","Assaí Chef"),(" ac ref assai","Açúcar","Assaí Chef"),
  (" lt int assai","Leite","Assaí Chef"),(" suco assai","Suco","Assaí"),
  (" bat palha assai","Batata palha","Assaí"),
  (" feij","Feijão",""),(" saboroso","Feijão","Saboroso"),
  (" p hig hyris","Papel higiênico","Hyris"),
  (" cr oral b","Pasta de dente","Oral-B"),
  (" blo lipex","Bloco sanitário","Lipex"),
  (" sbt albany","Sabonete","Albany"),(" lv ro po","Sabão em pó",""),
  (" det limpol","Detergente","Limpol"),(" ol sj vitaliv","Óleo","Vitaliv"),
  (" ol misto d pedro","Óleo composto","Dom Pedro"),
  (" ref mid maracuja","Suco de maracujá","Mid"),
  (" mid maracuja","Suco de maracujá","Mid"),
  (" ref mid baun","Suco baunilha e limão","Mid"),
  (" mid baun","Suco baunilha e limão","Mid"),
  (" ref tang limao","Suco Tang limão","Tang"),
  (" tang limao","Suco Tang limão","Tang"),
  (" ref tang guarana","Suco Tang guaraná","Tang"),
  (" tang guarana","Suco Tang guaraná","Tang"),
  (" ref tang uva","Suco Tang uva","Tang"),
  (" tang uva","Suco Tang uva","Tang"),
  (" parm ipanema","Queijo ralado","Ipanema"),
  (" sazon nordeste","Tempero Sazón nordeste","Ajinomoto"),
  (" sazon","Tempero Sazón","Ajinomoto"),
  (" milho pip yoki","Milho de pipoca","Yoki"),(" fuba","Fubá",""),(" fuba mim yoki","Fubá","Yoki"),(" fuba yoki","Fubá","Yoki"),
  (" pao forma panco","Pão de forma","Panco"),
  (" toalha kitchen","Papel toalha",""),(" at sol","Atum",""),
  (" cenoura","Cenoura",""),(" marg supreme","Margarina","Supreme"),
  (" bisc marilan mantei","Biscoito de manteiga","Marilan"),
  (" bisc marilan","Biscoito","Marilan"),(" bisc","Biscoito",""),
  (" neston vit mor/pe/b","Neston vitaminas morango/pêssego/banana","Nestlé"),
  (" neston","Neston","Nestlé"),
  (" milho pipoca argent","Milho de pipoca argentino",""),
  (" milho pipoca","Milho de pipoca",""),
  (" mini salgados mix kg pad","Mini salgados mix de padaria",""),
  (" mini salgados","Mini salgados","")]
def item_marca_da_nota(descricao):
    """Descricao NFC-e -> (item, marca); so marca que a descricao diz."""
    d = " " + re.sub(r"\s+", " ", re.sub(r"[^a-z0-9/ ]", " ",
                     sem_acento(descricao or ""))).strip() + " "
    item, marca = None, ""
    for trecho, nome_item, nome_marca in REGRAS_NOTA:
        if trecho in d:
            if item is None: item = nome_item
            if nome_marca and not marca: marca = nome_marca
            if item and marca: break
    if item: return item, marca_padrao(marca)
    limpa = re.sub(r"\s+", " ", re.sub(r"\b\d+(kg|g|ml|l|un)?\b", " ", d)).strip()
    return extrair_marca(limpa)
MARCAS_BASE = {"feijao":"Saboroso","arroz":"Assaí Chef","suco":"Assaí",
  "tang limao":"Tang","suco tang guarana":"Tang","suco baunilha e limao":"Mid",
  "suco de maracuja":"Mid","suco tang uva":"Tang","batata palha":"Assaí",
  "maionese":"Heinz","oleo":"Vitaliv","oleo composto":"Dom Pedro",
  "sazon nordeste":"Ajinomoto","acucar":"Assaí Chef","queijo ralado":"Ipanema",
  "macarrao":"Camil","molho de tomate":"Predilecta","fuba":"Yoki",
  "cafe":"Caboclo","leite":"Assaí Chef","pao de forma":"Panco",
  "detergente":"Limpol","papel higienico":"Hyris","amaciante":"Downy",
  "bloco sanitario":"Lipex","sabonete":"Albany","pasta de dente":"Oral-B",
  "margarina":"Supreme","requeijao":"Vigor"}
def garantir_marcas_base(e):
    """Preenche marca (so vazio) na compra-base 13/12 e como preferida."""
    mudados = 0
    for r in historico_visivel(e):
        if r.get("id") != "compra-base-2026-12-13": continue
        for it in r.get("itens", []):
            if marca_do_item(it): continue
            marca = MARCAS_BASE.get(sem_acento(it["nome"]))
            if not marca: continue
            it["marca"] = it["marcaPreferida"] = marca
            preco = it.get("precoCentavos") or (
                round(it["totalCentavos"]/it.get("qtd",1)) if it.get("totalCentavos") else 0)
            gravar_referencia(e, it["nome"], marca, preco); mudados += 1
    for i in e.get("itens", []):
        if i.get("excluido") or marca_preferida(i): continue
        marca = MARCAS_BASE.get(sem_acento(i["nome"]))
        if not marca: continue
        i["marcaPreferida"] = marca
        ref = referencia(e, i["nome"], marca)
        if ref: i["precoRefCentavos"] = ref
        i["atualizadoEm"] = int(time.time()*1000); mudados += 1
    for chave, marca in MARCAS_BASE.items():
        est = achar_estoque(e, chave)
        if est is not None and not marca_preferida(est):
            est["marcaPreferida"] = marca; mudados += 1
    return mudados
def marcas_do_item(e, nome):
    marcas = {}
    da_lista = next((i for i in e.get("itens", []) if not i.get("excluido")
                     and sem_acento(i["nome"]) == sem_acento(nome_padrao(nome))), None)
    if da_lista and marca_preferida(da_lista):
        marcas[sem_acento(marca_preferida(da_lista))] = marca_preferida(da_lista)
    est = achar_estoque(e, nome)
    if est and marca_preferida(est):
        marcas.setdefault(sem_acento(marca_preferida(est)), marca_preferida(est))
    if est:
        for v in variantes_estoque(est):
            if v.get("excluido"): continue
            mv = marca_padrao(v.get("marca", ""))
            if mv: marcas.setdefault(sem_acento(mv), mv)
    for r in reversed(historico_visivel(e)):
        for it in r.get("itens", []):
            if sem_acento(it["nome"]) != sem_acento(nome_padrao(nome)) and \
                    sem_acento(item_marca_da_nota(it["nome"])[0]) != sem_acento(nome_padrao(nome)):
                continue
            m = marca_do_item(it) or item_marca_da_nota(it["nome"])[1]
            if m: marcas.setdefault(sem_acento(m), m)
    return list(marcas.values())
def definir_marca_preferida(e, nome, marca):
    m = marca_padrao(marca); achou = False
    for arr in (e.get("itens", []), e.get("estoque", []), e.get("faltas", [])):
        for i in arr:
            if not i.get("excluido") and sem_acento(i["nome"]) == sem_acento(nome_padrao(nome)):
                i["marcaPreferida"] = m
                i["atualizadoEm"] = int(time.time()*1000); achou = True
    return achou
def config():
    return json.load(open(CONFIG)) if os.path.exists(CONFIG) else None
BASE = [("Feijão","Mercearia",3,2247),("Arroz","Mercearia",1,2129),("Suco","Mercearia",2,618),
 ("Suco Tang limão","Mercearia",3,282),("Suco Tang guaraná","Mercearia",3,282),("Suco baunilha e limão","Mercearia",3,267),
 ("Suco de maracujá","Mercearia",3,267),("Suco Tang uva","Mercearia",3,282),("Batata palha","Mercearia",1,1199),
 ("Maionese","Mercearia",1,699),("Atum","Mercearia",1,1149),("Óleo","Mercearia",2,1510),
 ("Óleo composto","Mercearia",1,899),("Tempero Sazón nordeste","Mercearia",1,625),("Açúcar","Mercearia",3,1065),
 ("Queijo ralado","Mercearia",3,1197),("Macarrão","Mercearia",4,996),("Molho de tomate","Mercearia",10,1450),
 ("Fubá","Mercearia",1,649),("Café","Mercearia",1,1889),("Leite","Mercearia",2,898),("Pão de forma","Mercearia",1,869),
 ("Papel toalha","Limpeza e higiene",1,549),("Detergente","Limpeza e higiene",3,597),
 ("Papel higiênico","Limpeza e higiene",1,1159),("Sabão em pó","Limpeza e higiene",1,2099),
 ("Amaciante","Limpeza e higiene",1,1790),("Bloco sanitário","Limpeza e higiene",1,629),
 ("Sabonete","Limpeza e higiene",6,714),("Pasta de dente","Limpeza e higiene",3,897)]
def _assinatura(i):
    return (sem_acento(i.get("nome","")), i.get("categoria"), i.get("qtd",1),
            i.get("precoRefCentavos",0), i.get("totalCentavos"))
def _intocado(i):
    return (i.get("status")=="pendente" and not i.get("precoCentavos")
            and not i.get("infiltrado") and not i.get("porPeso"))
def deduplicar(e):
    """Remove copias duplicadas da semente da lista-base (bug v1.1). Espelha Estado.deduplicar()."""
    # fantasma de fonetica (15/12/2026): "Olhos de soja" voltou pra
    # lista duplicando o Oleo Vitaliv; a voz ja corrige pra "oleo",
    # entao esse nome nunca e legitimo: lapide sempre na leitura/fusao
    removidos = 0; agora = int(time.time()*1000)
    # item SEM NOME (16/12/2026: Su incluiu pelo PC e entrou "1x "
    # na Falta, categoria Outros): nome vazio/so espacos nunca e item
    # legitimo em lista nenhuma — lapide sempre, mesmo se copia antiga
    # ativa vencer na fusao. Espelha Estado.deduplicar()/PC.
    for chave in ("itens", "faltas", "estoque", "receitas"):
        for i in e.get(chave, []):
            if i.get("excluido"): continue
            if not str(i.get("nome") or "").strip():
                i["excluido"] = True; i["atualizadoEm"] = agora; removidos += 1
    for i in e.get("itens", []):
        if i.get("excluido"): continue
        nome_fantasma = sem_acento(i.get("nome", "")).strip()
        if nome_fantasma in ("olho de soja", "olhos de soja", "olho de girassol",
                "olhos de girassol", "olho de milho", "olhos de milho",
                "olho de canola", "olhos de canola", "olhos composto"):
            i["excluido"] = True; i["atualizadoEm"] = agora; removidos += 1
    base = {(sem_acento(n),c,q,round(t/q),t) for n,c,q,t in BASE}
    nomes_base = {sem_acento(n) for n,_,_,_ in BASE}
    grupos = {}
    for i in e.get("itens",[]):
        if i.get("excluido") or i.get("totalCentavos") is None: continue
        sig = _assinatura(i)
        if sig in base: grupos.setdefault(sig,[]).append(i)
    for g in grupos.values():
        if len(g) < 2: continue
        intocados = sorted([i for i in g if _intocado(i)], key=lambda i:i.get("atualizadoEm",0))
        manter = 0 if any(not _intocado(i) for i in g) else 1
        for i in intocados[manter:]:
            i["excluido"] = True; i["atualizadoEm"] = agora; removidos += 1
    alterados = {sem_acento(i["nome"]) for i in e.get("itens",[])
                 if not i.get("excluido") and not _intocado(i)}
    for i in e.get("itens",[]):
        if i.get("excluido") or not _intocado(i) or i.get("totalCentavos") is None: continue
        if _assinatura(i) in base and sem_acento(i["nome"]) in nomes_base & alterados:
            i["excluido"] = True; i["atualizadoEm"] = agora; removidos += 1
    vistas = {}
    for f in e.get("faltas",[]):
        if f.get("excluido"): continue
        chave = sem_acento(f.get("nome") or "")
        if chave in vistas:
            sai = max(vistas[chave], f, key=lambda x:x.get("atualizadoEm",0))
            vistas[chave] = min(vistas[chave], f, key=lambda x:x.get("atualizadoEm",0))
            sai["excluido"] = True; sai["atualizadoEm"] = agora; removidos += 1
        else: vistas[chave] = f
    removidos += reconciliar_faltas_estoque(e)
    return removidos
def ler():
    c = config()
    if c:
        req = urllib.request.Request(c["endpoint"] + "/estado",
            headers={"Authorization": "Bearer " + c["token"], "User-Agent": "AnotaAiMuse/1.4 (Muse CLI)"})
        with urllib.request.urlopen(req, timeout=20) as r: e = json.loads(r.read() or b"{}")
    elif os.path.exists(LOCAL): e = json.load(open(LOCAL))
    else: return {"versao":1,"atualizadoEm":0,"limiteCentavos":30000,"itens":[],"historico":[],"referencias":{}}
    mudados = deduplicar(e)
    mudados = garantir_marcas_base(e) or mudados
    mudados = garantir_tipos(e) or mudados
    mudados = garantir_descontos(e) or mudados
    mudados = garantir_marcas_notas(e) or mudados
    mudados = garantir_tamanhos(e) or mudados
    mudados = garantir_papel_rolos(e) or mudados
    if mudados: gravar(e)
    return e
def _proteger_completar(estado, remoto):
    """Uniao do completar do QR: desconto discriminado, codigo/descricao
    da nota, marca, chaveHash e trava que ja estao no servidor nunca sao
    apagados por uma gravacao baseada em leitura antiga (15/12/2026).
    So mexe em compra presente nos dois lados (nao ressuscita excluida)."""
    if not remoto: return estado
    # estoque: versao mais nova por nome vence (lapide da limpeza nao
    # ressuscita por gravacao baseada em leitura antiga)
    def chave_est(i):
        n = sem_acento(i.get("nome", ""))
        return {"atum solido": "atum", "tempero sazon": "tempero"}.get(n, n)
    est_remoto = {chave_est(i): i for i in remoto.get("estoque", [])}
    est_local = {chave_est(i): i for i in estado.get("estoque", [])}
    for chave, ir in est_remoto.items():
        il = est_local.get(chave)
        if il is None:
            estado.setdefault("estoque", []).append(ir)
        else:
            fundido = fundir_item_estoque(il, ir)
            il.clear(); il.update(fundido)
    # diagnosticos enviados pelo app: uniao por id, mais novo vence
    # (lido nao volta a aguardando; envio novo nao some em gravacao
    # baseada em leitura antiga)
    diag = {d.get("id"): d for d in estado.get("diagnosticos", []) if d.get("id")}
    for d in remoto.get("diagnosticos", []):
        if not d.get("id"): continue
        atual = diag.get(d["id"])
        if atual is None or d.get("atualizadoEm", 0) >= atual.get("atualizadoEm", 0):
            diag[d["id"]] = d
    if diag:
        estado["diagnosticos"] = sorted(
            diag.values(), key=lambda d: d.get("data", 0))[-10:]
    # lista/falta: copia nova sem EAN nao apaga o codigo guardado
    for chave_lista in ("itens", "faltas"):
        remotos = {i.get("id"): i for i in remoto.get(chave_lista, [])
                   if i.get("id")}
        locais = {i.get("id"): i for i in estado.get(chave_lista, [])
                  if i.get("id")}
        for id_item, ir in remotos.items():
            il = locais.get(id_item)
            if il is None:
                estado.setdefault(chave_lista, []).append(ir)
            else:
                vencedora, perdedora = (il, ir) if \
                    il.get("atualizadoEm", 0) >= ir.get("atualizadoEm", 0) \
                    else (ir, il)
                for campo in ("codigoBarras", "tamanhoEmbalagem", "sabor"):
                    if not vencedora.get(campo) and perdedora.get(campo):
                        vencedora[campo] = perdedora[campo]
                if vencedora is ir:
                    il.clear(); il.update(ir)
    por_id = {r.get("id"): r for r in remoto.get("historico", [])}
    for r in estado.get("historico", []):
        outra = por_id.get(r.get("id"))
        if not outra: continue
        # lapide de compra manual excluida: versao excluida mais nova
        # vence dos dois lados, nunca ressuscita; QR nunca e excluido
        lapide = (r.get("excluido") and r.get("atualizadoEm", 0) >= outra.get("atualizadoEm", 0)) \
            or (outra.get("excluido") and outra.get("atualizadoEm", 0) >= r.get("atualizadoEm", 0))
        r["excluido"] = bool(lapide and not compra_travada_qr(r)
                             and not compra_travada_qr(outra))
        if compra_travada_qr(outra):
            r["origem"] = "qr"; r["qrConfirmado"] = True
        if not r.get("chaveHash") and outra.get("chaveHash"):
            r["chaveHash"] = outra["chaveHash"]
        if not r.get("descontoCentavos") and outra.get("descontoCentavos") \
                and outra.get("totalCentavos") == r.get("totalCentavos"):
            r["descontoCentavos"] = outra["descontoCentavos"]
            r["subtotalCentavos"] = outra.get("subtotalCentavos", 0)
        for iv in outra.get("itens", []):
            ir = None
            for cand in r.get("itens", []):
                mesmo_codigo = bool(iv.get("codigoNota")) and \
                    iv["codigoNota"] == cand.get("codigoNota")
                mesmo_nome = sem_acento(cand.get("nome", "")) == \
                    sem_acento(iv.get("nome", "")) and \
                    cand.get("qtd", 1) == iv.get("qtd", 1)
                mesmo_item = mesmo_nome and \
                    cand.get("totalCentavos") == iv.get("totalCentavos")
                # reserva: total muda quando o desconto entra
                mesmo_sem_total = mesmo_nome and \
                    sem_acento(cand.get("marca", "") or cand.get("marcaPreferida", "")) == \
                    sem_acento(iv.get("marca", "") or iv.get("marcaPreferida", ""))
                if mesmo_codigo or mesmo_item or mesmo_sem_total:
                    ir = cand; break
            if ir is None: continue
            if iv.get("descontoCentavos") and (not ir.get("descontoCentavos")
                    or iv.get("atualizadoEm", 0) > ir.get("atualizadoEm", 0)):
                ir["descontoCentavos"] = iv["descontoCentavos"]
            for campo in ("codigoNota", "codigoBarras", "descricaoNota", "marca",
                          "marcaPreferida", "unidade", "tamanhoEmbalagem"):
                if not ir.get(campo) and iv.get(campo):
                    ir[campo] = iv[campo]
    return estado
def gravar(estado):
    estado["atualizadoEm"] = int(time.time()*1000); c = config()
    if c:
        try:
            req = urllib.request.Request(c["endpoint"] + "/estado",
                headers={"Authorization": "Bearer " + c["token"],
                         "User-Agent": "AnotaAiMuse/1.4 (Muse CLI)"})
            with urllib.request.urlopen(req, timeout=20) as r:
                _proteger_completar(estado, json.loads(r.read() or b"{}"))
        except Exception:
            pass  # sem leitura do servidor, grava como antes
        req = urllib.request.Request(c["endpoint"] + "/estado", method="PUT",
            data=json.dumps(estado).encode(),
            headers={"Authorization":"Bearer "+c["token"],"Content-Type":"application/json","User-Agent":"AnotaAiMuse/1.4 (Muse CLI)"})
        with urllib.request.urlopen(req, timeout=20) as r: assert r.status < 300
    else:
        json.dump(estado, open(LOCAL,"w"), ensure_ascii=False, indent=1)
def subtotal(i):
    if i.get("porPeso"): return round(i.get("precoKgCentavos",0)*i.get("pesoGramas",0)/1000)
    if i.get("totalCentavos") is not None: return i["totalCentavos"]
    preco = i.get("precoCentavos") or i.get("precoRefCentavos",0)
    return i.get("qtd",1)*preco
# ---------- DESCONTO POR ITEM (cupom discrimina; comparativo pelo pago) ----------
def desconto_item(i):
    """SO o desconto discriminado na nota. Regra da Su: nunca ratear —
    desconto que a nota nao discrimina nao entra no preco de item nenhum."""
    return i.get("descontoCentavos", 0) if i else 0
def desconto_sem_dono(r):
    """Parte do desconto total que a nota nao discriminou: sem dono,
    so no card da compra."""
    discriminado = sum(it.get("descontoCentavos", 0) for it in r.get("itens", []))
    return max(0, r.get("descontoCentavos", 0) - discriminado)
def pago_item(i):
    return max(0, subtotal(i) - desconto_item(i))
def preco_cheio_unit(i):
    preco = i.get("precoCentavos") or 0
    if not preco and i.get("totalCentavos"):
        preco = round(i["totalCentavos"] / max(1, i.get("qtd", 1)))
    return preco
def preco_pago_unit(i):
    """Valor que ela realmente pagou por unidade (ou kg): alimenta a
    oscilacao, o menor preco e o comparativo entre marcas."""
    if not desconto_item(i): return preco_cheio_unit(i)
    if item_por_peso(i):
        peso = peso_gramas_item(i)
        return round(pago_item(i) * 1000 / peso) if peso else preco_cheio_unit(i)
    return round(pago_item(i) / max(1, i.get("qtd", 1)))
def linha_desconto_item(i):
    """Linha propria embaixo do item, igual ao cupom (pedido da Su)."""
    desconto = desconto_item(i)
    if not desconto: return ""
    linha = f"🏷️ Desconto no item − {fmt(desconto)}"
    if item_por_peso(i):
        linha += f" · pagou {fmt(preco_pago_unit(i))}/kg"
    elif max(1, i.get("qtd", 1)) > 1:
        linha += f" · pagou {fmt(preco_pago_unit(i))} cada"
    else:
        linha += f" · pagou {fmt(pago_item(i))}"
    return linha
def garantir_descontos(e):
    """Desconto por item nas compras arquivadas. Na base de 13/12 entram
    os dois do cupom (foto da Su: macarrao -2,00, molho -1,40) com o
    preco cheio de volta. Decisao da Su (15/12/2026): "Desfaz o rateio,
    deixa so o que a nota diz" — o rateio estimado da v1.16 e apagado de
    todos os itens; o restante dos -11,98 volta a ser desconto total sem
    dono. Referencias regravadas pelo preco vigente."""
    mudados = 0
    for r in historico_visivel(e):
        its = r.get("itens", [])
        if r.get("id") == "compra-base-2026-12-13":
            for it in its:
                if it.get("descontoCentavos"): continue
                nome = sem_acento(it.get("nome", ""))
                if nome == "macarrao" and it.get("precoCentavos") == 249:
                    it.update(precoCentavos=299, totalCentavos=1196,
                              descontoCentavos=200); mudados += 1
                elif nome == "molho de tomate" and it.get("precoCentavos") == 145:
                    it.update(precoCentavos=159, totalCentavos=1590,
                              descontoCentavos=140); mudados += 1
        for it in its:
            if it.pop("descontoRateadoCentavos", 0): mudados += 1
    for it in e.get("itens", []):
        if it.pop("descontoRateadoCentavos", 0): mudados += 1
    if mudados:
        for r in sorted(historico_visivel(e), key=lambda r: r.get("data", 0)):
            for it in r.get("itens", []):
                if not item_por_peso(it) and preco_pago_unit(it) > 0:
                    gravar_referencia(e, it["nome"], marca_do_item(it),
                                      preco_pago_unit(it))
    return mudados
# Codigos de barras (EAN) lidos do cupom impresso de novembro/2026 que a
# Su mandou foto (16/12/2026), por codigo interno da nota (codigoNota).
# So EAN com digito verificador valido; milho de pipoca/papel toalha/
# alvejante ficaram fora (leitura da foto nao fechou o verificador).
EAN_NOVEMBRO = {
  "1152205":"7896292333000","3423":"7891107101621","1166616":"7898669840104",
  "79854":"7896894900013","1147765":"7896089011227","1277131":"7891141039454",
  "56688":"7896569405003","1796":"7896051130116","6632":"7891203010056",
  "1276011":"7896003740264","1277196":"7896098902257","1142809":"7896098902226",
  "1142343":"7896098902219","1178653":"7896098904794","674":"7891022639001",
  "1364903":"7891150198807","1203651":"7908782500004","1274805":"7500435259552",
  "59693":"7894904271511","1172427":"7908324403053","1029900":"7891150037397",
  "5260":"7891010560737","1026079":"7896355755596","34633":"7896524726150",
  # dezembro (cupom 13/12): so os que a nota/foto confirmou
  "1217842":"7896024210111","82613":"7896584300079"}
def garantir_marcas_notas(e):
    """Su 16/12/2026: usar os codigos das notas de novembro/dezembro pra
    pegar nome/marca/tamanho certinhos. Preenche SO vazio: (1) regra da
    descricao da nota (Aurora, Itambe, Familiar, Assim, Suprema...);
    (2) mesmo codigoNota em outra compra herda marca/tamanho/EAN;
    (3) EAN do cupom de novembro. Estoque/lista/falta ganham marca/
    tamanho/codigo do historico pelo nome+marca. Nao inventa, nao mexe
    em valor/quantidade/total de compra travada por QR."""
    mudados = 0
    por_codigo = {}
    for r in historico_visivel(e):
        for it in r.get("itens", []):
            nome_nota, marca_nota = item_marca_da_nota(
                it.get("descricaoNota") or it.get("nome", ""))
            if marca_nota and not marca_do_item(it):
                it["marca"] = marca_nota; it["marcaPreferida"] = marca_nota
                mudados += 1
            _nome_cru = sem_acento(it.get("nome", ""))
            _desc_cru = sem_acento(it.get("descricaoNota", ""))
            if nome_nota and _nome_cru != sem_acento(nome_nota) \
                    and (_nome_cru == _desc_cru or _desc_cru.startswith(_nome_cru)
                         or _nome_cru.startswith(_desc_cru)):
                it["nome"] = nome_nota; mudados += 1
            cod = str(it.get("codigoNota") or "")
            if cod and not it.get("codigoBarras") and cod in EAN_NOVEMBRO:
                it["codigoBarras"] = EAN_NOVEMBRO[cod]; mudados += 1
            if cod:
                fonte = por_codigo.setdefault(cod, {})
                for campo in ("marca", "tamanhoEmbalagem", "codigoBarras"):
                    valor = marca_do_item(it) if campo == "marca" else it.get(campo)
                    if valor and not fonte.get(campo): fonte[campo] = valor
    for r in historico_visivel(e):
        for it in r.get("itens", []):
            fonte = por_codigo.get(str(it.get("codigoNota") or ""), {})
            if fonte.get("marca") and not marca_do_item(it):
                it["marca"] = fonte["marca"]
                it["marcaPreferida"] = fonte["marca"]; mudados += 1
            for campo in ("tamanhoEmbalagem", "codigoBarras"):
                if fonte.get(campo) and not it.get(campo):
                    it[campo] = fonte[campo]; mudados += 1
    # estoque/lista/falta: marca/tamanho/codigo pelo historico
    por_nome_marca = {}
    for r in sorted(historico_visivel(e), key=lambda x: x.get("data", 0)):
        for it in r.get("itens", []):
            chave = (sem_acento(nome_exibicao(it)), sem_acento(marca_exibicao(it)))
            fonte = por_nome_marca.setdefault(chave, {})
            for campo in ("tamanhoEmbalagem", "codigoBarras", "codigoNota"):
                if it.get(campo): fonte[campo] = it[campo]
            if marca_exibicao(it): fonte["marca"] = marca_exibicao(it)
    for arr in (e.get("itens", []), e.get("faltas", []), e.get("estoque", [])):
        for i in arr:
            if i.get("excluido"): continue
            marca_i = marca_preferida(i) or marca_do_item(i)
            fonte = por_nome_marca.get(
                (sem_acento(i.get("nome", "")), sem_acento(marca_i))) or \
                por_nome_marca.get((sem_acento(i.get("nome", "")), ""), {})
            if fonte.get("marca") and not marca_i:
                i["marcaPreferida"] = fonte["marca"]; mudados += 1
            for campo in ("tamanhoEmbalagem", "codigoBarras", "codigoNota"):
                if fonte.get(campo) and not i.get(campo):
                    i[campo] = fonte[campo]; mudados += 1
    return mudados

def eh_papel_higienico(nome):
    return sem_acento(nome or "") == "papel higienico"
def eh_papel_toalha(nome):
    return sem_acento(nome or "") == "papel toalha"
def rolos_por_pacote(i):
    """Rolos no pacote fechado: campo gravado ou tamanho c/12, 2 rolos."""
    if not i: return 0
    if i.get("unidadesPorPacote"): return int(i["unidadesPorPacote"])
    t = tamanho_item(i)
    return t[1] if t[0] in ("un", "rolo") and (t[1] >= 4 or eh_papel_toalha(i.get("nome"))) else 0
def minimo_padrao(meta):
    """Minimo padrao (alerta acabando): ~1/4 da meta, editavel.
    Meta 1 -> 0 (so zero); meta 2 -> 1 (papel toalha); 12 -> 3."""
    return 0 if meta <= 1 else max(1, -(-meta // 4))
def minimo_estoque(i):
    if not i: return 0
    return max(0, i["minimo"]) if "minimo" in i else minimo_padrao(i.get("meta", 0))
def abaixo_minimo(i):
    if not i or i.get("meta", 0) <= 0: return False
    if tem_total_estoque(i) == 0 and peso_total_estoque(i) > 0: return False
    return tem_total_estoque(i) <= minimo_estoque(i)
def comprar_para_meta(i):
    """Completar a meta pra lista; rolos em pacotes fechados."""
    faltam = precisa_comprar(i) if i else 0
    if faltam <= 0: return 0
    if i.get("unidadeEstoque") == "rolos":
        return max(1, -(-faltam // (rolos_por_pacote(i) or 12)))
    return faltam
def garantir_papel_rolos(e):
    """Papeis em rolos + minimo + auditoria 16/12/2026. Espelha Estado."""
    mudados = 0; agora = int(time.time()*1000)
    for i in e.get("estoque", []):
        if i.get("excluido"): continue
        hig, toa = eh_papel_higienico(i.get("nome")), eh_papel_toalha(i.get("nome"))
        if (hig or toa) and i.get("unidadeEstoque") != "rolos":
            pacote = rolos_por_pacote(i) or (12 if hig else 2)
            i["unidadeEstoque"] = "rolos"; i["unidadesPorPacote"] = pacote
            if hig:
                for v in variantes_estoque(i):
                    if not v.get("excluido") and 0 < v.get("tem", 0) <= 4:
                        v["tem"] *= pacote; v["atualizadoEm"] = agora
                if 0 < i.get("meta", 0) <= 4: i["meta"] *= pacote
                if not i.get("meta"): i["meta"] = pacote
            else:  # toalha: tem ja e rolo (2); meta 1 pacote = 2 rolos
                if i.get("meta", 0) <= 1: i["meta"] = pacote
                i.setdefault("minimo", 1)
            _sincronizar_tem(i); i["atualizadoEm"] = agora; mudados += 1
        if i.get("meta", 0) > 0 and "minimo" not in i:
            i["minimo"] = minimo_padrao(i["meta"]); i["atualizadoEm"] = agora; mudados += 1
        if i.get("meta", 0) > 0 and i.get("minimo", 0) > i["meta"]:
            i["minimo"] = i["meta"]; i["atualizadoEm"] = agora; mudados += 1
    mudados += garantir_auditoria_estoque(e)
    mudados += garantir_organizacao(e)
    return mudados
def garantir_organizacao(e):
    """Reorganizacao v2 (Su 17/12/2026: remendo em cima de remendo):
    nome canonico unico lista/estoque/falta, meta/minimo coerentes,
    variante zerada nao polui quando outra tem, EAN da marca certa.
    Nao inventa quantidade: so arruma o que ja existe. Espelha Estado."""
    mudados=0; agora=int(time.time()*1000)
    canon={"atum solido":"Atum","tempero sazon":"Tempero","requeijao cremoso":"Requeijão",
      "tang limao":"Suco em pó","suco de guarana":"Suco em pó",
      "suco baunilha e limao":"Suco em pó","suco de maracuja":"Suco em pó",
      "suco de uva":"Suco em pó","suco tang limao":"Suco em pó",
      "suco tang guarana":"Suco em pó","suco tang uva":"Suco em pó"}
    # lapide nao guarda quantidade (senao ressurreicao soma/infla:
    # tempero 2 + lapide 10 = 12); sabores do suco sao a excecao,
    # a restauracao deles le o tem da lapide
    sabores_lapide={"suco baunilha e limao","suco de maracuja",
      "suco tang limao","suco tang guarana","suco tang uva"}
    for i in e.get("estoque",[]):
        if not i.get("excluido"): continue
        if sem_acento(i.get("nome","")) in sabores_lapide: continue
        for v in variantes_estoque(i):
            if v.get("tem",0):
                v["tem"]=0; v["atualizadoEm"]=agora; mudados+=1
        if i.get("tem",0): i["tem"]=0; mudados+=1
    for chave in ("itens","faltas","estoque"):
        for i in e.get(chave,[]):
            if i.get("excluido"): continue
            n=sem_acento(i.get("nome",""))
            if n in canon:
                sabor=sabor_suco_em_po(i.get("nome",""))
                i["nome"]=canon[n]
                if sabor: i["sabor"]=sabor
                i["atualizadoEm"]=agora; mudados+=1
    for i in e.get("estoque",[]):
        if i.get("excluido"): continue
        n=sem_acento(i.get("nome",""))
        if n=="cafe" and i.get("meta",0)<=0:
            i["meta"]=1; i["minimo"]=0; i["atualizadoEm"]=agora; mudados+=1
        if n=="sabonete" and i.get("meta",0)<6:
            i["meta"]=6; i["minimo"]=max(1,i.get("minimo",0))
            i["atualizadoEm"]=agora; mudados+=1
        if n=="papel toalha" and i.get("minimo",0)<1:
            i["minimo"]=1; i["atualizadoEm"]=agora; mudados+=1
        if n=="molho de tomate" and i.get("minimo",0)<minimo_padrao(i.get("meta",0)):
            i["minimo"]=minimo_padrao(i.get("meta",0))
            i["atualizadoEm"]=agora; mudados+=1
        vs=[v for v in variantes_estoque(i) if not v.get("excluido")]
        if any(v.get("tem",0)>0 for v in vs):
            for v in vs:
                if v.get("tem",0)<=0 and not v.get("sabor"):
                    v["excluido"]=True; v["atualizadoEm"]=agora; mudados+=1
            _sincronizar_tem(i)
    # EAN tem que ser da marca do item (cafe Melitta c/ EAN Caboclo)
    ean_marca={}
    for i in e.get("estoque",[]):
        for v in variantes_estoque(i):
            if v.get("codigoBarras"):
                ean_marca[(sem_acento(i.get("nome","")),
                    sem_acento(marca_padrao(v.get("marca",""))),
                    sem_acento(v.get("sabor","")))]=v["codigoBarras"]
    for chave in ("itens","faltas"):
        for i in e.get(chave,[]):
            if i.get("excluido"): continue
            certo=ean_marca.get((sem_acento(i.get("nome","")),
                sem_acento(marca_preferida(i)),sem_acento(i.get("sabor","")))) \
                or (ean_marca.get((sem_acento(i.get("nome","")),
                sem_acento(marca_preferida(i)),"")) if not i.get("sabor") else None)
            if certo and i.get("codigoBarras")!=certo:
                i["codigoBarras"]=certo; i["atualizadoEm"]=agora; mudados+=1
    for r in e.get("historico",[]):
        for campo in ("mercado","local"):
            if sem_acento(r.get(campo,""))=="ulisses alves domingues e cia" \
               and r.get(campo)!="Ulisses Alves Domingues E Cia":
                r[campo]="Ulisses Alves Domingues E Cia"; mudados+=1
    # duplicado de nome canonico (Atum x Atum solido): junta sem dobrar
    vistos={}
    for i in e.get("estoque",[]):
        if i.get("excluido"): continue
        chave=sem_acento(i.get("nome",""))
        if chave not in vistos: vistos[chave]=i; continue
        alvo=vistos[chave]
        for v in variantes_estoque(i):
            if v.get("excluido"): continue
            dest=next((w for w in variantes_estoque(alvo)
                if not w.get("excluido")
                and sem_acento(marca_padrao(w.get("marca","")))==sem_acento(marca_padrao(v.get("marca","")))
                and sem_acento(w.get("sabor",""))==sem_acento(v.get("sabor",""))),None)
            if dest is None:
                variantes_estoque(alvo).append(dict(v))
            else:
                dest["tem"]=max(dest.get("tem",0),v.get("tem",0))
                if v.get("codigoBarras") and not dest.get("codigoBarras"):
                    dest["codigoBarras"]=v["codigoBarras"]
                dest["atualizadoEm"]=agora
        if not marca_preferida(alvo) and marca_preferida(i):
            alvo["marcaPreferida"]=marca_preferida(i)
        alvo["meta"]=max(alvo.get("meta",0),i.get("meta",0))
        alvo["minimo"]=max(alvo.get("minimo",0),i.get("minimo",0))
        _sincronizar_tem(alvo); alvo["atualizadoEm"]=agora
        i["excluido"]=True; i["tem"]=0; i["atualizadoEm"]=agora; mudados+=1
    # lista/falta: duplicado canonico junta sem dobrar (sabor separa)
    for chave_arr in ("itens","faltas"):
        vistos={}
        for i in e.get(chave_arr,[]):
            if i.get("excluido"): continue
            chave=(sem_acento(i.get("nome","")),sem_acento(i.get("sabor","")),
                   sem_acento(marca_preferida(i)))
            if chave not in vistos: vistos[chave]=i; continue
            alvo=vistos[chave]
            alvo["qtd"]=max(alvo.get("qtd",1),i.get("qtd",1))
            if not alvo.get("codigoBarras") and i.get("codigoBarras"):
                alvo["codigoBarras"]=i["codigoBarras"]
            alvo["atualizadoEm"]=agora
            i["excluido"]=True; i["atualizadoEm"]=agora; mudados+=1
    return mudados


def _tam_compativel(a, b):
    x = "".join(c for c in sem_acento(a or "") if c.isdigit())
    y = "".join(c for c in sem_acento(b or "") if c.isdigit())
    return not x or not y or x == y
def garantir_auditoria_estoque(e):
    """Su 16/12/2026: suco em po colapsado restaura sabores das
    lapides UMA vez; EAN/tamanho da nota chega no estoque/lista;
    nomes da lista = nome do estoque. Espelha Estado."""
    mudados = 0; agora = int(time.time()*1000)
    # marca editada ficou no item e a variante unica sem marca
    # (papel toalha Kitchen, Su 16/12/2026): marca+EAN vao pra ela
    for i in e.get("estoque", []):
        if i.get("excluido") or not marca_preferida(i): continue
        vs = [v for v in variantes_estoque(i) if not v.get("excluido")]
        # variante sem marca + variante da marca preferida = mesmo
        # estoque identificado depois: junta sem dobrar (max)
        sem = [v for v in vs if not marca_padrao(v.get("marca", ""))]
        com = [v for v in vs if sem_acento(marca_padrao(v.get("marca", "")))
               == sem_acento(marca_preferida(i))]
        if sem and com:
            com[0]["tem"] = max(com[0].get("tem", 0),
                                max(v.get("tem", 0) for v in sem))
            for v in sem:
                v["excluido"] = True; v["tem"] = 0; v["atualizadoEm"] = agora
            if not com[0].get("codigoBarras") and i.get("codigoBarras"):
                com[0]["codigoBarras"] = i["codigoBarras"]
            com[0]["atualizadoEm"] = agora
            _sincronizar_tem(i); i["atualizadoEm"] = agora; mudados += 1
            continue
        if len(vs) == 1 and not marca_padrao(vs[0].get("marca", "")):
            vs[0]["marca"] = marca_preferida(i)
            if not vs[0].get("codigoBarras") and i.get("codigoBarras"):
                vs[0]["codigoBarras"] = i["codigoBarras"]
            vs[0]["atualizadoEm"] = agora; i["atualizadoEm"] = agora
            mudados += 1
    # nome cru da base de EAN junta no item existente como variante
    for i in e.get("estoque", []):
        if i.get("excluido"): continue
        limpo = nome_produto_limpo(i.get("nome", ""), marca_preferida(i))
        if not limpo or sem_acento(limpo) == sem_acento(i.get("nome", "")):
            continue
        alvo = achar_estoque(e, limpo)
        if alvo is None or alvo is i:
            i["nome"] = limpo; i["atualizadoEm"] = agora; mudados += 1
            continue
        for v in variantes_estoque(i):
            if v.get("excluido"): continue
            marca_v = marca_padrao(v.get("marca", "")) or marca_preferida(i)
            sabor_v = v.get("sabor", "") or sabor_suco_em_po(i.get("nome", ""))
            dest = next((w for w in variantes_estoque(alvo)
                         if not w.get("excluido")
                         and sem_acento(marca_padrao(w.get("marca", ""))) == sem_acento(marca_v)
                         and sem_acento(w.get("sabor", "")) == sem_acento(sabor_v)), None)
            if dest is None:
                dest = {"marca": marca_v, "tem": 0, "excluido": False}
                variantes_estoque(alvo).append(dest)
            # duplicado de nome (requeijao cremoso, tempero sazon):
            # e o MESMO estoque com outro nome, nunca dois estoques
            # somando (tempero inflou 2 -> 12 em 17/12/2026): vale o
            # maior, sem dobrar
            dest["tem"] = max(dest.get("tem", 0), v.get("tem", 0))
            if sabor_v: dest["sabor"] = sabor_v
            ean_v = v.get("codigoBarras") or i.get("codigoBarras", "")
            if ean_v and not dest.get("codigoBarras"): dest["codigoBarras"] = ean_v
            tam_v = v.get("tamanhoEmbalagem") or i.get("tamanhoEmbalagem", "")
            if tam_v and not dest.get("tamanhoEmbalagem"):
                dest["tamanhoEmbalagem"] = tam_v
            dest["atualizadoEm"] = agora
        _sincronizar_tem(alvo); alvo["atualizadoEm"] = agora
        i["excluido"] = True; i["tem"] = 0; i["atualizadoEm"] = agora
        mudados += 1
    suco = achar_estoque(e, "Suco em pó")
    # sem depender da flag: sabor que SUMIU das variantes e colapso
    # (usado ate zerar/excluido continua na lista); restaura da lapide
    if suco is not None:
        for nome_lap, marca, sabor in (
                ("Suco baunilha e limão", "Mid", "baunilha e limão"),
                ("Suco de maracujá", "Mid", "maracujá"),
                ("Suco Tang limão", "Tang", "limão"),
                ("Suco Tang guaraná", "Tang", "guaraná"),
                ("Suco Tang uva", "Tang", "uva")):
            if any(sem_acento(v.get("sabor", "")) == sem_acento(sabor)
                   for v in variantes_estoque(suco)): continue
            qtd = max([tem_total_estoque(x) for x in e.get("estoque", [])
                       if x.get("excluido") and sem_acento(x["nome"]) == sem_acento(nome_lap)] or [0])
            if qtd:
                variantes_estoque(suco).append(
                    {"marca": marca, "sabor": sabor, "tem": qtd,
                     "excluido": False, "atualizadoEm": agora}); mudados += 1
        for v in variantes_estoque(suco):
            if not v.get("excluido") and not v.get("sabor") and len(variantes_estoque(suco)) > 2:
                v["excluido"] = True; v["tem"] = 0; v["atualizadoEm"] = agora; mudados += 1
        suco["saboresRestaurados"] = True; _sincronizar_tem(suco)
        suco["atualizadoEm"] = agora
    fonte = {}
    canon_fonte = {"macarrao": "macarrao parafuso", "oleo": "oleo de soja",
                   "acucar": "acucar refinado", "fuba": "fuba mimoso",
                   "atum solido": "atum", "tempero sazon": "tempero"}
    for r in sorted(historico_visivel(e), key=lambda x: x.get("data", 0)):
        for it in r.get("itens", []):
            nome_f = sem_acento(it.get("nome", ""))
            nome_f = canon_fonte.get(nome_f, nome_f)
            chave = (nome_f, sem_acento(marca_do_item(it)))
            f = fonte.setdefault(chave, ["", "", ""])
            if it.get("codigoBarras"):
                f[0] = it["codigoBarras"]
                f[1] = it.get("tamanhoEmbalagem", "")  # tamanho DAQUELE ean
            if it.get("tamanhoEmbalagem"): f[2] = it["tamanhoEmbalagem"]
    canon = {"oleo": "Óleo de soja", "sazon nordeste": "Tempero Sazón",
             "acucar": "Açúcar refinado", "macarrao": "Macarrão parafuso",
             "fuba": "Fubá mimoso"}
    for it in e.get("itens", []):
        if it.get("excluido"): continue
        n = sem_acento(it.get("nome", ""))
        if n in canon and achar_estoque(e, canon[n]) is not None:
            it["nome"] = canon[n]; it["atualizadoEm"] = agora; mudados += 1
        if n == "atum" and not marca_preferida(it):
            est = achar_estoque(e, "Atum sólido")
            if est is not None and marca_preferida(est):
                it["marcaPreferida"] = it["marca"] = marca_preferida(est)
                it["atualizadoEm"] = agora; mudados += 1
        f = fonte.get((sem_acento(it.get("nome", "")), sem_acento(marca_preferida(it))))
        if f and f[2] and it.get("tamanhoEmbalagem") != f[2]:
            it["tamanhoEmbalagem"] = f[2]; it["atualizadoEm"] = agora; mudados += 1
        if f and f[0] and it.get("codigoBarras") == f[0] and \
                not _tam_compativel(it.get("tamanhoEmbalagem"), f[1]):
            it["codigoBarras"] = ""; it["atualizadoEm"] = agora; mudados += 1
        if f and f[0] and not it.get("codigoBarras") and \
                _tam_compativel(it.get("tamanhoEmbalagem"), f[1]):
            it["codigoBarras"] = f[0]; it["atualizadoEm"] = agora; mudados += 1
    for i in e.get("estoque", []):
        if i.get("excluido"): continue
        f = fonte.get((sem_acento(i["nome"]), sem_acento(marca_preferida(i))))
        if f is None:
            for (nome_f, marca_f), cand in fonte.items():
                if marca_f == sem_acento(marca_preferida(i)) and \
                        sem_acento(i["nome"]).startswith(nome_f + " "):
                    f = cand; break
        if f and f[0] and not i.get("codigoBarras") and \
                _tam_compativel(i.get("tamanhoEmbalagem"), f[1]):
            i["codigoBarras"] = f[0]; i["atualizadoEm"] = agora; mudados += 1
        if f and f[2] and not i.get("tamanhoEmbalagem") and i.get("unidadeEstoque") != "rolos":
            i["tamanhoEmbalagem"] = f[2]; i["atualizadoEm"] = agora; mudados += 1
        # EAN embaixo da SUA marca (print do molho da Su)
        for v in variantes_estoque(i):
            if v.get("excluido"): continue
            fv = fonte.get((sem_acento(i["nome"]),
                            sem_acento(marca_padrao(v.get("marca", "")))))
            tam_v = v.get("tamanhoEmbalagem") or i.get("tamanhoEmbalagem")
            if fv and fv[0] and not v.get("codigoBarras") and \
                    _tam_compativel(tam_v, fv[1]):
                v["codigoBarras"] = fv[0]
                if fv[1] and not v.get("tamanhoEmbalagem"):
                    v["tamanhoEmbalagem"] = fv[1]
                v["atualizadoEm"] = agora; mudados += 1
            elif not v.get("codigoBarras") and i.get("codigoBarras") and \
                    sem_acento(marca_padrao(v.get("marca", ""))) == \
                    sem_acento(marca_preferida(i)) and \
                    _tam_compativel(tam_v, f[1] if f else ""):
                v["codigoBarras"] = i["codigoBarras"]
                v["atualizadoEm"] = agora; mudados += 1
        if f and f[0] and i.get("codigoBarras") == f[0] and \
                not _tam_compativel(i.get("tamanhoEmbalagem"), f[1]):
            i["codigoBarras"] = ""; i["atualizadoEm"] = agora; mudados += 1
    # EAN sincroniza estoque -> lista/falta mesmo item+marca
    ean_item_marca, ean_unico = {}, {}
    for i in e.get("estoque", []):
        if i.get("excluido"): continue
        com_ean = []
        for v in variantes_estoque(i):
            if v.get("excluido"): continue
            ean_v = re.sub(r"\D", "", v.get("codigoBarras", "") or "")
            if not ean_v: continue
            com_ean.append(ean_v)
            ean_item_marca[(sem_acento(i["nome"]),
                            sem_acento(marca_padrao(v.get("marca", ""))))] = ean_v
        if len(com_ean) == 1:
            ean_unico[sem_acento(i["nome"])] = com_ean[0]
    for chave_lista in ("itens", "faltas"):
        for it in e.get(chave_lista, []):
            if it.get("excluido") or it.get("codigoBarras"): continue
            ean_novo = ean_item_marca.get(
                (sem_acento(it.get("nome", "")),
                 sem_acento(marca_preferida(it))))
            if not ean_novo and not marca_preferida(it):
                ean_novo = ean_unico.get(sem_acento(it.get("nome", "")))
            if ean_novo:
                it["codigoBarras"] = ean_novo
                it["atualizadoEm"] = agora; mudados += 1
    return mudados
def rotulo_estoque(i):
    tem, meta = tem_total_estoque(i), i.get("meta", 0)
    minimo, faltam = minimo_estoque(i), precisa_comprar(i)
    rolos = i.get("unidadeEstoque") == "rolos"
    base = f"{tem} rolo{'s' if tem != 1 else ''}" if rolos else f"tem {tem}"
    if meta <= 0: return base
    if faltam <= 0: return base + f" · meta {meta}{' rolos' if rolos else ''} ✓"
    if abaixo_minimo(i):
        comprar = comprar_para_meta(i)
        return (base + f" · ⚠️ mínimo {minimo} · comprar {comprar}"
                + (f" pacote{'s' if comprar != 1 else ''}" if rolos else "")
                + f" (meta {meta}{' rolos' if rolos else ''})")
    return (base + f" · meta {meta}{' rolos' if rolos else ''}"
            + f" · faltam {faltam}"
            + (f" rolo{'s' if faltam != 1 else ''}" if rolos else "")
            + " pra meta")

def garantir_tamanhos(e):
    """Tamanho da embalagem que a descricao da nota ja dizia, gravado
    no item + referencias por item+marca+tamanho (Su 16/12/2026).
    Idempotente; nao inventa onde a nota nao diz."""
    mudados = 0
    for r in historico_visivel(e):
        for it in r.get("itens", []):
            if it.get("tamanhoEmbalagem"): continue
            t = tamanho_item(it)
            if t[0]:
                it["tamanhoEmbalagem"] = t[2]; mudados += 1
    if mudados:
        for r in sorted(historico_visivel(e), key=lambda r: r.get("data", 0)):
            for it in r.get("itens", []):
                if not item_por_peso(it) and preco_pago_unit(it) > 0:
                    gravar_referencia(e, nome_exibicao(it), marca_exibicao(it),
                                      preco_pago_unit(it), tamanho_item(it)[3])
    return mudados
CATS = [("Limpeza e higiene", r"\b(detergente|sabao|amaciante|papel|sabonete|pasta de dente|desinfetante|alvejante|esponja|shampoo|condicionador|bloco sanitario)\b"),
        ("Frios", r"\b(queijo|mussarela|presunto|manteiga|margarina|requeijao|iogurte|creme de leite|leite condensado|leite|ovo|ovos|frango|carne|peixe|linguica|salsicha|bacon)\b"),
        # mercearia antes do hortifruti: suco de limao/molho de tomate sao mercearia
        ("Mercearia", r"\b(arroz|feijao|macarrao|cafe|acucar|oleo|farinha|fuba|molho|suco|tang|atum|maionese|sazon|tempero|sal|vinagre|bolacha|biscoito|pao|batata palha|pipoca)\b"),
        ("Hortifruti", r"\b(banana|maca|laranja|limao|tomate|cebola|alho|cheiro verde|batata|cenoura|alface|couve|fruta|verdura|mamao|abacaxi|melancia)\b")]
CATEGORIAS = ["Hortifruti", "Frios", "Mercearia", "Limpeza e higiene", "Outros"]

EMOJIS_ITEM = [("papel higienico","🧻"),("papel toalha","🧻"),("pasta de dente","🪥"),
  ("bloco sanitario","🚽"),("sabao em po","🫧"),("sabonete","🧼"),("detergente","🧴"),
  ("amaciante","🧴"),("desinfetante","🧴"),("shampoo","🧴"),("condicionador","🧴"),
  ("esponja","🧽"),("atum","🐟"),("peixe","🐟"),("sardinha","🐟"),("arroz","🍚"),
  ("feijao","🫘"),("macarrao","🍝"),("molho de tomate","🍅"),("cafe","☕"),
  ("acucar","🥄"),("bala","🍬"),("oleo composto","🫒"),("azeite","🫒"),("oleo","🌻"),("fuba","🌽"),("farinha","🌾"),
  ("milho","🌽"),("pipoca","🍿"),("leite condensado","🥫"),("creme de leite","🥛"),
  ("leite","🥛"),("pao","🍞"),("queijo","🧀"),("requeijao","🧀"),("margarina","🧈"),
  ("manteiga","🧈"),("maionese","🫙"),("sazon","🧂"),("tempero","🧂"),("sal","🧂"),
  ("vinagre","🍶"),("suco","🧃"),("tang","🧃"),("batata palha","🍟"),("cenoura","🥕"),
  ("batata","🥔"),("cebola","🧅"),("alho","🧄"),("tomate","🍅"),("banana","🍌"),
  ("maca","🍎"),("laranja","🍊"),("limao","🍋"),("mamao","🍈"),("abacaxi","🍍"),
  ("melancia","🍉"),("cheiro verde","🌿"),("alface","🥬"),("couve","🥬"),("bolacha","🍪"),("biscoito","🍪"),
  ("chocolate","🍫"),("ovo","🥚"),("frango","🍗"),("carne","🥩"),("presunto","🍖"),
  ("bacon","🥓"),("linguica","🍖"),("salsicha","🍖"),("iogurte","🥛")]
def emoji_item(nome, categoria=""):
    n = " " + sem_acento(nome or "") + " "
    for chave, emoji in EMOJIS_ITEM:
        if f" {chave} " in n: return emoji
    return {"Hortifruti":"🥬","Frios":"🧀","Limpeza e higiene":"🧼",
            "Mercearia":"🛒"}.get(categoria, "📦")
def ordem_categoria(cat):
    return CATEGORIAS.index(cat) if cat in CATEGORIAS else len(CATEGORIAS)
def garantir_categorias(e):
    """Estoque e falta com a categoria da lista mensal (ou sugerida)."""
    mudados = 0
    for arr in (e.get("estoque", []), e.get("faltas", [])):
        for i in arr:
            if i.get("excluido"): continue
            da_lista = next((x for x in e.get("itens", []) if not x.get("excluido")
                             and sem_acento(x["nome"]) == sem_acento(i["nome"])), None)
            certa = da_lista.get("categoria", "Outros") if da_lista else categoria(i["nome"])
            if i.get("categoria") != certa:
                i["categoria"] = certa; mudados += 1
    return mudados
def categoria(nome):
    n = sem_acento(nome)
    for cat, padrao in CATS:
        if re.search(padrao, n): return cat
    return "Outros"
NUM = {"um":1,"uma":1,"dois":2,"duas":2,"tres":3,"quatro":4,"cinco":5,"seis":6,"sete":7,"oito":8,"nove":9,"dez":10}
def interpretar(texto):
    s = sem_acento(texto).strip().strip(",.;")
    s = re.sub(r"^(muse|muze)[,\s]+", "", s)
    m = re.match(r"^(\d+)\s+(?:pacotes?|caixas?|unidades?|latas?|garrafas?|sacos?)?\s*(?:de\s+)?(.+)$", s)
    if m: return int(m.group(1)), m.group(2).strip()
    partes = s.split(" ", 1)
    if partes[0] in NUM and len(partes) > 1:
        resto = re.sub(r"^(pacotes?|caixas?|unidades?|latas?|garrafas?|sacos?)\s+(de\s+)?", "", partes[1])
        return NUM[partes[0]], resto.strip()
    return 1, s
def local_do_registro(r):
    return (r.get("local") or r.get("mercado") or "").strip()
def locais_sugeridos(e):
    out, vistos = [], set()
    for x in list(e.get("locaisUsados", [])) + [local_do_registro(r) for r in reversed(historico_visivel(e))]:
        x = (x or "").strip()
        if x and sem_acento(x) not in vistos:
            vistos.add(sem_acento(x)); out.append(x)
    return out
def definir_local(e, nome):
    nome = (nome or "").strip()
    e["localCompra"] = nome; e["localCompraEm"] = int(time.time()*1000)
    if nome:
        usados = [nome] + [x for x in e.get("locaisUsados", [])
                           if x and sem_acento(x) != sem_acento(nome)]
        e["locaisUsados"] = usados[:8]
    return nome
def gasto_por_local(e, ano_mes=None):
    """{local: (totalCentavos, compras)} no mes AAAA-MM ou em tudo (None)."""
    grupos = {}
    for r in historico_visivel(e):
        if ano_mes and time.strftime("%Y-%m", time.localtime(r["data"]/1000)) != ano_mes: continue
        local = local_do_registro(r) or "Sem local"
        total, n = grupos.get(local, (0, 0))
        grupos[local] = (total + r.get("totalCentavos", 0), n + 1)
    return dict(sorted(grupos.items(), key=lambda kv: -kv[1][0]))
def cmd_local(args):
    e = ler()
    if args:
        nome = " ".join(args).strip()
        if sem_acento(nome) in ("limpar", "nenhum", "sem local"):
            definir_local(e, ""); gravar(e); print("Local da compra limpo."); return
        definir_local(e, nome); gravar(e)
        print(f"📍 Local da compra definido: {nome} (sincronizado, aparece no app)")
        return
    atual = (e.get("localCompra") or "").strip()
    print(f"📍 Local da compra atual: {atual}" if atual else "Local da compra ainda nao definido.")
    sug = locais_sugeridos(e)
    if sug: print("Locais ja usados:", ", ".join(sug))
def apelido_local(e, local):
    """Nome curto do local: apelido definido ou primeiro nome (nunca cortado)."""
    nome = (local or "").strip()
    if not nome: return nome
    a = (e.get("apelidosLocais") or {}).get(sem_acento(nome), "").strip()
    return a or nome.split()[0]
def definir_apelido_local(e, local, apelido):
    nome = (local or "").strip()
    if not nome: return ""
    ap = e.setdefault("apelidosLocais", {})
    ap[sem_acento(nome)] = (apelido or "").strip()
    return apelido_local(e, nome)
def cmd_apelido(args):
    if len(args) < 1: print('uso: apelido "local completo" "nome curto"'); return
    e = ler(); local = args[0]; apelido = " ".join(args[1:])
    curto = definir_apelido_local(e, local, apelido); gravar(e)
    print(f"📍 {local} aparece como: {curto}")
def cmd_gasto_local(args):
    e = ler(); local = None; ano_mes = time.strftime("%Y-%m")
    for a in args:
        if re.fullmatch(r"\d{4}-\d{2}", a): ano_mes = a
        elif sem_acento(a) == "tudo": ano_mes = None
        else: local = a if local is None else local + " " + a
    grupos = gasto_por_local(e, ano_mes)
    periodo = f"em {ano_mes}" if ano_mes else "em todo o historico"
    if local:
        achou = next(((k, v) for k, v in grupos.items()
                      if sem_acento(k) == sem_acento(local) or sem_acento(local) in sem_acento(k)), None)
        if achou:
            print(f"📍 {achou[0]}: {fmt(achou[1][0])} {periodo} ({achou[1][1]} compra(s))")
        else:
            print(f"Nenhuma compra no {local} {periodo}.")
            if grupos: print("Locais com gasto no periodo:", ", ".join(grupos))
        return
    if not grupos: print(f"Nenhuma compra fechada {periodo}."); return
    print(f"Gasto por local {periodo}:")
    for nome, (total, n) in grupos.items():
        print(f"📍 {nome}: {fmt(total)} ({n} compra(s))")
def cmd_listar():
    e = ler(); itens = [i for i in e["itens"] if not i.get("excluido")]
    for i in itens:
        marca = {"peguei":"✓","faltante":"→"}.get(i.get("status"),"○")
        print(f"{marca} {i['qtd']}× {rotulo_item(i)} [{i['categoria']}] {fmt(subtotal(i))}"
              + (" (infiltrado)" if i.get("infiltrado") else ""))
    carrinho = sum(subtotal(i) for i in itens if i.get("status")=="peguei")
    previsto = sum(subtotal(i) for i in itens if i.get("status")!="faltante")
    print(f"\nCarrinho: {fmt(carrinho)} | Previsto: {fmt(previsto)} | Limite: {fmt(e.get('limiteCentavos',30000))}")
    atual = (e.get("localCompra") or "").strip()
    print(f"📍 Local da compra: {atual}" if atual else "📍 Local da compra: nao definido")
    print("Fonte:", "Worker Cloudflare isolado" if config() else "arquivo local (sincronizacao aguardando Cloudflare)")
def cmd_adicionar(textos):
    e = ler()
    for texto in textos:
        qtd, nome_bruto = interpretar(texto)
        nome, marca = extrair_marca(nome_bruto)
        existente = next((i for i in e["itens"] if not i.get("excluido")
                          and sem_acento(i["nome"]) == sem_acento(nome)), None)
        if existente:
            existente["qtd"] = qtd; existente["totalCentavos"] = None; existente["status"] = "pendente"
            if marca: existente["marcaPreferida"] = marca
            existente["atualizadoEm"] = int(time.time()*1000)
            print(f"atualizado: {qtd}× {nome_com_marca(existente['nome'], marca_do_item(existente))}")
        else:
            ref = referencia(e, nome, marca)
            e["itens"].append({"id":str(uuid.uuid4()),"nome":nome,"marca":"","marcaPreferida":marca,"categoria":categoria(nome),"qtd":qtd,
                "unidade":"","precoRefCentavos":ref,"precoCentavos":0,"totalCentavos":None,"porPeso":False,
                "pesoGramas":0,"precoKgCentavos":0,"status":"pendente","infiltrado":False,"excluido":False,
                "atualizadoEm":int(time.time()*1000)})
            print(f"adicionado: {qtd}× {nome_com_marca(nome, marca)}")
    gravar(e)
def cmd_remover(textos):
    e = ler()
    for texto in textos:
        alvo = sem_acento(texto.strip())
        achou = False
        for i in e["itens"]:
            if not i.get("excluido") and sem_acento(i["nome"]) == alvo:
                i["excluido"] = True; i["atualizadoEm"] = int(time.time()*1000); achou = True
                print(f"removido: {nome_padrao(i['nome'])}")
        if not achou: print(f"nao encontrado: {texto}")
    gravar(e)

def _faltas(e): return e.setdefault("faltas", [])
def cmd_falta():
    e = ler()
    if garantir_categorias(e): gravar(e)
    faltas = sorted([f for f in _faltas(e) if not f.get("excluido")],
                    key=lambda f: (ordem_categoria(f.get("categoria", "Outros")),
                                   f["nome"].lower()))
    cat_atual = ""
    for f in faltas:
        if f.get("categoria", "Outros") != cat_atual:
            cat_atual = f.get("categoria", "Outros"); print(cat_atual.upper())
        data = time.strftime("%d/%m", time.localtime(f.get("data",0)/1000))
        print(f"  🏠 {f.get('qtd',1)}× {nome_com_marca(f['nome'], marca_preferida(f))}"
              + (" ⚖️ por peso" if f.get("porPeso") else "")
              + f" anotado em {data}")
    if not faltas: print("Nada faltando em casa 🎉")
def cmd_falta_adicionar(textos):
    e = ler()
    for texto in textos:
        qtd, nome_bruto = interpretar(texto)
        nome, marca = extrair_marca(nome_bruto)
        existente = next((f for f in _faltas(e) if not f.get("excluido")
                          and sem_acento(f["nome"]) == sem_acento(nome)), None)
        if existente:
            existente["qtd"] = max(existente.get("qtd",1), qtd)
            existente["automatica"] = False
            existente["atualizadoEm"] = int(time.time()*1000); print(f"ja estava na falta: {nome}")
        else:
            _faltas(e).append({"id":str(uuid.uuid4()),"nome":nome,"marcaPreferida":marca,"categoria":categoria(nome),"qtd":qtd,"porPeso":nome_por_peso(e,nome),"automatica":False,
                "data":int(time.time()*1000),"excluido":False,"atualizadoEm":int(time.time()*1000)})
            print(f"anotado na falta em casa: {qtd}× {nome}")
    gravar(e)
def cmd_falta_jogar(nomes):
    e = ler(); alvos = [sem_acento(n) for n in nomes]; jogadas = 0
    for f in _faltas(e):
        if f.get("excluido"): continue
        if alvos and sem_acento(f["nome"]) not in alvos: continue
        existente = next((i for i in e["itens"] if not i.get("excluido")
                          and i.get("status") != "peguei"
                          and sem_acento(i["nome"]) == sem_acento(f["nome"])), None)
        if existente:
            existente["qtd"] = existente.get("qtd",1) + f.get("qtd",1)
            existente["status"] = "pendente"; existente["totalCentavos"] = None
            existente["atualizadoEm"] = int(time.time()*1000)
            print(f"{nome_padrao(f['nome'])} ja estava na lista: somei a quantidade")
        else:
            ref = referencia(e, f["nome"], marca_preferida(f))
            e["itens"].append({"id":str(uuid.uuid4()),"nome":nome_padrao(f["nome"]),"marca":"","marcaPreferida":marca_preferida(f),"categoria":f.get("categoria",categoria(f["nome"])),
                "qtd":f.get("qtd",1),"unidade":"","precoRefCentavos":ref,"precoCentavos":0,"totalCentavos":None,
                "porPeso":False,"pesoGramas":0,"precoKgCentavos":0,"status":"pendente","infiltrado":False,
                "excluido":False,"atualizadoEm":int(time.time()*1000)})
            print(f"{nome_padrao(f['nome'])} entrou na lista do mercado")
        f["excluido"] = True; f["atualizadoEm"] = int(time.time()*1000); jogadas += 1
    gravar(e); print(f"{jogadas} falta(s) jogada(s) na lista")
def cmd_limite(arg):
    e = ler()
    if arg:
        valor = float(arg.replace("R$","").replace(".","").replace(",","."))
        e["limiteCentavos"] = int(round(valor*100)); gravar(e)
        carrinho = sum(subtotal(i) for i in e["itens"] if not i.get("excluido") and i.get("status")=="peguei")
        faltam = e["limiteCentavos"] - carrinho
        print(f"Limite agora e {fmt(e['limiteCentavos'])} | carrinho {fmt(carrinho)} | "
              + (f"faltam {fmt(faltam)}" if faltam >= 0 else f"passou {fmt(-faltam)}"))
    else:
        print(f"Limite atual: {fmt(e.get('limiteCentavos',30000))}")
# ---------- QR do cupom (NFC-e) ----------
PARADAS = {"de","da","do","das","dos","com","sem","kg","g","gr","ml","l","un","und",
           "pct","pacote","caixa","lata","garrafa","saco","pote","vidro","tipo","sabor"}
def tokens_nome(nome):
    return {t for t in re.sub(r"[^a-z0-9 ]", " ", sem_acento(nome)).split()
            if len(t) >= 3 and t not in PARADAS and not re.match(r"\d", t)}
def casa_com_lista(nome_nota, nome_lista):
    nota, lista = tokens_nome(nome_nota), tokens_nome(nome_lista)
    if not nota or not lista: return False
    if lista <= nota or nota <= lista: return True
    comuns = len(lista & nota)
    return comuns >= 1 and comuns * 2 >= len(lista)
def extrair_chave(texto):
    m = re.search(r"\d{44}", texto or "")
    if m: return m.group(0)
    digitos = re.sub(r"\D", "", texto or "")
    return digitos[:44] if len(digitos) >= 44 else ""
def decodificar_foto(caminho):
    """Decodifica o QR da foto com o ZXing vendorizado (java)."""
    raiz = os.path.dirname(AQUI)
    jar = os.path.join(raiz, "vendor", "zxing-core-3.5.3.jar")
    fonte = os.path.join(AQUI, "DecodificarQr.java")
    classes = "/tmp/anota-ai-qr-classes"
    os.makedirs(classes, exist_ok=True)
    java_home = os.environ.get("JAVA_HOME", os.path.expanduser("~/jdk17"))
    javac = os.path.join(java_home, "bin", "javac"); java = os.path.join(java_home, "bin", "java")
    if not os.path.exists(os.path.join(classes, "DecodificarQr.class")):
        subprocess.run([javac, "-cp", jar, "-d", classes, fonte], check=True)
    r = subprocess.run([java, "-cp", classes + ":" + jar, "DecodificarQr", caminho],
                       capture_output=True, text=True)
    if r.returncode != 0:
        raise SystemExit("Nao achei o QR nessa foto. Tenta foto mais de perto, sem reflexo.")
    return r.stdout.strip()
def consultar_qr(chave, html=None, conteudo=None):
    c = config(); assert c, "sem backend/.config.json (sincronizacao nao ativada)"
    corpo = {"chave": chave, "conteudo": conteudo or chave}
    if html: corpo["html"] = html
    req = urllib.request.Request(c["endpoint"] + "/qr", method="POST",
        data=json.dumps(corpo).encode(),
        headers={"Authorization": "Bearer " + c["token"], "Content-Type": "application/json",
                 "User-Agent": "AnotaAiMuse/1.4 (Muse CLI)"})
    try:
        with urllib.request.urlopen(req, timeout=40) as r:
            return json.loads(r.read())
    except urllib.error.HTTPError as e:
        try: return json.loads(e.read())
        except Exception: return {"ok": False, "erro": f"Worker respondeu {e.code}"}
def nota_do_argumento(arg):
    conteudo = decodificar_foto(arg) if os.path.exists(arg) else arg
    chave = extrair_chave(conteudo)
    if len(chave) != 44:
        raise SystemExit("Nao achei a chave de 44 digitos. Manda a foto do cupom ou a chave.")
    nota = consultar_qr(chave, conteudo=conteudo)
    if not nota.get("ok"):
        # SEFAZ recusou o servidor; tenta direto daqui, variante a variante,
        # preservando os parametros originais do QR (hash da versao 2)
        import urllib.parse
        base = "https://www.nfce.fazenda.sp.gov.br"
        urls = list(nota.get("consultas") or [])
        m = re.search(r"[?&]p=([^&\s]+)", conteudo)
        if m:
            p_orig = urllib.parse.unquote(m.group(1))
            urls = [base + "/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p="
                    + urllib.parse.quote(p_orig, safe=""),
                    base + "/qrcode?p=" + urllib.parse.quote(p_orig, safe="")] + urls
        urls.append(base + "/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p="
                    + urllib.parse.quote(chave + "|3|1", safe=""))
        for url in dict.fromkeys(urls):
            try:
                req = urllib.request.Request(url, headers={
                    "User-Agent": "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 "
                                  "(KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36",
                    "Accept": "text/html,application/xhtml+xml",
                    "Accept-Language": "pt-BR,pt;q=0.9"})
                with urllib.request.urlopen(req, timeout=25) as r:
                    bruto = r.read()
                    charset = r.headers.get_content_charset() or "utf-8"
                html = bruto.decode(charset, "replace")
                if "\ufffd" in html:
                    html = bruto.decode("iso-8859-1", "replace")
                if len(html) > 200:
                    tentativa = consultar_qr(chave, html, conteudo=conteudo)
                    if tentativa.get("ok"):
                        nota = tentativa; break
            except Exception:
                continue
    return nota

# ---------- mensal x extra (flag da Su: 🛒 Mensal / 🧺 Extra) ----------
def flag_tipo(tipo):
    return {"por-fora": "🧺 Extra", "mista": "🛒🧺 Mista"}.get(tipo, "🛒 Mensal")
def classe_item(i):
    c = i.get("classe")
    if c in ("mensal", "por-fora"): return c
    return "por-fora" if i.get("infiltrado") else "mensal"
def flag_classe(i):
    return "🧺 Extra" if classe_item(i) == "por-fora" else "🛒 Mensal"
def origem_item(e, nome):
    chave = sem_acento(nome_padrao(nome))
    decisao = e.get("decisoesDestino", {}).get(chave)
    if decisao:
        if decisao.get("destino") == "mensal": return "mensal"
        if decisao.get("destino") == "semanal": return "falta"
    if any(not i.get("excluido") and not i.get("infiltrado")
           and sem_acento(i["nome"]) == chave for i in e.get("itens", [])):
        return "mensal"
    if any(not f.get("excluido") and sem_acento(f["nome"]) == chave
           for f in e.get("faltas", [])):
        return "falta"
    if any(sem_acento(x) == chave for x in e.get("atalhosSemanal", [])):
        return "falta"
    for r in e.get("receitas", []):
        if r.get("excluido"): continue
        if any(sem_acento(ing["nome"]) == chave for ing in r.get("ingredientes", [])):
            return "receita"
    return "desconhecido"
def aplicar_tipo_compra(reg):
    mensal_bruto = fora_bruto = infiltrados = 0
    for it in reg.get("itens", []):
        sub = subtotal(it)
        if it.get("infiltrado"):
            infiltrados += sub; mensal_bruto += sub
        elif classe_item(it) == "por-fora": fora_bruto += sub
        else: mensal_bruto += sub
    total = reg.get("totalCentavos", mensal_bruto + fora_bruto - reg.get("descontoCentavos", 0))
    bruto = mensal_bruto + fora_bruto
    if bruto <= 0 or fora_bruto == 0: mensal, fora = total, 0
    elif mensal_bruto == 0: mensal, fora = 0, total
    else:
        mensal = round(total * mensal_bruto / bruto); fora = total - mensal
    reg["infiltradosCentavos"] = infiltrados
    reg["mensalCentavos"], reg["porForaCentavos"] = mensal, fora
    reg["tipo"] = "mensal" if fora == 0 else ("por-fora" if mensal == 0 else "mista")
    return reg
def tipo_compra(r):
    if r.get("tipo") in ("mensal", "por-fora", "mista"): return r["tipo"]
    if "mensalCentavos" in r and "porForaCentavos" in r:
        m, f = r["mensalCentavos"], r["porForaCentavos"]
        return "mensal" if f == 0 else ("por-fora" if m == 0 else "mista")
    return "mensal"
def mensal_da_compra(r):
    return r.get("mensalCentavos", 0 if tipo_compra(r) == "por-fora" else r.get("totalCentavos", 0))
def extra_da_compra(r):
    return r.get("porForaCentavos", r.get("totalCentavos", 0) if tipo_compra(r) == "por-fora" else 0)
def garantir_tipos(e):
    """Migra compras antigas sem tipo; nao toca valor/item da nota."""
    mudados = 0
    for r in historico_visivel(e):
        for it in r.get("itens", []):
            bruto = it.get("descricaoNota") or it.get("nome", "")
            limpo, marca_limpa = nome_exibicao(it), marca_exibicao(it)
            if limpo != it.get("nome"):
                it.setdefault("descricaoNota", bruto); it["nome"] = limpo; mudados += 1
            if not marca_do_item(it) and marca_limpa:
                it["marca"] = it["marcaPreferida"] = marca_limpa; mudados += 1
            peso = peso_gramas_item(it)
            if peso and (not it.get("porPeso") or it.get("pesoGramas") != peso):
                it["porPeso"] = True; it["pesoGramas"] = peso
                it.setdefault("precoKgCentavos", it.get("precoCentavos", 0))
                if not it["precoKgCentavos"]:
                    it["precoKgCentavos"] = it.get("precoCentavos", 0)
                mudados += 1
        if "tipo" in r: continue
        its = r.get("itens", [])
        tem_mensal = any(not it.get("infiltrado") for it in its)
        for it in its:
            if "origem" not in it:
                it["origem"] = origem_item(e, it["nome"]) if it.get("infiltrado") else "mensal"
            if not tem_mensal and it.get("infiltrado"):
                it["infiltrado"] = False; it["classe"] = "por-fora"
            elif "classe" not in it:
                it["classe"] = "por-fora" if (it.get("infiltrado")
                    or it.get("origem") != "mensal") else "mensal"
        aplicar_tipo_compra(r); mudados += 1
    return mudados
def classificar_nota(e, nota):
    lista = [i for i in e.get("itens", []) if not i.get("excluido")]
    mensal_bruto = fora_bruto = 0
    for ni in nota["itens"]:
        item_nota, _ = item_marca_da_nota(ni["nome"])
        da_lista = next((i for i in lista if casa_com_lista(ni["nome"], i["nome"])
                         or sem_acento(i["nome"]) == sem_acento(item_nota)), None)
        nome = da_lista["nome"] if da_lista else item_nota
        origem = "mensal" if da_lista and not da_lista.get("infiltrado") else origem_item(e, nome)
        ni["origem"] = origem
        if not ni.get("classeManual"):
            ni["classe"] = "mensal" if origem == "mensal" else "por-fora"
        if classe_item(ni) == "mensal": mensal_bruto += ni["totalCentavos"]
        else: fora_bruto += ni["totalCentavos"]
    contexto_mensal = mensal_bruto > 0 and mensal_bruto >= fora_bruto
    for ni in nota["itens"]:
        ni["infiltrado"] = bool(contexto_mensal and not ni.get("classeManual")
                                and ni.get("origem") == "desconhecido")
    return nota
def candidatos_promocao(e):
    compras, info = {}, {}
    for r in historico_visivel(e):
        for it in r.get("itens", []):
            if it.get("infiltrado") or classe_item(it) != "por-fora": continue
            chave = sem_acento(it["nome"])
            compras.setdefault(chave, set()).add(r.get("id"))
            info.setdefault(chave, {"nome": nome_padrao(it["nome"]),
                "categoria": it.get("categoria", "Outros"),
                "marcaPreferida": marca_do_item(it)})
    out = []
    for chave, cand in info.items():
        vezes = len(compras[chave])
        if vezes < 2: continue
        if any(not i.get("excluido") and sem_acento(i["nome"]) == chave
               for i in e.get("itens", [])): continue
        decisao = e.get("decisoesDestino", {}).get(chave)
        if decisao:
            if decisao.get("destino") in ("mensal", "semanal"): continue
            if decisao.get("destino") == "nao" and vezes < decisao.get("vezesQuandoRecusou", 0) + 3:
                continue
        cand["vezes"] = vezes; out.append(cand)
    return out
def definir_destino_item(e, nome, destino):
    chave = sem_acento(nome_padrao(nome))
    compras, qtds, marca, categoria = set(), [], "", "Outros"
    for r in historico_visivel(e):
        for it in r.get("itens", []):
            if sem_acento(it["nome"]) != chave: continue
            if classe_item(it) == "por-fora" and not it.get("infiltrado"):
                compras.add(r.get("id"))
            qtds.append(max(1, it.get("qtd", 1)))
            marca = marca or marca_do_item(it)
            categoria = it.get("categoria", categoria)
    e.setdefault("decisoesDestino", {})[chave] = {
        "nome": nome_padrao(nome), "destino": destino,
        "vezesQuandoRecusou": len(compras), "atualizadoEm": int(time.time()*1000)}
    if destino == "mensal" and not any(
            not i.get("excluido") and sem_acento(i["nome"]) == chave
            for i in e.get("itens", [])):
        qtd = int(statistics.median(qtds)) if qtds else 1
        e["itens"].append({
            "id": str(uuid.uuid4()), "nome": nome_padrao(nome), "marca": "",
            "marcaPreferida": marca, "categoria": categoria, "qtd": max(1, qtd),
            "unidade": "", "precoRefCentavos": referencia(e, nome, marca),
            "precoCentavos": 0, "totalCentavos": None, "porPeso": False,
            "pesoGramas": 0, "precoKgCentavos": 0, "status": "pendente",
            "infiltrado": False, "excluido": False, "origem": "mensal",
            "classe": "mensal", "atualizadoEm": int(time.time()*1000)})
    if destino == "semanal":
        atalhos = e.setdefault("atalhosSemanal", [])
        if not any(sem_acento(x) == chave for x in atalhos):
            atalhos.append(nome_padrao(nome))
    return True
def compra_travada_qr(r):
    """Regra da Su: compra feita e confirmada por QR nao pode ser editada."""
    return bool(r) and bool(r.get("qrConfirmado") or r.get("chaveHash")
                            or r.get("origem") == "qr"
                            or str(r.get("id", "")).startswith("qr-"))
def editar_compra_manual(e, reg_id, local=None, desconto=None, data=None):
    r = next((x for x in e.get("historico", []) if x.get("id") == reg_id), None)
    if r is None or compra_travada_qr(r) or r.get("excluido"): return False
    if local is not None:
        r["local"] = r["mercado"] = local.strip()
    if desconto is not None:
        subtotal = r.get("subtotalCentavos", r.get("totalCentavos", 0) + r.get("descontoCentavos", 0))
        r["subtotalCentavos"] = subtotal; r["descontoCentavos"] = desconto
        r["totalCentavos"] = subtotal - desconto
    if data: r["data"] = data
    r["atualizadoEm"] = int(time.time()*1000)
    return True
def excluir_compra_manual(e, reg_id):
    """Exclui compra MANUAL (Su: "Em historico exclui compra faltou"):
    vira lapide com atualizadoEm novo, some de toda leitura e a
    sincronizacao nao ressuscita. QR confirmado: recusa."""
    r = next((x for x in e.get("historico", []) if x.get("id") == reg_id), None)
    if r is None or compra_travada_qr(r) or r.get("excluido"): return False
    r["excluido"] = True; r["atualizadoEm"] = int(time.time()*1000)
    return True
def compra_ja_arquivada(e, nota):
    """Espelha Estado.compraJaArquivada: hash, ou reconhecimento por
    data+local+totais (liquido/bruto/desconto) + itens que casam, para a
    compra-base inserida pela CLI sem hash. Hash diferente = outra nota."""
    for r in historico_visivel(e):
        if nota.get("chaveHash") and r.get("chaveHash") == nota["chaveHash"]:
            return r
    nota_liquido = nota.get("totalCentavos", 0)
    nota_bruto = nota.get("subtotalCentavos", 0)
    nota_desconto = nota.get("descontoCentavos", 0)
    if nota_bruto and nota_desconto:
        nota_liquido = min(nota_liquido or 10**18, nota_bruto - nota_desconto)
    if not nota_bruto and nota_liquido:
        nota_bruto = nota_liquido + nota_desconto
    melhor, melhor_pontos = None, 0
    for r in historico_visivel(e):
        if r.get("chaveHash"): continue
        reg_liquido = r.get("totalCentavos", 0)
        reg_bruto = r.get("subtotalCentavos", 0)
        reg_desconto = r.get("descontoCentavos", 0)
        if not reg_bruto and reg_liquido:
            reg_bruto = reg_liquido + reg_desconto
        liquido_igual = bool(nota_liquido and reg_liquido == nota_liquido)
        bruto_igual = bool(nota_bruto and reg_bruto == nota_bruto)
        desconto_igual = bool(nota_desconto and reg_desconto == nota_desconto)
        mesmo_dia = bool(nota.get("data") and r.get("data")
            and time.strftime("%Y-%m-%d", time.localtime(r["data"]/1000))
                == time.strftime("%Y-%m-%d", time.localtime(nota["data"]/1000)))
        local_reg = sem_acento(r.get("local") or r.get("mercado") or "").strip()
        local_nota = sem_acento(nota.get("local") or "").strip()
        emitente_nota = sem_acento(nota.get("emitente") or "").strip()
        local_igual = bool(local_reg and (
            (local_nota and (local_nota in local_reg or local_reg in local_nota
                or local_reg.split(" ")[0] == local_nota.split(" ")[0]))
            or (emitente_nota and local_reg.split(" ")[0] in emitente_nota)))
        itens_nota = len(nota.get("itens", []))
        itens_reg = len(r.get("itens", []))
        casados = len(_casar_itens_qr(r, nota)) if itens_nota and itens_reg else 0
        itens_batem = casados >= 3 or (itens_nota and casados * 2 >= itens_nota)
        pontos = ((40 if liquido_igual else 0) + (30 if bruto_igual else 0)
            + (20 if desconto_igual else 0) + (20 if mesmo_dia else 0)
            + (15 if local_igual else 0)
            + (10 if itens_nota and itens_nota == itens_reg else 0)
            + min(30, casados * 2))
        reconhece = ((liquido_igual and (mesmo_dia or bruto_igual or itens_batem))
            or (bruto_igual and desconto_igual and (mesmo_dia or local_igual or itens_batem))
            or (mesmo_dia and local_igual and itens_batem))
        if reconhece and itens_nota >= 3 and itens_reg >= 3 and not itens_batem:
            reconhece = False
        if reconhece and pontos > melhor_pontos:
            melhor, melhor_pontos = r, pontos
    return melhor
def mostrar_nota(e, nota):
    if not nota.get("ok"):
        print("Nao consegui conferir a nota:", nota.get("erro", "SEFAZ nao respondeu"))
        if nota.get("precisaHtml"):
            print("A SEFAZ recusou o servidor e daqui tambem. No app, o botao "
                  "Ler QR do cupom busca direto do celular dela.")
        return False
    data = time.strftime("%d/%m/%Y %H:%M", time.localtime(nota["data"]/1000)) if nota.get("data") else "?"
    print(f"📍 {nota.get('local') or nota.get('emitente')}  ·  {data}")
    if nota.get("emitente") and nota.get("local"): print("   ", nota["emitente"])
    classificar_nota(e, nota)
    lista = [i for i in e.get("itens", []) if not i.get("excluido")]
    # compra ja arquivada: classificacao/nome/marca vem da compra do
    # historico (base 13/12), nao de classificacao nova da nota
    ja_existente = compra_ja_arquivada(e, nota)
    existente_por_nota = {}
    if ja_existente:
        for k, j in _casar_itens_qr(ja_existente, nota):
            existente_por_nota[j] = ja_existente["itens"][k]
    def _inf(ni, idx):
        # compra ja arquivada: classificacao do historico; item sem par
        # nao vira infiltrado por classificacao nova da nota relida
        ex = existente_por_nota.get(idx)
        if ja_existente:
            return bool(ex and ex.get("infiltrado"))
        return ni.get("infiltrado")
    def _classe(ni, idx):
        ex = existente_por_nota.get(idx)
        if ja_existente:
            return classe_item(ex) if ex else "mensal"
        return classe_item(ni)
    infiltrados = mensal_total = extra_total = 0
    nota_mista = (any(_classe(ni, idx) == "por-fora" and not _inf(ni, idx)
                      for idx, ni in enumerate(nota["itens"]))
                  and any(_classe(ni, idx) == "mensal" or _inf(ni, idx)
                          for idx, ni in enumerate(nota["itens"])))
    for idx, ni in enumerate(nota["itens"]):
        item_nota, marca_nota = item_marca_da_nota(ni["nome"])
        marca_nota = marca_padrao(ni.get("marca") or marca_nota)
        da_lista = next((i for i in lista if casa_com_lista(ni["nome"], i["nome"])
                         or sem_acento(i["nome"]) == sem_acento(item_nota)), None)
        existente_item = existente_por_nota.get(idx)
        if existente_item and not marca_nota:
            marca_nota = marca_exibicao(existente_item)
        nome = nome_padrao(nome_exibicao(existente_item) if existente_item
                           else da_lista["nome"] if da_lista else item_nota)
        marca = f"  [{flag_classe(existente_item or ni)}]" if nota_mista else ""
        if _inf(ni, idx):
            marca += " (infiltrado na mensal)"; infiltrados += ni["totalCentavos"]
            mensal_total += ni["totalCentavos"]
        elif _classe(ni, idx) == "por-fora":
            extra_total += ni["totalCentavos"]
        else:
            mensal_total += ni["totalCentavos"]
        if False:
            pass
        elif referencia_pago_anterior(e, nome, marca_nota) and preco_pago_unit(ni) != referencia_pago_anterior(e, nome, marca_nota):
            ref_marca = referencia_pago_anterior(e, nome, marca_nota)
            dif = preco_pago_unit(ni) - ref_marca
            marca = (f"  (pagou {fmt(abs(dif))} {'a menos' if dif<0 else 'a mais'} "
                     f"que da ultima vez {fmt(ref_marca)})")
        if item_por_peso(ni):
            print(f"  {nome_com_marca(nome, marca_nota)} — "
                  f"{fmt_peso_kg(peso_gramas_item(ni))} · {fmt(ni['precoCentavos'])}/kg"
                  f" = {fmt(ni['totalCentavos'])}{marca}")
        else:
            print(f"  {ni['qtd']}x {nome_com_marca(nome, marca_nota)} — "
                  f"{fmt(ni['precoCentavos'])} cada = {fmt(ni['totalCentavos'])}{marca}")
        if linha_desconto_item(ni):
            print(f"      {linha_desconto_item(ni)}")
    bruto = nota.get("subtotalCentavos") or mensal_total + extra_total
    desconto = nota.get("descontoCentavos", 0)
    liquido = bruto - desconto if desconto else nota.get("totalCentavos", 0)
    print(f"🧾 Bruto: {fmt(bruto)}"
          + (f" · 🏷️ Desconto: -{fmt(desconto)}" if desconto else "")
          + f" · 💰 Líquido da nota: {fmt(liquido)}")
    print(f"🛒 Mensal{' (bruto)' if desconto else ''}: {fmt(mensal_total)}"
          f" · 🧺 Extra{' (bruto)' if desconto else ''}: {fmt(extra_total)}")
    if ja_existente:
        infiltrados = ja_existente.get("infiltradosCentavos", 0)
    if infiltrados: print(f"🧺 Infiltrados na mensal: {fmt(infiltrados)}")
    ja = compra_ja_arquivada(e, nota)
    if ja:
        print("✓ Essa compra JA esta no historico (nao duplica).")
        plano = plano_completar_compra_qr(e, nota)
        if plano and plano.get("temNovidade"):
            print("  O cupom completa o que faltava nela (total nao muda):")
            for at in plano["atualizacoes"]:
                print(f"  {at['rotulo']}")
                for m in at["mudancas"]: print(f"      {m}")
            if plano.get("resumoTecnico"): print(" ", plano["resumoTecnico"])
            print(" ", plano["resumo"])
        else:
            print("  Ela ja esta completa: nenhum desconto nem dado novo.")
    return True
def _pontuar_casamento_qr(existente, ni):
    """Espelha Estado.pontuarCasamentoQr: codigo/descricao vencem; nome
    limpo+marca, quantidade e valores confirmam. Abaixo de 50 nao casa."""
    if not existente or not ni: return 0
    pontos = 0
    cod_existente = (existente.get("codigoNota") or "").strip()
    cod_nota = (ni.get("codigo") or "").strip()
    if cod_existente and cod_existente == cod_nota: pontos += 100
    desc_existente = sem_acento(existente.get("descricaoNota") or "").strip()
    desc_nota = sem_acento(ni.get("nome") or "").strip()
    if desc_existente and desc_existente == desc_nota: pontos += 80
    item_nota, marca_nota = item_marca_da_nota(ni.get("nome", ""))
    marca_nota = marca_padrao(ni.get("marca") or marca_nota)
    nome_existente = nome_exibicao(existente)
    if sem_acento(nome_existente) == sem_acento(item_nota): pontos += 50
    elif casa_com_lista(ni.get("nome", ""), nome_existente): pontos += 35
    elif sem_acento(nome_existente) in sem_acento(item_nota) \
            or sem_acento(item_nota) in sem_acento(nome_existente): pontos += 20
    marca_existente = marca_exibicao(existente)
    if marca_nota and marca_existente:
        if sem_acento(marca_nota) == sem_acento(marca_existente): pontos += 15
        elif pontos < 100: pontos -= 30
    if max(1, existente.get("qtd", 1)) == max(1, ni.get("qtd", 1)): pontos += 10
    total_nota = ni.get("totalCentavos", 0)
    if total_nota and subtotal(existente) == total_nota: pontos += 15
    elif total_nota and pago_item(existente) == max(
            0, total_nota - ni.get("descontoCentavos", 0)): pontos += 15
    if ni.get("precoCentavos") and preco_cheio_unit(existente) == ni["precoCentavos"]:
        pontos += 10
    if peso_gramas_item(ni) and peso_gramas_item(ni) == peso_gramas_item(existente):
        pontos += 10
    return pontos
def _casar_itens_qr(existente, nota):
    """Pares (indiceExistente, indiceNota), guloso pela maior pontuacao."""
    candidatos = []
    for j, ni in enumerate(nota.get("itens", [])):
        for k, it in enumerate(existente.get("itens", [])):
            pontos = _pontuar_casamento_qr(it, ni)
            if pontos >= 50: candidatos.append((pontos, k, j))
    pares, usados_e, usados_n = [], set(), set()
    for _, k, j in sorted(candidatos, reverse=True):
        if k in usados_e or j in usados_n: continue
        usados_e.add(k); usados_n.add(j); pares.append((k, j))
    return sorted(pares, key=lambda p: p[1])
def plano_completar_compra_qr(e, nota):
    """Espelha Estado.planoCompletarCompraQr: o que o QR de uma compra JA
    arquivada completa nela (conferencia antes de aplicar). Nunca muda o
    total nem inventa desconto: so o que a nota discrimina."""
    existente = compra_ja_arquivada(e, nota)
    if existente is None: return None
    atualizacoes, descontos_novos, descontos_alterados = [], 0, 0
    codigos_novos = descricoes_novas = 0
    valor_novos = 0
    sem_dono_antes = desconto_sem_dono(existente)
    desconto_total = existente.get("descontoCentavos") or nota.get("descontoCentavos", 0)
    discriminado_depois = sum(desconto_item(it) for it in existente.get("itens", []))
    for k, j in _casar_itens_qr(existente, nota):
        it, ni = existente["itens"][k], nota["itens"][j]
        item_nota, marca_nota = item_marca_da_nota(ni.get("nome", ""))
        marca_nota = marca_padrao(ni.get("marca") or marca_nota)
        mudancas = []
        desconto_antes, desconto_depois = desconto_item(it), desconto_item(it)
        if ni.get("descontoCentavos") and ni["descontoCentavos"] != desconto_antes:
            desconto_depois = ni["descontoCentavos"]
            discriminado_depois += desconto_depois - desconto_antes
            if desconto_antes == 0:
                descontos_novos += 1; valor_novos += desconto_depois
            else: descontos_alterados += 1
            copia = {"qtd": max(1, ni.get("qtd", 1)),
                     "precoCentavos": ni.get("precoCentavos", 0),
                     "totalCentavos": ni.get("totalCentavos", 0),
                     "descontoCentavos": desconto_depois,
                     "porPeso": item_por_peso(ni),
                     "pesoGramas": peso_gramas_item(ni),
                     "precoKgCentavos": ni.get("precoCentavos", 0)}
            mudancas.append(linha_desconto_item(copia))
        restaura_cheio = bool(ni.get("totalCentavos")) \
            and subtotal(it) != ni["totalCentavos"] \
            and pago_item(it) == max(0, ni["totalCentavos"] - ni.get("descontoCentavos", 0))
        if restaura_cheio:
            mudancas.append(f"preço cheio {fmt(ni.get('precoCentavos', 0))} cada "
                            "(o guardado era o já pago)")
        elif not preco_cheio_unit(it) and ni.get("precoCentavos"):
            mudancas.append(f"preço {fmt(ni['precoCentavos'])} cada")
        if not marca_do_item(it) and marca_nota:
            mudancas.append(f"marca {marca_nota}")
        if item_nota and sem_acento(item_nota) != sem_acento(it.get("nome", "")) \
                and (not (it.get("nome") or "").strip()
                     or sem_acento(it.get("nome", "")) == sem_acento(it.get("descricaoNota", ""))):
            mudancas.append(f"nome limpo: {item_nota}")
        if peso_gramas_item(ni) and peso_gramas_item(it) != peso_gramas_item(ni):
            mudancas.append(f"peso {fmt_peso_kg(peso_gramas_item(ni))}")
        # codigo/descricao: detalhe tecnico resumido numa linha so,
        # nao repetido item a item (lista limpa, pedido da Su)
        if not it.get("descricaoNota") and ni.get("nome"):
            descricoes_novas += 1
        if not it.get("codigoNota") and ni.get("codigo"):
            codigos_novos += 1
        if not mudancas: continue
        atualizacoes.append({
            "indiceExistente": k, "indiceNota": j,
            "rotulo": nome_com_marca(nome_exibicao(it) or item_nota,
                                     marca_exibicao(it) or marca_nota),
            "descontoAntesCentavos": desconto_antes,
            "descontoDepoisCentavos": desconto_depois,
            "mudancas": mudancas})
    sem_dono_depois = max(0, desconto_total - discriminado_depois)
    fecha = bool(desconto_total and sem_dono_depois == 0 and sem_dono_antes)
    tem_novidade = bool(atualizacoes or codigos_novos or descricoes_novas)
    resumo_tecnico = (f"códigos da nota guardados nos {codigos_novos} "
                      f"{'item' if codigos_novos == 1 else 'itens'}"
                      if codigos_novos else "")
    # RESUMO HONESTO (15/12/2026, cupom do Assai): a pagina-resumo da
    # SEFAZ-SP nao discrimina desconto por item; nunca "completa"
    # silenciosa faltando desconto — dizer quanto falta e a saida
    # (foto do cupom inteiro, "Desconto no item N").
    discriminado_nota = sum(ni.get("descontoCentavos", 0)
                           for ni in nota.get("itens", []))
    falta = ""
    if sem_dono_depois:
        falta = (f"⚠️ Ainda ficam −{fmt(sem_dono_depois)} de desconto sem "
                 f"item identificado (de −{fmt(desconto_total)}): a página "
                 "da SEFAZ só mostra o desconto total, não diz de quais "
                 "itens é. No app, o botão Buscar desconto por item "
                 "na SEFAZ tenta a consulta completa; se ela não "
                 "discriminar, a reserva é fotografar o cupom em "
                 "partes pra Muse ler as linhas \"Desconto no item\".")
    if not atualizacoes and tem_novidade:
        resumo = ("Só faltam os dados da nota pra guardar — nenhum "
                  "desconto novo, e o total da compra não muda.")
        if falta: resumo += "\n" + falta
    elif not atualizacoes and sem_dono_depois:
        resumo = "Esse cupom não traz desconto novo pra preencher.\n" + falta
    elif not atualizacoes:
        resumo = ("Essa compra já está completa: o cupom não traz nenhum "
                  "desconto nem dado novo pra preencher.")
    elif descontos_novos:
        resumo = (f"🏷️ {descontos_novos} "
                  f"{'desconto identificado' if descontos_novos == 1 else 'descontos identificados'}"
                  f" (−{fmt(valor_novos)})")
        if fecha: resumo += f", agora fecha os −{fmt(desconto_total)} de desconto da nota."
        elif sem_dono_depois: resumo += ".\n" + falta
        else: resumo += "."
    else:
        resumo = (f"Compra completada com os dados do cupom "
                  f"({len(atualizacoes)} {'item atualizado' if len(atualizacoes) == 1 else 'itens atualizados'}), "
                  "sem mudar o total.")
        if falta: resumo += "\n" + falta
    return {"existe": True, "compraId": existente.get("id", ""),
            "atualizacoes": atualizacoes, "descontosNovos": descontos_novos,
            "descontosAlterados": descontos_alterados,
            "valorDescontosNovosCentavos": valor_novos,
            "descontoTotalCentavos": desconto_total,
            "descontoSemDonoAntesCentavos": sem_dono_antes,
            "descontoSemDonoDepoisCentavos": sem_dono_depois,
            "descontoDiscriminadoNotaCentavos": discriminado_nota,
            "faltaDescontoCentavos": sem_dono_depois,
            "fechaDesconto": fecha, "totalCentavos": existente.get("totalCentavos", 0),
            "codigosGuardados": codigos_novos,
            "descricoesGuardadas": descricoes_novas,
            "resumoTecnico": resumo_tecnico, "temNovidade": tem_novidade,
            "resumo": resumo}
def completar_compra_qr(e, nota):
    """Espelha Estado.completarCompraQr: aplica o plano na compra ja
    arquivada, sem duplicar e sem mudar o total. Retorna o plano."""
    existente = compra_ja_arquivada(e, nota)
    if existente is None: return None
    plano = plano_completar_compra_qr(e, nota)
    delta_infiltrados = 0
    for k, j in _casar_itens_qr(existente, nota):
        it, ni = existente["itens"][k], nota["itens"][j]
        item_nota, marca_nota = item_marca_da_nota(ni.get("nome", ""))
        marca_nota = marca_padrao(ni.get("marca") or marca_nota)
        subtotal_antes, pago_antes = subtotal(it), pago_item(it)
        if ni.get("descontoCentavos"):
            it["descontoCentavos"] = ni["descontoCentavos"]
        restaura_cheio = bool(ni.get("totalCentavos")) \
            and subtotal_antes != ni["totalCentavos"] \
            and pago_antes == max(0, ni["totalCentavos"] - ni.get("descontoCentavos", 0))
        if restaura_cheio or not preco_cheio_unit(it):
            if ni.get("precoCentavos"): it["precoCentavos"] = ni["precoCentavos"]
            if ni.get("totalCentavos"): it["totalCentavos"] = ni["totalCentavos"]
        if not marca_do_item(it) and marca_nota:
            it["marca"] = it["marcaPreferida"] = marca_nota
        if item_nota and sem_acento(item_nota) != sem_acento(it.get("nome", "")) \
                and (not (it.get("nome") or "").strip()
                     or sem_acento(it.get("nome", "")) == sem_acento(it.get("descricaoNota", ""))):
            it["nome"] = item_nota
        if peso_gramas_item(ni):
            it["porPeso"] = True; it["pesoGramas"] = peso_gramas_item(ni)
            if ni.get("precoCentavos"): it["precoKgCentavos"] = ni["precoCentavos"]
        if not it.get("descricaoNota") and ni.get("nome"):
            it["descricaoNota"] = ni["nome"]
        tam_nota = tamanho_embalagem(ni.get("nome", ""))
        if tam_nota[0] and not tamanho_item(it)[0]:
            it["tamanhoEmbalagem"] = tam_nota[2]
            if ni.get("nome"): it["descricaoNota"] = ni["nome"]
        if not it.get("codigoNota") and ni.get("codigo"):
            it["codigoNota"] = ni["codigo"]
        if not it.get("unidade") and ni.get("unidade"):
            it["unidade"] = ni["unidade"]
        if not it.get("qtd"): it["qtd"] = max(1, ni.get("qtd", 1))
        it["atualizadoEm"] = int(time.time() * 1000)
        if it.get("infiltrado"): delta_infiltrados += subtotal(it) - subtotal_antes
        if not item_por_peso(it) and preco_pago_unit(it):
            gravar_referencia(e, it.get("nome", ""), marca_do_item(it), preco_pago_unit(it), tamanho_item(it)[3])
    if not existente.get("chaveHash") and nota.get("chaveHash"):
        existente["chaveHash"] = nota["chaveHash"]
    existente["origem"] = "qr"; existente["qrConfirmado"] = True
    if not existente.get("emitente") and nota.get("emitente"):
        existente["emitente"] = nota["emitente"]
    if not (existente.get("local") or existente.get("mercado")) and nota.get("local"):
        existente["local"] = existente["mercado"] = nota["local"]
    if not existente.get("data") and nota.get("data"):
        existente["data"] = nota["data"]
    if not existente.get("descontoCentavos") and nota.get("descontoCentavos") \
            and nota.get("totalCentavos") == existente.get("totalCentavos"):
        existente["descontoCentavos"] = nota["descontoCentavos"]
        existente["subtotalCentavos"] = nota.get("subtotalCentavos", 0)
    if delta_infiltrados:
        existente["infiltradosCentavos"] = max(
            0, existente.get("infiltradosCentavos", 0) + delta_infiltrados)
    existente["atualizadoEm"] = int(time.time() * 1000)
    return plano
def arquivar_nota(e, nota, fechar_lista=True):
    """Espelha Estado.arquivarNota. Retorna registro ou None se ja existia."""
    existente = compra_ja_arquivada(e, nota)
    if existente is not None:
        # ja arquivada: completa com o que a nota traz (descontos
        # discriminados etc.), sem duplicar e sem mudar o total
        completar_compra_qr(e, nota)
        return None
    classificar_nota(e, nota)
    lista = [i for i in e.get("itens", []) if not i.get("excluido")]
    refs = e.setdefault("referencias", {})
    comprados, infiltrados, referencia_total, casados = [], 0, 0, set()
    for k, ni in enumerate(nota["itens"]):
        item_nota, marca_nota = item_marca_da_nota(ni["nome"])
        marca_nota = marca_padrao(ni.get("marca") or marca_nota)
        da_lista = next((i for i in lista if casa_com_lista(ni["nome"], i["nome"])
                         or sem_acento(i["nome"]) == sem_acento(item_nota)), None)
        infiltrado = bool(ni.get("infiltrado"))
        nome = nome_padrao(da_lista["nome"] if da_lista else item_nota)
        if da_lista: casados.add(da_lista["id"])
        if not marca_nota and da_lista: marca_nota = marca_preferida(da_lista)
        ref = referencia_pago_anterior(
            e, nome, marca_nota, tamanho_embalagem(ni["nome"])[3])
        gondola = 0
        if da_lista and da_lista.get("status") == "peguei":
            gondola = da_lista.get("precoGondolaCentavos") or da_lista.get("precoCentavos", 0)
        comprados.append({
            "id": f"qr-{nota.get('chaveHash','')[:8]}-{k}", "nome": nome,
            "marca": marca_nota, "marcaPreferida": marca_nota,
            "categoria": da_lista["categoria"] if da_lista else categoria(nome),
            "qtd": max(1, ni.get("qtd", 1)), "unidade": "", "precoRefCentavos": ref,
            "precoCentavos": ni["precoCentavos"], "totalCentavos": ni["totalCentavos"],
            "precoGondolaCentavos": gondola,
            "descontoCentavos": ni.get("descontoCentavos", 0),
            "porPeso": item_por_peso(ni), "pesoGramas": peso_gramas_item(ni),
            "unidades": max(0, ni.get("unidades", 0)),
            "precoKgCentavos": ni["precoCentavos"] if item_por_peso(ni) else 0,
            "descricaoNota": ni.get("nome", ""), "unidade": ni.get("unidade", ""),
            "tamanhoEmbalagem": tamanho_embalagem(ni["nome"])[2],
            "status": "peguei", "infiltrado": infiltrado, "excluido": False,
            "origem": ni.get("origem", "desconhecido"), "classe": classe_item(ni),
            "codigoNota": ni.get("codigo", ""), "atualizadoEm": int(time.time()*1000)})
        if infiltrado: infiltrados += ni["totalCentavos"]
        # referencia gravada pelo valor pago (so desconto discriminado)
        for f in e.get("faltas", []):
            if not f.get("excluido") and sem_acento(f["nome"]) == sem_acento(nome):
                f["excluido"] = True; f["atualizadoEm"] = int(time.time()*1000)
        # repoe no armario (so se ja existe): por peso = unidades + gramas
        if item_por_peso(ni):
            somar_estoque_peso(e, nome, max(0, ni.get("unidades", 0)),
                               peso_gramas_item(ni), marca_nota)
        else:
            somar_estoque(e, nome, max(1, ni.get("qtd", 1)), marca=marca_nota)
    comp_dif, comp_itens = comparativo_pago(e, comprados)
    for it in comprados:
        gravar_referencia(e, it["nome"], marca_do_item(it), preco_pago_unit(it), tamanho_item(it)[3])
        gravar_referencia_gondola(e, it["nome"], marca_do_item(it),
                                  it.get("precoGondolaCentavos", 0))
    reg = {"id": "qr-" + (nota.get("chaveHash") or str(uuid.uuid4())),
           "chaveHash": nota.get("chaveHash", ""), "origem": "qr", "qrConfirmado": True,
           "data": nota.get("data") or int(time.time()*1000),
           "itens": comprados, "subtotalCentavos": nota["subtotalCentavos"],
           "infiltradosCentavos": infiltrados, "descontoCentavos": nota["descontoCentavos"],
           "limiteCentavos": e.get("limiteCentavos", 30000),
           "mercado": nota.get("local", ""), "local": nota.get("local", ""),
           "emitente": nota.get("emitente", ""),
           "comparativoPagoCentavos": comp_dif, "comparativoItens": comp_itens,
           "alertaGondolaCentavos": divergencias_gondola(comprados)[0],
           "economiaGondolaCentavos": divergencias_gondola(comprados)[1],
           "totalCentavos": nota["totalCentavos"]}
    aplicar_tipo_compra(reg)
    e.setdefault("historico", []).append(reg)
    if nota.get("local"):
        usados = [nota["local"]] + [x for x in e.get("locaisUsados", [])
                                     if sem_acento(x) != sem_acento(nota["local"])]
        e["locaisUsados"] = usados[:8]
    if fechar_lista:
        proxima = []
        for i in e.get("itens", []):
            if i.get("excluido") or i["id"] in casados: continue
            n = dict(i); n.update(status="pendente", infiltrado=False, precoCentavos=0,
                                   totalCentavos=None, atualizadoEm=int(time.time()*1000))
            n["marca"] = ""
            ref_marca = referencia(e, n["nome"], marca_preferida(n))
            if ref_marca: n["precoRefCentavos"] = ref_marca
            proxima.append(n)
        e["itens"] = proxima
        e["localCompra"] = ""; e["localCompraEm"] = int(time.time()*1000)
    return reg
def cmd_qr(args, arquivar=False):
    if not args: print("Uso: cli.py qr <chave|foto-do-cupom>"); return
    manter = "--manter-lista" in args
    args = [a for a in args if a != "--manter-lista"]
    unidades = {}
    resto = []
    for a in args:
        if a.startswith("unidades="):
            for par in a[len("unidades="):].split(","):
                if ":" in par:
                    n, q = par.rsplit(":", 1)
                    if q.isdigit(): unidades[sem_acento(n)] = int(q)
        else:
            resto.append(a)
    args = resto
    e = ler(); nota = nota_do_argumento(args[0])
    for ni in nota.get("itens", []):
        nome_nota = sem_acento(item_marca_da_nota(ni["nome"])[0])
        if nome_nota in unidades: ni["unidades"] = unidades[nome_nota]
    if not mostrar_nota(e, nota): return
    if arquivar:
        plano = plano_completar_compra_qr(e, nota)
        reg = arquivar_nota(e, nota, fechar_lista=not manter)
        gravar(e)
        if reg: print("Compra arquivada no historico ✓")
        elif plano and plano.get("temNovidade"):
            print("Compra completada com esse cupom ✓ (sem duplicar, total igual)")
            print(plano["resumo"])
        else: print("Ja estava arquivada e completa; nada novo pra preencher (sem duplicar).")
    else:
        print("(conferencia apenas; nada arquivado. Use qr-arquivar para arquivar.)")

# ---------- receitas ----------
def receitas(e):
    if "receitas" not in e:
        e["receitas"] = [{"id": "receita-exemplo-parmegiana", "nome": "Bife à parmegiana",
            "exemplo": True,
            "ingredientes": [{"nome": n, "qtd": 1, "tem": False} for n in
                ["Bife", "Queijo mussarela", "Molho de tomate", "Farinha de rosca", "Ovo", "Óleo"]],
            "data": int(time.time()*1000), "atualizadoEm": int(time.time()*1000),
            "excluido": False}]
    return [r for r in e["receitas"] if not r.get("excluido")]
def cmd_receitas():
    e = ler()
    for r in receitas(e):
        print(f"🍳 {nome_padrao(r['nome'])}" + (" (exemplo)" if r.get("exemplo") else ""))
        for ing in r.get("ingredientes", []):
            print(f"   {'✓ tem' if ing.get('tem') else '· falta'}: {nome_padrao(ing['nome'])}")
def cmd_receita_adicionar(args):
    if not args: print('Uso: cli.py receita-adicionar "Nome" "ingrediente" ...'); return
    e = ler(); nome = nome_padrao(args[0])
    rec = next((r for r in receitas(e) if sem_acento(r["nome"]) == sem_acento(nome)), None)
    if rec is None:
        rec = {"id": str(uuid.uuid4()), "nome": nome, "ingredientes": [],
               "data": int(time.time()*1000), "excluido": False}
        e["receitas"].append(rec)
    tem = {sem_acento(i["nome"]): i.get("tem", False) for i in rec.get("ingredientes", [])}
    rec["ingredientes"] = [{"nome": nome_padrao(n), "qtd": 1, "tem": tem.get(sem_acento(n), False)}
                           for n in args[1:]]
    rec["exemplo"] = False; rec["atualizadoEm"] = int(time.time()*1000)
    gravar(e); print(f"Receita anotada 🍳: {nome} com {len(rec['ingredientes'])} ingrediente(s)")
def cmd_receita_faltas(args):
    e = ler(); alvo = sem_acento(" ".join(args)) if args else ""
    total = 0
    for r in receitas(e):
        if alvo and alvo not in sem_acento(r["nome"]): continue
        for ing in r.get("ingredientes", []):
            if ing.get("tem"): continue
            existente = next((f for f in e.setdefault("faltas", [])
                              if not f.get("excluido")
                              and sem_acento(f["nome"]) == sem_acento(ing["nome"])), None)
            if not existente:
                e["faltas"].append({"id": str(uuid.uuid4()), "nome": nome_padrao(ing["nome"]),
                    "categoria": categoria(ing["nome"]), "qtd": max(1, ing.get("qtd", 1)),
                    "data": int(time.time()*1000), "excluido": False,
                    "atualizadoEm": int(time.time()*1000)})
            total += 1
        print(f"🍳 {nome_padrao(r['nome'])}: faltantes jogados pra Falta em casa")
    gravar(e); print(f"{total} ingrediente(s) na Falta em casa 🏠")

def excluir_receita(e, nome):
    alvo = sem_acento(nome); n = 0
    for r in e.get("receitas", []):
        if not r.get("excluido") and alvo in sem_acento(r["nome"]):
            r["excluido"] = True; r["atualizadoEm"] = int(time.time()*1000); n += 1
    return n
def cmd_receita_excluir(args):
    if not args: print('Uso: cli.py receita-excluir "nome"'); return
    e = ler(); n = excluir_receita(e, " ".join(args)); gravar(e)
    print(f"{n} receita(s) excluida(s)" if n else "Receita nao achada.")
# ---------- pre-lista do mes seguinte ----------
# ---------- estoque do armario + meta ----------
def achar_estoque(e, nome):
    for i in e.get("estoque", []):
        if not i.get("excluido") and sem_acento(i["nome"]) == sem_acento(nome):
            return i
    return None

def variantes_estoque(i):
    """Variantes por marca do item agrupado (desenho da Su 15/12/2026).
    Item antigo sem variantes ganha a da marca preferida (migracao)."""
    if i is None: return []
    vs = i.get("variantes")
    if vs is None:
        vs = []
        if i.get("tem", 0) > 0 or marca_preferida(i):
            vs.append({"marca": marca_preferida(i), "tem": max(0, i.get("tem", 0)),
                       "excluido": False,
                       "atualizadoEm": i.get("atualizadoEm", 0)})
        i["variantes"] = vs
    return vs

def tem_total_estoque(i):
    if not i: return 0
    if i.get("variantes") is None: return max(0, i.get("tem", 0))
    return sum(max(0, v.get("tem", 0)) for v in i["variantes"]
               if not v.get("excluido"))

def _sincronizar_tem(i):
    i["tem"] = tem_total_estoque(i)

def peso_total_estoque(i):
    """Gramas em casa, soma das variantes (unidades ficam no tem)."""
    if not i: return 0
    if i.get("variantes") is None: return max(0, i.get("pesoGramas", 0))
    return sum(max(0, v.get("pesoGramas", 0)) for v in i["variantes"]
               if not v.get("excluido"))

def estoque_por_peso(i):
    return bool(i and (i.get("porPeso") or peso_total_estoque(i)))

def nome_por_peso(e, nome):
    if estoque_por_peso(achar_estoque(e, nome)): return True
    f = next((x for x in e.get("faltas", []) if not x.get("excluido")
              and sem_acento(x["nome"]) == sem_acento(nome)), None)
    if f and f.get("porPeso"): return True
    alvo = sem_acento(nome_padrao(nome))
    for r in historico_visivel(e):
        for it in r.get("itens", []):
            if item_por_peso(it) and alvo in (
                    sem_acento(nome_padrao(it.get("nome", ""))),
                    sem_acento(item_marca_da_nota(it.get("nome", ""))[0])):
                return True
    return False

def achar_variante(i, marca):
    alvo = sem_acento(marca_padrao(marca))
    for v in variantes_estoque(i):
        if not v.get("excluido") and sem_acento(marca_padrao(v.get("marca", ""))) == alvo:
            return v
    return None

def _garantir_item_estoque(e, nome):
    i = achar_estoque(e, nome)
    if i is None:  # revive lapide que ela readiciona (variantes zeradas)
        i = next((x for x in e.get("estoque", [])
                  if sem_acento(x["nome"]) == sem_acento(nome)), None)
        if i is not None:
            i["excluido"] = False
            for v in i.get("variantes", []): v["excluido"] = True
            i["tem"] = 0
    if i is None:
        da_lista = next((x for x in e.get("itens", []) if not x.get("excluido")
                         and sem_acento(x["nome"]) == sem_acento(nome)), None)
        i = {"id": "estoque-" + sem_acento(nome).replace(" ", "-"), "nome": nome_padrao(nome),
             "categoria": da_lista.get("categoria", "Outros") if da_lista else categoria(nome),
             "tem": 0, "meta": 0, "variantes": [],
             "porPeso": nome_por_peso(e, nome),
             "marcaPreferida": marca_preferida(da_lista) if da_lista else "",
             "excluido": False}
        e.setdefault("estoque", []).append(i)
    variantes_estoque(i)
    return i

def definir_variante_estoque(e, nome, marca, tem=None, meta=None, peso=None):
    i = _garantir_item_estoque(e, nome)
    m = marca_padrao(marca)
    v = achar_variante(i, m)
    if v is None:
        v = next((x for x in variantes_estoque(i)
                  if sem_acento(marca_padrao(x.get("marca", ""))) == sem_acento(m)), None)
        if v is not None: v["excluido"] = False
        else:
            v = {"marca": m, "tem": 0, "excluido": False}
            variantes_estoque(i).append(v)
    if tem is not None: v["tem"] = max(0, tem)
    if peso is not None:
        v["pesoGramas"] = max(0, peso)
        if peso > 0: i["porPeso"] = True
    elif tem == 0:
        v["pesoGramas"] = 0
    v["atualizadoEm"] = int(time.time()*1000)
    if meta is not None: i["meta"] = max(0, meta)
    if m: i["marcaPreferida"] = m
    _sincronizar_tem(i)
    i["atualizadoEm"] = int(time.time()*1000)
    sincronizar_falta_automatica(e, i)
    return i

def excluir_variante_estoque(e, nome, marca):
    i = achar_estoque(e, nome)
    if not i: return
    v = achar_variante(i, marca)
    if v is None: return
    v["excluido"] = True; v["tem"] = 0; v["pesoGramas"] = 0
    v["atualizadoEm"] = int(time.time()*1000)
    _sincronizar_tem(i)
    i["atualizadoEm"] = int(time.time()*1000)
    sincronizar_falta_automatica(e, i)

def ultimo_preco_marca(e, nome, marca):
    """Ultimo preco PAGO desta marca; 0 = sem preco (em branco, sem inventar)."""
    m = marca_padrao(marca)
    if not m:  # sem marca: preco da nota pelo nome (referencia)
        return e.get("referencias", {}).get(sem_acento(nome_padrao(nome)), 0)
    serie = serie_precos(e, nome, m)
    if serie: return serie[max(serie)][0]
    alvo = sem_acento(nome_padrao(nome)); melhor_data, preco = -1, 0
    for r in historico_visivel(e):
        for it in r.get("itens", []):
            marca_item = marca_do_item(it) or item_marca_da_nota(it["nome"])[1]
            if sem_acento(marca_item) != sem_acento(m): continue
            nome_item = sem_acento(nome_padrao(it["nome"]))
            if not (nome_item == alvo or nome_item.startswith(alvo + " ")
                    or alvo.startswith(nome_item + " ")): continue
            p = preco_pago_unit(it)
            if p and r.get("data", 0) >= melhor_data:
                melhor_data, preco = r.get("data", 0), p
    if preco: return preco
    return e.get("referencias", {}).get(chave_referencia(nome, m), 0)

def ultimo_preco_estoque(e, nome, marca):
    """(preco_pago, por_peso): cenoura cheio 2,53 desconto 0,59 -> 1,94."""
    alvo = sem_acento(nome_padrao(nome)); marca_alvo = sem_acento(marca_padrao(marca))
    melhor_data, melhor = -1, None
    for r in historico_visivel(e):
        for it in r.get("itens", []):
            if sem_acento(nome_padrao(it.get("nome", ""))) != alvo and \
                    sem_acento(item_marca_da_nota(it.get("nome", ""))[0]) != alvo:
                continue
            marca_item = marca_do_item(it) or item_marca_da_nota(it.get("nome", ""))[1]
            if sem_acento(marca_item) != marca_alvo: continue
            peso = item_por_peso(it)
            preco = pago_item(it) if peso else preco_pago_unit(it)
            if preco and r.get("data", 0) >= melhor_data:
                melhor_data, melhor = r.get("data", 0), (preco, peso)
    if melhor: return melhor
    return (ultimo_preco_marca(e, nome, marca) if marca_alvo else 0, False)

def definir_estoque(e, nome, tem=None, meta=None, marca=None):
    if tem is not None and marca and marca_padrao(marca):
        return definir_variante_estoque(e, nome, marca, tem=tem, meta=meta)
    i = _garantir_item_estoque(e, nome)
    if tem is not None:
        tem = max(0, tem); vs = variantes_estoque(i)
        if tem == 0:
            for v in vs:
                if not v.get("excluido"):
                    v["tem"] = 0; v["pesoGramas"] = 0
                    v["atualizadoEm"] = int(time.time()*1000)
        elif not vs:
            vs.append({"marca": marca_padrao(marca) if marca else marca_preferida(i),
                       "tem": tem, "excluido": False,
                       "atualizadoEm": int(time.time()*1000)})
        else:
            dif = tem - tem_total_estoque(i)
            alvo = achar_variante(i, "")
            if alvo is None:
                ativas = [v for v in vs if not v.get("excluido")]
                alvo = max(ativas, key=lambda v: v.get("tem", 0)) if ativas else None
            if alvo is not None:
                alvo["tem"] = max(0, alvo.get("tem", 0) + dif)
                alvo["atualizadoEm"] = int(time.time()*1000)
            resto = tem_total_estoque(i) - tem
            for v in vs:
                if resto <= 0: break
                if v.get("excluido"): continue
                tira = min(resto, v.get("tem", 0))
                v["tem"] -= tira; resto -= tira
                v["atualizadoEm"] = int(time.time()*1000)
        _sincronizar_tem(i)
    if meta is not None: i["meta"] = max(0, meta)
    if marca is not None: i["marcaPreferida"] = marca_padrao(marca)
    i["atualizadoEm"] = int(time.time()*1000)
    sincronizar_falta_automatica(e, i)
    return i

def precisa_comprar(i):
    return max(0, i.get("meta", 0) - tem_total_estoque(i)) if i else 0

def sincronizar_falta_automatica(e, i):
    """Meta = lista (completar); minimo = alerta acabando: chegou no
    minimo/zero vai AUTOMATICO pra Falta; acima do minimo sai (manual
    fica). Espelha Estado.sincronizarFaltaAutomatica."""
    if not i: return 0
    agora = int(time.time()*1000)
    f = next((x for x in e.setdefault("faltas", []) if not x.get("excluido")
              and sem_acento(x["nome"]) == sem_acento(i["nome"])), None)
    if not i.get("excluido") and abaixo_minimo(i) and i.get("meta", 0) > 0:
        comprar = comprar_para_meta(i)
        if f is None:
            e["faltas"].append({"id": str(uuid.uuid4()), "nome": nome_padrao(i["nome"]),
                "categoria": i.get("categoria", categoria(i["nome"])), "qtd": comprar,
                "marcaPreferida": marca_preferida(i),
                "porPeso": estoque_por_peso(i), "automatica": True,
                "origem": "estoque", "data": agora, "excluido": False,
                "atualizadoEm": agora})
            return 1
        if f.get("automatica") and (f.get("qtd", 1) != comprar
                or bool(f.get("porPeso")) != estoque_por_peso(i)):
            f["qtd"] = comprar; f["porPeso"] = estoque_por_peso(i)
            f["atualizadoEm"] = agora; return 1
        return 0
    if f is not None and f.get("automatica"):
        f["excluido"] = True; f["atualizadoEm"] = agora; return 1
    return 0

def reconciliar_faltas_estoque(e):
    """Retroativo: zerado com meta entra na Falta (cenoura/cafe)."""
    mudados = 0
    for i in e.get("estoque", []):
        if not i.get("excluido") and not i.get("porPeso") \
                and nome_por_peso(e, i["nome"]):
            i["porPeso"] = True; mudados += 1
        mudados += sincronizar_falta_automatica(e, i)
    for f in e.get("faltas", []):
        if f.get("excluido") or not f.get("automatica"): continue
        if achar_estoque(e, f["nome"]) is None:
            f["excluido"] = True; f["atualizadoEm"] = int(time.time()*1000)
            mudados += 1
    return mudados

def comprar_falta(e, nome, unidades=None, peso=0):
    """"Comprei" na Falta: sai da Falta E repoe no armario (so excluir a
    automatica nao basta: estoque zerado recria a falta). Espelha
    Estado.comprarFalta/PC. Retorna aviso ou None se nao achou."""
    f = next((x for x in e.get("faltas", []) if not x.get("excluido")
              and sem_acento(x["nome"]) == sem_acento(nome)), None)
    if f is None: return None
    qtd = max(1, unidades if unidades is not None else f.get("qtd", 1))
    peso = max(0, peso or 0); agora = int(time.time()*1000)
    est = achar_estoque(e, f["nome"])
    if est is not None and est.get("unidadeEstoque") == "rolos":
        # Comprei papel: 1 pacote fechado repoe os rolos do pacote
        pacote = rolos_por_pacote(est) or 12
        qtd = pacote * max(1, -(-qtd // pacote))
    if est is not None:
        marca = marca_preferida(f) or marca_preferida(est)
        v = achar_variante(est, marca)
        if v is None and not marca:
            v = next((x for x in variantes_estoque(est) if not x.get("excluido")), None)
            if v is not None: marca = v.get("marca", "")
        definir_variante_estoque(
            e, f["nome"], marca, tem=(v.get("tem", 0) if v else 0) + qtd,
            peso=(v.get("pesoGramas", 0) if v else 0) + peso if peso else None)
        if peso or f.get("porPeso"): est["porPeso"] = True
        aviso = (f"✓ Comprou {qtd}× {f['nome']}"
                 + (f" ({fmt_peso_gramas(peso)})" if peso else "")
                 + " — repus no armário")
    else:
        aviso = f"✓ Comprou {qtd}× {f['nome']} — saiu da Falta em casa"
    f["excluido"] = True; f["atualizadoEm"] = agora
    return aviso

def fundir_item_estoque(a, b):
    """Base = mais nova; variantes em uniao por marca+sabor (sabor
    diferente da mesma marca e variante diferente). Lapide nova vence."""
    import copy
    novo = a if a.get("atualizadoEm", 0) >= b.get("atualizadoEm", 0) else b
    velho = b if novo is a else a
    out = copy.deepcopy(novo)
    if novo.get("excluido") or velho.get("excluido"): return out
    vars_ = {}
    for fonte in (velho, novo):
        for v in variantes_estoque(copy.deepcopy(fonte)):
            chave = (sem_acento(marca_padrao(v.get("marca", "")))
                     + "|" + sem_acento(v.get("sabor", "")))
            atual = vars_.get(chave)
            if atual is None or v.get("atualizadoEm", 0) >= atual.get("atualizadoEm", 0):
                vencedora = copy.deepcopy(v)
                if atual:
                    for campo in ("codigoBarras", "tamanhoEmbalagem"):
                        if not vencedora.get(campo) and atual.get(campo):
                            vencedora[campo] = atual[campo]
                vars_[chave] = vencedora
            else:
                for campo in ("codigoBarras", "tamanhoEmbalagem"):
                    if not atual.get(campo) and v.get(campo):
                        atual[campo] = v[campo]
    out["variantes"] = list(vars_.values())
    out["porPeso"] = bool(a.get("porPeso") or b.get("porPeso")
                          or peso_total_estoque(out))
    for campo in ("minimo", "unidadeEstoque", "unidadesPorPacote",
                  "saboresRestaurados"):
        if campo not in out and campo in velho: out[campo] = velho[campo]
    for campo in ("codigoBarras", "tamanhoEmbalagem", "marcaPreferida",
                  "codigoNota"):
        if not out.get(campo) and velho.get(campo):
            out[campo] = velho[campo]
    _sincronizar_tem(out)
    return out

def garantir_estoque_da_lista(e):
    # Estoque nasce VAZIO (decisao da Su 15/12/2026): ela adiciona no
    # levantamento. Nada de semear da lista mensal nem das compras.
    return 0

def somar_estoque(e, nome, qtd, meta_sugerida=None, marca=""):
    # Compra fechada/QR so soma se o item JA existe no armario dela,
    # na variante da marca comprada.
    i = achar_estoque(e, nome)
    if i is not None:
        # papel higienico: comprou 1 pacote fechado = +12/16 rolos
        if i.get("unidadeEstoque") == "rolos":
            qtd = qtd * (rolos_por_pacote(i) or 12)
        v = achar_variante(i, marca)
        definir_variante_estoque(e, nome, marca,
                                 tem=(v.get("tem", 0) if v else 0) + qtd)

def somar_estoque_peso(e, nome, unidades, peso, marca=""):
    """Compra por peso: repoe unidades ("quantas vieram?") + gramas da
    nota. Unidades 0 = nao respondeu, entra so o peso."""
    i = achar_estoque(e, nome)
    if i is None: return
    v = achar_variante(i, marca)
    if v is None and not marca_preferida(i):
        v = next((x for x in variantes_estoque(i) if not x.get("excluido")), None)
        if v is not None: marca = v.get("marca", "")
    definir_variante_estoque(
        e, nome, marca, tem=(v.get("tem", 0) if v else 0) + max(0, unidades),
        peso=(v.get("pesoGramas", 0) if v else 0) + max(0, peso))
    i["porPeso"] = True
    sincronizar_falta_automatica(e, i)

def cmd_estoque():
    e = ler(); garantir_estoque_da_lista(e); garantir_categorias(e); gravar(e)
    ativos = [x for x in e.get("estoque", []) if not x.get("excluido")]
    if not ativos:
        print("🗄 Estoque do armário vazio — ela adiciona no levantamento "
              "(estoque-definir \"creme de leite\" 3 6).")
        return
    print("🗄 Estoque do armário (tem · 🎯 meta lista · ⚠️ mínimo alerta):")
    cat_atual = ""
    for i in sorted([x for x in e.get("estoque", []) if not x.get("excluido")],
                    key=lambda x: (ordem_categoria(x.get("categoria", "Outros")),
                                   sem_acento(x["nome"]))):
        if i.get("categoria", "Outros") != cat_atual:
            cat_atual = i.get("categoria", "Outros"); print(cat_atual.upper())
        print(f"  {emoji_item(i['nome'], i.get('categoria',''))} {i['nome']}: {rotulo_estoque(i)}")
        for v in sorted([x for x in variantes_estoque(i) if not x.get("excluido")],
                        key=lambda x: -x.get("tem", 0)):
            mv = marca_padrao(v.get("marca", ""))
            preco, peso = ultimo_preco_estoque(e, i["nome"], mv)
            linha = f"      {v.get('tem',0)} {mv}"
            if v.get("sabor"): linha += f" · {v['sabor']}"
            if v.get("pesoGramas"):
                linha += f" · ⚖️ {fmt_peso_gramas(v['pesoGramas'])}"
            if preco: linha += f" · {fmt(preco)}" + ("" if peso else " cada")
            print(linha.rstrip())

def baixar_estoque(e, nome, marca, qtd):
    """Baixa do armario ("Muse, usei tal coisa" ditado no chat): marca
    falada baixa daquela variante; sem marca, da variante com mais
    quantidade. Nunca abaixo de zero. None = nao esta no armario."""
    i = achar_estoque(e, nome)
    if i is None:
        alvo = sem_acento(nome)
        cands = [x for x in e.get("estoque", []) if not x.get("excluido")
                 and (sem_acento(x["nome"]).startswith(alvo + " ")
                      or alvo.startswith(sem_acento(x["nome"]) + " "))]
        if len(cands) == 1: i = cands[0]
    if i is None: return None
    total_antes = tem_total_estoque(i)
    falta, baixado, marca_baixada = max(1, qtd), 0, ""
    alvo_marca = sem_acento(marca_padrao(marca))
    vs = [v for v in variantes_estoque(i)
          if not v.get("excluido") and v.get("tem", 0) > 0]
    vs.sort(key=lambda v: (0 if alvo_marca and sem_acento(
        marca_padrao(v.get("marca", ""))) == alvo_marca else 1,
        -v.get("tem", 0)))
    for v in vs:
        if falta <= 0: break
        tem_antes = v.get("tem", 0)
        tira = min(falta, tem_antes)
        v["tem"] -= tira
        if v.get("pesoGramas"):
            v["pesoGramas"] = 0 if v["tem"] == 0 else round(
                v["pesoGramas"] * v["tem"] / tem_antes)
        v["atualizadoEm"] = int(time.time()*1000)
        if not marca_baixada: marca_baixada = v.get("marca", "")
        falta -= tira; baixado += tira
    _sincronizar_tem(i); i["atualizadoEm"] = int(time.time()*1000)
    sincronizar_falta_automatica(e, i)
    return {"item": i, "baixado": baixado, "total_antes": total_antes,
            "total_depois": tem_total_estoque(i), "marca_baixada": marca_baixada}

def cmd_estoque_usar(args):
    # estoque-usar "molho de tomate" [qtd] [marca...]  ("usei tal coisa")
    nome, marca = extrair_marca(args[0]); qtd = 1
    resto = args[1:]
    if resto and resto[0].isdigit(): qtd = int(resto[0]); resto = resto[1:]
    if resto: marca = marca_padrao(" ".join(resto))
    e = ler(); r = baixar_estoque(e, nome, marca, qtd)
    if r is None:
        print(f"🗄 Não achei {nome_com_marca(nome, marca)} no armário — nada baixado")
        return
    i = r["item"]
    if r["baixado"] == 0:
        print(f"🗄 {nome_com_marca(i['nome'], r['marca_baixada'])} já estava "
              "zerado no armário — nada pra baixar"); gravar(e); return
    zerou = r["total_depois"] == 0  # baixar_estoque ja jogou pra Falta
    gravar(e)
    unidade_baixa = " rolo" + ("s" if r["baixado"] != 1 else "") \
        if i.get("unidadeEstoque") == "rolos" else "×"
    print(f"🗄 Baixa: −{r['baixado']}{unidade_baixa} {nome_com_marca(i['nome'], r['marca_baixada'])}"
          f" · {rotulo_estoque(i)}"
          + (" · zerou, joguei pra Falta em casa 🏠" if zerou else ""))

def cmd_estoque_limpar():
    # Zera o armario com lapides (excluido + atualizadoEm novo) p/ a fusao
    # nao ressuscitar os itens semeados do celular. Nao toca lista/falta/historico.
    e = ler(); agora = int(time.time()*1000); n = 0
    for i in e.get("estoque", []):
        if not i.get("excluido"):
            i["excluido"] = True; i["atualizadoEm"] = agora; n += 1
    gravar(e)
    e2 = ler()
    ativos = [x for x in e2.get("estoque", []) if not x.get("excluido")]
    print(f"🗄 Estoque limpo: {n} item(ns) removido(s); ativos agora: {len(ativos)}")

def cmd_estoque_definir(args):
    # estoque-definir "creme de leite" 3 [meta] [marca...]
    nome, marca = extrair_marca(args[0]); tem = int(args[1])
    meta = int(args[2]) if len(args) > 2 and args[2].isdigit() else None
    resto = args[3:] if meta is not None else args[2:]
    if resto: marca = marca_padrao(" ".join(resto))
    e = ler(); i = achar_estoque(e, nome)
    if meta is None and i is None: meta = max(tem, 1)
    i = definir_estoque(e, nome, tem=tem, meta=meta,
                        marca=marca if marca else None)
    if marca: definir_marca_preferida(e, nome, marca)
    gravar(e)
    print(f"🗄 {nome_com_marca(nome, marca)}: tem {tem} · total {tem_total_estoque(i)}"
          f" · meta {i['meta']} · comprar {precisa_comprar(i)}")

def cmd_meta(args):
    nome = nome_padrao(args[0]); meta = int(args[1])
    e = ler(); i = definir_estoque(e, nome, meta=meta)
    if "minimo" not in i: i["minimo"] = minimo_padrao(meta)
    reconciliar_faltas_estoque(e); gravar(e)
    print(f"🎯 Meta de {nome}: {meta} · {rotulo_estoque(i)}")

def cmd_minimo(args):
    nome = nome_padrao(args[0]); minimo = int(args[1])
    e = ler(); i = _garantir_item_estoque(e, nome)
    i["minimo"] = max(0, minimo); i["atualizadoEm"] = int(time.time()*1000)
    sincronizar_falta_automatica(e, i); gravar(e)
    print(f"⚠️ Mínimo de {nome}: {minimo} · {rotulo_estoque(i)}")

def cmd_conferencia():
    e = ler(); garantir_estoque_da_lista(e); gravar(e)
    print("📅 Conferência do armário — tem · meta · comprar:")
    total_comprar = 0
    garantir_categorias(e)
    cat_atual = ""
    for i in sorted([x for x in e.get("estoque", []) if not x.get("excluido")],
                    key=lambda x: (ordem_categoria(x.get("categoria", "Outros")),
                                   sem_acento(x["nome"]))):
        if i.get("categoria", "Outros") != cat_atual:
            cat_atual = i.get("categoria", "Outros"); print(cat_atual.upper())
        c = precisa_comprar(i); total_comprar += c
        print(f"  {'✓' if c == 0 else '🛒'} {emoji_item(i['nome'], i.get('categoria',''))} {i['nome']}: {rotulo_estoque(i)}")
        for v in sorted([x for x in variantes_estoque(i) if not x.get("excluido")],
                        key=lambda x: -x.get("tem", 0)):
            mv = marca_padrao(v.get("marca", ""))
            preco, peso = ultimo_preco_estoque(e, i["nome"], mv)
            linha = f"      {v.get('tem',0)} {mv}"
            if v.get("sabor"): linha += f" · {v['sabor']}"
            if v.get("pesoGramas"):
                linha += f" · ⚖️ {fmt_peso_gramas(v['pesoGramas'])}"
            if preco: linha += f" · {fmt(preco)}" + ("" if peso else " cada")
            print(linha.rstrip())
    print(f"Total de unidades a comprar: {total_comprar}")
    print("Gerar a pré-lista com isso: pre-lista gerar")

def gerar_pre_lista(e):
    # SO a lista mensal habitual: historico/Extra/infiltrado nao entram
    # nem como sugestao (print da Su 17/12/2026)
    itens_pre, cheios, vistos = [], [], set()
    for i in e.get("itens", []):
        if i.get("excluido") or i.get("infiltrado"): continue
        nome = nome_padrao(i["nome"])
        if not nome or sem_acento(nome) in vistos: continue
        vistos.add(sem_acento(nome))
        qtd_habitual = max(1, i.get("qtd", 1))
        est = achar_estoque(e, nome)
        tem = tem_total_estoque(est) if est else 0
        meta = est.get("meta", 0) if est and est.get("meta", 0) > 0 else qtd_habitual
        comprar = comprar_para_meta(est) if est else qtd_habitual
        item = {"nome": nome, "marcaPreferida": marca_preferida(i),
                "categoria": i.get("categoria", "Outros"),
                "qtd": comprar, "tem": tem, "meta": meta,
                "minimo": minimo_estoque(est) if est else 0}
        (cheios if est and comprar == 0 else itens_pre).append(item)
    ano, mes = time.localtime().tm_year, time.localtime().tm_mon
    mes += 1
    if mes > 12: mes, ano = 1, ano + 1
    pre = {"mes": f"{ano:04d}-{mes:02d}", "itens": itens_pre, "sugestoes": [],
           "cheios": cheios, "fonte": "mensal",
           "geradaEm": int(time.time()*1000), "status": "pendente"}
    e["preLista"] = pre
    return pre
def aplicar_pre_lista(e):
    pre = e.get("preLista")
    if not pre: return 0
    refs = e.setdefault("referencias", {})
    e["itens"] = [{"id": "mensal-" + sem_acento(i["nome"]).replace(" ", "-"),
        "nome": nome_padrao(i["nome"]), "marca": "",
        "marcaPreferida": marca_padrao(i.get("marcaPreferida", "")),
        "categoria": i.get("categoria") or categoria(i["nome"]),
        "qtd": max(1, i.get("qtd", 1)), "unidade": "",
        "precoRefCentavos": referencia(e, i["nome"], i.get("marcaPreferida", "")),
        "precoCentavos": 0,
        "totalCentavos": None, "porPeso": False, "pesoGramas": 0, "precoKgCentavos": 0,
        "status": "pendente", "infiltrado": False, "excluido": False,
        "atualizadoEm": int(time.time()*1000)} for i in pre.get("itens", [])]
    pre["status"] = "aplicada"
    e["localCompra"] = ""; e["localCompraEm"] = int(time.time()*1000)
    return len(e["itens"])
def cmd_pre_lista(args):
    acao = args[0] if args else "gerar"
    e = ler()
    if acao == "gerar":
        pre = gerar_pre_lista(e); gravar(e)
        print(f"Pre-lista de {pre['mes']} gerada pelo padrao dela "
              f"({len(pre['itens'])} itens, sem valores) — ela revisa no app.")
    elif acao == "aplicar":
        if not e.get("preLista"): gerar_pre_lista(e)
        n = aplicar_pre_lista(e); gravar(e)
        print(f"Pre-lista virou a lista mensal: {n} itens, sem valores.")
        return
    pre = e.get("preLista")
    if pre and pre.get("fonte") != "mensal":
        pre = gerar_pre_lista(e); gravar(e)
    if not pre: print("Nenhuma pre-lista gerada ainda."); return
    print(f"📋 Pre-lista de {pre['mes']} ({pre.get('status')}) — so mensal habitual:")
    for i in pre.get("itens", []):
        print(f"  {i['qtd']}× {i['nome']} [{i['categoria']}]")
    if pre.get("cheios"):
        print(f"  ✓ {len(pre['cheios'])} da mensal ja tem o bastante no armario")


def cmd_foto_cupom(args):
    """Fotos do cupom inteiro, em PARTES, enviadas pelo app quando a
    SEFAZ falha (cupom comprido nao cabe numa foto legivel so).
    Sem args: lista. 'salvar <caminho>': baixa TODAS as partes do envio
    aguardando mais recente, na ordem (<base>-parte-1.jpg,
    <base>-parte-2.jpg...; envio de 1 foto so vai no caminho exato).
    'lida': marca todas processadas e apaga os base64 do estado (a
    lapide impede a fusao de ressuscitar as fotos)."""
    e = ler(); fotos = e.get("fotosCupom", [])
    aguardando = [f for f in fotos if f.get("status") == "aguardando" and f.get("jpegBase64")]
    def grupo_de(f): return f.get("grupo") or f.get("id")
    if not args:
        if not fotos: print("nenhuma foto de cupom no estado"); return
        for f in sorted(fotos, key=lambda f: (f.get("data", 0), grupo_de(f), f.get("parte", 1))):
            quando = time.strftime("%d/%m/%Y %H:%M", time.localtime(f.get("data", 0) / 1000))
            parte = f" · parte {f.get('parte', 1)} de {f.get('totalPartes', 1)}" \
                if f.get("totalPartes", 1) > 1 else ""
            print(f"{quando} · {f.get('status')}{parte} · {len(f.get('jpegBase64',''))//1024} KB (base64)")
        return
    if args[0] == "salvar":
        if not aguardando: print("nenhuma foto aguardando leitura"); return
        # envio (grupo) mais recente, todas as partes na ordem
        grupo = grupo_de(max(aguardando, key=lambda f: f.get("data", 0)))
        partes = sorted([f for f in aguardando if grupo_de(f) == grupo],
                        key=lambda f: f.get("parte", 1))
        destino = args[1] if len(args) > 1 else "/tmp/foto-cupom.jpg"
        if len(partes) == 1:
            dados = base64.b64decode(partes[0]["jpegBase64"])
            open(destino, "wb").write(dados)
            print(f"foto salva em {destino} ({len(dados)} bytes)")
            return
        base, ext = os.path.splitext(destino)
        if not ext: ext = ".jpg"
        for f in partes:
            caminho = f"{base}-parte-{f.get('parte', 1)}{ext}"
            dados = base64.b64decode(f["jpegBase64"])
            open(caminho, "wb").write(dados)
            print(f"parte {f.get('parte', 1)} de {len(partes)} salva em {caminho} ({len(dados)} bytes)")
        print(f"{len(partes)} partes baixadas - ler na ordem, de cima pra baixo "
              "(a Su repete 2-3 itens entre uma foto e outra)")
        return
    if args[0] == "lida":
        agora = int(time.time() * 1000); n = 0
        for f in aguardando:
            f["status"] = "processada"; f["jpegBase64"] = ""
            f["atualizadoEm"] = agora; n += 1
        if n: gravar(e)
        print(f"{n} foto(s) marcada(s) como lida(s), base64 apagado")
        return
    print("uso: foto-cupom [salvar <caminho>|lida]")

def cmd_diagnostico(args):
    """Diagnosticos que a Su enviou DIRETO pelo app (botao Enviar
    diagnostico pra Muse), pelo backend isolado — sem copiar/colar
    no chat. Sem args: lista os aguardando com o texto completo.
    'lido': marca todos como lidos (lapide na fusao)."""
    e = ler(); diags = e.get("diagnosticos", [])
    aguardando = [d for d in diags if d.get("status") == "aguardando"]
    if args and args[0] == "lido":
        agora = int(time.time() * 1000); n = 0
        for d in aguardando:
            d["status"] = "lido"; d["atualizadoEm"] = agora; n += 1
        if n: gravar(e)
        print(f"{n} diagnostico(s) marcado(s) como lido(s)")
        return
    if not diags:
        print("nenhum diagnostico no estado"); return
    if not aguardando:
        print(f"nenhum diagnostico aguardando ({len(diags)} ja lido(s))")
        return
    for d in sorted(aguardando, key=lambda x: x.get("data", 0)):
        quando = time.strftime("%d/%m/%Y %H:%M",
                                time.localtime(d.get("data", 0) / 1000))
        print(f"\n📤 {quando} · app v{d.get('versaoApp','?')} · "
              f"{d.get('tipo','qr')}")
        print(d.get("texto", ""))


def cmd_produto(ean_bruto):
    """Codigo de barras: primeiro nas compras dela, depois na base
    publica via Worker /produto. Nunca inventa descricao."""
    ean = re.sub(r"\D", "", ean_bruto or "")
    soma = sum(int(d) * (3 if (len(ean) - i) % 2 == 0 else 1)
               for i, d in enumerate(ean[:-1])) if ean else 0
    if len(ean) not in (8, 12, 13) or (10 - soma % 10) % 10 != int(ean[-1]):
        print("codigo invalido — confere os numeros embaixo das barrinhas")
        return
    e = ler()
    for compra in reversed(e.get("historico", [])):
        for it in compra.get("itens", []):
            if ean in (re.sub(r"\D", "", it.get("codigoBarras", "")),
                       re.sub(r"\D", "", it.get("codigoNota", ""))):
                print(f"{it.get('nome','')} · {it.get('marca') or it.get('marcaPreferida','')}"
                      f" · {it.get('tamanhoEmbalagem','')} (suas compras)")
                return
    # estoque/lista/falta: variante primeiro (ean do item pode ser
    # de uma variante so, ex. feijao Saboroso x Assai)
    for chave_lista in ("estoque", "itens", "faltas"):
        for it in e.get(chave_lista, []):
            if it.get("excluido"): continue
            for v in variantes_estoque(it) if chave_lista == "estoque" else []:
                if not v.get("excluido") and \
                        re.sub(r"\D", "", v.get("codigoBarras", "") or "") == ean:
                    print(f"{it.get('nome','')} · {v.get('marca','')}"
                          f" · {v.get('tamanhoEmbalagem') or it.get('tamanhoEmbalagem','')}"
                          " (suas listas)")
                    return
            if re.sub(r"\D", "", it.get("codigoBarras", "") or "") == ean:
                print(f"{it.get('nome','')} · "
                      f"{it.get('marca') or it.get('marcaPreferida','')}"
                      f" · {it.get('tamanhoEmbalagem','')} (suas listas)")
                return
    c = config(); assert c, "sem backend/.config.json"
    req = urllib.request.Request(c["endpoint"] + "/produto?ean=" + ean,
        headers={"Authorization": "Bearer " + c["token"],
                 "User-Agent": "AnotaAiMuse/1.62 (Muse CLI)"})
    with urllib.request.urlopen(req, timeout=30) as r:
        resp = json.loads(r.read().decode())
    if resp.get("encontrado"):
        print(f"{resp.get('nome','')} · {resp.get('marca','')}"
              f" · {resp.get('tamanho','')} ({resp.get('fonte','base de produtos')})")
    else:
        print("nao achei esse produto nem na internet")

def cmd_publicar(apk, code, nome):
    c = config(); assert c, "sem backend/.config.json"
    dados = open(apk,"rb").read()
    for rota, corpo, tipo in [("/apk", dados, "application/vnd.android.package-archive"),
                              ("/versao", json.dumps({"versionCode":int(code),"versionName":nome}).encode(), "application/json")]:
        req = urllib.request.Request(c["endpoint"]+rota, method="PUT", data=corpo,
            headers={"Authorization":"Bearer "+c["token"],"Content-Type":tipo,"User-Agent":"AnotaAiMuse/1.4 (Muse CLI)"})
        with urllib.request.urlopen(req, timeout=60) as r: print(rota, r.status, r.read().decode())
    print(f"publicado: v{nome} (code {code}), {len(dados)} bytes")

def cmd_publicar_pc(code, nome):
    """Botao Atualizar do PC (Su, 16/12/2026): sobe o MODELO pc/pc.html
    (placeholders, sem acesso embutido) + manifesto /pc-versao pro
    backend isolado; o arquivo dela baixa o novo sozinho e injeta o
    proprio acesso. Tambem gera o arquivo final em your_files."""
    c = config(); assert c, "sem backend/.config.json"
    modelo = open(os.path.join(AQUI, "..", "pc", "pc.html"),
                  encoding="utf-8").read()
    for ph in ("__ENDPOINT__", "__TOKEN__", "__PC_VERSION_CODE__",
               "__PC_VERSION_NAME__"):
        # exatamente 1: se o placeholder aparecer tambem no codigo do
        # atualizador, a substituicao quebra o arquivo final (v1.1)
        assert modelo.count(ph) == 1, \
            f"modelo do PC com {modelo.count(ph)}x {ph} (esperado 1)"
    for rota, corpo, tipo in [
            ("/pc", modelo.encode(), "text/html; charset=utf-8"),
            ("/pc-versao", json.dumps({"versionCode": int(code),
             "versionName": nome}).encode(), "application/json")]:
        req = urllib.request.Request(c["endpoint"]+rota, method="PUT",
            data=corpo, headers={"Authorization": "Bearer "+c["token"],
            "Content-Type": tipo, "User-Agent": "AnotaAiMuse/1.4 (Muse CLI)"})
        with urllib.request.urlopen(req, timeout=60) as r:
            print(rota, r.status, r.read().decode())
    final = (modelo.replace("__ENDPOINT__", c["endpoint"])
             .replace("__TOKEN__", c["token"])
             .replace("__PC_VERSION_CODE__", str(int(code)))
             .replace("__PC_VERSION_NAME__", nome))
    destino = os.path.expanduser(
        "~/workspace/your_files/anota-ai-claude-pc.html")
    with open(destino, "w", encoding="utf-8") as f: f.write(final)
    print(f"publicado PC: v{nome} (code {code}), modelo "
          f"{len(modelo.encode())} bytes; arquivo final em {destino}")
    print("PC hospedado (link so dela): " + link_pc_hospedado(c))

def link_pc_hospedado(c):
    chave = hashlib.sha256(
        (c["token"] + ":anota-ai-pc").encode()).hexdigest()[:40]
    return "https://anota-ai-muse-su.pages.dev/pc/" + chave

def cmd_pc_link():
    c = config(); assert c, "sem backend/.config.json"
    print(link_pc_hospedado(c))

MESES = ["Janeiro","Fevereiro","Março","Abril","Maio","Junho","Julho","Agosto","Setembro","Outubro","Novembro","Dezembro"]
def agrupar_meses(e):
    grupos = {}
    for r in historico_visivel(e):
        chave = time.strftime("%Y-%m", time.localtime(r["data"]/1000))
        grupos.setdefault(chave, []).append(r)
    return dict(sorted(grupos.items(), reverse=True))
def cmd_historico_meses():
    e = ler(); grupos = agrupar_meses(e); chaves = list(grupos)
    if not chaves: print("Nenhuma compra fechada ainda."); return
    for idx, chave in enumerate(chaves):
        compras = grupos[chave]; total = sum(r["totalCentavos"] for r in compras)
        ano, mes = chave.split("-")
        mensal = sum(mensal_da_compra(r) for r in compras)
        extra = sum(extra_da_compra(r) for r in compras)
        linha = (f"{MESES[int(mes)-1]}/{ano}: {fmt(total)} | "
                 f"🛒 Mensal {fmt(mensal)} · 🧺 Extra {fmt(extra)} | "
                 f"{len(compras)} compra(s) | media {fmt(total//len(compras))} por compra")
        if idx+1 < len(chaves):
            ant = sum(r["totalCentavos"] for r in grupos[chaves[idx+1]])
            dif = total-ant; pct = abs(dif)*100.0/ant if ant else 0
            nome_ant = MESES[int(chaves[idx+1].split("-")[1])-1].lower()
            linha += (f" | {fmt(abs(dif))} a {'menos' if dif<0 else 'mais'} que {nome_ant} ({pct:.1f}%)"
                      if dif else f" | igual a {nome_ant}")
        print(linha)
        for nome, (total_local, n_local) in gasto_por_local(e, chave).items():
            print(f"    📍 {nome}: {fmt(total_local)} ({n_local} compra(s))")
def serie_precos(e, nome, marca=None):
    """{AAAA-MM|tamanho: ponto} ultimo preco pago em cada mes/tamanho,
    NESTA marca (marca=None: qualquer; "": so sem marca registrada).
    Ponto: (preco, data, local, tipo, infiltrado, cheio, desconto,
    tamanho_rotulo, tamanho_chave, codigo)."""
    por_mes = {}
    for r in historico_visivel(e):
        for i in r.get("itens", []):
            if sem_acento(nome_exibicao(i)) != sem_acento(nome_padrao(nome)):
                continue
            if marca is not None and sem_acento(marca_exibicao(i)) != \
                    sem_acento(marca_padrao(marca)):
                continue
            preco = preco_pago_unit(i)
            if not preco: continue
            mes = time.strftime("%Y-%m", time.localtime(r["data"]/1000))
            tam = tamanho_item(i)
            chave = f"{mes}|{tam[3]}"
            if chave not in por_mes or r["data"] >= por_mes[chave][1]:
                por_mes[chave] = (preco, r["data"], local_do_registro(r),
                                  tipo_compra(r), bool(i.get("infiltrado")),
                                  preco_cheio_unit(i), desconto_item(i),
                                  rotulo_tamanho(tam), tam[3],
                                  i.get("codigoNota", ""))
    # tamanho conhecido de um lado herda pro outro (Su 16/12/2026:
    # Cafe Caboclo nov "pouch 500" x dez sem tamanho, mesmo codigo da
    # nota = mesmo produto; menor preco e UM so, nao duplicado).
    # "emb:500" tambem casa com "massa:500"/"volume:500".
    conhecidos = {ponto[8] for ponto in por_mes.values() if ponto[8]}
    canonica = {}
    for chave_tam in conhecidos:
        if chave_tam.startswith("emb:"):
            cand = {k for k in conhecidos if k != chave_tam
                    and not k.startswith("emb:")
                    and _mesmo_tamanho_chave(k, chave_tam)}
            canonica[chave_tam] = cand.pop() if len(cand) == 1 else chave_tam
        else:
            canonica[chave_tam] = chave_tam
    por_codigo = {}
    for ponto in por_mes.values():
        if ponto[8] and ponto[9]:
            por_codigo.setdefault(ponto[9], set()).add(canonica[ponto[8]])
    rotulos = {}
    for ponto in por_mes.values():
        if ponto[8] and ponto[7]:
            rotulos.setdefault(canonica[ponto[8]], ponto[7])
    normalizado = {}
    for chave, ponto in por_mes.items():
        mes = chave.split("|")[0]
        tam_chave = ponto[8]
        if tam_chave:
            tam_chave = canonica[tam_chave]
        elif ponto[9] and len(por_codigo.get(ponto[9], ())) == 1:
            # so herda com o MESMO codigo da nota (mesmo produto);
            # sem codigo, tamanho desconhecido nao inventa
            tam_chave = next(iter(por_codigo[ponto[9]]))
        rotulo = ponto[7] or rotulos.get(tam_chave, "")
        ponto = ponto[:7] + (rotulo, tam_chave, ponto[9])
        nova = f"{mes}|{tam_chave}"
        if nova not in normalizado or ponto[1] >= normalizado[nova][1]:
            normalizado[nova] = ponto
    return dict(sorted(normalizado.items()))
def comparativo_marcas(e, nome):
    """[(marca, ultimo, ultimo_mes, ultimo_local, menor, menor_mes,
    menor_local, ultimo_tipo, menor_tipo, tamanho_chave, ultimo_tamanho,
    menor_tamanho)] — uma linha por marca+TAMANHO (Su: "comparar 500
    por 500", nada de por litro), ordenado por tamanho e ultimo preco."""
    marcas = marcas_do_item(e, nome)
    if serie_precos(e, nome, ""): marcas.append("")
    linhas = []
    for marca in marcas:
        por_tamanho = {}
        for chave, ponto in serie_precos(e, nome, marca).items():
            por_tamanho.setdefault(ponto[8], []).append(
                (chave.split("|")[0], ponto))
        for tam_chave, itens in por_tamanho.items():
            ultimo_mes, ultimo = max(itens, key=lambda x: x[1][1])
            menor_mes, menor = min(itens, key=lambda x: x[1][0])
            linhas.append((marca, ultimo[0], ultimo_mes, ultimo[2],
                           menor[0], menor_mes, menor[2], ultimo[3],
                           menor[3], tam_chave, ultimo[7], menor[7]))
    return sorted(linhas, key=lambda l: (l[9], l[1]))
def _imprimir_serie(nome, marca, serie):
    print(f"📈 Oscilacao de {nome_com_marca(nome, marca)} mes a mes:")
    anterior = None; por_tamanho = {}
    for chave, ponto in serie.items():
        preco, data, local, tipo, infiltrado = ponto[:5]
        cheio, desconto = ponto[5], ponto[6]
        tam_rotulo, tam_chave, codigo = ponto[7:10]
        ano, mes = chave.split("|")[0].split("-")
        linha = f"{MESES[int(mes)-1]}/{ano}: {fmt(preco)}"
        linha += f" · {tam_rotulo}" if tam_rotulo else " cada"
        if local: linha += f" no {local}"
        linha += f" · {flag_tipo(tipo)}" + (" (infiltrado)" if infiltrado else "")
        if desconto:
            linha += f" · 🏷️ cheio {fmt(cheio)} − desconto {fmt(desconto)} = pagou"
        if anterior is not None:
            comparavel = (not tam_chave and not anterior[8]) or \
                _mesmo_tamanho_chave(tam_chave, anterior[8]) or \
                ((not tam_chave or not anterior[8]) and codigo
                 and codigo == anterior[9])
            if comparavel:
                dif = preco - anterior[0]
                pct = abs(dif) * 100.0 / anterior[0] if anterior[0] else 0
                linha += ("  → igual ao mes anterior" if dif == 0 else
                          f"  {'↓ caiu' if dif<0 else '↑ subiu'} {fmt(abs(dif))} ({pct:.1f}%)")
            else:
                linha += "  ⚖️ tamanho diferente, nao comparei"
        print(linha); anterior = ponto
        por_tamanho.setdefault(tam_chave, []).append(
            (preco, chave.split("|")[0], local, tam_rotulo))
    # menor/maior/media POR TAMANHO: 500 ml nao disputa com 1,2 L
    for precos in por_tamanho.values():
        menor = min(precos, key=lambda x: x[0])
        maior = max(precos, key=lambda x: x[0])
        rotulo = f" · {menor[3]}" if menor[3] else ""
        print(f"Menor preco{rotulo}: {fmt(menor[0])}"
              f" ({menor[1]}" + (f" no {menor[2]}" if menor[2] else "") + ")")
        print(f"Maior preco{rotulo}: {fmt(maior[0])} ({maior[1]}"
              + (f" no {maior[2]}" if maior[2] else "") + ")")
        print(f"Media{rotulo}: {fmt(round(sum(p for p,_,_,_ in precos)/len(precos)))} cada")

def comparativo_ultimas_mensais(e):
    """Aba Comparativo (Su 16/12/2026): duas ultimas compras mensais,
    preco PAGO cada; casa PRIMEIRO pelo codigo da nota (mesmo codigo
    = mesmo produto), senao item+marca+mesmo TAMANHO (500 por 500).
    Espelha Estado/PC."""
    mensais = sorted((r for r in historico_visivel(e)
                      if tipo_compra(r) != "por-fora"),
                     key=lambda r: r.get("data", 0))
    out = {"compras": len(mensais), "itens": [], "tamanhosDiferentes": []}
    if len(mensais) < 2:
        return out
    anterior, atual = mensais[-2], mensais[-1]
    import datetime as _dt
    for chave, reg in (("Anterior", anterior), ("Atual", atual)):
        d = _dt.datetime.fromtimestamp(reg.get("data", 0) / 1000)
        out["mes" + chave] = f"{d.year:04d}-{d.month:02d}"
        out["local" + chave] = local_do_registro(reg)
    def mapa(reg):
        m = {}
        for it in reg.get("itens", []):
            if it.get("excluido") or classe_item(it) != "mensal":
                continue
            preco = preco_pago_unit(it)
            nome, marca = nome_exibicao(it), marca_exibicao(it)
            if preco <= 0 or not nome:
                continue
            m.setdefault((sem_acento(nome), sem_acento(marca)), []).append({
                "nome": nome, "marca": marca,
                "categoria": it.get("categoria", "Outros"),
                "precoCentavos": preco, "porPeso": item_por_peso(it),
                "tamanho": tamanho_item(it),
                "codigoNota": it.get("codigoNota", "")})
        return m
    antes, agora = mapa(anterior), mapa(atual)
    # Su 16/12/2026: casar PRIMEIRO pelo codigo da nota (EAN/codigo
    # do produto na NF): mesmo codigo = mesmo produto, mesmo que o
    # nome/marca/tamanho venham escritos diferente de um mes pro
    # outro. Sem codigo igual, cai no item+marca+mesmo tamanho.
    lista_antes = [dict(v, chave=k) for k, vs in antes.items() for v in vs]
    lista_agora = [dict(v, chave=k) for k, vs in agora.items() for v in vs]
    usados, pares = set(), []
    for b in lista_agora:
        if not b["codigoNota"]:
            continue
        for a in lista_antes:
            if id(a) in usados or a["porPeso"] != b["porPeso"]:
                continue
            if a["codigoNota"] and a["codigoNota"] == b["codigoNota"]:
                usados.add(id(a)); pares.append((a, b, 5)); break
    casados_b = {id(b) for _, b, _ in pares}
    for b in lista_agora:
        if id(b) in casados_b:
            continue
        restantes = [a for a in lista_antes
                     if id(a) not in usados and a["chave"] == b["chave"]]
        if not restantes:
            continue
        a, melhor = None, -1
        for cand in restantes:
            if cand["porPeso"] != b["porPeso"]:
                continue
            ka, kb = bool(cand["tamanho"][0]), bool(b["tamanho"][0])
            if ka and kb:
                nota = 4 if mesmo_tamanho(cand["tamanho"], b["tamanho"]) else 0
            elif not ka and not kb:
                nota = 1
            else:
                nota = 0
            if nota > melhor:
                melhor, a = nota, cand
        if a is None:
            continue
        usados.add(id(a)); pares.append((a, b, melhor))
    for a, b, melhor in pares:
        if melhor == 0:
            out["tamanhosDiferentes"].append({
                "nome": b["nome"], "marca": b["marca"],
                "categoria": b["categoria"],
                "tamanhoAnterior": rotulo_tamanho(a["tamanho"]),
                "tamanhoAtual": rotulo_tamanho(b["tamanho"]),
                "precoAnteriorCentavos": a["precoCentavos"],
                "precoAtualCentavos": b["precoCentavos"]})
            continue
        preco_antes, preco_agora = a["precoCentavos"], b["precoCentavos"]
        out["itens"].append({
            "nome": b["nome"], "marca": b["marca"],
            "categoria": b["categoria"],
            "precoAnteriorCentavos": preco_antes,
            "precoAtualCentavos": preco_agora,
            "precoEmbalagemAnteriorCentavos": a["precoCentavos"],
            "precoEmbalagemAtualCentavos": b["precoCentavos"],
            "diferencaCentavos": preco_agora - preco_antes,
            "porPeso": b["porPeso"],
            "codigoNota": b["codigoNota"] if melhor == 5 else "",
            "casouPorCodigo": melhor == 5,
            "tamanhoAnterior": rotulo_tamanho(a["tamanho"])
                or rotulo_tamanho(b["tamanho"]),
            "tamanhoAtual": rotulo_tamanho(b["tamanho"])
                or rotulo_tamanho(a["tamanho"])})
    return out
def cmd_comparativo():
    comp = comparativo_ultimas_mensais(ler())
    if comp["compras"] < 2:
        print("📈 Ainda nao da pra comparar: precisa de duas compras mensais.")
        return
    meses = ["janeiro","fevereiro","março","abril","maio","junho","julho",
             "agosto","setembro","outubro","novembro","dezembro"]
    nome_mes = lambda c: meses[int(c[5:7]) - 1]
    local = comp["localAtual"] if comp["localAnterior"] == comp["localAtual"] \
        else f"{comp['localAnterior']} → {comp['localAtual']}"
    print(f"📈 Comparativo — {nome_mes(comp['mesAnterior']).capitalize()} → "
          f"{nome_mes(comp['mesAtual'])} · {local} · preço que você pagou")
    caiu = sorted((i for i in comp["itens"] if i["diferencaCentavos"] < 0),
                  key=lambda i: i["diferencaCentavos"])
    subiu = sorted((i for i in comp["itens"] if i["diferencaCentavos"] > 0),
                   key=lambda i: -i["diferencaCentavos"])
    igual = [i for i in comp["itens"] if i["diferencaCentavos"] == 0]
    print(f"Dos itens que repetiram nas duas compras mensais, "
          f"{len(caiu)} caíram e {len(subiu)} " + ("subiu." if len(subiu)==1 else "subiram."))
    for titulo, itens, sinal in (("▼ CAIU", caiu, "▼"), ("▲ SUBIU", subiu, "▲"),
                                 ("= MESMO PREÇO", igual, "=")):
        if not itens: continue
        print(titulo)
        for i in itens:
            detalhe = ((f"{i['tamanhoAtual']} · "
                        if i.get("tamanhoAtual") else "")
                       + f"{fmt(i['precoAnteriorCentavos'])} → "
                       + f"{fmt(i['precoAtualCentavos'])}")
            print(f"  {emoji_item(i['nome'], i['categoria'])} "
                  f"{nome_com_marca(i['nome'], i['marca'])}: {detalhe}  "
                  f"{sinal} {fmt(abs(i['diferencaCentavos']))}")
    # Su 16/12/2026: sem comparacao, nao aparece (Downy fora da aba)
def cmd_preco(nome):
    nome_item, marca_falada = extrair_marca(nome)
    e = ler()
    marcas = marcas_do_item(e, nome_item)
    tem_sem_marca = bool(serie_precos(e, nome_item, ""))
    if not marcas and not tem_sem_marca:
        ref = referencia(e, nome_item, marca_falada)
        print(f"Sem compra registrada de {nome_com_marca(nome_item, marca_falada)}."
              + (f" Referencia atual: {fmt(ref)} cada." if ref else ""))
        return
    # marca pedida na frase, senao todas (uma serie por marca)
    alvo = [marca_falada] if marca_falada else marcas + ([""] if tem_sem_marca else [])
    for marca in alvo:
        serie = serie_precos(e, nome_item, marca)
        if serie: _imprimir_serie(nome_item, marca, serie)
    comp = comparativo_marcas(e, nome_item)
    if len(comp) > 1:
        print("Comparando as marcas no mesmo tamanho (ultimo preco):")
        vistos_tamanho = set()
        for linha_comp in comp:
            (marca, ultimo, mes_u, local_u, menor, mes_m, local_m,
             tipo_u, tipo_m, tam_chave, tam_u, tam_m) = linha_comp
            trofeu = tam_chave not in vistos_tamanho
            vistos_tamanho.add(tam_chave)
            print(f"  {'🏆' if trofeu else '·'} {marca or 'Sem marca'} — ultimo {fmt(ultimo)}"
                  + (f" · {tam_u}" if tam_u else "")
                  + f" ({mes_u}" + (f" no {local_u}" if local_u else "") + ")"
                  f" · menor ja pago {fmt(menor)} ({mes_m}"
                  + (f" no {local_m}" if local_m else "") + ")"
                  + f" · {flag_tipo(tipo_u)}")
def cmd_marca(args):
    if len(args) < 2:
        print('Uso: cli.py marca "cafe" "Caboclo"'); return
    nome, _ = extrair_marca(args[0]); marca = marca_padrao(" ".join(args[1:]))
    e = ler()
    if definir_marca_preferida(e, nome, marca):
        gravar(e); print(f"Marca preferida de {nome}: {marca} ✓")
    else:
        print(f"Nao achei {nome} na lista/estoque/falta.")
def definir_tamanho_historico(e, nome, marca, tamanho_texto, mes=""):
    """Correcao da Su (16/12/2026: Downy dez e 1,2L, nao 500ml):
    grava tamanhoEmbalagem no item arquivado mais recente do
    item+marca (ou do mes pedido) e regrava a referencia por tamanho.
    Nao muda preco/total nenhum."""
    tam = tamanho_embalagem(tamanho_texto)
    if not tam[0]:
        return None
    alvo = None
    for r in sorted(historico_visivel(e), key=lambda r: r.get("data", 0)):
        if mes and time.strftime("%Y-%m", time.localtime(
                r.get("data", 0) / 1000)) != mes:
            continue
        for it in r.get("itens", []):
            if sem_acento(nome_exibicao(it)) != sem_acento(nome_padrao(nome)):
                continue
            if marca and sem_acento(marca_exibicao(it)) != \
                    sem_acento(marca_padrao(marca)):
                continue
            alvo = (r, it)
    if alvo is None:
        return None
    r, it = alvo
    it["tamanhoEmbalagem"] = tam[2]
    it["atualizadoEm"] = int(time.time() * 1000)
    r["atualizadoEm"] = int(time.time() * 1000)
    gravar_referencia(e, nome_exibicao(it), marca_exibicao(it),
                      preco_pago_unit(it), tam[3])
    return it
def cmd_tamanho(args):
    if len(args) < 2:
        print('Uso: cli.py tamanho "amaciante downy" "1,2l" [AAAA-MM]')
        return
    nome, marca = extrair_marca(args[0])
    mes = args[2] if len(args) > 2 else ""
    e = ler()
    it = definir_tamanho_historico(e, nome, marca, args[1], mes)
    if it is None:
        print(f"Nao achei {nome_com_marca(nome, marca)} no historico"
              + (f" de {mes}." if mes else "."))
        return
    gravar(e)
    print(f"Tamanho de {rotulo_item(it)}: {it['tamanhoEmbalagem']} ✓ "
          f"(comparativo agora considera a embalagem)")
def cmd_peguei(textos):
    """Registra compra com marca pelo chat: peguei "3 cafe Caboclo por 15 cada"."""
    e = ler()
    for texto in textos:
        s = sem_acento(texto)
        m = re.search(r"(\d+(?:[,.]\d{2})?)\s*(?:reais)?\s*(cada|no total)?\s*$", s)
        preco = total = None; resto = texto
        if m and ("por" in s or "cada" in s or "total" in s or "," in m.group(1)):
            valor = round(float(m.group(1).replace(".", "").replace(",", ".")) * 100)
            if m.group(2) == "no total": total = valor
            else: preco = valor
            resto = re.sub(r"\b(por|a)\s+[\d.,]+.*$", "", texto, flags=re.I)
            resto = re.sub(r"[,\s]+[\d.,]+\s*(reais)?\s*(cada|no total)?\s*$", "", resto, flags=re.I)
        resto = re.sub(r"^(muse[,\s]+)?(comprei|peguei|anota)\s+", "", resto, flags=re.I)
        qtd, nome_bruto = interpretar(resto)
        nome, marca = extrair_marca(nome_bruto)
        item = next((i for i in e["itens"] if not i.get("excluido")
                     and sem_acento(i["nome"]) == sem_acento(nome)), None)
        marca_compra = marca or (marca_preferida(item) if item else "")
        ref = referencia_gondola_anterior(e, nome, marca_compra)
        if item is None:
            item = {"id": str(uuid.uuid4()), "nome": nome, "marca": marca_compra,
                    "marcaPreferida": marca_compra, "categoria": categoria(nome),
                    "qtd": qtd, "unidade": "", "precoRefCentavos": ref,
                    "precoCentavos": 0, "totalCentavos": None, "porPeso": False,
                    "pesoGramas": 0, "precoKgCentavos": 0, "status": "pendente",
                    "infiltrado": True, "excluido": False,
                    "atualizadoEm": int(time.time()*1000)}
            e["itens"].append(item)
        item["qtd"] = qtd; item["status"] = "peguei"
        if marca_compra: item["marca"] = marca_compra
        if marca:
            item["marcaPreferida"] = marca
            definir_marca_preferida(e, nome, marca)
        if total is not None:
            item["totalCentavos"] = total
            item["precoCentavos"] = round(total / max(1, qtd))
        elif preco:
            item["precoCentavos"] = preco; item["totalCentavos"] = None
        item["atualizadoEm"] = int(time.time()*1000)
        pago = item.get("precoCentavos", 0)
        comp = ""
        if pago and ref and pago != ref:
            comp = (f" — gondola {'caiu' if pago < ref else 'subiu'} {fmt(abs(pago-ref))}"
                    f" vs ultima vez {fmt(ref)}")
        print(f"✓ {qtd}× {nome_com_marca(nome, marca_compra)}"
              + (f" — {fmt(pago)} cada = {fmt(subtotal(item))}" if pago else "")
              + comp
              + ("" if marca_compra else " · qual a marca? (oscilacao e por marca)"))
    gravar(e)

def cmd_historico(args=None):
    args = args or []
    ano_mes = next((a for a in args if re.match(r"^\d{4}-\d{2}$", a)), None)
    filtro = next((a for a in args if a in ("mensal", "extra")), None)
    e = ler(); compras = [r for r in historico_visivel(e)
        if (not ano_mes or time.strftime("%Y-%m", time.localtime(r["data"]/1000)) == ano_mes)
        and (not filtro or tipo_compra(r) == ("mensal" if filtro == "mensal" else "por-fora")
             or tipo_compra(r) == "mista")]
    for r in compras:
        data = time.strftime("%d/%m/%Y %H:%M", time.localtime(r["data"]/1000))
        local = local_do_registro(r)
        selo = "  📷 QR confirmado (travada)" if compra_travada_qr(r) else ""
        print(f"{data}  {flag_tipo(tipo_compra(r))}  {fmt(r['totalCentavos'])}"
              + (f"  📍 {local}" if local else "")
              + f"  (🛒 {fmt(mensal_da_compra(r))} · 🧺 {fmt(extra_da_compra(r))}; "
              f"{len(r.get('itens',[]))} itens, "
              f"infiltrados {fmt(r.get('infiltradosCentavos',0))}, desconto {fmt(r.get('descontoCentavos',0))}){selo}")
        sem_dono = desconto_sem_dono(r)
        if sem_dono:
            print(f"    🏷️ Desconto sem item identificado − {fmt(sem_dono)}")
        for it in r.get("itens", []):
            if desconto_item(it):
                print(f"    {rotulo_item(it)}: cheio {fmt(preco_cheio_unit(it))} cada"
                      f" · {linha_desconto_item(it)}")
    if not compras: print("Nenhuma compra fechada ainda." if not ano_mes else f"Nenhuma compra em {ano_mes}.")
def cmd_compra_editar(args):
    if not args: print("Uso: cli.py compra-editar <id> [local=X] [desconto=1,98] [data=13/12/2026]"); return
    e = ler(); kw = {}
    for a in args[1:]:
        if a.startswith("local="): kw["local"] = a[6:]
        elif a.startswith("desconto="):
            kw["desconto"] = round(float(a[9:].replace(".", "").replace(",", ".")) * 100)
        elif a.startswith("data="):
            kw["data"] = int(time.mktime(time.strptime(a[5:], "%d/%m/%Y")) * 1000)
    if editar_compra_manual(e, args[0], **kw):
        gravar(e); print("Compra manual atualizada ✓")
    else:
        print("Nao editei: compra confirmada por QR e travada (ou id nao achado).")
def cmd_compra_excluir(args):
    if not args: print("Uso: cli.py compra-excluir <id>"); return
    e = ler()
    if excluir_compra_manual(e, args[0]):
        gravar(e); print("Compra manual excluida ✓")
    else:
        print("Nao exclui: compra confirmada por QR e travada (ou id nao achado).")
def cmd_compra_tipo(args):
    if len(args) < 2 or args[1] not in ("mensal", "extra"):
        print('Uso: cli.py compra-tipo <id> mensal|extra'); return
    e = ler()
    r = next((x for x in e.get("historico", []) if x.get("id") == args[0]), None)
    if r is None or r.get("excluido"):
        print("Nao reclassifiquei: id nao achado.")
        return
    # SO a classificacao Mensal x Extra (decisao da Su, nota antiga);
    # item/valor/local/data de QR continuam travados
    tipo = "mensal" if args[1] == "mensal" else "por-fora"
    for it in r.get("itens", []):
        it["classe"] = tipo; it["classeManual"] = True; it["infiltrado"] = False
    aplicar_tipo_compra(r); r["atualizadoEm"] = int(time.time()*1000)
    gravar(e); print(f"Compra reclassificada: {flag_tipo(tipo)} ✓")
def cmd_destino(args):
    if len(args) < 2 or args[-1] not in ("mensal", "semanal", "nao"):
        print('Uso: cli.py destino "item" mensal|semanal|nao'); return
    e = ler(); nome = " ".join(args[:-1])
    definir_destino_item(e, nome, args[-1]); gravar(e)
    print(f"Destino de {nome_padrao(nome)}: {args[-1]} ✓")
def cmd_promocoes():
    e = ler(); cands = candidatos_promocao(e)
    if not cands:
        print("Nenhum item extra repetido esperando decisao."); return
    for c in cands:
        print(f"🧺 {c['nome']} entrou {c['vezes']}x como extra — "
              f"virou mensal ou semanal? (cli.py destino \"{c['nome']}\" mensal|semanal|nao)")
def cmd_total_mes(arg):
    e = ler(); ano_mes = arg or time.strftime("%Y-%m")
    total = sum(r["totalCentavos"] for r in historico_visivel(e)
                if time.strftime("%Y-%m", time.localtime(r["data"]/1000)) == ano_mes)
    compras_mes = [r for r in historico_visivel(e)
                if time.strftime("%Y-%m", time.localtime(r["data"]/1000)) == ano_mes]
    mensal = sum(mensal_da_compra(r) for r in compras_mes)
    extra = sum(extra_da_compra(r) for r in compras_mes)
    print(f"Total de {ano_mes}: {fmt(total)} · 🛒 Mensal {fmt(mensal)} · 🧺 Extra {fmt(extra)}")
if __name__ == "__main__":
    cmd = sys.argv[1] if len(sys.argv) > 1 else "listar"
    if cmd == "listar": cmd_listar()
    elif cmd == "adicionar": cmd_adicionar(sys.argv[2:])
    elif cmd == "remover": cmd_remover(sys.argv[2:])
    elif cmd == "falta": cmd_falta()
    elif cmd == "falta-adicionar": cmd_falta_adicionar(sys.argv[2:])
    elif cmd == "falta-jogar": cmd_falta_jogar(sys.argv[2:])
    elif cmd == "falta-comprei":
        e = ler()
        for arg in sys.argv[2:]:
            nome, unidades, peso = arg, None, 0
            if "=" in arg:  # "cenoura=3un,390g" (item por peso)
                nome, resto = arg.split("=", 1)
                for parte in resto.split(","):
                    m = re.fullmatch(r"(\d+)un", parte.strip())
                    if m: unidades = int(m.group(1))
                    m = re.fullmatch(r"(\d+)g", parte.strip())
                    if m: peso = int(m.group(1))
            print(comprar_falta(e, nome, unidades, peso)
                  or f"nao estava na falta: {nome}")
        gravar(e)
    elif cmd == "limite": cmd_limite(sys.argv[2] if len(sys.argv)>2 else None)
    elif cmd == "local": cmd_local(sys.argv[2:])
    elif cmd == "apelido": cmd_apelido(sys.argv[2:])
    elif cmd == "gasto-local": cmd_gasto_local(sys.argv[2:])
    elif cmd == "produto": cmd_produto(sys.argv[2])
    elif cmd == "publicar": cmd_publicar(sys.argv[2], sys.argv[3], sys.argv[4])
    elif cmd == "publicar-pc": cmd_publicar_pc(sys.argv[2], sys.argv[3])
    elif cmd == "pc-link": cmd_pc_link()
    elif cmd == "historico": cmd_historico(sys.argv[2:])
    elif cmd == "compra-tipo": cmd_compra_tipo(sys.argv[2:])
    elif cmd == "destino": cmd_destino(sys.argv[2:])
    elif cmd == "promocoes": cmd_promocoes()
    elif cmd == "historico-meses": cmd_historico_meses()
    elif cmd == "preco": cmd_preco(" ".join(sys.argv[2:]))
    elif cmd == "comparativo": cmd_comparativo()
    elif cmd == "marca": cmd_marca(sys.argv[2:])
    elif cmd == "tamanho": cmd_tamanho(sys.argv[2:])
    elif cmd == "peguei": cmd_peguei(sys.argv[2:])
    elif cmd == "total-mes": cmd_total_mes(sys.argv[2] if len(sys.argv)>2 else None)
    elif cmd == "qr": cmd_qr(sys.argv[2:])
    elif cmd == "qr-arquivar": cmd_qr(sys.argv[2:], arquivar=True)
    elif cmd == "compra-editar": cmd_compra_editar(sys.argv[2:])
    elif cmd == "compra-excluir": cmd_compra_excluir(sys.argv[2:])
    elif cmd == "receitas": cmd_receitas()
    elif cmd == "receita-adicionar": cmd_receita_adicionar(sys.argv[2:])
    elif cmd == "receita-faltas": cmd_receita_faltas(sys.argv[2:])
    elif cmd == "receita-excluir": cmd_receita_excluir(sys.argv[2:])
    elif cmd == "pre-lista": cmd_pre_lista(sys.argv[2:])
    elif cmd == "estoque": cmd_estoque()
    elif cmd == "estoque-limpar": cmd_estoque_limpar()
    elif cmd == "estoque-definir": cmd_estoque_definir(sys.argv[2:])
    elif cmd == "estoque-usar": cmd_estoque_usar(sys.argv[2:])
    elif cmd == "meta": cmd_meta(sys.argv[2:])
    elif cmd == "minimo": cmd_minimo(sys.argv[2:])
    elif cmd == "conferencia": cmd_conferencia()
    elif cmd == "foto-cupom": cmd_foto_cupom(sys.argv[2:])
    elif cmd == "diagnostico": cmd_diagnostico(sys.argv[2:])
    elif cmd == "estado": print(json.dumps(ler(), ensure_ascii=False, indent=1))
    else: print(__doc__); sys.exit(2)

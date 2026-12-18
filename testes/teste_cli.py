#!/usr/bin/env python3
"""Testes puros da CLI: local da compra e gasto por local."""
import importlib.util, os, sys, time
spec = importlib.util.spec_from_file_location(
    "cli", os.path.join(os.path.dirname(__file__), "..", "backend", "cli.py"))
cli = importlib.util.module_from_spec(spec); spec.loader.exec_module(cli)
ok = falhas = 0
def eq(esp, obt, nome):
    global ok, falhas
    if esp == obt: ok += 1
    else: falhas += 1; print(f"FALHOU {nome}: esperado={esp} obtido={obt}")
agora = int(time.time()*1000); mes = time.strftime("%Y-%m")
e = {"itens": [], "historico": [
    {"data": agora, "totalCentavos": 32465, "local": "Assaí", "mercado": "Assaí", "itens": []},
    {"data": agora, "totalCentavos": 10000, "mercado": "Atacadão", "itens": []},
    {"data": agora, "totalCentavos": 5000, "local": "Assaí", "itens": []},
    {"data": agora, "totalCentavos": 7000, "itens": []},
    {"data": agora - 40*86400*1000, "totalCentavos": 99999, "local": "Assaí", "itens": []}],
  "locaisUsados": []}
grupos = cli.gasto_por_local(e, mes)
eq((37465, 2), grupos["Assaí"], "gasto assai no mes soma e conta")
eq((10000, 1), grupos["Atacadão"], "gasto atacadao no mes (campo mercado antigo)")
eq((7000, 1), grupos["Sem local"], "sem local agrupado")
eq("Assaí", list(grupos)[0], "ordenado por maior gasto")
eq((137464, 3), cli.gasto_por_local(e)["Assaí"], "gasto assai em tudo")
cli.definir_local(e, "Assaí")
eq("Assaí", e["localCompra"], "definir local")
eq(["Assaí"], e["locaisUsados"], "usados registra")
cli.definir_local(e, "Atacadão"); cli.definir_local(e, "assai")
eq(["assai", "Atacadão"], e["locaisUsados"], "usados sem duplicar, recente primeiro")
eq(["assai", "Atacadão"], cli.locais_sugeridos(e)[:2], "sugestoes recentes primeiro")
cli.definir_local(e, "")
eq("", e["localCompra"], "limpar local")
eq("Ulisses", cli.apelido_local(e, "Ulisses Alves Domingues E Cia"), "apelido padrao primeiro nome")
eq("Mercadinho", cli.definir_apelido_local(e, "Ulisses Alves Domingues E Cia", "Mercadinho"), "apelido editavel cli")
eq("Ulisses", cli.definir_apelido_local(e, "Ulisses Alves Domingues E Cia", ""), "apelido limpo cli")

# fantasma de fonetica: "Olhos de soja" lapidado na leitura/fusao
e_fantasma = {"itens": [
    {"id": "oleo", "nome": "Óleo", "categoria": "Mercearia", "qtd": 2,
     "precoRefCentavos": 755, "totalCentavos": 1510, "status": "pendente",
     "excluido": False, "marcaPreferida": "Vitaliv"},
    {"id": "fantasma", "nome": "Olhos de soja", "categoria": "Outros", "qtd": 2,
     "precoRefCentavos": 0, "totalCentavos": None, "status": "pendente",
     "excluido": False, "marcaPreferida": "Soya"}],
  "historico": [], "faltas": []}
eq(1, cli.deduplicar(e_fantasma), "cli deduplicar mata fantasma olhos")
eq(["Óleo"], [i["nome"] for i in e_fantasma["itens"] if not i["excluido"]],
   "cli sobra so oleo vitaliv")
eq(0, cli.deduplicar(e_fantasma), "cli deduplicar fantasma de novo nao mexe")

# item SEM NOME (16/12/2026: PC resetava o form antes de salvar e
# alho/cebola/cheiro verde viraram "1x " na Falta): lapide em toda lista
e_sem_nome = {"itens": [{"id": "a", "nome": "  ", "excluido": False},
                        {"id": "b", "nome": "Alho", "excluido": False}],
  "faltas": [{"id": "c", "nome": "", "categoria": "Outros", "qtd": 1,
              "excluido": False, "atualizadoEm": 9999999999999},
             {"id": "d", "nome": "Cebola", "categoria": "Hortifruti",
              "qtd": 1, "excluido": False}],
  "estoque": [{"id": "e", "nome": "", "excluido": False}],
  "receitas": [{"id": "f", "nome": " ", "excluido": False}],
  "historico": []}
eq(4, cli.deduplicar(e_sem_nome), "cli deduplicar mata sem nome em toda lista")
eq(["Alho"], [i["nome"] for i in e_sem_nome["itens"] if not i["excluido"]],
   "cli sem nome sobra alho")
eq(["Cebola"], [f["nome"] for f in e_sem_nome["faltas"] if not f["excluido"]],
   "cli sem nome sobra cebola na falta")
eq(0, cli.deduplicar(e_sem_nome), "cli sem nome de novo nao mexe")
eq("Hortifruti", cli.categoria("Alho"), "cli alho hortifruti")
eq("Hortifruti", cli.categoria("Cebola"), "cli cebola hortifruti")
eq("Hortifruti", cli.categoria("Cheiro verde"), "cli cheiro verde hortifruti")

# QR: casamento, arquivar, dedupe, infiltrado
eq(True, cli.casa_com_lista("FEIJAO CARIOCA 1KG", "Feijão"), "qr casa feijao")
eq(False, cli.casa_com_lista("REQUEIJAO CREMOSO 200G", "Café"), "qr requeijao infiltrado")
eq("1"*44, cli.extrair_chave("https://x?p=" + "1"*44 + "|3|1"), "extrair chave url")
e2 = {"itens": [{"id": "base-feijao", "nome": "Feijão", "categoria": "Mercearia", "qtd": 3,
                 "precoRefCentavos": 749, "status": "pendente", "excluido": False},
                {"id": "base-arroz", "nome": "Arroz", "categoria": "Mercearia", "qtd": 1,
                 "precoRefCentavos": 2129, "status": "pendente", "excluido": False}],
      "historico": [], "faltas": [], "referencias": {}, "limiteCentavos": 30000}
nota = {"ok": True, "local": "Assaí", "emitente": "SENDAS", "data": agora,
        "chaveHash": "hash1", "subtotalCentavos": 3737, "descontoCentavos": 0,
        "totalCentavos": 3737,
        "itens": [{"nome": "FEIJAO CARIOCA 1KG", "qtd": 3, "precoCentavos": 749,
                   "totalCentavos": 2247, "porPeso": False, "pesoGramas": 0, "codigo": "1"},
                  {"nome": "REQUEIJAO CREMOSO 200G", "qtd": 1, "precoCentavos": 1490,
                   "totalCentavos": 1490, "porPeso": False, "pesoGramas": 0, "codigo": "9"}]}
reg = cli.arquivar_nota(e2, nota)
eq(1490, reg["infiltradosCentavos"], "cli qr infiltrado")
eq(["Arroz"], [i["nome"] for i in e2["itens"] if not i.get("excluido")],
   "cli qr fechar mantem faltante")
eq(True, any(i["nome"] == "Feijão" and i.get("excluido")
             for i in e2["itens"]), "cli qr casado vira lapide")
eq(None, cli.arquivar_nota(e2, nota), "cli qr dedupe hash")
eq(1, len(e2["historico"]), "cli qr historico 1")
# oscilacao mes a mes: dez cenoura 3,00 -> jan 2,00
e3 = {"historico": [
    {"data": agora - 40*86400*1000, "totalCentavos": 300, "local": "Assaí",
     "itens": [{"nome": "Cenoura", "qtd": 1, "precoCentavos": 300, "totalCentavos": 300}]},
    {"data": agora, "totalCentavos": 200, "local": "Atacadão",
     "itens": [{"nome": "CENOURA KG", "qtd": 1, "precoCentavos": 200, "totalCentavos": 200}]}]}
serie = cli.serie_precos(e3, "cenoura")
eq(2, len(serie), "serie cenoura 2 meses")
eq(200, list(serie.values())[-1][0], "serie cenoura jan 2,00")
# receitas + pre-lista
e4 = {"itens": [{"id": "a", "nome": "Arroz", "categoria": "Mercearia", "qtd": 1,
                 "status": "pendente", "excluido": False}],
      "historico": [{"data": agora, "totalCentavos": 32465, "itens": [
          {"nome": "Café", "qtd": 1, "precoCentavos": 1889, "totalCentavos": 1889},
          {"nome": "Cenoura", "qtd": 1, "infiltrado": True,
           "precoCentavos": 253, "totalCentavos": 253}]}],
      "faltas": [], "referencias": {}}
eq("Bife à parmegiana", cli.receitas(e4)[0]["nome"], "receita exemplo cli")
pre = cli.gerar_pre_lista(e4)
nomes_pre = [i["nome"] for i in pre["itens"]]
eq(["Arroz"], nomes_pre, "prelista so mensal cli (cafe so no historico fora)")
eq([], pre["sugestoes"], "prelista sem infiltrado cli")
n = cli.aplicar_pre_lista(e4)
eq(1, n, "prelista aplicada cli")
eq(True, all(i["totalCentavos"] is None and i["precoCentavos"] == 0 for i in e4["itens"]),
   "lista mensal sem valores cli")

# estoque cli
e5 = {"itens": [{"id": "m", "nome": "Molho de tomate", "categoria": "Mercearia", "qtd": 10,
                 "status": "pendente", "excluido": False}],
      "historico": [], "faltas": [], "referencias": {}}
cli.definir_estoque(e5, "Molho de tomate", tem=8, meta=10)
eq(2, cli.precisa_comprar(cli.achar_estoque(e5, "molho de tomate")), "cli meta10 tem8 comprar2")
pre5 = cli.gerar_pre_lista(e5)
molho_pre = [i for i in pre5["itens"] if i["nome"] == "Molho de tomate"][0]
eq(2, molho_pre["qtd"], "cli prelista comprar 2"); eq(8, molho_pre["tem"], "cli prelista tem 8")
# baixa "usei tal coisa" ditada no chat (estoque-usar)
cli.definir_variante_estoque(e5, "Molho de tomate", "", tem=0)
cli.definir_variante_estoque(e5, "Molho de tomate", "Predilecta", tem=8)
cli.definir_variante_estoque(e5, "Molho de tomate", "Quero", tem=2)
r = cli.baixar_estoque(e5, "Molho de tomate", "", 1)
eq(1, r["baixado"], "cli baixa sem marca baixado")
eq("Predilecta", r["marca_baixada"], "cli baixa maior variante")
eq(9, r["total_depois"], "cli baixa total depois")
# marca dita filtra: so baixa dela, nao completa da outra
r = cli.baixar_estoque(e5, "Molho de tomate", "Quero", 99)
eq(2, r["baixado"], "cli baixa marca nao espalha")
eq(7, r["total_depois"], "cli baixa marca nao toca outra")
r = cli.baixar_estoque(e5, "Molho de tomate", "", 99)
eq(7, r["baixado"], "cli baixa nunca abaixo de zero")
eq(0, r["total_depois"], "cli baixa zerou")
eq(None, cli.baixar_estoque(e5, "Inexistente", "", 1), "cli baixa fora null")
cli.definir_estoque(e5, "Café", tem=5, meta=1)
pre5 = cli.gerar_pre_lista(e5)
eq(False, any(i["nome"] == "Café" for i in pre5["cheios"]+pre5["itens"]), "cli cafe fora da mensal nao entra")
eq(False, any(i["nome"] == "Café" for i in pre5["itens"]), "cli cafe nao compra")

# v1.5 trava QR na CLI + excluir receita + categorias
eq(True, cli.compra_travada_qr(reg), "cli qr travada")
eq(False, cli.editar_compra_manual(e2, reg["id"], local="Outro"), "cli qr nao edita")
eq("Assaí", reg["local"], "cli qr local intacto")
eq(False, cli.excluir_compra_manual(e2, reg["id"]), "cli qr nao exclui")
e6 = {"historico": [{"id": "m1", "data": agora, "local": "Assaí", "mercado": "Assaí",
                     "subtotalCentavos": 2129, "descontoCentavos": 0,
                     "totalCentavos": 2129, "itens": []}]}
eq(True, cli.editar_compra_manual(e6, "m1", local="Atacadão", desconto=129), "cli manual edita")
eq(2000, e6["historico"][0]["totalCentavos"], "cli manual total recalcula")
eq(True, cli.excluir_compra_manual(e6, "m1"), "cli manual exclui")
# excluir compra vira lapide: some das leituras, nao ressuscita
eq(True, e6["historico"][0]["excluido"], "cli excluir vira lapide")
eq([], cli.historico_visivel(e6), "cli excluida some do historico visivel")
eq(False, cli.excluir_compra_manual(e6, "m1"), "cli excluir de novo recusa")
eq({}, cli.gasto_por_local(e6), "cli excluida fora do gasto por local")
e6b = {"historico": [dict(e6["historico"][0], excluido=False, atualizadoEm=1)]}
cli._proteger_completar(e6b, e6)
eq(True, e6b["historico"][0]["excluido"],
   "cli lapide do servidor nao ressuscita na gravacao")
e7 = {"itens": [{"nome": "Leite", "categoria": "Mercearia", "qtd": 2, "excluido": False}],
      "estoque": [], "faltas": [{"nome": "Alho", "categoria": "Outros", "excluido": False}],
      "historico": [], "referencias": {}}
cli.definir_estoque(e7, "Leite", tem=0, meta=2)
eq("Mercearia", cli.achar_estoque(e7, "leite")["categoria"], "cli estoque categoria da lista")
cli.definir_estoque(e7, "Creme de leite", tem=3, meta=3)
eq("Frios", cli.achar_estoque(e7, "creme de leite")["categoria"], "cli creme de leite frios")
cli.garantir_categorias(e7)
eq("Hortifruti", e7["faltas"][0]["categoria"], "cli falta alho hortifruti")
eq(1, cli.excluir_receita(e4, "parmegiana"), "cli excluir receita")
eq([], cli.receitas(e4), "cli receita excluida some")
# fronteira de palavra: "maca" dentro de "macarrao" nao e hortifruti
eq("Mercearia", cli.categoria("macarrão parafuso"), "cli categoria macarrao mercearia")
eq("Hortifruti", cli.categoria("maçã"), "cli categoria maca hortifruti")
eq(("Atum sólido", "Robinson Crusoe"),
   cli.extrair_marca("atum sólido robinson crusoe"), "cli marca robinson crusoe")
eq("Atum", cli.nome_padrao("atum"), "cli padrao atum")
eq("Óleo composto", cli.nome_padrao("oleo composto"), "cli padrao oleo")
eq("Tang limão", cli.nome_padrao("tang limão"), "cli padrao marca")
eq("Bolacha do Heitor", cli.nome_padrao("bolacha do Heitor"), "cli padrao nome proprio")
e8 = {"itens": [], "estoque": [], "faltas": [], "historico": [
  {"id": "h1", "data": agora, "itens": [
    {"nome": "atum", "categoria": "Mercearia", "qtd": 1, "infiltrado": False}]}],
  "referencias": {}}
pre8 = cli.gerar_pre_lista(e8)
eq([], pre8["itens"], "cli prelista so mensal, historico fora")
cli.definir_estoque(e8, "creme de leite", tem=3, meta=3)
eq("Creme de leite", cli.achar_estoque(e8, "CREME DE LEITE")["nome"], "cli estoque padrao")
# MARCA: extracao, serie por marca, comparativo, base 13/12, qr
eq(("Café", "Caboclo"), cli.extrair_marca("cafe caboclo"), "cli marca cafe caboclo")
eq(("Molho de tomate", "Predilecta"), cli.extrair_marca("molho predilecta"), "cli marca molho")
eq(("Café", ""), cli.extrair_marca("cafe"), "cli sem marca")
eq(("Tang limão", ""), cli.extrair_marca("tang limao"), "cli tang nao sai")
eq(("Café", "Caboclo"), cli.item_marca_da_nota("CAFE CABOC POUCH 500"), "cli nota cafe")
eq(("Molho de tomate", "Predilecta"), cli.item_marca_da_nota("M TOM PREDILECT 300G"), "cli nota molho")
eq(("", ) if False else ("Cenoura", ""), cli.item_marca_da_nota("CENOURA kg"), "cli nota cenoura sem marca")
dez = 1797174000000; jan = dez + 31*86400*1000
e9 = {"itens": [{"id": "base-cafe", "nome": "Café", "categoria": "Mercearia", "qtd": 1,
                 "status": "pendente", "excluido": False}],
      "estoque": [], "faltas": [], "referencias": {},
      "historico": [
        {"id": "compra-base-2026-12-13", "data": dez, "totalCentavos": 32465,
         "local": "Assaí", "itens": [
           {"nome": "café", "qtd": 1, "precoCentavos": 1889, "totalCentavos": 1889},
           {"nome": "Cenoura", "qtd": 1, "precoCentavos": 253, "totalCentavos": 253}]},
        {"id": "jan-1", "data": jan, "totalCentavos": 3290, "local": "Atacadão",
         "itens": [
           {"nome": "Café", "marca": "Pilão", "qtd": 1, "precoCentavos": 1500, "totalCentavos": 1500},
           {"nome": "Café", "marca": "Caboclo", "qtd": 1, "precoCentavos": 1990, "totalCentavos": 1990}]}]}
eq(True, cli.garantir_marcas_base(e9) > 0, "cli marcas base preenche")
eq("Caboclo", cli.marca_do_item(e9["historico"][0]["itens"][0]), "cli base cafe caboclo")
eq("", cli.marca_do_item(e9["historico"][0]["itens"][1]), "cli base cenoura sem marca")
eq("Caboclo", cli.marca_preferida(e9["itens"][0]), "cli lista preferida caboclo")
eq(0, cli.garantir_marcas_base(e9), "cli marcas base idempotente")
eq(2, len(cli.serie_precos(e9, "cafe", "Caboclo")), "cli serie caboclo dez+jan")
eq(1, len(cli.serie_precos(e9, "cafe", "Pilão")), "cli serie pilao so jan")
comp9 = cli.comparativo_marcas(e9, "cafe")
eq("Pilão", comp9[0][0], "cli comparativo pilao mais barata")
eq(1889, comp9[1][4], "cli comparativo caboclo menor")
eq(1889, cli.referencia(e9, "Café", "Caboclo"), "cli referencia por marca")
eq(True, cli.definir_marca_preferida(e9, "cafe", "pilao"), "cli definir marca preferida")
eq("Pilão", cli.marca_preferida(e9["itens"][0]), "cli preferida virou pilao")
nota9 = {"ok": True, "local": "Assaí", "data": jan, "chaveHash": "hash-marca-cli",
         "subtotalCentavos": 3378, "descontoCentavos": 0, "totalCentavos": 3378,
         "itens": [
           {"nome": "CAFE CABOC POUCH 500", "qtd": 1, "precoCentavos": 1889, "totalCentavos": 1889},
           {"nome": "M TOM PREDILECT 300G", "qtd": 10, "precoCentavos": 159, "totalCentavos": 1590}]}
e9["itens"].append({"id": "base-molho", "nome": "Molho de tomate", "categoria": "Mercearia",
                    "qtd": 10, "status": "pendente", "excluido": False})
reg9 = cli.arquivar_nota(e9, nota9, fechar_lista=False)
eq("Caboclo", cli.marca_do_item(reg9["itens"][0]), "cli qr cafe caboclo")
eq("Predilecta", cli.marca_do_item(reg9["itens"][1]), "cli qr molho predilecta")
eq(0, reg9["infiltradosCentavos"], "cli qr marca casa sem infiltrado")

# mensal x extra (flag da Su)
e10 = {"itens": [{"id": "base-cafe", "nome": "Café", "categoria": "Mercearia",
                  "qtd": 1, "status": "pendente", "excluido": False}],
       "estoque": [], "faltas": [], "referencias": {},
       "historico": [
         {"id": "compra-base-2026-12-13", "data": dez, "totalCentavos": 32465,
          "subtotalCentavos": 33663, "descontoCentavos": 1198,
          "infiltradosCentavos": 2622, "local": "Assaí", "itens": [
            {"nome": "Café", "qtd": 1, "precoCentavos": 1889,
             "totalCentavos": 1889, "infiltrado": False},
            {"nome": "Cenoura", "qtd": 1, "precoCentavos": 2622,
             "totalCentavos": 2622, "infiltrado": True},
            {"nome": "Arroz", "qtd": 1, "precoCentavos": 29152,
             "totalCentavos": 29152, "infiltrado": False}]},
         {"id": "qr-hoje", "origem": "qr", "qrConfirmado": True,
          "data": dez + 2*86400*1000, "totalCentavos": 4378,
          "subtotalCentavos": 4378, "descontoCentavos": 0,
          "infiltradosCentavos": 4378, "local": "Mercadinho", "itens": [
            {"nome": "Neston", "qtd": 1, "precoCentavos": 1649,
             "totalCentavos": 1649, "infiltrado": True},
            {"nome": "Biscoito", "marca": "Marilan", "qtd": 2,
             "precoCentavos": 599, "totalCentavos": 1198, "infiltrado": True},
            {"nome": "Mini salgados", "qtd": 1, "precoCentavos": 1181,
             "totalCentavos": 1181, "infiltrado": True},
            {"nome": "Milho de pipoca", "qtd": 1, "precoCentavos": 350,
             "totalCentavos": 350, "infiltrado": True}]}]}
eq(True, cli.garantir_tipos(e10) >= 2, "cli migra tipos")
eq("por-fora", cli.tipo_compra(e10["historico"][1]), "cli hoje extra")
eq(4378, cli.extra_da_compra(e10["historico"][1]), "cli extra 43,78")
eq(0, e10["historico"][1]["infiltradosCentavos"], "cli extra sem infiltrado")
eq("mensal", cli.tipo_compra(e10["historico"][0]), "cli base mensal")
eq(32465, cli.mensal_da_compra(e10["historico"][0]), "cli mensal 324,65")
eq(2622, e10["historico"][0]["infiltradosCentavos"], "cli infiltrado mensal")
eq(0, cli.garantir_tipos(e10), "cli garantir tipos idempotente")
eq("🧺 Extra", cli.flag_tipo("por-fora"), "cli flag extra nome da Su")
serie_neston = cli.serie_precos(e10, "neston", "Nestlé")
eq(1, len(serie_neston), "cli serie inclui extra")
eq("por-fora", list(serie_neston.values())[0][3], "cli serie flag tipo")
# promocao + destino
e10["historico"].append(
    {"id": "extra-2", "data": jan, "totalCentavos": 1198,
     "subtotalCentavos": 1198, "descontoCentavos": 0, "local": "Mercadinho",
     "itens": [{"nome": "Biscoito", "marca": "Marilan", "qtd": 2,
                "precoCentavos": 599, "totalCentavos": 1198,
                "classe": "por-fora", "origem": "desconhecido",
                "infiltrado": False}]})
cli.aplicar_tipo_compra(e10["historico"][-1])
eq(1, len(cli.candidatos_promocao(e10)), "cli candidato promocao")
cli.definir_destino_item(e10, "Biscoito", "mensal")
eq(True, any(i["nome"] == "Biscoito" for i in e10["itens"]),
   "cli promovido entra no modelo")
eq(0, len(cli.candidatos_promocao(e10)), "cli promovido nao pergunta")
# nomes crus da nota + peso (print v1.11)
eq("Biscoito de manteiga", cli.item_marca_da_nota("Bisc marilan mantei")[0], "cli bisc limpo")
eq("Marilan", cli.item_marca_da_nota("Bisc marilan mantei")[1], "cli bisc marca")
eq("Neston vitaminas morango/pêssego/banana",
   cli.item_marca_da_nota("Neston vit mor/pe/b")[0], "cli neston limpo")
eq("Mini salgados mix de padaria",
   cli.item_marca_da_nota("Mini salgados mix kg pad")[0], "cli salgados limpo")
eq("Milho de pipoca argentino",
   cli.item_marca_da_nota("Milho pipoca argent kg")[0], "cli milho limpo")
item_cru = {"nome": "Mini salgados mix kg pad", "marca": "", "qtd": 1,
            "precoCentavos": 6490, "totalCentavos": 1181}
eq(182, cli.peso_gramas_item(item_cru), "cli peso calculado total/kg")
eq("0,182 kg", cli.fmt_peso_kg(182), "cli fmt peso kg")
eq("Mini salgados mix de padaria", cli.rotulo_item(item_cru), "cli rotulo limpo")
# desconto por item + comparativo pelo pago (cupom da Su)
mac = {"nome": "Macarrão", "marca": "Camil", "qtd": 4,
       "precoCentavos": 299, "totalCentavos": 1196, "descontoCentavos": 200}
eq(996, cli.pago_item(mac), "cli pago macarrao")
eq(249, cli.preco_pago_unit(mac), "cli pagou 2,49 cada")
eq("🏷️ Desconto no item − R$ 2,00 · pagou R$ 2,49 cada",
   cli.linha_desconto_item(mac), "cli linha desconto cupom")
reg_sem_dono = {"descontoCentavos": 500, "itens": [
    {"nome": "A", "qtd": 1, "precoCentavos": 1000, "totalCentavos": 1000},
    {"nome": "C", "qtd": 1, "precoCentavos": 2000, "totalCentavos": 2000,
     "descontoCentavos": 100}]}
eq(400, cli.desconto_sem_dono(reg_sem_dono), "cli sem dono = total - discriminado")
eq(0, cli.desconto_item(reg_sem_dono["itens"][0]), "cli sem discriminacao sem desconto")
eq(1000, cli.preco_pago_unit(reg_sem_dono["itens"][0]), "cli comparativo pelo cheio")
eq("", cli.linha_desconto_item(reg_sem_dono["itens"][0]), "cli sem linha inventada")
e_desc = {"historico": [{"id": "compra-base-2026-12-13", "data": jan,
    "descontoCentavos": 1198, "totalCentavos": 32465, "tipo": "mensal",
    "itens": [
        {"nome": "Macarrão", "marca": "Camil", "qtd": 4,
         "precoCentavos": 249, "totalCentavos": 996},
        {"nome": "Molho de tomate", "marca": "Predilecta", "qtd": 10,
         "precoCentavos": 145, "totalCentavos": 1450},
        {"nome": "Feijão", "marca": "Saboroso", "qtd": 3,
         "precoCentavos": 749, "totalCentavos": 2247,
         "descontoRateadoCentavos": 858}]}],
    "itens": [], "referencias": {}}
cli.garantir_descontos(e_desc)
its_base = e_desc["historico"][0]["itens"]
eq(299, its_base[0]["precoCentavos"], "cli base macarrao cheio")
eq(200, its_base[0]["descontoCentavos"], "cli base macarrao desconto")
eq(140, its_base[1]["descontoCentavos"], "cli base molho desconto")
eq(340, sum(cli.desconto_item(i) for i in its_base), "cli base so discriminados 3,40")
eq(False, "descontoRateadoCentavos" in its_base[2], "cli rateio antigo apagado")
eq(749, cli.preco_pago_unit(its_base[2]), "cli feijao preco cheio")
eq(858, cli.desconto_sem_dono(e_desc["historico"][0]), "cli resto 8,58 sem dono")
eq(1198, e_desc["historico"][0]["descontoCentavos"], "cli desconto total intacto")
eq(0, cli.garantir_descontos(e_desc), "cli migracao idempotente")
serie_mac = cli.serie_precos(e_desc, "Macarrão", "Camil")
ponto_mac = list(serie_mac.values())[0]
eq(249, ponto_mac[0], "cli oscilacao pelo pago")
eq(299, ponto_mac[5], "cli ponto cheio")
eq(200, ponto_mac[6], "cli ponto desconto")

# QR de compra JA arquivada completa os descontos (base Assai fecha 11,98)
e_comp = {"historico": [{"id": "compra-base-2026-12-13", "data": jan,
    "totalCentavos": 32465, "subtotalCentavos": 33663,
    "descontoCentavos": 1198, "local": "Assaí", "tipo": "mensal",
    "itens": [
        {"nome": "Macarrão", "marca": "Camil", "qtd": 4,
         "precoCentavos": 299, "totalCentavos": 1196, "descontoCentavos": 200},
        {"nome": "Molho de tomate", "marca": "Predilecta", "qtd": 10,
         "precoCentavos": 159, "totalCentavos": 1590, "descontoCentavos": 140},
        {"nome": "Feijão", "marca": "Saboroso", "qtd": 3,
         "precoCentavos": 749, "totalCentavos": 2247},
        {"nome": "Arroz", "qtd": 1, "precoCentavos": 2129,
         "totalCentavos": 2129}]}],
    "itens": [], "referencias": {}}
nota_comp = {"ok": True, "local": "Assaí", "data": jan,
    "chaveHash": "hash-assai-13", "subtotalCentavos": 33663,
    "descontoCentavos": 1198, "totalCentavos": 32465,
    "itens": [
        {"nome": "MAC CAMIL 500G PARAF", "qtd": 4, "precoCentavos": 299,
         "totalCentavos": 1196, "descontoCentavos": 200, "codigo": "7896024210111"},
        {"nome": "M TOM PREDILECT 300G", "qtd": 10, "precoCentavos": 159,
         "totalCentavos": 1590, "descontoCentavos": 140, "codigo": "7896"},
        {"nome": "FEIJ CAR SABOROSO 1K", "qtd": 3, "precoCentavos": 749,
         "totalCentavos": 2247, "descontoCentavos": 500, "codigo": "7896584300079"},
        {"nome": "ARROZ ASSAI CHEF 5KG", "qtd": 1, "precoCentavos": 2129,
         "totalCentavos": 2129, "descontoCentavos": 358, "codigo": "7897844303380"}]}
plano_comp = cli.plano_completar_compra_qr(e_comp, nota_comp)
eq(2, plano_comp["descontosNovos"], "cli plano 2 descontos novos")
eq(858, plano_comp["valorDescontosNovosCentavos"], "cli plano novos 8,58")
eq(0, plano_comp["descontoSemDonoDepoisCentavos"], "cli plano fecha sem dono")
eq(True, plano_comp["fechaDesconto"], "cli plano fecha desconto")
eq(True, "agora fecha os" in plano_comp["resumo"], "cli resumo fecha 11,98")
eq(0, cli.desconto_item(e_comp["historico"][0]["itens"][2]),
   "cli plano nao aplica ainda")
cli.completar_compra_qr(e_comp, nota_comp)
reg_comp = e_comp["historico"][0]
eq(1, len(e_comp["historico"]), "cli completar nao duplica")
eq(32465, reg_comp["totalCentavos"], "cli completar nao muda total")
eq(0, cli.desconto_sem_dono(reg_comp), "cli completar fecha sem dono")
eq(500, cli.desconto_item(reg_comp["itens"][2]), "cli feijao desconto entrou")
eq(582, cli.preco_pago_unit(reg_comp["itens"][2]), "cli feijao pelo pago")
eq("Assaí Chef", cli.marca_do_item(reg_comp["itens"][3]), "cli arroz marca")
eq("hash-assai-13", reg_comp["chaveHash"], "cli completar associa hash")
eq(0, len(cli.plano_completar_compra_qr(e_comp, nota_comp)["atualizacoes"]),
   "cli reler de novo nada novo")
eq(4, plano_comp["codigosGuardados"], "cli plano conta codigos")
eq(True, "4 itens" in plano_comp["resumoTecnico"], "cli resumo tecnico 1 linha")
eq(False, any("código da nota" in m for at in plano_comp["atualizacoes"]
              for m in at["mudancas"]), "cli sem codigo repetido na lista")

# reconhecimento da base sem hash: total bruto, data do escaneamento,
# emitente diferente do local (print da Su na v1.17)
e_rec = {"historico": [{"id": "compra-base-2026-12-13", "data": jan,
    "totalCentavos": 32465, "subtotalCentavos": 33663,
    "descontoCentavos": 1198, "local": "Assaí", "tipo": "mensal",
    "infiltradosCentavos": 2622,
    "itens": [
        {"nome": "Macarrão", "marca": "Camil", "qtd": 4,
         "precoCentavos": 299, "totalCentavos": 1196, "descontoCentavos": 200},
        {"nome": "Molho de tomate", "marca": "Predilecta", "qtd": 10,
         "precoCentavos": 159, "totalCentavos": 1590, "descontoCentavos": 140},
        {"nome": "Feijão", "marca": "Saboroso", "qtd": 3,
         "precoCentavos": 749, "totalCentavos": 2247},
        {"nome": "Arroz", "qtd": 1, "precoCentavos": 2129, "totalCentavos": 2129},
        {"nome": "Suco baunilha e limão", "marca": "Mid", "qtd": 3,
         "precoCentavos": 99, "totalCentavos": 297},
        {"nome": "Cenoura", "qtd": 1, "precoCentavos": 253,
         "totalCentavos": 253, "infiltrado": True},
        {"nome": "Margarina", "marca": "Supreme", "qtd": 1,
         "precoCentavos": 879, "totalCentavos": 879, "infiltrado": True},
        {"nome": "Requeijão", "marca": "Vigor", "qtd": 1,
         "precoCentavos": 1490, "totalCentavos": 1490, "infiltrado": True}]}],
    "itens": [], "referencias": {}}
nota_rec = {"ok": True, "emitente": "SENDAS DISTRIBUIDORA S/A", "local": "",
    "data": jan + 2*86400*1000, "chaveHash": "hash-assai-13",
    "subtotalCentavos": 33663, "descontoCentavos": 1198,
    "totalCentavos": 33663,
    "itens": [
        {"nome": "MAC CAMIL 500G PARAF", "qtd": 4, "precoCentavos": 299,
         "totalCentavos": 1196, "descontoCentavos": 200},
        {"nome": "M TOM PREDILECT 300G", "qtd": 10, "precoCentavos": 159,
         "totalCentavos": 1590, "descontoCentavos": 140},
        {"nome": "FEIJ CAR SABOROSO 1K", "qtd": 3, "precoCentavos": 749,
         "totalCentavos": 2247, "descontoCentavos": 500},
        {"nome": "ARROZ ASSAI CHEF 5KG", "qtd": 1, "precoCentavos": 2129,
         "totalCentavos": 2129, "descontoCentavos": 358},
        {"nome": "REF MID BAUN/LIM", "qtd": 3, "precoCentavos": 99,
         "totalCentavos": 297, "descontoCentavos": 0},
        {"nome": "CENOURA KG", "qtd": 1, "precoCentavos": 253,
         "totalCentavos": 253, "descontoCentavos": 0},
        {"nome": "MARG SUPREME 500G", "qtd": 1, "precoCentavos": 879,
         "totalCentavos": 879, "descontoCentavos": 0},
        {"nome": "REQ VIGOR 200G", "qtd": 1, "precoCentavos": 1490,
         "totalCentavos": 1490, "descontoCentavos": 0}]}
eq(True, cli.compra_ja_arquivada(e_rec, nota_rec) is e_rec["historico"][0],
   "cli base reconhecida bruto+desconto+itens")
eq("Suco baunilha e limão", cli.item_marca_da_nota("REF MID BAUN/LIM")[0],
   "cli ref mid baun item")
cli.completar_compra_qr(e_rec, nota_rec)
eq(1, len(e_rec["historico"]), "cli reconhecida nao duplica")
eq(2622, e_rec["historico"][0]["infiltradosCentavos"],
   "cli infiltrados da base mantidos")
eq(0, cli.desconto_sem_dono(e_rec["historico"][0]), "cli fecha os 11,98")

# foto do cupom inteiro (SEFAZ falhou): salvar p/ Muse ler + lapide lida
import base64 as _b64, tempfile
e_foto = {"itens": [], "historico": [], "fotosCupom": [
    {"id": "foto-1", "data": agora, "atualizadoEm": agora,
     "status": "aguardando", "jpegBase64": _b64.b64encode(b"JPEGFAKE").decode()}]}
_ler, _gravar = cli.ler, cli.gravar
cli.ler = lambda: e_foto; cli.gravar = lambda estado: None
_destino = os.path.join(tempfile.mkdtemp(), "foto-cupom.jpg")
cli.cmd_foto_cupom(["salvar", _destino])
eq(b"JPEGFAKE", open(_destino, "rb").read(), "cli foto-cupom salvar baixa jpeg")
cli.cmd_foto_cupom(["lida"])
eq("processada", e_foto["fotosCupom"][0]["status"], "cli foto-cupom lida status")
eq("", e_foto["fotosCupom"][0]["jpegBase64"], "cli foto-cupom lida apaga base64")
# cupom em PARTES: salvar baixa parte-1, parte-2... na ordem; lida apaga todas
e_partes = {"itens": [], "historico": [], "fotosCupom": [
    {"id": "p2", "grupo": "cupom-1", "parte": 2, "totalPartes": 3,
     "data": agora, "atualizadoEm": agora, "status": "aguardando",
     "jpegBase64": _b64.b64encode(b"PARTE2").decode()},
    {"id": "p1", "grupo": "cupom-1", "parte": 1, "totalPartes": 3,
     "data": agora, "atualizadoEm": agora, "status": "aguardando",
     "jpegBase64": _b64.b64encode(b"PARTE1").decode()},
    {"id": "p3", "grupo": "cupom-1", "parte": 3, "totalPartes": 3,
     "data": agora, "atualizadoEm": agora, "status": "aguardando",
     "jpegBase64": _b64.b64encode(b"PARTE3").decode()},
    {"id": "velha", "data": agora - 999999, "atualizadoEm": agora - 999999,
     "status": "aguardando",
     "jpegBase64": _b64.b64encode(b"VELHA").decode()}]}
cli.ler = lambda: e_partes; cli.gravar = lambda estado: None
_dir_partes = tempfile.mkdtemp()
cli.cmd_foto_cupom(["salvar", os.path.join(_dir_partes, "cupom.jpg")])
eq(b"PARTE1", open(os.path.join(_dir_partes, "cupom-parte-1.jpg"), "rb").read(),
   "cli foto-cupom parte 1 baixada")
eq(b"PARTE2", open(os.path.join(_dir_partes, "cupom-parte-2.jpg"), "rb").read(),
   "cli foto-cupom parte 2 baixada")
eq(b"PARTE3", open(os.path.join(_dir_partes, "cupom-parte-3.jpg"), "rb").read(),
   "cli foto-cupom parte 3 baixada")
eq(False, os.path.exists(os.path.join(_dir_partes, "cupom.jpg")),
   "cli foto-cupom em partes nao grava arquivo unico")
cli.cmd_foto_cupom(["lida"])
eq(True, all(f["status"] == "processada" and f["jpegBase64"] == ""
             for f in e_partes["fotosCupom"]),
   "cli foto-cupom lida apaga todas as partes")
cli.ler, cli.gravar = _ler, _gravar
# plano HONESTO: pagina-resumo da SEFAZ nao discrimina desconto;
# completar so guarda codigos e 8,58 ficam sem dono, com aviso
import copy as _copy
e_hon = {"itens": [], "historico": [{
    "id": "compra-base-2026-12-13", "data": agora, "totalCentavos": 32465,
    "subtotalCentavos": 33663, "descontoCentavos": 1198, "local": "Assaí",
    "tipo": "mensal", "origem": "qr", "qrConfirmado": True,
    "itens": [
        {"nome": "Macarrão", "marca": "Camil", "qtd": 4, "precoCentavos": 299,
         "totalCentavos": 1196, "descontoCentavos": 200},
        {"nome": "Molho de tomate", "marca": "Predilecta", "qtd": 10,
         "precoCentavos": 159, "totalCentavos": 1590, "descontoCentavos": 140},
        {"nome": "Feijão", "marca": "Saboroso", "qtd": 3, "precoCentavos": 749,
         "totalCentavos": 2247}]}]}
nota_hon = {"local": "Assaí", "data": agora, "chaveHash": "hash-assai-13",
    "subtotalCentavos": 33663, "descontoCentavos": 1198,
    "totalCentavos": 32465, "itens": [
        {"nome": "MAC CAMIL 500G PARAF", "qtd": 4, "precoCentavos": 299,
         "totalCentavos": 1196, "descontoCentavos": 0, "codigo": "7896024210111"},
        {"nome": "M TOM PREDILECT 300G", "qtd": 10, "precoCentavos": 159,
         "totalCentavos": 1590, "descontoCentavos": 0, "codigo": "7896"},
        {"nome": "FEIJ CAR SABOROSO 1K", "qtd": 3, "precoCentavos": 749,
         "totalCentavos": 2247, "descontoCentavos": 0, "codigo": "7896584300079"}]}
plano_hon = cli.plano_completar_compra_qr(e_hon, nota_hon)
eq(0, plano_hon["descontosNovos"], "cli honesto nenhum desconto novo")
eq(858, plano_hon["faltaDescontoCentavos"], "cli honesto faltam 8,58")
eq(True, "sem item identificado" in plano_hon["resumo"],
   "cli honesto resumo avisa falta")
eq(True, "SEFAZ" in plano_hon["resumo"], "cli honesto explica SEFAZ")
eq(False, "já está completa" in plano_hon["resumo"],
   "cli honesto nunca diz completa faltando desconto")
# gravar nunca desfaz completar que ja esta no servidor
remoto_hon = _copy.deepcopy(e_hon)
remoto_hon["historico"][0]["itens"][2]["descontoCentavos"] = 500
remoto_hon["historico"][0]["itens"][2]["codigoNota"] = "7896584300079"
remoto_hon["historico"][0]["itens"][2]["atualizadoEm"] = agora
cli._proteger_completar(e_hon, remoto_hon)
eq(500, e_hon["historico"][0]["itens"][2]["descontoCentavos"],
   "cli gravar nao desfaz desconto completado no servidor")
eq("7896584300079", e_hon["historico"][0]["itens"][2]["codigoNota"],
   "cli gravar nao apaga codigo da nota")
eq(("Suco Tang guaraná", "Tang"), cli.item_marca_da_nota("REF TANG GUARANA 25G"),
   "cli ref tang guarana limpo")
eq(("Tempero Sazón nordeste", "Ajinomoto"),
   cli.item_marca_da_nota("SAZON NORDESTE 60G"), "cli sazon ajinomoto")
# diagnostico direto pelo app: CLI le e marca lido; gravar protege
e_diag = {"itens": [], "historico": [], "diagnosticos": [
    {"id": "d1", "data": agora, "atualizadoEm": agora,
     "versaoApp": "1.29", "tipo": "consulta-completa",
     "texto": "Diagnóstico:\n1. Oficial — HTTP 200 · sem imagem",
     "status": "aguardando"}]}
_ler, _gravar = cli.ler, cli.gravar
cli.ler = lambda: e_diag; cli.gravar = lambda estado: None
cli.cmd_diagnostico([])
cli.cmd_diagnostico(["lido"])
eq("lido", e_diag["diagnosticos"][0]["status"],
   "cli diagnostico lido marca")
remoto_diag = {"itens": [], "historico": [], "diagnosticos": [
    {"id": "d2", "data": agora, "atualizadoEm": agora,
     "versaoApp": "1.29", "tipo": "qr", "texto": "novo",
     "status": "aguardando"}]}
cli._proteger_completar(e_diag, remoto_diag)
eq(2, len(e_diag["diagnosticos"]),
   "cli gravar nao apaga diagnostico novo do servidor")
cli.ler, cli.gravar = _ler, _gravar
# foto de etiqueta no backend isolado: fusao nao apaga guardada
e_et = {"itens": [], "historico": [], "fotosEtiqueta": []}
remoto_et = {"itens": [], "historico": [], "fotosEtiqueta": [
    {"id": "e1", "data": agora, "atualizadoEm": agora,
     "jpegBase64": "Zm90bw==", "nome": "Amaciante",
     "precoGondolaCentavos": 2399}]}
cli._proteger_completar(e_et, remoto_et)
eq(1, len(e_et["fotosEtiqueta"]), "cli foto etiqueta nao some na fusao")
eq([], cli.zerar_tudo(e_et, agora + 1000)["fotosEtiqueta"],
   "cli reset limpa fotos etiqueta")
# estoque agrupado por marca (exemplo so em teste, nunca no estado real)
e_arm = {"itens": [], "estoque": [], "faltas": [], "referencias": {},
         "historico": [{"id": "h1", "data": agora, "local": "Mercado", "itens": [
             {"nome": "Suco Tang uva", "marca": "Tang", "qtd": 5, "precoCentavos": 50},
             {"nome": "Suco", "marca": "Mid", "qtd": 5, "precoCentavos": 70}]}]}
cli.definir_variante_estoque(e_arm, "Creme de leite", "Itambé", tem=3, meta=6)
cli.definir_variante_estoque(e_arm, "Creme de leite", "Batavo", tem=2)
creme_cli = cli.achar_estoque(e_arm, "Creme de leite")
eq(5, cli.tem_total_estoque(creme_cli), "cli estoque agrupado total 5")
eq(1, cli.precisa_comprar(creme_cli), "cli estoque meta total comprar 1")
eq(3, cli.achar_variante(creme_cli, "Itambé")["tem"], "cli variante itambe 3")
eq(50, cli.ultimo_preco_marca(e_arm, "Suco", "Tang"), "cli preco tang 0,50")
eq(70, cli.ultimo_preco_marca(e_arm, "Suco", "Mid"), "cli preco mid 0,70")
eq(0, cli.ultimo_preco_marca(e_arm, "Suco", "Itambé"), "cli marca sem preco em branco")
cli.somar_estoque(e_arm, "Creme de leite", 1, marca="Batavo")
eq(3, cli.achar_variante(cli.achar_estoque(e_arm, "Creme de leite"), "Batavo")["tem"],
   "cli somar variante da marca comprada")
cli.somar_estoque(e_arm, "Arroz", 1, marca="Camil")
eq(None, cli.achar_estoque(e_arm, "Arroz"), "cli somar nao inventa item")
# emoji do item + categoria certa + preco sem marca (organizacao 15/12/2026)
eq("🐟", cli.emoji_item("Atum sólido", "Mercearia"), "cli emoji atum")
eq("🧃", cli.emoji_item("Suco Tang limão", "Mercearia"), "cli emoji suco")
eq("Mercearia", cli.categoria("suco tang limão"), "cli categoria suco limao mercearia")
eq("Mercearia", cli.categoria("molho de tomate"), "cli categoria molho mercearia")
e_sem = {"referencias": {"papel toalha": 549}, "historico": []}
eq(549, cli.ultimo_preco_marca(e_sem, "Papel toalha", ""), "cli preco sem marca da nota")
eq(0, cli.ultimo_preco_marca(e_sem, "Feijão carioca", ""), "cli sem nota em branco")
# zerou no armario -> Falta automatica (Su 15/12/2026); repoe -> sai
e_auto = {"itens": [], "faltas": [], "estoque": [], "historico": [], "referencias": {}}
cli.definir_estoque(e_auto, "Café", tem=1, meta=1, marca="Caboclo")
eq([], [f for f in e_auto["faltas"] if not f.get("excluido")], "cli auto com estoque sem falta")
cli.baixar_estoque(e_auto, "Café", "Caboclo", 1)
_fa = [f for f in e_auto["faltas"] if not f.get("excluido")]
eq(1, len(_fa), "cli auto zerou baixa vai pra falta")
eq(True, _fa[0].get("automatica"), "cli auto falta marcada automatica")
cli.definir_variante_estoque(e_auto, "Café", "Caboclo", tem=0)
eq(1, len([f for f in e_auto["faltas"] if not f.get("excluido")]), "cli auto nao duplica")
cli.definir_variante_estoque(e_auto, "Café", "Caboclo", tem=2)
eq(0, len([f for f in e_auto["faltas"] if not f.get("excluido")]), "cli auto repoe falta sai")
e_retro = {"faltas": [], "estoque": [
    {"nome": "Cenoura", "tem": 0, "meta": 1, "categoria": "Hortifruti", "excluido": False,
     "variantes": [{"marca": "", "tem": 0, "excluido": False}]},
    {"nome": "Café", "tem": 0, "meta": 1, "categoria": "Mercearia",
     "marcaPreferida": "Caboclo", "excluido": False,
     "variantes": [{"marca": "Caboclo", "tem": 0, "excluido": False}]}]}
eq(2, cli.reconciliar_faltas_estoque(e_retro), "cli retroativo cenoura e cafe")
eq(0, cli.reconciliar_faltas_estoque(e_retro), "cli retroativo nao duplica")
# "Comprei" na falta automatica: sai, repoe e nao recria (Su 15/12/2026)
_av = cli.comprar_falta(e_retro, "Café")
eq(True, "Comprou 1× Café" in _av, "cli comprei aviso confirma")
eq(0, len([f for f in e_retro["faltas"] if not f.get("excluido") and f["nome"] == "Café"]),
   "cli comprei sai da falta")
eq(1, cli.tem_total_estoque(cli.achar_estoque(e_retro, "Café")), "cli comprei repoe armario")
cli.reconciliar_faltas_estoque(e_retro)
eq(0, len([f for f in e_retro["faltas"] if not f.get("excluido") and f["nome"] == "Café"]),
   "cli comprei reconciliacao nao recria")
cli.comprar_falta(e_retro, "Cenoura")
eq(1, cli.tem_total_estoque(cli.achar_estoque(e_retro, "Cenoura")), "cli comprei cenoura repoe")
eq(None, cli.comprar_falta(e_retro, "Cenoura"), "cli comprei de novo nao acha")
# item por peso: unidades + gramas (cenoura 3un,390g)
e_peso = {"itens": [], "historico": [], "faltas": [], "estoque": [
    {"nome": "Cenoura", "tem": 0, "meta": 3, "categoria": "Hortifruti",
     "excluido": False, "variantes": [{"marca": "", "tem": 0, "excluido": False}]}]}
cli.reconciliar_faltas_estoque(e_peso)
eq(1, len([f for f in e_peso["faltas"] if not f.get("excluido")]), "cli peso falta automatica")
_avp = cli.comprar_falta(e_peso, "Cenoura", 3, 390)
eq(True, "3× Cenoura (390 g)" in _avp, "cli peso comprei aviso")
eq(3, cli.tem_total_estoque(cli.achar_estoque(e_peso, "Cenoura")), "cli peso repoe unidades")
eq(390, cli.peso_total_estoque(cli.achar_estoque(e_peso, "Cenoura")), "cli peso repoe gramas")
cli.baixar_estoque(e_peso, "Cenoura", "", 1)
eq(260, cli.peso_total_estoque(cli.achar_estoque(e_peso, "Cenoura")), "cli peso baixa proporcional")
nota_peso = {"chaveHash": "hashcli1", "local": "Assaí", "subtotalCentavos": 194,
    "descontoCentavos": 0, "totalCentavos": 194, "data": agora,
    "itens": [{"nome": "Cenoura", "qtd": 1, "unidade": "KG", "porPeso": True,
               "pesoGramas": 390, "unidades": 3, "precoCentavos": 497,
               "totalCentavos": 194}]}
cli.arquivar_nota(e_peso, nota_peso, fechar_lista=False)
eq(5, cli.tem_total_estoque(cli.achar_estoque(e_peso, "Cenoura")), "cli peso qr repoe unidades")
eq(650, cli.peso_total_estoque(cli.achar_estoque(e_peso, "Cenoura")), "cli peso qr repoe gramas")
eq(3, e_peso["historico"][-1]["itens"][0]["unidades"], "cli peso historico unidades")

# aba Comparativo: duas ultimas mensais, preco pago, milho != fuba
e_comp = {"itens": [], "historico": [
    {"data": 1794827476000, "tipo": "mensal", "local": "Assaí", "itens": [
        {"nome": "Café", "marca": "Caboclo", "qtd": 1, "precoCentavos": 2589,
         "totalCentavos": 2589, "classe": "mensal"},
        {"nome": "Fubá", "marca": "Yoki", "descricaoNota": "Milho pip yoki 400g",
         "qtd": 1, "precoCentavos": 499, "totalCentavos": 499, "classe": "mensal"},
        {"nome": "Papel toalha", "marca": "", "qtd": 1, "precoCentavos": 459,
         "totalCentavos": 459, "classe": "mensal"}]},
    {"data": 1797000000000, "tipo": "por-fora", "local": "Ulisses", "itens": [
        {"nome": "Café", "marca": "Caboclo", "qtd": 1, "precoCentavos": 999,
         "totalCentavos": 999, "classe": "por-fora"}]},
    {"data": 1797174000000, "tipo": "mensal", "local": "Assaí", "itens": [
        {"nome": "Café", "marca": "Caboclo", "qtd": 1, "precoCentavos": 1889,
         "totalCentavos": 1889, "classe": "mensal"},
        {"nome": "Fubá", "marca": "Yoki", "qtd": 1, "precoCentavos": 649,
         "totalCentavos": 649, "classe": "mensal"},
        {"nome": "Papel toalha", "marca": "", "qtd": 1, "precoCentavos": 549,
         "totalCentavos": 549, "classe": "mensal"}]}]}
_comp = cli.comparativo_ultimas_mensais(e_comp)
eq(2, _comp["compras"], "cli comparativo duas mensais")
eq("2026-11", _comp["mesAnterior"], "cli comparativo novembro")
eq("2026-12", _comp["mesAtual"], "cli comparativo dezembro")
eq(2, len(_comp["itens"]), "cli comparativo repetidos sem milho/fuba")
eq(-700, [i for i in _comp["itens"] if i["nome"] == "Café"][0]["diferencaCentavos"],
   "cli comparativo cafe caiu 7,00")
eq(90, [i for i in _comp["itens"] if i["nome"] == "Papel toalha"][0]["diferencaCentavos"],
   "cli comparativo papel subiu 0,90")
# codigo da nota PRIMEIRO (Su 16/12/2026): mesmo codigo casa mesmo
# com nome/marca escritos diferente; codigo diferente nao casa so
# pelo nome se tamanho diverge
e_cod = {"itens": [], "historico": [
    {"data": 1794827476000, "tipo": "mensal", "local": "Assaí", "itens": [
        {"nome": "Det limpol mac", "descricaoNota": "Det limpol 500ml mac",
         "qtd": 1, "precoCentavos": 219, "totalCentavos": 219,
         "classe": "mensal", "codigoNota": "674"}]},
    {"data": 1797174000000, "tipo": "mensal", "local": "Assaí", "itens": [
        {"nome": "Detergente", "marca": "Limpol", "qtd": 1,
         "precoCentavos": 199, "totalCentavos": 199,
         "classe": "mensal", "codigoNota": "674"}]}]}
_comp_cod = cli.comparativo_ultimas_mensais(e_cod)
eq(1, len(_comp_cod["itens"]), "cli codigo casa nome diferente")
eq(True, _comp_cod["itens"][0]["casouPorCodigo"], "cli casou por codigo")
eq(-20, _comp_cod["itens"][0]["diferencaCentavos"], "cli codigo diferenca")
eq("Milho de pipoca", cli.item_marca_da_nota("Milho pip yoki 400g")[0],
   "cli milho pip yoki nao e fuba")
eq("🫒", cli.emoji_item("Óleo composto", "Mercearia"), "cli emoji oleo composto")
# TAMANHO da embalagem (Su 16/12/2026: Downy 500ml x 1,2L)
eq("500 ml", cli.tamanho_embalagem("Amac dow c 500ml v t")[2], "cli tamanho 500ml")
eq("1,2 L", cli.tamanho_embalagem("Amaciante Downy 1,2l")[2], "cli tamanho 1,2l")
eq("1,4 kg", cli.tamanho_embalagem("L r omo 1,4kg lav pe")[2], "cli tamanho 1,4kg")
eq("2 rolos", cli.tamanho_embalagem("Toalha kitchen 2r")[2], "cli tamanho 2 rolos")
eq("12 un", cli.tamanho_embalagem("P h fam fd 30m c/12")[2], "cli tamanho c/12")
eq(("Amaciante", "Downy"), cli.item_marca_da_nota("Amac dow c 500ml v t"),
   "cli amac dow downy")
e_tam = {"itens": [], "historico": [
    {"data": 1794827476000, "tipo": "mensal", "local": "Assaí", "itens": [
        {"nome": "Amac dow c v t", "descricaoNota": "Amac dow c 500ml v t",
         "categoria": "Limpeza e higiene", "qtd": 1, "precoCentavos": 1049,
         "totalCentavos": 1049, "classe": "mensal", "codigoNota": "1274805"},
        {"nome": "Detergente", "marca": "Limpol",
         "descricaoNota": "Det limpol 500ml mac", "qtd": 3,
         "precoCentavos": 219, "totalCentavos": 657, "classe": "mensal",
         "codigoNota": "674"}]},
    {"data": 1797174000000, "tipo": "mensal", "local": "Assaí", "itens": [
        {"nome": "Amaciante", "marca": "Downy", "tamanhoEmbalagem": "1,2 L",
         "categoria": "Limpeza e higiene", "qtd": 1, "precoCentavos": 2399,
         "totalCentavos": 2399, "descontoCentavos": 609, "classe": "mensal",
         "codigoNota": "1437633"},
        {"nome": "Detergente", "marca": "Limpol", "descricaoNota": "detergente",
         "qtd": 3, "precoCentavos": 199, "totalCentavos": 597,
         "classe": "mensal", "codigoNota": "999"}]}]}
_comp_tam = cli.comparativo_ultimas_mensais(e_tam)
# Su: "comparar 500 por 500" — Downy 500ml x 1,2L nao compara, separa
eq([], [i for i in _comp_tam["itens"] if i["nome"] == "Amaciante"],
   "cli downy tamanho diferente nao compara")
_downy = [i for i in _comp_tam["tamanhosDiferentes"]
          if i["nome"] == "Amaciante"][0]
eq("500 ml", _downy["tamanhoAnterior"], "cli downy tamanho nov")
eq("1,2 L", _downy["tamanhoAtual"], "cli downy tamanho dez")
eq(1049, _downy["precoAnteriorCentavos"], "cli downy preco nov sem delta")
eq(1790, _downy["precoAtualCentavos"], "cli downy preco dez sem delta")
eq(2, len(_comp_tam["tamanhosDiferentes"]), "cli downy+detergente separam")
eq(2, len(cli.comparativo_marcas(e_tam, "Amaciante")),
   "cli marcas downy uma linha por tamanho")
eq(2, len(cli.serie_precos(e_tam, "Amaciante", "Downy")), "cli serie downy")
# correcao de tamanho em item arquivado (Downy dez sem tamanho -> 1,2L)
e_tam["historico"][1]["itens"][0].pop("tamanhoEmbalagem")
_it_tam = cli.definir_tamanho_historico(e_tam, "Amaciante", "Downy", "1,2l",
                                        "2026-12")
eq("1,2 L", _it_tam["tamanhoEmbalagem"], "cli corrige tamanho downy dez")
eq(0, cli.referencia_pago_anterior(e_tam, "Amaciante", "Downy", "volume:500"),
   "cli referencia 1,2l nao vale pro 500ml")
_e_ref_marca = {"referencias": {}, "referenciasGondola": {}}
cli.gravar_referencia(_e_ref_marca, "Café", "Caboclo", 1889, "massa:500")
cli.gravar_referencia_gondola(_e_ref_marca, "Café", "Caboclo", 1999)
eq(0, cli.referencia_pago_anterior(_e_ref_marca, "Café", "Pilão", "massa:500"),
   "cli referencia pago outra marca nao vale")
eq(1889, cli.referencia_pago_anterior(_e_ref_marca, "Café", "Caboclo", "massa:500"),
   "cli referencia pago mesma marca e tamanho vale")
eq(0, cli.referencia_pago_anterior(_e_ref_marca, "Café", "Caboclo", "massa:250"),
   "cli referencia pago tamanho diferente nao vale")
eq(0, cli.referencia_gondola_anterior(_e_ref_marca, "Café", "Pilão"),
   "cli referencia gondola outra marca nao vale")
eq(1999, cli.referencia_gondola_anterior(_e_ref_marca, "Café", "Caboclo"),
   "cli referencia gondola mesma marca vale")
# menor preco UNICO (Su 16/12/2026): tamanho conhecido de um lado
# herda pelo MESMO codigo da nota — Cafe Caboclo nov "pouch 500"
# R$25,89 x dez sem tamanho R$18,89 = menor R$18,89 so; idem papel
# toalha 2 rolos R$4,59 x sem tamanho R$5,49 = menor R$4,59 so
e_menor = {"itens": [], "historico": [
    {"data": 1794827476000, "tipo": "mensal", "local": "Assaí", "itens": [
        {"nome": "Café", "marca": "Caboclo",
         "descricaoNota": "Café caboc pouch 500", "qtd": 1,
         "precoCentavos": 2589, "totalCentavos": 2589, "classe": "mensal",
         "codigoNota": "1147765"},
        {"nome": "Papel toalha", "descricaoNota": "Toalha kitchen 2r",
         "qtd": 1, "precoCentavos": 459, "totalCentavos": 459,
         "classe": "mensal", "codigoNota": "5404"}]},
    {"data": 1797174000000, "tipo": "mensal", "local": "Assaí", "itens": [
        {"nome": "Café", "marca": "Caboclo", "descricaoNota": "café",
         "qtd": 1, "precoCentavos": 1889, "totalCentavos": 1889,
         "classe": "mensal", "codigoNota": "1147765"},
        {"nome": "Papel toalha", "descricaoNota": "papel toalha",
         "qtd": 1, "precoCentavos": 549, "totalCentavos": 549,
         "classe": "mensal", "codigoNota": "5404"}]}]}
_serie_cafe = cli.serie_precos(e_menor, "Café", "Caboclo")
eq(1, len({p[8] for p in _serie_cafe.values()}),
   "cli cafe mesmo tamanho nos dois meses")
_marcas_cafe = cli.comparativo_marcas(e_menor, "Café")
eq(1, len(_marcas_cafe), "cli cafe uma linha so (menor unico)")
eq(1889, _marcas_cafe[0][4], "cli cafe menor R$18,89")
_marcas_papel = cli.comparativo_marcas(e_menor, "Papel toalha")
eq(1, len(_marcas_papel), "cli papel toalha uma linha so (menor unico)")
eq(459, _marcas_papel[0][4], "cli papel toalha menor R$4,59")

# enriquecimento codigos nov/dez + papel em rolos (Su 16/12/2026)
eq("Aurora", cli.item_marca_da_nota("Suc aur int 750ml uv")[1], "cli regra aurora")
eq("Familiar", cli.item_marca_da_nota("P h fam fd 30m c/12")[1], "cli regra familiar")
eq("Assim", cli.item_marca_da_nota("T man assim bca 80g")[1], "cli regra assim")
_e_enr = {"itens": [{"nome": "Papel higiênico", "excluido": False}],
  "faltas": [], "estoque": [{"nome": "Papel higiênico", "meta": 1,
    "variantes": [{"marca": "Hyris", "tem": 1, "excluido": False}],
    "excluido": False}],
  "historico": [{"data": 1794827476000, "tipo": "mensal", "itens": [
    {"nome": "P h fam fd 30m c/", "descricaoNota": "P h fam fd 30m c/12",
     "codigoNota": "1203651", "qtd": 1, "precoCentavos": 1290,
     "totalCentavos": 1290, "classe": "mensal",
     "tamanhoEmbalagem": "12 un"}]}]}
cli.garantir_marcas_notas(_e_enr); cli.garantir_papel_rolos(_e_enr)
_it_enr = _e_enr["historico"][0]["itens"][0]
eq("Papel higiênico", _it_enr["nome"], "cli enriquece nome papel")
eq("Familiar", _it_enr.get("marca"), "cli enriquece marca familiar")
eq("7908782500004", _it_enr.get("codigoBarras"), "cli ean papel novembro")
eq(12, cli.tem_total_estoque(_e_enr["estoque"][0]), "cli 1 pacote = 12 rolos")
eq(12, _e_enr["estoque"][0]["meta"], "cli meta 12 rolos")
eq(0, cli.garantir_papel_rolos(_e_enr), "cli papel idempotente")
_r_baixa = cli.baixar_estoque(_e_enr, "Papel higiênico", "", 1)
eq(11, _r_baixa["total_depois"], "cli usei 1 rolo")
cli.somar_estoque(_e_enr, "Papel higiênico", 1, marca="Hyris")
eq(23, cli.tem_total_estoque(_e_enr["estoque"][0]), "cli comprou pacote +12")

# meta x minimo + papel toalha + auditoria suco (Su 16/12/2026)
_e_mm = {"itens": [], "faltas": [], "historico": [], "estoque": [
  {"nome": "Papel toalha", "meta": 1, "tamanhoEmbalagem": "2 rolos",
   "variantes": [{"marca": "", "tem": 2, "excluido": False}], "excluido": False},
  {"nome": "Papel higiênico", "meta": 12, "unidadeEstoque": "rolos",
   "unidadesPorPacote": 12,
   "variantes": [{"marca": "Hyris", "tem": 11, "excluido": False}], "excluido": False},
  {"nome": "Suco em pó", "meta": 15, "variantes": [
    {"marca": "Mid", "sabor": "baunilha e limão", "tem": 3, "excluido": False},
    {"marca": "Tang", "sabor": "guaraná", "tem": 3, "excluido": False}],
   "excluido": False},
  {"nome": "Suco de maracujá", "meta": 3, "excluido": True,
   "variantes": [{"marca": "Mid", "tem": 2, "excluido": False}]},
  {"nome": "Suco Tang limão", "meta": 3, "excluido": True,
   "variantes": [{"marca": "Tang", "tem": 3, "excluido": False}]},
  {"nome": "Suco Tang uva", "meta": 3, "excluido": True,
   "variantes": [{"marca": "Tang", "tem": 3, "excluido": False}]}]}
cli.garantir_papel_rolos(_e_mm); cli.reconciliar_faltas_estoque(_e_mm)
_toa = cli.achar_estoque(_e_mm, "Papel toalha")
eq(2, _toa["meta"], "cli toalha meta 2 rolos")
eq(1, cli.minimo_estoque(_toa), "cli toalha minimo 1")
eq(False, cli.abaixo_minimo(_toa), "cli toalha cheia sem alerta")
_hig = cli.achar_estoque(_e_mm, "Papel higiênico")
eq(3, cli.minimo_estoque(_hig), "cli higienico minimo 3")
eq(False, cli.abaixo_minimo(_hig), "cli higienico 11/12 sem alerta")
eq(14, cli.tem_total_estoque(cli.achar_estoque(_e_mm, "Suco em pó")),
   "cli auditoria suco 14")
cli.baixar_estoque(_e_mm, "Papel toalha", "", 1)
eq(True, cli.abaixo_minimo(_toa), "cli toalha usou 1 = minimo")
eq(1, cli.comprar_para_meta(_toa), "cli toalha comprar 1 pacote")
eq(True, any(not f.get("excluido") and f["nome"] == "Papel toalha"
             for f in _e_mm["faltas"]), "cli toalha no minimo vai pra Falta")
eq("Suco em pó", cli.nome_produto_limpo(
    "Refresco em pó guanana", "Tang"), "cli refresco guanana vira suco em po")
eq("guaraná", cli.sabor_suco_em_po("Refresco em pó guanana"),
   "cli sabor guanana e guarana")
_e_guar = {"itens": [], "faltas": [], "historico": [], "estoque": [
  {"nome": "Suco em pó", "meta": 15, "excluido": False, "variantes": [
     {"marca": "Tang", "sabor": "guaraná", "tem": 3, "excluido": False}]},
  {"nome": "Refresco em pó guanana", "meta": 3, "excluido": False,
   "codigoBarras": "7622210571816", "marcaPreferida": "Tang",
   "variantes": [{"marca": "Tang", "tem": 3, "excluido": False,
                  "codigoBarras": "7622210571816"}]}]}
cli.garantir_papel_rolos(_e_guar)
eq(3, cli.tem_total_estoque(cli.achar_estoque(_e_guar, "Suco em pó")),
   "cli guarana nao dobra")
eq("7622210571816", cli.variantes_estoque(
    cli.achar_estoque(_e_guar, "Suco em pó"))[0].get("codigoBarras"),
   "cli ean guarana na variante")
eq(1, len([i for i in _e_guar["estoque"] if not i.get("excluido")]),
   "cli refresco duplicado sai (um recipiente suco em po)")
eq("Molho de tomate", cli.nome_produto_limpo(
    "Molho de tomate tradicional stella doro sache 300g", "STELLA DORO"),
   "cli nome cru da base limpa molho")
_e_molho = {"itens": [], "faltas": [], "historico": [], "estoque": [
  {"nome": "Molho de tomate", "meta": 10, "excluido": False,
   "variantes": [{"marca": "Predilecta", "tem": 17, "excluido": False}]},
  {"nome": "Molho de tomate tradicional stella doro sache 300g",
   "meta": 1, "excluido": False, "codigoBarras": "7898930142197",
   "tamanhoEmbalagem": "300 g", "marcaPreferida": "STELLA DORO",
   "variantes": [{"marca": "STELLA DORO", "tem": 1, "excluido": False}]}]}
cli.garantir_papel_rolos(_e_molho)
eq(18, cli.tem_total_estoque(cli.achar_estoque(_e_molho, "Molho de tomate")),
   "cli molho stella junta tem 18")
eq(1, len([i for i in _e_molho["estoque"] if not i.get("excluido")]),
   "cli molho cru duplicado sai (um recipiente)")
# colapso de novo com flag: sabor sumido restaura; ean na sua marca
_e_suco2 = {"itens": [], "faltas": [], "historico": [], "estoque": [
  {"nome": "Suco em pó", "meta": 15, "excluido": False,
   "saboresRestaurados": True, "variantes": [
     {"marca": "Mid", "sabor": "maracujá", "tem": 2, "excluido": False},
     {"marca": "Tang", "sabor": "uva", "tem": 3, "excluido": False}]},
  {"nome": "Suco baunilha e limão", "excluido": True, "tem": 3,
   "variantes": [{"marca": "Mid", "tem": 3, "excluido": False}]},
  {"nome": "Suco Tang limão", "excluido": True, "tem": 3,
   "variantes": [{"marca": "Tang", "tem": 3, "excluido": False}]},
  {"nome": "Suco Tang guaraná", "excluido": True, "tem": 3,
   "variantes": [{"marca": "Tang", "tem": 3, "excluido": False}]},
  {"nome": "Molho de tomate", "meta": 10, "excluido": False,
   "marcaPreferida": "Predilecta", "codigoBarras": "7896292333000",
   "tamanhoEmbalagem": "300 g", "variantes": [
     {"marca": "Predilecta", "tem": 17, "excluido": False},
     {"marca": "Stella Doro", "tem": 1, "excluido": False,
      "codigoBarras": "7898930142197"}]}]}
cli.garantir_auditoria_estoque(_e_suco2)
eq(14, cli.tem_total_estoque(cli.achar_estoque(_e_suco2, "Suco em pó")),
   "cli restaura sabor sumido mesmo com flag (baunilha e limao volta)")
eq("7896292333000", cli.achar_estoque(_e_suco2, "Molho de tomate")
   ["variantes"][0].get("codigoBarras"),
   "cli ean do molho na variante Predilecta")
eq("Requeijão", cli.nome_produto_limpo("Requeijao cremoso", "Vigor"),
   "cli requeijao cremoso e o requeijao dela")
_e_rq = {"estoque": [
  {"nome": "Requeijão", "meta": 1, "excluido": False,
   "marcaPreferida": "Vigor", "tamanhoEmbalagem": "400 g",
   "variantes": [{"marca": "Vigor", "tem": 1, "excluido": False}]},
  {"nome": "Requeijao cremoso", "meta": 1, "excluido": False,
   "marcaPreferida": "Vigor", "codigoBarras": "7896625211401",
   "tamanhoEmbalagem": "400 g", "variantes": [
     {"marca": "", "tem": 1, "excluido": False},
     {"marca": "Vigor", "tem": 1, "excluido": False,
      "codigoBarras": "7896625211401"}]}],
 "itens": [{"id": "p1", "nome": "Papel toalha", "excluido": False,
            "marcaPreferida": "Kitchen"}],
 "faltas": [], "historico": []}
_e_rq["estoque"].append(
  {"nome": "Papel toalha", "meta": 2, "excluido": False,
   "marcaPreferida": "Kitchen", "variantes": [
     {"marca": "Kitchen", "tem": 1, "excluido": False,
      "codigoBarras": "7896061920202"}]})
cli.garantir_auditoria_estoque(_e_rq)
eq(1, cli.tem_total_estoque(cli.achar_estoque(_e_rq, "Requeijão")),
   "cli requeijao agrupa sem dobrar")
eq("7896625211401", cli.achar_estoque(_e_rq, "Requeijão")
   ["variantes"][0].get("codigoBarras"), "cli ean requeijao na variante")
eq("7896061920202", _e_rq["itens"][0].get("codigoBarras"),
   "cli ean estoque chega na lista")
_fus = cli.fundir_item_estoque(
  {"nome": "Feijão", "atualizadoEm": 200, "variantes": [
    {"marca": "Saboroso", "tem": 3, "excluido": False,
     "atualizadoEm": 200}]},
  {"nome": "Feijão", "atualizadoEm": 100, "variantes": [
    {"marca": "Saboroso", "tem": 3, "excluido": False,
     "atualizadoEm": 100, "codigoBarras": "7896584300079"}]})
eq("7896584300079", _fus["variantes"][0].get("codigoBarras"),
   "cli fusao variante nao perde ean")

# reorganizacao v2: canonico, meta/minimo, sabor, sem inflar tempero
_e_org={"itens":[{"id":"s1","nome":"Tang limão","excluido":False,"marcaPreferida":"Tang"},
 {"id":"t1","nome":"Tempero Sazón","excluido":False,"marcaPreferida":"Sazón"}],
 "faltas":[],"historico":[{"mercado":"Ulisses alves domingues e cia","local":"Ulisses alves domingues e cia","itens":[]}],
 "estoque":[{"nome":"Atum sólido","meta":1,"excluido":False,"variantes":[{"marca":"Robinson Crusoe","tem":1,"excluido":False}]},
 {"nome":"Tempero","meta":1,"excluido":False,"variantes":[{"marca":"Sazón","tem":2,"excluido":False}]},
 {"nome":"Café","meta":0,"excluido":False,"variantes":[{"marca":"Caboclo","tem":1,"excluido":False},{"marca":"Melitta","tem":0,"excluido":False,"codigoBarras":"7891021005043"}]},
 {"nome":"Sabonete","meta":1,"excluido":False,"variantes":[{"marca":"Albany","tem":6,"excluido":False}]}]}
cli.garantir_organizacao(_e_org); cli.garantir_organizacao(_e_org)
eq("Suco em pó limão · Tang",cli.rotulo_item(_e_org["itens"][0]),"cli suco sabor no rotulo")
eq("Tempero",_e_org["itens"][1]["nome"],"cli tempero canonico")
eq(2,cli.tem_total_estoque(cli.achar_estoque(_e_org,"Tempero")),"cli tempero nao infla")
eq(1,cli.achar_estoque(_e_org,"Café")["meta"],"cli cafe meta 1")
eq(6,cli.achar_estoque(_e_org,"Sabonete")["meta"],"cli sabonete meta 6")
eq("Ulisses Alves Domingues E Cia",_e_org["historico"][0]["local"],"cli local canonico")
# duplicado de nome ressuscitado nao soma (tempero 2 + lapide 10 != 12)
_e_dup={"itens":[],"faltas":[],"historico":[],"estoque":[
 {"nome":"Tempero","meta":1,"excluido":False,"marcaPreferida":"Sazón",
  "variantes":[{"marca":"Sazón","tem":2,"excluido":False}]},
 {"nome":"Tempero Sazón","meta":1,"excluido":True,"marcaPreferida":"Sazón",
  "variantes":[{"marca":"Sazón","tem":10,"excluido":False}]}]}
cli.garantir_organizacao(_e_dup)
eq(0,_e_dup["estoque"][1]["variantes"][0]["tem"],"cli lapide nao guarda tem")
_e_dup["estoque"][1]["excluido"]=False  # ressurreicao por copia velha
cli.garantir_auditoria_estoque(_e_dup); cli.garantir_organizacao(_e_dup)
eq(2,cli.tem_total_estoque(cli.achar_estoque(_e_dup,"Tempero")),
   "cli duplicado tempero nao soma nem infla")
# Atum x Atum solido (Su 17/12/2026): junta sem dobrar nos 3 lugares
_e_atum={"itens":[{"id":"a1","nome":"Atum","qtd":1,"excluido":False,"marcaPreferida":"Robinson Crusoe"},
 {"id":"a2","nome":"Atum sólido","qtd":1,"excluido":False,"marcaPreferida":"Robinson Crusoe"}],
 "faltas":[],"historico":[],
 "estoque":[{"nome":"Atum","meta":1,"excluido":False,"marcaPreferida":"Robinson Crusoe",
   "variantes":[{"marca":"Robinson Crusoe","tem":1,"excluido":False}]},
  {"nome":"Atum sólido","meta":1,"excluido":False,
   "variantes":[{"marca":"Robinson Crusoe","tem":1,"excluido":False}]}]}
cli.garantir_organizacao(_e_atum)
eq(1,len([i for i in _e_atum["estoque"] if not i.get("excluido")]),"cli atum estoque um so")
eq(1,cli.tem_total_estoque(cli.achar_estoque(_e_atum,"Atum")),"cli atum nao dobra")
eq(1,len([i for i in _e_atum["itens"] if not i.get("excluido")]),"cli atum lista um so")
eq("Atum",cli.nome_exibicao({"nome":"Atum sólido"}),"cli exibicao atum canonico")
# ---------- regra unica do produto (Su, 17/12/2026) ----------
# mesmos casos espelhados no teste do Worker
eq("atum", cli.tipo_produto("Atum sólido", "Robinson Crusoe")["tipo"],
   "cli regra atum solido tipo atum")
eq(True, cli.mesmo_produto(
    {"nome": "Atum sólido", "marca": "Robinson Crusoe"},
    {"nome": "Atum", "marca": "Gomes da Costa"}),
   "cli regra atum marcas diferentes mesmo produto")
eq("requeijao", cli.tipo_produto("Requeijão cremoso", "Vigor")["tipo"],
   "cli regra requeijao cremoso")
eq("tempero", cli.tipo_produto("Tempero Sazón nordeste", "Ajinomoto")["tipo"],
   "cli regra tempero sazon")
eq("molho de tomate", cli.tipo_produto("Molho tradicional", "Quero")["tipo"],
   "cli regra molho tradicional")
eq(("suco em po", "guaraná"),
   (cli.tipo_produto("Refresco em pó guanana", "Tang")["tipo"],
    cli.tipo_produto("Refresco em pó guanana", "Tang")["sabor"]),
   "cli regra suco em po sabor separado")
eq(False, cli.mesmo_produto(
    {"nome": "Suco em pó", "sabor": "limão", "marca": "Tang"},
    {"nome": "Suco em pó", "sabor": "guaraná", "marca": "Tang"}),
   "cli regra sabores diferentes nao sao o mesmo")
eq(True, cli.mesmo_produto(
    {"nome": "Óleo", "marca": "Vitaliv"},
    {"nome": "Óleo de soja", "marca": "Soya"}),
   "cli regra oleo duas marcas mesmo tipo")
eq(False, cli.mesmo_produto(
    {"nome": "Óleo composto", "marca": "Dom Pedro"},
    {"nome": "Óleo de soja", "marca": "Soya"}),
   "cli regra oleo composto nao funde com oleo de soja")
eq(False, cli.mesmo_produto(
    {"nome": "Amaciante", "marca": "Downy", "tamanhoEmbalagem": "500 ml"},
    {"nome": "Amaciante", "marca": "Comfort", "tamanhoEmbalagem": "1,2 L"}),
   "cli regra amaciante 500ml x 1,2L nao compara")
eq(True, cli.mesmo_produto(
    {"nome": "Amaciante", "marca": "Downy", "tamanhoEmbalagem": "500 ml"},
    {"nome": "Amaciante", "marca": "Comfort", "tamanhoEmbalagem": "500 ml"}),
   "cli regra estoque amaciante outra marca mesmo recipiente")
eq(False, cli.mesmo_produto(
    {"nome": "Amaciante", "marca": "Downy", "tamanhoEmbalagem": "500 ml"},
    {"nome": "Amaciante", "marca": "Comfort", "tamanhoEmbalagem": "500 ml"},
    comparativo=True),
   "cli regra comparativo marca diferente nao compara")
eq(True, cli.mesmo_produto(
    {"nome": "Café", "marca": "Caboclo", "tamanhoEmbalagem": "500 g"},
    {"nome": "Café", "marca": "Caboclo", "tamanhoEmbalagem": "500 g"},
    comparativo=True),
   "cli regra comparativo mesma marca e tamanho compara")
eq(False, cli.mesmo_produto(
    {"nome": "Café", "marca": "Caboclo", "tamanhoEmbalagem": "500 g",
     "codigoNota": "1"},
    {"nome": "Café", "marca": "Pilão", "tamanhoEmbalagem": "500 g",
     "codigoNota": "1"}, comparativo=True),
   "cli regra comparativo codigo nao vence marca diferente")
eq(True, cli.mesmo_produto(
    {"nome": "Refresco em pó", "sabor": "uva", "marca": "Tang"},
    {"nome": "Suco em pó", "sabor": "uva", "marca": "Tang"}),
   "cli regra refresco em po e suco em po")
eq(False, cli.mesmo_produto(
    {"nome": "Feijão carioca", "marca": "Saboroso"},
    {"nome": "Feijão preto", "marca": "Saboroso"}),
   "cli regra feijao carioca nao e feijao preto")
eq(False, cli.mesmo_produto(
    {"nome": "Amaciante", "marca": "Downy", "tamanhoEmbalagem": "500 ml"},
    {"nome": "Amaciante", "marca": "Downy"}),
   "cli regra um com tamanho outro sem nao e o mesmo")
eq(True, cli.mesmo_produto(
    {"nome": "Amaciante", "marca": "Downy", "tamanhoEmbalagem": "500 ml",
     "codigoNota": "1274805"},
    {"nome": "Amaciante", "marca": "Downy", "codigoNota": "1274805"},
    comparativo=True),
   "cli regra comparativo codigo nota ja existente casa")
eq(True, cli.mesmo_produto(
    {"nome": "Papel higiênico", "tamanhoEmbalagem": "12 un"},
    {"nome": "Papel higiênico ultra folhas", "tamanhoEmbalagem": "12 rolos"}),
   "cli regra papel 12 un = 12 rolos")
# oleo duas marcas: um recipiente, variantes por marca, meta do tipo
_e_oleo = {"itens": [], "faltas": [], "historico": [], "estoque": [
  {"nome": "Óleo", "meta": 2, "minimo": 1, "excluido": False,
   "marcaPreferida": "Vitaliv",
   "variantes": [{"marca": "Vitaliv", "tem": 2, "excluido": False}]},
  {"nome": "Óleo de soja", "meta": 2, "excluido": False,
   "marcaPreferida": "Soya",
   "variantes": [{"marca": "Soya", "tem": 2, "excluido": False,
                  "tamanhoEmbalagem": "900 ml"}]},
  {"nome": "Óleo composto", "meta": 1, "excluido": False,
   "marcaPreferida": "Dom Pedro",
   "variantes": [{"marca": "Dom Pedro", "tem": 2, "excluido": False}]}]}
cli.garantir_organizacao(_e_oleo)
eq(2, len([i for i in _e_oleo["estoque"] if not i.get("excluido")]),
   "cli regra oleo um recipiente + composto separado")
eq(4, cli.tem_total_estoque(cli.achar_estoque(_e_oleo, "Óleo de soja")),
   "cli regra oleo total das duas marcas")
eq(2, cli.achar_estoque(_e_oleo, "Óleo")["meta"],
   "cli regra oleo meta do tipo")
# mesmo EAN em dois lugares + EAN marca nova entra no tipo existente
_e_ean = {"itens": [], "faltas": [], "historico": [], "estoque": [
  {"nome": "Molho de tomate", "meta": 10, "minimo": 3, "excluido": False,
   "marcaPreferida": "Predilecta",
   "variantes": [{"marca": "Predilecta", "tem": 16, "excluido": False,
                  "tamanhoEmbalagem": "300 g"}]}]}
cli.definir_variante_estoque(
    _e_ean, "Molho de tomate tradicional stella doro sache 300g",
    "Stella Doro", tem=1, sabor="", tamanho="300 g",
    ean="7898930142197")
eq(1, len([i for i in _e_ean["estoque"] if not i.get("excluido")]),
   "cli regra ean marca nova sem item novo")
_molho_ean = cli.achar_estoque(_e_ean, "Molho de tomate")
eq(17, cli.tem_total_estoque(_molho_ean),
   "cli regra ean marca nova total preservado")
eq("7898930142197",
   cli.achar_variante(_molho_ean, "Stella Doro").get("codigoBarras"),
   "cli regra ean na variante certa")
eq(None, cli.achar_variante(_molho_ean, "Predilecta").get("codigoBarras"),
   "cli regra ean nao vaza pra outra marca")
eq(True, cli.mesmo_produto(
    {"nome": "Molho tradicional", "marca": "Stella Doro",
     "codigoBarras": "7898930142197"},
    {"nome": "Molho de tomate", "marca": "Stella Doro",
     "codigoBarras": "7898930142197", "tamanhoEmbalagem": "300 g"}),
   "cli regra mesmo ean dois lugares")
# baixa: sem marca tira da variante com mais; com marca tira dela
_e_baixa = {"itens": [], "faltas": [], "historico": [], "estoque": [
  {"nome": "Molho de tomate", "meta": 10, "excluido": False,
   "variantes": [{"marca": "Predilecta", "tem": 7, "excluido": False},
                 {"marca": "Quero", "tem": 2, "excluido": False}]}]}
cli.baixar_estoque(_e_baixa, "Molho tradicional", "", 1)
eq(6, cli.achar_variante(cli.achar_estoque(_e_baixa, "Molho de tomate"),
                         "Predilecta")["tem"],
   "cli regra baixa sem marca tira da variante com mais")
cli.baixar_estoque(_e_baixa, "Molho de tomate", "Quero", 1)
eq(1, cli.achar_variante(cli.achar_estoque(_e_baixa, "Molho de tomate"),
                         "Quero")["tem"],
   "cli regra baixa com marca tira dela")
# comparativo marca diferente mesmo tamanho fora; 500 x 1,2 fora
_e_comp_marcas = {"itens": [], "historico": [
  {"data": 1794827476000, "tipo": "mensal", "local": "Assaí", "itens": [
    {"nome": "Molho de tomate", "marca": "Predilecta", "qtd": 1,
     "precoCentavos": 145, "totalCentavos": 145, "classe": "mensal",
     "tamanhoEmbalagem": "300 g"},
    {"nome": "Amaciante", "marca": "Downy", "qtd": 1,
     "precoCentavos": 1049, "totalCentavos": 1049, "classe": "mensal",
     "tamanhoEmbalagem": "500 ml"}]},
  {"data": 1797174000000, "tipo": "mensal", "local": "Assaí", "itens": [
    {"nome": "Molho de tomate", "marca": "Stella Doro", "qtd": 1,
     "precoCentavos": 199, "totalCentavos": 199, "classe": "mensal",
     "tamanhoEmbalagem": "300 g"},
    {"nome": "Amaciante", "marca": "Comfort", "qtd": 1,
     "precoCentavos": 2399, "totalCentavos": 2399, "classe": "mensal",
     "tamanhoEmbalagem": "1,2 L"}]}]}
_comp_marcas = cli.comparativo_ultimas_mensais(_e_comp_marcas)
eq(0, len(_comp_marcas["itens"]),
   "cli regra comparativo marca diferente mesmo tamanho fora")
eq(0, len(_comp_marcas["tamanhosDiferentes"]),
   "cli regra comparativo marca diferente nao vira tamanho diferente")
# suco duplicado por sabor nao infla (uva usada 2 nao volta a 3)
_e_suco_dup = {"itens": [], "faltas": [], "historico": [], "estoque": [
  {"nome": "Suco em pó", "meta": 15, "excluido": False,
   "variantes": [
     {"marca": "Tang", "sabor": "uva", "tem": 2, "excluido": False,
      "atualizadoEm": 200},
     {"marca": "Tang", "sabor": "limão", "tem": 3, "excluido": False,
      "atualizadoEm": 200}]},
  {"nome": "Suco uva", "meta": 3, "excluido": False,
   "marcaPreferida": "Tang",
   "variantes": [{"marca": "Tang", "tem": 3, "excluido": False,
                  "atualizadoEm": 100}]},
  {"nome": "Suco limão", "meta": 3, "excluido": False,
   "marcaPreferida": "Tang",
   "variantes": [{"marca": "Tang", "tem": 3, "excluido": False,
                  "atualizadoEm": 100}]}]}
cli.garantir_organizacao(_e_suco_dup)
eq(1, len([i for i in _e_suco_dup["estoque"] if not i.get("excluido")]),
   "cli regra suco sabores um recipiente")
eq(5, cli.tem_total_estoque(cli.achar_estoque(_e_suco_dup, "Suco em pó")),
   "cli regra suco duplicado nao infla")
# regressao 17/12/2026: fusao com remoto antigo ressuscitava
# duplicado exato e derrubava meta do tipo (15/4 -> 3/1)
def _mk_sabor(nome, meta=3, minimo=1, ts=100, tem=3):
    return {"nome": nome, "meta": meta, "minimo": minimo,
            "excluido": False, "atualizadoEm": ts,
            "marcaPreferida": "Tang",
            "variantes": [{"marca": "Tang", "tem": tem,
                           "excluido": False, "atualizadoEm": ts}]}
_e_fusao = {"itens": [], "faltas": [], "historico": [], "estoque": [
  {"id": "acucar-ref", "nome": "Açúcar refinado", "meta": 4,
   "minimo": 1, "excluido": False, "atualizadoEm": 200,
   "marcaPreferida": "Assaí Chef",
   "variantes": [{"marca": "Assaí Chef", "tem": 3,
                  "excluido": False, "atualizadoEm": 200}]},
  {"id": "acucar", "nome": "Açúcar", "meta": 3, "excluido": True,
   "atualizadoEm": 200, "marcaPreferida": "Assaí Chef",
   "variantes": [{"marca": "Assaí Chef", "tem": 0,
                  "excluido": False, "atualizadoEm": 200}]},
  {"id": "suco-po", "nome": "Suco em pó", "meta": 15, "minimo": 4,
   "excluido": False, "atualizadoEm": 200,
   "variantes": [{"marca": "Tang", "sabor": "limão", "tem": 3,
                  "excluido": False, "atualizadoEm": 200},
                 {"marca": "Tang", "sabor": "uva", "tem": 2,
                  "excluido": False, "atualizadoEm": 200}]}]}
_remoto_antigo = {"estoque": [
  {"id": "acucar", "nome": "Açúcar", "meta": 3, "excluido": False,
   "atualizadoEm": 100, "marcaPreferida": "Assaí Chef",
   "variantes": [{"marca": "Assaí Chef", "tem": 3,
                  "excluido": False, "atualizadoEm": 100}]},
  {"id": "acucar-ref", "nome": "Açúcar refinado", "meta": 4,
   "minimo": 1, "excluido": False, "atualizadoEm": 100,
   "marcaPreferida": "Assaí Chef",
   "variantes": [{"marca": "Assaí Chef", "tem": 3,
                  "excluido": False, "atualizadoEm": 100}]},
  _mk_sabor("Suco limão", ts=300),
  _mk_sabor("Suco uva", ts=100)]}
cli._proteger_completar(_e_fusao, _remoto_antigo)
_ativos_fusao = [i for i in _e_fusao["estoque"] if not i.get("excluido")]
eq(2, len(_ativos_fusao), "cli fusao remoto duplicado sem ressuscitar")
eq(3, cli.tem_total_estoque(cli.achar_estoque(_e_fusao, "Açúcar")),
   "cli fusao duplicado exato sem dobrar")
_suco_fusao = cli.achar_estoque(_e_fusao, "Suco em pó")
eq(15, _suco_fusao["meta"], "cli fusao meta do tipo preservada")
eq(4, _suco_fusao["minimo"], "cli fusao minimo do tipo preservado")
eq(5, cli.tem_total_estoque(_suco_fusao),
   "cli fusao sabor duplicado sem inflar")
# meta/minimo: sabores distintos somam, mesmo sabor max, tipo manda
for _rot, _est, _meta, _minimo in [
    ("sabores distintos somam",
     [_mk_sabor("Suco limão"), _mk_sabor("Suco guaraná"),
      _mk_sabor("Suco uva")], 9, 3),
    ("mesmo sabor max",
     [_mk_sabor("Suco limão"), _mk_sabor("Suco limão")], 3, 1),
    ("sabores antes do tipo preserva",
     [_mk_sabor("Suco limão"), _mk_sabor("Suco guaraná"),
      {"nome": "Suco em pó", "meta": 15, "minimo": 4,
       "excluido": False, "atualizadoEm": 50,
       "variantes": [{"marca": "Tang", "sabor": "limão", "tem": 3,
                      "excluido": False, "atualizadoEm": 200}]}],
     15, 4)]:
    _ee = {"estoque": _est, "itens": [], "faltas": [], "historico": []}
    cli.garantir_organizacao(_ee)
    _suco = cli.achar_estoque(_ee, "Suco em pó")
    eq(_meta, _suco["meta"], f"cli meta {_rot}")
    eq(_minimo, _suco["minimo"], f"cli minimo {_rot}")
_fund_tipo = cli.fundir_item_estoque(
    {"nome": "Suco em pó", "meta": 15, "minimo": 4, "excluido": False,
     "atualizadoEm": 100,
     "variantes": [{"marca": "Tang", "sabor": "limão", "tem": 3,
                    "excluido": False, "atualizadoEm": 100}]},
    dict(_mk_sabor("Suco limão", ts=200), sabor="limão"))
eq(15, _fund_tipo["meta"], "cli fundir sabor novo nao derruba meta tipo")
eq(4, _fund_tipo["minimo"], "cli fundir sabor novo nao derruba minimo tipo")
# lapide: do tipo mata ativo antigo, de sabor nao mata recipiente,
# lista readicionada depois da exclusao fica
_e_lap = {"estoque": [
  {"nome": "Açúcar", "meta": 3, "excluido": True, "atualizadoEm": 300,
   "variantes": [{"marca": "Assaí Chef", "tem": 0,
                  "excluido": False, "atualizadoEm": 300}]},
  {"nome": "Açúcar refinado", "meta": 4, "minimo": 1,
   "excluido": False, "atualizadoEm": 100,
   "variantes": [{"marca": "Assaí Chef", "tem": 3,
                  "excluido": False, "atualizadoEm": 100}]},
  {"nome": "Suco Tang limão", "meta": 3, "excluido": True,
   "atualizadoEm": 300, "marcaPreferida": "Tang",
   "variantes": [{"marca": "Tang", "tem": 3,
                  "excluido": False, "atualizadoEm": 300}]},
  {"nome": "Suco em pó", "meta": 15, "minimo": 4, "excluido": False,
   "atualizadoEm": 100,
   "variantes": [{"marca": "Tang", "sabor": "limão", "tem": 3,
                  "excluido": False, "atualizadoEm": 100}]}],
  "itens": [
   {"nome": "Café", "qtd": 1, "excluido": True, "atualizadoEm": 300},
   {"nome": "Café", "qtd": 1, "excluido": False, "atualizadoEm": 100},
   {"nome": "Arroz", "qtd": 1, "excluido": True, "atualizadoEm": 100},
   {"nome": "Arroz", "qtd": 1, "excluido": False, "atualizadoEm": 300}],
  "faltas": [], "historico": []}
cli.garantir_organizacao(_e_lap)
eq(None, cli.achar_estoque(_e_lap, "Açúcar"),
   "cli lapide do tipo nao ressuscita ativo antigo")
eq(15, cli.achar_estoque(_e_lap, "Suco em pó")["meta"],
   "cli lapide de sabor nao mata recipiente")
eq(["Arroz"], [i["nome"] for i in _e_lap["itens"]
               if not i.get("excluido")],
   "cli lapide lista mata copia antiga e readicionado fica")

# regressao 17/12/2026 (pos-dedup, estado real): recipiente com o
# MESMO id do duplicado de sabor; canonizar carimba o duplicado
# como mais novo e a meta virava soma dos sabores (6/15 -> 9 -> 6).
# Edicao explicita mais nova do recipiente vence (inclusive baixar)
# e o ciclo ler/organizar/fundir remoto antigo e estavel.
def _estado_suco_real(meta=6, minimo=2, ts=200, carimbo=None):
    cont = {"id": "suco-limao", "nome": "Suco em pó", "meta": meta,
            "minimo": minimo, "excluido": False, "atualizadoEm": ts,
            "variantes": [
                {"marca": "Tang", "sabor": s_, "tem": t_,
                 "excluido": False, "atualizadoEm": ts}
                for s_, t_ in [("limão", 3), ("guaraná", 3),
                               ("uva", 3), ("baunilha e limão", 3),
                               ("maracujá", 2)]]}
    if carimbo:
        cont["metaAtualizadoEm"] = carimbo
    dup = [dict(_mk_sabor("Suco limão", ts=100), id="suco-limao"),
           dict(_mk_sabor("Suco guaraná", ts=100), id="suco-guarana"),
           dict(_mk_sabor("Suco uva", ts=100), id="suco-uva"),
           {"nome": "Suco Tang limão", "meta": 3, "excluido": True,
            "atualizadoEm": 300, "marcaPreferida": "Tang",
            "variantes": [{"marca": "Tang", "tem": 3,
                           "excluido": False, "atualizadoEm": 300}]}]
    return {"estoque": [cont] + dup, "itens": [], "faltas": [],
            "historico": []}
import copy as _copy
_e_real = _estado_suco_real()
for _ciclo in range(3):
    cli.garantir_organizacao(_e_real)
    _s = cli.achar_estoque(_e_real, "Suco em pó")
    eq((6, 2, 14), (_s["meta"], _s["minimo"],
                     cli.tem_total_estoque(_s)),
       f"cli ciclo real meta estavel {_ciclo}")
    eq(1, len([i for i in _e_real["estoque"]
               if not i.get("excluido")]),
       f"cli ciclo real um recipiente {_ciclo}")
for _meta, _minimo in [(15, 4), (10, 2)]:
    _e_edit = _estado_suco_real(meta=_meta, minimo=_minimo, ts=500,
                                carimbo=500)
    _remoto_velho = {"estoque": _copy.deepcopy(
        _estado_suco_real(meta=15, minimo=4, ts=200)["estoque"])}
    for _ciclo in range(3):
        cli.garantir_organizacao(_e_edit)
        cli._proteger_completar(_e_edit, _copy.deepcopy(_remoto_velho))
        cli.garantir_organizacao(_e_edit)
        _s = cli.achar_estoque(_e_edit, "Suco em pó")
        eq((_meta, _minimo, 14), (_s["meta"], _s["minimo"],
                                  cli.tem_total_estoque(_s)),
           f"cli edicao explicita {_meta}/{_minimo} ciclo {_ciclo}")

# fragrancia (3 sabonetes da Su, so teste)
t = cli.tipo_produto("Sabonete Flor de Ypê Rosas Brancas e Avelã 85g", "Ypê")
eq(t["nome"], "Sabonete", "cli sabonete nome")
eq(t["fragrancia"], "Rosas Brancas e Avelã", "cli fragrancia rosas")
eq(cli.fragrancia_produto("Flor de Ypê Frésia e Pêssego 85g", "Ypê"),
   "Frésia e Pêssego", "cli fragrancia fresia")
eq(cli.fragrancia_produto("Sabonete Ypê 85g", "Ypê"), "",
   "cli base so marca sem fragrancia")
e = {"historico": [
  {"id":"jan","data":1768435200000,"local":"Assaí","tipo":"mensal",
   "totalCentavos":600,"itens":[
    {"nome":"Sabonete","marca":"Ypê","sabor":"Rosas Brancas e Avelã",
     "fragrancia":"Rosas Brancas e Avelã","qtd":1,"precoCentavos":200,
     "tamanhoEmbalagem":"85 g","classe":"mensal"},
    {"nome":"Sabonete","marca":"Ypê","sabor":"Frésia e Pêssego",
     "fragrancia":"Frésia e Pêssego","qtd":1,"precoCentavos":200,
     "tamanhoEmbalagem":"85 g","classe":"mensal"}]},
  {"id":"fev","data":1771113600000,"local":"Assaí","tipo":"mensal",
   "totalCentavos":440,"itens":[
    {"nome":"Sabonete","marca":"Ypê","sabor":"Rosas Brancas e Avelã",
     "fragrancia":"Rosas Brancas e Avelã","qtd":1,"precoCentavos":220,
     "tamanhoEmbalagem":"85 g","classe":"mensal"},
    {"nome":"Sabonete","marca":"Ypê","sabor":"Gardênia e Argan",
     "fragrancia":"Gardênia e Argan","qtd":1,"precoCentavos":220,
     "tamanhoEmbalagem":"85 g","classe":"mensal"}]}]}
eq(len(cli.comparativo_ultimas_mensais(e)["itens"]), 1,
   "cli comparativo mesma fragrancia, diferente fora")
_antes_reset={"itens":[{"id":"i1","nome":"Arroz","excluido":False}],
 "faltas":[{"id":"f1","nome":"Cenoura","excluido":False}],
 "estoque":[{"id":"e1","nome":"Açúcar refinado","tem":3,"excluido":False,
   "variantes":[{"marca":"Assaí Chef","tem":3,"excluido":False}]}],
 "receitas":[{"id":"r1","nome":"Bife","excluido":False}],
 "historico":[{"id":"h1","origem":"qr","qrConfirmado":True,"excluido":False}],
 "referencias":{"cafe":1889},"limiteCentavos":99900}
_zerado=cli.zerar_tudo(_antes_reset,9999999999999)
eq(all(x["excluido"] for k in ("itens","faltas","estoque","receitas","historico")
       for x in _zerado[k]),True,"cli reset tudo lapide")
eq(_zerado["referencias"],{},"cli reset referencias vazias")
eq(_zerado["limiteCentavos"],30000,"cli reset limite padrao")
_e_old=dict(_antes_reset); cli._proteger_completar(_e_old,_zerado)
eq(_e_old.get("resetEm"),9999999999999,"cli reset remoto vence antigo")
_e_new=dict(_zerado); cli._proteger_completar(_e_new,_antes_reset)
eq(_e_new.get("resetEm"),9999999999999,"cli reset local nao ressuscita")
import copy as _cp
_e_same=_cp.deepcopy(_zerado); cli._proteger_completar(_e_same,_cp.deepcopy(_zerado))
eq(_e_same["historico"][0]["excluido"],True,"cli reset mesmo reset QR nao ressuscita")
_cen={"nome":"Cenoura","qtd":1,"porPeso":True,"pesoGramas":390,
 "precoCentavos":649,"totalCentavos":253,"descontoCentavos":59}
eq(cli.subtotal(_cen),253,"cli cenoura cheio nao zera")
eq(cli.pago_item(_cen),194,"cli cenoura pagou 1,94")
eq("pagou R$ 1,94" in cli.linha_desconto_item(_cen),True,"cli cenoura linha desconto")
_engolida={"resetEm":1000,"historico":[{"id":"qr-nov","origem":"qr",
 "qrConfirmado":True,"excluido":True,"resetEm":1000,"atualizadoEm":1000,
 "totalCentavos":29518,"itens":[{"nome":"Cafe","atualizadoEm":2000}]}]}
cli._organizar_estado(_engolida)
eq(_engolida["historico"][0]["excluido"],False,
   "cli recupera novembro engolida pela lapide")
_antiga={"resetEm":1000,"historico":[{"id":"qr-nov","origem":"qr",
 "qrConfirmado":True,"excluido":True,"resetEm":1000,"atualizadoEm":1000,
 "itens":[{"nome":"Cafe","atualizadoEm":500}]}]}
cli._organizar_estado(_antiga)
eq(_antiga["historico"][0]["excluido"],True,
   "cli lapide antiga nao ressuscita")
_exc={"estoque":[{"nome":"Café","tem":0,"meta":1,"minimo":0,
 "variantes":[{"marca":"Caboclo","tem":0}]}],
 "faltas":[{"id":"lap","nome":"Café","excluido":True,"automatica":False,
 "excluidaManual":True,"assinaturaEstoque":"0|0|1|0","atualizadoEm":2000}]}
eq(cli.sincronizar_falta_automatica(_exc,_exc["estoque"][0]),0,
   "cli excluir cafe automatica nao renasce")
eq(len([f for f in _exc["faltas"] if not f.get("excluido")]),0,
   "cli cafe segue fora da falta")
_leite={"itens":[],"estoque":[],"faltas":[
 {"id":"a","nome":"Leite","qtd":2,"automatica":True,"origem":"estoque","atualizadoEm":1000},
 {"id":"b","nome":"Leite","qtd":1,"automatica":False,"tamanhoEmbalagem":"1 L","atualizadoEm":2000}]}
cli._dedup_lista_falta(_leite,"faltas",3000)
_ativas=[f for f in _leite["faltas"] if not f.get("excluido")]
eq(len(_ativas),1,"cli leite duplicado uma linha")
eq(_ativas[0]["qtd"],3,"cli leite soma 1+2")
_cen={"itens":[],"estoque":[],"faltas":[
 {"id":"velha","nome":"Cenoura","qtd":1,"excluido":True,"excluidaManual":True,"atualizadoEm":1000},
 {"id":"nova","nome":"Cenoura","qtd":1,"tamanhoEmbalagem":"1 kg","atualizadoEm":2000}]}
cli._dedup_lista_falta(_cen,"faltas",3000)
eq(len([f for f in _cen["faltas"] if not f.get("excluido")]),1,
   "cli lapide dedupe nao mata item novo")
cli._dedup_lista_falta(_cen,"faltas",4000)
eq(len([f for f in _cen["faltas"] if not f.get("excluido")]),1,
   "cli fusao seguinte mantem contador")

# ===== auditoria 17/12/2026 =====
# empate fusao: lapide vence item/falta/estoque
_emp_local = {"itens": [{"id": "i1", "nome": "Arroz", "atualizadoEm": 1000}],
              "faltas": [{"id": "f1", "nome": "Café", "atualizadoEm": 1000}],
              "estoque": [{"id": "e1", "nome": "Café", "tem": 2,
                           "atualizadoEm": 1000,
                           "variantes": [{"marca": "Caboclo", "tem": 2,
                                          "atualizadoEm": 1000}]}],
              "historico": []}
_emp_remoto = {"itens": [{"id": "i1", "nome": "Arroz", "excluido": True,
                          "atualizadoEm": 1000}],
               "faltas": [{"id": "f1", "nome": "Café", "excluido": True,
                           "atualizadoEm": 1000}],
               "estoque": [{"id": "e1", "nome": "Café", "tem": 0,
                            "excluido": True, "atualizadoEm": 1000,
                            "variantes": [{"marca": "Caboclo", "tem": 0,
                                           "excluido": True,
                                           "atualizadoEm": 1000}]}],
               "historico": []}
cli._proteger_completar(_emp_local, _emp_remoto)
eq(True, _emp_local["itens"][0].get("excluido"), "cli empate lapide vence item")
eq(True, _emp_local["faltas"][0].get("excluido"), "cli empate lapide vence falta")
eq(True, _emp_local["estoque"][0].get("excluido"), "cli empate lapide vence estoque")
# escalares por carimbo
_esc = {"itens": [], "faltas": [], "estoque": [], "historico": [],
        "limiteCentavos": 30000, "limiteAtualizadoEm": 1000,
        "localCompra": "Outro", "localCompraEm": 1000, "atualizadoEm": 3000}
cli._proteger_completar(_esc, {"itens": [], "faltas": [], "estoque": [],
    "historico": [], "limiteCentavos": 50000, "limiteAtualizadoEm": 2000,
    "localCompra": "Assaí", "localCompraEm": 2000, "atualizadoEm": 2000})
eq(50000, _esc["limiteCentavos"], "cli fusao limite novo nao volta")
eq("Assaí", _esc["localCompra"], "cli fusao local novo nao volta")
# PUT devolve fundido: adota
_adota = {"itens": []}
eq(True, cli.adotar_resposta_put(_adota, {"ok": True, "estado": {"itens": [1]}}),
   "cli adota estado do put")
eq([1], _adota["itens"], "cli estado adotado")
eq(False, cli.adotar_resposta_put(_adota, {"ok": True}),
   "cli put antigo sem estado nao adota")
# excluir lista/falta copias compativeis manual tamanho unico
_exc_l = {"itens": [
    {"id": "a", "nome": "Leite", "tamanhoEmbalagem": "1 L"},
    {"id": "b", "nome": "Leite"},
    {"id": "c", "nome": "Leite", "tamanhoEmbalagem": "500 ml"},
    {"id": "d", "nome": "Leite", "tamanhoEmbalagem": "1 L",
     "origem": "semanal", "status": "peguei"}]}
cli.excluir_copias_compativeis(_exc_l["itens"], _exc_l["itens"][0])
eq(True, _exc_l["itens"][0].get("excluidaManual"), "cli excluir lista manual")
eq(False, bool(_exc_l["itens"][1].get("excluido")),
   "cli excluir sem tamanho ambiguo fica")
eq(False, bool(_exc_l["itens"][2].get("excluido")),
   "cli excluir outro tamanho fica")
eq(False, bool(_exc_l["itens"][3].get("excluido")),
   "cli excluir semanal nao mistura")
_exc_uni = {"itens": [{"id": "a", "nome": "Leite", "tamanhoEmbalagem": "1 L"},
                      {"id": "b", "nome": "Leite"}]}
cli.excluir_copias_compativeis(_exc_uni["itens"], _exc_uni["itens"][0])
eq(True, _exc_uni["itens"][1].get("excluido"),
   "cli excluir copia sem tamanho unico")
_exc_f = {"faltas": [
    {"id": "a", "nome": "Suco em pó", "sabor": "uva",
     "tamanhoEmbalagem": "25 g"},
    {"id": "b", "nome": "Suco em pó", "sabor": "uva"},
    {"id": "c", "nome": "Suco em pó", "sabor": "limão"}]}
cli.excluir_falta_manual(_exc_f, "Suco em pó uva 25 g")
eq(True, _exc_f["faltas"][1].get("excluido"),
   "cli excluir falta copia sem tamanho")
eq(True, _exc_f["faltas"][1].get("excluidaManual"),
   "cli excluir falta manual marca")
eq(False, bool(_exc_f["faltas"][2].get("excluido")),
   "cli excluir falta outro sabor fica")
# falta automatica nao renasce com peguei; sem peguei cria
_peg = {"itens": [{"id": "s1", "nome": "Café", "origem": "semanal",
                   "status": "peguei", "qtd": 1}],
        "faltas": [], "estoque": [], "historico": []}
cli.definir_estoque(_peg, "Café", tem=0, meta=2)
eq(0, len([f for f in _peg["faltas"] if not f.get("excluido")]),
   "cli falta automatica nao renasce com peguei")
_peg["itens"][0]["status"] = "pendente"
cli.reconciliar_faltas_estoque(_peg)
eq(1, len([f for f in _peg["faltas"] if not f.get("excluido")
           and f.get("automatica")]),
   "cli falta automatica volta sem peguei")
# baixa filtra sabor/fragrancia/marca
_bx = {"itens": [], "faltas": [], "historico": [], "estoque": [
    {"nome": "Suco em pó", "tem": 10, "meta": 10, "variantes": [
        {"marca": "Tang", "sabor": "uva", "tem": 5},
        {"marca": "Tang", "sabor": "limão", "tem": 5}]}]}
_rbx = cli.baixar_estoque(_bx, "Suco em pó", "Tang", 99, sabor="uva")
eq(5, _rbx["baixado"], "cli baixa sabor so da variante")
eq(5, _rbx["total_depois"], "cli baixa sabor nao toca outro")
# desconto nao passa total
_desc = {"historico": [{"id": "c1", "local": "Mercado",
                        "subtotalCentavos": 1000, "descontoCentavos": 0,
                        "totalCentavos": 1000, "itens": []}]}
eq(False, cli.editar_compra_manual(_desc, "c1", local="Outro", desconto=1001),
   "cli desconto maior recusa")
eq("Mercado", _desc["historico"][0]["local"], "cli desconto maior nao muta")
eq(True, cli.editar_compra_manual(_desc, "c1", desconto=1000),
   "cli desconto igual total aceita")
eq(0, _desc["historico"][0]["totalCentavos"], "cli desconto igual total zero")
# Comprei soma qtd ja existente no armario (CLI repoe direto)
_comp = {"itens": [], "historico": [], "estoque": [],
         "faltas": [{"id": "f1", "nome": "Café", "qtd": 2}]}
cli.definir_estoque(_comp, "Café", tem=1, meta=4)
cli.comprar_falta(_comp, "Café", unidades=2)
eq(3, cli.tem_total_estoque(cli.achar_estoque(_comp, "Café")),
   "cli comprei soma qtd")
# QR preserva peguei outro contexto/lapides; papel unidade nota
_qr = {"itens": [
        {"id": "m1", "nome": "Arroz", "categoria": "Mercearia", "status": "pendente", "qtd": 1},
        {"id": "s1", "nome": "Queijo ralado", "categoria": "Frios", "origem": "semanal",
         "status": "peguei", "qtd": 3, "precoCentavos": 399,
         "flagCarrinho": True},
        {"id": "lap", "nome": "Feijão", "excluido": True,
         "atualizadoEm": 1000}],
       "faltas": [], "historico": [], "referencias": {},
       "estoque": [{"nome": "Papel higiênico", "tem": 0, "meta": 12,
                    "unidadeEstoque": "rolos", "unidadesPorPacote": 12,
                    "variantes": [{"marca": "Neve", "tem": 0}]}]}
_nota_qr = {"ok": True, "local": "Mercado", "emitente": "X", "data": agora,
            "chaveHash": "hashaudcli1", "subtotalCentavos": 3000,
            "descontoCentavos": 0, "totalCentavos": 3000, "itens": [
                {"nome": "ARROZ 5KG", "qtd": 1, "precoCentavos": 2000,
                 "totalCentavos": 2000, "porPeso": False, "pesoGramas": 0,
                 "codigo": "1", "unidade": "UN"},
                {"nome": "PAPEL HIGIENICO NEVE 12 ROLOS", "qtd": 12,
                 "precoCentavos": 83, "totalCentavos": 1000,
                 "porPeso": False, "pesoGramas": 0, "codigo": "2",
                 "unidade": "UN"}]}
cli.arquivar_nota(_qr, _nota_qr)
_qj = next(i for i in _qr["itens"] if i["nome"] == "Queijo ralado")
eq("peguei", _qj["status"], "cli qr nao destroi peguei outro contexto")
eq(399, _qj["precoCentavos"], "cli qr peguei preco intacto")
eq(True, any(i["id"] == "lap" and i.get("excluido") for i in _qr["itens"]),
   "cli qr lapide fica")
eq(True, any(i["id"] == "m1" and i.get("excluido") for i in _qr["itens"]),
   "cli qr casado vira lapide")
eq(12, cli.tem_total_estoque(cli.achar_estoque(_qr, "Papel higiênico")),
   "cli papel unidade nota nao multiplica")
eq("pacote", cli.unidade_nota_papel("PT"), "cli papel PT pacote")
eq("unidade", cli.unidade_nota_papel("UN"), "cli papel UN unidade")
# previsto respeita flag (+peguei)
_prev = {"itens": [
    {"id": "a", "nome": "Arroz", "status": "pendente", "qtd": 1,
     "precoRefCentavos": 2000, "flagCarrinho": True},
    {"id": "b", "nome": "Feijão", "status": "pendente", "qtd": 1,
     "precoRefCentavos": 1000},
    {"id": "c", "nome": "Café", "status": "peguei", "qtd": 1,
     "precoCentavos": 1500, "totalCentavos": 1500}],
    "estoque": [], "faltas": []}
eq(3500, cli.total_previsto(_prev), "cli previsto so flag e peguei")
# dedupe base: vencedor mais novo, lapide vencedor-1
_base_dup = {"itens": [
    {"id": "velha", "nome": "Arroz", "categoria": "Mercearia", "qtd": 1,
     "precoRefCentavos": 2129, "precoCentavos": 0, "totalCentavos": 2129,
     "status": "pendente", "excluido": False, "atualizadoEm": 1000},
    {"id": "nova", "nome": "Arroz", "categoria": "Mercearia", "qtd": 1,
     "precoRefCentavos": 2129, "precoCentavos": 0, "totalCentavos": 2129,
     "status": "pendente", "excluido": False, "atualizadoEm": 2000}],
    "faltas": [], "estoque": []}
# so roda a parte de grupos se a assinatura for da base; senao o
# dedup lista/falta garante vencedor mais novo do mesmo jeito
cli.deduplicar(_base_dup)
_ativas_base = [i for i in _base_dup["itens"] if not i.get("excluido")]
eq(1, len(_ativas_base), "cli dedupe uma copia ativa")
eq("nova", _ativas_base[0]["id"], "cli dedupe mais novo vencedor")
_lap_base = [i for i in _base_dup["itens"] if i.get("excluido")]
eq(True, all(i["atualizadoEm"] < _ativas_base[0]["atualizadoEm"]
             for i in _lap_base), "cli dedupe lapide vencedor-1")

# voz ordem livre (Su 18/12/2026): qtd depois da marca/preco
eq((1, "maionese heinz"), cli.interpretar("maionese heinz uma unidade"),
   "cli voz uma unidade depois da marca")
eq((3, "maionese heinz"), cli.interpretar("maionese heinz 3 unidades"),
   "cli voz 3 unidades depois da marca")
eq((3, "maionese heinz"), cli.interpretar("3 unidades de maionese heinz"),
   "cli voz ordem classica")

# v2.45 lapide manual x copia carimbo novo; maionese soma 7
_volta = {"atualizadoEm": 9999, "itens": [], "estoque": [], "historico": [],
          "faltas": [
              {"id": "am1", "nome": "Amaciante", "sabor": "A r",
               "fragrancia": "A r", "qtd": 1, "excluido": True,
               "excluidaManual": True, "atualizadoEm": 1000},
              {"id": "am2", "nome": "Amaciante", "qtd": 1,
               "atualizadoEm": 9999}]}
cli._organizar_estado(_volta)
eq(0, len([f for f in _volta["faltas"] if not f.get("excluido")]),
   "cli lapide manual nao volta")
eq("Maionese", cli.tipo_produto("Maionese as")["nome"], "cli tipo residuo")
eq("", cli.sabor_valido("A r"), "cli sabor espurio")
_maio = {"atualizadoEm": 9000, "faltas": [], "estoque": [], "historico": [],
         "itens": [
             {"id": "m1", "nome": "Maionese", "marca": "Heinz",
              "origem": "semanal", "status": "peguei", "qtd": 3,
              "precoCentavos": 699, "atualizadoEm": 1000},
             {"id": "m2", "nome": "Maionese as", "origem": "semanal",
              "status": "peguei", "qtd": 3, "precoCentavos": 699,
              "atualizadoEm": 5000},
             {"id": "m3", "nome": "Maionese uma", "origem": "semanal",
              "status": "peguei", "qtd": 1, "precoCentavos": 699,
              "atualizadoEm": 9000}]}
cli._dedup_lista_falta(_maio, "itens", 10000)
_maio_ativas = [i for i in _maio["itens"] if not i.get("excluido")]
eq(1, len(_maio_ativas), "cli maionese uma linha")
eq(7, _maio_ativas[0]["qtd"], "cli maionese 3 mais 3 mais 1 igual 7")
# v2.46 fonetica contextual + pendente livre vazado some
eq("Maionese", cli.tipo_produto("Maionese heineken")["nome"], "cli tipo heineken contextual")
eq("Heinz", cli.tipo_produto("Maionese raiz")["marca"], "cli marca raiz contextual")
eq(("Maionese", "Heinz"), cli.extrair_marca("maionese heineken"), "cli extrair heineken")
eq("", cli.tipo_produto("Cerveja heineken")["marca"], "cli cerveja heineken nao Heinz")
_livre46 = {"atualizadoEm": 9000, "faltas": [], "historico": [],
            "estoque": [{"nome": "Maionese", "marcaPreferida": "Heinz",
                         "tem": 7, "meta": 1,
                         "variantes": [{"marca": "Heinz", "tem": 7}]}],
            "itens": [
                {"id": "h1", "nome": "Maionese heineken", "origem": "livre",
                 "status": "peguei", "qtd": 3, "precoCentavos": 699,
                 "atualizadoEm": 1000},
                {"id": "h2", "nome": "Maionese", "marca": "Heinz",
                 "origem": "livre", "status": "peguei", "qtd": 2,
                 "precoCentavos": 699, "atualizadoEm": 5000},
                {"id": "h3", "nome": "Maionese raiz", "origem": "livre",
                 "status": "peguei", "qtd": 2, "precoCentavos": 699,
                 "atualizadoEm": 9000}]}
cli._organizar_estado(_livre46)
_ativas46 = [i for i in _livre46["itens"] if not i.get("excluido")]
eq(1, len(_ativas46), "cli livre heineken heinz raiz uma linha")
eq(7, _ativas46[0]["qtd"], "cli livre soma 7")
_vaz46 = {"atualizadoEm": 1000, "faltas": [], "historico": [],
          "estoque": [{"nome": "Maionese", "tem": 7, "meta": 1}],
          "itens": [{"id": "v1", "nome": "Maionese heineken",
                     "origem": "livre", "status": "pendente", "qtd": 3,
                     "atualizadoEm": 1000}]}
cli._organizar_estado(_vaz46)
eq(0, len([i for i in _vaz46["itens"] if not i.get("excluido")]),
   "cli pendente livre vazado some")
# mesmo item, precos diferentes: linhas separadas, total soma
_dif = {"atualizadoEm": 13000, "faltas": [], "estoque": [], "historico": [],
        "itens": [
            {"id": "d1", "nome": "Maionese", "marca": "Heinz",
             "origem": "livre", "status": "peguei", "qtd": 3,
             "precoCentavos": 699, "precoGondolaCentavos": 699,
             "atualizadoEm": 1000},
            {"id": "d2", "nome": "Maionese", "marca": "Heinz",
             "origem": "livre", "status": "peguei", "qtd": 2,
             "precoCentavos": 799, "precoGondolaCentavos": 799,
             "atualizadoEm": 5000},
            {"id": "d3", "nome": "Maionese", "marca": "Heinz",
             "origem": "livre", "status": "peguei", "qtd": 1,
             "precoCentavos": 699, "atualizadoEm": 9000}]}
cli._organizar_estado(_dif)
_dif_ativas = [i for i in _dif["itens"] if not i.get("excluido")]
eq(2, len(_dif_ativas), "cli precos diferentes duas linhas")
eq(4, [i["qtd"] for i in _dif_ativas
       if (i.get("precoGondolaCentavos") or i.get("precoCentavos")) == 699][0],
   "cli preco 699 soma so o dele")
eq(2, [i["qtd"] for i in _dif_ativas
       if (i.get("precoGondolaCentavos") or i.get("precoCentavos")) == 799][0],
   "cli preco 799 linha dele")
eq(4 * 699 + 2 * 799,
   sum(i["qtd"] * (i.get("precoGondolaCentavos") or i["precoCentavos"])
       for i in _dif_ativas),
   "cli precos diferentes total soma tudo")
cli._organizar_estado(_dif)
eq(2, len([i for i in _dif["itens"] if not i.get("excluido")]),
   "cli precos diferentes idempotente")


# v2.49 limite separado: estado antigo nao apaga semanal/livre
_lim_estado = {"atualizadoEm": 999999, "limiteCentavos": 30000,
               "limiteAtualizadoEm": 1000, "itens": [], "faltas": [],
               "estoque": [], "historico": []}
_lim_remoto = {"atualizadoEm": 2000, "limiteCentavos": 40000,
               "limiteAtualizadoEm": 2000,
               "limiteSemanalCentavos": 10000,
               "limiteSemanalAtualizadoEm": 2000,
               "limiteLivreCentavos": 5000,
               "limiteLivreAtualizadoEm": 2000,
               "itens": [], "faltas": [], "estoque": [], "historico": []}
cli._proteger_completar(_lim_estado, _lim_remoto)
eq(10000, _lim_estado.get("limiteSemanalCentavos"),
   "cli merge nao apaga limite semanal")
eq(5000, _lim_estado.get("limiteLivreCentavos"),
   "cli merge nao apaga limite livre")
eq(40000, _lim_estado.get("limiteCentavos"),
   "cli merge limite mensal novo vence")

print(f"{ok} passaram, {falhas} falharam"); sys.exit(1 if falhas else 0)

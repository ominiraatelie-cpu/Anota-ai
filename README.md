# Anota Aí, Muse

App Android **nativo** (Java, sem WebView/PWA) só para o celular da Su.
Ela dita a lista para a Muse no chat (texto ou áudio), a Muse arquiva e a
lista aparece no app; no mercado, em vez de digitar, ela fala
"Muse, 3 pacotes de café por 15 reais cada" e o app anota quantidade, preço
e subtotal no carrinho, contra o limite. Azul céu (gradiente #5B9BD5 ->
#2F6FB3), escolhido pela Su. Funciona offline; sincroniza quando há sinal.

**Isolamento total:** nada interligado com Gestão Òmìnira, Controle Financeiro
dos Silva ou Mesa de Arcanos — backend próprio no Cloudflare (Worker `anota-ai-su` + KV dedicado
`anota-ai-su`; PC hospedado em anota-ai-muse-su.pages.dev),
token próprio, keystore própria, sem login (o app nem tem tela de login).

## O que tem
- Lista por categoria (ordem de corredor), busca, progresso x de y pegos,
  pegos riscam e descem, repetir última compra, desfazer última ação.
- Voz: item com preço, infiltrado, "não tem", item por peso, limite
  ("meu limite agora é 400 reais"), falta em casa ("acabou o café"),
  local da compra ("compra no Assaí", "local da compra: Atacadão").
  Mãos livres experimental (desligado).
- **Local da compra** (v1.3): cartão visível no topo da lista, editável por
  toque (com sugestões dos locais já usados), por voz ou pelo chat (CLI);
  sincroniza, vai pro histórico, histórico filtra e totaliza por local,
  evolução de preço mostra o local de cada compra. Fechar sem local continua
  permitido; após fechar, o local atual limpa e fica nas sugestões.
- **Falta em casa**: lista permanente separada; jogar um/tudo na lista do
  mercado sem duplicar; "não tem" volta pra falta; pegou, resolve.
- **Limite atualizável** por toque na barra, por voz ou pelo chat (CLI);
  aviso ao encostar/passar; histórico guarda o limite da época.
- **Histórico por mês**: total, nº de compras, média, comparação com o mês
  anterior (R$ e %); compra abre itens; item abre evolução de preço.
- **Comparação de valores**: ao anotar preço vs última vez (caiu/subiu);
  fechamento com economia vs referência, infiltrados e desconto separados,
  nome do mercado opcional.
- **Botão Atualizar no app** (um toque): verifica `/versao` no Worker
  isolado, baixa `/apk` e abre a instalação por cima. Versão atual na tela.
- Letra Menor/Normal/Maior (botão A), exportar histórico CSV/JSON (backup).

- **v1.4 (15/12/2026)**: QR do cupom NFC-e (câmera/galeria/chave digitada;
  Worker interpreta a página da SEFAZ-SP, app busca direto do celular se a
  SEFAZ recusar datacenter; conferência antes de arquivar, infiltrados,
  dedupe por hash da chave — chave/CPF nunca guardados); Lista mensal sem
  valores em item pendente (quantidade habitual, 📈 oscilação mês a mês);
  cards brancos com borda azul céu + sombra sobre fundo azul (nada de branco
  no branco); Falta em casa é a tela inicial; Receitas (exemplo bife à
  parmegiana editável, jogar faltas); pré-lista do mês seguinte pelo padrão
  (revisão antes de aplicar, infiltrados recorrentes como sugestão);
  **estoque do armário com meta** (comprar = meta − tem; pré-lista usa o
  estoque, item cheio fica fora com aviso; fechar compra soma, "acabou"
  zera; conferência dia 30 com notificação local, hora 9/10/18h, aviso no
  app perto do dia 30); **voz em todo o app** (microfone grande fixo em
  todas as telas + mãos-livres sempre visível, rearma após cada comando;
  roteia item/falta/estoque/meta/receita/limite/local/não-tem; desfazer e
  corrigir por voz; vibração ao anotar).
  CLI nova: `qr`, `qr-arquivar`, `receitas`, `receita-adicionar`,
  `receita-faltas`, `pre-lista`, `estoque`, `estoque-definir`, `meta`,
  `conferencia`, `preco` mês a mês.

- **v1.5 (15/12/2026, correções dos prints reais da Su no Moto G52)**:
  botões nativos do celular visíveis (barra de navegação clara com ícones
  escuros + insets, nada cortado no rodapé); abas/mãos-livres alinhados na
  mesma altura com textos inteiros; um título só por tela; limite/previsto/
  pegos só na Lista mensal (outras telas mostram o contexto delas); Falta
  em casa vazia compacta com resumo do armário, sem vazio morto; **Excluir
  visível em cada receita** (com confirmação, lápide na fusão); **compra
  confirmada por QR travada** (selo "📷 QR confirmado", sem editar
  itens/valores/local/data no app e na CLI `compra-editar`/`compra-excluir`;
  compra manual continua editável); **categorias em tudo** (estoque e falta
  agrupados na mesma ordem de corredor da lista mensal, categoria automática
  pelo nome/lista e editável nos diálogos; CLI `estoque`/`falta`/`conferencia`
  agrupadas, `receita-excluir` nova).
  Achado: o previsto caiu de R$ 299,02/30 itens para R$ 292,84/29 porque o
  **Suco 2× (R$ 6,18)** foi excluído às 13:08 de 15/12 — a própria Su
  confirmou que pode ter apagado no teste; **não restaurado**, aguardando
  ela dizer se quer de volta no modelo mensal.

- **v1.6 (15/12/2026)**: permissão nunca assedia na abertura (aviso dia 30
  mora no Estoque, microfone pede no toque com caminho p/ configurações).
- **v1.7 (15/12/2026, varredura de padrão visual — "Padrão não existe nesse
  app??")**: tokens únicos de card/botão/título/apoio; nome de item sempre
  com 1ª letra maiúscula em todas as telas e ao arquivar (app, CLI, Worker;
  dedupe por caixa); Falta em casa enxuta (uma informação uma vez só, resumo
  do armário dentro do botão, atalhos do semanal); fileira do microfone
  alinhada e medida em 412dp com fonte grande; aba ativa destacada;
  pré-lista agrupada por categoria + seção "já tem o bastante".
- **v1.8 (15/12/2026)**: marca por item (oscilação item+marca, voz com marca,
  QR extrai marca da nota, comparativo entre marcas, marcas da compra-base).
- **v1.9 (15/12/2026, correção da Su testando a voz)**: botão de voz vira
  **push-to-talk** — "🎤 Segura e fala com a Muse": apertou e segurou ouve
  na hora (botão vermelho "🔴 Ouvindo… solta pra anotar" + vibração),
  soltou anota e mostra o cartão; toque curto mostra a dica "segura o
  botão enquanto fala", sem travar; trechos de pausa são juntados num
  comando só e parcial é aproveitado ao soltar; mãos livres continua o
  modo separado de escuta em sequência (segurar manda e ele retoma depois).
  Chips/atalhos (semanal da Falta, locais, marcas) brancos com borda azul
  céu e texto escuro — fim do "apagado, azul no azul, sem borda".

- **v1.10 (15/12/2026)**: QR do cupom robusto (parâmetros originais do QR,
  variantes SEFAZ, cookies/charset, parser local reserva, erro honesto).
- **v1.11 (15/12/2026, regra da Su)**: separação **🛒 Mensal x 🧺 Extra**
  (nome dela; "por fora" era feio) com flag visível e filtrável
  (Todas · Mensal · Extra) no histórico, conferência do QR (troca de lado
  antes de arquivar), fechamento e pontos do comparativo. Item guarda
  origem (modelo/falta/receita/desconhecido) e classe; infiltrado é só o
  extra desconhecido dentro da compra mensal. Compra mista rateia o
  desconto; limite mensal só conta a mensal; dezembro separa Mensal
  R$ 324,65 · Extra R$ 43,78 (compra de hoje reclassificada sem tocar
  valores da nota). Comparativo/oscilação por item+marca usa mensal+extra.
  Item extra repetido (2+ compras) pergunta uma vez: virou mensal (entra
  no modelo) ou semanal (atalho na Falta); "agora não" silencia.
  CLI: `historico [AAAA-MM] [mensal|extra]`, `historico-meses` separado,
  `preco` com flag de origem, `compra-tipo`, `destino`, `promocoes`.

- **v1.12–v1.14 (15/12/2026, prints da Su)**: nomes limpos da nota
  (Biscoito de manteiga · Marilan), peso em kg, flag por item só em compra
  mista, oscilação simples (última vez grande, mês a mês caiu/subiu, menor
  preço); card do histórico compacto (data+valor na mesma linha, item em
  duas colunas, valor nunca órfão); resumo da compra linha a linha na ordem dela (🎯 Limite era /
  🏷️ Desconto / 🧺 Infiltrados / 📦 itens / 📈 pagou a mais ou
  ▼ economizou), valor juntinho do rótulo, grade 2 por linha (comparação em
  largura toda; fonte grande empilha), respiro vertical/horizontal
  entre linhas/itens/blocos; sem ✕ por item (tirar item mora no
  Editar, com confirmação; QR travado sem edição); cabeçalho sem repetir
  o split Mensal/Extra do card do mês; filtros do histórico compactos e
  fixos fora da rolagem (chips pequenos Todas/Mensal/Extra + QR e locais
  roláveis com nome curto/apelido editável — toque longo no chip ou no
  local do card; CLI `apelido`); dica do microfone curta, sem corte.
  Testes v1.14: 239 lógica/voz + 183 estado + 93 CLI + 44 Worker.
- **v1.15 (15/12/2026)**: Atualizar em UM toque de verdade (regressão
  relatada pela Su: "voltou o botão de clicar duas vezes"). Causa: só
  toasts passageiros, sem progresso — segundo toque disparava outro
  download sobre o mesmo arquivo; e o caminho da permissão mandava tocar
  de novo. Agora: diálogo de progresso (procurando → baixando % → aviso
  de que a confirmação seguinte é do Android), trava de reentrada com
  botão desabilitado "⏳ Atualizando…", retry automático de rede e
  retomada automática da instalação ao voltar da permissão.

- **v1.16 (15/12/2026)**: desconto por item quando o cupom discrimina
  ("Desconto no item 2 − 2,00", foto da Su), linha própria embaixo do
  item igual ao cupom, comparativo/oscilação pelo valor pago.
- **v1.17 (15/12/2026, decisão da Su: "Desfaz o rateio, deixa só o que
  a nota diz")**: regra permanente — **nunca ratear desconto**. Desconto
  por item só quando a nota discrimina; a parte sem discriminação fica
  sem dono no card da compra ("🏷️ Desconto sem item identificado −
  R$ 8,58" na base de 13/12), sem mexer no preço de nenhum item e sem
  "(estimado)" em lugar nenhum. Comparativo usa o valor pago só onde há
  desconto discriminado; nos demais, preço cheio. Rateio da v1.16
  apagado do estado real (base: total R$ 324,65, desconto −R$ 11,98,
  discriminado R$ 3,40, sem dono R$ 8,58).

- **v1.18 (15/12/2026, "você não consegue puxar pelo QR code?")**:
  reler o QR de compra **já arquivada** completa o que faltava nela em
  vez de só dizer "já existe": conferência lista item a item o que será
  preenchido (descontos discriminados, marca/nome limpo, peso, código e
  descrição da nota) e o botão **"🏷️ Completar a compra com esse cupom"**
  aplica sem duplicar e sem mudar o total, com resumo ("🏷️ N descontos
  identificados, agora fecha os −R$ 11,98"). Compra-base de 13/12 sem
  hash é reconhecida por data+local+totais (líquido/bruto/desconto) +
  itens que casam — a Su escaneou o cupom do Assaí na v1.17 e caiu como
  compra nova; classificação Mensal/infiltrados da base é mantida
  (cenoura/margarina/requeijão infiltrados R$ 26,22; "Ref mid baun/lim"
  é Suco baunilha e limão · Mid, item da lista). Resumo da conferência
  mostra bruto, desconto e líquido. CLI equivalente: `qr` mostra o plano
  e `qr-arquivar` completa a existente.

- **v1.65 (16/12/2026, print da Su no estoque aberto)**: botoes
  Usou/Repos/lapis + Marca/Editar ainda grandes e em duas fileiras
  desalinhadas. Detalhe de item com uma marca so agora tem TODAS as
  acoes numa fileira so — **− Usou · + Repos · + Marca · Editar**
  (ou − 1 rolo/+ 1 rolo), pequenas (36dp, fonte 12,5), repartindo a
  largura por igual e com bordas alinhadas; lapis duplicando o Editar
  saiu. Varias marcas: acoes pequenas por marca e fileira geral na
  mesma largura. Testes: 501 + 453 + 255 + 83 = 1292.
- **v1.64 + PC v2.4 (16/12/2026, revisão total)**: Su mandou
  "Revisa o app TODO!" — varredura de todas as telas/modais/detalhes
  do app e do PC com a régua dela (sem redundância, sem textão, sem
  botão enorme, respiro, alinhado, lista limpa) + renders 412dp de
  todas as telas em `workspace/proactivity/anota-ai-revisao-total/`.
  **Navegação nova (desenho dela): aba 📋 Listas com 🏠 Semanal,
  🛒 Mensal e 🍳 Receitas dentro** (seletor discreto no topo; some o
  botão Receitas do meio da Falta); navegação de baixo vira Listas ·
  Estoque · Histórico · Comparativo. **EAN visível no detalhe aberto**
  (estoque/lista/semanal/histórico, discreto, só EAN válido — código
  interno da nota nunca aparece como EAN; Papel higiênico Hyris segue
  sem EAN, o da Familiar é de outra marca). Detalhe do estoque limpo
  (marca/preço/meta uma vez só, ações pequenas − Usou/+ Repôs ou
  − 1 rolo/+ 1 rolo), modal de editar estoque enxuto (só campos
  relevantes; papel higiênico sem unidade nem peso; EAN editável com
  leitura; marca atual não duplica nos chips; botões do diálogo
  menores), detalhe da Semanal ao tocar, e limpeza de textos/botões
  em Comparativo, Histórico, evolução, pré-lista, Receitas, QR e
  formulários. PC igual: bloco Listas com Semanal/Mensal/Receitas,
  detalhe com EAN ao clicar, estoque sem rolos repetidos.
  Testes: 501 lógica + 453 estado + 255 CLI + 83 Worker = 1292.
- **v1.62 + PC v2.2 (16/12/2026, código de barras do produto)**: Su
  testou um EAN no chat ("podemos incrementar isso, facilitaria muito
  na descrição"). Formulários de adicionar (Falta, Lista e Estoque no
  celular; Falta e Lista no PC) ganharam **📷 Ler código de barras**:
  câmera lê EAN/UPC (ou digita), procura **primeiro nas compras/notas
  dela** e depois nas bases públicas abertas (Open Food/Beauty/
  Products Facts, via Worker `/produto` com cache no KV isolado) e
  preenche nome/marca/tamanho. Não achou = avisa honesto, sem inventar;
  o código fica gravado no item (`codigoBarras`) pra próxima vez.
  CLI: `produto <ean>`.
  Testes: 501 lógica + 442 estado + 244 CLI + 83 Worker = 1270.
- **v1.57 + PC v1.7 (16/12/2026, aba Comparativo)**: Su aprovou a
  prévia ("QUE LINDOOOOO pq nao deixa igualzinho???") e a aba entrou
  igual: **📈 Comparativo** na navegação (Falta · Lista · Estoque ·
  Histórico · Comparativo; Receitas mora num botão na Falta),
  subtítulo "Novembro → dezembro · Assaí · preço que você pagou",
  resumo azul (5 caíram e 1 subiu), **▼ Caiu / ▲ Subiu**, uma linha
  por item sem card (emoji, nome·marca, preço anterior → atual,
  diferença colorida à direita), seletor ⇅ Ordenar (maior mudança /
  nome) e toque no item abre o mês a mês + menor preço já pago.
  Base: as duas últimas compras **mensais**, item+marca repetido,
  preço **pago** cada (desconto discriminado entra; sem dono não
  mexe em item). PC ganhou o bloco igual, com detalhe ao clicar.
  Correção junto: "Milho pip yoki" é milho de pipoca Yoki, não fubá
  (entrava errado no comparativo). CLI: `comparativo`.
  Testes: 474 lógica + 417 estado + 220 CLI + 79 Worker = 1190.
- **v1.59 + PC v1.9 (16/12/2026, 500 por 500)**: Su corrigiu a
  v1.58 — "vc nao pode fazer comparativo por litro, vc tem que
  comparar 500 por 500". Nada de preco por litro/kg da embalagem em
  lugar nenhum: so compara item+marca+MESMO tamanho; tamanho
  diferente e item separado, sem delta (Downy 500 ml R$ 10,49 e
  1,2 L R$ 17,90 na secao ⚖️ Tamanho diferente — nao comparei;
  resumo volta a 5 cairam e 1 subiu). Serie mes a mes, menor preco
  (um por tamanho) e comparativo entre marcas seguem a mesma regra
  no app, PC e CLI. Item por peso de balanca segue em R$/kg.
  Testes: 497 logica + 432 estado + 236 CLI + 79 Worker = 1244.
- **v1.58 + PC v1.8 (16/12/2026, tamanho da embalagem)**: Su apontou
  o erro — Downy de novembro era **500 ml (R$ 10,49)** e o de dezembro
  **1,2 L (pagou R$ 17,90)**; comparativo só item+marca dizia "subiu
  R$ 7,41". Agora o tamanho sai da descrição da nota (ml/L/g/kg/un/
  rolos, número solto "pouch 500"), entra na chave item+marca+tamanho
  e, quando difere, compara **por litro/kg**: Downy R$ 20,98/L →
  R$ 14,92/L, **caiu R$ 6,06/L** (6 caíram, 1 subiu). Mesmo código da
  nota herda o tamanho conhecido (café/detergente/molho/papel
  toalha seguem comparando); tamanho de um lado só sem mesmo código
  **não compara** (seção ⚖️ na aba; biscoito Marilan extra sem
  tamanho). Série mês a mês, menor preço, comparativo entre marcas
  e referência pago×pago seguem a mesma regra. Tamanho gravado no
  item (`tamanhoEmbalagem`, protegido na fusão), migração
  `garantirTamanhos` e CLI `tamanho "amaciante downy" "1,2l" 2026-12`
  (correção dela aplicada). Regras de nome de novembro completadas
  no app/CLI (Amac dow=Downy, leite Líder, sabonete Ypê etc.).

- **v1.69 + PC v2.6 (16/12/2026, EAN do molho)**: Su adicionou molho
  Stella Doro pelo codigo — camera nao leu (EAN 1D deitado no buffer do
  sensor em pe; agora tenta quadro girado 90/centro/invertido no mesmo
  quadro) e, digitado, entrou duplicado com nome cru da base. Nome da
  base limpo em app/PC/Worker/CLI (tira marca/tamanho/embalagem:
  "Molho de tomate tradicional stella doro sache 300g" -> Molho de
  tomate, marca Stella Doro 300 g) e item cru ja existente junta no
  item certo como variante, com EAN na variante (busca por codigo acha
  variante). Molho real: tem 18 (17 Predilecta + 1 Stella Doro).
  Testes: 506 logica + 473 estado + 267 CLI + 84 Worker = 1330.

- **v1.68 + PC v2.5 (16/12/2026, meta x mínimo + auditoria)**: desenho
  da Su — **meta** completa a lista de mercado, **mínimo** é o alerta
  de acabando (Falta automática só no mínimo/zero; abaixo da meta sem
  alerta fica cinza "faltam X pra meta"). Mínimo padrão ~1/4 da meta,
  editável no modal (Tem/Meta/Mínimo) e por voz ("mínimo do papel
  toalha é 1"); cabeçalho conta "acabando (no mínimo)". Papel toalha
  em rolos: pacote de 2, meta 2 rolos (1 pacote/mês), mínimo 1 rolo,
  comprar em pacotes (pré-lista/Falta idem). Auditoria pedida por ela
  ("revisa os seus erros"): suco em pó tinha colapsado de novo na
  sincronização antiga (tem 6) — sabores restaurados das lápides uma
  vez (tem 14, flag anti-ressurreição); amaciante da lista estava
  500 ml de novembro (corrigido p/ 1,2 L de dezembro, fonte pela
  compra mais recente); EAN do macarrão chegou ao estoque; nomes da
  lista = estoque (Óleo de soja, Tempero Sazón, Açúcar refinado,
  Macarrão parafuso, Fubá mimoso, Atum com marca). Sem duplicados
  ativos (lista 30, estoque 29); leite tem 1 = mínimo 1 entrou na
  Falta. Testes: 503 lógica + 470 estado + 264 CLI + 83 Worker = 1320.

## Estado (15/12/2026)
- **v1.3 (versionCode 4) publicada no botão Atualizar**: local da compra como
  campo de primeira classe (pedido da Su: "faltou o LOCAL da compra").
  Testes: 87 de lógica + 37 de estado/fusão + 10 da CLI.
- v1.2 (versionCode 3) publicada no botão Atualizar (correção dos prints da Su:
  lista dobrada da v1.1 deduplicada no aparelho e no Worker — ids determinísticos
  da semente + `Estado.deduplicar()`/CLI, 30 itens/R$ 299,02; modal do item
  redesenhado; cabeçalho compacto; busca filtra ao digitar). Testes: 75 de lógica
  + 20 de estado/fusão (`testes/TesteEstado.java`, stub org.json só de teste).
- v1.1 (versionCode 2) foi a primeira sincronizando: Worker + KV no Cloudflare
  da Su, `backend/.config.json` local (fora do Git, 600), APK e manifesto de
  versão publicados no KV para atualização pelo app. Instala por cima da v1.0
  (mesmo pacote `com.mercadodasu.app`, mesma keystore).
- Lista-base de 13/12 no backend (previsto R$ 299,02, limite R$ 300),
  falta em casa vazia, histórico vazio.
- **GitHub pendente do passo da Su:** criar repo privado
  repo próprio do Anota Aí, Muse (integração retorna 403 ao criar, como
  no Silva) e selecionar no app do GitHub do Muse; projeto versionado local.
- Página de instalação pronta em `site/index.html` (azul céu); publicação no
  Pages ficou para depois (upload direto via API é o caminho do wrangler);
  entrega atual por link temporário da Muse + atualização dentro do app.

## Como a Muse opera (CLI)
```
backend/cli.py listar | adicionar "2 arroz" | remover "cafe"
backend/cli.py falta | falta-adicionar "cafe" | falta-jogar [nome...]
backend/cli.py limite [400]
backend/cli.py local [nome|limpar]   # local da compra atual
backend/cli.py gasto-local [local] [AAAA-MM|tudo]  # "quanto gastei no Assaí esse mês?"
backend/cli.py historico [AAAA-MM] [mensal|extra] | historico-meses | total-mes [AAAA-MM]
backend/cli.py compra-tipo <id> mensal|extra | destino "item" mensal|semanal|nao | promocoes
backend/cli.py preco "cafe" | comparativo
backend/cli.py publicar <apk> <versionCode> <versionName>
```
Aceita lista/falta/limite ditados por áudio transcrito no chat.

## Build e testes
`./build.sh` gera o APK (requer ~/jdk17 e ~/android-sdk; endpoint/token de
`backend/.config.json`). Testes: `javac` + `TesteLogica` em `testes/`
(parser de voz, dinheiro, falta, limite, comparação).
A keystore `anota-ai-claude.keystore` é a assinatura do app: **guardar cópia
de segurança fora da máquina**, senão atualização futura não instala por cima.

- **v2.0 + PC v4.0 (17/12/2026, Su: "refaça todo o app... MARAVILHOSO")**:
  reorganização sem remendo — cabeçalho enxuto (nome+versão numa linha,
  título da tela é a aba ativa, sem título triplo, dica do microfone só
  quando relevante), margem lateral única de 16, botões em três alturas,
  PC claro igual ao celular (sem gradiente/sombra, letra maior, EAN 14).
  Dados reconstruídos limpos a partir das notas de nov/dez e do estado
  dela (backup em `backup-rebuild-2026-12-17/`): nome canônico único
  (Atum, Tempero · Sazón, Suco em pó + sabor na lista), meta/mínimo
  coerentes (café meta 1, sabonete meta 6, papel toalha mínimo 1 rolo,
  molho mínimo 3), variante zerada não polui, EAN da marca/sabor certo
  (guaraná não vaza pra limão/uva), local Ulisses unificado e fusão
  canônica no app/CLI/Worker pra duplicado não ressuscitar nem inflar
  (tempero tinha inflado na fusão; restaurado tem 2). Histórico,
  comparativo (5 caíram, 1 subiu), lista mensal (30 itens, R$ 299,02)
  e limite R$ 300 preservados. Testes: 509 + 486 + 285 + 94.
- **v2.1 + PC v4.1 (17/12/2026, mesma madrugada)**: conferência pós-publicação
  pegou o Tempero inflado de novo (tem 12): lápide "Tempero Sazón" guardava
  tem 10 e, ao ressuscitar numa sincronização, o duplicado de nome somava.
  Correção nos três clientes: duplicado de nome nunca soma (vale o maior) e
  lápide não guarda quantidade (exceto sabores do suco, que a restauração
  lê). Tempero restaurado tem 2. Testes: 509 + 486 + 287 + 94 = 1376.
- **v2.4 + PC v4.3 (17/12/2026)**: regra única de produto (mesmo EAN
  ou mesmo tipo+tamanho; marca dentro do tipo no estoque, meta/mínimo
  do tipo, baixa sem marca tira da que tem mais, comparativo
  tipo×tipo mesmo tamanho qualquer marca sem preço por litro, EAN de
  marca nova entra no tipo) espelhada em app/CLI/Worker/PC, sem
  tabelinha manual; layout aprovado pela Su com correções (folha
  branca, título grande sem nome do app, Semanal/Receitas funcionais,
  falar sem cobrir último item, novembro abrindo a compra real,
  comparativo com tamanho visível). Worker novo aguarda deploy
  aprovado por ela. Testes: 529 + 557 + 349 + 148 + 32 = 1615.
- **v2.7 (17/12/2026, uma aba por vez — tela inicial)**: nome
  "Anota Aí, Muse 🛒" centrado e maior (22), letra **Média** como
  padrão de abertura (migração preserva Menor/Maior escolhidos),
  menu ⇅ agrupado por assunto (Nesta tela / Semanal ou Compras /
  Voz / App), Semanal com "Jogar tudo na lista mensal" visível,
  categoria e Lista/Comprei na própria linha. Outras abas sem
  correção nesta rodada, salvo topo/letra/menu compartilhados.
- **v2.6 + PC v4.5 (17/12/2026)**: app igual as 5 telas mostradas
  a Su (folha margem 10/raio 18 no topo, cabecalho dentro da folha,
  nome "Anota Ai, Muse" centrado, abas em pilula, linhas 13,
  contextos/secoes das telas, comparativo sem faixa, detalhe so ao
  abrir; filtros e jogar tudo no seletor). Sem mudanca de dados.
- **v2.5 + PC v4.4 (17/12/2026)**: correção do travamento relatado
  pela Su na v2.4 ("app travando, nem consegui ver") + emojis de
  volta nos itens ("tava fofo") + topo limpo ("não gostei desse
  monte de emojis na primeira linha"). Causa provada com o estado
  real: a organização pesada (deduplicar/garantir*) rodava inteira
  a cada abertura e a cada redesenho da tela inicial, com
  tipo/tamanho/emoji/categoria recalculados e regex compilada a
  cada chamada (~1,78 s no desktop frio; no Moto G52, trava).
  Correção: caches com teto + Pattern pré-compilados, carimbo
  `organizacaoVersao` (abertura seguinte pula a sequência),
  redesenho sem garantir*, fusão carimba e comparação de mudança
  por JSON canônico (ordem de chaves não vira reenvio/redesenho).
  Emojis antes do nome em Listas/Estoque/Histórico/Comparativo/
  Receitas/pré-lista e no PC (açúcar 🥄, nunca 🍬). Topo enxuto:
  título grande + UM seletor ⇅ (ordenar/tamanho/ocultar/atualizar/
  letra/desfazer/mãos livres/voz e, na Mensal, mercado/QR/
  pré-lista/local/busca/infiltrado) + botão + redondo; linha de
  sincronização só aparece se der problema. Sem deploy de Worker
  (aguarda sim dela), sem apagar dados. Testes: 535 + 562 + 349 +
  148 + 32 = 1626.
- **v2.9 + PC v4.6 (17/12/2026, reformulação explicada pela Su)**:
  tela inicial sem Compartilhar (foi pra Configurações → Família),
  Semanal/Mensal/Receitas ao abrir; voz com destino explícito
  ("anotar na lista semanal... três pacotes de queijo ralado"),
  modo Anotar falta × Comprando separados por lista ("cheguei ao
  mercado" na Semanal compra semanal, na Mensal compra mensal;
  fora do mercado falar item anota e não risca; "comprei X" compra,
  "falta X" anota; "terminei" mostra o valor previsto da nota pela
  gôndola antes do QR); item comprado risca, vai pra "No carrinho"
  e o total correndo fica em rodapé fixo com progresso/limite;
  Mensal sem marca, quantidade = meta − estoque, Cheguei visível,
  alerta "você está levando a mais"; voz mãos livres entende
  quantidade/marca/sabor/preço por extenso ("quatro pacotes de suco
  em pó da marca Tang sabor uva a noventa e nove centavos cada");
  estoque Acabando em cima, pacote×unidade em unidades (papel
  higiênico mínimo 4 un, pacote de 12, uso baixa 1 un), marca
  dentro do item com total independente; refresco em pó = suco em
  pó sem duplicar, feijão carioca ≠ feijão preto; Histórico por mês
  Semanal/Extra × Mensal com detalhe abrindo por toque;
  comparativo mesma marca E mesmo tamanho (500×500, 1 L×1 L,
  500 g×500 g), marca/tamanho diferente fora, sem preço por litro,
  referências pago/gôndola estritas por marca — espelhado em
  app/PC/CLI/Worker (Worker sem deploy, aguarda sim dela).
  Testes: 583 + 575 + 358 + 153 + 41 = 1710.

- **v2.10 + PC v4.7 (17/12/2026, fragrância + ocultar categoria)**:
  sabonete/perfumedos com fragrância como variante dentro do item
  (igual sabor do suco): Sabonete total soma, dentro Ypê 85 g por
  fragrância (Rosas Brancas e Avelã, Frésia e Pêssego, Gardênia e
  Argan), cada EAN na sua fragrância; EAN extrai fragrância do nome
  e, se a base só trouxer item/marca, o formulário pergunta uma vez
  e guarda EAN→fragrância sem duplicar item; voz/texto aceita
  fragrância; comparativo mesma marca + mesmo tamanho + mesma
  fragrância quando houver, nota sem fragrância compara marca +
  tamanho sem inventar, fragrância diferente não mistura.
  Semanal (e Mensal/PC) com botão escrito Ocultar/Mostrar por
  categoria, escolha gravada, oculta mostra título + quantos itens.
  Espelhado app/PC/CLI/Worker (Worker sem deploy, aguarda sim dela;
  /produto já devolve fragrância quando o deploy for autorizado).
  Testes: 596 + 581 + 363 + 159 + 49 = 1748.

- **v2.11 + PC v4.8 (17/12/2026, prints reais do Moto G52)**:
  sem camada fantasma de diálogo, sem faixas/fundo azul de toque
  preso, cabeçalho opaco e rolagem recortada (nada sob o subtítulo);
  microfone ancorado em faixa própria acima da navegação (nunca
  cobre item, check ou valor); botão Cheguei em duas linhas sem
  corte; previsto só do que falta pra meta (já tem o bastante =
  comprar 0, sem check sem legenda); Suco em pó duplicado junta de
  verdade sem dobrar/perder sabores (organização v3 roda uma vez);
  Histórico com grade 2 por linha também na letra maior, lápis
  rotulado "✏️ Local" e nome limpo consistente (Suco em pó sabor ·
  marca, valor travado do QR intacto). Testes: 596 + 588 + 363 +
  159 + 49 = 1755.

- **PC v4.9 (17/12/2026, layout do PC igual ao app v2.11)**:
  Su disse que o layout do PC estava bem desatualizado (grade de
  blocos 2x2, nome pequeno, formulario cheio de campos). Agora:
  folha branca unica sobre azul ceu, nome centrado grande, nav
  nomeada Listas/Estoque/Historico/Comparativo uma tela por vez,
  Semanal/Mensal/Receitas em pilulas, digitar item na frente
  entendendo "2 leite 4,50"/"3 pacotes de queijo ralado" com
  quantidade/unidade/marca/EAN recolhidos em "Mais detalhes",
  Cheguei no mercado visivel na Semanal e na Mensal com barra
  No carrinho total correndo x limite, limite editavel, Peguei
  riscado com preco de gondola, Mensal sem marca mostrando
  meta/tem/comprar pra meta, Historico Semanal/Extra x Mensal
  com grade 2 por linha e desconto no item com pagou cada,
  Comparativo mesma marca+tamanho+fragrancia com marca na linha.
  Funcoes/dados mantidos. Testes PC 63 + Worker 159 + CLI 363.

- **PC v5.0 (17/12/2026, PC sem mercado)**: Su perguntou pra que
  "Cheguei ao mercado" no PC — ela tem razao: PC e planejar/editar
  em casa, mercado e celular. Removidos do PC o botao Cheguei, a
  barra No carrinho, o modo comprando e o botao Peguei. PC fica
  Listas Semanal/Mensal/Receitas planejar e digitar, Mensal sem
  marca meta-estoque previsto/limite editavel, Estoque, Historico,
  Comparativo, ocultar categoria e EAN. Compra em andamento vinda
  do celular aparece so como leitura ("Comprando no celular"),
  sem iniciar compra. App intacto v2.11. Testes PC 68 + Worker 159
  + CLI 363.

- **v2.12 (17/12/2026, microfone sem barulho)**: Su relatou "ele fica
  fazendo um barulho" ao conferir o estoque. Causa: apito do
  reconhecedor do Android a cada start/stop/rearme. Agora o app
  silencia so as saidas do apito por instantes e restaura o volume
  exato dela; silencio/erro nao rearma em loop (push-to-talk tolera
  pausas com espera crescente e para; maos livres desliga sozinho por
  silencio); trocar de tela/sair do app para a escuta e invalida
  rearme pendente. Desenho mantido: toca trava, fala, Enviar/Cancelar;
  segurar e soltar tambem. Feedback visual/vibracao, sem som.
  Video dela no modo comprando semanal: maos livres nao liga sozinho
  ao entrar comprando (padrao aperta Falar item/fala/Enviar, botao
  explicito "Maos livres"/"Parar maos livres"), um aviso por vez na
  faixa da dica sem toast sobreposto e textos coerentes com a trava;
  Terminei/fechar com carrinho R$0 nao arquiva nem cria historico, e a
  compra manual zerada criada no teste foi removida com lapide via CLI
  (backup em backup-v212-2026-12-17/, compras reais intactas).
  Testes: 604 + 593 + 363 + 159 + 68 = 1787.

- **v2.13 (17/12/2026, confirmar estoque + reset total)**: ao anotar
  estoque por voz, confirmacao editavel antes de salvar com item,
  quantidade, marca, valor pago/cada, tamanho, sabor/fragrancia e
  meta; marca/valor so da fala/EAN/historico da mesma marca, branco
  permitido sem inventar. Fala sem quantidade mantem a atual e
  quantidade vazia nunca zera. Texto/EAN e variante ganharam valor.
  Causa do acucar zerado: variante ja excluida/zerada e duplicado
  mesmo id ativo+lapide; dedupe simultaneo sem matar lapide nova.
  Su mandou zerar o app todo pra subir notas Assai nov/dez e refazer:
  backup completo fora do Git, lapides de listas/faltas/estoque/
  receitas/historico, referencias vazias, limite R$300 e resetEm
  vencendo copia antiga em app/CLI/Worker. Testes: 614 + 610 + 368
  + 161 + 68 = 1821.

- **v2.14 + PC v5.2 (17/12/2026, reset nao ressuscita)**: causa da
  volta do Historico/Comparativo apos o reset: fusao tratava compra
  QR como "nunca excluida" e desfazia a lapide do reset no mesmo
  resetEm; referencias renasciam do historico. Lapide de reset
  (resetEm no registro) vence ate QR travado em app/CLI, empate no
  Worker vence a lapide, epoca resetEm rejeita estado anterior.
  App todo zerado de novo e cliente antigo simulado (PUT do backup
  pre-reset) rejeitado: historico/listas/falta/estoque/referencias
  vazios. Worker deployado preservando KV e segredo.
  Testes: 614 + 611 + 369 + 162 + 68 = 1824.

- **v2.15 (17/12/2026, conferencia QR coerente)**: print dela com
  Extra inteira azul mas itens "-> Mensal". Agora item mostra
  "Agora: Mensal/Extra" e botao "Trocar pra..."; escolha do topo
  com ✓ no selecionado e todos itens atualizam juntos. Apos
  reset/sem modelo mensal, desconhecido nao presume Extra: nenhuma
  opcao pre-selecionada, sugestao Mensal com motivo em compra grande
  e arquivar so libera apos toque explicito dela. Titulo Conferir
  cupom inteiro sem seletor, faixa Falar item escondida na
  conferencia. Testes: 614 + 617 + 369 + 162 + 68 = 1830.

- **v2.16 + PC v5.3 (17/12/2026, desconto manual principal)**: Su:
  "quando sobe a nota e ela nao le o desconto, preciso de um local pra
  colocar o desconto" e foto do cupom ruim. Botao primario
  "Colocar desconto" sempre visivel na conferencia QR e "Colocar/
  Completar desconto" na compra aberta do Historico/PC: campo
  "Desconto da nota" + "Desconto neste item" opcional por item.
  Nunca rateia; so total fica sem dono; soma dos itens nao passa do
  total; liquido recalcula e divergencia da nota alerta. QR arquivado
  so completa discriminado sem mudar itens/valores/total. Foto/SEFAZ
  viraram opcao secundaria. Testes nov/dez so em teste:
  614 + 631 + 369 + 162 + 77 = 1853.

- **v2.17 + PC v5.4 (17/12/2026, desconto com ponto)**: print real
  da Su na nota de novembro: teclado decimal sem virgula, digitou
  "1.60" no Molho Predilecta e o parser tratava ponto como milhar
  (160 reais), recusando desconto maior que o item. Campo de
  dinheiro aceita ponto e virgula como decimal em centavos inteiros
  ("1.60" = "1,60" = 160; milhar "1.234,56" continua), mascara leve
  so ao sair do campo. Modal de desconto com nome limpo + tamanho
  ("Molho de tomate · Predilecta · 300 g", "Oleo de soja · Soya ·
  900 ml") e erro dentro do modal acima de Cancelar/Salvar, sem
  toast cobrindo botoes. Testes: 625 + 634 + 369 + 162 + 83 = 1873.

- **v2.23 + PC v5.6 (17/12/2026, novembro pos-reset + lentidao)**:
  Su arquivou novembro sem desconto, abriu Estoque, voltou ao
  Historico e a compra sumiu. Causa: registro QR novo nascia sem
  `atualizadoEm` e com o mesmo id `qr-<hash>` da lapide do reset;
  na fusao a lapide vencia e engolia a compra recem-arquivada.
  Correcao nos 4 lados: arquivar/fechar grava
  `arquivadoEm`/`atualizadoEm`, compra com carimbo (ou itens com
  carimbo) posterior ao reset vence a lapide, e
  `recuperarComprasReset` revive compra engolida na abertura/fusao
  sem recadastrar (lapide antiga pre-reset continua excluida).
  Persistencia do arquivar QR virou commit sincrono antes de trocar
  de tela. Lentidao: `mudou()` serializa uma vez so, desenhar nao
  calcula mensal fora da lista, JSON canonico da sync so quando o
  cru difere. Worker deployado preservando KV/segredo.
  Testes: 692 + 653 + 376 + 169 + 88 = 1978.

- **v2.37 + PC v6.3 (17/12/2026, prints da Su)**: trocar de
  aba/tela abre a rolagem no topo (a Semanal parecia vazia com
  estimativa de 7 itens porque a ScrollView reaproveitada guardava
  a posicao; redesenho da mesma tela mantem), fora das Listas o
  botao grande "Jogar tudo na lista mensal" (segue no seletor), o
  card "Acabou alguma coisa?" e a barra verde "No carrinho"
  (total mora no painel do Carrinho). Catalogo sem duplicar de
  verdade: estoque pelas variantes, tipo/marca/tamanho/unidade
  normalizados (PT = un, 500 = 500 g), incompleto sem tamanho
  funde no completo, generico nao duplica especifico; marca/
  tamanho/sabor diferentes seguem linhas diferentes.
  Quadradinho azul cheio ao clicar, sem bandeirinha, app e PC.
  Testes: 797 + 736 + 378 + 183 + 93 = 2187.

- **v2.38 (17/12/2026, print do catalogo + regras da Su)**:
  catalogo UMA linha por TIPO+TAMANHO com tamanho discriminado
  (Margarina 500 g e 1 kg sao duas linhas; Leite 1 L de duas
  marcas e uma so), marca/sabor nao aparecem nem separam,
  sem tamanho funde no com tamanho, 1000 g = 1 kg e 1000 ml =
  1 L. Adicionar pelo catalogo leva tipo+tamanho (500 g nao
  soma na linha de 1 kg) sem zerar o estoque. Excluir DO
  CARRINHO sem fazer a compra volta pra lista de compras com
  o quadradinho desmarcado, sem sumir e sem mexer no estoque
  (peguei e falta pegar, Semanal e Mensal) — diferente de
  excluir DA LISTA, que apaga de vez. Botoes do Carrinho
  nomeados e juntos numa fileira: Etiqueta, Maos livres e
  Falar item, larguras iguais e fonte que encolhe pra caber
  sem cortar. Testes: 797 + 758 + 378 + 183 + 93 = 2209.

# Histórico de versões — Anota Aí

Diário das versões (v1.0 a v2.42), movido do README em 18/12/2026. Está como
foi escrito na época: nomes antigos ("Anota Aí, Muse"), o PC hospedado (removido
em 18/12/2026) e a numeração fora de ordem são histórico, não o estado atual.
O estado atual está no [README](README.md).

## Versões
- **v2.54 (18/12/2026)**: 4 defeitos dos prints da Su na v2.53
  ("pode corrigir"). (1) Estoque item aberto: fileira de ações
  nunca corta texto — 5 botões viram 3+2, 4 viram 2+2, rótulos
  encurtados nomeados ("🎯 Meta e mínimo", "🗑 Excluir"), letra
  14. (2) Histórico: chips de filtro quebram em fileiras que
  cabem, sem rolagem horizontal escondida ("📍 Todos os lugares"
  inteiro). (3) Card da compra: contagem de itens uma vez só, no
  cabeçalho (saiu do resumo). (4) "Completar/Colocar desconto"
  virou botão normal nomeado, sem largura total (Histórico e
  conferência do QR), função igual. Receitas intocada.
- **v2.53 (18/12/2026)**: pacote dos Pacotes 2 e 3 aprovado nas
  prévias ("pode fazer todas as telas") + regra do destino.
  (1) Menu Opções enxuto abrindo de baixo: Compartilhar lista,
  Copiar lista em texto (no lugar de "Exportar"), Catálogo de
  itens, Local do mercado; uma casa por ação (QR no Histórico,
  Etiqueta/Mãos livres no Carrinho, Limite no painel do
  Carrinho); duplicatas fora dos demais menus sem remover função
  (ordenar/tamanho/busca/pré-lista/infiltrado/jogar tudo moram em
  Configurações contextual; "Guardar cópia do histórico" no lugar
  de exportar). (2) Diálogo do item com hierarquia: tem/meta/
  comprar uma vez, Comprei grande azul, Editar/Mover no meio,
  duas exclusões juntas no fim em vermelho, campos rotulados,
  rolagem quando não cabe. (3) Conferência do QR: um número
  principal (total pago), subtotal/desconto numa linha, desconto
  dito uma vez por item já abatido, Mensal/Extra inteira no topo,
  Cancelar nota/Subir nota fixos embaixo lado a lado sem rolar;
  dedupe, desconto discriminado nunca rateado, compra travada,
  classificação e cancelar voltando ao Histórico preservados.
  (4) Evolução de preço sem repetir: preço atual uma vez, resumo
  numa frase, barrinhas por mês, cada compra numa linha só
  (data, mercado, preço, variação); mesma marca+tamanho+
  fragrância, pago×pago e gôndola×gôndola em blocos separados,
  sem preço por litro/kg. (5) Linha de item Opção B: nome sempre
  na mesma margem em Semanal/Mensal/Carrinho; lista branca com
  quadradinho azul e selo "comprar X", sem marca/valor; carrinho
  azul claro, check verde, item riscado com marca e valor.
  (6) Confirmação de exclusão padrão ("Excluir X?" + frase do que
  acontece, Cancelar à esquerda, Excluir vermelho nomeado à
  direita) em lista/estoque/histórico; excluir do carrinho segue
  direto com faixa Desfazer. Mais: um nome por tela, menus sem
  botão enorme nem jargão, Comprei mesmo fluxo curto na Semanal
  e na Mensal, emoji com padrão, margem lateral única e respiro
  final menor, código morto óbvio removido (cartaoLocal,
  linhaEstimativa, botaoPreLista, botaoCompartilharLista, barra
  total do carrinho fora da aba e filtrarHistorico). Regra do
  destino: a lista selecionada manda o destino do item falado
  (Mensal aberta + "acabou..." entra na Mensal e zera o armário;
  Semanal aberta entra na Semanal; destino explícito falado vence
  a tela; Carrinho segue a aba; limite falado vale pra aba
  aberta; "Anotado." sempre em falar item). Receitas intocada.
  Testes: Logica 890, Estado 901, Worker 233, CLI 444, app
  compilou. Aguardando publicação + teste no aparelho.
- **v2.52 (18/12/2026)**: 3 itens anotados na conferência da Su
  (8/8 aprovados nas v2.49-v2.51). (1) Item da Semanal falado na
  compra livre sumia (caso mostarda): nascia origem "livre" e a
  falta era resolvida; apagar/cancelar não voltava pra Semanal.
  Agora voz/etiqueta/manual na livre vinculam à Semanal quando
  casa com falta ativa (`vincularSemanalDaFalta`), e
  excluir/cancelar devolve a falta desmarcada; livre sem falta
  continua sumindo. (2) Nota do QR: botões nomeados "✓ Subir
  nota" e "✕ Cancelar nota" na conferência; cancelar (botão ou
  voltar do Android) descarta sem arquivar e volta pra tela de
  onde abriu (Histórico), nunca Listas. (3) "Anotado." falado em
  todo falar item que registra item/falta, qualquer tela/contexto
  (helper `falarAnotado()`, aquecimento de 300 ms); comandos que
  não são falar item continuam sem fala. Receitas intocada.
- **v2.51 (18/12/2026)**: leitor de QR com a mão balançando
  (relato da Su: "se a mao balancar ele tem dificuldade").
  O leitor agora mede a nitidez do centro de cada quadro e não
  gasta a tentativa em quadro muito borrado: segura o menos
  borrado e espera um nítido por até ~350 ms (mão firme decodifica
  na hora, como sempre). Após ~2 s sem ler, a estratégia
  caprichada (TRY_HARDER) entra 3× por ciclo em vez de 1, e nela
  um segundo binarizador (GlobalHistogram) tenta o mesmo quadro
  se o híbrido falhar. Só QrActivity/Logica; demais modos da
  câmera e Receitas intocados.
- **v2.50 (18/12/2026)**: correção pontual da resposta falada —
  no Moto G52 o "Anotado." saía cortado ("tado"), com o início
  comido logo após o reconhecedor liberar o microfone. Agora o
  app toca 300 ms de silêncio (`playSilentUtterance`) pra aquecer
  a saída de áudio antes de falar "Anotado." (texto inalterado).
  Nada mais mudou; Receitas intocada.
- **v2.49 (18/12/2026)**: pacote aprovado pela Su nas prévias
  (Listas Semanal/Mensal, Carrinho, Estoque, Histórico e
  Comparativo aprovados um a um; Receitas intocada).
  Correções: (1) resposta falada só "Anotado."; (2) card
  "já entrou 2× como extra" some no "Agora não" (busca
  alternativa da decisão pela chave do tipo); (3) faixa de
  aviso temporária (~6s, ✕ pra fechar, não segue pra outras
  abas, sem toast duplicado ao excluir/desfazer do carrinho).
  Limite separado por contexto — mensal, semanal e livre, cada
  um com seu valor editável no botão "✏️ Limite" do painel do
  Carrinho; limite antigo vira o da mensal, semanal/livre
  começam sem limite; merge app/CLI/Worker por carimbo, estado
  antigo não apaga limite novo.
  Layout: lista só item + selo "comprar X" (meta do estoque
  menos o que tem; meta completa = "já tem o bastante"
  apagadinho sem quadradinho), sem marca/valor/tamanho/
  estimativa/limite na lista, Compartilhar/Catálogo no menu
  Opções, Mensal agrupada por categoria; Carrinho com painel
  único de dinheiro, ações acima da lista e um botão final
  "✓ Terminei — conferir no caixa"; Estoque com conferência
  do dia 30 recolhida numa linha, ACABANDO primeiro e botões
  nomeados; Histórico com card enxuto e botões nomeados;
  Comparativo por item+marca+tamanho com selo "mais barato" e
  diferença, gôndola e pago separados; botões do topo com nome
  ("⚙ Config.", "⇅ Opções") e navegação inferior em 14.
  Testes: Logica 863, Estado 879, Worker 233, CLI 444, todos
  passando; app inteiro compilou. Veredito final é o teste da
  Su no Moto G52.
- **v2.48 (18/12/2026)**: dois erros abertos da v2.47 corrigidos
  (pedido da Su: "quero corrigir os erros desse app").
  (1) Clicar em Listas nao abria: compra livre gravava
  ultimaLista="livre", que nao e tela de lista — o toque caia numa
  tela sem as pilulas Semanal/Mensal/Receitas e com titulo errado.
  Agora Listas so abre Semanal/Mensal/Receitas (valor invalido
  volta pra Semanal) e contexto livre nao grava mais ultimaLista.
  (2) Mesmo item com valores diferentes: linhas peguei do mesmo
  item com precos de gondola diferentes ficam separadas, cada
  preco com sua quantidade, total soma tudo (3x6,99 + 2x7,99 +
  1x6,99 = 4x6,99 e 2x7,99, total R$ 43,94). Mesmo preco continua
  somando na mesma linha; preco zero nao separa nem inventa;
  excluir uma linha de preco nao apaga a outra. Regra espelhada
  no app, na CLI e no Worker (organizacaoVersao 5).
  Testes: Logica 863, Estado 858, Worker 230, CLI 441, todos
  passando; app inteiro compilou. Publicacao do APK/Worker
  depende de keystore/config/vendor, que nao estao neste
  workspace — veredito final e o teste da Su no Moto G52.
- **v2.47 (18/12/2026)**: botao Atualizar nao funcionava. Causa:
  a v2.45 tentava baixar o APK primeiro pelo direto workers.dev,
  que truncou o arquivo (~4,8 de 10,1 MB no teste da maquina;
  ponte Pages entregou inteiro com SHA igual). Agora Atualizar
  usa a ponte primeiro em /versao e /apk, direto so reserva
  automatica, download cortado tenta o outro caminho sozinho
  (um toque so) e o manifesto /versao traz bytes+sha256 que o
  app confere antes de abrir o instalador. Worker declara
  Content-Length e Cache-Control no-store em /apk, /versao e
  /estado.
- **v2.46 (18/12/2026)**: maionese heineken/raiz = Heinz e compra
  livre nao vaza. Voz reconhecia Heinz como "heineken"/"raiz" no
  contexto maionese e separava 3 linhas (3+2+2): fonetica
  contextual junta numa linha Maionese Heinz 7 (cerveja Heineken e
  raiz fora de maionese nao mudam). Excluir do carrinho so volta
  pra lista item de lista selecionada; compra livre some sem criar
  lista. Sair sem arquivar zera o carrinho sem repor estoque nem
  lista nem historico (estoque tem 7 continua 7). Pendente de
  origem livre vazado some na organizacao (app/CLI/Worker).
  Testes: Logica 851, Estado 848, Worker 219, CLI 436.
- **v2.45 (18/12/2026)**: apaga-e-volta e maionese 7x4 corrigidos.
  Lapide de exclusao manual e de compra arquivada manda na copia ativa
  mesmo com carimbo novo de organizacao/sincronizacao; so readicao ou
  peguei explicito posterior revive. Canonizar nome/sabor/marca nao
  carimba mais a copia antiga. Residuo de voz ("Maionese as/uma/das")
  casa com Maionese e fragrancia espuria ("A r") nao separa copia.
  Voz/CLI peguei repetido soma na mesma linha (3+3+1=7), dedupe de
  peguei soma sem dobrar copia exata. Endpoint direto workers.dev
  entra como reserva automatica da sincronizacao e primeira tentativa
  de versao/APK, com ponte Pages de reserva (direto truncou /estado
  grande no teste da maquina, nao virou primario). Compra da maionese
  corrigida no estado real pra 7x Heinz R$ 6,99 = R$ 48,93 e estoque 7,
  sem apagar a compra. Testes: Logica 840, Estado 833, Worker 213,
  CLI 429.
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

## Estado em 15/12/2026 (histórico)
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


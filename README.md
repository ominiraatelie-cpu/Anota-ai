# Anota Aí

App Android **nativo** (Java, sem Gradle e sem PWA; WebView só na consulta
completa da SEFAZ) de lista de compras e
controle de mercado, feito para uso **pessoal/familiar** de uma pessoa (a Su).
Ela dita ou digita os itens, o app calcula carrinho e limite no mercado e depois
confere o que pagou na nota fiscal (QR da NFC-e). Uma assistente (a Muse) também
opera a lista pela linha de comando. Não é publicado na Play Store e não é
produto à venda.

Versão do código: **v2.42** (versionCode 119). Cor: azul céu.
Histórico completo das versões: [CHANGELOG.md](CHANGELOG.md).

## Princípios

- **Isolamento total.** Backend, banco, token e keystore próprios. Nada
  compartilhado com outros sistemas da Su. Sem tela de login.
- **Funciona offline.** Tudo fica salvo no celular e sincroniza quando há sinal.
- **Gôndola × nota.** O preço da gôndola (ditado ou lido da etiqueta) fica
  separado do preço da nota. Se pagou a mais no caixa, o app avisa item a item.
- **Nunca inventar dado.** Desconto só vai para o item que a nota discrimina
  (nunca é rateado); marca, tamanho e EAN só entram se a fonte disser.
- **O celular é tudo.** Mercado, voz, carrinho, QR e compra acontecem no app.
  O site de PC foi removido em 18/12/2026.

## O que o app faz

- **Listas:** Semanal, Mensal (com limite) e Receitas, com categorias na ordem
  do corredor, quadradinho para escolher o que vai ao carrinho, Comprei/Excluir
  na linha e catálogo com autocomplete.
- **Carrinho / Cheguei no mercado:** compra livre ou ligada às listas, total
  correndo contra o limite, alerta de "levando a mais", previsão da nota ao
  terminar.
- **Voz:** botão de falar item (push-to-talk) e modo mãos livres; entende
  quantidade, marca, sabor, preço e destino ("anotar na lista semanal...").
- **Etiqueta de gôndola por foto:** OCR no aparelho; etiquetas de atacadista com
  3 preços (atacado, clube, varejo) escolhidos por toque.
- **Estoque do armário:** meta, mínimo, marca/sabor/fragrância dentro do tipo,
  baixa por uso e Falta automática no mínimo; conferência com aviso no dia 30.
- **QR da nota (NFC-e SP):** leitura rápida pela câmera, conferência antes de
  arquivar, dedupe por hash, compra confirmada fica travada; descontos por item
  só quando a nota discrimina (ou colocados à mão).
- **Histórico e Comparativo:** por mês, Mensal × Semanal/Extra; comparativo das
  duas últimas compras mensais, mesma marca e mesmo tamanho, sem preço por litro.
- **Código de barras (EAN):** preenche item, marca e tamanho a partir das
  compras dela, de bases abertas e de lojas brasileiras.
- **Receitas:** busca online com a fonte pedida, cruza com o estoque (tem/falta),
  Cozinhar cria uma lista separada; também por foto/print.
- **Atualizar no app:** um toque baixa o APK do Worker e abre a instalação.

## Como é feito

```
Celular (Android, Java)  <—— HTTPS + Bearer token ——>  Worker (Cloudflare)  <—>  KV
        │                                                   │
        └ estado salvo no aparelho                          ├ /estado /versao /apk
                                                            ├ /qr  /produto /receita
CLI da Muse (Python) ——————— mesma API ————————————————————┘
```

| Pasta | Conteúdo |
|---|---|
| `app/src/main/` | App Android: `MainActivity`, `Estado` (modelo e fusão), `Logica` (voz, parsers), `QrActivity`, `ConsultaActivity`, `OcrChave`, receiver do aviso dia 30 |
| `backend/worker.js` | Worker do Cloudflare (API, fusão do estado, parser da NFC-e) |
| `backend/cli.py` | CLI da Muse (opera o mesmo estado) |
| `backend/DecodificarQr.java` | Apoio para decodificar QR |
| `site/index.html` | Página de instalação (ainda não publicada) |
| `testes/` | Suítes de teste (Java, Worker, CLI) e fixture de NFC-e |
| `build.sh` | Gera o APK assinado |

### Sincronização

O estado inteiro (listas, faltas, estoque, histórico, receitas) é um JSON no KV.
O app envia no máximo a cada 2,5 s de quietude. O Worker **funde** o que chega
com o que está guardado (por id, o carimbo `atualizadoEm` mais novo vence;
exclusões viram lápides para não ressuscitar) e devolve o estado fundido. Um PUT
igual ao guardado não gasta escrita no KV (`semAlteracao`; **não remover**).

Limitações conhecidas: o carimbo vem do relógio do aparelho, e a fusão é
leitura-e-escrita sem atomicidade em um KV eventualmente consistente. Veja
"Pendências".

### API do Worker

Todas as rotas exigem `Authorization: Bearer <TOKEN>`.

| Rota | Função |
|---|---|
| `GET/PUT /estado` | Estado (PUT valida JSON objeto, máx. 3 MB, recusa `resetEm` no futuro) |
| `GET/PUT /versao` | Manifesto `{versionCode, versionName}` |
| `GET/PUT /apk` | APK da versão atual |
| `POST /qr` | Consulta a NFC-e na SEFAZ-SP; devolve só o hash da chave, nunca a chave nem o CPF |
| `GET /produto?ean=` | Produto por código de barras |
| `GET /receita?q=` | Receita online |

## Requisitos e build

Para gerar o APK (feito na máquina da Muse):

- JDK 17 em `~/jdk17` e Android SDK em `~/android-sdk` (build-tools 34.0.0,
  plataforma `android-34`).
- Pasta `vendor/` com `zxing-core-3.5.3.jar` e o Tesseract (`classes.jar`,
  `assets/`, `lib/arm64-v8a/*.so`). **Não vai para o Git.**
- `backend/.config.json` com `{"endpoint": "...", "token": "..."}` (fora do Git).
  Sem ele o app é gerado em modo local/offline.
- A keystore `anota-ai-claude.keystore` (fora do Git) e a senha na variável de
  ambiente `KS_PASS`.

```bash
export KS_PASS='...'      # senha da keystore (nunca no repositório)
./build.sh                # gera anota-ai-claude.apk assinado
python3 backend/cli.py publicar anota-ai-claude.apk <versionCode> <versionName>
```

Para o botão **Atualizar** enxergar uma versão nova, o `versionCode` do
`build.sh` precisa ser maior que o instalado. **Guarde cópia da keystore fora da
máquina**: sem ela, uma atualização não instala por cima.

O Worker é implantado no Cloudflare com o KV `MERCADO_KV` e o segredo `TOKEN`
(`wrangler.toml` local, fora do Git).

## CLI

`backend/cli.py` lista, adiciona e remove itens, controla faltas, limite e
local, consulta histórico, preços, comparativo e estoque, confere e arquiva
cupons por QR, gerencia receitas e publica o APK. Veja o cabeçalho do arquivo
para a lista completa. Sem `.config.json`, opera em `backend/estado-local.json`.

## Testes

```bash
node testes/teste_worker.mjs                 # Worker (parser NFC-e, fusão, rotas)
cd testes && python3 teste_cli.py            # CLI
# Java (Logica e Estado não dependem de Android; org.json é um stub em testes/):
javac -encoding UTF-8 -d /tmp/t \
  app/src/main/java/com/mercadodasu/app/Logica.java \
  app/src/main/java/com/mercadodasu/app/Estado.java \
  testes/org/json/*.java testes/TesteLogica.java testes/TesteEstado.java
java -cp /tmp/t TesteLogica && java -cp /tmp/t TesteEstado
```

Rolagem, fonte, emoji, câmera, microfone e toque só se provam no celular
(Moto G52). Nenhuma versão é considerada pronta antes de a Su testar.

## Segurança

Nunca vão para o Git, para o chat ou para arquivos compartilhados: a keystore e
sua senha, `backend/.config.json`, o token do Worker, `wrangler.toml`, APKs,
`vendor/`, backups de estado, e chave de nota fiscal ou CPF. O `.gitignore`
cobre os principais; confira antes de cada commit. O token está embutido no APK,
então trocá-lo exige um APK novo (faça a transição com o Worker aceitando o token
antigo e o novo por um tempo).

## Pendências conhecidas

1. Fusão por relógio do aparelho e gravação não atômica no KV (provável causa do
   "apaga e volta"): planejar Durable Object, ou versão com resposta 409.
2. Token único com poder total: separar leitura/escrita de publicação.
3. Hash SHA-256 do APK no manifesto `/versao`.
4. Limpar `ConsultaActivity.resultadoHtml` (DANFE/CPF) depois do uso.
5. `MainActivity.java` e `Estado.java` são arquivos muito grandes; a regra de
   produto é espelhada em Java, Python e JS (compartilhar casos de teste).
6. Revisão de 18/12/2026: ver [REVISAO-2026-12-18.md](REVISAO-2026-12-18.md).

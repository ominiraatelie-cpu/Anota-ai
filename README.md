# Anota Aí

App Android nativo de lista de compras e controle de mercado, de uso
pessoal/familiar. Não é publicado na Play Store e não é produto à venda.

A ideia central: o preço da **gôndola** (ditado no mercado ou lido da
etiqueta) fica separado do preço da **nota**. Se no caixa pagou a mais, o app
avisa item a item, pra voltar e reclamar.

Versão do código: **v2.54** (versionCode 131). Cor: azul céu.
Histórico completo das versões: [CHANGELOG.md](CHANGELOG.md).

## Princípios

- **Isolamento total.** Backend, banco, token e keystore próprios, sem nada
  compartilhado com outros sistemas. Sem tela de login.
- **Funciona offline.** Tudo fica salvo no celular e sincroniza quando há sinal.
- **Nunca inventar dado.** Desconto só vai para o item que a nota discrimina
  (nunca é rateado); marca, tamanho e EAN só entram se a fonte disser.
- **O celular é tudo.** Mercado, voz, carrinho, QR e compra acontecem no app.

## O que o app faz

- **Listas:** Semanal, Mensal e Receitas. Na lista vai só o item e o selo
  “comprar X” (meta do estoque menos o que já tem) — sem marca e sem valor,
  porque no mercado o preço e a marca podem ser outros. Quadradinho escolhe o
  que sobe pro carrinho; Comprei/Excluir na linha.
- **Carrinho / Cheguei no mercado:** compra livre ou ligada às listas, total
  correndo, e o **limite de gasto mora aqui** — separado pra compra mensal,
  semanal e livre, cada um com seu valor editável. Alerta de “levando a mais”
  e previsão da nota ao terminar. Mesmo item com preços diferentes fica em
  linhas separadas, cada preço com sua quantidade.
- **Voz:** falar item e modo mãos livres; entende quantidade, marca, sabor,
  preço e destino, em ordem livre. A lista aberta manda o destino do item
  falado (Mensal aberta entra na Mensal, Semanal na Semanal; destino falado
  vence a tela). Resposta falada curta: “Anotado.”
- **Menus enxutos:** o menu Opções da lista abre de baixo com quatro ações —
  Compartilhar lista, Copiar lista em texto, Catálogo de itens e Local do
  mercado. Cada ação mora num lugar só: QR no Histórico, Etiqueta e Mãos
  livres no Carrinho, Limite no painel do Carrinho.
- **Etiqueta de gôndola por foto:** leitura no aparelho; etiqueta de
  atacadista com 3 preços (atacado, clube, varejo) escolhidos por toque.
- **Estoque do armário:** meta, mínimo, marca/sabor/fragrância dentro do tipo,
  baixa por uso e falta automática no mínimo; conferência com aviso no dia 30.
- **QR da nota (NFC-e SP):** leitura rápida pela câmera, mesmo com a mão
  balançando; conferência antes de arquivar; compra confirmada fica travada;
  desconto por item só quando a nota discrimina.
- **Histórico e Comparativo:** compras por mês; comparativo por item + marca +
  tamanho (e fragrância, quando houver), com selo “mais barato” — nunca preço
  por litro/kg de embalagem diferente.
- **Código de barras (EAN):** preenche item, marca e tamanho a partir das
  compras anteriores e de bases abertas.
- **Receitas:** busca com a fonte pedida, cruza com o estoque (tem/falta) e o
  Cozinhar cria uma lista separada só com os faltantes.
- **Atualizar no app:** um toque baixa e instala a versão nova.

---

Detalhes técnicos, regras completas e pendências vivem no
`CONTEXTO-NOVA-CONVERSA.md`, atualizado a cada versão.

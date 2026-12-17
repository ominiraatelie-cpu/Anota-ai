# Anota Aí, Muse — versão de PC

`pc.html` é o modelo (sem acesso embutido). O arquivo final da Su é gerado
substituindo `__ENDPOINT__` e `__TOKEN__` pelos valores de
`backend/.config.json` e entregue fora do Git — ele é a chave de acesso dela,
não compartilhar. A página sincroniza com o mesmo Worker isolado do app
(rota `/estado`, token do app, CORS liberado no Worker).

# App Android do painel do muve

É o mesmo painel do site, dentro de um app que fala direto com o Bluetooth do tablet, sem depender da lista do Chrome.

- `java/`: o app. `assets/site/`: a cópia do painel que abre sem internet. Com internet, ele usa a versão mais nova do site.
- `normal/` e `teste/`: de onde vem a conexão. A de teste usa um adaptador de mentira, pela rede.
- `construir.sh`: monta o APK. Ele sai sem assinatura; a chave não fica neste repositório.

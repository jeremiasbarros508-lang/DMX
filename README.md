# Painel do muve

Painel pra controlar moving head beam de 12 canais por Bluetooth: cenas, estrobo por cor, laser, spider, luz, movimento, sequências e batida da música.

**Abrir o painel:** https://jeremiasbarros508-lang.github.io/DMX/

## O que precisa

- Adaptador Bluetooth **USB-RDMX Mini** (o do app RY-AI), na tomada USB e ligado no DMX IN do muve.
- **Windows** com Chrome ou Edge, ou **tablet/celular Android** com Chrome 138 ou mais novo.
- No iPhone e no iPad o painel abre só como simulação, porque o navegador da Apple não acessa esse Bluetooth.

## Primeira vez

1. No menu do muve: `Addr` em **A001**, `CHnd` em **12CH**, `SLnd` em **DMX**.
2. Feche o app RY-AI no celular. O adaptador aceita um aparelho por vez.
3. Nas configurações de Bluetooth do Windows ou do tablet, pareie o aparelho com nome começando em **RY-**.
4. Abra o painel, toque em **Sem adaptador** e depois em **Escolher adaptador**.
5. Toque em **Fazer o teste**. Ele mexe em um canal por vez e aprende as cores e os gobos do seu muve. Leva uns 3 minutos.

## Usar sem internet

- **Tablet Android:** abra o link uma vez com internet, vá no menu do Chrome e escolha **Instalar app**. Depois ele abre sozinho, sem internet.
- **Windows:** abra o link no Chrome ou no Edge e instale pelo ícone na barra de endereço. Evite abrir o `index.html` baixado: aberto do disco, o navegador pode perder as cenas que você gravou.

## Se não conectar

- **Lista vazia no tablet:** em Config. > Aplicativos > Chrome > Permissões > Dispositivos próximos, marque Permitir. Depois toque em Forçar parada e abra o painel de novo.
- **Lista vazia no Windows:** confira se o computador tem Bluetooth e se o RY- está pareado (passo 3).
- **Nas configurações de Bluetooth ele não conecta:** é normal, lá ele fica só pareado. Quem conecta é o painel.
- **Conectou, mas nada mexe:** confira o cabo no DMX IN, o endereço A001 e o modo DMX do muve.
- **Cai muito no notebook:** desligue o Wi-Fi ou use a rede de 5 GHz.

## Bom saber

- Cenas e ajustes ficam salvos no aparelho em que você criou. Pra levar pra outro, use Ajustes > Cópia de segurança.
- Na aba **Estrobo**, cada cor tem o seu: toque liga, toque de novo desliga. O movimento continua por baixo.
- Em **Mais cores** ficam as de duas cores, que trocam na batida. **Nova cor** cria outras.
- **Equipamentos:** a faixa de cima tem um botão pra cada um. Toque no nome pra controlar só ele, ou em **Todos**. O botão de ligar acende e apaga só aquele. O **+** adiciona mais. **Desligar tudo**, do lado do Blackout, apaga todos e para sequências e movimento.
- **Laser:** já vem no painel, no endereço 13. Pra colocar outro, use o **+**. Já vem com a tabela dos lasers RGB de animação (SOG-1100RGB, modo simples de 6 canais); pra outro modelo, escolha **Outro laser** e copie a tabela do manual. Ligue o DMX OUT do muve no DMX IN do laser. Ele fica apagado ao abrir o painel e no blackout.
- **Spider ST-803:** já vem no painel, no endereço 19. No menu dele, `CHND` em **15CH** e `ADDR` em **A019**. Ele acompanha a cor e o brilho das cenas; na aba **Spider** você acende cada LED das duas barras e escolhe os programas internos. A tabela é a de spiders iguais no papel (8 LEDs de 5 W, 15 canais), porque o fabricante não publica a dele.
- **PAR LED CS-18641:** já vem no painel, no endereço 34. No visor dele, **A034** (modo de 8 canais). Ele segue a cor, o brilho e o estrobo das cenas. A tabela é a dos PAR LED 18x12W RGBW: dimmer, vermelho, verde, azul, branco, estrobo, programa e velocidade.
- **Laser SOG-1600RGB:** já vem no painel, no endereço 42, com 10 canais. O fabricante não publica a tabela; esta é a de um laser RGB parecido. Se Automático, Som e Um desenho saírem trocados, mude a ordem em **Endereço e canais**.
- Nunca aponte o laser pra altura dos olhos.
- No teclado do notebook: espaço é o blackout, 1 a 9 entram nas cenas, as setas apontam o feixe.
- Dá pra adicionar outros muves, spiders, lasers e PAR LED em Ajustes > Aparelhos, cada um com seu endereço.
- Estrobo pode causar crise em quem tem epilepsia fotossensível. Avise o público.

## Arquivos

| Arquivo | O que é |
|---|---|
| `index.html` | O painel inteiro: tela, motor e conexão |
| `sw.js`, `manifest.webmanifest`, `icone-*.png` | Instalação no tablet e uso sem internet |
| `LICENCAS.md` | Licenças do protocolo e das fontes |

A tabela de canais é a do manual do LL-100MMB. O protocolo do adaptador vem do projeto [JL_SPP-ProtocolLib-DMX](https://github.com/Tom-Rfid/JL_SPP-ProtocolLib-DMX) (Techmelec, licença MIT).

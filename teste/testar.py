"""Instala o app num tablet Android virtual e confere tudo contra um adaptador de mentira."""
import json, os, re, socket, subprocess, sys, threading, time, urllib.request
import websocket

PKG = 'io.github.jeremiasbarros508.muve'
T = json.load(open('teste/tabelas.json'))
OLA, TCHAU = bytes.fromhex('BB9977017799'), bytes.fromhex('BB77991099770055')
os.makedirs('saida/provas', exist_ok=True)
certos = falhas = 0

def confere(nome, cond, extra=''):
    global certos, falhas
    if cond: certos += 1
    else: falhas += 1
    print('  ok    ' if cond else '  FALHOU', nome, extra, flush=True)

def adb(*a, prazo=60):
    for vez in range(2):
        try: r = subprocess.run(['adb', *a], capture_output=True, timeout=prazo); break
        except subprocess.TimeoutExpired: print('    demorou:', ' '.join(a)[:80], flush=True)
    else: return ''
    return r.stdout.decode(errors='replace') + r.stderr.decode(errors='replace')
def foto(nome):
    try: open(f'saida/provas/{nome}.png', 'wb').write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'], capture_output=True, timeout=60).stdout)
    except subprocess.TimeoutExpired: print('    sem foto', nome, flush=True)
def tela_android():
    adb('shell', 'uiautomator', 'dump', '/sdcard/t.xml', prazo=40)
    return adb('exec-out', 'cat', '/sdcard/t.xml')
def textos(x): return [t for t in re.findall(r' text="([^"]+)"', x)]
def toca_android(padrao, prazo=20):
    fim = time.time() + prazo
    while time.time() < fim:
        for no in re.findall(r'<node[^>]*>', tela_android()):
            t = re.search(r' text="([^"]*)"', no); b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', no)
            if t and b and re.fullmatch(padrao, t[1].replace('&#8217;', "'"), re.I):
                x1, y1, x2, y2 = map(int, b.groups()); adb('shell', 'input', 'tap', str((x1 + x2) // 2), str((y1 + y2) // 2)); return t[1]
        time.sleep(1)
    return None

class Adaptador(threading.Thread):
    """Faz o papel do RY-: recebe a conexão e guarda tudo o que chega."""
    def __init__(s):
        super().__init__(daemon=True); s.conexoes = []; s.aceita = True
        s.porta = socket.create_server(('0.0.0.0', 9999)); s.start()
    def run(s):
        while True:
            c, _ = s.porta.accept()
            if not s.aceita: c.close(); continue
            con = {'tomada': c, 'dados': bytearray(), 'chegadas': [], 'viva': True}; s.conexoes.append(con)
            threading.Thread(target=s.recebe, args=(con,), daemon=True).start()
    def recebe(s, con):
        while True:
            try: b = con['tomada'].recv(65536)
            except OSError: break
            if not b: break
            con['dados'] += b; con['chegadas'].append((time.time(), len(con['dados'])))
        con['viva'] = False
    def derruba(s): s.conexoes[-1]['tomada'].shutdown(socket.SHUT_RDWR); s.conexoes[-1]['tomada'].close()

def abre(q):
    assert len(q) == 521 and q[:5] == bytes([0, 0x4B, 0x54, 0, 0]) and q[519:] == b'\x54\x4B' and q[517] == T['sin'][q[518]], 'quadro torto'
    d = T['decode'][q[517] % 5]; return [(d[b] - q[518]) & 255 for b in q[5:517]]
def le(con):
    """Separa o que chegou em: olá, quadros e tchau."""
    b = bytes(con['dados']); assert b[:6] == OLA, 'não começou com o olá: ' + b[:12].hex(); i, quadros, tchau = 6, [], 0
    while i < len(b):
        if b[i:i + 8] == TCHAU: tchau += 1; i += 8; continue
        if len(b) - i < 521: break
        quadros.append((i + 521, abre(b[i:i + 521]))); i += 521
    return quadros, tchau

class Pagina:
    def __init__(s):
        for _ in range(30):
            pid = adb('shell', 'pidof', PKG).strip()
            if pid:
                adb('forward', 'tcp:9222', f'localabstract:webview_devtools_remote_{pid}')
                try:
                    p = [x for x in json.load(urllib.request.urlopen('http://127.0.0.1:9222/json', timeout=5)) if x['type'] == 'page'][0]
                    s.ws = websocket.create_connection(p['webSocketDebuggerUrl'], suppress_origin=True, timeout=30); s.n = 0; return
                except Exception as e: erro = e
            time.sleep(1)
        raise SystemExit(f'não achei a página do app: {erro}')
    def __call__(s, js):
        s.n += 1; s.ws.send(json.dumps({'id': s.n, 'method': 'Runtime.evaluate', 'params': {'expression': js, 'awaitPromise': True, 'returnByValue': True, 'userGesture': True}}))
        while True:
            r = json.loads(s.ws.recv())
            if r.get('id') == s.n:
                if 'exceptionDetails' in r.get('result', {}): raise RuntimeError(str(r['result']['exceptionDetails'])[:400])
                return r['result']['result'].get('value')
    def espera(s, js, prazo=15):
        fim = time.time() + prazo
        while time.time() < fim:
            if s(js): return True
            time.sleep(.25)
        return False

ESTADO = "document.querySelector('.conexao').dataset.estado"
DIZ = "[...document.querySelectorAll('dialog[open]')].map(d=>d.innerText).join('|')"
clica = lambda t: f"(()=>{{const b=[...document.querySelectorAll('button,summary,a.tecla')].filter(b=>b.offsetParent&&b.innerText.trim().startsWith({json.dumps(t)})).at(-1);b?.click();return !!b}})()"
liga = lambda: adb('shell', 'am', 'start', '-W', '-n', PKG + '/.Painel')

def teste_completo():
    print('== app de teste, com adaptador de mentira'); a = Adaptador()
    print(adb('install', '-r', 'saida/teste/painel-do-muve.apk', prazo=180).strip()); adb('logcat', '-c'); liga(); time.sleep(6)
    foto('1-pede-permissao'); t = textos(tela_android()); print('   ', t[:8])
    confere('na primeira vez o app já pede a permissão', any('nearby' in x.lower() or 'próximos' in x.lower() for x in t))
    confere('dá pra permitir', toca_android('Allow|Permitir'))
    p = Pagina()
    confere('conecta sozinho no RY- pareado', p.espera(ESTADO + "==='conectado'", 20), p(ESTADO)); time.sleep(1.5); foto('2-conectado')
    confere('a página é segura e tem microfone e memória', p("isSecureContext&&!!navigator.mediaDevices&&!!localStorage.getItem('painel-do-muve')"))
    confere('as fontes do painel carregaram', p("document.fonts.ready.then(()=>[...document.fonts].filter(f=>f.status==='loaded').length>=2)"))
    print('    tela:', p("innerWidth+'x'+innerHeight+' '+devicePixelRatio+' '+navigator.userAgent"))
    con = a.conexoes[-1]; q, _ = le(con); confere('o adaptador recebeu o olá e quadros certos', len(q) >= 3, f'{len(q)} quadros')

    confere('toca na cena Festa', p(clica('Festa')))
    p("window.fps_=0;(function f(){fps_++;requestAnimationFrame(f)})();1")
    for _ in range(6):
        n0, f0, t0 = len(le(con)[0]), p('fps_'), time.time(); time.sleep(3); n1, f1, dt = len(le(con)[0]), p('fps_'), time.time() - t0
        print(f'    chegando {(n1 - n0) / dt:.1f} quadros/s, tela a {(f1 - f0) / dt:.0f} fps, taxa', p('saida.taxa'), p(ESTADO), flush=True)
    q, _ = le(con); no_ar = [v for pos, v in q][n0:]
    # O tablet virtual desenha sem placa de vídeo, bem mais devagar que um de verdade: aqui basta não travar.
    confere('com movimento os quadros não param', (n1 - n0) / dt > 3, f'{(n1 - n0) / dt:.1f}')
    confere('a cabeça anda e a luz está acesa', len({(v[0], v[2]) for v in no_ar}) > 5 and max(v[5] for v in no_ar) > 200, str(no_ar[-1][:12]))
    foto('3-festa')
    p(clica('Blackout')); time.sleep(.8); q, _ = le(con); confere('blackout apaga', q[-1][1][5] == 0, str(q[-1][1][:12])); p(clica('Blackout')); time.sleep(.5)

    p("document.querySelector('#aba-spider').click()"); p("document.querySelectorAll('.leds .gelatina')[6].click()"); time.sleep(.8); q, _ = le(con); s = q[-1][1][18:33]
    confere('spider acende LED por LED', s[2] == 255 and s[10] == 255, str(s)); foto('3b-spider')
    p("document.querySelector('#aba-laser').click()"); time.sleep(.6); foto('3c-laser'); p("document.querySelector('#aba-cenas').click()")
    print('-- queda'); n = len(a.conexoes); a.aceita = False; a.derruba()
    confere('percebe a queda', p.espera(ESTADO + "==='reconectando'", 6)); time.sleep(2); foto('4-reconectando'); a.aceita = True
    confere('volta sozinho', p.espera(ESTADO + "==='conectado'", 12)); time.sleep(1); con = a.conexoes[-1]; q, _ = le(con)
    confere('e continua o show de onde estava', len(a.conexoes) == n + 1 and len(q) >= 3 and q[-1][1][5] > 0, str(q[-1][1][:12]))

    print('-- sair e voltar'); adb('shell', 'input', 'keyevent', 'KEYCODE_HOME'); time.sleep(4); m = len(le(con)[0]); time.sleep(3); k = len(le(con)[0])
    print(f'    com o app escondido: {(k - m) / 3:.1f} quadros por segundo'); liga(); time.sleep(2)
    confere('volta ainda conectado', p(ESTADO) == 'conectado' and con['viva'])
    p(clica('Conectado')); time.sleep(.6); confere('mostra a janela do adaptador', 'Quadros enviados' in p(DIZ), p(DIZ).replace('\n', ' ')[:160]); foto('5-janela-conectado')
    adb('shell', 'input', 'keyevent', 'KEYCODE_BACK'); time.sleep(.8); confere('Voltar fecha a janela, não o app', p(DIZ) == '' and p(ESTADO) == 'conectado')
    p("[...document.querySelectorAll('[role=tab]')].find(b=>b.innerText.trim()==='Ajustes').click()"); time.sleep(.4); adb('shell', 'input', 'keyevent', 'KEYCODE_BACK'); time.sleep(.8)
    confere('Voltar sai de Ajustes pras cenas', p("document.querySelector('[role=tab][aria-selected=true]').innerText.trim()") == 'Cenas')

    print('-- cópia de segurança'); p("[...document.querySelectorAll('[role=tab]')].find(b=>b.innerText.trim()==='Ajustes').click()"); p("document.querySelectorAll('details').forEach(d=>d.open=true)"); p(clica('Exportar'))
    confere('exporta pra Downloads', p.espera("document.querySelector('.avisos').innerText.includes('Downloads')", 8), p("document.querySelector('.avisos').innerText").strip()[:90])
    lista = adb('shell', 'ls', '/sdcard/Download/'); confere('o arquivo está lá', 'painel-do-muve-' in lista, lista.strip()[:80])
    confere('mostra a versão do app', 'App Android, versão 1.' in p("document.querySelector('.tela').innerText")); p("[...document.querySelectorAll('[role=tab]')].find(b=>b.innerText.trim()==='Cenas').click()")

    print('-- desligar e escolher de novo'); p(clica('Conectado')); time.sleep(.4); p(clica('Desconectar')); p.espera(ESTADO + "==='simulacao'", 6); time.sleep(1.2); q, tchau = le(con)
    confere('desligar apaga a luz, dá tchau e solta o adaptador', tchau == 1 and q[-1][1][5] == 0 and not con['viva'], f'tchau {tchau}')
    p(clica('Sem adaptador')); time.sleep(.5); foto('6-escolher'); confere('a lista mostra o RY-', 'RY-A1096A-49E0' in p(DIZ), p(DIZ).replace('\n', ' ')[:200])
    p(clica('RY-A1096A')); confere('um toque conecta', p.espera(ESTADO + "==='conectado'", 10)); time.sleep(1)

    print('-- fechar o app'); p(clica('Branco fixo')); time.sleep(3); con = a.conexoes[-1]
    adb('shell', 'input', 'keyevent', 'KEYCODE_BACK'); time.sleep(.7); confere('um Voltar só não fecha', con['viva'] and p(ESTADO) == 'conectado')
    adb('shell', 'input', 'keyevent', 'KEYCODE_BACK'); time.sleep(.3); adb('shell', 'input', 'keyevent', 'KEYCODE_BACK'); time.sleep(2.5); q, tchau = le(con)
    confere('ao fechar, apaga a luz e dá tchau', not con['viva'] and tchau == 1 and q[-1][1][5] == 0, f"viva={con['viva']} tchau={tchau} dimmer={q[-1][1][5]}")
    liga(); p = Pagina(); confere('na próxima vez abre já conectado, sem perguntar nada', p.espera(ESTADO + "==='conectado'", 15)); time.sleep(1)
    confere('lembrou o adaptador', p("JSON.parse(localStorage.getItem('painel-do-muve')).ajustes.adaptador") == 'tcp:10.0.2.2:9999'); con = a.conexoes[-1]
    adb('shell', 'am', 'kill-all'); a.aceita = False; adb('shell', 'am', 'force-stop', PKG); time.sleep(1); liga(); p = Pagina(); time.sleep(4)
    confere('com o adaptador fora do ar, avisa e segue em simulação', p.espera(ESTADO + "==='simulacao'", 30) and p.espera("/Não achei o adaptador/.test(document.querySelector('.avisos').innerText)", 5)); foto('7-sem-adaptador')
    print('-- microfone'); p("document.querySelector('[aria-label^=\"Achar a batida\"]').click()"); confere('pede o microfone', toca_android('While using the app|Durante o uso do app', 12)); time.sleep(1.5)
    confere('e liga a escuta', p("document.querySelector('[aria-label^=\"Achar a batida\"]').getAttribute('aria-pressed')") == 'true', p("document.querySelector('.avisos').innerText")[:80])
    print('-- sem internet'); adb('shell', 'cmd', 'connectivity', 'airplane-mode', 'enable'); time.sleep(3); adb('shell', 'am', 'force-stop', PKG); liga(); p = Pagina(); confere('abre sem internet', p.espera("document.querySelectorAll('.cenas button, .tela button').length>10", 15)); foto('8-sem-internet')
    adb('shell', 'cmd', 'connectivity', 'airplane-mode', 'disable'); time.sleep(2)
    adb('shell', 'settings', 'put', 'system', 'accelerometer_rotation', '0'); adb('shell', 'settings', 'put', 'system', 'user_rotation', '1'); time.sleep(3); foto('9-virado'); adb('shell', 'settings', 'put', 'system', 'user_rotation', '0')
    print(adb('uninstall', PKG).strip())

def teste_normal():
    print('== app de verdade, sem nada pareado'); print(adb('install', '-r', 'saida/normal/assinado-teste.apk', prazo=180).strip()); liga(); time.sleep(6)
    confere('pede a permissão e aceita', toca_android('Allow|Permitir')); time.sleep(3); foto('10-normal'); t = ' | '.join(textos(tela_android())); print('   ', t[:400])
    confere('sem adaptador pareado, explica o que fazer', 'RY-' in t or 'Bluetooth do tablet' in t)
    print(adb('uninstall', PKG).strip())

try:
    teste_completo(); teste_normal()
finally:
    log = adb('logcat', '-d', '-v', 'time', 'Muve:V', 'AndroidRuntime:E', 'chromium:E', '*:S', prazo=60); open('saida/provas/registro.txt', 'w').write(log)
    print('---- registro do app'); print(log[-6000:]); confere('o app não quebrou', 'FATAL EXCEPTION' not in log)
    print(f'{certos} certos, {falhas} falhas')
sys.exit(1 if falhas else 0)

package io.github.jeremiasbarros508.muve;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.ConsoleMessage;
import android.webkit.PermissionRequest;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** A tela do app: mostra o painel (a mesma página do site) e liga ele ao Bluetooth do Android. */
public class Painel extends Activity {
    static final String VERSAO = "1.0";
    static final String REGISTRO = "Muve";

    private static final String CASA = "jeremiasbarros508-lang.github.io";
    private static final String PASTA = "/DMX/";
    private static final String ENDERECO = "https://" + CASA + PASTA;
    private static final int PEDE_BLUETOOTH = 1, PEDE_MICROFONE = 2, LIGA_BLUETOOTH = 3, ESCOLHE_ARQUIVO = 4;

    volatile boolean permissaoNegada;
    private final ExecutorService fundo = Executors.newCachedThreadPool();
    private WebView tela;
    private Ponte ponte;
    private PermissionRequest pedidoMicrofone;
    private ValueCallback<Uri[]> pedidoArquivo;
    private long ultimoVoltar;

    @Override
    protected void onCreate(Bundle guardado) {
        super.onCreate(guardado);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        ponte = new Ponte(this);
        tela = new WebView(this);
        tela.setBackgroundColor(getColor(R.color.fundo));
        tela.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings s = tela.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setSupportZoom(false);
        s.setTextZoom(100);
        tela.addJavascriptInterface(ponte, "MuveBT");
        tela.setWebViewClient(new Paginas());
        tela.setWebChromeClient(new Pedidos());
        Canais.preparar();
        setContentView(tela);
        tela.loadUrl(ENDERECO);
    }

    @Override
    protected void onResume() {
        super.onResume();
        ponte.avisar("voltou", 0, "");
    }

    @Override
    public void onWindowFocusChanged(boolean temFoco) {
        super.onWindowFocusChanged(temFoco);
        if (temFoco) telaCheia();
    }

    @SuppressWarnings("deprecation")
    private void telaCheia() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController barras = getWindow().getInsetsController();
            if (barras == null) return;
            barras.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            barras.hide(WindowInsets.Type.systemBars());
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
        }
    }

    // Voltar fecha a janela aberta no painel. Pra sair do app no meio do show, só com dois toques.
    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        tela.evaluateJavascript("!!(window.muveVoltar&&muveVoltar())", voltou -> {
            if ("true".equals(voltou)) return;
            long t = SystemClock.elapsedRealtime();
            if (t - ultimoVoltar < 2500) {
                finish();
                return;
            }
            ultimoVoltar = t;
            Toast.makeText(this, "Toque em Voltar de novo pra sair", Toast.LENGTH_SHORT).show();
        });
    }

    @Override
    protected void onDestroy() {
        ponte.despedir();
        fundo.shutdownNow();
        WebView t = tela;
        tela = null;
        if (t != null) t.destroy();
        super.onDestroy();
    }

    void js(String codigo) {
        runOnUiThread(() -> {
            if (tela != null) tela.evaluateJavascript(codigo, null);
        });
    }

    void noFundo(Runnable tarefa) {
        fundo.execute(tarefa);
    }

    /* ---- Bluetooth ---- */

    BluetoothAdapter radio() {
        BluetoothManager m = getSystemService(BluetoothManager.class);
        return m == null ? null : m.getAdapter();
    }

    boolean podeBluetooth() {
        return Build.VERSION.SDK_INT < 31 || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    void pedirPermissao() {
        if (podeBluetooth()) ponte.avisar("resposta", 0, "");
        else requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, PEDE_BLUETOOTH);
    }

    @SuppressWarnings("deprecation")
    void ligarBluetooth() {
        try {
            startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), LIGA_BLUETOOTH);
        } catch (ActivityNotFoundException | SecurityException e) {
            Log.w(REGISTRO, "ao ligar o Bluetooth: " + e);
            abrirBluetooth();
        }
    }

    void abrirBluetooth() {
        abrirFora(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
    }

    void abrirAjustes() {
        abrirFora(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)));
    }

    private void abrirFora(Intent destino) {
        try {
            startActivity(destino);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Este tablet não abriu a tela. Vá pelas Configurações.", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int codigo, String[] permissoes, int[] respostas) {
        boolean sim = respostas.length > 0 && respostas[0] == PackageManager.PERMISSION_GRANTED;
        if (codigo == PEDE_BLUETOOTH) {
            permissaoNegada = !sim && Build.VERSION.SDK_INT >= 31 && !shouldShowRequestPermissionRationale(Manifest.permission.BLUETOOTH_CONNECT);
            ponte.avisar("resposta", 0, "");
        } else if (codigo == PEDE_MICROFONE && pedidoMicrofone != null) {
            if (sim) pedidoMicrofone.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
            else pedidoMicrofone.deny();
            pedidoMicrofone = null;
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int codigo, int resultado, Intent dados) {
        super.onActivityResult(codigo, resultado, dados);
        if (codigo == LIGA_BLUETOOTH) ponte.avisar("resposta", 0, "");
        if (codigo == ESCOLHE_ARQUIVO && pedidoArquivo != null) {
            pedidoArquivo.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultado, dados));
            pedidoArquivo = null;
        }
    }

    /* ---- O que o painel pede ao navegador ---- */

    private final class Pedidos extends WebChromeClient {
        @Override
        public void onPermissionRequest(PermissionRequest pedido) {
            boolean som = Arrays.asList(pedido.getResources()).contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE);
            if (!som || !CASA.equals(pedido.getOrigin().getHost())) {
                pedido.deny();
            } else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                pedido.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
            } else {
                pedidoMicrofone = pedido;
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, PEDE_MICROFONE);
            }
        }

        @Override
        public void onPermissionRequestCanceled(PermissionRequest pedido) {
            if (pedidoMicrofone == pedido) pedidoMicrofone = null;
        }

        @Override
        @SuppressWarnings("deprecation")
        public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> resposta, FileChooserParams opcoes) {
            if (pedidoArquivo != null) pedidoArquivo.onReceiveValue(null);
            pedidoArquivo = resposta;
            try {
                // Qualquer tipo: vários gerenciadores escondem arquivos .json quando se pede só esse.
                startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), ESCOLHE_ARQUIVO);
                return true;
            } catch (ActivityNotFoundException e) {
                pedidoArquivo = null;
                return false;
            }
        }

        @Override
        public boolean onConsoleMessage(ConsoleMessage m) {
            Log.println(m.messageLevel() == ConsoleMessage.MessageLevel.ERROR ? Log.ERROR : Log.INFO, REGISTRO, "página: " + m.message() + " (linha " + m.lineNumber() + ")");
            return true;
        }
    }

    /* ---- Páginas ---- */

    private final class Paginas extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest pedido) {
            Uri u = pedido.getUrl();
            if (!"https".equals(u.getScheme()) && !"http".equals(u.getScheme())) return null;   // data: das fontes embutidas
            String caminho = u.getPath() == null ? "" : u.getPath();
            if (!CASA.equals(u.getHost()) || !caminho.startsWith(PASTA)) return resposta(null, "text/plain");
            String nome = caminho.substring(PASTA.length());
            if (nome.isEmpty() || nome.equals("index.html")) return resposta(pagina(), "text/html");
            return resposta(doApp(nome), nome.endsWith(".png") ? "image/png" : nome.endsWith(".webmanifest") ? "application/manifest+json" : "text/plain");
        }

        private WebResourceResponse resposta(byte[] corpo, String tipo) {
            boolean tem = corpo != null;
            return new WebResourceResponse(tipo, tipo.startsWith("image/") ? null : "utf-8", tem ? 200 : 404, tem ? "OK" : "Not Found",
                    Collections.singletonMap("Cache-Control", "no-store"), new ByteArrayInputStream(tem ? corpo : new byte[0]));
        }

        // O painel fica dentro do app. Link pra fora abre no navegador.
        @Override
        public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest pedido) {
            Uri u = pedido.getUrl();
            if (CASA.equals(u.getHost()) && u.getPath() != null && u.getPath().equals(PASTA)) return false;
            abrirFora(new Intent(Intent.ACTION_VIEW, u));
            return true;
        }

        @Override
        public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail detalhe) {
            Log.e(REGISTRO, "a página parou, abrindo de novo");
            recreate();
            return true;
        }
    }

    // Com internet, usa a versão mais nova do site. Sem internet ou demorando mais de 2,5 s, usa a guardada.
    private byte[] pagina() {
        Future<byte[]> nova = fundo.submit(this::baixar);
        try {
            byte[] p = nova.get(2500, TimeUnit.MILLISECONDS);
            if (p != null) return p;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            Log.i(REGISTRO, "sem a página do site, usando a guardada: " + e);
        }
        return guardada();
    }

    private File arquivoGuardado() {
        return new File(getFilesDir(), "painel.html");
    }

    private byte[] baixar() throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(ENDERECO + "index.html").openConnection();
        try {
            c.setConnectTimeout(5000);
            c.setReadTimeout(10000);
            c.setUseCaches(false);
            c.setRequestProperty("Cache-Control", "no-cache");
            if (c.getResponseCode() != 200) return null;
            byte[] p = ler(c.getInputStream());
            if (!serve(p)) return null;
            File novo = new File(getFilesDir(), "painel.novo");
            try (OutputStream o = new FileOutputStream(novo)) {
                o.write(p);
            }
            if (!novo.renameTo(arquivoGuardado())) Log.w(REGISTRO, "não guardou a página");
            return p;
        } finally {
            c.disconnect();
        }
    }

    private byte[] guardada() {
        File f = arquivoGuardado();
        try {
            // Se o app foi atualizado depois, a página que veio com ele é mais nova que a guardada.
            if (f.lastModified() > getPackageManager().getPackageInfo(getPackageName(), 0).lastUpdateTime) {
                byte[] p = ler(new FileInputStream(f));
                if (serve(p)) return p;
            }
        } catch (IOException | PackageManager.NameNotFoundException e) {
            Log.w(REGISTRO, "a página guardada não serviu: " + e);
        }
        return doApp("index.html");
    }

    // Página inteira e que sabe conversar com o app. Um Wi-Fi com tela de login, por exemplo, devolve outra coisa.
    private static boolean serve(byte[] p) {
        String t = new String(p, StandardCharsets.UTF_8);
        return t.contains("aoMuve") && t.trim().endsWith("</html>");
    }

    private byte[] doApp(String nome) {
        try {
            return ler(getAssets().open("site/" + nome));
        } catch (IOException e) {
            return null;
        }
    }

    private static byte[] ler(InputStream entrada) throws IOException {
        try (InputStream e = entrada) {
            ByteArrayOutputStream tudo = new ByteArrayOutputStream();
            byte[] parte = new byte[16384];
            for (int n; (n = e.read(parte)) >= 0; ) tudo.write(parte, 0, n);
            return tudo.toByteArray();
        }
    }
}

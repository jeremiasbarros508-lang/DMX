package io.github.jeremiasbarros508.muve;

import android.bluetooth.BluetoothDevice;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.util.Base64;
import android.util.Log;
import android.webkit.JavascriptInterface;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** O que o painel enxerga como MuveBT. As respostas voltam pela função aoMuve do painel. */
final class Ponte implements Ligacao.Ouvinte {
    private final Painel painel;
    private Ligacao atual;
    private int contador;

    Ponte(Painel painel) {
        this.painel = painel;
    }

    @JavascriptInterface
    public String versao() {
        return Painel.VERSAO;
    }

    @JavascriptInterface
    public String estado() {
        return objeto("permissao", painel.podeBluetooth(), "negada", painel.permissaoNegada, "ligado", Canais.ligado(painel.radio())).toString();
    }

    @JavascriptInterface
    public String pareados() {
        JSONArray lista = new JSONArray();
        Canais.extras(lista);
        try {
            if (painel.podeBluetooth() && painel.radio() != null) {
                for (BluetoothDevice d : painel.radio().getBondedDevices()) {
                    String nome = d.getName();
                    lista.put(objeto("nome", nome == null ? d.getAddress() : nome, "endereco", d.getAddress()));
                }
            }
        } catch (SecurityException e) {
            Log.w(Painel.REGISTRO, "sem permissão pra ver os pareados: " + e);
        }
        return lista.toString();
    }

    @JavascriptInterface
    public void pedirPermissao() {
        painel.runOnUiThread(painel::pedirPermissao);
    }

    @JavascriptInterface
    public void ligarBluetooth() {
        painel.runOnUiThread(painel::ligarBluetooth);
    }

    @JavascriptInterface
    public void abrirBluetooth() {
        painel.runOnUiThread(painel::abrirBluetooth);
    }

    @JavascriptInterface
    public void abrirAjustes() {
        painel.runOnUiThread(painel::abrirAjustes);
    }

    @JavascriptInterface
    public synchronized int abrir(String endereco) {
        Ligacao anterior = atual;
        if (anterior != null) anterior.fechar(false);
        atual = new Ligacao(++contador, Canais.novo(painel.radio(), endereco), anterior, this);
        atual.start();
        return atual.numero;
    }

    @JavascriptInterface
    public void escrever(int numero, String emBase64) {
        Ligacao l = ligacao(numero);
        if (l != null) l.escrever(Base64.decode(emBase64, Base64.DEFAULT));
    }

    @JavascriptInterface
    public void despedida(int numero, String emBase64) {
        Ligacao l = ligacao(numero);
        if (l != null) l.guardarDespedida(Base64.decode(emBase64, Base64.DEFAULT));
    }

    @JavascriptInterface
    public void fechar(int numero) {
        Ligacao l = ligacao(numero);
        if (l != null) l.fechar(false);
    }

    private synchronized Ligacao ligacao(int numero) {
        return atual != null && atual.numero == numero ? atual : null;
    }

    /** O app está fechando: apaga a luz antes de sair. */
    synchronized void despedir() {
        if (atual == null) return;
        atual.fechar(true);
        try {
            atual.join(900);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        atual = null;
    }

    @JavascriptInterface
    public void salvar(String nome, String texto) {
        painel.noFundo(() -> {
            try {
                avisar("salvo", 0, "Cópia salva em " + gravar(nome, texto.getBytes(StandardCharsets.UTF_8)) + ".");
            } catch (IOException | RuntimeException e) {
                Log.w(Painel.REGISTRO, "ao salvar a cópia", e);
                avisar("salvo", 0, "Não deu pra salvar a cópia. Confira se o tablet tem espaço.");
            }
        });
    }

    private String gravar(String nome, byte[] conteudo) throws IOException {
        if (Build.VERSION.SDK_INT < 29) {
            File arquivo = new File(painel.getExternalFilesDir(null), nome);
            try (OutputStream o = new FileOutputStream(arquivo)) {
                o.write(conteudo);
            }
            return arquivo.getPath();
        }
        ContentValues ficha = new ContentValues();
        ficha.put(MediaStore.MediaColumns.DISPLAY_NAME, nome);
        ficha.put(MediaStore.MediaColumns.MIME_TYPE, "application/json");
        ContentResolver arquivos = painel.getContentResolver();
        Uri novo = arquivos.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, ficha);
        if (novo == null) throw new IOException("sem lugar pra salvar");
        try (OutputStream o = arquivos.openOutputStream(novo)) {
            if (o == null) throw new IOException("sem lugar pra salvar");
            o.write(conteudo);
        }
        return "Downloads, com o nome " + nome;
    }

    @Override
    public void avisar(String tipo, int numero, String texto) {
        painel.js("window.aoMuve&&aoMuve(" + objeto("tipo", tipo, "id", numero, "texto", texto) + ")");
    }

    private static JSONObject objeto(Object... pares) {
        JSONObject o = new JSONObject();
        try {
            for (int i = 0; i < pares.length; i += 2) o.put((String) pares[i], pares[i + 1]);
        } catch (JSONException e) {
            throw new IllegalArgumentException(e);
        }
        return o;
    }
}

package io.github.jeremiasbarros508.muve;

import android.os.SystemClock;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/** Uma conexão com o adaptador: abre, escreve o que o painel mandar e avisa se cair. */
final class Ligacao extends Thread {
    private static final byte[] FIM = new byte[0];

    interface Ouvinte {
        void avisar(String tipo, int numero, String texto);
    }

    final int numero;
    private final Canal canal;
    private final Ouvinte ouvinte;
    private final BlockingQueue<byte[]> fila = new LinkedBlockingQueue<>();
    private Ligacao anterior;
    private volatile byte[] despedida;
    private volatile boolean aberta;
    private boolean encerrada;

    Ligacao(int numero, Canal canal, Ligacao anterior, Ouvinte ouvinte) {
        super("muve-ligacao-" + numero);
        this.numero = numero;
        this.canal = canal;
        this.anterior = anterior;
        this.ouvinte = ouvinte;
    }

    @Override
    public void run() {
        try {
            // O adaptador só aceita uma conexão por vez: espera a de antes soltar.
            if (anterior != null) anterior.join(2000);
            anterior = null;
            if (jaEncerrada()) return;
            canal.abrir();
            aberta = true;
            if (jaEncerrada()) return;
            ouvinte.avisar("aberto", numero, "");
            Thread leitura = new Thread(this::escutar, "muve-leitura-" + numero);
            leitura.setDaemon(true);
            leitura.start();
            OutputStream saida = canal.saida();
            for (byte[] quadro = fila.take(); quadro != FIM; quadro = fila.take()) {
                saida.write(quadro);
                saida.flush();
                ouvinte.avisar("escrito", numero, "");
            }
        } catch (IOException e) {
            if (encerrar()) ouvinte.avisar(aberta ? "caiu" : "erro", numero, String.valueOf(e.getMessage()));
        } catch (InterruptedException e) {
            encerrar();
        } finally {
            canal.fechar();
        }
    }

    // O que o adaptador responde não interessa. A leitura serve pra perceber na hora quando a conexão cai.
    private void escutar() {
        try {
            InputStream entrada = canal.entrada();
            byte[] lixo = new byte[512];
            while (entrada.read(lixo) >= 0) ;
        } catch (IOException e) {
            // caiu ou foi fechada: resolvido logo abaixo
        }
        if (!encerrar()) return;
        ouvinte.avisar("caiu", numero, "");
        fila.clear();
        fila.add(FIM);
        canal.fechar();
    }

    void escrever(byte[] quadro) {
        if (!jaEncerrada()) fila.add(quadro);
    }

    void guardarDespedida(byte[] quadro) {
        despedida = quadro;
    }

    /** Fecha depois de escrever o que já estava na fila, ou à força se o adaptador não estiver recebendo. */
    void fechar(boolean comDespedida) {
        byte[] ultimo = despedida;
        if (!encerrar()) return;
        if (comDespedida && aberta && ultimo != null) fila.add(ultimo);
        fila.add(FIM);
        if (!aberta) {
            canal.fechar();
            return;
        }
        Thread garantia = new Thread(() -> {
            SystemClock.sleep(700);
            canal.fechar();
        }, "muve-garantia-" + numero);
        garantia.setDaemon(true);
        garantia.start();
    }

    private synchronized boolean jaEncerrada() {
        return encerrada;
    }

    /** Verdadeiro só na primeira vez, pra cada queda ser avisada uma vez só. */
    private synchronized boolean encerrar() {
        if (encerrada) return false;
        encerrada = true;
        return true;
    }
}

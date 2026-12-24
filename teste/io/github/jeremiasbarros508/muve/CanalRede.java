package io.github.jeremiasbarros508.muve;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;

/** Só pro teste: o mesmo caminho do Bluetooth, mas por uma conexão de rede com o computador de teste. */
final class CanalRede implements Canal {
    private final String[] partes;
    private final Socket tomada = new Socket();

    CanalRede(String endereco) {
        partes = endereco.split(":");
    }

    @Override
    public void abrir() throws IOException {
        tomada.connect(new InetSocketAddress(partes[1], Integer.parseInt(partes[2])), 5000);
    }

    @Override
    public InputStream entrada() throws IOException {
        return tomada.getInputStream();
    }

    @Override
    public OutputStream saida() throws IOException {
        return tomada.getOutputStream();
    }

    @Override
    public void fechar() {
        try {
            tomada.close();
        } catch (IOException e) {
            // já estava fechada
        }
    }
}

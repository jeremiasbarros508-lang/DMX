package io.github.jeremiasbarros508.muve;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.os.SystemClock;
import android.util.Log;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.UUID;

/** O adaptador de verdade: Bluetooth clássico, perfil de porta serial (SPP). */
final class CanalBluetooth implements Canal {
    private static final UUID SPP = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private static final String[] JEITOS = {"seguro", "simples", "canal 1"};

    private final BluetoothAdapter radio;
    private final String endereco;
    private volatile BluetoothSocket tomada;
    private volatile boolean fechado;

    CanalBluetooth(BluetoothAdapter radio, String endereco) {
        this.radio = radio;
        this.endereco = endereco;
    }

    @Override
    public void abrir() throws IOException {
        long inicio = SystemClock.elapsedRealtime();
        IOException erro = null;
        for (int jeito = 0; jeito < JEITOS.length && !fechado; jeito++) {
            // Demorou: o adaptador está desligado ou longe, e trocar de jeito não resolve.
            if (erro != null && SystemClock.elapsedRealtime() - inicio > 8000) break;
            BluetoothSocket nova = null;
            try {
                nova = criar(jeito);
                tomada = nova;
                if (fechado) throw new IOException("cancelado");
                nova.connect();
                Log.i(Painel.REGISTRO, "conectado, jeito " + JEITOS[jeito]);
                return;
            } catch (IOException | ReflectiveOperationException | RuntimeException e) {
                Log.w(Painel.REGISTRO, "não conectou, jeito " + JEITOS[jeito] + ": " + e);
                erro = e instanceof IOException ? (IOException) e : new IOException(String.valueOf(e.getMessage()), e);
                largar(nova);
                if (!fechado) SystemClock.sleep(400);
            }
        }
        throw erro != null ? erro : new IOException("cancelado");
    }

    private BluetoothSocket criar(int jeito) throws IOException, ReflectiveOperationException {
        if (radio == null) throw new IOException("sem Bluetooth");
        BluetoothDevice aparelho = radio.getRemoteDevice(endereco);
        if (jeito == 0) return aparelho.createRfcommSocketToServiceRecord(SPP);
        if (jeito == 1) return aparelho.createInsecureRfcommSocketToServiceRecord(SPP);
        // Alguns adaptadores não anunciam a porta serial, mas atendem no canal 1.
        return (BluetoothSocket) aparelho.getClass().getMethod("createRfcommSocket", int.class).invoke(aparelho, 1);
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
        fechado = true;
        largar(tomada);
    }

    private static void largar(BluetoothSocket t) {
        if (t == null) return;
        try {
            t.close();
        } catch (IOException e) {
            Log.w(Painel.REGISTRO, "ao fechar: " + e);
        }
    }
}

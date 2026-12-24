package io.github.jeremiasbarros508.muve;

import android.bluetooth.BluetoothAdapter;

import org.json.JSONArray;

/** De onde vêm as conexões. A pasta teste/ tem outra versão deste arquivo, usada só no tablet virtual. */
final class Canais {
    static void preparar() {
    }

    static boolean ligado(BluetoothAdapter radio) {
        return radio != null && radio.isEnabled();
    }

    static void extras(JSONArray lista) {
    }

    static Canal novo(BluetoothAdapter radio, String endereco) {
        return new CanalBluetooth(radio, endereco);
    }

    private Canais() {
    }
}

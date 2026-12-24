package io.github.jeremiasbarros508.muve;

import android.bluetooth.BluetoothAdapter;
import android.webkit.WebView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Só pro teste: o tablet virtual não tem adaptador, então um RY- de mentira responde pela rede. */
final class Canais {
    static final String FALSO = "tcp:10.0.2.2:9999";

    static void preparar() {
        WebView.setWebContentsDebuggingEnabled(true);
    }

    static boolean ligado(BluetoothAdapter radio) {
        return true;
    }

    static void extras(JSONArray lista) {
        try {
            lista.put(new JSONObject().put("nome", "RY-A1096A-49E0").put("endereco", FALSO));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    static Canal novo(BluetoothAdapter radio, String endereco) {
        return endereco.startsWith("tcp:") ? new CanalRede(endereco) : new CanalBluetooth(radio, endereco);
    }

    private Canais() {
    }
}

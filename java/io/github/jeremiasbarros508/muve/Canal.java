package io.github.jeremiasbarros508.muve;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Um caminho de ida e volta até o adaptador. */
interface Canal {
    /** Trava até conectar. Pode ser interrompido chamando fechar() de outra linha de execução. */
    void abrir() throws IOException;

    InputStream entrada() throws IOException;

    OutputStream saida() throws IOException;

    void fechar();
}

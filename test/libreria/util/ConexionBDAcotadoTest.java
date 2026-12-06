package libreria.util;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * R-CONEX-01 — espera de conexión acotada por el llamador.
 *
 * La espera la gobierna connectionTimeout (30 s), no el parámetro de
 * isConexionValida(n): con el pool agotado o credenciales inválidas,
 * la llamada debe fallar dentro del plazo del llamador, antes de los
 * 5 s del healthcheck del contenedor.
 */
class ConexionBDAcotadoTest {

    private static final String TEST_DB_HOST = TestEnv.get("DB_HOST", "127.0.0.1");
    private static final String TEST_DB_PORT = TestEnv.get("DB_PORT", "3307");
    private static final String TEST_DB_NAME = "libaas_upn_test";
    private static final String TEST_DB_USER = TestEnv.get("DB_USER", "libaas_app");
    private static final String TEST_DB_PASSWORD = TestEnv.get("DB_PASSWORD", "");

    private static final long CINCO_SEGUNDOS_NS = 5_000_000_000L;

    private final List<Connection> retenidas = new ArrayList<>();

    @BeforeEach
    void setUp() {
        configurarBase(TEST_DB_PASSWORD);
    }

    @AfterEach
    void tearDown() {
        for (Connection con : retenidas) {
            try { con.close(); } catch (SQLException e) { /* limpieza */ }
        }
        retenidas.clear();
        ConexionBD.cerrarPool();
        System.clearProperty("db.host");
        System.clearProperty("db.port");
        System.clearProperty("db.name");
        System.clearProperty("db.user");
        System.clearProperty("db.password");
        ConexionBD.recargarConfiguracion();
    }

    private void configurarBase(String password) {
        System.setProperty("db.host", TEST_DB_HOST);
        System.setProperty("db.port", TEST_DB_PORT);
        System.setProperty("db.name", TEST_DB_NAME);
        System.setProperty("db.user", TEST_DB_USER);
        System.setProperty("db.password", password);
        ConexionBD.recargarConfiguracion();
    }

    /** Criterio 4 (base del 1): 15 conexiones retenidas agotan el pool. */
    private void retenerPoolCompleto() throws SQLException {
        for (int i = 0; i < 15; i++) {
            Connection con = ConexionBD.getConexion();
            retenidas.add(con);
        }
    }

    @Test
    @DisplayName("R-CONEX-01.4: pool agotado → isConexionValida(2) responde false en menos de 5 s")
    void poolAgotadoIsConexionValidaFallaEnMenosDeCincoSegundos() throws SQLException {
        retenerPoolCompleto();

        long inicio = System.nanoTime();
        boolean valida = ConexionBD.isConexionValida(2);
        long transcurrido = System.nanoTime() - inicio;

        assertThat(valida).as("con el pool agotado la conexión no es válida").isFalse();
        assertThat(transcurrido).as("debe fallar dentro del plazo del llamador, no en 30 s")
                .isLessThan(CINCO_SEGUNDOS_NS);
    }

    @Test
    @DisplayName("R-CONEX-01.1: credenciales inválidas → isConexionValida(2) y (3) fallan en menos de 5 s")
    void credencialesInvalidasFallasEnMenosDeCincoSegundos() {
        ConexionBD.cerrarPool();
        System.setProperty("db.password", "clave-invalida-de-prueba");
        ConexionBD.recargarConfiguracion();

        try {
            long inicio2 = System.nanoTime();
            boolean valida2 = ConexionBD.isConexionValida(2);
            long transcurrido2 = System.nanoTime() - inicio2;

            long inicio3 = System.nanoTime();
            boolean valida3 = ConexionBD.isConexionValida(3);
            long transcurrido3 = System.nanoTime() - inicio3;

            assertThat(valida2).isFalse();
            assertThat(valida3).isFalse();
            assertThat(transcurrido2).as("isConexionValida(2) debe fallar antes de 5 s")
                    .isLessThan(CINCO_SEGUNDOS_NS);
            assertThat(transcurrido3).as("isConexionValida(3) debe fallar antes de 5 s")
                    .isLessThan(CINCO_SEGUNDOS_NS);
        } finally {
            ConexionBD.cerrarPool();
            System.setProperty("db.password", TEST_DB_PASSWORD);
            ConexionBD.recargarConfiguracion();
        }
    }

    @Test
    @DisplayName("R-CONEX-01.2: MySQL sano → isConexionValida(2) sigue devolviendo true")
    void baseSanaIsConexionValidaDevuelveTrue() {
        assertThat(ConexionBD.isConexionValida(2)).isTrue();
    }
}

package libreria.servlets;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import libreria.util.ConexionBD;
import libreria.util.TestEnv;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * R-CONEX-01 (criterios 3 y 4) — /health responde 503 con database:"DOWN"
 * antes de los 5 s del healthcheck del contenedor, con el pool agotado.
 *
 * Usa el constructor sin DataSource: la misma ruta de producción
 * que delega en ConexionBD.isConexionValida(2).
 */
class HealthServletRConex01Test {

    private static final String TEST_DB_HOST = TestEnv.get("DB_HOST", "127.0.0.1");
    private static final String TEST_DB_PORT = TestEnv.get("DB_PORT", "3307");
    private static final String TEST_DB_NAME = "libaas_upn_test";
    private static final String TEST_DB_USER = TestEnv.get("DB_USER", "libaas_app");
    private static final String TEST_DB_PASSWORD = TestEnv.get("DB_PASSWORD", "");

    private static final long CINCO_SEGUNDOS_NS = 5_000_000_000L;

    private final List<Connection> retenidas = new ArrayList<>();
    private HttpServletRequest request;
    private HttpServletResponse response;
    private StringWriter responseWriter;

    @BeforeEach
    void setUp() throws Exception {
        System.setProperty("db.host", TEST_DB_HOST);
        System.setProperty("db.port", TEST_DB_PORT);
        System.setProperty("db.name", TEST_DB_NAME);
        System.setProperty("db.user", TEST_DB_USER);
        System.setProperty("db.password", TEST_DB_PASSWORD);
        ConexionBD.recargarConfiguracion();

        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        responseWriter = new StringWriter();
        org.mockito.Mockito.when(response.getWriter()).thenReturn(new PrintWriter(responseWriter));
    }

    @AfterEach
    void tearDown() {
        for (Connection con : retenidas) {
            try { con.close(); } catch (SQLException e) { /* limpieza */ }
        }
        retenidas.clear();
        System.clearProperty("db.host");
        System.clearProperty("db.port");
        System.clearProperty("db.name");
        System.clearProperty("db.user");
        System.clearProperty("db.password");
        ConexionBD.recargarConfiguracion();
    }

    @Test
    @DisplayName("R-CONEX-01.3/4: pool agotado → /health responde 503 con database DOWN en menos de 5 s")
    void healthConPoolAgotadoRespondeDownEnMenosDeCincoSegundos() throws Exception {
        // R-CONEX-01.4: las 15 conexiones del pool retenidas.
        for (int i = 0; i < 15; i++) {
            retenidas.add(ConexionBD.getConexion());
        }

        HealthServlet servlet = new HealthServlet();

        long inicio = System.nanoTime();
        servlet.doGet(request, response);
        long transcurrido = System.nanoTime() - inicio;

        verify(response).setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        assertThat(transcurrido).as("el healthcheck del contenedor corta a los 5 s")
                .isLessThan(CINCO_SEGUNDOS_NS);
        assertThat(responseWriter.toString())
                .contains("\"database\":\"DOWN\"")
                .contains("\"status\":\"DOWN\"");
    }

    @Test
    @DisplayName("R-CONEX-01.2: base sana → /health (sin DataSource) responde 200 con database OK")
    void healthConBaseSanaRespondeUp() throws Exception {
        HealthServlet servlet = new HealthServlet();

        servlet.doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_OK);
        assertThat(responseWriter.toString())
                .contains("\"database\":\"OK\"")
                .contains("\"status\":\"UP\"");
    }
}

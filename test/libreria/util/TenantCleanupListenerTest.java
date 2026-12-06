package libreria.util;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * R-CONEX-04.3 (guarda) — contextDestroyed cierra el pool: tras el undeploy
 * simulado no queda ninguna conexión de la aplicación hacia MySQL.
 */
class TenantCleanupListenerTest {

    private static final String TEST_DB_HOST = TestEnv.get("DB_HOST", "127.0.0.1");
    private static final String TEST_DB_PORT = TestEnv.get("DB_PORT", "3307");
    private static final String TEST_DB_NAME = "libaas_upn_test";
    private static final String TEST_DB_USER = TestEnv.get("DB_USER", "libaas_app");
    private static final String TEST_DB_PASSWORD = TestEnv.get("DB_PASSWORD", "");

    @BeforeEach
    void setUp() {
        System.setProperty("db.host", TEST_DB_HOST);
        System.setProperty("db.port", TEST_DB_PORT);
        System.setProperty("db.name", TEST_DB_NAME);
        System.setProperty("db.user", TEST_DB_USER);
        System.setProperty("db.password", TEST_DB_PASSWORD);
        ConexionBD.recargarConfiguracion();
    }

    @AfterEach
    void tearDown() {
        System.clearProperty("db.host");
        System.clearProperty("db.port");
        System.clearProperty("db.name");
        System.clearProperty("db.user");
        System.clearProperty("db.password");
        ConexionBD.recargarConfiguracion();
    }

    @Test
    @DisplayName("R-CONEX-04.3: contextDestroyed cierra el pool y no quedan conexiones de la aplicación")
    void contextDestroyedCierraElPoolSinDejarConexiones() throws SQLException {
        try (Connection con = ConexionBD.getConexion()) {
            assertThat(con.isClosed()).isFalse();
        }

        new TenantCleanupListener().contextDestroyed(null);

        try (Connection observador = DriverManager.getConnection(
                ConexionBD.getJdbcUrl(), TEST_DB_USER, TEST_DB_PASSWORD);
             PreparedStatement ps = observador.prepareStatement(
                     "SELECT COUNT(*) FROM information_schema.processlist "
                   + "WHERE USER = ? AND DB = ? AND ID <> CONNECTION_ID()")) {
            ps.setString(1, TEST_DB_USER);
            ps.setString(2, TEST_DB_NAME);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                assertThat(rs.getInt(1))
                        .as("tras el undeploy simulado no queda ninguna conexión de la app")
                        .isZero();
            }
        }

        // B-BIS: no se re-crea el pool tras el undeploy — ninguna tarea tardía
        // (p. ej. una sonda de validación) debe revivirlo (pool fantasma).
        assertThat(ConexionBD.isConexionValida(2)).isFalse();
    }
}

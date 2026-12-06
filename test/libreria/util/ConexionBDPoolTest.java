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
import java.sql.SQLTransientConnectionException;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * R-CONEX-04 — el pool recicla conexiones y se cierra al undeploy
 * (guardas de regresión: reciclaje, techo del pool, cierre idempotente
 * y recarga de configuración sin esquemas huérfanos).
 */
class ConexionBDPoolTest {

    private static final String TEST_DB_HOST = TestEnv.get("DB_HOST", "127.0.0.1");
    private static final String TEST_DB_PORT = TestEnv.get("DB_PORT", "3307");
    private static final String TEST_DB_NAME = "libaas_upn_test";
    private static final String TEST_DB_USER = TestEnv.get("DB_USER", "libaas_app");
    private static final String TEST_DB_PASSWORD = TestEnv.get("DB_PASSWORD", "");

    private final List<Connection> retenidas = new ArrayList<>();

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

    private long connectionId(Connection con) throws SQLException {
        try (Statement st = con.createStatement();
             ResultSet rs = st.executeQuery("SELECT CONNECTION_ID()")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private int conexionesDeLaApp() throws SQLException {
        // Conexión de observación fuera del pool (no cuenta: se excluye a sí misma).
        try (Connection observador = DriverManager.getConnection(
                ConexionBD.getJdbcUrl(), TEST_DB_USER, TEST_DB_PASSWORD);
             PreparedStatement ps = observador.prepareStatement(
                     "SELECT COUNT(*) FROM information_schema.processlist "
                   + "WHERE USER = ? AND DB = ? AND ID <> CONNECTION_ID()")) {
            ps.setString(1, TEST_DB_USER);
            ps.setString(2, TEST_DB_NAME);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    @Test
    @DisplayName("R-CONEX-04.1: tres get/close secuenciales reciclan al menos un CONNECTION_ID()")
    void tresOperacionesSecuencialesReciclanConexion() throws SQLException {
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            try (Connection con = ConexionBD.getConexion()) {
                ids.add(connectionId(con));
            }
        }

        assertThat(ids).as("el pool debe reutilizar conexiones físicas").hasSize(3);
        assertThat(ids.stream().distinct().count())
                .as("debe haber al menos un CONNECTION_ID repetido")
                .isLessThan(3);
    }

    @Test
    @DisplayName("R-CONEX-04.2: la 16.ª conexión con el pool lleno falla dentro de connectionTimeout y sin conexión extra")
    void decimosextaConexionFallaDentroDeConnectionTimeout() throws SQLException {
        for (int i = 0; i < 15; i++) {
            retenidas.add(ConexionBD.getConexion());
        }
        int antes = conexionesDeLaApp();

        long inicio = System.nanoTime();
        SQLTransientConnectionException fallo = null;
        try (Connection con = ConexionBD.getConexion()) {
            // no debe llegar aquí: el pool está lleno
        } catch (SQLTransientConnectionException e) {
            fallo = e;
        }
        Duration transcurrido = Duration.ofNanos(System.nanoTime() - inicio);

        assertThat(fallo != null)
                .as("la 16.ª petición debe fallar con SQLTransientConnectionException")
                .isTrue();
        assertThat(transcurrido)
                .as("debe fallar dentro del connectionTimeout (30 s) con margen")
                .isLessThan(Duration.ofSeconds(35));
        assertThat(conexionesDeLaApp())
                .as("el pool no debe abrir una 16.ª conexión física contra MySQL")
                .isEqualTo(antes);
    }

    @Test
    @DisplayName("R-CONEX-04.3: cerrarPool es idempotente y no deja conexiones de la aplicación")
    void cerrarPoolEsIdempotenteYNoDejaConexiones() throws SQLException {
        try (Connection con = ConexionBD.getConexion()) {
            assertThat(con.isClosed()).isFalse();
        }

        ConexionBD.cerrarPool();
        // Idempotente: un segundo cierre no debe lanzar nada.
        try {
            ConexionBD.cerrarPool();
        } catch (RuntimeException e) {
            throw new AssertionError("cerrarPool debe ser idempotente", e);
        }

        assertThat(conexionesDeLaApp())
                .as("tras cerrar el pool no queda ninguna conexión hacia MySQL")
                .isZero();
    }

    @Test
    @DisplayName("R-CONEX-04.4: recargarConfiguracion cierra el pool anterior")
    void recargarConfiguracionCierraElPoolAnterior() throws SQLException {
        long idViejo;
        try (Connection con = ConexionBD.getConexion()) {
            idViejo = connectionId(con);
        }

        ConexionBD.recargarConfiguracion();

        try (Connection observador = DriverManager.getConnection(
                ConexionBD.getJdbcUrl(), TEST_DB_USER, TEST_DB_PASSWORD);
             PreparedStatement ps = observador.prepareStatement(
                     "SELECT COUNT(*) FROM information_schema.processlist WHERE ID = ?")) {
            ps.setLong(1, idViejo);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                assertThat(rs.getInt(1))
                        .as("la conexión del pool anterior debe desaparecer tras recargar")
                        .isZero();
            }
        }
        // El pool nuevo sigue sirviendo conexiones.
        try (Connection con = ConexionBD.getConexion()) {
            assertThat(con.isClosed()).isFalse();
        }
    }
}

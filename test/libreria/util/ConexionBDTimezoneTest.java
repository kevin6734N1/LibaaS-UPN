package libreria.util;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * R-CONEX-03 — zona horaria de sesión fija en -05:00 (guarda de regresión:
 * la fija la URL del pool, no debe depender de la conexión reciclada).
 */
class ConexionBDTimezoneTest {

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

    private String zonaDeSesion(Connection con) throws SQLException {
        try (Statement st = con.createStatement();
             ResultSet rs = st.executeQuery("SELECT @@session.time_zone, CONNECTION_ID()")) {
            rs.next();
            return rs.getString(1);
        }
    }

    @Test
    @DisplayName("R-CONEX-03.1: la sesión de una conexión del pool reporta -05:00")
    void zonaHorariaDeSesionEsLima() throws SQLException {
        try (Connection con = ConexionBD.getConexion()) {
            assertThat(zonaDeSesion(con)).isEqualTo("-05:00");
        }
    }

    @Test
    @DisplayName("R-CONEX-03.2: tras reciclar la conexión tres veces sigue reportando -05:00")
    void zonaHorariaEstableTrasTresReciclajes() throws SQLException {
        List<Long> ids = new ArrayList<>();
        for (int i = 1; i <= 3; i++) {
            try (Connection con = ConexionBD.getConexion()) {
                assertThat(zonaDeSesion(con))
                        .as("reciclaje " + i)
                        .isEqualTo("-05:00");
                ids.add(connectionId(con));
            }
        }
        // El reciclaje debe ser real: el pool reutiliza la conexión devuelta.
        assertThat(ids.stream().distinct().count())
                .as("las tres tomas no pueden ser tres conexiones nuevas")
                .isLessThan(3);
    }

    private long connectionId(Connection con) throws SQLException {
        try (Statement st = con.createStatement();
             ResultSet rs = st.executeQuery("SELECT CONNECTION_ID()")) {
            rs.next();
            return rs.getInt(1);
        }
    }
}

package libreria.util;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pruebas TDD para ConexionBD.
 * Utiliza exclusivamente la base de datos separada 'libaas_upn_test'
 * para garantizar el aislamiento con la base de desarrollo 'libaas_upn'
 * y sin tocar jamás 'libreria-brenda-mariadb'.
 */
class ConexionBDTest {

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
    @DisplayName("Debe reflejar la configuracion dinamica de base de datos de prueba")
    void debeConfigurarBaseDeDatosDePrueba() {
        assertThat(ConexionBD.getDatabaseName()).isEqualTo(TEST_DB_NAME);
        assertThat(ConexionBD.getJdbcUrl()).contains(TEST_DB_HOST + ":" + TEST_DB_PORT + "/" + TEST_DB_NAME);
    }

    @Test
    @DisplayName("Debe conectar exitosamente a la base separada libaas_upn_test")
    void debeConectarExitosamenteABaseDePrueba() throws SQLException {
        try (Connection con = ConexionBD.getConexion()) {
            assertThat(con).isNotNull();
            assertThat(con.isClosed()).isFalse();
            assertThat(con.getCatalog()).isEqualTo(TEST_DB_NAME);

            // Verificar que puede consultar tablas de la base de prueba
            try (Statement st = con.createStatement();
                 ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM categorias")) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getInt(1)).isGreaterThanOrEqualTo(0);
            }
        }
    }

    @Test
    @DisplayName("isConexionValida debe devolver true para configuracion valida")
    void isConexionValidaDebeDevolverTrueConConfiguracionValida() {
        boolean valida = ConexionBD.isConexionValida(3);
        assertThat(valida).isTrue();
    }

    @Test
    @DisplayName("isConexionValida debe devolver false ante credenciales o puerto incorrectos")
    void isConexionValidaDebeDevolverFalseConCredencialesIncorrectas() {
        System.setProperty("db.password", "password_invalida_segura_test");
        ConexionBD.recargarConfiguracion();

        boolean valida = ConexionBD.isConexionValida(2);
        assertThat(valida).isFalse();
    }

    @Test
    @DisplayName("getConexion debe lanzar SQLException cuando la contrasenia es incorrecta")
    void getConexionDebeLanzarSQLExceptionConCredencialesErroneas() {
        System.setProperty("db.password", "password_invalida_segura_test");
        ConexionBD.recargarConfiguracion();

        assertThatThrownBy(ConexionBD::getConexion)
                .isInstanceOf(SQLException.class);
    }
}

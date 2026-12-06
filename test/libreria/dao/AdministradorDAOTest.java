package libreria.dao;

import libreria.models.Administrador;
import libreria.util.ConexionBD;
import libreria.util.PasswordUtil;
import libreria.util.TestEnv;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pruebas de integracion para AdministradorDAO contra la base separada libaas_upn_test.
 */
class AdministradorDAOTest {

    private static final String TEST_DB_HOST = TestEnv.get("DB_HOST", "127.0.0.1");
    private static final String TEST_DB_PORT = TestEnv.get("DB_PORT", "3307");
    private static final String TEST_DB_NAME = "libaas_upn_test";
    private static final String TEST_DB_USER = TestEnv.get("DB_USER", "libaas_app");
    private static final String TEST_DB_PASSWORD = TestEnv.get("DB_PASSWORD", "");

    private static final String EMAIL_PRUEBA = "admin.test@libaas.test";
    private static final String CODIGO_PRUEBA = "EMP-TEST01";
    private static final String CLAVE_PRUEBA = "ClaveAdminTdd123!";

    private AdministradorDAO dao;

    @BeforeEach
    void setUp() throws SQLException {
        System.setProperty("db.host", TEST_DB_HOST);
        System.setProperty("db.port", TEST_DB_PORT);
        System.setProperty("db.name", TEST_DB_NAME);
        System.setProperty("db.user", TEST_DB_USER);
        System.setProperty("db.password", TEST_DB_PASSWORD);
        ConexionBD.recargarConfiguracion();

        // C3: el DAO ya no resuelve tienda con fallback; el fixture fija la
        // tienda (el INSERT de prueba usa el default 1 del esquema).
        libreria.util.TenantContext.setCurrentTenantId(1);

        dao = new AdministradorDAO();

        // Limpiar registro de prueba previo e insertar admin de prueba
        eliminarAdminPrueba();
        insertarAdminPrueba();
    }

    @AfterEach
    void tearDown() throws SQLException {
        eliminarAdminPrueba();
        libreria.util.TenantContext.clear();
        System.clearProperty("db.host");
        System.clearProperty("db.port");
        System.clearProperty("db.name");
        System.clearProperty("db.user");
        System.clearProperty("db.password");
        ConexionBD.recargarConfiguracion();
    }

    private void insertarAdminPrueba() throws SQLException {
        String sql = "INSERT INTO administradores (nombre, email, password_hash, codigo_empleado) VALUES (?, ?, ?, ?)";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, "Admin de Prueba TDD");
            ps.setString(2, EMAIL_PRUEBA);
            ps.setString(3, PasswordUtil.hash(CLAVE_PRUEBA));
            ps.setString(4, CODIGO_PRUEBA);
            ps.executeUpdate();
        }
    }

    private void eliminarAdminPrueba() throws SQLException {
        String sql = "DELETE FROM administradores WHERE email = ?";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, EMAIL_PRUEBA);
            ps.executeUpdate();
        }
    }

    @Test
    @DisplayName("validarLogin debe retornar el Administrador con credenciales correctas en la BD de prueba")
    void validarLoginCorrecto() {
        Administrador admin = dao.validarLogin(EMAIL_PRUEBA, CLAVE_PRUEBA, CODIGO_PRUEBA);

        assertThat(admin).isNotNull();
        assertThat(admin.getEmail()).isEqualTo(EMAIL_PRUEBA);
        assertThat(admin.getCodigoEmpleado()).isEqualTo(CODIGO_PRUEBA);
        assertThat(admin.getNombre()).isEqualTo("Admin de Prueba TDD");
    }

    @Test
    @DisplayName("validarLogin debe rechazar contrasenia incorrecta")
    void validarLoginClaveErronea() {
        Administrador admin = dao.validarLogin(EMAIL_PRUEBA, "claveIncorrecta", CODIGO_PRUEBA);
        assertThat(admin).isNull();
    }

    @Test
    @DisplayName("validarLogin debe rechazar codigo de empleado no coincidente")
    void validarLoginCodigoErroneo() {
        Administrador admin = dao.validarLogin(EMAIL_PRUEBA, CLAVE_PRUEBA, "EMP-OTRO");
        assertThat(admin).isNull();
    }

    @Test
    @DisplayName("buscarPorEmail debe encontrar al administrador existente")
    void buscarPorEmailExitoso() {
        Administrador admin = dao.buscarPorEmail(EMAIL_PRUEBA);

        assertThat(admin).isNotNull();
        assertThat(admin.getEmail()).isEqualTo(EMAIL_PRUEBA);
    }
}

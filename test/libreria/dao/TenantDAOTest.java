package libreria.dao;

import libreria.models.Tenant;
import libreria.util.ConexionBD;
import libreria.util.TestEnv;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pruebas de integración para TenantDAO contra la base separada libaas_upn_test.
 */
class TenantDAOTest {

    private static final String TEST_DB_HOST = TestEnv.get("DB_HOST", "127.0.0.1");
    private static final String TEST_DB_PORT = TestEnv.get("DB_PORT", "3307");
    private static final String TEST_DB_NAME = "libaas_upn_test";
    private static final String TEST_DB_USER = TestEnv.get("DB_USER", "libaas_app");
    private static final String TEST_DB_PASSWORD = TestEnv.get("DB_PASSWORD", "");

    private TenantDAO dao;

    @BeforeEach
    void setUp() throws SQLException {
        System.setProperty("db.host", TEST_DB_HOST);
        System.setProperty("db.port", TEST_DB_PORT);
        System.setProperty("db.name", TEST_DB_NAME);
        System.setProperty("db.user", TEST_DB_USER);
        System.setProperty("db.password", TEST_DB_PASSWORD);
        ConexionBD.recargarConfiguracion();

        dao = new TenantDAO();

        // Limpiar tenants de prueba adicionales
        limpiarTenantsPrueba();
    }

    @AfterEach
    void tearDown() throws SQLException {
        limpiarTenantsPrueba();
        System.clearProperty("db.host");
        System.clearProperty("db.port");
        System.clearProperty("db.name");
        System.clearProperty("db.user");
        System.clearProperty("db.password");
        ConexionBD.recargarConfiguracion();
    }

    private void limpiarTenantsPrueba() throws SQLException {
        try (Connection con = ConexionBD.getConexion()) {
            try (PreparedStatement ps = con.prepareStatement("DELETE FROM tenants WHERE id > 2")) {
                ps.executeUpdate();
            }
            try (PreparedStatement ps = con.prepareStatement("UPDATE tenants SET ultimo_correlativo = 0 WHERE id = 2")) {
                ps.executeUpdate();
            }
        }
    }

    @Test
    @DisplayName("buscarPorSlug debe retornar tenant 'brenda' con id 1 y serie A001")
    void buscarPorSlug_brenda() {
        Tenant t = dao.buscarPorSlug("brenda");
        assertThat(t).isNotNull();
        assertThat(t.getId()).isEqualTo(1);
        assertThat(t.getSlug()).isEqualTo("brenda");
        assertThat(t.getNombre()).isEqualTo("Librería Brenda");
        assertThat(t.getSerie()).isEqualTo("A001");
        assertThat(t.isActivo()).isTrue();
    }

    @Test
    @DisplayName("buscarPorSlug debe retornar tenant 'manuel' con id 2 y serie B001")
    void buscarPorSlug_manuel() {
        Tenant t = dao.buscarPorSlug("manuel");
        assertThat(t).isNotNull();
        assertThat(t.getId()).isEqualTo(2);
        assertThat(t.getSlug()).isEqualTo("manuel");
        assertThat(t.getNombre()).isEqualTo("Librería Manuel");
        assertThat(t.getSerie()).isEqualTo("B001");
        assertThat(t.isActivo()).isTrue();
    }

    @Test
    @DisplayName("buscarPorSlug con slug inexistente debe retornar null")
    void buscarPorSlug_inexistente() {
        Tenant t = dao.buscarPorSlug("slug-inexistente-xyz");
        assertThat(t).isNull();
    }

    @Test
    @DisplayName("buscarPorId debe retornar tenant por su clave primaria")
    void buscarPorId_existente() {
        Tenant t1 = dao.buscarPorId(1);
        assertThat(t1).isNotNull();
        assertThat(t1.getSlug()).isEqualTo("brenda");

        Tenant t2 = dao.buscarPorId(2);
        assertThat(t2).isNotNull();
        assertThat(t2.getSlug()).isEqualTo("manuel");
    }

    @Test
    @DisplayName("listar debe retornar al menos los 2 tenants iniciales")
    void listar_retornaTenants() {
        List<Tenant> lista = dao.listar();
        assertThat(lista).hasSizeGreaterThanOrEqualTo(2);
        assertThat(lista).extracting(Tenant::getSlug).contains("brenda", "manuel");
    }

    @Test
    @DisplayName("obtenerSiguienteSerie debe retornar 'C001' dado que A001 y B001 ya estan ocupadas")
    void obtenerSiguienteSerie_secuencial() throws SQLException {
        String siguiente = dao.obtenerSiguienteSerie();
        assertThat(siguiente).isEqualTo("C001");
    }

    @Test
    @DisplayName("guardar debe registrar un nuevo tenant con su serie asignada")
    void guardar_nuevoTenant() throws SQLException {
        Tenant t = new Tenant();
        t.setSlug("tienda-tres");
        t.setNombre("Tercera Tienda");
        t.setDireccion("Calle Los Sauces 100");
        t.setTelefono("955555555");
        t.setEmailContacto("contacto@tienda3.pe");
        t.setPlan("PLUS");
        t.setSerie(dao.obtenerSiguienteSerie());

        boolean ok = dao.guardar(t);
        assertThat(ok).isTrue();

        Tenant guardado = dao.buscarPorSlug("tienda-tres");
        assertThat(guardado).isNotNull();
        assertThat(guardado.getSerie()).isEqualTo("C001");
        assertThat(guardado.getPlan()).isEqualTo("PLUS");
    }

    @Test
    @DisplayName("incrementarYObtenerCorrelativo debe incrementar atómicamente y retornar número correlativo")
    void incrementarYObtenerCorrelativo_secuencial() throws SQLException {
        try (Connection con = ConexionBD.getConexion()) {
            con.setAutoCommit(false);
            try {
                int c1 = dao.incrementarYObtenerCorrelativo(con, 2);
                int c2 = dao.incrementarYObtenerCorrelativo(con, 2);
                con.commit();

                assertThat(c1).isEqualTo(1);
                assertThat(c2).isEqualTo(2);
            } catch (Exception e) {
                con.rollback();
                throw e;
            } finally {
                con.setAutoCommit(true);
            }
        }
    }

    @Test
    @DisplayName("incrementarYObtenerCorrelativo debe superar el MAX(correlativo) existente si ultimo_correlativo está desfasado")
    void incrementarYObtenerCorrelativo_superaMaxComprobantes() throws SQLException {
        try (Connection con = ConexionBD.getConexion()) {
            con.setAutoCommit(false);
            try (Statement st = con.createStatement()) {
                st.execute("SET FOREIGN_KEY_CHECKS = 0");
                try {
                    st.executeUpdate("INSERT INTO comprobantes (tenant_id, pedido_id, tipo_comprobante, serie, correlativo, monto) " +
                                     "VALUES (1, 'PED-TEST-CORR', 'BOLETA', 'A001', 15, 50.00)");
                    st.executeUpdate("UPDATE tenants SET ultimo_correlativo = 5 WHERE id = 1");

                    int c = dao.incrementarYObtenerCorrelativo(con, 1);

                    // Debe autosanarse y retornar 16 (15 + 1) en vez de 6 (5 + 1)
                    assertThat(c).isEqualTo(16);
                } finally {
                    st.execute("SET FOREIGN_KEY_CHECKS = 1");
                }
            } finally {
                con.rollback();
                con.setAutoCommit(true);
            }
        }
    }
}

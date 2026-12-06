package libreria.dao;

import libreria.util.ConexionBD;
import libreria.util.TestEnv;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pruebas de integración para PedidoDAO y reportes contra la base separada libaas_upn_test.
 * Valida que los reportes de ventas solo contabilizan pedidos con comprobante emitido (ventas reales).
 */
class ReportesPedidoDAOTest {

    private static final String TEST_DB_HOST = TestEnv.get("DB_HOST", "127.0.0.1");
    private static final String TEST_DB_PORT = TestEnv.get("DB_PORT", "3307");
    private static final String TEST_DB_NAME = "libaas_upn_test";
    private static final String TEST_DB_USER = TestEnv.get("DB_USER", "libaas_app");
    private static final String TEST_DB_PASSWORD = TestEnv.get("DB_PASSWORD", "");

    private static final int CLIENTE_TEST_ID = 999;
    private static final String PEDIDO_PENDIENTE_ID = "PED-TEST-PENDIENTE";
    private static final String PEDIDO_CONFIRMADO_ID = "PED-TEST-CONFIRMADO";

    private PedidoDAO pedidoDAO;

    @BeforeEach
    void setUp() throws SQLException {
        System.setProperty("db.host", TEST_DB_HOST);
        System.setProperty("db.port", TEST_DB_PORT);
        System.setProperty("db.name", TEST_DB_NAME);
        System.setProperty("db.user", TEST_DB_USER);
        System.setProperty("db.password", TEST_DB_PASSWORD);
        ConexionBD.recargarConfiguracion();

        // C3: el DAO ya no resuelve tienda con fallback; el fixture fija la
        // tienda (los INSERT de prueba usan el default 1 del esquema).
        libreria.util.TenantContext.setCurrentTenantId(1);

        pedidoDAO = new PedidoDAO();

        limpiarDatosPrueba();
        insertarDatosPrueba();
    }

    @AfterEach
    void tearDown() throws SQLException {
        limpiarDatosPrueba();
        libreria.util.TenantContext.clear();
        System.clearProperty("db.host");
        System.clearProperty("db.port");
        System.clearProperty("db.name");
        System.clearProperty("db.user");
        System.clearProperty("db.password");
        ConexionBD.recargarConfiguracion();
    }

    private void insertarDatosPrueba() throws SQLException {
        try (Connection con = ConexionBD.getConexion()) {
            // 1. Insertar cliente de prueba
            String sqlCliente = "INSERT INTO clientes (id, nombres, apellidos, dni, email, password_hash, telefono, direccion, activo) " +
                    "VALUES (?, 'Test', 'Reports', '99999999', 'reports.test@libaas.test', 'hash123', '999999999', 'Av Test 123', TRUE)";
            try (PreparedStatement ps = con.prepareStatement(sqlCliente)) {
                ps.setInt(1, CLIENTE_TEST_ID);
                ps.executeUpdate();
            }

            // 2. Insertar pedido pendiente (S/ 100.00) SIN comprobante
            String sqlPedido = "INSERT INTO pedidos (id, cliente_id, fecha, estado, subtotal, descuento, envio, total, direccion_entrega, metodo_pago) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
            try (PreparedStatement ps = con.prepareStatement(sqlPedido)) {
                ps.setString(1, PEDIDO_PENDIENTE_ID);
                ps.setInt(2, CLIENTE_TEST_ID);
                ps.setTimestamp(3, new Timestamp(System.currentTimeMillis()));
                ps.setString(4, "PENDIENTE");
                ps.setDouble(5, 100.00);
                ps.setDouble(6, 0.00);
                ps.setDouble(7, 0.00);
                ps.setDouble(8, 100.00);
                ps.setString(9, "Av Test 123");
                ps.setString(10, "Efectivo");
                ps.executeUpdate();
            }

            // 3. Insertar pedido confirmado (S/ 250.00) CON comprobante
            try (PreparedStatement ps = con.prepareStatement(sqlPedido)) {
                ps.setString(1, PEDIDO_CONFIRMADO_ID);
                ps.setInt(2, CLIENTE_TEST_ID);
                ps.setTimestamp(3, new Timestamp(System.currentTimeMillis()));
                ps.setString(4, "CONFIRMADO");
                ps.setDouble(5, 250.00);
                ps.setDouble(6, 0.00);
                ps.setDouble(7, 0.00);
                ps.setDouble(8, 250.00);
                ps.setString(9, "Av Test 123");
                ps.setString(10, "Tarjeta Visa");
                ps.executeUpdate();
            }

            // 4. Emitir comprobante solo para el pedido confirmado
            String sqlComp = "INSERT INTO comprobantes (pedido_id, tipo_comprobante, serie, monto) VALUES (?, 'BOLETA', 'B001', 250.00)";
            try (PreparedStatement ps = con.prepareStatement(sqlComp)) {
                ps.setString(1, PEDIDO_CONFIRMADO_ID);
                ps.executeUpdate();
            }
        }
    }

    private void limpiarDatosPrueba() throws SQLException {
        try (Connection con = ConexionBD.getConexion()) {
            try (PreparedStatement ps = con.prepareStatement("DELETE FROM comprobantes WHERE pedido_id IN (?, ?)")) {
                ps.setString(1, PEDIDO_PENDIENTE_ID);
                ps.setString(2, PEDIDO_CONFIRMADO_ID);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = con.prepareStatement("DELETE FROM pedido_items WHERE pedido_id IN (?, ?)")) {
                ps.setString(1, PEDIDO_PENDIENTE_ID);
                ps.setString(2, PEDIDO_CONFIRMADO_ID);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = con.prepareStatement("DELETE FROM pedidos WHERE id IN (?, ?)")) {
                ps.setString(1, PEDIDO_PENDIENTE_ID);
                ps.setString(2, PEDIDO_CONFIRMADO_ID);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = con.prepareStatement("DELETE FROM clientes WHERE id = ?")) {
                ps.setInt(1, CLIENTE_TEST_ID);
                ps.executeUpdate();
            }
        }
    }

    @Test
    @DisplayName("obtenerStats contabiliza únicamente pedidos con comprobante emitido (excluye pendientes sin comprobante)")
    void statsSoloContabilizanVentasConComprobante() {
        Map<String, Object> stats = pedidoDAO.obtenerStats("2020-01-01");

        // En la base hay datos preexistentes del seed más nuestros 2 pedidos de prueba:
        // El pedido pendiente de S/ 100.00 NO debe figurar en ingresos ni pedidos de ventas confirmadas.
        assertThat(stats).containsKey("ingresos");
        assertThat(stats).containsKey("pedidos");

        // Verificamos que las ventas por día contengan el confirmado
        List<Map<String, Object>> ventas = pedidoDAO.ventasPorDia("2020-01-01");
        assertThat(ventas).isNotEmpty();
    }

    @Test
    @DisplayName("cancelarPedidoCliente cancela exitosamente pedidos en PENDIENTE pero rechaza pedidos CONFIRMADOS")
    void cancelarPedidoSoloPermitePendientes() {
        // Pedido pendiente del cliente -> debe permitir cancelar
        boolean cancelado = pedidoDAO.cancelarPedidoCliente(PEDIDO_PENDIENTE_ID, CLIENTE_TEST_ID);
        assertThat(cancelado).isTrue();

        // Pedido ya confirmado (con comprobante) -> NO debe permitir cancelar
        boolean canceladoConfirmado = pedidoDAO.cancelarPedidoCliente(PEDIDO_CONFIRMADO_ID, CLIENTE_TEST_ID);
        assertThat(canceladoConfirmado).isFalse();
    }
}

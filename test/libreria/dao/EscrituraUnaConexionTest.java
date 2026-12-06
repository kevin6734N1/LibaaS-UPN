package libreria.dao;

import libreria.models.Administrador;
import libreria.models.Pedido;
import libreria.models.Producto;
import libreria.models.Tenant;
import libreria.util.ConexionBD;
import libreria.util.TenantContext;
import libreria.util.TestEnv;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * R-CONEX-02 — una operación de escritura ocupa exactamente una conexión.
 *
 * Con 14 de las 15 conexiones del pool retenidas, cada escritura
 * serializada debe terminar correctamente: hoy las lecturas intermedias
 * (buscarPorId, contadores) y el INSERT piden conexiones adicionales y
 * la operación espera 30 s (connectionTimeout) para luego fallar.
 */
class EscrituraUnaConexionTest {

    private static final String TEST_DB_HOST = TestEnv.get("DB_HOST", "127.0.0.1");
    private static final String TEST_DB_PORT = TestEnv.get("DB_PORT", "3307");
    private static final String TEST_DB_NAME = "libaas_upn_test";
    private static final String TEST_DB_USER = TestEnv.get("DB_USER", "libaas_app");
    private static final String TEST_DB_PASSWORD = TestEnv.get("DB_PASSWORD", "");

    private static final String NOMBRE_PRODUCTO = "R-CONEX-02-Producto";
    private static final String NOMBRE_CATEGORIA = "R-CONEX-02-Cat";
    private static final String EMAIL_VENDEDOR = "r-conex-02@libaas.test";
    private static final String SLUG_TENANT = "r-conex-02-tienda";
    private static final String EMAIL_CLIENTE = "r-conex-02-cliente@libaas.test";
    private static final String DNI_CLIENTE = "99988877";
    private static final String ID_PEDIDO = "PED-RCONEX02";

    private final List<Connection> retenidas = new ArrayList<>();
    private String serieFixture;

    @BeforeEach
    void setUp() throws SQLException {
        System.setProperty("db.host", TEST_DB_HOST);
        System.setProperty("db.port", TEST_DB_PORT);
        System.setProperty("db.name", TEST_DB_NAME);
        System.setProperty("db.user", TEST_DB_USER);
        System.setProperty("db.password", TEST_DB_PASSWORD);
        ConexionBD.recargarConfiguracion();

        TenantContext.setCurrentTenantId(1);

        limpiarFixtures();
    }

    @AfterEach
    void tearDown() throws SQLException {
        liberarRetenidas();
        limpiarFixtures();
        TenantContext.clear();
        System.clearProperty("db.host");
        System.clearProperty("db.port");
        System.clearProperty("db.name");
        System.clearProperty("db.user");
        System.clearProperty("db.password");
        ConexionBD.recargarConfiguracion();
    }

    /** Criterio 1: 14 de las 15 conexiones del pool retenidas. */
    private void retenerCatorce() throws SQLException {
        for (int i = 0; i < 14; i++) {
            retenidas.add(ConexionBD.getConexion());
        }
    }

    private void liberarRetenidas() {
        for (Connection con : retenidas) {
            try { con.close(); } catch (SQLException e) { /* limpieza */ }
        }
        retenidas.clear();
    }

    private void limpiarFixtures() throws SQLException {
        try (Connection con = ConexionBD.getConexion();
             Statement st = con.createStatement()) {
            st.executeUpdate("DELETE FROM pedido_items WHERE pedido_id = '" + ID_PEDIDO + "'");
            st.executeUpdate("DELETE FROM pedidos WHERE tenant_id = 1 AND id = '" + ID_PEDIDO + "'");
            st.executeUpdate("DELETE FROM clientes WHERE tenant_id = 1 AND email = '" + EMAIL_CLIENTE + "'");
            st.executeUpdate("DELETE FROM productos WHERE tenant_id = 1 AND nombre = '" + NOMBRE_PRODUCTO + "'");
            st.executeUpdate("DELETE FROM categorias WHERE tenant_id = 1 AND nombre = '" + NOMBRE_CATEGORIA + "'");
            st.executeUpdate("DELETE FROM administradores WHERE email = '" + EMAIL_VENDEDOR + "'");
            st.executeUpdate("DELETE FROM tenants WHERE slug = '" + SLUG_TENANT + "'");
            // crearTenantConAdmin asigna la serie en series_historial: sin esta
            // limpieza cada corrida verde consume una letra (26 en total).
            if (serieFixture != null) {
                st.executeUpdate("DELETE FROM series_historial WHERE serie = '" + serieFixture + "'");
                serieFixture = null;
            }
        }
    }

    @Test
    @DisplayName("R-CONEX-02.1: 14/15 retenidas → cancelarCierre termina con una sola conexión")
    void cancelarCierreConPoolCasiAgotado() throws SQLException {
        retenerCatorce();

        assertThat(new TenantDAO().cancelarCierre(2)).isTrue();
    }

    @Test
    @DisplayName("R-CONEX-02.1: 14/15 retenidas → alta de producto termina con una sola conexión")
    void crearProductoConPoolCasiAgotado() throws SQLException {
        retenerCatorce();

        Producto p = new Producto();
        p.setTenantId(1);
        p.setNombre(NOMBRE_PRODUCTO);
        p.setDescripcion("Fixture R-CONEX-02");
        p.setPrecio(10.0);
        p.setStock(5);
        p.setCategoria(NOMBRE_CATEGORIA);

        int id = new ProductoDAO().crear(p);

        assertThat(id).as("la escritura no debe esperar ni fallar por conexiones").isGreaterThan(0);
    }

    @Test
    @DisplayName("R-CONEX-02.1: 14/15 retenidas → alta de vendedor termina con una sola conexión")
    void crearVendedorConPoolCasiAgotado() throws SQLException {
        retenerCatorce();

        Administrador v = new Administrador();
        v.setTenantId(1);
        v.setNombre("Vendedor R-CONEX-02");
        v.setEmail(EMAIL_VENDEDOR);
        v.setCodigoEmpleado("RCONEX02");

        assertThat(new AdministradorDAO().crearVendedor(v, "ClaveRConex02!")).isTrue();
    }

    @Test
    @DisplayName("R-CONEX-02.1: 14/15 retenidas → alta de librería termina con una sola conexión")
    void crearTenantConAdminConPoolCasiAgotado() throws SQLException {
        retenerCatorce();

        Tenant t = new Tenant();
        t.setSlug(SLUG_TENANT);
        t.setNombre("Tienda R-CONEX-02");
        t.setDireccion("Av. Prueba 123");
        t.setTelefono("999999999");
        t.setEmailContacto("tienda@r-conex-02.pe");
        t.setPlan("BASICO");

        Administrador a = new Administrador();
        a.setNombre("Admin R-CONEX-02");
        a.setEmail("admin@" + SLUG_TENANT + ".pe");
        a.setCodigoEmpleado("ADM-RCONEX02");

        boolean creada = new TenantDAO().crearTenantConAdmin(t, a, "ClaveRConex02!");
        serieFixture = t.getSerie();

        assertThat(creada).isTrue();
    }

    @Test
    @DisplayName("R-CONEX-02.1: 14/15 retenidas → alta de pedido termina con una sola conexión")
    void crearPedidoConPoolCasiAgotado() throws SQLException {
        retenerCatorce();

        int clienteId = insertarClienteFixture();
        int productoId = insertarProductoFixture();

        Pedido pedido = new Pedido();
        pedido.setId(ID_PEDIDO);
        pedido.setTenantId(1);
        pedido.setFecha(new java.util.Date());
        pedido.setEstado(Pedido.Estado.PENDIENTE);
        pedido.setSubtotal(10.0);
        pedido.setDescuento(0);
        pedido.setEnvio(0);
        pedido.setTotal(10.0);
        pedido.setDireccionEntrega("Av. Prueba 123");
        pedido.setMetodoPago("EFECTIVO");
        pedido.setTipoEntrega("RECOJO");

        Producto p = new Producto();
        p.setId(productoId);
        p.setNombre(NOMBRE_PRODUCTO);
        p.setPrecio(10.0);
        pedido.setItems(List.of(new Pedido.ItemPedido(p, 1)));

        assertThat(new PedidoDAO().crear(pedido, clienteId)).isTrue();
    }

    @Test
    @DisplayName("R-CONEX-02.1: 14/15 retenidas → confirmación de pedido termina con una sola conexión y sin esperas de 30 s")
    void confirmarPedidoConPoolCasiAgotado() throws SQLException {
        retenerCatorce();

        insertarPedidoFixture();

        long inicio = System.nanoTime();
        boolean confirmado = new PedidoDAO().cambiarEstado(1, ID_PEDIDO, "CONFIRMADO", null);
        long transcurridoSeg = (System.nanoTime() - inicio) / 1_000_000_000L;

        assertThat(confirmado).isTrue();
        assertThat(transcurridoSeg)
                .as("una lectura intermedia con segunda conexión esperaría 30 s (connectionTimeout)")
                .isLessThan(10L);
    }

    @Test
    @DisplayName("R-CONEX-02.2: escritura contendida con 14/15 retenidas usa una sola conexión y no espera 30 s")
    void escrituraContendidaConEscasezUsaUnaSolaConexion() throws Exception {
        retenerCatorce();

        String llave = ConexionBD.getDatabaseName() + ":tenant:2";
        try (Connection ocupante = DriverManager.getConnection(
                ConexionBD.getJdbcUrl(), TEST_DB_USER, TEST_DB_PASSWORD)) {

            // Contender: retener el GET_LOCK de la tienda desde fuera del pool.
            ejecutarGetLock(ocupante, llave);

            AtomicBoolean resultado = new AtomicBoolean(false);
            AtomicReference<Throwable> fallo = new AtomicReference<>();
            long inicio = System.nanoTime();
            Thread escritura = new Thread(() -> {
                try {
                    resultado.set(new TenantDAO().cancelarCierre(2));
                } catch (Throwable t) {
                    fallo.set(t);
                }
            });
            escritura.start();

            // Muestrear mientras vive la escritura: con el lock retenido, la
            // operación duerme en GET_LOCK con su única conexión activa; las
            // 14 retenidas duermen y jamás deben verse dos activas de la app.
            while (escritura.isAlive()) {
                try (PreparedStatement ps = ocupante.prepareStatement(
                        "SELECT COUNT(*) FROM information_schema.processlist "
                      + "WHERE USER = ? AND DB = ? AND COMMAND <> 'Sleep' AND ID <> CONNECTION_ID()")) {
                    ps.setString(1, TEST_DB_USER);
                    ps.setString(2, TEST_DB_NAME);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            assertThat(rs.getInt(1))
                                    .as("la operación no debe abrir más de una conexión activa")
                                    .isLessThanOrEqualTo(1);
                        }
                    }
                }
                if (System.nanoTime() - inicio > 2_000_000_000L) {
                    break; // liberar el lock y dejar que la escritura continúe
                }
                Thread.sleep(150);
            }

            ejecutarReleaseLock(ocupante, llave);
            // 35 s: cubre incluso el connectionTimeout completo del caso rojo
            // (una segunda conexión bloqueada 30 s) sin dejar hilos huérfanos.
            escritura.join(35_000);
            long transcurridoSeg = (System.nanoTime() - inicio) / 1_000_000_000L;

            assertThat(escritura.isAlive()).as("la escritura debe terminar").isFalse();
            assertThat(fallo.get()).isNull();
            assertThat(resultado.get())
                    .as("tras liberar el lock la escritura termina con su única conexión")
                    .isTrue();
            assertThat(transcurridoSeg)
                    .as("una segunda conexión esperaría 30 s (connectionTimeout) y fallaría")
                    .isLessThan(10L);
        }
    }

    @Test
    @DisplayName("R-CONEX-02.3: dos escrituras consecutivas no se bloquean y la tercera concurrente recibe rechazo")
    void lockLiberaEntreEscriturasConsecutivasYRechazaLaTercera() throws Exception {
        TenantDAO dao = new TenantDAO();
        assertThat(dao.cancelarCierre(2)).isTrue();
        assertThat(dao.cancelarCierre(2)).as("RELEASE_LOCK en close(): la segunda escritura no se bloquea").isTrue();

        String llave = ConexionBD.getDatabaseName() + ":tenant:2";
        try (Connection ocupante = DriverManager.getConnection(
                ConexionBD.getJdbcUrl(), TEST_DB_USER, TEST_DB_PASSWORD)) {

            ejecutarGetLock(ocupante, llave);

            AtomicReference<Throwable> rechazo = new AtomicReference<>();
            Thread tercera = new Thread(() -> {
                try (libreria.util.TenantWriteLock lock = new libreria.util.TenantWriteLock(2)) {
                    // no debe adquirirse: la tienda está ocupada
                } catch (Throwable t) {
                    rechazo.set(t);
                }
            });
            long inicio = System.nanoTime();
            tercera.start();
            tercera.join(20_000);
            long transcurridoSeg = (System.nanoTime() - inicio) / 1_000_000_000L;

            assertThat(rechazo.get())
                    .as("la tercera escritura concurrente recibe el rechazo esperado (GET_LOCK = 0)")
                    .isInstanceOf(IllegalStateException.class);
            assertThat(transcurridoSeg).as("rechazo por vencimiento del GET_LOCK, no un cuelgue").isLessThan(15L);

            ejecutarReleaseLock(ocupante, llave);
        }
    }

    // --- fixtures ---

    private int insertarClienteFixture() throws SQLException {
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(
                     "INSERT INTO clientes (tenant_id, nombres, apellidos, dni, email, telefono, direccion, password_hash) "
                   + "VALUES (1, 'Cliente', 'RConex02', ?, ?, '999999999', 'Av. Prueba 123', 'x')",
                     Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, DNI_CLIENTE);
            ps.setString(2, EMAIL_CLIENTE);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private int insertarProductoFixture() throws SQLException {
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement cat = con.prepareStatement(
                     "INSERT INTO categorias (tenant_id, nombre, icono) VALUES (1, ?, 'images/productos.png')",
                     Statement.RETURN_GENERATED_KEYS)) {
            cat.setString(1, NOMBRE_CATEGORIA);
            cat.executeUpdate();
            int categoriaId;
            try (ResultSet rs = cat.getGeneratedKeys()) {
                rs.next();
                categoriaId = rs.getInt(1);
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO productos (tenant_id, nombre, descripcion, precio, stock, categoria_id) "
                  + "VALUES (1, ?, 'Fixture', 10.0, 5, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, NOMBRE_PRODUCTO);
                ps.setInt(2, categoriaId);
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    rs.next();
                    return rs.getInt(1);
                }
            }
        }
    }

    private void insertarPedidoFixture() throws SQLException {
        int clienteId = insertarClienteFixture();
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(
                     "INSERT INTO pedidos (id, tenant_id, cliente_id, estado, subtotal, total, direccion_entrega, metodo_pago, tipo_entrega) "
                   + "VALUES (?, 1, ?, 'PENDIENTE', 10.0, 10.0, 'Av. Prueba 123', 'EFECTIVO', 'RECOJO')")) {
            ps.setString(1, ID_PEDIDO);
            ps.setInt(2, clienteId);
            ps.executeUpdate();
        }
    }

    private void ejecutarGetLock(Connection con, String llave) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("SELECT GET_LOCK(?, 0)")) {
            ps.setString(1, llave);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                assertThat(rs.getInt(1)).as("el fixture debe obtener el GET_LOCK").isEqualTo(1);
            }
        }
    }

    private void ejecutarReleaseLock(Connection con, String llave) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("SELECT RELEASE_LOCK(?)")) {
            ps.setString(1, llave);
            ps.executeQuery();
        }
    }
}

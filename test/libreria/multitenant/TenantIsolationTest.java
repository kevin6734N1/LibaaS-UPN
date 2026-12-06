package libreria.multitenant;

import libreria.dao.AdministradorDAO;
import libreria.dao.ClienteDAO;
import libreria.dao.ComprobanteDAO;
import libreria.dao.PedidoDAO;
import libreria.dao.ProductoDAO;
import libreria.models.Administrador;
import libreria.models.Cliente;
import libreria.models.Pedido;
import libreria.models.Producto;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Suite TDD de aislamiento multi-tenant para Semana 2A.
 * Valida aislamiento de cuentas de compradores, catálogo de productos,
 * pedidos, vistas y roles entre Tenant 1 (Brenda) y Tenant 2 (Manuel).
 */
class TenantIsolationTest {

    private static final String TEST_DB_HOST = TestEnv.get("DB_HOST", "127.0.0.1");
    private static final String TEST_DB_PORT = TestEnv.get("DB_PORT", "3307");
    private static final String TEST_DB_NAME = "libaas_upn_test";
    private static final String TEST_DB_USER = TestEnv.get("DB_USER", "libaas_app");
    private static final String TEST_DB_PASSWORD = TestEnv.get("DB_PASSWORD", "");

    private static final int TENANT_BRENDA = 1;
    private static final int TENANT_MANUEL = 2;

    private ClienteDAO clienteDAO;
    private ProductoDAO productoDAO;
    private PedidoDAO pedidoDAO;
    private AdministradorDAO adminDAO;

    @BeforeEach
    void setUp() throws SQLException {
        System.setProperty("db.host", TEST_DB_HOST);
        System.setProperty("db.port", TEST_DB_PORT);
        System.setProperty("db.name", TEST_DB_NAME);
        System.setProperty("db.user", TEST_DB_USER);
        System.setProperty("db.password", TEST_DB_PASSWORD);
        ConexionBD.recargarConfiguracion();

        clienteDAO = new ClienteDAO();
        productoDAO = new ProductoDAO();
        pedidoDAO = new PedidoDAO();
        adminDAO = new AdministradorDAO();

        limpiarDatosPrueba();
    }

    @AfterEach
    void tearDown() throws SQLException {
        limpiarDatosPrueba();
        System.clearProperty("db.host");
        System.clearProperty("db.port");
        System.clearProperty("db.name");
        System.clearProperty("db.user");
        System.clearProperty("db.password");
        ConexionBD.recargarConfiguracion();
    }

    private void limpiarDatosPrueba() throws SQLException {
        try (Connection con = ConexionBD.getConexion()) {
            try (PreparedStatement ps = con.prepareStatement("DELETE FROM comprobantes WHERE pedido_id LIKE 'ISO-PED-%'")) {
                ps.executeUpdate();
            }
            try (PreparedStatement ps = con.prepareStatement("DELETE FROM pedido_items WHERE pedido_id LIKE 'ISO-PED-%'")) {
                ps.executeUpdate();
            }
            try (PreparedStatement ps = con.prepareStatement("DELETE FROM pedidos WHERE id LIKE 'ISO-PED-%'")) {
                ps.executeUpdate();
            }
            try (PreparedStatement ps = con.prepareStatement("DELETE FROM clientes WHERE email LIKE '%@isomail.pe'")) {
                ps.executeUpdate();
            }
            try (PreparedStatement ps = con.prepareStatement("DELETE FROM productos WHERE nombre LIKE 'TEST-PROD-%'")) {
                ps.executeUpdate();
            }
            try (PreparedStatement ps = con.prepareStatement("DELETE FROM administradores WHERE email LIKE '%@isoempleado.pe'")) {
                ps.executeUpdate();
            }
        }
    }

    @Test
    @DisplayName("Un comprador puede registrarse en dos tiendas con el mismo correo y credenciales independientes")
    void comprador_mismoCorreo_enDosTiendas_credencialesAisladas() {
        String correoComun = "maria.garcia@isomail.pe";

        // 1. Registro en Brenda (Tenant 1) con clave 1
        Cliente cBrenda = new Cliente();
        cBrenda.setTenantId(TENANT_BRENDA);
        cBrenda.setNombres("María");
        cBrenda.setApellidos("García");
        cBrenda.setDni("71234561");
        cBrenda.setEmail(correoComun);
        cBrenda.setTelefono("987111222");
        cBrenda.setDireccion("Jr. Lima 123");
        cBrenda.setPasswordHash("ClaveBrenda123*");

        boolean regBrenda = clienteDAO.registrar(cBrenda);
        assertThat(regBrenda).as("Registro en Brenda debe ser exitoso").isTrue();

        // 2. Registro en Manuel (Tenant 2) con clave 2 y mismo correo
        Cliente cManuel = new Cliente();
        cManuel.setTenantId(TENANT_MANUEL);
        cManuel.setNombres("María");
        cManuel.setApellidos("García");
        cManuel.setDni("71234561"); // Mismo DNI en otra tienda
        cManuel.setEmail(correoComun);
        cManuel.setTelefono("987111222");
        cManuel.setDireccion("Av. Arequipa 555");
        cManuel.setPasswordHash("ClaveManuel456*");

        boolean regManuel = clienteDAO.registrar(cManuel);
        assertThat(regManuel).as("Registro en Manuel con el mismo correo debe ser exitoso").isTrue();

        // 3. Intento de registro duplicado en la MISMA tienda (Brenda) debe fallar
        Cliente cDuplicadoBrenda = new Cliente();
        cDuplicadoBrenda.setTenantId(TENANT_BRENDA);
        cDuplicadoBrenda.setNombres("Otra María");
        cDuplicadoBrenda.setApellidos("García");
        cDuplicadoBrenda.setDni("71234562");
        cDuplicadoBrenda.setEmail(correoComun);
        cDuplicadoBrenda.setTelefono("987111333");
        cDuplicadoBrenda.setDireccion("Jr. Lima 125");
        cDuplicadoBrenda.setPasswordHash("OtraClave123*");

        boolean regDupe = clienteDAO.registrar(cDuplicadoBrenda);
        assertThat(regDupe).as("Registro duplicado en la misma tienda debe ser rechazado").isFalse();

        // 4. Validar login contextual:
        // En Brenda solo ingresa con ClaveBrenda123*
        Cliente loginBrendaOk = clienteDAO.validarLogin(TENANT_BRENDA, correoComun, "ClaveBrenda123*");
        assertThat(loginBrendaOk).isNotNull();
        assertThat(loginBrendaOk.getTenantId()).isEqualTo(TENANT_BRENDA);

        Cliente loginBrendaFail = clienteDAO.validarLogin(TENANT_BRENDA, correoComun, "ClaveManuel456*");
        assertThat(loginBrendaFail).as("Clave de Manuel no debe autenticar en Brenda").isNull();

        // En Manuel solo ingresa con ClaveManuel456*
        Cliente loginManuelOk = clienteDAO.validarLogin(TENANT_MANUEL, correoComun, "ClaveManuel456*");
        assertThat(loginManuelOk).isNotNull();
        assertThat(loginManuelOk.getTenantId()).isEqualTo(TENANT_MANUEL);

        Cliente loginManuelFail = clienteDAO.validarLogin(TENANT_MANUEL, correoComun, "ClaveBrenda123*");
        assertThat(loginManuelFail).as("Clave de Brenda no debe autenticar en Manuel").isNull();
    }

    @Test
    @DisplayName("Catálogo de productos debe estar aislado por tienda")
    void catalogo_productos_aisladoPorTenant() {
        // 1. Crear producto exclusivo en Brenda
        Producto pBrenda = new Producto();
        pBrenda.setTenantId(TENANT_BRENDA);
        pBrenda.setNombre("TEST-PROD-BRENDA-LIBRO");
        pBrenda.setDescripcion("Libro exclusivo de Brenda");
        pBrenda.setPrecio(45.00);
        pBrenda.setStock(10);
        pBrenda.setCategoria("Libros");
        pBrenda.setImagen("images/productos.png");
        pBrenda.setActivo(true);
        int idBrenda = productoDAO.crear(pBrenda);
        assertThat(idBrenda).isGreaterThan(0);

        // 2. Crear producto exclusivo en Manuel
        Producto pManuel = new Producto();
        pManuel.setTenantId(TENANT_MANUEL);
        pManuel.setNombre("TEST-PROD-MANUEL-CUADERNO");
        pManuel.setDescripcion("Cuaderno exclusivo de Manuel");
        pManuel.setPrecio(15.00);
        pManuel.setStock(20);
        pManuel.setCategoria("Cuadernos");
        pManuel.setImagen("images/productos.png");
        pManuel.setActivo(true);
        int idManuel = productoDAO.crear(pManuel);
        assertThat(idManuel).isGreaterThan(0);

        // 3. Listar productos de Brenda: no debe incluir el producto de Manuel
        List<Producto> prodsBrenda = productoDAO.listarTodos(TENANT_BRENDA);
        assertThat(prodsBrenda).extracting(Producto::getNombre)
                .contains("TEST-PROD-BRENDA-LIBRO")
                .doesNotContain("TEST-PROD-MANUEL-CUADERNO");

        // 4. Listar productos de Manuel: no debe incluir el producto de Brenda
        List<Producto> prodsManuel = productoDAO.listarTodos(TENANT_MANUEL);
        assertThat(prodsManuel).extracting(Producto::getNombre)
                .contains("TEST-PROD-MANUEL-CUADERNO")
                .doesNotContain("TEST-PROD-BRENDA-LIBRO");

        // 5. Intento de acceso cruzado por ID: consultar producto de Brenda indicando tenant Manuel
        Producto crossQuery = productoDAO.buscarPorId(TENANT_MANUEL, idBrenda);
        assertThat(crossQuery).as("No se puede consultar producto de otra tienda por ID").isNull();
    }

    @Test
    @DisplayName("Roles de empleados: VENDEDOR pertenece a su tienda y tiene rol asignado")
    void empleados_roles_vendedorAisladoPorTenant() throws SQLException {
        // Crear un Vendedor en Brenda
        String emailVendedor = "vendedor.brenda@isoempleado.pe";
        String sql = "INSERT INTO administradores (nombre, email, password_hash, codigo_empleado, tenant_id, rol) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, "Vendedor Brenda");
            ps.setString(2, emailVendedor);
            ps.setString(3, PasswordUtil.hash("VendedorClave123!"));
            ps.setString(4, "VEND-001");
            ps.setInt(5, TENANT_BRENDA);
            ps.setString(6, "VENDEDOR");
            ps.executeUpdate();
        }

        Administrador vendedor = adminDAO.validarLogin(TENANT_BRENDA, emailVendedor, "VendedorClave123!", "VEND-001");
        assertThat(vendedor).isNotNull();
        assertThat(vendedor.getTenantId()).isEqualTo(TENANT_BRENDA);
        assertThat(vendedor.getRol()).isEqualTo("VENDEDOR");

        // Validar que en Manuel NO puede ingresar con las credenciales de Brenda
        Administrador intentoCross = adminDAO.validarLogin(TENANT_MANUEL, emailVendedor, "VendedorClave123!", "VEND-001");
        assertThat(intentoCross).as("Vendedor de Brenda no puede ingresar al panel de Manuel").isNull();
    }

    @Test
    @DisplayName("Pedidos y comprobantes están aislados con series y correlativos independientes por tenant")
    void pedidos_comprobantes_aisladosConSerieIndependiente() throws SQLException {
        // 1. Crear cliente en Brenda y cliente en Manuel
        Cliente c1 = new Cliente();
        c1.setTenantId(TENANT_BRENDA);
        c1.setNombres("Cliente"); c1.setApellidos("Brenda"); c1.setDni("80000001");
        c1.setEmail("cli.brenda@isomail.pe"); c1.setPasswordHash("Clave123!");
        c1.setTelefono("987000001"); c1.setDireccion("Calle Brenda 100");
        boolean reg1 = clienteDAO.registrar(c1);
        assertThat(reg1).isTrue();
        Cliente cli1 = clienteDAO.buscarPorEmail(TENANT_BRENDA, "cli.brenda@isomail.pe");
        assertThat(cli1).isNotNull();

        Cliente c2 = new Cliente();
        c2.setTenantId(TENANT_MANUEL);
        c2.setNombres("Cliente"); c2.setApellidos("Manuel"); c2.setDni("80000002");
        c2.setEmail("cli.manuel@isomail.pe"); c2.setPasswordHash("Clave456!");
        c2.setTelefono("987000002"); c2.setDireccion("Calle Manuel 200");
        boolean reg2 = clienteDAO.registrar(c2);
        assertThat(reg2).isTrue();
        Cliente cli2 = clienteDAO.buscarPorEmail(TENANT_MANUEL, "cli.manuel@isomail.pe");
        assertThat(cli2).isNotNull();

        // 2. Crear producto en Manuel y armar pedido
        Producto prodManuel = new Producto();
        prodManuel.setTenantId(TENANT_MANUEL);
        prodManuel.setNombre("TEST-PROD-MANUEL-LIBRO");
        prodManuel.setPrecio(50.00);
        prodManuel.setStock(10);
        prodManuel.setCategoria("Libros");
        int prodManuelId = productoDAO.crear(prodManuel);
        prodManuel.setId(prodManuelId);

        Pedido pedManuel = new Pedido();
        pedManuel.setId("ISO-PED-MANUEL-01");
        pedManuel.setTenantId(TENANT_MANUEL);
        pedManuel.setSubtotal(50.00);
        pedManuel.setTotal(50.00);
        pedManuel.setDireccionEntrega("Av. Manuel 123");
        pedManuel.setMetodoPago("Efectivo");
        pedManuel.setItems(List.of(new Pedido.ItemPedido(prodManuel, 1)));

        boolean creado = pedidoDAO.crear(pedManuel, cli2.getId());
        assertThat(creado).isTrue();

        // 3. Confirmar pedido en Manuel: debe generar comprobante con serie 'B001'
        boolean confirmado = pedidoDAO.cambiarEstado(TENANT_MANUEL, "ISO-PED-MANUEL-01", "CONFIRMADO", null);
        assertThat(confirmado).isTrue();

        ComprobanteDAO compDAO = new ComprobanteDAO();
        libreria.models.Comprobante compManuel = compDAO.buscarPorPedido(TENANT_MANUEL, "ISO-PED-MANUEL-01");
        assertThat(compManuel).isNotNull();
        assertThat(compManuel.getSerie()).isEqualTo("B001");
        assertThat(compManuel.getNumeroCompleto()).startsWith("B001-");

        // 4. Intentar consultar el comprobante de Manuel desde el contexto de Brenda debe retornar null
        libreria.models.Comprobante crossComp = compDAO.buscarPorPedido(TENANT_BRENDA, "ISO-PED-MANUEL-01");
        assertThat(crossComp).as("Brenda no debe tener acceso a comprobantes de Manuel").isNull();

        // 5. Intentar cancelar pedido de Manuel desde el contexto de Brenda debe fallar
        boolean cancelCross = pedidoDAO.cancelarPedidoCliente(TENANT_BRENDA, "ISO-PED-MANUEL-01", cli2.getId());
        assertThat(cancelCross).as("No se puede cancelar pedido de otra tienda").isFalse();
    }
}


package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import libreria.dao.ClienteDAO;
import libreria.dao.PedidoDAO;
import libreria.dao.ProductoDAO;
import libreria.models.Pedido;
import libreria.models.Producto;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class PedidoServletTest {

    private ProductoDAO productoDAO;
    private PedidoDAO pedidoDAO;
    private ClienteDAO clienteDAO;
    private libreria.dao.AdministradorDAO administradorDAO;
    private libreria.dao.CuponDAO cuponDAO;
    private libreria.dao.TenantDAO tenantDAO;
    private PedidoServlet servlet;

    private HttpServletRequest request;
    private HttpServletResponse response;
    private HttpSession session;
    private StringWriter responseWriter;

    @BeforeEach
    void setUp() throws IOException {
        // C3: en producción TenantFilter fija el contexto por slug antes de
        // llegar al servlet; el test lo simula (ya no hay fallback a tienda 1).
        libreria.util.TenantContext.setCurrentTenantId(1);
        productoDAO = mock(ProductoDAO.class);
        pedidoDAO = mock(PedidoDAO.class);
        clienteDAO = mock(ClienteDAO.class);
        administradorDAO = mock(libreria.dao.AdministradorDAO.class);
        cuponDAO = mock(libreria.dao.CuponDAO.class);
        tenantDAO = mock(libreria.dao.TenantDAO.class);

        libreria.models.Tenant tenantDefault = new libreria.models.Tenant();
        tenantDefault.setId(1);
        tenantDefault.setDeliveryActivo(true);
        tenantDefault.setCuponesActivos(true);
        when(tenantDAO.buscarPorId(anyInt())).thenReturn(tenantDefault);

        servlet = new PedidoServlet(productoDAO, pedidoDAO, clienteDAO, administradorDAO, cuponDAO, tenantDAO);

        request = mock(HttpServletRequest.class);
        when(request.getParameter("solicitudId")).thenReturn("test-solicitud-123");
        response = mock(HttpServletResponse.class);
        session = mock(HttpSession.class);
        responseWriter = new StringWriter();

        when(response.getWriter()).thenReturn(new PrintWriter(responseWriter));
    }

    @AfterEach
    void limpiarContextoDeTenant() {
        libreria.util.TenantContext.clear();
    }

    @Test
    @DisplayName("guardarDB sin sesión autenticada es rechazado con HTTP 401 y no crea pedido")
    void guardarDBSinSesionEsRechazado() throws ServletException, IOException {
        when(request.getParameter("accion")).thenReturn("guardarDB");
        when(request.getSession(false)).thenReturn(null); // No hay sesión

        servlet.doPost(request, response);

        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        assertThat(responseWriter.toString()).contains("\"ok\":false");
        assertThat(responseWriter.toString()).contains("iniciar sesión");
        verify(pedidoDAO, never()).crear(any(Pedido.class), anyInt());
    }

    @Test
    @DisplayName("cancelarPedido sin sesión autenticada es rechazado con HTTP 401 y no cancela")
    void cancelarPedidoSinSesionEsRechazado() throws ServletException, IOException {
        when(request.getParameter("accion")).thenReturn("cancelarPedido");
        when(request.getParameter("idPedido")).thenReturn("PED-123");
        when(request.getSession(false)).thenReturn(null); // No hay sesión

        servlet.doPost(request, response);

        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        assertThat(responseWriter.toString()).contains("\"ok\":false");
        verify(pedidoDAO, never()).cancelarPedidoCliente(anyString(), anyInt());
    }

    @Test
    @DisplayName("doGet sin sesión autenticada retorna 401 y no filtra pedidos del cliente demo")
    void doGetSinSesionRetorna401() throws ServletException, IOException {
        when(request.getSession(false)).thenReturn(null);

        servlet.doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        verify(pedidoDAO, never()).listarPorCliente(1); // No filtra pedidos de cliente demo id=1
    }

    @Test
    @DisplayName("El precio enviado por el navegador es IGNORADO y se usa el precio del servidor/BD (Authoritative Pricing)")
    void precioEsLeidoDesdeBaseDeDatosEIgnoraNavegador() throws ServletException, IOException {
        // Simular cliente autenticado en sesión
        when(request.getParameter("accion")).thenReturn("guardarDB");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("clienteEmail")).thenReturn("cliente@test.com");
        when(session.getAttribute("clienteId")).thenReturn(42);

        // Cliente manda id 5, cantidad 2, y precio manipulado 0.01
        when(request.getParameterValues("item_id")).thenReturn(new String[]{"5"});
        when(request.getParameterValues("item_qty")).thenReturn(new String[]{"2"});
        when(request.getParameterValues("item_precio")).thenReturn(new String[]{"0.01"}); // Manipulado por atacante
        when(request.getParameter("direccion")).thenReturn("Av. Principal 123");
        when(request.getParameter("pago")).thenReturn("Efectivo");

        // El producto en BD realmente cuesta S/ 25.00 y está activo
        Producto productoDB = new Producto();
        productoDB.setId(5);
        productoDB.setNombre("Libro Original");
        productoDB.setPrecio(25.00);
        productoDB.setActivo(true);
        productoDB.setStock(10);
        when(productoDAO.buscarPorId(5)).thenReturn(productoDB);

        when(pedidoDAO.crear(any(Pedido.class), eq(42))).thenReturn(true);

        servlet.doPost(request, response);

        // Capturar el pedido que se intentó guardar en BD
        ArgumentCaptor<Pedido> captor = ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoDAO).crear(captor.capture(), eq(42));

        Pedido pedidoGuardado = captor.getValue();
        assertThat(pedidoGuardado.getItems()).hasSize(1);
        Pedido.ItemPedido item = pedidoGuardado.getItems().get(0);

        // El precio unitario debe ser 25.00 (de la BD), NO 0.01 (del navegador)
        assertThat(item.getPrecioUnitario()).isCloseTo(25.00, within(0.001));
        // Subtotal = 2 * 25.00 = 50.00
        assertThat(pedidoGuardado.getSubtotal()).isCloseTo(50.00, within(0.001));
        // Como subtotal >= 40.00, envio gratis = 0
        assertThat(pedidoGuardado.getEnvio()).isCloseTo(0.00, within(0.001));
        assertThat(pedidoGuardado.getTotal()).isCloseTo(50.00, within(0.001));

        assertThat(responseWriter.toString()).contains("\"ok\":true");
    }

    @Test
    @DisplayName("Rechazar pedido si la cantidad solicitada es menor o igual a cero")
    void rechazarCantidadInvalida() throws ServletException, IOException {
        when(request.getParameter("accion")).thenReturn("guardarDB");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("clienteId")).thenReturn(42);

        when(request.getParameterValues("item_id")).thenReturn(new String[]{"5"});
        when(request.getParameterValues("item_qty")).thenReturn(new String[]{"0"}); // Cantidad inválida

        Producto productoDB = new Producto();
        productoDB.setId(5);
        productoDB.setPrecio(20.00);
        productoDB.setActivo(true);
        when(productoDAO.buscarPorId(5)).thenReturn(productoDB);

        servlet.doPost(request, response);

        assertThat(responseWriter.toString()).contains("\"ok\":false");
        assertThat(responseWriter.toString()).contains("Cantidad inválida");
        verify(pedidoDAO, never()).crear(any(Pedido.class), anyInt());
    }

    @Test
    @DisplayName("Rechazar pedido si el producto no existe o está inactivo en catálogo")
    void rechazarProductoInactivo() throws ServletException, IOException {
        when(request.getParameter("accion")).thenReturn("guardarDB");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("clienteId")).thenReturn(42);

        when(request.getParameterValues("item_id")).thenReturn(new String[]{"99"});
        when(request.getParameterValues("item_qty")).thenReturn(new String[]{"1"});

        Producto inactivo = new Producto();
        inactivo.setId(99);
        inactivo.setPrecio(20.00);
        inactivo.setActivo(false); // Inactivo
        when(productoDAO.buscarPorId(99)).thenReturn(inactivo);

        servlet.doPost(request, response);

        assertThat(responseWriter.toString()).contains("\"ok\":false");
        assertThat(responseWriter.toString()).contains("no disponible o inactivo");
        verify(pedidoDAO, never()).crear(any(Pedido.class), anyInt());
    }

    @Test
    @DisplayName("Rechazar pedido si la tienda tiene el delivery desactivado y el cliente elige delivery")
    void rechazarDeliveryDesactivado() throws ServletException, IOException {
        libreria.models.Tenant tSinDelivery = new libreria.models.Tenant();
        tSinDelivery.setId(1);
        tSinDelivery.setDeliveryActivo(false);
        when(tenantDAO.buscarPorId(anyInt())).thenReturn(tSinDelivery);

        when(request.getParameter("accion")).thenReturn("guardarDB");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("clienteId")).thenReturn(42);
        when(request.getParameterValues("item_id")).thenReturn(new String[]{"10"});
        when(request.getParameterValues("item_qty")).thenReturn(new String[]{"1"});
        when(request.getParameter("tipoEntrega")).thenReturn("DELIVERY");
        when(request.getParameter("direccion")).thenReturn("Av. Los Pinos 123");

        Producto p = new Producto();
        p.setId(10);
        p.setPrecio(50.0);
        p.setActivo(true);
        when(productoDAO.buscarPorId(10)).thenReturn(p);

        servlet.doPost(request, response);

        assertThat(responseWriter.toString()).contains("\"ok\":false");
        assertThat(responseWriter.toString()).contains("delivery no está habilitado");
        verify(pedidoDAO, never()).crear(any(), anyInt());
    }

    @Test
    @DisplayName("Rechazar pedido si la modalidad delivery no tiene dirección")
    void rechazarDeliverySinDireccion() throws ServletException, IOException {
        when(request.getParameter("accion")).thenReturn("guardarDB");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("clienteId")).thenReturn(42);
        when(request.getParameterValues("item_id")).thenReturn(new String[]{"10"});
        when(request.getParameterValues("item_qty")).thenReturn(new String[]{"1"});
        when(request.getParameter("tipoEntrega")).thenReturn("DELIVERY");
        when(request.getParameter("direccion")).thenReturn("   ");

        Producto p = new Producto();
        p.setId(10);
        p.setPrecio(50.0);
        p.setActivo(true);
        when(productoDAO.buscarPorId(10)).thenReturn(p);

        servlet.doPost(request, response);

        assertThat(responseWriter.toString()).contains("\"ok\":false");
        assertThat(responseWriter.toString()).contains("requiere una dirección");
        verify(pedidoDAO, never()).crear(any(), anyInt());
    }

    @Test
    @DisplayName("Aplicar cupón con éxito y verificar que subtotal >= 40 conserva envío gratis tras el cupón (Total S/ 35)")
    void aplicarCuponYPreservarEnvioGratis() throws ServletException, IOException {
        when(request.getParameter("accion")).thenReturn("guardarDB");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("clienteId")).thenReturn(42);
        when(request.getParameterValues("item_id")).thenReturn(new String[]{"10"});
        when(request.getParameterValues("item_qty")).thenReturn(new String[]{"1"});
        when(request.getParameter("tipoEntrega")).thenReturn("DELIVERY");
        when(request.getParameter("direccion")).thenReturn("Av. Las Flores 789");
        when(request.getParameter("codigoPromo")).thenReturn("PROMO10");

        Producto p = new Producto();
        p.setId(10);
        p.setPrecio(45.00); // Subtotal >= 40
        p.setActivo(true);
        when(productoDAO.buscarPorId(10)).thenReturn(p);

        libreria.models.Cupon cupon = new libreria.models.Cupon(1, "PROMO10", "MONTO_FIJO", 10.0, true, null);
        when(cuponDAO.buscarPorCodigo(anyInt(), eq("PROMO10"))).thenReturn(cupon);
        when(cuponDAO.haSidoUsadoPorCliente(anyInt(), eq("PROMO10"), eq(42))).thenReturn(false);
        when(pedidoDAO.crear(any(Pedido.class), eq(42))).thenReturn(true);

        servlet.doPost(request, response);

        ArgumentCaptor<Pedido> captor = ArgumentCaptor.forClass(Pedido.class);
        verify(pedidoDAO).crear(captor.capture(), eq(42));
        Pedido guardado = captor.getValue();

        assertThat(guardado.getSubtotal()).isCloseTo(45.00, within(0.001));
        assertThat(guardado.getDescuento()).isCloseTo(10.00, within(0.001));
        assertThat(guardado.getEnvio()).isCloseTo(0.00, within(0.001)); // Envío gratis evaluado sobre 45 >= 40
        assertThat(guardado.getTotal()).isCloseTo(35.00, within(0.001));
        assertThat(guardado.getCodigoPromo()).isEqualTo("PROMO10");
        assertThat(guardado.getTipoEntrega()).isEqualTo("DELIVERY");
        assertThat(responseWriter.toString()).contains("\"ok\":true");
    }

    @Test
    @DisplayName("Rechazar cupón si el cliente ya lo utilizó en una compra previa")
    void rechazarCuponYaUsadoPorCliente() throws ServletException, IOException {
        when(request.getParameter("accion")).thenReturn("guardarDB");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("clienteId")).thenReturn(42);
        when(request.getParameterValues("item_id")).thenReturn(new String[]{"10"});
        when(request.getParameterValues("item_qty")).thenReturn(new String[]{"1"});
        when(request.getParameter("tipoEntrega")).thenReturn("RECOJO");
        when(request.getParameter("codigoPromo")).thenReturn("USADITO");

        Producto p = new Producto();
        p.setId(10);
        p.setPrecio(30.00);
        p.setActivo(true);
        when(productoDAO.buscarPorId(10)).thenReturn(p);

        libreria.models.Cupon cupon = new libreria.models.Cupon(1, "USADITO", "MONTO_FIJO", 5.0, true, null);
        when(cuponDAO.buscarPorCodigo(anyInt(), eq("USADITO"))).thenReturn(cupon);
        when(pedidoDAO.crear(any(Pedido.class), eq(42))).thenThrow(new IllegalStateException("El cupón ya ha sido utilizado por este cliente"));

        servlet.doPost(request, response);

        assertThat(responseWriter.toString()).contains("\"ok\":false");
        assertThat(responseWriter.toString()).contains("ya ha sido utilizado");
        verify(pedidoDAO).crear(any(), eq(42));
    }

    @Test
    @DisplayName("doGet con sesión de cliente retorna lista de pedidos con campos de Semana 3A en JSON")
    void doGetRetornaPedidosConCamposSemana3A() throws ServletException, IOException {
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("clienteId")).thenReturn(42);
        when(session.getAttribute("tenant_id")).thenReturn(1);

        java.util.Map<String, Object> pedidoMock = new java.util.LinkedHashMap<>();
        pedidoMock.put("id", "PED-2026-TEST");
        pedidoMock.put("fecha", new java.util.Date());
        pedidoMock.put("estado", "CONFIRMADO");
        pedidoMock.put("direccion", "Recojo en tienda");
        pedidoMock.put("pago", "Yape");
        pedidoMock.put("subtotal", 50.0);
        pedidoMock.put("descuento", 10.0);
        pedidoMock.put("envio", 0.0);
        pedidoMock.put("total", 40.0);
        pedidoMock.put("tipoEntrega", "recojo");
        pedidoMock.put("codigoPromo", "DESCUENTO10");
        pedidoMock.put("descuentoPromo", 10.0);
        pedidoMock.put("comprobante", "A001-000005");
        pedidoMock.put("items", java.util.List.of());

        when(pedidoDAO.listarPorCliente(1, 42)).thenReturn(java.util.List.of(pedidoMock));

        servlet.doGet(request, response);

        String json = responseWriter.toString();
        assertThat(json).contains("\"id\":\"PED-2026-TEST\"");
        assertThat(json).contains("\"tipoEntrega\":\"recojo\"");
        assertThat(json).contains("\"codigoPromo\":\"DESCUENTO10\"");
        assertThat(json).contains("\"descuentoPromo\":10.0");
        assertThat(json).contains("\"comprobante\":\"A001-000005\"");
    }

    @Test
    @DisplayName("Cambiar estado conserva la pagina actual")
    void cambiarEstadoConservaPagina() throws Exception {

        when(request.getParameter("accion"))
            .thenReturn("cambiarEstado");

        when(request.getParameter("idPedido"))
            .thenReturn("PED-123");

        when(request.getParameter("estado"))
            .thenReturn("CONFIRMADO");

        when(request.getParameter("pagina"))
            .thenReturn("3");

        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("rol")).thenReturn("ADMIN");
        when(session.getAttribute("adminId")).thenReturn(10);

        when(pedidoDAO.cambiarEstado(
            anyInt(), eq("PED-123"), eq("CONFIRMADO"), eq(10)
        )).thenReturn(true);

        servlet.doPost(request, response);

        verify(response).sendRedirect(
            "admin-pedidos.jsp?pagina=3"
        );
    }

    @Test
    @DisplayName("Cambiar estado con pagina invalida retorna a la primera")
    void cambiarEstadoPaginaInvalida() throws Exception {

        when(request.getParameter("accion"))
            .thenReturn("cambiarEstado");

        when(request.getParameter("idPedido"))
            .thenReturn("PED-123");

        when(request.getParameter("estado"))
            .thenReturn("CONFIRMADO");

        when(request.getParameter("pagina"))
            .thenReturn("abc");

        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("rol")).thenReturn("ADMIN");
        when(session.getAttribute("adminId")).thenReturn(10);

        when(pedidoDAO.cambiarEstado(
            anyInt(), eq("PED-123"), eq("CONFIRMADO"), eq(10)
        )).thenReturn(true);

        servlet.doPost(request, response);

        verify(response).sendRedirect("admin-pedidos.jsp");
    }

    @Test
    @DisplayName("Cambio de estado rechazado no redirecciona")
    void cambiarEstadoRechazadoNoRedirecciona() throws Exception {

        when(request.getParameter("accion"))
            .thenReturn("cambiarEstado");

        when(request.getParameter("idPedido"))
            .thenReturn("PED-123");

        when(request.getParameter("estado"))
            .thenReturn("CONFIRMADO");

        when(request.getParameter("pagina"))
            .thenReturn("2");

        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("rol")).thenReturn("ADMIN");
        when(session.getAttribute("adminId")).thenReturn(10);

        when(pedidoDAO.cambiarEstado(
            anyInt(), eq("PED-123"), eq("CONFIRMADO"), eq(10)
        )).thenReturn(false);

        servlet.doPost(request, response);

        verify(response).sendError(
            eq(HttpServletResponse.SC_CONFLICT),
            anyString()
        );

        verify(response, never()).sendRedirect(anyString());
    }
}

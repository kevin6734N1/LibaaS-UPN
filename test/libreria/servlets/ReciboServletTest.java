package libreria.servlets;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import libreria.dao.ComprobanteDAO;
import libreria.dao.PedidoDAO;
import libreria.dao.TenantDAO;
import libreria.models.Comprobante;
import libreria.models.Pedido;
import libreria.models.Tenant;
import libreria.util.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("Pruebas Unitarias - ReciboServlet y Descarga Segura de PDF (TDD)")
class ReciboServletTest {

    @Mock private HttpServletRequest request;
    @Mock private HttpServletResponse response;
    @Mock private HttpSession session;
    @Mock private PedidoDAO pedidoDAO;
    @Mock private ComprobanteDAO comprobanteDAO;
    @Mock private TenantDAO tenantDAO;

    private ByteArrayOutputStream responseBytes;
    private AutoCloseable mocks;
    private ReciboServlet servlet;

    @BeforeEach
    void setUp() throws Exception {
        mocks = MockitoAnnotations.openMocks(this);
        responseBytes = new ByteArrayOutputStream();

        ServletOutputStream sos = new ServletOutputStream() {
            @Override public boolean isReady() { return true; }
            @Override public void setWriteListener(WriteListener writeListener) {}
            @Override public void write(int b) { responseBytes.write(b); }
        };
        when(response.getOutputStream()).thenReturn(sos);
        when(response.getWriter()).thenReturn(new java.io.PrintWriter(new java.io.StringWriter()));
        when(request.getSession(false)).thenReturn(session);

        TenantContext.setCurrentTenantId(1);
        servlet = new ReciboServlet(pedidoDAO, comprobanteDAO, tenantDAO);
    }

    @AfterEach
    void tearDown() throws Exception {
        TenantContext.clear();
        if (mocks != null) {
            mocks.close();
        }
    }

    @Test
    @DisplayName("Descarga sin sesión debe retornar HTTP 401 Unauthorized")
    void testDescargaSinSesion() throws Exception {
        when(request.getSession(false)).thenReturn(null);
        when(request.getParameter("idPedido")).thenReturn("PED-001");

        servlet.doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
    }

    @Test
    @DisplayName("Descarga de pedido en estado PENDIENTE debe ser rechazada (solo confirmados tienen recibo)")
    void testDescargaPedidoPendienteRechazada() throws Exception {
        when(session.getAttribute("clienteId")).thenReturn(5);
        when(request.getParameter("idPedido")).thenReturn("PED-PENDIENTE");

        Pedido pedido = new Pedido();
        pedido.setId("PED-PENDIENTE");
        pedido.setTenantId(1);
        pedido.setEstado(Pedido.Estado.PENDIENTE);
        when(pedidoDAO.buscarPorId(1, "PED-PENDIENTE")).thenReturn(pedido);
        when(pedidoDAO.obtenerClienteId(1, "PED-PENDIENTE")).thenReturn(5);

        servlet.doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_BAD_REQUEST);
    }

    @Test
    @DisplayName("Cliente no puede descargar recibo de otro comprador (403 Forbidden)")
    void testClienteNoPuedeDescargarReciboAjeno() throws Exception {
        when(session.getAttribute("clienteId")).thenReturn(10); // Cliente 10
        when(request.getParameter("idPedido")).thenReturn("PED-AJENO");

        Pedido pedido = new Pedido();
        pedido.setId("PED-AJENO");
        pedido.setTenantId(1);
        pedido.setEstado(Pedido.Estado.CONFIRMADO);
        when(pedidoDAO.buscarPorId(1, "PED-AJENO")).thenReturn(pedido);
        when(pedidoDAO.obtenerClienteId(1, "PED-AJENO")).thenReturn(99); // Dueño es cliente 99

        servlet.doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
    }

    @Test
    @DisplayName("Cliente puede descargar su propio recibo confirmado generando PDF con encabezados correctos")
    void testClienteDescargaPropioReciboExito() throws Exception {
        when(session.getAttribute("clienteId")).thenReturn(5);
        when(request.getParameter("idPedido")).thenReturn("PED-CONF");

        Tenant tenant = new Tenant(1, "brenda", "Librería Brenda", "A001");
        when(tenantDAO.buscarPorId(1)).thenReturn(tenant);

        Pedido pedido = new Pedido();
        pedido.setId("PED-CONF");
        pedido.setTenantId(1);
        pedido.setEstado(Pedido.Estado.CONFIRMADO);
        pedido.setItems(new ArrayList<>());
        pedido.setSubtotal(50.0);
        pedido.setEnvio(0.0);
        pedido.setTotal(50.0);
        when(pedidoDAO.buscarPorId(1, "PED-CONF")).thenReturn(pedido);
        when(pedidoDAO.obtenerClienteId(1, "PED-CONF")).thenReturn(5);

        Comprobante comp = new Comprobante();
        comp.setId(1);
        comp.setTenantId(1);
        comp.setPedidoId("PED-CONF");
        comp.setSerie("A001");
        comp.setCorrelativo(1);
        comp.setMonto(50.0);
        when(comprobanteDAO.buscarPorPedido(1, "PED-CONF")).thenReturn(comp);

        servlet.doGet(request, response);

        verify(response).setContentType("application/pdf");
        verify(response).setHeader(eq("Content-Disposition"), contains("recibo_A001-000001.pdf"));
        assertTrue(responseBytes.size() > 0, "El PDF generado debe contener bytes");
    }

    @ParameterizedTest
    @EnumSource(value = Pedido.Estado.class, names = {"PENDIENTE", "CANCELADO"})
    void noRevelaElEstadoDePedidosAjenos(Pedido.Estado estado) throws Exception {
        when(session.getAttribute("clienteId")).thenReturn(10);
        when(request.getParameter("idPedido")).thenReturn("PED-AJENO");
        Pedido pedido = new Pedido();
        pedido.setId("PED-AJENO");
        pedido.setTenantId(1);
        pedido.setEstado(estado);
        when(pedidoDAO.buscarPorId(1, "PED-AJENO")).thenReturn(pedido);
        when(pedidoDAO.obtenerClienteId(1, "PED-AJENO")).thenReturn(99);

        servlet.doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(response, never()).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        verifyNoInteractions(comprobanteDAO, tenantDAO);
        assertEquals(0, responseBytes.size());
    }

    @Test
    @DisplayName("Admin de la tienda puede descargar recibos de cualquier comprador de su tenant")
    void testAdminDescargaCualquierReciboDeSuTienda() throws Exception {
        when(session.getAttribute("rol")).thenReturn("ADMIN");
        when(session.getAttribute("tenant_id")).thenReturn(1);
        when(request.getParameter("idPedido")).thenReturn("PED-OTRO");

        Tenant tenant = new Tenant(1, "brenda", "Librería Brenda", "A001");
        when(tenantDAO.buscarPorId(1)).thenReturn(tenant);

        Pedido pedido = new Pedido();
        pedido.setId("PED-OTRO");
        pedido.setTenantId(1);
        pedido.setEstado(Pedido.Estado.CONFIRMADO);
        pedido.setItems(new ArrayList<>());
        when(pedidoDAO.buscarPorId(1, "PED-OTRO")).thenReturn(pedido);
        when(pedidoDAO.obtenerClienteId(1, "PED-OTRO")).thenReturn(999);

        Comprobante comp = new Comprobante();
        comp.setSerie("A001");
        comp.setCorrelativo(2);
        when(comprobanteDAO.buscarPorPedido(1, "PED-OTRO")).thenReturn(comp);

        servlet.doGet(request, response);

        verify(response).setContentType("application/pdf");
        assertTrue(responseBytes.size() > 0);
    }
}

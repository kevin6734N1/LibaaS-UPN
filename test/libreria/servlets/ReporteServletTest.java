package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import libreria.dao.PedidoDAO;
import libreria.dao.SoporteDAO;
import libreria.dao.TenantDAO;
import libreria.models.PermisoSoporte;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@DisplayName("Pruebas Unitarias - ReporteServlet (TDD Semana 3B)")
class ReporteServletTest {
    @Test
    void periodoInvalidoNoRompeElJsonGlobalNiConsultaLaBase() throws Exception {
        when(session.getAttribute("rol")).thenReturn("SUPERADMIN");
        when(request.getParameter("accion")).thenReturn("global");
        when(request.getParameter("periodo")).thenReturn("mes\"\n");

        servlet.doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        assertThat(responseWriter.toString()).contains("\"ok\":false", "Período inválido");
        verifyNoInteractions(pedidoDAO, tenantDAO, soporteDAO);
    }

    @Test
    void normalizaElPeriodoAntesDeCalcularYDevolverElReporte() throws Exception {
        when(session.getAttribute("rol")).thenReturn("SUPERADMIN");
        when(request.getParameter("accion")).thenReturn("global");
        when(request.getParameter("periodo")).thenReturn(" MES ");

        servlet.doGet(request, response);

        assertThat(responseWriter.toString()).contains("\"periodo\":\"mes\"");
        verify(response, never()).setStatus(HttpServletResponse.SC_BAD_REQUEST);
    }

    @Test
    void escapaCaracteresDeControlEnNombresDelReporte() throws Exception {
        String nombre = "Producto\"\\\n\r\t\b\f" + (char) 1;
        when(pedidoDAO.topProductos(1, 5)).thenReturn(List.of(Map.of(
                "nombre", nombre, "unidades", 1, "ingresos", 12.5)));
        when(pedidoDAO.topClientes(1, 5)).thenReturn(List.of(Map.of(
                "nombre", nombre, "pedidos", 1, "total", 12.5)));
        when(pedidoDAO.ventasPorCategoria(1)).thenReturn(List.of(Map.of(
                "categoria", nombre, "ingresos", 12.5)));

        servlet.doGet(request, response);

        assertThat(responseWriter.toString())
                .contains("Producto\\\"\\\\\\n\\r\\t\\b\\f\\u0001")
                .doesNotContain("\n", "\r", "\t", "\b", "\f", String.valueOf((char) 1));
    }

    @Test
    void rankingUsaElImporteRealDelDao() throws Exception {
        when(pedidoDAO.topClientes(1,5)).thenReturn(List.of(Map.of("nombre","Cliente", "pedidos",1, "total",37.5)));
        servlet.doGet(request,response);
        assertThat(responseWriter.toString()).contains("\"gastado\":37.5");
    }

    @Test
    void compradorNoPuedeConsultarReportesPrivados() throws Exception {
        when(session.getAttribute("rol")).thenReturn("cliente");
        servlet.doGet(request, response);
        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verifyNoInteractions(pedidoDAO);
    }

    @Test
    void usaLaTiendaDeLaSesionDelLogin() throws Exception {
        when(session.getAttribute("tenant_id")).thenReturn(2);
        when(session.getAttribute("adminTenantId")).thenReturn(null);
        servlet.doGet(request, response);
        verify(pedidoDAO).obtenerStats(eq(2), any());
        verify(pedidoDAO, never()).obtenerStats(eq(1), any());
    }

    private PedidoDAO pedidoDAO;
    private TenantDAO tenantDAO;
    private SoporteDAO soporteDAO;
    private ReporteServlet servlet;

    private HttpServletRequest request;
    private HttpServletResponse response;
    private HttpSession session;
    private StringWriter responseWriter;

    @BeforeEach
    void setUp() throws IOException {
        pedidoDAO = mock(PedidoDAO.class);
        tenantDAO = mock(TenantDAO.class);
        soporteDAO = mock(SoporteDAO.class);

        servlet = new ReporteServlet(pedidoDAO, tenantDAO, soporteDAO);

        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        session = mock(HttpSession.class);
        responseWriter = new StringWriter();

        when(response.getWriter()).thenReturn(new PrintWriter(responseWriter));
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute("rol")).thenReturn("ADMIN");
        when(session.getAttribute("tenant_id")).thenReturn(1);
    }

    @Test
    @DisplayName("doGet sin sesión es rechazado con HTTP 401")
    void doGetSinSesionEsRechazado() throws ServletException, IOException {
        when(request.getSession(false)).thenReturn(null);

        servlet.doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        assertThat(responseWriter.toString()).contains("\"ok\":false");
    }

    @Test
    @DisplayName("doGet con rol VENDEDOR es rechazado con HTTP 403 Forbidden")
    void doGetVendedorEsRechazado() throws ServletException, IOException {
        when(session.getAttribute("rol")).thenReturn("VENDEDOR");

        servlet.doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        assertThat(responseWriter.toString()).contains("\"ok\":false");
    }

    @Test
    @DisplayName("doGet como ADMIN retorna JSON con reporte de tienda")
    void doGetAdminRetornaReporteTienda() throws ServletException, IOException {
        when(request.getParameter("periodo")).thenReturn("mes");

        Map<String, Object> stats = new HashMap<>();
        stats.put("pedidos", 12);
        stats.put("ingresos", 1540.50);
        stats.put("ticket", 128.38);

        when(pedidoDAO.obtenerStats(eq(1), any())).thenReturn(stats);
        when(pedidoDAO.ventasPorDia(eq(1), any())).thenReturn(List.of(Map.of("dia", "2026-10-01", "total", 350.0)));
        when(pedidoDAO.pedidosPorEstado(eq(1))).thenReturn(List.of(Map.of("estado", "CONFIRMADO", "cantidad", 12)));
        when(pedidoDAO.ventasPorCategoria(eq(1))).thenReturn(List.of());
        when(pedidoDAO.topProductos(eq(1), anyInt())).thenReturn(List.of());
        when(pedidoDAO.topClientes(eq(1), anyInt())).thenReturn(List.of());
        when(pedidoDAO.clientesNuevosPorMes(eq(1))).thenReturn(List.of());

        servlet.doGet(request, response);

        String json = responseWriter.toString();
        assertThat(json).contains("\"stats\"");
        assertThat(json).contains("\"ventasPorDia\"");
        assertThat(json).contains("\"pedidosPorEstado\"");
    }

    @Test
    @DisplayName("doGet como SUPERADMIN con accion=global retorna agregados sin desglose ni datos privados")
    void doGetSuperAdminAgregadosSinDesglose() throws ServletException, IOException {
        when(session.getAttribute("rol")).thenReturn("SUPERADMIN");
        when(request.getParameter("accion")).thenReturn("global");

        when(pedidoDAO.obtenerIngresosGlobales(any(), any())).thenReturn(25400.00);
        when(pedidoDAO.contarVentasConfirmadasGlobales(any(), any())).thenReturn(180);
        when(pedidoDAO.contarCuentasClientesActivasGlobales()).thenReturn(95);

        servlet.doGet(request, response);

        String json = responseWriter.toString();
        assertThat(json).contains("\"ok\":true");
        assertThat(json).contains("\"ingresosPorVentas\":25400.0");
        assertThat(json).contains("\"totalVentasConfirmadas\":180");
        assertThat(json).contains("\"cuentasClientesActivas\":95");
        // Asegurar que no hay nombres de tiendas ni datos de clientes
        assertThat(json).doesNotContain("\"tiendas\"");
        assertThat(json).doesNotContain("\"clientes\"");
        assertThat(json).doesNotContain("\"email\"");
    }

    @Test
    @DisplayName("doGet como SUPERADMIN consultando tienda específica sin permiso de soporte es rechazado con HTTP 403")
    void doGetSuperAdminTiendaEspecificaSinSoporteEsRechazado() throws ServletException, IOException {
        when(session.getAttribute("rol")).thenReturn("SUPERADMIN");
        when(session.getAttribute("adminId")).thenReturn(99);
        when(request.getParameter("tenant_id")).thenReturn("2"); // Intenta ver tienda 2
        when(request.getParameter("accion")).thenReturn("tienda");

        when(soporteDAO.obtenerPermisoActivo(2, 99)).thenReturn(null); // Sin permiso activo

        servlet.doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        assertThat(responseWriter.toString()).contains("\"ok\":false");
        assertThat(responseWriter.toString()).contains("soporte técnico");
    }

    @Test
    @DisplayName("doGet como SUPERADMIN consultando tienda específica CON permiso de soporte activo es permitido y auditado")
    void doGetSuperAdminTiendaEspecificaConSoporteEsPermitido() throws ServletException, IOException {
        when(session.getAttribute("rol")).thenReturn("SUPERADMIN");
        when(session.getAttribute("adminId")).thenReturn(99);
        when(request.getParameter("tenant_id")).thenReturn("2");
        when(request.getParameter("periodo")).thenReturn("mes");

        PermisoSoporte permiso = new PermisoSoporte(2, 99, new Date(), new Date(System.currentTimeMillis() + 3600000), "DIAGNOSTICO_LECTURA", "Revisión");
        permiso.setId(5);
        when(soporteDAO.obtenerPermisoActivo(2, 99)).thenReturn(permiso);

        when(pedidoDAO.obtenerStats(eq(2), any())).thenReturn(Map.of("pedidos", 5, "ingresos", 500.0, "ticket", 100.0));
        when(pedidoDAO.ventasPorDia(eq(2), any())).thenReturn(List.of());
        when(pedidoDAO.pedidosPorEstado(eq(2))).thenReturn(List.of());
        when(pedidoDAO.ventasPorCategoria(eq(2))).thenReturn(List.of());
        when(pedidoDAO.topProductos(eq(2), anyInt())).thenReturn(List.of());
        when(pedidoDAO.topClientes(eq(2), anyInt())).thenReturn(List.of());
        when(pedidoDAO.clientesNuevosPorMes(eq(2))).thenReturn(List.of());

        servlet.doGet(request, response);

        verify(soporteDAO).registrarAuditoria(eq(5), eq(2), eq(99), eq("CONSULTAR_REPORTES_TIENDA"), any());
        String json = responseWriter.toString();
        assertThat(json).contains("\"stats\"");
    }
}

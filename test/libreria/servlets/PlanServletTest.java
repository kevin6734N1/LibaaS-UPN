package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import libreria.dao.TenantDAO;
import libreria.models.Tenant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Calendar;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@DisplayName("Pruebas Unitarias - PlanServlet (TDD Semana 3B)")
class PlanServletTest {

    private TenantDAO tenantDAO;
    private PlanServlet servlet;
    private HttpServletRequest request;
    private HttpServletResponse response;
    private HttpSession session;
    private StringWriter responseWriter;

    @BeforeEach
    void setUp() throws IOException {
        tenantDAO = mock(TenantDAO.class);
        servlet = new PlanServlet(tenantDAO);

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
    @DisplayName("doGet sin sesión administrativa es rechazado con HTTP 401")
    void doGetSinSesionEsRechazado() throws ServletException, IOException {
        when(request.getSession(false)).thenReturn(null);

        servlet.doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        assertThat(responseWriter.toString()).contains("\"ok\":false");
    }

    @Test
    @DisplayName("doGet con rol VENDEDOR es rechazado con HTTP 403 Forbidden")
    void doGetVendedorEsRechazadoCon403() throws ServletException, IOException {
        when(session.getAttribute("rol")).thenReturn("VENDEDOR");

        servlet.doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        assertThat(responseWriter.toString()).contains("\"ok\":false");
    }

    @Test
    @DisplayName("doGet como ADMIN retorna estado completo de suscripción, plan y cupos")
    void doGetAdminRetornaEstadoPlan() throws ServletException, IOException {
        Tenant tenant = new Tenant(1, "brenda", "Librería Brenda", "A001");
        tenant.setPlan("PLUS");

        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_MONTH, 15);
        tenant.setFechaVencimientoPlan(cal.getTime());
        tenant.setEstadoSuscripcion("VIGENTE");

        when(tenantDAO.buscarPorId(1)).thenReturn(tenant);
        when(tenantDAO.contarProductosActivos(1)).thenReturn(32);
        when(tenantDAO.contarVendedoresActivos(1)).thenReturn(3);

        servlet.doGet(request, response);

        String json = responseWriter.toString();
        assertThat(json).contains("\"plan\":\"PLUS\"");
        assertThat(json).contains("\"precioMensual\":25.0");
        assertThat(json).contains("\"productosActivos\":32");
        assertThat(json).contains("\"maxProductos\":50");
        assertThat(json).contains("\"vendedoresActivos\":3");
        assertThat(json).contains("\"maxVendedores\":5");
        assertThat(json).contains("\"isPlanVencido\":false");
        assertThat(json).contains("\"isCierreProgramado\":false");
    }

    @Test
    @DisplayName("Cambiar plan con éxito cuando el cupo actual no excede el nuevo plan")
    void cambiarPlanValido() throws ServletException, IOException {
        when(request.getParameter("accion")).thenReturn("cambiarPlan");
        when(request.getParameter("nuevoPlan")).thenReturn("PLUS");

        Tenant tenant = new Tenant(1, "brenda", "Librería Brenda", "A001");
        tenant.setPlan("BASICO");
        when(tenantDAO.buscarPorId(1)).thenReturn(tenant);
        when(tenantDAO.contarProductosActivos(1)).thenReturn(20);
        when(tenantDAO.contarVendedoresActivos(1)).thenReturn(1);
        when(tenantDAO.actualizarPlan(1, "PLUS")).thenReturn(true);

        servlet.doPost(request, response);

        verify(tenantDAO).actualizarPlan(1, "PLUS");
        assertThat(responseWriter.toString()).contains("\"ok\":true");
        assertThat(responseWriter.toString()).contains("\"plan\":\"PLUS\"");
    }

    @Test
    @DisplayName("Downgrade de plan es rechazado con HTTP 409 Conflict si los productos activos exceden el cupo")
    void downgradeRechazadoPorExcesoProductos() throws ServletException, IOException {
        when(request.getParameter("accion")).thenReturn("cambiarPlan");
        when(request.getParameter("nuevoPlan")).thenReturn("BASICO"); // máx 25

        Tenant tenant = new Tenant(1, "brenda", "Librería Brenda", "A001");
        tenant.setPlan("PLUS");
        when(tenantDAO.buscarPorId(1)).thenReturn(tenant);
        when(tenantDAO.contarProductosActivos(1)).thenReturn(35); // Excede 25
        when(tenantDAO.contarVendedoresActivos(1)).thenReturn(1);

        servlet.doPost(request, response);

        verify(response).setStatus(HttpServletResponse.SC_CONFLICT);
        verify(tenantDAO, never()).actualizarPlan(eq(1), any());
        assertThat(responseWriter.toString()).contains("\"ok\":false");
        assertThat(responseWriter.toString()).contains("35 productos activos");
        assertThat(responseWriter.toString()).contains("máximo permitido: 25");
        assertThat(responseWriter.toString()).contains("desactiva 10");
    }

    @Test
    @DisplayName("Renovar suscripción extiende 30 días y limpia cualquier cierre programado")
    void renovarSuscripcionExito() throws ServletException, IOException {
        when(request.getParameter("accion")).thenReturn("renovar");

        Tenant tenant = new Tenant(1, "brenda", "Librería Brenda", "A001");
        tenant.setPlan("MAX");
        tenant.setFechaVencimientoPlan(new Date());
        when(tenantDAO.buscarPorId(1)).thenReturn(tenant);
        when(tenantDAO.renovarPlan(eq(1), any(Date.class))).thenReturn(true);

        servlet.doPost(request, response);

        verify(tenantDAO).renovarPlan(eq(1), any(Date.class));
        assertThat(responseWriter.toString()).contains("\"ok\":true");
        assertThat(responseWriter.toString()).contains("renovada con éxito");
    }

    @Test
    @DisplayName("Rechazar renovación en plan vencido programa el cierre definitivo en 7 días")
    void rechazarRenovacionProgramaCierreASieteDias() throws ServletException, IOException {
        when(request.getParameter("accion")).thenReturn("rechazarRenovacion");

        Tenant tenant = new Tenant(1, "brenda", "Librería Brenda", "A001");
        tenant.setPlan("BASICO");
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_MONTH, -2);
        tenant.setFechaVencimientoPlan(cal.getTime()); // Vencido
        tenant.setEstadoSuscripcion("VENCIDA");

        when(tenantDAO.buscarPorId(1)).thenReturn(tenant);
        when(tenantDAO.programarCierre(eq(1), any(Date.class))).thenReturn(true);

        servlet.doPost(request, response);

        verify(tenantDAO).programarCierre(eq(1), any(Date.class));
        assertThat(responseWriter.toString()).contains("\"ok\":true");
        assertThat(responseWriter.toString()).contains("cierre programado");
        assertThat(responseWriter.toString()).contains("7 días");
    }
}

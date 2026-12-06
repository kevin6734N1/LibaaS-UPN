package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import libreria.dao.SoporteDAO;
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

@DisplayName("Pruebas Unitarias - SoporteServlet (TDD Semana 3B)")
class SoporteServletTest {

    private SoporteDAO soporteDAO;
    private SoporteServlet servlet;
    private HttpServletRequest request;
    private HttpServletResponse response;
    private HttpSession session;
    private StringWriter responseWriter;

    @BeforeEach
    void setUp() throws IOException {
        soporteDAO = mock(SoporteDAO.class);
        servlet = new SoporteServlet(soporteDAO);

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
    @DisplayName("doGet con rol VENDEDOR es rechazado con HTTP 403")
    void doGetVendedorEsRechazado() throws ServletException, IOException {
        when(session.getAttribute("rol")).thenReturn("VENDEDOR");

        servlet.doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        assertThat(responseWriter.toString()).contains("\"ok\":false");
    }

    @Test
    @DisplayName("doGet como ADMIN retorna estado de soporte, SuperAdmins disponibles e historial")
    void doGetAdminRetornaEstadoSoporte() throws ServletException, IOException {
        when(request.getParameter("accion")).thenReturn("estado");

        PermisoSoporte permiso = new PermisoSoporte(1, 99, new Date(), new Date(System.currentTimeMillis() + 3600000), "DIAGNOSTICO_LECTURA", "Revisión");
        permiso.setId(10);
        permiso.setSuperadminNombre("SuperAdmin General");

        when(soporteDAO.obtenerPermisoActivoCualquiera(1)).thenReturn(permiso);
        when(soporteDAO.listarSuperAdminsDisponibles()).thenReturn(List.of(Map.of("id", 99, "nombre", "SuperAdmin General", "email", "sa@libaas.test")));
        when(soporteDAO.listarPermisosPorTenant(1)).thenReturn(List.of(permiso));

        servlet.doGet(request, response);

        String json = responseWriter.toString();
        assertThat(json).contains("\"tienePermisoActivo\":true");
        assertThat(json).contains("\"superadminNombre\":\"SuperAdmin General\"");
        assertThat(json).contains("\"superadminsDisponibles\"");
    }

    @Test
    @DisplayName("doGet como SUPERADMIN lista solicitudes de tiendas destacando etiqueta VIP en plan MAX")
    void doGetSuperAdminListaSolicitudesConEtiquetaVIP() throws ServletException, IOException {
        when(session.getAttribute("rol")).thenReturn("SUPERADMIN");
        when(request.getParameter("accion")).thenReturn("listarSolicitudes");
        when(session.getAttribute("adminId")).thenReturn(99);

        Map<String, Object> tiendaMax = new LinkedHashMap<>();
        tiendaMax.put("tenantId", 1);
        tiendaMax.put("nombre", "Librería Brenda");
        tiendaMax.put("plan", "MAX");
        tiendaMax.put("esPrioridadVIP", true);
        tiendaMax.put("tienePermisoActivo", true);
        tiendaMax.put("superadminId", 99);
        tiendaMax.put("fechaFin", new Date(System.currentTimeMillis()+3600000));

        Map<String, Object> tiendaBasica = new LinkedHashMap<>();
        tiendaBasica.put("tenantId", 2);
        tiendaBasica.put("nombre", "Librería Manuel");
        tiendaBasica.put("plan", "BASICO");
        tiendaBasica.put("esPrioridadVIP", false);
        tiendaBasica.put("tienePermisoActivo", false);

        when(soporteDAO.listarSolicitudesSoporteSuperAdmin()).thenReturn(List.of(tiendaMax, tiendaBasica));

        servlet.doGet(request, response);

        String json = responseWriter.toString();
        assertThat(json).contains("\"esPrioridadVIP\":true");
        assertThat(json).doesNotContain("Librería Manuel");
        assertThat(json).contains("\"tienePermisoActivo\":true");
    }

    @Test
    @DisplayName("doPost como ADMIN autoriza soporte técnico por 1 hora")
    void doPostAdminAutorizaSoporte() throws Exception {
        when(request.getParameter("accion")).thenReturn("autorizar");
        when(request.getParameter("superadmin_id")).thenReturn("99");
        when(request.getParameter("alcance")).thenReturn("DIAGNOSTICO_LECTURA");
        when(request.getParameter("motivo")).thenReturn("Error en sincronización");

        PermisoSoporte permisoCreado = new PermisoSoporte(1, 99, new Date(), new Date(System.currentTimeMillis() + 3600000), "DIAGNOSTICO_LECTURA", "Error en sincronización");
        permisoCreado.setId(15);
        when(soporteDAO.concederPermiso(eq(1), eq(99), any(), any())).thenReturn(permisoCreado);

        servlet.doPost(request, response);

        verify(soporteDAO).concederPermiso(eq(1), eq(99), any(), any());
        verify(soporteDAO).registrarAuditoria(eq(15), eq(1), eq(99), eq("AUTORIZAR_SOPORTE"), any());
        assertThat(responseWriter.toString()).contains("\"ok\":true");
        assertThat(responseWriter.toString()).contains("\"permisoId\":15");
    }

    @Test
    @DisplayName("doPost como ADMIN revoca soporte inmediatamente")
    void doPostAdminRevocaSoporte() throws Exception {
        when(request.getParameter("accion")).thenReturn("revocar");
        when(request.getParameter("permiso_id")).thenReturn("15");

        when(soporteDAO.revocarPermiso(1, 15)).thenReturn(true);

        servlet.doPost(request, response);

        verify(soporteDAO).revocarPermiso(1, 15);
        assertThat(responseWriter.toString()).contains("\"ok\":true");
        assertThat(responseWriter.toString()).contains("revocado");
    }

    @Test
    @DisplayName("doPost como SUPERADMIN intentando auto-autorizarse es rechazado con HTTP 403")
    void doPostSuperAdminAutoAutorizarseEsRechazado() throws Exception {
        when(session.getAttribute("rol")).thenReturn("SUPERADMIN");
        when(request.getParameter("accion")).thenReturn("autorizar");
        when(request.getParameter("superadmin_id")).thenReturn("99");

        servlet.doPost(request, response);

        verify(response).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(soporteDAO, never()).concederPermiso(anyInt(), anyInt(), any(), any());
        assertThat(responseWriter.toString()).contains("\"ok\":false");
        assertThat(responseWriter.toString()).contains("no puede auto-autorizarse");
    }
}

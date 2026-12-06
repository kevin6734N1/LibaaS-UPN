package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import libreria.models.Administrador;
import libreria.models.Tenant;
import libreria.util.TenantService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@DisplayName("Pruebas Unitarias - AltaTiendaServlet (TDD)")
class AltaTiendaServletTest {
    @Test void altaDesdeSuperadminVuelveAlListadoSinCambiarSuSesion() throws Exception {
        var session=mock(jakarta.servlet.http.HttpSession.class);when(requestMock.getSession(false)).thenReturn(session);
        when(session.getAttribute("rol")).thenReturn("SUPERADMIN");when(session.getAttribute("adminId")).thenReturn(1);
        when(tenantServiceMock.registrarTienda(any())).thenReturn(TenantService.ResultadoAlta.exito("Creada",new Tenant(3,"tienda-nueva","Nueva","C001"),new Administrador()));
        servlet.doPost(requestMock,responseMock);verify(responseMock).sendRedirect("/LibaaS/superadmin-librerias.jsp?creada=tienda-nueva");
        verify(session,never()).setAttribute(anyString(),any());
    }

    private TenantService tenantServiceMock;
    private AltaTiendaServlet servlet;
    private HttpServletRequest requestMock;
    private HttpServletResponse responseMock;
    private StringWriter responseWriter;

    @BeforeEach
    void setUp() throws IOException {
        tenantServiceMock = mock(TenantService.class);
        servlet = new AltaTiendaServlet(tenantServiceMock);
        requestMock = mock(HttpServletRequest.class);
        responseMock = mock(HttpServletResponse.class);
        responseWriter = new StringWriter();
        when(responseMock.getWriter()).thenReturn(new PrintWriter(responseWriter));
        when(requestMock.getContextPath()).thenReturn("/LibaaS");
    }

    @Test
    @DisplayName("doPost con éxito debe responder JSON ok=true cuando formato=json")
    void testRegistroExitosoJson() throws ServletException, IOException {
        when(requestMock.getParameter("formato")).thenReturn("json");
        when(requestMock.getParameter("slug")).thenReturn("tienda-nueva");
        when(requestMock.getParameter("nombreTienda")).thenReturn("Tienda Nueva");
        when(requestMock.getParameter("nombreAdmin")).thenReturn("Admin");
        when(requestMock.getParameter("emailAdmin")).thenReturn("admin@nueva.pe");
        when(requestMock.getParameter("passwordAdmin")).thenReturn("clave123");

        Tenant t = new Tenant(3, "tienda-nueva", "Tienda Nueva", "C001");
        Administrador a = new Administrador();
        a.setEmail("admin@nueva.pe");
        when(tenantServiceMock.registrarTienda(any())).thenReturn(TenantService.ResultadoAlta.exito("Creada", t, a));

        servlet.doPost(requestMock, responseMock);

        String json = responseWriter.toString();
        assertTrue(json.contains("\"ok\":true"));
        assertTrue(json.contains("tienda-nueva"));
    }

    @Test
    @DisplayName("doPost con error de validación debe responder JSON ok=false con mensaje")
    void testRegistroFallidoJson() throws ServletException, IOException {
        when(requestMock.getParameter("formato")).thenReturn("json");
        when(tenantServiceMock.registrarTienda(any())).thenReturn(TenantService.ResultadoAlta.fallo("El slug es obligatorio"));

        servlet.doPost(requestMock, responseMock);

        String json = responseWriter.toString();
        assertTrue(json.contains("\"ok\":false"));
        assertTrue(json.contains("El slug es obligatorio"));
    }

    @Test
    @DisplayName("doPost con éxito en formulario HTML debe redirigir a login de la tienda")
    void testRegistroExitosoHtmlRedirect() throws ServletException, IOException {
        when(requestMock.getParameter("formato")).thenReturn(null);
        when(requestMock.getParameter("slug")).thenReturn("tienda-nueva");
        when(requestMock.getParameter("nombreTienda")).thenReturn("Tienda Nueva");
        when(requestMock.getParameter("nombreAdmin")).thenReturn("Admin");
        when(requestMock.getParameter("emailAdmin")).thenReturn("admin@nueva.pe");
        when(requestMock.getParameter("passwordAdmin")).thenReturn("clave123");

        Tenant t = new Tenant(3, "tienda-nueva", "Tienda Nueva", "C001");
        Administrador a = new Administrador();
        when(tenantServiceMock.registrarTienda(any())).thenReturn(TenantService.ResultadoAlta.exito("Creada", t, a));

        servlet.doPost(requestMock, responseMock);

        verify(responseMock).sendRedirect("/LibaaS/tienda-nueva/login.jsp?registrado=true");
    }
}

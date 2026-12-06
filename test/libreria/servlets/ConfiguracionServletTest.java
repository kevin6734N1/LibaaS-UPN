package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import libreria.dao.TenantDAO;
import libreria.models.Tenant;
import libreria.util.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@DisplayName("Pruebas Unitarias - ConfiguracionServlet (TDD)")
class ConfiguracionServletTest {

    private TenantDAO tenantDAOMock;
    private ConfiguracionServlet servlet;
    private HttpServletRequest requestMock;
    private HttpServletResponse responseMock;
    private HttpSession sessionMock;
    private StringWriter responseWriter;
    private Tenant tenant;

    @BeforeEach
    void setUp() throws IOException {
        tenantDAOMock = mock(TenantDAO.class);
        servlet = new ConfiguracionServlet(tenantDAOMock);
        requestMock = mock(HttpServletRequest.class);
        responseMock = mock(HttpServletResponse.class);
        sessionMock = mock(HttpSession.class);
        responseWriter = new StringWriter();

        when(requestMock.getSession(false)).thenReturn(sessionMock);
        when(responseMock.getWriter()).thenReturn(new PrintWriter(responseWriter));

        tenant = new Tenant(1, "brenda", "Librería Brenda", "A001");
        tenant.setColorPrimario("#0d6efd");
        tenant.setColorSecundario("#6c757d");
        TenantContext.setCurrentTenant(tenant);
        when(sessionMock.getAttribute("tenant_id")).thenReturn(1);
        when(sessionMock.getAttribute("rol")).thenReturn("ADMIN");
        when(tenantDAOMock.buscarPorId(1)).thenReturn(tenant);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("doGet debe retornar datos de configuracion del tenant en JSON")
    void testGetConfiguracion() throws ServletException, IOException {
        servlet.doGet(requestMock, responseMock);

        String json = responseWriter.toString();
        assertTrue(json.contains("\"ok\":true"));
        assertTrue(json.contains("Librería Brenda"));
        assertTrue(json.contains("#0d6efd"));
    }

    @Test
    @DisplayName("doPost con colores no hexadecimales debe ser rechazado por seguridad")
    void testRechazarColorInvalido() throws ServletException, IOException {
        when(requestMock.getParameter("nombre")).thenReturn("Librería Brenda");
        when(requestMock.getParameter("colorPrimario")).thenReturn("<script>alert(1)</script>");
        when(requestMock.getParameter("colorSecundario")).thenReturn("#6c757d");

        servlet.doPost(requestMock, responseMock);

        String json = responseWriter.toString().toLowerCase();
        assertTrue(json.contains("\"ok\":false"));
        assertTrue(json.contains("color") || json.contains("inválido") || json.contains("invalido"));
        verify(tenantDAOMock, never()).actualizarConfiguracion(any());
    }

    @Test
    @DisplayName("doPost con datos y colores válidos debe actualizar configuración exitosamente")
    void testActualizarConfiguracionValida() throws ServletException, IOException {
        when(requestMock.getParameter("nombre")).thenReturn("Librería Brenda Actualizada");
        when(requestMock.getParameter("direccion")).thenReturn("Av. Los Pinos 789");
        when(requestMock.getParameter("telefono")).thenReturn("999888777");
        when(requestMock.getParameter("emailContacto")).thenReturn("contacto@brenda.pe");
        when(requestMock.getParameter("colorPrimario")).thenReturn("#123456");
        when(requestMock.getParameter("colorSecundario")).thenReturn("#fedcba");
        when(requestMock.getParameter("deliveryActivo")).thenReturn("true");

        when(tenantDAOMock.actualizarConfiguracion(any())).thenReturn(true);

        servlet.doPost(requestMock, responseMock);

        String json = responseWriter.toString();
        assertTrue(json.contains("\"ok\":true"));
        verify(tenantDAOMock).actualizarConfiguracion(any());
    }
}

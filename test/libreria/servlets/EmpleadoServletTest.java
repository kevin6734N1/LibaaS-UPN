package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import libreria.dao.AdministradorDAO;
import libreria.dao.TenantDAO;
import libreria.models.Administrador;
import libreria.models.Tenant;
import libreria.util.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

@DisplayName("Pruebas Unitarias - EmpleadoServlet y Cupos de Personal (TDD)")
class EmpleadoServletTest {

    private AdministradorDAO adminDAOMock;
    private TenantDAO tenantDAOMock;
    private EmpleadoServlet servlet;
    private HttpServletRequest requestMock;
    private HttpServletResponse responseMock;
    private HttpSession sessionMock;
    private StringWriter responseWriter;

    @BeforeEach
    void setUp() throws IOException {
        adminDAOMock = mock(AdministradorDAO.class);
        tenantDAOMock = mock(TenantDAO.class);
        servlet = new EmpleadoServlet(adminDAOMock, tenantDAOMock);

        requestMock = mock(HttpServletRequest.class);
        responseMock = mock(HttpServletResponse.class);
        sessionMock = mock(HttpSession.class);
        responseWriter = new StringWriter();

        when(requestMock.getSession(false)).thenReturn(sessionMock);
        when(responseMock.getWriter()).thenReturn(new PrintWriter(responseWriter));

        Tenant tenant = new Tenant(1, "brenda", "Librería Brenda", "A001");
        tenant.setPlan("BASICO");
        TenantContext.setCurrentTenant(tenant);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("doGet listar debe devolver vendedores del tenant en formato JSON")
    void testListarVendedores() throws ServletException, IOException {
        when(requestMock.getParameter("accion")).thenReturn("listar");
        when(sessionMock.getAttribute("rol")).thenReturn("ADMIN");
        when(sessionMock.getAttribute("tenant_id")).thenReturn(1);

        Administrador v1 = new Administrador();
        v1.setId(10);
        v1.setNombre("Carlos Vendedor");
        v1.setEmail("carlos@brenda.pe");
        v1.setRol("VENDEDOR");
        v1.setActivo(true);

        when(adminDAOMock.listarVendedores(1)).thenReturn(List.of(v1));

        servlet.doGet(requestMock, responseMock);

        String json = responseWriter.toString();
        assertTrue(json.contains("\"ok\":true"));
        assertTrue(json.contains("Carlos Vendedor"));
    }

    @Test
    @DisplayName("doPost crear vendedor debe fallar si se supera el cupo del plan BASICO (máximo 2)")
    void testCrearVendedorCupoExcedido() throws ServletException, IOException {
        when(requestMock.getParameter("accion")).thenReturn("crear");
        when(requestMock.getParameter("nombre")).thenReturn("Tercer Vendedor");
        when(requestMock.getParameter("email")).thenReturn("v3@brenda.pe");
        when(requestMock.getParameter("password")).thenReturn("123456");
        when(sessionMock.getAttribute("rol")).thenReturn("ADMIN");
        when(sessionMock.getAttribute("tenant_id")).thenReturn(1);

        when(adminDAOMock.contarVendedoresActivos(1)).thenReturn(2); // Ya tiene 2 en BASICO

        servlet.doPost(requestMock, responseMock);

        String json = responseWriter.toString().toLowerCase();
        assertTrue(json.contains("\"ok\":false"));
        assertTrue(json.contains("cupo") || json.contains("límite") || json.contains("limite"));
    }

    @Test
    @DisplayName("doPost crear vendedor debe tener éxito si está dentro del cupo del plan BASICO")
    void testCrearVendedorDentroDeCupo() throws ServletException, IOException {
        when(requestMock.getParameter("accion")).thenReturn("crear");
        when(requestMock.getParameter("nombre")).thenReturn("Segundo Vendedor");
        when(requestMock.getParameter("email")).thenReturn("v2@brenda.pe");
        when(requestMock.getParameter("password")).thenReturn("123456");
        when(sessionMock.getAttribute("rol")).thenReturn("ADMIN");
        when(sessionMock.getAttribute("tenant_id")).thenReturn(1);

        when(adminDAOMock.contarVendedoresActivos(1)).thenReturn(1); // 1 activo, puede tener 2
        when(adminDAOMock.crearVendedor(any(), anyString())).thenReturn(true);

        servlet.doPost(requestMock, responseMock);

        String json = responseWriter.toString();
        assertTrue(json.contains("\"ok\":true"));
        assertTrue(json.contains("exitosamente") || json.contains("registrado"));
    }
}

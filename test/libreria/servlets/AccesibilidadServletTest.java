package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import libreria.dao.PreferenciasAccesibilidadDAO;
import libreria.models.PreferenciaAccesibilidad;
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

@DisplayName("Pruebas Unitarias - AccesibilidadServlet y Daltonismo ODS10 (TDD)")
class AccesibilidadServletTest {

    private PreferenciasAccesibilidadDAO daoMock;
    private AccesibilidadServlet servlet;
    private HttpServletRequest requestMock;
    private HttpServletResponse responseMock;
    private HttpSession sessionMock;
    private StringWriter responseWriter;

    @BeforeEach
    void setUp() throws IOException {
        daoMock = mock(PreferenciasAccesibilidadDAO.class);
        servlet = new AccesibilidadServlet(daoMock);
        requestMock = mock(HttpServletRequest.class);
        responseMock = mock(HttpServletResponse.class);
        sessionMock = mock(HttpSession.class);
        responseWriter = new StringWriter();

        when(requestMock.getSession()).thenReturn(sessionMock);
        when(requestMock.getSession(false)).thenReturn(sessionMock);
        when(responseMock.getWriter()).thenReturn(new PrintWriter(responseWriter));

        TenantContext.setCurrentTenant(new Tenant(1, "brenda", "Librería Brenda", "A001"));
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("doGet para visitante sin sesión debe devolver modo ninguno o el de su cookie")
    void testGetVisitanteSinLogin() throws ServletException, IOException {
        when(sessionMock.getAttribute("clienteId")).thenReturn(null);
        when(sessionMock.getAttribute("modo_daltonismo")).thenReturn(null);
        when(requestMock.getCookies()).thenReturn(new Cookie[]{new Cookie("modo_daltonismo", "deuteranopia")});

        servlet.doGet(requestMock, responseMock);

        String json = responseWriter.toString();
        assertTrue(json.contains("\"ok\":true"));
        assertTrue(json.contains("deuteranopia"));
        assertTrue(json.contains("\"origen\":\"cookie\""));
    }

    @Test
    @DisplayName("doGet para comprador autenticado debe consultar sus preferencias de base de datos")
    void testGetCompradorAutenticado() throws ServletException, IOException {
        when(sessionMock.getAttribute("clienteId")).thenReturn(42);
        PreferenciaAccesibilidad pref = new PreferenciaAccesibilidad(42, 1, "protanopia");
        when(daoMock.obtenerPorCliente(1, 42)).thenReturn(pref);

        servlet.doGet(requestMock, responseMock);

        String json = responseWriter.toString();
        assertTrue(json.contains("\"ok\":true"));
        assertTrue(json.contains("protanopia"));
        assertTrue(json.contains("\"origen\":\"cuenta\""));
        verify(daoMock).obtenerPorCliente(1, 42);
    }

    @Test
    void preferenciaPorDefectoNoSeConfundeConUnaEleccionDelUsuario() throws Exception {
        servlet.doGet(requestMock, responseMock);
        assertTrue(responseWriter.toString().contains("\"origen\":\"defecto\""));
    }

    @Test
    void cookieConMayusculasSeNormalizaParaElSelector() throws Exception {
        when(requestMock.getCookies()).thenReturn(new Cookie[]{new Cookie("modo_daltonismo", " PROTANOPIA ")});
        servlet.doGet(requestMock, responseMock);
        assertTrue(responseWriter.toString().contains("\"modo\":\"protanopia\""));
    }

    @Test
    @DisplayName("doPost con modo inválido debe ser rechazado")
    void testPostModoInvalido() throws ServletException, IOException {
        when(requestMock.getParameter("modo")).thenReturn("modo-inexistente");

        servlet.doPost(requestMock, responseMock);

        String json = responseWriter.toString().toLowerCase();
        assertTrue(json.contains("\"ok\":false"));
        assertTrue(json.contains("inválido") || json.contains("invalido"));
    }

    @Test
    @DisplayName("doPost con modo válido debe guardar en sesión, cookie y BD si está autenticado")
    void testPostModoValidoAutenticado() throws ServletException, IOException {
        when(requestMock.getParameter("modo")).thenReturn("tritanopia");
        when(sessionMock.getAttribute("clienteId")).thenReturn(42);
        when(daoMock.guardarOActualizar(1, 42, "tritanopia")).thenReturn(true);

        servlet.doPost(requestMock, responseMock);

        String json = responseWriter.toString();
        assertTrue(json.contains("\"ok\":true"));
        assertTrue(json.contains("tritanopia"));
        verify(sessionMock).setAttribute("modo_daltonismo", "tritanopia");
        verify(responseMock).addCookie(any(Cookie.class));
        verify(daoMock).guardarOActualizar(1, 42, "tritanopia");
    }
}

package libreria.servlets;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletResponse;
import libreria.dao.AdministradorDAO;
import libreria.dao.ClienteDAO;
import libreria.util.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * C3 - decision (a): login de cliente sin slug -> rechazo explicito o tienda por parametro.
 * Rojo causal: validarLogin(email, password) implicita valida siempre contra tienda 1.
 * Verde esperado: sin tienda -> 400 JSON y NUNCA consulta credenciales de tiendas;
 * con parametro `tenant` explicito -> valida contra SU tienda.
 */
class LoginClienteSinTiendaTest {

    private ClienteDAO clienteDAO;
    private AdministradorDAO administradorDAO;
    private LoginServlet servlet;
    private HttpServletRequest request;
    private HttpServletResponse response;
    private StringWriter salida;

    @BeforeEach
    void setUp() throws Exception {
        clienteDAO = mock(ClienteDAO.class);
        administradorDAO = mock(AdministradorDAO.class);
        servlet = new LoginServlet(clienteDAO, administradorDAO);
        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        salida = new StringWriter();
        when(request.getParameter("email")).thenReturn("maria@otradienda.com");
        when(request.getParameter("password")).thenReturn("secreta");
        when(request.getParameter("rol")).thenReturn("cliente");
        when(response.getWriter()).thenReturn(new PrintWriter(salida));
        TenantContext.clear();
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("C3: login de cliente sin slug ni contexto NO consulta credenciales implicitas - 400")
    void loginClienteSinTiendaSeRechazaSinConsultarTienda1() throws Exception {
        servlet.doPost(request, response);

        verify(response).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        assertThat(salida.toString()).contains("\"ok\":false");
        verify(clienteDAO, never()).validarLogin(anyInt(), anyString(), anyString());
        verify(clienteDAO, never()).validarLogin(anyString(), anyString());
    }

    @Test
    @DisplayName("C3: login de cliente con parametro `tenant` explicito valida SU tienda")
    void loginClienteConTenantExplicitoValidaSuTienda() throws Exception {
                when(request.getParameter("tenant")).thenReturn("7");
        libreria.models.Cliente cliente = new libreria.models.Cliente();
        cliente.setId(7);
        cliente.setTenantId(7); // la sesión toma el tenant de la BD del cliente, no del parámetro
        when(clienteDAO.validarLogin(7, "maria@otradienda.com", "secreta")).thenReturn(cliente);
        HttpSession sesion = mock(HttpSession.class);
        when(request.getSession()).thenReturn(sesion);
        when(request.getSession(false)).thenReturn(sesion);

        servlet.doPost(request, response);

        verify(clienteDAO, never()).validarLogin(anyString(), anyString());
        verify(clienteDAO).validarLogin(7, "maria@otradienda.com", "secreta");
        verify(sesion).setAttribute("tenant_id", 7);
        assertThat(salida.toString()).contains("\"ok\":true");
    }

    @Test
    @DisplayName("C3 (H1): login de cliente exitoso con tienda explicita - contrato completo")
    void loginClienteExitosoConTenantExplicito() throws Exception {
        when(request.getParameter("tenant")).thenReturn("7");
        libreria.models.Cliente cliente = new libreria.models.Cliente();
        cliente.setId(7);
        cliente.setTenantId(7);
        when(clienteDAO.validarLogin(7, "maria@otradienda.com", "secreta")).thenReturn(cliente);
        HttpSession sesion = mock(HttpSession.class);
        when(request.getSession()).thenReturn(sesion);
        when(request.getSession(false)).thenReturn(sesion);

        servlet.doPost(request, response);

        verify(clienteDAO, never()).validarLogin(anyString(), anyString());
        verify(clienteDAO).validarLogin(7, "maria@otradienda.com", "secreta");
        verify(sesion).setAttribute("tenant_id", 7);
        assertThat(salida.toString()).contains("\"ok\":true");
    }

    @Test
    @DisplayName("C3 (H2): login de ADMIN sin slug/contexto/sesion -> 400 y NUNCA consulta DAO de empleados")
    void loginAdminSinTiendaSeRechazaSinConsultarDao() throws Exception {
        when(request.getParameter("rol")).thenReturn("admin");
        when(request.getParameter("codigo")).thenReturn("ADM01");

        servlet.doPost(request, response);

        verify(response).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        assertThat(salida.toString()).contains("\"ok\":false");
        verifyNoInteractions(administradorDAO);
    }

    @Test
    @DisplayName("C3 (H2): login de admin con parametro `tenant` explicito valida SU tienda")
    void loginAdminConTenantExplicitoValidaSuTienda() throws Exception {
        when(request.getParameter("rol")).thenReturn("admin");
        when(request.getParameter("codigo")).thenReturn("ADM01");
        when(request.getParameter("tenant")).thenReturn("7");
        libreria.models.Administrador admin = new libreria.models.Administrador();
        admin.setId(1);
        admin.setNombre("Admin Tienda 7");
        when(administradorDAO.validarLogin(7, "maria@otradienda.com", "secreta", "ADM01")).thenReturn(admin);
        HttpSession sesion = mock(HttpSession.class);
        when(request.getSession()).thenReturn(sesion);
        when(request.getSession(false)).thenReturn(sesion);

        servlet.doPost(request, response);

        verify(administradorDAO).validarLogin(7, "maria@otradienda.com", "secreta", "ADM01");
        verifyNoInteractions(clienteDAO);
        assertThat(salida.toString()).contains("\"ok\":true");
    }
}

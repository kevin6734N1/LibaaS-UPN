package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import libreria.dao.AdministradorDAO;
import libreria.dao.ClienteDAO;
import libreria.models.Administrador;
import libreria.models.Cliente;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;

import static org.mockito.Mockito.*;

class LoginRegistroSessionFixationTest {

    @Test
    @DisplayName("Login exitoso de cliente debe invocar request.changeSessionId() para mitigar session fixation")
    void loginClienteInvocaChangeSessionId() throws ServletException, IOException {
        ClienteDAO clienteDAO = mock(ClienteDAO.class);
        AdministradorDAO adminDAO = mock(AdministradorDAO.class);
        LoginServlet servlet = new LoginServlet(clienteDAO, adminDAO);

        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        HttpSession session = mock(HttpSession.class);
        StringWriter writer = new StringWriter();

        when(request.getParameter("email")).thenReturn("cliente@test.com");
        when(request.getParameter("password")).thenReturn("Password123");
        when(request.getParameter("rol")).thenReturn("cliente");
        // C3: la página pública envía la tienda de forma explícita (login.jsp la inyecta).
        when(request.getParameter("tenant")).thenReturn("1");
        when(request.getSession()).thenReturn(session);
        when(request.getSession(false)).thenReturn(session);
        when(response.getWriter()).thenReturn(new PrintWriter(writer));

        Cliente cliente = new Cliente();
        cliente.setId(1);
        cliente.setEmail("cliente@test.com");
        cliente.setNombres("Juan");
        cliente.setApellidos("Pérez");
        when(clienteDAO.validarLogin(1, "cliente@test.com", "Password123")).thenReturn(cliente);

        servlet.doPost(request, response);

        // Verificamos que changeSessionId() fue llamado en el request para regenerar la sesión
        verify(request).changeSessionId();
    }

    @Test
    @DisplayName("Login exitoso de administrador debe invocar request.changeSessionId()")
    void loginAdminInvocaChangeSessionId() throws ServletException, IOException {
        ClienteDAO clienteDAO = mock(ClienteDAO.class);
        AdministradorDAO adminDAO = mock(AdministradorDAO.class);
        LoginServlet servlet = new LoginServlet(clienteDAO, adminDAO);

        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        HttpSession session = mock(HttpSession.class);
        StringWriter writer = new StringWriter();

        when(request.getParameter("email")).thenReturn("admin@test.com");
        when(request.getParameter("password")).thenReturn("AdminPass123");
        when(request.getParameter("rol")).thenReturn("admin");
        when(request.getParameter("codigo")).thenReturn("ADM01");
        // C3: login de admin también resuelve la tienda explícitamente.
        when(request.getParameter("tenant")).thenReturn("1");
        when(request.getSession()).thenReturn(session);
        when(request.getSession(false)).thenReturn(session);
        when(response.getWriter()).thenReturn(new PrintWriter(writer));

        Administrador admin = new Administrador();
        admin.setId(1);
        admin.setNombre("SuperAdmin");
        admin.setEmail("admin@test.com");
        when(adminDAO.validarLogin(1, "admin@test.com", "AdminPass123", "ADM01")).thenReturn(admin);

        servlet.doPost(request, response);

        verify(request).changeSessionId();
    }

    @Test
    @DisplayName("Registro exitoso de cliente debe invocar request.changeSessionId()")
    void registroClienteInvocaChangeSessionId() throws ServletException, IOException {
        ClienteDAO clienteDAO = mock(ClienteDAO.class);
        RegistroServlet servlet = new RegistroServlet(clienteDAO);

        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        HttpSession session = mock(HttpSession.class);
        StringWriter writer = new StringWriter();

        when(request.getParameter("nombres")).thenReturn("Maria");
        when(request.getParameter("apellidos")).thenReturn("Gomez");
        when(request.getParameter("dni")).thenReturn("87654321");
        when(request.getParameter("email")).thenReturn("maria@test.com");
        when(request.getParameter("password")).thenReturn("SuperSegura123");
        when(request.getParameter("telefono")).thenReturn("987654321");
        when(request.getParameter("direccion")).thenReturn("Av. Lima 123");
        when(request.getSession()).thenReturn(session);
        when(response.getWriter()).thenReturn(new PrintWriter(writer));

        when(clienteDAO.registrar(any(Cliente.class))).thenReturn(true);

        // C3: el registro ocurre bajo ruta /{slug}/ — el filtro fija el contexto;
        // el test lo simula en vez de depender del fallback silencioso eliminado.
        libreria.util.TenantContext.setCurrentTenantId(1);
        try {
            servlet.doPost(request, response);
        } finally {
            libreria.util.TenantContext.clear();
        }

        verify(request).changeSessionId();
    }
}

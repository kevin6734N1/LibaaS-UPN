package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import libreria.dao.ClienteDAO;
import libreria.models.Cliente;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.sql.Date;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ClienteServletTest {

    private ClienteDAO clienteDAO;
    private ClienteServlet servlet;
    private HttpServletRequest request;
    private HttpServletResponse response;
    private StringWriter responseWriter;

    @BeforeEach
    void setUp() throws IOException {
        clienteDAO = mock(ClienteDAO.class);
        servlet = new ClienteServlet(clienteDAO);
        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        responseWriter = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(responseWriter));
    }

    @Test
    @DisplayName("El escapado JSON en ClienteServlet debe escapar barras invertidas y comillas dobles")
    void escaparCaracteresEspecialesEnJson() throws ServletException, IOException {
        Cliente c = new Cliente();
        c.setId(10);
        c.setNombres("Juan\\Carlos"); // Contiene barra invertida
        c.setApellidos("Pérez \"El Rápido\""); // Contiene comillas
        c.setDni("12345678");
        c.setEmail("juan@test.com");
        c.setTelefono("987654321");
        c.setDireccion("Calle 1 \\ Piso 2 \"Dpto 3\"");
        c.setFechaRegistro(Date.valueOf("2026-03-15"));
        c.setActivo(true);
        c.setTotalPedidos(2);
        c.setTotalGastado(150.0);

        when(clienteDAO.listarTodos()).thenReturn(Collections.singletonList(c));

        servlet.doGet(request, response);

        String json = responseWriter.toString();

        // Debe escapar la barra invertida como \\ y las comillas como \"
        assertThat(json).contains("\"nombres\":\"Juan\\\\Carlos\"");
        assertThat(json).contains("\"apellidos\":\"Pérez \\\"El Rápido\\\"\"");
        assertThat(json).contains("\"fechaRegistro\":\"2026-03-15\"");
    }
}

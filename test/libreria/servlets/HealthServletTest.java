package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@DisplayName("Pruebas Unitarias - HealthServlet (Telemetría AWS y Salud del Sistema)")
class HealthServletTest {

    private DataSource dataSource;
    private Connection connection;
    private Statement statement;
    private HealthServlet servlet;
    private HttpServletRequest request;
    private HttpServletResponse response;
    private StringWriter responseWriter;

    @BeforeEach
    void setUp() throws IOException, SQLException {
        dataSource = mock(DataSource.class);
        connection = mock(Connection.class);
        statement = mock(Statement.class);

        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.createStatement()).thenReturn(statement);
        when(statement.execute("SELECT 1")).thenReturn(true);

        servlet = new HealthServlet(dataSource);
        request = mock(HttpServletRequest.class);
        response = mock(HttpServletResponse.class);
        responseWriter = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(responseWriter));
    }

    @Test
    @DisplayName("HealthServlet debe responder HTTP 200 y status UP cuando la BD está disponible")
    void healthcheckUpCuandoBdResponde() throws ServletException, IOException {
        servlet.doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_OK);
        verify(response).setContentType("application/json");
        String json = responseWriter.toString();
        assertThat(json).contains("\"status\":\"UP\"");
        assertThat(json).contains("\"database\":\"OK\"");
    }

    @Test
    @DisplayName("HealthServlet debe responder HTTP 503 y status DOWN cuando la BD falla")
    void healthcheckDownCuandoBdFalla() throws Exception {
        when(dataSource.getConnection()).thenThrow(new SQLException("Connection refused"));

        servlet.doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        verify(response).setContentType("application/json");
        String json = responseWriter.toString();
        assertThat(json).contains("\"status\":\"DOWN\"");
        assertThat(json).contains("\"database\":\"DOWN\"");
    }

    @Test
    @DisplayName("HealthServlet no debe exponer información interna del servidor")
    void healthcheckNoExponeDatosInternos() throws ServletException, IOException {
        servlet.doGet(request, response);

        String json = responseWriter.toString();

        assertThat(json)
                .doesNotContain("\"jvmMemory\"")
                .doesNotContain("\"usedMb\"")
                .doesNotContain("\"freeMb\"")
                .doesNotContain("\"totalMb\"")
                .doesNotContain("\"maxMb\"")
                .doesNotContain("\"uploadsDir\"")
                .doesNotContain("\"freeSpaceMb\"")
                .doesNotContain("/var/lib")
                .doesNotContain(":\\");
    }

    @Test
    @DisplayName("HealthServlet conserva información básica de salud")
    void healthcheckConservaEstadoBasico() throws ServletException, IOException {
        servlet.doGet(request, response);

        String json = responseWriter.toString();

        assertThat(json)
                .contains("\"status\":\"UP\"")
                .contains("\"database\":\"OK\"")
                .contains("\"storage\":")
                .contains("\"writable\":")
                .contains("\"version\":")
                .contains("\"timestamp\":");
    }
}

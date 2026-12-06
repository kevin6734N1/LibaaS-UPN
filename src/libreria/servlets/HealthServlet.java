package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import libreria.util.ConexionBD;
import libreria.util.UploadService;

import javax.sql.DataSource;
import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.Statement;

/**
 * HealthServlet - LibaaS (Semana 4A)
 * Endpoint público de comprobación de salud del sistema.
 * Verifica:
 * 1. Disponibilidad de base de datos MySQL (SELECT 1).
 * 2. Permisos de escritura en el directorio persistente de uploads.
 * No expone rutas internas, métricas de memoria JVM ni espacio libre en disco.
 */
@WebServlet(urlPatterns = {"/health", "/salud"})
public class HealthServlet extends HttpServlet {

    private final DataSource dataSource;

    public HealthServlet() {
        this(null);
    }

    public HealthServlet(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        boolean dbOk = false;
        long dbLatencyMs = -1;
        long startDb = System.currentTimeMillis();

        if (dataSource != null) {
            try (Connection conn = dataSource.getConnection();
                 Statement stmt = conn.createStatement()) {
                stmt.execute("SELECT 1");
                dbOk = true;
                dbLatencyMs = System.currentTimeMillis() - startDb;
            } catch (Exception e) {
                dbOk = false;
            }
        } else {
            dbOk = ConexionBD.isConexionValida(2);
            dbLatencyMs = System.currentTimeMillis() - startDb;
        }

        // Comprobar el almacenamiento sin exponer rutas ni espacio libre
        File uploadsDir = UploadService.getUploadsDir();
        boolean uploadsWritable = uploadsDir.canWrite();

        boolean isHealthy = dbOk && uploadsWritable;
        response.setStatus(isHealthy ? HttpServletResponse.SC_OK : HttpServletResponse.SC_SERVICE_UNAVAILABLE);

        StringBuilder json = new StringBuilder();
        json.append("{");
        json.append("\"status\":\"").append(isHealthy ? "UP" : "DOWN").append("\",");
        json.append("\"database\":\"").append(dbOk ? "OK" : "DOWN").append("\",");
        json.append("\"dbLatencyMs\":").append(dbLatencyMs).append(",");
        json.append("\"storage\":{");
        json.append("\"writable\":").append(uploadsWritable);
        json.append("},");
        json.append("\"version\":\"1.0.0-SNAPSHOT\",");
        json.append("\"timestamp\":").append(System.currentTimeMillis());
        json.append("}");

        PrintWriter out = response.getWriter();
        out.print(json.toString());
        out.flush();
    }
}

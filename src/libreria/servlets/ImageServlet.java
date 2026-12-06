package libreria.servlets;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import libreria.util.UploadService;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;

/**
 * ImageServlet - LibaaS
 * Sirve de forma segura archivos e imágenes subidos desde el almacenamiento desacoplado.
 * Implementa control contra Directory Traversal y cabeceras de caché HTTP.
 */
@WebServlet(name = "ImageServlet", urlPatterns = {"/uploads/*"})
public class ImageServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String pathInfo = request.getPathInfo();
        if (pathInfo == null || pathInfo.equals("/")) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        try {
            File archivo = UploadService.obtenerArchivo(pathInfo.startsWith("/") ? pathInfo.substring(1) : pathInfo);
            if (archivo == null || !archivo.exists() || !archivo.isFile()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }

            String contentType = Files.probeContentType(archivo.toPath());
            if (contentType == null) {
                if (archivo.getName().endsWith(".png")) {
                    contentType = "image/png";
                } else if (archivo.getName().endsWith(".jpg") || archivo.getName().endsWith(".jpeg")) {
                    contentType = "image/jpeg";
                } else {
                    contentType = "application/octet-stream";
                }
            }

            response.setContentType(contentType);
            response.setContentLengthLong(archivo.length());
            response.setHeader("Cache-Control", "public, max-age=86400"); // 1 día de caché

            try (FileInputStream fis = new FileInputStream(archivo);
                 OutputStream os = response.getOutputStream()) {
                byte[] buffer = new byte[8192];
                int bytesRead;
                while ((bytesRead = fis.read(buffer)) != -1) {
                    os.write(buffer, 0, bytesRead);
                }
            }

        } catch (SecurityException se) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Acceso no autorizado");
        } catch (Exception e) {
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }
}

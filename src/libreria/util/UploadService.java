package libreria.util;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * UploadService - LibaaS
 * Servicio desacoplado para almacenamiento y validación de archivos e imágenes.
 * Cumple los lineamientos del Roadmap:
 * - Límite de 5 MB por archivo.
 * - Validación de formato real mediante magic bytes (PNG / JPEG).
 * - Nombres aleatorios generados resistentes a colisiones (UUID).
 * - Almacenamiento fuera de WebContent y del WAR empaquetado.
 * - Validación estricta de colores hexadecimales para prevenir inyecciones.
 */
public class UploadService {

    public static final long MAX_FILE_SIZE = 5 * 1024 * 1024; // 5 MB
    private static final Pattern HEX_COLOR_PATTERN = Pattern.compile("^#([A-Fa-f0-9]{6}|[A-Fa-f0-9]{3})$");
    private static final Set<String> EXTENSIONES_PERMITIDAS = Set.of("png", "jpg", "jpeg");

    public static boolean esColorHexValido(String hex) {
        if (hex == null || hex.isBlank()) return false;
        return HEX_COLOR_PATTERN.matcher(hex.trim()).matches();
    }

    public static void validarImagen(byte[] bytes, String fileName) {
        if (bytes == null || bytes.length == 0) {
            throw new IllegalArgumentException("El archivo está vacío");
        }
        if (bytes.length > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("El archivo excede el tamaño máximo permitido de 5 MB");
        }

        String extension = extraerExtension(fileName);
        if (!EXTENSIONES_PERMITIDAS.contains(extension)) {
            throw new IllegalArgumentException("Formato no permitido. Solo se aceptan extensiones PNG, JPG y JPEG");
        }

        if ("png".equals(extension)) {
            if (!esMagicBytesPng(bytes)) {
                throw new IllegalArgumentException("El contenido del archivo no corresponde a una imagen PNG válida");
            }
        } else {
            if (!esMagicBytesJpeg(bytes)) {
                throw new IllegalArgumentException("El contenido del archivo no corresponde a una imagen JPEG válida");
            }
        }
    }

    public static String guardarImagen(byte[] bytes, String fileNameOriginal) throws IOException {
        validarImagen(bytes, fileNameOriginal);
        String extension = extraerExtension(fileNameOriginal);
        if ("jpeg".equals(extension)) extension = "jpg";

        String nuevoNombre = UUID.randomUUID().toString() + "." + extension;
        int tenantId = TenantContext.getCurrentTenantId();
        File dir = new File(getUploadsDir(), Integer.toString(tenantId));
        Files.createDirectories(dir.toPath());
        File destino = new File(dir, nuevoNombre);

        try (FileOutputStream fos = new FileOutputStream(destino)) {
            fos.write(bytes);
        }

        return "uploads/" + tenantId + "/" + nuevoNombre;
    }

    public static File getUploadsDir() {
        String customDir = System.getenv("UPLOADS_DIR");
        if (customDir == null || customDir.isBlank()) {
            customDir = System.getProperty("libaas.uploads.dir");
        }
        if (customDir == null || customDir.isBlank()) {
            customDir = System.getProperty("user.home") + File.separator + ".libaas" + File.separator + "uploads";
        }
        File dir = new File(customDir);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    public static File obtenerArchivo(String rutaRelativa) throws IOException {
        if (rutaRelativa == null || rutaRelativa.isBlank()) return null;
        if (rutaRelativa.startsWith("uploads/")) {
            rutaRelativa = rutaRelativa.substring("uploads/".length());
        }
        // Prevención de path traversal
        if (!rutaRelativa.matches("(?:[1-9][0-9]*/)?[a-zA-Z0-9_-]+\\.(?:png|jpg|jpeg)")) {
            throw new SecurityException("Intento de navegación no autorizada de directorio detectado");
        }

        File uploadsDir = getUploadsDir();
        File archivo = new File(uploadsDir, rutaRelativa);
        if (!archivo.getCanonicalPath().startsWith(uploadsDir.getCanonicalPath() + File.separator)) {
            throw new SecurityException("Acceso fuera del directorio de subida denegado");
        }
        return archivo.exists() && archivo.isFile() ? archivo : null;
    }

    private static String extraerExtension(String fileName) {
        if (fileName == null || fileName.isBlank()) return "";
        int dotIdx = fileName.lastIndexOf('.');
        if (dotIdx == -1 || dotIdx == fileName.length() - 1) return "";
        return fileName.substring(dotIdx + 1).toLowerCase(Locale.ROOT).trim();
    }

    private static boolean esMagicBytesPng(byte[] bytes) {
        if (bytes.length < 8) return false;
        return bytes[0] == (byte) 0x89 &&
               bytes[1] == 0x50 && // P
               bytes[2] == 0x4E && // N
               bytes[3] == 0x47 && // G
               bytes[4] == 0x0D &&
               bytes[5] == 0x0A &&
               bytes[6] == 0x1A &&
               bytes[7] == 0x0A;
    }

    private static boolean esMagicBytesJpeg(byte[] bytes) {
        if (bytes.length < 3) return false;
        return (bytes[0] & 0xFF) == 0xFF &&
               (bytes[1] & 0xFF) == 0xD8 &&
               (bytes[2] & 0xFF) == 0xFF;
    }
}

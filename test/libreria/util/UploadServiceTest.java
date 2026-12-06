package libreria.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Pruebas Unitarias - UploadService y Validación de Archivos (TDD)")
class UploadServiceTest {
    @Test
    void archivoGuardadoEnTiendaSePuedeLeer(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) throws Exception {
        System.setProperty("libaas.uploads.dir",dir.toString());
        TenantContext.setCurrentTenant(new libreria.models.Tenant(7,"prueba","Prueba","G001"));
        try {
            byte[] data={(byte)0x89,0x50,0x4e,0x47,0x0d,0x0a,0x1a,0x0a};
            String url=UploadService.guardarImagen(data,"foto.png");
            assertTrue(url.startsWith("uploads/7/"));
            assertArrayEquals(data,java.nio.file.Files.readAllBytes(UploadService.obtenerArchivo(url).toPath()));
        } finally {TenantContext.clear();System.clearProperty("libaas.uploads.dir");}
    }
    @Test
    void rutasDeEscapeNoSeAceptan() {
        for(String path:java.util.List.of("../secreto.png","1/../../secreto.png","1\\secreto.png","/foto.png","1/foto.jsp"))
            assertThrows(SecurityException.class,()->UploadService.obtenerArchivo(path));
    }

    @Test
    @DisplayName("Debe validar colores hexadecimales seguros y rechazar inyecciones CSS o HTML")
    void testValidarColorHex() {
        assertTrue(UploadService.esColorHexValido("#0d6efd"));
        assertTrue(UploadService.esColorHexValido("#fff"));
        assertTrue(UploadService.esColorHexValido("#ABCDEF"));

        assertFalse(UploadService.esColorHexValido("red"));
        assertFalse(UploadService.esColorHexValido("<script>"));
        assertFalse(UploadService.esColorHexValido("expression(alert(1))"));
        assertFalse(UploadService.esColorHexValido("#1234567"));
        assertFalse(UploadService.esColorHexValido(null));
        assertFalse(UploadService.esColorHexValido(""));
    }

    @Test
    @DisplayName("Debe rechazar archivos que superen los 5 MB")
    void testRechazarArchivoMayorA5MB() {
        byte[] grande = new byte[5 * 1024 * 1024 + 1]; // 5MB + 1 byte
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                UploadService.validarImagen(grande, "foto.png"));
        assertTrue(ex.getMessage().toLowerCase().contains("5 mb") || ex.getMessage().toLowerCase().contains("tamaño"));
    }

    @Test
    @DisplayName("Debe rechazar archivos con extensiones no permitidas")
    void testRechazarExtensionInvalida() {
        byte[] dummy = new byte[]{1, 2, 3};
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                UploadService.validarImagen(dummy, "script.jsp"));
        assertTrue(ex.getMessage().toLowerCase().contains("formato") || ex.getMessage().toLowerCase().contains("extensión"));
    }

    @Test
    @DisplayName("Debe validar cabecera real (magic bytes) de PNG")
    void testValidarMagicBytesPng() {
        byte[] pngValido = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x01};
        assertDoesNotThrow(() -> UploadService.validarImagen(pngValido, "logo.png"));

        byte[] falsoPng = new byte[]{'<', 'h', 't', 'm', 'l', '>'};
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                UploadService.validarImagen(falsoPng, "logo.png"));
        assertTrue(ex.getMessage().toLowerCase().contains("contenido") || ex.getMessage().toLowerCase().contains("formato"));
    }

    @Test
    @DisplayName("Debe validar cabecera real (magic bytes) de JPEG")
    void testValidarMagicBytesJpeg() {
        byte[] jpegValido = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10};
        assertDoesNotThrow(() -> UploadService.validarImagen(jpegValido, "producto.jpg"));
        assertDoesNotThrow(() -> UploadService.validarImagen(jpegValido, "producto.jpeg"));

        byte[] falsoJpeg = new byte[]{(byte) 0x00, (byte) 0x00, 0x00, 0x00};
        assertThrows(IllegalArgumentException.class, () ->
                UploadService.validarImagen(falsoJpeg, "producto.jpg"));
    }
}

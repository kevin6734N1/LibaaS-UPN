package libreria.util;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Control de intentos fallidos de inicio de sesión.
 *
 * Conserva como máximo 10 000 registros en memoria.
 * Los registros inactivos caducan después de 10 minutos.
 * Al alcanzar la capacidad, se desaloja el registro con
 * la actividad más antigua para admitir nuevos correos.
 */
public final class ControlIntentosLogin {

    private static final int MAX_INTENTOS = 5;
    private static final long BLOQUEO_MS = 2 * 60 * 1000L;
    private static final long EXPIRACION_MS = 10 * 60 * 1000L;
    private static final int MAX_ENTRADAS = 10_000;

    private static class Registro {
        int intentosFallidos;
        long bloqueadoHasta;
        long ultimaActividad;

        Registro(long ahora) {
            ultimaActividad = ahora;
        }
    }

    private static final Map<String, Registro> intentos =
            new LinkedHashMap<>();

    private ControlIntentosLogin() {
        // Clase utilitaria.
    }

    private static String normalizar(String email) {
        return email == null
                ? ""
                : email.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean expirado(Registro r, long ahora) {
        return ahora >= r.bloqueadoHasta
                && ahora - r.ultimaActividad >= EXPIRACION_MS;
    }

    private static void limpiarExpirados(long ahora) {
        intentos.entrySet().removeIf(
                entrada -> expirado(entrada.getValue(), ahora)
        );
    }

    /**
     * Libera espacio para registrar un correo nuevo.
     */
    private static void liberarEspacio(long ahora) {
        if (intentos.size() < MAX_ENTRADAS) {
            return;
        }

        limpiarExpirados(ahora);

        if (intentos.size() >= MAX_ENTRADAS) {
            Iterator<String> iterator = intentos.keySet().iterator();

            if (iterator.hasNext()) {
                iterator.next();
                iterator.remove();
            }
        }
    }

    /**
     * Devuelve true únicamente si el correo tiene
     * un bloqueo individual activo.
     */
    public static synchronized boolean estaBloqueado(String email) {
        String key = normalizar(email);
        long ahora = System.currentTimeMillis();

        Registro r = intentos.get(key);

        if (r == null) {
            return false;
        }

        if (r.bloqueadoHasta > ahora) {
            return true;
        }

        if (r.bloqueadoHasta != 0L || expirado(r, ahora)) {
            intentos.remove(key);
        }

        return false;
    }

    /**
     * Devuelve los minutos restantes del bloqueo individual.
     */
    public static synchronized long minutosRestantes(String email) {
        long ahora = System.currentTimeMillis();
        Registro r = intentos.get(normalizar(email));

        if (r != null && r.bloqueadoHasta > ahora) {
            long restante = r.bloqueadoHasta - ahora;
            return Math.max(1, (restante + 59_999) / 60_000);
        }

        return 0;
    }

    /**
     * Registra un intento fallido y actualiza el orden de actividad.
     */
    public static synchronized void registrarFallo(String email) {
        String key = normalizar(email);
        long ahora = System.currentTimeMillis();

        Registro r = intentos.get(key);

        if (r == null || expirado(r, ahora)) {
            if (r != null) {
                intentos.remove(key);
            }

            liberarEspacio(ahora);

            r = new Registro(ahora);
        }

        if (r.bloqueadoHasta > ahora) {
            return;
        }

        if (r.bloqueadoHasta != 0L) {
            r.intentosFallidos = 0;
            r.bloqueadoHasta = 0L;
        }

        r.ultimaActividad = ahora;
        r.intentosFallidos++;

        if (r.intentosFallidos >= MAX_INTENTOS) {
            r.bloqueadoHasta = ahora + BLOQUEO_MS;
        }

        // Mover el registro actualizado al final del mapa.
        intentos.remove(key);
        intentos.put(key, r);
    }

    /**
     * Elimina los fallos después de un login exitoso.
     */
    public static synchronized void registrarExito(String email) {
        intentos.remove(normalizar(email));
    }
}
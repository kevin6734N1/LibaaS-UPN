package libreria.util;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.UUID;

/**
 * Token sincronizador CSRF de la sesión (F5/C2).
 * Sigue el patrón de PlataformaServlet: un UUID por sesión que el frontend
 * devuelve en la cabecera "X-CSRF-Token" de los fetch o en el campo "csrf"
 * de los formularios. Unifica el atributo "plataformaCsrf" para que SuperAdmin
 * y el panel de cada tienda usen el mismo token dentro de su contexto de sesión.
 */
public final class Csrf {

    public static final String ATTRIBUTE = "plataformaCsrf";
    public static final String HEADER = "X-CSRF-Token";
    public static final String PARAMETER = "csrf";

    private Csrf() {
    }

    /** Devuelve el token de la sesión, creándolo la primera vez que se pide. */
    public static String token(HttpSession session) {
        synchronized (session) {
            Object token = session.getAttribute(ATTRIBUTE);
            if (token == null) {
                token = UUID.randomUUID().toString();
                session.setAttribute(ATTRIBUTE, token);
            }
            return String.valueOf(token);
        }
    }

    /** Compara el token de la sesión con el enviado por el cliente. */
    public static boolean valida(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) return false;
        Object esperado = session.getAttribute(ATTRIBUTE);
        if (esperado == null) return false;
        String recibido = request.getHeader(HEADER);
        if (recibido == null || recibido.isEmpty()) recibido = request.getParameter(PARAMETER);
        return recibido != null && esperado.equals(recibido);
    }
}

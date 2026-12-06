package libreria.util;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import libreria.models.Tenant;

/**
 * TenantContext - LibaaS
 * Almacena el contexto del tenant para el hilo de ejecucion actual (ThreadLocal).
 * Permite que los DAOs y servicios conozcan el tenant de la peticion sin requerir
 * modificar toda la cadena de llamadas de codigo heredado.
 */
public class TenantContext {

    private static final ThreadLocal<Tenant> CURRENT_TENANT = new ThreadLocal<>();

    public static void setCurrentTenant(Tenant tenant) {
        CURRENT_TENANT.set(tenant);
    }

    public static void setCurrentTenantId(int id) {
        Tenant t = new Tenant();
        t.setId(id);
        CURRENT_TENANT.set(t);
    }

    public static Tenant getCurrentTenant() {
        return CURRENT_TENANT.get();
    }

    public static int getCurrentTenantId() {
        Tenant t = CURRENT_TENANT.get();
        if (t == null) {
            throw new IllegalStateException("No hay contexto de tienda en este hilo: la petición debe pasar por /{slug}/ con TenantContext fijado.");
        }
        return t.getId();
    }

    public static void clear() {
        CURRENT_TENANT.remove();
    }

    /**
     * C3: resuelve la tienda de una petición sin elegir nunca una por defecto.
     * Orden: contexto del hilo (rutas /{slug}/) → atributo de sesión "tenant_id"
     * (rutas planas con sesión autenticada) → parámetro "tenant" explícito (la
     * página pública envía la tienda que la renderizó) → null (el llamador
     * debe rechazar la petición; jamás se asume la tienda 1).
     */
    public static Integer resolverTenant(HttpServletRequest request) {
        Tenant t = CURRENT_TENANT.get();
        if (t != null && t.getId() > 0) return t.getId();
        HttpSession session = request.getSession(false);
        if (session != null) {
            Object tenantIdDeSesion = session.getAttribute("tenant_id");
            if (tenantIdDeSesion instanceof Integer && (Integer) tenantIdDeSesion > 0) {
                return (Integer) tenantIdDeSesion;
            }
        }
        String tenantParam = request.getParameter("tenant");
        if (tenantParam != null && !tenantParam.isBlank()) {
            try {
                int tenantIdDelParametro = Integer.parseInt(tenantParam.trim());
                if (tenantIdDelParametro > 0) return tenantIdDelParametro;
            } catch (NumberFormatException valorNoNumerico) {
                // Se trata como si el parámetro no existiera; el llamador rechaza.
            }
        }
        return null;
    }
}

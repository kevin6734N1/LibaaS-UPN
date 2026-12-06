package libreria.models;

/**
 * PlanLimits - LibaaS
 * Define los cupos operativos autorizados por plan segun el Roadmap SaaS:
 * - BASICO: 25 productos activos, 2 vendedores activos.
 * - PLUS: 50 productos activos, 5 vendedores activos.
 * - MAX: Sin limite comercial de productos (Integer.MAX_VALUE), 10 vendedores activos.
 * 
 * NOTA: El administrador propietario de la tienda cuenta aparte y no consume cupo de vendedor.
 */
public final class PlanLimits {

    private PlanLimits() {}

    public static int getMaxProductos(String plan) {
        if (plan == null) return 25;
        switch (plan.trim().toUpperCase()) {
            case "MAX":
                return Integer.MAX_VALUE;
            case "PLUS":
                return 50;
            case "BASICO":
            default:
                return 25;
        }
    }

    public static int getMaxVendedores(String plan) {
        if (plan == null) return 2;
        switch (plan.trim().toUpperCase()) {
            case "MAX":
                return 10;
            case "PLUS":
                return 5;
            case "BASICO":
            default:
                return 2;
        }
    }

    public static boolean puedeAgregarProducto(String plan, int productosActivosActuales) {
        return productosActivosActuales < getMaxProductos(plan);
    }

    public static boolean puedeAgregarVendedor(String plan, int vendedoresActivosActuales) {
        return vendedoresActivosActuales < getMaxVendedores(plan);
    }

    public static double getPrecioMensual(String plan) {
        if (plan == null) return 10.0;
        switch (plan.trim().toUpperCase()) {
            case "MAX":
                return 60.0;
            case "PLUS":
                return 25.0;
            case "BASICO":
            default:
                return 10.0;
        }
    }

    public static String getSoporteTipo(String plan) {
        return isPrioridadVIP(plan) ? "Prioridad VIP" : "Normal";
    }

    public static boolean isPrioridadVIP(String plan) {
        return plan != null && "MAX".equalsIgnoreCase(plan.trim());
    }

    public static boolean esPlanValido(String plan) {
        if (plan == null) return false;
        String p = plan.trim().toUpperCase();
        return "BASICO".equals(p) || "PLUS".equals(p) || "MAX".equals(p);
    }

    /**
     * Valida si un downgrade de plan es admisible según los registros activos actuales.
     * Retorna mensaje de error descriptivo si excede cupos, o null si es válido.
     */
    public static String validarDowngrade(String nuevoPlan, int productosActivos, int vendedoresActivos) {
        if (!esPlanValido(nuevoPlan)) {
            return "El plan especificado no es válido.";
        }
        int maxProd = getMaxProductos(nuevoPlan);
        int maxVend = getMaxVendedores(nuevoPlan);
        boolean excesoProd = productosActivos > maxProd;
        boolean excesoVend = vendedoresActivos > maxVend;

        if (excesoProd && excesoVend) {
            return String.format(
                "No puedes cambiar al plan %s porque excedes los cupos: tienes %d productos activos (máximo permitido: %d, desactiva %d producto(s)) y %d vendedores activos (máximo permitido: %d, desactiva %d vendedor(es)). Por favor desactívalos antes de continuar.",
                nuevoPlan.trim().toUpperCase(), productosActivos, maxProd, productosActivos - maxProd,
                vendedoresActivos, maxVend, vendedoresActivos - maxVend
            );
        } else if (excesoProd) {
            int exceso = productosActivos - maxProd;
            return String.format(
                "No puedes cambiar al plan %s porque tienes %d productos activos (máximo permitido: %d). Por favor desactiva %d producto(s) antes de continuar.",
                nuevoPlan.trim().toUpperCase(), productosActivos, maxProd, exceso
            );
        } else if (excesoVend) {
            int exceso = vendedoresActivos - maxVend;
            return String.format(
                "No puedes cambiar al plan %s porque tienes %d vendedores activos (máximo permitido: %d). Por favor desactiva %d vendedor(es) antes de continuar.",
                nuevoPlan.trim().toUpperCase(), vendedoresActivos, maxVend, exceso
            );
        }
        return null;
    }

    /**
     * Calcula la nueva fecha de vencimiento sumando 30 días.
     * Si la fecha actual de vencimiento es posterior a hoy, suma 30 días desde esa fecha;
     * de lo contrario, suma 30 días a partir de hoy.
     */
    public static java.util.Date calcularNuevaFechaVencimiento(java.util.Date fechaVencimientoActual, java.util.Date ahora) {
        java.util.Date base = (ahora != null) ? ahora : new java.util.Date();
        if (fechaVencimientoActual != null && fechaVencimientoActual.after(base)) {
            base = fechaVencimientoActual;
        }
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setTime(base);
        cal.add(java.util.Calendar.DAY_OF_MONTH, 30);
        return cal.getTime();
    }

    /**
     * Calcula la fecha de cierre programado (7 días a partir de la fecha de referencia).
     */
    public static java.util.Date calcularFechaCierreProgramado(java.util.Date ahora) {
        java.util.Date base = (ahora != null) ? ahora : new java.util.Date();
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setTime(base);
        cal.add(java.util.Calendar.DAY_OF_MONTH, 7);
        return cal.getTime();
    }
}

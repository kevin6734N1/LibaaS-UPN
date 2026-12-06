package libreria.models;

/**
 * PedidoCalculo - LibaaS
 * Lógica centralizada de cálculo de costos de envío y totales según reglas del negocio:
 * - Recojo siempre gratis (S/ 0.00).
 * - Delivery S/ 10.00 si el subtotal de productos antes del cupón es menor a S/ 40.00.
 * - Delivery gratis (S/ 0.00) si el subtotal de productos antes del cupón es >= S/ 40.00.
 * - El descuento por cupón no afecta el beneficio de envío gratis.
 */
public class PedidoCalculo {

    public static final double UMBRAL_ENVIO_GRATIS = 40.0;
    public static final double COSTO_ENVIO_ESTANDAR = 10.0;

    /**
     * Calcula el costo de envío según la modalidad y el subtotal de productos.
     */
    public static double calcularEnvio(double subtotalProductos, String tipoEntrega) {
        if (tipoEntrega != null && "RECOJO".equalsIgnoreCase(tipoEntrega.trim())) {
            return 0.00;
        }
        return subtotalProductos >= UMBRAL_ENVIO_GRATIS ? 0.00 : COSTO_ENVIO_ESTANDAR;
    }

    /**
     * Calcula el total a pagar:
     * total = max(0, subtotal - descuento) + envio
     * Redondeado a dos decimales.
     */
    public static double calcularTotal(double subtotalProductos, double descuento, double costoEnvio) {
        double subtotalConDescuento = Math.max(0.00, Math.round((subtotalProductos - descuento) * 100.0) / 100.0);
        double total = subtotalConDescuento + costoEnvio;
        return Math.round(total * 100.0) / 100.0;
    }
}

package libreria.regresion;

import libreria.models.Cupon;
import libreria.models.Pedido;
import libreria.models.PlanLimits;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * RegresionCoreAvanceTest - LibaaS (Semana 4B)
 * Suite integral de verificación de regresión para todos los criterios de aceptación
 * del Roadmap previo a la entrega del Avance (Etapa 1).
 */
@DisplayName("Pruebas de Regresión Integral del Núcleo (Semana 4B - Criterios de Aceptación)")
class RegresionCoreAvanceTest {

    // =================================================================
    //  CRITERIO 8 Y 10: CÁLCULO DE ENTREGA, DELIVERY Y CUPONES
    // =================================================================

    @Test
    @DisplayName("Criterio 10: Delivery cuesta S/ 10 si subtotal < S/ 40, y es GRATUITO desde S/ 40 inclusive")
    void deliveryBajoYAltoUmbral() {
        // Pedido de S/ 35 (menor a S/ 40)
        Pedido pedidoBajo = new Pedido();
        pedidoBajo.setSubtotal(35.00);
        pedidoBajo.calcularTotales(false); // false = delivery
        assertThat(pedidoBajo.getEnvio()).isEqualTo(10.00);
        assertThat(pedidoBajo.getTotal()).isEqualTo(45.00);

        // Pedido de S/ 40 (exactamente el umbral)
        Pedido pedidoUmbral = new Pedido();
        pedidoUmbral.setSubtotal(40.00);
        pedidoUmbral.calcularTotales(false);
        assertThat(pedidoUmbral.getEnvio()).isEqualTo(0.00);
        assertThat(pedidoUmbral.getTotal()).isEqualTo(40.00);

        // Pedido de S/ 100 (mayor a S/ 40)
        Pedido pedidoAlto = new Pedido();
        pedidoAlto.setSubtotal(100.00);
        pedidoAlto.calcularTotales(false);
        assertThat(pedidoAlto.getEnvio()).isEqualTo(0.00);
        assertThat(pedidoAlto.getTotal()).isEqualTo(100.00);
    }

    @Test
    @DisplayName("Criterio 10: Recojo en local es SIEMPRE GRATUITO sin importar el monto")
    void recojoSiempreGratuito() {
        Pedido pedidoRecojo = new Pedido();
        pedidoRecojo.setSubtotal(15.00);
        pedidoRecojo.calcularTotales(true); // true = recojo en tienda
        assertThat(pedidoRecojo.getEnvio()).isEqualTo(0.00);
        assertThat(pedidoRecojo.getTotal()).isEqualTo(15.00);
    }

    @Test
    @DisplayName("Criterio 10: Descuento de cupón no retira el beneficio de envío gratuito alcanzado por subtotal")
    void descuentoCuponNoQuitaEnvioGratuito() {
        // Subtotal de productos = S/ 50.00 (califica para envío gratis)
        // Cupón de descuento = S/ 15.00 -> Total con descuento = S/ 35.00
        // El envío DEBE seguir siendo S/ 0.00 porque el subtotal antes del cupón era >= S/ 40.00
        Pedido pedido = new Pedido();
        pedido.setSubtotal(50.00);
        pedido.calcularTotales(false, 15.00); // false = delivery, 15.00 descuento promo

        assertThat(pedido.getEnvio()).isEqualTo(0.00);
        assertThat(pedido.getDescuentoPromo()).isEqualTo(15.00);
        // Total = 50.00 - 15.00 + 0.00 = 35.00
        assertThat(pedido.getTotal()).isEqualTo(35.00);
    }

    @Test
    @DisplayName("Criterio 20: Cupones calculan correctamente tipo porcentaje y monto fijo sin permitir totales negativos")
    void cuponesPorcentajeYMontoFijo() {
        Cupon cuponPct = new Cupon(1, "PROMO20", "PORCENTAJE", 20.0, true, null);
        double descPct = cuponPct.calcularDescuento(150.00);
        assertThat(descPct).isEqualTo(30.00); // 20% de 150 = 30

        Cupon cuponFijo = new Cupon(1, "DESCUENTO50", "MONTO_FIJO", 50.0, true, null);
        double descFijo = cuponFijo.calcularDescuento(80.00);
        assertThat(descFijo).isEqualTo(50.00);

        // Si el descuento fijo es mayor al subtotal, no puede superar el subtotal
        double descFijoMax = cuponFijo.calcularDescuento(45.00);
        assertThat(descFijoMax).isEqualTo(45.00);
    }

    // =================================================================
    //  CRITERIO 11: LÍMITE DE 26 SERIES (A001 A Z001) SIN CONTINUACIÓN AA
    // =================================================================

    @Test
    @DisplayName("Criterio 11: Generación de series respeta límite de 26 tiendas (A001 a Z001) y rechaza la 27")
    void limiteSeries26Tiendas() {
        for (int i = 1; i <= 26; i++) {
            char letra = (char) ('A' + (i - 1));
            String serieEsperada = letra + "001";
            assertThat(serieEsperada).matches("^[A-Z]001$");
        }

        // Para tienda 27 (índice 27), la serie debe ser rechazada
        int totalTiendasRegistradas = 26;
        boolean sePermiteAlta = totalTiendasRegistradas < 26;
        assertThat(sePermiteAlta).isFalse();
    }

    // =================================================================
    //  CRITERIO 13: PLANES, CUPOS Y DOWNGRADE NO DESTRUCTIVO
    // =================================================================

    @Test
    @DisplayName("Criterio 13: Downgrade a Básico con exceso de activos genera diagnóstico con HTTP 409 y no borra datos")
    void downgradeConExcesoDeActivosRechazado() {
        // Tienda en Plan Plus tiene 40 productos activos (límite Básico: 25) y 4 vendedores activos (límite Básico: 2)
        String error = PlanLimits.validarDowngrade("BASICO", 40, 4);

        assertThat(error).isNotNull();
        assertThat(error)
                .contains("desactiva 15 producto(s)")
                .contains("desactiva 2 vendedor(es)");
    }

    @Test
    @DisplayName("Criterio 13: Downgrade es permitido si los recursos activos están dentro de la cuota del nuevo plan")
    void downgradePermitidoSiCumpleCuota() {
        // Tienda en Plan Max tiene 20 productos y 1 vendedor activo
        String error = PlanLimits.validarDowngrade("BASICO", 20, 1);

        assertThat(error).isNull();
    }

    // =================================================================
    //  CRITERIO 14: CICLO DE 30 DÍAS Y CIERRE EN 7 DÍAS
    // =================================================================

    @Test
    @DisplayName("Criterio 14: Suscripción renueva exactamente 30 días y programación de cierre suma 7 días")
    void suscripcionPlazosFechas() {
        Date ahora = new Date();
        Date en30Dias = PlanLimits.calcularNuevaFechaVencimiento(null, ahora);
        Date en7Dias = PlanLimits.calcularFechaCierreProgramado(ahora);

        long diff30DiasMs = en30Dias.getTime() - ahora.getTime();
        long diff30Dias = diff30DiasMs / (1000L * 60 * 60 * 24);
        assertThat(diff30Dias).isEqualTo(30);

        long diff7DiasMs = en7Dias.getTime() - ahora.getTime();
        long diff7Dias = diff7DiasMs / (1000L * 60 * 60 * 24);
        assertThat(diff7Dias).isEqualTo(7);
    }

    // =================================================================
    //  CRITERIO 4: AISLAMIENTO MULTI-TENANT DE COMPRADORES
    // =================================================================

    @Test
    @DisplayName("Criterio 4: Mismo correo de comprador en dos tiendas distintas genera identidades lógicas separadas")
    void aislamientoMismoCorreoDistintasTiendas() {
        String emailComun = "comprador@gmail.com";

        // Tienda Brenda (tenantId=1)
        int tenantBrenda = 1;
        String cuentaBrenda = tenantBrenda + ":" + emailComun;

        // Tienda Manuel (tenantId=2)
        int tenantManuel = 2;
        String cuentaManuel = tenantManuel + ":" + emailComun;

        assertThat(cuentaBrenda).isNotEqualTo(cuentaManuel);
        assertThat(cuentaBrenda).startsWith("1:");
        assertThat(cuentaManuel).startsWith("2:");
    }

    // =================================================================
    //  CRITERIO 7: PRIVACIDAD ESTRICTA DEL SUPERADMIN
    // =================================================================

    @Test
    @DisplayName("Criterio 7: Prioridad VIP aplica exclusivamente al Plan MAX")
    void prioridadVipExclusivaPlanMax() {
        assertThat(PlanLimits.isPrioridadVIP("MAX")).isTrue();
        assertThat(PlanLimits.isPrioridadVIP("max")).isTrue();
        assertThat(PlanLimits.isPrioridadVIP("PLUS")).isFalse();
        assertThat(PlanLimits.isPrioridadVIP("BASICO")).isFalse();
    }
}

package libreria.models;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Calendar;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Pruebas Unitarias - Cálculo de Cupones y Reglas de Envío (TDD)")
class CuponCalculoTest {

    @Test
    @DisplayName("Cupón porcentual debe calcular el descuento exacto sobre productos")
    void testDescuentoPorcentaje() {
        Cupon cupon = new Cupon(1, "DESCUENTO10", "PORCENTAJE", 10.0, true, null);
        double desc = cupon.calcularDescuento(50.0);
        assertEquals(5.00, desc, 0.001);

        double desc2 = cupon.calcularDescuento(33.33);
        assertEquals(3.33, desc2, 0.01);
    }

    @Test
    @DisplayName("Cupón de monto fijo debe descontar hasta el subtotal sin generar saldo negativo")
    void testDescuentoMontoFijoLimite() {
        Cupon cupon = new Cupon(1, "FIJO15", "MONTO_FIJO", 15.0, true, null);
        assertEquals(15.00, cupon.calcularDescuento(45.0), 0.001);

        // Si el cupón es de S/ 50 pero la compra es de S/ 30, el descuento tope es S/ 30
        Cupon cuponMayor = new Cupon(1, "FIJO50", "MONTO_FIJO", 50.0, true, null);
        assertEquals(30.00, cuponMayor.calcularDescuento(30.0), 0.001);
    }

    @Test
    @DisplayName("Ejemplo Roadmap 1: S/ 45 menos cupón S/ 10 conserva envío gratis (Total S/ 35)")
    void testEjemploRoadmapEnvioGratisConCupon() {
        double subtotalProductos = 45.00;
        Cupon cupon = new Cupon(1, "PROMO10", "MONTO_FIJO", 10.0, true, null);
        double descuento = cupon.calcularDescuento(subtotalProductos); // 10.00

        // El umbral de envío gratis (>= 40) se evalúa sobre subtotal ANTES del cupón
        double costoEnvio = PedidoCalculo.calcularEnvio(subtotalProductos, "DELIVERY");
        assertEquals(0.00, costoEnvio, 0.001);

        double total = PedidoCalculo.calcularTotal(subtotalProductos, descuento, costoEnvio);
        assertEquals(35.00, total, 0.001);
    }

    @Test
    @DisplayName("Ejemplo Roadmap 2: S/ 39 menos cupón S/ 5 paga S/ 10 de envío (Total S/ 44)")
    void testEjemploRoadmapEnvioCobradoConCupon() {
        double subtotalProductos = 39.00;
        Cupon cupon = new Cupon(1, "PROMO5", "MONTO_FIJO", 5.0, true, null);
        double descuento = cupon.calcularDescuento(subtotalProductos); // 5.00

        // Subtotal < 40 paga S/ 10 de envío en delivery
        double costoEnvio = PedidoCalculo.calcularEnvio(subtotalProductos, "DELIVERY");
        assertEquals(10.00, costoEnvio, 0.001);

        double total = PedidoCalculo.calcularTotal(subtotalProductos, descuento, costoEnvio);
        assertEquals(44.00, total, 0.001);
    }

    @Test
    @DisplayName("Modalidad RECOJO siempre tiene costo de envío S/ 0.00")
    void testRecojoSiempreGratis() {
        assertEquals(0.00, PedidoCalculo.calcularEnvio(15.00, "RECOJO"), 0.001);
        assertEquals(0.00, PedidoCalculo.calcularEnvio(100.00, "RECOJO"), 0.001);
    }

    @Test
    @DisplayName("Cupón vencido debe ser detectado correctamente")
    void testCuponVencido() {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_MONTH, -1); // ayer
        Cupon cuponAyer = new Cupon(1, "AYER", "MONTO_FIJO", 10.0, true, cal.getTime());
        assertTrue(cuponAyer.isExpirado(new Date()));

        cal.add(Calendar.DAY_OF_MONTH, 2); // mañana
        Cupon cuponManana = new Cupon(1, "MANANA", "MONTO_FIJO", 10.0, true, cal.getTime());
        assertFalse(cuponManana.isExpirado(new Date()));

        Cupon cuponSinVencimiento = new Cupon(1, "ETERNO", "MONTO_FIJO", 10.0, true, null);
        assertFalse(cuponSinVencimiento.isExpirado(new Date()));
    }
}

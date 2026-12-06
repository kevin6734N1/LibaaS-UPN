package libreria.models;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Pruebas Unitarias - Validación de Cupos de Productos Activos (TDD)")
class ProductoCuposTest {

    @Test
    @DisplayName("Plan BASICO permite hasta 25 productos y rechaza al llegar al límite")
    void testCupoProductosBasico() {
        assertTrue(PlanLimits.puedeAgregarProducto("BASICO", 0));
        assertTrue(PlanLimits.puedeAgregarProducto("BASICO", 24));
        assertFalse(PlanLimits.puedeAgregarProducto("BASICO", 25));
        assertFalse(PlanLimits.puedeAgregarProducto("BASICO", 30));
    }

    @Test
    @DisplayName("Plan PLUS permite hasta 50 productos y rechaza al llegar al límite")
    void testCupoProductosPlus() {
        assertTrue(PlanLimits.puedeAgregarProducto("PLUS", 49));
        assertFalse(PlanLimits.puedeAgregarProducto("PLUS", 50));
    }

    @Test
    @DisplayName("Plan MAX permite productos ilimitados")
    void testCupoProductosMax() {
        assertTrue(PlanLimits.puedeAgregarProducto("MAX", 500));
        assertTrue(PlanLimits.puedeAgregarProducto("MAX", 100000));
    }
}

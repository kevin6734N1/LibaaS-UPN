package libreria.models;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Pruebas Unitarias - Reglas y Cupos de Planes SaaS (TDD)")
class PlanLimitsTest {

    @Test
    @DisplayName("Plan BASICO debe limitar a 25 productos y 2 vendedores activos")
    void testPlanBasicoLimites() {
        assertEquals(25, PlanLimits.getMaxProductos("BASICO"));
        assertEquals(2, PlanLimits.getMaxVendedores("BASICO"));

        assertTrue(PlanLimits.puedeAgregarProducto("BASICO", 24));
        assertFalse(PlanLimits.puedeAgregarProducto("BASICO", 25));
        assertFalse(PlanLimits.puedeAgregarProducto("BASICO", 26));

        assertTrue(PlanLimits.puedeAgregarVendedor("BASICO", 1));
        assertFalse(PlanLimits.puedeAgregarVendedor("BASICO", 2));
    }

    @Test
    @DisplayName("Plan PLUS debe limitar a 50 productos y 5 vendedores activos")
    void testPlanPlusLimites() {
        assertEquals(50, PlanLimits.getMaxProductos("PLUS"));
        assertEquals(5, PlanLimits.getMaxVendedores("PLUS"));

        assertTrue(PlanLimits.puedeAgregarProducto("PLUS", 49));
        assertFalse(PlanLimits.puedeAgregarProducto("PLUS", 50));

        assertTrue(PlanLimits.puedeAgregarVendedor("PLUS", 4));
        assertFalse(PlanLimits.puedeAgregarVendedor("PLUS", 5));
    }

    @Test
    @DisplayName("Plan MAX debe permitir productos sin limite comercial y 10 vendedores activos")
    void testPlanMaxLimites() {
        assertEquals(Integer.MAX_VALUE, PlanLimits.getMaxProductos("MAX"));
        assertEquals(10, PlanLimits.getMaxVendedores("MAX"));

        assertTrue(PlanLimits.puedeAgregarProducto("MAX", 1000));
        assertTrue(PlanLimits.puedeAgregarProducto("MAX", 50000));

        assertTrue(PlanLimits.puedeAgregarVendedor("MAX", 9));
        assertFalse(PlanLimits.puedeAgregarVendedor("MAX", 10));
    }

    @ParameterizedTest
    @CsvSource({
            "null",
            "''",
            "'DESCONOCIDO'",
            "'INVALIDO'"
    })
    @DisplayName("Planes no reconocidos o nulos deben aplicar por defecto los limites de BASICO")
    void testPlanesDesconocidosFallbackBasico(String plan) {
        String testPlan = "null".equals(plan) ? null : plan;
        assertEquals(25, PlanLimits.getMaxProductos(testPlan));
        assertEquals(2, PlanLimits.getMaxVendedores(testPlan));
    }
}

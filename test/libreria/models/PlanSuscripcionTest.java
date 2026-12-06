package libreria.models;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Calendar;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Pruebas Unitarias - Suscripción, Ciclo de 30 Días, Downgrades y Cierre Programado")
class PlanSuscripcionTest {

    @Test
    @DisplayName("Precios y tipo de soporte simulados por plan según el Roadmap")
    void testPreciosYTipoSoportePorPlan() {
        assertEquals(10.0, PlanLimits.getPrecioMensual("BASICO"));
        assertEquals(25.0, PlanLimits.getPrecioMensual("PLUS"));
        assertEquals(60.0, PlanLimits.getPrecioMensual("MAX"));

        assertFalse(PlanLimits.isPrioridadVIP("BASICO"));
        assertFalse(PlanLimits.isPrioridadVIP("PLUS"));
        assertTrue(PlanLimits.isPrioridadVIP("MAX"));

        assertEquals("Normal", PlanLimits.getSoporteTipo("BASICO"));
        assertEquals("Normal", PlanLimits.getSoporteTipo("PLUS"));
        assertEquals("Prioridad VIP", PlanLimits.getSoporteTipo("MAX"));
    }

    @Test
    @DisplayName("Downgrade de MAX a PLUS es permitido si productos <= 50 y vendedores <= 5")
    void testDowngradeValido() {
        String error = PlanLimits.validarDowngrade("PLUS", 40, 3);
        assertNull(error, "Downgrade válido no debe retornar error");

        String errorBasico = PlanLimits.validarDowngrade("BASICO", 20, 2);
        assertNull(errorBasico, "Downgrade a Básico con 20 prod y 2 vend debe ser válido");
    }

    @Test
    @DisplayName("Downgrade es rechazado si los productos activos actuales superan el cupo del nuevo plan")
    void testDowngradeRechazadoPorExcesoProductos() {
        // En Plus con 35 productos, intenta bajar a Básico (máx 25)
        String error = PlanLimits.validarDowngrade("BASICO", 35, 1);
        assertNotNull(error);
        assertThat(error).contains("productos activos");
        assertThat(error).contains("máximo permitido: 25");
        assertThat(error).contains("desactiva 10");
    }

    @Test
    @DisplayName("Downgrade es rechazado si los vendedores activos actuales superan el cupo del nuevo plan")
    void testDowngradeRechazadoPorExcesoVendedores() {
        // En Max con 6 vendedores, intenta bajar a Plus (máx 5)
        String error = PlanLimits.validarDowngrade("PLUS", 30, 6);
        assertNotNull(error);
        assertThat(error).contains("vendedores activos");
        assertThat(error).contains("máximo permitido: 5");
        assertThat(error).contains("desactiva 1");
    }

    @Test
    @DisplayName("Renovación de plan suma 30 días desde el vencimiento si aún está vigente")
    void testRenovacionPlanVigenteSuma30Dias() {
        Calendar cal = Calendar.getInstance();
        Date ahora = cal.getTime();

        cal.add(Calendar.DAY_OF_MONTH, 10);
        Date vencimientoVigente = cal.getTime(); // vence en 10 días

        Date nuevoVencimiento = PlanLimits.calcularNuevaFechaVencimiento(vencimientoVigente, ahora);

        // Debe ser vencimientoVigente + 30 días = ahora + 40 días
        long diffMillis = nuevoVencimiento.getTime() - vencimientoVigente.getTime();
        long diffDias = diffMillis / (1000L * 60 * 60 * 24);
        assertEquals(30, diffDias);
    }

    @Test
    @DisplayName("Renovación de plan vencido suma 30 días desde hoy")
    void testRenovacionPlanVencidoSuma30DiasDesdeHoy() {
        Calendar cal = Calendar.getInstance();
        Date ahora = cal.getTime();

        cal.add(Calendar.DAY_OF_MONTH, -5);
        Date vencimientoPasado = cal.getTime(); // venció hace 5 días

        Date nuevoVencimiento = PlanLimits.calcularNuevaFechaVencimiento(vencimientoPasado, ahora);

        long diffMillis = nuevoVencimiento.getTime() - ahora.getTime();
        long diffDias = diffMillis / (1000L * 60 * 60 * 24);
        assertEquals(30, diffDias);
    }

    @Test
    @DisplayName("Decisión 'No renovar' programa el cierre definitivo exactamente a 7 días desde hoy")
    void testCierreProgramadoASieteDias() {
        Date ahora = new Date();
        Date fechaCierre = PlanLimits.calcularFechaCierreProgramado(ahora);

        long diffMillis = fechaCierre.getTime() - ahora.getTime();
        long diffDias = diffMillis / (1000L * 60 * 60 * 24);
        assertEquals(7, diffDias);
    }

    @Test
    @DisplayName("Modelo Tenant evalúa correctamente estados de suscripción y cierre programado")
    void testModeloTenantSuscripcion() {
        Tenant t = new Tenant();
        t.setPlan("MAX");

        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_MONTH, 15);
        t.setFechaVencimientoPlan(cal.getTime());

        assertFalse(t.isPlanVencido());
        assertFalse(t.isCierreProgramado());

        // Simular vencido
        cal.add(Calendar.DAY_OF_MONTH, -20); // venció hace 5 días
        t.setFechaVencimientoPlan(cal.getTime());
        assertTrue(t.isPlanVencido());

        // Simular cierre programado
        Calendar calCierre = Calendar.getInstance();
        calCierre.add(Calendar.DAY_OF_MONTH, 6);
        t.setFechaCierreProgramado(calCierre.getTime());
        assertTrue(t.isCierreProgramado());
        assertThat(t.getDiasRestantesCierre()).isBetween(5, 7);
    }
}

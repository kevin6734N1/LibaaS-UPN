package libreria.util;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * C3 — pruebas causales de TenantContext (congeladas en etapa A).
 * Rojo causal: hoy getCurrentTenantId() devuelve 1 cuando no hay contexto.
 * Verde esperado: sin contexto lanza IllegalStateException; con contexto devuelve el id real.
 */
class TenantContextTest {

    @BeforeEach
    void setUp() {
        TenantContext.clear();
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("C3: sin contexto NO elige tienda por defecto — lanza IllegalStateException")
    void sinContextoLanzaYNoDevuelveTienda1() {
        assertThatThrownBy(TenantContext::getCurrentTenantId)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("contexto");
    }

    @Test
    @DisplayName("C3: con contexto fijo devuelve el id correcto de la tienda")
    void conContextoDevuelveElIdCorrecto() {
        TenantContext.setCurrentTenantId(7);
        assertThat(TenantContext.getCurrentTenantId()).isEqualTo(7);
        assertThat(TenantContext.getCurrentTenant().getId()).isEqualTo(7);
    }

    @Test
    @DisplayName("C3: tras clear() la consulta también lanza")
    void trasClearVuelveALanzar() {
        TenantContext.setCurrentTenantId(2);
        assertThat(TenantContext.getCurrentTenantId()).isEqualTo(2);
        TenantContext.clear();
        assertThatThrownBy(TenantContext::getCurrentTenantId)
                .isInstanceOf(IllegalStateException.class);
    }
}

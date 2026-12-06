package libreria.multitenant;

import libreria.dao.AdministradorDAO;
import libreria.dao.TenantDAO;
import libreria.models.Tenant;
import libreria.servlets.AltaTiendaDTO;
import libreria.util.TenantService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@DisplayName("Pruebas Unitarias - Servicio de Alta de Tiendas LibaaS (TDD)")
class TenantServiceTest {

    private TenantDAO tenantDAOMock;
    private AdministradorDAO adminDAOMock;
    private TenantService tenantService;

    @BeforeEach
    void setUp() {
        tenantDAOMock = mock(TenantDAO.class);
        adminDAOMock = mock(AdministradorDAO.class);
        tenantService = new TenantService(tenantDAOMock, adminDAOMock);
    }

    @Test
    @DisplayName("Debe rechazar slug inválido con caracteres especiales o espacios")
    void testRechazarSlugInvalido() {
        AltaTiendaDTO dto = new AltaTiendaDTO();
        dto.setSlug("tienda brenda!");
        dto.setNombreTienda("Librería Brenda");
        dto.setNombreAdmin("Brenda");
        dto.setEmailAdmin("brenda@tienda.pe");
        dto.setPasswordAdmin("password123");

        TenantService.ResultadoAlta res = tenantService.registrarTienda(dto);
        assertFalse(res.isExito());
        assertTrue(res.getMensaje().toLowerCase().contains("slug"));
        verify(tenantDAOMock, never()).guardar(any());
    }

    @Test
    @DisplayName("Debe rechazar slug reservado de la plataforma")
    void testRechazarSlugReservado() {
        AltaTiendaDTO dto = new AltaTiendaDTO();
        dto.setSlug("health");
        dto.setNombreTienda("Health Books");
        dto.setNombreAdmin("Doctor");
        dto.setEmailAdmin("doc@health.pe");
        dto.setPasswordAdmin("password123");

        TenantService.ResultadoAlta res = tenantService.registrarTienda(dto);
        assertFalse(res.isExito());
        assertTrue(res.getMensaje().toLowerCase().contains("reservado"));
        verify(tenantDAOMock, never()).guardar(any());
    }

    @Test
    @DisplayName("Debe rechazar si el slug ya existe")
    void testRechazarSlugDuplicado() {
        AltaTiendaDTO dto = new AltaTiendaDTO();
        dto.setSlug("brenda");
        dto.setNombreTienda("Librería Brenda 2");
        dto.setNombreAdmin("Brenda");
        dto.setEmailAdmin("brenda2@tienda.pe");
        dto.setPasswordAdmin("password123");

        when(tenantDAOMock.buscarPorSlug("brenda")).thenReturn(new Tenant(1, "brenda", "Librería Brenda", "A001"));

        TenantService.ResultadoAlta res = tenantService.registrarTienda(dto);
        assertFalse(res.isExito());
        assertTrue(res.getMensaje().toLowerCase().contains("ya está en uso"));
        verify(tenantDAOMock, never()).guardar(any());
    }

    @Test
    @DisplayName("Debe rechazar si faltan campos obligatorios")
    void testRechazarCamposFaltantes() {
        AltaTiendaDTO dto = new AltaTiendaDTO();
        dto.setSlug("nuevatienda");
        // falta nombreTienda, admin, etc.

        TenantService.ResultadoAlta res = tenantService.registrarTienda(dto);
        assertFalse(res.isExito());
        assertTrue(res.getMensaje().toLowerCase().contains("obligatorio"));
    }

    @Test
    @DisplayName("Debe sanitizar slug a minúsculas y permitir slug válido con guiones")
    void testSlugValidoNormalizado() {
        assertTrue(TenantService.esSlugValido("mi-libreria-2026"));
        assertTrue(TenantService.esSlugValido("tienda1"));
        assertFalse(TenantService.esSlugValido("tienda_con_guion_bajo"));
        assertFalse(TenantService.esSlugValido("-tienda"));
        assertFalse(TenantService.esSlugValido("tienda-"));
        assertFalse(TenantService.esSlugValido("admin")); // reservado
    }
}

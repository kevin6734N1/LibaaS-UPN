package libreria.util;

import libreria.models.Tenant;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TenantBrandingTest {
    private Tenant tienda(String logo) {
        Tenant tenant = new Tenant(3, "demo-a", "Horizonte", "A001");
        tenant.setLogoUrl(logo);
        return tenant;
    }

    @Test void logoConfiguradoUsaLaMismaRutaDesdeCualquierPagina() {
        assertEquals("/LibaaS/uploads/3/mi-logo.png", TenantBranding.logoUrl(tienda("uploads/3/mi-logo.png"), "/LibaaS"));
        assertEquals("/LibaaS/images/logo.jpg", TenantBranding.logoUrl(tienda("images/logo.jpg"), "/LibaaS"));
    }
    @Test void ausenciaDeLogoConservaIconoPredeterminado() {
        assertEquals("/LibaaS/images/libro-logo.png", TenantBranding.logoUrl(null, "/LibaaS"));
        assertEquals("/images/libro-logo.png", TenantBranding.logoUrl(tienda(""), ""));
    }
    @Test void noUsaLogosDeOtraTiendaNiRutasInseguras() {
        for (String logo : new String[]{"uploads/4/logo.png", "images/../logo.png", "javascript:alert(1)", "https://otro.test/logo.png", "images/\"logo.png"}) {
            assertEquals("/LibaaS/images/libro-logo.png", TenantBranding.logoUrl(tienda(logo), "/LibaaS"));
        }
    }
    @Test void colorPersonalizadoSeValidaAntesDeInsertarloEnCss() {
        Tenant tenant = tienda(null);
        tenant.setColorPrimario(" #12c477 ");
        assertEquals("#12c477", TenantBranding.colorPrimario(tenant));
        tenant.setColorPrimario("red;}</style><script>alert(1)</script>");
        assertEquals("#0d6efd", TenantBranding.colorPrimario(tenant));
    }
}

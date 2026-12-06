package libreria.util;

import libreria.models.Tenant;

/** Identidad visual común de la tienda, independiente de la página actual. */
public final class TenantBranding {
    private TenantBranding() {}

    public static String logoUrl(Tenant tenant, String contextPath) {
        String logo = tenant != null ? tenant.getLogoUrl() : null;
        if (logo == null || !logo.matches("(?:images/[A-Za-z0-9_./-]+|uploads/" +
                (tenant != null ? tenant.getId() : 0) + "/[A-Za-z0-9_-]+)\\.(?:png|jpg|jpeg)") || logo.contains("..")) {
            logo = "images/libro-logo.png";
        }
        return contextPath + "/" + logo;
    }

    public static String colorPrimario(Tenant tenant) {
        String color = tenant != null ? tenant.getColorPrimario() : null;
        return UploadService.esColorHexValido(color) ? color.trim() : "#0d6efd";
    }
}

package libreria.models;

import java.util.Date;

/**
 * Modelo Tenant - LibaaS
 * Representa una tienda o libreria dentro de la plataforma multi-tenant.
 */
public class Tenant {

    private int     id;
    private String  slug;
    private String  nombre;
    private String  direccion;
    private String  telefono;
    private String  emailContacto;
    private String  logoUrl;
    private String  colorPrimario = "#0d6efd";
    private String  colorSecundario = "#6c757d";
    private boolean deliveryActivo;
    private boolean cuponesActivos;
    private boolean activo = true;
    private String  plan = "BASICO";
    private String  serie;
    private int     ultimoCorrelativo;
    private Date    fechaCreacion;
    private Date    fechaVencimientoPlan;
    private String  estadoSuscripcion = "VIGENTE";
    private Date    fechaCierreProgramado;

    public Tenant() {}

    public Tenant(int id, String slug, String nombre, String serie) {
        this.id = id;
        this.slug = slug;
        this.nombre = nombre;
        this.serie = serie;
    }

    // Getters
    public int getId() { return id; }
    public String getSlug() { return slug; }
    public String getNombre() { return nombre; }
    public String getDireccion() { return direccion; }
    public String getTelefono() { return telefono; }
    public String getEmailContacto() { return emailContacto; }
    public String getLogoUrl() { return logoUrl; }
    public String getColorPrimario() { return colorPrimario; }
    public String getColorSecundario() { return colorSecundario; }
    public boolean isDeliveryActivo() { return deliveryActivo; }
    public boolean isCuponesActivos() { return cuponesActivos; }
    public boolean isActivo() { return activo; }
    public String getPlan() { return plan; }
    public String getSerie() { return serie; }
    public int getUltimoCorrelativo() { return ultimoCorrelativo; }
    public Date getFechaCreacion() { return fechaCreacion; }
    public Date getFechaVencimientoPlan() { return fechaVencimientoPlan; }
    public String getEstadoSuscripcion() { return estadoSuscripcion; }
    public Date getFechaCierreProgramado() { return fechaCierreProgramado; }

    // Setters
    public void setId(int id) { this.id = id; }
    public void setSlug(String slug) { this.slug = slug; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public void setDireccion(String direccion) { this.direccion = direccion; }
    public void setTelefono(String telefono) { this.telefono = telefono; }
    public void setEmailContacto(String emailContacto) { this.emailContacto = emailContacto; }
    public void setLogoUrl(String logoUrl) { this.logoUrl = logoUrl; }
    public void setColorPrimario(String colorPrimario) { this.colorPrimario = colorPrimario; }
    public void setColorSecundario(String colorSecundario) { this.colorSecundario = colorSecundario; }
    public void setDeliveryActivo(boolean deliveryActivo) { this.deliveryActivo = deliveryActivo; }
    public void setCuponesActivos(boolean cuponesActivos) { this.cuponesActivos = cuponesActivos; }
    public void setActivo(boolean activo) { this.activo = activo; }
    public void setPlan(String plan) { this.plan = plan; }
    public void setSerie(String serie) { this.serie = serie; }
    public void setUltimoCorrelativo(int ultimoCorrelativo) { this.ultimoCorrelativo = ultimoCorrelativo; }
    public void setFechaCreacion(Date fechaCreacion) { this.fechaCreacion = fechaCreacion; }
    public void setFechaVencimientoPlan(Date fechaVencimientoPlan) { this.fechaVencimientoPlan = fechaVencimientoPlan; }
    public void setEstadoSuscripcion(String estadoSuscripcion) { this.estadoSuscripcion = estadoSuscripcion; }
    public void setFechaCierreProgramado(Date fechaCierreProgramado) { this.fechaCierreProgramado = fechaCierreProgramado; }

    // Helpers Semana 3B
    public boolean isPlanVencido() {
        if ("VENCIDA".equalsIgnoreCase(estadoSuscripcion)) return true;
        if (fechaVencimientoPlan == null) return false;
        return new Date().after(fechaVencimientoPlan);
    }

    public boolean isCierreProgramado() {
        return fechaCierreProgramado != null;
    }

    public int getDiasRestantesCierre() {
        if (fechaCierreProgramado == null) return 0;
        long diff = fechaCierreProgramado.getTime() - System.currentTimeMillis();
        if (diff <= 0) return 0;
        return (int) Math.ceil(diff / (1000.0 * 60 * 60 * 24));
    }

    public int getDiasRestantesPlan() {
        if (fechaVencimientoPlan == null) return 0;
        long diff = fechaVencimientoPlan.getTime() - System.currentTimeMillis();
        if (diff <= 0) return 0;
        return (int) Math.ceil(diff / (1000.0 * 60 * 60 * 24));
    }

    @Override
    public String toString() {
        return "Tenant{id=" + id + ", slug='" + slug + "', nombre='" + nombre + "', serie='" + serie + "'}";
    }
}

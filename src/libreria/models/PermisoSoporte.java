package libreria.models;

import java.util.Date;

/**
 * Modelo PermisoSoporte - LibaaS (Semana 3B)
 * Representa una autorización temporal y revocable otorgada por el administrador de una tienda
 * a un SuperAdmin específico para realizar tareas de soporte técnico.
 * 
 * Reglas acordadas:
 * - Duración fija de 1 hora.
 * - Concesión específica por tenant y SuperAdmin.
 * - Revocación inmediata en cualquier momento por el dueño de la tienda.
 * - Registro auditable sin contraseñas ni datos personales privados.
 */
public class PermisoSoporte {

    public static final String ALCANCE_DIAGNOSTICO = "DIAGNOSTICO_LECTURA";
    public static final String ALCANCE_OPERATIVO = "SOPORTE_OPERATIVO";

    private int id;
    private int tenantId;
    private int superadminId;
    private String superadminNombre;
    private Date fechaInicio;
    private Date fechaFin;
    private String alcance = ALCANCE_DIAGNOSTICO;
    private Date revocadoAt;
    private String motivo;
    private Date createdAt;

    public PermisoSoporte() {
        this.createdAt = new Date();
    }

    public PermisoSoporte(int tenantId, int superadminId, Date fechaInicio, Date fechaFin, String alcance, String motivo) {
        this.tenantId = tenantId;
        this.superadminId = superadminId;
        this.fechaInicio = fechaInicio;
        this.fechaFin = fechaFin;
        this.alcance = (alcance != null && !alcance.isBlank()) ? alcance : ALCANCE_DIAGNOSTICO;
        this.motivo = motivo;
        this.createdAt = new Date();
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getTenantId() { return tenantId; }
    public void setTenantId(int tenantId) { this.tenantId = tenantId; }

    public int getSuperadminId() { return superadminId; }
    public void setSuperadminId(int superadminId) { this.superadminId = superadminId; }

    public String getSuperadminNombre() { return superadminNombre; }
    public void setSuperadminNombre(String superadminNombre) { this.superadminNombre = superadminNombre; }

    public Date getFechaInicio() { return fechaInicio; }
    public void setFechaInicio(Date fechaInicio) { this.fechaInicio = fechaInicio; }

    public Date getFechaFin() { return fechaFin; }
    public void setFechaFin(Date fechaFin) { this.fechaFin = fechaFin; }

    public String getAlcance() { return alcance; }
    public void setAlcance(String alcance) { this.alcance = alcance; }

    public Date getRevocadoAt() { return revocadoAt; }
    public void setRevocadoAt(Date revocadoAt) { this.revocadoAt = revocadoAt; }

    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }

    public Date getCreatedAt() { return createdAt; }
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }

    /**
     * Valida si el permiso de soporte está vigente en la fecha actual:
     * - No ha sido revocado.
     * - La fecha actual está dentro del rango [fechaInicio, fechaFin].
     */
    public boolean isVigente() {
        return isVigente(new Date());
    }

    public boolean isVigente(Date ahora) {
        if (revocadoAt != null) return false;
        Date ref = (ahora != null) ? ahora : new Date();
        if (fechaInicio != null && ref.before(fechaInicio)) return false;
        if (fechaFin != null && ref.after(fechaFin)) return false;
        return true;
    }

    public boolean isRevocado() {
        return revocadoAt != null;
    }

    public int getMinutosRestantes() {
        if (!isVigente()) return 0;
        long diff = fechaFin.getTime() - System.currentTimeMillis();
        if (diff <= 0) return 0;
        return (int) Math.ceil(diff / (1000.0 * 60));
    }
}

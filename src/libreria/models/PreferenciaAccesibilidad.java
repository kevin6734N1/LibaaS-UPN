package libreria.models;

import java.util.Date;

/**
 * PreferenciaAccesibilidad - LibaaS
 * Almacena las preferencias de adaptación visual (daltonismo / ODS10) por cliente y tienda.
 */
public class PreferenciaAccesibilidad {

    private int clienteId;
    private int tenantId;
    private String tipoDaltonismo = "ninguno"; // ninguno, protanopia, deuteranopia, tritanopia
    private boolean lecturaVozActiva = false;
    private Date fechaActualizacion;

    public PreferenciaAccesibilidad() {}

    public PreferenciaAccesibilidad(int clienteId, int tenantId, String tipoDaltonismo) {
        this.clienteId = clienteId;
        this.tenantId = tenantId;
        this.tipoDaltonismo = tipoDaltonismo;
    }

    public int getClienteId() { return clienteId; }
    public void setClienteId(int clienteId) { this.clienteId = clienteId; }

    public int getTenantId() { return tenantId; }
    public void setTenantId(int tenantId) { this.tenantId = tenantId; }

    public String getTipoDaltonismo() { return tipoDaltonismo; }
    public void setTipoDaltonismo(String tipoDaltonismo) { this.tipoDaltonismo = tipoDaltonismo; }

    public boolean isLecturaVozActiva() { return lecturaVozActiva; }
    public void setLecturaVozActiva(boolean lecturaVozActiva) { this.lecturaVozActiva = lecturaVozActiva; }

    public Date getFechaActualizacion() { return fechaActualizacion; }
    public void setFechaActualizacion(Date fechaActualizacion) { this.fechaActualizacion = fechaActualizacion; }
}

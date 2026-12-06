package libreria.models;

import java.util.Calendar;
import java.util.Date;
import java.util.TimeZone;

/**
 * Modelo Cupon - LibaaS
 * Representa un cupón de descuento por tenant.
 * Tipos admitidos:
 *  - PORCENTAJE (0 < valor <= 100)
 *  - MONTO_FIJO (valor > 0, descuenta hasta el subtotal sin saldo negativo)
 */
public class Cupon {

    private int tenantId;
    private String codigo;
    private String tipo; // "PORCENTAJE" | "MONTO_FIJO"
    private double valor;
    private boolean activo;
    private Date fechaExpiracion;
    private Date fechaCreacion;

    public Cupon() {
        this.activo = true;
        this.fechaCreacion = new Date();
    }

    public Cupon(int tenantId, String codigo, String tipo, double valor, boolean activo, Date fechaExpiracion) {
        this.tenantId = tenantId;
        this.codigo = codigo != null ? codigo.toUpperCase().trim() : null;
        this.tipo = tipo != null ? tipo.toUpperCase().trim() : "MONTO_FIJO";
        this.valor = valor;
        this.activo = activo;
        this.fechaExpiracion = fechaExpiracion;
        this.fechaCreacion = new Date();
    }

    public int getTenantId() {
        return tenantId;
    }

    public void setTenantId(int tenantId) {
        this.tenantId = tenantId;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo != null ? codigo.toUpperCase().trim() : null;
    }

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo != null ? tipo.toUpperCase().trim() : "MONTO_FIJO";
    }

    public double getValor() {
        return valor;
    }

    public void setValor(double valor) {
        this.valor = valor;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    public Date getFechaExpiracion() {
        return fechaExpiracion;
    }

    public void setFechaExpiracion(Date fechaExpiracion) {
        this.fechaExpiracion = fechaExpiracion;
    }

    public Date getFechaCreacion() {
        return fechaCreacion;
    }

    public void setFechaCreacion(Date fechaCreacion) {
        this.fechaCreacion = fechaCreacion;
    }

    /**
     * Calcula el monto de descuento en soles a partir del subtotal de productos.
     * El descuento no puede exceder el subtotal de productos ni generar saldo negativo.
     */
    public double calcularDescuento(double subtotalProductos) {
        if (subtotalProductos <= 0 || valor <= 0) {
            return 0.00;
        }

        double descuentoCalculado = 0.00;
        if ("PORCENTAJE".equalsIgnoreCase(tipo)) {
            descuentoCalculado = subtotalProductos * (valor / 100.0);
        } else {
            // MONTO_FIJO
            descuentoCalculado = valor;
        }

        // El descuento nunca puede superar el subtotal
        double descuentoFinal = Math.min(descuentoCalculado, subtotalProductos);
        return Math.round(descuentoFinal * 100.0) / 100.0;
    }

    /**
     * Verifica si el cupón está vencido a la fecha indicada.
     * Inclusivo hasta el final del día (23:59:59.999) en zona horaria America/Lima.
     */
    public boolean isExpirado(Date fechaReferencia) {
        if (fechaExpiracion == null) {
            return false;
        }
        Date ref = fechaReferencia != null ? fechaReferencia : new Date();

        Calendar calExp = Calendar.getInstance(TimeZone.getTimeZone("America/Lima"));
        calExp.setTime(fechaExpiracion);
        calExp.set(Calendar.HOUR_OF_DAY, 23);
        calExp.set(Calendar.MINUTE, 59);
        calExp.set(Calendar.SECOND, 59);
        calExp.set(Calendar.MILLISECOND, 999);

        return ref.after(calExp.getTime());
    }

    public boolean isExpirado() {
        return isExpirado(new Date());
    }

    /**
     * Valida si el cupón es utilizable actualmente: activo y no vencido.
     */
    public boolean isValido() {
        return activo && !isExpirado();
    }
}

package libreria.models;

import java.util.Date;
import java.util.List;

/**
 * Modelo Pedido - Librería Brenda
 */
public class Pedido {

    public enum Estado {
        PENDIENTE, CONFIRMADO, ENVIADO, ENTREGADO, CANCELADO
    }

    private String          id;
    private int             tenantId = 1;
    private String          clienteEmail;
    private Date            fecha;
    private Estado          estado;
    private List<ItemPedido> items;
    private double          subtotal;
    private double          descuento;
    private double          envio;
    private double          total;
    private String          direccionEntrega;
    private String          metodoPago;
    private String          tipoEntrega = "RECOJO";
    private String          codigoPromo;
    private String solicitudId;
    private String solicitudHash;
    private Tenant tiendaHistorica;
    public String getSolicitudId() { return solicitudId; }
    public void setSolicitudId(String value) { solicitudId = value; }
    public String getSolicitudHash() { return solicitudHash; }
    public void setSolicitudHash(String value) { solicitudHash = value; }
    public Tenant getTiendaHistorica() { return tiendaHistorica; }
    public void setTiendaHistorica(Tenant value) { tiendaHistorica = value; }
    private double          descuentoPromo;

    public Pedido() {
        this.fecha  = new Date();
        this.estado = Estado.PENDIENTE;
        this.id     = "PED-" + System.currentTimeMillis() + "-" + (int)(Math.random() * 9000 + 1000);
    }

    // ---- Getters ----
    public String           getId()              { return id; }
    public int              getTenantId()        { return tenantId; }
    public String           getClienteEmail()    { return clienteEmail; }
    public Date             getFecha()           { return fecha; }
    public Estado           getEstado()          { return estado; }
    public List<ItemPedido> getItems()           { return items; }
    public double           getSubtotal()        { return subtotal; }
    public double           getDescuento()       { return descuento; }
    public double           getEnvio()           { return envio; }
    public double           getTotal()           { return total; }
    public String           getDireccionEntrega(){ return direccionEntrega; }
    public String           getMetodoPago()      { return metodoPago; }
    public String           getTipoEntrega()     { return tipoEntrega; }
    public String           getCodigoPromo()     { return codigoPromo; }
    public double           getDescuentoPromo()  { return descuentoPromo; }

    // ---- Setters ----
    public void setId(String id)                         { this.id = id; }
    public void setTenantId(int tenantId)                { this.tenantId = tenantId; }
    public void setClienteEmail(String clienteEmail)     { this.clienteEmail = clienteEmail; }
    public void setFecha(Date fecha)                     { this.fecha = fecha; }
    public void setEstado(Estado estado)                 { this.estado = estado; }
    public void setItems(List<ItemPedido> items)         { this.items = items; }
    public void setSubtotal(double subtotal)             { this.subtotal = subtotal; }
    public void setDescuento(double descuento)           { this.descuento = descuento; }
    public void setEnvio(double envio)                   { this.envio = envio; }
    public void setTotal(double total)                   { this.total = total; }
    public void setDireccionEntrega(String dir)          { this.direccionEntrega = dir; }
    public void setMetodoPago(String metodoPago)         { this.metodoPago = metodoPago; }
    public void setTipoEntrega(String tipoEntrega)       { this.tipoEntrega = tipoEntrega; }
    public void setCodigoPromo(String codigoPromo)       { this.codigoPromo = codigoPromo; }
    public void setDescuentoPromo(double descuentoPromo) { this.descuentoPromo = descuentoPromo; }

    /** Calcula el subtotal sumando todos los ítems (sin descuentos ni envío). */
    public double calcularSubtotal() {
        if (items == null) return 0;
        this.subtotal = items.stream()
                .mapToDouble(i -> i.getPrecioUnitario() * i.getCantidad())
                .sum();
        return this.subtotal;
    }

    /**
     * Calcula los totales del pedido según las reglas de negocio de LibaaS:
     *  - Recojo en local: envío gratis (S/ 0.00).
     *  - Delivery: S/ 10.00 si el subtotal es menor a S/ 40.00; gratis (S/ 0.00) desde S/ 40.00 inclusive.
     *  - Descuento por cupón aplicado solo sobre productos (sin generar saldo negativo).
     *  - Total redondeado a 2 decimales.
     */
    public double calcularTotales(boolean esRecojo, double descuentoPromo) {
        this.tipoEntrega = esRecojo ? "RECOJO" : "DELIVERY";
        this.descuentoPromo = Math.max(0.0, Math.min(descuentoPromo, this.subtotal));
        this.descuento = this.descuentoPromo;
        this.envio = PedidoCalculo.calcularEnvio(this.subtotal, this.tipoEntrega);
        this.total = PedidoCalculo.calcularTotal(this.subtotal, this.descuento, this.envio);
        return this.total;
    }

    public double calcularTotales(boolean esRecojo) {
        return calcularTotales(esRecojo, 0.0);
    }

    /**
     * @deprecated Obsoleto desde Semana 1B. Los beneficios autodeclarados de ODS10
     * (15% estudiante y envio gratis por discapacidad) han sido eliminados por regla de negocio.
     * Ahora delega a calcularTotales(false) aplicando el umbral general de S/ 40.
     */
    @Deprecated
    public double aplicarBeneficiosODS10(boolean esEstudiante, boolean esDiscapacidad) {
        return calcularTotales(false);
    }

    /** Calcula el total sumando todos los ítems con delivery por defecto. */
    public double calcularTotal() {
        calcularSubtotal();
        return calcularTotales(false);
    }

    // ---- Clase interna ItemPedido ----
    public static class ItemPedido {
        private Producto producto;
        private int      cantidad;
        private double   precioUnitario;

        public ItemPedido(Producto producto, int cantidad) {
            this.producto       = producto;
            this.cantidad       = cantidad;
            this.precioUnitario = producto.getPrecio();
        }

        public Producto getProducto()        { return producto; }
        public int      getCantidad()        { return cantidad; }
        public double   getPrecioUnitario()  { return precioUnitario; }
        public double   getSubtotal()        { return precioUnitario * cantidad; }

        public void setCantidad(int cantidad)            { this.cantidad = cantidad; }
        public void setPrecioUnitario(double precio)     { this.precioUnitario = precio; }
    }
}

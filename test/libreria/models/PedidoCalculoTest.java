package libreria.models;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class PedidoCalculoTest {

    private Producto crearProducto(int id, String nombre, double precio) {
        Producto p = new Producto();
        p.setId(id);
        p.setNombre(nombre);
        p.setPrecio(precio);
        p.setActivo(true);
        return p;
    }

    @Test
    @DisplayName("calcularSubtotal suma exactamente el producto de precio unitario y cantidad")
    void calcularSubtotalConItems() {
        Pedido pedido = new Pedido();
        List<Pedido.ItemPedido> items = new ArrayList<>();
        items.add(new Pedido.ItemPedido(crearProducto(1, "Libro A", 25.50), 2));
        items.add(new Pedido.ItemPedido(crearProducto(2, "Cuaderno B", 12.00), 3));
        pedido.setItems(items);

        double subtotal = pedido.calcularSubtotal();

        // 25.50 * 2 + 12.00 * 3 = 51.00 + 36.00 = 87.00
        assertThat(subtotal).isCloseTo(87.00, within(0.001));
        assertThat(pedido.getSubtotal()).isCloseTo(87.00, within(0.001));
    }

    @Test
    @DisplayName("Delivery con subtotal menor a S/ 40 cobra S/ 10 de envío")
    void deliveryBajoUmbralDe40Cobra10Envio() {
        Pedido pedido = new Pedido();
        List<Pedido.ItemPedido> items = new ArrayList<>();
        items.add(new Pedido.ItemPedido(crearProducto(1, "Libro", 39.90), 1));
        pedido.setItems(items);
        pedido.calcularSubtotal();

        pedido.calcularTotales(false); // false = delivery (no recojo)

        assertThat(pedido.getSubtotal()).isCloseTo(39.90, within(0.001));
        assertThat(pedido.getEnvio()).isCloseTo(10.00, within(0.001));
        assertThat(pedido.getDescuento()).isCloseTo(0.00, within(0.001));
        assertThat(pedido.getTotal()).isCloseTo(49.90, within(0.001));
    }

    @Test
    @DisplayName("Delivery con subtotal exactamente S/ 40 tiene envío gratis (S/ 0)")
    void deliveryEnUmbralExactoDe40TieneEnvioGratis() {
        Pedido pedido = new Pedido();
        List<Pedido.ItemPedido> items = new ArrayList<>();
        items.add(new Pedido.ItemPedido(crearProducto(1, "Libro A", 20.00), 2));
        pedido.setItems(items);
        pedido.calcularSubtotal();

        pedido.calcularTotales(false);

        assertThat(pedido.getSubtotal()).isCloseTo(40.00, within(0.001));
        assertThat(pedido.getEnvio()).isCloseTo(0.00, within(0.001));
        assertThat(pedido.getTotal()).isCloseTo(40.00, within(0.001));
    }

    @Test
    @DisplayName("Delivery con subtotal mayor a S/ 40 tiene envío gratis (S/ 0)")
    void deliverySobreUmbralDe40TieneEnvioGratis() {
        Pedido pedido = new Pedido();
        List<Pedido.ItemPedido> items = new ArrayList<>();
        items.add(new Pedido.ItemPedido(crearProducto(1, "Libro Caro", 75.00), 1));
        pedido.setItems(items);
        pedido.calcularSubtotal();

        pedido.calcularTotales(false);

        assertThat(pedido.getSubtotal()).isCloseTo(75.00, within(0.001));
        assertThat(pedido.getEnvio()).isCloseTo(0.00, within(0.001));
        assertThat(pedido.getTotal()).isCloseTo(75.00, within(0.001));
    }

    @Test
    @DisplayName("Recojo en local siempre tiene costo de envío S/ 0, incluso bajo S/ 40")
    void recojoEnLocalSiempreTieneEnvioGratis() {
        Pedido pedido = new Pedido();
        List<Pedido.ItemPedido> items = new ArrayList<>();
        items.add(new Pedido.ItemPedido(crearProducto(1, "Lapicero", 5.00), 1));
        pedido.setItems(items);
        pedido.calcularSubtotal();

        pedido.calcularTotales(true); // true = recojo en local

        assertThat(pedido.getSubtotal()).isCloseTo(5.00, within(0.001));
        assertThat(pedido.getEnvio()).isCloseTo(0.00, within(0.001));
        assertThat(pedido.getTotal()).isCloseTo(5.00, within(0.001));
    }

    @Test
    @DisplayName("Eliminación de beneficios ODS legacy: no hay 15% de descuento estudiantil ni envío gratis por discapacidad autodeclarada")
    // Llama a propósito al método @Deprecated para verificar que ya no otorga beneficios
    @SuppressWarnings("deprecation")
    void eliminacionBeneficiosODSLegacy() {
        Pedido pedido = new Pedido();
        List<Pedido.ItemPedido> items = new ArrayList<>();
        items.add(new Pedido.ItemPedido(crearProducto(1, "Libro", 35.00), 1));
        pedido.setItems(items);
        pedido.calcularSubtotal();

        // En el sistema anterior, subtotal 35.00 con esEstudiante=true descontaba 15% y con esDiscapacidad daba envio gratis.
        // En la versión corregida de LibaaS (Semana 1B), aplicarBeneficiosODS10 queda obsoleto/eliminado y no otorga descuentos autodeclarados.
        pedido.aplicarBeneficiosODS10(true, true);

        assertThat(pedido.getDescuento()).isCloseTo(0.00, within(0.001));
        // Subtotal 35 < 40, por lo que el envio regular es 10
        assertThat(pedido.getEnvio()).isCloseTo(10.00, within(0.001));
        assertThat(pedido.getTotal()).isCloseTo(45.00, within(0.001));
    }
}

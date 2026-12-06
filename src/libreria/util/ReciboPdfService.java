package libreria.util;

import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import libreria.models.Comprobante;
import libreria.models.Pedido;
import libreria.models.Tenant;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Locale;

/**
 * ReciboPdfService - LibaaS
 * Generación de recibos internos en PDF utilizando OpenPDF.
 * Formato estándar de demostración con datos de tienda, número correlativo de serie (ej: A001-000001),
 * detalle de productos, subtotal, cupón, envío y total.
 */
public class ReciboPdfService {

    public static byte[] generarReciboPdf(Tenant tenant, Pedido pedido, Comprobante comprobante) throws DocumentException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        generarReciboPdf(tenant, pedido, comprobante, baos);
        return baos.toByteArray();
    }

    public static void generarReciboPdf(Tenant tenant, Pedido pedido, Comprobante comprobante, OutputStream out) throws DocumentException {
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(document, out);
        document.open();

        Font fontTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, Font.BOLD, new java.awt.Color(33, 37, 41));
        Font fontSubtitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, Font.BOLD, new java.awt.Color(108, 117, 125));
        Font fontTexto = FontFactory.getFont(FontFactory.HELVETICA, 10, Font.NORMAL, new java.awt.Color(33, 37, 41));
        Font fontBold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Font.BOLD, new java.awt.Color(33, 37, 41));
        Font fontAviso = FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 9, Font.ITALIC, new java.awt.Color(220, 53, 69));

        // Cabecera: Tienda y Recuadro de Recibo
        PdfPTable headerTable = new PdfPTable(2);
        headerTable.setWidthPercentage(100);
        headerTable.setWidths(new float[]{60f, 40f});

        PdfPCell leftCell = new PdfPCell();
        leftCell.setBorder(Rectangle.NO_BORDER);
        leftCell.addElement(new Paragraph(tenant != null ? tenant.getNombre() : "LibaaS - Librería", fontTitulo));
        if (tenant != null) {
            if (tenant.getDireccion() != null && !tenant.getDireccion().isBlank()) {
                leftCell.addElement(new Paragraph("Dirección: " + tenant.getDireccion(), fontTexto));
            }
            if (tenant.getTelefono() != null && !tenant.getTelefono().isBlank()) {
                leftCell.addElement(new Paragraph("Teléfono: " + tenant.getTelefono(), fontTexto));
            }
            if (tenant.getEmailContacto() != null && !tenant.getEmailContacto().isBlank()) {
                leftCell.addElement(new Paragraph("Contacto: " + tenant.getEmailContacto(), fontTexto));
            }
        }

        PdfPCell rightCell = new PdfPCell();
        rightCell.setBorder(Rectangle.BOX);
        rightCell.setPadding(8);
        rightCell.setHorizontalAlignment(Element.ALIGN_CENTER);

        String numRecibo = comprobante != null ? comprobante.getNumeroCompleto() : (tenant != null ? tenant.getSerie() : "A001") + "-000000";
        Paragraph pTipo = new Paragraph("RECIBO DE VENTA INTERNO", fontSubtitulo);
        pTipo.setAlignment(Element.ALIGN_CENTER);
        Paragraph pNum = new Paragraph(numRecibo, fontTitulo);
        pNum.setAlignment(Element.ALIGN_CENTER);
        rightCell.addElement(pTipo);
        rightCell.addElement(pNum);

        headerTable.addCell(leftCell);
        headerTable.addCell(rightCell);
        document.add(headerTable);

        // Aviso sin valor tributario
        Paragraph aviso = new Paragraph("Comprobante de demostración sin validez tributaria (Librerías LibaaS)", fontAviso);
        aviso.setSpacingBefore(10);
        aviso.setSpacingAfter(15);
        document.add(aviso);

        // Información del Pedido y Entrega
        PdfPTable infoTable = new PdfPTable(2);
        infoTable.setWidthPercentage(100);
        infoTable.setSpacingAfter(15);

        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm");
        String fechaStr = pedido.getFecha() != null ? sdf.format(pedido.getFecha()) : "Hoy";

        infoTable.addCell(crearCeldaInfo("ID Pedido:", pedido.getId(), fontBold, fontTexto));
        infoTable.addCell(crearCeldaInfo("Fecha:", fechaStr, fontBold, fontTexto));
        infoTable.addCell(crearCeldaInfo("Modalidad de Entrega:", pedido.getTipoEntrega() != null ? pedido.getTipoEntrega() : "RECOJO", fontBold, fontTexto));
        infoTable.addCell(crearCeldaInfo("Método de Pago:", pedido.getMetodoPago() != null ? pedido.getMetodoPago() : "Simulado", fontBold, fontTexto));
        infoTable.addCell(crearCeldaInfo("Dirección:", pedido.getDireccionEntrega() != null ? pedido.getDireccionEntrega() : "Recojo en local", fontBold, fontTexto));
        infoTable.addCell(crearCeldaInfo("Cliente:", pedido.getClienteEmail() != null ? pedido.getClienteEmail() : "-", fontBold, fontTexto));

        document.add(infoTable);

        // Tabla de Items
        PdfPTable itemsTable = new PdfPTable(4);
        itemsTable.setWidthPercentage(100);
        itemsTable.setWidths(new float[]{50f, 15f, 15f, 20f});
        itemsTable.setSpacingAfter(15);

        agregarCeldaEncabezado(itemsTable, "Descripción", fontBold);
        agregarCeldaEncabezado(itemsTable, "Cant.", fontBold);
        agregarCeldaEncabezado(itemsTable, "P. Unit.", fontBold);
        agregarCeldaEncabezado(itemsTable, "Importe", fontBold);

        if (pedido.getItems() != null) {
            for (Pedido.ItemPedido item : pedido.getItems()) {
                String desc = item.getProducto() != null ? item.getProducto().getNombre() : "Artículo";
                itemsTable.addCell(new PdfPCell(new Phrase(desc, fontTexto)));

                PdfPCell cQty = new PdfPCell(new Phrase(String.valueOf(item.getCantidad()), fontTexto));
                cQty.setHorizontalAlignment(Element.ALIGN_CENTER);
                itemsTable.addCell(cQty);

                PdfPCell cPrice = new PdfPCell(new Phrase(String.format(Locale.US, "S/ %.2f", item.getPrecioUnitario()), fontTexto));
                cPrice.setHorizontalAlignment(Element.ALIGN_RIGHT);
                itemsTable.addCell(cPrice);

                PdfPCell cSub = new PdfPCell(new Phrase(String.format(Locale.US, "S/ %.2f", item.getSubtotal()), fontTexto));
                cSub.setHorizontalAlignment(Element.ALIGN_RIGHT);
                itemsTable.addCell(cSub);
            }
        }
        document.add(itemsTable);

        // Tabla de Totales
        PdfPTable totalTable = new PdfPTable(2);
        totalTable.setWidthPercentage(45);
        totalTable.setHorizontalAlignment(Element.ALIGN_RIGHT);
        totalTable.setWidths(new float[]{55f, 45f});

        agregarFilaTotal(totalTable, "Subtotal:", String.format(Locale.US, "S/ %.2f", pedido.getSubtotal()), fontTexto, fontTexto);
        if (pedido.getDescuento() > 0) {
            String labelDesc = pedido.getCodigoPromo() != null ? "Cupón (" + pedido.getCodigoPromo() + "):" : "Descuento:";
            agregarFilaTotal(totalTable, labelDesc, String.format(Locale.US, "- S/ %.2f", pedido.getDescuento()), fontTexto, fontTexto);
        }
        agregarFilaTotal(totalTable, "Envío:", String.format(Locale.US, "S/ %.2f", pedido.getEnvio()), fontTexto, fontTexto);
        agregarFilaTotal(totalTable, "TOTAL:", String.format(Locale.US, "S/ %.2f", pedido.getTotal()), fontBold, fontBold);

        document.add(totalTable);

        document.close();
    }

    private static PdfPCell crearCeldaInfo(String etiqueta, String valor, Font fontBold, Font fontTexto) {
        Paragraph p = new Paragraph();
        p.add(new Chunk(etiqueta + " ", fontBold));
        p.add(new Chunk(valor != null ? valor : "", fontTexto));
        PdfPCell cell = new PdfPCell(p);
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(3);
        return cell;
    }

    private static void agregarCeldaEncabezado(PdfPTable table, String texto, Font fontBold) {
        PdfPCell cell = new PdfPCell(new Phrase(texto, fontBold));
        cell.setBackgroundColor(new java.awt.Color(240, 240, 240));
        cell.setPadding(6);
        if ("Cant.".equals(texto)) cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        if ("P. Unit.".equals(texto) || "Importe".equals(texto)) cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        table.addCell(cell);
    }

    private static void agregarFilaTotal(PdfPTable table, String etiqueta, String valor, Font fLabel, Font fVal) {
        PdfPCell cLabel = new PdfPCell(new Phrase(etiqueta, fLabel));
        cLabel.setBorder(Rectangle.NO_BORDER);
        cLabel.setHorizontalAlignment(Element.ALIGN_RIGHT);
        cLabel.setPadding(3);

        PdfPCell cVal = new PdfPCell(new Phrase(valor, fVal));
        cVal.setBorder(Rectangle.NO_BORDER);
        cVal.setHorizontalAlignment(Element.ALIGN_RIGHT);
        cVal.setPadding(3);

        table.addCell(cLabel);
        table.addCell(cVal);
    }
}

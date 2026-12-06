package libreria.util;

import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import libreria.models.Tenant;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * ReportePdfService - LibaaS (Semana 3B)
 * Generación de reportes de ventas en PDF:
 * 1. Reporte de Tienda: para administradores de la tienda o soporte autorizado.
 * 2. Reporte Global SuperAdmin: agregados de plataforma sin desglose privado por tienda.
 */
public class ReportePdfService {

    public static void generarReporteTiendaPdf(Tenant tenant, String periodo, String fechaInicio, String fechaFin,
                                               Map<String, Object> stats, List<Map<String, Object>> ventasPorDia,
                                               List<Map<String, Object>> topProductos, OutputStream out)
            throws DocumentException {

        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(document, out);
        document.open();

        Font fontTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, Font.BOLD, new java.awt.Color(18, 89, 195));
        Font fontSubtitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, Font.BOLD, new java.awt.Color(51, 51, 51));
        Font fontTexto = FontFactory.getFont(FontFactory.HELVETICA, 10, Font.NORMAL, new java.awt.Color(33, 37, 41));
        Font fontBold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Font.BOLD, new java.awt.Color(33, 37, 41));
        Font fontMini = FontFactory.getFont(FontFactory.HELVETICA, 8, Font.NORMAL, new java.awt.Color(108, 117, 125));

        // Cabecera Tienda
        PdfPTable headerTable = new PdfPTable(2);
        headerTable.setWidthPercentage(100);
        headerTable.setWidths(new float[]{65f, 35f});

        PdfPCell leftCell = new PdfPCell();
        leftCell.setBorder(Rectangle.NO_BORDER);
        leftCell.addElement(new Paragraph(tenant != null ? tenant.getNombre() : "Tienda LibaaS", fontTitulo));
        leftCell.addElement(new Paragraph("Informe de Ventas y Rendimiento Operativo", fontSubtitulo));
        if (tenant != null && tenant.getDireccion() != null) {
            leftCell.addElement(new Paragraph("Sede: " + tenant.getDireccion(), fontMini));
        }

        PdfPCell rightCell = new PdfPCell();
        rightCell.setBorder(Rectangle.BOX);
        rightCell.setBorderColor(new java.awt.Color(200, 200, 200));
        rightCell.setPadding(8);
        rightCell.setBackgroundColor(new java.awt.Color(248, 249, 250));

        SimpleDateFormat sdfLima = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.US);
        sdfLima.setTimeZone(TimeZone.getTimeZone("America/Lima"));

        rightCell.addElement(new Paragraph("Período: " + (periodo != null ? periodo.toUpperCase() : "MES"), fontBold));
        rightCell.addElement(new Paragraph("Desde: " + (fechaInicio != null ? fechaInicio : "-"), fontTexto));
        rightCell.addElement(new Paragraph("Hasta: " + (fechaFin != null ? fechaFin : "Hoy"), fontTexto));
        rightCell.addElement(new Paragraph("Emisión: " + sdfLima.format(new Date()), fontMini));

        headerTable.addCell(leftCell);
        headerTable.addCell(rightCell);
        document.add(headerTable);

        document.add(new Paragraph(" "));

        // Tarjetas de Métricas Clave
        PdfPTable metricsTable = new PdfPTable(3);
        metricsTable.setWidthPercentage(100);

        int totalPedidos = stats != null && stats.get("pedidos") != null ? ((Number) stats.get("pedidos")).intValue() : 0;
        double ingresos = stats != null && stats.get("ingresos") != null ? ((Number) stats.get("ingresos")).doubleValue() : 0.0;
        double ticket = stats != null && stats.get("ticket") != null ? ((Number) stats.get("ticket")).doubleValue() : 0.0;

        agregarMetrica(metricsTable, "VENTAS CONFIRMADAS", String.valueOf(totalPedidos), fontBold, fontTitulo);
        agregarMetrica(metricsTable, "INGRESOS POR VENTAS", String.format(Locale.US, "S/ %,.2f", ingresos), fontBold, fontTitulo);
        agregarMetrica(metricsTable, "TICKET PROMEDIO", String.format(Locale.US, "S/ %,.2f", ticket), fontBold, fontTitulo);

        document.add(metricsTable);
        document.add(new Paragraph(" "));

        // Desglose de Ventas por Día
        if (ventasPorDia != null && !ventasPorDia.isEmpty()) {
            document.add(new Paragraph("Desglose Diario de Ventas", fontSubtitulo));
            document.add(new Paragraph(" "));

            PdfPTable diaTable = new PdfPTable(2);
            diaTable.setWidthPercentage(100);
            diaTable.setWidths(new float[]{60f, 40f});

            PdfPCell h1 = new PdfPCell(new Phrase("Fecha (Día)", fontBold));
            h1.setBackgroundColor(new java.awt.Color(238, 242, 255));
            PdfPCell h2 = new PdfPCell(new Phrase("Total Ventas (S/)", fontBold));
            h2.setBackgroundColor(new java.awt.Color(238, 242, 255));
            h2.setHorizontalAlignment(Element.ALIGN_RIGHT);

            diaTable.addCell(h1);
            diaTable.addCell(h2);

            for (Map<String, Object> fila : ventasPorDia) {
                diaTable.addCell(new Phrase(String.valueOf(fila.get("dia")), fontTexto));
                double tot = fila.get("total") != null ? ((Number) fila.get("total")).doubleValue() : 0.0;
                PdfPCell cVal = new PdfPCell(new Phrase(String.format(Locale.US, "S/ %,.2f", tot), fontTexto));
                cVal.setHorizontalAlignment(Element.ALIGN_RIGHT);
                diaTable.addCell(cVal);
            }
            document.add(diaTable);
            document.add(new Paragraph(" "));
        }

        // Productos más vendidos
        if (topProductos != null && !topProductos.isEmpty()) {
            document.add(new Paragraph("Productos Más Vendidos (histórico)", fontSubtitulo));
            document.add(new Paragraph(
                    "Ranking acumulado de toda la historia de la tienda; no se limita al período seleccionado.", fontMini));
            document.add(new Paragraph(" "));

            PdfPTable topTable = new PdfPTable(3);
            topTable.setWidthPercentage(100);
            topTable.setWidths(new float[]{50f, 25f, 25f});

            PdfPCell th1 = new PdfPCell(new Phrase("Producto", fontBold));
            th1.setBackgroundColor(new java.awt.Color(238, 242, 255));
            PdfPCell th2 = new PdfPCell(new Phrase("Unidades", fontBold));
            th2.setBackgroundColor(new java.awt.Color(238, 242, 255));
            th2.setHorizontalAlignment(Element.ALIGN_CENTER);
            PdfPCell th3 = new PdfPCell(new Phrase("Ingresos (S/)", fontBold));
            th3.setBackgroundColor(new java.awt.Color(238, 242, 255));
            th3.setHorizontalAlignment(Element.ALIGN_RIGHT);

            topTable.addCell(th1);
            topTable.addCell(th2);
            topTable.addCell(th3);

            for (Map<String, Object> prod : topProductos) {
                topTable.addCell(new Phrase(String.valueOf(prod.get("nombre")), fontTexto));
                PdfPCell cu = new PdfPCell(new Phrase(String.valueOf(prod.get("unidades")), fontTexto));
                cu.setHorizontalAlignment(Element.ALIGN_CENTER);
                topTable.addCell(cu);

                double ing = prod.get("ingresos") != null ? ((Number) prod.get("ingresos")).doubleValue() : 0.0;
                PdfPCell ci = new PdfPCell(new Phrase(String.format(Locale.US, "S/ %,.2f", ing), fontTexto));
                ci.setHorizontalAlignment(Element.ALIGN_RIGHT);
                topTable.addCell(ci);
            }
            document.add(topTable);
        }

        // Pie de página confidencial
        document.add(new Paragraph(" "));
        Paragraph footer = new Paragraph("Documento generado internamente para uso administrativo. Todos los derechos reservados © LibaaS.", fontMini);
        footer.setAlignment(Element.ALIGN_CENTER);
        document.add(footer);

        document.close();
    }

    public static void generarReporteGlobalSuperAdminPdf(String periodo, String fechaInicio, String fechaFin,
                                                        double ingresosPorVentas, int totalVentasConfirmadas,
                                                        int cuentasClientesActivas, OutputStream out)
            throws DocumentException {

        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(document, out);
        document.open();

        Font fontTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 17, Font.BOLD, new java.awt.Color(18, 89, 195));
        Font fontSubtitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, Font.BOLD, new java.awt.Color(51, 51, 51));
        Font fontTexto = FontFactory.getFont(FontFactory.HELVETICA, 10, Font.NORMAL, new java.awt.Color(33, 37, 41));
        Font fontBold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Font.BOLD, new java.awt.Color(33, 37, 41));
        Font fontMini = FontFactory.getFont(FontFactory.HELVETICA, 8, Font.NORMAL, new java.awt.Color(108, 117, 125));

        // Cabecera Plataforma
        PdfPTable headerTable = new PdfPTable(2);
        headerTable.setWidthPercentage(100);
        headerTable.setWidths(new float[]{65f, 35f});

        PdfPCell leftCell = new PdfPCell();
        leftCell.setBorder(Rectangle.NO_BORDER);
        leftCell.addElement(new Paragraph("LibaaS - Plataforma SaaS", fontTitulo));
        leftCell.addElement(new Paragraph("Informe Global Consolidado (SuperAdmin)", fontSubtitulo));
        leftCell.addElement(new Paragraph("Métricas de rendimiento agregadas a nivel plataforma", fontMini));

        PdfPCell rightCell = new PdfPCell();
        rightCell.setBorder(Rectangle.BOX);
        rightCell.setBorderColor(new java.awt.Color(200, 200, 200));
        rightCell.setPadding(8);
        rightCell.setBackgroundColor(new java.awt.Color(248, 249, 250));

        SimpleDateFormat sdfLima = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.US);
        sdfLima.setTimeZone(TimeZone.getTimeZone("America/Lima"));

        rightCell.addElement(new Paragraph("Período: " + (periodo != null ? periodo.toUpperCase() : "GLOBAL"), fontBold));
        rightCell.addElement(new Paragraph("Desde: " + (fechaInicio != null ? fechaInicio : "-"), fontTexto));
        rightCell.addElement(new Paragraph("Hasta: " + (fechaFin != null ? fechaFin : "Hoy"), fontTexto));
        rightCell.addElement(new Paragraph("Emisión: " + sdfLima.format(new Date()), fontMini));

        headerTable.addCell(leftCell);
        headerTable.addCell(rightCell);
        document.add(headerTable);

        document.add(new Paragraph(" "));

        // Métricas Agregadas Globales (Estrictamente sin desglose individual por tienda)
        PdfPTable metricsTable = new PdfPTable(3);
        metricsTable.setWidthPercentage(100);

        agregarMetrica(metricsTable, "INGRESOS POR VENTAS", String.format(Locale.US, "S/ %,.2f", ingresosPorVentas), fontBold, fontTitulo);
        agregarMetrica(metricsTable, "VENTAS CONFIRMADAS", String.valueOf(totalVentasConfirmadas), fontBold, fontTitulo);
        agregarMetrica(metricsTable, "CUENTAS CLIENTES ACTIVAS", String.valueOf(cuentasClientesActivas), fontBold, fontTitulo);

        document.add(metricsTable);
        document.add(new Paragraph(" "));

        // Recuadro aclaratorio y cláusula de privacidad obligatoria del Roadmap
        PdfPTable noteTable = new PdfPTable(1);
        noteTable.setWidthPercentage(100);
        PdfPCell noteCell = new PdfPCell();
        noteCell.setBorder(Rectangle.BOX);
        noteCell.setBorderColor(new java.awt.Color(18, 89, 195));
        noteCell.setBackgroundColor(new java.awt.Color(240, 245, 255));
        noteCell.setPadding(12);

        Paragraph pNoteTitle = new Paragraph("Cláusula de Privacidad y Aislamiento Multi-Tenant", fontBold);
        noteCell.addElement(pNoteTitle);

        Paragraph pNoteBody = new Paragraph(
            "1. Cuentas de clientes activas: Corresponde a la suma de registros de compradores activos en las tiendas existentes " +
            "al momento de generación. Un mismo correo registrado en múltiples tiendas cuenta como cuentas independientes y no como personas únicas.\n" +
            "2. Ingresos por ventas: Refleja las ventas reales confirmadas con comprobante emitido durante el período evaluado, " +
            "después de descuentos por cupón aplicados y sumando el costo de envío efectivamente cobrado. Se excluyen pedidos pendientes, cancelados y suscripciones.\n" +
            "3. Ausencia de desglose: Este informe omite nombres de tiendas, catálogos, pedidos y datos personales privados de compradores. " +
            "El acceso técnico a la operación de una tienda específica requiere autorización expresa del dueño a través de un permiso de soporte vigente.",
            fontTexto
        );
        noteCell.addElement(pNoteBody);

        noteTable.addCell(noteCell);
        document.add(noteTable);

        document.add(new Paragraph(" "));
        Paragraph footer = new Paragraph("Informe ejecutivo de auditoría global © LibaaS. Zona horaria: America/Lima.", fontMini);
        footer.setAlignment(Element.ALIGN_CENTER);
        document.add(footer);

        document.close();
    }

    private static void agregarMetrica(PdfPTable table, String label, String valor, Font fontLabel, Font fontValor) {
        PdfPCell cell = new PdfPCell();
        cell.setBorder(Rectangle.BOX);
        cell.setBorderColor(new java.awt.Color(220, 220, 220));
        cell.setPadding(10);
        cell.setBackgroundColor(new java.awt.Color(255, 255, 255));

        Paragraph pLabel = new Paragraph(label, fontLabel);
        pLabel.setAlignment(Element.ALIGN_CENTER);
        cell.addElement(pLabel);

        Paragraph pVal = new Paragraph(valor, fontValor);
        pVal.setAlignment(Element.ALIGN_CENTER);
        cell.addElement(pVal);

        table.addCell(cell);
    }
}

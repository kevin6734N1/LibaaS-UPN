package libreria.util;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import libreria.models.Tenant;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ReportePdfServiceTest {

    @Test
    void elPdfDistingueElRankingHistoricoDeLasMetricasDelPeriodo() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        Tenant tenant = new Tenant(1, "demo", "Tienda Demo", "A001");

        ReportePdfService.generarReporteTiendaPdf(tenant, "mes", "2026-10-01", "2026-10-31",
                Map.of("pedidos", 1, "ingresos", 20.0, "ticket", 20.0),
                List.of(Map.of("dia", "2026-10-02", "total", 20.0)),
                List.of(Map.of("nombre", "Cuaderno histórico", "unidades", 25, "ingresos", 500.0)), output);

        PdfReader reader = new PdfReader(output.toByteArray());
        try {
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            StringBuilder text = new StringBuilder();
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                text.append(extractor.getTextFromPage(page)).append(' ');
            }
            assertThat(text.toString().replaceAll("\\s+", " "))
                    .contains("Desde: 2026-10-01", "Hasta: 2026-10-31",
                            "Productos Más Vendidos (histórico)",
                            "Ranking acumulado de toda la historia de la tienda; no se limita al período seleccionado.",
                            "Cuaderno histórico");
        } finally {
            reader.close();
        }
    }
}

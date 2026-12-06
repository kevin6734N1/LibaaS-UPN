package libreria.dao;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * F6 — guardrail de la auditoría documental (INFORME-AUDITORIA-TENANT-F6.md).
 * Toda SQL sobre una tabla con tenant_id debe filtrar por tenant, salvo los
 * agregados globales H1 que el informe declara y protege por rol en el servlet.
 * Si aparece una consulta nueva sin filtro, el test falla.
 */
class AuditoriaConsultasTenantTest {

    private static final Path DAO_DIR = Path.of("src", "libreria", "dao");

    private static final Set<String> TABLAS_CON_TENANT = Set.of(
            "clientes", "productos", "categorias", "pedidos", "pedido_items",
            "comprobantes", "codigos_promo", "codigos_promo_usos",
            "preferencias_accesibilidad", "permisos_soporte", "auditoria_soporte",
            "administradores", "vista_clientes_resumen", "vista_ventas_categoria",
            "vista_top_productos");

    private static final Set<String> GLOBALES_DOCUMENTADOS = Set.of(
            "CuponDAO.listarTodosSuperAdmin",
            "SoporteDAO.listarSuperAdminsDisponibles",
            "PlataformaDAO.reporte",
            "PedidoDAO.contarCuentasClientesActivasGlobales");

    private static final Pattern METODO = Pattern.compile("^\\s*(?:public|private|protected)\\s+.*?([A-Za-z_]\\w*)\\s*\\(");
    private static final Pattern TABLA = Pattern.compile("(?i)\\b(?:FROM|JOIN|UPDATE|INTO)\\s+((?:vista_)?[a-z_]+)");
    private static final Pattern FILTRO = Pattern.compile("(?i)[\\w.]*tenant_id\\s*(?:=|is\\b|in\\b|>|<)");
    private static final Pattern INSERT = Pattern.compile("(?i)\\bINSERT\\s+INTO\\b");

    @Test
    @DisplayName("F6: ninguna consulta nueva sobre tabla con tenant_id carece de filtro")
    void consultasSinFiltroSoloLasGlobalesDocumentadas() throws IOException {
        List<Path> archivos;
        try (var flujo = Files.list(DAO_DIR)) {
            archivos = flujo.filter(p -> p.getFileName().toString().endsWith(".java")).toList();
        }

        List<String> infracciones = new ArrayList<>();
        for (Path archivo : archivos) {
            String dao = archivo.getFileName().toString().replace(".java", "");
            String metodoActual = null;
            Map<String, StringBuilder> sqlPorMetodo = new LinkedHashMap<>();

            for (String linea : Files.readAllLines(archivo, StandardCharsets.UTF_8)) {
                Matcher declaracion = METODO.matcher(linea);
                if (declaracion.find()) metodoActual = declaracion.group(1);
                if (metodoActual == null || !linea.contains("\"")) continue;

                sqlPorMetodo.computeIfAbsent(metodoActual, k -> new StringBuilder()).append(linea);
            }

            for (Map.Entry<String, StringBuilder> entrada : sqlPorMetodo.entrySet()) {
                String sql = entrada.getValue().toString();
                Matcher tabla = TABLA.matcher(sql);
                boolean tocaTablaConTenant = false;
                while (tabla.find()) {
                    if (TABLAS_CON_TENANT.contains(tabla.group(1).toLowerCase())) {
                        tocaTablaConTenant = true;
                        break;
                    }
                }
                if (!tocaTablaConTenant) continue;

                boolean insertConTenant = INSERT.matcher(sql).find() && sql.contains("tenant_id");
                if (insertConTenant || FILTRO.matcher(sql).find()) continue;

                String clave = dao + "." + entrada.getKey();
                if (!GLOBALES_DOCUMENTADOS.contains(clave)) infracciones.add(clave);
            }
        }

        assertThat(infracciones)
                .as("consultas sin filtro de tenant fuera de la lista global documentada en el informe F6 (H1)")
                .isEmpty();
    }
}

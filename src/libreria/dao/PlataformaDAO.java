package libreria.dao;

import libreria.util.ConexionBD;
import libreria.util.TenantWriteLock;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;

/** Global metadata and aggregate reports. No buyer or order identities are returned. */
public class PlataformaDAO {
    private static final String VENTA = "p.estado IN ('CONFIRMADO','ENVIADO','ENTREGADO') AND EXISTS " +
        "(SELECT 1 FROM comprobantes c WHERE c.tenant_id=p.tenant_id AND c.pedido_id=p.id)";

    public List<Map<String,Object>> listarLibrerias() throws SQLException {
        try (var con=ConexionBD.getConexion()) {
            return consultar(con, "SELECT id,nombre,slug,plan,activo,serie,fecha_creacion AS fechaCreacion," +
                "estado_suscripcion AS suscripcion,fecha_vencimiento_plan AS vencimiento," +
                "fecha_cierre_programado AS cierreProgramado FROM tenants ORDER BY fecha_creacion DESC,id DESC");
        }
    }

    public Map<String,Object> reporte(LocalDate desde, LocalDate hasta) throws SQLException {
        try (var con=ConexionBD.getConexion()) {
            con.setReadOnly(true);
            con.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            con.setAutoCommit(false);
            try {
                Map<String,Object> stats=new LinkedHashMap<>(consultar(con,
                    "SELECT COUNT(*) AS librerias,COALESCE(SUM(activo=1),0) AS libreriasActivas FROM tenants").get(0));
                stats.put("clientes",consultar(con,"SELECT COUNT(*) AS cantidad FROM clientes WHERE activo=1").get(0).get("cantidad"));
                stats.putAll(consultar(con,"SELECT COUNT(*) AS pedidos,COALESCE(SUM(CASE WHEN " + VENTA +
                    " THEN p.total ELSE 0 END),0) AS ingresos,COALESCE(SUM(" + VENTA +
                    "),0) AS ventas FROM pedidos p WHERE p.fecha>=? AND p.fecha<?",desde,hasta).get(0));
                var data=new LinkedHashMap<String,Object>();
                data.put("stats",stats);
                data.put("ventasPorDia",consultar(con,"SELECT DATE(p.fecha) AS label,SUM(p.total) AS valor FROM pedidos p " +
                    "WHERE " + VENTA + " AND p.fecha>=? AND p.fecha<? GROUP BY DATE(p.fecha) ORDER BY DATE(p.fecha)",desde,hasta));
                data.put("pedidosPorEstado",consultar(con,"SELECT estado AS label,COUNT(*) AS valor FROM pedidos " +
                    "WHERE fecha>=? AND fecha<? GROUP BY estado ORDER BY estado",desde,hasta));
                data.put("libreriasPorPlan",consultar(con,"SELECT plan AS label,COUNT(*) AS valor FROM tenants GROUP BY plan ORDER BY plan"));
                con.commit();
                return data;
            } catch (SQLException e) { con.rollback(); throw e; }
        }
    }

    /** Name and previous state are checked under the same mutex used by scheduled purges. */
    public void cambiarEstado(int id, boolean activar, String nombreConfirmado) throws SQLException {
        try (var con=ConexionBD.getConexion(); var lock=new TenantWriteLock(con,id)) {
            con.setAutoCommit(false);
            try {
                var rows=consultar(con,"SELECT nombre,activo FROM tenants WHERE id=? FOR UPDATE",id);
                if(rows.isEmpty()) throw new NoSuchElementException("La librería ya no existe.");
                var row=rows.get(0);
                if(!Objects.equals(row.get("nombre"),nombreConfirmado)) throw new IllegalArgumentException("Escribe el nombre exacto de la librería.");
                boolean actual=Boolean.TRUE.equals(row.get("activo")) || "1".equals(String.valueOf(row.get("activo")));
                if(actual==activar) throw new IllegalStateException("El estado cambió. Actualiza la lista y vuelve a intentarlo.");
                // Suspension cancels any pending physical purge; reactivation does not renew the plan.
                try(var ps=con.prepareStatement("UPDATE tenants SET activo=?,fecha_cierre_programado=NULL WHERE id=?")) {
                    ps.setBoolean(1,activar);ps.setInt(2,id);ps.executeUpdate();
                }
                if(!activar) try(var ps=con.prepareStatement("UPDATE permisos_soporte SET revocado_at=NOW() WHERE tenant_id=? AND revocado_at IS NULL")) {
                    ps.setInt(1,id);ps.executeUpdate();
                }
                con.commit();
            } catch (SQLException | RuntimeException e) { con.rollback(); throw e; }
        }
    }

    private List<Map<String,Object>> consultar(Connection con,String sql,Object... args) throws SQLException {
        try(var ps=con.prepareStatement(sql)) {
            for(int i=0;i<args.length;i++) ps.setObject(i+1,args[i]);
            try(var rs=ps.executeQuery()) {
                List<Map<String,Object>> rows=new ArrayList<>();
                var meta=rs.getMetaData();
                while(rs.next()) {
                    Map<String,Object> row=new LinkedHashMap<>();
                    for(int i=1;i<=meta.getColumnCount();i++) {
                        Object v=rs.getObject(i);
                        row.put(meta.getColumnLabel(i),v instanceof java.util.Date ? v.toString() : v);
                    }
                    rows.add(row);
                }
                return rows;
            }
        }
    }
}
